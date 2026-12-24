package com.tsukanix.arcanum.fx;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.math.Transformation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Bloc purement visuel qui vole ({@link Display.BlockDisplay}) : aspiré, projeté ou en orbite.
 * Le vrai changement de bloc passe toujours par {@code ctx.edits()} ; ceci n'est qu'une image, sans collision,
 * sans drop, sans risque de duplication. Le bloc tourne sur lui-même autour de son centre.
 */
public final class BlockDebris extends FxObject {
	private static final double GRAVITY = 0.06;
	private static final double DRAG = 0.98;
	/** Après la fin du sort, un débris a encore au plus ce temps pour finir sa course. */
	private static final int AFTER_CLOSE_MAX = 40;

	private enum Mode { FLY_TO, THROWN, ORBIT }

	private final Display.BlockDisplay display;
	private Mode mode;
	private Vec3 pos;
	private float scale;
	private final float startScale;
	private boolean shrink;
	private final Vector3f spinAxis;
	private float spinDegPerTick;
	private float spinAngle;
	private int lifetime;
	private int remaining = -1;

	// FLY_TO
	private Vec3 from;
	private Vec3 to;
	private int flyTicks;
	private float swirlDeg;
	// THROWN
	private Vec3 velocity = Vec3.ZERO;
	// ORBIT
	private Vec3 center;
	private double orbitRadius;
	private double orbitHeight;
	private float orbitDegPerTick;
	private float orbitAngle;

	private BlockDebris(ServerLevel level, FxScope scope, BlockState state, Vec3 pos, float scale) {
		super(level, scope);
		this.pos = pos;
		this.scale = scale;
		this.startScale = scale;
		var random = level.getRandom();
		this.spinAxis = new Vector3f(random.nextFloat() - 0.5F, random.nextFloat() - 0.5F, random.nextFloat() - 0.5F);
		if (spinAxis.lengthSquared() < 1.0E-4F) {
			spinAxis.set(0, 1, 0);
		}
		spinAxis.normalize();
		this.spinDegPerTick = 6F + random.nextFloat() * 14F;
		Display.BlockDisplay d = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
		d.setBlockState(state);
		d.setPosRotInterpolationDuration(Fx.UPDATE_INTERVAL);
		d.setTransformation(transformation(0F, scale));
		this.display = Fx.spawn(level, d, pos, 1.0F);
		entities.add(d);
	}

	static BlockDebris flyTo(ServerLevel level, FxScope scope, BlockState state, Vec3 from, Vec3 to, int ticks, float scale) {
		BlockDebris b = new BlockDebris(level, scope, state, from, scale);
		b.mode = Mode.FLY_TO;
		b.from = from;
		b.to = to;
		b.flyTicks = Math.max(1, ticks);
		b.lifetime = b.flyTicks;
		return b;
	}

	static BlockDebris thrown(ServerLevel level, FxScope scope, BlockState state, Vec3 from, Vec3 velocity, int maxTicks, float scale) {
		BlockDebris b = new BlockDebris(level, scope, state, from, scale);
		b.mode = Mode.THROWN;
		b.velocity = velocity;
		b.lifetime = Math.max(1, maxTicks);
		return b;
	}

	static BlockDebris orbit(ServerLevel level, FxScope scope, BlockState state, Vec3 center, double radius, double height,
			float degPerTick, float scale) {
		float start = level.getRandom().nextFloat() * 360F;
		Vec3 at = center.add(Math.cos(Math.toRadians(start)) * radius, height, Math.sin(Math.toRadians(start)) * radius);
		BlockDebris b = new BlockDebris(level, scope, state, at, scale);
		b.mode = Mode.ORBIT;
		b.center = center;
		b.orbitRadius = radius;
		b.orbitHeight = height;
		b.orbitDegPerTick = degPerTick;
		b.orbitAngle = start;
		b.lifetime = Integer.MAX_VALUE; // vit tant que le sort vit
		return b;
	}

	// ---------- Commandes ----------

