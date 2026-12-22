package com.tsukanix.arcanum.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.tsukanix.arcanum.client.input.StaffInput;

import net.minecraft.client.MouseHandler;

/** Accroupi + molette avec le bâton = sort suivant / précédent (au lieu de changer d'emplacement de hotbar). */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	/** Lunette de Perce-soleil : la souris ralentit comme l'image grossit. */
	@ModifyArgs(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void arcanum$scope(Args args) {
		args.set(0, com.tsukanix.arcanum.client.scope.Scope.turn(args.<Double>get(0)));
		args.set(1, com.tsukanix.arcanum.client.scope.Scope.turn(args.<Double>get(1)));
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void arcanum$selectSpell(long handle, double xoffset, double yoffset, CallbackInfo ci) {
		if (StaffInput.onScroll(yoffset)) {
			ci.cancel();
		}
	}
}
