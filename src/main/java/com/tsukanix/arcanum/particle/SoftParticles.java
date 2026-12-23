package com.tsukanix.arcanum.particle;

import net.minecraft.core.particles.ParticleOptions;

/**
 * Vague 11 (demande de Tsukanix : « des textures plus lisses et moins cubiques ») : équivalents lisses des particules de
 * Minecraft que les sorts utilisaient. Les particules de base sont de petits dessins de 8 pixels, très « cubiques » une
 * fois agrandies ; celles-ci sont des textures HD à bords doux et halo (tools/textures/hd/lisse.ps1).
 *
 * <p><b>Graphisme seulement.</b> Chaque remplaçante reproduit le mouvement de l'originale (même façon d'utiliser la
 * vitesse envoyée, durée de vie et taille proches) ; le nombre de particules, leur position et tout le reste des sorts
 * ne changent pas. Pour un nouveau sort, utiliser ces constantes plutôt que {@code ParticleTypes}.
 */
public final class SoftParticles {
	public static final ParticleOptions CLOUD = ArcanumParticles.of(ArcanumParticles.PUFF, 0xF2F4F8, 1F);
	public static final ParticleOptions SMOKE = ArcanumParticles.of(ArcanumParticles.PUFF, 0x4A4A52, 0.9F);
	public static final ParticleOptions LARGE_SMOKE = ArcanumParticles.of(ArcanumParticles.PUFF, 0x3A3A42, 1.8F);
	public static final ParticleOptions CAMPFIRE_COSY_SMOKE = ArcanumParticles.of(ArcanumParticles.PUFF, 0x8E8E96, 3F);
	public static final ParticleOptions CAMPFIRE_SIGNAL_SMOKE = ArcanumParticles.of(ArcanumParticles.PUFF, 0x9A9AA2, 3.5F);
	public static final ParticleOptions SQUID_INK = ArcanumParticles.of(ArcanumParticles.PUFF, 0x120E1A, 1.1F);
	public static final ParticleOptions FLAME = ArcanumParticles.of(ArcanumParticles.FLARE, 0xFFFFFF, 1F);
	public static final ParticleOptions SMALL_FLAME = ArcanumParticles.of(ArcanumParticles.FLARE, 0xFFFFFF, 0.5F);
	public static final ParticleOptions LAVA = ArcanumParticles.of(ArcanumParticles.MAGMA, 0xFF8A2A, 1F);
	public static final ParticleOptions END_ROD = ArcanumParticles.of(ArcanumParticles.GLINT, 0xFFF6E6, 1F);
	public static final ParticleOptions FIREWORK = ArcanumParticles.of(ArcanumParticles.GLINT, 0xFFFFFF, 0.8F);
	public static final ParticleOptions SNOWFLAKE = ArcanumParticles.of(ArcanumParticles.SNOW, 0xEAF6FF, 1F);
	public static final ParticleOptions ELECTRIC_SPARK = ArcanumParticles.of(ArcanumParticles.ZAP, 0xD8F0FF, 1F);
	public static final ParticleOptions EXPLOSION = ArcanumParticles.of(ArcanumParticles.BLAST, 0xFFFFFF, 1F);
	public static final ParticleOptions EXPLOSION_EMITTER = ArcanumParticles.of(ArcanumParticles.BLAST_EMITTER, 0xFFFFFF, 1F);
	public static final ParticleOptions PORTAL = ArcanumParticles.of(ArcanumParticles.MOTE_IN, 0xB066FF, 1F);
	public static final ParticleOptions ENCHANT = ArcanumParticles.of(ArcanumParticles.MOTE_IN, 0xE4DCFF, 0.8F);
	public static final ParticleOptions REVERSE_PORTAL = ArcanumParticles.of(ArcanumParticles.MOTE_OUT, 0xB066FF, 1F);
	public static final ParticleOptions SWEEP_ATTACK = ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, 0xF4F4FF, 0.8F);
	public static final ParticleOptions CRIT = ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFF2D0, 0.6F);
	public static final ParticleOptions GUST = ArcanumParticles.of(ArcanumParticles.GUST, 0xF0F6FA, 1F);
	public static final ParticleOptions HAPPY_VILLAGER = ArcanumParticles.of(ArcanumParticles.GLOW, 0x7CFF6A, 0.9F);
	public static final ParticleOptions COMPOSTER = ArcanumParticles.of(ArcanumParticles.GLOW, 0x9CE05A, 0.7F);
	public static final ParticleOptions GLOW = ArcanumParticles.of(ArcanumParticles.GLOW, 0x6AF0E0, 0.9F);
	public static final ParticleOptions WAX_ON = ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFB347, 0.8F);
	public static final ParticleOptions WITCH = ArcanumParticles.of(ArcanumParticles.GLOW, 0xA45CE6, 0.9F);
	public static final ParticleOptions CRIMSON_SPORE = ArcanumParticles.of(ArcanumParticles.GLOW, 0xE0404A, 0.6F);
	public static final ParticleOptions SPORE_BLOSSOM_AIR = ArcanumParticles.of(ArcanumParticles.GLOW, 0xF0A0D8, 0.6F);

	private SoftParticles() {
	}
}
