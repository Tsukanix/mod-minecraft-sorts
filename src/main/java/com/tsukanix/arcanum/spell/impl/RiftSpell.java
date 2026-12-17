package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Faille (docs/DESIGN-SORTS.md §7.3, n° 10) — SEQUENCE. Inspiré de « Cleave ».
 * Appui : phase de tracé (5 s max). Le lanceur est immobilisé, les entités autour très ralenties.
 * Chaque clic gauche pose un point visé ; deux points font une ligne (3 lignes max).
 * Relâcher : chaque ligne devient un plan vertical (hauteur 6) qui tranche entités et blocs ;
 * ce qui ne repose plus sur rien au-dessus d'une coupe tombe.
 */
public class RiftSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(40, 40, 0, 300, 0, 0, 0, 0, 48);
	static final int MAX_TRACE_TICKS = 100;
	static final int MAX_LINES = 3;
	static final double SLOW_RADIUS = 24;
	static final int CUT_HEIGHT = 6;
	static final float CUT_DAMAGE = 14;
	static final int MAX_FALLING = 200;

	public RiftSpell() {
		super(Arcanum.id("rift"));
	}

	@Override
	public CastMode mode() {
		return CastMode.SEQUENCE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ctx.setState(new ArrayList<Vec3>());
		SpellFx.sound(ctx.level(), ctx.caster().position(), "block.beacon.power_select", 1.0F, 1.8F);
	}

	@Override
	public void onSecondary(SpellContext ctx) {
		List<Vec3> points = ctx.state();
		if (ctx.isHeld() && points.size() < MAX_LINES * 2) {
			points.add(ctx.aimHit(STATS.range()).getLocation());
			SpellFx.sound(ctx.level(), ctx.caster().position(), "block.amethyst_block.hit", 1.0F, 1.5F + points.size() * 0.1F);
		}
	}

	@Override
	public void onTick(SpellContext ctx) {
		if (!ctx.isHeld()) {
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		List<Vec3> points = ctx.state();

		// Immobilisation du lanceur et ralentissement des autres.
		caster.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 5, 9, false, false));
		if (ctx.heldTicks() % 10 == 1) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(SLOW_RADIUS),
					e -> e != caster && e.isAlive())) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 15, 3, false, false));
			}
		}

		// Aperçu : points posés, lignes complètes, et le point visé.
		for (int i = 0; i < points.size(); i++) {
			Vec3 p = points.get(i);
			level.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 0.5, p.z, 1, 0, 0, 0, 0);
			if (i % 2 == 1) {
				line(level, points.get(i - 1), p);
			}
		}
		Vec3 aim = ctx.aimHit(STATS.range()).getLocation();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, aim.x, aim.y + 0.3, aim.z, 2, 0.05, 0.05, 0.05, 0);

		if (ctx.heldTicks() >= MAX_TRACE_TICKS) {
			cut(ctx);
			ctx.end();
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		cut(ctx);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		ctx.caster().removeEffect(MobEffects.SLOWNESS);
	}

	private void cut(SpellContext ctx) {
		List<Vec3> points = ctx.state();
		if (points == null || points.size() < 2) {
			ctx.cancel();
			return;
		}
		if (!ctx.spendMana(STATS.manaMin())) {
			ctx.cancel();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		var source = level.damageSources().indirectMagic(caster, caster);
		Set<LivingEntity> hit = new HashSet<>();
		Set<Long> columns = new HashSet<>();
		int topY = Integer.MIN_VALUE;

		for (int i = 1; i < points.size(); i += 2) {
			Vec3 a = points.get(i - 1);
			Vec3 b = points.get(i);
			int baseY = (int) Math.floor(Math.min(a.y, b.y)) - 1;
			topY = Math.max(topY, baseY + CUT_HEIGHT);
			double len = a.distanceTo(b);
			for (double t = 0; t <= len; t += 0.5) {
				Vec3 p = len == 0 ? a : a.add(b.subtract(a).scale(t / len));
				for (int y = baseY; y < baseY + CUT_HEIGHT; y++) {
					BlockPos pos = BlockPos.containing(p.x, y, p.z);
					if (columns.add(pos.asLong())) {
						ctx.edits().destroy(pos);
					}
				}
				// Un seul paquet de particules par bloc de ligne (pas un par bloc coupé).
				if (t % 1.0 == 0) {
					level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, baseY + CUT_HEIGHT / 2.0, p.z, 3, 0.1, CUT_HEIGHT / 3.0, 0.1, 0);
				}
				hit.addAll(level.getEntitiesOfClass(LivingEntity.class,
					new AABB(p.x - 0.6, baseY, p.z - 0.6, p.x + 0.6, baseY + CUT_HEIGHT, p.z + 0.6), e -> e != caster && e.isAlive()));
			}
		}
		for (LivingEntity e : hit) {
			e.hurtServer(level, source, CUT_DAMAGE);
		}

		// Ce qui ne repose plus sur rien au-dessus des coupes tombe.
		int falling = 0;
		Set<Long> seenColumns = new HashSet<>();
		for (long packed : columns) {
			BlockPos cut = BlockPos.of(packed);
			if (!seenColumns.add(BlockPos.asLong(cut.getX(), 0, cut.getZ()))) {
				continue;
			}
			for (int y = topY; y < topY + 24 && falling < MAX_FALLING; y++) {
				BlockPos pos = new BlockPos(cut.getX(), y, cut.getZ());
				if (level.getBlockState(pos).isAir()) {
					continue;
				}
				if (level.getBlockState(pos.below()).isAir() && ctx.edits().fall(pos)) {
					falling++;
				}
			}
		}
		SpellFx.sound(level, caster.position(), "entity.player.attack.sweep", 1.5F, 0.5F);
		SpellFx.sound(level, caster.position(), "block.glass.break", 1.0F, 0.6F);
	}

	private static void line(ServerLevel level, Vec3 a, Vec3 b) {
		double len = a.distanceTo(b);
		for (double t = 0; t <= len; t += 0.7) {
			Vec3 p = len == 0 ? a : a.add(b.subtract(a).scale(t / len));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y + 0.5, p.z, 1, 0, 0, 0, 0);
		}
	}
}
