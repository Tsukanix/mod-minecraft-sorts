package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Foreuse titan (vague 8, docs/PROMPT-VAGUE8.md, sort 3) — TAP, la séquence se joue seule (~5,5 s).
 *
 * <p>Un mecha rouge (notre design : visière jaune d'une pièce, noyau vert, rivets, bras droit à perceuse) s'assemble
 * dans un tourbillon d'énergie devant le lanceur, lève sa perceuse qui grossit jusqu'à 3 fois sa taille, la fait tourner
 * à pleine vitesse, puis fonce et creuse un tunnel rond de 5 × 5 sur 30 blocs dans la direction du regard (inclinaison
 * limitée à 40°). Mobs touchés : 40 de base et un fort recul vers l'avant. Double hélice verte, débris aux textures des
 * blocs, étincelles sur la pierre, anneaux d'onde de choc, flash vert, secousse et lignes de vitesse. Pose finale, puis
 * le mecha disparaît.
 */
public class TitanDrillSpell extends Spell {
	private static final SpellStats STATS = SpellStats.tap(60, 160, 30);
	static final int SUMMON = 15;
	static final int RAISE = SUMMON;
	static final int SPIN = RAISE + 20;
	static final int DIG = SPIN + 20;
	static final int DIG_TICKS = 30;
	static final int POSE = DIG + DIG_TICKS;
	static final int VANISH = POSE + 16;
	static final int END = VANISH + 7;
	static final int TUNNEL = 30;
	static final double TUNNEL_RADIUS = 2.5;
	static final double HIT_RADIUS = 2.8;
	static final float BODY_SCALE = 1.35F;
	static final float DRILL_SMALL = 0.7F;
	static final float DRILL_BIG = 2.1F;
	static final float MAX_PITCH = 40F;
	static final int GREEN = 0x3CFF7A;
	static final int PALE = 0xB6FFD0;
	/** Épaule droite dans le modèle du corps (blocs depuis le centre du modèle). */
	private static final Vector3f SHOULDER = new Vector3f(-0.71875F, 0.875F, -0.03125F);

	public TitanDrillSpell() {
		super(Arcanum.id("titan_drill"));
	}

	@Override
	public CastMode mode() {
		return CastMode.TAP;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		int t;
		float yaw;
		float pitch;
		Vec3 dir;
		Vec3 mecha0;
		Vec3 wrist0;
		Vec3 mecha;
		FxModel body;
		FxModel arm;
		FxModel drill;
		float spin;
		float spinRate;
		float drillScale = DRILL_SMALL;
		float lean;
		float swing;
		float turn;
		List<List<BlockPos>> slices;
		int carved = -1;
		final Set<UUID> hit = new HashSet<>();
		final List<MagicCircle> rings = new ArrayList<>();
		final List<Integer> ringAges = new ArrayList<>();
	}

	// ---------- Mise en place ----------

	@Override
	public void onPress(SpellContext ctx) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		ctx.keepAlive();
		ctx.fx().allowUpTo(128);
		State s = new State();
		ctx.setState(s);
		s.yaw = (float) -Math.toRadians(caster.getYRot());
		s.pitch = (float) Math.toRadians(Math.clamp(caster.getXRot(), -MAX_PITCH, MAX_PITCH));
		float yr = (float) Math.toRadians(caster.getYRot());
		s.dir = new Vec3(-Mth.sin(yr) * Mth.cos(s.pitch), -Mth.sin(s.pitch), Mth.cos(yr) * Mth.cos(s.pitch));
		s.swing = 0F;
		// Le poignet (perceuse levée) est sur la ligne du regard, 2,6 blocs devant les yeux : le tunnel suit la visée.
		s.wrist0 = caster.getEyePosition().add(s.dir.scale(2.6));
		Matrix4f arm = armMatrix(s, raisedSwing(s), 1F);
		Vector3f w = arm.transformPosition(new Vector3f(0, -1.5F, 0));
		s.mecha0 = s.wrist0.subtract(w.x, w.y, w.z);
		s.mecha = s.mecha0;

		s.body = ctx.fx().model("mecha_body", s.mecha, bodyMatrix(s, 0.05F), 0xFFFFFF, 3F);
		s.arm = ctx.fx().model("mecha_arm", s.mecha, armMatrix(s, s.swing, 0.05F), 0xFFFFFF, 3F);
		s.drill = ctx.fx().model("mecha_drill", s.mecha, drillMatrix(s, 0.05F), 0xFFFFFF, 3F);
		for (FxModel m : models(s)) {
			m.everyTick();
		}
		ScreenFx.flash(level, s.mecha, 24, 0.35F, GREEN);
		SpellFx.sound(level, s.mecha, "block.beacon.power_select", 1.2F, 0.7F);
		SpellFx.sound(level, s.mecha, "entity.iron_golem.repair", 1.0F, 0.6F);
		SpellFx.sound(level, s.mecha, "block.piston.extend", 1.0F, 0.5F);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, GREEN, 1F), true, true, s.mecha.x, s.mecha.y + 0.2,
			s.mecha.z, 0, 5, 0, 0, 1);
	}

	private static List<FxModel> models(State s) {
		List<FxModel> list = new ArrayList<>(3);
		for (FxModel m : new FxModel[] { s.body, s.arm, s.drill }) {
			if (m != null && !m.isRemoved() && !m.isClosing()) {
				list.add(m);
			}
		}
		return list;
	}

	// ---------- Squelette du mecha (repère : origine aux pieds) ----------

	private static Matrix4f bodyMatrix(State s, float k) {
		return new Matrix4f().rotateY(s.yaw + s.turn).translate(0, 1.5F * BODY_SCALE, 0).rotateX(s.lean).scale(BODY_SCALE * k);
	}

	private static float raisedSwing(State s) {
		return -Mth.HALF_PI + s.pitch;
	}

	/** Bras droit : accroché à l'épaule du corps (même penchant), tourné de {@code swing} (négatif = vers l'avant). */
	private static Matrix4f armMatrix(State s, float swing, float k) {
		Matrix4f body = new Matrix4f().rotateY(s.yaw + s.turn).translate(0, 1.5F * BODY_SCALE, 0).rotateX(s.lean).scale(BODY_SCALE * k);
		Vector3f sh = body.transformPosition(new Vector3f(SHOULDER));
		return new Matrix4f().translate(sh).rotateY(s.yaw).rotateX(swing).scale(BODY_SCALE * k);
	}

	/** Perceuse : au poignet, dans le prolongement du bras, tournée de {@code spin} sur son axe. */
	private static Matrix4f drillMatrix(State s, float k) {
		return armMatrix(s, s.swing, k).translate(0, -1.5F, 0).rotateX(Mth.PI).rotateY(s.spin).scale(s.drillScale)
			.translate(0, 1.5F, 0);
	}

	private static Vec3 wrist(State s) {
		Vector3f w = armMatrix(s, s.swing, 1F).transformPosition(new Vector3f(0, -1.5F, 0));
		return s.mecha.add(w.x, w.y, w.z);
	}

	private static double drillLength(State s) {
		return 3.0 * BODY_SCALE * s.drillScale;
	}

	private static void pose(State s, int interpolation) {
		if (s.body != null && !s.body.isClosing()) {
			s.body.moveTo(s.mecha).interpolation(interpolation).pose(bodyMatrix(s, 1F));
		}
		if (s.arm != null && !s.arm.isClosing()) {
			s.arm.moveTo(s.mecha).interpolation(interpolation).pose(armMatrix(s, s.swing, 1F));
		}
		if (s.drill != null && !s.drill.isClosing()) {
			s.drill.moveTo(s.mecha).interpolation(interpolation).pose(drillMatrix(s, 1F));
		}
	}

	// ---------- Séquence ----------

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		int t = ++s.t;
		s.spin += s.spinRate;
		if (t < RAISE) {
			tickSummon(ctx, s, t);
		} else if (t < SPIN) {
			tickRaise(ctx, s, t - RAISE);
		} else if (t < DIG) {
			tickSpin(ctx, s, t - SPIN);
		} else if (t < POSE) {
			tickDig(ctx, s, t - DIG);
		} else if (t < END) {
			tickPose(ctx, s, t - POSE);
		} else {
			ctx.end();
		}
		tickRings(s);
	}

	/** Invocation : le mecha grandit au milieu d'un tourbillon d'énergie verte. */
	private static void tickSummon(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		if (t == 1) {
			pose(s, SUMMON - 3);
		}
		if (t % 2 == 0) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.HELIX, GREEN, 1.9F), true, false, s.mecha.x, s.mecha.y, s.mecha.z, 0,
				0, 4.6, 0, 1.0);
		}
		Vec3 c = s.mecha.add(0, 2, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPIRAL_ENERGY, 0xFFFFFF, 1.2F), true, false, c.x, c.y, c.z, 3,
			1.2, 1.6, 1.2, 0.05);
		if (t == 8) {
			SpellFx.sound(level, s.mecha, "block.anvil.place", 0.6F, 0.7F);
		}
	}

	/** Phase 1 : il lève le bras, la perceuse grossit jusqu'à 3 fois sa taille dans une énergie verte qui tourbillonne. */
	private static void tickRaise(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		if (t == 0) {
			s.swing = raisedSwing(s);
			pose(s, 6);
			SpellFx.sound(level, s.mecha, "entity.ravager.roar", 0.7F, 1.5F);
			SpellFx.sound(level, s.mecha, "block.piston.contract", 1.0F, 0.6F);
			return;
		}
		float p = Math.min(1F, t / 19F);
		s.drillScale = DRILL_SMALL + (DRILL_BIG - DRILL_SMALL) * (1F - (1F - p) * (1F - p));
		s.spinRate = 0.05F;
		if (t >= 6 && t % 2 == 0) {
			pose(s, 2);
		}
		helix(ctx, s, 1.0F + 0.8F * p);
		if (t % 5 == 0) {
			SpellFx.sound(level, s.mecha, "block.beacon.ambient", 1.0F, 0.8F + p);
		}
	}

	/** Phase 2 : la perceuse tourne de plus en plus vite, le mecha se ramasse avant de s'élancer. */
	private static void tickSpin(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		float p = t / 19F;
		s.spinRate = 0.15F + 0.9F * p;
		s.lean = -0.18F * p;
		pose(s, 1);
		helix(ctx, s, 1.8F);
		Vec3 tip = wrist(s).add(s.dir.scale(drillLength(s)));
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, 0xFFFFFF, 1.2F), true, false, tip.x, tip.y, tip.z,
			2 + (int) (p * 4), 0.3, 0.3, 0.3, 0.3);
		if (t % 3 == 0) {
			SpellFx.sound(level, s.mecha, "block.grindstone.use", 1.0F, 0.6F + 1.4F * p);
		}
		if (t == 0) {
			SpellFx.sound(level, s.mecha, "block.beacon.activate", 1.2F, 1.4F);
		}
		if (t == 14) {
			ScreenFx.speed(level, ctx.caster().position(), 4, 0.6F, PALE, 8);
		}
	}

	/** Phase 3 : il fonce et creuse le tunnel (une tranche de bloc par tick), frappe les mobs, débris et ondes de choc. */
	private static void tickDig(SpellContext ctx, State s, int k) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		if (k == 0) {
			s.slices = tunnel(s);
			s.lean = 0.25F;
			ScreenFx.flash(level, s.mecha, 32, 0.4F, GREEN);
			ScreenFx.speed(level, ctx.caster().position(), 6, 1F, PALE, DIG_TICKS);
			SpellFx.sound(level, s.mecha, "entity.generic.explode", 1.5F, 0.7F);
			SpellFx.sound(level, s.mecha, "entity.firework_rocket.launch", 1.5F, 0.5F);
		}
		double travel = TUNNEL - drillLength(s);
		s.mecha = s.mecha0.add(s.dir.scale(Math.max(0, travel) * (k + 1) / DIG_TICKS));
		pose(s, 1);

		Vec3 w = wrist(s);
		Vec3 tip = w.add(s.dir.scale(drillLength(s)));
		carve(ctx, s, (int) Math.min(TUNNEL - 1, Math.floor(drillLength(s) + Math.max(0, travel) * (k + 1) / DIG_TICKS)), tip);
		strike(ctx, s, w, tip);
		helix(ctx, s, 2.5F);

		// Réacteurs dans le dos.
		Vec3 back = s.mecha.add(s.dir.scale(-0.7)).add(0, 2.4, 0);
		level.sendParticles(ParticleTypes.FLAME, true, false, back.x, back.y, back.z, 4, 0.25, 0.2, 0.25, 0.04);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPIRAL_ENERGY, 0xFFFFFF, 0.8F), true, false, back.x, back.y, back.z, 2,
			0.2, 0.2, 0.2, 0.02);

		if (k % 3 == 0) {
			MagicCircle ring = ctx.fx().circle("titan_drill", tip, s.dir, 1.5F, GREEN);
			if (ring != null) {
				ring.setSpin(24F).flash();
				s.rings.add(ring);
				s.ringAges.add(0);
			}
			SpellFx.sound(level, tip, "block.stone.break", 1.4F, 0.5F + r.nextFloat() * 0.4F);
		}
		if (k % 5 == 0) {
			ScreenFx.shake(level, ctx.caster().position(), 40, 1.2F, 6);
			SpellFx.sound(level, tip, "entity.generic.explode", 0.7F, 1.3F);
		}
		if (k % 2 == 0) {
			SpellFx.sound(level, tip, "block.grindstone.use", 1.2F, 2.0F);
		}
	}

	/** Pose finale : arrêt net (impact massif), perceuse brandie vers le ciel, puis le mecha disparaît. */
	private static void tickPose(SpellContext ctx, State s, int k) {
		ServerLevel level = ctx.level();
		if (k == 0) {
			Vec3 tip = wrist(s).add(s.dir.scale(drillLength(s)));
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, tip.x, tip.y, tip.z, 1, 0, 0, 0, 0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPIRAL_ENERGY, 0xFFFFFF, 1.6F), true, true, tip.x, tip.y, tip.z, 30,
				1.5, 1.5, 1.5, 0.2);
			ScreenFx.shake(level, tip, 48, 1.6F, 12);
			SpellFx.sound(level, tip, "entity.generic.explode", 2.0F, 0.6F);
			SpellFx.sound(level, tip, "block.anvil.land", 0.8F, 0.5F);
			s.lean = 0F;
			s.turn = 0.35F;
			s.swing = -Mth.PI + 0.35F;
			s.spinRate = 0.5F;
			pose(s, 6);
		} else if (k < VANISH - POSE) {
			s.spinRate = Math.max(0.05F, s.spinRate * 0.9F);
			if (k % 2 == 0) {
				pose(s, 2);
			}
			if (k == 6) {
				SpellFx.sound(level, s.mecha, "entity.player.levelup", 1.0F, 0.6F);
				Vec3 c = s.mecha.add(0, 2.5, 0);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.HELIX, GREEN, 2.2F), true, false, s.mecha.x, s.mecha.y, s.mecha.z,
					0, 0, 5.5, 0, 1.0);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, PALE, 1.4F), true, false, c.x, c.y, c.z, 20, 1.2, 1.8, 1.2,
					0.1);
			}
		} else if (k == VANISH - POSE) {
			Vec3 c = s.mecha.add(0, 2, 0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPIRAL_ENERGY, 0xFFFFFF, 1.3F), true, true, c.x, c.y, c.z, 40,
				1.2, 2, 1.2, 0.15);
			SpellFx.sound(level, c, "block.beacon.deactivate", 1.2F, 0.8F);
			for (FxModel m : models(s)) {
				m.close(6);
			}
		}
	}

	// ---------- Tunnel, coups, effets ----------

	/** Les blocs du tunnel (rond, rayon 2,5 autour de l'axe), rangés par tranche d'un bloc le long de l'axe. */
	private static List<List<BlockPos>> tunnel(State s) {
		List<List<BlockPos>> slices = new ArrayList<>(TUNNEL);
		for (int i = 0; i < TUNNEL; i++) {
			slices.add(new ArrayList<>());
		}
		Vec3 a = s.wrist0;
		Vec3 b = a.add(s.dir.scale(TUNNEL));
		AABB box = new AABB(a, b).inflate(TUNNEL_RADIUS + 1);
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
				BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			Vec3 c = Vec3.atCenterOf(pos);
			Vec3 rel = c.subtract(a);
			double along = rel.dot(s.dir);
			if (along < 0 || along >= TUNNEL) {
				continue;
			}
			double side = rel.subtract(s.dir.scale(along)).length();
			if (side <= TUNNEL_RADIUS) {
				slices.get((int) along).add(pos.immutable());
			}
		}
		return slices;
	}

	/** Creuse les tranches jusqu'à {@code upTo} : débris projetés vers l'arrière, étincelles sur la pierre. */
	private static void carve(SpellContext ctx, State s, int upTo, Vec3 tip) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		boolean terrain = ArcanumConfig.titanDrillTerrain();
		int shown = 0;
		boolean stone = false;
		while (s.carved < upTo) {
			s.carved++;
			for (BlockPos p : s.slices.get(s.carved)) {
				BlockState state = level.getBlockState(p);
				if (state.isAir() || !terrain || !ctx.edits().canEdit(p)) {
					continue;
				}
				if (!state.getFluidState().isEmpty()) {
					continue; // l'eau et la lave restent (pas de tunnel inondé d'un coup)
				}
				stone |= state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.STONE_ORE_REPLACEABLES)
					|| state.getDestroySpeed(level, p) >= 1.5F;
				if (shown < 3) {
					shown++;
					Vec3 c = Vec3.atCenterOf(p);
					Vec3 v = s.dir.scale(-0.55).add((r.nextDouble() - 0.5) * 0.5, 0.25 + r.nextDouble() * 0.3, (r.nextDouble() - 0.5) * 0.5);
					ctx.fx().debrisThrown(state, c, v, 20, 0.55F);
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), c.x, c.y, c.z, 8, 0.4, 0.4, 0.4, 0.15);
				}
				ctx.edits().destroyQuiet(p);
			}
		}
		if (stone) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, 0xFFFFFF, 1.3F), true, false, tip.x, tip.y, tip.z, 12,
				0.6, 0.6, 0.6, 0.4);
		}
	}

	/** Les mobs sur la perceuse : 40 de base une fois chacun, et un fort recul vers l'avant. */
	private static void strike(SpellContext ctx, State s, Vec3 wrist, Vec3 tip) {
		ServerLevel level = ctx.level();
		float dmg = ArcanumConfig.titanDrillDamage();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(wrist, tip).inflate(HIT_RADIUS + 1),
				e -> ctx.canAffect(e) && !s.hit.contains(e.getUUID()))) {
			Vec3 c = e.getBoundingBox().getCenter();
			if (ThunderDragonSpell.distToSegment(c, wrist, tip.add(s.dir.scale(1.0))) > HIT_RADIUS + e.getBbWidth() / 2) {
				continue;
			}
			s.hit.add(e.getUUID());
			ctx.damage(e, dmg);
			SpellFx.push(e, s.dir.scale(2.5).add(0, 0.6, 0));
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, 0xFFFFFF, 1.4F), true, false, c.x, c.y, c.z, 14,
				0.4, 0.5, 0.4, 0.45);
			SpellFx.sound(level, c, "entity.player.attack.crit", 1.2F, 0.6F);
		}
	}

	/** Double hélice d'énergie verte autour de la perceuse (fabriquée par le client). */
	private static void helix(SpellContext ctx, State s, float radius) {
		Vec3 w = wrist(s);
		Vec3 axis = s.dir.scale(drillLength(s) + 0.5);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.HELIX, GREEN, radius), true, false, w.x, w.y, w.z, 0,
			axis.x, axis.y, axis.z, 1.0);
	}

	/** Anneaux d'onde de choc : ils s'élargissent quelques ticks puis se referment. */
	private static void tickRings(State s) {
		for (int i = s.rings.size() - 1; i >= 0; i--) {
			MagicCircle ring = s.rings.get(i);
			int age = s.ringAges.get(i) + 1;
			s.ringAges.set(i, age);
			if (ring.isRemoved()) {
				s.rings.remove(i);
				s.ringAges.remove(i);
				continue;
			}
			ring.setRadius(1.5F + age * 0.55F);
			if (age == 6) {
				ring.close(4);
			}
		}
	}
}
