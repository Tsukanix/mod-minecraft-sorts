package com.tsukanix.arcanum;

import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellBookItem;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * À la première connexion dans un monde, le joueur reçoit le bâton (demande de Tommy-Jean : plus de pile de livres ;
 * le sort se choisit dans l'écran des sorts, touche R). Un tag sur le joueur évite de le redonner à chaque connexion.
 * Les livres de test restent disponibles avec /arcanum books.
 */
public final class StarterBooks {
	private static final String GIVEN_TAG = Arcanum.MOD_ID + ".starter_books_given";

	private StarterBooks() {
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> giveIfNeeded(handler.player));
	}

	private static void giveIfNeeded(ServerPlayer player) {
		if (player.entityTags().contains(GIVEN_TAG)) {
			return;
		}
		player.getInventory().add(new ItemStack(ModItems.STAFF));
		player.addTag(GIVEN_TAG);
	}

	/** Donne le bâton et un livre par sort (aussi utilisé par /arcanum books). */
	public static void giveAll(ServerPlayer player) {
		player.getInventory().add(new ItemStack(ModItems.STAFF));
		for (SpellBookItem book : ModItems.spellBooks()) {
			ItemStack stack = new ItemStack(book);
			if (!player.getInventory().add(stack)) {
				Arcanum.LOGGER.warn("Inventaire plein : livre {} non donné à {}", book, player.getName().getString());
			}
		}
		player.addTag(GIVEN_TAG);
	}
}
