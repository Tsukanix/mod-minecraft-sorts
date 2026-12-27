package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.fx.Lightning;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Ce que chaque élément ajoute au coup d'une arme. L'arme donne la forme, l'élément donne ceci : dix effets pour toutes les armes. */
final class Elements {
	private static final int FIRE_SECONDS = 4;
	private static final int SLOW_TICKS = 60;
	private static final int GLOW_TICKS = 160;
	private static final int STUN_TICKS = 6;
	private static final double PUSH = 0.9;
	private static final double PULL = 0.55;
	private static final double LIFT = 0.45;
	private static final double JUMP = 5;
	private static final float SPILL = 0.3F;
	private static final float EDGE = 0.25F;

	private Elements() {
	}

	/** L'effet de l'élément sur une cible qui vient d'être touchée. */
	static void touch(Gesture g, LivingEntity t) {
		Vec3 away = t.position().subtract(g.player.position()).multiply(1, 0, 1);
		Vec3 dir = away.lengthSqr() < 0.01 ? g.flat() : away.normalize();
		switch (g.element) {
			case FIRE -> t.igniteForSeconds(FIRE_SECONDS);
			case FROST -> t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, 1), g.player);
			case WIND -> push(t, dir.scale(PUSH).add(0, 0.25, 0));
			case STORM -> {
				Control.root(t, STUN_TICKS);
				spark(g, t);
			}
			case WATER -> push(t, dir.scale(PUSH / 2));
			case LIFE -> g.player.heal(1);
			case STAR -> t.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0), g.player);
			case VOID -> push(t, dir.scale(-PULL).add(0, 0.1, 0));
			case STEEL -> g.hit(t, EDGE);
			case FORCE -> push(t, dir.scale(PUSH / 3).add(0, LIFT, 0));
		}
	}

	/** La foudre saute sur l'ennemi le plus proche de sa cible. */
	private static void spark(Gesture g, LivingEntity from) {
		LivingEntity next = null;
		double near = JUMP * JUMP;
		for (LivingEntity e : g.around(from.position(), JUMP)) {
			if (e != from && !g.knows(e) && e.distanceToSqr(from) < near) {
				near = e.distanceToSqr(from);
				next = e;
			}
		}
		if (next != null) {
			Lightning.arc(g.level, from.getBoundingBox().getCenter(), next.getBoundingBox().getCenter(), g.color, 1);
			g.hit(next, SPILL);
		}
	}

	/** Pousse une créature ; un boss ne bouge pas. */
	static void push(LivingEntity t, Vec3 force) {
		if (!CombatRules.boss(t) && !Control.immune(t)) {
			Look.push(t, force);
		}
	}

	/** Une zone garde sa marque sur ceux qui y marchent. */
	static void linger(Gesture g, LivingEntity t) {
		if (g.element != null && g.element.mark() != null) {
			Combat.mark(t, g.element.mark());
		}
	}
}
