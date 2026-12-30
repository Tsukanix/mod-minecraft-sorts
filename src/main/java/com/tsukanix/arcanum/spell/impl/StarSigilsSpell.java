package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.combat.Beasts;
import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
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

import org.joml.Matrix4f;

/**
 * Sceaux stellaires (docs/DESIGN-SORTS.md §7.3, n° 16) — CHARGE. Inspiré de « Constellation ».
 * Pendant le maintien, un cercle de lumière apparaît autour du lanceur toutes les 12 ticks (5 au plus).
 * Au relâchement, les cercles tirent une rafale d'étoiles à tête chercheuse (5 dégâts chacune) vers la créature hostile
 * ou le joueur le plus proche du réticule. Sans cible, elles partent tout droit.
 *
 * <p>Vague 14 (demande de Tsukanix) : {@link #STARS_PER_SIGIL} étoiles par cercle, soit <b>100 à pleine charge</b>, tirées
 * l'une après l'autre pendant {@link #BURST_TICKS} ticks (3,5 s) ; portée de visée et de vol : <b>200 blocs</b>. Si la cible
 * meurt, les étoiles suivantes en cherchent une autre.
 *
 * <p>Mana : {@link #MANA_PER_SIGIL} par cercle, modélisé en CHARGE de 0 à 90 sur 60 ticks (charge 0,2 = 1 cercle).
 * Les étoiles sont simulées par le sort (keepAlive + onTick), sans entité.
 */
public class StarSigilsSpell extends Spell {
	static final int TICKS_PER_SIGIL = 12;
	static final int MAX_SIGILS = 5;
	static final int STARS_PER_SIGIL = 20;
	static final int BURST_TICKS = 70;
	static final double RANGE = 200;
	private static final int MANA_PER_SIGIL = 18;
	private static final SpellStats STATS = SpellStats.charge(0, MANA_PER_SIGIL * MAX_SIGILS, TICKS_PER_SIGIL * MAX_SIGILS, TICKS_PER_SIGIL, 120, RANGE);
	static final float DAMAGE = 5F;
	/** Vitesse en blocs par tick : 200 blocs en moins de 3 s. */
	static final double SPEED = 3.5;
	/** Virage maximal par tick (fraction de la vitesse) : assez pour suivre une cible qui court, pas pour tourner sur place. */
	static final double TURN = 0.35;
	static final int MAX_FLIGHT_TICKS = (int) (RANGE / SPEED) + 20;
	/** Écart maximal avec le réticule pour choisir une cible (degrés). */
	static final double AIM_CONE_DEG = 30;
	private static final double MUSIC_RADIUS = 96;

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

	/** Étoiles filantes affichées à la fois ; les autres gardent leur traînée de particules. */
	private static final int SHOWN = 36;
	private static final int GOLD = 0xFFD070;

	private static final class Star {
		FxModel bolt;
		double flown;
		Vec3 pos;
		Vec3 vel;
		int sigil;
		int delay;
		int age;
		boolean done;
	}

	private static final class State {
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.SIGILS_RISE, SpellMusic.SIGILS_BURST);
		final List<MagicCircle> sigils = new ArrayList<>();
		/** Un disque de nuit à étoile d'or dans chaque cercle : le ciel et le sol le laissent lire. */
		final List<FxModel> seals = new ArrayList<>();
		/** Le départ des étoiles de chaque cercle : les sceaux affichés, eux, sont un peu en avant. */
		final Vec3[] origin = new Vec3[MAX_SIGILS];
		final List<Star> stars = new ArrayList<>();
		int shown;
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

