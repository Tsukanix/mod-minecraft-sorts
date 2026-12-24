package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Pluie claire (docs/FICHES-SORTS.md, n° 12) — PRIMED, tier 2, soutien.
 *
 * <p>Un nuage se forme au-dessus du point visé, puis il pleut {@link #RAIN} ticks : les alliés sont soignés chaque seconde, le feu
 * et la brûlure s'éteignent, les ennemis sont mouillés tant qu'ils restent dessous. Un vent lancé dans le nuage le chasse
 * {@link #CHASED} ticks plus tôt. Le lanceur peut lancer autre chose pendant qu'il pleut.
 */
public class ClearRainSpell extends Spell {
	private static final SpellStats STATS = SpellStats.primed(34, 30, 300, 32);
	static final double RADIUS = 7;
	static final double HIGH = 9;
	static final int RAIN = 160;
	static final int FADE = 20;
	static final int CHASED = 60;
	static final int WET = 80;
	static final float HEAL = 2;
	static final float HEAL_ARENA = 1;
	/** Par seconde, aux morts-vivants. */
	static final float BURN = 2;
	private static final int DROP = 0xA9E1FF;

	private static final List<SpellContext> OPEN = new ArrayList<>();

	public ClearRainSpell() {
		super(Arcanum.id("clear_rain"));
	}

	@Override
	public CastMode mode() {
		return CastMode.PRIMED;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public boolean combo() {
		return true;
	}

	private static final class State {
		Vec3 at;
		double high = HIGH;
		MagicCircle ring;
		final FxModel[] cloud = new FxModel[4];
		FxModel rain;
		FxModel ripples;
		FxModel bow;
		/** Début de la pluie, et sa fin prévue. */
		int start = -1;
		int end;
		boolean chased;
		Vec3 drift = Vec3.ZERO;
	}

	/** Pluies en cours (tests). */
	public static int open() {
		return OPEN.size();
	}

	// ---------- Incantation ----------

	private static Vec3 aim(SpellContext ctx) {
		Vec3 at = SpellFx.aimPoint(ctx, STATS.range());
		LivingEntity e = SpellFx.firstEntityOnLine(ctx, ctx.caster().getEyePosition(), at, 0.5); // un ennemi dans la mire : sur lui, pas derrière
		return SpellFx.ground(ctx.level(), (e == null ? at : e.position()).add(0, 0.2, 0), 2, 24);
	}

	private static double height(SpellContext ctx, Vec3 at) {
		HitResult roof = ctx.level().clip(new ClipContext(at.add(0, 1, 0), at.add(0, HIGH + 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster()));
		return roof.getType() == HitResult.Type.MISS ? HIGH : Math.max(2.5, roof.getLocation().y - at.y - 0.8);
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		s.at = aim(ctx);
		s.ring = ctx.fx().groundCircle(s.at.add(0, 0.07, 0), 1F, ctx.color());
		for (int i = 0; i < s.cloud.length; i++) {
			s.cloud[i] = ctx.fx().model("rain_cloud", s.at.add(0, s.high, 0), new Matrix4f().scale(0.05F), 0xFFFFFF, 5F);
			if (s.cloud[i] != null) {
				s.cloud[i].interpolation(4);
			}
		}
		SpellFx.ownSound(ctx.level(), s.at, "clear_rain.gather", 1.2F, 1F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s.start < 0) {
			s.at = aim(ctx);
			s.high = height(ctx, s.at);
			float k = ctx.charge();
			if (s.ring != null) {
				s.ring.moveTo(s.at.add(0, 0.07, 0)).setRadius((float) (1 + (RADIUS - 1) * k)).setCharge(k);
			}
			cloud(s, k * 0.8F, ctx.activeTicks());
			Vec3 c = s.at.add(0, s.high, 0);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.MOTE_IN, DROP, 1.2F), true, true, c.x, c.y, c.z, 6, 3, 0.6, 3, 0.1);
			return;
		}
		int t = ctx.activeTicks() - s.start;
		int left = s.end - ctx.activeTicks();
		if (left >= 0) {
			rain(ctx, s, t);
		}
		if (left == 0) {
			stop(ctx, s);
		}
		float gone = left >= 0 ? 0 : Math.min(1F, -left / (float) FADE);
		if (s.chased) {
			s.drift = s.drift.scale(1.04);
		}
		cloud(s, Math.min(1F, 0.8F + t * 0.02F) * (1 - gone), ctx.activeTicks());
		if (-left >= FADE + (s.bow == null ? 0 : 30)) {
			ctx.end();
		}
	}

	private static void cloud(State s, float grown, int age) {
		for (int i = 0; i < s.cloud.length; i++) {
			if (s.cloud[i] == null || age % 2 != 0) {
				continue;
			}
			double a = Math.PI / 2 * i + 0.4 + age * 0.004;
			double r = 3.6 * Math.max(0.35, grown);
			Vec3 at = s.at.add(Math.cos(a) * r, s.high + 0.25 * Math.sin(age * 0.05 + i * 2) + (i % 2) * 0.4, Math.sin(a) * r).add(s.drift.scale(s.chased ? 1 : 0));
			s.cloud[i].moveTo(at).pose(new Matrix4f().rotateY((float) (i * 1.7)).scale(Math.max(0.01F, 2.3F * grown), Math.max(0.01F, 2.4F * grown), Math.max(0.01F, 2.3F * grown)));
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		s.start = ctx.activeTicks();
		s.end = s.start + RAIN;
		ctx.keepAlive();
		OPEN.add(ctx);
		if (s.ring != null) {
			s.ring.setSpin(0.6F).setRadius((float) RADIUS);
		}
		float wide = (float) RADIUS * 2 / 3;
		s.rain = ctx.fx().model("rain_sheet", s.at.add(0, s.high / 2, 0), new Matrix4f().scale(wide, (float) s.high / 3, wide), 0xFFFFFF, 5F);
		s.ripples = ctx.fx().model("rain_ripples", s.at.add(0, 0.05, 0), new Matrix4f().scale(wide, 1, wide), 0xFFFFFF, 4F);
		SpellFx.ownSound(ctx.level(), s.at, "clear_rain.thunder", 1.4F, 1F);
	}

	// ---------- Pluie ----------

	private static void rain(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		if (t % 40 == 1) {
			SpellFx.ownSound(level, s.at.add(0, 1, 0), "clear_rain.rain", 1.1F, 1F);
		}
		for (int i = 0; i < 9; i++) { // éclaboussures
			double r = RADIUS * Math.sqrt(level.getRandom().nextDouble());
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			level.sendParticles(ParticleTypes.SPLASH, s.at.x + r * Math.cos(a), s.at.y + 0.1, s.at.z + r * Math.sin(a), 2, 0.1, 0, 0.1, 0.02);
		}
		boolean heals = t % 20 == 0;
		if (heals || t % 5 == 0) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(RADIUS, 0, RADIUS).expandTowards(0, s.high, 0).expandTowards(0, -2, 0),
					e -> e.isAlive() && !e.isSpectator() && e.position().subtract(s.at).horizontalDistance() <= RADIUS)) {
				if (e == ctx.caster() || LifeThreadSpell.friendly(ctx.caster(), e)) {
					for (Mark m : Mark.values()) { // elle purifie : aucune marque ne reste sur les siens
						Combat.unmark(e, m);
					}
					if (heals && e.getHealth() < e.getMaxHealth()) {
						e.heal(Colosseum.decides(e) ? HEAL_ARENA : HEAL);
						Vec3 c = e.getBoundingBox().getCenter();
						level.sendParticles(ArcanumParticles.of(ArcanumParticles.MOTE_OUT, 0xBFFFE0, 1F), c.x, c.y, c.z, 6, 0.3, 0.5, 0.3, 0.03);
					}
				} else if (ctx.canAffect(e)) {
					Combat.unmark(e, Mark.BURNING);
					if (heals && t > 0 && e.is(EntityTypeTags.UNDEAD)) { // l'eau claire les ronge
						e.damageCooldownTime = 0;
						Vec3 still = e.getDeltaMovement();
						ctx.damage(e, BURN);
						e.setDeltaMovement(still); // une pluie ne pousse personne : sinon elle les chasse hors du nuage
						Vec3 c = e.getBoundingBox().getCenter();
						level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 3, 0.25, 0.4, 0.25, 0.02);
					}
					Combat.mark(e, Mark.WET, WET); // après les dégâts, qui posent la même marque pour plus longtemps
				}
			}
		}
		if (t % 20 == 1) {
			water(ctx, s, t);
		}
	}

	/** Éteint les feux, fait pousser une culture sur dix, remplit les chaudrons. */
	private static void water(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		BlockPos c = BlockPos.containing(s.at);
		int r = (int) RADIUS;
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -3, -r), c.offset(r, (int) Math.min(6, s.high), r))) {
			if (p.distToCenterSqr(s.at.x, p.getY() + 0.5, s.at.z) > RADIUS * RADIUS || !level.isLoaded(p)) {
				continue;
			}
			BlockState b = level.getBlockState(p);
			if (b.isAir()) {
				continue;
			}
			BlockPos at = p.immutable();
			if (b.getBlock() instanceof BaseFireBlock) {
				if (ctx.edits().set(at, Blocks.AIR.defaultBlockState())) {
					level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 0.4, at.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.02);
				}
			} else if (b.getBlock() instanceof CropBlock crop) {
				if (t == 1 && !crop.isMaxAge(b) && level.getRandom().nextInt(10) == 0) {
					ctx.edits().set(at, crop.getStateForAge(crop.getAge(b) + 1));
				}
			} else if (t % 60 == 1 && b.is(Blocks.CAULDRON)) {
				ctx.edits().set(at, Blocks.WATER_CAULDRON.defaultBlockState());
			} else if (t % 60 == 1 && b.is(Blocks.WATER_CAULDRON) && b.getValue(LayeredCauldronBlock.LEVEL) < 3) {
				ctx.edits().set(at, b.setValue(LayeredCauldronBlock.LEVEL, b.getValue(LayeredCauldronBlock.LEVEL) + 1));
			}
		}
	}

	private static void stop(SpellContext ctx, State s) {
		for (FxModel m : new FxModel[] { s.rain, s.ripples }) {
			if (m != null) {
				m.close(8);
			}
		}
		if (s.ring != null) {
			s.ring.close(16);
		}
		if (!s.chased) { // un petit arc-en-ciel, tourné vers le lanceur
			Vec3 to = ctx.caster().position().subtract(s.at);
			float yaw = (float) Math.atan2(to.x, to.z);
			s.bow = ctx.fx().model("rain_bow", s.at.add(0, 3, 0), new Matrix4f().rotateY(yaw).scale(0.6F), 0xFFFFFF, 5F);
			if (s.bow != null) {
				s.bow.interpolation(10).pose(new Matrix4f().rotateY(yaw).scale(4F));
			}
			SpellFx.ownSound(ctx.level(), s.at.add(0, 1, 0), "clear_rain.harp", 1.1F, 1F);
		}
	}

	/** Un sort vient d'être lancé : un vent qui traverse le nuage le chasse. */
	public static void noted(SpellContext wind) {
		String id = wind.spell().id().getPath();
		if (OPEN.isEmpty() || !id.equals("gust") && !id.equals("wind_crescent")) {
			return;
		}
		Vec3 eye = wind.caster().getEyePosition();
		Vec3 look = wind.caster().getLookAngle();
		for (SpellContext ctx : OPEN) {
			State s = ctx.state();
			Vec3 c = s.at.add(0, s.high, 0);
			if (ctx.level() == wind.level() && !s.chased && ctx.activeTicks() < s.end && ThunderDragonSpell.distToSegment(c, eye, eye.add(look.scale(id.equals("gust") ? 16 : 32))) < 5) {
				s.chased = true;
				s.drift = new Vec3(look.x, 0, look.z).normalize().scale(0.5);
				s.end = Math.max(ctx.activeTicks() + 1, s.end - CHASED);
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, 0xE8F1F7, 1.4F), true, true, c.x, c.y, c.z, 20, 3, 0.6, 3, 0.3);
			}
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		OPEN.remove(ctx);
	}
}
