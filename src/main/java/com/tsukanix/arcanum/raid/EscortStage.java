package com.tsukanix.arcanum.raid;

import java.util.List;
import java.util.function.Consumer;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Un chargement à accompagner sur son chemin : il avance si un joueur debout est près de lui et qu'aucun ennemi ne le bloque. */
public final class EscortStage extends RaidStage {
	private static final double NEAR = 7;
	private static final double BLOCKED = 3;

	private final Component title;
	private final List<Vec3> path;
	private final String model;
	private final double scale;
	/** Blocs par tick. */
	private final double speed;
	private final int every;
	private final RaidDef.WaveMaker maker;
	private final Consumer<Raid> arrived;
	private final double length;
	private @Nullable RaidCreature load;
	private double done;
	private int wave;

	public EscortStage(Raid raid, Component title, List<Vec3> path, String model, double scale, double speed, int every, RaidDef.WaveMaker maker, Consumer<Raid> arrived) {
		super(raid);
		this.title = title;
		this.path = path;
		this.model = model;
		this.scale = scale;
		this.speed = speed;
		this.every = every;
		this.maker = maker;
		this.arrived = arrived;
		double sum = 0;
		for (int i = 1; i < path.size(); i++) {
			sum += path.get(i).distanceTo(path.get(i - 1));
		}
		length = sum;
	}

	private static final class Still extends RaidBrain {
		Still(RaidCreature body, Raid raid) {
			super(body, raid);
		}

		@Override
		protected void idle() {
		}
	}

	/** Où est le chargement. */
	public Vec3 at() {
		double left = done;
		for (int i = 1; i < path.size(); i++) {
			double part = path.get(i).distanceTo(path.get(i - 1));
			if (left <= part) {
				return path.get(i - 1).lerp(path.get(i), left / part);
			}
			left -= part;
		}
		return path.getLast();
	}

	@Override
	public Component title() {
		return title;
	}

	@Override
	public void start() {
		done = 0;
		wave = 0;
		load = raid.spawn(model, path.getFirst(), 100, true, scale, Still::new);
		if (load != null) {
			load.untouchable(true);
			load.setNoGravity(true);
			load.setGlowingTag(true);
		}
	}

	@Override
	public boolean tick() {
		if (ticks % every == 40 && raid.alive() < Raid.MAX_CREATURES / 2) {
			maker.spawn(raid, ++wave);
		}
		Vec3 at = at();
		boolean escorted = raid.standing().stream().anyMatch(p -> p.position().distanceTo(at) <= NEAR);
		boolean blocked = raid.creatures().stream().anyMatch(c -> c != load && !c.isDeadOrDying() && c.position().distanceTo(at) <= BLOCKED);
		if (escorted && !blocked) {
			done = Math.min(length, done + speed);
		}
		if (load != null) {
			Vec3 now = at();
			Vec3 ahead = now.subtract(at);
			float yaw = ahead.horizontalDistanceSqr() < 1e-6 ? load.getYRot() : (float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z));
			load.snapTo(now.x, now.y, now.z, yaw, 0);
			load.setYBodyRot(yaw);
			load.setYHeadRot(yaw);
		}
		if (ticks % 6 == 0) {
			ParticleShapes.circle(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, blocked ? 0xFF5A4A : escorted ? 0x9CF09C : 0xFFD27A, 1.4F), at.add(0, 0.25, 0),
				new Vec3(0, 1, 0), NEAR, 40, ticks * 0.02);
		}
		if (done < length) {
			return false;
		}
		arrived.accept(raid);
		return true;
	}

	@Override
	public float progress() {
		return (float) (done / length);
	}

	@Override
	public void clear() {
		load = null;
	}
}
