package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tsukanix.arcanum.weapon.ElementArrowItem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;

/** Une flèche élémentaire ne s'épuise jamais : le jeu en tire une copie que personne ne peut ramasser, comme avec Infinité. */
@Mixin(ProjectileWeaponItem.class)
public class ProjectileWeaponItemMixin {
	@WrapOperation(method = "useAmmo", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;processAmmoUse(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;I)I"))
	private static int arcanum$endless(ServerLevel level, ItemStack weapon, ItemStack ammo, int amount, Operation<Integer> original) {
		return ammo.getItem() instanceof ElementArrowItem ? 0 : original.call(level, weapon, ammo, amount);
	}
}
