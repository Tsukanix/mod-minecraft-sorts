package com.tsukanix.arcanum.spell.impl;

import java.util.HashSet;
import java.util.Set;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Éventail d'acier (docs/FICHES-SORTS.md, n° 5) — TAP, tier 1, attaque.
 *
 * <p>Sept lames s'ouvrent à la main puis partent ensemble, écartées de {@link #SPREAD} degrés. Chacune touche une créature et
 * s'y plante : les sept ne portent que de tout près. Une garde levée de face les arrête toutes et n'encaisse qu'une lame.
 */
public class SteelFanSpell extends Spell {
	private static final SpellStats STATS = SpellStats.tap(9, 24, 36);
	static final int BLADES = 7;
	static final double SPREAD = 7;
	static final double SPEED = 1.5;
	static final float DAMAGE = 2;
	/** Les lames partent à ce tick, et sont au bout de leur portée {@link #FLIGHT} ticks plus tard. */
	private static final int LAUNCH = 3;
	private static final int FLIGHT = 24;
	/** Le sort finit quand toutes les lames sont arrivées, jamais avant ce tick. */
	private static final int END = 22;
	/** Demi-largeur d'une lame, pour toucher. */
	private static final double WIDTH = 0.4;
	/** Les lames quittent la main, puis rejoignent leur vraie trajectoire (celle du regard) sur cette distance. */
	private static final double BLEND = 5;
	/** Longueur du trait, et distance gardée libre devant le lanceur, en blocs. */
	private static final double TRAIL = 6;
	private static final double CLEAR = 3;
	private static final int STEEL = 0xE6ECF5;
	private static final int EDGE = 0x8FB8FF;

	public SteelFanSpell() {
		super(Arcanum.id("steel_fan"));
	}

