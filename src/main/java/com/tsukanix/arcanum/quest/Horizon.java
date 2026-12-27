package com.tsukanix.arcanum.quest;

import java.util.ArrayList;
import java.util.List;

import com.mojang.math.Transformation;

import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Townsfolk;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Le guet d'Isarde, rue de Midi. Trois silhouettes viennent du bout de la rue, l'une après l'autre, et de loin elles ont l'air de monstres.
 * La cloche d'alarme est à portée de main. Qui sonne les fait fuir ; qui attend voit arriver des voisins. Ce que Midi savait : on voit venir
 * un ami bien avant de le reconnaître.
 */
public final class Horizon {
	public static final int GUESTS = 3;
	private static final String TAG = "arcanum.horizon";
	private static final double NEAR = 30;
	/** La marche dans la rue, puis jusqu'à la table ; la fuite ; et le temps qu'ils restent. */
	private static final int STREET = 420;
	private static final int DOOR = 90;
	private static final int FLIGHT = 90;
	private static final int BREATH = 60;
	private static final int STAY = 2400;
	/** Ce que dit Isarde, de moins en moins tranquille, puis tout à coup très tranquille. */
	private static final int[] SAYS = {30, 130, 230, 340};

	private enum Phase { QUIET, COMING, FLEEING, SEATED }

	/** Un morceau de silhouette : sa place depuis les pieds (côté, haut, devant), sa taille, sa pente. */
	private record Part(BlockState look, float side, float up, float front, Vector3f size, float roll) {
	}

	private record Guest(Townsfolk.Who who, List<Part> load) {
	}

	private static List<Guest> guests() {
		BlockState wood = Blocks.SPRUCE_PLANKS.defaultBlockState();
		BlockState pole = Blocks.STRIPPED_OAK_LOG.defaultBlockState();
		BlockState twig = Blocks.MANGROVE_ROOTS.defaultBlockState();
		return List.of(
			new Guest(Townsfolk.Who.FIRMIN, List.of( // une chaise retournée sur la tête : des cornes
				new Part(wood, 0, 1.95F, 0, new Vector3f(0.8F, 0.12F, 0.8F), 0), new Part(wood, -0.34F, 2.05F, 0.3F, new Vector3f(0.12F, 0.75F, 0.12F), 0.18F), new Part(wood, 0.34F, 2.05F, 0.3F, new Vector3f(0.12F, 0.75F, 0.12F), -0.18F),
				new Part(wood, -0.34F, 2.05F, -0.3F, new Vector3f(0.12F, 0.75F, 0.12F), 0.18F), new Part(wood, 0.34F, 2.05F, -0.3F, new Vector3f(0.12F, 0.75F, 0.12F), -0.18F))),
			new Guest(Townsfolk.Who.GERSENDE, List.of( // une échelle en travers des épaules : des bras immenses
				new Part(pole, 0, 1.42F, 0.26F, new Vector3f(4.4F, 0.12F, 0.12F), 0), new Part(pole, 0, 1.42F, -0.3F, new Vector3f(4.4F, 0.12F, 0.12F), 0), new Part(pole, -1.9F, 1.4F, 0, new Vector3f(0.1F, 0.1F, 0.6F), 0),
				new Part(pole, -1.1F, 1.4F, 0, new Vector3f(0.1F, 0.1F, 0.6F), 0), new Part(pole, 1.1F, 1.4F, 0, new Vector3f(0.1F, 0.1F, 0.6F), 0), new Part(pole, 1.9F, 1.4F, 0, new Vector3f(0.1F, 0.1F, 0.6F), 0),
				new Part(Blocks.TERRACOTTA.defaultBlockState(), -2, 0.75F, 0, new Vector3f(0.45F, 0.6F, 0.45F), 0), new Part(Blocks.TERRACOTTA.defaultBlockState(), 2, 0.75F, 0, new Vector3f(0.45F, 0.6F, 0.45F), 0))),
			new Guest(Townsfolk.Who.GARANCE, List.of( // un fagot plus haut qu'elle : des bois
				new Part(twig, 0, 1.1F, -0.5F, new Vector3f(0.9F, 1.1F, 0.6F), 0), new Part(twig, -0.75F, 2, -0.45F, new Vector3f(0.35F, 1.1F, 0.35F), 0.6F), new Part(twig, 0.75F, 2, -0.45F, new Vector3f(0.35F, 1.1F, 0.35F), -0.6F),
				new Part(twig, -1.3F, 2.6F, -0.45F, new Vector3f(0.22F, 0.8F, 0.22F), -0.3F), new Part(twig, 1.3F, 2.6F, -0.45F, new Vector3f(0.22F, 0.8F, 0.22F), 0.3F), new Part(Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState(), 0, 2.1F, -0.5F, new Vector3f(0.6F), 0))));
	}

