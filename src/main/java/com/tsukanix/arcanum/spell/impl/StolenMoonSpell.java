package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaLevel;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.effect.ArcanumEffects;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.BulkEdits;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellControls;
import com.tsukanix.arcanum.spell.SpellDamage;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.SpellWorldEdits;
import com.tsukanix.arcanum.spell.Spells;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lune volée (vague 8b, demande de Tsukanix) — CHARGE. Le pendant du Soleil volé, de nuit.
 *
 * <p>Même mise en scène que le Soleil volé, en version lune : s'il fait jour, la nuit tombe d'un coup (la lune passe au
 * zénith) ; face à la lune pendant 1,5 s, on l'arrache du ciel pendant que son disque grandit jusqu'à couvrir tout le
 * ciel. Relâcher la jette ; à l'impact, pas de cratère : un <b>voile de givre</b>, une onde de froid, et les <b>3 couches
 * de surface</b> dans un rayon de {@link #RADIUS} (celui du cratère du Soleil volé) deviennent de la glace, de l'impact
 * vers l'extérieur (via {@link BulkEdits} : rapide et sans geler le serveur). Les mobs touchés gèlent.
 *
 * <p>Le lanceur reçoit <b>Pas lunaire</b> pour 3 minutes : il marche sur la glace sans glisser, et la touche <b>Q</b>
 * (bâton en main) fait tomber du ciel un grand pilier de glace là où il vise, presque sans attente.
 *
 * <p>Vague 10 (demande de Tsukanix) : <b>le jour revient</b> à la fin. Le soleil remonte en {@link #DAWN_TICKS} ticks
 * jusqu'à l'heure d'avant la nuit forcée (ou jusqu'au matin si la lune était déjà levée). Si le sort s'arrête avant, le
 * jour revient d'un coup.
 */
public class StolenMoonSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(100, 100, 30, 30, 400, 160);
	static final double FACING_DEG = 25.0;
	static final double SPEED = 3.0;
	static final double HOMING = 0.15;
	static final int MAX_FLIGHT_TICKS = 100;
	static final int RADIUS = StolenSunSpell.CRATER_RADIUS;
	/** La glace ne se pose que sur les colonnes dont la surface est à moins de ce nombre de blocs de l'impact (en hauteur). */
	static final int REACH_Y = 40;
	static final double SHOCK_RADIUS = RADIUS * 1.5;
	static final long MIDNIGHT = 18000L;
	/** Vague 10 : heure du matin (7 h) quand le sort a été lancé de nuit, et durée du lever du jour à la fin du sort. */
	static final long MORNING = 1000L;
	static final int DAWN_TICKS = 60;
	static final double DISC_DISTANCE = StolenSunSpell.DISC_DISTANCE;
	static final float DISC_MAX_RADIUS = StolenSunSpell.DISC_MAX_RADIUS;
	static final int VEIL_TICKS = 30;
	static final int VEIL_COLOR = 0xDCEEFF;
	static final int AFTER_TICKS = 160;
	static final int STRIDE_TICKS = 20 * 60 * 3;
	static final int ICE = 0x9CC8FF;
	static final int FROST = 0xE8F4FF;
	/** Pilier de glace (touche Q) : hauteur de chute, durée de chute, attente entre deux piliers, rayon de l'impact. */
	static final double PILLAR_DROP = 40;
	static final int PILLAR_FALL_TICKS = 8;
	static final int PILLAR_COOLDOWN = 16;
	static final double PILLAR_RADIUS = 6.5;
	/** Le pilier fond 7 s après son impact et rend le terrain tel qu'il était (demande de Tsukanix). */
	static final int PILLAR_LIFE_TICKS = 20 * 7;
	static final int PILLAR_HEIGHT = 17;
	/** Au Colisée : part de la Lune volée qu'enlève un pilier. */
	static final float PILLAR_PART = 0.2F;
	static final float PILLAR_SCALE = 7.5F;

	public StolenMoonSpell() {
		super(Arcanum.id("stolen_moon"));
	}

	/** Pouvoir de la touche Q (Pas lunaire) et chute des piliers. */
	public static void init() {
		SpellControls.register(p -> p.hasEffect(ArcanumEffects.MOON_STRIDE), StolenMoonSpell::dropPillar);
		ServerTickEvents.END_SERVER_TICK.register(StolenMoonSpell::tickPillars);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			PILLARS.forEach(p -> melt(p, true));
			PILLARS.clear();
			LAST_PILLAR.clear();
		});
	}

	/** Une fois l'astre jeté, la suite se joue seule : on peut enchaîner (demande de Tsukanix). */
	@Override
	public boolean combo() {
		return true;
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private enum Phase { GRABBING, FLYING, FROST }

	private static final class State {
		Phase phase = Phase.GRABBING;
		int grabbedTicks;
		/** Vague 13 : joueurs qui entendent la musique (montée, puis chute). */
		Set<UUID> riseHeard;
		Vec3 pos;
		Vec3 vel;
		LivingEntity target;
		int age;
		MagicCircle sky;
		MagicCircle disc;
		MagicCircle moon;
		Vec3 impact;
		int veilTicks;
		int afterTicks;
		boolean nightChecked;
		IceSheet sheet;
		/** Vague 10 : heure (totale) avant la nuit forcée, -1 si la nuit n'a pas été forcée ; lever du jour en cours. */
		long dayBefore = -1;
		int dawnTicks = -1;
		long dawnFrom;
		long dawnTo;
		boolean dawnDone;
	}

	// ------------------------------------------------------------------ la lune dans le ciel

	/** Direction de la lune : à l'opposé du soleil. */
	static Vec3 moonDirection(ServerLevel level) {
		return StolenSunSpell.sunDirection(level).scale(-1);
	}

	static boolean facingMoon(ServerLevel level, ServerPlayer caster) {
		if (!ArenaLevel.hasSky(level)) {
			return false;
		}
		Vec3 moon = moonDirection(level);
		return moon.y > 0.05 && caster.getLookAngle().normalize().dot(moon) >= Math.cos(Math.toRadians(FACING_DEG));
	}

	/** S'il fait jour, la nuit tombe d'un coup : minuit, la lune au zénith. Renvoie l'heure d'avant, -1 si rien n'a changé. */
	private static long callNight(ServerLevel level, ServerPlayer caster) {
		if (!ArenaLevel.hasSky(level) || moonDirection(level).y > 0.2) {
			return -1;
		}
		Holder<WorldClock> clock = ArenaLevel.clock(level);
		long now = ArenaLevel.time(level);
		long next = now - Math.floorMod(now, 24000L) + MIDNIGHT;
		level.getServer().clockManager().setTotalTicks(clock, next < now ? next + 24000L : next);
		ScreenFx.flash(level, caster.position(), 64, 0.6F, 0x0A1430);
		ScreenFx.vignette(level, caster.position(), 64, 0.8F, 0x10204A, 30);
		SpellFx.sound(level, caster.position(), "entity.warden.sonic_boom", 1.5F, 0.4F);
		SpellFx.sound(level, caster.position(), "block.beacon.deactivate", 1.5F, 0.5F);
		return now;
	}

	/** Vague 10 : l'heure à retrouver, toujours en avançant : celle d'avant la nuit forcée, sinon le matin suivant. */
	static long dayTarget(long now, long dayBefore) {
		long timeOfDay = dayBefore >= 0 ? Math.floorMod(dayBefore, 24000L) : MORNING;
		long next = now - Math.floorMod(now, 24000L) + timeOfDay;
		return next <= now ? next + 24000L : next;
	}

	private static void setClock(ServerLevel level, long total) {
		Holder<WorldClock> clock = ArenaLevel.clock(level);
		level.getServer().clockManager().setTotalTicks(clock, total);
	}

	/** Vague 10 : le soleil remonte vite dans le ciel, puis un éclat doré quand le jour est revenu. */
	private static void tickDawn(SpellContext ctx, State st) {
		ServerLevel level = ctx.level();
		Vec3 at = st.impact != null ? st.impact : ctx.caster().position();
		double k = Math.min(1.0, (st.dawnTicks + 1) / (double) DAWN_TICKS);
		double eased = k * k * (3 - 2 * k);
		setClock(level, st.dawnFrom + Math.round((st.dawnTo - st.dawnFrom) * eased));
		if (st.dawnTicks == 0) {
			SpellFx.sound(level, at, "block.beacon.activate", 4.0F, 0.6F);
		}
		if (st.dawnTicks % 10 == 0) {
			SpellStage.far(level, SoftParticles.END_ROD, at.add(0, 12, 0), 30, RADIUS * 0.5, 4, RADIUS * 0.5, 0.02);
		}
		if (++st.dawnTicks >= DAWN_TICKS) {
			st.dawnDone = true;
			ScreenFx.flash(level, at, SHOCK_RADIUS * 2, 0.3F, 0xFFE9B0);
			SpellFx.sound(level, at, "block.amethyst_block.resonate", 6.0F, 1.2F);
			ctx.end();
		}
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
			case FROST -> tickFrost(ctx, st);
		}
	}

	private void tickGrab(SpellContext ctx, State st) {
		if (!ctx.isHeld()) {
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (!st.nightChecked) {
			st.nightChecked = true;
			st.dayBefore = callNight(level, caster);
		}
		if (!facingMoon(level, caster)) {
			if (ctx.heldTicks() % 20 == 1) {
				caster.sendSystemMessage(Component.translatable("message.arcanum.need_moon"), true);
			}
			return;
		}
		st.grabbedTicks++;
		if (st.grabbedTicks == 1 && st.riseHeard == null && ArcanumConfig.stolenSunMusic()) {
			st.riseHeard = SpellMusic.play(level, caster.position(), StolenSunSpell.MUSIC_RADIUS, SpellMusic.STOLEN_MOON_RISE, caster);
		}
		float progress = Math.min(1F, st.grabbedTicks / (float) STATS.chargeTicks());
		Vec3 tip = SpellFx.staffTip(caster);
		Vec3 moonDir = moonDirection(level);
		Vec3 sky = tip.add(moonDir.scale(40.0));

		// Rayon de lumière froide de la lune jusqu'au bâton.
		if (st.grabbedTicks % 2 == 0) {
			for (int i = 0; i < 8; i++) {
				Vec3 p = sky.lerp(tip, level.getRandom().nextDouble());
				level.sendParticles(i % 2 == 0 ? SoftParticles.END_ROD : SoftParticles.SNOWFLAKE, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
			}
		}
		double size = 0.08 + progress * 0.12; // vague 9 : la vue reste libre
		level.sendParticles(SoftParticles.SNOWFLAKE, tip.x, tip.y, tip.z, 3 + (int) (progress * 10), size, size, size, 0.0);

		// Cercle de givre géant dans le ciel, autour de la lune, tourné vers le lanceur.
		Vec3 skyAt = caster.getEyePosition().add(moonDir.scale(36.0));
		if (st.sky == null || st.sky.isRemoved()) {
			st.sky = ctx.fx().circle("stolen_moon", skyAt, moonDir.scale(-1), 4F, ctx.color());
		} else if (st.grabbedTicks % 3 == 0) {
			st.sky.moveTo(skyAt).setCharge(progress).setRadius(4F + 10F * progress);
		}
		if (st.grabbedTicks % 2 == 0) {
			ParticleShapes.circle(level, SoftParticles.SNOWFLAKE, skyAt, moonDir, 4.0 + 10.0 * progress, 24 + (int) (progress * 40),
				st.grabbedTicks * 0.1);
			SpellStage.far(level, SoftParticles.END_ROD, skyAt, 6 + (int) (progress * 14), 2.0 + 4.0 * progress, 0.02);
		}
		// Le disque de la lune grossit jusqu'à couvrir tout le ciel (comme le soleil).
		Vec3 discAt = caster.getEyePosition().add(moonDir.scale(DISC_DISTANCE));
		float discRadius = 6F + (DISC_MAX_RADIUS - 6F) * progress * progress;
		if (st.disc == null || st.disc.isRemoved()) {
			st.disc = ctx.fx().circle("moon_disc", discAt, moonDir.scale(-1), DISC_MAX_RADIUS, 0xFFFFFF);
			if (st.disc != null) {
				st.disc.setSpin(0.2F).setRadius(discRadius);
			}
		} else {
			st.disc.moveTo(discAt).setRadius(discRadius);
		}
		if (st.grabbedTicks % 10 == 0) {
			ScreenFx.vignette(level, caster.position(), 24, 0.3F + 0.6F * progress, 0x6FA8FF, 14);
		}
		ParticleShapes.ring(level, SpellColors.dust(FROST, 1.6F), caster.position().add(0, 0.1, 0), 2.0 + progress * 2.0,
			16 + (int) (progress * 24), st.grabbedTicks * 0.2);
		if (st.grabbedTicks == 1) {
			SpellFx.sound(level, tip, "block.amethyst_block.resonate", 1.2F, 0.5F);
		}
		if (st.grabbedTicks == STATS.chargeTicks()) {
			SpellFx.sound(level, tip, "block.beacon.power_select", 1.5F, 0.7F);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State st = ctx.state();
		ServerPlayer caster = ctx.caster();
		if (st == null || st.grabbedTicks < STATS.chargeTicks()) {
			// Pas tenu 1,5 s face à la lune : rien ne part, la mana est rendue.
			Mana.refund(caster, STATS.chargeCost(ctx.charge()));
			caster.sendSystemMessage(Component.translatable("message.arcanum.need_moon"), true);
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
		SpellFx.sound(level, st.pos, "entity.player.hurt_freeze", 2.0F, 0.5F);
		SpellFx.sound(level, st.pos, "item.trident.thunder", 1.5F, 0.8F);
		if (st.sky != null && !st.sky.isRemoved()) {
			st.sky.flash().close(8);
		}
		if (st.disc != null && !st.disc.isRemoved()) {
			st.disc.close(6); // la lune quitte le ciel : elle est maintenant dans la main
		}
		ScreenFx.flash(level, caster.position(), 24, 0.9F, FROST);
		st.moon = ctx.fx().circle("moon_disc", st.pos, st.vel, 2.4F, 0xFFFFFF);
		if (st.moon != null) {
			st.moon.flash().setSpin(10F);
		}
		SpellStage.far(level, SoftParticles.SNOWFLAKE, st.pos, 80, 1.0, 0.4);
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
			impact(ctx, st, st.pos);
			return;
		}
		BlockHitResult hit = level.clip(new ClipContext(st.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, caster));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? next : hit.getLocation();
		LivingEntity touched = SpellFx.firstEntityOnLine(ctx, st.pos, end, 1.5);

		// La lune en vol : orbe pâle, traînée de neige et de givre, visible de loin.
		SpellStage.far(level, SoftParticles.SNOWFLAKE, st.pos, 40, 1.4, 0.03);
		SpellStage.far(level, SoftParticles.END_ROD, st.pos, 8, 1.0, 0.05);
		SpellStage.far(level, SoftParticles.CLOUD, st.pos, 6, 1.2, 0.02);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.ICE_SHARD, ICE, 1.4F), true, true, end.x, end.y, end.z, 8, 1.0, 1.0, 1.0,
			0.05);
		ParticleShapes.line(level, SoftParticles.SNOWFLAKE, st.pos, end, 0.3);
		if (st.moon != null && !st.moon.isRemoved()) {
			st.moon.moveTo(end);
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
		st.phase = Phase.FROST;
		st.impact = at;
		if (st.moon != null && !st.moon.isRemoved()) {
			st.moon.flash().close(4);
		}
		SpellStage.far(level, SoftParticles.EXPLOSION_EMITTER, at, 8, 8.0, 0.0);
		SpellStage.far(level, SoftParticles.SNOWFLAKE, at, 200, 8.0, 1.0);
		SpellStage.far(level, SoftParticles.END_ROD, at, 160, 6.0, 1.0);
		SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.ICE_SHARD, ICE, 2.5F), at, 120, 8.0, 0.8);
		MagicCircle rim = ctx.fx().groundCircle(at.add(0, 0.2, 0), 6F, ctx.color());
		if (rim != null) {
			rim.flash().setRadius(RADIUS).setSpin(4F).close(60);
		}
		MagicCircle blast = ctx.fx().circle("stolen_moon", at.add(0, 0.3, 0), new Vec3(0, 1, 0), 8F, ctx.color());
		if (blast != null) {
			blast.flash().setRadius((float) SHOCK_RADIUS).setSpin(8F).close(40);
		}
		ScreenFx.flash(level, at, SHOCK_RADIUS * 2, 0.9F, FROST);
		ScreenFx.shake(level, at, SHOCK_RADIUS * 2, 2.0F, 40);
		SpellFx.sound(level, at, "entity.warden.sonic_boom", 16.0F, 0.4F);
		SpellFx.sound(level, at, "block.glass.break", 16.0F, 0.5F);
		SpellFx.sound(level, at, "entity.player.hurt_freeze", 16.0F, 0.5F);
		SpellFx.sound(level, at, "block.amethyst_block.break", 16.0F, 0.5F);

		// Onde de froid : dégâts qui baissent avec la distance, gel et lenteur.
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SHOCK_RADIUS),
				e -> ctx.canAffect(e) && e.distanceToSqr(at) <= SHOCK_RADIUS * SHOCK_RADIUS)) {
			double d = Math.sqrt(e.distanceToSqr(at));
			double falloff = 1.0 - d / SHOCK_RADIUS;
			ctx.blast(e, (float) (ArcanumConfig.stolenMoonDamage() * Math.max(0.2, falloff)), 1, d, SHOCK_RADIUS);
			e.setTicksFrozen(Math.max(e.getTicksFrozen(), 300));
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 2), caster);
			Vec3 out = e.position().subtract(at);
			out = out.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : out.normalize();
			SpellFx.push(e, new Vec3(out.x * (0.4 + 1.6 * falloff), 0.4 + 0.8 * falloff, out.z * (0.4 + 1.6 * falloff)));
		}

		// Le voile part avant la glace ; la glace se pose ensuite de l'impact vers l'extérieur.
		ScreenFx.veil(level, at, SHOCK_RADIUS * 3, 1F, VEIL_COLOR, VEIL_TICKS);
		// Vague 13 : la montée s'arrête, le temps fort de la musique tombe sur l'impact.
		SpellMusic.stop(level, SpellMusic.STOLEN_MOON_RISE, st.riseHeard);
		st.riseHeard = null;
		if (ArcanumConfig.stolenSunMusic()) {
			SpellMusic.play(level, at, SHOCK_RADIUS * 2, SpellMusic.STOLEN_MOON_FALL, caster);
		}
		if (ArcanumConfig.stolenMoonTerrain()) {
			st.sheet = new IceSheet(caster, BlockPos.containing(at));
			BulkEdits.submit(st.sheet);
		}
		caster.addEffect(new MobEffectInstance(ArcanumEffects.MOON_STRIDE, STRIDE_TICKS, 0, false, true, true), caster);
		caster.sendSystemMessage(Component.translatable("message.arcanum.moon_stride"), true);
	}

	/** Après l'impact : voile de givre, onde de froid qui suit le front de glace, neige qui tombe sur toute la zone. */
	private void tickFrost(SpellContext ctx, State st) {
		ServerLevel level = ctx.level();
		Vec3 at = st.impact;
		if (st.dawnTicks >= 0) {
			tickDawn(ctx, st);
			return;
		}
		if (st.veilTicks < VEIL_TICKS) {
			if (st.veilTicks % 5 == 0) {
				ScreenFx.veil(level, at, SHOCK_RADIUS * 3, 1F, VEIL_COLOR, 8);
			}
			if (st.veilTicks % 10 == 0) {
				SpellFx.sound(level, at, "entity.player.hurt_freeze", 8.0F, 0.4F + st.veilTicks * 0.01F);
			}
			st.veilTicks++;
			return;
		}
		int t = st.afterTicks++;
		double wave = st.sheet != null && !st.sheet.done() ? st.sheet.radius() : Math.min(SHOCK_RADIUS, t * 2.4);
		Vec3 ground = at.add(0, 0.6, 0);
		if (wave <= SHOCK_RADIUS && t < AFTER_TICKS / 2) {
			farRing(level, SoftParticles.SNOWFLAKE, ground, wave, (int) Math.min(110, 24 + wave), 0.12);
			if (t % 2 == 1) {
				farRing(level, SoftParticles.CLOUD, ground.add(0, 0.6, 0), wave * 0.97, (int) Math.min(60, 12 + wave * 0.5), 0.05);
				farRing(level, SpellColors.dust(ICE, 3.0F), ground.add(0, 1.6, 0), wave * 0.98, (int) Math.min(40, 8 + wave * 0.3), 0.0);
			}
			if (t % 6 == 0) {
				SpellFx.sound(level, at, "block.glass.break", 6.0F, 0.4F + t * 0.01F);
			}
		}
		// Neige qui tombe d'un grand nuage pâle au-dessus de la zone.
		for (int i = 0; i < 4; i++) {
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			double r = Math.sqrt(level.getRandom().nextDouble()) * RADIUS;
			Vec3 p = at.add(Math.cos(a) * r, 24 + level.getRandom().nextDouble() * 8, Math.sin(a) * r);
			SpellStage.far(level, SoftParticles.SNOWFLAKE, p, 30, 6, 1.5, 6, 0.02);
		}
		if (t % 10 == 0) {
			SpellStage.far(level, SoftParticles.CLOUD, at.add(0, 30, 0), 40, RADIUS * 0.4, 1.5, RADIUS * 0.4, 0.01);
		}
		if (t >= AFTER_TICKS) {
			if (ArenaLevel.hasSky(level)) {
				st.dawnFrom = ArenaLevel.time(level);
				st.dawnTo = dayTarget(st.dawnFrom, st.dayBefore);
				st.dawnTicks = 0; // vague 10 : le jour revient avant la fin du sort
			} else {
				ctx.end();
			}
		}
	}

	private static void farRing(ServerLevel level, ParticleOptions particle, Vec3 center, double radius,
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
		ServerLevel level = ctx.level();
		if (st != null && st.riseHeard != null) {
			SpellMusic.stop(level, SpellMusic.STOLEN_MOON_RISE, st.riseHeard); // annulé avant l'impact : la montée se tait
		}
		// Vague 10 : arrêté avant le lever du jour (annulé, mort, déconnexion) : le jour revient d'un coup.
		if (st != null && !st.dawnDone && ArenaLevel.hasSky(level) && (st.dayBefore >= 0 || st.phase == Phase.FROST)) {
			long now = ArenaLevel.time(level);
			setClock(level, dayTarget(now, st.dayBefore));
		}
		ctx.setState(null);
	}

	// ------------------------------------------------------------------ la glace

	/**
	 * Les 3 couches de surface deviennent de la glace (glace compacte, veines de glace bleue), colonne par colonne de
	 * l'impact vers l'extérieur. Les plantes et la neige posées dessus disparaissent ; l'eau de surface gèle ; la lave,
	 * les blocs à inventaire et les blocs incassables restent.
	 */
	static final class IceSheet implements BulkEdits.Job {
		/** Vague 14 (demande de Tsukanix) : la glace couvre 250 blocs de rayon autour de l'impact. */
		static final int ICE_RADIUS = 250;
		/**
		 * Les tronçons qui se chargent dans le disque pendant ce temps après l'impact (on s'en approche) gèlent à leur
		 * tour : au-delà de la distance d'affichage, le monde n'est pas chargé au moment du sort.
		 */
		static final long LINGER_TICKS = 20L * 60 * 10;
		/** Écart de hauteur toléré avec l'impact : sur 1000 blocs, collines et vallées gèlent aussi. */
		static final int ICE_REACH_Y = 96;

		private static final List<IceSheet> SHEETS = new CopyOnWriteArrayList<>();

		static {
			ServerChunkEvents.CHUNK_LOAD.register((lvl, chunk, generated) -> {
				for (IceSheet sheet : SHEETS) {
					if (sheet.level == lvl) {
						sheet.chunkLoaded(chunk.getPos().x(), chunk.getPos().z());
					}
				}
			});
		}

		private final BulkEdits.Writer writer;
		private final ServerLevel level;
		private final BlockPos center;
		private final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		private final long expires;
		/** Tronçons chargés après coup, à geler (on ne touche pas au monde pendant l'événement de chargement). */
		private final ConcurrentLinkedQueue<Long> loaded = new ConcurrentLinkedQueue<>();
		/** Anneau en cours (cellules à la distance k, arrondie à l'entier inférieur) et position dans l'anneau. */
		private int ring;
		private int[] ringCells = new int[0];
		private int ringCount;
		private int index;

		IceSheet(ServerPlayer caster, BlockPos center) {
			this.writer = new BulkEdits.Writer(caster).journal();
			this.level = caster.level();
			this.center = center;
			this.expires = level.getGameTime() + (ArenaMaps.is(level) ? 0 : LINGER_TICKS); // au Colisée, la partie suivante ne doit pas geler
			fillRing();
			SHEETS.add(this);
		}

		/** Cellules (dx, dz) dont la distance au centre est entre ring et ring + 1, calculées anneau par anneau. */
		private void fillRing() {
			int k = ring;
			int max = (int) (2 * Math.PI * (k + 1) * 2) + 16;
			if (ringCells.length < max * 2) {
				ringCells = new int[max * 2];
			}
			ringCount = 0;
			long lo = (long) k * k;
			long hi = (long) (k + 1) * (k + 1);
			for (int dx = -(k + 1); dx <= k + 1; dx++) {
				for (int dz = -(k + 1); dz <= k + 1; dz++) {
					long d2 = (long) dx * dx + (long) dz * dz;
					if (d2 >= lo && d2 < hi) {
						if (ringCount * 2 + 2 > ringCells.length) {
							ringCells = Arrays.copyOf(ringCells, ringCells.length * 2);
						}
						ringCells[ringCount * 2] = dx;
						ringCells[ringCount * 2 + 1] = dz;
						ringCount++;
					}
				}
			}
			index = 0;
		}

		/** Rayon déjà gelé (blocs). */
		double radius() {
			return Math.min(ring, ICE_RADIUS);
		}

		boolean done() {
			return ring > ICE_RADIUS;
		}

		private void chunkLoaded(int cx, int cz) {
			double nx = Math.max(Math.abs((cx << 4) + 8 - center.getX()) - 12, 0);
			double nz = Math.max(Math.abs((cz << 4) + 8 - center.getZ()) - 12, 0);
			if (nx * nx + nz * nz <= (double) ICE_RADIUS * ICE_RADIUS && level.getGameTime() < expires) {
				loaded.add(ChunkPos.pack(cx, cz));
			}
		}

		@Override
		public boolean step(long deadline) {
			int n = 0;
			while (!done()) {
				if (index >= ringCount) {
					ring++;
					if (done()) {
						break;
					}
					fillRing();
					continue;
				}
				int x = center.getX() + ringCells[index * 2];
				int z = center.getZ() + ringCells[index * 2 + 1];
				index++;
				if (writer.allowed(x, z)) {
					freezeColumn(x, z);
				}
				if ((++n & 15) == 0 && System.nanoTime() >= deadline) {
					return false;
				}
			}
			Long key;
			while ((key = loaded.poll()) != null) {
				int cx = ChunkPos.getX(key);
				int cz = ChunkPos.getZ(key);
				writer.forget(cx, cz);
				for (int lx = 0; lx < 16; lx++) {
					for (int lz = 0; lz < 16; lz++) {
						int x = (cx << 4) + lx;
						int z = (cz << 4) + lz;
						long dx = x - center.getX();
						long dz = z - center.getZ();
						if (dx * dx + dz * dz <= (long) ICE_RADIUS * ICE_RADIUS && writer.allowed(x, z)) {
							freezeColumn(x, z);
						}
					}
				}
				if (System.nanoTime() >= deadline) {
					return false;
				}
			}
			if (level.getGameTime() < expires && !level.getServer().isStopped()) {
				return false; // reste à l'écoute des tronçons qui se chargent
			}
			SHEETS.remove(this);
			return true;
		}
		private void freezeColumn(int x, int z) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
			if (chunk == null) {
				return;
			}
			int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
			if (Math.abs(top - center.getY()) > ICE_REACH_Y) {
				return; // trop loin au-dessus ou au-dessous de l'impact (lune jetée en l'air, falaise lointaine)
			}
			int surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
			// Plantes, herbes hautes, neige posée au-dessus du sol : enlevées (la glace est le nouveau sol).
			for (int y = surface; y > top; y--) {
				m.set(x, y, z);
				BlockState s = writer.get(m);
				if (!s.isAir() && BulkEdits.Writer.editable(s) && s.getFluidState().isEmpty()) {
					writer.set(m, Blocks.AIR.defaultBlockState());
				}
			}
			boolean vein = ((x * 31 + z * 17) & 15) == 0 || Math.floorMod(x * 7 - z * 5, 23) == 0;
			for (int y = top; y > top - 3 && y >= level.getMinY(); y--) {
				m.set(x, y, z);
				BlockState s = writer.get(m);
				if (s.isAir() || !BulkEdits.Writer.editable(s) || s.is(Blocks.LAVA) || s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE)) {
					continue;
				}
				writer.set(m, (vein && y == top ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState());
			}
		}
	}

	// ------------------------------------------------------------------ pilier de glace (touche Q)

	private record Pillar(ServerPlayer owner, ServerLevel level, Vec3 ground, FxScope scope, FxModel model, int[] age,
			Map<BlockPos, BlockState> placed) {
	}

	private static final List<Pillar> PILLARS = new ArrayList<>();
	private static final Map<UUID, Long> LAST_PILLAR = new HashMap<>();

	/** Piliers en l'air ou debout, pas encore fondus (tests). */
	public static int pillars() {
		return PILLARS.size();
	}

	/** Q avec Pas lunaire : un pilier de glace tombe du ciel là où le lanceur vise (48 blocs au plus). */
	static void dropPillar(ServerPlayer player) {
		ServerLevel level = player.level();
		long now = level.getGameTime();
		Long last = LAST_PILLAR.get(player.getUUID());
		if (last != null && now - last < PILLAR_COOLDOWN) {
			return;
		}
		Vec3 eye = player.getEyePosition();
		Vec3 far = eye.add(player.getLookAngle().scale(48));
		BlockHitResult hit = level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
		Vec3 aim = hit.getType() == HitResult.Type.MISS ? eye.add(player.getLookAngle().scale(24)) : hit.getLocation();
		Vec3 ground = ThunderDragonSpell.groundBelow(level, aim.add(0, 1, 0), 48);
		if (ground == null) {
			return;
		}
		LAST_PILLAR.put(player.getUUID(), now);
		FxScope scope = new FxScope(level, null);
		Vec3 start = ground.add(0, PILLAR_DROP, 0);
		FxModel model = scope.model("ice_pillar", start, new Matrix4f().scale(PILLAR_SCALE), 0xFFFFFF, 4F);
		if (model != null) {
			model.everyTick().glow(ICE);
		}
		PILLARS.add(new Pillar(player, level, ground, scope, model, new int[1], new HashMap<>()));
		// Cercle de givre au sol : là où le pilier va tomber.
		MagicCircle mark = scope.circle("stolen_moon", ground.add(0, 0.08, 0), new Vec3(0, 1, 0), 1.5F, ICE);
		if (mark != null) {
			mark.flash().setRadius((float) PILLAR_RADIUS).setSpin(12F).close(14);
		}
		SpellFx.sound(level, start, "entity.player.hurt_freeze", 1.5F, 0.5F);
		SpellFx.sound(level, ground, "block.amethyst_block.resonate", 1.5F, 0.6F);
	}

	private static void tickPillars(MinecraftServer server) {
		Iterator<Pillar> it = PILLARS.iterator();
		while (it.hasNext()) {
			Pillar p = it.next();
			int age = ++p.age()[0];
			ServerLevel level = p.level();
			if (age <= PILLAR_FALL_TICKS) {
				double f = age / (double) PILLAR_FALL_TICKS;
				double h = PILLAR_DROP * (1 - f * f);
				Vec3 at = p.ground().add(0, h + PILLAR_SCALE * 1.155, 0);
				if (p.model() != null && !p.model().isClosing()) {
					p.model().moveTo(at);
				}
				SpellStage.far(level, SoftParticles.SNOWFLAKE, at, 12, 1.2, 3.0, 1.2, 0.05);
				SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.ICE_SHARD, ICE, 1.6F), at.add(0, 4, 0), 4, 0.8, 2, 0.8, 0.02);
				if (age == PILLAR_FALL_TICKS) {
					pillarImpact(p);
				}
			} else if (age == PILLAR_FALL_TICKS + 3) {
				p.scope().close(); // le modèle laisse la place aux vrais blocs
			} else if (age >= PILLAR_FALL_TICKS + PILLAR_LIFE_TICKS && melt(p, false)) {
				it.remove();
			}
		}
	}

	/**
	 * Le pilier fond : chaque bloc encore de glace redevient ce qu'il était. Faux si une partie n'est pas chargée (on
	 * réessaie plus tard) ; à l'arrêt du serveur, tout est rendu quand même.
	 */
	private static boolean melt(Pillar p, boolean stopping) {
		ServerLevel level = p.level();
		boolean shown = p.placed().isEmpty();
		for (Iterator<Map.Entry<BlockPos, BlockState>> it = p.placed().entrySet().iterator(); it.hasNext();) {
			Map.Entry<BlockPos, BlockState> e = it.next();
			if (!stopping && !level.isLoaded(e.getKey())) {
				continue;
			}
			BlockState here = level.getBlockState(e.getKey());
			if (here.is(Blocks.PACKED_ICE) || here.is(Blocks.BLUE_ICE)) {
				level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_ALL);
			}
			it.remove();
			if (!shown && !stopping) {
				shown = true;
				Vec3 c = p.ground().add(0, PILLAR_HEIGHT * 0.4, 0);
				SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.ICE_SHARD, ICE, 2F), c, 90, 2.0, 6.0, 2.0, 0.2);
				SpellStage.far(level, SoftParticles.SNOWFLAKE, c, 90, 2.0, 6.0, 2.0, 0.05);
				SpellFx.sound(level, p.ground(), "block.glass.break", 1.8F, 0.7F);
			}
		}
		return p.placed().isEmpty();
	}

	private static void pillarImpact(Pillar p) {
		ServerLevel level = p.level();
		ServerPlayer owner = p.owner();
		Vec3 g = p.ground();
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ICE, 1F), true, true, g.x, g.y + 0.15, g.z, 0, 7, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, FROST, 1F), true, true, g.x, g.y + 0.3, g.z, 0, 4, 0, 0, 1);
		SpellStage.far(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), g.add(0, 1, 0), 120, 2.5,
			0.6);
		SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.ICE_SHARD, ICE, 2F), g.add(0, 1, 0), 60, 2.0, 0.6);
		SpellStage.far(level, SoftParticles.SNOWFLAKE, g.add(0, 1, 0), 80, 3.0, 0.4);
		SpellStage.far(level, SoftParticles.CLOUD, g.add(0, 0.5, 0), 40, 3.0, 0.15);
		ScreenFx.shake(level, g, 28, 1.2F, 10);
		SpellFx.sound(level, g, "block.glass.break", 2.5F, 0.5F);
		SpellFx.sound(level, g, "entity.generic.explode", 1.2F, 1.3F);
		SpellFx.sound(level, g, "block.amethyst_block.break", 2.0F, 0.6F);
		float dmg = ArcanumConfig.moonPillarDamage() * SpellDamage.multiplier();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(g, g).inflate(PILLAR_RADIUS, 6, PILLAR_RADIUS),
				e -> e != owner && e.isAlive() && !e.isSpectator() && e.distanceToSqr(g) <= (PILLAR_RADIUS + 1) * (PILLAR_RADIUS + 1)
					&& (!(e instanceof ServerPlayer target) || owner.canHarmPlayer(target)))) {
			if (Colosseum.decides(e)) {
				Spell moon = Spells.STOLEN_MOON;
				Colosseum.blast(Colosseum.lastCast(owner, moon), owner, e, moon, PILLAR_PART,
					Math.sqrt(e.distanceToSqr(g)), PILLAR_RADIUS + 1);
			} else {
				e.hurtServer(level, level.damageSources().indirectMagic(owner, owner), dmg);
			}
			e.setTicksFrozen(Math.max(e.getTicksFrozen(), 200));
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1), owner);
			Vec3 out = e.position().subtract(g);
			out = out.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(out.x, 0, out.z).normalize();
			SpellFx.push(e, out.scale(1.2).add(0, 0.5, 0));
		}
		buildPillar(p);
	}

	/**
	 * Le pilier planté : glace compacte, cœur de glace bleue, large à la base et effilé en pointe ({@link #PILLAR_HEIGHT}
	 * blocs). Mêmes règles que les autres sorts (protections, budget) ; il ne remplace que l'air et les plantes. Le terrain
	 * d'avant est noté pour {@link #melt}.
	 */
	private static void buildPillar(Pillar p) {
		if (!ArcanumConfig.stolenMoonTerrain()) {
			return;
		}
		SpellWorldEdits edits = SpellWorldEdits.of(p.owner());
		ServerLevel level = p.level();
		if (p.owner().level() != level) {
			return;
		}
		BlockPos base = BlockPos.containing(p.ground().x, p.ground().y + 0.01, p.ground().z);
		BlockState packed = Blocks.PACKED_ICE.defaultBlockState();
		BlockState blue = Blocks.BLUE_ICE.defaultBlockState();
		for (int h = -1; h < PILLAR_HEIGHT; h++) {
			double r = 0.4 + 3.4 * (1 - Math.max(0, h) / (double) PILLAR_HEIGHT);
			int ri = (int) Math.ceil(r);
			for (int dx = -ri; dx <= ri; dx++) {
				for (int dz = -ri; dz <= ri; dz++) {
					if (dx * dx + dz * dz > r * r) {
						continue;
					}
					BlockPos pos = base.offset(dx, h, dz);
					BlockState here = level.getBlockState(pos);
					if (h >= 0 && !here.isAir() && !here.canBeReplaced()) {
						continue;
					}
					// Déjà pris par un autre pilier : c'est le terrain d'avant lui qu'il faudra rendre.
					BlockState before = here;
					for (Pillar other : PILLARS) {
						before = other != p && other.level() == level ? other.placed().getOrDefault(pos, before) : before;
					}
					if (edits.set(pos, Math.abs(dx) + Math.abs(dz) <= 1 && r > 1.5 ? blue : packed)) {
						p.placed().put(pos, before);
					}
				}
			}
		}
	}
}
