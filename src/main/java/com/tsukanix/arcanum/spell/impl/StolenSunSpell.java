package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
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
import net.minecraft.core.particles.ParticleTypes;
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
 * Face au soleil pendant 3 s : on l'arrache du ciel. Au relâchement on le jette ; à l'impact, onde de choc,
 * cratère de rayon 68 (≈ 5000 TNT) creusé progressivement, et il fait nuit tout de suite.
 */
public class StolenSunSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(100, 100, 60, 60, 1200, 160);
	static final double FACING_DEG = 25.0;
	static final double SPEED = 1.5;
	static final double HOMING = 0.15;
	static final int MAX_FLIGHT_TICKS = 200;
	static final int CRATER_RADIUS = 68;
	static final double SHOCK_RADIUS = 136.0;
	static final float CORE_DAMAGE = 100.0F;
	/** Blocs cassés au plus par tick (docs/PROMPT-OPTIMISATION.md : ~2 000 pour les ultimes). */
	static final int BLOCKS_PER_TICK = 2000;
	/** Positions lues au plus par tick (l'air ne coûte pas de casse, mais sa lecture coûte quand même). */
	static final int SCAN_PER_TICK = 16000;
	/** Points au plus dans un anneau de particules du cratère. */
	static final int RING_MAX_POINTS = 48;
	static final long MIDNIGHT = 18000L;
	/** Onde de choc visible : vitesse d'ouverture (blocs par tick) jusqu'à {@link #SHOCK_RADIUS}. */
	static final double WAVE_SPEED = 3.4;
	/** Durée du champignon de fumée après l'impact (ticks). */
	static final int CLOUD_TICKS = 160;
	static final double CLOUD_HEIGHT = 70.0;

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
		int shell;
		/** Colonne (dx, dz) en cours dans la coquille : on reprend ici au tick suivant. */
		int column;
		/** Mise en scène (#37). */
		MagicCircle sky;
		MagicCircle sun;
		Vec3 impact;
		int afterTicks;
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
		float progress = Math.min(1F, st.grabbedTicks / (float) STATS.chargeTicks());
		Vec3 tip = SpellFx.staffTip(caster);
		Vec3 sky = tip.add(sunDirection(level).scale(40.0));

		// Rayon de lumière du soleil jusqu'au bâton (un tick sur 2 : effet d'ambiance).
		if (st.grabbedTicks % 2 == 0) {
			for (int i = 0; i < 8; i++) {
				Vec3 p = sky.lerp(tip, level.getRandom().nextDouble());
				level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
			}
		}
		double size = 0.2 + progress * 0.9;
		level.sendParticles(ParticleTypes.FLAME, tip.x, tip.y, tip.z, 4 + (int) (progress * 12), size, size, size, 0.0);

		// Cercle géant dans le ciel, autour du soleil, tourné vers le lanceur : il grandit et s'emballe pendant la saisie.
		Vec3 sunDir = sunDirection(level);
		Vec3 skyAt = caster.getEyePosition().add(sunDir.scale(36.0));
		if (st.sky == null || st.sky.isRemoved()) {
			st.sky = ctx.fx().circle("stolen_sun", skyAt, sunDir.scale(-1), 4F, ctx.color());
		} else if (st.grabbedTicks % 3 == 0) {
			st.sky.moveTo(skyAt).setCharge(progress).setRadius(4F + 10F * progress);
		}
		if (st.grabbedTicks % 2 == 0) {
			ParticleShapes.circle(level, ParticleTypes.FLAME, skyAt, sunDir, 4.0 + 10.0 * progress, 24 + (int) (progress * 40),
				st.grabbedTicks * 0.1);
			SpellStage.far(level, ParticleTypes.END_ROD, skyAt, 6 + (int) (progress * 14), 2.0 + 4.0 * progress, 0.02);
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
			// Pas tenu 3 s face au soleil : rien ne part, la mana est rendue et il n'y a pas de cooldown.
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
		st.sun = ctx.fx().circle("stolen_sun", st.pos, st.vel, 2.6F, ctx.color());
		if (st.sun != null) {
			st.sun.flash().setSpin(16F);
		}
		SpellStage.far(level, ParticleTypes.FLAME, st.pos, 80, 1.0, 0.4);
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

		level.sendParticles(ParticleTypes.FLAME, end.x, end.y, end.z, 25, 1.2, 1.2, 1.2, 0.02);
		level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 6, 1.0, 1.0, 1.0, 0.02);
		level.sendParticles(ParticleTypes.LAVA, st.pos.x, st.pos.y, st.pos.z, 2, 0.5, 0.5, 0.5, 0.0);
		// Le soleil en vol : boule de feu visible de loin, traînée de flammes et de fumée.
		SpellStage.far(level, ParticleTypes.FLAME, st.pos, 40, 1.4, 0.03);
		SpellStage.far(level, ParticleTypes.END_ROD, st.pos, 8, 1.0, 0.05);
		SpellStage.far(level, ParticleTypes.LARGE_SMOKE, st.pos, 6, 1.2, 0.02);
		ParticleShapes.line(level, ParticleTypes.FLAME, st.pos, end, 0.3);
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
		st.shell = 0;
		st.column = 0;

		// Plus de soleil : il fait nuit.
		// Depuis la 26.1, l'heure est une « horloge du monde » (WorldClocks.OVERWORLD).
		Holder<WorldClock> clock = level.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
		long now = level.getOverworldClockTime();
		level.getServer().clockManager().setTotalTicks(clock, now - Math.floorMod(now, 24000L) + MIDNIGHT);

		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 6, 4.0, 4.0, 4.0, 0.0);
		st.impact = at;
		st.afterTicks = 0;
		if (st.sun != null && !st.sun.isRemoved()) {
			st.sun.flash().close(4);
		}
		// Éclair de lumière, boule de feu, cercles qui s'ouvrent sur toute la zone, blocs projetés.
		SpellStage.far(level, ParticleTypes.EXPLOSION_EMITTER, at, 16, 10.0, 0.0);
		SpellStage.far(level, ParticleTypes.END_ROD, at, 200, 6.0, 1.2);
		SpellStage.far(level, ParticleTypes.FLAME, at, 200, 8.0, 0.6);
		SpellStage.far(level, ParticleTypes.LAVA, at, 120, 12.0, 0.0);
		MagicCircle rim = ctx.fx().groundCircle(at.add(0, 0.2, 0), 6F, ctx.color());
		if (rim != null) {
			rim.flash().setRadius(CRATER_RADIUS).setSpin(6F).close(60);
		}
		MagicCircle blast = ctx.fx().circle("stolen_sun", at.add(0, 0.3, 0), new Vec3(0, 1, 0), 8F, ctx.color());
		if (blast != null) {
			blast.flash().setRadius((float) SHOCK_RADIUS).setSpin(12F).close(40);
		}
		SpellStage.debrisBurst(ctx, at, 14.0, 28, 3.0);
		SpellFx.sound(level, at, "entity.generic.explode", 16.0F, 0.3F);
		SpellFx.sound(level, at, "entity.warden.sonic_boom", 16.0F, 0.5F);
		SpellFx.sound(level, at, "entity.generic.explode", 16.0F, 0.5F);
		SpellFx.sound(level, at, "entity.lightning_bolt.thunder", 16.0F, 0.6F);

		// Onde de choc.
		var source = level.damageSources().indirectMagic(caster, caster);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SHOCK_RADIUS),
				e -> ctx.canAffect(e) && e.distanceToSqr(at) <= SHOCK_RADIUS * SHOCK_RADIUS)) {
			double d = Math.sqrt(e.distanceToSqr(at));
			double falloff = d <= CRATER_RADIUS ? 1.0 : 1.0 - (d - CRATER_RADIUS) / (SHOCK_RADIUS - CRATER_RADIUS);
			e.hurtServer(level, source, (float) (CORE_DAMAGE * falloff));
			e.igniteForSeconds(10.0F);
			Vec3 out = e.position().subtract(at);
			out = out.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : out.normalize();
			SpellFx.push(e, new Vec3(out.x * (0.5 + 3.0 * falloff), 0.6 + 1.5 * falloff, out.z * (0.5 + 3.0 * falloff)));
		}
	}

	/**
	 * Creuse la sphère coquille par coquille, du centre vers l'extérieur. Deux budgets par tick : blocs cassés
	 * ({@link #BLOCKS_PER_TICK}) et positions lues ({@link #SCAN_PER_TICK}). Le parcours s'arrête au milieu d'une
	 * coquille si besoin et reprend à la même colonne au tick suivant.
	 */
	private void tickCrater(SpellContext ctx, State st) {
		ServerLevel level = ctx.level();
		BlockPos c = st.center;
		stageAftermath(ctx, st);
		int broken = 0;
		int scanned = 0;
		while (broken < BLOCKS_PER_TICK && scanned < SCAN_PER_TICK && st.shell <= CRATER_RADIUS) {
			int r = st.shell;
			int side = 2 * r + 3;
			if (st.column >= side * side) {
				ringParticles(level, c, r);
				st.shell++;
				st.column = 0;
				continue;
			}
			int dx = st.column / side - (r + 1);
			int dz = st.column % side - (r + 1);
			st.column++;
			int rIn = r * r;
			int rOut = (r + 1) * (r + 1);
			int h = dx * dx + dz * dz;
			if (h >= rOut) {
				continue;
			}
			// y tel que rIn <= h + y² < rOut : deux petites bandes (en haut et en bas), au plus ~12 blocs chacune.
			int yMax = (int) Math.floor(Math.sqrt(rOut - 1 - h));
			int yMin = h >= rIn ? 0 : (int) Math.ceil(Math.sqrt(rIn - h));
			for (int dy = yMin; dy <= yMax; dy++) {
				scanned++;
				broken += carve(ctx, level, c.offset(dx, dy, dz));
				if (dy != 0) {
					scanned++;
					broken += carve(ctx, level, c.offset(dx, -dy, dz));
				}
			}
		}
		if (st.shell > CRATER_RADIUS && st.afterTicks >= CLOUD_TICKS) {
			ctx.end();
		}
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

		double wave = t * WAVE_SPEED;
		if (wave <= SHOCK_RADIUS) {
			Vec3 ground = at.add(0, 0.5, 0);
			// Budget #29 (~200 particules par tick) : nuage à chaque tick, feu et couleur un tick sur deux.
			farRing(level, ParticleTypes.CLOUD, ground, wave, (int) Math.min(110, 24 + wave), 0.15);
			if (t % 2 == 1) {
				farRing(level, ParticleTypes.FLAME, ground.add(0, 1.0, 0), wave * 0.96, (int) Math.min(60, 12 + wave * 0.5), 0.05);
				farRing(level, SpellColors.dust(ctx.color(), 3.0F), ground.add(0, 2.0, 0), wave * 0.98, (int) Math.min(40, 8 + wave * 0.3), 0.0);
			}
			if (t % 3 == 0) {
				farRing(level, ParticleTypes.EXPLOSION, ground, wave, (int) Math.min(24, 8 + wave * 0.15), 0.0);
			}
			if (t % 6 == 0) {
				SpellFx.sound(level, at, "entity.generic.explode", 6.0F, 0.4F + t * 0.01F);
			}
		}

		// Champignon : colonne qui monte, chapeau qui s'élargit.
		double rise = Math.min(CLOUD_HEIGHT, t * 0.9);
		double cap = 6.0 + Math.min(26.0, t * 0.22);
		SpellStage.far(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, at.add(0, rise * 0.5, 0), 10, 3.0, rise * 0.25, 3.0, 0.02);
		SpellStage.far(level, ParticleTypes.FLAME, at.add(0, rise * 0.4, 0), 12, 2.5, rise * 0.2, 2.5, 0.02);
		SpellStage.far(level, ParticleTypes.LARGE_SMOKE, at.add(0, rise, 0), 30, cap * 0.5, cap * 0.18, cap * 0.5, 0.03);
		if (t < CLOUD_TICKS / 2 && t % 2 == 0) {
			SpellStage.far(level, ParticleTypes.FLAME, at.add(0, rise, 0), 30, cap * 0.4, cap * 0.15, cap * 0.4, 0.04);
			SpellStage.far(level, ParticleTypes.LAVA, at.add(0, rise * 0.8, 0), 6, cap * 0.3, cap * 0.1, cap * 0.3, 0.0);
		}
		if (t % 10 == 0) {
			ParticleShapes.ring(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, at.add(0, rise, 0), cap, (int) Math.min(80, cap * 3), t * 0.05);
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

	/**
	 * Casse un bloc sans mettre à jour ses voisins ({@code destroyQuiet}) : indispensable pour ~1 M de blocs.
	 * Ne lit jamais un chunk non chargé. Retourne 1 si un bloc a été cassé.
	 */
	private static int carve(SpellContext ctx, ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos) || level.getBlockState(pos).isAir()) {
			return 0;
		}
		return ctx.edits().destroyQuiet(pos) ? 1 : 0;
	}

	private static void ringParticles(ServerLevel level, BlockPos c, int r) {
		if (r % 4 != 0) {
			return;
		}
		int points = Math.min(RING_MAX_POINTS, Math.max(16, r));
		for (int i = 0; i < points; i++) {
			double a = Math.PI * 2 * i / points;
			level.sendParticles(ParticleTypes.EXPLOSION, c.getX() + 0.5 + Math.cos(a) * r, c.getY() + 0.5,
				c.getZ() + 0.5 + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		ctx.setState(null);
	}
}
