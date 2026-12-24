package com.tsukanix.arcanum.creature;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Ce que le labo d'images a besoin de dire aux monstres. */
public final class CreatureLab {
	private CreatureLab() {
	}

	/** Un sort est tombé là, et le Sphinx l'a entendu. */
	public static void noise(Mob sphinx, Vec3 at) {
		if (sphinx instanceof SphinxAveugle s) {
			s.hear(at, true);
		}
	}
}
