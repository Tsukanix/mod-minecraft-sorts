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
 * <li>{@code thunderDragon.damage}, {@code spectralColossus.slashDamage}, {@code spectralColossus.breathDamage},
 * {@code titanDrill.damage} : dégâts de base de la vague 8 ;</li>
 * <li>{@code titanDrill.terrain}, {@code titanDrill.music}, {@code titanDrill.fx} : la Foreuse titan creuse-t-elle son tunnel ?
 * a-t-elle sa musique ? densité de ses effets, de 1 à 3 (true, true, 2) ;</li>
 * <li>{@code singularity.terrain}, {@code singularity.escape}, {@code singularity.music}, {@code singularity.fx} : la Singularité
 * arrache-t-elle les blocs ? son lanceur fait-il un saut de recul ? musique ? densité des effets, de 1 à 3 (true, true, true, 2) ;</li>
 * <li>{@code cosmicGoal.damage}, {@code cosmicGoal.terrain}, {@code cosmicGoal.music} : But cosmique (86, true, true) ;</li>
 * <li>{@code city.pregenerate} : générer toute la métropole à la création d'un monde « Royaume médiéval » ? (true) ;</li>
 * <li>{@code stolenMoon.damage}, {@code stolenMoon.pillarDamage} : Lune volée (impact, pilier de glace de la touche Q) ;</li>
 * <li>{@code stolenMoon.terrain} : la Lune volée change-t-elle la surface en glace ? (true) ;</li>
 * <li>{@code fx.clearAim} : pendant qu'un sort est maintenu, ne pas envoyer au lanceur les particules qui passent juste
 * devant ses yeux, pour qu'il voie où il va et où il vise (vague 9) ? (true) ;</li>
 * <li>{@code spellMusic} : toutes les musiques de sorts ; false les coupe toutes, quels que soient les réglages
 * {@code <sort>.music} (true) ;</li>
 * <li>{@code stolenSun.music} : la musique du Soleil volé (true) ;</li>
 * <li>{@code stolenSun.wasteland} : terre brûlée et ruines sur 1000 blocs autour du cratère du Soleil volé (true).</li>
 * </ul>
 */
public final class ArcanumConfig {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("arcanum.properties");
	private static final Map<String, String> DEFAULTS = new LinkedHashMap<>();

	static {
		DEFAULTS.put("singularity.music", "true");
		DEFAULTS.put("singularity.escape", "true");
		DEFAULTS.put("singularity.terrain", "true");
		DEFAULTS.put("singularity.fx", "2");
		DEFAULTS.put("damageMultiplier", Float.toString(SpellDamage.DEFAULT_MULTIPLIER));
		DEFAULTS.put("terrain", "true");
		DEFAULTS.put("thunderDragon.damage", "48");
		DEFAULTS.put("spectralColossus.breathDamage", "6");
		DEFAULTS.put("spectralColossus.slashDamage", "20");
		DEFAULTS.put("titanDrill.damage", "134");
		DEFAULTS.put("titanDrill.music", "true");
		DEFAULTS.put("titanDrill.fx", "2");
		DEFAULTS.put("titanDrill.terrain", "true");
		DEFAULTS.put("city.pregenerate", "true");
		DEFAULTS.put("stolenMoon.damage", "40");
		DEFAULTS.put("stolenMoon.pillarDamage", "24");
		DEFAULTS.put("stolenMoon.terrain", "true");
		DEFAULTS.put("fx.clearAim", "true");
		DEFAULTS.put("spellMusic", "true");
		DEFAULTS.put("stolenSun.music", "true");
		DEFAULTS.put("stolenSun.wasteland", "true");
		DEFAULTS.put("cosmicGoal.damage", "86");
		DEFAULTS.put("cosmicGoal.music", "true");
		DEFAULTS.put("cosmicGoal.terrain", "true");
	}

	/** Refonte du 24 décembre 2026 : anciennes valeurs d'usine. Un fichier qui les a encore prend les nouvelles, une seule fois. */
	private static final Map<String, String> BEFORE_REWORK = Map.of("thunderDragon.damage", "18", "titanDrill.damage", "40", "cosmicGoal.damage", "40");
	private static final String REWORK = "refonte.2026-12";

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
			if (!VALUES.containsKey(REWORK)) {
				BEFORE_REWORK.forEach((key, old) -> VALUES.remove(key, old)); // remplies juste après par les nouvelles valeurs
				VALUES.setProperty(REWORK, "true");
				missing = true;
			}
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

