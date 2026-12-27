package com.tsukanix.arcanum.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.tsukanix.arcanum.client.creature.FloodLayer;
import com.tsukanix.arcanum.client.combat.HitStop;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;

/** Arrêt sur image à l'impact d'un sort ({@link HitStop}), et la crue sur un monstre ({@link FloodLayer}). */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void arcanum$hitStop(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
		HitStop.apply(entity, state);
		FloodLayer.extract(entity, state);
	}
}
