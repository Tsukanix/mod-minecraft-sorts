package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.creature.FloodNight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.level.Level;

/** La nuit de crue passe après l'heure et la météo ({@link FloodNight}). */
@Mixin(EnvironmentAttributeSystem.class)
public abstract class FloodSkyMixin {
	@Inject(method = "addDynamicLayers", at = @At("TAIL"))
	private static void arcanum$floodNight(EnvironmentAttributeSystem.Builder builder, Level level, CallbackInfo ci) {
		FloodNight.addLayers(builder, level);
	}
}
