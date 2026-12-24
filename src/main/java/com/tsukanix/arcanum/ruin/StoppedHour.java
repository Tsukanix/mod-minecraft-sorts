package com.tsukanix.arcanum.ruin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.math.Transformation;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spells;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Le bourg des Horlogers. Le temps y est arrêté : on marche sur des pierres qui n'ont pas fini de tomber. Trois tic-tac préviennent, puis il
 * repart une seconde. Qui ne bouge pas est arrêté avec le reste et ne risque rien ; qui marche à ce moment-là tombe avec les pierres, et se
 * retrouve au dernier palier. Tomber de l'escalier est sans danger : ici, une chute n'arrive jamais tout à fait en bas.
 */
public final class StoppedHour {
	/** On marche, on est prévenu, tout tombe un peu. */
	static final int STILL = 110;
	static final int WARN = 36;
	static final int RUN = 20;
	static final int CYCLE = STILL + WARN + RUN;
	/** Le temps de s'arrêter, au début de la seconde. */
	private static final int GRACE = 4;
	/** Au-delà de ce déplacement pendant la seconde, on tombe avec elle. */
	static final double SLIP = 0.45;
	/** Rayon où les pierres de l'escalier sont suspendues (tools/hautaccord/horlogers.js). */
	private static final double STAIRS = 21;
	private static final double LANDING = 3.2;
	private static final double DROP = 1.6;
	private static final float DAMAGE = 4;
	private static final double SEEN = 60;
	private static final String TAG = "arcanum.stopped";
	private static final BlockState[] KINDS = {Blocks.DEEPSLATE_BRICKS.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.DEEPSLATE_TILES.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState()};

	private static int clock;
	private static int landings = -1;
	/** Le dernier palier de chacun, et où il était quand la seconde a commencé. */
	private static final Map<UUID, Integer> REST = new HashMap<>();
	private static final Map<UUID, Vec3> HELD = new HashMap<>();
	private static final List<Display.BlockDisplay> STONES = new ArrayList<>();
	private static final List<Entity> STRAYS = new ArrayList<>();

	private StoppedHour() {
	}

