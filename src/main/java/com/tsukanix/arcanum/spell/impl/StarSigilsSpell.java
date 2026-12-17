package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Sceaux stellaires (docs/DESIGN-SORTS.md §7.3, n° 16) — CHARGE. Inspiré de « Constellation ».
 * Pendant le maintien, un cercle de lumière apparaît autour du lanceur toutes les 12 ticks (5 au plus).
 * Au relâchement, chaque cercle tire une étoile à tête chercheuse (5 dégâts) vers la créature hostile ou le joueur
 * le plus proche du réticule (portée 32). Sans cible, elles partent tout droit.
 *
 * <p>Mana : 6 par cercle, modélisé en CHARGE de 0 à 30 sur 60 ticks (charge 0,2 = 1 cercle = 6 mana).
 * Les étoiles sont simulées par le sort (keepAlive + onTick), sans entité.
 */
public class StarSigilsSpell extends Spell {
	static final int TICKS_PER_SIGIL = 12;
	static final int MAX_SIGILS = 5;
	private static final SpellStats STATS = SpellStats.charge(0, 6 * MAX_SIGILS, TICKS_PER_SIGIL * MAX_SIGILS, TICKS_PER_SIGIL, 120, 32);
	static final float DAMAGE = 5F;
	static final double SPEED = 1.1;
	/** Virage maximal par tick (fraction de la vitesse) : assez pour suivre une cible qui court, pas pour tourner sur place. */
	static final double TURN = 0.35;
	static final int MAX_FLIGHT_TICKS = 70;
	/** Écart maximal avec le réticule pour choisir une cible (degrés). */
	static final double AIM_CONE_DEG = 30;

	public StarSigilsSpell() {
		super(Arcanum.id("star_sigils"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Star {
		Vec3 pos;
		Vec3 vel;
		int delay;
		int age;
		boolean done;
	}

	private static final class State {
		final List<MagicCircle> sigils = new ArrayList<>();
		final List<Star> stars = new ArrayList<>();
		LivingEntity target;
	}

	/** Place du i-ème cercle : en arc derrière et au-dessus du lanceur, face au regard. */
	private static Vec3 sigilPos(ServerPlayer caster, int i) {
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = right.cross(look).normalize();
		double a = Math.toRadians(90 + (i - 2) * 38); // 5 places, de gauche à droite, en arc au-dessus de la tête
		return caster.getEyePosition().add(look.scale(-0.4)).add(right.scale(Math.cos(a) * 1.9)).add(up.scale(Math.sin(a) * 1.5 - 0.2));
	}

	@Override
	public void onPress(SpellContext ctx) {
		ctx.setState(new State());
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		if (ctx.isHeld()) {
			tickCharge(ctx, s);
		} else {
			tickStars(ctx, s);
		}
	}

	private void tickCharge(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		int wanted = addSigils(ctx, s);
		// Les cercles suivent le lanceur ; une étoile scintille au centre de chacun.
		for (int i = 0; i < s.sigils.size(); i++) {
			MagicCircle c = s.sigils.get(i);
			Vec3 at = sigilPos(caster, i);
			if (c != null && !c.isRemoved()) {
				c.moveTo(at).setCharge(Math.min(1F, (ctx.heldTicks() - i * TICKS_PER_SIGIL) / (float) TICKS_PER_SIGIL));
			}
			if (ctx.heldTicks() % 2 == 0) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 0.9F), at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
			}
		}
		// Prochain cercle : poussière d'étoiles qui converge vers sa place.
		if (wanted < MAX_SIGILS) {
			Vec3 next = sigilPos(caster, wanted);
			var random = level.getRandom();
			for (int i = 0; i < 2; i++) {
				Vec3 from = next.add((random.nextDouble() - 0.5) * 2, (random.nextDouble() - 0.5) * 2, (random.nextDouble() - 0.5) * 2);
				ParticleShapes.moving(level, SpellColors.dust(ctx.color(), 0.8F), from, next.subtract(from), 0.08);
			}
		} else if (ctx.heldTicks() == TICKS_PER_SIGIL * MAX_SIGILS) {
			SpellFx.sound(level, caster.position(), "block.beacon.power_select", 0.7F, 1.8F); // 5 cercles : plein
		}
	}

	/** Ajoute les cercles dus au temps de maintien ; renvoie leur nombre voulu. Les places sans cercle (plafond) comptent quand même. */
	private static int addSigils(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		int wanted = Math.min(MAX_SIGILS, ctx.heldTicks() / TICKS_PER_SIGIL);
		while (s.sigils.size() < wanted) {
			int i = s.sigils.size();
			Vec3 at = sigilPos(caster, i);
			MagicCircle c = ctx.fx().circle("star_sigils", at, caster.getLookAngle(), 0.7F, ctx.color());
			if (c != null) {
				c.flash().setSpin(6F);
			}
			s.sigils.add(c);
			ParticleShapes.burst(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1F), at, 12, 0.12);
			SpellFx.sound(level, at, "block.amethyst_block.chime", 1.0F, 0.9F + i * 0.15F);
		}
		return wanted;
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		addSigils(ctx, s); // /arcanum cast : relâché sans tick de maintien
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		s.target = findTarget(ctx);
		Vec3 look = caster.getLookAngle().normalize();
		for (int i = 0; i < s.sigils.size(); i++) {
			MagicCircle c = s.sigils.get(i);
			Star star = new Star();
			star.pos = c == null || c.isRemoved() ? sigilPos(caster, i) : c.center();
			// Départ en éventail, puis les étoiles se rabattent sur la cible.
			star.vel = look.add(star.pos.subtract(caster.getEyePosition()).normalize().scale(0.6)).normalize().scale(SPEED);
			star.delay = i * 2;
			s.stars.add(star);
		}
		if (s.stars.isEmpty()) {
			return; // aucun cercle (ne devrait pas arriver : minChargeTicks = 1 cercle)
		}
		ctx.keepAlive();
		SpellFx.sound(level, caster.position(), "entity.illusioner.cast_spell", 0.9F, 1.5F);
		if (s.target != null) {
			// La cible est marquée : petit cercle au sol sous elle.
			Vec3 feet = s.target.position().add(0, 0.1, 0);
			MagicCircle mark = ctx.fx().groundCircle(feet, Math.max(0.8F, s.target.getBbWidth()), ctx.color());
			if (mark != null) {
				mark.setCharge(1F).close(30);
			}
		}
	}

