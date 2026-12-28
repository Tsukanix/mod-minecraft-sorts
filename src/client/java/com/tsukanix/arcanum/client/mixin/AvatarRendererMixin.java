package com.tsukanix.arcanum.client.mixin;

import com.tsukanix.arcanum.client.lantern.BeltLayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;

/** La lanterne à la ceinture d'un joueur ({@link BeltLayer}). */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Unique
	private BlockModelResolver arcanum$blocks;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void arcanum$keep(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
		arcanum$blocks = context.getBlockModelResolver();
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void arcanum$belt(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		if (entity instanceof Player p) {
			BeltLayer.extract(p, state, arcanum$blocks);
		}
	}
}
