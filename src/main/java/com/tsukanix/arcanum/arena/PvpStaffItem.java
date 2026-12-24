package com.tsukanix.arcanum.arena;

import java.util.function.Consumer;

import com.tsukanix.arcanum.item.StaffItem;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Bâton du Colisée (demande de Tommy-Jean) : un seul bâton pour tous les sorts choisis avant la partie ({@link ArenaSpells}).
 * R ou accroupi + molette pour changer de sort, comme le bâton maître. Des temps de recharge remplacent les lancements
 * comptés. Il ne lance rien hors d'une partie.
 */
public class PvpStaffItem extends StaffItem {
	public PvpStaffItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("item.arcanum.pvp_staff.desc").withStyle(ChatFormatting.GRAY));
	}
}
