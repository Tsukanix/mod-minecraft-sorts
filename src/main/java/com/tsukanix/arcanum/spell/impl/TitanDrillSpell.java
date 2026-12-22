package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.EndReason;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.BulkEdits;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Foreuse titan (vague 8, docs/PROMPT-VAGUE8.md, sort 3 ; vague 8b : « aussi large que le Soleil volé ») — TAP, la
 * séquence se joue seule.
 *
 * <p>Un mecha rouge (notre design : visière jaune d'une pièce, noyau vert, rivets, bras droit à perceuse) s'assemble
 * dans un tourbillon d'énergie devant le lanceur, lève sa perceuse qui grossit jusqu'à 3 fois sa taille et la fait
 * tourner à pleine vitesse. Puis il la <b>lance</b> : elle devient une perceuse géante d'énergie, aussi large que le
 * cratère du Soleil volé (rayon {@link #BORE_RADIUS}), qui s'enfonce dans la direction du regard (inclinaison limitée à
 * 40°) et creuse un entonnoir puis un tunnel rond sur {@link #BORE_END} blocs. Le trou commence à quelques blocs devant
 * le lanceur, en pointe, et s'élargit à 45° : le lanceur n'est jamais au bord d'un précipice.
 *
 * <p>Performances : le creusement passe par {@link BulkEdits} (au plus 15 ms par tick, permissions par chunk, sections
 * vides sautées, pas de mise à jour des voisins). La perceuse avance au rythme du creusement : elle « mouline » tant que
 * le serveur n'a pas fini. Les liquides restent en place (pas d'inondation géante d'un coup).
 */
public class TitanDrillSpell extends Spell {
	private static final SpellStats STATS = SpellStats.tap(60, 160, 30);
	static final int SUMMON = 15;
	static final int RAISE = SUMMON;
	static final int SPIN = RAISE + 20;
	static final int LAUNCH = SPIN + 20; // impulsion du lanceur
	static final int FIRE = LAUNCH + 9;
	/** Saut du lanceur (demande de Tsukanix, 21 déc. 2026) : 5 blocs en arrière et 20 de haut. */
	static final double JUMP_BACK = 5;
	/** Élan vertical qui monte à 20 blocs (gravité 0,08, frottement 0,98) ; environ 46 ticks de vol. */
	static final double JUMP_RISE = 2.0;
	/** Ticks où la chute est annulée : le vol, plus une marge pour la latence. */
	static final int JUMP_GUARD = 90;
	/** Perceuse géante : rayon (celui du cratère du Soleil volé), début de l'entonnoir et fin du tunnel (blocs depuis le poignet). */
	static final double BORE_RADIUS = StolenSunSpell.CRATER_RADIUS;
	static final double BORE_START = 6;
	static final double BORE_END = BORE_START + BORE_RADIUS + 62;
	/** Pente de l'entonnoir (rayon gagné par bloc d'avance). */
	static final double BORE_SLOPE = 1.0;
	/** Vitesse maximale de la perceuse (blocs par tick) ; elle reste à quelques blocs du front creusé. */
	static final double DRIVE_SPEED = 3.5;
	static final int MAX_DRIVE_TICKS = 900;
	static final int POSE_TICKS = 16;
	static final int VANISH_TICKS = 7;
	static final float BODY_SCALE = 1.35F;
	static final float DRILL_SMALL = 0.7F;
	static final float DRILL_BIG = 2.1F;
	static final float MAX_PITCH = 40F;
	static final int GREEN = 0x3CFF7A;
	static final int PALE = 0xB6FFD0;
	/** Épaule droite dans le modèle du corps (blocs depuis le centre du modèle). */
	private static final Vector3f SHOULDER = new Vector3f(-0.71875F, 0.875F, -0.03125F);
	/** Perceuse du modèle : rayon de la base et longueur à l'échelle 1 (blocs). */
	private static final float MODEL_RADIUS = 7.4F / 16F;
	private static final float MODEL_LENGTH = 3F;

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

	private enum Phase { BUILD, DRIVE, POSE }

	private static final class State {
		Phase phase = Phase.BUILD;
		int t;
		int k;
		float yaw;
		float pitch;
		Vec3 dir;
		Vec3 mecha0;
		Vec3 wrist0;
		Vec3 mecha;
		FxModel body;
		FxModel arm;
		FxModel drill;
		FxModel giant;
		float spin;
		float spinRate;
		float drillScale = DRILL_SMALL;
		float lean;
		float swing;
		float turn;
		Bore bore;
		/** Pointe de la perceuse géante (blocs depuis le poignet, le long de l'axe), sa longueur et le rayon de sa base. */
		double tip;
		double length;
		double radius;
		final SpellMusic.DrillScore score = new SpellMusic.DrillScore();
		Vec3 pad, depart;
		int guard;
		double speed = 0.24;
		boolean finished;
		final Set<UUID> hit = new HashSet<>();
		final List<MagicCircle> rings = new ArrayList<>();
		final List<Integer> ringAges = new ArrayList<>();
		final List<Float> ringSizes = new ArrayList<>();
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
		s.score.start(level, caster);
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
		guardJump(ctx.caster(), s);
		int t = ++s.t;
		s.spin += s.spinRate;
		switch (s.phase) {
			case BUILD -> {
				if (t < RAISE) {
					tickSummon(ctx, s, t);
				} else if (t < SPIN) {
					tickRaise(ctx, s, t - RAISE);
				} else if (t < LAUNCH) {
					tickSpin(ctx, s, t - SPIN);
				} else if (t == LAUNCH) {
					eject(ctx, s);
				} else if (t < FIRE) {
					pose(s, 1);
					helix(ctx, s, 1.95F);
				} else {
					if (s.pad == null || !padSafe(ctx.caster(), s.pad) || !clear(ctx.caster().position(), s.wrist0, s.dir)) {
						abortJump(ctx);
						return;
					}
					s.phase = Phase.DRIVE;
					s.k = 0;
					launch(ctx, s);
				}
			}
			case DRIVE -> {
				tickDrive(ctx, s, s.k++);
				if (s.k > MAX_DRIVE_TICKS && !s.finished) { ctx.end(); return; }
				if (s.finished) {
					s.phase = Phase.POSE;
					s.k = 0;
				}
			}
			case POSE -> {
				tickPose(ctx, s, s.k++);
				if (s.k > POSE_TICKS + VANISH_TICKS) {
					ctx.end();
				}
			}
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

	/** Le saut ne déplace ni le poignet de référence ni la direction du tir. */
	private static void eject(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		Vec3 back = new Vec3(-s.dir.x, 0, -s.dir.z).normalize();
		// Le saut complet d'abord ; moins haut ou moins loin seulement si un plafond ou un obstacle l'empêche.
		double perBlock = 1 / (1 + (p.onGround() ? 0.546 : 0.91) / (1 - 0.91));
		for (double rise : new double[] {JUMP_RISE, 1.52, 1.07, 0.69, 0.42}) {
			for (double blocks : new double[] {JUMP_BACK, 3.8, 2.4, 1.3}) {
				Vec3 kick = back.scale(blocks * perBlock).add(0, rise, 0);
				Vec3 pad = landing(p, s.wrist0, s.dir, kick);
				if (pad == null || p.isPassenger() || p.isFallFlying() || p.isInWater() || p.isInLava()) continue;
				s.pad = pad;
				s.depart = p.position();
				s.guard = JUMP_GUARD;
				p.fallDistance = 0;
				p.setDeltaMovement(kick);
				p.connection.send(new ClientboundSetEntityMotionPacket(p));
				SpellFx.sound(ctx.level(), p.position(), "entity.firework_rocket.launch", 0.85F, 1.25F);
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.SPIRAL_ENERGY, GREEN, 1.4F),
					p.getX(), p.getY(), p.getZ(), 24, 0.42, 0.14, 0.42, 0.16);
				return;
			}
		}
		abortJump(ctx);
	}

	private static void abortJump(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		if (!Mana.creative(p) && !Mana.get(p).infinite()) Mana.refund(p, STATS.manaMin());
		p.sendSystemMessage(Component.translatable("message.arcanum.drill_clearance"), true);
		ctx.cancel();
	}

	/** Marge autour du joueur et de ses appuis, y compris aux extrémités du tunnel. */
	static boolean clear(Vec3 foot, Vec3 origin, Vec3 dir) {
		Vec3 rel = foot.add(0, 0.5, 0).subtract(origin);
		double u = rel.dot(dir);
		if (u < BORE_START - 2 || u > BORE_END + 2) return true;
		double r = boreRadius(Math.clamp(u + 2, BORE_START, BORE_END)) + 2;
		return rel.lengthSqr() - u * u > r * r;
	}

	private static boolean open(ServerPlayer p, AABB space) {
		ServerLevel level = p.level();
		if (!level.getWorldBorder().isWithinBounds(space)) return false;
		for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(space.minX, space.minY, space.minZ),
				BlockPos.containing(space.maxX, space.maxY, space.maxZ))) {
			if (!level.isInWorldBounds(q) || !level.isLoaded(q)) return false;
			BlockState b = level.getBlockState(q);
			if (!b.getFluidState().isEmpty() || b.is(BlockTags.FIRE) || b.is(Blocks.POWDER_SNOW)
					|| b.is(Blocks.CACTUS) || b.is(Blocks.SWEET_BERRY_BUSH) || b.is(Blocks.COBWEB)) return false;
		}
		return level.noCollision(p, space);
	}

	private static boolean padSafe(ServerPlayer p, Vec3 pad) {
		ServerLevel level = p.level();
		if (!open(p, new AABB(pad.x - 0.4, pad.y + 0.01, pad.z - 0.4, pad.x + 0.4, pad.y + 1.9, pad.z + 0.4))) return false;
		for (double dx : new double[]{-0.39, 0.39}) for (double dz : new double[]{-0.39, 0.39}) {
			BlockPos q = BlockPos.containing(pad.x + dx, pad.y - 0.05, pad.z + dz);
			if (!level.isLoaded(q)) return false;
			BlockState b = level.getBlockState(q);
			if (!b.isCollisionShapeFullBlock(level, q) || !b.getFluidState().isEmpty()
					|| b.is(Blocks.MAGMA_BLOCK) || b.is(Blocks.CACTUS) || b.is(Blocks.SLIME_BLOCK)
					|| b.getBlock() instanceof net.minecraft.world.level.block.FallingBlock) return false;
		}
		return true;
	}

	/**
	 * Simulation prudente sans entrée clavier. Vérifie chaque volume balayé et un sol plein au retour, jusqu'à 3 blocs plus
	 * haut ou plus bas que le départ (terrain en pente).
	 */
	static Vec3 landing(ServerPlayer p, Vec3 origin, Vec3 axis, Vec3 kick) {
		Vec3 from = p.position(), at = from, v = kick;
		if (!clear(from, origin, axis)) return null;
		double ground = Math.ceil(from.y - 0.001);
		for (int i = 0; i < 60; i++) {
			Vec3 next = at.add(v);
			boolean down = false;
			if (v.y < 0) {
				for (double y = Math.min(Math.floor(at.y), ground + 3); y >= Math.max(next.y, ground - 3) && !down; y--) {
					Vec3 pad = new Vec3(next.x, y, next.z);
					if (padSafe(p, pad)) {
						next = pad;
						down = true;
					}
				}
				if (!down && next.y < ground - 3) return null;
			}
			AABB box = p.getBoundingBox().move(at.subtract(from)).expandTowards(next.subtract(at)).deflate(0.001);
			if (!clear(next, origin, axis) || !open(p, box)) return null;
			if (down) return next;
			at = next;
			double drag = i == 0 && p.onGround() ? 0.546 : 0.91;
			v = new Vec3(v.x * drag, (v.y - 0.08) * 0.98, v.z * drag);
		}
		return null;
	}

	private static void guardJump(ServerPlayer p, State s) {
		if (s.guard <= 0) return;
		s.guard--;
		if (p.getY() < Math.min(s.depart.y, s.pad.y) - 1.5 || p.distanceToSqr(s.depart) > 900 || p.isFallFlying() || p.isPassenger()) {
			s.guard = 0;
			return;
		}
		p.fallDistance = 0;
		if (p.onGround() && s.t > LAUNCH + 3) s.guard = 0;
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) return;
		if (s.bore != null) s.bore.cancelled = true;
		ServerPlayer p = ctx.caster();
		if (s.guard > 0 && p.isAlive() && !p.onGround()) {
			// Sort interrompu en plein saut : pas de dégâts de chute depuis 20 blocs.
			p.fallDistance = 0;
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, true));
		}
		if (!s.finished || reason != EndReason.RELEASED) s.score.stop(ctx.level());
		ctx.setState(null);
	}

	/** Lancement : la perceuse quitte le bras et devient la perceuse géante ; le creusement commence. */
	private static void launch(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		s.lean = 0.25F;
		pose(s, 2);
		s.length = BORE_START - 1.5;
		s.radius = MODEL_RADIUS * BODY_SCALE * s.drillScale;
		s.tip = BORE_START;
		s.score.change(level, SpellMusic.DRILL_DRIVE);
		if (s.drill != null) {
			s.drill.close(3);
		}
		s.giant = ctx.fx().model("mecha_drill", giantCenter(s), giantMatrix(s), 0xFFFFFF, 8F);
		if (s.giant != null) {
			s.giant.everyTick(); // Le relief reste lisible sans contour à travers les murs.
		}
		if (ArcanumConfig.titanDrillTerrain()) {
			s.bore = new Bore(caster, s.wrist0, s.dir);
		}
		ScreenFx.flash(level, s.mecha, 48, 0.5F, GREEN);
		ScreenFx.speed(level, caster.position(), 8, 1F, PALE, 20);
		ScreenFx.shake(level, caster.position(), 64, 1.4F, 14);
		SpellFx.sound(level, s.mecha, "entity.generic.explode", 2.0F, 0.6F);
		SpellFx.sound(level, s.mecha, "entity.firework_rocket.launch", 2.0F, 0.4F);
		SpellFx.sound(level, s.mecha, "block.beacon.power_select", 2.0F, 0.5F);
	}

	/**
	 * La perceuse géante avance au rythme du creusement (jamais plus de quelques blocs devant le front) et grandit en
	 * avançant jusqu'au rayon du Soleil volé ; sa base reste toujours devant le mecha.
	 */
	private static void tickDrive(SpellContext ctx, State s, int k) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		RandomSource r = level.getRandom();
		if ((s.bore != null && s.bore.cancelled) || !clear(caster.position(), s.wrist0, s.dir)) {
			ctx.end();
			return;
		}
		int quality = ArcanumConfig.drillFx();
		// Une seule tranche en vol. La vitesse dépend de la résistance mesurée au passage précédent.
		double factor = s.bore == null ? 1 : 1 / (1 + 0.07 * Math.min(9, s.bore.resistance));
		s.speed += 0.23 * (DRIVE_SPEED * factor - s.speed);
		if (s.bore == null) {
			s.tip = Math.min(BORE_END, s.tip + s.speed);
		} else {
			s.tip = s.bore.front();
			if (!s.bore.busy && !s.bore.done()) s.bore.request(Math.min(BORE_END, s.tip + s.speed));
		}
		// Le mandrin reste dans la section disponible au niveau de la base, loin du joueur.
		s.length = Math.min(BORE_RADIUS, Math.max(4.5, (s.tip - BORE_START) * 0.49));
		s.radius = Math.max(1.5, boreRadius(s.tip - s.length));
		s.spinRate = (float) (0.74 + 0.29 * factor);
		if (s.giant != null && !s.giant.isClosing()) {
			s.giant.moveTo(giantCenter(s)).interpolation(1).pose(giantMatrix(s));
		}
		if (k % 3 == 0) {
			s.lean = 0.25F * (float) Math.exp(-k * 0.11);
			pose(s, 3);
		}

		Vec3 tip = s.wrist0.add(s.dir.scale(s.tip));
		Vec3 base = s.wrist0.add(s.dir.scale(s.tip - s.length));
		if (s.bore != null && s.bore.contact != null) {
			Vec3 point = s.bore.contact;
			BlockState material = s.bore.lastState;
			s.bore.contact = null;
			Vec3 radial = point.subtract(s.wrist0);
			Vec3 tangent = s.dir.cross(radial).normalize();
			Vec3 out = tangent.scale(0.37).subtract(s.dir.scale(0.46)).add(0, 0.17, 0);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, material), point.x, point.y, point.z,
				4 * quality, 0.4, 0.35, 0.4, 0.2);
			if (material.getBlock().defaultDestroyTime() >= 1.4F)
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, 0xFFAB40, 1.6F),
					point.x, point.y, point.z, 3 * quality, 0.28, 0.25, 0.28, 0.37);
			if (quality > 1 && k % (quality == 3 ? 2 : 4) == 0 && level.isLoaded(BlockPos.containing(point.add(out.scale(9))))) {
				ctx.fx().debrisThrown(material, point, out, 10, 0.48F);
			}
			if (k % 4 == 0) SpellFx.sound(level, point, "block.stone.break", 1.5F, 0.72F);
		}
		if (k % (4 - quality) == 0) {
			SpellStage.far(level, SoftParticles.CLOUD, tip, 4 * quality, s.radius * 0.3, 0.24);
			SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.SPIRAL_ENERGY, 0xFFFFFF, 3F),
				base.lerp(tip, 0.3), 4 * quality, s.radius * 0.43, 0.17);
		}
		// Anneaux d'onde de choc autour de la base, qui s'élargissent puis se referment.
		if (k % (11 - 2 * quality) == 0) {
			MagicCircle ring = ctx.fx().circle("titan_drill", base, s.dir, (float) Math.max(1.5, s.radius * 0.9), GREEN);
			if (ring != null) {
				ring.setSpin(18F).flash();
				s.rings.add(ring);
				s.ringAges.add(0);
				s.ringSizes.add((float) Math.max(1.5, s.radius * 0.9));
			}
		}
		// Réacteurs du mecha.
		Vec3 back = s.mecha.add(s.dir.scale(-0.7)).add(0, 2.4, 0);
		level.sendParticles(SoftParticles.FLAME, true, false, back.x, back.y, back.z, 4, 0.25, 0.2, 0.25, 0.04);
		if (k % 20 == 0) {
			ScreenFx.speed(level, caster.position(), 8, 0.8F, PALE, 22);
		}
		if (k % 5 == 0) {
			ScreenFx.shake(level, tip, BORE_RADIUS * 2.5, 1.1F, 7);
			SpellFx.sound(level, tip, "entity.generic.explode", 3.0F, 0.5F + r.nextFloat() * 0.3F);
		}
		if (k % 3 == 0) {
			SpellFx.sound(level, s.mecha, "block.grindstone.use", 1.5F, 0.5F + r.nextFloat() * 0.3F);
		}
		strike(ctx, s);

		boolean carved = s.bore == null || s.bore.done();
		if (carved && s.tip >= BORE_END - 0.01) {
			finale(ctx, s, tip);
			s.finished = true;
			s.score.change(level, SpellMusic.DRILL_END);
		}
	}

	/** Bout du tunnel : explosion d'énergie, la perceuse géante se dissipe. */
	private static void finale(SpellContext ctx, State s, Vec3 tip) {
		ServerLevel level = ctx.level();
		SpellStage.far(level, SoftParticles.EXPLOSION_EMITTER, tip, 12, 8, 0);
		SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.SPIRAL_ENERGY, 0xFFFFFF, 5F), tip, 120, 12, 0.6);
		SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, PALE, 4F), tip, 80, 14, 0.4);
		MagicCircle blast = ctx.fx().circle("titan_drill", tip, s.dir, 6F, GREEN);
		if (blast != null) {
			blast.flash().setRadius((float) BORE_RADIUS * 1.4F).setSpin(20F).close(30);
		}
		ScreenFx.flash(level, tip, BORE_RADIUS * 3, 0.6F, GREEN);
		ScreenFx.shake(level, tip, BORE_RADIUS * 3, 2.0F, 20);
		SpellFx.sound(level, tip, "entity.generic.explode", 8.0F, 0.4F);
		SpellFx.sound(level, tip, "entity.warden.sonic_boom", 6.0F, 0.6F);
		if (s.giant != null) {
			s.giant.close(10);
		}
		if (s.bore != null) {
			Arcanum.LOGGER.info("Foreuse titan : {} blocs creusés en {} ticks", s.bore.writer.changed(), s.k);
		}
	}

	/** Centre du modèle de la perceuse géante (le centre du modèle est au milieu de la perceuse). */
	private static Vec3 giantCenter(State s) {
		return s.wrist0.add(s.dir.scale(s.tip - s.length / 2));
	}

	/** Perceuse géante : axe du modèle (+Y, pointe en haut) tourné vers la direction du tunnel, étirée à sa taille. */
	private static Matrix4f giantMatrix(State s) {
		Quaternionf q = new Quaternionf().rotationTo(0, 1, 0, (float) s.dir.x, (float) s.dir.y, (float) s.dir.z);
		float sx = (float) (s.radius / MODEL_RADIUS);
		float sy = (float) (s.length / MODEL_LENGTH);
		return new Matrix4f().rotate(q).rotateY(s.spin).scale(sx, sy, sx);
	}
	/** Pose finale : le mecha se redresse, bras levé vers le ciel, puis disparaît. */
	private static void tickPose(SpellContext ctx, State s, int k) {
		ServerLevel level = ctx.level();
		if (k == 0) {
			SpellFx.sound(level, s.mecha, "block.anvil.land", 0.8F, 0.5F);
			s.lean = 0F;
			s.turn = 0.35F;
			s.swing = -Mth.PI + 0.35F;
			s.spinRate = 0.5F;
			pose(s, 6);
		} else if (k < POSE_TICKS) {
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
		} else if (k == POSE_TICKS) {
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

	/** Rayon du trou à {@code u} blocs du poignet le long de l'axe (entonnoir à 45°, puis tunnel), ou -1 hors du trou. */
	static double boreRadius(double u) {
		if (u < BORE_START || u > BORE_END) {
			return -1;
		}
		return Math.min(BORE_RADIUS, (u - BORE_START) * BORE_SLOPE + 1.5);
	}

	/** Les mobs dans le trou, derrière la pointe : 40 de base une fois chacun, et un fort recul vers l'avant. */
	private static void strike(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		float dmg = ArcanumConfig.titanDrillDamage();
		Vec3 a = s.wrist0.add(s.dir.scale(Math.max(0, s.tip - s.length)));
		Vec3 b = s.wrist0.add(s.dir.scale(s.tip));
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(Math.max(s.radius, boreRadius(s.tip)) + 2),
				e -> ctx.canAffect(e) && !s.hit.contains(e.getUUID()))) {
			Vec3 c = e.getBoundingBox().getCenter();
			Vec3 rel = c.subtract(s.wrist0);
			double u = rel.dot(s.dir);
			double lim = boreRadius(u);
			if (u > s.tip || lim < 0 || rel.subtract(s.dir.scale(u)).length() > lim + e.getBbWidth() / 2) {
				continue;
			}
			s.hit.add(e.getUUID());
			ctx.blast(e, dmg, 1, rel.subtract(s.dir.scale(u)).length(), lim + e.getBbWidth() / 2);
			SpellFx.push(e, s.dir.scale(2.5).add(0, 0.8, 0));
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, 0xFFFFFF, 1.4F), true, false, c.x, c.y, c.z, 14,
				0.4, 0.5, 0.4, 0.45);
			SpellFx.sound(level, c, "entity.player.attack.crit", 1.2F, 0.6F);
		}
	}

	/**
	 * Le creusement du trou, découpé (voir {@link BulkEdits}) : les sections de 16 × 16 × 16 qui touchent le trou, rangées
	 * de la plus proche à la plus lointaine le long de l'axe ; les sections vides (air) et les chunks non chargés ou
	 * protégés sont sautés ; on reprend au milieu d'une section si le temps du tick est écoulé.
	 */
	static final class Bore implements BulkEdits.Job {
		private static final double HALF_DIAGONAL = 8 * Math.sqrt(3);
		final BulkEdits.Writer writer;
		private final ServerLevel level;
		private final ServerPlayer owner;
		private final Vec3 origin;
		private final Vec3 dir;
		private final long[] sections;
		private final double[] minU;
		private int index;
		private int layer = 15;
		private final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		BlockState lastState;

		Bore(ServerPlayer caster, Vec3 origin, Vec3 dir) {
			this.owner = caster;
			this.writer = new BulkEdits.Writer(caster);
			this.level = caster.level();
			this.origin = origin;
			this.dir = dir;
			Vec3 a = origin.add(dir.scale(BORE_START));
			Vec3 b = origin.add(dir.scale(BORE_END));
			AABB box = new AABB(a, b).inflate(BORE_RADIUS + 1);
			int minSy = Math.max(level.getMinSectionY(), ((int) Math.floor(box.minY)) >> 4);
			int maxSy = Math.min(level.getMaxSectionY(), ((int) Math.floor(box.maxY)) >> 4);
			List<double[]> found = new ArrayList<>();
			for (int sx = ((int) Math.floor(box.minX)) >> 4; sx <= ((int) Math.floor(box.maxX)) >> 4; sx++) {
				for (int sz = ((int) Math.floor(box.minZ)) >> 4; sz <= ((int) Math.floor(box.maxZ)) >> 4; sz++) {
					for (int sy = minSy; sy <= maxSy; sy++) {
						Vec3 rel = new Vec3(sx * 16 + 8 - origin.x, sy * 16 + 8 - origin.y, sz * 16 + 8 - origin.z);
						double u = rel.dot(dir);
						double side = rel.subtract(dir.scale(u)).length();
						if (u + HALF_DIAGONAL < BORE_START || u - HALF_DIAGONAL > BORE_END || side - HALF_DIAGONAL > BORE_RADIUS) {
							continue;
						}
						found.add(new double[] { u - HALF_DIAGONAL, sx, sy, sz });
					}
				}
			}
			found.sort((p, q) -> Double.compare(p[0], q[0]));
			sections = new long[found.size()];
			minU = new double[found.size()];
			for (int i = 0; i < found.size(); i++) {
				double[] p = found.get(i);
				sections[i] = SectionPos.asLong((int) p[1], (int) p[2], (int) p[3]);
				minU[i] = p[0];
			}
		}

		// Une tâche ne traite qu'une tranche de la course. Le serveur ne peut pas excaver la suivante
		// tant que le sort n'a pas lu le front et mis à jour la position de la pointe.
		boolean busy, cancelled;
		private double completed = BORE_START, target = BORE_START;
		private int first;
		private boolean initial = true;
		private double resistance, hardness;
		private int materialCount;
		private Vec3 contact;

		double front() { return completed; }
		boolean done() { return completed >= BORE_END; }

		void request(double limit) {
			if (cancelled || busy || limit <= completed) return;
			target = Math.min(limit, BORE_END);
			while (first < sections.length && minU[first] + 2 * HALF_DIAGONAL < completed) first++;
			index = first;
			layer = 15;
			materialCount = 0;
			hardness = 0;
			busy = true;
			BulkEdits.submit(this);
		}

		@Override
		public boolean step(long deadline) {
			if (cancelled || !owner.isAlive() || owner.isRemoved() || owner.level() != level
					|| !clear(owner.position(), origin, dir) || !ArcanumConfig.titanDrillTerrain()) {
				cancelled = true;
				busy = false;
				return true;
			}
			while (index < sections.length && minU[index] <= target) {
				long key = sections[index];
				int sx = SectionPos.x(key), sy = SectionPos.y(key), sz = SectionPos.z(key);
				int si = level.getSectionIndexFromSectionY(sy);
				LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
				if (chunk != null && si >= 0 && si < chunk.getSections().length && writer.allowed(sx * 16 + 8, sz * 16 + 8)) {
					LevelChunkSection section = chunk.getSection(si);
					if (!section.hasOnlyAir()) {
						while (layer >= 0) {
							carveLayer(section, sx, sy, sz, layer--);
							if (System.nanoTime() >= deadline) return false;
						}
					}
				}
				index++;
				layer = 15;
				if (System.nanoTime() >= deadline) return false;
			}
			completed = target;
			resistance = materialCount == 0 ? 0 : hardness / materialCount;
			initial = false;
			busy = false;
			return true;
		}

		/** Une couche horizontale de 16 × 16 d'une section, du haut vers le bas. */
		private void carveLayer(LevelChunkSection section, int sx, int sy, int sz, int ly) {
			int y = sy * 16 + ly;
			double ry = y + 0.5 - origin.y;
			for (int lz = 0; lz < 16; lz++) {
				int z = sz * 16 + lz;
				double rz = z + 0.5 - origin.z;
				double rowU = ry * dir.y + rz * dir.z;
				double middle = rowU + (sx * 16 + 8 - origin.x) * dir.x;
				double half = 7.5001 * Math.abs(dir.x);
				if (middle + half < completed || middle - half > target) continue;
				for (int lx = 0; lx < 16; lx++) {
					int x = sx * 16 + lx;
					double rx = x + 0.5 - origin.x;
					double u = rx * dir.x + rowU;
					if (u > target || (initial ? u < completed : u <= completed)) continue;
					double lim = boreRadius(u);
					if (lim < 0 || rx * rx + ry * ry + rz * rz - u * u > lim * lim) {
						continue;
					}
					BlockState state = section.getBlockState(lx, ly, lz);
					if (state.isAir() || !state.getFluidState().isEmpty() || !BulkEdits.Writer.editable(state)) {
						continue;
					}
					m.set(x, y, z);
					if (writer.set(m, Blocks.AIR.defaultBlockState())) {
						hardness += Math.min(9, state.getBlock().defaultDestroyTime());
						if (level.getRandom().nextInt(++materialCount) == 0) {
							lastState = state;
							contact = Vec3.atCenterOf(m);
						}
					}
				}
			}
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
				s.ringSizes.remove(i);
				continue;
			}
			float size = s.ringSizes.get(i);
			ring.setRadius(size * (1F + age * 0.06F));
			if (age == 8) {
				ring.close(5);
			}
		}
	}
}
