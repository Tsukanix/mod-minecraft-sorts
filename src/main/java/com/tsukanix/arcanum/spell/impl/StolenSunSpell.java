package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Soleil volé (docs/DESIGN-SORTS.md §7.4, n° 20) — CHARGE. Idée de Tommy-Jean.
 * Face au soleil pendant 1,5 s : on l'arrache du ciel. Au relâchement on le jette ; à l'impact, onde de choc en
 * sphère qui grandit, cratère de rayon 68 (≈ 5000 TNT) creusé d'un seul coup, et il fait nuit tout de suite.
 * Vague 5 (docs/PROMPT-SPECTACLE.md) : charge 1,5 s, vol 5 s max plus rapide, recharge 20 s.
 *
 * <p>Vague 7 (docs/PROMPT-VAGUE7.md) : à l'impact, un <b>voile de lumière</b> couvre l'écran des joueurs proches pendant
 * au moins {@link #VEIL_TICKS} ticks, et reste tant que leur jeu reconstruit l'affichage des blocs du cratère (voir
 * ScreenFxClient). Quand il se lève, il fait nuit, et l'onde de choc et le champignon (plus lents, plus longs) se jouent.
 *
 * <p>Vague 9 : <b>musique</b> (« Caelum Ruens », piste de Tsukanix, voir SpellMusic). La montée démarre quand on commence
 * à arracher le soleil ; à l'impact, elle laisse place à la chute, dont la reprise forte tombe avec l'explosion et le
 * silence avec la nuit ; sur son dernier coup (16,2 s après l'impact), une ultime onde de lumière part du cratère.
 */
public class StolenSunSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(100, 100, 30, 30, 400, 160);
	static final double FACING_DEG = 25.0;
	static final double SPEED = 3.0;
	static final double HOMING = 0.15;
	static final int MAX_FLIGHT_TICKS = 100;
	static final int CRATER_RADIUS = 68;
	static final double SHOCK_RADIUS = 136.0;
	static final float CORE_DAMAGE = 400.0F;
	static final long MIDNIGHT = 18000L;
	/** Onde de choc visible : vitesse d'ouverture (blocs par tick) jusqu'à {@link #SHOCK_RADIUS}. */
	static final double WAVE_SPEED = 2.4;
	/** Sphère de choc : vitesse d'ouverture (blocs par tick) et points au plus par tick. */
	static final double SPHERE_SPEED = 1.8;
	static final int SPHERE_POINTS = 140;
	/** Disque du soleil (vague 6) : distance au lanceur et rayon final (≈ 70° de demi-angle : tout l'écran). */
	static final double DISC_DISTANCE = 90.0;
	static final float DISC_MAX_RADIUS = 260F;
	static final int DISC_COLOR = 0xFFF0C8;
	/** Durée du champignon de fumée après l'impact (ticks). */
	static final int CLOUD_TICKS = 220;
	/** Voile de lumière à l'impact (vague 7) : durée minimale côté serveur, couleur, portée. */
	static final int VEIL_TICKS = 40;
	static final int VEIL_COLOR = 0xFFF4D6;
	static final double VEIL_RADIUS = SHOCK_RADIUS * 3;
	static final double CLOUD_HEIGHT = 70.0;
	/** Vague 9 : les joueurs à moins de cette distance du lanceur entendent la montée (la chute : 2 × SHOCK_RADIUS). */
	static final double MUSIC_RADIUS = 96.0;
	/** Dernier coup de la chute, en nanosecondes après l'impact (horloge réelle : le creusement peut faire ramer). */
	static final long FINAL_HIT_NANOS = SpellMusic.FALL_FINAL_HIT_TICKS * 50_000_000L;

	public StolenSunSpell() {
		super(Arcanum.id("stolen_sun"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private enum Phase { GRABBING, FLYING, CRATER }

	private static final class State {
		Phase phase = Phase.GRABBING;
		int grabbedTicks;
		Vec3 pos;
		Vec3 vel;
		LivingEntity target;
		int age;
		BlockPos center;
		/** Mise en scène (#37). */
		MagicCircle sky;
		/** Vague 6 : le disque du soleil, loin dans le ciel, qui grandit jusqu'à couvrir tout le ciel. */
		MagicCircle disc;
		MagicCircle sun;
		Vec3 impact;
		int afterTicks;
		/** Ticks de voile écoulés depuis l'impact (vague 7). */
		int veilTicks;
		/** Vague 9 : joueurs qui entendent la montée, puis la chute ; heure de l'impact ; ultime onde jouée. */
		Set<UUID> riseHeard;
		Set<UUID> fallHeard;
		long impactNanos;
		boolean finaleDone;
	}

	// ------------------------------------------------------------------ le soleil dans le ciel

	/** Direction du soleil, calculée comme le jeu (heure du jour → angle). */
	static Vec3 sunDirection(ServerLevel level) {
		double t = Math.floorMod(level.getOverworldClockTime(), 24000L) / 24000.0 - 0.25;
		t = t - Math.floor(t);
		double smooth = 0.5 - Math.cos(t * Math.PI) / 2.0;
		double timeOfDay = (t * 2.0 + smooth) / 3.0;
		double angle = timeOfDay * Math.PI * 2.0;
		return new Vec3(-Math.sin(angle), Math.cos(angle), 0.0).normalize();
	}

	static boolean facingSun(ServerLevel level, ServerPlayer caster) {
		if (level.dimension() != Level.OVERWORLD) {
			return false;
		}
		Vec3 sun = sunDirection(level);
		return sun.y > 0.05 && caster.getLookAngle().normalize().dot(sun) >= Math.cos(Math.toRadians(FACING_DEG));
	}

	// ------------------------------------------------------------------ cycle du sort

	@Override
	public void onPress(SpellContext ctx) {
		ctx.setState(new State());
	}

	@Override
	public void onTick(SpellContext ctx) {
		State st = ctx.state();
		if (st == null) {
			ctx.end();
			return;
		}
		switch (st.phase) {
			case GRABBING -> tickGrab(ctx, st);
			case FLYING -> tickFlight(ctx, st);
			case CRATER -> tickCrater(ctx, st);
		}
	}

	private void tickGrab(SpellContext ctx, State st) {
		if (!ctx.isHeld()) {
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (!facingSun(level, caster)) {
			if (ctx.heldTicks() % 20 == 1) {
				caster.sendSystemMessage(Component.translatable("message.arcanum.need_sun"), true);
			}
			return;
		}
		st.grabbedTicks++;
		if (st.grabbedTicks == 1 && st.riseHeard == null && ArcanumConfig.stolenSunMusic()) {
			st.riseHeard = SpellMusic.play(level, caster.position(), MUSIC_RADIUS, SpellMusic.STOLEN_SUN_RISE, caster);
		}
		float progress = Math.min(1F, st.grabbedTicks / (float) STATS.chargeTicks());
		Vec3 tip = SpellFx.staffTip(caster);
		Vec3 sky = tip.add(sunDirection(level).scale(40.0));

		// Rayon de lumière du soleil jusqu'au bâton (un tick sur 2 : effet d'ambiance).
		if (st.grabbedTicks % 2 == 0) {
			for (int i = 0; i < 8; i++) {
				Vec3 p = sky.lerp(tip, level.getRandom().nextDouble());
				level.sendParticles(SoftParticles.END_ROD, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
			}
		}
		double size = 0.08 + progress * 0.12; // vague 9 : petites flammes au bout du bâton, la vue reste libre
		level.sendParticles(SoftParticles.FLAME, tip.x, tip.y, tip.z, 4 + (int) (progress * 12), size, size, size, 0.0);

		// Cercle géant dans le ciel, autour du soleil, tourné vers le lanceur : il grandit et s'emballe pendant la saisie.
		Vec3 sunDir = sunDirection(level);
		Vec3 skyAt = caster.getEyePosition().add(sunDir.scale(36.0));
		if (st.sky == null || st.sky.isRemoved()) {
			st.sky = ctx.fx().circle("stolen_sun", skyAt, sunDir.scale(-1), 4F, ctx.color());
		} else if (st.grabbedTicks % 3 == 0) {
			st.sky.moveTo(skyAt).setCharge(progress).setRadius(4F + 10F * progress);
		}
		if (st.grabbedTicks % 2 == 0) {
			ParticleShapes.circle(level, SoftParticles.FLAME, skyAt, sunDir, 4.0 + 10.0 * progress, 24 + (int) (progress * 40),
				st.grabbedTicks * 0.1);
			SpellStage.far(level, SoftParticles.END_ROD, skyAt, 6 + (int) (progress * 14), 2.0 + 4.0 * progress, 0.02);
		}
		// Vague 6 : le disque du soleil grossit jusqu'à dévorer tout le ciel. Créé grand (distance d'affichage = rayon / 4),
		// puis ramené tout de suite à sa petite taille de départ.
		Vec3 discAt = caster.getEyePosition().add(sunDir.scale(DISC_DISTANCE));
		float discRadius = 6F + (DISC_MAX_RADIUS - 6F) * progress * progress;
		if (st.disc == null || st.disc.isRemoved()) {
			st.disc = ctx.fx().circle("sun_disc", discAt, sunDir.scale(-1), DISC_MAX_RADIUS, DISC_COLOR);
			if (st.disc != null) {
				st.disc.setSpin(0.4F).setRadius(discRadius);
			}
		} else {
			st.disc.moveTo(discAt).setRadius(discRadius);
		}
		if (st.grabbedTicks % 10 == 0) {
			ScreenFx.vignette(level, caster.position(), 24, 0.3F + 0.6F * progress, 0xFFB030, 14);
		}

		// Le sol tremble de lumière autour du lanceur.
		ParticleShapes.ring(level, SpellColors.dust(ctx.color(), 1.6F), caster.position().add(0, 0.1, 0), 2.0 + progress * 2.0,
			16 + (int) (progress * 24), st.grabbedTicks * 0.2);
		if (st.grabbedTicks == 1) {
			SpellFx.sound(level, tip, "block.beacon.activate", 1.0F, 0.6F);
		}
		if (st.grabbedTicks == STATS.chargeTicks()) {
			SpellFx.sound(level, tip, "block.beacon.power_select", 1.5F, 0.5F);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State st = ctx.state();
		ServerPlayer caster = ctx.caster();
		if (st == null || st.grabbedTicks < STATS.chargeTicks()) {
			// Pas tenu 1,5 s face au soleil : rien ne part, la mana est rendue et il n'y a pas de cooldown.
			Mana.refund(caster, STATS.chargeCost(ctx.charge()));
			caster.sendSystemMessage(Component.translatable("message.arcanum.need_sun"), true);
			ctx.cancel();
			return;
		}
		ServerLevel level = ctx.level();
		Vec3 eye = caster.getEyePosition();
		Vec3 far = eye.add(caster.getLookAngle().scale(STATS.range()));
		BlockHitResult wall = level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? far : wall.getLocation();

		st.phase = Phase.FLYING;
		st.pos = SpellFx.staffTip(caster);
		st.vel = caster.getLookAngle().normalize().scale(SPEED);
		st.target = SpellFx.firstEntityOnLine(ctx, eye, end, 1.0);
		ctx.keepAlive();
		SpellFx.sound(level, st.pos, "entity.blaze.shoot", 2.0F, 0.5F);
		SpellFx.sound(level, st.pos, "item.trident.thunder", 1.5F, 0.6F);
		if (st.sky != null && !st.sky.isRemoved()) {
			st.sky.flash().close(8);
		}
		if (st.disc != null && !st.disc.isRemoved()) {
			st.disc.close(6); // le soleil quitte le ciel : il est maintenant dans la main
		}
		ScreenFx.flash(level, caster.position(), 24, 1.0F, 0xFFFFFF);
		st.sun = ctx.fx().circle("stolen_sun", st.pos, st.vel, 2.6F, ctx.color());
		if (st.sun != null) {
			st.sun.flash().setSpin(16F);
		}
		SpellStage.far(level, SoftParticles.FLAME, st.pos, 80, 1.0, 0.4);
	}

	private void tickFlight(SpellContext ctx, State st) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (st.target != null && ctx.canAffect(st.target)) {
			Vec3 want = st.target.getBoundingBox().getCenter().subtract(st.pos).normalize().scale(SPEED);
			st.vel = st.vel.lerp(want, HOMING).normalize().scale(SPEED);
		}
		Vec3 next = st.pos.add(st.vel);
		if (!level.isLoaded(BlockPos.containing(next))) {
			// Ne jamais lire de blocs dans un chunk non chargé (sinon le serveur le charge et gèle) : impact ici.
			impact(ctx, st, st.pos);
			return;
		}
		BlockHitResult hit = level.clip(new ClipContext(st.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, caster));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? next : hit.getLocation();
		LivingEntity touched = SpellFx.firstEntityOnLine(ctx, st.pos, end, 1.5);

		level.sendParticles(SoftParticles.FLAME, end.x, end.y, end.z, 25, 1.2, 1.2, 1.2, 0.02);
		level.sendParticles(SoftParticles.END_ROD, end.x, end.y, end.z, 6, 1.0, 1.0, 1.0, 0.02);
		level.sendParticles(SoftParticles.LAVA, st.pos.x, st.pos.y, st.pos.z, 2, 0.5, 0.5, 0.5, 0.0);
		// Le soleil en vol : boule de feu visible de loin, traînée de flammes et de fumée.
		SpellStage.far(level, SoftParticles.FLAME, st.pos, 40, 1.4, 0.03);
		SpellStage.far(level, SoftParticles.END_ROD, st.pos, 8, 1.0, 0.05);
		SpellStage.far(level, SoftParticles.LARGE_SMOKE, st.pos, 6, 1.2, 0.02);
		ParticleShapes.line(level, SoftParticles.FLAME, st.pos, end, 0.3);
		if (st.sun != null && !st.sun.isRemoved()) {
			st.sun.moveTo(end);
		}

		if (touched != null || hit.getType() != HitResult.Type.MISS || ++st.age > MAX_FLIGHT_TICKS) {
			impact(ctx, st, touched != null ? touched.getBoundingBox().getCenter() : end);
			return;
		}
		st.pos = next;
	}

	private void impact(SpellContext ctx, State st, Vec3 at) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		st.phase = Phase.CRATER;
		st.center = BlockPos.containing(at);

		// Plus de soleil : il fait nuit.
		// Depuis la 26.1, l'heure est une « horloge du monde » (WorldClocks.OVERWORLD).
		Holder<WorldClock> clock = level.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
		long now = level.getOverworldClockTime();
		level.getServer().clockManager().setTotalTicks(clock, now - Math.floorMod(now, 24000L) + MIDNIGHT);

		level.sendParticles(SoftParticles.EXPLOSION_EMITTER, at.x, at.y, at.z, 6, 4.0, 4.0, 4.0, 0.0);
		st.impact = at;
		st.afterTicks = 0;
		if (st.sun != null && !st.sun.isRemoved()) {
			st.sun.flash().close(4);
		}
		// Éclair de lumière, boule de feu, cercles qui s'ouvrent sur toute la zone, blocs projetés.
		SpellStage.far(level, SoftParticles.EXPLOSION_EMITTER, at, 16, 10.0, 0.0);
		SpellStage.far(level, SoftParticles.END_ROD, at, 200, 6.0, 1.2);
		SpellStage.far(level, SoftParticles.FLAME, at, 200, 8.0, 0.6);
		SpellStage.far(level, SoftParticles.LAVA, at, 120, 12.0, 0.0);
		MagicCircle rim = ctx.fx().groundCircle(at.add(0, 0.2, 0), 6F, ctx.color());
		if (rim != null) {
			rim.flash().setRadius(CRATER_RADIUS).setSpin(6F).close(60);
		}
		MagicCircle blast = ctx.fx().circle("stolen_sun", at.add(0, 0.3, 0), new Vec3(0, 1, 0), 8F, ctx.color());
		if (blast != null) {
			blast.flash().setRadius((float) SHOCK_RADIUS).setSpin(12F).close(40);
		}
		SpellStage.debrisBurst(ctx, at, 14.0, 28, 3.0);
		ScreenFx.flash(level, at, SHOCK_RADIUS * 2, 0.9F, 0xFFF2C0);
		ScreenFx.shake(level, at, SHOCK_RADIUS * 2, 2.5F, 50);
		SpellFx.sound(level, at, "entity.generic.explode", 16.0F, 0.3F);
		SpellFx.sound(level, at, "entity.warden.sonic_boom", 16.0F, 0.5F);
		SpellFx.sound(level, at, "entity.generic.explode", 16.0F, 0.5F);
		SpellFx.sound(level, at, "entity.lightning_bolt.thunder", 16.0F, 0.6F);

		// Onde de choc.
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SHOCK_RADIUS),
				e -> ctx.canAffect(e) && e.distanceToSqr(at) <= SHOCK_RADIUS * SHOCK_RADIUS)) {
			double d = Math.sqrt(e.distanceToSqr(at));
			double falloff = d <= CRATER_RADIUS ? 1.0 : 1.0 - (d - CRATER_RADIUS) / (SHOCK_RADIUS - CRATER_RADIUS);
			ctx.damage(e, (float) (CORE_DAMAGE * Math.max(0.15, falloff)));
			e.igniteForSeconds(10.0F);
			Vec3 out = e.position().subtract(at);
			out = out.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : out.normalize();
			SpellFx.push(e, new Vec3(out.x * (0.5 + 3.0 * falloff), 0.6 + 1.5 * falloff, out.z * (0.5 + 3.0 * falloff)));
		}

		// Vague 7 : le voile part avant le creusement (le paquet est envoyé tout de suite, même si le serveur peine ensuite).
		ScreenFx.veil(level, at, VEIL_RADIUS, 1F, VEIL_COLOR, VEIL_TICKS);
		// Vague 9 : la montée s'arrête, la chute part avec l'explosion (avant le creusement, pour la même raison).
		SpellMusic.stop(level, SpellMusic.STOLEN_SUN_RISE, st.riseHeard);
		st.riseHeard = null;
		if (ArcanumConfig.stolenSunMusic()) {
			st.fallHeard = SpellMusic.play(level, at, SHOCK_RADIUS * 2, SpellMusic.STOLEN_SUN_FALL, caster);
			st.impactNanos = System.nanoTime();
		}
		carveAll(ctx, level, st.center);
	}

	/**
	 * Après l'impact : il ne reste que la mise en scène (le cratère est déjà creusé). D'abord le voile (vague 7), renvoyé
	 * tous les 5 ticks : ces envois partent après les blocs changés, donc le jeu de chaque joueur garde le voile jusqu'à
	 * avoir reçu et affiché tout le cratère. Puis l'onde de choc et le champignon.
	 */
	private void tickCrater(SpellContext ctx, State st) {
		if (st.fallHeard != null && !st.finaleDone && System.nanoTime() - st.impactNanos >= FINAL_HIT_NANOS) {
			st.finaleDone = true;
			finale(ctx, st);
		}
		if (st.veilTicks < VEIL_TICKS) {
			ServerLevel level = ctx.level();
			if (st.veilTicks % 5 == 0) {
				ScreenFx.veil(level, st.impact, VEIL_RADIUS, 1F, VEIL_COLOR, 8);
				ScreenFx.shake(level, st.impact, SHOCK_RADIUS * 2, 1.2F, 8);
			}
			if (st.veilTicks % 10 == 0) {
				SpellFx.sound(level, st.impact, "entity.warden.sonic_boom", 10.0F, 0.3F + st.veilTicks * 0.004F);
			}
			st.veilTicks++;
			return;
		}
		stageAftermath(ctx, st);
		// Avec la musique, le sort attend son dernier coup (l'ultime onde) avant de finir.
		if (st.afterTicks >= CLOUD_TICKS && (st.fallHeard == null || st.finaleDone)) {
			ctx.end();
		}
	}

	/**
	 * Vague 9 : sur le dernier coup de la musique, une ultime onde de lumière part du cratère (anneau qui s'ouvre,
	 * éclair doux, gerbe d'étincelles) : le sort se referme avec elle.
	 */
	private static void finale(SpellContext ctx, State st) {
		if (st.impact == null) {
			return;
		}
		ServerLevel level = ctx.level();
		Vec3 at = st.impact;
		MagicCircle ring = ctx.fx().circle("stolen_sun", at.add(0, 0.5, 0), new Vec3(0, 1, 0), 10F, ctx.color());
		if (ring != null) {
			ring.flash().setRadius((float) SHOCK_RADIUS).setSpin(10F).close(30);
		}
		ScreenFx.flash(level, at, SHOCK_RADIUS * 2, 0.45F, 0xFFE2A0);
		ScreenFx.shake(level, at, SHOCK_RADIUS * 2, 0.8F, 12);
		SpellStage.far(level, SoftParticles.END_ROD, at.add(0, 4, 0), 160, 10.0, 0.8);
		SpellStage.far(level, SoftParticles.FLAME, at.add(0, 2, 0), 120, 14.0, 0.3);
		farRing(level, SoftParticles.END_ROD, at.add(0, 1, 0), CRATER_RADIUS, 96, 0.4);
	}

	/**
	 * Creuse toute la sphère d'un seul coup (demande de Tommy-Jean : « instantané, on verra si ça plante »).
	 * Hors budget ({@code destroyNow}), sans mise à jour des voisins. Les chunks non chargés sont sautés
	 * (une colonne entière par test : un chunk couvre toute la hauteur). Durée notée dans le journal du serveur.
	 */
	private static void carveAll(SpellContext ctx, ServerLevel level, BlockPos c) {
		long t0 = System.nanoTime();
		int r = CRATER_RADIUS;
		int r2 = r * r;
		int broken = 0;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				int h = dx * dx + dz * dz;
				if (h > r2) {
					continue;
				}
				m.set(c.getX() + dx, c.getY(), c.getZ() + dz);
				if (!level.isLoaded(m)) {
					continue;
				}
				int yMax = (int) Math.floor(Math.sqrt(r2 - h));
				for (int dy = -yMax; dy <= yMax; dy++) {
					m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
					if (!level.isInWorldBounds(m) || level.getBlockState(m).isAir()) {
						continue;
					}
					if (ctx.edits().destroyNow(m.immutable())) {
						broken++;
					}
				}
			}
		}
		Arcanum.LOGGER.info("Soleil volé : {} blocs effacés d'un coup en {} ms", broken, (System.nanoTime() - t0) / 1_000_000L);
	}

	/**
	 * Après l'impact (#37) : l'onde de choc s'ouvre jusqu'à {@link #SHOCK_RADIUS} en ~40 ticks (anneaux de poussière,
	 * de feu et d'explosions), puis un champignon de fumée et de feu monte au-dessus du cratère.
	 * Particules visibles de loin, au plus ~200 par appel.
	 */
	private static void stageAftermath(SpellContext ctx, State st) {
		if (st.impact == null || st.afterTicks >= CLOUD_TICKS) {
			return;
		}
		ServerLevel level = ctx.level();
		Vec3 at = st.impact;
		int t = st.afterTicks++;

		// Sphère de choc : une bulle de lumière et de feu qui grandit depuis l'impact jusqu'à SHOCK_RADIUS.
		double bubble = 4.0 + t * SPHERE_SPEED;
		if (bubble <= SHOCK_RADIUS) {
			shockSphere(level, at, bubble, t, ctx.color());
			if (t % 8 == 0) {
				ScreenFx.shake(level, at, SHOCK_RADIUS * 1.5, (float) Math.max(0.4, 2.0 - bubble / SHOCK_RADIUS * 1.6), 10);
				SpellFx.sound(level, at, "entity.warden.sonic_boom", 8.0F, 0.4F + t * 0.005F);
			}
		}

		double wave = t * WAVE_SPEED;
		if (wave <= SHOCK_RADIUS) {
			Vec3 ground = at.add(0, 0.5, 0);
			// Budget #29 (~200 particules par tick) : nuage à chaque tick, feu et couleur un tick sur deux.
			farRing(level, SoftParticles.CLOUD, ground, wave, (int) Math.min(110, 24 + wave), 0.15);
			if (t % 2 == 1) {
				farRing(level, SoftParticles.FLAME, ground.add(0, 1.0, 0), wave * 0.96, (int) Math.min(60, 12 + wave * 0.5), 0.05);
				farRing(level, SpellColors.dust(ctx.color(), 3.0F), ground.add(0, 2.0, 0), wave * 0.98, (int) Math.min(40, 8 + wave * 0.3), 0.0);
			}
			if (t % 3 == 0) {
				farRing(level, SoftParticles.EXPLOSION, ground, wave, (int) Math.min(24, 8 + wave * 0.15), 0.0);
			}
			if (t % 6 == 0) {
				SpellFx.sound(level, at, "entity.generic.explode", 6.0F, 0.4F + t * 0.01F);
			}
		}

		// Champignon : colonne qui monte, chapeau qui s'élargit.
		double rise = Math.min(CLOUD_HEIGHT, t * 0.9);
		double cap = 6.0 + Math.min(26.0, t * 0.22);
		SpellStage.far(level, SoftParticles.CAMPFIRE_SIGNAL_SMOKE, at.add(0, rise * 0.5, 0), 10, 3.0, rise * 0.25, 3.0, 0.02);
		SpellStage.far(level, SoftParticles.FLAME, at.add(0, rise * 0.4, 0), 12, 2.5, rise * 0.2, 2.5, 0.02);
		SpellStage.far(level, SoftParticles.LARGE_SMOKE, at.add(0, rise, 0), 30, cap * 0.5, cap * 0.18, cap * 0.5, 0.03);
		if (t < CLOUD_TICKS / 2 && t % 2 == 0) {
			SpellStage.far(level, SoftParticles.FLAME, at.add(0, rise, 0), 30, cap * 0.4, cap * 0.15, cap * 0.4, 0.04);
			SpellStage.far(level, SoftParticles.LAVA, at.add(0, rise * 0.8, 0), 6, cap * 0.3, cap * 0.1, cap * 0.3, 0.0);
		}
		if (t % 10 == 0) {
			ParticleShapes.ring(level, SoftParticles.CAMPFIRE_COSY_SMOKE, at.add(0, rise, 0), cap, (int) Math.min(80, cap * 3), t * 0.05);
		}
	}

	/**
	 * Coquille sphérique (spirale de Fibonacci qui tourne) : poussière couleur du sort, flammes et lumière.
	 * Seule la moitié au-dessus du sol (y &gt; -0,3 r) est dessinée : on ne voit pas l'autre. Au plus {@link #SPHERE_POINTS}.
	 */
	private static void shockSphere(ServerLevel level, Vec3 at, double radius, int t, int color) {
		int n = SPHERE_POINTS;
		double spin = t * 0.13;
		var dust = SpellColors.dust(color, 4.0F);
		var white = SpellColors.dust(0xFFF6D8, 4.0F);
		for (int i = 0; i < n; i++) {
			double y = 1 - 1.3 * (i + 0.5) / n; // de +1 à -0,3
			double ring = Math.sqrt(Math.max(0, 1 - y * y));
			double a = i * Math.PI * (3 - Math.sqrt(5)) + spin;
			double x = at.x + Math.cos(a) * ring * radius;
			double z = at.z + Math.sin(a) * ring * radius;
			double py = at.y + y * radius;
			net.minecraft.core.particles.ParticleOptions p = switch (i % 4) {
				case 0 -> SoftParticles.FLAME;
				case 1 -> white;
				case 2 -> SoftParticles.END_ROD;
				default -> dust;
			};
			level.sendParticles(p, true, true, x, py, z, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	/** Anneau horizontal de particules qui filent vers l'extérieur, visible de loin. */
	private static void farRing(ServerLevel level, net.minecraft.core.particles.ParticleOptions particle, Vec3 center, double radius,
			int points, double speed) {
		for (int i = 0; i < points; i++) {
			double a = Math.PI * 2 * i / points;
			double x = center.x + Math.cos(a) * radius;
			double z = center.z + Math.sin(a) * radius;
			if (speed > 0) {
				level.sendParticles(particle, true, true, x, center.y, z, 0, Math.cos(a), 0.05, Math.sin(a), speed);
			} else {
				level.sendParticles(particle, true, true, x, center.y, z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State st = ctx.state();
		if (st != null && st.phase != Phase.CRATER) {
			// Annulé avant l'impact (soleil non tenu, mort, déconnexion) : la montée se tait.
			SpellMusic.stop(ctx.level(), SpellMusic.STOLEN_SUN_RISE, st.riseHeard);
		}
		ctx.setState(null);
	}
}
