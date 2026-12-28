package com.tsukanix.arcanum.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.tsukanix.arcanum.client.weapon.StrokePlayer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Le corps d'un joueur suit le mouvement de son arme ({@link StrokePlayer}). L'armure passe aussi par ici. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
	@Inject(method = "setupAttackAnimation(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("HEAD"), cancellable = true)
	private void arcanum$stroke(HumanoidRenderState state, CallbackInfo ci) {
		if (StrokePlayer.pose((HumanoidModel<?>) (Object) this, state)) {
			ci.cancel();
		}
	}
}
