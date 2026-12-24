package com.tsukanix.arcanum.spell.impl;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Où sont le soleil et la lune, pour les tests des autres paquets. */
public final class SkyAim {
	private SkyAim() {
	}

	public static Vec3 sun(ServerLevel level) {
		return StolenSunSpell.sunDirection(level);
	}

	public static Vec3 moon(ServerLevel level) {
		return StolenMoonSpell.moonDirection(level);
	}
}