	/** Où l'on voit le i-ème sceau : la même couronne, plus large et devant le lanceur, au bord de son écran. */
	private static Vec3 shownAt(ServerPlayer caster, int i) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 out = sigilPos(caster, i).subtract(eye).add(look.scale(0.4));
		return eye.add(look.scale(2)).add(out.scale(1.65));
	}

	private static Matrix4f seal(Vec3 look, float turn, float size) {
		return new Matrix4f().rotate(ThunderDragonSpell.facing(look)).rotateZ(turn).scale(size);
	}

	/** L'étoile filante, la tête à l'origine ; sa traînée ne dépasse pas le chemin parcouru. */
	private static Matrix4f bolt(Vec3 dir, double flown) {
		float length = (float) Math.clamp(flown / 3, 0.1, 3.2); // le modèle fait trois blocs
		float wide = (float) Math.clamp(0.9 + flown * 0.24, 0.9, 3.6); // fine au départ, près du lanceur ; large au loin
		return new Matrix4f().rotate(ThunderDragonSpell.facing(dir)).translate(0, 0, -1.5F * length).scale(wide, wide, length);
	}

	private static void finish(State s, Star star, Vec3 at) {
		star.done = true;
		if (star.bolt != null) {
			star.bolt.moveTo(at).fade(3);
			star.bolt = null;
			s.shown--;
		}
	}

	@Override
	public void onPress(SpellContext ctx) {
		ctx.fx().allowUpTo(96); // cinq sceaux et leurs cercles, et les étoiles en vol
		State s = new State();
		ctx.setState(s);
		s.music.start(ctx.level(), ctx.caster(), MUSIC_RADIUS);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s != null && reason != EndReason.RELEASED) {
			s.music.stop(ctx.level()); // annulé ou lanceur mort ; sinon la retombée s'éteint d'elle-même
		}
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
			Vec3 at = shownAt(caster, i);
			s.origin[i] = sigilPos(caster, i);
			FxModel seal = s.seals.get(i);
			if (seal != null) {
				seal.moveTo(at).pose(seal(caster.getLookAngle(), ctx.heldTicks() * 0.03F, 0.8F));
			}
			if (c != null && !c.isRemoved()) {
				c.moveTo(at).setCharge(Math.min(1F, (ctx.heldTicks() - i * TICKS_PER_SIGIL) / (float) TICKS_PER_SIGIL));
			}
			if (ctx.heldTicks() % 2 == 0) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 0.9F), at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
			}
		}
		// Prochain cercle : poussière d'étoiles qui converge vers sa place.
		if (wanted < MAX_SIGILS) {
			Vec3 next = shownAt(caster, wanted);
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
			Vec3 at = shownAt(caster, i);
			s.origin[i] = sigilPos(caster, i);
			FxModel seal = ctx.fx().model("star_seal", at, seal(caster.getLookAngle(), 0, 0.05F), 0xFFFFFF, 8F);
			s.seals.add(seal == null ? null : seal.everyTick().interpolation(3).pose(seal(caster.getLookAngle(), 0, 0.8F)));
			MagicCircle c = ctx.fx().circle("star_sigils", at, caster.getLookAngle(), 0.95F, ctx.color());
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
		int count = s.sigils.size() * STARS_PER_SIGIL;
		for (int k = 0; k < count; k++) {
			Star star = new Star();
			star.sigil = k % Math.max(1, s.sigils.size());
			// Rafale : les étoiles partent l'une après l'autre, tour à tour de chaque cercle, sur 3,5 s.
			star.delay = k * BURST_TICKS / Math.max(1, count);
			s.stars.add(star);
		}
		if (s.stars.isEmpty()) {
			return; // aucun cercle (ne devrait pas arriver : minChargeTicks = 1 cercle)
		}
		ctx.keepAlive();
		s.music.finish(level); // la rafale part avec la première étoile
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

	/** La créature hostile ou le joueur (que le sort peut toucher) le plus proche du réticule, à {@link #RANGE} blocs au plus. */
	private static LivingEntity findTarget(SpellContext ctx) {
		ServerPlayer caster = ctx.caster();
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double cosMax = Math.cos(Math.toRadians(AIM_CONE_DEG));
		LivingEntity best = null;
		double bestDot = cosMax;
		double range = STATS.range();
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range),
				e -> ctx.canAffect(e) && (e instanceof Enemy || e instanceof Player || Beasts.game(e)))) {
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
			if (star.pos == null) {
				MagicCircle c = star.sigil < s.sigils.size() ? s.sigils.get(star.sigil) : null;
				star.pos = c == null || c.isRemoved() || s.origin[star.sigil] == null ? sigilPos(caster, star.sigil) : s.origin[star.sigil];
				Vec3 look = caster.getLookAngle().normalize();
				// Départ en éventail, puis les étoiles se rabattent sur la cible.
				star.vel = look.add(star.pos.subtract(caster.getEyePosition()).normalize().scale(0.6)).normalize().scale(SPEED);
				if (c != null && !c.isRemoved()) {
					c.moveTo(shownAt(caster, star.sigil)).flash();
					s.origin[star.sigil] = sigilPos(caster, star.sigil);
				}
				FxModel seal = star.sigil < s.seals.size() ? s.seals.get(star.sigil) : null;
				if (seal != null && !seal.isRemoved()) { // il bat à chaque étoile
					seal.moveTo(shownAt(caster, star.sigil)).pose(seal(caster.getLookAngle(), i * 0.2F, i / s.sigils.size() % 2 == 0 ? 0.92F : 0.74F));
				}
				if (s.shown < SHOWN) {
					star.bolt = ctx.fx().model("star_bolt", star.pos, bolt(star.vel, 0), 0xFFFFFF, 10F);
					if (star.bolt != null) {
						star.bolt.everyTick().interpolation(1);
						s.shown++;
					}
				}
				if (i % 3 == 0) {
					SpellFx.sound(level, star.pos, "entity.firework_rocket.launch", 0.5F, 1.4F + star.sigil * 0.1F);
				}
				if (s.target == null || !s.target.isAlive() || s.target.isRemoved()) {
					s.target = findTarget(ctx);
				}
			}
			if (star.age == 0 && i == s.stars.size() - 1) {
				for (MagicCircle c : s.sigils) {
					if (c != null && !c.isRemoved()) {
						c.close(8); // dernière étoile partie : les cercles s'éteignent
					}
				}
				for (FxModel seal : s.seals) {
					if (seal != null) {
						seal.close(8);
					}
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
				finish(s, star, star.pos);
				continue;
			}
			BlockHitResult blockHit = level.clip(new ClipContext(star.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
			Vec3 end = blockHit.getType() == HitResult.Type.MISS ? next : blockHit.getLocation();
			LivingEntity hit = SpellFx.firstEntityOnLine(ctx, star.pos, end, 0.4);

			star.flown += star.pos.distanceTo(end);
			if (star.bolt != null) {
				star.bolt.moveTo(end).pose(bolt(star.vel, star.flown));
			}
			// Jusqu'à cent étoiles à la fois : une ou deux étincelles chacune, pas plus.
			if (star.age > 0) {
				Vec3 mid = star.pos.lerp(end, level.getRandom().nextDouble());
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, star.bolt == null ? GOLD : ctx.color(), star.bolt == null ? 1.4F : 0.8F), true, true, mid.x, mid.y, mid.z, 1, 0.05, 0.05, 0.05, 0);
			}

			if (hit != null) {
				ctx.damage(hit, DAMAGE);
				hit.damageCooldownTime = 0; // toutes les étoiles doivent toucher
				burst(ctx, hit.getBoundingBox().getCenter(), null);
				finish(s, star, end);
			} else if (blockHit.getType() != HitResult.Type.MISS) {
				burst(ctx, end, blockHit.getBlockPos());
				finish(s, star, end);
			} else {
				star.pos = next;
				if (++star.age > MAX_FLIGHT_TICKS) {
					burst(ctx, star.pos, null);
					finish(s, star, star.pos);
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
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, GOLD, 4F), true, true, at.x, at.y, at.z, 1, 0.2, 0.2, 0.2, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1.1F), true, true, at.x, at.y, at.z, 10, 0.1, 0.1, 0.1, 0.2);
		level.sendParticles(SoftParticles.FIREWORK, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.12);
		SpellFx.sound(level, at, "entity.firework_rocket.twinkle", 0.8F, 1.3F);
		if (block != null) {
			BlockState state = level.getBlockState(block);
			if (state.is(BlockTags.LEAVES) || state.is(BlockTags.IMPERMEABLE) || state.canBeReplaced()) {
				ctx.edits().destroy(block);
			}
		}
	}
}
