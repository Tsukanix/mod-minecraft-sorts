package com.tsukanix.arcanum.weapon;

import java.util.function.Consumer;

import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * La baguette : clic gauche, un trait gratuit et immédiat ; clic droit, le petit sort posé dedans à la table d'infusion. Les grands sorts
 * la briseraient : ils demandent un bâton.
 */
public final class WandItem extends Item {
	/** Le plus grand tier qu'elle supporte. */
	public static final int MAX_TIER = 2;

	WandItem(Properties properties) {
		super(properties);
	}

	/** Cet objet peut-il porter ce sort ? Tout objet le peut, sauf la baguette avec un grand sort. */
	public static boolean bears(ItemStack stack, Spell spell) {
		return !(stack.getItem() instanceof WandItem) || SpellTiers.of(spell) <= MAX_TIER;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
		out.accept(Component.translatable("item.arcanum.wand.desc").withStyle(ChatFormatting.GRAY));
	}
}
