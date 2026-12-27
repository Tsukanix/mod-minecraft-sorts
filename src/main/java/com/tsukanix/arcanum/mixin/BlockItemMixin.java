package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tsukanix.arcanum.infusion.Losses;

import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;

/** Un bloc infusé, une fois posé, n'est plus un objet : il rend son souvenir. */
@Mixin(BlockItem.class)
public class BlockItemMixin {
	@WrapMethod(method = "place")
	private InteractionResult arcanum$placed(BlockPlaceContext context, Operation<InteractionResult> original) {
		return Losses.during(context.getLevel(), context.getItemInHand(), () -> original.call(context));
	}
}
