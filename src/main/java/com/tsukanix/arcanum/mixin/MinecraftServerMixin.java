package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.tsukanix.arcanum.world.CityPregen;
import com.tsukanix.arcanum.world.SoftSave;

import net.minecraft.server.MinecraftServer;

/** Royaume médiéval : la métropole se génère à la fin de la préparation des mondes, sous l'écran de chargement. Et la sauvegarde automatique étalée ({@link SoftSave}). */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
	@Inject(method = "prepareLevels", at = @At("TAIL"))
	private void arcanum$pregenerateCity(CallbackInfo ci) {
		CityPregen.run((MinecraftServer) (Object) this);
	}

	@Inject(method = "autoSave", at = @At("HEAD"))
	private void arcanum$softSave(CallbackInfo ci) {
		SoftSave.auto = true;
	}

	@Inject(method = "autoSave", at = @At("RETURN"))
	private void arcanum$softSaved(CallbackInfo ci) {
		SoftSave.auto = false;
	}
}
