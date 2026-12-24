package com.tsukanix.arcanum.world;

import java.util.Set;
import java.util.stream.Collectors;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** On peut finir le mod sans commande : chaque bâton de tier 1 à 3 se fabrique, les tiers 4 viennent des raids. */
public class RecipeGameTests {
	@GameTest
	public void everyStaffHasItsWay(GameTestHelper helper) {
		var recipes = helper.getLevel().getServer().getRecipeManager();
		Set<String> ours = recipes.getRecipes().stream().map(r -> r.id().identifier()).filter(id -> id.getNamespace().equals(Arcanum.MOD_ID)).map(id -> id.getPath()).collect(Collectors.toSet());
		StringBuilder missing = new StringBuilder();
		for (SpellStaffItem staff : ModItems.spellStaffs()) {
			String name = staff.spell().id().getPath() + "_staff";
			int tier = SpellTiers.of(staff.spell());
			if (tier >= 1 && ours.contains(name) == (tier == SpellTiers.MAX)) {
				missing.append(name).append(" (tier ").append(tier).append(") ");
			}
		}
		helper.assertTrue(missing.isEmpty(), "Recette absente, ou de trop : " + missing);
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		long known = recipes.getRecipes().stream().filter(r -> r.id().identifier().getNamespace().equals(Arcanum.MOD_ID) && p.getRecipeBook().contains(r.id())).count();
		helper.getLevel().getServer().getPlayerList().remove(p);
		helper.assertTrue(known == ours.size(), "Le livre de recettes en montre " + known + " sur " + ours.size());
		helper.succeed();
	}
}
