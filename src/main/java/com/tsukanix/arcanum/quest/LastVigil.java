package com.tsukanix.arcanum.quest;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.creature.WorldCreature;
import com.tsukanix.arcanum.ore.WorldOre;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.phys.Vec3;

/**
 * La veillée de la ruelle des Chaises, à Blancveille. On pose une Larme de veille sur la table d'Ambroise, puis on va près de chaque chaise
 * vide et on lui tourne le dos : quelqu'un vient s'asseoir, et la maison rallume ses lanternes. Qui se retourne trop tôt le fait fuir. La
 * sixième chaise, celle de la table, ne se laisse approcher qu'en dernier. Alors on peut se retourner : ils sont tous là.
 */
public final class LastVigil {
	public static final int CHAIRS = 6;
	/** Ticks entre deux regards. */
	private static final int EVERY = 4;
	/** Regards, dos tourné, avant que quelqu'un s'asseye. */
	private static final int PATIENCE = 20;
	/** Il faut être aussi près de la chaise. */
	private static final double NEAR = 3.2;
	/** Ceux qui sont dans la ruelle voient et entendent la fin. */
	private static final double LANE = 30;
	/** Combien de temps ils restent, une fois tous là. */
	private static final int STAY = 260;
	private static final String TAG = "arcanum.veille";

	/** La Larme est-elle sur la table ? */
	private static boolean lit;
	private static final int[] WAIT = new int[CHAIRS];
	private static final boolean[] SEATED = new boolean[CHAIRS];
	/** Ticks depuis que tous sont là, ou -1. */
	private static int farewell = -1;
	private static final List<Entity> SHOWN = new ArrayList<>();
	private static final List<Entity> STRAYS = new ArrayList<>();

