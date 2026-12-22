package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.arena.NecropolisPlan;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.BossStage;
import com.tsukanix.arcanum.raid.PointsStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidDef;
import com.tsukanix.arcanum.raid.RaidScore;
import com.tsukanix.arcanum.raid.RaidStage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Le raid de la Nécropole : rallumer six feux, choisir le tombeau à ouvrir, vaincre le fossoyeur, puis Hector Lys, le Roi sans tombe. */
public final class KingRaid {
	/** Ce que garde chaque tombeau : l'arme des morts qui se relèveront pendant le boss. */
	static final int[] KINDS = { StatueBrain.SPEAR, StatueBrain.SWORD, StatueBrain.BOW };

	public static final RaidDef DEF = new RaidDef("necropolis",
		raid -> List.of(
			new PointsStage(raid, "raid.arcanum.king.fires", MagmaRaid.feet(NecropolisPlan.FIRES), 20 * 7, 20 * 14, KingRaid::wave),
			new TombStage(raid),
			new BossStage(raid, Component.translatable("raid.arcanum.creature.gravedigger"), null,
				r -> r.spawn("gravedigger", MagmaRaid.center(r), 620, true, 1.7, DiggerBrain::new))),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.king"), Component.translatable("raid.arcanum.king.last"),
			r -> r.spawn("tombless_king", MagmaRaid.center(r), 3400, true, 1.75, KingBrain::new)),
		KingRaid::wave, "stolen_moon", RaidScore.Tracks.of("necropolis", 12, 3));

	private KingRaid() {
	}

	static void wave(Raid raid, int wave) {
		SiegeRaid.wave(raid, wave, "frozen_dead");
	}

	/** Trois tombeaux : le premier frappé s'ouvre, les deux autres restent fermés. Ses gardes sortent tout de suite. */
	private static final class TombStage extends RaidStage {
		private static final int PATIENCE = 20 * 40;

		private final List<RaidCreature> tombs = new ArrayList<>();
		private final List<RaidCreature> guards = new ArrayList<>();
		private boolean open;

		private static final class Closed extends RaidBrain {
			Closed(RaidCreature body, Raid raid) {
				super(body, raid);
			}

			@Override
			protected void always() {
				body.launch(Vec3.ZERO);
			}

			@Override
			protected void idle() {
			}
		}

		TombStage(Raid raid) {
			super(raid);
		}

		@Override
		public Component title() {
			return Component.translatable(open ? "raid.arcanum.king.guards" : "raid.arcanum.king.choice");
		}

		@Override
		public void start() {
			clear();
			for (int i = 0; i < KINDS.length; i++) {
				RaidCreature c = raid.spawn("tomb", Vec3.atBottomCenterOf(NecropolisPlan.TOMBS.get(i)), 100, true, 1.5, Closed::new);
				if (c != null) {
					c.form(KINDS[i]);
					c.setGlowingTag(true);
					tombs.add(c);
				}
			}
			raid.tell(Component.translatable("raid.arcanum.king.choose").withStyle(ChatFormatting.YELLOW));
		}

		@Override
		public boolean tick() {
			if (open) {
				return guards.stream().allMatch(c -> c.isDeadOrDying() || c.isRemoved());
			}
			for (RaidCreature c : tombs) {
				if (c.getHealth() < c.getMaxHealth() || ticks >= PATIENCE) {
					open(c);
					return false;
				}
			}
			return false;
		}

		private void open(RaidCreature tomb) {
			open = true;
			raid.choice = tomb.form();
			Vec3 at = tomb.position();
			raid.level().playSound(null, at.x, at.y, at.z, SoundEvents.TRIAL_SPAWNER_CLOSE_SHUTTER, SoundSource.HOSTILE, 3, 0.5F);
			ParticleShapes.sphere(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, KingBrain.COLD, 2), at.add(0, 1, 0), 2, 60);
			tombs.forEach(RaidCreature::discard);
			raid.tell(Component.translatable("raid.arcanum.king.kind." + raid.choice).withStyle(ChatFormatting.AQUA));
			int n = 5 + raid.players().size() * 2;
			for (int i = 0; i < n; i++) {
				RaidCreature c = SiegeRaid.soldier(raid, "frozen_dead", at.add(i % 5 - 2, 0, 2 + i / 5 * 2), i == n - 1 ? StatueBrain.HAMMER : raid.choice);
				if (c != null) {
					guards.add(c);
				}
			}
		}

		@Override
		public float progress() {
			return !open ? 1 : guards.isEmpty() ? 0 : guards.stream().filter(c -> !c.isDeadOrDying() && !c.isRemoved()).count() / (float) guards.size();
		}

		@Override
		public void clear() {
			tombs.clear();
			guards.clear();
			open = false;
		}
	}
}
