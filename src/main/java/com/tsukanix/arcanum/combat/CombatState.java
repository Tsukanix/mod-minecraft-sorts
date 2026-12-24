package com.tsukanix.arcanum.combat;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** L'état de combat d'une créature, en mémoire seulement. Oublié après quelques secondes sans rien. */
final class CombatState {
	private static final Map<UUID, CombatState> ALL = new HashMap<>();
	private static final int FORGET_TICKS = 20 * 15;
	/** Horloge du combat : un tick du serveur, quel que soit le monde. */
	private static long clock;

	LivingEntity entity;
	private long usedAt;

	// Marques
	final EnumMap<Mark, Long> marks = new EnumMap<>(Mark.class);
	long reactionAt = -100;

	// Suite de coups reçue
	final Map<SpellContext, Float> chain = new IdentityHashMap<>();
	int chainHits;
	float chainDamage;
	long chainAt = -1000;
	long chainStart;

	// Contrôle
	@Nullable Object heldBy;
	long heldAt;
	long immuneUntil;
	long rootUntil;

	// Interruption et ouverture
	float poise;
	long poiseAt;
	long staggerUntil;
	long openUntil;

	// Défense
	long parryUntil;
	long parryReadyAt;
	boolean guarding;
	/** Dégâts déjà absorbés par la garde. */
	float guardUsed;
	long guardAt;
	long brokenUntil;
	long dodgeUntil;
	long dodgeReadyAt;
	boolean airDodged;
	/** L'attaque parée ou esquivée : tous ses coups sont arrêtés encore un instant. */
	@Nullable Object denied;
	long deniedUntil;
	/** Dernier coup reçu, pour rattraper la latence. */
	float lastAmount;
	long lastAt = -100;
	@Nullable LivingEntity lastFrom;
	@Nullable Object lastAttack;
	int lastTier;

	// Retour visuel
	long feedbackAt = -100;

	private CombatState(LivingEntity e) {
		entity = e;
	}

	static @Nullable CombatState get(LivingEntity e) {
		CombatState s = ALL.get(e.getUUID());
		if (s != null) {
			s.entity = e; // un joueur réapparu est un nouvel objet
		}
		return s;
	}

	static CombatState of(LivingEntity e) {
		CombatState s = ALL.computeIfAbsent(e.getUUID(), k -> new CombatState(e));
		s.entity = e;
		s.usedAt = clock;
		return s;
	}

	long now() {
		return clock;
	}

	boolean has(Mark mark) {
		return marks.getOrDefault(mark, 0L) > clock;
	}

	static void tickAll() {
		clock++;
		for (Iterator<CombatState> it = ALL.values().iterator(); it.hasNext();) {
			CombatState s = it.next();
			LivingEntity e = s.entity;
			if (e.isRemoved() && !(e instanceof ServerPlayer) || clock - s.usedAt > FORGET_TICKS && !s.guarding && s.rootUntil == 0) {
				Control.unroot(e, s);
				it.remove();
				continue;
			}
			Control.tick(e, s);
			Defense.tick(e, s);
			if (!s.chain.isEmpty() && clock - s.chainAt > CombatRules.CHAIN_TICKS) {
				Combat.endChain(s);
			}
		}
	}

	static void forget(LivingEntity e) {
		CombatState s = ALL.remove(e.getUUID());
		if (s != null) {
			Control.unroot(e, s);
			Defense.lower(e, s);
		}
	}

	static void clear() {
		ALL.clear();
	}
}
