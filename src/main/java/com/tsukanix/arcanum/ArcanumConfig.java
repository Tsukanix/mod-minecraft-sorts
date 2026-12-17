package com.tsukanix.arcanum;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

import com.tsukanix.arcanum.spell.SpellDamage;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Réglages du serveur (vague 8, docs/PROMPT-VAGUE8.md) : {@code config/arcanum.properties}, créé avec les valeurs par
 * défaut au premier lancement. Les dégâts sont des valeurs de base, multipliées par {@code damageMultiplier}.
 * <ul>
 * <li>{@code damageMultiplier} : multiplicateur de tous les dégâts des sorts (2,5) ;</li>
 * <li>{@code terrain} : les sorts peuvent-ils modifier le terrain (casser, geler, creuser…) ? (true) ;</li>
 * <li>{@code thunderDragon.damage}, {@code spectralColossus.punchDamage}, {@code spectralColossus.slashDamage},
 * {@code titanDrill.damage} : dégâts de base de la vague 8 ;</li>
 * <li>{@code titanDrill.terrain} : la Foreuse titan creuse-t-elle son tunnel ? (true).</li>
 * </ul>
 */
public final class ArcanumConfig {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("arcanum.properties");
	private static final Map<String, String> DEFAULTS = new LinkedHashMap<>();

	static {
		DEFAULTS.put("damageMultiplier", Float.toString(SpellDamage.DEFAULT_MULTIPLIER));
		DEFAULTS.put("terrain", "true");
		DEFAULTS.put("thunderDragon.damage", "18");
		DEFAULTS.put("spectralColossus.punchDamage", "8");
		DEFAULTS.put("spectralColossus.slashDamage", "20");
		DEFAULTS.put("titanDrill.damage", "40");
		DEFAULTS.put("titanDrill.terrain", "true");
	}

	private static final Properties VALUES = new Properties();

	private ArcanumConfig() {
	}

	/** Lit le fichier (le crée s'il manque) et applique le multiplicateur de dégâts. */
	public static void load() {
		VALUES.clear();
		try {
			if (Files.exists(FILE)) {
				try (Reader r = Files.newBufferedReader(FILE)) {
					VALUES.load(r);
				}
			}
			boolean missing = false;
			for (Map.Entry<String, String> e : DEFAULTS.entrySet()) {
				if (!VALUES.containsKey(e.getKey())) {
					VALUES.setProperty(e.getKey(), e.getValue());
					missing = true;
				}
			}
			if (missing) {
				Files.createDirectories(FILE.getParent());
				try (Writer w = Files.newBufferedWriter(FILE)) {
					VALUES.store(w, "Arcanum (serveur) : dégâts de base des sorts (multipliés par damageMultiplier) et terrain"
						+ " (terrain=false : aucun sort ne modifie les blocs)");
				}
			}
		} catch (IOException e) {
			Arcanum.LOGGER.warn("Réglages d'Arcanum illisibles ({}), valeurs par défaut", FILE, e);
		}
		SpellDamage.setMultiplier(number("damageMultiplier"));
	}

	/** Les sorts peuvent-ils modifier le terrain ? */
	public static boolean terrain() {
		return flag("terrain");
	}

	public static float thunderDragonDamage() {
		return number("thunderDragon.damage");
	}

	public static float colossusPunchDamage() {
		return number("spectralColossus.punchDamage");
	}

	public static float colossusSlashDamage() {
		return number("spectralColossus.slashDamage");
	}

	public static float titanDrillDamage() {
		return number("titanDrill.damage");
	}

	public static boolean titanDrillTerrain() {
		return flag("titanDrill.terrain") && terrain();
	}

	private static float number(String key) {
		String fallback = DEFAULTS.get(key);
		try {
			return Math.max(0F, Float.parseFloat(VALUES.getProperty(key, fallback).trim()));
		} catch (NumberFormatException e) {
			return Float.parseFloat(fallback);
		}
	}

	private static boolean flag(String key) {
		return !"false".equalsIgnoreCase(VALUES.getProperty(key, DEFAULTS.get(key)).trim());
	}
}
