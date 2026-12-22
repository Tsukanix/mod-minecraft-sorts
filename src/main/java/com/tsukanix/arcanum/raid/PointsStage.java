package com.tsukanix.arcanum.raid;

import java.util.List;
import java.util.function.BiConsumer;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Plusieurs endroits à remettre en marche, dans l'ordre que l'on veut, même en se séparant. Des ennemis arrivent sans arrêt. */
public final class PointsStage extends RaidStage {
	private static final double RADIUS = 5;

	private final String title;
	private final List<Vec3> points;
	private final int needed;
	private final int every;
	private final RaidDef.WaveMaker maker;
	private final BiConsumer<Raid, Integer> done;
	private final int[] held;
	private int wave;

	/** @param title texte à deux trous : points faits, points en tout ; @param needed ticks à tenir par point */
	public PointsStage(Raid raid, String title, List<Vec3> points, int needed, int every, RaidDef.WaveMaker maker) {
		this(raid, title, points, needed, every, maker, (r, n) -> { });
	}

	/** @param done appelé au début (0), puis à chaque point fait, avec leur nombre */
	public PointsStage(Raid raid, String title, List<Vec3> points, int needed, int every, RaidDef.WaveMaker maker, BiConsumer<Raid, Integer> done) {
		super(raid);
		this.done = done;
		this.title = title;
		this.points = points;
		this.needed = needed;
		this.every = every;
		this.maker = maker;
		this.held = new int[points.size()];
	}

	/** Le prochain point à faire, ou null. */
	public @Nullable Vec3 next() {
		for (int i = 0; i < held.length; i++) {
			if (held[i] < needed) {
				return points.get(i);
			}
		}
		return null;
	}

	private long done() {
		return java.util.Arrays.stream(held).filter(h -> h >= needed).count();
	}

	@Override
	public Component title() {
		return Component.translatable(title, done(), points.size());
	}

	@Override
	public void start() {
		java.util.Arrays.fill(held, 0);
		wave = 0;
		done.accept(raid, 0);
	}

	@Override
	public boolean tick() {
		if (ticks % every == 20 && raid.alive() < Raid.MAX_CREATURES / 2) {
			maker.spawn(raid, ++wave);
		}
		for (int i = 0; i < held.length; i++) {
			Vec3 at = points.get(i);
			boolean finished = held[i] >= needed;
			boolean here = !finished && raid.standing().stream().anyMatch(p -> Math.hypot(p.getX() - at.x, p.getZ() - at.z) <= RADIUS && Math.abs(p.getY() - at.y) < 5);
			if (here && ++held[i] == needed) {
				raid.level().playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 2, 0.6F);
				ParticleShapes.sphere(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, 0xFF8A3A, 2.4F), at.add(0, 2, 0), 2.2, 60);
				done.accept(raid, (int) done());
			}
			if (ticks % 6 == 0) {
				if (!finished) { // une colonne de lumière, vue de loin
					raid.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFD27A, 2), true, true, at.x, at.y + 6, at.z, 6, 0.1, 4, 0.1, 0);
				}
				ParticleShapes.circle(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, finished ? 0xFF7A2A : here ? 0x9CF09C : 0xFFD27A, 1.4F), at.add(0, 0.25, 0),
					new Vec3(0, 1, 0), RADIUS, 32, ticks * 0.02);
			}
		}
		return done() == held.length;
	}

	@Override
	public float progress() {
		return (float) java.util.Arrays.stream(held).map(h -> Math.min(h, needed)).sum() / (needed * held.length);
	}
}
