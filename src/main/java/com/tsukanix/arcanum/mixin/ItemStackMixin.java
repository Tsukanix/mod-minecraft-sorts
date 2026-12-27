package com.tsukanix.arcanum.mixin;

import java.util.function.Consumer;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tsukanix.arcanum.infusion.Losses;
import com.tsukanix.arcanum.job.Jobs;
import com.tsukanix.arcanum.job.Smith;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Un objet infusé qui casse rend son souvenir. Un métier change l'usure de son outil, et le forgeron finit ce qu'il fabrique. */
@Mixin(ItemStack.class)
public class ItemStackMixin {
	@WrapMethod(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V")
	private void arcanum$worn(int amount, ServerLevel level, ServerPlayer player, Consumer<ItemStack> onBreak, Operation<Void> original) {
		Losses.during(level, (ItemStack) (Object) this, () -> original.call(Jobs.wear(player, (ItemStack) (Object) this, amount), level, player, onBreak));
	}

	@Inject(method = "onCraftedBy", at = @At("TAIL"))
	private void arcanum$crafted(Player player, int count, CallbackInfo ci) {
		if (player instanceof ServerPlayer p) {
			Smith.crafted(p, (ItemStack) (Object) this, count);
		}
	}
}
