package com.tsukanix.arcanum.item;

import net.minecraft.world.item.Item;

/**
 * Bâton d'arcaniste (docs/DESIGN-SORTS.md §2.1). On lance uniquement avec lui en main principale.
 * Les entrées (clic droit / gauche, molette) sont lues côté client et envoyées par paquets (network/).
 * L'objet lui-même ne fait rien au clic droit.
 */
public class StaffItem extends Item {
	public StaffItem(Item.Properties properties) {
		super(properties);
	}
}
