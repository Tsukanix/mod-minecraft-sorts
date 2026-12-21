package com.tsukanix.arcanum.client.particle;

import org.joml.Quaternionf;

import com.tsukanix.arcanum.particle.ArcanumParticleOptions;
import com.tsukanix.arcanum.particle.ArcanumParticles;

import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Rendu des particules maison ({@link ArcanumParticles}) : une seule classe, un comportement par type.
 * Toujours en pleine lumière (elles brillent la nuit), teintées par la couleur du sort, avec fondu d'entrée et de sortie.
 */
public final class ArcanumParticle extends SingleQuadParticle {
	private static final int FULL_BRIGHT = 0xF000F0;

	private enum Kind {
		RUNE, STAR_SPARK, EMBER, ICE_SHARD, VOID_WISP, BLADE_SLASH, WIND_STREAK, PETAL, SHOCKWAVE, ARC, TWISTER, TWISTER_BIT,
		DRAGON, DRAGON_SCALE, LIGHTNING_SPARK, SPECTRAL_FLAME, SPIRAL_ENERGY, HELIX, DRILL_SPARK, WARD, WARD_CELL,
		// Vague 11 : remplaçantes lisses des particules de Minecraft (SoftParticles), même mouvement que l'originale
		GLOW, GLINT, PUFF, FLARE, MAGMA, SNOW, ZAP, BLAST, BLAST_EMITTER, MOTE_IN, MOTE_OUT, GUST,
		// Décembre 2026 : onde de choc du Soleil volé
		DUST_WALL, PRESSURE_RING
	}

	/** Mur de poussière : lumière fixe (ciel 10, bloc 10), pour rester visible la nuit sans briller. */
	private static final int DUST_LIGHT = 0xA000A0;
	/** Anneau de pression : rayon de l'anneau dessiné dans sa texture, en fraction de la demi-largeur. */
	private static final float RING_EDGE = 0.9F;

	/** Égide : alvéoles par émetteur (option Particules : Toutes). */
	private static final int WARD_CELLS = 120;

	/** Tornade : morceaux créés par émetteur, et évasement de l'orbite (blocs de rayon gagnés par bloc de montée). */
	private static final int TWISTER_BITS = 34;
	private static final double TWISTER_FLARE = 0.35;

	private final Kind kind;
	private final SpriteSet sprites;
	private final float baseSize;
	private final boolean animated;
	private float spin;
	/** Onde de choc : rayon final. */
	private float waveRadius;
	/** Anneau de pression : rayon de départ, centre de l'anneau (la particule elle-même suit la caméra, voir tickRing). */
	private float startRadius;
	private double ringX;
	private double ringY;
	private double ringZ;
	/** Morceau de tornade : axe (x, z), rayon et angle de l'orbite, vitesse angulaire (rad/tick), montée (bloc/tick). */
	private double axisX;
	private double axisZ;
	private double orbitRadius;
	private double angle;
	private double omega;
	private double rise;
	/** Écaille du dragon : ticks avant d'apparaître, et décalage du scintillement. */
	private int delay;
	private float flicker;
	/** Éclats qui convergent ou s'éloignent : point de départ et décalage donné. */
	private double startX;
	private double startY;
	private double startZ;
	private double offX;
	private double offY;
	private double offZ;

