package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tsukanix.arcanum.progress.SpellSources;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/** En aventure, un bâton de tier 3 ou 4 ne se fabrique pas : il se gagne chez un gardien ou dans une ruine. */
@Mixin(ShapedRecipe.class)
public class ShapedRecipeMixin {
	@Shadow
	@Final
	private ItemStackTemplate result;

	@ModifyReturnValue(method = "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z", at = @At("RETURN"))
	private boolean arcanum$sought(boolean matches, CraftingInput input, Level level) {
		return matches && !(SpellSources.sought(result.item().value()) && level.getServer() != null && SpellSources.sealed(level.getServer()));
	}
}
