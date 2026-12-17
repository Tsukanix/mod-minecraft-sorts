package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.SpellWorldEdits;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Stase (docs/DESIGN-SORTS.md §7.3, n° 9) — appui bref ou maintien. Inspiré de « Time ».
 * Appui bref (&lt; 6 ticks) : fige toutes les entités dans un rayon de 16 pendant 6 s (le lanceur bouge librement).
 * Maintien : rembobine les changements de blocs faits par les sorts (journal de SpellWorldEdits), rayon 32.
 *
 * <p>Techniquement en mode SEQUENCE (actif tant qu'on maintient) : le sort paie lui-même selon le cas.
 */
public class StasisSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(30, 30, 0, 400, 0, 0, 0, 0, 16);
	static final int TAP_TICKS = 6;
	static final int FREEZE_TICKS = 120;
	static final double FREEZE_RADIUS = 16;
	static final float REWIND_MANA_PER_TICK = 2;
	static final double REWIND_RADIUS = 32;
	static final int REWIND_BLOCKS_PER_TICK = 64;

	public StasisSpell() {
		super(Arcanum.id("stasis"));
	}

	@Override
	public CastMode mode() {
		return CastMode.SEQUENCE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private record Frozen(Entity entity, Vec3 pos, Vec3 velocity, boolean noGravity, boolean noAi) {
	}

	private static final class State {
		final List<Frozen> frozen = new ArrayList<>();
		int freezeLeft = -1;
		boolean rewound;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ctx.setState(new State());
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();

		if (ctx.isHeld()) {
			if (ctx.heldTicks() < TAP_TICKS) {
				return;
			}
			// Maintien : rembobinage.
			if (!ctx.spendMana(REWIND_MANA_PER_TICK)) {
				ctx.end();
				return;
			}
			s.rewound = true;
			int n = SpellWorldEdits.rewind(level, caster.position(), REWIND_RADIUS, REWIND_BLOCKS_PER_TICK);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, caster.getX(), caster.getY() + 1, caster.getZ(), 10 + n, 3, 1.5, 3, 0.05);
			if (ctx.heldTicks() % 10 == 0) {
				SpellFx.sound(level, caster.position(), "block.beacon.ambient", 0.8F, 2.0F);
			}
			return;
		}

		// Gel en cours.
		if (s.freezeLeft-- <= 0) {
			ctx.end();
			return;
		}
		for (Frozen f : s.frozen) {
			Entity e = f.entity();
			if (!e.isAlive()) {
				continue;
			}
			e.setDeltaMovement(Vec3.ZERO);
			if (e instanceof ServerPlayer player) {
				player.teleportTo(f.pos().x, f.pos().y, f.pos().z);
			} else {
				e.setPos(f.pos());
			}
			if (s.freezeLeft % 10 == 0) {
				level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 2, 0.3, 0.3, 0.3, 0);
			}
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		if (s.rewound || ctx.heldTicks() >= TAP_TICKS) {
			ctx.end();
			return;
		}
		// Appui bref : figer.
		if (!ctx.spendMana(STATS.manaMin())) {
			ctx.cancel();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		for (Entity e : level.getEntities(caster, new AABB(caster.position(), caster.position()).inflate(FREEZE_RADIUS),
				e -> e.isAlive() && e.distanceTo(caster) <= FREEZE_RADIUS)) {
			boolean noAi = e instanceof Mob mob && mob.isNoAi();
			s.frozen.add(new Frozen(e, e.position(), e.getDeltaMovement(), e.isNoGravity(), noAi));
			e.setNoGravity(true);
			if (e instanceof Mob mob) {
				mob.setNoAi(true);
			}
		}
		s.freezeLeft = FREEZE_TICKS;
		ctx.keepAlive();
		level.sendParticles(ParticleTypes.END_ROD, caster.getX(), caster.getY() + 1, caster.getZ(), 120, 6, 2, 6, 0.02);
		SpellFx.sound(level, caster.position(), "block.bell.resonate", 1.2F, 0.6F);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		for (Frozen f : s.frozen) {
			Entity e = f.entity();
			e.setNoGravity(f.noGravity());
			if (e instanceof Mob mob) {
				mob.setNoAi(f.noAi());
			}
			e.setDeltaMovement(f.velocity());
		}
		s.frozen.clear();
	}
}
