package com.tsukanix.arcanum;

import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Tomes;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * À la première connexion en créatif dans un monde, le joueur reçoit le bâton maître (demande de Tommy-Jean : plus de pile de livres ;
 * le sort se choisit dans l'écran des sorts, touche R). Un tag sur le joueur évite de le redonner à chaque connexion.
 * Rien en survie (demande de Tsukanix : ce bâton est réservé au créatif) ni en mode aventure : le premier bâton se fabrique. Tous les bâtons restent disponibles avec /arcanum staffs.
 * (Le nom de la classe date des livres de sorts, remplacés par les bâtons en vague 11.)
 */
public final class StarterBooks {
	private static final String GIVEN_TAG = Arcanum.MOD_ID + ".starter_books_given";

	private StarterBooks() {
	}

	private static final String GUIDE_TAG = "arcanum.guide_given";

	/** Donne le bâton de départ à la connexion (voir {@link StarterBooks}). */
	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> giveIfNeeded(handler.player));
	}

	/** Le livre de recettes ne montre que ce qui est « appris » : toutes nos recettes le sont dès l'arrivée. */
	private static void teach(ServerPlayer player) {
		player.awardRecipes(player.level().getServer().getRecipeManager().getRecipes().stream().filter(r -> r.id().identifier().getNamespace().equals(Arcanum.MOD_ID)).toList());
	}

	private static void giveIfNeeded(ServerPlayer player) {
		teach(player);
		if (player.entityTags().contains(GIVEN_TAG)) {
			return;
		}
		if (Adventure.on(player.level().getServer())) {
			if (player.addTag(GUIDE_TAG)) { // en aventure : seulement le grimoire, une fois
				player.getInventory().add(new ItemStack(Tomes.GRIMOIRE));
			}
			return;
		}
		if (player.isCreative()) {
			player.getInventory().add(new ItemStack(ModItems.STAFF));
			player.addTag(GIVEN_TAG);
		}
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
