package com.tsukanix.arcanum.spell;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * Effets temporaires qu'un sort pose sur une entité (IA coupée, sans gravité, invisible), avec retour garanti à la normale.
 *
 * <p>Chaque effet posé ajoute un tag à l'entité. Les tags sont sauvegardés avec elle : si le serveur s'arrête,
 * plante ou décharge le chunk pendant le sort, l'effet est retiré au prochain chargement de l'entité.
 * Seul ce que le sort a changé est remis : un mob déjà sans IA (carte d'aventure) le reste.
 */
public final class EntityHold {
	private static final String NO_AI = "arcanum.hold.no_ai";
	private static final String NO_GRAVITY = "arcanum.hold.no_gravity";
	private static final String INVISIBLE = "arcanum.hold.invisible";

	private EntityHold() {
	}

	/** Libère au chargement les créatures figées par un sort interrompu par un arrêt brutal. */
	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> release(entity));
	}

	/** Coupe l'IA d'un mob. Sans effet sur les autres entités. */
	public static void freezeAi(Entity entity) {
		if (entity instanceof Mob mob && !mob.isNoAi()) {
			mob.setNoAi(true);
			entity.addTag(NO_AI);
		}
	}

	/** Supprime la gravité. Jamais pour un joueur (le drapeau serait sauvegardé avec lui à la déconnexion). */
	public static void noGravity(Entity entity) {
		if (!(entity instanceof Player) && !entity.isNoGravity()) {
			entity.setNoGravity(true);
			entity.addTag(NO_GRAVITY);
		}
	}

	/** Rend une créature invisible, avec une étiquette pour la rendre visible plus tard. */
	public static void hide(Entity entity) {
		if (!entity.isInvisible()) {
			entity.setInvisible(true);
			entity.addTag(INVISIBLE);
		}
	}

	/** Retire tout ce qu'un sort a posé sur cette entité. Sans effet si rien n'a été posé. */
	public static void release(Entity entity) {
		if (entity.removeTag(NO_AI) && entity instanceof Mob mob) {
			mob.setNoAi(false);
		}
		if (entity.removeTag(NO_GRAVITY)) {
			entity.setNoGravity(false);
		}
		if (entity.removeTag(INVISIBLE)) {
			entity.setInvisible(false);
		}
	}
}
