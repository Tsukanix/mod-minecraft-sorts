package com.tsukanix.arcanum.spell.impl;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Annihilation (n° 21) — CHARGE. Idée de Tommy-Jean.
 * Maintenir : une sphère violette grossit au bout du bâton, de plus en plus instable. Relâcher : elle part en ligne
 * droite sur 100 blocs et efface tout ce qu'elle traverse (blocs et créatures), sans s'arrêter.
 * La sphère est simulée par le sort (keepAlive + onTick), sans entité.
 */
public class AnnihilationSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(30, 80, 60, 10, 400, 100);
	static final double SPEED = 2.5;
	static final double MIN_RADIUS = 1.5;
	static final double MAX_RADIUS = 7.0;
	static final float MIN_DAMAGE = 20F;
	static final float MAX_DAMAGE = 80F;
	/** Débris visuels aspirés dans la sphère, au plus, par tick. */
	static final int DEBRIS_PER_TICK = 8;
	/** Taille de la sphère pendant la charge, par rapport à sa taille au lancement. */
	static final double CHARGE_SCALE = 0.5;

	public AnnihilationSpell() {
		super(Arcanum.id("annihilation"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Sphere {
		MagicCircle front;
		Vec3 pos;
		Vec3 dir;
		double radius;
		float damage;
		double travelled;
		final Set<UUID> hit = new HashSet<>();
	}

	static double radiusFor(float charge) {
		return SpellFx.lerp(charge, MIN_RADIUS, MAX_RADIUS);
	}

	@Override
	public void onPress(SpellContext ctx) {
		ctx.setState(new Sphere());
	}

	@Override
	public void onTick(SpellContext ctx) {
		Sphere s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		if (ctx.isHeld()) {
			tickCharge(ctx, s);
		} else if (s.dir != null) {
			tickFlight(ctx, s);
		}
	}

	/** La sphère grossit devant le lanceur : coquille violette qui tourne, matière aspirée, éclairs d'instabilité. */
	private void tickCharge(SpellContext ctx, Sphere s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		float k = ctx.charge();
		// De 0,3 à 3,5 blocs : la croissance se voit nettement. Le centre recule pour ne jamais couvrir l'écran.
		double r = SpellFx.lerp(k, 0.3, MAX_RADIUS * CHARGE_SCALE);
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 at = caster.getEyePosition().add(look.scale(2.2 + r));
		drawSphere(ctx, at, r, ctx.heldTicks(), 1.0F + k * 2.0F);
		// Cœur blanc qui grossit avec la charge, anneau équatorial qui tourne (bien lisible de face).
		level.sendParticles(SpellColors.dust(0xF2E6FF, 1.0F + k * 2.5F), at.x, at.y, at.z, 2 + (int) (k * 6), r * 0.2, r * 0.2, r * 0.2, 0.0);
		ParticleShapes.circle(level, SpellColors.dust(0x5A0FA0, 1.2F + k), at, look, r * 1.25, 16 + (int) (k * 24), ctx.heldTicks() * 0.3);
		// Matière aspirée vers la sphère, de plus en plus loin avec la charge.
		var random = level.getRandom();
		int inflow = 4 + (int) (k * 12);
		for (int i = 0; i < inflow; i++) {
			Vec3 from = at.add((random.nextDouble() - 0.5) * 6, (random.nextDouble() - 0.5) * 6, (random.nextDouble() - 0.5) * 6);
			ParticleShapes.moving(level, ParticleTypes.REVERSE_PORTAL, from, at.subtract(from), 0.25);
		}
		if (s.front == null || s.front.isRemoved()) {
			s.front = ctx.fx().circle("annihilation", at.add(look.scale(-r - 0.3)), look, (float) (r + 0.8), ctx.color());
		} else if (ctx.heldTicks() % 3 == 0) {
			s.front.moveTo(at.add(look.scale(-r - 0.3))).setRadius((float) (r + 0.8)).setCharge(k);
		}
		if (ctx.heldTicks() % 10 == 0) {
			SpellFx.sound(level, at, "block.beacon.ambient", 1.0F, 0.5F + k);
		}
		if (ctx.heldTicks() == STATS.chargeTicks()) {
			SpellFx.sound(level, at, "block.end_portal.spawn", 0.8F, 1.6F); // charge pleine
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Sphere s = ctx.state();
		ServerPlayer caster = ctx.caster();
		float k = ctx.charge();
		s.dir = caster.getLookAngle().normalize();
		s.radius = radiusFor(k);
		s.damage = SpellFx.lerp(k, MIN_DAMAGE, MAX_DAMAGE);
		s.pos = caster.getEyePosition().add(s.dir.scale(2.2 + s.radius * CHARGE_SCALE));
		ctx.keepAlive();
		if (s.front != null && !s.front.isRemoved()) {
			s.front.flash().close(6);
		}
		ServerLevel level = ctx.level();
		ParticleShapes.burst(level, ParticleTypes.END_ROD, s.pos, 40, 0.4);
		SpellStage.far(level, SpellColors.dust(ctx.color(), 2.5F), s.pos, 60, s.radius * 0.5, 0.2);
		SpellFx.sound(level, s.pos, "entity.warden.sonic_boom", 1.5F, 0.6F);
		SpellFx.sound(level, s.pos, "entity.wither.shoot", 1.0F, 0.5F);
	}

	private void tickFlight(SpellContext ctx, Sphere s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 next = s.pos.add(s.dir.scale(SPEED));
		if (!level.isLoaded(BlockPos.containing(next)) || s.travelled >= STATS.range()) {
			collapse(ctx, s);
			return;
		}

		// Tout ce que la sphère touche est effacé : créatures (une fois chacune) puis blocs.
		double r = s.radius + 0.5;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.pos, next).inflate(r),
				e -> ctx.canAffect(e) && !s.hit.contains(e.getUUID()))) {
			if (distanceToSegment(e.getBoundingBox().getCenter(), s.pos, next) > r + e.getBbWidth() * 0.5) {
				continue;
			}
			s.hit.add(e.getUUID());
			ctx.damage(e, s.damage);
			SpellFx.push(e, s.dir.scale(1.2).add(0, 0.4, 0));
			ParticleShapes.burst(level, SpellColors.dust(ctx.color(), 1.5F), e.getBoundingBox().getCenter(), 30, 0.3);
		}
		int debris = 0;
		int rr = (int) Math.ceil(s.radius);
		BlockPos c = BlockPos.containing(next);
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-rr, -rr, -rr), c.offset(rr, rr, rr))) {
			if (Vec3.atCenterOf(pos).distanceToSqr(next) > s.radius * s.radius || !level.isLoaded(pos)) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			if (state.isAir()) {
				continue;
			}
			if (ctx.edits().destroyQuiet(p) && debris < DEBRIS_PER_TICK && state.getFluidState().isEmpty()) {
				// Le bloc est déchiqueté : sa copie est aspirée au centre et disparaît.
				if (ctx.fx().debrisTo(state, Vec3.atCenterOf(p), next.add(s.dir.scale(SPEED * 4)), 8, 0.6F) != null) {
					debris++;
				}
			}
		}

		drawSphere(ctx, next, s.radius, (int) (s.travelled * 4), 2.5F);
		// Bord tranchant : un cercle perpendiculaire à la course, au rayon exact de ce qui est effacé.
		ParticleShapes.circle(level, SpellColors.dust(0x5A0FA0, 2.5F), next, s.dir, s.radius, (int) Math.min(48, 12 + s.radius * 5),
			s.travelled * 0.4);
		ParticleShapes.circle(level, ParticleTypes.REVERSE_PORTAL, next.subtract(s.dir.scale(s.radius * 0.5)), s.dir, s.radius * 1.15,
			(int) Math.min(30, 8 + s.radius * 3), -s.travelled * 0.4);
		// Sillage : un tunnel de poussière violette et d'étincelles.
		ParticleShapes.line(level, SpellColors.dust(ctx.color(), 2.0F), s.pos, next, 0.5);
		level.sendParticles(ParticleTypes.PORTAL, s.pos.x, s.pos.y, s.pos.z, 30, s.radius * 0.6, s.radius * 0.6, s.radius * 0.6, 0.6);
		SpellStage.far(level, SpellColors.dust(ctx.color(), 3.0F), s.pos, 12, s.radius * 0.5, 0.0);
		level.sendParticles(ParticleTypes.SQUID_INK, s.pos.x, s.pos.y, s.pos.z, 4, s.radius * 0.3, s.radius * 0.3, s.radius * 0.3, 0.02);
		if ((int) (s.travelled / SPEED) % 5 == 0) {
			SpellFx.sound(level, next, "entity.wither.ambient", 0.8F, 1.6F);
		}
		s.pos = next;
		s.travelled += SPEED;
	}

	/** Coquille violette qui tourne, cœur blanc, accents violet foncé. Au plus ~150 particules. */
	private static void drawSphere(SpellContext ctx, Vec3 at, double r, int phase, float dustScale) {
		ServerLevel level = ctx.level();
		int shell = (int) Math.min(130, 30 + r * 18);
		double spin = phase * 0.25;
		for (int i = 0; i < shell; i++) {
			// Spirale de Fibonacci qui tourne autour de l'axe vertical.
			double y = 1 - 2.0 * (i + 0.5) / shell;
			double ring = Math.sqrt(1 - y * y);
			double a = i * Math.PI * (3 - Math.sqrt(5)) + spin;
			Vec3 p = at.add(Math.cos(a) * ring * r, y * r, Math.sin(a) * ring * r);
			level.sendParticles(SpellColors.dust(i % 3 == 0 ? 0x5A0FA0 : ctx.color(), dustScale), p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, r * 0.25, r * 0.25, r * 0.25, 0.0);
		level.sendParticles(ParticleTypes.WITCH, at.x, at.y, at.z, 6, r * 0.5, r * 0.5, r * 0.5, 0.0);
		if (phase % 4 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, r * 0.7, r * 0.7, r * 0.7, 0.3);
		}
	}

	/** Fin de course : la sphère s'effondre sur elle-même dans un éclair violet et une onde. */
	private static void collapse(SpellContext ctx, Sphere s) {
		ServerLevel level = ctx.level();
		ParticleShapes.burst(level, SpellColors.dust(ctx.color(), 2.0F), s.pos, 80, 0.5);
		ParticleShapes.burst(level, ParticleTypes.REVERSE_PORTAL, s.pos, 60, 0.6);
		ParticleShapes.shockwave(level, ParticleTypes.PORTAL, s.pos, 0.5, 60, 1.0);
		SpellStage.shockwave(ctx, "annihilation", s.pos, (float) (s.radius * 3), SpellColors.dust(ctx.color(), 2.5F));
		SpellFx.sound(level, s.pos, "entity.generic.explode", 1.0F, 0.5F);
		SpellFx.sound(level, s.pos, "block.respawn_anchor.deplete", 1.0F, 0.6F);
		ctx.end();
	}

	static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double len = ab.lengthSqr();
		double t = len < 1.0E-9 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len));
		return p.distanceTo(a.add(ab.scale(t)));
	}
}
