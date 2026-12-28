package com.tsukanix.arcanum.client.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tsukanix.arcanum.client.scope.Scope;
import com.tsukanix.arcanum.client.weapon.StrokePlayer;
import com.tsukanix.arcanum.weapon.LightBowItem;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Pas de main devant la lunette de Perce-soleil ; le mouvement de chaque coup d'arme ; nos arcs qui se bandent à leur rythme. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class FirstPersonHandsMixin {
	/** La main en train d'être dessinée. */
	@Unique
	private InteractionHand arcanum$hand = InteractionHand.MAIN_HAND;

	@Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void arcanum$scope(CallbackInfo ci) {
		if (Scope.active()) {
			ci.cancel();
		}
	}

	/** Quatrième nombre à virgule de la méthode : de combien l'arme est descendue. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private float arcanum$lower(float lowered, @Local(argsOnly = true) InteractionHand hand) {
		arcanum$hand = hand;
		return StrokePlayer.lower(hand, lowered);
	}

	@Inject(method = "applyItemArmTransform", at = @At("TAIL"))
	private void arcanum$shield(PoseStack stack, HumanoidArm arm, float lowered, CallbackInfo ci) {
		StrokePlayer.shield(stack, arcanum$hand, arm == HumanoidArm.RIGHT ? 1 : -1);
	}

	@Inject(method = "applyItemSwingAnimation", at = @At("HEAD"), cancellable = true)
	private void arcanum$stroke(InteractionHand hand, float attack, PoseStack stack, LivingEntity.@Nullable SwingDescription swing, int side, HumanoidArm arm, CallbackInfo ci) {
		if (StrokePlayer.firstPerson(stack, hand, side)) {
			ci.cancel();
		}
	}

	@ModifyExpressionValue(method = "submitArmWithItem", at = @At(value = "CONSTANT", args = "floatValue=20.0"))
	private float arcanum$draw(float ticks, @Local(argsOnly = true) ItemStack stack) {
		return LightBowItem.drawTicks(stack, ticks);
	}
}
