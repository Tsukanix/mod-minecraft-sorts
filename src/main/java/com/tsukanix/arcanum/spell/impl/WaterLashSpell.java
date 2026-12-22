package com.tsukanix.arcanum.spell.impl;

import java.util.HashSet;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Fouet d'eau (docs/FICHES-SORTS.md, n° 4) — TAP, tier 1, attaque.
 *
 * <p>Deux coups dans un arc de 110° et 8 blocs : l'aller ({@link #FORTH}) mouille, le retour ({@link #BACK}) claque et ramène
 * vers le lanceur. Éteint le feu des alliés dans l'arc. Un pas en arrière entre les deux suffit à éviter le second.
 */
public class WaterLashSpell extends Spell {
	private static final SpellStats STATS = SpellStats.tap(5, 12, 8);
	static final float DAMAGE = 5;
	static final int FORTH = 4;
	static final int BACK = 9;
	private static final int END = 12;
	private static final double HALF_ARC = 55;
	/** Hauteur touchée au-dessus et au-dessous du plan du fouet, en plus de la moitié de la cible. */
	private static final double THICK = 1.2;
	/** Vitesse d'un recul de 1,2 bloc au sol. */
	private static final double PULL = 0.4;
	private static final double SIDE = 0.15;
	private static final int SEGMENTS = 12;
	private static final int BLUE = 0x3FA9F5;
	private static final int PALE = 0xBDEBFF;
	/** Angle de la main (degrés, droite positive) et longueur du fouet, tick par tick. */
	private static final double[] ANGLE = { 55, 95, 118, 100, 15, -62, -88, -96, -78, -2, 66, 84, 88 };
	private static final double[] LENGTH = { 1.5, 3, 4.5, 6, 8, 8, 6.5, 6, 7, 8, 8, 6, 3 };

	public WaterLashSpell() {
		super(Arcanum.id("water_lash"));
	}

	@Override
	public CastMode mode() {
		return CastMode.TAP;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		final FxModel[] ribbon = new FxModel[SEGMENTS];
		FxModel tip;
		final Set<LivingEntity> struck = new HashSet<>();
		/** Taches d'eau au sol : elles durent une seconde, plus longtemps que le sort. */
		FxScope stains;
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ctx.keepAlive();
		s.stains = new FxScope(ctx.level(), ctx.caster().getUUID());
		Vec3 hand = SpellFx.staffTip(ctx.caster());
		for (int i = 0; i < SEGMENTS; i++) {
			s.ribbon[i] = ready(ctx.fx().model("lash_seg", hand, new Matrix4f().scale(0.05F), 0xFFFFFF, 2F));
		}
		s.tip = ready(ctx.fx().model("lash_tip", hand, new Matrix4f().scale(0.05F), 0xFFFFFF, 2F));
		draw(ctx.caster(), s, 0);
		SpellFx.ownSound(ctx.level(), hand, "water_lash.swing", 0.8F, 1F);
	}

	private static FxModel ready(FxModel m) {
		return m == null ? null : m.everyTick().interpolation(1);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		if (t == FORTH || t == BACK) {
			lash(ctx, s, t == BACK);
		}
		if (t == BACK - 1) {
			SpellFx.ownSound(ctx.level(), SpellFx.staffTip(ctx.caster()), "water_lash.swing", 0.8F, 1.25F);
		}
		draw(ctx.caster(), s, t);
		spray(ctx, t);
		if (t >= END) {
			ctx.end();
		}
	}

	// ---------- Les coups ----------

