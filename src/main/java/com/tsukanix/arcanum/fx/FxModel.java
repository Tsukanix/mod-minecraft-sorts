package com.tsukanix.arcanum.fx;

import java.util.List;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import com.mojang.math.Transformation;
import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;

/**
 * Modèle 3D animé (vague 8, docs/PROMPT-VAGUE8.md) : une entité d'affichage d'objet qui porte un de nos modèles JSON en
 * cubes ({@code arcanum:fx/<nom>}, générés par tools/textures/modeles_vague8.ps1), pleine lumière. C'est notre façon de
 * faire des gros modèles animés sans GeckoLib : un sort assemble plusieurs {@code FxModel} (tête, bras, perceuse…) et les
 * anime en changeant leur {@link #pose} (une matrice : rotation, échelle, décalage).
 *
 * <ul>
 * <li>Repère : le centre du modèle (8, 8, 8 en pixels) est à l'origine de la pose ; 16 px = 1 bloc à l'échelle 1.</li>
 * <li>Les changements partent toutes les {@link Fx#UPDATE_INTERVAL} ticks et le client les interpole (fluide).</li>
 * <li>{@link #everyTick} : mises à jour à chaque tick (modèle qui suit le lanceur, animation rapide). Un joueur ne peut pas
 * porter d'entité en passager (26.4 : son type n'est pas sauvegardable), d'où ce suivi.</li>
 * <li>Fermeture (fin de vie, fin du sort) : le modèle rétrécit vers son centre en quelques ticks, puis disparaît.</li>
 * </ul>
 */
public final class FxModel extends FxObject {
	private static final int CLOSE_TICKS = 6;

	private final Display.ItemDisplay display;
	private String model;
	private final Matrix4f pose = new Matrix4f();
	private Vec3 pos;
	private boolean posDirty;
	private boolean poseDirty;
	private boolean snap;
	private int interpolation = Fx.UPDATE_INTERVAL;
	private int life = -1;
	private int closing = -1;
	private boolean everyTick;
	private int color;
	private String[] stages;
	private int stageTicks;
	private int stageAge;

	FxModel(ServerLevel level, FxScope scope, String model, Vec3 pos, Matrix4fc pose, int color, float viewRange) {
		super(level, scope);
		this.model = model;
		this.color = color;
		this.pos = pos;
		this.pose.set(pose);
		Display.ItemDisplay d = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		d.setItemStack(stack(model, color));
		d.setPosRotInterpolationDuration(Fx.UPDATE_INTERVAL);
		d.setTransformation(new Transformation(this.pose));
		this.display = Fx.spawn(level, d, pos, viewRange);
		entities.add(d);
	}

