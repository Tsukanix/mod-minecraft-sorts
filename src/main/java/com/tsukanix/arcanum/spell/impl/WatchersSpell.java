package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Veilleurs (docs/DESIGN-SORTS.md §7.3, n° 12) — CHANNEL, appui bref = un seul coup. Inspiré de « Gaze ».
 * Deux grands yeux s'ouvrent 15 blocs au-dessus du point visé (portée 40) ; zone de rayon 5.
 * Appui bref (&lt; 6 ticks) : 1 écrasement, 12 mana au total. Maintien : 8 mana à l'ouverture, puis un écrasement
 * toutes les 30 ticks à 10 mana chacun. Relâché après 6 ticks sans aucun écrasement : un écrasement (10 mana).
 * Écrasement : 12 dégâts + poussée vers le bas ; feuilles, herbes, fleurs, verre détruits ; la surface de la zone
 * s'enfonce d'1 bloc (terre, herbe, sable seulement).
 */
public class WatchersSpell extends Spell {
	/** Ouverture 8, rien par tick (les écrasements se paient à part), 15 s au plus (choix de l'équipe J), cooldown 60. */
	private static final SpellStats STATS = SpellStats.channel(8, 0, 300, 60, 40);
	static final int TAP_TICKS = 6;
	static final float TAP_EXTRA_MANA = 4;
	static final float CRUSH_MANA = 10;
	static final int CRUSH_INTERVAL = 30;
	static final double HEIGHT = 15;
	static final double ZONE_RADIUS = 5;
	static final float DAMAGE = 12F;
	/** Le point visé suit le regard, en douceur (fraction par tick). */
	static final double FOLLOW = 0.15;

	public WatchersSpell() {
		super(Arcanum.id("watchers"));
	}

	@Override
	public boolean combo() {
		return true;
	}

	@Override
	public CastMode mode() {
		return CastMode.CHANNEL;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		Vec3 ground;
		MagicCircle leftEye;
		MagicCircle rightEye;
		MagicCircle zone;
		int crushes;
		int lastCrush;
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		s.ground = aimGround(ctx);
		ctx.setState(s);
		openEyes(ctx, s);
		SpellFx.sound(ctx.level(), s.ground.add(0, HEIGHT, 0), "entity.ender_eye.death", 1.5F, 0.5F);
	}

	/** Point au sol sous ce que vise le lanceur. */
	private static Vec3 aimGround(SpellContext ctx) {
		Vec3 hit = ctx.aimHit(STATS.range()).getLocation();
		ServerLevel level = ctx.level();
		BlockPos p = BlockPos.containing(hit);
		if (level.isLoaded(p)) {
			int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
			if (top <= hit.y + 1 && top >= hit.y - 16) {
				return new Vec3(hit.x, top, hit.z);
			}
		}
		return hit;
	}

	private static Vec3 eyesCenter(State s) {
		return s.ground.add(0, HEIGHT, 0);
	}

	private void openEyes(SpellContext ctx, State s) {
		Vec3 c = eyesCenter(s);
		Vec3 down = new Vec3(0, -1, 0);
		s.leftEye = ctx.fx().circle("watchers", c.add(-2.6, 0, 0), down, 0.5F, ctx.color());
		s.rightEye = ctx.fx().circle("watchers", c.add(2.6, 0, 0), down, 0.5F, ctx.color());
		s.zone = ctx.fx().groundCircle(s.ground.add(0, 0.1, 0), (float) ZONE_RADIUS, ctx.color());
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		ServerLevel level = ctx.level();
		int t = ctx.activeTicks();
		if (ctx.isHeld()) {
			Vec3 want = aimGround(ctx);
			s.ground = s.ground.add(want.subtract(s.ground).scale(FOLLOW));
		}
		// Les yeux s'ouvrent (rayon 0,5 → 2,2 en 10 ticks) et suivent la zone.
		float open = Math.min(1F, t / 10F);
		Vec3 c = eyesCenter(s);
		moveEye(s.leftEye, c.add(-2.6, 0, 0), 0.5F + 1.7F * open);
		moveEye(s.rightEye, c.add(2.6, 0, 0), 0.5F + 1.7F * open);
		if (s.zone != null && !s.zone.isRemoved()) {
			s.zone.moveTo(s.ground.add(0, 0.1, 0));
			if (s.crushes == 0 || ctx.isHeld()) {
				int since = ctx.heldTicks() - s.lastCrush;
				s.zone.setCharge(Math.min(1F, since / (float) CRUSH_INTERVAL));
			}
		}
		drawEyes(ctx, s, c, open);

		if (ctx.isHeld()) {
			if (ctx.heldTicks() - s.lastCrush >= CRUSH_INTERVAL) {
				if (!ctx.spendMana(CRUSH_MANA)) {
					ctx.end();
					return;
				}
				crush(ctx, s);
			}
		} else if (t - s.lastCrush > 12) {
			ctx.end(); // laisse le dernier écrasement se voir, puis les yeux se ferment
		}
	}

	private static void moveEye(MagicCircle eye, Vec3 at, float radius) {
		if (eye != null && !eye.isRemoved()) {
			eye.moveTo(at).setRadius(radius).setSpin(3F);
		}
	}

