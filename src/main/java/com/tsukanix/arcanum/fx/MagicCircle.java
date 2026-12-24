package com.tsukanix.arcanum.fx;

import java.util.List;
import java.util.Set;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.math.Transformation;
import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;

/**
 * Cercle magique lumineux en couches (anneau, runes, cœur), chacune tournant à sa vitesse.
 *
 * <p>Chaque couche est un {@link Display.ItemDisplay} affichant un plan texturé (modèle {@code arcanum:fx/plane}),
 * teinté par la couleur du sort (teinte {@code custom_model_data}), en pleine lumière.
 * Animation : apparition avec léger rebond, rotation qui accélère avec {@link #setCharge}, {@link #flash} au lancement,
 * fermeture en rétrécissant ({@link #close}). Les transformations sont envoyées toutes les
 * {@link Fx#UPDATE_INTERVAL} ticks et interpolées par le client.
 */
public final class MagicCircle extends FxObject {
	/** Nombre d'entités par cercle. */
	static final int LAYERS = 3;
	private static final String[] LAYER_NAMES = {"ring", "runes", "core"};
	/** Vitesse relative de chaque couche (sens opposés pour l'effet « mécanisme vivant »). */
	private static final float[] LAYER_SPIN = {1.0F, -1.7F, 0.6F};
	private static final int GROW_TICKS = 6;
	private static final int DEFAULT_CLOSE_TICKS = 8;
	/** Au-delà, le client tournerait dans le mauvais sens entre deux mises à jour (slerp). */
	private static final float MAX_DEG_PER_UPDATE = 150F;

	private final Display.ItemDisplay[] layers = new Display.ItemDisplay[LAYERS];
	private final String style;
	private Vec3 center;
	private final Quaternionf orientation;
	private final Vec3 normal;
	private float radius;
	private float spinDegPerTick = 2.5F;
	private float charge;
	private float angle;
	private int flashTicks;
	private int closeTicks = -1;
	private int closeAge;
	private boolean positionDirty;

	/** Style par défaut : cercles provisoires (tools/textures/cercles_provisoires.ps1). */
	public static final String DEFAULT_STYLE = "arcane";
	/**
	 * Styles dont les textures existent (générateur de l'équipe J, #42 : tools/textures/generer_cercles.py).
	 * Un style inconnu retombe sur {@link #DEFAULT_STYLE} (sinon : texture manquante en jeu).
	 */
	public static final Set<String> STYLES = Set.of("arcane", "abyss_orb", "amass", "apogee", "blade_dome",
		"bloom", "cataclysm", "cyclone", "ember", "gust", "plunge", "rift", "rime", "scarlet_shot", "starfall", "star_sigils",
		"stasis", "stolen_sun", "thunder_lance", "void_maw", "watchers",
		// Idées de Tommy-Jean, et le disque du soleil qui grandit (vague 6)
		"annihilation", "golden_stream", "sun_disc",
		// Vague 8 : éclairs, croissants, engrenage
		"thunder_dragon", "spectral_colossus", "titan_drill",
		// Vague 8b : la lune volée (croissants et flocons) et son disque qui couvre le ciel
		"stolen_moon", "moon_disc",
		// Vague 10 : Égide (hexagones)
		"ward",
		// Vague 15 : Rempart de mana (octogramme, gouttes de mana)
		"mana_bulwark",
		// Perce-soleil (viseur)
		"sunpiercer",
		// Vague 16 (tools/textures/hd/but_cosmique.ps1)
		"cosmic_goal",
		// Premier lot des nouveaux sorts (tools/textures/lot1.py)
		"runic_grapple", "raised_rampart", "tidal_bore", "tempest_organ",
		// Deuxième lot, tier 1 (tools/textures/lot2.py)
		"steel_fan", "water_lash", "wind_crescent", "snare_rune",
		// Troisième lot (tools/textures/lot3.py)
		"afterimage", "mirror_palm", "life_thread", "frost_mines", "rune_mill", "ink_doubles", "clear_rain", "twin_gates", "silence_chains", "falcon_shell", "copper_swarm", "slow_hour", "storm_regalia", "wind_road", "oath_bell", "heartwood_grove",
		"stone_cohort", "first_dawn", "sky_whale", "zenith_column", "horizon_cut", "sealed_court");

