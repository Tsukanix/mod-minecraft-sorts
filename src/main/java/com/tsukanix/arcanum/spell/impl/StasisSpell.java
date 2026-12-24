package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.fx.BlockDebris;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.EntityHold;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.SpellWorldEdits;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Stase (docs/DESIGN-SORTS.md §7.3, n° 9) — appui bref ou maintien. Inspiré de « Time ».
 * Appui bref (&lt; 6 ticks) : fige toutes les entités dans un rayon de 16 pendant 6 s (le lanceur bouge librement).
 * Maintien : rembobine les changements de blocs faits par les sorts (journal de SpellWorldEdits), rayon 32.
 *
 * <p>Mise en scène (#37) : gel = immense cadran au sol (rayon 16) qui tourne à peine, et un petit cercle figé
 * au-dessus de chaque entité gelée ; rembobinage = cadran qui tourne à l'envers et blocs qui reviennent en volant.
 *
 * <p>Techniquement en mode SEQUENCE (actif tant qu'on maintient) : le sort paie lui-même selon le cas.
 */
public class StasisSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(30, 30, 0, 400, 0, 0, 0, 0, 16);
	static final int TAP_TICKS = 6;
	static final int FREEZE_TICKS = 120;
	static final double FREEZE_RADIUS = 16;
	static final int MAX_FROZEN = 128;
	static final float REWIND_MANA_PER_TICK = 2;
	static final double REWIND_RADIUS = 32;
	static final int REWIND_BLOCKS_PER_TICK = 64;
	static final int MAX_HALOS = 8;
	static final int MAX_RETURNING_PER_TICK = 4;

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

	private record Frozen(Entity entity, Vec3 pos, Vec3 velocity) {
	}

	private static final class State {
		final List<Frozen> frozen = new ArrayList<>();
		int freezeLeft = -1;
		boolean rewound;
		MagicCircle dial;
		final List<MagicCircle> halos = new ArrayList<>();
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
			if (s.dial == null) {
				s.dial = ctx.fx().groundCircle(caster.position().add(0, 0.08, 0), 6F, ctx.color());
				if (s.dial != null) {
					s.dial.setSpin(-6F).setCharge(1F); // le temps recule
				}
			} else {
				s.dial.moveTo(caster.position().add(0, 0.08, 0));
			}
			int[] returning = {0};
			int n = SpellWorldEdits.rewind(level, caster.position(), REWIND_RADIUS, REWIND_BLOCKS_PER_TICK, (pos, state) -> {
				if (returning[0]++ < MAX_RETURNING_PER_TICK && !state.isAir()) {
					// Le bloc restauré « revient » : une image du bloc vole jusqu'à sa place.
					Vec3 to = Vec3.atCenterOf(pos);
					Vec3 from = to.add((level.getRandom().nextDouble() - 0.5) * 6, 3 + level.getRandom().nextDouble() * 3,
						(level.getRandom().nextDouble() - 0.5) * 6);
					BlockDebris d = ctx.fx().debrisTo(state, from, to, 10, 0.95F);
					if (d != null) {
						d.swirl(-180F);
					}
				}
			});
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.RUNE, ctx.color(), 1F), caster.getX(), caster.getY() + 1, caster.getZ(), 10 + n, 3, 1.5, 3, 0.05);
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
			if (!e.isAlive() || e instanceof LivingEntity l && !Control.hold(l, ctx)) {
				continue;
			}
			e.setDeltaMovement(Vec3.ZERO);
			if (e instanceof ServerPlayer player) {
				player.teleportTo(f.pos().x, f.pos().y, f.pos().z);
			} else {
				e.setPos(f.pos());
			}
			if (s.freezeLeft == 20) {
				for (MagicCircle halo : s.halos) {
					halo.setSpin(4F); // le temps reprend : les cercles se remettent à tourner
				}
			}
			if (s.freezeLeft % 10 == 0) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1F), e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 2, 0.3, 0.3, 0.3, 0);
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
				e -> ctx.canAffect(e) && e.distanceTo(caster) <= FREEZE_RADIUS
					&& !(e instanceof LivingEntity l && Control.immune(l)))) {
			if (s.frozen.size() >= MAX_FROZEN) {
				break;
			}
			s.frozen.add(new Frozen(e, e.position(), e.getDeltaMovement()));
			// EntityHold : retour à la normale garanti, même si le serveur s'arrête pendant le gel.
			EntityHold.noGravity(e);
			EntityHold.freezeAi(e);
		}
		s.freezeLeft = Colosseum.stasisTicks(caster, FREEZE_TICKS);
		ctx.keepAlive();
		ScreenFx.flash(level, caster.position(), FREEZE_RADIUS * 2, 0.35F, 0xFFE9A0);
		ScreenFx.vignette(level, caster.position(), FREEZE_RADIUS, 0.45F, 0x6A5520, s.freezeLeft);
		// Cadran géant au sol, quasi immobile : le temps est arrêté.
		s.dial = ctx.fx().groundCircle(caster.position().add(0, 0.08, 0), (float) FREEZE_RADIUS, ctx.color());
		if (s.dial != null) {
			s.dial.setSpin(0.4F).flash();
		}
		for (Frozen f : s.frozen) {
			if (s.halos.size() >= MAX_HALOS) {
				break;
			}
			Entity e = f.entity();
			MagicCircle halo = ctx.fx().groundCircle(e.position().add(0, e.getBbHeight() + 0.4, 0), 0.6F, ctx.color());
			if (halo != null) {
				s.halos.add(halo.setSpin(0F));
			}
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.RUNE, ctx.color(), 1.2F), caster.getX(), caster.getY() + 1, caster.getZ(), 120, 6, 2, 6, 0.02);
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
			EntityHold.release(e);
			e.setDeltaMovement(f.velocity());
		}
		s.frozen.clear();
	}
}
