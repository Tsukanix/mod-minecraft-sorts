package com.tsukanix.arcanum.weapon;

import java.util.List;

import com.tsukanix.arcanum.skill.Tree;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * Quel mouvement montrer pour quel coup. Rien ici ne change un dégât : le client qui clique montre le mouvement tout de suite, le serveur
 * le montre aux autres, et le serveur choisit seul ceux des attaques spéciales.
 */
public final class Strokes {
	/** Un joueur ne peut pas montrer plus d'un coup dans ce temps : personne n'inonde ses voisins de paquets. */
	private static final int CLICK_EVERY = 3;

	/**
	 * Les coups d'une arme.
	 *
	 * @param steps les coups de la suite, dans l'ordre, avant le dernier
	 * @param last le dernier coup
	 * @param special l'attaque spéciale
	 */
	public record Kit(List<Stroke> steps, Stroke last, Stroke special) {
	}

	private Strokes() {
	}

	/** Les coups de cette arme, ou null pour un métier. */
	public static @Nullable Kit of(Tree tree) {
		return switch (tree) {
			case SWORD -> new Kit(List.of(Stroke.SWORD_LEFT, Stroke.SWORD_RIGHT, Stroke.SWORD_RISE), Stroke.SWORD_THRUST, Stroke.SWORD_LUNGE);
			case AXE -> new Kit(List.of(Stroke.AXE_CHOP, Stroke.AXE_BACKHAND), Stroke.AXE_CLEAVE, Stroke.AXE_THROW);
			case SPEAR -> new Kit(List.of(Stroke.SPEAR_JAB, Stroke.SPEAR_LOW, Stroke.SPEAR_SWEEP), Stroke.SPEAR_IMPALE, Stroke.SPEAR_CHARGE);
			case MACE -> new Kit(List.of(Stroke.MACE_LEFT, Stroke.MACE_RIGHT), Stroke.MACE_SLAM, Stroke.MACE_LEAP);
			case TRIDENT -> new Kit(List.of(Stroke.TRIDENT_JAB, Stroke.TRIDENT_RAKE), Stroke.TRIDENT_CAST, Stroke.TRIDENT_THROW);
			case GREATSWORD -> new Kit(List.of(Stroke.GREATSWORD_LEFT, Stroke.GREATSWORD_RIGHT, Stroke.GREATSWORD_TURN), Stroke.GREATSWORD_GUILLOTINE, Stroke.GREATSWORD_GUARD);
			case KATANA -> new Kit(List.of(Stroke.KATANA_FALL, Stroke.KATANA_RISE, Stroke.KATANA_LEFT, Stroke.KATANA_RIGHT), Stroke.KATANA_CUT, Stroke.KATANA_DRAW);
			case DAGGER -> new Kit(List.of(Stroke.DAGGER_STAB, Stroke.DAGGER_LEFT, Stroke.DAGGER_RIGHT, Stroke.DAGGER_LOW, Stroke.DAGGER_RISE), Stroke.DAGGER_PLUNGE, Stroke.DAGGER_STEP);
			case GREATAXE -> new Kit(List.of(Stroke.GREATAXE_LEFT, Stroke.GREATAXE_RIGHT, Stroke.GREATAXE_FALL), Stroke.GREATAXE_EXECUTE, Stroke.GREATAXE_WHIRL);
			case WAND -> new Kit(List.of(Stroke.WAND_FLICK, Stroke.WAND_LEFT, Stroke.WAND_RIGHT, Stroke.WAND_LOOP), Stroke.WAND_POINT, Stroke.WAND_BURST);
			case SHIELD -> new Kit(List.of(Stroke.SHIELD_BASH, Stroke.SHIELD_HOOK), Stroke.SHIELD_SHOVE, Stroke.SHIELD_CHARGE);
			case BOW -> new Kit(List.of(), Stroke.REST, Stroke.BOW_LOOSE);
			case SHORTBOW -> new Kit(List.of(), Stroke.REST, Stroke.SHORTBOW_FAN);
			case LONGBOW -> new Kit(List.of(), Stroke.REST, Stroke.LONGBOW_AIM);
			case CROSSBOW -> new Kit(List.of(), Stroke.REST, Stroke.CROSSBOW_KICK);
			default -> null;
		};
	}

	/** Le mouvement du coup qui suit {@code step} coups déjà donnés, dans une suite de cette longueur ; null si l'arme ne frappe pas de près. */
	public static @Nullable Stroke next(Tree tree, int step, int length) {
		Kit kit = of(tree);
		if (kit == null || kit.steps.isEmpty()) {
			return null;
		}
		return length > 0 && step >= length - 1 ? kit.last : kit.steps.get(step % kit.steps.size());
	}

	/** Sans suite en cours (pas encore apprise, ou des coups dans le vide), les coups simples alternent. Le tour complet se mérite. */
	public static @Nullable Stroke free(Tree tree, int count) {
		Kit kit = of(tree);
		if (kit == null || kit.steps.isEmpty()) {
			return null;
		}
		List<Stroke> plain = kit.steps.stream().filter(s -> s != Stroke.GREATSWORD_TURN).toList();
		return plain.get(count % plain.size());
	}

	/** Le client peut-il annoncer lui-même ce coup avec cette arme ? */
	static boolean clicked(@Nullable Tree tree, Stroke stroke) {
		Kit kit = tree == null || tree == Tree.WAND ? null : of(tree);
		return kit != null && !kit.steps.isEmpty() && (kit.steps.contains(stroke) || kit.last == stroke);
	}

	/** Avec deux dagues, ces coups se donnent des deux mains à la fois. */
	public static boolean both(Stroke stroke) {
		return stroke == Stroke.DAGGER_PLUNGE || stroke == Stroke.DAGGER_STEP;
	}

	/** Montre ce mouvement à tous, joueur compris. */
	static void play(ServerPlayer p, Stroke stroke) {
		send(p, p, stroke, false);
		show(p, stroke, false);
	}

	/** Un clic d'attaque : son auteur voit déjà le mouvement, on le montre aux autres. */
	static void click(ServerPlayer p, Stroke stroke, boolean off) {
		ArmsState s = ArmsState.of(p);
		if (p.isSpectator() || !p.isAlive() || !clicked(Arms.held(p), stroke) || ArmsState.now() - s.strokeAt < CLICK_EVERY) {
			return;
		}
		s.strokeAt = ArmsState.now();
		show(p, stroke, off && Twin.daggers(p));
	}

	private static void show(ServerPlayer p, Stroke stroke, boolean off) {
		for (ServerPlayer near : PlayerLookup.tracking(p)) {
			if (near != p) {
				send(near, p, stroke, off);
			}
		}
	}

	private static void send(ServerPlayer to, ServerPlayer who, Stroke stroke, boolean off) {
		if (ServerPlayNetworking.canSend(to, StrokePayload.TYPE)) {
			ServerPlayNetworking.send(to, new StrokePayload(who.getId(), stroke, off));
		}
	}
}
