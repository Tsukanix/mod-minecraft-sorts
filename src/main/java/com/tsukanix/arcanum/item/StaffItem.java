package com.tsukanix.arcanum.item;

import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.spell.Spell;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Bâton d'arcaniste (docs/DESIGN-SORTS.md §2.1). On lance uniquement avec lui en main principale.
 * Les entrées (clic droit / gauche, molette) sont lues côté client et envoyées par paquets (network/).
 * L'objet lui-même ne fait rien au clic droit.
 */
public class StaffItem extends Item {
	public StaffItem(Item.Properties properties) {
		super(properties);
	}

	/** Vague 11 : bâton maître ou bâton d'un sort ({@link SpellStaffItem}). */
	public static boolean isStaff(ItemStack stack) {
		return stack.getItem() instanceof StaffItem;
	}

	/** Le sort d'un bâton dédié ou d'un objet infusé, ou null pour le bâton maître (et tout autre objet). */
	public static Spell spellOf(ItemStack stack) {
		return stack.getItem() instanceof SpellStaffItem staff ? staff.spell() : Infusion.spellOf(stack);
	}
}
