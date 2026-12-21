package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.tsukanix.arcanum.world.CityPregen;

import net.minecraft.server.MinecraftServer;

/** Royaume médiéval : la métropole se génère à la fin de la préparation des mondes, sous l'écran de chargement. */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
	@Inject(method = "prepareLevels", at = @At("TAIL"))
	private void arcanum$pregenerateCity(CallbackInfo ci) {
		CityPregen.run((MinecraftServer) (Object) this);
	}
}