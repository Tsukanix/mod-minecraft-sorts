package com.tsukanix.arcanum.fx;

import java.util.List;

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
 * Trou noir vu de face (vague 7, Singularité) : un disque noir (l'horizon) et deux anneaux de lumière qui tournent en sens
 * opposés, <b>toujours tournés vers chaque joueur</b> ({@link Display.BillboardConstraints#CENTER}), sur le modèle plat
 * {@code arcanum:fx/plane}. Le cœur reste lisible pendant la rotation des deux voiles.
 *
 * <p>{@link #setRadius} = rayon du disque noir en blocs ; les anneaux suivent. À la fermeture du sort, il s'effondre :
 * un sursaut, puis il se réduit à rien en {@link #CLOSE_TICKS} ticks.
 */
public final class BlackHoleDisc extends FxObject {
	static final int LAYERS = 3;
	/** Part du rayon de l'anneau couverte par le disque noir (même valeur que dans le script des textures). */
	static final float CORE_FRACTION = 0.44F;
	/** Texture HD du cœur (vague 8b) : l'horizon noir occupe 20 % du rayon de l'image, le reste est le disque d'accrétion. */
	static final float CORE_HOLE = 0.2F;
	/** Le halo (2e anneau, couleur du sort) est plus grand que l'anneau blanc. */
	static final float HALO_SCALE = 1.5F;
	private static final int CLOSE_TICKS = 12;
	/** Le modèle plat est dans le plan XZ : on le redresse dans le plan XY, celui qui fait face au joueur. */
	private static final Quaternionf FACE_VIEWER = new Quaternionf().rotateX((float) Math.toRadians(90));

	private final Display.ItemDisplay core;
	private final Display.ItemDisplay ring;
	private final Display.ItemDisplay halo;
	private Vec3 center;
	private float radius;
	private float targetRadius;
	private float spin;
	private int closeAge = -1;
	private float closeFrom;

	BlackHoleDisc(ServerLevel level, FxScope scope, Vec3 center, float radius, int color) {
		super(level, scope);
		this.center = center;
		this.radius = 0.05F;
		this.targetRadius = radius;
		float view = Math.max(3F, radius); // multiplicateur de distance d'affichage (1 = 64 blocs) : visible de loin
		this.core = make(level, "fx/singularity_core", 0xFFFFFF, center, view);
		this.ring = make(level, "fx/singularity_ring", 0xF4EEFF, center, view);
		this.halo = make(level, "fx/singularity_ring", color, center, view);
	}

	private Display.ItemDisplay make(ServerLevel level, String model, int color, Vec3 at, float view) {
		ItemStack stack = new ItemStack(Items.PAPER);
		stack.set(DataComponents.ITEM_MODEL, Arcanum.id(model));
		stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(color & 0xFFFFFF)));
		Display.ItemDisplay d = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		d.setItemStack(stack);
		d.setBillboardConstraints(Display.BillboardConstraints.CENTER);
		d.setPosRotInterpolationDuration(Fx.UPDATE_INTERVAL);
		d.setTransformation(transformation(0F, 0F, 0F));
		Display.ItemDisplay spawned = Fx.spawn(level, d, at, view);
		entities.add(d);
		return spawned;
	}

	// ---------- Commandes ----------

	/** Déplace le centre du disque. */
	public BlackHoleDisc moveTo(Vec3 pos) {
		this.center = pos;
		return this;
	}

	/** Rayon du disque noir, en blocs (atteint en douceur). */
	public BlackHoleDisc setRadius(float radius) {
		this.targetRadius = Math.max(0.05F, radius);
		return this;
	}

	/** Rayon extérieur visible (halo compris), en blocs. */
	public float outerRadius() {
		return radius / CORE_FRACTION * HALO_SCALE;
	}

	// ---------- Animation ----------

	@Override
	protected void onScopeClosed() {
		closeAge = 0;
		closeFrom = radius;
	}

	@Override
	protected boolean tick() {
		if (core.isRemoved()) {
			return false;
		}
		if (closeAge >= 0) {
			// Effondrement : sursaut de 30 % en 3 ticks, puis plus rien.
			closeAge++;
			if (closeAge > CLOSE_TICKS) {
				return false;
			}
			radius = closeAge <= 3 ? closeFrom * (1F + 0.1F * closeAge)
				: closeFrom * 1.3F * Math.max(0.02F, 1F - (closeAge - 3) / (float) (CLOSE_TICKS - 3));
		} else {
			radius += (targetRadius - radius) * 0.25F;
		}
		spin += 3F + 10F / (1F + radius * 0.42F);
		if (!isUpdateTick()) {
			return true;
		}
		float coreD = 2F * radius;
		float ringD = coreD / CORE_FRACTION;
		update(core, transformation(coreD / CORE_HOLE, 0F, 0F));
		update(ring, transformation(ringD, spin, 0.04F));
		update(halo, transformation(ringD * HALO_SCALE, -spin * 0.6F, 0.08F));
		return true;
	}

	private void update(Display.ItemDisplay d, Transformation t) {
		d.setPos(center.x, center.y, center.z);
		d.setTransformationInterpolationDelay(0);
		d.setTransformationInterpolationDuration(Fx.UPDATE_INTERVAL);
		d.setTransformation(t);
	}

	/** Disque de diamètre {@code d} face au joueur, tourné de {@code degrees} dans son plan, décalé de {@code depth} en profondeur. */
	private static Transformation transformation(float d, float degrees, float depth) {
		return new Transformation(
			new Vector3f(0F, 0F, depth),
			new Quaternionf(FACE_VIEWER),
			new Vector3f(d, 1F, d),
			new Quaternionf().rotateY((float) Math.toRadians(degrees)));
	}
}