	private ArcanumParticle(ClientLevel level, double x, double y, double z, double xa, double ya, double za,
			SpriteSet sprites, Kind kind, ArcanumParticleOptions options) {
		super(level, x, y, z, sprites.first());
		this.kind = kind;
		this.sprites = sprites;
		this.xd = xa;
		this.yd = ya;
		this.zd = za;
		this.hasPhysics = false;
		this.gravity = 0;
		this.friction = 0.96F;
		int c = options.color();
		float shade = 0.9F + random.nextFloat() * 0.1F;
		setColor(((c >> 16) & 0xFF) / 255F * shade, ((c >> 8) & 0xFF) / 255F * shade, (c & 0xFF) / 255F * shade);
		float s = Math.max(0.05F, options.scale());
		boolean anim = false;
		switch (kind) {
			case RUNE -> {
				lifetime = 26 + random.nextInt(14);
				quadSize = 0.22F * s;
				yd = Math.max(yd, 0.02);
				friction = 0.92F;
				setSprite(sprites.get(random)); // un symbole au hasard, fixe
			}
			case STAR_SPARK -> {
				lifetime = 12 + random.nextInt(10);
				quadSize = 0.18F * s;
				friction = 0.88F;
				anim = true;
			}
			case EMBER -> {
				lifetime = 20 + random.nextInt(25);
				quadSize = 0.1F * s;
				gravity = -0.015F;
				friction = 0.94F;
			}
			case ICE_SHARD -> {
				lifetime = 20 + random.nextInt(12);
				quadSize = 0.14F * s;
				gravity = 0.05F;
				spin = (random.nextFloat() - 0.5F) * 0.6F;
				setSprite(sprites.get(random));
			}
			case VOID_WISP -> {
				lifetime = 16 + random.nextInt(10);
				quadSize = 0.2F * s;
				friction = 0.9F;
				spin = (random.nextFloat() - 0.5F) * 0.3F;
			}
			case BLADE_SLASH -> {
				lifetime = 6 + random.nextInt(3);
				quadSize = 1.2F * s;
				friction = 0.6F;
				roll = random.nextFloat() * Mth.TWO_PI;
			}
			case WIND_STREAK -> {
				lifetime = 8 + random.nextInt(6);
				quadSize = 0.35F * s;
				friction = 0.97F;
				roll = (float) Math.atan2(yd, Math.sqrt(xd * xd + zd * zd));
			}
			case PETAL -> {
				lifetime = 40 + random.nextInt(30);
				quadSize = 0.1F * s;
				gravity = 0.012F;
				friction = 0.97F;
				spin = (random.nextFloat() - 0.5F) * 0.25F;
				setSprite(sprites.get(random));
			}
			case SHOCKWAVE -> {
				lifetime = 12;
				// La vitesse x donnée sert de rayon final ; l'onde ne bouge pas.
				waveRadius = (float) Math.max(1.0, Math.abs(xa)) * s;
				xd = yd = zd = 0;
				friction = 0F;
				quadSize = 0.3F;
			}
			case DUST_WALL -> {
				// Bouffée du mur de poussière : part avec la vitesse donnée (celle du front), ralentit, gonfle et monte un peu.
				lifetime = 60 + random.nextInt(40);
				quadSize = (0.26F + random.nextFloat() * 0.12F) * s;
				gravity = -0.03F;
				friction = 0.955F;
				setSprite(sprites.get(random));
				roll = random.nextFloat() * Mth.TWO_PI;
				oRoll = roll;
				spin = (random.nextFloat() - 0.5F) * 0.03F;
			}
			case PRESSURE_RING -> {
				// (xa, ya, za) = (rayon final, durée en ticks, rayon de départ) : l'anneau s'ouvre à vitesse constante.
				waveRadius = (float) Math.max(1.0, Math.abs(xa));
				lifetime = Math.max(10, (int) Math.abs(ya));
				startRadius = (float) Math.max(0.5, Math.abs(za));
				ringX = x;
				ringY = y;
				ringZ = z;
				xd = yd = zd = 0;
				friction = 0F;
				quadSize = startRadius / RING_EDGE;
			}
			case ARC -> {
				lifetime = 3 + random.nextInt(3);
				quadSize = 0.075F * s;
				xd = yd = zd = 0;
				friction = 0F;
				double len = Math.sqrt(xa * xa + ya * ya + za * za);
				if (len > 0.3) {
					// Particule « émettrice » : trace l'arc en points, puis disparaît.
					emitArc(level, options, x, y, z, xa, ya, za, len);
					remove();
				}
			}
			case TWISTER -> {
				// Émetteur : (xa, ya, za) = (rayon bas, rayon haut, hauteur). Il crée la tranche d'entonnoir puis disparaît.
				xd = yd = zd = 0;
				emitTwister(level, options, x, y, z, xa, ya, za);
				remove();
			}
			case TWISTER_BIT -> {
				// (xa, ya, za) = (axe x, vitesse angulaire, axe z) ; la position donnée est déjà sur l'orbite.
				axisX = xa;
				axisZ = za;
				omega = ya;
				xd = yd = zd = 0;
				friction = 1F;
				orbitRadius = Math.sqrt((x - axisX) * (x - axisX) + (z - axisZ) * (z - axisZ));
				angle = Math.atan2(z - axisZ, x - axisX);
				boolean cloud = s >= 2.5F;
				rise = cloud ? 0 : 0.015 + random.nextDouble() * 0.05;
				lifetime = cloud ? 40 + random.nextInt(24) : 22 + random.nextInt(16);
				quadSize = (0.12F + random.nextFloat() * 0.14F) * s;
				setSprite(sprites.get(random));
				float k = 0.6F + random.nextFloat() * 0.45F; // morceaux plus ou moins sombres
				setColor(Math.min(1F, rCol * k), Math.min(1F, gCol * k), Math.min(1F, bCol * k));
				roll = random.nextFloat() * Mth.TWO_PI;
				oRoll = roll;
				spin = (random.nextFloat() - 0.5F) * 0.3F;
			}
			case DRAGON -> {
				// Émetteur : (xa, ya, za) = vecteur de la queue à la tête. Il crée tout le corps puis disparaît.
				xd = yd = zd = 0;
				emitDragon(level, options, x, y, z, xa, ya, za);
				remove();
			}
			case DRAGON_SCALE -> {
				// (xa, ya) = (délai, durée) en ticks ; immobile, elle apparaît au bout du délai.
				delay = Math.max(0, (int) xa);
				lifetime = delay + Math.max(4, (int) ya);
				xd = yd = zd = 0;
				friction = 0.9F;
				quadSize = 0.16F * s;
				setSprite(sprites.get(random));
				roll = (random.nextFloat() - 0.5F) * 0.9F;
				oRoll = roll;
				flicker = random.nextFloat() * Mth.TWO_PI;
			}
			case LIGHTNING_SPARK -> {
				lifetime = 7 + random.nextInt(6);
				quadSize = 0.3F * s;
				friction = 0.82F;
				roll = random.nextFloat() * Mth.TWO_PI;
				oRoll = roll;
				anim = true;
			}
			case SPECTRAL_FLAME -> {
				lifetime = 16 + random.nextInt(10);
				quadSize = 0.32F * s;
				gravity = -0.4F; // monte de plus en plus vite
				friction = 0.9F;
				anim = true;
			}
			case SPIRAL_ENERGY -> {
				lifetime = 9 + random.nextInt(5);
				quadSize = 0.35F * s;
				friction = 0.8F;
				spin = random.nextBoolean() ? 0.35F : -0.35F;
				roll = random.nextFloat() * Mth.TWO_PI;
				oRoll = roll;
				anim = true;
			}
			case HELIX -> {
				// Émetteur : (xa, ya, za) = axe de l'hélice ; échelle = rayon.
				xd = yd = zd = 0;
				emitHelix(level, options, x, y, z, xa, ya, za);
				remove();
			}
			case DRILL_SPARK -> {
				lifetime = 10 + random.nextInt(9);
				quadSize = 0.12F * s;
				gravity = 1.2F;
				friction = 0.97F;
			}
			case WARD -> {
				// Émetteur : (xa, ya, za) = (rayon, phase, -). Il crée la sphère d'alvéoles puis disparaît.
				xd = yd = zd = 0;
				emitWard(level, options, x, y, z, xa, ya);
				remove();
			}
			case WARD_CELL -> {
				lifetime = 7 + random.nextInt(3);
				quadSize = (0.3F + random.nextFloat() * 0.12F) * s;
				xd = yd = zd = 0;
				friction = 1F;
				setSprite(sprites.get(random));
				flicker = random.nextFloat() * Mth.TWO_PI;
			}
			// ---------- Vague 11 : mêmes mouvements que les particules de Minecraft qu'elles remplacent ----------
			case GLOW -> {
				// Poussière : la vitesse donnée ne fixe que la direction d'une petite dérive (qui monte un peu).
				drift(xa, ya, za, 0.1, 0);
				lifetime = Math.max(1, (int) (8.0 / (random.nextFloat() * 0.8F + 0.2F) * s));
				quadSize = (0.11F + random.nextFloat() * 0.11F) * 0.75F * s * 1.7F;
				friction = 0.96F;
				flicker = random.nextFloat() * Mth.TWO_PI;
			}
			case GLINT -> {
				// Baguette de l'End : suit la vitesse donnée, ralentit vite, descend à peine.
				lifetime = 60 + random.nextInt(12);
				quadSize = (0.1F + random.nextFloat() * 0.1F) * 0.75F * s * 1.8F;
				gravity = 0.0125F;
				friction = 0.91F;
				setSprite(sprites.get(random));
				flicker = random.nextFloat() * Mth.TWO_PI;
			}
			case PUFF -> {
				// Nuage : petite dérive qui monte + vitesse donnée ; il gonfle en s'effaçant. Grandes échelles = fumée de feu de camp.
				drift(0, 0, 0, 0.1, 0);
				xd += xa;
				yd += ya;
				zd += za;
				boolean campfire = s >= 2.9F;
				lifetime = campfire ? 80 + random.nextInt(60) : (int) (8.0 / (random.nextFloat() * 0.8F + 0.3F) * 2.5F);
				quadSize = (0.2F + random.nextFloat() * 0.15F) * s;
				gravity = campfire ? -0.08F : -0.04F;
				friction = campfire ? 0.98F : 0.96F;
				setSprite(sprites.get(random));
				roll = random.nextFloat() * Mth.TWO_PI;
				oRoll = roll;
				spin = (random.nextFloat() - 0.5F) * 0.05F;
			}
			case FLARE -> {
				// Flamme : la vitesse donnée, plus une dérive minuscule ; elle rétrécit en fin de vie.
				drift(xa, ya, za, 0.01, 1);
				yd -= 0.001;
				lifetime = (int) (8.0 / (random.nextFloat() * 0.8F + 0.2F)) + 4;
				quadSize = (0.1F + random.nextFloat() * 0.1F) * s * 1.7F;
				friction = 0.96F;
				anim = true;
			}
			case MAGMA -> {
				// Lave : saute toute seule vers le haut puis retombe.
				xd = xa * 0.8 + (random.nextDouble() - 0.5) * 0.08;
				yd = random.nextFloat() * 0.4F + 0.05F;
				zd = za * 0.8 + (random.nextDouble() - 0.5) * 0.08;
				lifetime = (int) (16.0 / (random.nextFloat() * 0.8F + 0.2F));
				quadSize = (0.1F + random.nextFloat() * 0.1F) * (random.nextFloat() * 2F + 0.2F) * s * 1.4F;
				gravity = 0.75F;
				friction = 0.999F;
			}
			case SNOW -> {
				// Flocon : vitesse donnée + léger souffle, descend en flottant.
				xd = xa + (random.nextDouble() * 2 - 1) * 0.05;
				yd = ya + (random.nextDouble() * 2 - 1) * 0.05;
				zd = za + (random.nextDouble() * 2 - 1) * 0.05;
				lifetime = Math.min(90, (int) (32.0 / (random.nextFloat() * 0.8F + 0.2F)));
				quadSize = (0.1F + random.nextFloat() * 0.1F) * s * 1.2F;
				gravity = 0.225F;
				friction = 1F;
				setSprite(sprites.get(random));
				spin = (random.nextFloat() - 0.5F) * 0.12F;
			}
			case ZAP -> {
				// Étincelle électrique : un quart de la vitesse donnée, très brève.
				xd = xa * 0.25;
				yd = ya * 0.25;
				zd = za * 0.25;
				lifetime = 2 + random.nextInt(3);
				quadSize = (0.1F + random.nextFloat() * 0.1F) * s * 1.3F;
				friction = 0.96F;
				roll = random.nextFloat() * Mth.TWO_PI;
				oRoll = roll;
				setSprite(sprites.get(random));
			}
			case BLAST -> {
				// Explosion : immobile, taille donnée par la vitesse x (comme celle de Minecraft), puis fumée.
				xd = yd = zd = 0;
				lifetime = 6 + random.nextInt(4);
				quadSize = 2.0F * (1.0F - (float) Math.clamp(xa, 0.0, 1.0) * 0.5F) * s * 1.15F;
				friction = 0F;
				roll = random.nextFloat() * Mth.TWO_PI;
				oRoll = roll;
				anim = true;
			}
			case BLAST_EMITTER -> {
				// Émetteur : 8 ticks de boules de feu autour du point (comme celui de Minecraft), invisible lui-même.
				xd = yd = zd = 0;
				lifetime = 8;
				quadSize = 0F;
				friction = 0F;
			}
			case MOTE_IN, MOTE_OUT -> {
				// Portail : part de (position + vitesse donnée) et revient au point ; portail inversé : s'éloigne en accélérant.
				startX = x;
				startY = y;
				startZ = z;
				offX = xa;
				offY = ya;
				offZ = za;
				xd = yd = zd = 0;
				friction = 1F;
				lifetime = kind == Kind.MOTE_IN ? 40 + random.nextInt(10) : 60 + random.nextInt(2);
				quadSize = (0.1F + random.nextFloat() * 0.04F) * s * 1.6F;
				setSprite(sprites.get(random));
				flicker = random.nextFloat() * Mth.TWO_PI;
				if (kind == Kind.MOTE_IN) {
					setPos(x + xa, y + ya + 1, z + za);
					xo = this.x;
					yo = this.y;
					zo = this.z;
				}
			}
			case GUST -> {
				// Rafale : un tourbillon immobile, bref.
				xd = yd = zd = 0;
				lifetime = 12 + random.nextInt(4);
				quadSize = 1.0F * s;
				friction = 0F;
				spin = random.nextBoolean() ? 0.2F : -0.2F;
				roll = random.nextFloat() * Mth.TWO_PI;
				oRoll = roll;
				anim = true;
			}
		}
		this.animated = anim;
		this.baseSize = quadSize;
		if (animated) {
			setSpriteFromAge(sprites);
		}
	}

