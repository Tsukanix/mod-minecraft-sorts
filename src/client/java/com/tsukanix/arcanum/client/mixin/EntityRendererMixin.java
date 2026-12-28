package com.tsukanix.arcanum.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.tsukanix.arcanum.client.lantern.LanternLights;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;

/** Une lanterne portée éclaire aussi les créatures, les objets au sol et la main du porteur ({@link LanternLights}). */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	@ModifyExpressionValue(method = "getPackedLightCoords", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getBlockLightLevel(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;)I"))
	private int arcanum$lanterns(int level, @Local BlockPos pos) {
		return LanternLights.level(level, pos);
	}
}
