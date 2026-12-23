package com.tsukanix.arcanum.fx;

import java.util.List;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.math.Transformation;
import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;

/**
 * Épée lumineuse (vague 6) : un {@link Display.ItemDisplay} avec notre propre modèle d'épée en relief
 * ({@code arcanum:fx/blade}, texture {@code textures/item/fx/blade.png}, générée par tools/textures/epee_spectrale.ps1),
 * teinté à la couleur du sort, pleine lumière.
 *
 * <p>Le sort la pilote : {@link #aim} (position du centre de l'épée + direction de la pointe) à chaque tick,
 * {@link #strike} pour un coup (aller-retour vers une cible). Taille : {@link #LENGTH_PER_SCALE} bloc de long par unité d'échelle.
 */
public final class SpectralBlade extends FxObject {
	/** Longueur de l'épée (pommeau → pointe) en blocs, pour une échelle de 1. */
	public static final float LENGTH_PER_SCALE = 1.2F;
	private static final int CLOSE_TICKS = 9;
	/** Le sprite est tracé en diagonale (pointe en haut à droite) : +45° autour de Z met la pointe sur +Y. */
	private static final Quaternionf SPRITE_TO_UP = new Quaternionf().rotateZ((float) Math.toRadians(45));

	private final Display.ItemDisplay display;
	private Vec3 home;
	private Vec3 dir;
	/** Normale souhaitée du plat de la lame (null = automatique). */
	private Vec3 facing;
	private float scale;
	private float targetScale;
	private Vec3 pos;
	private Vec3 drawnDir;
	// Coup en cours
	private Vec3 strikeTarget;
	private int strikeTicks;
	private int strikeAge;
	private int closing = -1;

	SpectralBlade(ServerLevel level, FxScope scope, Vec3 center, Vec3 dir, float scale, int color) {
		super(level, scope);
		this.home = center;
		this.pos = center;
		this.dir = normalized(dir);
		this.drawnDir = this.dir;
		this.scale = 0.05F;
		this.targetScale = scale;
		ItemStack stack = new ItemStack(Items.PAPER);
		stack.set(DataComponents.ITEM_MODEL, Arcanum.id("fx/blade"));
		stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(color & 0xFFFFFF)));
		Display.ItemDisplay d = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		d.setItemStack(stack);
		d.setPosRotInterpolationDuration(Fx.UPDATE_INTERVAL);
		d.setTransformation(transformation());
		this.display = Fx.spawn(level, d, center, Math.max(1.0F, scale));
		entities.add(d);
	}

	// ---------- Commandes ----------

	/** Position de repos (centre de l'épée) et direction de la pointe. */
	public SpectralBlade aim(Vec3 center, Vec3 pointing) {
		this.home = center;
		this.dir = normalized(pointing);
		return this;
	}

	/** Oriente le plat de la lame vers {@code normal} (ex. vers le centre du dôme : on voit toute la lame). */
	public SpectralBlade face(Vec3 normal) {
		this.facing = normal;
		return this;
	}

	/** Taille visée : la lame y va en douceur. */
	public SpectralBlade setScale(float scale) {
		this.targetScale = scale;
		return this;
	}

	/** Un coup : l'épée file vers {@code target}, pointe en avant, puis revient à sa place, en {@code ticks}. */
	public SpectralBlade strike(Vec3 target, int ticks) {
		this.strikeTarget = target;
		this.strikeTicks = Math.max(2, ticks);
		this.strikeAge = 0;
		return this;
	}

	/** La lame est-elle partie vers sa cible ? */
	public boolean isStriking() {
		return strikeTarget != null;
	}

	/** Position actuelle de la lame. */
	public Vec3 position() {
		return pos;
	}

	// ---------- Animation ----------

	@Override
	protected void onScopeClosed() {
		closing = CLOSE_TICKS;
	}

	@Override
	protected boolean tick() {
		if (display.isRemoved()) {
			return false;
		}
		if (closing >= 0) {
			if (closing-- == 0) {
				return false;
			}
			targetScale = 0.02F;
		}
		scale += (targetScale - scale) * 0.35F;
		if (strikeTarget != null) {
			float t = ++strikeAge / (float) strikeTicks;
			float k = (float) Math.sin(Math.PI * Math.min(1F, t)); // aller puis retour
			pos = home.lerp(strikeTarget, k);
			drawnDir = normalized(strikeTarget.subtract(home));
			if (strikeAge >= strikeTicks) {
				strikeTarget = null;
			}
		} else {
			pos = home;
			drawnDir = dir;
		}
		if (!isUpdateTick()) {
			return true;
		}
		display.setPos(pos.x, pos.y, pos.z);
		display.setTransformationInterpolationDelay(0);
		display.setTransformationInterpolationDuration(Fx.UPDATE_INTERVAL);
		display.setTransformation(transformation());
		return true;
	}

	private Transformation transformation() {
		// Repère de la lame : Y = pointe, Z = normale du plat, X = largeur.
		Vec3 y = drawnDir;
		Vec3 z = facing == null ? Vec3.ZERO : facing.subtract(y.scale(facing.dot(y)));
		if (z.lengthSqr() < 1.0E-4) {
			z = y.cross(Math.abs(y.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0));
		}
		z = z.normalize();
		Vec3 x = y.cross(z);
		Matrix3f basis = new Matrix3f(
			(float) x.x, (float) x.y, (float) x.z,
			(float) y.x, (float) y.y, (float) y.z,
			(float) z.x, (float) z.y, (float) z.z);
		Quaternionf rot = basis.getNormalizedRotation(new Quaternionf()).mul(SPRITE_TO_UP);
		return new Transformation(new Vector3f(), rot, new Vector3f(scale, scale, scale), new Quaternionf());
	}

	private static Vec3 normalized(Vec3 v) {
		return v.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : v.normalize();
	}
}
