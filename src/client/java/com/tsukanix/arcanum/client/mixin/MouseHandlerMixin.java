package com.tsukanix.arcanum.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.tsukanix.arcanum.client.input.StaffInput;

import net.minecraft.client.MouseHandler;

/** Accroupi + molette avec le bâton = sort suivant / précédent (au lieu de changer d'emplacement de hotbar). */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void arcanum$selectSpell(long handle, double xoffset, double yoffset, CallbackInfo ci) {
		if (StaffInput.onScroll(yoffset)) {
			ci.cancel();
		}
	}
}
