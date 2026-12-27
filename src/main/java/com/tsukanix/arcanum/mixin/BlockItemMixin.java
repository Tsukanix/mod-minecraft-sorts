package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tsukanix.arcanum.infusion.Losses;
import com.tsukanix.arcanum.job.Placed;

import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;

/** Un bloc infusé, une fois posé, n'est plus un objet : il rend son souvenir. Un bloc posé par un joueur ne rapporte rien aux métiers. */
@Mixin(BlockItem.class)
public class BlockItemMixin {
	@WrapMethod(method = "place")
	private InteractionResult arcanum$placed(BlockPlaceContext context, Operation<InteractionResult> original) {
		InteractionResult result = Losses.during(context.getLevel(), context.getItemInHand(), () -> original.call(context));
		if (result.consumesAction() && context.getPlayer() instanceof ServerPlayer p) {
			Placed.mark(p.level(), context.getClickedPos());
		}
		return result;
	}
}
