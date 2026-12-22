package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.tsukanix.arcanum.arena.SandTemplePlan;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.BossStage;
import com.tsukanix.arcanum.raid.PointsStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidDef;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.raid.RaidScore;
import com.tsukanix.arcanum.raid.RaidStage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Le raid du Temple : tenir les dalles sous les pièges, remettre trois miroirs en ordre, vaincre la bête de sable, puis Nadir Sol. */
public final class WardenRaid {
	static final int SUN = 0xFFE08A;

	public static final RaidDef DEF = new RaidDef("sand_temple",
		raid -> List.of(
			new PointsStage(raid, "raid.arcanum.warden.slabs", MagmaRaid.feet(SandTemplePlan.SLABS), 20 * 5, 20 * 16, WardenRaid::wave, WardenRaid::idol),
			new MirrorStage(raid),
			new BossStage(raid, Component.translatable("raid.arcanum.creature.sand_beast"), null,
				r -> r.spawn("sand_beast", MagmaRaid.center(r), 700, true, 2, BeastBrain::new))),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.warden"), Component.translatable("raid.arcanum.warden.last"),
			r -> r.spawn("thousand_eyed", MagmaRaid.center(r), 3800, true, WardenBrain.SIZE, WardenBrain::new)),
		WardenRaid::wave, "zenith_column,stolen_sun", RaidScore.Tracks.of("sand_temple", 9, 3));

	private WardenRaid() {
	}

	static void wave(Raid raid, int wave) {
		SiegeRaid.wave(raid, wave, "sand_watcher");
	}

	/** L'idole qui commande les pièges : posée au début des dalles, elle se tait quand toutes sont tenues. */
	private static void idol(Raid raid, int done) {
		if (done == 0) {
			raid.tell(Component.translatable("raid.arcanum.warden.traps").withStyle(ChatFormatting.YELLOW));
			raid.spawn("trap_idol", MagmaRaid.center(raid), 100, true, 1.8, IdolBrain::new);
		} else if (done >= SandTemplePlan.SLABS.size()) {
			raid.creatures().stream().filter(c -> c.model().equals("trap_idol")).toList().forEach(RaidCreature::discard);
		}
	}

	/** Des fléchettes en bandes et des dalles qui s'enfoncent, sous chaque joueur, toujours annoncées. */
	private static final class IdolBrain extends RaidBrain {
		private static final int EVERY = 48;
		private static final int WARN = 24;

		IdolBrain(RaidCreature body, Raid raid) {
			super(body, raid);
			body.untouchable(true);
		}

		@Override
		protected void idle() {
			if (age % EVERY != 0) {
				return;
			}
			body.gesture(RaidPose.CALL, WARN);
			boolean darts = age / EVERY % 2 == 0;
			for (ServerPlayer p : raid.standing()) {
				Vec3 at = new Vec3(p.getX(), Mth.floor(p.getY()), p.getZ());
				if (!darts) {
					drop(at, 2.6, 8, WARN, b -> {
						level.playSound(null, b.x, b.y, b.z, SoundEvents.PISTON_EXTEND, SoundSource.HOSTILE, 1.4F, 0.6F);
						ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, SUN, 1.6F), b.add(0, 0.3, 0), new Vec3(0, 1, 0), 2.4, 26, 0);
					});
					continue;
				}
				float yaw = body.getRandom().nextInt(4) * 45;
				Vec3 dir = Vec3.directionFromRotation(0, yaw);
				Vec3 from = at.subtract(dir.scale(12));
				Danger.lane(level, from, 24, 2.2, yaw, WARN, body);
				later(WARN, () -> {
					level.playSound(null, at.x, at.y, at.z, SoundEvents.DISPENSER_LAUNCH.value(), SoundSource.HOSTILE, 1.6F, 0.8F);
					ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, SUN, 1.2F), from.add(0, 1.1, 0), from.add(dir.scale(24)).add(0, 1.1, 0), 0.5);
					for (ServerPlayer q : raid.standing()) {
						Vec3 rel = q.position().subtract(from);
						double along = rel.x * dir.x + rel.z * dir.z;
						if (along > 0 && along < 24 && Math.abs(rel.x * dir.z - rel.z * dir.x) < 1.4 && Math.abs(rel.y) < 2.5) {
							raid.hit(body, q, 7, dir, 0.4);
						}
					}
				});
			}
		}
	}

	/** Trois miroirs à tourner : chaque coup les fait pivoter d'un cran, et le rayon doit suivre le chemin jusqu'au cœur de la cour. */
	public static final class MirrorStage extends RaidStage {
		private static final int EVERY = 20 * 18;

		private final List<RaidCreature> mirrors = new ArrayList<>();
		private int wave;
		private int hold;

		/** Un miroir : le coup ne le blesse pas, il le tourne. */
		private static final class Mirror extends RaidBrain {
			private int turn;
			private int next;

			Mirror(RaidCreature body, Raid raid) {
				super(body, raid);
				turn = body.getRandom().nextInt(8);
			}

			@Override
			public float taken(Vec3 from) {
				if (age >= next) {
					next = age + 8;
					turn = (turn + 1) % 8;
					sound(SoundEvents.GRINDSTONE_USE, 1.2F, 1.4F);
				}
				return 0;
			}

			@Override
			protected void always() {
				body.launch(Vec3.ZERO);
				face(turn * 45);
			}

			@Override
			protected void idle() {
			}
		}

		MirrorStage(Raid raid) {
			super(raid);
		}

		@Override
		public Component title() {
			return Component.translatable("raid.arcanum.warden.mirrors", lit(), mirrors.size());
		}

		@Override
		public void start() {
			clear();
			for (int i = 1; i <= 3; i++) {
				RaidCreature c = raid.spawn("sun_mirror", Vec3.atBottomCenterOf(SandTemplePlan.LIGHT.get(i)), 100, true, 1.5, Mirror::new);
				if (c != null) {
					c.form(1);
					if (c.brain() instanceof Mirror m && m.turn == wanted(i)) {
						m.turn = (m.turn + 3) % 8; // jamais déjà en place
					}
					mirrors.add(c);
				}
			}
			raid.tell(Component.translatable("raid.arcanum.warden.turn").withStyle(ChatFormatting.YELLOW));
		}

		private static int wanted(int i) {
			Vec3 d = Vec3.atLowerCornerOf(SandTemplePlan.LIGHT.get(i + 1)).subtract(Vec3.atLowerCornerOf(SandTemplePlan.LIGHT.get(i)));
			return Math.floorMod(Math.round((float) Math.toDegrees(Math.atan2(-d.x, d.z)) / 45), 8);
		}

		/** Miroirs de suite dans le bon sens. */
		private int lit() {
			int n = 0;
			while (n < mirrors.size() && mirrors.get(n).brain() instanceof Mirror m && m.turn == wanted(n + 1)) {
				n++;
			}
			return n;
		}

		/** Le premier miroir mal tourné, ou null (tests). */
		public @Nullable RaidCreature wrong() {
			int n = lit();
			return n < mirrors.size() ? mirrors.get(n) : null;
		}

		@Override
		public boolean tick() {
			if (ticks % EVERY == 40) {
				wave(raid, wave++);
			}
			int lit = lit();
			if (ticks % 3 == 0) {
				for (int i = 0; i <= lit && i <= mirrors.size(); i++) {
					Vec3 a = Vec3.atBottomCenterOf(SandTemplePlan.LIGHT.get(i)).add(0, 2.2, 0);
					Vec3 b = Vec3.atBottomCenterOf(SandTemplePlan.LIGHT.get(i + 1)).add(0, 2.2, 0);
					if (i == lit && i > 0 && i <= mirrors.size() && mirrors.get(i - 1).brain() instanceof Mirror m && m.turn != wanted(i)) {
						b = a.add(Vec3.directionFromRotation(0, m.turn * 45).scale(12));
					}
					ParticleShapes.line(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, SUN, 1.5F), a, b, 0.7);
				}
				// Le miroir à tourner montre où il regarde.
				if (lit < mirrors.size() && mirrors.get(lit).brain() instanceof Mirror m) {
					Vec3 a = mirrors.get(lit).position().add(0, 2.2, 0);
					ParticleShapes.line(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, 0xFF8A4A, 1.2F), a, a.add(Vec3.directionFromRotation(0, m.turn * 45).scale(7)), 0.6);
				}
			}
			hold = lit == mirrors.size() ? hold + 1 : 0;
			return hold > 40;
		}

		@Override
		public float progress() {
			return mirrors.isEmpty() ? 0 : lit() / (float) mirrors.size();
		}

		@Override
		public void clear() {
			mirrors.clear();
			wave = 0;
			hold = 0;
		}
	}
}
