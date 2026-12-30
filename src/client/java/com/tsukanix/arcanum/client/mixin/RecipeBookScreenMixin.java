package com.tsukanix.arcanum.client.mixin;

import com.tsukanix.arcanum.client.bar.BarClient;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Le panneau de la deuxième barre dépasse sous l'inventaire : il en fait partie. */
@Mixin(AbstractRecipeBookScreen.class)
public abstract class RecipeBookScreenMixin {
	@Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
	private void arcanum$insideBar(double x, double y, CallbackInfoReturnable<Boolean> cir) {
		ContainerScreenAccessor at = (ContainerScreenAccessor) this;
		if ((Object) this instanceof InventoryScreen && BarClient.overSurvival(x, y, at.arcanum$left(), at.arcanum$top())) {
			cir.setReturnValue(false);
		}
	}
}
