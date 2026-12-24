package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tsukanix.arcanum.creature.Flood;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Un monstre touché par la crue frappe plus fort et crie plus bas. */
@Mixin(LivingEntity.class)
public abstract class FloodMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float arcanum$flood(float damage, ServerLevel level, DamageSource source) {
		return damage * Flood.damage(source.getEntity());
	}

	@ModifyReturnValue(method = "getVoicePitch", at = @At("RETURN"))
	private float arcanum$deepVoice(float pitch) {
		return Flood.of((LivingEntity) (Object) this) > Flood.NONE ? pitch * 0.7F : pitch;
	}
}