	private static Phase phase = Phase.QUIET;
	private static int clock;
	private static int guest;
	private static @Nullable Entity walker;
	private static final List<Display.BlockDisplay> LOAD = new ArrayList<>();
	private static double fled;
	private static boolean swept;

	private Horizon() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, l, hand, hit) -> {
			if (l.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer p) || !Hautaccord.guards(l, hit.getBlockPos())) {
				return InteractionResult.PASS;
			}
			BlockPos pos = hit.getBlockPos();
			boolean glass = pos.equals(spot("lunette"));
			if (!glass && !pos.equals(spot("gong"))) {
				return InteractionResult.PASS;
			}
			if (hand == InteractionHand.MAIN_HAND) {
				if (glass) {
					look(p, (ServerLevel) l);
				} else {
					alarm((ServerLevel) l);
				}
			}
			return InteractionResult.SUCCESS_SERVER;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (phase != Phase.QUIET && Hautaccord.exists()) {
				tick(server.overworld());
			} else if (!swept && server.getTickCount() % 40 == 0 && Hautaccord.exists() && server.overworld().isLoaded(spot("lunette"))) {
				sweep(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (phase != Phase.QUIET && Hautaccord.exists()) {
				sweep(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			phase = Phase.QUIET;
			walker = null;
			LOAD.clear();
			swept = false;
		});
	}

	/** {invité, étape de la marche (0 calme, 1 il vient, 2 il fuit, 3 à table)}, pour les essais. */
	public static int[] state() {
		return new int[] {guest, phase.ordinal()};
	}

	/** Où en est le marcheur ; rien s'il n'y a personne. */
	public static @Nullable Vec3 walker() {
		return walker == null ? null : walker.position();
	}

	private static BlockPos spot(String name) {
		return Hautaccord.spot(name);
	}

	private static void sweep(ServerLevel l) {
		swept = true;
		phase = Phase.QUIET;
		walker = null;
		LOAD.clear();
		l.getEntities((Entity) null, new AABB(spot("lunette")).inflate(80, 30, 80), e -> e.entityTags().contains(TAG)).forEach(Entity::discard);
	}

	private static List<ServerPlayer> watchers(ServerLevel l) {
		Vec3 at = Vec3.atCenterOf(spot("lunette"));
		return l.players().stream().filter(p -> p.position().distanceToSqr(at) < NEAR * NEAR).toList();
	}

	private static void all(ServerLevel l, String key, ChatFormatting color) {
		watchers(l).forEach(p -> p.sendSystemMessage(Component.translatable("message.arcanum.horizon." + key).withStyle(color)));
	}

	// ------------------------------------------------------------------ jouer

	private static void look(ServerPlayer p, ServerLevel l) {
		if (phase == Phase.COMING) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 70, 6, false, false, false)); // l'œil à la lunette : on ne bouge plus, et l'image se resserre
			p.sendOverlayMessage(Component.translatable("message.arcanum.horizon.seen." + guest + "." + (clock < STREET / 2 ? 0 : 1)).withStyle(ChatFormatting.AQUA));
			return;
		}
		if (phase == Phase.QUIET && Quests.current(p, QuestStep.Line.MIDI) == QuestStep.HORIZON) {
			if (!p.getMainHandItem().is(WorldOre.NOON_GLASS.gem())) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.horizon.needs").withStyle(ChatFormatting.YELLOW));
				return;
			}
			p.getMainHandItem().consume(1, p);
			sweep(l);
			guest = 0;
			l.playSound(null, spot("lunette"), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2, 1.4F);
			come(l);
			return;
		}
		p.sendOverlayMessage(Component.translatable("message.arcanum.horizon." + (phase == Phase.SEATED ? "nobody" : "dull")).withStyle(ChatFormatting.GRAY));
	}

	private static void alarm(ServerLevel l) {
		l.playSound(null, spot("gong"), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 4, 0.8F);
		if (phase == Phase.COMING && clock > 0 && clock < STREET && walker != null) {
			phase = Phase.FLEEING;
			fled = clock / (double) STREET;
			clock = 0;
			l.playSound(null, walker.blockPosition(), SoundEvents.VILLAGER_HURT, SoundSource.NEUTRAL, 2, 0.9F);
			all(l, "fled." + guest, ChatFormatting.RED);
		}
	}

	// ------------------------------------------------------------------ marcher

	private static Vec3 foot(String name) {
		return Vec3.atBottomCenterOf(spot(name));
	}

	private static void come(ServerLevel l) {
		phase = Phase.COMING;
		clock = -BREATH;
	}

	/** Le voilà au bout de la rue, chargé comme il l'est. */
	private static void appear(ServerLevel l) {
		Guest g = guests().get(guest);
		Vec3 at = foot("horizon");
		walker = Townsfolk.visitor(l, g.who, at, TAG);
		LOAD.clear();
		for (Part part : g.load) {
			Display.BlockDisplay d = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, l);
			d.setBlockState(part.look);
			d.setPosRotInterpolationDuration(2);
			d.setViewRange(4);
			d.addTag(TAG);
			d.setPos(at);
			l.addFreshEntity(d);
			LOAD.add(d);
		}
	}

	private static void move(ServerLevel l, Vec3 way) {
		if (walker == null) {
			return;
		}
		BlockPos on = BlockPos.containing(way); // une marche, un perron : il monte dessus
		var step = l.getBlockState(on).getCollisionShape(l, on);
		Vec3 to = step.isEmpty() ? way : way.add(0, Math.min(1, step.max(net.minecraft.core.Direction.Axis.Y)), 0);
		Vec3 gap = to.subtract(walker.position());
		float yaw = gap.horizontalDistance() < 0.01 ? walker.getYRot() : (float) Math.toDegrees(Math.atan2(-gap.x, gap.z));
		walker.snapTo(to.x, to.y, to.z, yaw, 0);
		walker.setYHeadRot(yaw);
		walker.setYBodyRot(yaw);
		float turn = (float) Math.toRadians(-yaw);
		List<Part> parts = guests().get(guest).load;
		float bob = (float) Math.abs(Math.sin(l.getGameTime() * 0.35)) * 0.05F;
		for (int i = 0; i < LOAD.size(); i++) {
			Part part = parts.get(i);
			Quaternionf turned = new Quaternionf().rotateY(turn).rotateZ(part.roll);
			Vector3f place = new Quaternionf().rotateY(turn).transform(new Vector3f(part.side, part.up + bob, part.front));
			place.add(turned.transform(new Vector3f(part.size).mul(-0.5F, 0, -0.5F)));
			LOAD.get(i).setTransformation(new Transformation(place, turned, new Vector3f(part.size), new Quaternionf()));
			LOAD.get(i).setPos(to);
		}
	}

	private static void tick(ServerLevel l) {
		clock++;
		switch (phase) {
			case COMING -> coming(l);
			case FLEEING -> {
				move(l, foot("pas").lerp(foot("horizon"), 1 - fled * (1 - clock / (double) FLIGHT)));
				if (clock >= FLIGHT) {
					gone();
					all(l, "again", ChatFormatting.GOLD);
					come(l);
				}
			}
			case SEATED -> {
				if (clock == 50) {
					all(l, "expected", ChatFormatting.GOLD);
				}
				if (clock % 10 == 0 && clock < 160) {
					Vec3 top = Vec3.atCenterOf(spot("lunette")).add(0, 6, 0);
					l.sendParticles(ParticleTypes.END_ROD, top.x, top.y, top.z, 12, 3, 3, 3, 0.03);
				}
				if (clock > STAY) {
					sweep(l);
				}
			}
			default -> { }
		}
	}

	private static void gone() {
		if (walker != null) {
			walker.discard();
			walker = null;
		}
		LOAD.forEach(Entity::discard);
		LOAD.clear();
	}

	private static void coming(ServerLevel l) {
		if (watchers(l).isEmpty()) { // plus personne au guet : on reprendra ce visiteur-là
			gone();
			clock = -BREATH;
			return;
		}
		if (clock < 0) {
			return;
		}
		if (clock == 0) {
			appear(l);
		}
		for (int i = 0; i < SAYS.length; i++) {
			if (clock == SAYS[i]) {
				all(l, "says." + guest + "." + i, i == SAYS.length - 1 ? ChatFormatting.AQUA : i == 2 ? ChatFormatting.RED : ChatFormatting.GOLD);
				if (i == 2) {
					l.playSound(null, spot("lunette"), SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 2, 1);
				}
			}
		}
		if (clock <= STREET) {
			move(l, foot("horizon").lerp(foot("pas"), clock / (double) STREET));
			if (clock % 9 == 0 && walker != null) {
				l.playSound(null, walker.blockPosition(), SoundEvents.CAMEL_STEP, SoundSource.NEUTRAL, 1.4F, 0.7F);
			}
			return;
		}
		double k = (clock - STREET) / (double) DOOR; // de la rue à la porte du pied
		Vec3 door = foot("seuil_guet");
		if (k < 1) {
			move(l, foot("pas").lerp(door, k));
			return;
		}
		move(l, foot("hote_" + guest)); // l'escalier est dans le pied de la porte : on ne le voit pas monter
		LOAD.forEach(Entity::discard); // il a posé son chargement
		LOAD.clear();
		l.playSound(null, spot("seuil_guet"), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.5F, 1);
		walker = null;
		all(l, "here." + guest, ChatFormatting.GREEN);
		if (++guest < GUESTS) {
			come(l);
			return;
		}
		phase = Phase.SEATED;
		clock = 0;
		l.playSound(null, spot("gong"), SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 3, 1.2F);
		l.playSound(null, spot("lunette"), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 0.8F, 1.1F);
		for (ServerPlayer p : watchers(l)) {
			Quests.event(p, QuestStep.HORIZON);
		}
	}
}
