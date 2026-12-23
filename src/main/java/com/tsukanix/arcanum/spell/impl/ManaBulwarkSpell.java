package com.tsukanix.arcanum.spell.impl;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Rempart de mana (vague 14, demande de Tsukanix) — CHANNEL, tier 1. Tant qu'on maintient, la mana coule en continu
 * dans une carapace autour du lanceur :
 * <ul>
 * <li>il ne subit que {@link #TAKEN} des dégâts (80 % absorbés) ;</li>
 * <li>aucun effet négatif ne prend (poison, lenteur, cécité… : LivingEntityEffectMixin) ;</li>
 * <li>un coup qui le tuerait le laisse à un demi-cœur, contre {@link #SAVE_MANA} de mana : c'est ce qui permet de
 * survivre de justesse à un sort de tier 4. Sans assez de mana, pas de sauvetage.</li>
 * </ul>
 * Combos : si on change de sort sans relâcher, le rempart tient seul pendant qu'on en lance un autre.
 */
public class ManaBulwarkSpell extends Spell {
	/** 2 mana à l'ouverture, puis 0,4 par tick (8 par seconde), 30 s au plus. */
	private static final SpellStats STATS = SpellStats.channel(2, 0.4F, 600, 10, 0);
	/** Part des dégâts qui passe à travers le rempart. */
	public static final float TAKEN = 0.2F;
	/** Mana prise par un coup mortel évité. */
	public static final float SAVE_MANA = 20F;

	/** Lanceurs protégés → dernier tick de jeu où le rempart était tenu. */
	private static final Map<UUID, Long> ACTIVE = new ConcurrentHashMap<>();

	public ManaBulwarkSpell() {
		super(Arcanum.id("mana_bulwark"));
	}

	@Override
	public boolean interruptible() {
		return false; // c'est une protection
	}

	@Override
	public CastMode mode() {
		return CastMode.CHANNEL;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ServerPlayer caster = ctx.caster();
		ACTIVE.put(caster.getUUID(), ctx.level().getGameTime());
		MagicCircle circle = ctx.fx().circle("mana_bulwark", caster.position().add(0, 0.06, 0), new Vec3(0, 1, 0), 1.6F, ctx.color());
		if (circle != null) {
			circle.flash().setSpin(3F);
		}
		ctx.setState(circle);
		SpellFx.sound(ctx.level(), caster.position(), "block.beacon.activate", 0.8F, 1.6F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		if (!ctx.isHeld()) {
			ctx.end();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		ACTIVE.put(caster.getUUID(), level.getGameTime());
		MagicCircle circle = ctx.state();
		if (circle != null && !circle.isRemoved()) {
			circle.moveTo(caster.position().add(0, 0.06, 0)).setCharge(1F);
		}
		if (ctx.heldTicks() % 4 == 0) {
			// Coque de mana : un anneau qui monte le long du corps, sans gêner la vue (sous les yeux).
			double h = (ctx.heldTicks() / 4 % 6) * 0.25;
			ParticleShapes.ring(level, SpellColors.dust(ctx.color(), 0.9F), caster.position().add(0, 0.1 + h, 0), 0.9, 14,
				ctx.heldTicks() * 0.1);
		}
		if (ctx.heldTicks() % 3 == 0) {
			shell(level, caster, ctx.color());
			// Les autres voient une bulle bien lisible de loin ; le lanceur garde sa vue dégagée.
			double turn = ctx.heldTicks() * 0.12;
			for (ServerPlayer other : level.players()) {
				if (other != caster && other.distanceToSqr(caster) < 80 * 80) {
					for (int i = 0; i < 6; i++) {
						double a = turn + i * Math.PI / 3;
						double up = Math.sin(turn * 0.7 + i) * 0.9;
						double r = 1.5 * Math.sqrt(1 - up * up * 0.6);
						level.sendParticles(other, com.tsukanix.arcanum.particle.ArcanumParticles.of(com.tsukanix.arcanum.particle.ArcanumParticles.GLOW, ctx.color(), 2F), true, true,
							caster.getX() + Math.cos(a) * r, caster.getY() + 1 + up, caster.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
					}
				}
			}
		}
		if (ctx.heldTicks() % 20 == 0) {
			SpellFx.sound(level, caster.position(), "block.beacon.ambient", 0.5F, 1.8F);
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		ACTIVE.remove(ctx.caster().getUUID());
		MagicCircle circle = ctx.state();
		if (circle != null && !circle.isRemoved()) {
			circle.close(8);
		}
	}

	/**
	 * Carapace : quelques alvéoles hexagonales (celles de l'Égide, teintées bleu mana) qui scintillent sur une sphère
	 * de 1,4 bloc autour du lanceur. Jamais dans le cône du regard, pour garder la vue dégagée.
	 */
	private static void shell(ServerLevel level, ServerPlayer caster, int color) {
		var random = level.getRandom();
		Vec3 center = caster.position().add(0, 1.0, 0);
		Vec3 look = caster.getLookAngle();
		for (int i = 0; i < 4; i++) {
			Vec3 d = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.8, random.nextGaussian()).normalize();
			if (d.dot(look) > 0.55) {
				continue;
			}
			Vec3 p = center.add(d.scale(1.4));
			level.sendParticles(com.tsukanix.arcanum.particle.ArcanumParticles.of(com.tsukanix.arcanum.particle.ArcanumParticles.WARD, color, 0.8F),
				p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
	}

	/** Coup absorbé : la carapace s'illumine (éclat d'alvéoles là où le coup arrive, tintement). */
	private static void flare(ServerLevel level, ServerPlayer player) {
		Vec3 c = player.position().add(0, 1.0, 0);
		ParticleShapes.burst(level, com.tsukanix.arcanum.particle.ArcanumParticles.of(com.tsukanix.arcanum.particle.ArcanumParticles.WARD, 0x7AA8FF, 1.0F), c, 14, 0.25);
		SpellFx.sound(level, player.position(), "block.amethyst_block.hit", 0.9F, 1.4F);
	}

	public static boolean guarded(LivingEntity e) {
		Long t = ACTIVE.get(e.getUUID());
		return t != null && e.level().getGameTime() - t <= 2;
	}

	/**
	 * Dégâts après le rempart (appelé au début de {@code hurtServer}). Les dégâts qui ignorent l'invulnérabilité
	 * ({@code /kill}, vide) passent tels quels.
	 */
	public static float absorb(LivingEntity target, DamageSource source, float damage) {
		if (damage <= 0 || !(target instanceof ServerPlayer player) || !guarded(player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return damage;
		}
		float taken = damage * TAKEN;
		flare((ServerLevel) player.level(), player);
		float life = player.getHealth() + player.getAbsorptionAmount();
		if (taken >= life && com.tsukanix.arcanum.arena.Colosseum.canBeSaved(player) && Mana.trySpend(player, SAVE_MANA)) {
			com.tsukanix.arcanum.arena.Colosseum.saved(player);
			taken = Math.max(0F, life - 1F); // un demi-cœur
			ServerLevel level = (ServerLevel) player.level();
			Vec3 at = player.position().add(0, 1, 0);
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y, at.z, 40, 0.4, 0.6, 0.4, 0.4);
			SpellFx.sound(level, player.position(), "item.totem.use", 0.6F, 1.6F);
			SpellFx.sound(level, player.position(), "block.amethyst_block.break", 1.0F, 0.6F);
		}
		return taken;
	}
}
