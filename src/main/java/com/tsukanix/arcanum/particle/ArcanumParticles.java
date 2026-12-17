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

	private ArcanumParticles() {
	}

	/** Charge la classe (enregistrement des types). */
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
