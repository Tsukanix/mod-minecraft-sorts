package com.tsukanix.arcanum.spell.impl;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Tir écarlate (docs/DESIGN-SORTS.md §7.3, n° 17) — TAP. Inspiré de « Vermilion ».
 * Chaque appui tire un petit éclat rouge très rapide (vitesse 3, sans gravité, portée 48) : 4,5 dégâts, aucun bloc touché.
 * L'éclat est à tête chercheuse : il vire vers la créature visible la plus proche de sa ligne de tir.
 * Rafales de 3 tirs au plus, au moins 3 ticks entre deux tirs (cooldown du sort) ; après le 3e tir, pause de 20 ticks
 * (le sort reste actif pendant la pause, un anneau rouge se recharge autour du lanceur).
 *
 * <p>Les éclats volent hors du sort ({@link #BOLTS}, tick serveur) : le sort se termine tout de suite après le tir,
 * sinon le moteur refuserait l'appui suivant tant que l'éclat vole (un seul sort actif par joueur).
 */
public class ScarletShotSpell extends Spell {
	private static final SpellStats STATS = SpellStats.tap(3, 3, 48);
	static final double SPEED = 3.0;
	static final int MAX_FLIGHT_TICKS = (int) Math.ceil(48 / SPEED);
	static final float DAMAGE = 4.5F;
	/** Tête chercheuse : portée et demi-angle de recherche, virage maximal par tick. */
	static final double SEEK_RANGE = 48;
	static final double SEEK_COS = Math.cos(Math.toRadians(40));
	static final double TURN = Math.toRadians(30);
	/** La traîne s'arrête à cette distance du tireur : rien devant ses yeux. */
	private static final double CLEAR = 3;
	static final int BURST = 3;
	static final int BURST_PAUSE = 20;

	/** Éclats en vol, tous lanceurs confondus. */
	private static final List<Bolt> BOLTS = new ArrayList<>();
	/** Rafale en cours, par joueur. */
	private static final Map<UUID, Burst> BURSTS = new HashMap<>();

	static {
		ServerTickEvents.END_SERVER_TICK.register(ScarletShotSpell::tickBolts);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BOLTS.clear();
			BURSTS.clear();
		});
	}

	public ScarletShotSpell() {
		super(Arcanum.id("scarlet_shot"));
	}

	@Override
	public CastMode mode() {
		return CastMode.TAP;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Burst {
		int shots;
		long lastShot;
	}

	private static final class Bolt {
		SpellContext ctx;
		Vec3 start;
		Vec3 pos;
		Vec3 vel;
		int age;
		LivingEntity target;
		double flown;
		/** Ses propres effets : le sort est fini depuis longtemps quand l'éclat arrive. */
		FxScope fx;
		FxModel model;
	}

	/** L'éclat, la pointe à l'origine, sa traîne derrière : elle ne dépasse jamais le chemin parcouru. */
	private static Matrix4f shard(Vec3 dir, double flown) {
		float length = (float) Math.clamp(flown / 3, 0.05, 1.5); // le modèle fait trois blocs
		return new Matrix4f().rotate(ThunderDragonSpell.facing(dir)).translate(0, 0, -1.5F * length).scale(1.3F, 1.3F, length);
	}

	/** Pause après une rafale complète. */
	private static final class Reload {
		int ticks;
		MagicCircle ring;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		long now = level.getGameTime();
		Burst burst = BURSTS.computeIfAbsent(caster.getUUID(), k -> new Burst());
		if (now - burst.lastShot > BURST_PAUSE) {
			burst.shots = 0; // le joueur a fait une pause de lui-même : nouvelle rafale
		}
		burst.shots++;
		burst.lastShot = now;
		fire(ctx);

		// Le cercle de lancement au sol n'a pas le temps de se voir : on le referme tout de suite.
		MagicCircle ground = ctx.castCircle();
		if (ground != null) {
			ground.flash().close(4);
		}
		if (burst.shots >= BURST) {
			burst.shots = 0;
			if (Colosseum.fights(caster)) {
				return; // au Colisée, la recharge du bâton remplace cette pause
			}
			Reload reload = new Reload();
			reload.ring = ctx.fx().groundCircle(caster.position().add(0, 0.08, 0), 1.2F, ctx.color());
			ctx.setState(reload);
			ctx.keepAlive();
		}
	}

	@Override
	public boolean canContinue(ServerPlayer caster) {
		Burst burst = BURSTS.get(caster.getUUID());
		return burst != null && burst.shots > 0;
	}

	@Override
	public void onTick(SpellContext ctx) {
		Reload reload = ctx.state();
		if (reload == null) {
			ctx.end();
			return;
		}
		reload.ticks++;
		float k = Math.min(1F, reload.ticks / (float) BURST_PAUSE);
		if (reload.ring != null && !reload.ring.isRemoved()) {
			reload.ring.moveTo(ctx.caster().position().add(0, 0.08, 0)).setCharge(k);
		}
		if (reload.ticks >= BURST_PAUSE) {
			SpellFx.sound(ctx.level(), ctx.caster().position(), "block.note_block.hat", 0.6F, 1.8F); // prêt
			ctx.end();
		}
	}

	private void fire(SpellContext ctx) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Bolt bolt = new Bolt();
		bolt.ctx = ctx;
		bolt.pos = SpellFx.staffTip(caster);
		bolt.start = bolt.pos;
		bolt.vel = caster.getLookAngle().normalize().scale(SPEED);
		bolt.fx = new FxScope(level, caster.getUUID()).setDefaultStyle("scarlet_shot");
		bolt.model = bolt.fx.model("scarlet_bolt", bolt.pos, shard(bolt.vel, 0), 0xFFFFFF, 5F);
		if (bolt.model != null) {
			bolt.model.everyTick().interpolation(1);
		}
		BOLTS.add(bolt);

		SpellFx.sound(level, bolt.pos, "entity.blaze.shoot", 0.5F, 1.9F);
		SpellFx.sound(level, bolt.pos, "block.amethyst_block.chime", 0.8F, 0.6F);
		// Petit cercle rouge face au tir, qui éclate au départ de l'éclat.
		MagicCircle muzzle = ctx.fx().circle("scarlet_shot", bolt.pos, bolt.vel, 0.55F, ctx.color());
		if (muzzle != null) {
			muzzle.flash().setSpin(30F).close(5);
		}
		ParticleShapes.cone(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFF7A88, 0.35F), bolt.pos, bolt.vel, 1.2, 15, 8, 0.2);
	}

	private static void tickBolts(MinecraftServer server) {
		Iterator<Bolt> it = BOLTS.iterator();
		while (it.hasNext()) {
			Bolt b = it.next();
			try {
				if (tickBolt(b)) {
					it.remove();
					b.fx.close();
				}
			} catch (RuntimeException e) {
				Arcanum.LOGGER.error("Tir écarlate : exception pendant le vol, éclat retiré", e);
				it.remove();
				b.fx.close();
			}
		}
	}

	/** Tête chercheuse : garde sa cible tant qu'elle est valable, sinon en cherche une devant lui, et vire vers elle. */
	private static void steer(Bolt b, ServerLevel level) {
		Vec3 dir = b.vel.normalize();
		if (b.target == null || !b.ctx.canAffect(b.target)) {
			b.target = null;
			double best = SEEK_COS;
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
					new AABB(b.pos, b.pos).inflate(SEEK_RANGE), b.ctx::canAffect)) {
				Vec3 to = e.getBoundingBox().getCenter().subtract(b.pos);
				double dist = to.length();
				double cos = dist < 1.0E-3 ? 1 : to.dot(dir) / dist;
				if (dist <= SEEK_RANGE && cos > best && level.clip(new ClipContext(b.pos, b.pos.add(to), ClipContext.Block.COLLIDER,
						ClipContext.Fluid.NONE, b.ctx.caster())).getType() == HitResult.Type.MISS) {
					best = cos;
					b.target = e;
				}
			}
		}
		if (b.target == null) {
			return;
		}
		Vec3 to = b.target.getBoundingBox().getCenter().subtract(b.pos);
		if (to.lengthSqr() < 1.0E-4) {
			return;
		}
		Vec3 want = to.normalize();
		double angle = Math.acos(Math.clamp(dir.dot(want), -1.0, 1.0));
		Vec3 turned = angle <= TURN ? want : dir.lerp(want, TURN / angle).normalize();
		b.vel = turned.scale(Math.min(SPEED, Math.max(0.5, to.length()))); // ne dépasse pas sa cible
	}

	/** @return true si l'éclat a fini sa course. */
	private static boolean tickBolt(Bolt b) {
		SpellContext ctx = b.ctx;
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (caster.isRemoved() || caster.level() != level) {
			return true;
		}
		steer(b, level);
		Vec3 next = b.pos.add(b.vel);
		if (!level.isLoaded(BlockPos.containing(next))) {
			return true;
		}
		BlockHitResult blockHit = level.clip(new ClipContext(b.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
		Vec3 end = blockHit.getType() == HitResult.Type.MISS ? next : blockHit.getLocation();
		LivingEntity target = SpellFx.firstEntityOnLine(ctx, b.pos, end, 0.3);

		b.flown += b.pos.distanceTo(end);
		if (b.model != null) {
			b.model.moveTo(end).pose(shard(b.vel, b.flown));
		}
		if (b.age > 0) { // quelques étincelles dans le sillage, pas devant les yeux du tireur
			for (int i = 0; i < 3; i++) {
				Vec3 p = b.pos.lerp(end, i / 3.0);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFF7A88, 0.5F), true, true, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.01);
			}
		}

		if (target != null) {
			Vec3 at = target.getBoundingBox().getCenter();
			ctx.damage(target, DAMAGE);
			target.damageCooldownTime = 0; // une rafale de 3 éclats doit toucher 3 fois
			impact(b, at, true);
			return true;
		}
		if (blockHit.getType() != HitResult.Type.MISS) {
			impact(b, end, false);
			return true;
		}
		b.pos = next;
		return ++b.age > MAX_FLIGHT_TICKS;
	}

	private static void impact(Bolt b, Vec3 at, boolean entity) {
		SpellContext ctx = b.ctx;
		ServerLevel level = ctx.level();
		if (b.model != null) {
			// Il s'enfonce, et sa traîne reste un instant : le vol dure trois ou quatre ticks, sans elle on ne voit pas d'où vient le tir.
			// Elle va jusqu'au tireur, sauf les premiers blocs, et s'élargit avec la distance : une ligne rouge à soixante blocs.
			Vec3 path = at.subtract(b.start);
			float trail = (float) Math.max(0.3, (path.length() - CLEAR) / 3);
			float wide = Math.min(4.5F, 1.3F + 0.8F * trail);
			b.model.moveTo(at).pose(new Matrix4f().rotate(ThunderDragonSpell.facing(path.lengthSqr() < 0.01 ? b.vel : path)).translate(0, 0, -1.5F * trail).scale(wide, wide, trail))
				.fade(6, "scarlet_trace");
		}
		// Le sceau du tir claque sur la cible, face à lui.
		MagicCircle seal = b.fx.circle(at.subtract(b.vel.normalize().scale(0.45)), b.vel, 1.1F, ctx.color());
		if (seal != null) {
			seal.setSpin(20F).close(9);
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFFFFF, 3F), true, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFF5468, 0.9F), true, true, at.x, at.y, at.z, 10, 0.1, 0.1, 0.1, 0.25);
		level.sendParticles(SoftParticles.CRIT, true, true, at.x, at.y, at.z, entity ? 8 : 4, 0.1, 0.1, 0.1, 0.3);
		SpellFx.sound(level, at, entity ? "entity.arrow.hit_player" : "block.amethyst_block.hit", 0.6F, 1.6F);
	}
}
