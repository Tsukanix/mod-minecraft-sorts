package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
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
	static final int BLOCKS_PER_TICK = 6000;
	static final long MIDNIGHT = 18000L;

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

		// Rayon de lumière du soleil jusqu'au bâton.
		for (int i = 0; i < 12; i++) {
			Vec3 p = sky.lerp(tip, level.getRandom().nextDouble());
			level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
		}
		double size = 0.2 + progress * 0.9;
		level.sendParticles(ParticleTypes.FLAME, tip.x, tip.y, tip.z, 4 + (int) (progress * 12), size, size, size, 0.0);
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
			// Pas tenu 3 s face au soleil : rien ne part, la mana est rendue.
			Mana.refund(caster, STATS.chargeCost(ctx.charge()));
			caster.sendSystemMessage(Component.translatable("message.arcanum.need_sun"), true);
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
		st.target = SpellFx.firstEntityOnLine(level, caster, eye, end, 1.0);
		ctx.keepAlive();
		SpellFx.sound(level, st.pos, "entity.blaze.shoot", 2.0F, 0.5F);
	}

	private void tickFlight(SpellContext ctx, State st) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (st.target != null && st.target.isAlive()) {
			Vec3 want = st.target.getBoundingBox().getCenter().subtract(st.pos).normalize().scale(SPEED);
			st.vel = st.vel.lerp(want, HOMING).normalize().scale(SPEED);
		}
		Vec3 next = st.pos.add(st.vel);
		BlockHitResult hit = level.clip(new ClipContext(st.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, caster));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? next : hit.getLocation();
		LivingEntity touched = SpellFx.firstEntityOnLine(level, caster, st.pos, end, 1.5);

		level.sendParticles(ParticleTypes.FLAME, end.x, end.y, end.z, 25, 1.2, 1.2, 1.2, 0.02);
		level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 6, 1.0, 1.0, 1.0, 0.02);
		level.sendParticles(ParticleTypes.LAVA, st.pos.x, st.pos.y, st.pos.z, 2, 0.5, 0.5, 0.5, 0.0);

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

		// Plus de soleil : il fait nuit.
		// Depuis la 26.1, l'heure est une « horloge du monde » (WorldClocks.OVERWORLD).
		Holder<WorldClock> clock = level.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
		long now = level.getServer().clockManager().getTotalTicks(clock);
		level.getServer().clockManager().setTotalTicks(clock, now - Math.floorMod(now, 24000L) + MIDNIGHT);

		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 6, 4.0, 4.0, 4.0, 0.0);
		SpellFx.sound(level, at, "entity.generic.explode", 16.0F, 0.5F);
		SpellFx.sound(level, at, "entity.lightning_bolt.thunder", 16.0F, 0.6F);

		// Onde de choc.
		var source = level.damageSources().indirectMagic(caster, caster);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SHOCK_RADIUS),
				e -> e != caster && e.isAlive() && e.distanceToSqr(at) <= SHOCK_RADIUS * SHOCK_RADIUS)) {
			double d = Math.sqrt(e.distanceToSqr(at));
			double falloff = d <= CRATER_RADIUS ? 1.0 : 1.0 - (d - CRATER_RADIUS) / (SHOCK_RADIUS - CRATER_RADIUS);
			e.hurtServer(level, source, (float) (CORE_DAMAGE * falloff));
			e.igniteForSeconds(10.0F);
			Vec3 out = e.position().subtract(at);
			out = out.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : out.normalize();
			SpellFx.push(e, new Vec3(out.x * (0.5 + 3.0 * falloff), 0.6 + 1.5 * falloff, out.z * (0.5 + 3.0 * falloff)));
		}
	}

	/** Creuse la sphère coquille par coquille, du centre vers l'extérieur, avec un budget de blocs par tick. */
	private void tickCrater(SpellContext ctx, State st) {
		ServerLevel level = ctx.level();
		int budget = BLOCKS_PER_TICK;
		BlockPos c = st.center;
		while (budget > 0 && st.shell <= CRATER_RADIUS) {
			int r = st.shell;
			int rIn = r * r;
			int rOut = (r + 1) * (r + 1);
			for (int dx = -r - 1; dx <= r + 1; dx++) {
				for (int dz = -r - 1; dz <= r + 1; dz++) {
					int h = dx * dx + dz * dz;
					if (h >= rOut) {
						continue;
					}
					// y tel que rIn <= h + y² < rOut : deux petites bandes (en haut et en bas).
					int yMax = (int) Math.floor(Math.sqrt(rOut - 1 - h));
					int yMin = h >= rIn ? 0 : (int) Math.ceil(Math.sqrt(rIn - h));
					for (int dy = yMin; dy <= yMax; dy++) {
						budget -= carve(ctx, level, c.offset(dx, dy, dz));
						if (dy != 0) {
							budget -= carve(ctx, level, c.offset(dx, -dy, dz));
						}
					}
				}
			}
			ringParticles(level, c, r);
			st.shell++;
		}
		if (st.shell > CRATER_RADIUS) {
			ctx.end();
		}
	}

	private static int carve(SpellContext ctx, ServerLevel level, BlockPos pos) {
		if (level.getBlockState(pos).isAir()) {
			return 0;
		}
		ctx.edits().destroy(pos);
		return 1;
	}

	private static void ringParticles(ServerLevel level, BlockPos c, int r) {
		if (r % 4 != 0) {
			return;
		}
		int points = Math.max(16, r * 2);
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