	private static ItemStack stack(String model, int color) {
		ItemStack stack = new ItemStack(Items.PAPER);
		stack.set(DataComponents.ITEM_MODEL, Arcanum.id("fx/" + model));
		stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(color & 0xFFFFFF)));
		return stack;
	}

	// ---------- Commandes ----------

	/** Oriente ce modèle face à chaque observateur, sans changer la pose des autres modèles. */
	public FxModel faceViewer() {
		display.setBillboardConstraints(Display.BillboardConstraints.CENTER);
		return this;
	}

	/** Nouvelle teinte (RGB), envoyée tout de suite (ex. boule de feu qui refroidit : blanc → orange → rouge → gris). */
	public FxModel color(int rgb) {
		color = rgb;
		display.setItemStack(stack(model, rgb));
		return this;
	}

	/** Change de modèle sur place, sans le recréer (ex. mur qui se fissure, tuyau qui s'allume). */
	public FxModel swap(String other) {
		if (!other.equals(model)) {
			model = other;
			display.setItemStack(stack(model, color));
		}
		return this;
	}

	/** Luminosité forcée (0 à 15) ; 15 = pleine lumière (par défaut). Plus bas : fumée qui ne brille plus la nuit. */
	public FxModel brightness(int light) {
		int l = Math.max(0, Math.min(15, light));
		display.setBrightnessOverride(new Brightness(l, l));
		return this;
	}

	/** Nouvelle position de l'origine. */
	public FxModel moveTo(Vec3 pos) {
		if (!pos.equals(this.pos)) {
			this.pos = pos;
			posDirty = true;
		}
		return this;
	}

	/** Nouvelle pose (copiée) : appliquée à la prochaine mise à jour, interpolée. */
	public FxModel pose(Matrix4fc pose) {
		this.pose.set(pose);
		poseDirty = true;
		return this;
	}

	/** La prochaine pose part dès ce tick-ci, sans interpolation (changement brusque : apparition, téléportation). */
	public FxModel snap() {
		this.snap = true;
		return this;
	}

	/** Durée d'interpolation des poses (ticks), {@link Fx#UPDATE_INTERVAL} par défaut. Plus long = mouvement plus doux. */
	public FxModel interpolation(int ticks) {
		this.interpolation = Math.max(0, ticks);
		return this;
	}

	/** Contour lumineux (rendu natif des entités en surbrillance) à cette couleur RGB. */
	public FxModel glow(int rgb) {
		display.setGlowingTag(true);
		display.setGlowColorOverride(rgb & 0xFFFFFF);
		return this;
	}

	/**
	 * Position et pose envoyées à chaque tick dès qu'elles changent (au lieu de tous les {@link Fx#UPDATE_INTERVAL}), la
	 * position interpolée sur 1 tick : pour suivre le lanceur de près. Plus de paquets : à garder pour quelques modèles.
	 */
	public FxModel everyTick() {
		this.everyTick = true;
		display.setPosRotInterpolationDuration(1);
		return this;
	}

	/** Se ferme seul dans {@code ticks} ticks. */
	public FxModel lifetime(int ticks) {
		this.life = Math.max(1, ticks);
		return this;
	}

	/**
	 * S'efface au lieu de rétrécir : passe d'un modèle au suivant tous les {@code ticks} ticks, puis disparaît d'un coup après
	 * le dernier (ex. un anneau de vent de plus en plus transparent). La fin du sort ne le coupe pas.
	 */
	public FxModel fade(int ticks, String... models) {
		this.stages = models;
		this.stageTicks = Math.max(1, ticks);
		return this;
	}

	/** Rétrécit vers son centre en {@code ticks} ticks, puis disparaît. */
	public void close(int ticks) {
		if (closing >= 0 || isRemoved()) {
			return;
		}
		closing = Math.max(1, ticks);
		display.setTransformationInterpolationDelay(0);
		display.setTransformationInterpolationDuration(closing);
		display.setTransformation(new Transformation(new Matrix4f(pose).scale(0.02F)));
	}

	/** Position actuelle du modèle. */
	public Vec3 position() {
		return pos;
	}

	/** Le modèle est-il en train de disparaître ? */
	public boolean isClosing() {
		return closing >= 0;
	}

	// ---------- Animation ----------

	@Override
	protected void onScopeClosed() {
		if (stages == null) {
			close(CLOSE_TICKS);
		}
	}

	@Override
	protected boolean tick() {
		if (display.isRemoved()) {
			return false;
		}
		if (closing >= 0) {
			return closing-- > 0;
		}
		if (stages != null && ++stageAge % stageTicks == 0) {
			int next = stageAge / stageTicks - 1;
			if (next >= stages.length) {
				return false;
			}
			swap(stages[next]);
		}
		if (life > 0 && --life == 0) {
			close(CLOSE_TICKS);
			return true;
		}
		if (!snap && !everyTick && !isUpdateTick()) {
			return true;
		}
		if (posDirty) {
			display.setPos(pos.x, pos.y, pos.z);
		}
		if (poseDirty || snap) {
			display.setTransformationInterpolationDelay(0);
			display.setTransformationInterpolationDuration(snap ? 0 : interpolation);
			display.setTransformation(new Transformation(pose));
		}
		posDirty = false;
		poseDirty = false;
		snap = false;
		return true;
	}
}