	/**
	 * Styles en haute définition (tools/textures/hd) : leurs couleurs sont dans la texture (lignes blanches,
	 * halo coloré), donc pas de teinte. Les autres (sun_disc, moon_disc, et tout nouveau style aux textures blanches)
	 * prennent la couleur passée au cercle.
	 */
	static final Set<String> HD = Set.of(
		// vague 8b
		"stolen_sun", "stolen_moon", "thunder_dragon", "spectral_colossus", "titan_drill", "annihilation", "rime", "rift",
		// lot 2 (tools/textures/hd/appliquer_hd_lot2.ps1)
		"arcane", "abyss_orb", "amass", "apogee", "blade_dome", "bloom", "cataclysm", "cyclone", "ember", "gust", "plunge",
		"scarlet_shot", "starfall", "star_sigils", "stasis", "thunder_lance", "void_maw", "watchers", "golden_stream",
		// vague 10 (tools/textures/hd/egide.ps1)
		"ward",
		// vague 15 (tools/textures/hd/rempart.ps1)
		"mana_bulwark",
		// tools/textures/hd/perce_soleil.ps1
		"sunpiercer",
		// Vague 16 (tools/textures/hd/but_cosmique.ps1)
		"cosmic_goal",
		// Premier lot des nouveaux sorts (tools/textures/lot1.py)
		"runic_grapple", "raised_rampart", "tidal_bore", "tempest_organ",
		// Deuxième lot, tier 1 (tools/textures/lot2.py)
		"steel_fan", "water_lash", "wind_crescent", "snare_rune",
		// Troisième lot (tools/textures/lot3.py)
		"afterimage", "mirror_palm", "life_thread", "frost_mines", "rune_mill", "ink_doubles", "clear_rain", "twin_gates", "silence_chains", "falcon_shell", "copper_swarm", "slow_hour", "storm_regalia", "wind_road", "oath_bell", "heartwood_grove",
		"stone_cohort", "first_dawn", "sky_whale", "zenith_column", "horizon_cut", "sealed_court");

	/** Ce style s'il existe, sinon le style par défaut. */
	public static String styleOrDefault(String style) {
		return style != null && STYLES.contains(style) ? style : DEFAULT_STYLE;
	}

