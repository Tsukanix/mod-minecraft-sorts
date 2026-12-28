package com.tsukanix.arcanum.weapon;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.skill.Tree;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Où en est un joueur avec ses armes : sa suite, ses recharges, ses occasions. Rien n'est gardé avec le monde. */
final class ArmsState {
	private static final Map<UUID, ArmsState> ALL = new HashMap<>();
	/** Un tick du serveur, quel que soit le monde. */
	private static long clock;

	// La suite
	@Nullable Tree tree;
	int step;
	long hitAt = -1000;
	/** Suites relancées sans s'arrêter : chaque fois un peu plus fort. */
	int flow;
	/** Ce que le clic vient de viser, et la force du coup à ce moment. */
	@Nullable Entity aimed;
	long aimedAt = -1000;
	float strength;
	/** Le sort lancé en dernier coup est plus fort jusque-là. */
	long runicUntil;
	long manaAt = -1000;

	// Les attaques spéciales
	final Map<Tree, Long> specialReady = new HashMap<>();
	final Map<Tree, Long> spellReady = new HashMap<>();
	long specialAt = -1000;
	@Nullable Tree specialTree;
	/** Une deuxième attaque spéciale, tout de suite après la première, jusqu'à ce tick. */
	long againUntil;
	boolean held;
	/** Ce qu'il encaisse sans rien sentir : garde haute de l'épée à deux mains. */
	int absorbs;
	long absorbsUntil;

	// Les occasions
	long riposteUntil;
	long freeArrowUntil;
	long echoUntil;
	/** Coups qui se suivent avec la hache à deux mains, et tirs réussis avec l'arc long. */
	int momentum;
	long momentumUntil;

	// Deux dagues
	/** Le prochain coup revient à l'autre main, si elle ne tarde pas. */
	boolean offNext;
	long twinAt = -1000;
	/** Le coup en cours est celui de l'autre main. */
	boolean offBlow;

	// Trident planté, carreaux plantés
	@Nullable Vec3 planted;
	long plantedUntil;
	final Deque<Zone.Bolt> bolts = new ArrayDeque<>();
	Zone.@Nullable Bolt star;

	// Bouclier
	long raisedAt = -1000;
	boolean raised;
	float stored;
	long loadedSince;

	// Baguette
	long shotAt = -1000;
	/** Traits tirés : leurs mouvements alternent, même quand rien n'est touché. */
	int shots;

	/** Le dernier mouvement montré aux autres. */
	long strokeAt = -1000;

	/** Ce que le client sait déjà : on n'envoie que ce qui change. */
	@Nullable ArmsPayload sent;

	static ArmsState of(ServerPlayer p) {
		return ALL.computeIfAbsent(p.getUUID(), u -> new ArmsState());
	}

	static long now() {
		return clock;
	}

	static void tick() {
		clock++;
	}

	static void forget(ServerPlayer p) {
		ALL.remove(p.getUUID());
	}

	static void clear() {
		ALL.clear();
	}

	/** Dans combien de ticks, ou 0. */
	static int left(long until) {
		return (int) Math.max(0, until - clock);
	}
}
