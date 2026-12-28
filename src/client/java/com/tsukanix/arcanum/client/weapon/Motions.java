package com.tsukanix.arcanum.client.weapon;

import java.util.EnumMap;
import java.util.Map;

import com.tsukanix.arcanum.weapon.Stroke;

/**
 * Le mouvement de chaque coup d'arme. Pour en changer un : {@code arc} fend l'air entre deux directions, {@code key} pose l'arme à un
 * endroit à un instant. Les angles sont ceux de {@link Pose}. Un coup touche au moment du clic : l'élan reste donc très court.
 */
final class Motions {
	private static final Map<Stroke, Motion> ALL = new EnumMap<>(Stroke.class);

	static {
		for (Stroke s : Stroke.values()) {
			ALL.put(s, make(s));
		}
	}

	private Motions() {
	}

	static Motion of(Stroke stroke) {
		return ALL.get(stroke);
	}

	/** Une pointe : l'arme recule un peu, part droit devant, et reste tendue un instant. */
	private static Motion thrust(int ticks, double x, double y, double yaw, double pitch, double reach) {
		return new Motion(ticks).key(0.12, new Pose(x + 0.1, y - 0.05, 0.28, yaw, pitch, 0)).key(0.34, new Pose(x, y, -reach, yaw, pitch, 0)).key(0.52, new Pose(x, y, -reach * 0.95, yaw, pitch, 0));
	}

	/** Un arc court : l'élan, la coupe, puis l'arme s'attarde un peu au bout. */
	private static Motion cut(int ticks, double yaw0, double pitch0, double yaw1, double pitch1, double reach) {
		return new Motion(ticks).arc(0.12, 0.58, yaw0, pitch0, yaw1, pitch1, reach);
	}

	/** Une arme lancée : bras en arrière, puis jeté devant. */
	private static Motion hurl(int ticks) {
		return new Motion(ticks).key(0.2, new Pose(0.05, 0.55, 0.35, 0, 150, 0)).key(0.42, new Pose(-0.2, 0.35, -0.55, 0, 10, 0)).key(0.62, new Pose(-0.25, 0.05, -0.5, -5, -35, 0));
	}

