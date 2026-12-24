package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.creature.Flood;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;

/** Chaque monstre qui apparaît passe par la crue. */
@Mixin(Mob.class)
public abstract class MobSpawnMixin {
	@Inject(method = "finalizeSpawn", at = @At("TAIL"))
	private void arcanum$flood(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData group, CallbackInfoReturnable<SpawnGroupData> cir) {
		Flood.born((Mob) (Object) this, level, reason);
	}
}
