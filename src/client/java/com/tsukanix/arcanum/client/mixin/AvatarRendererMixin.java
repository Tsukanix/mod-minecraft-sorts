package com.tsukanix.arcanum.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.tsukanix.arcanum.client.weapon.StrokePlayer;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;

/** Une fois tout l'état d'un joueur relevé, on y note le mouvement de son arme ({@link StrokePlayer}). */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void arcanum$stroke(Avatar avatar, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		StrokePlayer.extract(avatar, state, partialTicks);
	}
}
