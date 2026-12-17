package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Dôme des lames (docs/DESIGN-SORTS.md §7.3, n° 11) — SEQUENCE. Inspiré de « Shrine ».
 * Maintenir 1 s élève un dôme rouge sombre (rayon 12) autour du lanceur. Clic gauche pendant le maintien = rythme rapide.
 * Relâcher valide : pendant 8 s, des coupes frappent tout ce qui est dans le dôme (sauf le lanceur).
 */
public class BladeDomeSpell extends Spell {
	/** Mise en scène (#37) : anneaux empilés en dôme (angle depuis l'horizon, degrés). */
	private static final double[] RING_ANGLES = {0, 28, 52, 72};
	private static final SpellStats STATS = new SpellStats(35, 50, 0, 600, 20, 20, 0, 0, 12);
	static final double RADIUS = 12;
	static final float SLOW_MANA = 35;
	static final float FAST_MANA = 50;
	static final int SLOW_INTERVAL = 20;
	static final int FAST_INTERVAL = 6;
	static final int DURATION = 160;
	static final float CUT_DAMAGE = 3;

	public BladeDomeSpell() {
		super(Arcanum.id("blade_dome"));
	}

	@Override
	public CastMode mode() {
		return CastMode.SEQUENCE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Dome {
		Vec3 center;
		boolean fast;
		int left = -1;
		final List<MagicCircle> rings = new ArrayList<>();
		int flashIndex;
	}

	@Override
	public void onPress(SpellContext ctx) {
		Dome d = new Dome();
		d.center = ctx.caster().position();
		for (int i = 0; i < RING_ANGLES.length; i++) {
			MagicCircle ring = ctx.fx().groundCircle(d.center, 0.5F, ctx.color());
			if (ring != null) {
				d.rings.add(ring.setSpin(i % 2 == 0 ? 3F : -3F));
			}
		}
		ctx.setState(d);
	}

	@Override
	public void onSecondary(SpellContext ctx) {
		Dome d = ctx.state();
		if (ctx.isHeld() && !d.fast) {
			d.fast = true;
			SpellFx.sound(ctx.level(), ctx.caster().position(), "item.trident.riptide_3", 0.8F, 1.6F);
			for (MagicCircle ring : d.rings) {
				ring.setCharge(1F).flash();
			}
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Dome d = ctx.state();
		if (ctx.heldTicks() < STATS.chargeTicks()) {
			ctx.cancel();
			return;
		}
		if (!ctx.spendMana(d.fast ? FAST_MANA : SLOW_MANA)) {
			ctx.cancel();
			return;
		}
		d.center = ctx.caster().position();
		d.left = DURATION;
		ctx.keepAlive();
		placeRings(d, RADIUS);
		for (MagicCircle ring : d.rings) {
			ring.flash();
		}
		SpellFx.sound(ctx.level(), d.center, "block.respawn_anchor.charge", 1.2F, 0.6F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		Dome d = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();

		if (ctx.isHeld()) {
			// Le dôme monte pendant la première seconde.
			d.center = caster.position();
			placeRings(d, RADIUS * Math.max(0.1, ctx.charge()));
			drawDome(level, d.center, RADIUS * ctx.charge(), 30, d.fast);
			return;
		}
		if (d.left-- <= 0) {
			ctx.end();
			return;
		}
		drawDome(level, d.center, RADIUS, 40, d.fast);
		if (d.left % (d.fast ? FAST_INTERVAL : SLOW_INTERVAL) != 0) {
			return;
		}

		// Une coupe : un anneau du dôme éclate à tour de rôle.
		if (!d.rings.isEmpty()) {
			d.rings.get(d.flashIndex++ % d.rings.size()).flash();
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(d.center, d.center).inflate(RADIUS),
				e -> ctx.canAffect(e) && e.position().distanceTo(d.center) <= RADIUS)) {
			e.setInvulnerableTime(0); // le rythme rapide doit vraiment toucher toutes les 6 ticks
			ctx.damage(e, CUT_DAMAGE);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, ctx.color(), 1.2F), e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 1, 0, 0, 0, 0);
		}
		BlockPos c = BlockPos.containing(d.center);
		int r = (int) RADIUS;
		for (int i = 0; i < 40; i++) {
			BlockPos p = c.offset(level.getRandom().nextInt(2 * r + 1) - r, level.getRandom().nextInt(7) - 2, level.getRandom().nextInt(2 * r + 1) - r);
			BlockState state = level.getBlockState(p);
			if (!state.isAir() && (state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(BlockTags.CROPS) || state.is(BlockTags.FLOWERS)
						|| state.is(BlockTags.LOGS) || state.is(BlockTags.WOOL) || state.is(BlockTags.IMPERMEABLE))
					&& state.getFluidState().isEmpty() && Vec3.atCenterOf(p).distanceTo(d.center) <= RADIUS) {
				ctx.edits().destroy(p);
			}
		}
		SpellFx.sound(level, d.center, "entity.player.attack.sweep", 1.0F, d.fast ? 1.6F : 0.9F);
	}

	private static void placeRings(Dome d, double radius) {
		for (int i = 0; i < d.rings.size(); i++) {
			double phi = Math.toRadians(RING_ANGLES[i]);
			d.rings.get(i).moveTo(d.center.add(0, radius * Math.sin(phi) + 0.08, 0)).setRadius((float) (radius * Math.cos(phi)));
		}
	}

	private static void drawDome(ServerLevel level, Vec3 c, double radius, int count, boolean fast) {
		if (radius < 0.5) {
			return;
		}
		var random = level.getRandom();
		for (int i = 0; i < count; i++) {
			double theta = random.nextDouble() * Math.PI * 2;
			double phi = random.nextDouble() * Math.PI / 2;
			level.sendParticles(fast ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.CRIMSON_SPORE,
				c.x + radius * Math.cos(phi) * Math.cos(theta), c.y + radius * Math.sin(phi), c.z + radius * Math.cos(phi) * Math.sin(theta),
				1, 0, 0, 0, 0);
		}
		if (fast) {
			level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.2, c.z, 4, radius * 0.5, 0, radius * 0.5, 0);
		}
	}
}
