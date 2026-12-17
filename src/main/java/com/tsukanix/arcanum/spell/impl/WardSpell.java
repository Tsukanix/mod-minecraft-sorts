package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.Wards;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Égide (vague 10, demande de Tsukanix) — TAP. Une bulle de protection de {@link Wards#RADIUS} blocs de rayon s'ouvre
 * autour du lanceur et le suit pendant 30 s : personne n'y subit de dégâts, et aucun sort n'y casse de bloc (voir
 * {@link Wards}).
 *
 * <p>Mise en scène : la bulle s'ouvre depuis le lanceur en une seconde (ondes d'étincelles qui grandissent), un cercle
 * hexagonal au sol et une couronne au sommet la suivent, et sa surface est faite d'alvéoles qui scintillent. Elle
 * clignote pendant ses 3 dernières secondes. Le sort lui-même se termine après l'ouverture : on peut lancer d'autres
 * sorts depuis l'intérieur.
 */
public class WardSpell extends Spell {
	private static final SpellStats STATS = SpellStats.tap(40, 600, 0); // vague 12 : 30 s de recharge sur son bâton
	/** Le sort reste actif le temps que la bulle s'ouvre. */
	static final int RAISE_TICKS = 20;

	public WardSpell() {
		super(Arcanum.id("ward"));
	}

	@Override
	public CastMode mode() {
		return CastMode.TAP;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ServerPlayer caster = ctx.caster();
		ServerLevel level = ctx.level();
		Wards.raise(caster, ctx.color());
		ctx.keepAlive();
		Vec3 c = caster.position().add(0, 1, 0);
		ScreenFx.flash(level, c, 16, 0.2F, ctx.color());
		SpellFx.sound(level, c, "block.beacon.activate", 1.2F, 1.4F);
		SpellFx.sound(level, c, "block.respawn_anchor.charge", 1.0F, 1.2F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		int t = ctx.activeTicks();
		if (t % 4 == 2) {
			// Onde d'ouverture : une coquille d'étincelles qui grandit jusqu'au bord de la bulle.
			double r = Wards.RADIUS * Math.min(1.0, (t + 2) / (double) RAISE_TICKS);
			ParticleShapes.sphere(ctx.level(), ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1.1F),
				ctx.caster().position().add(0, 1, 0), r, 28);
		}
		if (t >= RAISE_TICKS) {
			SpellFx.sound(ctx.level(), ctx.caster().position(), "block.amethyst_block.resonate", 1.0F, 1.5F);
			ctx.end();
		}
	}
}
