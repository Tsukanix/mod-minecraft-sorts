package com.tsukanix.arcanum.fx;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.math.Transformation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Trait plein : un {@link Display.BlockDisplay} étiré d'un point à un autre (section carrée), pleine lumière.
 * Avec une couleur de contour, l'entité brille (contour lumineux vu de loin et à travers les blocs).
 *
 * <p>Le sort le pilote : {@link #set} (les deux bouts) et {@link #setThickness} à n'importe quel tick, le client
 * interpole. {@link #fadeOut} l'amincit jusqu'à disparaître ; à la fin du sort, il s'efface tout seul.
 * Une seule entité par trait. Visible jusqu'à {@link #VIEW_RANGE} × 64 blocs.
 */
public final class Beam extends FxObject {
	/** Distance d'affichage (× 64 blocs) : un trait peut faire 100 blocs de long. */
	public static final float VIEW_RANGE = 4.0F;
	/** Interpolation côté client entre deux mises à jour (ticks). */
	private static final int INTERPOLATION = 2;
	private static final int CLOSE_TICKS = 5;

	private final Display.BlockDisplay display;
	/** Position de l'entité (fixe) : les bouts du trait sont exprimés par rapport à elle. */
	private final Vec3 anchor;
	private Vec3 from;
	private Vec3 to;
	private float thickness;
	private float shown;
	private boolean dirty;
	private int fadeTicks = -1;
	private int fadeAge;
	private float fadeFrom;

	Beam(ServerLevel level, FxScope scope, BlockState state, Vec3 from, Vec3 to, float thickness, int glowColor) {
		super(level, scope);
		this.anchor = from;
		this.from = from;
		this.to = to;
		this.thickness = thickness;
		this.shown = thickness;
		Display.BlockDisplay d = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
		d.setBlockState(state);
		d.setTransformation(transformation());
		if (glowColor >= 0) {
			d.setGlowingTag(true);
			d.setGlowColorOverride(glowColor & 0xFFFFFF);
		}
		this.display = Fx.spawn(level, d, from, VIEW_RANGE);
		entities.add(d);
	}

	// ---------- Commandes ----------

	/** Nouveaux bouts du trait (interpolés par le client). */
	public Beam set(Vec3 from, Vec3 to) {
		if (!from.equals(this.from) || !to.equals(this.to)) {
			this.from = from;
			this.to = to;
			dirty = true;
		}
		return this;
	}

	/** Épaisseur du rayon, en blocs. Rien n'est renvoyé au client si elle ne change pas. */
	public Beam setThickness(float thickness) {
		if (thickness != this.thickness) {
			this.thickness = thickness;
			dirty = true;
		}
		return this;
	}

	/** Le trait s'amincit jusqu'à disparaître en {@code ticks} ticks, puis est supprimé. */
	public Beam fadeOut(int ticks) {
		if (fadeTicks < 0) {
			fadeTicks = Math.max(1, ticks);
			fadeAge = 0;
			fadeFrom = shown;
		}
		return this;
	}

	/** Le rayon est-il en train de s'éteindre ? */
	public boolean isFading() {
		return fadeTicks >= 0;
	}

	/** Départ du rayon. */
	public Vec3 from() {
		return from;
	}

	/** Bout du rayon. */
	public Vec3 to() {
		return to;
	}

	// ---------- Animation ----------

	@Override
	protected boolean tick() {
		if (fadeTicks >= 0) {
			fadeAge++;
			shown = fadeFrom * Math.max(0F, 1F - fadeAge / (float) fadeTicks);
			dirty = true;
			if (fadeAge > fadeTicks) {
				return false;
			}
		} else if (shown != thickness) {
			shown = thickness;
			dirty = true;
		}
		if (dirty) {
			dirty = false;
			display.setTransformationInterpolationDelay(0);
			display.setTransformationInterpolationDuration(INTERPOLATION);
			display.setTransformation(transformation());
		}
		return true;
	}

	@Override
	protected void onScopeClosed() {
		fadeOut(CLOSE_TICKS);
	}

	/** Cube [0,1]³ du bloc : centré sur l'axe en X/Y, étiré le long de Z, puis Z tourné vers {@code to}. */
	private Transformation transformation() {
		Vec3 d = to.subtract(from);
		float len = (float) d.length();
		Quaternionf rot = len < 1.0E-4F
			? new Quaternionf()
			: new Quaternionf().rotationTo(0F, 0F, 1F, (float) (d.x / len), (float) (d.y / len), (float) (d.z / len));
		float t = Math.max(shown, 0F);
		Vector3f offset = rot.transform(new Vector3f(-t / 2F, -t / 2F, 0F))
			.add((float) (from.x - anchor.x), (float) (from.y - anchor.y), (float) (from.z - anchor.z));
		return new Transformation(offset, rot, new Vector3f(t, t, Math.max(len, 1.0E-3F)), new Quaternionf());
	}
}
