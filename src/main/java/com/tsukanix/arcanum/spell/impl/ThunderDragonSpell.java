package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.Lightning;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Dragon-Tonnerre (vague 8, docs/PROMPT-VAGUE8.md, sort 1) — CHARGE.
 *
 * <p>Maintenir : des arcs électriques crépitent autour des jambes. Relâcher : le lanceur file en ligne droite (8 à 20 blocs
 * selon la charge, arrêt avant un mur, il monte les marches) dans un éclair. Derrière lui, un dragon d'écailles de foudre
 * (fabriqué par le client, particule {@code DRAGON}) serpente le long du trajet jusqu'à une tête de dragon en 3D ; quatre
 * silhouettes jaunes du lanceur, des éclairs vers le sol, des brûlures au sol (5 s). Puis un katana spectral rentre au
 * fourreau : au « clac », tous les mobs du trajet (1,8 bloc) prennent les dégâts ensemble, sont projetés sur le côté et
 * paralysés (Lenteur II, 3 s).
 */
public class ThunderDragonSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(25, 45, 30, 6, 100, 20);
	static final double MIN_DASH = 8;
	static final double MAX_DASH = 20;
	static final double HIT_RADIUS = 1.8;
	/** Ticks après l'arrivée : le katana rentre au fourreau (les dégâts tombent), puis fin du sort. */
	static final int SHEATHE_AT = 10;
	static final int END_AT = 24;
	static final int BURN_TICKS = 100;
	static final int SLOW_TICKS = 60;
	static final int AFTERIMAGES = 4;
	static final float HEAD_SCALE = 1.6F;
	static final float KATANA_SCALE = 0.62F;

	public ThunderDragonSpell() {
		super(Arcanum.id("thunder_dragon"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		/** Ticks depuis l'arrivée ; -1 pendant la charge. */
		int t = -1;
		float charge;
		Vec3 start;
		Vec3 end;
		Vec3 dir;
		FxModel head;
		Quaternionf headRot;
		Vec3 headPos;
		FxModel katana;
		FxModel sheath;
		final Set<UUID> marked = new HashSet<>();
	}

	@Override
	public void onPress(SpellContext ctx) {
		ctx.setState(new State());
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		if (s.t < 0) {
			if (ctx.isHeld()) {
				tickCharge(ctx);
			}
			return;
		}
		tickAfter(ctx, s);
	}

	// ---------- Charge ----------

	private static void tickCharge(SpellContext ctx) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		RandomSource r = level.getRandom();
		float k = ctx.charge();
		Vec3 feet = caster.position();
		// Visibilité pendant la charge : peu d'effets, tous au ras du sol et à distance du lanceur (rien à hauteur
		// des yeux ni juste devant). Un arc tous les 2 ticks (2 à pleine charge) qui court sur le sol autour de lui.
		if (ctx.heldTicks() % 2 == 0) {
			for (int i = 0; i < (k >= 1 ? 2 : 1); i++) {
				double a = r.nextDouble() * Math.PI * 2;
				double b = a + 0.6 + r.nextDouble() * 1.2;
				double ra = 1.0 + r.nextDouble() * 0.6 * (1 + k);
				double rb = 1.0 + r.nextDouble() * 0.6 * (1 + k);
				Vec3 from = feet.add(Math.cos(a) * ra, 0.05 + r.nextDouble() * 0.25, Math.sin(a) * ra);
				Vec3 to = feet.add(Math.cos(b) * rb, 0.05 + r.nextDouble() * 0.2, Math.sin(b) * rb);
				Lightning.arc(level, from, to, i % 2 == 0 ? ctx.color() : 0xFFF4A3, 0.5F + 0.4F * k);
			}
			double a = r.nextDouble() * Math.PI * 2;
			double ra = 1.1 + r.nextDouble() * 0.8;
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.LIGHTNING_SPARK, 0xFFFFFF, 0.5F + 0.4F * k),
				feet.x + Math.cos(a) * ra, feet.y + 0.1, feet.z + Math.sin(a) * ra, 1, 0.1, 0.02, 0.1, 0.02);
		}
		if (ctx.heldTicks() % 6 == 0) {
			double a = r.nextDouble() * Math.PI * 2;
			level.sendParticles(SoftParticles.ELECTRIC_SPARK, feet.x + Math.cos(a) * 1.3, feet.y + 0.1,
				feet.z + Math.sin(a) * 1.3, 2, 0.2, 0.05, 0.2, 0.1);
		}
		if (ctx.heldTicks() % 4 == 0) {
			SpellFx.sound(level, feet, "block.redstone_torch.burnout", 0.3F + 0.3F * k, 1.3F + 0.7F * k);
		}
		if (ctx.heldTicks() % 10 == 0) {
			SpellFx.sound(level, feet, "block.beacon.ambient", 0.7F, 1.0F + k);
		}
		if (ctx.heldTicks() == STATS.chargeTicks()) {
			SpellFx.sound(level, feet, "item.trident.thunder", 0.5F, 1.8F); // charge pleine
		}
	}

	// ---------- Ruée ----------

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		s.charge = ctx.charge();
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		// Au sol et regard vers le bas : on file au ras du sol plutôt que dans la terre.
		s.dir = caster.onGround() && look.y < 0 && flat.length() > 0.25 ? flat.normalize() : look;
		s.start = caster.position();
		s.end = dashEnd(level, caster, s.dir, MIN_DASH + (MAX_DASH - MIN_DASH) * s.charge);
		ctx.keepAlive();
		s.t = 0;

		caster.teleportTo(s.end.x, s.end.y, s.end.z);
		caster.resetFallDistance();
		SpellFx.push(caster, s.dir.scale(0.3));

		Vec3 a = s.start.add(0, 1.0, 0);
		Vec3 b = s.end.add(0, 1.0, 0);
		markTargets(ctx, s, a, b);
		dragon(ctx, s, a, b);
		afterimages(ctx, s);
		groundBolts(ctx, a, b);
		burns(ctx, s, a, b);

		ScreenFx.flash(level, s.end, 32, 0.4F, 0xFFF4A3);
		ScreenFx.speed(level, s.end, 4, 0.9F, 0xFFF4A3, 5);
		ScreenFx.shake(level, s.end, 16, 0.6F, 6);
		SpellFx.sound(level, s.end, "entity.lightning_bolt.thunder", 1.4F, 1.6F);
		SpellFx.sound(level, s.end, "entity.lightning_bolt.impact", 1.2F, 0.7F);
		SpellFx.sound(level, s.start, "item.trident.riptide_3", 1F, 1.3F);
		int c = ctx.color();
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, c, 1F), true, true, s.start.x, s.start.y + 0.15,
			s.start.z, 0, 4.5, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, 0xFFF4A3, 1F), true, true, s.end.x, s.end.y + 0.15,
			s.end.z, 0, 3.5, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.LIGHTNING_SPARK, 0xFFFFFF, 1.3F), true, true, b.x, b.y, b.z,
			24, 0.8, 0.8, 0.8, 0.25);
		if (ctx.castCircle() != null) {
			ctx.castCircle().flash().close(8);
		}
	}

	/** Dernière position libre sur la ligne (pas de 0,25 bloc) ; monte d'un bloc au plus 3 fois (marches, talus). */
	static Vec3 dashEnd(ServerLevel level, ServerPlayer caster, Vec3 dir, double max) {
		AABB box = caster.getBoundingBox();
		Vec3 start = caster.position();
		Vec3 last = start;
		double lift = 0;
		for (double d = 0.25; d <= max + 1.0E-6; d += 0.25) {
			Vec3 off = dir.scale(d).add(0, lift, 0);
			if (!level.isLoaded(BlockPos.containing(start.add(off)))) {
				break;
			}
			if (!level.noCollision(caster, box.move(off))) {
				Vec3 up = off.add(0, 1.05, 0);
				if (lift < 3 && level.noCollision(caster, box.move(up))) {
					lift += 1.05;
					off = up;
				} else {
					break;
				}
			}
			last = start.add(off);
		}
		return last;
	}

	/** Les mobs à 1,8 bloc ou moins du trajet, frappés au rengainage. */
	private static void markTargets(SpellContext ctx, State s, Vec3 a, Vec3 b) {
		AABB box = new AABB(a, b).inflate(HIT_RADIUS + 1);
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, box, ctx::canAffect)) {
			if (distToSegment(e.getBoundingBox().getCenter(), a, b) <= HIT_RADIUS + e.getBbWidth() / 2) {
				s.marked.add(e.getUUID());
			}
		}
	}

	/** Corps du dragon (fabriqué par le client) et tête 3D tournée dans le sens de l'attaque. */
	private static void dragon(SpellContext ctx, State s, Vec3 a, Vec3 b) {
		ServerLevel level = ctx.level();
		Vec3 neck = b.add(s.dir.scale(0.6));
		Vec3 body = neck.subtract(a);
		if (body.length() > 1) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRAGON, ctx.color(), 1F), true, true, a.x, a.y, a.z, 0,
				body.x, body.y, body.z, 1.0);
		}
		s.headRot = facing(s.dir);
		s.headPos = b.add(s.dir.scale(2.3)).add(0, 0.2, 0);
		FxModel head = ctx.fx().model("dragon_head", s.headPos, new Matrix4f().rotate(s.headRot).scale(0.2F), 0xFFFFFF, 3F);
		if (head != null) {
			head.glow(ctx.color()).snap();
			s.head = head;
		}
		Lightning.arc(level, a, b, 0xFFFFFF, 1.6F); // trait de foudre au cœur du trajet
	}

	/** Quatre silhouettes du lanceur en pleine course, qui s'effacent l'une après l'autre. */
	private static void afterimages(SpellContext ctx, State s) {
		float yaw = (float) Math.atan2(s.dir.x, s.dir.z);
		Vec3 path = s.end.subtract(s.start);
		for (int i = 1; i <= AFTERIMAGES; i++) {
			Vec3 p = s.start.add(path.scale(i / (double) (AFTERIMAGES + 1)));
			FxModel m = ctx.fx().model("afterimage", p.add(0, 1.0, 0), new Matrix4f().rotateY(yaw), ctx.color(), 1.5F);
			if (m != null) {
				m.lifetime(3 + i * 2);
			}
		}
	}

	/** Éclairs ramifiés du trajet vers le sol. */
	private static void groundBolts(SpellContext ctx, Vec3 a, Vec3 b) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		Vec3 v = b.subtract(a);
		int n = Math.max(2, (int) (v.length() / 2.5));
		for (int i = 0; i <= n; i++) {
			Vec3 p = a.add(v.scale((i + r.nextDouble() * 0.5) / (n + 0.5))).add(0, 0.4 + r.nextDouble() * 0.6, 0);
			Vec3 g = groundBelow(level, p, 6);
			if (g != null) {
				Vec3 to = g.add((r.nextDouble() - 0.5) * 2.4, 0.05, (r.nextDouble() - 0.5) * 2.4);
				Lightning.arc(level, p, to, i % 2 == 0 ? ctx.color() : 0xFFF4A3, 1.1F);
			}
		}
	}

	/**
	 * Marques de brûlure (5 s) : dans un groupe d'effets à part, sans propriétaire, qui survit à la fin du sort (chaque
	 * marque se ferme seule). L'herbe dessous devient de la terre brunie (terrain modifiable, protections respectées).
	 */
	private static void burns(SpellContext ctx, State s, Vec3 a, Vec3 b) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		FxScope decals = new FxScope(level, null);
		Vec3 v = b.subtract(a);
		double len = v.length();
		for (double d = 0; d <= len + 0.01; d += 2.2) {
			Vec3 p = len < 0.01 ? a : a.add(v.scale(d / len));
			Vec3 g = groundBelow(level, p, 4);
			if (g == null) {
				continue;
			}
			float k = 0.7F + r.nextFloat() * 0.5F;
			Matrix4f pose = new Matrix4f().translate(0, 0.5F * k + 0.02F, 0).rotateY(r.nextFloat() * 6.28F).scale(k);
			FxModel mark = decals.model("burn_mark", g, pose, 0xFFFFFF, 2F);
			if (mark != null) {
				mark.lifetime(BURN_TICKS);
			}
			BlockPos below = BlockPos.containing(g.x, g.y - 0.5, g.z);
			BlockState state = level.getBlockState(below);
			if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)) {
				ctx.edits().set(below, Blocks.COARSE_DIRT.defaultBlockState());
			}
		}
	}

	// ---------- Après l'arrivée ----------

	private static void tickAfter(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		RandomSource r = level.getRandom();
		int t = ++s.t;

		// Tête : elle jaillit, mord vers l'avant, puis se dissout en étincelles.
		if (s.head != null && !s.head.isRemoved()) {
			if (t == 1) {
				s.head.pose(new Matrix4f().rotate(s.headRot).scale(HEAD_SCALE));
			} else if (t == 4) {
				s.head.moveTo(s.headPos.add(s.dir.scale(1.2))).pose(new Matrix4f().rotate(s.headRot).rotateX(-0.12F).scale(HEAD_SCALE * 1.06F));
			} else if (t == 16) {
				s.head.interpolation(8).pose(new Matrix4f().rotate(s.headRot).scale(HEAD_SCALE * 0.9F));
			} else if (t == 22) {
				Vec3 h = s.head.position();
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.LIGHTNING_SPARK, 0xFFFFFF, 1.2F), true, true, h.x, h.y, h.z,
					30, 1.0, 0.7, 1.0, 0.2);
				s.head.close(5);
			}
		}

		// Traînée qui grésille encore un moment.
		if (t <= 14 && t % 2 == 0) {
			Vec3 a = s.start.add(0, 1.0, 0);
			Vec3 v = s.end.add(0, 1.0, 0).subtract(a);
			double f = r.nextDouble();
			Vec3 p = a.add(v.scale(f));
			Lightning.arc(level, p, p.add((r.nextDouble() - 0.5) * 2.5, (r.nextDouble() - 0.5) * 1.5, (r.nextDouble() - 0.5) * 2.5),
				0xFFF4A3, 0.8F);
		}

		// Les cibles marquées crépitent jusqu'au clac.
		if (t < SHEATHE_AT && t % 2 == 0) {
			for (LivingEntity e : targets(ctx, s)) {
				Vec3 c = e.getBoundingBox().getCenter();
				level.sendParticles(SoftParticles.ELECTRIC_SPARK, c.x, c.y, c.z, 3, 0.3, 0.4, 0.3, 0.1);
			}
		}

		if (t == 8) {
			SpellFx.sound(level, s.end, "entity.lightning_bolt.thunder", 0.6F, 1.1F); // écho
		}
		katana(ctx, s, caster, t);
		if (t == SHEATHE_AT) {
			clac(ctx, s);
		}
		if (t >= END_AT) {
			ctx.end();
		}
	}

	/**
	 * Le katana : il apparaît lame tendue côté droit (fin du coup), revient devant, s'aligne sur le fourreau (hanche
	 * gauche, pointe vers l'arrière) et glisse dedans ; les deux disparaissent peu après. Repère du lanceur : +Z devant,
	 * +X à gauche, origine aux pieds.
	 */
	private static void katana(SpellContext ctx, State s, ServerPlayer caster, int t) {
		float yaw = (float) -Math.toRadians(caster.getYRot());
		Vec3 feet = caster.position();
		Vec3 axis = new Vec3(0, -0.36, -1).normalize(); // fourreau : vers l'arrière, un peu vers le bas
		Vec3 hip = new Vec3(0.32, 0.92, 0.28);
		if (t == 1) {
			s.sheath = ctx.fx().model("katana_sheath", feet, local(yaw, hip, axis, 0), 0xFFFFFF, 1.5F);
			s.katana = ctx.fx().model("katana", feet, local(yaw, new Vec3(-0.5, 1.05, 0.3), new Vec3(-0.85, 0.12, 0.55), 0), 0xFFFFFF, 1.5F);
			if (s.sheath != null) {
				s.sheath.everyTick().snap();
			}
			if (s.katana != null) {
				s.katana.everyTick().glow(ctx.color()).snap();
			}
		}
		if (s.sheath != null && !s.sheath.isRemoved()) {
			s.sheath.moveTo(feet);
			if (t > 1) {
				s.sheath.pose(local(yaw, hip, axis, 0));
			}
		}
		if (s.katana == null || s.katana.isRemoved()) {
			return;
		}
		s.katana.moveTo(feet);
		if (t == 3) {
			s.katana.interpolation(3).pose(local(yaw, new Vec3(-0.1, 1.15, 0.6), new Vec3(0.25, 0.25, 1), 0));
		} else if (t >= 6 && t < SHEATHE_AT) {
			// Pointe à l'embouchure, puis la lame glisse dans le fourreau.
			double out = t == 6 ? 1.05 : 1.05 * (SHEATHE_AT - t) / (SHEATHE_AT - 6.0);
			s.katana.interpolation(1).pose(local(yaw, hip, axis, -out));
		} else if (t >= SHEATHE_AT) {
			s.katana.pose(local(yaw, hip, axis, 0));
			if (t == SHEATHE_AT + 8) {
				s.katana.close(5);
				if (s.sheath != null) {
					s.sheath.close(5);
				}
			}
		}
	}

	/**
	 * Pose d'un objet du katana dans le repère du lanceur (lacet {@code yaw}) : origine en {@code at} (blocs), son +Y
	 * tourné vers {@code axis}, décalé de {@code slide} blocs le long de cet axe.
	 */
	private static Matrix4f local(float yaw, Vec3 at, Vec3 axis, double slide) {
		Vec3 n = axis.normalize();
		Vec3 p = at.add(n.scale(slide));
		return new Matrix4f().rotateY(yaw).translate((float) p.x, (float) p.y, (float) p.z)
			.rotate(new Quaternionf().rotationTo(0, 1, 0, (float) n.x, (float) n.y, (float) n.z)).scale(KATANA_SCALE);
	}

	/** Le « clac » : tous les mobs du trajet prennent les dégâts ensemble. */
	private static void clac(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 hilt = caster.position().add(0, 1.0, 0);
		SpellFx.sound(level, hilt, "item.armor.equip_iron", 1.2F, 1.7F);
		SpellFx.sound(level, hilt, "block.anvil.place", 0.25F, 2.0F);
		SpellFx.sound(level, s.end, "entity.lightning_bolt.impact", 1.0F, 1.5F);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFFFFF, 1.4F), hilt.x, hilt.y, hilt.z, 6, 0.2, 0.2, 0.2, 0.1);
		float base = ArcanumConfig.thunderDragonDamage() * (0.6F + 0.4F * s.charge);
		Vec3 side = new Vec3(-s.dir.z, 0, s.dir.x);
		if (side.lengthSqr() < 1.0E-4) {
			side = new Vec3(1, 0, 0);
		}
		side = side.normalize();
		int hits = 0;
		for (LivingEntity e : targets(ctx, s)) {
			Vec3 c = e.getBoundingBox().getCenter();
			ctx.damage(e, base);
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, 1), caster);
			double sign = side.dot(c.subtract(s.start)) >= 0 ? 1 : -1;
			SpellFx.push(e, side.scale(1.2 * sign).add(0, 0.35, 0));
			Lightning.arc(level, c.add(0, 1.6, 0), c, 0xFFFFFF, 1.2F);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.LIGHTNING_SPARK, 0xFFFFFF, 1.1F), true, true, c.x, c.y, c.z,
				10, 0.4, 0.5, 0.4, 0.2);
			hits++;
		}
		if (hits > 0) {
			ScreenFx.shake(level, caster.position(), 12, 0.5F, 5);
			ScreenFx.flash(level, caster.position(), 12, 0.2F, 0xFFF4A3);
		}
	}

	/** Les cibles : celles marquées à la ruée (encore en vie, pas trop loin), plus celles qui sont sur le trajet. */
	private static java.util.List<LivingEntity> targets(SpellContext ctx, State s) {
		Vec3 a = s.start.add(0, 1.0, 0);
		Vec3 b = s.end.add(0, 1.0, 0);
		AABB box = new AABB(a, b).inflate(8);
		return ctx.level().getEntitiesOfClass(LivingEntity.class, box, e -> ctx.canAffect(e) && e.isAlive()
			&& (s.marked.contains(e.getUUID()) || distToSegment(e.getBoundingBox().getCenter(), a, b) <= HIT_RADIUS + e.getBbWidth() / 2));
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		// Les modèles se ferment avec le groupe d'effets du sort ; les brûlures vivent leurs 5 s.
	}

	// ---------- Outils ----------

	/** Rotation qui tourne +Z vers {@code dir} sans rouler (lacet puis tangage). */
	static Quaternionf facing(Vec3 dir) {
		Vec3 d = dir.normalize();
		float yaw = (float) Math.atan2(d.x, d.z);
		float pitch = (float) -Math.asin(Math.max(-1, Math.min(1, d.y)));
		return new Quaternionf().rotationY(yaw).rotateX(pitch);
	}

	static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double l2 = ab.lengthSqr();
		if (l2 < 1.0E-6) {
			return p.distanceTo(a);
		}
		double f = Math.max(0, Math.min(1, p.subtract(a).dot(ab) / l2));
		return p.distanceTo(a.add(ab.scale(f)));
	}

	/** Surface du premier bloc solide sous {@code p} ({@code depth} blocs au plus), ou null. */
	static Vec3 groundBelow(ServerLevel level, Vec3 p, double depth) {
		if (!level.isLoaded(BlockPos.containing(p))) {
			return null;
		}
		BlockHitResult hit = level.clip(new ClipContext(p, p.add(0, -depth, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
			net.minecraft.world.phys.shapes.CollisionContext.empty()));
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}
}
