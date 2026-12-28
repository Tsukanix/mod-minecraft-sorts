package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tsukanix.arcanum.weapon.Twin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Deux dagues : un clic sur deux frappe avec l'autre main ({@link Twin}). */
@Mixin(Player.class)
public abstract class PlayerAttackMixin {
	@WrapMethod(method = "attack")
	private void arcanum$twin(Entity target, Operation<Void> original) {
		if ((Object) this instanceof ServerPlayer p) {
			Twin.attack(p, target, () -> original.call(target));
		} else {
			original.call(target);
		}
	}

	/** Toute la force du coup, enchantements compris : l'autre main est plus faible. */
	@ModifyArg(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"), index = 1)
	private float arcanum$offHand(float damage) {
		return (Object) this instanceof ServerPlayer p ? damage * Twin.part(p) : damage;
	}
}
