package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.bar.ExtraSlots;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** En créatif, le jeu n'écrit que dans les places qu'il connaît : on lui donne aussi les nôtres. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class CreativeSlotMixin {
	@ModifyConstant(method = "handleSetCreativeModeSlot", constant = @Constant(intValue = 45))
	private int arcanum$extraSlots(int last) {
		return Math.max(last, ExtraSlots.LAST);
	}
}
