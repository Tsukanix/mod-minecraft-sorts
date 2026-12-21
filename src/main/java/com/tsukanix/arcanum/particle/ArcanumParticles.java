package com.tsukanix.arcanum.particle;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Particules maison d'Arcanum (vague 5, docs/PROMPT-SPECTACLE.md) : elles n'existent pas dans Minecraft.
 * Textures blanches générées par {@code tools/textures/particules.ps1}, teintées par la couleur du sort,
 * lumineuses dans le noir, qui s'effacent en douceur. Rendu : {@code client/particle/ArcanumParticle}.
 *
 * <pre>{@code
 * level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, ctx.color(), 1F), x, y, z, 6, 0.3, 0.3, 0.3, 0.02);
 * }</pre>
 */
public final class ArcanumParticles {
	/** Symbole runique qui monte doucement et s'efface (cercles, charge). */
	public static final ParticleType<ArcanumParticleOptions> RUNE = register("rune");
	/** Étoile à 4 branches qui scintille. */
	public static final ParticleType<ArcanumParticleOptions> STAR_SPARK = register("star_spark");
	/** Point incandescent qui palpite et monte. */
	public static final ParticleType<ArcanumParticleOptions> EMBER = register("ember");
	/** Cristal qui tourne et retombe. */
	public static final ParticleType<ArcanumParticleOptions> ICE_SHARD = register("ice_shard");
	/** Volute au cœur noir bordée de la couleur du sort. */
	public static final ParticleType<ArcanumParticleOptions> VOID_WISP = register("void_wisp");
	/** Grand croissant de lumière, très bref. */
	public static final ParticleType<ArcanumParticleOptions> BLADE_SLASH = register("blade_slash");
	/** Longue traînée fine de vent. */
	public static final ParticleType<ArcanumParticleOptions> WIND_STREAK = register("wind_streak");
	/** Pétale lumineux qui tombe en tournoyant. */
	public static final ParticleType<ArcanumParticleOptions> PETAL = register("petal");
	/** Anneau plat qui s'élargit au sol (la vitesse x donnée = rayon final en blocs). */
	public static final ParticleType<ArcanumParticleOptions> SHOCKWAVE = register("shockwave");
	/** Arc électrique (vague 6) : envoyé avec count = 0, la vitesse est le vecteur jusqu'à la fin de l'arc (voir fx.Lightning). */
	public static final ParticleType<ArcanumParticleOptions> ARC = register("arc");
	/**
	 * Tornade (vague 7) : émetteur, à envoyer avec count = 0 au pied de l'axe et la « vitesse » (rayon bas, rayon haut,
	 * hauteur). Le client en tire une tranche d'entonnoir de {@link #TWISTER_BIT} qui tournent autour de l'axe.
	 */
	public static final ParticleType<ArcanumParticleOptions> TWISTER = register("twister");
	/** Petit morceau de tornade (créé par le client, à partir d'un {@link #TWISTER}). Échelle &gt;= 2,5 : nuage (ne monte pas). */
	public static final ParticleType<ArcanumParticleOptions> TWISTER_BIT = register("twister_bit");

	// ---------- Vague 8 (docs/PROMPT-VAGUE8.md) : textures 32 x 32, couleurs dessinées (envoyer en blanc sauf mention) ----------

	/**
	 * Corps du Dragon-Tonnerre : émetteur, à envoyer avec count = 0 au départ (queue) et la « vitesse » = vecteur jusqu'à
	 * l'arrivée (tête). Le client en tire un serpent d'écailles ({@link #DRAGON_SCALE}) qui ondule autour de la ligne,
	 * apparaît de la queue vers la tête, puis se dissout dans le même ordre. Couleur = jaune du sort, échelle = épaisseur.
	 */
	public static final ParticleType<ArcanumParticleOptions> DRAGON = register("dragon");
	/** Écaille en losange (créée par le client : (vitesse x, y) = (délai, durée) en ticks). Teintée. */
	public static final ParticleType<ArcanumParticleOptions> DRAGON_SCALE = register("dragon_scale");
	/** Étincelle électrique jaune à cœur blanc, 4 images. */
	public static final ParticleType<ArcanumParticleOptions> LIGHTNING_SPARK = register("lightning_spark");
	/** Flamme violette qui monte et s'effile, 6 images. */
	public static final ParticleType<ArcanumParticleOptions> SPECTRAL_FLAME = register("spectral_flame");
	/** Tourbillon d'énergie verte à cœur blanc, 4 images. */
	public static final ParticleType<ArcanumParticleOptions> SPIRAL_ENERGY = register("spiral_energy");
	/**
	 * Double hélice d'énergie : émetteur, à envoyer avec count = 0 à la base et la « vitesse » = l'axe (sa longueur = la
	 * longueur de l'hélice). Échelle = rayon en blocs. Le client trace deux brins de {@link #SPIRAL_ENERGY}.
	 */
	public static final ParticleType<ArcanumParticleOptions> HELIX = register("helix");
	/** Étincelle de perceuse orange, tombe sous la gravité. */
	public static final ParticleType<ArcanumParticleOptions> DRILL_SPARK = register("drill_spark");

