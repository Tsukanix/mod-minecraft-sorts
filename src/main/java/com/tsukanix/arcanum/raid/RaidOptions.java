package com.tsukanix.arcanum.raid;

import java.util.Locale;

/** Réglages d'un raid, choisis par l'hôte. */
public record RaidOptions(String raid, Variant variant, Difficulty difficulty) {
	public enum Variant {
		/** Toutes les étapes, puis le boss. */
		FULL,
		/** Le boss seul, pour s'entraîner : pas de récompense. */
		BOSS,
		/** Des vagues de plus en plus dures. */
		WAVES,
		/** Un cristal à défendre. */
		DEFENSE,
		/** Deux équipes, chacune dans sa copie de la carte : la plus rapide gagne. */
		RACE;

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Variant byId(String id) {
			for (Variant v : values()) {
				if (v.id().equals(id)) {
					return v;
				}
			}
			return FULL;
		}
	}

	/**
	 * @param health vie des créatures
	 * @param damage dégâts reçus par les joueurs
	 * @param tries essais par étape avant de perdre le raid
	 */
	public enum Difficulty {
		NORMAL(1, 1, 6), HEROIC(1.6F, 1.25F, 4), MYTHIC(2.4F, 1.5F, 3);

		public final float health;
		public final float damage;
		public final int tries;

		Difficulty(float health, float damage, int tries) {
			this.health = health;
			this.damage = damage;
			this.tries = tries;
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Difficulty byId(String id) {
			for (Difficulty d : values()) {
				if (d.id().equals(id)) {
					return d;
				}
			}
			return NORMAL;
		}
	}
}
