package com.tsukanix.arcanum.client.mixin;

import java.nio.ByteBuffer;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.tsukanix.arcanum.client.lantern.LanternLights;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.world.phys.Vec3;

/** Les réglages d'image que lisent tous les nuanceurs portent aussi les lanternes ({@link LanternLights}). */
@Mixin(GlobalSettingsUniform.class)
public abstract class GlobalSettingsUniformMixin {
	@ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140SizeCalculator;get()I"))
	private static int arcanum$room(int size) {
		return size + LanternLights.BYTES;
	}

	@WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;get()Ljava/nio/ByteBuffer;"))
	private ByteBuffer arcanum$lanterns(Std140Builder builder, Operation<ByteBuffer> original, @Local(argsOnly = true) Vec3 camera, @Local(argsOnly = true) float partialTicks) {
		LanternLights.write(builder, camera, partialTicks);
		return original.call(builder);
	}
}
