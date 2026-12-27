package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tsukanix.arcanum.infusion.Losses;

import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;

/** Un repas infusé rend son souvenir. */
@Mixin(Consumable.class)
public class ConsumableMixin {
	@WrapMethod(method = "onConsume")
	private ItemStack arcanum$eaten(Level level, LivingEntity eater, ItemStack stack, Operation<ItemStack> original) {
		return Losses.during(level, stack, () -> original.call(level, eater, stack));
	}
}