	MagicCircle(ServerLevel level, FxScope scope, String style, Vec3 center, Vec3 normal, float radius, int color) {
		super(level, scope);
		this.style = styleOrDefault(style);
		this.center = center;
		this.normal = normal.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : normal.normalize();
		this.orientation = new Quaternionf().rotationTo(0, 1, 0, (float) this.normal.x, (float) this.normal.y, (float) this.normal.z);
		this.radius = radius;
		float viewRange = Math.max(1.0F, radius / 4F); // multiplicateur de distance d'affichage (1 = 64 blocs)
		for (int i = 0; i < LAYERS; i++) {
			ItemStack stack = new ItemStack(Items.PAPER);
			stack.set(DataComponents.ITEM_MODEL, Arcanum.id("circle/" + style + "_" + LAYER_NAMES[i]));
			stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of((HD.contains(this.style) ? 0xFFFFFF : color) & 0xFFFFFF)));
			Display.ItemDisplay d = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
			d.setItemStack(stack);
			d.setPosRotInterpolationDuration(Fx.UPDATE_INTERVAL);
			d.setTransformation(transformation(i, 0F, 0F));
			layers[i] = Fx.spawn(level, d, center, viewRange);
			entities.add(d);
		}
	}

	// ---------- Commandes ----------

	/** Déplace le cercle (mouvement interpolé côté client). */
	public MagicCircle moveTo(Vec3 pos) {
		if (pos.distanceToSqr(center) > 1.0E-4) {
			center = pos;
			positionDirty = true;
		}
		return this;
	}

	/** Rayon visé, en blocs : le cercle y va en douceur. */
	public MagicCircle setRadius(float radius) {
		this.radius = Math.max(0.1F, radius);
		return this;
	}

	/** Rayon visé, en blocs. */
	public float radius() {
		return radius;
	}

	/** Vitesse de rotation de base (degrés par tick, couche extérieure). */
	public MagicCircle setSpin(float degPerTick) {
		this.spinDegPerTick = degPerTick;
		return this;
	}

	/** Charge entre 0 et 1 : la rotation accélère (jusqu'à ×4) et le cercle « respire ». */
	public MagicCircle setCharge(float charge) {
		this.charge = Math.clamp(charge, 0F, 1F);
		return this;
	}

	/** Éclat : le cercle gonfle brièvement (lancement, impact). */
	public MagicCircle flash() {
		flashTicks = 6;
		return this;
	}

	/** Se referme en rétrécissant puis disparaît. */
	public void close(int ticks) {
		if (closeTicks < 0) {
			closeTicks = Math.max(1, ticks);
			closeAge = 0;
		}
	}

	/** Centre du cercle. */
	public Vec3 center() {
		return center;
	}

	// ---------- Animation ----------

	@Override
	protected void onScopeClosed() {
		close(DEFAULT_CLOSE_TICKS);
	}

	@Override
	protected boolean tick() {
		for (Display.ItemDisplay d : layers) {
			if (d.isRemoved()) {
				return false; // chunk déchargé, /kill… : on abandonne l'effet
			}
		}
		float speed = spinDegPerTick * (1F + 3F * charge);
		angle += speed;
		if (flashTicks > 0) {
			flashTicks--;
		}
		if (closeTicks >= 0 && ++closeAge > closeTicks) {
			return false;
		}
		if (!isUpdateTick()) {
			return true;
		}
		if (positionDirty) {
			for (Display.ItemDisplay d : layers) {
				d.setPos(center.x, center.y, center.z);
			}
			positionDirty = false;
		}
		// On envoie l'état visé dans UPDATE_INTERVAL ticks ; le client interpole jusque-là.
		int ahead = Fx.UPDATE_INTERVAL;
		float targetAngle = angle + Math.clamp(speed * ahead, -MAX_DEG_PER_UPDATE, MAX_DEG_PER_UPDATE);
		float s = scaleAt(age + ahead);
		for (int i = 0; i < LAYERS; i++) {
			Display.ItemDisplay d = layers[i];
			d.setTransformationInterpolationDelay(0);
			d.setTransformationInterpolationDuration(ahead);
			d.setTransformation(transformation(i, targetAngle * LAYER_SPIN[i], s));
		}
		return true;
	}

	/** Facteur d'échelle (diamètre / (2 × rayon)) à un âge donné : apparition, respiration, éclat, fermeture. */
	private float scaleAt(int at) {
		float s;
		if (at < GROW_TICKS) {
			float t = at / (float) GROW_TICKS;
			// « ease out back » : dépasse un peu puis revient
			float c = 1.7F;
			s = 1 + (c + 1) * (float) Math.pow(t - 1, 3) + c * (float) Math.pow(t - 1, 2);
		} else {
			s = 1F + 0.03F * charge * Mth.sin(at * 0.5F);
		}
		if (flashTicks > 0) {
			s *= 1F + 0.35F * (flashTicks / 6F);
		}
		if (closeTicks >= 0) {
			s *= Math.max(0F, 1F - (closeAge + Fx.UPDATE_INTERVAL) / (float) closeTicks);
		}
		return Math.max(0F, s);
	}

	private Transformation transformation(int layer, float degrees, float scale) {
		float d = 2F * radius * scale;
		Vector3f offset = new Vector3f((float) normal.x, (float) normal.y, (float) normal.z).mul(0.02F * layer);
		return new Transformation(
			offset,
			new Quaternionf(orientation),
			new Vector3f(d, 1F, d),
			new Quaternionf().rotateY((float) Math.toRadians(degrees)));
	}
}
