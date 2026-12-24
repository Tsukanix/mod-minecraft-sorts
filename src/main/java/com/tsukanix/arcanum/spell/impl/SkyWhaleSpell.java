package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMap;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.BulkEdits;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.FallGuard;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.summon.Summon;
import com.tsukanix.arcanum.summon.SummonPose;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Baleine céleste (docs/FICHES-SORTS.md, n° 27) — STEER, tier 3, invocation.
 *
 * <p>Trois secondes d'appel : le sol devient une eau noire où l'on chante. La baleine jaillit, emporte sur son dos le lanceur et
 * ses alliés, et nage vers le regard ; il pleut dessous, les ennemis sont mouillés. Clic gauche (ou après 8 s) : elle bascule et
 * plonge sur le cercle dessiné au sol, puis une vague part en anneau. {@link #WOUNDS} dégâts reçus avant le plongeon
 * l'affaiblissent de moitié.
 */
public class SkyWhaleSpell extends Spell {
	static final int CALL = 60;
	private static final SpellStats STATS = new SpellStats(60, 60, 0, 600, 0, 0, CALL, 230, 80);
	/** La baleine a fini de monter ; premier plongeon possible ; plongeon d'office. */
	static final int ALOFT = 100;
	static final int EARLY = 140;
	static final int AUTO = 260;
	/** Du signal à l'impact ; de l'impact à la vague ; de l'impact à la fin. */
	static final int DIVE = 30;
	private static final int TIP = 16;
	static final int WAVE = 10;
	private static final int WAVE_TIME = 14;
	static final int TAIL = 60;
	static final float PLUNGE_DAMAGE = 60;
	static final float WAVE_DAMAGE = 12;
	static final double PLUNGE = 14;
	static final double WAVE_REACH = 20;
	private static final double RAIN = 10;
	private static final double BOARD = 6;
	private static final double SPEED = 0.5;
	private static final double HEIGHT = 20;
	private static final float TURN = 3;
	/** Le plongeon vise au plus à cette distance de l'aplomb de la baleine. */
	private static final double LEAN = 16;
	static final float WOUNDS = 80;
	/** Ciel libre qu'il faut au-dessus du lanceur. */
	private static final int CLEAR = 14;
	private static final int PANELS = 20;
	private static final int WATER = 0x4FB7D9;
	private static final int FOAM = 0xD8F2FF;
	private static final int NIGHT = 0x14304F;

	public SkyWhaleSpell() {
		super(Arcanum.id("sky_whale"));
	}

	@Override
	public CastMode mode() {
		return CastMode.STEER;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		Vec3 center;
		FxModel pool;
		FxModel shadow;
		FxModel target;
		final FxModel[] wave = new FxModel[PANELS];
		Summon whale;
		Vec3 at;
		float yaw;
		float pitch;
		double top;
		final List<LivingEntity> riders = new ArrayList<>();
		boolean called;
		boolean refused;
		/** Tick où elle bascule ; -1 : pas encore. */
		int diveAt = -1;
		Vec3 from;
		Vec3 to;
		float wounds;
		final Set<LivingEntity> struck = new HashSet<>();
		final Set<LivingEntity> waved = new HashSet<>();
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.WHALE_RISE, ALOFT, SpellMusic.WHALE_SWIM, 160, SpellMusic.WHALE_PLUNGE);
	}

	// ---------- L'appel ----------

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ServerPlayer p = ctx.caster();
		s.center = p.position();
		s.yaw = p.getYRot();
		if (!open(ctx.level(), s.center)) {
			s.refused = true;
			p.sendSystemMessage(Component.translatable("message.arcanum.whale_sky"), true);
			ctx.cancel();
			return;
		}
		ctx.fx().allowUpTo(64);
		s.pool = ctx.fx().model("whale_pool", surface(ctx.level(), s.center), new Matrix4f().scale(0.1F, 1, 0.1F), 0xFFFFFF, 5F);
		if (s.pool != null) {
			s.pool.everyTick().interpolation(4);
		}
		s.music.start(ctx.level(), p, 64);
		SpellFx.ownSound(ctx.level(), s.center, "sky_whale.song", 1.6F, 1.26F);
	}

	private static boolean open(ServerLevel level, Vec3 at) {
		for (int y = 1; y <= CLEAR; y++) {
			BlockPos pos = BlockPos.containing(at.x, at.y + 1 + y, at.z);
			if (level.isLoaded(pos) && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	private static Vec3 surface(ServerLevel level, Vec3 at) {
		return SpellFx.ground(level, at, 2, 6).add(0, 0.08, 0);
	}

	/** Le sol loin sous ce point ; au-dessus du vide, la hauteur d'où elle est partie. */
	private static Vec3 under(ServerLevel level, State s, Vec3 at) {
		Vec3 g = SpellFx.ground(level, at, 0, 44);
		return g.y < at.y - 0.5 ? g : new Vec3(at.x, Math.min(at.y, s.center.y), at.z);
	}

	private static float ease(double t) {
		float c = (float) Math.clamp(t, 0, 1);
		return c * c * (3 - 2 * c);
	}

	private static Matrix4f disc(double radius, float spin) {
		float k = (float) (radius / 1.36);
		return new Matrix4f().rotateY(spin).scale(k, 1, k);
	}

	private static void call(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		s.center = ctx.caster().position();
		s.yaw = ctx.caster().getYRot();
		double r = 0.5 + 6.5 * ease(t / 50.0);
		Vec3 at = surface(level, s.center);
		if (s.pool != null && t % 2 == 0) {
			s.pool.moveTo(at).pose(disc(r, t * 0.012F));
		}
		RandomSource rand = level.getRandom();
		for (int i = 0; i < 3; i++) { // l'eau coule vers le haut
			double a = rand.nextDouble() * Math.PI * 2;
			double d = r * (0.45 + 0.5 * rand.nextDouble());
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, i == 0 ? FOAM : WATER, 0.9F), true, true, at.x + Math.cos(a) * d, at.y, at.z + Math.sin(a) * d, 0, 0, 1, 0, 0.10 + 0.10 * t / CALL);
		}
		if (t == 24 || t == 44) { // la réponse vient d'en dessous
			SpellFx.ownSound(level, at.add(0, -2, 0), "sky_whale.song", 2.6F, t == 24 ? 0.63F : 0.71F);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, FOAM, 1F), true, true, at.x, at.y + 0.05, at.z, 0, r, 0, 0, 1);
		}
		if (t == 40) {
			ScreenFx.shake(level, at, 24, 0.5F, 22);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		if (ctx.heldTicks() >= CALL && !s.called) {
			rise(ctx, s);
		}
		if (s.called) {
			ctx.keepAlive();
		} else {
			ctx.cancel(); // l'appel n'est pas allé au bout : la moitié de la mana revient (onEnd)
		}
	}

	// ---------- Elle jaillit ----------

	private static void rise(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer p = ctx.caster();
		s.called = true;
		ctx.letGo();
		ctx.useControls();
		s.center = SpellFx.ground(level, s.center, 2, 6);
		s.top = s.center.y + HEIGHT;
		ArenaMap map = ArenaMaps.of(level);
		if (map != null) {
			s.top = Math.min(s.top, map.plan.ceiling() - 7); // sous la barrière du ciel, passagers compris
		}
		s.at = s.center.add(0, -6, 0);
		s.pitch = -55;
		s.whale = new Summon(Summon.WHALE, level).setup(ctx, 1000, 1, 0, 0xFFFFFF, 0).onWounded(d -> s.wounds += d);
		s.whale.setNoGravity(true);
		s.whale.noPhysics = true;
		s.whale.snapTo(s.at.x, s.at.y, s.at.z, s.yaw, s.pitch);
		s.whale.face(s.yaw, s.pitch);
		s.whale.gesture(SummonPose.BREACH, ALOFT - CALL);
		level.addFreshEntity(s.whale);
		s.shadow = ctx.fx().model("whale_shadow", surface(level, s.center), new Matrix4f().scale(0.1F, 1, 0.1F), 0xFFFFFF, 6F);
		if (s.shadow != null) {
			s.shadow.everyTick().interpolation(3);
		}
		splash(ctx, s.center, 4, 7, 3.2);
		ScreenFx.shake(level, s.center, 40, 1.2F, 22);
		SpellFx.ownSound(level, s.center, "sky_whale.breach", 3F, 0.9F);
		SpellFx.ownSound(level, s.center, "sky_whale.song", 3.5F, 1F);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, FOAM, 1F), true, true, s.center.x, s.center.y + 0.15, s.center.z, 0, 10, 0, 0, 1);
	}

	/** Une grande gerbe entourée de petites, qui montent puis retombent. */
	private static void splash(SpellContext ctx, Vec3 at, int around, double tall, double wide) {
		for (int i = 0; i <= around; i++) {
			double a = i * Math.PI * 2 / Math.max(1, around) + 0.4;
			double k = i == 0 ? 1 : 0.55;
			Vec3 foot = i == 0 ? at : at.add(Math.cos(a) * wide * 1.25, 0, Math.sin(a) * wide * 1.25);
			Matrix4f lean = new Matrix4f().rotate(i == 0 ? 0F : 0.35F, (float) Math.sin(a), 0F, (float) -Math.cos(a)).rotateY((float) a);
			FxModel jet = ctx.fx().model("whale_jet", foot, new Matrix4f(lean).translate(0, (float) (0.05 * tall), 0).scale((float) (wide * k * 0.5), (float) (tall * k * 0.05), (float) (wide * k * 0.5)), 0xFFFFFF, 6F);
			if (jet != null) { // le modèle fait 2 blocs de haut, centré
				jet.interpolation(7).pose(new Matrix4f(lean).translate(0, (float) (tall * k * 0.5), 0).scale((float) (wide * k * 0.75), (float) (tall * k * 0.5), (float) (wide * k * 0.75)));
				jet.lifetime(12 + 2 * (i % 3));
			}
		}
		ServerLevel level = ctx.level();
		level.sendParticles(ParticleTypes.SPLASH, true, true, at.x, at.y + 0.5, at.z, 60, wide * 0.7, 0.4, wide * 0.7, 0.5);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, FOAM, 2F), true, true, at.x, at.y + 1.5, at.z, 30, wide * 0.5, 1.2, wide * 0.5, 0.15);
	}

	private static void board(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		List<ServerPlayer> crew = new ArrayList<>();
		for (ServerPlayer o : ctx.level().players()) {
			if (o != p && o.isAlive() && !o.isSpectator() && !o.isPassenger() && !o.isShiftKeyDown() && o.distanceToSqr(s.center) <= BOARD * BOARD && LifeThreadSpell.friendly(p, o) && !Raids.isDown(o)) {
				crew.add(o);
			}
		}
		crew.sort(Comparator.comparingDouble(o -> o.distanceToSqr(s.center)));
		crew.addFirst(p);
		for (ServerPlayer o : crew.subList(0, Math.min(Summon.SEATS, crew.size()))) {
			o.stopRiding();
			if (o.startRiding(s.whale, true, false)) {
				s.riders.add(o);
			}
		}
	}

	/** Ceux qui l'ont quittée (accroupis, ou lâchés au plongeon) descendent en chute lente. */
	private static void watch(State s) {
		s.riders.removeIf(e -> {
			if (e.getVehicle() == s.whale && !s.whale.isRemoved()) {
				return false;
			}
			glide(e);
			return true;
		});
	}

	private static void glide(LivingEntity e) {
		if (e.isAlive() && !e.isRemoved()) {
			e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false, true));
			FallGuard.protect(e, 220);
		}
	}

	// ---------- Vol ----------

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		if (s.refused) {
			return;
		}
		s.music.tick(ctx.level());
		if (!s.called) {
			call(ctx, s, t);
			if (ctx.heldTicks() >= CALL) {
				rise(ctx, s);
			}
			return;
		}
		int v = s.diveAt < 0 ? -1 : t - s.diveAt;
		if (v < 0 && t >= AUTO) {
			dive(ctx, s, t);
			v = 0;
		}
		if (v < 0) {
			fly(ctx, s, t);
		} else if (v <= DIVE + 4) {
			plunge(ctx, s, v);
		}
		watch(s);
		if (v >= DIVE + WAVE && v <= DIVE + WAVE + WAVE_TIME) {
			wave(ctx, s, v - DIVE - WAVE);
		}
		if (v > DIVE && v < DIVE + TAIL - 8) {
			drizzle(ctx, s, s.to.add(0, 15, 0), PLUNGE, 10 - (v - DIVE) / 7);
		}
		if (v >= DIVE + TAIL) {
			ctx.end();
		}
	}

	private static void fly(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		int u = t - CALL;
		int climb = ALOFT - CALL;
		s.yaw += Math.clamp(Mth.wrapDegrees(ctx.caster().getYRot() - s.yaw), -TURN, TURN);
		Vec3 f = Vec3.directionFromRotation(0, s.yaw);
		double y;
		if (u <= climb) {
			double k = u / (double) climb;
			y = s.center.y - 6 + (s.top - s.center.y + 6) * (1 - Math.pow(1 - k, 2.2));
			s.pitch = -55 * (float) Math.pow(1 - k, 1.3);
		} else {
			// Elle garde sa hauteur, et passe au-dessus du relief.
			double floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(s.at.x + f.x * 9), Mth.floor(s.at.z + f.z * 9)) + 9;
			double want = Math.max(s.top, floor);
			y = s.at.y + Math.clamp(want - s.at.y, -0.25, 0.4);
			s.pitch = Mth.lerp(0.1F, s.pitch, (float) (-(y - s.at.y) * 40 + 2 * Math.sin(t * 0.09)));
		}
		double speed = SPEED * Math.min(1, u / (double) climb);
		Vec3 next = new Vec3(s.at.x + f.x * speed, y, s.at.z + f.z * speed);
		s.at = free(level, s.at, next, f, u > 8) ? next : new Vec3(s.at.x, y, s.at.z);
		place(s);
		if (u == 5) {
			board(ctx, s);
		}
		if (u == climb) {
			s.whale.gesture(SummonPose.SWIM, 20);
			if (s.pool != null) {
				s.pool.close(20);
				s.pool = null;
			}
		}
		if (s.pool != null && u % 4 == 0) {
			s.pool.pose(disc(7 + 1.5 * ease(u / 12.0), t * 0.012F));
		}
		shade(level, s, 1);
		trail(ctx, s, u < climb ? 12 : 7, f);
		if (u >= 20) {
			drizzle(ctx, s, s.at, RAIN, 9);
			if (t % 10 == 0) {
				soak(ctx, s);
			}
		}
		if (u > climb && (t - ALOFT) % 80 == 40) {
			SpellFx.ownSound(level, s.at, "sky_whale.song", 3F, (t - ALOFT) / 80 % 2 == 0 ? 0.84F : 1F);
		}
		if (t == EARLY && ctx.caster().getVehicle() == s.whale) {
			ctx.caster().sendSystemMessage(Component.translatable("message.arcanum.whale_dive"), true);
		}
	}

	/** La place est-elle libre pour les passagers, chargée, et dans la carte ? */
	private static boolean free(ServerLevel level, Vec3 now, Vec3 next, Vec3 f, boolean solid) {
		Vec3 nose = next.add(f.scale(7));
		if (!level.isLoaded(BlockPos.containing(nose)) || !level.isLoaded(BlockPos.containing(next))) {
			return false;
		}
		ArenaMap map = ArenaMaps.of(level);
		if (map != null) {
			double out = map.plan.outside(next.x, next.z);
			if (out > -6 && out > map.plan.outside(now.x, now.z)) {
				return false;
			}
		}
		for (int i = 0; solid && i < 6; i++) {
			BlockPos pos = BlockPos.containing(next.add(f.scale(i % 2 == 0 ? 0 : 4)).add(0, 3.2 + i / 2, 0));
			if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	private static void place(State s) {
		if (!s.whale.isRemoved()) {
			s.whale.face(s.yaw, s.pitch);
			s.whale.carry(s.at);
			s.riders.forEach(s.whale::positionRider); // même si son tronçon ne fait pas vivre les créatures
		}
	}

	private static void shade(ServerLevel level, State s, double k) {
		if (s.shadow != null) {
			float size = (float) Math.max(0.1, 5.6 * k * ease((s.at.y - s.center.y + 6) / 12));
			s.shadow.moveTo(under(level, s, s.at).add(0, 0.12, 0)).pose(new Matrix4f().rotateY((float) (Math.PI - Math.toRadians(s.yaw))).scale(size, 1, size));
		}
	}

	/** L'eau qui coule de ses nageoires et remonte. */
	private static void trail(SpellContext ctx, State s, int n, Vec3 f) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		for (int i = 0; i < n; i++) {
			double side = (i % 2 == 0 ? 1 : -1) * (2 + 5 * r.nextDouble());
			double back = -2 - 6 * r.nextDouble();
			Vec3 at = s.at.add(f.x * back - f.z * side, 0.6 + r.nextDouble(), f.z * back + f.x * side);
			level.sendParticles(ArcanumParticles.of(i % 3 == 0 ? ArcanumParticles.STAR_SPARK : ArcanumParticles.GLINT, i % 2 == 0 ? FOAM : WATER, 1.1F), true, true, at.x, at.y, at.z, 0, -f.x * 0.3, 1, -f.z * 0.3, 0.08);
		}
	}

	private static void drizzle(SpellContext ctx, State s, Vec3 from, double radius, int n) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		for (int i = 0; i < n; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			double d = Math.sqrt(r.nextDouble()) * radius;
			double x = from.x + Math.cos(a) * d;
			double z = from.z + Math.sin(a) * d;
			level.sendParticles(ParticleTypes.FALLING_WATER, true, true, x, from.y - 0.5 - 6 * r.nextDouble(), z, 2, 0.2, 1, 0.2, 0);
			if (i % 2 == 0) {
				Vec3 floor = under(level, s, new Vec3(x, from.y - 2, z));
				level.sendParticles(ParticleTypes.SPLASH, true, true, floor.x, floor.y + 0.1, floor.z, 3, 0.2, 0.05, 0.2, 0.1);
			}
		}
	}

	/** Il pleut : les ennemis sous elle sont mouillés. */
	private static void soak(SpellContext ctx, State s) {
		AABB below = new AABB(s.at.x - RAIN, s.at.y - 34, s.at.z - RAIN, s.at.x + RAIN, s.at.y, s.at.z + RAIN);
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, below, e -> ctx.canAffect(e) && SpellFx.hostile(ctx, e))) {
			if (Math.hypot(e.getX() - s.at.x, e.getZ() - s.at.z) <= RAIN) {
				ctx.touch(e);
			}
		}
		SpellFx.sound(ctx.level(), s.at.add(0, -HEIGHT + 2, 0), "weather.rain", 0.7F, 0.9F);
	}

	// ---------- Plongeon ----------

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (s.called && s.diveAt < 0 && ctx.activeTicks() >= EARLY) {
			dive(ctx, s, ctx.activeTicks());
		}
	}

	private static void dive(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		s.diveAt = t;
		s.from = s.at;
		Vec3 aim = SpellFx.aimPoint(ctx, 60);
		Vec3 off = new Vec3(aim.x - s.at.x, 0, aim.z - s.at.z);
		if (off.length() > LEAN) {
			off = off.normalize().scale(LEAN);
		}
		s.to = under(level, s, s.at.add(off));
		s.target = ctx.fx().model("whale_target", s.to.add(0, 0.14, 0), disc(PLUNGE * 0.4, 0), 0xFFFFFF, 6F);
		if (s.target != null) {
			s.target.everyTick().interpolation(5).pose(disc(PLUNGE * 0.96, 0.2F));
		}
		Danger.disc(level, s.to, PLUNGE, DIVE, ctx.caster());
		s.whale.gesture(SummonPose.TURN, TIP);
		s.music.finish(level);
	}

	private static void plunge(SpellContext ctx, State s, int v) {
		ServerLevel level = ctx.level();
		Vec3 apex = s.from.add(0, 2.5, 0).lerp(new Vec3(s.to.x, s.from.y + 2.5, s.to.z), 0.45);
		Vec3 way = s.to.subtract(apex);
		if (way.horizontalDistance() > 0.5) {
			float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
			s.yaw += Math.clamp(Mth.wrapDegrees(yaw - s.yaw), -8, 8);
		}
		float down = (float) Math.toDegrees(Math.atan2(-way.y, way.horizontalDistance()));
		if (v <= TIP) {
			s.at = s.from.lerp(apex, ease(v / (double) TIP));
			s.pitch = Mth.lerp(ease((v - 3) / (double) (TIP - 3)), s.pitch, down * 0.75F);
		} else {
			double k = (v - TIP) / (double) (DIVE - TIP);
			s.at = apex.lerp(s.to.add(0, -3, 0), Math.pow(k, 2.1));
			s.pitch = Mth.lerp(0.35F, s.pitch, down);
		}
		if (v == 3) { // avant qu'elle bascule : ils restent en l'air, elle plonge sans eux
			s.whale.ejectPassengers();
			s.riders.forEach(e -> SpellFx.motion(e, new Vec3(0, 0.4, 0)));
		}
		if (v == TIP) {
			s.whale.gesture(SummonPose.DIVE, DIVE - TIP);
			SpellFx.sound(level, s.at, "item.trident.riptide_3", 2F, 0.5F);
		}
		if (v <= DIVE + 3) {
			place(s);
			shade(level, s, 1 - 0.7 * v / DIVE);
		} else {
			s.whale.vanish();
			if (s.shadow != null) {
				s.shadow.close(4);
				s.shadow = null;
			}
		}
		if (s.target != null && v % 4 == 0 && v > 4 && v < DIVE) {
			s.target.pose(disc(PLUNGE * 0.96, 0.2F + v * 0.03F));
		}
		if (v > TIP && v < DIVE) {
			trail(ctx, s, 14, Vec3.directionFromRotation(0, s.yaw));
		}
		if (v < DIVE && v % 2 == 0) { // l'eau du cercle est aspirée vers le centre
			RandomSource r = level.getRandom();
			for (int i = 0; i < 6; i++) {
				double a = r.nextDouble() * Math.PI * 2;
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, FOAM, 1.2F), true, true, s.to.x + Math.cos(a) * PLUNGE, s.to.y + 0.3, s.to.z + Math.sin(a) * PLUNGE, 0, -Math.cos(a), 0.12, -Math.sin(a), 0.35);
			}
		}
		if (v == DIVE) {
			impact(ctx, s);
		}
	}

	private static void impact(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		Vec3 c = s.to;
		float weak = s.wounds >= WOUNDS ? 0.5F : 1;
		if (s.target != null) {
			s.target.close(6);
			s.target = null;
		}
		splash(ctx, c, 8, 15 * weak, 6.5);
		s.pool = ctx.fx().model("whale_pool", c.add(0, 0.16, 0), disc(3, 0), 0xFFFFFF, 6F);
		if (s.pool != null) {
			s.pool.interpolation(9).pose(disc(PLUNGE - 1, 0.5F)).lifetime(44);
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, FOAM, 1F), true, true, c.x, c.y + 0.3, c.z, 0, PLUNGE + 4, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, FOAM, 3F), true, true, c.x, c.y + 1, c.z, 40, 5, 0.6, 5, 0.12);
		ScreenFx.shake(level, c, 60, 2.6F * weak, 24);
		ScreenFx.vignette(level, c, 40, 0.35F, NIGHT, 20);
		SpellFx.ownSound(level, c, "sky_whale.impact", 5F, 0.9F);
		SpellFx.ownSound(level, c, "sky_whale.breach", 4F, 0.7F);
		Ramparts.blast(ctx, c, PLUNGE);
		AABB zone = new AABB(c, c).inflate(PLUNGE, 7, PLUNGE);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone, ctx::canAffect)) {
			double d = Math.hypot(e.getX() - c.x, e.getZ() - c.z);
			if (d > PLUNGE || e.getY() < c.y - 5) {
				continue;
			}
			SpellFx.again(e, s.struck);
			ctx.blast(e, PLUNGE_DAMAGE * weak, PLUNGE_DAMAGE / (PLUNGE_DAMAGE + WAVE_DAMAGE) * weak, d, PLUNGE);
			if (d > 0.5 && !Control.immune(e)) {
				SpellFx.push(e, new Vec3((e.getX() - c.x) / d * 0.35, 0, (e.getZ() - c.z) / d * 0.35));
			}
		}
		BulkEdits.submit(new Bowl(ctx.caster(), BlockPos.containing(c.x, c.y - 0.5, c.z)));
	}

	/** L'anneau d'eau : de 1 à 20 blocs en 14 ticks ; on saute par-dessus. */
	private static void wave(SpellContext ctx, State s, int w) {
		ServerLevel level = ctx.level();
		double r = 1 + (WAVE_REACH - 1) * w / WAVE_TIME;
		double before = w == 0 ? -1 : 1 + (WAVE_REACH - 1) * (w - 1) / WAVE_TIME;
		for (int i = 0; i < PANELS; i++) {
			double a = (i + 0.5) * Math.PI * 2 / PANELS;
			Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
			double far = r + 1.2; // l'image a un tick de retard
			Vec3 at = SpellFx.ground(level, s.to.add(out.scale(far)), 3, 6);
			float wide = (float) (2 * far * Math.tan(Math.PI / PANELS) / 3 * 1.04);
			float high = 1.9F * (1 - 0.55F * w / WAVE_TIME);
			Matrix4f pose = new Matrix4f().rotateY((float) Math.atan2(out.x, out.z)).scale(wide, high, 1.2F);
			if (w == 0) {
				s.wave[i] = ctx.fx().model("whale_wave", at, new Matrix4f(pose).scale(1, 0.2F, 1), 0xFFFFFF, 5F);
				if (s.wave[i] != null) {
					s.wave[i].everyTick().interpolation(1);
				}
			} else if (s.wave[i] != null) {
				s.wave[i].moveTo(at).pose(pose);
				if (w == WAVE_TIME) {
					s.wave[i].close(7);
				}
			}
			if (i % 2 == w % 2) {
				level.sendParticles(ParticleTypes.SPLASH, true, true, at.x, at.y + 0.6, at.z, 5, 0.8, 0.3, 0.8, 0.2);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, FOAM, 1.3F), true, true, at.x, at.y + 1.2, at.z, 2, 0.7, 0.3, 0.7, 0.03);
			}
		}
		if (w == 0) {
			SpellFx.sound(level, s.to, "entity.player.splash.high_speed", 2.5F, 0.5F);
		}
		AABB zone = new AABB(s.to, s.to).inflate(r + 1, 6, r + 1);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone, e -> ctx.canAffect(e) && !s.waved.contains(e))) {
			double d = Math.hypot(e.getX() - s.to.x, e.getZ() - s.to.z);
			if (d > Math.min(WAVE_REACH, r + 0.6) || d < before - 1) {
				continue;
			}
			double floor = SpellFx.ground(level, e.position(), 1, 6).y;
			if (e.getY() > Math.max(floor, s.to.y) + 0.9) {
				continue; // en l'air : la vague passe dessous
			}
			s.waved.add(e);
			SpellFx.again(e, s.struck);
			ctx.damage(e, WAVE_DAMAGE * (s.wounds >= WOUNDS ? 0.5F : 1));
			if (d > 0.5 && !Control.immune(e)) {
				SpellFx.push(e, new Vec3((e.getX() - s.to.x) / d * 0.5, 0.25, (e.getZ() - s.to.z) / d * 0.5));
			}
		}
	}

	/** Cuvette creusée par le choc : 8 blocs de rayon, 3 de creux, 500 blocs au plus. */
	private static final class Bowl implements BulkEdits.Job {
		private static final int R = 8;
		private static final double DEPTH = 3.2;
		private final BulkEdits.Writer writer;
		private final BlockPos center;
		private int i;

		Bowl(ServerPlayer caster, BlockPos center) {
			this.writer = new BulkEdits.Writer(caster).journal();
			this.center = center;
		}

		@Override
		public boolean step(long deadline) {
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			int side = 2 * R + 1;
			for (; i < side * side; i++) {
				if (System.nanoTime() > deadline) {
					return false;
				}
				int x = i % side - R;
				int z = i / side - R;
				double k = 1 - (x * x + z * z) / (double) (R * R);
				if (k <= 0.02 || !writer.allowed(center.getX() + x, center.getZ() + z)) {
					continue;
				}
				int deep = (int) Math.ceil(DEPTH * Math.sqrt(k) - 0.35);
				for (int y = 2; y > -deep; y--) { // d'abord les herbes posées dessus
					m.set(center.getX() + x, center.getY() + y, center.getZ() + z);
					BlockState b = writer.get(m);
					if (!b.isAir() && b.getFluidState().isEmpty() && BulkEdits.Writer.editable(b) && (y <= 0 || b.getCollisionShape(writer.level(), m).isEmpty())) {
						writer.set(m, Blocks.AIR.defaultBlockState());
					}
				}
			}
			return true;
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		if (!s.called) {
			ServerPlayer p = ctx.caster();
			if (reason != EndReason.DIED && !Mana.creative(p) && !Mana.get(p).infinite()) {
				Mana.refund(p, s.refused ? STATS.manaMin() : STATS.manaMin() / 2);
			}
			s.music.stop(ctx.level());
			return;
		}
		if (!s.whale.isRemoved()) {
			s.whale.vanish();
		}
		s.riders.forEach(SkyWhaleSpell::glide);
		s.riders.clear();
		if (s.diveAt < 0 || ctx.activeTicks() < s.diveAt + DIVE) {
			s.music.stop(ctx.level());
		}
	}
}
