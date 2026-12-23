package com.tsukanix.arcanum.spell;

/**
 * Réglage unique des dégâts des sorts (vague 5, docs/PROMPT-SPECTACLE.md) : chaque sort passe par
 * {@link SpellContext#damage}, qui multiplie la valeur de base. Les valeurs de base restent celles du design.
 * Réglé par {@code damageMultiplier} dans {@code config/arcanum.properties} ({@link com.tsukanix.arcanum.ArcanumConfig}).
 */
public final class SpellDamage {
	/** ×2,5 : un sort chargé à fond tue un joueur sans armure (demande de Tsukanix). */
	public static final float DEFAULT_MULTIPLIER = 2.5F;
	private static float multiplier = DEFAULT_MULTIPLIER;

	private SpellDamage() {
	}

	/** Multiplicateur de tous les dégâts de sorts. */
	public static float multiplier() {
		return multiplier;
	}

	/** Change le multiplicateur ({@code damageMultiplier} du fichier de réglages) ; jamais négatif. */
	public static void setMultiplier(float value) {
		multiplier = Math.max(0F, value);
	}
}
