package com.tsukanix.arcanum.spell;

import java.util.HashMap;
import java.util.Map;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.entity.LivingEntity;

/** Pas de dégâts de chute pendant quelques ticks après un sort qui projette ; le sort, lui, peut être fini. */
public final class FallGuard {
	private static final Map<LivingEntity, Integer> LEFT = new HashMap<>();

	private FallGuard() {
	}

	/** Branche le décompte des protections. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!LEFT.isEmpty()) {
				LEFT.keySet().forEach(LivingEntity::resetFallDistance);
				LEFT.replaceAll((e, left) -> left - 1);
				LEFT.entrySet().removeIf(e -> e.getValue() <= 0 || e.getKey().isRemoved());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LEFT.clear());
	}

	/** Pas de dégâts de chute pendant {@code ticks} (la plus longue protection gagne). */
	public static void protect(LivingEntity e, int ticks) {
		e.resetFallDistance();
		LEFT.merge(e, ticks, Math::max);
	}
}
