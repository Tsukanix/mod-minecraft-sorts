package com.tsukanix.arcanum.spell.impl;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Colosse spectral (vague 8, docs/PROMPT-VAGUE8.md, sort 2) — CHANNEL, clic gauche pendant le maintien = attaque.
 *
 * <p>Un colosse de flammes violettes se dresse autour et derrière le lanceur (en vue à la première personne, rien ne
 * cache la vue) et grandit avec le temps :
 * <ul>
 * <li>niveau 1 (dès le lancement) : ossature (colonne, côtes, un bras d'os) qui sort du sol ; Résistance II, les
 * projectiles rebondissent ;</li>
 * <li>niveau 2 (3 s) : buste de flammes, tête à cornes en croissant, deux bras ; Résistance III ; clic gauche = coup de
 * poing géant (8 de base, zone de 3 blocs, 4 blocs devant, il creuse le sol meuble) ;</li>
 * <li>niveau 3 (7 s) : guerrier en armure de ~7 blocs, épée de flamme et bouclier rond ; Résistance IV, aucun recul ;
 * clic gauche = coup d'épée en arc de 180° (20 de base, 7 blocs, il fauche la végétation).</li>
 * </ul>
 * Toujours : flammes violettes qui montent, contour lumineux, bords d'écran violets, cercle au sol qui pulse.
 * Relâcher : le colosse se dissout en braises.
 */
public class SpectralColossusSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(20, 0.3F, 600, 100, 8);
	static final int LEVEL2_AT = 60;
	static final int LEVEL3_AT = 140;
	static final int SUMMON_TICKS = 30;
	static final float S1 = 1.5F;
	static final float S2 = 1.4F;
	static final float S3 = 2.3F;
	static final int VIOLET = 0x7B2FBE;
	static final int LILAC = 0xB57BFF;
	static final int EDGE = 0xE6D2FF;
	static final double PUNCH_REACH = 4;
	static final double PUNCH_RADIUS = 3;
	static final double SLASH_REACH = 7;
	static final int PUNCH_TICKS = 16;
	static final int SLASH_TICKS = 18;
	private static final Identifier STEADY = Arcanum.id("spectral_colossus_steady");

	/** Épaules du buste (repère du lanceur, blocs ; +X = gauche, +Z = devant) et recul du buste derrière le lanceur. */
	private static final double TORSO_BACK = -0.9;
	private static final double ARMOR_BACK = -1.2;

	public SpectralColossusSpell() {
		super(Arcanum.id("spectral_colossus"));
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
		int stage = 1;
		float yaw;
		FxModel bones;
		FxModel torso;
		FxModel armL;
		FxModel armR;
		FxModel armor;
		FxModel sword;
		FxModel shield;
		/** Ticks depuis le début de l'attaque en cours ; -1 = aucune. */
		int attack = -1;
		boolean rightPunch;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ServerPlayer caster = ctx.caster();
		State s = new State();
		s.yaw = yawOf(caster);
		ctx.setState(s);
		ctx.fx().allowUpTo(64);
		s.bones = ctx.fx().model("colossus_bones", caster.position(), bonesPose(s, 0), 0xFFFFFF, 2F);
		if (s.bones != null) {
			s.bones.everyTick().glow(LILAC).snap();
		}
		ServerLevel level = ctx.level();
		SpellFx.sound(level, caster.position(), "entity.warden.emerge", 0.9F, 1.3F);
		SpellFx.sound(level, caster.position(), "block.respawn_anchor.charge", 0.8F, 0.6F);
		ScreenFx.flash(level, caster.position(), 6, 0.2F, VIOLET);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		int t = ctx.activeTicks();
		s.yaw = approachAngle(s.yaw, yawOf(caster), 0.35F);

		if (s.stage == 1 && t >= LEVEL2_AT) {
			levelUp(ctx, s, 2);
		} else if (s.stage == 2 && t >= LEVEL3_AT) {
			levelUp(ctx, s, 3);
		}

		Vec3 at = lead(caster);
		boolean idleFrame = t % 3 == 0;
		follow(s.bones, at, idleFrame ? bonesPose(s, t) : null);
		follow(s.torso, at, idleFrame ? torsoPose(s, t) : null);
		follow(s.armor, at, idleFrame ? armorPose(s, t) : null);
		follow(s.shield, at, idleFrame ? shieldPose(s, t) : null);
		if (s.attack >= 0) {
			tickAttack(ctx, s, at);
		} else {
			follow(s.armR, at, idleFrame ? armPose(s, t, true, 0F, 0F, 1F) : null);
			follow(s.armL, at, idleFrame ? armPose(s, t, false, 0F, 0F, 1F) : null);
			follow(s.sword, at, idleFrame ? swordIdle(s, t) : null);
		}

		aura(ctx, s, t);
		deflect(ctx, s.stage == 1 ? 2.5 : s.stage == 2 ? 3.5 : 4.5);
		if (t % 10 == 0) {
			caster.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 30, s.stage, false, false, true), caster);
		}
		if (t % 20 == 0) {
			ScreenFx.vignette(level, caster.position(), 1.5, 0.45F, VIOLET, 24);
		}
		if (t % 30 == 0) {
			SpellFx.sound(level, caster.position(), "block.fire.ambient", 1.0F, 0.5F);
		}
		if (t % 40 == 20) {
			SpellFx.sound(level, caster.position(), "entity.warden.heartbeat", 0.6F, 0.8F);
		}
	}

	// ---------- Niveaux ----------

	private static void levelUp(SpellContext ctx, State s, int stage) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 feet = caster.position();
		s.stage = stage;
		s.attack = -1;
		// Explosion de flammes, puis le modèle grandit jusqu'au niveau suivant.
		Vec3 c = feet.add(0, stage == 2 ? 2 : 3, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.6F), true, true, c.x, c.y, c.z, 60,
			1.4, 1.8, 1.4, 0.12);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, LILAC, 1F), true, true, feet.x, feet.y + 0.15, feet.z, 0,
			stage == 2 ? 6 : 9, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, LILAC, 1.4F), true, true, c.x, c.y, c.z, 30, 1.5, 2, 1.5, 0.1);
		ScreenFx.flash(level, feet, 24, 0.3F, LILAC);
		ScreenFx.shake(level, feet, 20, 0.5F, 8);
		SpellFx.sound(level, feet, "item.firecharge.use", 1.2F, 0.6F);
		SpellFx.sound(level, feet, "entity.blaze.shoot", 1.0F, 0.5F);
		SpellFx.sound(level, feet, "entity.ravager.roar", 0.6F, 0.6F);
		if (stage == 2) {
			s.torso = grow(ctx, "colossus_torso", feet, torsoPose(s, 0), 0.3F);
			s.armL = grow(ctx, "colossus_arm", feet, armPose(s, 0, false, 0F, 0F, 0.3F), 0F);
			s.armR = grow(ctx, "colossus_arm", feet, armPose(s, 0, true, 0F, 0F, 0.3F), 0F);
		} else {
			for (FxModel m : new FxModel[] { s.bones, s.torso, s.armL, s.armR }) {
				if (m != null) {
					m.close(6);
				}
			}
			s.bones = s.torso = s.armL = s.armR = null;
			s.armor = grow(ctx, "colossus_armor", feet, armorPose(s, 0), 0.5F);
			s.sword = grow(ctx, "colossus_sword", feet, swordIdle(s, 0), 0F);
			s.shield = grow(ctx, "colossus_shield", feet, shieldPose(s, 0), 0F);
			AttributeInstance kb = caster.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
			if (kb != null) {
				kb.addOrUpdateTransientModifier(new AttributeModifier(STEADY, 1.0, AttributeModifier.Operation.ADD_VALUE));
			}
		}
	}

	/**
	 * Nouveau morceau : il apparaît à {@code from} fois sa taille (pose écrasée vers son centre si 0) et grandit en 9 ticks.
	 */
	private static FxModel grow(SpellContext ctx, String model, Vec3 feet, Matrix4f fullPose, float from) {
		Matrix4f small = new Matrix4f(fullPose).scale(Math.max(0.05F, from));
		FxModel m = ctx.fx().model(model, feet, small, 0xFFFFFF, 2.5F);
		if (m != null) {
			// Pas de snap : le client a reçu la petite pose à la création, il interpole jusqu'à la grande.
			m.everyTick().glow(LILAC);
			m.interpolation(9).pose(fullPose);
		}
		return m;
	}

	private static void follow(FxModel m, Vec3 at, Matrix4f pose) {
		if (m == null || m.isRemoved() || m.isClosing()) {
			return;
		}
		m.moveTo(at);
		if (pose != null) {
			m.interpolation(3).pose(pose);
		}
	}

	// ---------- Poses (repère du lanceur : +X gauche, +Y haut, +Z devant, origine aux pieds) ----------

	private static Matrix4f frame(State s) {
		return new Matrix4f().rotateY(s.yaw);
	}

	private static float breath(int t) {
		return 1F + 0.025F * Mth.sin(t * 0.15F);
	}

	/** Ossature : elle sort du sol pendant l'invocation, puis respire ; plus grande et en retrait au niveau 2. */
	private static Matrix4f bonesPose(State s, int t) {
		float p = Math.min(1F, t / (float) SUMMON_TICKS);
		float eased = 1F - (1F - p) * (1F - p);
		float scale = s.stage >= 2 ? 1.8F : S1 * (0.5F + 0.5F * eased);
		float rise = (1F - eased) * -2.2F;
		float back = s.stage >= 2 ? -0.5F : 0F;
		return frame(s).translate(0, scale + rise, back).scale(scale, scale * breath(t), scale);
	}

	private static Matrix4f torsoPose(State s, int t) {
		return frame(s).translate(0, 1.5F * S2, (float) TORSO_BACK).scale(S2, S2 * breath(t), S2);
	}

	/**
	 * Bras du buste : épaule à sa place, {@code swing} = rotation avant (négatif = vers l'avant), {@code reach} = avancée
	 * (blocs), {@code k} = échelle relative. Au repos, il se balance doucement.
	 */
	private static Matrix4f armPose(State s, int t, boolean right, float swing, float reach, float k) {
		float x = (right ? -11F : 11F) / 16F * S2;
		float y = 1.5F * S2 + 3.5F / 16F * S2;
		float z = (float) TORSO_BACK - 1F / 16F * S2;
		float sway = swing == 0F ? 0.08F * Mth.sin(t * 0.1F + (right ? 0F : 1.6F)) : 0F;
		return frame(s).translate(x, y, z + reach).rotateX(swing + sway).scale(S2 * k);
	}

	private static Matrix4f armorPose(State s, int t) {
		return frame(s).translate(0, 1.5F * S3, (float) ARMOR_BACK).scale(S3, S3 * breath(t), S3);
	}

	/** Épée au repos : dans la main droite, lame vers l'avant et le haut. */
	private static Matrix4f swordIdle(State s, int t) {
		return frame(s).translate(-1.44F, 1.29F + 0.05F * Mth.sin(t * 0.12F), -1.06F).rotateX(0.9F).scale(1.8F);
	}

	/** Épée pendant le coup : pivot devant le colosse, lame presque à l'horizontale, tournée de {@code angle} (0 = devant). */
	private static Matrix4f swordSwing(State s, float angle) {
		return frame(s).translate(-0.3F, 1.5F, -0.6F).rotateY(angle).rotateX(1.5F).scale(1.9F);
	}

	private static Matrix4f shieldPose(State s, int t) {
		return frame(s).translate(1.85F, 2.1F + 0.04F * Mth.sin(t * 0.1F + 2F), -0.6F).rotateY(0.3F).scale(1.25F);
	}

	// ---------- Attaques (clic gauche) ----------

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || s.attack >= 0 || s.stage < 2) {
			return;
		}
		s.attack = 0;
		s.rightPunch = !s.rightPunch;
		SpellFx.sound(ctx.level(), ctx.caster().position(), s.stage == 2 ? "entity.iron_golem.step" : "item.trident.riptide_1", 1.0F, 0.6F);
	}

	private static void tickAttack(SpellContext ctx, State s, Vec3 at) {
		int a = s.attack++;
		if (s.stage == 2) {
			tickPunch(ctx, s, at, a);
			if (s.attack > PUNCH_TICKS) {
				s.attack = -1;
			}
		} else {
			tickSlash(ctx, s, at, a);
			if (s.attack > SLASH_TICKS) {
				s.attack = -1;
			}
		}
	}

	/** Coup de poing : élan (bras en arrière), frappe (bras tendu, poing grossi), impact, retour. */
	private static void tickPunch(SpellContext ctx, State s, Vec3 at, int a) {
		FxModel arm = s.rightPunch ? s.armR : s.armL;
		FxModel other = s.rightPunch ? s.armL : s.armR;
		int t = ctx.activeTicks();
		follow(other, at, t % 3 == 0 ? armPose(s, t, !s.rightPunch, 0F, 0F, 1F) : null);
		if (arm == null || arm.isRemoved() || arm.isClosing()) {
			return;
		}
		arm.moveTo(at);
		if (a == 0) {
			arm.interpolation(4).pose(armPose(s, t, s.rightPunch, 0.7F, -0.2F, 1F));
		} else if (a == 4) {
			arm.interpolation(2).pose(armPose(s, t, s.rightPunch, -1.3F, 0.9F, 1.5F)); // tendu, un peu vers le bas
		} else if (a == 6) {
			punchImpact(ctx, s);
		} else if (a == 9) {
			arm.interpolation(6).pose(armPose(s, t, s.rightPunch, 0F, 0F, 1F));
		}
	}

	private static void punchImpact(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 fwd = new Vec3(Math.sin(s.yaw), 0, Math.cos(s.yaw));
		Vec3 hit = caster.position().add(fwd.scale(PUNCH_REACH)).add(0, 1.0, 0);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(hit, hit).inflate(PUNCH_RADIUS),
				e -> ctx.canAffect(e) && e.getBoundingBox().getCenter().distanceTo(hit) <= PUNCH_RADIUS + e.getBbWidth() / 2)) {
			ctx.damage(e, ArcanumConfig.colossusPunchDamage());
			SpellFx.push(e, fwd.scale(1.6).add(0, 0.45, 0));
		}
		Vec3 ground = ThunderDragonSpell.groundBelow(level, hit.add(0, 0.5, 0), 4);
		Vec3 g = ground != null ? ground : hit.add(0, -1, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, LILAC, 1F), true, true, g.x, g.y + 0.15, g.z, 0, 5, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, EDGE, 1F), true, true, g.x, g.y + 0.25, g.z, 0, 3, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.5F), true, true, hit.x, hit.y, hit.z, 26,
			1.2, 0.8, 1.2, 0.12);
		level.sendParticles(ParticleTypes.EXPLOSION, hit.x, hit.y, hit.z, 1, 0, 0, 0, 0);
		ScreenFx.shake(level, hit, 20, 0.8F, 8);
		SpellFx.sound(level, hit, "entity.iron_golem.attack", 1.6F, 0.6F);
		SpellFx.sound(level, hit, "entity.generic.explode", 0.6F, 1.2F);
		// Le sol meuble se creuse sous le poing (terre, sable, gravier, herbe, feuilles, verre).
		BlockPos c = BlockPos.containing(g.x, g.y - 0.5, g.z);
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-2, -1, -2), c.offset(2, 1, 2))) {
			BlockPos p = pos.immutable();
			if (p.distSqr(c) > 3.2) {
				continue;
			}
			BlockState state = level.getBlockState(p);
			float hardness = state.getDestroySpeed(level, p);
			if (!state.isAir() && hardness >= 0 && hardness <= 1.0F) {
				ctx.edits().destroy(p);
			}
		}
	}

	/** Coup d'épée : élan à droite, balayage de 180° en 5 ticks (traînée violette), puis retour. */
	private static void tickSlash(SpellContext ctx, State s, Vec3 at, int a) {
		ServerLevel level = ctx.level();
		int t = ctx.activeTicks();
		FxModel sword = s.sword;
		if (sword == null || sword.isRemoved() || sword.isClosing()) {
			return;
		}
		sword.moveTo(at);
		if (a == 0) {
			sword.interpolation(4).pose(swordSwing(s, -1.9F));
		} else if (a >= 4 && a <= 9) {
			float angle = -1.9F + (a - 4) * 0.76F;
			sword.interpolation(1).pose(swordSwing(s, angle));
			trail(ctx, s, angle);
			if (a == 4) {
				SpellFx.sound(level, ctx.caster().position(), "entity.player.attack.sweep", 1.6F, 0.5F);
				SpellFx.sound(level, ctx.caster().position(), "entity.ender_dragon.flap", 1.0F, 0.7F);
			}
			if (a == 6) {
				slashHit(ctx, s);
			}
		} else if (a == 12) {
			sword.interpolation(6).pose(swordIdle(s, t));
		}
	}

	/** Traînée du coup d'épée : croissants de lumière et flammes le long de la lame. */
	private static void trail(SpellContext ctx, State s, float angle) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		double world = s.yaw + angle;
		Vec3 dir = new Vec3(Math.sin(world), 0, Math.cos(world));
		Vec3 pivot = caster.position().add(new Vec3(Math.sin(s.yaw), 0, Math.cos(s.yaw)).scale(-0.6)).add(0, 1.5, 0);
		for (int k = 1; k <= 6; k++) {
			Vec3 p = pivot.add(dir.scale(k * 0.9));
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, k > 4 ? EDGE : LILAC, 1.3F), true, false,
				p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
		}
		Vec3 tip = pivot.add(dir.scale(5.4));
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.2F), true, false, tip.x, tip.y, tip.z, 4,
			0.3, 0.2, 0.3, 0.05);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0, 0, 0, 0);
	}

	/** Dégâts de l'arc de 180° devant le lanceur (7 blocs), et la végétation fauchée. */
	private static void slashHit(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 feet = caster.position();
		Vec3 fwd = new Vec3(Math.sin(s.yaw), 0, Math.cos(s.yaw));
		float dmg = ArcanumConfig.colossusSlashDamage();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(SLASH_REACH, 4, SLASH_REACH),
				ctx::canAffect)) {
			Vec3 to = e.position().subtract(feet);
			Vec3 flat = new Vec3(to.x, 0, to.z);
			if (flat.length() > SLASH_REACH + e.getBbWidth() / 2 || flat.dot(fwd) < -0.5) {
				continue;
			}
			ctx.damage(e, dmg);
			Vec3 away = flat.lengthSqr() < 1.0E-4 ? fwd : flat.normalize();
			SpellFx.push(e, away.scale(1.4).add(0, 0.4, 0));
			Vec3 c = e.getBoundingBox().getCenter();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.3F), c.x, c.y, c.z, 8, 0.3, 0.4, 0.3, 0.05);
		}
		ScreenFx.shake(level, feet, 16, 0.6F, 6);
		BlockPos c = caster.blockPosition();
		int r = (int) SLASH_REACH - 1;
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, 0, -r), c.offset(r, 3, r))) {
			double dx = pos.getX() + 0.5 - feet.x;
			double dz = pos.getZ() + 0.5 - feet.z;
			if (dx * dx + dz * dz > r * r || dx * fwd.x + dz * fwd.z < 0.5) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			if (state.isAir()) {
				continue;
			}
			if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.REPLACEABLE_BY_TREES)
					|| state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS)) {
				ctx.edits().destroy(p);
			}
		}
	}

	// ---------- Aura et défense ----------

	private static void aura(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		RandomSource r = level.getRandom();
		Vec3 feet = caster.position();
		Vec3 back = new Vec3(Math.sin(s.yaw), 0, Math.cos(s.yaw)).scale(s.stage == 1 ? 0 : s.stage == 2 ? TORSO_BACK : ARMOR_BACK);
		double h = s.stage == 1 ? 3.0 : s.stage == 2 ? 4.2 : 6.9;
		double w = s.stage == 1 ? 0.8 : s.stage == 2 ? 1.3 : 1.9;
		int n = s.stage == 1 ? 3 : s.stage == 2 ? 5 : 8;
		Vec3 c = feet.add(back).add(0, h * 0.45, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 0.9F + 0.25F * s.stage), true, false,
			c.x, c.y, c.z, n, w, h * 0.35, w, 0.02);
		if (t % 2 == 0) {
			double a = r.nextDouble() * Math.PI * 2;
			double rr = w + 0.6;
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, LILAC, 1.2F), true, false,
				feet.x + Math.cos(a) * rr, feet.y + 0.1, feet.z + Math.sin(a) * rr, 2, 0.2, 0.05, 0.2, 0.03);
		}
		MagicCircle circle = ctx.castCircle();
		if (circle != null) {
			float base = s.stage == 1 ? 2.2F : s.stage == 2 ? 3F : 4.2F;
			circle.moveTo(feet.add(back).add(0, 0.06, 0)).setRadius(base * (1F + 0.07F * Mth.sin(t * 0.25F))).setSpin(3F + s.stage * 2F)
				.setCharge(1F);
		}
	}

	/** Les projectiles qui arrivent sur le lanceur rebondissent sur l'aura (et deviennent les siens). */
	private static void deflect(SpellContext ctx, double radius) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 center = caster.getBoundingBox().getCenter();
		for (Projectile p : level.getEntitiesOfClass(Projectile.class, caster.getBoundingBox().inflate(radius),
				p -> p.isAlive() && p.getOwner() != caster)) {
			Vec3 v = p.getDeltaMovement();
			Vec3 n = p.position().subtract(center);
			if (v.lengthSqr() < 0.01 || n.lengthSqr() < 1.0E-4 || v.dot(n) >= 0) {
				continue;
			}
			n = n.normalize();
			p.setDeltaMovement(v.subtract(n.scale(2 * v.dot(n))).scale(0.8));
			p.needsSync = true; // la nouvelle vitesse part tout de suite aux clients
			p.setOwner(caster);
			Vec3 at = p.position();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EDGE, 1.2F), at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.1);
			SpellFx.sound(level, at, "item.shield.block", 0.8F, 1.3F);
		}
	}

	// ---------- Fin ----------

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		ServerPlayer caster = ctx.caster();
		AttributeInstance kb = caster.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
		if (kb != null) {
			kb.removeModifier(STEADY);
		}
		State s = ctx.state();
		if (s == null) {
			return;
		}
		// Renvoi : le colosse se dissout en braises violettes qui montent (les modèles rétrécissent avec le groupe d'effets).
		ServerLevel level = ctx.level();
		Vec3 feet = caster.position();
		double h = s.stage == 1 ? 3.0 : s.stage == 2 ? 4.2 : 6.9;
		Vec3 c = feet.add(0, h / 2, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.3F), true, true, c.x, c.y, c.z, 40,
			1.2, h / 3, 1.2, 0.08);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, LILAC, 1.5F), true, true, c.x, c.y, c.z, 50, 1.4, h / 3, 1.4, 0.06);
		SpellFx.sound(level, feet, "block.fire.extinguish", 1.0F, 0.5F);
		SpellFx.sound(level, feet, "entity.illusioner.mirror_move", 0.9F, 0.7F);
	}

	// ---------- Outils ----------

	private static float yawOf(ServerPlayer caster) {
		return (float) -Math.toRadians(caster.getYRot());
	}

	/** Rapproche l'angle {@code from} de {@code to} d'au plus {@code step} radians (par le plus court chemin). */
	private static float approachAngle(float from, float to, float step) {
		float d = Mth.wrapDegrees((float) Math.toDegrees(to - from));
		float r = (float) Math.toRadians(d);
		return from + Math.max(-step, Math.min(step, r));
	}

	/** Position des pieds, avec un tick d'avance sur le mouvement (le modèle reste collé au lanceur qui marche). */
	private static Vec3 lead(ServerPlayer caster) {
		Vec3 now = caster.position();
		Vec3 move = now.subtract(caster.xo, caster.yo, caster.zo);
		if (move.lengthSqr() > 1) {
			return now;
		}
		return now.add(move);
	}
}