	private LastVigil() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer p) || !Hautaccord.guards(level, hit.getBlockPos())) {
				return InteractionResult.PASS;
			}
			return touch(p, (ServerLevel) level, hand, hit.getBlockPos());
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> { // un arrêt brutal pendant les adieux les aurait enregistrés
			if (entity.entityTags().contains(TAG) && !SHOWN.contains(entity)) {
				STRAYS.add(entity);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!STRAYS.isEmpty()) {
				STRAYS.forEach(Entity::discard);
				STRAYS.clear();
			}
			if (farewell >= 0) {
				leave(server.overworld());
			} else if (lit && server.getTickCount() % EVERY == 0) {
				look(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> forget());
	}

	private static void forget() {
		SHOWN.forEach(Entity::discard);
		SHOWN.clear();
		STRAYS.clear();
		lit = false;
		farewell = -1;
		for (int i = 0; i < CHAIRS; i++) {
			WAIT[i] = 0;
			SEATED[i] = false;
		}
	}

	private static BlockPos table() {
		return Hautaccord.spot("veille_table");
	}

	private static BlockPos chair(int i) {
		return Hautaccord.spot("veille_chaise_" + i);
	}

	private static boolean playing(ServerPlayer p) {
		return !p.isSpectator() && Quests.current(p, QuestStep.Line.BLANCVEILLE) == QuestStep.VIGIL;
	}

	private static InteractionResult touch(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		BlockPos table = table();
		if (pos.getX() != table.getX() || pos.getZ() != table.getZ() || Math.abs(pos.getY() - table.getY()) > 1 || !playing(p)) {
			return InteractionResult.PASS;
		}
		if (hand != InteractionHand.MAIN_HAND || lit || farewell >= 0) {
			return InteractionResult.SUCCESS_SERVER;
		}
		if (!p.getMainHandItem().is(WorldOre.VIGIL_TEAR.gem())) {
			say(p, "needs", ChatFormatting.GOLD);
			return InteractionResult.SUCCESS_SERVER;
		}
		p.getMainHandItem().consume(1, p);
		forget(); // quelqu'un d'autre l'a déjà fait : la ruelle s'éteint pour celui-ci
		for (int i = 0; i < CHAIRS - 1; i++) {
			lamps(level, i, false);
		}
		lit = true;
		Hautaccord.work(() -> level.setBlock(table.above(), Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_ALL));
		level.playSound(null, table, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 0.6F);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, table.getX() + 0.5, table.getY() + 1.3, table.getZ() + 0.5, 20, 0.2, 0.3, 0.2, 0.01);
		say(p, "start", ChatFormatting.AQUA);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Les lanternes d'une maison : posées sur un pilier, ou pendues. */
	private static void lamps(ServerLevel level, int house, boolean on) {
		Hautaccord.work(() -> {
			for (BlockPos at : Hautaccord.spots("veille_lampe_" + house + "_")) {
				boolean hangs = !level.getBlockState(at.above()).isAir();
				if (on ? level.getBlockState(at).isAir() : level.getBlockState(at).is(Blocks.SOUL_LANTERN)) {
					level.setBlock(at, on ? Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hangs) : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
				if (on) {
					level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.getX() + 0.5, at.getY() + 0.4, at.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.01);
				}
			}
		});
	}

	/** De 1 (il la regarde en face) à -1 (il lui tourne le dos), sans compter la hauteur. */
	public static double facing(Vec3 eye, Vec3 look, Vec3 chair) {
		Vec3 to = new Vec3(chair.x - eye.x, 0, chair.z - eye.z);
		Vec3 flat = new Vec3(look.x, 0, look.z);
		return to.lengthSqr() < 1.0E-4 || flat.lengthSqr() < 1.0E-4 ? 0 : flat.normalize().dot(to.normalize());
	}

	private static void look(ServerLevel level) {
		if (!level.isLoaded(table())) {
			return;
		}
		boolean last = seated() == CHAIRS - 1;
		for (ServerPlayer p : List.copyOf(level.players())) {
			int i = playing(p) ? nearest(p, last) : -1;
			if (i < 0) {
				continue;
			}
			Vec3 at = Vec3.atBottomCenterOf(chair(i));
			double face = facing(p.position(), p.getLookAngle(), at);
			if (face > 0.3 && WAIT[i] > 0) {
				WAIT[i] = 0;
				say(p, "early", ChatFormatting.GRAY);
				level.playSound(null, chair(i), WorldCreature.block(SoundEvents.SNOW.stepSound()), SoundSource.BLOCKS, 1, 1.4F);
				level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.8, at.z, 14, 0.3, 0.4, 0.3, 0.05);
			} else if (face < -0.2) {
				wait(level, p, i, at);
				if (farewell >= 0) {
					return;
				}
			} else if (WAIT[i] == 0) {
				say(p, "turn", ChatFormatting.GRAY);
			}
		}
	}

	/** La chaise encore vide la plus proche de ce joueur, ou -1. Celle de la table attend que les autres soient prises. */
	private static int nearest(ServerPlayer p, boolean last) {
		int best = -1;
		double least = NEAR;
		for (int i = last ? CHAIRS - 1 : 0; i < (last ? CHAIRS : CHAIRS - 1); i++) {
			double d = Vec3.atBottomCenterOf(chair(i)).distanceTo(p.position());
			if (!SEATED[i] && d < least) {
				least = d;
				best = i;
			}
		}
		return best;
	}

	private static void wait(ServerLevel level, ServerPlayer p, int i, Vec3 at) {
		int t = ++WAIT[i];
		if (t == 1 || t == 4) { // des pas dans la neige, qui viennent de la porte
			level.playSound(null, chair(i), WorldCreature.block(SoundEvents.SNOW.stepSound()), SoundSource.BLOCKS, 1, t == 1 ? 0.7F : 0.8F);
			if (t == 1) {
				say(p, "steps", ChatFormatting.GRAY);
			}
		} else if (t == 8) {
			level.playSound(null, chair(i), WorldCreature.block(SoundEvents.WOOD.placeSound()), SoundSource.BLOCKS, 0.8F, 0.6F);
			p.sendOverlayMessage(Component.translatable("message.arcanum.vigil.chair." + i).withStyle(ChatFormatting.AQUA));
		} else if (t >= PATIENCE) {
			SEATED[i] = true;
			if (i < CHAIRS - 1) {
				lamps(level, i, true);
			}
			level.playSound(null, chair(i), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.4F, 0.7F + 0.1F * seated());
			if (seated() == CHAIRS) {
				gather(level);
			} else {
				near(level, seated() == CHAIRS - 1 ? "last" : "seated", ChatFormatting.AQUA);
			}
		}
		if (t > 4) {
			level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.9, at.z, 2, 0.2, 0.3, 0.2, 0.01);
		}
	}

	/** Tous sont là : on peut se retourner. */
	private static void gather(ServerLevel level) {
		farewell = 0;
		lit = false;
		for (int i = 0; i < CHAIRS; i++) {
			show(level, i);
		}
		near(level, "all", ChatFormatting.WHITE);
		level.playSound(null, table(), SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.4F, 0.7F);
	}

	/** Une silhouette assise : une peau pâle, à demi transparente, et un contour clair. */
	private static void show(ServerLevel level, int i) {
		BlockPos at = chair(i);
		float yaw = Hautaccord.yaw("veille_chaise_" + i);
		Display.BlockDisplay seat = EntityTypes.BLOCK_DISPLAY.create(level, EntitySpawnReason.EVENT);
		CompoundTag tag = new CompoundTag();
		CompoundTag profile = new CompoundTag();
		profile.putString("texture", Arcanum.id("entity/npc/veille_" + i).toString());
		profile.putString("model", "wide");
		tag.put("profile", profile);
		tag.putBoolean("immovable", true);
		tag.putBoolean("hide_description", true);
		tag.putBoolean("Invulnerable", true);
		tag.putBoolean("Silent", true);
		Entity e0 = EntityType.loadEntityRecursive(EntityTypes.MANNEQUIN, tag, level, EntitySpawnReason.EVENT, x -> x);
		if (seat == null || !(e0 instanceof Mannequin who)) {
			return;
		}
		double scale = i == 4 ? 0.55 : 1; // la cinquième chaise est celle d'un enfant
		seat.snapTo(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, yaw, 0);
		who.snapTo(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, yaw, 0);
		who.setYHeadRot(yaw);
		who.setYBodyRot(yaw);
		who.getAttribute(Attributes.SCALE).setBaseValue(scale);
		who.setGlowingTag(true);
		who.setNoGravity(true);
		for (Entity e : List.of(seat, who)) {
			e.addTag(TAG);
			SHOWN.add(e);
			level.addFreshEntity(e);
		}
		who.startRiding(seat, true, false);
	}

	/** Ils restent un moment, puis s'en vont l'un après l'autre. Les lanternes, elles, restent. */
	private static void leave(ServerLevel level) {
		int t = farewell++;
		if (t == 60) {
			for (ServerPlayer p : List.copyOf(level.players())) {
				if (p.distanceToSqr(Vec3.atCenterOf(table())) < LANE * LANE) {
					Quests.event(p, QuestStep.VIGIL);
				}
			}
		}
		if (t < STAY || (t - STAY) % 12 != 0) {
			return;
		}
		int i = (t - STAY) / 12;
		if (i >= CHAIRS) {
			forget();
			return;
		}
		BlockPos at = chair(i);
		if (SHOWN.size() >= 2) {
			SHOWN.removeFirst().discard();
			SHOWN.removeFirst().discard();
		}
		level.sendParticles(ParticleTypes.SOUL, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 10, 0.2, 0.4, 0.2, 0.02);
		level.playSound(null, at, WorldCreature.block(SoundEvents.SNOW.stepSound()), SoundSource.BLOCKS, 1, 0.8F);
		if (i == CHAIRS - 1) {
			near(level, "gone", ChatFormatting.AQUA);
		}
	}

	private static void near(ServerLevel level, String key, ChatFormatting color) {
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(Vec3.atCenterOf(table())) < LANE * LANE) {
				say(p, key, color);
			}
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.vigil." + key).withStyle(color));
	}

	/** Combien de chaises sont prises. Pour les essais aussi. */
	public static int seated() {
		int n = 0;
		for (boolean s : SEATED) {
			n += s ? 1 : 0;
		}
		return n;
	}

	/** Combien de silhouettes on voit. Pour les essais. */
	public static int shown() {
		return SHOWN.size() / 2;
	}
}
