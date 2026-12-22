package com.tsukanix.arcanum;

import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * À la première connexion dans un monde, le joueur reçoit le bâton (demande de Tommy-Jean : plus de pile de livres ;
 * le sort se choisit dans l'écran des sorts, touche R). Un tag sur le joueur évite de le redonner à chaque connexion.
 * Rien en mode aventure : le premier bâton se fabrique. Les livres de test restent disponibles avec /arcanum books.
 */
public final class StarterBooks {
	private static final String GIVEN_TAG = Arcanum.MOD_ID + ".starter_books_given";

	private StarterBooks() {
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> giveIfNeeded(handler.player));
	}

	private static void giveIfNeeded(ServerPlayer player) {
		if (player.entityTags().contains(GIVEN_TAG) || com.tsukanix.arcanum.progress.Adventure.on(player.level().getServer())) {
			return;
		}
		player.getInventory().add(new ItemStack(ModItems.STAFF));
		player.addTag(GIVEN_TAG);
	}

	/** Vague 11 : donne le bâton maître et un bâton par sort (aussi utilisé par /arcanum staffs et /arcanum books). */
	public static void giveAll(ServerPlayer player) {
		player.getInventory().add(new ItemStack(ModItems.STAFF));
		for (SpellStaffItem staff : ModItems.spellStaffs()) {
			if (!player.getInventory().add(new ItemStack(staff))) {
				Arcanum.LOGGER.warn("Inventaire plein : bâton {} non donné à {}", staff, player.getName().getString());
			}
		}
		player.addTag(GIVEN_TAG);
	}
}
