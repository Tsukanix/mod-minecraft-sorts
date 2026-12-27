package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tsukanix.arcanum.infusion.Losses;
import com.tsukanix.arcanum.job.Farmer;

import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;

/** Un repas infusé rend son souvenir ; celui d'un fermier rend de la mana et se partage. */
@Mixin(Consumable.class)
public class ConsumableMixin {
	@WrapMethod(method = "onConsume")
	private ItemStack arcanum$eaten(Level level, LivingEntity eater, ItemStack stack, Operation<ItemStack> original) {
		ItemStack meal = stack.copyWithCount(1);
		ItemStack left = Losses.during(level, stack, () -> original.call(level, eater, stack));
		if (eater instanceof ServerPlayer p) {
			Farmer.ate(p, meal);
		}
		return left;
	}
}
