package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cyclone (docs/DESIGN-SORTS.md §7.2, n° 7) — STEER. Inspiré de « Tornado ».
 * Une tornade naît au point visé et le suit tant qu'on maintient ; relâchée, elle file tout droit 8 s.
 * Soulève et fait tourner les entités, arrache la végétation. Traverser du feu la change en tornade de feu (4 s).
 */
public class CycloneSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(12, 12, 0.3F, 160, 0, 0, 0, 0, 24);
	static final double HEIGHT = 8;
	static final double RADIUS = 2;
	static final double SPEED = 0.35;
	static final int FREE_TICKS = 160;
	static final int FIRE_TICKS = 80;
	static final float DAMAGE_PER_SECOND = 2;

	public CycloneSpell() {
		super(Arcanum.id("cyclone"));
	}

	@Override
	public CastMode mode() {
		return CastMode.STEER;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Twister {
		Vec3 pos;
		Vec3 heading = Vec3.ZERO;
		int freeTicks = -1;
		int fireTicks;
	}

	@Override
	public void onPress(SpellContext ctx) {
		Twister t = new Twister();
		t.pos = ground(ctx.level(), ctx.aimHit(STATS.range()).getLocation());
		ctx.setState(t);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Twister t = ctx.state();
		t.freeTicks = FREE_TICKS;
		if (t.heading.lengthSqr() < 1.0E-4) {
			Vec3 look = ctx.caster().getLookAngle();
			t.heading = new Vec3(look.x, 0, look.z).normalize().scale(SPEED);
		}
		ctx.keepAlive();
	}

	@Override
	public void onTick(SpellContext ctx) {
		Twister t = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();

		// Déplacement.
		if (ctx.isHeld()) {
			Vec3 aim = ground(level, ctx.aimHit(STATS.range()).getLocation());
			Vec3 to = new Vec3(aim.x - t.pos.x, 0, aim.z - t.pos.z);
			if (to.length() > 0.2) {
				t.heading = to.normalize().scale(Math.min(SPEED, to.length()));
			} else {
				t.heading = Vec3.ZERO;
			}
		} else if (--t.freeTicks <= 0) {
			ctx.end();
			return;
		}
		t.pos = ground(level, t.pos.add(t.heading));

		// Feu traversé → tornade de feu.
		BlockPos base = BlockPos.containing(t.pos);
		if (level.getBlockState(base).getBlock() instanceof BaseFireBlock || level.getBlockState(base.below()).is(Blocks.LAVA)) {
			t.fireTicks = FIRE_TICKS;
		}
		boolean fiery = t.fireTicks > 0;
		if (fiery) {
			t.fireTicks--;
		}

		// Rendu : spirale.
		for (int i = 0; i < 6; i++) { // 6 paquets/tick max (anti-lag, #29)
			double y = level.getRandom().nextDouble() * HEIGHT;
			double r = 0.3 + RADIUS * (y / HEIGHT) * 1.2;
			double a = ctx.activeTicks() * 0.6 + y * 1.3 + i * 0.5;
			level.sendParticles(fiery ? ParticleTypes.FLAME : ParticleTypes.CLOUD, t.pos.x + Math.cos(a) * r, t.pos.y + y,
				t.pos.z + Math.sin(a) * r, 2, 0.1, 0.1, 0.1, 0.01);
		}
		if (ctx.activeTicks() % 20 == 1) {
			SpellFx.sound(level, t.pos, "item.elytra.flying", 0.6F, 0.5F);
		}

		// Entités : soulevées, tournées, éjectées en haut.
		var source = level.damageSources().indirectMagic(caster, caster);
		AABB box = new AABB(t.pos.x - RADIUS, t.pos.y - 1, t.pos.z - RADIUS, t.pos.x + RADIUS, t.pos.y + HEIGHT, t.pos.z + RADIUS);
		for (Entity e : level.getEntities(caster, box, e -> (e instanceof LivingEntity || e instanceof ItemEntity) && ctx.canAffect(e))) {
			Vec3 rel = new Vec3(e.getX() - t.pos.x, 0, e.getZ() - t.pos.z);
			Vec3 tangent = new Vec3(-rel.z, 0, rel.x).normalize().scale(0.35);
			double height = e.getY() - t.pos.y;
			Vec3 motion = height < HEIGHT - 1
				? tangent.add(rel.scale(-0.1)).add(0, 0.35, 0)
				: rel.normalize().scale(1.2).add(0, 0.4, 0); // éjection
			e.setDeltaMovement(motion.add(t.heading));
			e.fallDistance = 0;
			if (e instanceof ServerPlayer player && ctx.activeTicks() % 2 == 0) { // un paquet tous les 2 ticks suffit
				player.connection.send(new ClientboundSetEntityMotionPacket(player));
			}
			if (e instanceof LivingEntity living) {
				if (ctx.activeTicks() % 20 == 0) {
					living.hurtServer(level, source, DAMAGE_PER_SECOND);
				}
				if (fiery) {
					living.igniteForSeconds(4);
				}
			}
		}

		// Blocs : végétation et neige arrachées, feu éteint (sauf tornade de feu).
		if (ctx.activeTicks() % 4 == 0) {
			for (BlockPos pos : BlockPos.betweenClosed(base.offset(-2, -1, -2), base.offset(2, 3, 2))) {
				BlockState state = level.getBlockState(pos);
				BlockPos p = pos.immutable();
				if (state.getBlock() instanceof BaseFireBlock) {
					if (!fiery) {
						ctx.edits().destroy(p);
					}
				} else if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(Blocks.SHORT_GRASS)
						|| state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.SNOW)) {
					ctx.edits().destroy(p);
				}
			}
		}
	}

	/** Pose un point sur le sol (surface sans les feuilles). */
	private static Vec3 ground(ServerLevel level, Vec3 at) {
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
		return new Vec3(at.x, y, at.z);
	}
}
