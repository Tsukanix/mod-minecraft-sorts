package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.SpectralBlade;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Dôme des lames (docs/DESIGN-SORTS.md §7.3, n° 11) — SEQUENCE. Inspiré de « Shrine ».
 * Maintenir 1 s élève un dôme rouge sombre (rayon 12) autour du lanceur. Clic gauche pendant le maintien = rythme rapide.
 * Relâcher valide : pendant 8 s, des coupes frappent tout ce qui est dans le dôme (sauf le lanceur).
 * Il suit le lanceur ; dedans, les ennemis sont ralentis et ne peuvent plus sauter (demande de Tsukanix).
 */
public class BladeDomeSpell extends Spell {
	/** Mise en scène (#37) : anneaux empilés en dôme (angle depuis l'horizon, degrés). */
	private static final double[] RING_ANGLES = {0, 28, 52, 72};
	/** Vague 6 : couronnes d'épées lumineuses sur le dôme : {angle depuis l'horizon (°), nombre d'épées}. */
	private static final double[][] BLADE_TIERS = {{12, 10}, {38, 7}, {64, 3}};
	static final float BLADE_SCALE = 2.6F;
	/** Durée d'un coup d'épée (aller-retour vers la cible). */
	static final int STRIKE_TICKS = 12;
	static final int MAX_STRIKES = 8;
	/** Inclinaison des épées vers le bas pendant qu'elles tournent (degrés). */
	private static final double BLADE_TILT = 25;
	private static final SpellStats STATS = new SpellStats(35, 50, 0, 600, 20, 20, 0, 0, 12);
	static final double RADIUS = 12;
	static final float SLOW_MANA = 35;
	static final float FAST_MANA = 50;
	static final int SLOW_INTERVAL = 20;
	static final int FAST_INTERVAL = 6;
	static final int DURATION = 160;
	/** Lenteur III dans le dôme. */
	static final int SLOW = 2;
	private static final Identifier NO_JUMP = Arcanum.id("blade_dome_no_jump");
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
		final List<SpectralBlade> blades = new ArrayList<>();
		/** Rotation des couronnes d'épées (degrés). */
		float spin;
		int strikeIndex;
		/** Créatures qui ne peuvent plus sauter. */
		final Set<LivingEntity> held = new HashSet<>();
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
		int bladeCount = 0;
		for (double[] tier : BLADE_TIERS) {
			bladeCount += (int) tier[1];
		}
		for (int i = 0; i < bladeCount; i++) {
			SpectralBlade blade = ctx.fx().blade(d.center.add(0, 1, 0), new Vec3(0, 1, 0), 0.3F, ctx.color());
			if (blade != null) {
				d.blades.add(blade);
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
			d.spin += 2.5F;
			placeBlades(d, RADIUS * Math.max(0.15, ctx.charge()), BLADE_SCALE * (float) Math.max(0.3, ctx.charge()));
			drawDome(level, d.center, RADIUS * ctx.charge(), 30, d.fast);
			return;
		}
		if (d.left-- <= 0) {
			ctx.end();
			return;
		}
		d.center = caster.position();
		placeRings(d, RADIUS);
		pin(ctx, d);
		drawDome(level, d.center, RADIUS, 20, d.fast);
		d.spin += d.fast ? 3.5F : 1.5F;
		placeBlades(d, RADIUS, BLADE_SCALE);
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
			strike(d, e.position().add(0, e.getBbHeight() / 2, 0)); // une épée fond sur la cible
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
				if (ctx.edits().destroy(p) && level.getRandom().nextInt(6) == 0) {
					strike(d, Vec3.atCenterOf(p)); // quelques épées tranchent aussi le décor
				}
			}
		}
		SpellFx.sound(level, d.center, "entity.player.attack.sweep", 1.0F, d.fast ? 1.6F : 0.9F);
	}

	/** Ralentit et cloue au sol ce qui est dans le dôme ; rend le saut à ce qui en sort. */
	private static void pin(SpellContext ctx, Dome d) {
		Set<LivingEntity> inside = new HashSet<>(ctx.level().getEntitiesOfClass(LivingEntity.class,
			new AABB(d.center, d.center).inflate(RADIUS), e -> ctx.canAffect(e) && e.position().distanceTo(d.center) <= RADIUS
				&& !ManaBulwarkSpell.guarded(e)));
		d.held.removeIf(e -> {
			if (inside.contains(e)) {
				return false;
			}
			freeJump(e);
			return true;
		});
		for (LivingEntity e : inside) {
			if (d.left % 5 == 0 || !d.held.contains(e)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 15, SLOW), ctx.caster());
			}
			var jump = e.getAttribute(Attributes.JUMP_STRENGTH);
			if (jump != null) {
				jump.addOrUpdateTransientModifier(new AttributeModifier(NO_JUMP, -1,
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
			d.held.add(e);
		}
	}

	/** Pris dans le dôme d'un ennemi : ni saut, ni bond, ni esquive de l'armure d'archimage (demande de Tsukanix). */
	public static boolean pinned(LivingEntity e) {
		var jump = e.getAttribute(Attributes.JUMP_STRENGTH);
		return jump != null && jump.hasModifier(NO_JUMP);
	}

	private static void freeJump(LivingEntity e) {
		var jump = e.getAttribute(Attributes.JUMP_STRENGTH);
		if (jump != null) {
			jump.removeModifier(NO_JUMP);
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		Dome d = ctx.state();
		if (d != null) {
			d.held.forEach(BladeDomeSpell::freeJump);
			d.held.clear();
		}
	}

	/**
	 * Couronnes d'épées : elles tournent autour du dôme, pointe dans le sens de la rotation et un peu vers le bas,
	 * plat tourné vers le centre (on voit toute la lame, de l'intérieur comme de l'extérieur).
	 */
	private static void placeBlades(Dome d, double radius, float scale) {
		int i = 0;
		double tilt = Math.toRadians(BLADE_TILT);
		for (int tier = 0; tier < BLADE_TIERS.length; tier++) {
			double phi = Math.toRadians(BLADE_TIERS[tier][0]);
			int n = (int) BLADE_TIERS[tier][1];
			double ringR = radius * Math.cos(phi) * 0.9;
			double h = radius * Math.sin(phi) * 0.9 + 0.8;
			int sense = tier % 2 == 0 ? 1 : -1;
			double base = sense * d.spin + tier * 17;
			for (int k = 0; k < n && i < d.blades.size(); k++, i++) {
				double a = Math.toRadians(base + k * 360.0 / n);
				double cos = Math.cos(a);
				double sin = Math.sin(a);
				Vec3 p = d.center.add(cos * ringR, h, sin * ringR);
				Vec3 tangent = new Vec3(-sin * sense, 0, cos * sense);
				Vec3 pointing = tangent.scale(Math.cos(tilt)).add(0, -Math.sin(tilt), 0);
				d.blades.get(i).aim(p, pointing).face(new Vec3(-cos, 0, -sin)).setScale(scale);
			}
		}
	}

	/** La prochaine épée libre fond sur {@code target} puis revient (au plus {@link #MAX_STRIKES} en vol). */
	private static void strike(Dome d, Vec3 target) {
		int flying = 0;
		for (SpectralBlade b : d.blades) {
			if (b.isStriking()) {
				flying++;
			}
		}
		for (int tries = 0; tries < d.blades.size() && flying < MAX_STRIKES; tries++) {
			SpectralBlade b = d.blades.get(d.strikeIndex++ % d.blades.size());
			if (!b.isStriking() && !b.isRemoved()) {
				b.strike(target, STRIKE_TICKS);
				return;
			}
		}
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
			level.sendParticles(fast ? SoftParticles.CRIMSON_SPORE : SoftParticles.CRIMSON_SPORE,
				c.x + radius * Math.cos(phi) * Math.cos(theta), c.y + radius * Math.sin(phi), c.z + radius * Math.cos(phi) * Math.sin(theta),
				1, 0, 0, 0, 0);
		}
		if (fast) {
			level.sendParticles(SoftParticles.FLAME, c.x, c.y + 0.2, c.z, 4, radius * 0.5, 0, radius * 0.5, 0);
		}
	}
}
