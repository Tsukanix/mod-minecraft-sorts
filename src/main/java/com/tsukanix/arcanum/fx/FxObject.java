package com.tsukanix.arcanum.fx;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;

/**
 * Un effet animé (cercle, débris…) fait d'une ou plusieurs entités d'affichage.
 * Mis à jour chaque tick par {@link Fx} ; supprimé quand {@link #tick} retourne false.
 */
public abstract class FxObject {
	protected final ServerLevel level;
	protected final FxScope scope;
	final List<Display> entities = new ArrayList<>();
	/** Ticks depuis la création. */
	protected int age;
	private boolean removed;

	protected FxObject(ServerLevel level, FxScope scope) {
		this.level = level;
		this.scope = scope;
	}

	/** Un tick d'animation. Retourner false pour supprimer l'effet. */
	protected abstract boolean tick();

	/**
	 * Le sort propriétaire s'est terminé. Par défaut : suppression immédiate.
	 * Un cercle lance plutôt son animation de fermeture, un débris finit sa trajectoire.
	 */
	protected void onScopeClosed() {
		removeNow();
	}

	/** L'effet a-t-il fini de disparaître ? Ne plus s'en servir ensuite. */
	public boolean isRemoved() {
		return removed;
	}

	/** Mise à jour d'animation ce tick-ci ? (toutes les {@link Fx#UPDATE_INTERVAL} ticks, et au premier tick) */
	protected boolean isUpdateTick() {
		return age == 1 || age % Fx.UPDATE_INTERVAL == 0;
	}

	final boolean tickInternal() {
		if (removed) {
			return false;
		}
		age++;
		return tick();
	}

	/** Supprime tout de suite toutes les entités de l'effet. */
	public final void removeNow() {
		if (removed) {
			return;
		}
		removed = true;
		for (Display d : entities) {
			Fx.discard(d);
		}
		entities.clear();
		if (scope != null) {
			scope.forget(this);
		}
	}
}
