package com.tsukanix.arcanum.creature;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Ce que le labo d'images a besoin de dire aux monstres. */
public final class CreatureLab {
	private CreatureLab() {
	}

	/** Un sort de ce nom touche le Chapitre. */
	public static void read(Mob chapter, net.minecraft.server.level.ServerPlayer by, String spell) {
		if (chapter instanceof ChapitreManquant c) {
			c.read(new com.tsukanix.arcanum.spell.SpellContext(com.tsukanix.arcanum.spell.SpellRegistry.get(com.tsukanix.arcanum.Arcanum.id(spell)), by));
		}
	}

	/** Un sort est tombé là, et le Sphinx l'a entendu. */
	public static void noise(Mob sphinx, Vec3 at) {
		if (sphinx instanceof SphinxAveugle s) {
			s.hear(at, true);
		}
	}
}
