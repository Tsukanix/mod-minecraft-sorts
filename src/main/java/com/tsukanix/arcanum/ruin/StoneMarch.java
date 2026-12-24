package com.tsukanix.arcanum.ruin;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spells;
import com.tsukanix.arcanum.summon.Summon;
import com.tsukanix.arcanum.summon.SummonPose;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * La dernière rue des Rois-maçons. Cinq rangs de soldats, un seul ordre. Le tambour prévient, puis bat trois fois : trois pas en avant, et
 * tout ce qui est devant un bouclier est renversé. Quand il se tait, ils reviennent, et l'on passe entre les rangs.
 */
public final class StoneMarch {
	/** Soldats de chaque rang, du plus proche de Hautaccord au donjon : vus d'en haut, ils dessinent une flèche. */
	static final int[] RANKS = {3, 5, 7, 7, 7};
	/** Place du premier rang, vers Hautaccord depuis le centre (tools/hautaccord/macons.js), et distance entre deux rangs. */
	static final double FIRST = 80;
	static final double GAP = 13;
	private static final double FILE = 3;
	/** Silence, puis annonce, puis trois battements. */
	private static final int QUIET = 76;
	private static final int WARN = 30;
	private static final int BEAT = 16;
	static final int CYCLE = QUIET + WARN + 3 * BEAT;
	private static final double STEP = 1.4;
	private static final float DAMAGE = 7;
	private static final double SEEN = 150;
	private static final int STONE = 0xCFC7B4;

	private static final List<Summon> MEN = new ArrayList<>();
	private static int clock;

	private StoneMarch() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Ruin r = Ruin.MACONS;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			ServerLevel level = server.overworld();
			boolean near = level.players().stream().anyMatch(p -> Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < SEEN);
			if (!near) {
				leave();
				return;
			}
			march(level, r);
			BlockPos top = r.spot("sommet");
			if (server.getTickCount() % 20 == 0) {
				for (ServerPlayer p : List.copyOf(level.players())) {
					if (Math.abs(p.getY() - top.getY()) < 3 && Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < 16) {
						Quests.reached(p, QuestStep.ORDER);
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> MEN.clear());
	}

	private static void leave() {
		MEN.forEach(Summon::discard);
		MEN.clear();
		clock = 0;
	}

	/** Vers Hautaccord. */
	private static Vec3 ahead(Ruin r) {
		return new Vec3(-r.x(), 0, -r.z()).normalize();
	}

	private static float yaw(Vec3 way) {
		return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
	}

	/** Place d'un soldat : {@code gone} blocs devant son rang. */
	private static Vec3 place(Ruin r, int rank, int file, double gone) {
		Vec3 way = ahead(r);
		double i = FIRST - rank * GAP + gone;
		double j = (file - (RANKS[rank] - 1) / 2.0) * FILE;
		return new Vec3(r.x() + 0.5 + way.x * i - way.z * j, r.spot("entree").getY(), r.z() + 0.5 + way.z * i + way.x * j);
	}

	/** De combien ils ont avancé à cet instant du cycle. */
	static double gone(int t) {
		if (t < QUIET) {
			return 3 * STEP * Math.max(0, 1 - t / 50.0); // personne ne leur a dit de s'arrêter là : ils reculent et recommencent
		}
		int beat = t - QUIET - WARN;
		return beat < 0 ? 0 : (beat / BEAT + Math.min(1, beat % BEAT / 5.0)) * STEP;
	}

	private static void march(ServerLevel level, Ruin r) {
		Vec3 way = ahead(r);
		float yaw = yaw(way);
		if (MEN.isEmpty() || MEN.getFirst().isRemoved()) {
			leave();
			if (!level.isPositionEntityTicking(BlockPos.containing(place(r, 0, 0, 0))) || !level.isPositionEntityTicking(BlockPos.containing(place(r, RANKS.length - 1, 0, 0)))) {
				return; // la rue n'est pas encore là
			}
			for (int k = 0; k < RANKS.length; k++) {
				for (int f = 0; f < RANKS[k]; f++) {
					Summon man = new Summon(Summon.SOLDIER, level).statue(1.35, f == RANKS[k] / 2 ? 1 : 0, STONE, (k * 7 + f * 3) % 5);
					man.shield(0.5F);
					man.setPos(place(r, k, f, 0));
					man.face(yaw, 0);
					man.gesture(SummonPose.STAND, 20);
					level.addFreshEntity(man);
					MEN.add(man);
				}
			}
		}
		int t = clock++ % CYCLE;
		int beat = t - QUIET - WARN;
		boolean step = beat >= 0 && beat % BEAT == 0;
		int n = 0;
		for (int k = 0; k < RANKS.length; k++) {
			for (int f = 0; f < RANKS[k]; f++) {
				Summon man = MEN.get(n++);
				man.tend();
				man.setPos(place(r, k, f, gone(t)));
				if (t == 0 || step) {
					man.gesture(SummonPose.MARCH, 20);
				} else if (t == 50) {
					man.gesture(SummonPose.STAND, 20);
				} else if (t == QUIET) {
					man.gesture(SummonPose.LANCES, WARN);
				}
			}
			Vec3 mid = place(r, k, RANKS[k] / 2, 0);
			double half = RANKS[k] * FILE / 2;
			if (t == QUIET) {
				Danger.lane(level, mid.add(way.scale(-1.2)), 3 * STEP + 2.6, half * 2, yaw, WARN, null);
			}
			if (t == QUIET || t == QUIET + 10 || t == QUIET + 20 || step) {
				level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.HOSTILE, 2.2F, step ? 0.5F : 0.8F);
			}
			if (step) {
				Vec3 at = place(r, k, RANKS[k] / 2, gone(t));
				own(level, at, "stone_cohort.step", 1.6F, 0.9F + k * 0.03F);
				level.sendParticles(SoftParticles.CLOUD, at.x, at.y + 0.1, at.z, 12, half * Math.abs(way.z) + 0.5, 0.05, half * Math.abs(way.x) + 0.5, 0.02);
			}
			if (beat >= 0 && beat % BEAT < 6) {
				sweep(level, place(r, k, RANKS[k] / 2, gone(t)), way, half);
			}
		}
	}

