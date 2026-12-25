package com.tsukanix.arcanum.client.mixin;

import java.util.List;

import com.tsukanix.arcanum.client.creature.Oblivion;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Près du Grand Blanc, l'image perd ses couleurs. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Shadow
	@Final
	private List<Identifier> requestedPostEffects;

	@Inject(method = "update", at = @At("TAIL"))
	private void arcanum$fade(DeltaTracker delta, CallbackInfo ci) {
		Identifier effect = Oblivion.effect();
		if (effect != null) {
			requestedPostEffects.add(effect);
		}
	}
}
