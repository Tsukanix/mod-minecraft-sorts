package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.Lightning;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.fx.BlackHoleDisc;
import com.tsukanix.arcanum.fx.BlockDebris;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.EntityHold;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gueule du vide (docs/DESIGN-SORTS.md §7.2, n° 6) — CHANNEL. Inspiré de « Singularity ».
 * Un trou noir fixe s'ouvre à l'endroit visé, attire les créatures et capture les blocs, puis recrache tout à la fermeture.
 * (Mode CHANNEL avec des chiffres de charge : on vise en tenant, il s'ouvre au relâchement.)
 *
 * <p>Mise en scène (#37) : deux cercles verticaux face au lanceur tournent en sens opposés et s'élargissent avec la force ;
 * les blocs arrachés tournent en spirale vers le centre avant de disparaître.
 *
 * <p>Vague 6 : le trou noir <b>capture tous les blocs des environs</b>, couche par couche depuis le centre, dans un rayon
 * qui grandit jusqu'à {@link #BLOCK_RADIUS} (seuls les blocs protégés résistent : bedrock, obsidienne, coffres…, voir
 * SpellWorldEdits). Des éclairs crépitent autour de l'horizon. À la fermeture, il recrache tout, regroupé en piles d'objets.
 *
 * <p>Vague 12 (demande de Tsukanix) : on <b>vise</b>. Tant qu'on maintient, une sphère apparaît à {@link #AIM_RANGE} blocs
 * dans la direction du regard et suit la visée ; le trou noir ne s'ouvre qu'<b>au relâchement</b>, à cet endroit, et vit
 * {@link #DURATION} ticks. Les créatures ne sont plus avalées : elles <b>tournoient autour</b> du trou en souffrant
 * ({@link #ORBIT_DAMAGE} par seconde), puis sont <b>projetées très haut</b> à la fermeture.
 */
public class VoidMawSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(30, 30, 20, 10, 120, 30);
	/** Distance de la sphère de visée. */
	static final double AIM_RANGE = 30;
	/** Durée de vie du trou noir après le relâchement. */
	static final int DURATION = 140;
	static final double ORBIT_RADIUS = 4.0;
	static final double ORBIT_SPEED = 0.7;
	static final float ORBIT_DAMAGE = 4.5F;
	static final int MAX_ORBITERS = 48;
	static final double LAUNCH_UP = 2.6;
	static final double LAUNCH_OUT = 1.0;
	static final double PULL_RADIUS = 10;
	static final double SWALLOW_RADIUS = 1.3;
	/** Rayon de capture final (atteint en {@link #GROW_TICKS}). */
	static final int BLOCK_RADIUS = 7;
	static final int GROW_TICKS = 60;
	/** Blocs capturés par tick au plus (budget #29 : 256 / joueur / tick). */
	static final int CAPTURE_PER_TICK = 24;
	/** Tout bloc cassable (la liste noire et les blocs à contenu restent refusés par SpellWorldEdits). */
	static final float CAPTURE_MAX_HARDNESS = 60F;
	/** Décalages de la sphère de capture, du centre vers l'extérieur. */
	private static final List<BlockPos> SHELLS = shells(BLOCK_RADIUS);
	static final int MAX_SWALLOWED_ENTITIES = 48;
	static final double SPIT_FORCE = 2.0;
	static final float SPIT_DAMAGE = 13;

	public VoidMawSpell() {
		super(Arcanum.id("void_maw"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHANNEL;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Maw {
		Vec3 center;
		/** Tick (activeTicks) de l'ouverture ; -1 tant qu'on vise. */
		int openedAt = -1;
		final List<LivingEntity> orbiters = new ArrayList<>();
		final List<Entity> swallowed = new ArrayList<>();
		/** Blocs capturés, regroupés par objet (recrachés en piles). */
		final Map<Item, Integer> captured = new LinkedHashMap<>();
		int capturedCount;
		/** Prochain décalage de {@link #SHELLS} à examiner. */
		int cursor;
		MagicCircle inner;
		MagicCircle outer;
		/** Le trou lui-même : un disque noir et sa lumière, tourné vers chacun. */
		BlackHoleDisc hole;
	}

	@Override
	public void onPress(SpellContext ctx) {
		Maw maw = new Maw();
		maw.center = Orbits.aim(ctx.caster(), AIM_RANGE);
		ctx.setState(maw);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Maw maw = ctx.state();
		ServerPlayer caster = ctx.caster();
		maw.center = Orbits.aim(caster, AIM_RANGE);
		maw.openedAt = ctx.activeTicks();
		ctx.keepAlive();
		SpellFx.sound(ctx.level(), maw.center, "entity.warden.sonic_boom", 1.5F, 0.6F);
		Vec3 facing = caster.getEyePosition().subtract(maw.center);
		maw.inner = ctx.fx().circle(maw.center, facing, 1.2F, ctx.color());
		maw.outer = ctx.fx().circle(maw.center.subtract(facing.normalize().scale(0.3)), facing, 2.0F, ctx.color());
		maw.hole = ctx.fx().blackHole(maw.center, 0.5F, 0x8A4DFF);
		if (maw.inner != null) {
			maw.inner.setSpin(7F);
		}
		if (maw.outer != null) {
			maw.outer.setSpin(-2.5F);
		}
	}

	@Override
	public void onTick(SpellContext ctx) {
		Maw maw = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (maw.openedAt < 0) {
			// Visée : la sphère suit le regard ; rien ne se passe avant le relâchement.
			maw.center = Orbits.aim(caster, AIM_RANGE);
			Orbits.preview(level, maw.center, 1.0 + 0.6 * ctx.charge(), ctx.color(), ctx.charge(), ctx.activeTicks());
			return;
		}
		int age = ctx.activeTicks() - maw.openedAt;
		if (age >= DURATION) {
			ctx.end();
			return;
		}
		Vec3 c = maw.center;
		float t = Math.min(1F, age / 40F); // la force monte pendant 2 s
		if (maw.inner != null) {
			maw.inner.setCharge(t).setRadius(1.2F + 1.0F * t);
		}
		if (maw.outer != null) {
			maw.outer.setCharge(t).setRadius(2.0F + 2.2F * t);
		}
		if (maw.hole != null) {
			maw.hole.setRadius(0.5F + 0.75F * t);
		}

		level.sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 1F), c.x, c.y, c.z, 20, 2.5, 2.5, 2.5, 0.0);
		level.sendParticles(SoftParticles.PORTAL, c.x, c.y, c.z, 10, 0.5, 0.5, 0.5, 1.5);
		if (age % 10 == 1) {
			ScreenFx.vignette(level, c, PULL_RADIUS * 1.5, 0.7F * t, 0x1A0630, 14); // l'obscurité gagne les bords de l'écran
		}
		if (age % 40 == 1) {
			SpellFx.sound(level, c, "block.portal.ambient", 0.8F, 0.5F);
		}

		// Éclairs autour de l'horizon (vague 6) : arcs vers le cœur, et de temps en temps un grand arc vers le décor.
		RandomSource random = level.getRandom();
		if (age % 3 == 0) {
			double horizon = 1.6 + 2.6 * t;
			Lightning.arc(level, c.add(randomUnit(random).scale(horizon)), c.add(randomUnit(random).scale(horizon * 0.3)),
				random.nextBoolean() ? ctx.color() : 0xE8D8FF, 1F + t);
		}
		if (age % 20 == 10 && t > 0.5F) {
			Lightning.arc(level, c, c.add(randomUnit(random).scale(BLOCK_RADIUS + 2)), 0xF0E4FF, 2F);
			SpellFx.sound(level, c, "entity.lightning_bolt.impact", 0.5F, 1.6F);
		}

		// Attirer : les créatures se mettent en orbite, les objets sont avalés.
		double orbitRadius = ORBIT_RADIUS + 1.5 * t;
		for (Entity e : level.getEntities(caster, new AABB(c, c).inflate(PULL_RADIUS),
				e -> (e instanceof LivingEntity || e instanceof ItemEntity) && ctx.canAffect(e) && !maw.swallowed.contains(e)
					&& !maw.orbiters.contains(e) && !ThunderDragonSpell.escaping(e)
					&& !(e instanceof LivingEntity l && Control.immune(l)))) {
			Vec3 to = c.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
			double dist = to.length();
			if (dist > PULL_RADIUS) {
				continue;
			}
			if (e instanceof LivingEntity living && dist < orbitRadius + 1.5) {
				if (maw.orbiters.size() < MAX_ORBITERS) {
					maw.orbiters.add(living);
				}
				continue;
			}
			if (e instanceof ItemEntity && dist < SWALLOW_RADIUS) {
				if (maw.swallowed.size() < MAX_SWALLOWED_ENTITIES) {
					maw.swallowed.add(e);
					// EntityHold : retour à la normale garanti, même si le serveur s'arrête pendant le sort.
					EntityHold.hide(e);
				}
				continue;
			}
			double strength = (0.05 + 0.25 * (1 - dist / PULL_RADIUS)) * Math.max(0.3F, t);
			SpellFx.push(e, to.normalize().scale(strength));
		}

		// Les créatures en orbite tournoient et souffrent. Le Dragon-Tonnerre permet de s'enfuir.
		maw.orbiters.removeIf(e -> ThunderDragonSpell.escaping(e) || !Control.hold(e, ctx));
		for (LivingEntity e : maw.orbiters) {
			if (!e.isAlive()) {
				continue;
			}
			Orbits.orbit(e, c, orbitRadius, ORBIT_SPEED, age);
			if (age % 20 == 0) {
				ctx.damage(e, ORBIT_DAMAGE);
			}
		}

		// Les objets avalés restent au centre.
		for (Entity e : maw.swallowed) {
			if (!e.isAlive()) {
				continue;
			}
			if (e instanceof ServerPlayer player) {
				player.teleportTo(c.x, c.y - e.getBbHeight() / 2, c.z); // setPos ne déplace pas le client
			} else {
				e.setPos(c.x, c.y - e.getBbHeight() / 2, c.z);
			}
			e.setDeltaMovement(Vec3.ZERO);
		}

		// Capture de TOUS les blocs des environs (vague 6) : couche par couche depuis le centre, rayon qui grandit.
		double reach = 1.5 + (BLOCK_RADIUS - 1.5) * Math.min(1.0, age / (double) GROW_TICKS);
		BlockPos center = BlockPos.containing(c);
		int done = 0;
		int scanned = 0;
		while (maw.cursor < SHELLS.size() && done < CAPTURE_PER_TICK && scanned < 600) {
			BlockPos offset = SHELLS.get(maw.cursor);
			if (offset.distSqr(BlockPos.ZERO) > reach * reach) {
				break; // la suite attend que le trou grandisse
			}
			maw.cursor++;
			scanned++;
			BlockPos p = center.offset(offset);
			BlockState state = level.getBlockState(p);
			if (state.isAir() || ctx.edits().take(p, CAPTURE_MAX_HARDNESS) == null) {
				continue;
			}
			done++;
			maw.capturedCount++;
			Item item = state.getBlock().asItem();
			if (item != null && !new ItemStack(item).isEmpty()) {
				maw.captured.merge(item, 1, Integer::sum);
			}
			if (state.getFluidState().isEmpty() && random.nextInt(3) == 0) {
				BlockDebris debris = ctx.fx().debrisTo(state, Vec3.atCenterOf(p), c, 12 + random.nextInt(8), 0.8F);
				if (debris != null) {
					debris.shrink().swirl(240F + random.nextFloat() * 180F);
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 0.8F), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0.05);
				}
			}
		}
		if (done > 0 && age % 6 == 0) {
			SpellFx.sound(level, c, "block.sculk.break", 0.7F, 0.5F);
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		Maw maw = ctx.state();
		if (maw == null || maw.openedAt < 0) {
			return; // annulé pendant la visée : rien ne s'est ouvert
		}
		ServerLevel level = ctx.level();
		RandomSource random = level.getRandom();
		Vec3 c = maw.center;

		// Fermeture : les créatures en orbite sont projetées très haut.
		for (LivingEntity e : maw.orbiters) {
			if (e.isAlive()) {
				ctx.damage(e, SPIT_DAMAGE);
				Orbits.launch(e, c, random, LAUNCH_UP, LAUNCH_OUT);
			}
		}

		for (Entity e : maw.swallowed) {
			EntityHold.release(e);
			if (!e.isAlive()) {
				continue;
			}
			SpellFx.push(e, randomDirection(random).scale(SPIT_FORCE));
		}
		// Écart avec le §7.2 : les blocs avalés ressortent en objets, regroupés en piles (pas des milliers d'entités).
		for (Map.Entry<Item, Integer> entry : maw.captured.entrySet()) {
			int left = entry.getValue();
			int max = Math.max(1, new ItemStack(entry.getKey()).getMaxStackSize());
			while (left > 0) {
				int n = Math.min(max, left);
				left -= n;
				ItemEntity item = new ItemEntity(level, c.x, c.y, c.z, new ItemStack(entry.getKey(), n));
				item.setDeltaMovement(randomDirection(random).scale(0.6));
				level.addFreshEntity(item);
			}
		}
		if (maw.capturedCount > 0) {
			Lightning.arc(level, c, c.add(0, 6, 0), 0xF0E4FF, 2F);
		}
		if (maw.inner != null) {
			maw.inner.flash().close(6);
		}
		if (maw.outer != null) {
			maw.outer.setRadius(6F).close(10);
		}
		level.sendParticles(SoftParticles.EXPLOSION, c.x, c.y, c.z, 3, 0.5, 0.5, 0.5, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 1.3F), c.x, c.y, c.z, 80, 0.2, 0.2, 0.2, 1.2);
		SpellFx.sound(level, c, "entity.wither.shoot", 1.0F, 0.6F);
	}

	private static Vec3 randomUnit(RandomSource random) {
		Vec3 v = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
		return v.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : v.normalize();
	}

	/** Décalages entiers dans une sphère de rayon {@code r}, triés du centre vers l'extérieur. */
	static List<BlockPos> shells(int r) {
		List<BlockPos> list = new ArrayList<>();
		for (int x = -r; x <= r; x++) {
			for (int y = -r; y <= r; y++) {
				for (int z = -r; z <= r; z++) {
					if (x * x + y * y + z * z <= r * r) {
						list.add(new BlockPos(x, y, z));
					}
				}
			}
		}
		list.sort(Comparator.comparingInt(p -> p.getX() * p.getX() + p.getY() * p.getY() + p.getZ() * p.getZ()));
		return List.copyOf(list);
	}

	private static Vec3 randomDirection(RandomSource random) {
		return new Vec3(random.nextDouble() - 0.5, 0.3 + random.nextDouble() * 0.5, random.nextDouble() - 0.5).normalize();
	}
}
