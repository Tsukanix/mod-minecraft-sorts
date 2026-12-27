package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tsukanix.arcanum.city.Hautaccord;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/** Le créateur du monde peut modifier Hautaccord, bloc par bloc, en mode créatif. */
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
			return original.call(p, level, stack, hand, hit);
		}
		Hautaccord.begin();
		try {
			return original.call(p, level, stack, hand, hit);
		} finally {
			Hautaccord.end();
		}
	}
}