	@Override
	public CastMode mode() {
		return CastMode.TAP;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Blade {
		FxModel model;
		/** Le trait d'acier derrière la lame : de loin, c'est lui qu'on voit. */
		FxModel trail;
		Vec3 dir;
		double travelled;
		boolean done;
		Quaternionf turn;
		/** Plantée dans une créature : elle la suit. */
		LivingEntity host;
		Vec3 offset;
	}

	private static final class State {
		final Blade[] blades = new Blade[BLADES];
		Vec3 eye;
		Vec3 drop;
		int clinks;
		final Set<LivingEntity> struck = new HashSet<>();
		/** Leur garde a arrêté la première lame : les autres rebondissent. */
		final Set<LivingEntity> guarded = new HashSet<>();
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ctx.keepAlive();
		Vec3 hand = SpellFx.staffTip(ctx.caster());
		for (int i = 0; i < BLADES; i++) {
			Blade b = new Blade();
			b.model = ctx.fx().model("fan_blade", hand, new Matrix4f().scale(0.05F), 0xFFFFFF, 2F);
			if (b.model != null) {
				b.model.everyTick().interpolation(1);
			}
			s.blades[i] = b;
		}
		open(ctx.caster(), s, 0.3);
		SpellFx.ownSound(ctx.level(), hand, "steel_fan.open", 0.8F, 1F);
	}

	private static Vec3 fanned(ServerPlayer p, int i, double degrees) {
		double a = Math.toRadians((i - (BLADES - 1) / 2.0) * degrees);
		return p.getLookAngle().normalize().scale(Math.cos(a)).add(SpellFx.right(p).scale(Math.sin(a)));
	}

	private static Quaternionf turned(Vec3 dir, int i) {
		return ThunderDragonSpell.facing(dir).rotateX(-0.3F).rotateZ((float) Math.toRadians((i - (BLADES - 1) / 2.0) * 11));
	}

	/** L'éventail s'ouvre dans la main, sous le regard. */
	private static void open(ServerPlayer p, State s, double k) {
		Vec3 hand = SpellFx.staffTip(p);
		for (int i = 0; i < BLADES; i++) {
			FxModel m = s.blades[i].model;
			if (m != null) {
				Vec3 dir = fanned(p, i, 20 * k);
				m.moveTo(hand.add(dir.scale(0.3 * k))).pose(new Matrix4f().rotate(turned(dir, i)).scale((float) (0.15 + 0.3 * k)));
			}
		}
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		if (t < LAUNCH) {
			open(ctx.caster(), s, (t + 1.0) / LAUNCH);
			return;
		}
		if (t == LAUNCH) {
			launch(ctx, s);
		}
		boolean flying = false;
		for (int i = 0; i < BLADES; i++) {
			Blade b = s.blades[i];
			if (!b.done) {
				fly(ctx, s, b, i);
				flying |= !b.done;
			} else if (b.host != null && b.model != null) {
				if (b.host.isAlive() && !b.host.isRemoved()) {
					b.model.moveTo(b.host.position().add(b.offset));
				} else {
					b.model.close(2);
				}
			}
		}
		if (t >= END && !flying) {
			ctx.end();
		}
	}

	private static void launch(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		s.eye = p.getEyePosition();
		s.drop = SpellFx.hand(p, 0, 0.5, 0.45).subtract(s.eye);
		for (int i = 0; i < BLADES; i++) {
			s.blades[i].dir = fanned(p, i, SPREAD).normalize();
			s.blades[i].turn = turned(s.blades[i].dir, i);
		}
		Vec3 at = SpellFx.staffTip(p);
		SpellFx.sound(ctx.level(), at, "entity.player.attack.sweep", 0.7F, 1.6F);
		SpellFx.sound(ctx.level(), at, "item.trident.throw", 0.5F, 1.7F);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EDGE, 0.6F), at.x, at.y, at.z, 6, 0.1, 0.05, 0.1, 0.12);
	}

	private static Vec3 shown(State s, Blade b, double travelled) {
		return s.eye.add(b.dir.scale(travelled)).add(s.drop.scale(1 - Math.min(1, travelled / BLEND)));
	}

	/** Il commence à trois blocs du lanceur : rien devant ses yeux. */
	private static void trail(SpellContext ctx, Blade b, Vec3 at) {
		float length = (float) (Math.min(TRAIL, b.travelled - CLEAR) / 3); // le modèle fait trois blocs
		if (length < 0.1F) {
			return;
		}
		float wide = (float) Math.min(2.6, 0.8 + 0.12 * b.travelled); // fin près du lanceur, large au loin
		Matrix4f pose = new Matrix4f().rotate(ThunderDragonSpell.facing(b.dir)).translate(0, 0, -1.5F * length).scale(wide, wide, length);
		if (b.trail == null) {
			b.trail = ctx.fx().model("steel_trace", at, pose, 0xFFFFFF, 10F);
			if (b.trail != null) {
				b.trail.everyTick().interpolation(1);
			}
		} else {
			b.trail.moveTo(at).pose(pose);
		}
	}

	private static void dropTrail(Blade b) {
		if (b.trail != null) {
			b.trail.fade(3, "steel_trace_fade");
			b.trail = null;
		}
	}

	private static void fly(SpellContext ctx, State s, Blade b, int i) {
		ServerLevel level = ctx.level();
		Vec3 from = s.eye.add(b.dir.scale(b.travelled));
		Vec3 to = from.add(b.dir.scale(SPEED));
		if (!level.isLoaded(BlockPos.containing(to))) {
			fade(level, s, b);
			return;
		}
		BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster()));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
		LivingEntity e = SpellFx.firstTouched(ctx, from, end, WIDTH);
		if (e != null) {
			b.done = true;
			dropTrail(b);
			strike(ctx, s, b, e, i);
			return;
		}
		if (wall.getType() != HitResult.Type.MISS) {
			b.done = true;
			dropTrail(b);
			b.travelled += from.distanceTo(end);
			Vec3 at = shown(s, b, b.travelled);
			if (b.model != null) {
				b.model.moveTo(at.subtract(b.dir.scale(0.35))).pose(new Matrix4f().rotate(b.turn).scale(0.8F));
			}
			clink(level, s, at, i);
			Ramparts.blast(ctx, end, 0.3); // une rafale compte pour un seul coup sur un mur levé
			return;
		}
		b.travelled += SPEED;
		Vec3 at = shown(s, b, b.travelled);
		trail(ctx, b, at);
		if (b.model != null) {
			b.model.moveTo(at).pose(new Matrix4f().rotate(b.turn).scale(0.8F));
		}
		if (b.travelled > 3 && (i + ctx.activeTicks()) % 2 == 0) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, EDGE, 0.6F), at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
		}
		if (b.travelled >= SPEED * FLIGHT - 1.0E-6) {
			fade(level, s, b);
		}
	}

	/** Bout de la portée : la lame tombe en poussière. */
	private static void fade(ServerLevel level, State s, Blade b) {
		b.done = true;
		dropTrail(b);
		Vec3 at = shown(s, b, b.travelled);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, STEEL, 0.7F), at.x, at.y, at.z, 5, 0.15, 0.1, 0.15, 0.02);
		if (b.model != null) {
			b.model.close(4);
		}
	}

	private static void strike(SpellContext ctx, State s, Blade b, LivingEntity e, int i) {
		ServerLevel level = ctx.level();
		double reach = Math.max(0.2, e.getBoundingBox().getCenter().subtract(s.eye).dot(b.dir) - e.getBbWidth() * 0.4);
		Vec3 at = shown(s, b, reach);
		if (s.guarded.contains(e) || Defense.guards(e, s.eye) && !s.guarded.add(e)) {
			// La garde a déjà pris la première lame : celle-ci ricoche.
			if (b.model != null) {
				b.model.close(2);
			}
			clink(level, s, at, i);
			return;
		}
		SpellFx.again(e, s.struck);
		ctx.damage(e, DAMAGE);
		clink(level, s, at, i);
		if (b.model != null) {
			b.host = e;
			b.offset = at.subtract(b.dir.scale(0.2)).subtract(e.position());
			b.model.moveTo(at.subtract(b.dir.scale(0.2))).pose(new Matrix4f().rotate(b.turn).scale(0.6F));
		}
	}

	/** Sept tintements un peu différents ; le moteur du jeu ne sait pas les décaler de moins d'un tick. */
	private static void clink(ServerLevel level, State s, Vec3 at, int i) {
		if (s.clinks++ < 4) {
			SpellFx.ownSound(level, at, "steel_fan.clink", 0.5F, 0.86F + i * 0.06F);
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, STEEL, 1.1F), true, true, at.x, at.y, at.z, 4, 0.04, 0.04, 0.04, 0.16);
	}
}
