package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.bar.ExtraSlots;
import com.tsukanix.arcanum.lantern.Lanterns;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** La lanterne de la ceinture et la deuxième barre ont leur place dans l'inventaire ({@link ExtraSlots}). */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin extends AbstractContainerMenu {
	protected InventoryMenuMixin(@Nullable MenuType<?> type, int id) {
		super(type, id);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void arcanum$extraSlots(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
		ExtraSlots.add(owner, active, this::addSlot);
	}

	/** Majuscule + clic sur une lanterne : elle va d'abord à la ceinture, si la place est libre. */
	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void arcanum$hangLantern(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
		Slot slot = slots.get(index);
		if (index >= 9 && index < ExtraSlots.LANTERN && Lanterns.is(slot.getItem()) && !slots.get(ExtraSlots.LANTERN).hasItem()
				&& moveItemStackTo(slot.getItem(), ExtraSlots.LANTERN, ExtraSlots.LANTERN + 1, false)) {
			slot.setChanged();
			cir.setReturnValue(ItemStack.EMPTY);
		}
	}
}
