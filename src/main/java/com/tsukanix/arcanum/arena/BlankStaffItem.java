package com.tsukanix.arcanum.arena;

import java.util.function.Consumer;

import com.tsukanix.arcanum.item.SpellStaffItem;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Vague 13 : bâton vierge du Colisée, un par tier (docs/PROMPT-EQUILIBRAGE.md §4). Clic droit : un écran propose les sorts
 * de son tier ; le choix le transforme <b>définitivement</b> en bâton de ce sort, plein (mêmes lancements, même mana,
 * même recharge que le bâton dédié : c'est le même objet).
 */
public class BlankStaffItem extends Item {
	private final int tier;

	public BlankStaffItem(int tier, Properties properties) {
		super(properties);
		this.tier = tier;
	}

	public int tier() {
		return tier;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer sp && ServerPlayNetworking.canSend(sp, OpenBlankStaffPayload.TYPE)) {
			ServerPlayNetworking.send(sp, new OpenBlankStaffPayload(tier));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("item.arcanum.tier." + tier).withStyle(SpellStaffItem.TIER_COLORS[tier]));
		builder.accept(Component.translatable("item.arcanum.blank_staff.desc").withStyle(ChatFormatting.GRAY));
	}
}
