package com.tsukanix.arcanum.ruin;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.Beam;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spells;

import org.jspecify.annotations.Nullable;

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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Le rayon des Vigies. La tour tire par les quatre trous, d'un trait mince. Puis le miroir, tout au bout, rend le coup : plus large et plus fort.
 * C'est ce second rayon qui a tué la ville. Il faut le laisser revenir avant de passer.
 */
public final class ReturnedRay {
	/** Calme pour passer ; la visée ; l'aller ; le silence où l'on croit que c'est fini ; le retour. */
	private static final int QUIET = 130;
	private static final int AIM = 50;
	private static final int SHOT = 12;
	private static final int GAP = 34;
	private static final int BACK = 16;
	static final int CYCLE = QUIET + AIM + SHOT + GAP + BACK;
	static final int FIRE = QUIET + AIM;
	static final int RETURN = FIRE + SHOT + GAP;
	private static final double HEIGHT = 4;
	private static final double THIN = 1.7;
	private static final double WIDE = 3.4;
	private static final float SHOT_DAMAGE = 5;
	private static final float BACK_DAMAGE = 9;
	private static final double SEEN = 120;

	private static int clock;
	private static @Nullable FxScope scope;
	private static final List<Beam> RAY = new ArrayList<>();
	private static final Set<UUID> BURNT = new HashSet<>();

	private ReturnedRay() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Ruin r = Ruin.VIGIES;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			ServerLevel level = server.overworld();
			if (level.players().stream().noneMatch(p -> Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < SEEN)) {
				calm();
				clock = 0;
				return;
			}
			turn(level, r, clock++ % CYCLE);
			if (server.getTickCount() % 20 == 0) {
				BlockPos top = r.spot("sommet");
				for (ServerPlayer p : List.copyOf(level.players())) {
					if (Math.abs(p.getY() - top.getY()) < 3 && Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < 12) {
						Quests.reached(p, QuestStep.VIGIES);
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			scope = null;
			RAY.clear();
			BURNT.clear();
			clock = 0;
		});
	}

	private static void calm() {
		if (scope != null) {
			scope.close();
			scope = null;
		}
		RAY.clear();
		BURNT.clear();
	}

	private static Vec3 middle(Ruin r, String name) {
		return Vec3.atBottomCenterOf(r.spot(name)).add(0, HEIGHT, 0);
	}

	private static void turn(ServerLevel level, Ruin r, int t) {
		if (t == 0) {
			calm();
		}
		if (t < QUIET) {
			return;
		}
		Vec3 eye = middle(r, "oeil");
		Vec3 glass = middle(r, "miroir");
		if (t < FIRE) {
			aim(level, r, eye, glass, t - QUIET);
			return;
		}
		if (t < FIRE + SHOT) {
			if (t == FIRE) {
				fire(level, eye, glass, 0.5F, 0xFFF3B0, 1.3F);
				say(level, eye, glass, "fired", ChatFormatting.GOLD);
			}
			burn(level, eye, glass, THIN, SHOT_DAMAGE);
			fade(t == FIRE + 5);
			return;
		}
		if (t < RETURN) {
			if (t == FIRE + SHOT) { // tout au bout, le miroir garde le coup
				BURNT.clear();
				danger(level, eye, glass, WIDE * 2, GAP);
				own(level, glass, SoundEvents.BEACON_POWER_SELECT, 5, 0.5F);
				say(level, eye, glass, "returns", ChatFormatting.RED);
			}
			level.sendParticles(ParticleTypes.END_ROD, glass.x, glass.y, glass.z, 6, 1.5, 3, 1.5, 0.05);
			return;
		}
		if (t == RETURN) {
			fire(level, glass, eye, 2.6F, 0xFF9A2E, 0.6F);
		}
		burn(level, eye, glass, WIDE, BACK_DAMAGE);
		fade(t == RETURN + 9);
	}

	private static void fade(boolean now) {
		if (now) {
			RAY.forEach(b -> b.fadeOut(6));
			RAY.clear();
		}
	}

