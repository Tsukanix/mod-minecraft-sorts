package com.tsukanix.arcanum.item;

import java.util.Locale;
import java.util.function.Consumer;

import com.tsukanix.arcanum.block.RechargeTable;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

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

	/** Le seul sort que lance ce bâton. */
	public Spell spell() {
		return spell;
	}

	/** Couleur du tier dans l'info-bulle (1 à 4). */
	public static final ChatFormatting[] TIER_COLORS = { ChatFormatting.WHITE, ChatFormatting.GREEN, ChatFormatting.AQUA,
		ChatFormatting.LIGHT_PURPLE, ChatFormatting.GOLD };

	/** « Bâton : World Tree (bêta) » tant que le sort n'est pas officiel. */
	@Override
	public Component getName(ItemStack stack) {
		Component name = super.getName(stack);
		return SpellTiers.beta(spell) ? Component.translatable(Spell.BETA_KEY, name) : name;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		String key = "spell." + spell.id().getNamespace() + "." + spell.id().getPath();
		int tier = SpellTiers.of(spell);
		if (tier > 0) {
			builder.accept(Component.translatable("item.arcanum.tier." + tier).withStyle(TIER_COLORS[tier]));
		}
		builder.accept(Component.translatable(key + ".desc").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.translatable(key + ".origin").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
		// Vague 12 : fiche du sort (dégâts, défense, durée, recharge).
		builder.accept(Component.translatable("item.arcanum.staff.damage", Component.translatable(key + ".damage")).withStyle(ChatFormatting.RED));
		builder.accept(Component.translatable("item.arcanum.staff.defense", Component.translatable(key + ".defense")).withStyle(ChatFormatting.BLUE));
		builder.accept(Component.translatable("item.arcanum.staff.duration", Component.translatable(key + ".duration")).withStyle(ChatFormatting.GOLD));
		int cooldown = StaffCharges.cooldownFor(stack, spell);
		builder.accept((cooldown > 0
			? Component.translatable("item.arcanum.staff.recharge", String.format(Locale.ROOT, cooldown % 20 == 0 ? "%.0f" : "%.1f", cooldown / 20.0))
			: Component.translatable("item.arcanum.staff.no_recharge")).withStyle(ChatFormatting.YELLOW));
		int upgrades = StaffCharges.upgrades(stack);
		if (upgrades > 0) {
			builder.accept(Component.translatable("item.arcanum.staff.upgrades", upgrades, StaffCharges.UPGRADES).withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		if (StaffCharges.unlimited(stack)) {
			builder.accept(Component.translatable("item.arcanum.staff.unlimited").withStyle(ChatFormatting.AQUA));
			return;
		}
		int left = StaffCharges.left(stack);
		builder.accept(Component.translatable("item.arcanum.staff.charges", left, StaffCharges.max(stack))
			.withStyle(left > 0 ? ChatFormatting.AQUA : ChatFormatting.RED));
		if (tier > 0) {
			builder.accept(Component.translatable("item.arcanum.staff.refill_with", RechargeTable.describe(tier))
				.withStyle(ChatFormatting.DARK_AQUA));
		}
		if (left <= 0) {
			builder.accept(Component.translatable("item.arcanum.staff.empty").withStyle(ChatFormatting.DARK_RED));
		}
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return !StaffCharges.unlimited(stack);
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