	/** Tout ce qui est devant les boucliers est renversé dans le sens de la marche. */
	private static void sweep(ServerLevel level, Vec3 rank, Vec3 way, double half) {
		for (ServerPlayer p : List.copyOf(level.players())) {
			Vec3 to = p.position().subtract(rank);
			double i = to.x * way.x + to.z * way.z;
			double j = to.z * way.x - to.x * way.z;
			if (!p.isCreative() && !p.isSpectator() && i > -0.7 && i < 1.5 && Math.abs(j) < half + 0.3 && Math.abs(to.y) < 2.4 && p.hurtServer(level, level.damageSources().generic(), DAMAGE)) {
				p.push(way.x * 0.7, 0.35, way.z * 0.7);
				p.needsSync = true;
				own(level, p.position(), "stone_cohort.shield", 1.2F, 0.8F);
			}
		}
	}

	/** Un son du sort, celui qu'on entendra en le lançant soi-même. */
	private static void own(ServerLevel level, Vec3 at, String name, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, SoundEvent.createVariableRangeEvent(Arcanum.id(name)), SoundSource.HOSTILE, volume, pitch);
	}

	/** Soldats debout, pour les tests. */
	public static int standing() {
		return (int) MEN.stream().filter(m -> !m.isRemoved()).count();
	}

	/** Le coffre et le livre des ordres. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.MACONS;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		if (pos.equals(r.spot("coffre"))) {
			if (hand == InteractionHand.MAIN_HAND) {
				Ruins.open(p, r, Spells.STONE_COHORT, new ItemStack(WorldOre.WATCHSTONE.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (hand == InteractionHand.MAIN_HAND) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.macons"), Component.translatable("book.arcanum.macons.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
