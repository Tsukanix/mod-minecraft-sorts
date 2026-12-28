package com.tsukanix.arcanum.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tsukanix.arcanum.weapon.LightBowItem;

import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState.HandRenderSelection;

/** Bander un de nos arcs cache l'autre main, comme avec l'arc de Minecraft. */
@Mixin(FirstPersonHandsAndItems.class)
public abstract class BowHandsMixin {
	@Inject(method = "evaluateWhichHandsToRender", at = @At("HEAD"), cancellable = true)
	private static void arcanum$bow(LocalPlayer player, CallbackInfoReturnable<HandRenderSelection> cir) {
		if (player.isUsingItem() && LightBowItem.is(player.getUseItem())) {
			cir.setReturnValue(HandRenderSelection.onlyForHand(player.getUsedItemHand()));
		}
	}
}