	/** Rétrécit jusqu'à disparaître pendant la course (aspiration). */
	public BlockDebris shrink() {
		this.shrink = true;
		return this;
	}

	/** Vol vers un point : tourne autour de la cible en se rapprochant (spirale), de {@code totalDegrees} au total. */
	public BlockDebris swirl(float totalDegrees) {
		this.swirlDeg = totalDegrees;
		return this;
	}

	/** Orbite : déplace le centre (suit l'orbe, la tornade…). */
	public BlockDebris setCenter(Vec3 center) {
		this.center = center;
		return this;
	}

	/** Orbite : change rayon et hauteur. */
	public BlockDebris setOrbit(double radius, double height) {
		this.orbitRadius = radius;
		this.orbitHeight = height;
		return this;
	}

	/** Passe en vol balistique (ex. l'orbe explose et projette ses débris). */
	public BlockDebris launch(Vec3 velocity, int maxTicks) {
		this.mode = Mode.THROWN;
		this.velocity = velocity;
		this.lifetime = age + Math.max(1, maxTicks);
		return this;
	}

	/** Position actuelle du bloc en l'air. */
	public Vec3 position() {
		return pos;
	}

	// ---------- Animation ----------

	@Override
	protected void onScopeClosed() {
		if (mode == Mode.ORBIT) {
			// Les débris en orbite sont lâchés tangentiellement.
			double a = Math.toRadians(orbitAngle);
			Vec3 tangent = new Vec3(-Math.sin(a), 0.25, Math.cos(a)).scale(Math.toRadians(orbitDegPerTick) * orbitRadius);
			launch(tangent, 30);
		}
		remaining = AFTER_CLOSE_MAX;
	}

	@Override
	protected boolean tick() {
		if (display.isRemoved() || age > lifetime || (remaining >= 0 && remaining-- == 0)) {
			return false;
		}
		spinAngle += spinDegPerTick;
		switch (mode) {
			case FLY_TO -> {
				float t = Math.min(1F, age / (float) flyTicks);
				float eased = t * t * (3 - 2 * t);
				if (swirlDeg != 0) {
					// Spirale : le décalage par rapport à la cible tourne (axe vertical) et rétrécit.
					Vec3 rel = from.subtract(to).yRot((float) Math.toRadians(swirlDeg * eased));
					pos = to.add(rel.scale(1 - eased));
				} else {
					pos = from.lerp(to, eased);
				}
				if (shrink) {
					scale = startScale * Math.max(0.05F, 1F - t);
				}
			}
			case THROWN -> {
				velocity = velocity.scale(DRAG).add(0, -GRAVITY, 0);
				pos = pos.add(velocity);
				if (velocity.y < 0 && level.getBlockState(BlockPos.containing(pos)).isSolid()) {
					return false; // touche le sol
				}
			}
			case ORBIT -> {
				orbitAngle += orbitDegPerTick;
				double a = Math.toRadians(orbitAngle);
				pos = center.add(Math.cos(a) * orbitRadius, orbitHeight, Math.sin(a) * orbitRadius);
			}
		}
		if (!isUpdateTick()) {
			return true;
		}
		display.setPos(pos.x, pos.y, pos.z);
		display.setTransformationInterpolationDelay(0);
		display.setTransformationInterpolationDuration(Fx.UPDATE_INTERVAL);
		display.setTransformation(transformation(spinAngle + spinDegPerTick * Fx.UPDATE_INTERVAL, scale));
		return true;
	}

	/** Rotation autour du centre du bloc : translation = R × (−s/2, −s/2, −s/2). */
	private Transformation transformation(float degrees, float s) {
		Quaternionf rot = new Quaternionf().rotateAxis((float) Math.toRadians(Mth.wrapDegrees(degrees)), spinAxis);
		Vector3f offset = rot.transform(new Vector3f(-s / 2F, -s / 2F, -s / 2F));
		return new Transformation(offset, rot, new Vector3f(s, s, s), new Quaternionf());
	}
}
