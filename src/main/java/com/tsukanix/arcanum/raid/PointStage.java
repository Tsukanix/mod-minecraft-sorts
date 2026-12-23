package com.tsukanix.arcanum.raid;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;

import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Un endroit à tenir : la barre avance tant qu'un joueur debout est dans le cercle. Des ennemis arrivent sans arrêt. */
public final class PointStage extends RaidStage {
	private final Component title;
	private final Vec3 at;
	private final double radius;
	private final int needed;
	private final int every;
	private final RaidDef.WaveMaker maker;
	private int held;
	private int wave;

	/** @param needed ticks à tenir ; @param every ticks entre deux arrivées d'ennemis */
	public PointStage(Raid raid, Component title, Vec3 at, double radius, int needed, int every, RaidDef.WaveMaker maker) {
		super(raid);
		this.title = title;
		this.at = at;
		this.radius = radius;
		this.needed = needed;
		this.every = every;
		this.maker = maker;
	}

	/** Le point à tenir ou à atteindre. */
	public Vec3 at() {
		return at;
	}

	@Override
	public Component title() {
		return title;
	}

	@Override
	public void start() {
		held = 0;
		wave = 0;
	}

	@Override
	public boolean tick() {
		if (ticks % every == 20 && raid.alive() < Raid.MAX_CREATURES / 2) {
			maker.spawn(raid, ++wave);
		}
		boolean here = raid.standing().stream().anyMatch(p -> Math.hypot(p.getX() - at.x, p.getZ() - at.z) <= radius && Math.abs(p.getY() - at.y) < 6);
		if (here) {
			held++;
		}
		if (ticks % 6 == 0) {
			ParticleShapes.circle(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, here ? 0x9CF09C : 0xFFD27A, 1.4F), at.add(0, 0.25, 0), new Vec3(0, 1, 0), radius, 44,
				ticks * 0.02);
		}
		return held >= needed;
	}

	@Override
	public float progress() {
		return (float) held / needed;
	}
}
