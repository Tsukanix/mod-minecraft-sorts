package com.tsukanix.arcanum.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tsukanix.arcanum.weapon.LightBowItem;

import net.minecraft.client.player.AbstractClientPlayer;

/** Nos arcs resserrent la vue comme celui de Minecraft, au rythme où ils se bandent. */
@Mixin(AbstractClientPlayer.class)
public abstract class BowViewMixin {
	@ModifyExpressionValue(method = "getFieldOfViewModifier", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z"))
	private boolean arcanum$bow(boolean bow) {
		return bow || LightBowItem.is(((AbstractClientPlayer) (Object) this).getUseItem());
	}

	@ModifyExpressionValue(method = "getFieldOfViewModifier", at = @At(value = "CONSTANT", args = "floatValue=20.0"))
	private float arcanum$draw(float ticks) {
		return LightBowItem.drawTicks(((AbstractClientPlayer) (Object) this).getUseItem(), ticks);
	}
}
