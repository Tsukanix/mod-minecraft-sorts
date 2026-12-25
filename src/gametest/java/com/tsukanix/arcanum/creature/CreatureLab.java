package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

	/** Ce sort touche cette bête, sans la blesser : on ne regarde que ce qu'elle en montre. */
	public static void stain(Mob beast, ServerLevel level, ServerPlayer caster, String spell) {
		if (beast instanceof BrumeOubli m) {
			m.lift();
		} else if (beast instanceof WorldCreature c) {
			c.taken(level.damageSources().indirectMagic(caster, caster), 1, new SpellContext(SpellRegistry.get(Arcanum.id(spell)), caster));
		}
	}
}