	private static void lash(SpellContext ctx, State s, boolean back) {
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		Vec3 eye = p.getEyePosition();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye).inflate(STATS.range() + 1), e -> e != p && reached(p, eye, e))) {
			if (!ctx.canAffect(e)) {
				if (e instanceof Player && e.isOnFire() && !e.isSpectator() && !p.canHarmPlayer((Player) e)) {
					e.clearFire();
					SpellFx.sound(level, e.position(), "block.fire.extinguish", 0.6F, 1.3F);
				}
				continue;
			}
			SpellFx.again(e, s.struck);
			if (!ctx.damage(e, DAMAGE)) {
				continue;
			}
			double hold = Math.max(0, 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			Vec3 way = back ? p.position().subtract(e.position()).multiply(1, 0, 1).normalize().scale(PULL) : SpellFx.right(p).scale(-SIDE);
			SpellFx.motion(e, way.scale(hold).add(0, Math.min(0.05, e.getDeltaMovement().y), 0));
			Vec3 at = e.getBoundingBox().getCenter();
			level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 12, 0.3, 0.4, 0.3, 0.1);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, PALE, 0.8F), at.x, at.y, at.z, 5, 0.15, 0.2, 0.15, 0.15);
			SpellFx.sound(level, at, "entity.player.splash", 0.5F, back ? 1.3F : 1.6F);
		}
		if (back) {
			Vec3 at = point(p, 0, STATS.range());
			SpellFx.ownSound(level, at, "water_lash.crack", 1F, 1F);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFFFFF, 0.9F), at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.25);
		}
		Ramparts.blast(ctx, eye.add(p.getLookAngle().normalize().scale(4)), 4);
		stain(level, p, s);
	}

	/** Dans l'arc, à portée, à hauteur du fouet, et sans mur entre les deux. */
	private static boolean reached(ServerPlayer p, Vec3 eye, LivingEntity e) {
		AABB box = e.getBoundingBox();
		if (Math.sqrt(box.distanceToSqr(eye)) > STATS.range()) {
			return false;
		}
		Vec3 to = box.getCenter().subtract(eye);
		double ahead = to.dot(p.getLookAngle().normalize());
		double aside = to.dot(SpellFx.right(p));
		double above = to.dot(SpellFx.up(p));
		boolean close = to.horizontalDistance() < 1 && ahead > -0.2;
		if (!close && (Math.abs(Math.toDegrees(Math.atan2(aside, ahead))) > HALF_ARC || Math.abs(above) > THICK + e.getBbHeight() / 2)) {
			return false;
		}
		return p.level().clip(new ClipContext(eye, box.getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	// ---------- Le ruban ----------

	private static double at(double[] table, double t) {
		double c = Math.clamp(t, 0, table.length - 1);
		int i = Math.min((int) c, table.length - 2);
		return table[i] + (table[i + 1] - table[i]) * (c - i);
	}

	/** Point à {@code r} blocs, dans la direction {@code degrees} du plan du fouet, sous la ligne du regard. */
	private static Vec3 point(ServerPlayer p, double degrees, double r) {
		double a = Math.toRadians(degrees);
		return p.getEyePosition().add(p.getLookAngle().normalize().scale(Math.cos(a) * r)).add(SpellFx.right(p).scale(Math.sin(a) * r))
			.add(SpellFx.up(p).scale(-0.55));
	}

	/** Le bout suit la main avec du retard : c'est ce qui donne la courbe d'un fouet. */
	private static void draw(ServerPlayer p, State s, int t) {
		Vec3 hand = SpellFx.staffTip(p);
		double length = at(LENGTH, t);
		Vec3 up = SpellFx.up(p);
		Vec3 from = hand;
		for (int i = 0; i < SEGMENTS; i++) {
			double u = (i + 1.0) / SEGMENTS;
			Vec3 free = point(p, at(ANGLE, t - 1.5 * u * u), 0.9 + (length - 0.9) * u).add(up.scale(0.22 * Math.sin(u * 9 - t * 1.3) * u));
			Vec3 to = hand.lerp(free, Math.min(1, u * 2.5));
			Vec3 line = to.subtract(from);
			double len = line.length();
			if (s.ribbon[i] != null && len > 1.0E-3) {
				float w = (float) (0.46 - 0.12 * u);
				s.ribbon[i].moveTo(from.add(line.scale(0.5)))
					.pose(new Matrix4f().rotate(ThunderDragonSpell.facing(line)).scale(w, w, (float) (len * 1.16)));
			}
			from = to;
		}
		if (s.tip != null) {
			s.tip.moveTo(from).pose(new Matrix4f().rotateY(t * 1.1F).rotateX(t * 0.7F).scale(t >= BACK && t <= BACK + 1 ? 0.95F : 0.5F));
		}
	}

	private static void spray(SpellContext ctx, int t) {
		if (t < FORTH - 1 || t > BACK + 2) {
			return;
		}
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		double length = at(LENGTH, t);
		for (int i = 0; i < 6; i++) {
			double u = 0.45 + 0.55 * level.getRandom().nextDouble();
			Vec3 at = point(p, at(ANGLE, t - 1.5 * u * u - 0.5 * level.getRandom().nextDouble()), length * u);
			level.sendParticles(ParticleTypes.FALLING_WATER, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0);
			if (i < 5) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, i == 0 ? 0xFFFFFF : i < 3 ? PALE : BLUE, 0.8F), at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0.02);
			}
		}
	}

	/** Trois taches d'eau sous l'arc, une seconde. */
	private static void stain(ServerLevel level, ServerPlayer p, State s) {
		for (int i = 0; i < 3; i++) {
			Vec3 at = point(p, -35 + 35 * i + level.getRandom().nextInt(12), 4.5 + 2.5 * level.getRandom().nextDouble());
			if (!level.isLoaded(BlockPos.containing(at))) {
				continue;
			}
			BlockHitResult floor = level.clip(new ClipContext(at, at.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
			if (floor.getType() == HitResult.Type.MISS) {
				continue;
			}
			Vec3 on = floor.getLocation().add(0, 0.02 + 0.004 * i, 0);
			FxModel wet = s.stains.model("tidal_wet", on, new Matrix4f().rotateY(level.getRandom().nextFloat() * 6).scale(1.3F, 1F, 1.3F), 0xA8C4FF, 1F);
			if (wet != null) {
				wet.brightness(10).lifetime(20);
			}
			level.sendParticles(ParticleTypes.SPLASH, on.x, on.y, on.z, 4, 0.4, 0, 0.4, 0);
		}
	}
}
