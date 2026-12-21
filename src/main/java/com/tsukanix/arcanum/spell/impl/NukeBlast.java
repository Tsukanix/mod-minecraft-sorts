package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.SoftParticles;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Explosion « nucléaire » du Soleil volé (demande de Tommy-Jean, décembre 2026) : tout ce qui se voit et s'entend après
 * l'impact, indépendant du sort (le lanceur peut relancer d'autres sorts pendant que le champignon tient dans le ciel).
 * Inspiré de l'allure des mods d'explosions nucléaires ; code, modèles et textures sont les nôtres.
 *
 * <ul>
 * <li>flash blanc visible de très loin, halo de condensation qui s'ouvre dans l'air juste après ;</li>
 * <li>mur de poussière qui file au ras du sol (il suit le relief) jusqu'à {@link #DUST_RADIUS} blocs ;</li>
 * <li>boule de feu qui monte et refroidit (blanc → orange → rouge sombre → fumée grise), puis devient le chapeau d'un
 * <b>champignon</b> : tige épaisse et chapeau en anneau qui s'enroule sur lui-même en montant jusqu'à ~150 blocs ; il tient
 * {@link #HOLD_TICKS} ticks (45 s), puis s'efface en {@link #FADE_TICKS} ;</li>
 * <li>le bruit arrive en retard chez les joueurs lointains (≈ {@link #SOUND_SPEED} blocs par tick), avec une secousse.</li>
 * </ul>
 * Volume : {@link #PUFFS} modèles « nuke_puff » au plus (entités d'affichage, propre plafond) et ~{@link #PARTICLE_BUDGET}
 * particules par tick.
 */
public final class NukeBlast {
	static final int HOLD_TICKS = 900;
	static final int FADE_TICKS = 200;
	static final double DUST_RADIUS = 260.0;
	static final double DUST_SPEED = 2.4;
	static final double SOUND_SPEED = 8.5;
	static final double HEARD_RADIUS = 2000.0;
	static final double CAP_HEIGHT = 140.0;
	static final int TORUS = 16;
	static final int DOME = 4;
	static final int STEM = 8;
	static final int PUFFS = TORUS + DOME + STEM;
	static final int PARTICLE_BUDGET = 220;

	private static final List<NukeBlast> BLASTS = new ArrayList<>();

	private final ServerLevel level;
	private final Vec3 at;
	private final FxScope scope;
	private final FxModel[] puffs = new FxModel[PUFFS];
	private final int[] closedAt = new int[PUFFS];
	private final List<Boom> booms = new ArrayList<>();
	private final RandomSource random;
	private int age;
	private int budget;

	private record Boom(UUID player, int tick, double distance) {
	}

	private NukeBlast(ServerLevel level, Vec3 at) {
		this.level = level;
		this.at = at;
		this.random = RandomSource.create(level.getGameTime() ^ (long) at.x * 31L ^ (long) at.z);
		this.scope = new FxScope(level, null).allowUpTo(PUFFS + 4);
		for (int i = 0; i < PUFFS; i++) {
			puffs[i] = scope.model("nuke_puff", at.add(0, 4, 0), new Matrix4f().scale(0.5F), 0xFFFFFF, 12F);
			if (puffs[i] != null) {
				puffs[i].interpolation(4);
			}
			closedAt[i] = -1;
		}
		// Le bruit et la secousse : en retard selon la distance (vitesse du son « de jeu »).
		for (ServerPlayer p : level.players()) {
			double d = p.position().distanceTo(at);
			if (d <= HEARD_RADIUS) {
				booms.add(new Boom(p.getUUID(), (int) (d / SOUND_SPEED), d));
			}
		}
		ScreenFx.flash(level, at, HEARD_RADIUS * 0.75, 1F, 0xFFFFFF);
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(NukeBlast::tickAll);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			BLASTS.forEach(b -> b.scope.close());
			BLASTS.clear();
		});
	}

	/** Démarre l'explosion à l'impact. */
	public static void start(ServerLevel level, Vec3 at) {
		BLASTS.add(new NukeBlast(level, at));
	}

	/** Explosions encore visibles (tests). */
	public static int active() {
		return BLASTS.size();
	}

	/** Modèles du champignon encore visibles, toutes explosions confondues (tests). */
	public static int puffs() {
		int n = 0;
		for (NukeBlast b : BLASTS) {
			for (FxModel m : b.puffs) {
				if (m != null && !m.isRemoved()) {
					n++;
				}
			}
		}
		return n;
	}

	private static void tickAll(MinecraftServer server) {
		if (BLASTS.isEmpty()) {
			return;
		}
		Iterator<NukeBlast> it = BLASTS.iterator();
		while (it.hasNext()) {
			NukeBlast b = it.next();
			boolean alive;
			try {
				alive = b.tick();
			} catch (RuntimeException e) {
				com.tsukanix.arcanum.Arcanum.LOGGER.error("Explosion du Soleil volé : exception, effet arrêté", e);
				alive = false;
			}
			if (!alive) {
				b.scope.close();
				it.remove();
			}
		}
	}

	// ------------------------------------------------------------------ déroulé

	private boolean tick() {
		int t = age++;
		budget = PARTICLE_BUDGET;
		tickBooms(t);
		if (t < 40) {
			condensationRing(t);
		}
		if (t * DUST_SPEED < DUST_RADIUS) {
			dustWall(t);
		}
		cloud(t);
		return t < HOLD_TICKS + FADE_TICKS;
	}

	/** Le bruit arrive : grondement, onde sonore, tonnerre ; secousse qui baisse avec la distance. */
	private void tickBooms(int t) {
		if (booms.isEmpty()) {
			return;
		}
		Iterator<Boom> it = booms.iterator();
		while (it.hasNext()) {
			Boom b = it.next();
			if (t < b.tick()) {
				continue;
			}
			it.remove();
			if (!(level.getServer().getPlayerList().getPlayer(b.player()) instanceof ServerPlayer p) || p.level() != level) {
				continue;
			}
			double k = Math.max(0.0, 1.0 - b.distance() / HEARD_RADIUS);
			float vol = (float) (1.5 + 4.0 * k);
			play(p, "entity.generic.explode", vol, 0.3F);
			play(p, "entity.warden.sonic_boom", vol, 0.45F);
			play(p, "entity.lightning_bolt.thunder", vol, 0.5F);
			if (b.distance() < 400) {
				play(p, "entity.generic.explode", vol, 0.5F);
			}
			ScreenFx.shakePlayer(p, (float) Math.max(0.35, 2.6 * k * k + 0.3 * k), (int) (25 + 35 * k));
		}
	}

	/** Son joué pour un seul joueur, venant de la direction de l'explosion (12 blocs devant lui). */
	private void play(ServerPlayer p, String vanillaId, float volume, float pitch) {
		Vec3 eye = p.getEyePosition();
		Vec3 dir = at.subtract(eye);
		Vec3 src = dir.lengthSqr() < 1.0E-4 ? eye : eye.add(dir.normalize().scale(Math.min(12.0, dir.length())));
		Holder<SoundEvent> sound = Holder.direct(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft", vanillaId)));
		p.connection.send(new ClientboundSoundPacket(sound, SoundSource.PLAYERS, src.x, src.y, src.z, volume, pitch, random.nextLong()));
	}

	/** Halo de condensation : anneaux blancs fins qui s'ouvrent dans l'air autour de la boule de feu, puis s'effacent. */
	private void condensationRing(int t) {
		if (t < 2) {
			return;
		}
		double r = 10 + t * 7.0;
		int points = (int) Math.min(90, 20 + r * 0.4) * (40 - t) / 40;
		ParticleOptions white = ArcanumParticles.of(ArcanumParticles.PUFF, 0xF6F8FC, 2.4F);
		ring(white, at.add(0, 26 + t * 0.9, 0), r, points, 0.0);
		ring(white, at.add(0, 48 + t * 1.2, 0), r * 0.72, points / 2, 0.0);
	}

	/** Mur de poussière au ras du sol : chaque point est posé sur le relief (chunks chargés seulement). */
	private void dustWall(int t) {
		double r = 6 + t * DUST_SPEED;
		int points = (int) Math.min(80, 24 + r * 0.4);
		ParticleOptions dust = ArcanumParticles.of(ArcanumParticles.PUFF, 0x9A8A78, 4.2F);
		ParticleOptions high = ArcanumParticles.of(ArcanumParticles.PUFF, 0x7C6E62, 6.5F);
		double spin = random.nextDouble();
		for (int i = 0; i < points && budget > 0; i++) {
			double a = Math.PI * 2 * (i + spin) / points;
			double x = at.x + Math.cos(a) * r;
			double z = at.z + Math.sin(a) * r;
			double gy = groundY(x, z);
			if (Double.isNaN(gy)) {
				continue;
			}
			emit(dust, x, gy + 1.2, z, Math.cos(a) * 0.5, 0.06, Math.sin(a) * 0.5);
			if (i % 2 == t % 2) {
				emit(high, x, gy + 4.5, z, Math.cos(a) * 0.35, 0.12, Math.sin(a) * 0.35);
			}
			if (i % 7 == 0 && t % 3 == 0) {
				emit(SoftParticles.EXPLOSION, x, gy + 1.0, z, 0, 0, 0);
			}
		}
	}

	private double groundY(double x, double z) {
		int bx = (int) Math.floor(x);
		int bz = (int) Math.floor(z);
		LevelChunk chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
		if (chunk == null) {
			return Double.NaN;
		}
		return chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx & 15, bz & 15) + 1;
	}

	// ------------------------------------------------------------------ boule de feu et champignon

	/** Hauteur du centre du chapeau au-dessus de l'impact. */
	static double capHeight(int t) {
		return 10 + CAP_HEIGHT * (1 - Math.exp(-t / 170.0));
	}

	/** Grand rayon de l'anneau du chapeau. */
	static double capRadius(int t) {
		return 5 + 33 * (1 - Math.exp(-t / 140.0));
	}

	/** Rayon du « tube » de l'anneau (épaisseur du chapeau). */
	static double tubeRadius(int t) {
		return 4 + 14 * (1 - Math.exp(-t / 140.0));
	}

	private void cloud(int t) {
		double h = capHeight(t);
		double big = capRadius(t);
		double tube = tubeRadius(t);
		boolean fading = t >= HOLD_TICKS;
		float fade = fading ? 1F - (t - HOLD_TICKS) / (float) FADE_TICKS : 1F;

		for (int i = 0; i < PUFFS; i++) {
			FxModel m = puffs[i];
			if (m == null || m.isRemoved() || m.isClosing()) {
				continue;
			}
			if (fading && closedAt[i] < 0 && random.nextInt(Math.max(1, (HOLD_TICKS + FADE_TICKS - t) / 2)) == 0) {
				closedAt[i] = t;
				m.close(40); // le nuage se dissout morceau par morceau
				continue;
			}
			Vec3 pos;
			float scale;
			int lag;
			if (i < TORUS) {
				// Anneau qui s'enroule : le haut part vers l'extérieur, le bas revient vers l'axe (tourbillon en anneau).
				double theta = Math.PI * 2 * i / TORUS + t * 0.0025;
				double phi = (i % 4) * (Math.PI / 2) - t * 0.035;
				double radial = big + tube * Math.cos(phi);
				pos = at.add(Math.cos(theta) * radial, h + tube * Math.sin(phi), Math.sin(theta) * radial);
				scale = (float) (tube * 1.55);
				lag = Math.sin(phi) < -0.3 ? 50 : 0; // le dessous du chapeau garde sa lueur plus longtemps
			} else if (i < TORUS + DOME) {
				int k = i - TORUS;
				double a = Math.PI * 2 * k / DOME + t * 0.004;
				pos = at.add(Math.cos(a) * big * 0.35, h + tube * 0.7, Math.sin(a) * big * 0.35);
				scale = (float) (big * 0.95 + 2);
				lag = 10;
			} else {
				int k = i - TORUS - DOME;
				// La tige se forme après la boule de feu : elle monte du sol jusque sous le chapeau.
				double grow = Math.min(1.0, Math.max(0.0, (t - 25) / 160.0));
				double top = Math.max(4, (h - tube * 0.8) * grow);
				double y = top * (k + 0.5) / STEM;
				double wobble = Math.sin(t * 0.03 + k * 1.7) * 1.5;
				pos = at.add(wobble, y, Math.cos(t * 0.025 + k) * 1.5);
				double base = k == 0 ? 1.8 : 1.0; // jupe de poussière à la base
				scale = (float) ((5 + big * 0.22 + (k / (double) STEM) * big * 0.12) * base * Math.max(0.15, grow));
				lag = 60;
			}
			if (fading) {
				pos = pos.add(0, (t - HOLD_TICKS) * 0.05, 0);
				scale *= 1F + 0.25F * (1F - fade);
			}
			float spin = (float) (i * 0.9 + t * 0.004);
			m.moveTo(pos).pose(new Matrix4f().rotateY(spin).rotateX(i * 0.37F).scale(Math.max(0.3F, scale)));
			if ((t + i) % 6 == 0) {
				int heat = t - lag;
				m.color(i >= TORUS + DOME ? stemColor(heat) : temperature(heat));
				m.brightness(heat < 200 ? 15 : Math.max(8, 15 - (heat - 200) / 30));
			}
		}
		cloudParticles(t, h, big, tube, fade);
	}

	/** Couleur de la boule de feu qui refroidit. */
	static int temperature(int age) {
		int[] at = { 0, 15, 40, 90, 160, 260, 420 };
		int[] col = { 0xFFFFFF, 0xFFF2B0, 0xFFA030, 0xD8461A, 0x8A2A18, 0x5E4E48, 0x6E6A68 };
		return gradient(age, at, col);
	}

	/** La tige : poussière éclairée par le feu au début, puis grise. */
	static int stemColor(int age) {
		int[] at = { 0, 60, 200, 400 };
		int[] col = { 0xE89048, 0xB0623A, 0x7A6252, 0x6A625C };
		return gradient(age, at, col);
	}

	private static int gradient(int age, int[] at, int[] col) {
		if (age <= at[0]) {
			return col[0];
		}
		for (int i = 1; i < at.length; i++) {
			if (age < at[i]) {
				float f = (age - at[i - 1]) / (float) (at[i] - at[i - 1]);
				return lerpColor(col[i - 1], col[i], f);
			}
		}
		return col[col.length - 1];
	}

	private static int lerpColor(int a, int b, float f) {
		int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * f);
		int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * f);
		int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * f);
		return (r << 16) | (g << 8) | bl;
	}

	/** Détails en particules (vus jusqu'à 512 blocs, plus loin que les modèles) : feu, fumée du chapeau, poussière aspirée. */
	private void cloudParticles(int t, double h, double big, double tube, float fade) {
		Vec3 cap = at.add(0, h, 0);
		if (t < 14) {
			SpellStage.far(level, SoftParticles.END_ROD, cap, 60, 6.0, 1.0);
			budget -= 60;
		}
		if (t < 140) {
			int col = temperature(t);
			ParticleOptions glow = ArcanumParticles.of(ArcanumParticles.GLOW, col, 7F);
			int n = t < 60 ? 18 : 8;
			for (int i = 0; i < n && budget > 0; i++) {
				Vec3 p = torusPoint(cap, big, tube * 1.1);
				emit(glow, p.x, p.y, p.z, 0, 0.02, 0);
			}
			for (int i = 0; i < 10 && budget > 0; i++) {
				Vec3 p = torusPoint(cap, big, tube);
				emit(SoftParticles.FLAME, p.x, p.y, p.z, 0, 0.05, 0);
			}
		}
		int smoke = (int) ((t < 60 ? 2 : 7) * fade);
		ParticleOptions capSmoke = ArcanumParticles.of(ArcanumParticles.PUFF, temperature(t + 60), 26F);
		for (int i = 0; i < smoke && budget > 0; i++) {
			Vec3 p = torusPoint(cap, big, tube * 1.2);
			Vec3 out = new Vec3(p.x - at.x, 0, p.z - at.z);
			out = out.lengthSqr() < 1.0E-4 ? Vec3.ZERO : out.normalize().scale(0.04);
			emit(capSmoke, p.x, p.y, p.z, out.x, -0.12, out.z);
		}
		if (t > 25) {
			int stem = (int) (3 * fade);
			ParticleOptions dust = ArcanumParticles.of(ArcanumParticles.PUFF, stemColor(t - 60), 16F);
			for (int i = 0; i < stem && budget > 0; i++) {
				double y = random.nextDouble() * Math.max(4, h - tube);
				emit(dust, at.x + random.nextGaussian() * 3, at.y + y, at.z + random.nextGaussian() * 3, 0, 0.25, 0);
			}
		}
		if (t > 20 && t < 600) {
			ParticleOptions skirt = ArcanumParticles.of(ArcanumParticles.PUFF, 0x8C7C6C, 18F);
			for (int i = 0; i < 2 && budget > 0; i++) {
				double a = random.nextDouble() * Math.PI * 2;
				double r = 14 + random.nextDouble() * 26;
				double x = at.x + Math.cos(a) * r;
				double z = at.z + Math.sin(a) * r;
				double gy = groundY(x, z);
				if (!Double.isNaN(gy)) {
					emit(skirt, x, gy + 2, z, -Math.cos(a) * 0.15, 0.05, -Math.sin(a) * 0.15);
				}
			}
		}
	}

	private Vec3 torusPoint(Vec3 cap, double big, double tube) {
		double theta = random.nextDouble() * Math.PI * 2;
		double phi = random.nextDouble() * Math.PI * 2;
		double rr = tube * Math.sqrt(random.nextDouble());
		double radial = big + rr * Math.cos(phi);
		return cap.add(Math.cos(theta) * radial, rr * Math.sin(phi), Math.sin(theta) * radial);
	}

	private void ring(ParticleOptions p, Vec3 center, double radius, int points, double speed) {
		for (int i = 0; i < points && budget > 0; i++) {
			double a = Math.PI * 2 * i / points;
			emit(p, center.x + Math.cos(a) * radius, center.y, center.z + Math.sin(a) * radius, Math.cos(a) * speed, 0, Math.sin(a) * speed);
		}
	}

	/** Une particule visible de loin, vitesse exacte ; compte dans le budget du tick. */
	private void emit(ParticleOptions p, double x, double y, double z, double vx, double vy, double vz) {
		budget--;
		level.sendParticles(p, true, true, x, y, z, 0, vx, vy, vz, 1.0);
	}
}
