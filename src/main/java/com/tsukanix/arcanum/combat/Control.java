package com.tsukanix.arcanum.combat;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.progress.Relics;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * Contrôle juste : après un gel, une aspiration ou un étourdissement, la cible est protégée quelques secondes. Un sort qui
 * tient une créature appelle {@link #hold} à chaque tick ; faux = elle est protégée, il doit la laisser.
 *
 * <p>Seuls les joueurs et les créatures de raid sont protégés : les autres monstres restent contrôlables sans limite.
 */
public final class Control {
	private static final Identifier ROOT = Arcanum.id("combat_root");
	/** Un contrôle est fini quand personne ne tient plus la cible depuis ce temps. */
	private static final int GAP = 3;

	private Control() {
	}

	private static boolean applies(LivingEntity e) {
		return e instanceof Player || CombatRules.raids(e);
	}

	/** Protégée contre un nouveau contrôle ? */
	public static boolean immune(LivingEntity e) {
		if (!applies(e)) {
			return false;
		}
		CombatState s = CombatState.get(e);
		return s != null && s.now() < s.immuneUntil;
	}

	/** {@code source} tient cette cible pendant ce tick. Faux si elle est protégée, ou déjà tenue par autre chose. */
	public static boolean hold(LivingEntity e, Object source) {
		if (!applies(e)) {
			return true;
		}
		CombatState s = CombatState.of(e);
		if (s.now() < s.immuneUntil || s.heldBy != null && s.heldBy != source) {
			return false;
		}
		s.heldBy = source;
		s.heldAt = s.now();
		return true;
	}

	/** Relâche tout de suite : la protection commence. */
	public static void free(LivingEntity e, Object source) {
		CombatState s = CombatState.get(e);
		if (s != null && s.heldBy == source) {
			release(e, s);
		}
	}

	private static void release(LivingEntity e, CombatState s) {
		s.heldBy = null;
		s.immuneUntil = s.now() + CombatRules.of(e).immunityTicks();
	}

	/** Cloue sur place pendant {@code ticks} (marche et saut) ; faux si la cible est protégée. */
	public static boolean root(LivingEntity e, int ticks) {
		if (!hold(e, ROOT)) {
			return false;
		}
		CombatState s = CombatState.of(e);
		s.rootUntil = s.now() + (e instanceof ServerPlayer p ? Relics.loosen(p, ticks) : ticks);
		modify(e.getAttribute(Attributes.MOVEMENT_SPEED), true);
		modify(e.getAttribute(Attributes.JUMP_STRENGTH), true);
		return true;
	}

	static void tick(LivingEntity e, CombatState s) {
		if (s.rootUntil > 0) {
			if (s.now() < s.rootUntil) {
				s.heldAt = s.now();
			} else {
				unroot(e, s);
			}
		}
		if (s.heldBy != null && s.now() - s.heldAt > GAP) {
			release(e, s);
		}
	}

	/** Ce qui clouait la cible est brisé : elle remarche tout de suite, et la protection commence. */
	public static void unroot(LivingEntity e) {
		CombatState s = CombatState.get(e);
		if (s != null) {
			unroot(e, s);
			free(e, ROOT);
		}
	}

	static void unroot(LivingEntity e, CombatState s) {
		if (s.rootUntil > 0) {
			s.rootUntil = 0;
			modify(e.getAttribute(Attributes.MOVEMENT_SPEED), false);
			modify(e.getAttribute(Attributes.JUMP_STRENGTH), false);
		}
	}

	private static void modify(AttributeInstance attribute, boolean on) {
		if (attribute == null) {
			return;
		}
		if (on) {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(ROOT, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else {
			attribute.removeModifier(ROOT);
		}
	}
}
