package com.tsukanix.arcanum.weapon;

import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;

import org.jspecify.annotations.Nullable;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Un trait lancé par une arme : flèche, hache qui revient, étincelle qui cherche. Calculé ici, dessiné avec des lueurs. */
final class Shot implements Arms.Act {
	private static final int MAX_LIFE = 80;
	private static final double GRAVITY = 0.04;
	private static final double HOME_RANGE = 14;
	/** Part de sa direction qu'un trait qui cherche peut changer à chaque tick. */
	private static final double HOME_TURN = 0.28;
	private static final double CAUGHT = 1.6;

	private final Gesture g;
	private final float part;
	private final double range;
	private Vec3 at;
	private Vec3 motion;
	private double gone;
	private double width = 0.35;
	private int pierce;
	private boolean homing;
	private boolean falls;
	private boolean returns;
	private boolean back;
	private boolean spins;
	private int bounces;
	private @Nullable BiConsumer<LivingEntity, Shot> onHit;
	private @Nullable Consumer<Vec3> onEnd;
	private @Nullable Runnable onBack;
	private final Set<LivingEntity> hit = new HashSet<>();

	private Shot(Gesture g, Vec3 from, Vec3 dir, double speed, double range, float part) {
		this.g = g;
		this.at = from;
		this.motion = dir.normalize().scale(speed);
		this.range = range;
		this.part = part;
	}

	/** Un trait depuis la main du joueur, tourné de cet angle par rapport à son regard. */
	static Shot from(Gesture g, double yaw, double speed, double range, float part) {
		Vec3 look = g.player.getLookAngle().yRot((float) Math.toRadians(-yaw));
		double turn = Math.toRadians(g.player.getYRot());
		Vec3 hand = g.player.getEyePosition().add(-Math.cos(turn) * 0.3, -0.25, -Math.sin(turn) * 0.3).add(look.scale(0.5));
		return new Shot(g, hand, look, speed, range, part);
	}

	/** Un trait depuis n'importe quel point. */
	static Shot at(Gesture g, Vec3 from, Vec3 dir, double speed, double range, float part) {
		return new Shot(g, from, dir, speed, range, part);
	}

	/** Traverse encore tant d'ennemis après le premier. */
	Shot pierce(int more) {
		pierce = more;
		return this;
	}

	Shot homing() {
		homing = true;
		return this;
	}

	Shot falls() {
		falls = true;
		return this;
	}

	Shot wide(double width) {
		this.width = width;
		return this;
	}

	/** Revient dans la main de son lanceur, en touchant encore au passage. */
	Shot returns(@Nullable Runnable caught) {
		returns = true;
		spins = true;
		onBack = caught;
		return this;
	}

	/** Repart vers un autre ennemi après chaque coup, tant de fois. */
	Shot bounces(int times) {
		bounces = times;
		return this;
	}

	Shot onHit(BiConsumer<LivingEntity, Shot> act) {
		onHit = act;
		return this;
	}

	/** Où il s'arrête : un mur, le sol, ou le bout de sa portée. */
	Shot onEnd(Consumer<Vec3> act) {
		onEnd = act;
		return this;
	}

	void fly() {
		Arms.run(g.player, this);
	}

	@Override
	public boolean tick(int age) {
		if (age > MAX_LIFE) {
			return end(at);
		}
		if (back) {
			Vec3 home = g.player.position().add(0, 1, 0).subtract(at);
			if (home.length() < CAUGHT) {
				if (onBack != null) {
					onBack.run();
				}
				return false;
			}
			motion = home.normalize().scale(motion.length());
		} else if (homing) {
			LivingEntity to = nearest(HOME_RANGE);
			if (to != null) {
				double speed = motion.length();
				motion = motion.normalize().lerp(to.getBoundingBox().getCenter().subtract(at).normalize(), HOME_TURN).normalize().scale(speed);
			}
		}
		if (falls) {
			motion = motion.add(0, -GRAVITY, 0);
		}
		Vec3 next = at.add(motion);
		BlockHitResult wall = g.level.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, g.player));
		boolean stopped = wall.getType() != HitResult.Type.MISS && !back;
		if (stopped) {
			next = wall.getLocation();
		}
		draw(next, age);
		LivingEntity first;
		while ((first = touched(next)) != null) {
			hit.add(first);
			if (g.strike(first, part)) {
				Look.burst(g.level, first.getBoundingBox().getCenter(), g.color, 8);
				if (onHit != null) {
					onHit.accept(first, this);
				}
				if (bounces > 0) {
					bounces--;
					LivingEntity other = nearest(HOME_RANGE / 2);
					if (other != null) {
						at = first.getBoundingBox().getCenter();
						motion = other.getBoundingBox().getCenter().subtract(at).normalize().scale(motion.length());
						gone = 0;
						return true;
					}
				}
			}
			if (!back && pierce-- <= 0) {
				return returns ? turn(first.getBoundingBox().getCenter()) : end(first.getBoundingBox().getCenter());
			}
		}
		at = next;
		gone += motion.length();
		if (stopped || gone > range && !back) {
			return returns ? turn(at) : end(at);
		}
		return true;
	}

	private boolean turn(Vec3 from) {
		at = from;
		back = true;
		hit.clear();
		return true;
	}

	private boolean end(Vec3 where) {
		if (onEnd != null) {
			onEnd.accept(where);
		}
		return false;
	}

	private @Nullable LivingEntity touched(Vec3 next) {
		LivingEntity best = null;
		double near = Double.MAX_VALUE;
		for (LivingEntity e : g.line(at, next, width)) {
			double d = e.getBoundingBox().getCenter().distanceToSqr(at);
			if (!hit.contains(e) && d < near) {
				near = d;
				best = e;
			}
		}
		return best;
	}

	private @Nullable LivingEntity nearest(double radius) {
		LivingEntity best = null;
		double near = radius * radius;
		for (LivingEntity e : g.around(at, radius)) {
			double d = e.getBoundingBox().getCenter().distanceToSqr(at);
			if (!hit.contains(e) && d < near) {
				near = d;
				best = e;
			}
		}
		return best;
	}

	private void draw(Vec3 next, int age) {
		ParticleShapes.trail(g.level, ArcanumParticles.of(ArcanumParticles.GLOW, g.color, (float) (0.7 + width)), at, next, 0.4, 0.05);
		if (spins && age % 2 == 0) {
			Look.slash(g.level, next, g.color, 1.3F);
		}
	}
}
