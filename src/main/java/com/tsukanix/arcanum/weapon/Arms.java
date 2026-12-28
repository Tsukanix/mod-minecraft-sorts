package com.tsukanix.arcanum.weapon;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.skill.Tree;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Le moteur des armes : les gestes qui durent plus d'un tick, l'arbre à qui revient chaque coup, et les règles des deux mains. */
public final class Arms {
	/** Gestes en cours par joueur, au plus : au-delà, le plus vieux s'arrête. */
	private static final int MAX_ACTS = 40;

	/** Un geste qui dure. */
	@FunctionalInterface
	interface Act {
		/** Un tick de plus, à partir de 0. Faux quand il est fini. */
		boolean tick(int age);
	}

	private static final class Running {
		private final ServerPlayer player;
		private final ServerLevel level;
		private final Act act;
		private int age;

		Running(ServerPlayer player, Act act) {
			this.player = player;
			this.act = act;
			level = player.level();
		}
	}

	private static final List<Running> RUNNING = new ArrayList<>();
	/** L'arbre à qui revient le coup que le mod donne en ce moment ; null pour un coup du jeu. */
	private static @Nullable Tree scope;

	private Arms() {
	}

	/** Branche les suites, les attaques spéciales, le bouclier et les paquets. */
	public static void init() {
		ArmsNetwork.init();
		Chains.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ArmsState.tick();
			tick();
			for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
				Chains.tick(p);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			RUNNING.removeIf(r -> r.player == handler.player);
			ArmsState.forget(handler.player);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			RUNNING.clear();
			ArmsState.clear();
		});
	}

	/** Fait durer ce geste, à partir de la fin de ce tick. */
	static void run(ServerPlayer p, Act act) {
		List<Running> mine = RUNNING.stream().filter(r -> r.player == p).toList();
		if (mine.size() >= MAX_ACTS) {
			RUNNING.remove(mine.getFirst());
		}
		RUNNING.add(new Running(p, act));
	}

	/** Fait ceci une fois, dans tant de ticks (0 : à la fin de ce tick, quand le coup en cours est réglé). */
	static void later(ServerPlayer p, int ticks, Runnable act) {
		run(p, age -> {
			if (age < ticks) {
				return true;
			}
			act.run();
			return false;
		});
	}

	private static void tick() {
		for (Running r : List.copyOf(RUNNING)) {
			boolean go = false;
			try {
				go = r.player.isAlive() && !r.player.isRemoved() && r.player.level() == r.level && r.act.tick(r.age++);
			} catch (RuntimeException e) {
				Arcanum.LOGGER.error("Geste d'arme arrêté après une erreur", e); // comme un sort : jamais le serveur
			}
			if (!go) {
				RUNNING.remove(r);
			}
		}
	}

	/** Gestes en cours de ce joueur (tests). */
	static long running(ServerPlayer p) {
		return RUNNING.stream().filter(r -> r.player == p).count();
	}

	/** Les coups donnés pendant ceci reviennent à cet arbre, et ne font pas avancer la suite. */
	static void scoped(Tree tree, Runnable blows) {
		Tree before = scope;
		scope = tree;
		try {
			blows.run();
		} finally {
			scope = before;
		}
	}

	/** L'arme à qui revient le coup que le mod donne en ce moment ; null pour un vrai clic, une flèche ou un sort. */
	public static @Nullable Tree scope() {
		return scope;
	}

	// ------------------------------------------------------------------ l'arme en main

	/** L'arbre de l'arme tenue, ou null. Marche des deux côtés. */
	public static @Nullable Tree held(Player p) {
		return Tree.ofWeapon(p.getMainHandItem());
	}

	/** Tient-il une épée ou une hache à deux mains avec autre chose dans l'autre main ? Elle ne sait plus rien faire. */
	public static boolean hampered(Player p) {
		Tree tree = held(p);
		return tree != null && tree.twoHanded() && !p.getOffhandItem().isEmpty();
	}

	/** Peut-il parer, garder et esquiver avec ce qu'il tient ? Entre joueurs, seul le bâton le permet. */
	public static boolean guards(Player p) {
		if (StaffItem.isStaff(p.getMainHandItem())) {
			return true;
		}
		if (held(p) == null || hampered(p)) {
			return false;
		}
		return !(p instanceof ServerPlayer s) || !ArenaMaps.is(s.level()) || Raids.of(s) != null;
	}

	/** Cette arme porte-t-elle l'infusion que le clic droit lance ? Seulement la baguette. */
	public static boolean castsOnUse(ItemStack stack) {
		return ModWeapons.wand(stack);
	}
}
