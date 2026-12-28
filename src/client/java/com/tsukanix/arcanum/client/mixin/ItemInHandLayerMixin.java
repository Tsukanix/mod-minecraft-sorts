package com.tsukanix.arcanum.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsukanix.arcanum.client.weapon.StrokePlayer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/** L'arme tourne dans la main pendant un coup ({@link StrokePlayer}). */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;ticksUsingItem(Lnet/minecraft/world/entity/HumanoidArm;)F"))
	private void arcanum$stroke(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
		if (((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> model) {
			StrokePlayer.inHand(model, state, arm, pose);
		}
	}
}