	private ArcanumParticles() {
	}

	/** Charge la classe (enregistrement des types). */
	// ---------- Vague 10 : Égide ----------

	/**
	 * Bulle de l'Égide : émetteur, à envoyer avec count = 0 au centre et la « vitesse » = (rayon, phase, 0). Le client en
	 * tire une sphère d'alvéoles ({@link #WARD_CELL}) qui vivent quelques ticks : à renvoyer toutes les 4 ticks environ.
	 */
	public static final ParticleType<ArcanumParticleOptions> WARD = register("ward");
	/** Alvéole hexagonale de la bulle (créée par le client), teintée, à moitié transparente. */
	public static final ParticleType<ArcanumParticleOptions> WARD_CELL = register("ward_cell");

	// ---------- Vague 11 : particules lisses qui remplacent celles de Minecraft (voir SoftParticles) ----------

	/** Lueur ronde et douce (remplace la poussière colorée). Teintée. */
	public static final ParticleType<ArcanumParticleOptions> GLOW = register("glow");
	/** Éclat brillant qui flotte et scintille (remplace la baguette de l'End, les feux d'artifice). Teinté. */
	public static final ParticleType<ArcanumParticleOptions> GLINT = register("glint");
	/** Bouffée de nuage ou de fumée qui gonfle (remplace nuage, fumées, encre). Teintée (blanc = nuage, sombre = fumée). */
	public static final ParticleType<ArcanumParticleOptions> PUFF = register("puff");
	/** Petite flamme qui ondule (remplace les flammes). Couleurs dessinées : envoyer en blanc. */
	public static final ParticleType<ArcanumParticleOptions> FLARE = register("flare");
	/** Goutte de magma qui saute et retombe (remplace la lave). Teintée. */
	public static final ParticleType<ArcanumParticleOptions> MAGMA = register("magma");
	/** Flocon à six branches qui descend en flottant (remplace les flocons). Teinté. */
	public static final ParticleType<ArcanumParticleOptions> SNOW = register("snow");
	/** Minuscule étincelle électrique (remplace l'étincelle électrique). Teintée. */
	public static final ParticleType<ArcanumParticleOptions> ZAP = register("zap");
	/** Boule de feu qui gonfle et vire à la fumée (remplace l'explosion). Couleurs dessinées : envoyer en blanc. */
	public static final ParticleType<ArcanumParticleOptions> BLAST = register("blast");
	/** Émetteur d'explosion (remplace le gros émetteur) : quelques ticks de boules de feu autour du point. */
	public static final ParticleType<ArcanumParticleOptions> BLAST_EMITTER = register("blast_emitter");
	/** Éclat qui converge vers son point de départ (remplace portail et enchantement). Teinté. */
	public static final ParticleType<ArcanumParticleOptions> MOTE_IN = register("mote_in");
	/** Éclat qui s'éloigne en accélérant (remplace le portail inversé). Teinté. */
	public static final ParticleType<ArcanumParticleOptions> MOTE_OUT = register("mote_out");
	/** Tourbillon de vent (remplace la rafale). Teinté. */
	public static final ParticleType<ArcanumParticleOptions> GUST = register("gust");

	// ---------- Décembre 2026 : onde de choc du Soleil volé ----------

	/**
	 * Mur de poussière : grosse bouffée douce (textures de {@link #PUFF}) qui file avec la vitesse donnée, ralentit, gonfle
	 * et monte un peu ; vit 3 à 5 s, jamais plus sombre qu'une lumière moyenne (visible la nuit). Teintée.
	 */
	public static final ParticleType<ArcanumParticleOptions> DUST_WALL = register("dust_wall");
	/**
	 * Anneau de pression : anneau plat et pâle (texture pressure_ring) qui s'ouvre à vitesse constante et pâlit. Envoyer avec count = 0 et la « vitesse » = (rayon final, durée en ticks, rayon de départ). Teinté.
	 */
	public static final ParticleType<ArcanumParticleOptions> PRESSURE_RING = register("pressure_ring");

	public static void init() {
	}

	public static ArcanumParticleOptions of(ParticleType<ArcanumParticleOptions> type, int color, float scale) {
		return new ArcanumParticleOptions(type, color & 0xFFFFFF, scale);
	}

	private static ParticleType<ArcanumParticleOptions> register(String name) {
		ParticleType<ArcanumParticleOptions> type = FabricParticleTypes.complex(false,
			ArcanumParticleOptions::codec, ArcanumParticleOptions::streamCodec);
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Arcanum.id(name), type);
	}
}
