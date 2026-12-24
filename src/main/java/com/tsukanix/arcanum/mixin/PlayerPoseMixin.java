package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tsukanix.arcanum.raid.Raids;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/** Raid : un joueur à terre est allongé aux yeux des autres. */
@Mixin(Player.class)
public abstract class PlayerPoseMixin {
	@Inject(method = "getDesiredPose", at = @At("HEAD"), cancellable = true)
	private void arcanum$down(CallbackInfoReturnable<Pose> cir) {
		if ((Object) this instanceof ServerPlayer p && Raids.isDown(p)) {
			cir.setReturnValue(Pose.SWIMMING);
		}
	}
}
