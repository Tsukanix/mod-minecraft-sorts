package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tsukanix.arcanum.arena.Colosseum;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Colisée (demande de Tsukanix) : le bâton jeté (Q, ou hors de l'inventaire) revient tout de suite dans l'inventaire. */
@Mixin(ServerPlayer.class)
public abstract class PvpStaffDropMixin {
	@Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;",
		at = @At("HEAD"), cancellable = true)
	private void arcanum$keepStaff(ItemStack stack, boolean thrown, Prediction prediction, CallbackInfoReturnable<ItemEntity> cir) {
		if (Colosseum.keepStaff((ServerPlayer) (Object) this, stack)) {
			cir.setReturnValue(null);
		}
	}
}
