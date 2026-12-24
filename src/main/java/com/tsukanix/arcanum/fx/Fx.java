package com.tsukanix.arcanum.fx;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Moteur d'effets visuels des sorts (docs/PROMPT-ANIMATIONS.md, #37).
 *
 * <p>Les effets sont des entités d'affichage ({@link Display}) : vues par tous les joueurs, sans collision,
 * animées par interpolation côté client. Règles garanties ici :
 * <ul>
 * <li>chaque entité d'effet porte le tag {@link #TAG} et est suivie ;</li>
 * <li>elle est supprimée quand son effet se termine, et au plus tard quand le sort se termine ({@link FxScope}) ;</li>
 * <li>une entité taguée qui réapparaît au chargement (arrêt brutal du serveur) est supprimée ;</li>
 * <li>plafonds : {@link #MAX_PER_SCOPE} par sort, {@link #MAX_TOTAL} sur le serveur.</li>
 * </ul>
 */
public final class Fx {
	public static final String TAG = "arcanum.fx";
	public static final int MAX_PER_SCOPE = 48;
	/** Plafond qu'un sort peut demander pour lui seul ({@link FxScope#allowUpTo}), ex. la tornade géante et ses blocs. */
	public static final int MAX_PER_SCOPE_BIG = 128;
	public static final int MAX_TOTAL = 400;
	/** Les animations envoient une nouvelle transformation toutes les N ticks, interpolée par le client. */
	public static final int UPDATE_INTERVAL = 3;

	private static final List<FxObject> LIVE = new ArrayList<>();
	private static final Set<UUID> TRACKED = new HashSet<>();
	/** Restes d'un arrêt brutal, supprimés au tick suivant (pas pendant le chargement : l'entité n'est pas encore prête). */
	private static final List<Entity> ORPHANS = new ArrayList<>();

	private Fx() {
	}

	/** Branche la mise à jour des effets et le ménage des entités d'effet orphelines. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Fx::tick);
		// Restes d'un arrêt brutal : une entité d'effet qui n'est suivie par aucun effet vivant est supprimée.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.entityTags().contains(TAG) && !TRACKED.contains(entity.getUUID())) {
				ORPHANS.add(entity);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (FxObject fx : new ArrayList<>(LIVE)) {
				fx.removeNow();
			}
			LIVE.clear();
			TRACKED.clear();
			ORPHANS.clear();
		});
	}

	/** Nombre d'entités d'effet suivies sur le serveur (tests, debug). */
	public static int entityCount() {
		return TRACKED.size();
	}

	/** Entités d'effet encore vivantes des sorts lancés par ce joueur (tests, debug). */
	public static int entityCount(UUID owner) {
		int n = 0;
		for (FxObject fx : LIVE) {
			if (fx.scope != null && owner.equals(fx.scope.owner())) {
				n += fx.entities.size();
			}
		}
		return n;
	}

	static void add(FxObject fx) {
		LIVE.add(fx);
	}

	static boolean canSpawn(FxScope scope, int count) {
		return TRACKED.size() + count <= MAX_TOTAL && (scope == null || scope.entityCount() + count <= scope.limit());
	}

	/** Crée une entité d'affichage suivie (pleine lumière, sans ombre), ajoutée au monde. */
	static <T extends Display> T spawn(ServerLevel level, T display, Vec3 pos, float viewRange) {
		display.setPos(pos.x, pos.y, pos.z);
		display.setBrightnessOverride(Brightness.FULL_BRIGHT);
		display.setViewRange(viewRange);
		display.setShadowRadius(0);
		display.addTag(TAG);
		TRACKED.add(display.getUUID()); // avant l'ajout : ENTITY_LOAD est aussi appelé pour une entité neuve
		level.addFreshEntity(display);
		return display;
	}

	static void discard(Entity entity) {
		TRACKED.remove(entity.getUUID());
		if (!entity.isRemoved()) {
			entity.discard();
		}
	}

	private static void tick(MinecraftServer server) {
		if (!ORPHANS.isEmpty()) {
			for (Entity e : ORPHANS) {
				if (!e.isRemoved() && !TRACKED.contains(e.getUUID())) {
					e.discard();
				}
			}
			ORPHANS.clear();
		}
		if (LIVE.isEmpty()) {
			return;
		}
		for (FxObject fx : LIVE.toArray(new FxObject[0])) {
			boolean alive;
			try {
				alive = fx.tickInternal();
			} catch (RuntimeException e) {
				Arcanum.LOGGER.error("Effet {} : exception, effet supprimé", fx.getClass().getSimpleName(), e);
				alive = false;
			}
			if (!alive) {
				fx.removeNow();
				LIVE.remove(fx);
			}
		}
	}
}
