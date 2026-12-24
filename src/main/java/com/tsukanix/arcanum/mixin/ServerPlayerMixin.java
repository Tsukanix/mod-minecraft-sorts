package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.raid.Raids;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Grand Colisée : les combattants peuvent se toucher même si le monde interdit le JcJ (la règle du monde ne change pas). */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
	@Inject(method = "canHarmPlayer", at = @At("HEAD"), cancellable = true)
	private void arcanum$arenaFight(Player target, CallbackInfoReturnable<Boolean> cir) {
		if (Raids.together((ServerPlayer) (Object) this, target)) {
			cir.setReturnValue(false);
			return;
		}
		if (Colosseum.allies((ServerPlayer) (Object) this, target) && !Colosseum.rivals((ServerPlayer) (Object) this, target)) {
			cir.setReturnValue(false);
			return;
		}
		if (Colosseum.rivals((ServerPlayer) (Object) this, target)) {
			cir.setReturnValue(true);
		}
	}
}
