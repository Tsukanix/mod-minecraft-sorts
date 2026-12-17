package com.tsukanix.arcanum.item;

import java.util.function.Consumer;

import com.tsukanix.arcanum.spell.Spell;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Vague 11 (demande de Tsukanix) : bâton d'un seul sort, à la place des livres. Il lance toujours son sort (pas d'écran
 * de choix) et a un nombre de lancements limité ({@link StaffCharges}), affiché dans l'info-bulle et par une barre sous
 * l'objet. Le bâton maître ({@link ModItems#STAFF}) garde tous les sorts, sans limite.
 */
public class SpellStaffItem extends StaffItem {
	private final Spell spell;

	public SpellStaffItem(Spell spell, Properties properties) {
		super(properties);
		this.spell = spell;
	}

	public Spell spell() {
		return spell;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		String key = "spell." + spell.id().getNamespace() + "." + spell.id().getPath();
		builder.accept(Component.translatable(key + ".desc").withStyle(ChatFormatting.GRAY));
		int left = StaffCharges.left(stack);
		builder.accept(Component.translatable("item.arcanum.staff.charges", left, StaffCharges.max(stack))
			.withStyle(left > 0 ? ChatFormatting.AQUA : ChatFormatting.RED));
		if (left <= 0) {
			builder.accept(Component.translatable("item.arcanum.staff.empty").withStyle(ChatFormatting.DARK_RED));
		}
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13F * StaffCharges.left(stack) / StaffCharges.max(stack));
	}

	@Override
	public int getBarColor(ItemStack stack) {
		// Bleu clair quand le bâton est plein, violet quand il se vide.
		float f = StaffCharges.left(stack) / (float) StaffCharges.max(stack);
		return Mth.hsvToRgb(0.55F + (1F - f) * 0.25F, 0.7F, 1F);
	}
}