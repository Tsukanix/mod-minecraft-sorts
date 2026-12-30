package com.tsukanix.arcanum.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tsukanix.arcanum.creature.FloodNight;

import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.util.Mth;

/** La lune de crue : rouge, et plus grosse. */
@Mixin(SkyRenderer.class)
public abstract class FloodMoonMixin {
	@Unique
	private static float arcanum$strength() {
		var level = Minecraft.getInstance().level;
		return level == null ? 0 : FloodNight.strength(level);
	}

	@WrapOperation(method = "renderMoon", at = @At(value = "NEW", target = "(FFFF)Lorg/joml/Vector4f;"))
	private Vector4f arcanum$red(float r, float g, float b, float a, Operation<Vector4f> original) {
		float s = arcanum$strength();
		return original.call(r, g * Mth.lerp(s, 1, 0.16F), b * Mth.lerp(s, 1, 0.34F), a);
	}

	@ModifyConstant(method = "renderMoon", constant = @Constant(floatValue = 20.0F))
	private float arcanum$bigger(float size) {
		return size * (1 + 0.6F * arcanum$strength());
	}
}
