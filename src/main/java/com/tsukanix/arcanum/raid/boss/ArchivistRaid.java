package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.jspecify.annotations.Nullable;

import com.tsukanix.arcanum.arena.LibraryPlan;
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
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;

/** Le raid de la Bibliothèque : retrouver quatre livres, répondre aux énigmes des titres, vaincre l'index, puis Ephraïm Quill. */
public final class ArchivistRaid {
	public static final RaidDef DEF = new RaidDef("library",
		raid -> List.of(
			new PointsStage(raid, "raid.arcanum.archivist.lost", MagmaRaid.feet(LibraryPlan.LOST), 20 * 5, 20 * 14, ArchivistRaid::wave),
			new TitlesStage(raid),
			new BossStage(raid, Component.translatable("raid.arcanum.creature.index_swarm"), null,
				r -> r.spawn("index_swarm", MagmaRaid.center(r), 700, true, 1.6, Index::new))),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.archivist"), Component.translatable("raid.arcanum.archivist.last"),
			r -> r.spawn("archivist", MagmaRaid.center(r), 4200, true, 1.5, ArchivistBrain::new)),
		ArchivistRaid::wave, "sealed_court,annihilation", RaidScore.Tracks.of("library", 12, 3));

	private ArchivistRaid() {
	}

	static void wave(Raid raid, int wave) {
		SiegeRaid.wave(raid, wave, "copyist");
	}

	/** Trois énigmes : quatre titres flottent au-dessus des pupitres, un seul répond à la question. */
	public static final class TitlesStage extends RaidStage {
		private static final int ROUNDS = 3;
		private static final int STAY = 40;

		private final List<Display.TextDisplay> titles = new ArrayList<>();
		private final List<Integer> riddles = new ArrayList<>(List.of(0, 1, 2, 3, 4));
		private final List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3));
		private int round;
		private int held;
		private int wait;

		TitlesStage(Raid raid) {
			super(raid);
		}

		/** Le pupitre de la bonne réponse (tests). */
		public @Nullable Vec3 next() {
			return wait > 0 || round >= ROUNDS ? null : Vec3.atBottomCenterOf(LibraryPlan.BOOKS.get(order.indexOf(0)));
		}

		@Override
		public Component title() {
			return Component.translatable("raid.arcanum.archivist.titles", Component.translatable("raid.arcanum.archivist.riddle." + riddles.get(Math.min(round, ROUNDS - 1))));
		}

		@Override
		public void start() {
			clear();
			round = 0;
			Collections.shuffle(riddles, new Random(raid.level().getRandom().nextLong()));
			for (int i = 0; i < 4; i++) {
				Display.TextDisplay text = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, raid.level());
				text.setBillboardConstraints(Display.BillboardConstraints.CENTER);
				text.setTransformation(new com.mojang.math.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(1.7F), new org.joml.Quaternionf()));
				Vec3 at = Vec3.atBottomCenterOf(LibraryPlan.BOOKS.get(i));
				text.snapTo(at.x, at.y + 2.6, at.z, 0, 0);
				raid.level().addFreshEntity(text);
				titles.add(text);
			}
			deal();
		}

		/** La bonne réponse porte toujours le numéro 0 ; seule sa place change. */
		private void deal() {
			held = 0;
			wait = 20;
			Collections.shuffle(order, new Random(raid.level().getRandom().nextLong()));
			for (int i = 0; i < 4; i++) {
				titles.get(i).setText(Component.translatable("raid.arcanum.archivist.title." + riddles.get(round) + "." + order.get(i)).withStyle(ChatFormatting.GOLD));
			}
			raid.tell(Component.translatable("raid.arcanum.archivist.riddle." + riddles.get(round)).withStyle(ChatFormatting.YELLOW));
		}

		@Override
		public boolean tick() {
			if (round >= ROUNDS) {
				clear();
				return true;
			}
			if (ticks % 5 == 0) {
				for (var b : LibraryPlan.BOOKS) {
					ParticleShapes.circle(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFD98A, 1.3F), Vec3.atBottomCenterOf(b).add(0, 0.2, 0), new Vec3(0, 1, 0), 2, 14, ticks * 0.03);
				}
			}
			if (wait > 0) {
				wait--;
				return false;
			}
			int at = -1;
			for (int i = 0; i < 4 && at < 0; i++) {
				Vec3 c = Vec3.atBottomCenterOf(LibraryPlan.BOOKS.get(i));
				if (raid.standing().stream().anyMatch(p -> p.position().distanceTo(c) < 2)) {
					at = i;
				}
			}
			held = at < 0 ? 0 : held + 1;
			if (held < STAY) {
				return false;
			}
			held = 0;
			Vec3 c = Vec3.atBottomCenterOf(LibraryPlan.BOOKS.get(at));
			if (order.get(at) == 0) {
				raid.level().playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 2, 1.2F);
				if (++round < ROUNDS) {
					deal();
				}
			} else {
				raid.tell(Component.translatable("raid.arcanum.archivist.wrong").withStyle(ChatFormatting.RED));
				raid.level().playSound(null, c.x, c.y, c.z, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 3, 0.5F);
				wave(raid, 1); // une erreur réveille des copistes
				wait = 60;
			}
			return false;
		}

		@Override
		public float progress() {
			return (float) round / ROUNDS;
		}

		@Override
		public void clear() {
			titles.forEach(Display.TextDisplay::discard);
			titles.clear();
		}
	}

	/** L'index : un tourbillon de fiches. Il tourne autour de sa proie, coupe en croix, puis se disperse et retombe ailleurs. */
	private static final class Index extends RaidBrain {
		private int attacks;
		private Vec3 spot = Vec3.ZERO;

		Index(RaidCreature body, Raid raid) {
			super(body, raid);
		}

		@Override
		protected void always() {
			if (age % 4 == 0) {
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xF2E6C8, 1.3F), body.position().add(0, 1 + Math.sin(age * 0.1), 0), new Vec3(0, 1, 0), 1.8, 12, age * 0.1);
			}
		}

		@Override
		protected void idle() {
			ServerPlayer target = nearest();
			if (target == null || age < 40) {
				return;
			}
			double a = Math.atan2(body.getZ() - target.getZ(), body.getX() - target.getX()) + 0.6;
			walk(target.position().add(Math.cos(a) * 7, 0, Math.sin(a) * 7), 1);
			if (rest >= 24) {
				start(attacks++ % 2 == 0 ? new Move("cross", 44, this::cross) : new Move("scatter", 56, this::scatter));
			}
		}

		private void cross(int t) {
			for (int k = 0; k < 4; k++) {
				float yaw = k * 90 + (attacks % 4 < 2 ? 45 : 0);
				if (t == 0) {
					dangerLane(yaw, 14, 2.4, 26);
				} else if (t == 26) {
					Vec3 dir = Vec3.directionFromRotation(0, yaw);
					ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xF2E6C8, 2), body.position().add(0, 1, 0), body.position().add(dir.scale(14)).add(0, 1, 0), 0.4);
					hitLane(yaw, 14, 2.4, 9, 0.4);
				}
			}
			if (t == 0) {
				body.gesture(RaidPose.CALL, 26);
			} else if (t == 26) {
				sound(SoundEvents.BOOK_PAGE_TURN.value(), 4, 1.4F);
			}
		}

		private void scatter(int t) {
			if (t == 0) {
				ServerPlayer p = random();
				spot = p == null ? body.position() : p.position();
				body.setInvisible(true);
				body.untouchable(true);
				dangerDisc(spot, 4, 30);
				sound(SoundEvents.BOOK_PAGE_TURN.value(), 4, 0.8F);
			} else if (t == 30) {
				body.teleportTo(spot.x, spot.y, spot.z);
				body.setInvisible(false);
				body.untouchable(false);
				hitDisc(spot, 4, 11, 0.8, false);
				ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xF2E6C8, 2), spot.add(0, 1.5, 0), 3, 80);
				sound(SoundEvents.BOOK_PUT, 4, 0.6F);
			}
		}
	}
}
