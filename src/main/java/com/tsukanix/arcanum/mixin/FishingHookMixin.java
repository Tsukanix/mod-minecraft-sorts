package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tsukanix.arcanum.job.Fisher;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;

/** Le métier de pêcheur : la touche qui prévient, les bancs, et ce que la ligne ramène. */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {
	@Shadow
	private int nibble;
	@Shadow
	private int timeUntilLured;
	@Shadow
	private int timeUntilHooked;

	@Inject(method = "catchingFish", at = @At("TAIL"))
	private void arcanum$floating(BlockPos pos, CallbackInfo ci) {
		timeUntilLured -= Fisher.floating((FishingHook) (Object) this, timeUntilLured, timeUntilHooked);
	}

	@WrapMethod(method = "retrieve")
	private int arcanum$caught(ItemStack rod, Operation<Integer> original) {
		FishingHook hook = (FishingHook) (Object) this;
		boolean fish = nibble > 0 && hook.getHookedIn() == null;
		ServerPlayer owner = hook.getPlayerOwner() instanceof ServerPlayer p ? p : null;
		int wear = original.call(rod);
		if (fish && wear > 0 && owner != null) {
			Fisher.caught(hook, owner);
		}
		return wear;
	}
}
