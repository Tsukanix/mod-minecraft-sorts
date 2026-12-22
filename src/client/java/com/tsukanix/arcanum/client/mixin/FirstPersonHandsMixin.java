package com.tsukanix.arcanum.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.tsukanix.arcanum.client.scope.Scope;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;

/** Pas de main devant la lunette de Perce-soleil. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class FirstPersonHandsMixin {
	@Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void arcanum$scope(CallbackInfo ci) {
		if (Scope.active()) {
			ci.cancel();
		}
	}
}