	// Pas de « default » : un coup sans mouvement ne compile pas.
	private static Motion make(Stroke s) {
		return switch (s) {
			case REST -> new Motion(4);

			// L'épée : gauche, droite, remontée, pointe.
			case SWORD_LEFT -> cut(8, 80, 18, -80, 8, 0.3);
			case SWORD_RIGHT -> cut(8, -80, 18, 80, 8, 0.3);
			case SWORD_RISE -> cut(8, 55, -45, -35, 85, 0.3);
			case SWORD_THRUST -> thrust(9, -0.34, 0.14, -4, 6, 0.75);
			case SWORD_LUNGE -> new Motion(12).key(0.1, new Pose(-0.1, 0.1, 0.25, 0, 4, 90)).key(0.25, new Pose(-0.36, 0.16, -0.8, -3, 4, 90)).key(0.75, new Pose(-0.36, 0.16, -0.75, -3, 4, 90));

			// La hache : elle s'abat en biais, revient du revers, puis fend de haut en bas.
			case AXE_CHOP -> cut(10, 50, 105, -45, -30, 0.32);
			case AXE_BACKHAND -> cut(10, -75, 30, 75, 5, 0.32);
			case AXE_CLEAVE -> new Motion(12).key(0.16, new Pose(-0.3, 0.55, 0.15, 0, 165, 0)).arc(0.2, 0.5, 0, 150, 0, -45, 0.35).key(0.66, new Pose(-0.3, -0.05, -0.1, 0, -48, 0));
			case AXE_THROW -> hurl(10);

			// La lance : coup haut, coup bas, balayage, puis tout le bras.
			case SPEAR_JAB -> thrust(9, -0.25, 0.3, -2, 2, 0.7);
			case SPEAR_LOW -> thrust(9, -0.2, -0.05, -6, -16, 0.7);
			case SPEAR_SWEEP -> cut(11, 85, 4, -85, 4, 0.25).twoHands();
			case SPEAR_IMPALE -> new Motion(12).key(0.14, new Pose(-0.1, 0.12, 0.5, 0, 0, 0)).key(0.32, new Pose(-0.38, 0.2, -1.05, 0, 3, 0)).key(0.6, new Pose(-0.38, 0.2, -1, 0, 3, 0)).twoHands();
			case SPEAR_CHARGE -> new Motion(17).key(0.08, new Pose(-0.05, 0.15, 0.1, -4, 0, 0)).key(0.18, new Pose(-0.15, 0.17, -0.4, -4, 0, 0)).key(0.8, new Pose(-0.15, 0.17, -0.4, -4, 0, 0)).twoHands().held();

			// La masse : un coup de chaque côté, puis au sol.
			case MACE_LEFT -> cut(12, 75, 70, -60, -5, 0.28);
			case MACE_RIGHT -> cut(12, -75, 70, 60, -5, 0.28);
			case MACE_SLAM -> new Motion(14).key(0.12, new Pose(-0.32, 0.6, 0.1, 0, 140, 0)).arc(0.15, 0.4, 0, 130, 0, -70, 0.3).key(0.62, new Pose(-0.3, -0.12, 0, 0, -72, 0));
			case MACE_LEAP -> new Motion(24).key(0.12, new Pose(-0.3, 0.62, 0.15, 0, 140, 0)).key(0.85, new Pose(-0.3, 0.66, 0.2, 0, 150, 0)).held();

			// Le trident : pointe, râteau, jet.
			case TRIDENT_JAB -> thrust(9, -0.25, 0.25, -3, 4, 0.65);
			case TRIDENT_RAKE -> cut(10, 15, 110, -20, -25, 0.3);
			case TRIDENT_CAST -> hurl(11);
			case TRIDENT_THROW -> hurl(9);
			case TRIDENT_RECALL -> new Motion(12).key(0.2, new Pose(-0.2, 0.3, -0.6, 0, 20, 0)).key(0.6, new Pose(0.05, 0.35, 0.25, 5, 100, 0));

			// L'épée à deux mains : large à gauche, large à droite, tour complet, guillotine.
			case GREATSWORD_LEFT -> cut(14, 105, 22, -100, 4, 0.35).twoHands();
			case GREATSWORD_RIGHT -> cut(14, -105, 22, 100, 4, 0.35).twoHands();
			case GREATSWORD_TURN -> new Motion(14).key(0.1, new Pose(-0.1, 0.15, -0.2, 40, 6, 90)).key(0.7, new Pose(-0.1, 0.15, -0.2, 40, 6, 90).turned(360)).twoHands();
			case GREATSWORD_GUILLOTINE -> new Motion(16).key(0.18, new Pose(-0.45, 0.62, 0.2, 0, 175, 0)).arc(0.22, 0.48, 0, 160, 0, -50, 0.4).key(0.68, new Pose(-0.32, -0.06, -0.1, 0, -52, 0)).twoHands();
			case GREATSWORD_GUARD -> new Motion(40).key(0.08, new Pose(-0.35, 0.42, -0.3, -80, 12, 0)).key(0.92, new Pose(-0.35, 0.42, -0.3, -80, 12, 0)).twoHands().held();

			// Le katana : il tombe, remonte par le même chemin, coupe à plat des deux côtés, puis traverse.
			case KATANA_FALL -> cut(7, 45, 100, -55, -35, 0.3).twoHands();
			case KATANA_RISE -> cut(7, -55, -35, 45, 95, 0.3).twoHands();
			case KATANA_LEFT -> cut(7, 90, 6, -90, 6, 0.34);
			case KATANA_RIGHT -> cut(7, -90, 6, 90, 6, 0.34);
			case KATANA_CUT -> new Motion(11).key(0.1, new Pose(0.05, 0.5, 0.1, 30, 140, 45)).arc(0.12, 0.38, 60, 85, -75, -30, 0.5).key(0.66, new Pose(-0.68, -0.02, -0.15, -78, -32, 50)).twoHands();
			case KATANA_DRAW -> new Motion(17).key(0.12, new Pose(-0.5, 0.16, -0.05, -96, -10, -90)).key(0.47, new Pose(-0.58, 0.14, 0.02, -102, -12, -90)).arc(0.48, 0.66, -100, -4, 95, 14, 0.4)
				.key(0.82, new Pose(0.08, 0.18, 0, 98, 14, -90)).held();

			// La dague : courte et pressée, et le dernier coup tombe comme un pic.
			case DAGGER_STAB -> thrust(6, -0.3, 0.2, -4, 6, 0.6);
			case DAGGER_LEFT -> cut(6, 65, 30, -65, 5, 0.25);
			case DAGGER_RIGHT -> cut(6, -65, 30, 65, 5, 0.25);
			case DAGGER_LOW -> thrust(6, -0.34, -0.04, 6, 26, 0.6);
			case DAGGER_RISE -> cut(6, 10, -50, -10, 100, 0.35);
			case DAGGER_PLUNGE -> new Motion(9).key(0.18, new Pose(-0.15, 0.62, 0.05, 0, -20, 0)).key(0.42, new Pose(-0.32, 0.12, -0.6, 0, -75, 0)).key(0.6, new Pose(-0.32, 0.08, -0.6, 0, -78, 0));
			case DAGGER_STEP -> new Motion(9).key(0.12, new Pose(0.1, 0.1, 0.3, 30, 10, 90)).key(0.35, new Pose(-0.4, 0.24, -0.7, -25, 10, 90)).key(0.6, new Pose(-0.4, 0.24, -0.68, -25, 10, 90));

			// La hache à deux mains : lourde, toujours en grand ; son attaque spéciale tourne avec tout le corps.
			case GREATAXE_LEFT -> cut(15, 100, 40, -90, 0, 0.35).twoHands();
			case GREATAXE_RIGHT -> cut(15, -100, 40, 90, 0, 0.35).twoHands();
			case GREATAXE_FALL -> cut(15, 40, 135, -45, -40, 0.38).twoHands();
			case GREATAXE_EXECUTE -> new Motion(18).key(0.2, new Pose(-0.4, 0.68, 0.25, 0, 190, 0)).arc(0.24, 0.46, 0, 175, 0, -65, 0.42).key(0.72, new Pose(-0.3, -0.12, 0, 0, -68, 0)).twoHands();
			case GREATAXE_WHIRL -> new Motion(9).key(0.02, new Pose(-0.05, 0.12, -0.25, 50, 0, 90)).key(0.67, new Pose(-0.05, 0.12, -0.25, 50, 0, 90).turned(360)).twoHands().held();

			// Les armes à distance : le tir spécial.
			case BOW_LOOSE -> new Motion(10).key(0.2, new Pose(-0.28, 0.3, 0.1, 0, 90, 0)).key(0.35, new Pose(-0.28, 0.34, 0.2, 0, 112, 0)).key(0.55, new Pose(-0.28, 0.28, -0.15, 0, 84, 0));
			case SHORTBOW_FAN -> new Motion(9).key(0.2, new Pose(-0.3, 0.32, 0, -85, 20, 0)).key(0.36, new Pose(-0.3, 0.36, 0.14, -85, 26, 0)).key(0.55, new Pose(-0.3, 0.28, -0.12, -85, 10, 0));
			case LONGBOW_AIM -> new Motion(22).key(0.15, new Pose(-0.3, 0.2, -0.1, 0, 92, 0)).key(0.6, new Pose(-0.3, 0.26, 0.12, 0, 92, 0)).key(0.68, new Pose(-0.3, 0.42, 0.3, 0, 125, 0)).key(0.8, new Pose(-0.3, 0.25, 0, 0, 95, 0)).held();
			case CROSSBOW_KICK -> new Motion(10).key(0.1, new Pose(-0.2, 0.05, 0, 0, 0, 0)).key(0.25, new Pose(-0.2, 0.18, 0.3, 0, 28, 0)).key(0.5, new Pose(-0.2, 0.06, 0.05, 0, 4, 0));

			// La baguette : des gestes du poignet, jamais un coup.
			case WAND_FLICK -> new Motion(6).key(0.15, new Pose(-0.1, 0.25, 0.1, 0, 125, 0)).key(0.45, new Pose(-0.25, 0.18, -0.3, 0, 15, 0)).key(0.6, new Pose(-0.25, 0.18, -0.28, 0, 12, 0));
			case WAND_LEFT -> new Motion(6).key(0.15, new Pose(0.05, 0.2, -0.05, 55, 50, 90)).key(0.5, new Pose(-0.4, 0.2, -0.25, -35, 20, 90));
			case WAND_RIGHT -> new Motion(6).key(0.15, new Pose(-0.45, 0.2, -0.05, -55, 50, -90)).key(0.5, new Pose(-0.05, 0.2, -0.25, 35, 20, -90));
			case WAND_LOOP -> new Motion(7).key(0.12, new Pose(-0.2, 0.1, -0.15, 0, 5, 0)).key(0.25, new Pose(-0.32, 0.22, -0.15, -30, 35, 0)).key(0.38, new Pose(-0.2, 0.34, -0.15, 0, 65, 0))
				.key(0.5, new Pose(-0.08, 0.22, -0.15, 30, 35, 0)).key(0.65, new Pose(-0.22, 0.18, -0.35, 0, 8, 0));
			case WAND_POINT -> thrust(9, -0.28, 0.2, 0, 8, 0.65);
			case WAND_BURST -> new Motion(17).key(0.08, new Pose(-0.1, 0.3, 0.1, 0, 110, 0)).key(0.18, new Pose(-0.35, 0.2, -0.35, -20, 12, 0)).key(0.3, new Pose(-0.25, 0.3, -0.1, 0, 60, 0)).key(0.42, new Pose(-0.25, 0.2, -0.38, 0, 12, 0))
				.key(0.55, new Pose(-0.18, 0.3, -0.1, 0, 60, 0)).key(0.68, new Pose(-0.12, 0.2, -0.38, 20, 12, 0)).held();

			// Le bouclier : droit devant, en crochet, puis tout le poids du corps.
			case SHIELD_BASH -> new Motion(8).key(0.15, new Pose(0, -0.05, 0.15, 0, 0, 0)).key(0.38, new Pose(0, 0.08, -0.45, 0, 0, 0)).key(0.5, new Pose(0, 0.08, -0.42, 0, 0, 0));
			case SHIELD_HOOK -> new Motion(8).key(0.15, new Pose(0.25, 0, 0.1, 35, 0, 0)).key(0.45, new Pose(-0.4, 0.05, -0.4, -35, 0, 0));
			case SHIELD_SHOVE -> new Motion(11).key(0.16, new Pose(0, -0.2, 0.25, 0, -15, 0)).key(0.36, new Pose(-0.1, 0.18, -0.65, 0, 20, 0)).key(0.6, new Pose(-0.1, 0.18, -0.6, 0, 18, 0));
			case SHIELD_CHARGE -> new Motion(14).key(0.12, new Pose(-0.15, 0.05, -0.35, 0, -8, 0)).key(0.8, new Pose(-0.15, 0.05, -0.35, 0, -8, 0)).held();

			case INVOKE -> new Motion(14).key(0.2, new Pose(-0.3, 0.55, -0.1, 0, 92, 0)).key(0.7, new Pose(-0.3, 0.6, -0.1, 0, 92, 0));
		};
	}
}
