package com.tsukanix.arcanum.client.mixin;

import com.tsukanix.arcanum.client.creature.Oblivion;
import com.tsukanix.arcanum.client.fx.MusicSwitch;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Les musiques du mod se taisent chez le joueur qui les a coupées (menu, touche N) ; les bruits du monde, près du Grand Blanc. */
@Mixin(SoundManager.class)
public class SoundManagerMixin {
	@Inject(method = "play", at = @At("HEAD"), cancellable = true)
	private void arcanum$mute(SoundInstance instance, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		if (MusicSwitch.silences(instance.getIdentifier()) || Oblivion.silences(instance.getSource())) {
			cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
		}
	}
}