	/** Pupilles sombres qui fixent la zone, larmes de lumière qui tombent. */
	private static void drawEyes(SpellContext ctx, State s, Vec3 c, float open) {
		ServerLevel level = ctx.level();
		for (int side = -1; side <= 1; side += 2) {
			Vec3 eye = c.add(2.6 * side, -0.2, 0);
			level.sendParticles(SpellColors.dust(0x1A0A2A, 2.0F + open), eye.x, eye.y, eye.z, 2, 0.25 * open, 0.05, 0.25 * open, 0);
			level.sendParticles(SpellColors.dust(0xFFFFFF, 1.0F), eye.x + 0.3 * side, eye.y + 0.05, eye.z - 0.3, 1, 0, 0, 0, 0);
			if (ctx.activeTicks() % 3 == 0) {
				ParticleShapes.circle(level, SpellColors.dust(ctx.color(), 1.4F), eye, new Vec3(0, 1, 0), 1.0 + 1.4 * open, 18,
					ctx.activeTicks() * 0.2);
			}
		}
		if (ctx.activeTicks() % 2 == 0) {
			var random = level.getRandom();
			double a = random.nextDouble() * Math.PI * 2;
			double r = random.nextDouble() * ZONE_RADIUS;
			Vec3 from = c.add(Math.cos(a) * r, -0.5, Math.sin(a) * r);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.RUNE, ctx.color(), 0.9F), from.x, from.y, from.z, 0, 0, -1, 0, 0.6);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		if (s.crushes == 0) {
			float extra = ctx.heldTicks() < TAP_TICKS ? TAP_EXTRA_MANA : CRUSH_MANA;
			if (!ctx.spendMana(extra)) {
				return; // pas assez de mana : les yeux se ferment sans frapper
			}
			crush(ctx, s);
		}
		ctx.keepAlive();
		s.lastCrush = ctx.activeTicks();
	}

	/** Le regard s'abat : colonne de pression, dégâts et poussée vers le bas, la surface s'enfonce d'un bloc. */
	private void crush(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		s.crushes++;
		s.lastCrush = ctx.heldTicks();
		Vec3 g = s.ground;
		Vec3 c = eyesCenter(s);

		// Image : colonne qui descend des yeux, onde au sol, poussière.
		for (int i = 0; i < 4; i++) {
			double a = Math.PI * 2 * i / 4 + ctx.activeTicks() * 0.1;
			Vec3 top = c.add(Math.cos(a) * ZONE_RADIUS * 0.6, 0, Math.sin(a) * ZONE_RADIUS * 0.6);
			ParticleShapes.line(level, SpellColors.dust(ctx.color(), 1.5F), top, new Vec3(top.x, g.y, top.z), 0.5);
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), g.x, g.y + 0.2, g.z, 0, ZONE_RADIUS * 2.2, 0, 0, 1);
		SpellStage.shockwave(ctx, "watchers", g, (float) (ZONE_RADIUS * 1.6), SoftParticles.CLOUD);
		level.sendParticles(SoftParticles.EXPLOSION, g.x, g.y + 0.5, g.z, 3, ZONE_RADIUS * 0.4, 0.2, ZONE_RADIUS * 0.4, 0);
		SpellStage.debrisBurst(ctx, g, ZONE_RADIUS, 6, 0.8);
		ScreenFx.shake(level, g, 24, 1.1F, 8);
		SpellFx.sound(level, g, "entity.warden.sonic_boom", 1.2F, 0.6F);
		SpellFx.sound(level, g, "entity.generic.explode", 1.0F, 0.5F);

		AABB zone = new AABB(g.x - ZONE_RADIUS, g.y - 2, g.z - ZONE_RADIUS, g.x + ZONE_RADIUS, c.y, g.z + ZONE_RADIUS);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone, e -> ctx.canAffect(e) && horizontalDist(e.position(), g) <= ZONE_RADIUS)) {
			ctx.damage(e, DAMAGE);
			SpellFx.push(e, new Vec3(0, -1.6, 0));
		}
		pressTerrain(ctx, g, c.y);
	}

	private static double horizontalDist(Vec3 a, Vec3 b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Dans chaque colonne de la zone : le fragile (feuilles, plantes, verre) éclate, puis le sol tendre s'enfonce d'1 bloc. */
	private static void pressTerrain(SpellContext ctx, Vec3 g, double topY) {
		ServerLevel level = ctx.level();
		int r = (int) Math.ceil(ZONE_RADIUS);
		BlockPos center = BlockPos.containing(g);
		int maxY = (int) Math.floor(topY) - 1;
		int minY = center.getY() - 4;
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > ZONE_RADIUS * ZONE_RADIUS) {
					continue;
				}
				int x = center.getX() + dx;
				int z = center.getZ() + dz;
				if (!level.isLoaded(new BlockPos(x, center.getY(), z))) {
					continue;
				}
				for (int y = maxY; y >= minY; y--) {
					BlockPos p = new BlockPos(x, y, z);
					BlockState state = level.getBlockState(p);
					if (state.isAir()) {
						continue;
					}
					if (isFragile(state)) {
						ctx.edits().destroy(p);
						continue;
					}
					if (!state.getFluidState().isEmpty()) {
						break; // eau, lave : rien à enfoncer
					}
					// Premier bloc solide : la surface. Seul le sol tendre s'enfonce.
					if (isSoftGround(state)) {
						ctx.edits().destroy(p);
					}
					break;
				}
			}
		}
	}

	private static boolean isFragile(BlockState state) {
		return state.is(BlockTags.LEAVES) || state.is(BlockTags.IMPERMEABLE) || state.is(BlockTags.FLOWERS)
			|| state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
			|| state.is(Blocks.SNOW) || state.is(Blocks.GLASS_PANE) || state.is(BlockTags.SAPLINGS);
	}

	private static boolean isSoftGround(BlockState state) {
		return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.FARMLAND)
			|| state.is(Blocks.DIRT_PATH);
	}
}
