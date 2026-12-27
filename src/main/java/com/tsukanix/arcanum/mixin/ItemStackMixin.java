package com.tsukanix.arcanum.mixin;

import java.util.function.Consumer;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tsukanix.arcanum.infusion.Losses;

import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Un objet infusé qui casse rend son souvenir. */
@Mixin(ItemStack.class)
public class ItemStackMixin {
	@WrapMethod(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V")
	private void arcanum$worn(int amount, ServerLevel level, ServerPlayer player, Consumer<ItemStack> onBreak, Operation<Void> original) {
		Losses.during(level, (ItemStack) (Object) this, () -> original.call(amount, level, player, onBreak));
	}
}