	/** Réglage commun : false coupe toutes les musiques de sorts, en plus des réglages propres à chaque sort. */
	public static boolean spellMusic() {
		return flag("spellMusic");
	}

	/** Musique de la Singularité ? */
	public static boolean singularityMusic() { return spellMusic() && flag("singularity.music"); }

	/** Singularité : le lanceur fait-il un saut de recul à l'ouverture ? */
	public static boolean singularityEscape() { return flag("singularity.escape"); }

	/** Singularité : arrache-t-elle les blocs ? */
	public static boolean singularityTerrain() { return terrain() && flag("singularity.terrain"); }

	/** Singularité : densité des effets, de 1 (léger) à 3 (dense). */
	public static int singularityFx() { return Math.clamp((int) number("singularity.fx"), 1, 3); }

	/** Vague 9 : vue dégagée pendant la charge (voir SpellViewGuard). */
	public static boolean clearAim() {
		return flag("fx.clearAim");
	}

	/** Vague 9 : musique du Soleil volé. */
	public static boolean stolenSunMusic() {
		return spellMusic() && flag("stolenSun.music");
	}

	/** Soleil volé : terre brûlée sur 1000 blocs autour du cratère (et bâtiments en ruine) ? */
	public static boolean stolenSunWasteland() {
		return flag("stolenSun.wasteland") && terrain();
	}

	/** Les sorts peuvent-ils modifier le terrain ? */
	public static boolean terrain() {
		return flag("terrain");
	}

	/** Dégâts de base du Dragon-Tonnerre, avant {@code damageMultiplier}. */
	public static float thunderDragonDamage() {
		return number("thunderDragon.damage");
	}

	/** Dégâts de base du souffle du Colosse spectral, avant {@code damageMultiplier}. */
	public static float colossusBreathDamage() {
		return number("spectralColossus.breathDamage");
	}

	/** Dégâts de base du coup d'épée du Colosse spectral, avant {@code damageMultiplier}. */
	public static float colossusSlashDamage() {
		return number("spectralColossus.slashDamage");
	}

	/** Dégâts de base de la Foreuse titan, avant {@code damageMultiplier}. */
	public static float titanDrillDamage() {
		return number("titanDrill.damage");
	}

	/** Musique de la Foreuse titan ? */
	public static boolean titanDrillMusic() {
		return spellMusic() && flag("titanDrill.music");
	}

	/** Densité côté serveur, de 1 (réduite) à 3 (haute). */
	public static int drillFx() {
		return Math.clamp((int) number("titanDrill.fx"), 1, 3);
	}

	/** Royaume médiéval : générer toute la métropole pendant l'écran de chargement d'un monde neuf. */
	public static boolean cityPregenerate() {
		return flag("city.pregenerate");
	}

	/** La Foreuse titan creuse-t-elle son tunnel ? */
	public static boolean titanDrillTerrain() {
		return flag("titanDrill.terrain") && terrain();
	}

	/** Dégâts de base de l'impact de la Lune volée, avant {@code damageMultiplier}. */
	public static float stolenMoonDamage() {
		return number("stolenMoon.damage");
	}

	/** Dégâts de base du pilier de glace (touche Q), avant {@code damageMultiplier}. */
	public static float moonPillarDamage() {
		return number("stolenMoon.pillarDamage");
	}

	/** La Lune volée change-t-elle la surface en glace ? */
	public static boolean stolenMoonTerrain() {
		return flag("stolenMoon.terrain") && terrain();
	}

	/** Dégâts de base du But cosmique, avant {@code damageMultiplier}. */
	public static float cosmicGoalDamage() {
		return number("cosmicGoal.damage");
	}

	/** Chanson du But cosmique ? */
	public static boolean cosmicGoalMusic() {
		return spellMusic() && flag("cosmicGoal.music");
	}

	/** Le But cosmique creuse-t-il son cratère ? */
	public static boolean cosmicGoalTerrain() {
		return flag("cosmicGoal.terrain") && terrain();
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