	static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.entityTags().contains(TAG) && !STONES.contains(entity)) {
				STRAYS.add(entity); // reste d'un arrêt brutal
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!STRAYS.isEmpty()) {
				STRAYS.forEach(Entity::discard);
				STRAYS.clear();
			}
			Ruin r = Ruin.HORLOGERS;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			ServerLevel level = server.overworld();
			if (level.players().stream().noneMatch(p -> far(r, p) < SEEN)) {
				if (clock > 0) {
					forget();
				}
				return;
			}
			beat(level, r, clock++ % CYCLE);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			forget();
			landings = -1;
		});
	}

	private static void forget() {
		STONES.forEach(Entity::discard);
		STONES.clear();
		REST.clear();
		HELD.clear();
		clock = 0;
	}

	private static double far(Ruin r, ServerPlayer p) {
		return Math.hypot(p.getX() - r.x() - 0.5, p.getZ() - r.z() - 0.5);
	}

	/** Le temps coule-t-il à cet instant du cycle ? */
	static boolean runs(int t) {
		return t >= STILL + WARN;
	}

	/** De combien les pierres sont descendues : une seconde de chute, puis elles remontent sans qu'on y pense. */
	private static void beat(ServerLevel level, Ruin r, int t) {
		BlockPos top = r.spot("sommet");
		int floor = r.spot("entree").getY();
		Vec3 mid = new Vec3(r.x() + 0.5, 0, r.z() + 0.5);
		if (STONES.isEmpty() && level.isPositionEntityTicking(top)) {
			hang(level, r);
		}
		boolean tick = t >= STILL && t < STILL + WARN && (t - STILL) % 12 == 0;
		if (t == 0) {
			fall(0, STILL - 20);
		} else if (t == STILL + WARN) {
			fall(-DROP, RUN);
		}
		for (ServerPlayer p : List.copyOf(level.players())) {
			double far = far(r, p);
			if (far > SEEN || p.isSpectator()) {
				continue;
			}
			if (tick) {
				own(level, p, "slow_hour.tick", 1.4F, (t - STILL) / 12 % 2 == 0 ? 1.1F : 0.9F);
			} else if (t == STILL + WARN) {
				own(level, p, "slow_hour.spring", 1.2F, 0.9F);
			} else if (t == 0) {
				own(level, p, "slow_hour.stop", 0.8F, 1);
			}
			if (t % 20 == 0 && far < 12 && Math.abs(p.getY() - top.getY()) < 3) {
				Quests.reached(p, QuestStep.SLOW_TOWN);
			}
			boolean room = far < 10 && p.getY() > top.getY() - 1;
			if (room && t == STILL + WARN && Vec3.atCenterOf(r.spot("bougie")).distanceTo(p.position()) < 5) {
				say(p, "tomorrow", ChatFormatting.WHITE); // ce qu'elle disait quand le temps coulait encore
			}
			if (room || far > STAIRS || p.getY() < floor + 1.4 || p.isCreative()) {
				HELD.remove(p.getUUID());
				continue;
			}
			if (p.fallDistance > 2 && !p.hasEffect(MobEffects.SLOW_FALLING)) {
				p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
			}
			int near = near(r, p);
			if (near >= 0) {
				REST.put(p.getUUID(), near);
			}
			if (tick) {
				say(p, t == STILL ? "tick" : t == STILL + 12 ? "tock" : "still", ChatFormatting.GOLD);
			} else if (t == STILL + WARN + GRACE) {
				HELD.put(p.getUUID(), p.position());
			} else if (t > STILL + WARN + GRACE && slipped(HELD.get(p.getUUID()), p.position())) {
				HELD.remove(p.getUUID());
				drop(level, r, p);
			}
		}
		if (t == CYCLE - 1) {
			HELD.clear();
		}
		if (runs(t) && t % 4 == 0) { // une seconde de vraie neige
			level.sendParticles(ParticleTypes.SNOWFLAKE, mid.x, floor + 24, mid.z, 90, 13, 12, 13, 0.02);
		}
	}

	/** A-t-il bougé depuis que la seconde a commencé ? */
	static boolean slipped(Vec3 held, Vec3 now) {
		return held != null && held.distanceTo(now) > SLIP;
	}

	private static int near(Ruin r, ServerPlayer p) {
		if (landings < 0) {
			landings = r.count("palier_");
		}
		for (int i = 0; i < landings; i++) {
			if (Vec3.atBottomCenterOf(r.spot("palier_" + i)).distanceTo(p.position()) < LANDING) {
				return i;
			}
		}
		return -1;
	}

	/** Il est tombé avec la seconde ; quand elle s'arrête, il est au dernier palier. */
	private static void drop(ServerLevel level, Ruin r, ServerPlayer p) {
		Vec3 back = Vec3.atBottomCenterOf(r.spot("palier_" + REST.getOrDefault(p.getUUID(), 0)));
		level.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 0.8, p.getZ(), 20, 0.3, 0.6, 0.3, 0.03);
		p.fallDistance = 0;
		p.teleportTo(back.x, back.y + 0.1, back.z);
		p.setDeltaMovement(Vec3.ZERO);
		p.needsSync = true;
		if (p.getHealth() > DAMAGE + 1) { // la seconde le bouscule, elle ne le tue pas
			p.hurtServer(level, level.damageSources().generic(), DAMAGE);
		}
		say(p, "slip", ChatFormatting.GRAY);
	}

	/** Les pierres et les flocons qu'on voit bouger, autour de l'escalier. */
	private static void hang(ServerLevel level, Ruin r) {
		int n = r.count("pierre_");
		for (int i = 0; i < n; i++) {
			Vec3 at = Vec3.atCenterOf(r.spot("pierre_" + i));
			Display.BlockDisplay d = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
			d.setBlockState(KINDS[i % KINDS.length]);
			d.setTransformation(pose(i, 0));
			d.setViewRange(1);
			d.addTag(TAG);
			d.setPos(at);
			STONES.add(d); // avant l'ajout : ENTITY_LOAD est aussi appelé pour une entité neuve
			level.addFreshEntity(d);
		}
	}

	private static Transformation pose(int i, double y) {
		float size = i % 2 == 1 ? 0.14F : 0.45F + i % 5 * 0.12F;
		Quaternionf lean = new Quaternionf().rotationXYZ(i * 0.7F, i * 1.3F, (float) (i * 0.4F + y * 0.3));
		return new Transformation(new Vector3f(0, (float) (i % 2 == 1 ? y * 0.6 : y), 0), lean, new Vector3f(size), new Quaternionf());
	}

	private static void fall(double y, int ticks) {
		for (int i = 0; i < STONES.size(); i++) {
			Display.BlockDisplay d = STONES.get(i);
			d.setTransformationInterpolationDelay(0);
			d.setTransformationInterpolationDuration(ticks);
			d.setTransformation(pose(i, y));
		}
	}

	private static void own(ServerLevel level, ServerPlayer p, String name, float volume, float pitch) {
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(Holder.direct(SoundEvent.createVariableRangeEvent(Arcanum.id(name))), SoundSource.HOSTILE, p.getX(), p.getY(), p.getZ(), volume, pitch, level.getRandom().nextLong()));
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.hour." + key).withStyle(color));
	}

	/** Pierres en l'air, pour les essais. */
	public static int hanging() {
		return (int) STONES.stream().filter(d -> !d.isRemoved()).count();
	}

	/** Où en est le cycle, pour les essais. */
	public static int clock() {
		return clock % CYCLE;
	}

	/** Le coffre et le dernier registre. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.HORLOGERS;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (pos.equals(r.spot("coffre"))) {
			if (main) {
				Ruins.open(p, r, Spells.SLOW_HOUR, new ItemStack(WorldOre.VIGIL_TEAR.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (main) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.horlogers"), Component.translatable("book.arcanum.horlogers.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return pos.equals(r.spot("bougie")) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS; // on ne la souffle pas
	}
}