	/** La créature hostile ou le joueur (que le sort peut toucher) le plus proche du réticule, à 32 blocs au plus. */
	private static LivingEntity findTarget(SpellContext ctx) {
		ServerPlayer caster = ctx.caster();
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double cosMax = Math.cos(Math.toRadians(AIM_CONE_DEG));
		LivingEntity best = null;
		double bestDot = cosMax;
		double range = STATS.range();
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range),
				e -> ctx.canAffect(e) && (e instanceof Enemy || e instanceof Player))) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double d = to.length();
			if (d > range || d < 1.0E-3) {
				continue;
			}
			double dot = to.scale(1 / d).dot(look);
			if (dot > bestDot && caster.hasLineOfSight(e)) {
				bestDot = dot;
				best = e;
			}
		}
		return best;
	}

	private void tickStars(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		boolean anyAlive = false;
		for (int i = 0; i < s.stars.size(); i++) {
			Star star = s.stars.get(i);
			if (star.done) {
				continue;
			}
			anyAlive = true;
			if (star.delay > 0) {
				star.delay--;
				continue;
			}
			if (i < s.sigils.size()) {
				MagicCircle c = s.sigils.get(i);
				if (c != null && !c.isRemoved() && star.age == 0) {
					c.flash().close(6);
				}
				if (star.age == 0) {
					SpellFx.sound(level, star.pos, "entity.firework_rocket.launch", 0.7F, 1.4F + i * 0.1F);
				}
			}
			if (s.target != null && s.target.isAlive() && !s.target.isRemoved() && ctx.canAffect(s.target)) {
				Vec3 want = s.target.getBoundingBox().getCenter().subtract(star.pos).normalize().scale(SPEED);
				Vec3 steer = want.subtract(star.vel);
				double max = SPEED * TURN;
				if (steer.length() > max) {
					steer = steer.normalize().scale(max);
				}
				star.vel = star.vel.add(steer).normalize().scale(SPEED);
			}
			Vec3 next = star.pos.add(star.vel);
			if (!level.isLoaded(BlockPos.containing(next))) {
				star.done = true;
				continue;
			}
			BlockHitResult blockHit = level.clip(new ClipContext(star.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
			Vec3 end = blockHit.getType() == HitResult.Type.MISS ? next : blockHit.getLocation();
			LivingEntity hit = SpellFx.firstEntityOnLine(ctx, star.pos, end, 0.4);

			ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 0.7F), star.pos, end, 0.45);
			level.sendParticles(SpellColors.dust(0xFFFFFF, 1.1F), end.x, end.y, end.z, 1, 0, 0, 0, 0);
			level.sendParticles(SoftParticles.END_ROD, star.pos.x, star.pos.y, star.pos.z, 1, 0.05, 0.05, 0.05, 0.0);

			if (hit != null) {
				ctx.damage(hit, DAMAGE);
				hit.setInvulnerableTime(0); // les 5 étoiles doivent toutes toucher
				burst(ctx, hit.getBoundingBox().getCenter(), null);
				star.done = true;
			} else if (blockHit.getType() != HitResult.Type.MISS) {
				burst(ctx, end, blockHit.getBlockPos());
				star.done = true;
			} else {
				star.pos = next;
				if (++star.age > MAX_FLIGHT_TICKS) {
					burst(ctx, star.pos, null);
					star.done = true;
				}
			}
		}
		if (!anyAlive) {
			ctx.end();
		}
	}

	/** Éclat d'étoile ; un bloc fragile touché (verre, feuilles, plante) vole en éclats. */
	private static void burst(SpellContext ctx, Vec3 at, BlockPos block) {
		ServerLevel level = ctx.level();
		ParticleShapes.burst(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1.1F), at, 16, 0.2);
		level.sendParticles(SoftParticles.FIREWORK, at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.12);
		SpellFx.sound(level, at, "entity.firework_rocket.twinkle", 0.8F, 1.3F);
		if (block != null) {
			BlockState state = level.getBlockState(block);
			if (state.is(BlockTags.LEAVES) || state.is(BlockTags.IMPERMEABLE) || state.canBeReplaced()) {
				ctx.edits().destroy(block);
			}
		}
	}
}
