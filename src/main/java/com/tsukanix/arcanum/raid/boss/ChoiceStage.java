package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidStage;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Trois maîtres d'armes immobiles : le premier frappé s'éveille. Son arme sera la première du Champion. */
final class ChoiceStage extends RaidStage {
	private static final int[] WEAPONS = {ChampionBrain.LANCE, ChampionBrain.BLADES, ChampionBrain.HAMMER};
	private static final float HEALTH = 260;
	/** Sans choix, l'un d'eux s'éveille tout seul. */
	private static final int PATIENCE = 20 * 30;

	private final List<RaidCreature> masters = new ArrayList<>();
	private @Nullable RaidCreature chosen;

	/** Il attend, immobile. */
	private static final class Asleep extends RaidBrain {
		Asleep(RaidCreature body, Raid raid) {
			super(body, raid);
		}

		@Override
		protected void idle() {
		}
	}

	ChoiceStage(Raid raid) {
		super(raid);
	}

	@Override
	public Component title() {
		return Component.translatable(chosen == null ? "raid.arcanum.champion.choice" : "raid.arcanum.champion.master");
	}

	@Override
	public void start() {
		chosen = null;
		masters.clear();
		Vec3 center = Vec3.atBottomCenterOf(raid.map().plan.stage());
		for (int i = 0; i < WEAPONS.length; i++) {
			RaidCreature c = raid.spawn("statue", center.add((i - 1) * 6, 0, 0), HEALTH, true, 1.5, Asleep::new);
			c.form(WEAPONS[i] == ChampionBrain.LANCE ? StatueBrain.SPEAR : WEAPONS[i] == ChampionBrain.BLADES ? StatueBrain.SWORD : StatueBrain.HAMMER);
			masters.add(c);
		}
		raid.tell(Component.translatable("raid.arcanum.champion.choose").withStyle(ChatFormatting.YELLOW));
	}

	@Override
	public boolean tick() {
		if (chosen != null) {
			return chosen.isDeadOrDying() || chosen.isRemoved();
		}
		for (int i = 0; i < masters.size(); i++) {
			RaidCreature c = masters.get(i);
			if (c.getHealth() < c.getMaxHealth() || ticks >= PATIENCE) {
				awaken(i);
				return false;
			}
			if (ticks % 8 == 0) {
				ParticleShapes.circle(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFD27A, 1.2F), c.position().add(0, 0.2, 0), new Vec3(0, 1, 0), 1.6, 20, ticks * 0.03);
			}
		}
		return false;
	}

	private void awaken(int i) {
		chosen = masters.get(i);
		raid.choice = WEAPONS[i];
		int weapon = chosen.form();
		chosen.brain(new StatueBrain(chosen, raid, weapon));
		for (RaidCreature c : masters) {
			if (c != chosen) {
				c.discard();
			}
		}
		raid.tell(Component.translatable("raid.arcanum.champion.weapon." + raid.choice).withStyle(ChatFormatting.GOLD));
	}

	@Override
	public float progress() {
		return chosen == null ? 1 : chosen.getHealth() / chosen.getMaxHealth();
	}

	@Override
	public void clear() {
		masters.clear();
		chosen = null;
	}
}
