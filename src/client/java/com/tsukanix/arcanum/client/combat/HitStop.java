package com.tsukanix.arcanum.client.combat;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;

/**
 * Court arrêt sur image à l'impact : la cible reste figée quelques centièmes de seconde, puis rattrape sa vraie place.
 * Seulement à l'écran : le serveur ne ralentit jamais. Plus le tier est haut, plus l'arrêt est long.
 */
public final class HitStop {
	/** Durée de l'arrêt par tier (ms), de 0 (à la main) à 4. */
	private static final int[] FREEZE = { 40, 45, 65, 95, 140 };
	/** Retour en douceur à la vraie place (ms). */
	private static final int CATCH_UP = 70;
	/** Un sort à coups rapides ne fige pas sa cible en continu. */
	private static final int REST = 180;

	private static final class Stop {
		final long start = System.currentTimeMillis();
		final int freeze;
		boolean captured;
		double x;
		double y;
		double z;
		float walk;
		float age;
		float body;

		Stop(int freeze) {
			this.freeze = freeze;
		}
	}

	private static final Map<Integer, Stop> STOPS = new HashMap<>();

	private HitStop() {
	}

	static void hit(int entity, int tier) {
		long now = System.currentTimeMillis();
		STOPS.values().removeIf(s -> now - s.start > 2000);
		Stop old = STOPS.get(entity);
		if (old == null || now - old.start > old.freeze + CATCH_UP + REST) {
			STOPS.put(entity, new Stop(FREEZE[Math.clamp(tier, 0, 4)]));
		}
	}

	static void clear() {
		STOPS.clear();
	}

	/** Appelé pour chaque créature dessinée (LivingEntityRendererMixin). */
	public static void apply(LivingEntity e, LivingEntityRenderState state) {
		if (STOPS.isEmpty()) {
			return;
		}
		Stop s = STOPS.get(e.getId());
		if (s == null) {
			return;
		}
		long t = System.currentTimeMillis() - s.start;
		if (t >= s.freeze + CATCH_UP) {
			return;
		}
		if (!s.captured) {
			s.captured = true;
			s.x = state.x;
			s.y = state.y;
			s.z = state.z;
			s.walk = state.walkAnimationPos;
			s.age = state.ageInTicks;
			s.body = state.bodyRot;
		}
		double k = t <= s.freeze ? 0 : (t - s.freeze) / (double) CATCH_UP;
		double dx = state.x - s.x;
		double dy = state.y - s.y;
		double dz = state.z - s.z;
		if (dx * dx + dy * dy + dz * dz > 36) {
			return; // téléportée : ne pas la traîner à travers l'écran
		}
		// Petit tremblement pendant l'arrêt : le choc se voit.
		double shiver = k == 0 ? Math.sin(t * 0.9) * 0.035 : 0;
		state.x = s.x + dx * k + shiver;
		state.y = s.y + dy * k;
		state.z = s.z + dz * k - shiver;
		state.walkAnimationPos = (float) (s.walk + (state.walkAnimationPos - s.walk) * k);
		state.ageInTicks = (float) (s.age + (state.ageInTicks - s.age) * k);
		if (k == 0) {
			state.bodyRot = s.body;
		}
	}
}
