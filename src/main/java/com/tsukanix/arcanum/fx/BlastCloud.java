package com.tsukanix.arcanum.fx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.network.BlastPayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Côté serveur du champignon du Soleil volé : il annonce l'explosion une fois à chaque joueur à moins de {@link #RANGE}
 * blocs, et à ceux qui arrivent pendant qu'elle est visible. Aucune entité, aucune particule : le client dessine tout.
 */
public final class BlastCloud {
	/** Hauteur totale du champignon, en blocs : tout le reste (chapeau, tige, jupe) en découle. */
	public static final float HEIGHT = 300F;
	/** L'onde de choc avance à cette vitesse constante : rayon = 50 × secondes depuis l'impact. */
	public static final double WAVE_SPEED = 50.0;
	public static final double RANGE = 1500.0;
	/** Le champignon tient jusqu'à {@link #HOLD_SECONDS}, puis se dissipe en {@link #FADE_SECONDS}. */
	public static final float HOLD_SECONDS = 45F;
	public static final float FADE_SECONDS = 15F;
	public static final int LIFE_TICKS = (int) ((HOLD_SECONDS + FADE_SECONDS) * 20F);
	private static final int CHECK_INTERVAL = 10;

	private static final List<BlastCloud> ACTIVE = new ArrayList<>();
	private static int nextId;

	private final ServerLevel level;
	private final BlastPayload payload;
	/** Joueurs déjà prévenus (par objet : un joueur réapparu ou reconnecté est un nouvel objet, on le prévient encore). */
	private final Set<ServerPlayer> told = Collections.newSetFromMap(new IdentityHashMap<>());

	private BlastCloud(ServerLevel level, BlastPayload payload) {
		this.level = level;
		this.payload = payload;
	}

	/** Suit les explosions en cours, pour les annoncer aux joueurs qui arrivent. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!ACTIVE.isEmpty()) {
				ACTIVE.removeIf(b -> !b.tick());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> ACTIVE.clear());
	}

	/** Démarre le nuage d'une explosion à cet endroit, maintenant. */
	public static void start(ServerLevel level, Vec3 at) {
		start(level, at, level.getRandom().nextLong(), HEIGHT);
	}

	public static void start(ServerLevel level, Vec3 at, long seed, float height) {
		BlastCloud blast = new BlastCloud(level, new BlastPayload(++nextId, at.x, at.y, at.z, seed, level.getGameTime(), height));
		ACTIVE.add(blast);
		blast.tell();
	}

	/** Rayon de l'onde de choc, en blocs, ce nombre de secondes après l'impact (serveur et client : la même formule). */
	public static double waveRadius(double seconds) {
		return WAVE_SPEED * Math.max(0, seconds);
	}

	private boolean tick() {
		long age = level.getGameTime() - payload.start();
		if (age < 0 || age >= LIFE_TICKS) {
			return false;
		}
		if (age % CHECK_INTERVAL == 0) {
			tell();
		}
		return true;
	}

	private void tell() {
		// Un joueur parti dans une autre dimension a oublié le nuage : s'il revient, on lui redit.
		told.removeIf(p -> p.isRemoved() || p.level() != level);
		for (ServerPlayer player : level.players()) {
			double dx = player.getX() - payload.x();
			double dz = player.getZ() - payload.z();
			if (dx * dx + dz * dz <= RANGE * RANGE && ServerPlayNetworking.canSend(player, BlastPayload.TYPE) && told.add(player)) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}
}
