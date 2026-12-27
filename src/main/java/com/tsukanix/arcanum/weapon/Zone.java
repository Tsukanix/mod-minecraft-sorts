package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Une place au sol qui garde la magie d'une arme un moment, et le carreau planté qui éclate plus tard. */
final class Zone implements Arms.Act {
	private static final int EVERY = 10;

	private final Gesture g;
	private final Vec3 at;
	private final double radius;
	private final int ticks;
	private final float part;
	/** Aspire ce qui l'entoure, en plus. */
	private final double pull;

	private Zone(Gesture g, Vec3 at, double radius, int ticks, float part, double pull) {
		this.g = g;
		this.at = at;
		this.radius = radius;
		this.ticks = ticks;
		this.part = part;
		this.pull = pull;
	}

	/** Pose une zone : chaque demi-seconde, une part de la force de l'arme sur chaque ennemi dedans. */
	static void lay(Gesture g, Vec3 at, double radius, int ticks, float part) {
		Arms.run(g.player, new Zone(g, Look.ground(g.level, at), radius, ticks, part, 0));
	}

	/** Une zone qui attire vers son centre. */
	static void anchor(Gesture g, Vec3 at, double radius, int ticks, float part, double pull) {
		Arms.run(g.player, new Zone(g, Look.ground(g.level, at), radius, ticks, part, pull));
	}

	@Override
	public boolean tick(int age) {
		if (age % 4 == 0) {
			ParticleShapes.ring(g.level, ArcanumParticles.of(ArcanumParticles.GLOW, g.color, 1), at.add(0, 0.12, 0), radius, (int) (10 + radius * 5), age * 0.05);
			g.level.sendParticles(ArcanumParticles.of(g.element == Element.FIRE ? ArcanumParticles.EMBER : ArcanumParticles.RUNE, g.color, 1), at.x, at.y + 0.2, at.z, 3, radius * 0.4, 0.1, radius * 0.4, 0.02);
		}
		if (pull > 0) {
			for (LivingEntity e : g.around(at, radius)) {
				Vec3 to = at.subtract(e.position()).multiply(1, 0, 1);
				if (to.length() > 1) {
					Elements.push(e, to.normalize().scale(pull));
				}
			}
		}
		if (age % EVERY == 0) {
			for (LivingEntity e : g.around(at, radius)) {
				g.strike(e, part);
				Elements.linger(g, e);
			}
			g.bless(at, radius, part);
		}
		return age < ticks;
	}

	/** Un carreau planté : il éclate au bout d'un moment, ou quand son tireur le décide. */
	static final class Bolt implements Arms.Act {
		private final Gesture g;
		private final Vec3 at;
		private final double radius;
		private final float part;
		private final int fuse;
		private final java.util.function.IntConsumer after;
		private boolean now;
		private boolean done;

		Bolt(Gesture g, Vec3 at, double radius, float part, int fuse, java.util.function.IntConsumer after) {
			this.g = g;
			this.at = at;
			this.radius = radius;
			this.part = part;
			this.fuse = fuse;
			this.after = after;
		}

		/** Le fait éclater au prochain tick. */
		void burst() {
			now = true;
		}

		boolean over() {
			return done;
		}

		@Override
		public boolean tick(int age) {
			if (!now && age < fuse) {
				if (age % 5 == 0) {
					Look.burst(g.level, at, g.color, 2);
				}
				return true;
			}
			done = true;
			Look.ring(g.level, at, g.color, radius);
			Look.burst(g.level, at, g.color, 40);
			Look.sound(g.level, at, "entity.generic.explode", 0.8F, 1.4F);
			int n = 0;
			for (LivingEntity e : g.around(at, radius)) {
				n += g.strike(e, part) ? 1 : 0;
			}
			g.bless(at, radius, part);
			after.accept(n);
			return false;
		}
	}
}
