package com.tsukanix.arcanum.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Bâton des souvenirs, l'objet de fin d'aventure (demande de Tsukanix) : il lance tous les sorts que le Bassin a appris à celui
 * qui le tient, et aucun autre. Même usage que le bâton maître : R ou accroupi + molette pour choisir, ni lancements comptés ni
 * recharge. Il ne garde rien lui-même : prêté, il suit la mémoire de l'autre joueur
 * ({@link com.tsukanix.arcanum.spell.Loadout#held}).
 */
public class MemoryStaffItem extends StaffItem {
	public MemoryStaffItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("item.arcanum.memory_staff.desc").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.translatable("item.arcanum.memory_staff.how").withStyle(ChatFormatting.DARK_AQUA));
	}
}
