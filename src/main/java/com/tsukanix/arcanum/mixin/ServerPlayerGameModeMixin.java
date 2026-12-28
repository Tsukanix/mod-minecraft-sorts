package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tsukanix.arcanum.city.Hautaccord;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/** Le créateur du monde peut modifier Hautaccord, bloc par bloc, en mode créatif. Les autres gardent en main le bloc que la ville refuse. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
	@Shadow
	@Final
	protected ServerPlayer player;

	@WrapMethod(method = "destroyBlock")
	private boolean arcanum$breakCity(BlockPos pos, Operation<Boolean> original) {
		if (!Hautaccord.mayBuild(player)) {
			return original.call(pos);
		}
		Hautaccord.begin();
		try {
			return original.call(pos);
		} finally {
			Hautaccord.end();
		}
	}

	@WrapMethod(method = "useItemOn")
	private InteractionResult arcanum$buildCity(ServerPlayer p, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
		if (!Hautaccord.mayBuild(p)) {
			InteractionResult result = original.call(p, level, stack, hand, hit);
			if (!result.consumesAction() && (Hautaccord.guards(level, hit.getBlockPos()) || Hautaccord.guards(level, hit.getBlockPos().relative(hit.getDirection())))) {
				arcanum$showHand(p, hand);
			}
			return result;
		}
		Hautaccord.begin();
		try {
			return original.call(p, level, stack, hand, hit);
		} finally {
			Hautaccord.end();
		}
	}

	/** Un seau ou un nénuphar passe par ici, pas par {@code useItemOn}. */
	@WrapMethod(method = "useItem")
	private InteractionResult arcanum$keepItem(ServerPlayer p, Level level, ItemStack stack, InteractionHand hand, Operation<InteractionResult> original) {
		InteractionResult result = original.call(p, level, stack, hand);
		if (!result.consumesAction() && !Hautaccord.mayBuild(p) && Hautaccord.guards(level, p.blockPosition())) {
			arcanum$showHand(p, hand);
		}
		return result;
	}

	/**
	 * Le client ne connaît pas la ville : il a déjà retiré le bloc de la main. Le serveur ne l'a pas dépensé, donc il ne renvoie rien de
	 * lui-même, et le bloc semble perdu. On lui rappelle ce que la main contient vraiment.
	 */
	@Unique
	private static void arcanum$showHand(ServerPlayer p, InteractionHand hand) {
		Item item = p.getItemInHand(hand).getItem();
		if (!(item instanceof BlockItem) && !(item instanceof BucketItem)) {
			return;
		}
		int slot = hand == InteractionHand.MAIN_HAND ? p.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
		p.connection.send(p.getInventory().createInventoryUpdatePacket(slot));
	}
}