	/** La tour vise : l'œil s'allume, puis chaque trou l'un après l'autre, et la ligne se teinte. */
	private static void aim(ServerLevel level, Ruin r, Vec3 eye, Vec3 glass, int t) {
		if (t == 0) {
			danger(level, eye, glass, THIN * 2, AIM);
			own(level, eye, SoundEvents.BEACON_ACTIVATE, 5, 1.4F);
			say(level, eye, glass, "aims", ChatFormatting.YELLOW);
		}
		if (t % 10 == 0) {
			int n = t / 10 - 1;
			Vec3 at = n < 0 ? eye : middle(r, "trou_" + Math.max(0, 3 - n));
			level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 30, 0.4, 2.2, 2.2, 0.03);
			own(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 3, 0.8F + t * 0.015F);
		}
	}

	private static void danger(ServerLevel level, Vec3 eye, Vec3 glass, double width, int ticks) {
		Vec3 way = glass.subtract(eye);
		Danger.lane(level, eye.subtract(0, HEIGHT, 0), way.length(), width, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), ticks, null);
	}

	private static void fire(ServerLevel level, Vec3 from, Vec3 to, float thick, int glow, float pitch) {
		if (scope == null) {
			scope = new FxScope(level, null);
		}
		RAY.add(scope.beam(Blocks.CONCRETE.white().defaultBlockState(), from, to, 0.1F, -1).setThickness(thick * 0.55F));
		RAY.add(scope.beam((thick > 1 ? Blocks.CONCRETE.white() : Blocks.STAINED_GLASS.yellow()).defaultBlockState(), from, to, 0.1F, -1).setThickness(thick * (thick > 1 ? 0.75F : 1.6F)));
		if (thick > 1) { // le cœur blanc dépasse aux deux bouts, la gaine dorée l’entoure
			RAY.add(scope.beam(Blocks.STAINED_GLASS.yellow().defaultBlockState(), from, to, 0.2F, -1).setThickness(thick * 1.25F));
		}
		own(level, from, SoundEvents.LIGHTNING_BOLT_IMPACT, 5, pitch);
		own(level, to, SoundEvents.BEACON_DEACTIVATE, 4, pitch);
		own(level, from.lerp(to, 0.5), thick > 1 ? SoundEvents.WARDEN_SONIC_BOOM : SoundEvents.TRIDENT_THUNDER.value(), 3, pitch);
		for (int i = 0; i <= 24; i++) {
			Vec3 at = from.lerp(to, i / 24.0);
			level.sendParticles(ParticleTypes.FLAME, at.x, at.y - HEIGHT + 0.3, at.z, thick > 1 ? 10 : 3, 1, 0.1, 1, 0.03);
		}
	}

	/** Une seule brûlure par trait. Derrière un mur, à l'écart du trou, on est à l'ombre. */
	private static void burn(ServerLevel level, Vec3 eye, Vec3 glass, double half, float damage) {
		Vec3 way = glass.subtract(eye).normalize();
		double length = glass.distanceTo(eye);
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (p.isCreative() || p.isSpectator() || BURNT.contains(p.getUUID())) {
				continue;
			}
			Vec3 to = p.position().subtract(eye);
			double along = to.x * way.x + to.z * way.z;
			if (along < 0 || along > length || Math.abs(to.z * way.x - to.x * way.z) > half || to.y > half || to.y < -HEIGHT - 1) {
				continue;
			}
			BURNT.add(p.getUUID());
			if (p.getHealth() > damage + 3) { // il brûle, il ne tue pas
				p.hurtServer(level, level.damageSources().inFire(), damage);
				p.igniteForSeconds(2);
			}
			own(level, p.position(), SoundEvents.FIRECHARGE_USE, 1, 0.8F);
		}
	}

	private static void say(ServerLevel level, Vec3 eye, Vec3 glass, String key, ChatFormatting color) {
		Vec3 mid = eye.lerp(glass, 0.5);
		for (ServerPlayer p : level.players()) {
			if (Math.hypot(p.getX() - mid.x, p.getZ() - mid.z) < 50) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.vigies." + key).withStyle(color));
			}
		}
	}

	private static void own(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
	}

	/** Le coffre, le registre du guet, et la longue-vue tournée du mauvais côté. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.VIGIES;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (pos.equals(r.spot("coffre"))) {
			if (main) {
				Ruins.open(p, r, Spells.SUNPIERCER, new ItemStack(WorldOre.NOON_GLASS.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (main) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.vigies"), Component.translatable("book.arcanum.vigies.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("perchoir"))) {
			if (main) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.vigies.glass").withStyle(ChatFormatting.GRAY));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
