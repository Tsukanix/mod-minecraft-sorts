package com.tsukanix.arcanum.client.particle;

import org.joml.Quaternionf;

import com.tsukanix.arcanum.particle.ArcanumParticleOptions;
import com.tsukanix.arcanum.particle.ArcanumParticles;

import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.util.Mth;

/**
 * Rendu des particules maison ({@link ArcanumParticles}) : une seule classe, un comportement par type.
 * Toujours en pleine lumière (elles brillent la nuit), teintées par la couleur du sort, avec fondu d'entrée et de sortie.
 */
public final class ArcanumParticle extends SingleQuadParticle {
	private static final int FULL_BRIGHT = 0xF000F0;

	private enum Kind {
		RUNE, STAR_SPARK, EMBER, ICE_SHARD, VOID_WISP, BLADE_SLASH, WIND_STREAK, PETAL, SHOCKWAVE, ARC
	}

	private final Kind kind;
	private final SpriteSet sprites;
	private final float baseSize;
	private final boolean animated;
	private float spin;
	/** Onde de choc : rayon final. */
	private float waveRadius;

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
		}
		this.animated = anim;
		this.baseSize = quadSize;
		if (animated) {
			setSpriteFromAge(sprites);
		}
	}

	@Override
	public void tick() {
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
			default -> alpha = fade;
		}
	}

	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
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
		return FULL_BRIGHT;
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
	}

	private static void register(ParticleType<ArcanumParticleOptions> type, Kind kind) {
		ParticleProviderRegistry.getInstance().register(type, sprites ->
			(options, level, x, y, z, xa, ya, za, random) -> new ArcanumParticle(level, x, y, z, xa, ya, za, sprites, kind, options));
	}
}
