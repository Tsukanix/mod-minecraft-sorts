package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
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

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gueule du vide (docs/DESIGN-SORTS.md §7.2, n° 6) — CHANNEL. Inspiré de « Singularity ».
 * Un trou noir fixe s'ouvre 6 blocs devant le lanceur, attire et avale entités et petits blocs,
 * puis recrache tout à la fermeture.
 *
 * <p>Mise en scène (#37) : deux cercles verticaux face au lanceur tournent en sens opposés et s'élargissent avec la force ;
 * les blocs arrachés tournent en spirale vers le centre avant de disparaître.
 */
public class VoidMawSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(10, 0.6F, 160, 120, 6);
	static final double PULL_RADIUS = 10;
	static final double SWALLOW_RADIUS = 1.3;
	static final int BLOCK_RADIUS = 5;
	static final int MAX_SWALLOWED_BLOCKS = 96;
	/** Vague 5 : avale tout bloc tendre (terre, sable, bois, feuilles, pierre…), pas seulement la végétation. */
	static final float SWALLOW_MAX_HARDNESS = 2.0F;
	static final int MAX_SWALLOWED_ENTITIES = 48;
	static final double SPIT_FORCE = 2.0;
	static final float SPIT_DAMAGE = 6;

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
		final List<Entity> swallowed = new ArrayList<>();
		final List<BlockState> blocks = new ArrayList<>();
		MagicCircle inner;
		MagicCircle outer;
	}

	@Override
	public void onPress(SpellContext ctx) {
		Maw maw = new Maw();
		ServerPlayer caster = ctx.caster();
		maw.center = caster.getEyePosition().add(caster.getLookAngle().normalize().scale(STATS.range()));
		Vec3 facing = caster.getEyePosition().subtract(maw.center);
		maw.inner = ctx.fx().circle(maw.center, facing, 1.2F, ctx.color());
		maw.outer = ctx.fx().circle(maw.center.subtract(facing.normalize().scale(0.3)), facing, 2.0F, ctx.color());
		if (maw.inner != null) {
			maw.inner.setSpin(7F);
		}
		if (maw.outer != null) {
			maw.outer.setSpin(-2.5F);
		}
		ctx.setState(maw);
	}

	@Override
	public void onTick(SpellContext ctx) {
		Maw maw = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 c = maw.center;
		float t = Math.min(1F, ctx.heldTicks() / 40F); // la force monte pendant 2 s
		if (maw.inner != null) {
			maw.inner.setCharge(t).setRadius(1.2F + 1.0F * t);
		}
		if (maw.outer != null) {
			maw.outer.setCharge(t).setRadius(2.0F + 2.2F * t);
		}

		level.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0.0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 1F), c.x, c.y, c.z, 20, 2.5, 2.5, 2.5, 0.0);
		level.sendParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, 10, 0.5, 0.5, 0.5, 1.5);
		if (ctx.heldTicks() % 10 == 1) {
			ScreenFx.vignette(level, c, PULL_RADIUS * 1.5, 0.7F * t, 0x1A0630, 14); // l'obscurité gagne les bords de l'écran
		}
		if (ctx.heldTicks() % 40 == 1) {
			SpellFx.sound(level, c, "block.portal.ambient", 0.8F, 0.5F);
		}

		// Attirer, puis avaler.
		for (Entity e : level.getEntities(caster, new AABB(c, c).inflate(PULL_RADIUS),
				e -> (e instanceof LivingEntity || e instanceof ItemEntity) && ctx.canAffect(e) && !maw.swallowed.contains(e))) {
			Vec3 to = c.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
			double dist = to.length();
			if (dist > PULL_RADIUS) {
				continue;
			}
			if (dist < SWALLOW_RADIUS) {
				if (maw.swallowed.size() < MAX_SWALLOWED_ENTITIES) {
					maw.swallowed.add(e);
					// EntityHold : retour à la normale garanti, même si le serveur s'arrête pendant le sort.
					EntityHold.hide(e);
					EntityHold.freezeAi(e);
				}
				continue;
			}
			double strength = (0.05 + 0.25 * (1 - dist / PULL_RADIUS)) * t;
			SpellFx.push(e, to.normalize().scale(strength));
		}

		// Les avalés restent au centre et souffrent 1 dégât / s.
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
			if (ctx.heldTicks() % 20 == 0 && e instanceof LivingEntity living) {
				ctx.damage(living, 1);
			}
		}

		// Blocs non solides arrachés et avalés.
		if (ctx.heldTicks() % 5 == 0 && maw.blocks.size() < MAX_SWALLOWED_BLOCKS) {
			BlockPos center = BlockPos.containing(c);
			for (BlockPos pos : BlockPos.betweenClosed(center.offset(-BLOCK_RADIUS, -BLOCK_RADIUS, -BLOCK_RADIUS),
					center.offset(BLOCK_RADIUS, BLOCK_RADIUS, BLOCK_RADIUS))) {
				if (maw.blocks.size() >= MAX_SWALLOWED_BLOCKS || pos.distSqr(center) > BLOCK_RADIUS * BLOCK_RADIUS) {
					continue;
				}
				BlockState state = level.getBlockState(pos);
				if (state.isAir() || !state.getFluidState().isEmpty()
						|| !(state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.isCollisionShapeFullBlock(level, pos))) {
					continue;
				}
				BlockPos p = pos.immutable();
				if (level.getRandom().nextInt(4) == 0 && ctx.edits().take(p, SWALLOW_MAX_HARDNESS) != null) {
					maw.blocks.add(state);
					BlockDebris debris = ctx.fx().debrisTo(state, Vec3.atCenterOf(p), c, 14 + level.getRandom().nextInt(8), 0.8F);
					if (debris != null) {
						debris.shrink().swirl(240F + level.getRandom().nextFloat() * 180F);
					}
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 0.8F), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.05);
				}
			}
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		Maw maw = ctx.state();
		if (maw == null) {
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		RandomSource random = level.getRandom();
		Vec3 c = maw.center;

		for (Entity e : maw.swallowed) {
			EntityHold.release(e);
			if (!e.isAlive()) {
				continue;
			}
			SpellFx.push(e, randomDirection(random).scale(SPIT_FORCE));
			if (e instanceof LivingEntity living) {
				ctx.damage(living, SPIT_DAMAGE);
			}
		}
		// Écart avec le §7.2 : les blocs avalés ressortent en objets (pas en FallingBlockEntity).
		for (BlockState state : maw.blocks) {
			ItemStack stack = new ItemStack(state.getBlock());
			if (stack.isEmpty()) {
				continue;
			}
			ItemEntity item = new ItemEntity(level, c.x, c.y, c.z, stack);
			item.setDeltaMovement(randomDirection(random).scale(0.6));
			level.addFreshEntity(item);
		}
		if (maw.inner != null) {
			maw.inner.flash().close(6);
		}
		if (maw.outer != null) {
			maw.outer.setRadius(6F).close(10);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 3, 0.5, 0.5, 0.5, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 1.3F), c.x, c.y, c.z, 80, 0.2, 0.2, 0.2, 1.2);
		SpellFx.sound(level, c, "entity.wither.shoot", 1.0F, 0.6F);
	}

	private static Vec3 randomDirection(RandomSource random) {
		return new Vec3(random.nextDouble() - 0.5, 0.3 + random.nextDouble() * 0.5, random.nextDouble() - 0.5).normalize();
	}
}
