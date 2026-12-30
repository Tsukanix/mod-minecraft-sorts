package com.tsukanix.arcanum.client.mixin;

import com.tsukanix.arcanum.client.bar.BarClient;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Le fond de la place de la lanterne et de la deuxième barre. */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void arcanum$extraSlots(GuiGraphicsExtractor g, CallbackInfo ci) {
		ContainerScreenAccessor at = (ContainerScreenAccessor) this;
		BarClient.survival(g, at.arcanum$left(), at.arcanum$top());
	}
}
