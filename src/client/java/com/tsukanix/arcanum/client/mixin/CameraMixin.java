package com.tsukanix.arcanum.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tsukanix.arcanum.client.fx.ScreenFxClient;
import com.tsukanix.arcanum.client.scope.Scope;

import net.minecraft.client.Camera;

/** Secousse de caméra des sorts (ScreenFx) : petit décalage de rotation après le calage sur l'entité. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	public abstract float yRot();

	@Shadow
	public abstract float xRot();

	/** Zoom de la lunette de Perce-soleil. */
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void arcanum$scope(float partialTicks, CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(Scope.fov(cir.getReturnValueF()));
	}

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void arcanum$shake(float partialTicks, CallbackInfo ci) {
		float[] offset = ScreenFxClient.shake(partialTicks);
		if (offset != null) {
			setRotation(yRot() + offset[0], xRot() + offset[1]);
		}
	}
}
