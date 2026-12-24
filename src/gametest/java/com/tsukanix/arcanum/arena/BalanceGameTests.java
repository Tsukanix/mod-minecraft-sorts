package com.tsukanix.arcanum.arena;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellDamage;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** La feuille d'équilibrage : dégâts, mana et rendement de chaque sort, dans le journal ([équilibre]) et dans docs/EQUILIBRAGE.md. */
public class BalanceGameTests {
	/** Mana rendue par seconde, délai après un sort compris. */
	private static final double REGEN = 3.2;

	private static float cost(SpellStats s) {
		return Math.max(s.manaMin(), s.manaMax()) + s.manaPerTick() * s.maxChannelTicks();
	}

	@GameTest
	public void sheet(GameTestHelper helper) {
		List<Spell> spells = SpellRegistry.all().stream().sorted(Comparator.comparingInt((Spell s) -> SpellTiers.of(s)).thenComparing(s -> s.id().getPath())).toList();
		StringBuilder odd = new StringBuilder();
		for (Spell spell : spells) {
			ArenaDamage.Rule rule = ArenaDamage.TABLE.get(spell.id().getPath());
			SpellStats s = spell.stats();
			float cost = cost(s);
			if (rule == null) {
				Arcanum.LOGGER.info("[équilibre] | {} | {} | | {} | | |", SpellTiers.of(spell), spell.id().getPath(), Math.round(cost));
				continue;
			}
			double damage = rule.full() * SpellDamage.DEFAULT_MULTIPLIER;
			double each = damage / Math.max(1, cost);
			Arcanum.LOGGER.info(String.format(Locale.ROOT, "[équilibre] | %d | %s | %.0f | %.0f | %.2f | %.1f | %.0f %% |", SpellTiers.of(spell), spell.id().getPath(), damage, cost, each, each * REGEN, rule.percent()));
			if (cost > 100) {
				odd.append(spell.id().getPath()).append(" coûte ").append(cost).append(" ; ");
			}
		}
		helper.succeed();
	}
}
