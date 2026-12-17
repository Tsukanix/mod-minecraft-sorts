package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.BlackHoleDisc;
import com.tsukanix.arcanum.fx.BlockDebris;
import com.tsukanix.arcanum.fx.Lightning;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.EntityHold;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Singularité (vague 7, demande de Tsukanix : « un deuxième trou noir, mais plus large ») — CHANNEL.
 *
 * <p>Un trou noir s'ouvre {@link #HOVER} blocs au-dessus du point visé : un disque noir cerclé de deux anneaux de lumière,
 * toujours tourné vers chaque joueur ({@link BlackHoleDisc} ; inspiration : docs/inspiration/trou-noir-anneau.png).
 * Tant qu'on maintient, il grandit et engloutit tout :
 * <ul>
 * <li>les créatures et les objets jusqu'à {@link #PULL_RADIUS} blocs sont attirés ; les créatures avalées restent au
 * cœur et souffrent, les objets avalés disparaissent ;</li>
 * <li>tous les blocs d'une sphère qui s'élargit jusqu'à {@link #BLOCK_RADIUS} (2 fois la Gueule du vide) sont arrachés,
 * du centre vers l'extérieur, et montent en spirale vers lui. Seuls les blocs protégés résistent (bedrock, obsidienne,
 * coffres…, voir SpellWorldEdits), et les blocs juste sous les pieds du lanceur sont épargnés.</li>
 * </ul>
 * Contrairement à la Gueule du vide, <b>rien ne ressort</b> : les blocs sont détruits (des milliers d'objets au sol
 * feraient ramer le jeu). Au relâchement, il s'effondre : éclat de lumière, onde de choc, et les créatures avalées
 * sont projetées.
 *
 * <p>Vague 12 (demande de Tsukanix) : <b>deux fois plus gros</b> (disque, aspiration, sphère de blocs, onde de choc), et on
 * <b>vise</b> comme la Gueule du vide : une sphère suit le regard à {@link #AIM_RANGE} blocs tant qu'on maintient, le trou
 * s'ouvre au relâchement et vit {@link #DURATION} ticks. Les créatures tournoient autour en souffrant, puis sont projetées
 * très haut à l'effondrement.
 */
public class SingularitySpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(80, 80, 20, 10, 300, 30);
	static final double AIM_RANGE = 30;
	/** Durée de vie du trou noir après le relâchement. */
	static final int DURATION = 300;
	/** Hauteur du trou noir au-dessus du sol visé. */
	static final double HOVER = 16.0;
	static final double PULL_RADIUS = 52;
	static final double SWALLOW_RADIUS = 4.8;
	/** Rayon final de la sphère de capture, atteint en {@link #GROW_TICKS}. */
	static final int BLOCK_RADIUS = 32;
	static final int GROW_TICKS = 220;
	/** Blocs arrachés par tick au plus (budget #29 : 256 / joueur / tick) et positions examinées au plus. */
	static final int CAPTURE_PER_TICK = 200;
	static final int SCAN_PER_TICK = 8000;
	static final double ORBIT_SPEED = 0.9;
	static final int MAX_ORBITERS = 64;
	static final double LAUNCH_UP = 3.4;
	static final double LAUNCH_OUT = 1.4;
	static final float CAPTURE_MAX_HARDNESS = 60F;
	private static final List<BlockPos> SHELLS = VoidMawSpell.shells(BLOCK_RADIUS);
	/** Rayon du disque noir : au départ et à pleine force. */
	static final float DISC_MIN = 2.4F;
	static final float DISC_MAX = 9.0F;
	static final int MAX_SWALLOWED_ENTITIES = 64;
	static final float HOLD_DAMAGE = 2;
	static final double COLLAPSE_RADIUS = 44;
	static final float COLLAPSE_DAMAGE = 12;
	/** Les blocs à moins de ce rayon des pieds du lanceur ne sont pas arrachés (il ne tombe pas dans son propre trou). */
	static final double CASTER_SAFE_RADIUS = 4;
	/** Plan du disque d'accrétion : incliné de 20° sur l'horizontale. */
	private static final Vec3 DISK_U = new Vec3(1, 0, 0);
	private static final Vec3 DISK_V = new Vec3(0, Math.sin(Math.toRadians(20)), Math.cos(Math.toRadians(20)));

	public SingularitySpell() {
		super(Arcanum.id("singularity"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHANNEL;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Hole {
		Vec3 center;
		BlackHoleDisc disc;
		/** Tick (activeTicks) de l'ouverture ; -1 tant qu'on vise. */
		int openedAt = -1;
		final List<LivingEntity> orbiters = new ArrayList<>();
		/** Prochain décalage de {@link #SHELLS} à examiner. */
		int cursor;
		int devoured;
	}

	@Override
	public void onPress(SpellContext ctx) {
		Hole hole = new Hole();
		hole.center = aim(ctx.caster());
		ctx.setState(hole);
	}

	/** Centre visé : à {@link #AIM_RANGE} blocs ; si le regard touche le sol, le trou flotte {@link #HOVER} blocs au-dessus. */
	private static Vec3 aim(ServerPlayer caster) {
		Vec3 eye = caster.getEyePosition();
		Vec3 far = eye.add(caster.getLookAngle().normalize().scale(AIM_RANGE));
		BlockHitResult hit = caster.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
		return hit.getType() == HitResult.Type.MISS ? far : hit.getLocation().add(0, HOVER, 0);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Hole hole = ctx.state();
		ServerLevel level = ctx.level();
		hole.center = aim(ctx.caster());
		hole.openedAt = ctx.activeTicks();
		ctx.keepAlive();
		hole.disc = ctx.fx().blackHole(hole.center, DISC_MIN, ctx.color());
		SpellFx.sound(level, hole.center, "block.respawn_anchor.deplete", 3.0F, 0.4F);
		SpellFx.sound(level, hole.center, "entity.warden.sonic_boom", 2.0F, 0.3F);
		ScreenFx.flash(level, hole.center, PULL_RADIUS * 2, 0.35F, 0x1A0630);
	}

	@Override
	public void onTick(SpellContext ctx) {
		Hole hole = ctx.state();
		if (hole == null) {
			ctx.end();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (hole.openedAt < 0) {
			// Visée : la sphère suit le regard ; rien ne se passe avant le relâchement.
			hole.center = aim(caster);
			Orbits.preview(level, hole.center, DISC_MIN * (0.8 + 0.5 * ctx.charge()), ctx.color(), ctx.charge(), ctx.activeTicks());
			return;
		}
		int ticks = ctx.activeTicks() - hole.openedAt;
		if (ticks >= DURATION) {
			ctx.end();
			return;
		}
		RandomSource random = level.getRandom();
		Vec3 c = hole.center;
		float t = Math.min(1F, ticks / (float) GROW_TICKS);
		float discRadius = DISC_MIN + (DISC_MAX - DISC_MIN) * t;
		if (hole.disc != null && !hole.disc.isRemoved()) {
			hole.disc.setRadius(discRadius);
		}

		stage(ctx, level, random, c, ticks, t, discRadius);
		pull(ctx, level, caster, hole, c, ticks, t, discRadius);
		devourBlocks(ctx, level, caster, random, hole, c, ticks);
	}

	/** Disque d'accrétion, traînées, éclairs, obscurité et grondement. Environ 120 particules par tick. */
	private static void stage(SpellContext ctx, ServerLevel level, RandomSource random, Vec3 c, int ticks, float t, float discRadius) {
		var wisp = ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 1.4F);
		var pale = ArcanumParticles.of(ArcanumParticles.VOID_WISP, 0xF0E6FF, 1.1F);
		double inner = discRadius * 1.3;
		double outer = discRadius * 3.2;
		for (int i = 0; i < 28; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = inner + (outer - inner) * random.nextDouble();
			Vec3 radial = DISK_U.scale(Math.cos(a)).add(DISK_V.scale(Math.sin(a)));
			Vec3 tangent = DISK_U.scale(-Math.sin(a)).add(DISK_V.scale(Math.cos(a)));
			Vec3 p = c.add(radial.scale(r));
			Vec3 v = tangent.scale(0.55 + 0.25 * t).add(radial.scale(-0.12));
			level.sendParticles(i % 3 == 0 ? pale : wisp, true, true, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1.0);
		}
		// Lueurs qui tombent en spirale vers l'horizon.
		for (int i = 0; i < 8; i++) {
			Vec3 dir = randomUnit(random);
			Vec3 p = c.add(dir.scale(outer * (1.0 + random.nextDouble())));
			Vec3 v = c.subtract(p).scale(0.08).add(dir.cross(new Vec3(0, 1, 0)).scale(0.25));
			level.sendParticles(SoftParticles.END_ROD, true, true, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1.0);
		}
		level.sendParticles(SoftParticles.SQUID_INK, c.x, c.y, c.z, 6, discRadius * 0.4, discRadius * 0.4, discRadius * 0.4, 0.0);
		// Éclairs autour de l'horizon, et de temps en temps un grand arc jusqu'au sol arraché.
		if (ticks % 2 == 0) {
			Lightning.arc(level, c.add(randomUnit(random).scale(discRadius * 1.1)), c.add(randomUnit(random).scale(discRadius * 2.4)),
				random.nextBoolean() ? ctx.color() : 0xF0E4FF, 1.2F + t);
		}
		if (ticks % 12 == 6 && t > 0.25F) {
			Vec3 to = c.add(randomUnit(random).multiply(1, 0, 1).normalize().scale(BLOCK_RADIUS * t)).add(0, -HOVER, 0);
			Lightning.arc(level, c, to, 0xF4EEFF, 2.2F);
			SpellFx.sound(level, to, "entity.lightning_bolt.impact", 0.8F, 1.3F);
		}
		if (ticks % 10 == 1) {
			ScreenFx.vignette(level, c, PULL_RADIUS * 2, 0.85F * Math.max(0.3F, t), 0x14041F, 14);
		}
		if (ticks % 20 == 1) {
			ScreenFx.shake(level, c, PULL_RADIUS * 1.5, 0.3F + 0.6F * t, 20);
		}
		if (ticks % 40 == 1) {
			SpellFx.sound(level, c, "block.portal.ambient", 2.0F, 0.35F);
			SpellFx.sound(level, c, "block.beacon.ambient", 2.0F, 0.5F);
		}
	}

	/** Attire créatures et objets ; les créatures se mettent en orbite et souffrent, les objets avalés disparaissent. */
	private static void pull(SpellContext ctx, ServerLevel level, ServerPlayer caster, Hole hole, Vec3 c, int ticks, float t,
			float discRadius) {
		double orbitRadius = discRadius * 2.0 + 2.0;
		for (Entity e : level.getEntities(caster, new AABB(c, c).inflate(PULL_RADIUS),
				e -> (e instanceof LivingEntity || e instanceof ItemEntity) && ctx.canAffect(e) && !hole.orbiters.contains(e))) {
			Vec3 to = c.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
			double dist = to.length();
			if (dist > PULL_RADIUS) {
				continue;
			}
			if (e instanceof LivingEntity living && dist < orbitRadius + 2.0) {
				if (hole.orbiters.size() < MAX_ORBITERS) {
					hole.orbiters.add(living);
				}
				continue;
			}
			if (e instanceof ItemEntity && dist < SWALLOW_RADIUS) {
				e.discard();
				continue;
			}
			double strength = (0.06 + 0.32 * (1 - dist / PULL_RADIUS)) * (0.3 + 0.7 * t);
			SpellFx.push(e, to.normalize().scale(strength));
		}
		for (LivingEntity e : hole.orbiters) {
			if (!e.isAlive()) {
				continue;
			}
			Orbits.orbit(e, c, orbitRadius, ORBIT_SPEED, ticks);
			if (ticks % 20 == 0) {
				ctx.damage(e, HOLD_DAMAGE);
			}
		}
	}

	/** Tous les blocs de la sphère qui grandit, du centre vers l'extérieur ; une partie s'envole en spirale vers le trou. */
	private static void devourBlocks(SpellContext ctx, ServerLevel level, ServerPlayer caster, RandomSource random, Hole hole, Vec3 c,
			int ticks) {
		double reach = 3.0 + (BLOCK_RADIUS - 3.0) * Math.min(1.0, ticks / (double) GROW_TICKS);
		BlockPos center = BlockPos.containing(c);
		Vec3 feet = caster.position();
		int done = 0;
		int scanned = 0;
		while (hole.cursor < SHELLS.size() && done < CAPTURE_PER_TICK && scanned < SCAN_PER_TICK) {
			BlockPos offset = SHELLS.get(hole.cursor);
			if (offset.distSqr(BlockPos.ZERO) > reach * reach) {
				break; // la suite attend que le trou grandisse
			}
			hole.cursor++;
			scanned++;
			BlockPos p = center.offset(offset);
			if (Vec3.atCenterOf(p).distanceToSqr(feet) < CASTER_SAFE_RADIUS * CASTER_SAFE_RADIUS) {
				continue;
			}
			BlockState state = level.getBlockState(p);
			if (state.isAir() || ctx.edits().take(p, CAPTURE_MAX_HARDNESS) == null) {
				continue;
			}
			done++;
			hole.devoured++;
			if (!state.getFluidState().isEmpty()) {
				continue;
			}
			if (random.nextInt(3) == 0) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
					3, 0.3, 0.3, 0.3, 0.05);
			}
			if (random.nextInt(2) == 0) {
				BlockDebris debris = ctx.fx().debrisTo(state, Vec3.atCenterOf(p), c, 18 + random.nextInt(12), 0.9F);
				if (debris != null) {
					debris.shrink().swirl(300F + random.nextFloat() * 240F);
				}
			}
		}
		if (done > 0 && ticks % 5 == 0) {
			SpellFx.sound(level, c, "block.sculk.break", 1.5F, 0.4F);
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		Hole hole = ctx.state();
		if (hole == null || hole.openedAt < 0) {
			return; // annulé pendant la visée : rien ne s'est ouvert
		}
		ctx.setState(null);
		ServerLevel level = ctx.level();
		RandomSource random = level.getRandom();
		Vec3 c = hole.center;

		// Effondrement : les créatures en orbite sont projetées très haut, l'onde de choc frappe et repousse tout autour.
		for (LivingEntity e : hole.orbiters) {
			if (e.isAlive()) {
				ctx.damage(e, COLLAPSE_DAMAGE);
				Orbits.launch(e, c, random, LAUNCH_UP, LAUNCH_OUT);
			}
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(COLLAPSE_RADIUS),
				e -> ctx.canAffect(e) && !hole.orbiters.contains(e) && e.distanceToSqr(c) <= COLLAPSE_RADIUS * COLLAPSE_RADIUS)) {
			double falloff = 1.0 - Math.sqrt(e.distanceToSqr(c)) / COLLAPSE_RADIUS;
			ctx.damage(e, (float) (COLLAPSE_DAMAGE * Math.max(0.3, falloff)));
			Vec3 out = e.position().subtract(c);
			out = out.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : out.normalize();
			SpellFx.push(e, out.scale(0.6 + 1.8 * falloff).add(0, 0.4, 0));
		}

		level.sendParticles(SoftParticles.EXPLOSION_EMITTER, c.x, c.y, c.z, 3, 1.0, 1.0, 1.0, 0.0);
		SpellStage.far(level, SoftParticles.END_ROD, c, 140, 2.0, 0.9);
		SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 1.8F), c, 90, 3.0, 0.7);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, 0xF0E4FF, 1F), c.x, c.y, c.z, 0, COLLAPSE_RADIUS * 2, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), c.x, c.y - HOVER + 0.3, c.z, 0,
			COLLAPSE_RADIUS * 2.5, 0, 0, 1);
		for (int i = 0; i < 6; i++) {
			Lightning.arc(level, c, c.add(randomUnit(random).scale(COLLAPSE_RADIUS * 0.6)), i % 2 == 0 ? 0xF4EEFF : ctx.color(), 2.4F);
		}
		ScreenFx.flash(level, c, COLLAPSE_RADIUS * 3, 0.8F, 0xF0E4FF);
		ScreenFx.shake(level, c, COLLAPSE_RADIUS * 3, 1.8F, 25);
		SpellFx.sound(level, c, "entity.warden.sonic_boom", 4.0F, 0.5F);
		SpellFx.sound(level, c, "entity.generic.explode", 4.0F, 0.6F);
		SpellFx.sound(level, c, "block.beacon.deactivate", 3.0F, 0.5F);
		Arcanum.LOGGER.debug("Singularité : {} blocs engloutis", hole.devoured);
	}

	private static Vec3 randomUnit(RandomSource random) {
		Vec3 v = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
		return v.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : v.normalize();
	}
}
