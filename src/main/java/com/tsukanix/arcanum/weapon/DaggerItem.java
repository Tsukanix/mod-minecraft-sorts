package com.tsukanix.arcanum.weapon;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Une dague : son info-bulle dit qu'on peut en tenir deux ({@link Twin}). */
final class DaggerItem extends Item {
	DaggerItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
		out.accept(Component.translatable("item.arcanum.dagger.twin").withStyle(ChatFormatting.GRAY));
	}
}
