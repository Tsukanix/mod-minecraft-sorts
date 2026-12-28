package com.tsukanix.arcanum.world;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** On peut finir le mod sans commande : chaque bâton de tier 1 à 3 se fabrique, les tiers 4 viennent des raids. */
public class RecipeGameTests {
	/** Le bâton maître est réservé au créatif : sa recette fabrique le bâton des souvenirs, et rien d'autre ne le donne. */
	@GameTest
	public void masterStaffIsCreativeOnly(GameTestHelper helper) {
		ItemStack o = new ItemStack(Relics.OATH_SHARD);
		ItemStack none = ItemStack.EMPTY;
		CraftingInput grid = CraftingInput.of(3, 3, List.of(o, new ItemStack(Items.AMETHYST_BLOCK), o, o, new ItemStack(Items.NETHER_STAR), o, none, new ItemStack(Items.BREEZE_ROD), none));
		var recipes = helper.getLevel().getServer().getRecipeManager();
		ItemStack made = recipes.getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel()).map(r -> r.value().assemble(grid)).orElse(ItemStack.EMPTY);
		helper.assertTrue(made.is(ModItems.MEMORY_STAFF), "La recette du bâton maître donne " + made);
		helper.assertTrue(recipes.getRecipes().stream().noneMatch(r -> r.id().identifier().equals(Arcanum.id("staff"))), "Le bâton maître a encore une recette");
		helper.succeed();
	}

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