	/**
	 * Vitesse de départ des particules de Minecraft : direction (donnée + hasard), vitesse au hasard autour de 0,1 bloc
	 * par tick qui monte un peu, multipliée par {@code keep}, plus {@code add} fois la vitesse donnée.
	 */
	private void drift(double xa, double ya, double za, double keep, double add) {
		double nx = xa + (random.nextDouble() * 2 - 1) * 0.4;
		double ny = ya + (random.nextDouble() * 2 - 1) * 0.4;
		double nz = za + (random.nextDouble() * 2 - 1) * 0.4;
		double speed = (random.nextDouble() + random.nextDouble() + 1) * 0.15 * 0.4;
		double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (len < 1.0E-6) {
			len = 1;
		}
		xd = (nx / len * speed) * keep + xa * add;
		yd = (ny / len * speed + 0.1) * keep + ya * add;
		zd = (nz / len * speed) * keep + za * add;
	}

	@Override
	public void tick() {
		if (kind == Kind.MOTE_IN || kind == Kind.MOTE_OUT) {
			tickMote();
			return;
		}
		if (kind == Kind.PRESSURE_RING) {
			tickRing();
			return;
		}
		if (kind == Kind.BLAST_EMITTER) {
			for (int i = 0; i < 6; i++) {
				level.addParticle(ArcanumParticles.of(ArcanumParticles.BLAST, 0xFFFFFF, 1F),
					x + (random.nextDouble() - random.nextDouble()) * 4.0, y + (random.nextDouble() - random.nextDouble()) * 4.0,
					z + (random.nextDouble() - random.nextDouble()) * 4.0, age / (double) lifetime, 0, 0);
			}
			if (++age >= lifetime) {
				remove();
			}
			return;
		}
		if (kind == Kind.SNOW) {
			xd *= 0.95;
			yd *= 0.9;
			zd *= 0.95;
		}
		super.tick();
		if (animated) {
			setSpriteFromAge(sprites);
		}
		oRoll = roll;
		roll += spin;
		float t = lifetime <= 0 ? 1 : age / (float) lifetime;
		float fade = Math.min(1F, Math.min(t * 6F, (1F - t) * 3F));
		switch (kind) {
			case STAR_SPARK -> {
				quadSize = baseSize * (0.6F + 0.6F * Math.abs(Mth.sin(age * 0.9F)));
				alpha = fade;
			}
			case EMBER -> {
				quadSize = baseSize * (1F - t * 0.7F);
				alpha = fade * (0.75F + 0.25F * Mth.sin(age * 1.7F));
			}
			case VOID_WISP -> {
				quadSize = baseSize * (1F - t * 0.6F);
				alpha = fade;
			}
			case BLADE_SLASH -> {
				quadSize = baseSize * (0.8F + 0.5F * t);
				alpha = 1F - t;
			}
			case ARC -> alpha = (age & 1) == 0 ? 1F : 0.55F; // grésille
			case SHOCKWAVE -> {
				float eased = 1F - (1F - t) * (1F - t);
				quadSize = 0.3F + waveRadius * eased;
				alpha = 1F - t;
			}
			case TWISTER_BIT -> {
				angle += omega;
				orbitRadius += rise * TWISTER_FLARE;
				setPos(axisX + Math.cos(angle) * orbitRadius, y + rise, axisZ + Math.sin(angle) * orbitRadius);
				alpha = fade;
			}
			case DRAGON_SCALE -> {
				int live = age - delay;
				if (live < 0) {
					alpha = 0F;
					quadSize = 0F;
					break;
				}
				int left = lifetime - age;
				float pop = Math.min(1F, live / 3F);
				float out = left < 10 ? left / 10F : 1F;
				if (left == 10) {
					// Dissolution : l'écaille se détache et monte en tournoyant.
					xd = (random.nextDouble() - 0.5) * 0.06;
					yd = 0.02 + random.nextDouble() * 0.03;
					zd = (random.nextDouble() - 0.5) * 0.06;
					spin = (random.nextFloat() - 0.5F) * 0.5F;
				}
				quadSize = baseSize * (live < 3 ? 1.3F * pop : 1F) * (0.35F + 0.65F * out);
				alpha = Math.min(pop, out) * (0.8F + 0.2F * Mth.sin(age * 1.4F + flicker));
			}
			case LIGHTNING_SPARK -> {
				quadSize = baseSize * (1F - t * 0.5F);
				alpha = fade * ((age & 1) == 0 ? 1F : 0.6F);
			}
			case SPECTRAL_FLAME -> {
				quadSize = baseSize * (t < 0.3F ? 0.6F + t / 0.3F * 0.5F : 1.1F - (t - 0.3F) * 0.9F);
				alpha = fade * 0.95F;
			}
			case SPIRAL_ENERGY -> {
				quadSize = baseSize * (1F - 0.4F * t);
				alpha = fade;
			}
			case DRILL_SPARK -> {
				oRoll = roll;
				roll = (float) Math.atan2(yd, Math.sqrt(xd * xd + zd * zd)) - Mth.HALF_PI / 2F;
				alpha = fade;
			}
			case WARD_CELL -> alpha = Math.min(1F, Math.min(t * 3F, (1F - t) * 3F)) * (0.38F + 0.17F * Mth.sin(age * 0.8F + flicker));
			case GLOW -> {
				quadSize = baseSize * (1F - t * 0.35F);
				alpha = fade * (0.85F + 0.15F * Mth.sin(age * 0.7F + flicker));
			}
			case GLINT -> alpha = Math.min(1F, (1F - t) * 2.5F) * (0.7F + 0.3F * Mth.sin(age * 0.9F + flicker));
			case PUFF -> {
				quadSize = baseSize * (0.7F + 0.8F * (1F - (1F - t) * (1F - t)));
				alpha = Math.min(1F, Math.min(t * 8F, (1F - t) * 1.6F)) * 0.78F;
			}
			case FLARE -> {
				quadSize = baseSize * (1F - t * t * 0.5F);
				alpha = Math.min(1F, (1F - t) * 4F);
			}
			case MAGMA -> {
				quadSize = baseSize * (1F - t * t);
				alpha = Math.min(1F, (1F - t) * 3F);
			}
			case SNOW -> alpha = Math.min(1F, Math.min(t * 6F, (1F - t) * 3F));
			case ZAP -> alpha = (age & 1) == 0 ? 1F : 0.7F;
			case BLAST -> {
				quadSize = baseSize * (0.75F + 0.35F * t);
				alpha = Math.min(1F, (1F - t) * 2.2F);
			}
			case GUST -> {
				quadSize = baseSize * (0.7F + 0.5F * t);
				alpha = Math.min(1F, Math.min(t * 5F, (1F - t) * 2F)) * 0.85F;
			}
			case DUST_WALL -> {
				quadSize = baseSize * (0.8F + 0.7F * (1F - (1F - t) * (1F - t)));
				alpha = Math.min(1F, Math.min(t * 10F, (1F - t) * 1.8F)) * 0.88F;
			}
			default -> alpha = fade;
		}
	}

