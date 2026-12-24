package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.mixin.AbstractArrowAccessor;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Paume-miroir (docs/FICHES-SORTS.md, n° 3) — TAP, tier 1, défense.
 *
 * <p>Pendant {@link #SHUT} − {@link #OPEN} ticks, ce qui arrive de face ({@link #COS}, 120°) à moins de {@link #REACH} blocs repart
 * vers son tireur, trois tirs au plus. Deux sortes de tirs : les projectiles du jeu (flèches, boules de feu, potions…), retournés
 * pour de vrai ; et les tirs de nos sorts ({@link #SHOTS}), qui ne sont pas des entités : leur coup est arrêté par
 * {@link SpellContext#damage} et une étoile rapporte les mêmes dégâts, avec le compte et l'élément du sort d'origine, mais au nom de
 * celui qui renvoie. Elle vole tout droit : on peut l'esquiver.
 *
 * <p>Un corps-à-corps reçu dans la fenêtre blesse, mais repousse l'attaquant. Raté : le lanceur est ralenti.
 */
public class MirrorPalmSpell extends Spell {
	private static final SpellStats STATS = SpellStats.tap(12, 60, 3);
	static final int OPEN = 2;
	static final int SHUT = 18;
	static final int PENALTY = 28;
	static final int MAX = 3;
	static final float REFUND = 6;
	static final int QUICK = 20;
	private static final double REACH = 3;
	private static final double COS = Math.cos(Math.toRadians(60));
	private static final double FASTER = 1.2;
	/** Tirs de nos sorts qu'elle renvoie : un trait qui vole vers sa cible, jamais une zone ni un tier 4. */
	private static final Set<String> SHOTS = Set.of("ember", "scarlet_shot", "steel_fan");
	private static final double STAR_SPEED = 2.4;
	private static final int STAR_LIFE = 30;
	private static final Identifier SLOW = Arcanum.id("mirror_palm_miss");
	private static final int GLASS = 0xDFF6FF;

	public MirrorPalmSpell() {
		super(Arcanum.id("mirror_palm"));
	}

	/** Branche le renvoi des coups au corps-à-corps. */
	public static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof ServerPlayer p && Combat.casting() == null && melee(source) && source.getEntity() instanceof LivingEntity from) {
				SpellContext ctx = open(p);
				if (ctx != null && ctx.canAffect(from) && front(p, from.position().subtract(p.position()))) {
					shove(ctx, from);
				}
			}
		});
	}

	@Override
	public CastMode mode() {
		return CastMode.TAP;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** Un tir de sort qui repart : l'étoile qui le porte. */
	private static final class Star {
		SpellContext echo;
		float base;
		Vec3 pos;
		Vec3 dir;
		int age;
		FxModel model;
	}

	private static final class State {
		boolean open;
		int returned;
		boolean success;
		boolean slowed;
		boolean doused;
		int flash;
		FxModel glass;
		FxModel fan;
		final List<Star> stars = new ArrayList<>();
		/** Un compte de dégâts par lancement renvoyé : les lames d'un même éventail partagent le leur. */
		final Map<SpellContext, SpellContext> echoes = new HashMap<>();
	}

	/** La paume levée de ce joueur, si elle renvoie en ce moment. */
	private static SpellContext open(ServerPlayer p) {
		SpellContext active = SpellCaster.active(p);
		if (active != null && active.state() instanceof State s && s.open) {
			return active;
		}
		for (SpellContext b : SpellCaster.background(p)) {
			if (b.state() instanceof State s && s.open) {
				return b;
			}
		}
		return null;
	}

	/** Ce qui vient de {@code from} (vecteur depuis le joueur) arrive-t-il de face ? */
	private static boolean front(ServerPlayer p, Vec3 from) {
		return from.lengthSqr() < 1.0E-4 || from.normalize().dot(p.getLookAngle()) >= COS;
	}

	private static boolean melee(DamageSource source) {
		return source.getDirectEntity() == source.getEntity() && (source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
			|| source.is(DamageTypes.MOB_ATTACK_NO_AGGRO));
	}

	// ---------- Déroulé ----------

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ctx.keepAlive();
		s.glass = ctx.fx().model("palm_glass", spot(ctx.caster()), pose(ctx.caster(), 0.15F), 0xFFFFFF, 3F);
		s.fan = ctx.fx().model("palm_fan", ground(ctx.caster()), new Matrix4f().rotate(flat(ctx.caster())).scale(0.4F, 1F, 0.4F), 0xFFFFFF, 3F);
		for (FxModel m : new FxModel[] { s.glass, s.fan }) {
			if (m != null) {
				m.everyTick().interpolation(2);
			}
		}
		if (ctx.castCircle() != null) {
			ctx.castCircle().flash().close(5);
		}
		SpellFx.ownSound(ctx.level(), ctx.caster().position(), "mirror_palm.open", 0.8F, 1F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerPlayer p = ctx.caster();
		int t = ctx.activeTicks();
		s.open = t >= OPEN && t < SHUT && s.returned < MAX;
		if (s.open) {
			turnBack(ctx, s);
		}
		if (s.doused) {
			s.doused = false;
			p.clearFire(); // Braise renvoyée : elle embrase quand même sa cible après le coup
		}
		draw(ctx, s, t);
		s.stars.removeIf(star -> !fly(ctx, star));
		if (t == SHUT && !s.success) {
			var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null) {
				speed.addOrUpdateTransientModifier(new AttributeModifier(SLOW, -0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				s.slowed = true;
			}
			SpellFx.sound(ctx.level(), p.position(), "block.glass.hit", 0.8F, 0.6F);
			SpellFx.sound(ctx.level(), p.position(), "block.wool.break", 1F, 0.6F);
		}
		if (t >= (s.success ? SHUT + 2 : PENALTY) && s.stars.isEmpty()) {
			ctx.end();
		}
	}

	private static Vec3 spot(ServerPlayer p) {
		// Sous le regard : le haut du disque n'atteint pas le viseur.
		return SpellFx.hand(p, 1.25, 0, 1.08);
	}

	private static Vec3 ground(ServerPlayer p) {
		return p.position().add(0, 0.07, 0);
	}

	private static org.joml.Quaternionf flat(ServerPlayer p) {
		double yaw = Math.toRadians(p.getYRot());
		return ThunderDragonSpell.facing(new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)));
	}

	private static Matrix4f pose(ServerPlayer p, float scale) {
		return new Matrix4f().rotate(ThunderDragonSpell.facing(p.getLookAngle())).rotateZ((float) Math.PI / 6).scale(scale);
	}

	private static void draw(SpellContext ctx, State s, int t) {
		ServerPlayer p = ctx.caster();
		boolean up = t < SHUT;
		if (s.glass != null && !s.glass.isClosing()) {
			if (!up) {
				s.glass.close(s.success ? 5 : 3);
			} else {
				float k = Math.min(1F, (t + 1) / 3F);
				s.glass.moveTo(spot(p)).pose(pose(p, 0.62F * k + (s.flash > 0 ? 0.1F : 0)));
				s.glass.swap(s.flash > 0 ? "palm_flash" : "palm_glass");
			}
		}
		if (s.fan != null && !s.fan.isClosing()) {
			if (!up) {
				s.fan.close(5);
			} else {
				float k = 2 * Math.min(1F, (t + 1) / 3F);
				s.fan.moveTo(ground(p)).pose(new Matrix4f().rotate(flat(p)).scale(k, 1F, k));
			}
		}
		s.flash = Math.max(0, s.flash - 1);
		if (up && t >= OPEN) {
			double a = Math.toRadians(p.getYRot() + 90 + (ctx.level().getRandom().nextDouble() - 0.5) * 110);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, ctx.color(), 0.8F), p.getX() + Math.cos(a) * 2.7, p.getY() + 0.15, p.getZ() + Math.sin(a) * 2.7, 2,
				0.1, 0.1, 0.1, 0.01);
		}
	}

	private static void rebound(SpellContext ctx, State s, Vec3 at) {
		ServerLevel level = ctx.level();
		s.returned++;
		s.flash = 3;
		ServerPlayer p = ctx.caster();
		at = new Vec3(at.x, Math.min(at.y, p.getEyeY() - 0.55), at.z); // sous le regard
		// Un grand anneau d'or au sol : le renvoi se voit de loin.
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), true, true, p.getX(), p.getY() + 0.1, p.getZ(), 0, 3.5, 0, 0, 1);
		SpellFx.ownSound(level, at, "mirror_palm.gong", 1F, 0.95F + 0.12F * s.returned);
		FxModel star = ctx.fx().model("palm_star", at, new Matrix4f().rotate(ThunderDragonSpell.facing(ctx.caster().getLookAngle())).scale(0.5F), 0xFFFFFF, 3F);
		if (star != null) {
			star.everyTick().interpolation(4).lifetime(5).pose(new Matrix4f().rotate(ThunderDragonSpell.facing(ctx.caster().getLookAngle())).rotateZ(0.8F).scale(1.5F));
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1F), true, true, at.x, at.y, at.z, 7, 0.15, 0.15, 0.15, 0.3);
		succeed(ctx, s);
	}

	private static void succeed(SpellContext ctx, State s) {
		if (!s.success) {
			s.success = true;
			Mana.refund(ctx.caster(), REFUND);
		}
	}

	// ---------- Projectiles du jeu ----------

	private static void turnBack(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		Vec3 body = p.getBoundingBox().getCenter();
		for (Projectile shot : ctx.level().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(12), q -> incoming(ctx, q, body))) {
			if (s.returned >= MAX) {
				s.open = false;
				return;
			}
			Vec3 v = shot.getDeltaMovement();
			Vec3 at = shot.position();
			if (at.distanceTo(body) > REACH) {
				shot.setPos(at = nearest(at, v, body, REACH));
			}
			turn(ctx, shot, v, at);
			rebound(ctx, s, at.lerp(body, 0.3));
		}
	}

	/** Premier point du trajet {@code at} → {@code at + v} à moins de {@code reach} du corps (le plus proche s'il n'y en a pas). */
	private static Vec3 nearest(Vec3 at, Vec3 v, Vec3 body, double reach) {
		Vec3 best = at;
		for (int i = 0; i <= 12; i++) {
			Vec3 q = at.add(v.scale(i / 12.0));
			if (q.distanceToSqr(body) < best.distanceToSqr(body)) {
				best = q;
			}
			if (best.distanceTo(body) <= reach) {
				return best;
			}
		}
		return best;
	}

	/** Un tir adverse qui sera dans le cône au tick suivant, et qui vient de face. */
	private static boolean incoming(SpellContext ctx, Projectile q, Vec3 body) {
		Vec3 v = q.getDeltaMovement();
		if (q instanceof FishingHook || q instanceof ThrownEnderpearl || q instanceof ShulkerBullet || v.lengthSqr() < 0.01 || q.getOwner() == ctx.caster()
				|| q.getOwner() instanceof ServerPlayer owner && !ctx.caster().canHarmPlayer(owner)) {
			return false;
		}
		Vec3 at = q.position();
		return v.dot(body.subtract(at)) > 0 && front(ctx.caster(), v.scale(-1)) && nearest(at, v, body, REACH).distanceTo(body) <= REACH
			&& ctx.level().clip(new ClipContext(at, body, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, q)).getType() == HitResult.Type.MISS;
	}

	private static void turn(SpellContext ctx, Projectile shot, Vec3 v, Vec3 at) {
		Entity owner = shot.getOwner();
		double speed = v.length() * FASTER;
		Vec3 dir = v.scale(-1);
		if (owner != null && owner.isAlive() && owner.level() == shot.level()) {
			Vec3 to = owner.getBoundingBox().getCenter().subtract(at);
			double ticks = to.length() / speed;
			dir = to.add(0, 0.5 * shot.getGravity() * ticks * ticks, 0); // il monte de ce qu'il va retomber
		}
		Vec3 back = dir.normalize().scale(speed);
		// Un trident reste à son propriétaire (il reviendrait dans la main de celui qui le renvoie) : lui aussi peut en être blessé.
		Entity author = shot instanceof ThrownTrident ? owner : ctx.caster();
		shot.deflect((q, by, random, power) -> {
			q.shoot(back.x, back.y, back.z, (float) speed, 0);
			q.yRotO = q.getYRot();
		}, ctx.caster(), EntityReference.of(author), true, 1);
		if (shot instanceof AbstractArrow arrow) {
			// Les dégâts d'une flèche suivent sa vitesse : plus rapide, mais pas plus forte.
			arrow.setBaseDamage(((AbstractArrowAccessor) arrow).arcanum$baseDamage() / FASTER);
		}
	}

	// ---------- Tirs de nos sorts ----------

	/** Appelé avant chaque coup de sort. Vrai : la paume l'a pris, il ne blesse pas. */
	public static boolean catches(SpellContext attack, LivingEntity target, float base) {
		if (!(target instanceof ServerPlayer p) || attack.isEcho() || !SHOTS.contains(attack.spell().id().getPath())) {
			return false;
		}
		SpellContext ctx = open(p);
		ServerPlayer from = attack.caster();
		if (ctx == null || !ctx.canAffect(from) || !front(p, from.getEyePosition().subtract(p.getEyePosition()))) {
			return false;
		}
		State s = ctx.state();
		if (s.returned >= MAX) {
			return false;
		}
		Star star = new Star();
		star.echo = s.echoes.computeIfAbsent(attack, a -> a.echo(p));
		star.base = base;
		star.pos = SpellFx.hand(p, 1, 0, 0.6);
		star.dir = from.getBoundingBox().getCenter().subtract(star.pos).normalize();
		star.model = ctx.fx().model("palm_star", star.pos, new Matrix4f().rotate(ThunderDragonSpell.facing(star.dir)).scale(0.5F), 0xFFFFFF, 3F);
		if (star.model != null) {
			star.model.everyTick().interpolation(1);
		}
		s.stars.add(star);
		s.doused = attack.spell().id().getPath().equals("ember") && !p.isOnFire();
		rebound(ctx, s, star.pos);
		return true;
	}

	/** Faux : l'étoile a touché, ou s'est perdue. */
	private static boolean fly(SpellContext ctx, Star star) {
		ServerLevel level = ctx.level();
		Vec3 to = star.pos.add(star.dir.scale(STAR_SPEED));
		boolean over = ++star.age > STAR_LIFE || !level.isLoaded(BlockPos.containing(to));
		if (!over) {
			BlockHitResult wall = level.clip(new ClipContext(star.pos, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster()));
			if (wall.getType() != HitResult.Type.MISS) {
				to = wall.getLocation();
				over = true;
			}
			LivingEntity e = SpellFx.firstTouched(ctx, star.pos, to, 0.3);
			if (e != null) {
				to = e.getBoundingBox().getCenter();
				over = true;
				e.damageCooldownTime = 0; // trois éclats renvoyés touchent trois fois
				star.echo.damage(e, star.base);
			}
			star.pos = to;
		}
		if (star.model != null) {
			star.model.moveTo(star.pos).pose(new Matrix4f().rotate(ThunderDragonSpell.facing(star.dir)).rotateZ(star.age * 0.7F).scale(0.7F));
			if (over) {
				star.model.close(4);
			}
		}
		level.sendParticles(ArcanumParticles.of(over ? ArcanumParticles.STAR_SPARK : ArcanumParticles.GLINT, ctx.color(), 0.9F), star.pos.x, star.pos.y, star.pos.z, over ? 7 : 2, 0.1, 0.1,
			0.1, over ? 0.25 : 0.02);
		return !over;
	}

	// ---------- Corps-à-corps ----------

	private static void shove(SpellContext ctx, LivingEntity from) {
		State s = ctx.state();
		Vec3 away = from.position().subtract(ctx.caster().position()).multiply(1, 0, 1);
		away = (away.lengthSqr() < 1.0E-4 ? ctx.caster().getLookAngle().multiply(1, 0, 1) : away).normalize();
		double hold = Math.max(0, 1 - from.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
		SpellFx.motion(from, away.scale(0.62 * hold).add(0, 0.25 * hold, 0));
		s.flash = 3;
		Vec3 at = from.getBoundingBox().getCenter().subtract(away.scale(0.5));
		SpellFx.ownSound(ctx.level(), at, "mirror_palm.gong", 0.8F, 0.75F);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, GLASS, 0.9F), at.x, at.y, at.z, 8, 0.2, 0.3, 0.2, 0.2);
		succeed(ctx, s);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		s.open = false;
		if (s.slowed) {
			var speed = ctx.caster().getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null) {
				speed.removeModifier(SLOW);
			}
		}
		if (s.success) {
			SpellCaster.shortenCooldown(ctx.caster(), this, QUICK);
		}
	}
}
