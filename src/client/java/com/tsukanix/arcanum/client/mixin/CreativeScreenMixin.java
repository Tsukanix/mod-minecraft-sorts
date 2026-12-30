package com.tsukanix.arcanum.client.mixin;

import com.tsukanix.arcanum.bar.ExtraSlots;
import com.tsukanix.arcanum.client.bar.BarClient;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;

/** La lanterne et la deuxième barre dans l'onglet « Inventaire » du créatif. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeScreenMixin {
	private static final String WRAP = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V";

	@Shadow
	private static CreativeModeTab selectedTab;

	@ModifyArg(method = "selectTab", at = @At(value = "INVOKE", target = WRAP), index = 2)
	private int arcanum$x(Slot slot, int index, int x, int y) {
		return index == ExtraSlots.LANTERN ? BarClient.CREATIVE_LANTERN_X : index >= ExtraSlots.BAR && index <= ExtraSlots.LAST ? BarClient.CREATIVE_BAR_X : x;
	}

	@ModifyArg(method = "selectTab", at = @At(value = "INVOKE", target = WRAP), index = 3)
	private int arcanum$y(Slot slot, int index, int x, int y) {
		return index == ExtraSlots.LANTERN ? BarClient.CREATIVE_LANTERN_Y
			: index >= ExtraSlots.BAR && index <= ExtraSlots.LAST ? BarClient.CREATIVE_BAR_Y + (index - ExtraSlots.BAR) * 18 : y;
	}

	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void arcanum$extraSlots(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (selectedTab.getType() == CreativeModeTab.Type.INVENTORY) {
			ContainerScreenAccessor at = (ContainerScreenAccessor) this;
			BarClient.creative(g, at.arcanum$left(), at.arcanum$top());
		}
	}

	@Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
	private void arcanum$insideBar(double x, double y, CallbackInfoReturnable<Boolean> cir) {
		ContainerScreenAccessor at = (ContainerScreenAccessor) this;
		if (selectedTab.getType() == CreativeModeTab.Type.INVENTORY && BarClient.overCreative(x, y, at.arcanum$left(), at.arcanum$top())) {
			cir.setReturnValue(false);
		}
	}
}