	/** Éclats de portail : position calculée (comme les portails de Minecraft), pas de vitesse. */
	private void tickMote() {
		xo = x;
		yo = y;
		zo = z;
		if (age++ >= lifetime) {
			remove();
			return;
		}
		float p = age / (float) lifetime;
		if (kind == Kind.MOTE_IN) {
			float a = -p + p * p * 2F;
			float b = 1F - a;
			x = startX + offX * b;
			y = startY + offY * b + (1F - p);
			z = startZ + offZ * b;
		} else {
			x += offX * p;
			y += offY * p;
			z += offZ * p;
		}
		setPos(x, y, z);
		float fade = Math.min(1F, Math.min(p * 6F, (1F - p) * 3F));
		alpha = fade * (0.75F + 0.25F * Mth.sin(age * 0.8F + flicker));
		quadSize = baseSize * (kind == Kind.MOTE_IN ? 1F - p * 0.4F : 1F - p * 0.6F);
	}

	/**
	 * Anneau de pression : il s'ouvre à vitesse constante (comme le front de l'onde) et pâlit. Le jeu ne dessine une
	 * particule que si son point est dans le champ de la caméra ; l'anneau fait jusqu'à 2000 blocs de large et son centre
	 * est souvent hors champ : la particule se place donc devant la caméra, et {@link #extract} dessine l'anneau autour de
	 * son vrai centre.
	 */
	private void tickRing() {
		if (age++ >= lifetime) {
			remove();
			return;
		}
		float t = age / (float) lifetime;
		float radius = startRadius + (waveRadius - startRadius) * t;
		quadSize = radius / RING_EDGE;
		alpha = Math.min(1F, age / 4F) * 0.75F * (float) Math.pow(1F - t, 0.6);
		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		if (camera != null && camera.isInitialized()) {
			Vec3 eye = camera.position();
			org.joml.Vector3fc f = camera.forwardVector();
			double px = eye.x + f.x() * 4.0;
			double py = eye.y + f.y() * 4.0;
			double pz = eye.z + f.z() * 4.0;
			xo = x = px;
			yo = y = py;
			zo = z = pz;
		}
	}

	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
		if (kind == Kind.PRESSURE_RING) {
			Vec3 eye = camera.position();
			extractRotatedQuad(state, new Quaternionf().rotationX(-Mth.HALF_PI), (float) (ringX - eye.x), (float) (ringY - eye.y),
				(float) (ringZ - eye.z), partialTick);
			return;
		}
		if (kind == Kind.SHOCKWAVE) {
			// À plat au sol.
			extractRotatedQuad(state, camera, new Quaternionf().rotationX(-Mth.HALF_PI), partialTick);
			return;
		}
		super.extract(state, camera, partialTick);
	}

	@Override
	protected Layer getLayer() {
		return Layer.TRANSLUCENT;
	}

	@Override
	public int getLightCoords(float partialTick) {
		// Nuages et fumées prennent la lumière du monde, comme ceux de Minecraft ; le reste brille.
		if (kind == Kind.DUST_WALL) {
			// Au moins une lumière moyenne : la nuit tombe d'un coup, et la poussière doit rester visible.
			int world = super.getLightCoords(partialTick);
			return Math.max(world & 0xFFFF, DUST_LIGHT & 0xFFFF) | Math.max(world & 0xFFFF0000, DUST_LIGHT & 0xFFFF0000);
		}
		return kind == Kind.PUFF ? super.getLightCoords(partialTick) : FULL_BRIGHT;
	}

	/**
	 * Bulle de l'Égide (vague 10) : alvéoles réparties sur une sphère de rayon {@code radius} (spirale de Fibonacci),
	 * tournée de {@code phase} autour de la verticale, pour qu'elles glissent doucement d'un envoi à l'autre.
	 */
	private void emitWard(ClientLevel level, ArcanumParticleOptions options, double x, double y, double z, double radius, double phase) {
		int n = WARD_CELLS;
		ParticleStatus status = Minecraft.getInstance().options.particles().get();
		if (status == ParticleStatus.DECREASED) {
			n /= 2;
		} else if (status == ParticleStatus.MINIMAL) {
			n /= 4;
		}
		ArcanumParticleOptions cell = ArcanumParticles.of(ArcanumParticles.WARD_CELL, options.color(), options.scale());
		double golden = Math.PI * (3 - Math.sqrt(5));
		for (int i = 0; i < n; i++) {
			double cy = 1 - 2 * (i + 0.5) / n;
			double ring = Math.sqrt(1 - cy * cy);
			double a = i * golden + phase;
			level.addParticle(cell, x + Math.cos(a) * ring * radius, y + cy * radius, z + Math.sin(a) * ring * radius, 0, 0, 0);
		}
	}

	/** Zigzag de {@code (x, y, z)} à {@code (x, y, z) + v}, plus une petite branche. Points = particules ARC immobiles. */
	private void emitArc(ClientLevel level, ArcanumParticleOptions options, double x, double y, double z,
			double vx, double vy, double vz, double len) {
		int segments = Math.max(3, (int) (len / 0.7));
		double jitter = Math.min(1.2, 0.18 * Math.sqrt(len) + 0.1);
		double px = x;
		double py = y;
		double pz = z;
		boolean branched = false;
		for (int i = 1; i <= segments; i++) {
			double f = i / (double) segments;
			double env = i == segments ? 0 : Math.sin(Math.PI * f);
			double nx = x + vx * f + (random.nextDouble() - 0.5) * 2 * jitter * env;
			double ny = y + vy * f + (random.nextDouble() - 0.5) * 2 * jitter * env;
			double nz = z + vz * f + (random.nextDouble() - 0.5) * 2 * jitter * env;
			dots(level, options, px, py, pz, nx, ny, nz);
			if (!branched && i > 1 && i < segments - 1 && random.nextInt(3) == 0) {
				branched = true;
				double bl = len * 0.3;
				double bx = (random.nextDouble() - 0.5) * bl;
				double by = (random.nextDouble() - 0.5) * bl;
				double bz = (random.nextDouble() - 0.5) * bl;
				dots(level, options, nx, ny, nz, nx + bx, ny + by, nz + bz);
			}
			px = nx;
			py = ny;
			pz = nz;
		}
	}

	/**
	 * Tranche d'entonnoir : {@link #TWISTER_BITS} morceaux (moins si l'option Particules est réduite) entre {@code y} et
	 * {@code y + height}, rayon de {@code rBottom} à {@code rTop} (évasé en trompette). Toujours visibles, même de loin.
	 */
	private void emitTwister(ClientLevel level, ArcanumParticleOptions options, double x, double y, double z,
			double rBottom, double rTop, double height) {
		int n = TWISTER_BITS;
		ParticleStatus status = Minecraft.getInstance().options.particles().get();
		if (status == ParticleStatus.DECREASED) {
			n /= 2;
		} else if (status == ParticleStatus.MINIMAL) {
			n /= 4;
		}
		ArcanumParticleOptions bit = ArcanumParticles.of(ArcanumParticles.TWISTER_BIT, options.color(), options.scale());
		for (int i = 0; i < n; i++) {
			double f = random.nextDouble();
			double r = (rBottom + (rTop - rBottom) * Math.pow(f, 1.6)) * (0.75 + 0.5 * random.nextDouble());
			double a = random.nextDouble() * Math.PI * 2;
			double w = 0.55 / (1.0 + r * 0.22); // plus rapide près de l'axe
			level.addAlwaysVisibleParticle(bit, true, x + Math.cos(a) * r, y + f * height, z + Math.sin(a) * r, x, w, z);
		}
	}

	/**
	 * Corps du dragon : un tube d'écailles qui ondule autour de la ligne (sinusoïde en hélice aplatie), fin à la queue et
	 * large à la tête. Cœur blanc, écailles jaune clair dessus, couleur du sort sur les flancs, orange dessous, nageoires
	 * orange. Les écailles apparaissent de la queue vers la tête (délai) et se dissolvent dans le même ordre (durée).
	 */
	private void emitDragon(ClientLevel level, ArcanumParticleOptions options, double x, double y, double z,
			double vx, double vy, double vz) {
		double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
		if (len < 0.5) {
			return;
		}
		double[][] b = basis(vx / len, vy / len, vz / len);
		double[] u = b[0];
		double[] w = b[1];
		ParticleStatus status = Minecraft.getInstance().options.particles().get();
		double step = status == ParticleStatus.MINIMAL ? 0.5 : status == ParticleStatus.DECREASED ? 0.3 : 0.2;
		int rings = Math.max(4, (int) (len / step));
		float size = Math.max(0.4F, options.scale());
		double waves = Math.max(1.2, len / 6.5);
		double phase = random.nextDouble() * Mth.TWO_PI;
		int gold = options.color();
		ArcanumParticleOptions core = ArcanumParticles.of(ArcanumParticles.DRAGON_SCALE, 0xFFFFFF, 1.6F * size);
		ArcanumParticleOptions top = ArcanumParticles.of(ArcanumParticles.DRAGON_SCALE, 0xFFF4A3, size);
		ArcanumParticleOptions side = ArcanumParticles.of(ArcanumParticles.DRAGON_SCALE, gold, size);
		ArcanumParticleOptions under = ArcanumParticles.of(ArcanumParticles.DRAGON_SCALE, 0xFF8C00, size);
		ArcanumParticleOptions fin = ArcanumParticles.of(ArcanumParticles.DRAGON_SCALE, 0xFF8C00, 1.5F * size);
		ArcanumParticleOptions spark = ArcanumParticles.of(ArcanumParticles.LIGHTNING_SPARK, 0xFFFFFF, 1F);
		for (int i = 0; i <= rings; i++) {
			double f = i / (double) rings;
			double amp = 1.3 * size * Math.pow(Math.sin(Math.PI * f), 0.8);
			double ang = f * Mth.TWO_PI * waves + phase;
			double s1 = Math.sin(ang) * amp;
			double s2 = Math.cos(ang) * amp * 0.55;
			double cx = x + vx * f + u[0] * s1 + w[0] * s2;
			double cy = y + vy * f + u[1] * s1 + w[1] * s2;
			double cz = z + vz * f + u[2] * s1 + w[2] * s2;
			double r = size * (0.2 + 0.55 * Math.pow(f, 0.7));
			int delay = (int) (f * 6);
			int life = 26 + (int) (f * 12);
			level.addAlwaysVisibleParticle(core, true, cx, cy, cz, delay, life, 0);
			for (int j = 0; j < 6; j++) {
				double a = j * Mth.TWO_PI / 6 + i * 0.55;
				double ca = Math.cos(a);
				double sa = Math.sin(a);
				ArcanumParticleOptions o = sa > 0.5 ? top : sa < -0.5 ? under : side;
				level.addAlwaysVisibleParticle(o, true, cx + (u[0] * ca + w[0] * sa) * r, cy + (u[1] * ca + w[1] * sa) * r,
					cz + (u[2] * ca + w[2] * sa) * r, delay, life, 0);
			}
			if (i % 5 == 0 && f < 0.94) {
				level.addAlwaysVisibleParticle(fin, true, cx + w[0] * r * 1.7, cy + w[1] * r * 1.7, cz + w[2] * r * 1.7,
					delay, life - 4, 0);
			}
			if (random.nextInt(4) == 0) {
				level.addAlwaysVisibleParticle(spark, true, cx, cy, cz, (random.nextDouble() - 0.5) * 0.3,
					(random.nextDouble() - 0.5) * 0.3, (random.nextDouble() - 0.5) * 0.3);
			}
		}
	}

	/**
	 * Double hélice d'énergie : deux brins de {@code SPIRAL_ENERGY} autour de l'axe, rayon {@code options.scale()} qui se
	 * resserre vers le bout, avec des étincelles claires. La phase dépend du temps : d'un envoi à l'autre, l'hélice tourne.
	 */
	private void emitHelix(ClientLevel level, ArcanumParticleOptions options, double x, double y, double z,
			double ax, double ay, double az) {
		double len = Math.sqrt(ax * ax + ay * ay + az * az);
		if (len < 0.2) {
			return;
		}
		double[][] b = basis(ax / len, ay / len, az / len);
		double[] u = b[0];
		double[] w = b[1];
		ParticleStatus status = Minecraft.getInstance().options.particles().get();
		int n = (int) (len * (status == ParticleStatus.MINIMAL ? 1.5 : status == ParticleStatus.DECREASED ? 3 : 5));
		double radius = Math.max(0.2, options.scale());
		double phase = (level.getGameTime() % 1000) * 0.55;
		ArcanumParticleOptions energy = ArcanumParticles.of(ArcanumParticles.SPIRAL_ENERGY, 0xFFFFFF, 1.1F);
		ArcanumParticleOptions spark = ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xB6FFD0, 1F);
		for (int strand = 0; strand < 2; strand++) {
			for (int i = 0; i <= n; i++) {
				double f = i / (double) Math.max(1, n);
				double a = phase + strand * Math.PI + f * len * 1.4;
				double r = radius * (1 - 0.45 * f);
				double ca = Math.cos(a);
				double sa = Math.sin(a);
				double px = x + ax * f + (u[0] * ca + w[0] * sa) * r;
				double py = y + ay * f + (u[1] * ca + w[1] * sa) * r;
				double pz = z + az * f + (u[2] * ca + w[2] * sa) * r;
				double tx = (-u[0] * sa + w[0] * ca) * 0.08;
				double ty = (-u[1] * sa + w[1] * ca) * 0.08;
				double tz = (-u[2] * sa + w[2] * ca) * 0.08;
				level.addAlwaysVisibleParticle(i % 4 == 0 ? spark : energy, true, px, py, pz, tx, ty, tz);
			}
		}
	}

	/** Deux vecteurs unitaires perpendiculaires à la direction (unitaire) donnée : u horizontal, w vers le haut si possible. */
	private static double[][] basis(double dx, double dy, double dz) {
		double ux = -dz;
		double uz = dx;
		double ul = Math.sqrt(ux * ux + uz * uz);
		if (ul < 1.0E-4) {
			ux = 1;
			uz = 0;
			ul = 1;
		}
		ux /= ul;
		uz /= ul;
		return new double[][] { { ux, 0, uz }, { -uz * dy, uz * dx - ux * dz, ux * dy } };
	}

	private static void dots(ClientLevel level, ArcanumParticleOptions options, double ax, double ay, double az,
			double bx, double by, double bz) {
		double d = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
		int n = Math.max(1, (int) (d / 0.16));
		for (int k = 0; k < n; k++) {
			double f = k / (double) n;
			level.addParticle(options, ax + (bx - ax) * f, ay + (by - ay) * f, az + (bz - az) * f, 0, 0, 0);
		}
	}

	// ---------- Enregistrement ----------

	public static void init() {
		register(ArcanumParticles.RUNE, Kind.RUNE);
		register(ArcanumParticles.STAR_SPARK, Kind.STAR_SPARK);
		register(ArcanumParticles.EMBER, Kind.EMBER);
		register(ArcanumParticles.ICE_SHARD, Kind.ICE_SHARD);
		register(ArcanumParticles.VOID_WISP, Kind.VOID_WISP);
		register(ArcanumParticles.BLADE_SLASH, Kind.BLADE_SLASH);
		register(ArcanumParticles.WIND_STREAK, Kind.WIND_STREAK);
		register(ArcanumParticles.PETAL, Kind.PETAL);
		register(ArcanumParticles.SHOCKWAVE, Kind.SHOCKWAVE);
		register(ArcanumParticles.ARC, Kind.ARC);
		register(ArcanumParticles.TWISTER, Kind.TWISTER);
		register(ArcanumParticles.TWISTER_BIT, Kind.TWISTER_BIT);
		register(ArcanumParticles.DRAGON, Kind.DRAGON);
		register(ArcanumParticles.DRAGON_SCALE, Kind.DRAGON_SCALE);
		register(ArcanumParticles.LIGHTNING_SPARK, Kind.LIGHTNING_SPARK);
		register(ArcanumParticles.SPECTRAL_FLAME, Kind.SPECTRAL_FLAME);
		register(ArcanumParticles.SPIRAL_ENERGY, Kind.SPIRAL_ENERGY);
		register(ArcanumParticles.HELIX, Kind.HELIX);
		register(ArcanumParticles.DRILL_SPARK, Kind.DRILL_SPARK);
		register(ArcanumParticles.WARD, Kind.WARD);
		register(ArcanumParticles.WARD_CELL, Kind.WARD_CELL);
		register(ArcanumParticles.GLOW, Kind.GLOW);
		register(ArcanumParticles.GLINT, Kind.GLINT);
		register(ArcanumParticles.PUFF, Kind.PUFF);
		register(ArcanumParticles.FLARE, Kind.FLARE);
		register(ArcanumParticles.MAGMA, Kind.MAGMA);
		register(ArcanumParticles.SNOW, Kind.SNOW);
		register(ArcanumParticles.ZAP, Kind.ZAP);
		register(ArcanumParticles.BLAST, Kind.BLAST);
		register(ArcanumParticles.BLAST_EMITTER, Kind.BLAST_EMITTER);
		register(ArcanumParticles.MOTE_IN, Kind.MOTE_IN);
		register(ArcanumParticles.MOTE_OUT, Kind.MOTE_OUT);
		register(ArcanumParticles.GUST, Kind.GUST);
		register(ArcanumParticles.DUST_WALL, Kind.DUST_WALL);
		register(ArcanumParticles.PRESSURE_RING, Kind.PRESSURE_RING);
	}

	private static void register(ParticleType<ArcanumParticleOptions> type, Kind kind) {
		ParticleProviderRegistry.getInstance().register(type, sprites ->
			(options, level, x, y, z, xa, ya, za, random) -> new ArcanumParticle(level, x, y, z, xa, ya, za, sprites, kind, options));
	}
}
