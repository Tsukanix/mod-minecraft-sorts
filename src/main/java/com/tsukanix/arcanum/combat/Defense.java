package com.tsukanix.arcanum.combat;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.progress.Feats;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellTiers;
import com.tsukanix.arcanum.spell.impl.BladeDomeSpell;
import com.tsukanix.arcanum.spell.impl.SlowHourSpell;
import com.tsukanix.arcanum.weapon.Arms;
import com.tsukanix.arcanum.weapon.Chains;
import com.tsukanix.arcanum.weapon.Specials;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Défense active, bâton ou arme en main (docs/COMBAT.md) :
 * <ul>
 * <li><b>parade</b> : appuyer juste avant le coup l'annule et en renvoie une part (un tier 4 est seulement réduit) ;</li>
 * <li><b>garde</b> : garder la touche appuyée réduit les coups de face, jusqu'à ce que la garde se brise ;</li>
 * <li><b>esquive</b> : un bond court, intouchable un instant ; une fois en l'air aussi.</li>
 * </ul>
 * Vaut pour les sorts comme pour les coups à la main et les flèches : tout ce qui a un auteur.
 */
public final class Defense {
	private static final Identifier GUARD_SLOW = Arcanum.id("combat_guard");
	/** Une attaque parée ou esquivée reste arrêtée pendant ce temps (sorts à plusieurs coups). */
	private static final int DENY_TICKS = 10;
	/** La garde se recharge après ce temps sans coup, puis entièrement en {@link #GUARD_REFILL}. */
	private static final int GUARD_REST = 50;
	private static final int GUARD_REFILL = 100;
	private static final double GUARD_COS = Math.cos(Math.toRadians(75));
	private static final double DODGE_SPEED = 0.95;
	private static final float PARRY_MANA = 8;
	private static final float DODGE_MANA = 5;
	/** Un corps-à-corps paré déséquilibre l'attaquant jusqu'à cette distance. */
	private static final double STAGGER_RANGE = 6;

	/** Le renvoi d'une parade ne se pare pas. */
	private static boolean reflecting;
	/** Le coup en cours est arrêté : lu par LivingEntityMixin juste après {@link #incoming}. */
	private static boolean stopped;

	private Defense() {
	}

	// ------------------------------------------------------------------ touches

	private static boolean able(ServerPlayer p, CombatState s) {
		return p.isAlive() && !p.isSpectator() && Arms.guards(p) && s.now() >= s.staggerUntil && s.now() >= s.openUntil;
	}

	/** Touche de garde appuyée : parade d'abord, puis garde tant qu'elle reste appuyée. */
	public static void raise(ServerPlayer p) {
		CombatState s = CombatState.of(p);
		if (!able(p, s) || s.now() < s.brokenUntil || p.isUsingItem()) {
			return;
		}
		SpellContext casting = SpellCaster.active(p);
		if (casting != null && casting.isHeld()) {
			return; // on ne pare pas en préparant un sort : il faut choisir
		}
		CombatRules rules = CombatRules.of(p);
		if (s.now() >= s.parryReadyAt) {
			s.parryUntil = s.now() + rules.parryTicks();
			s.parryReadyAt = s.parryUntil + rules.parryCooldown();
			Combat.sound(p.level(), p.position(), "item.shield.block", 0.35F, 1.9F);
			ParticleShapes.circle(p.level(), ArcanumParticles.of(ArcanumParticles.GLOW, 0xBFE8FF, 0.8F), p.position().add(0, p.getBbHeight() * 0.55, 0), new Vec3(0, 1, 0), 0.9, 14, 0);
			if (late(p, s)) {
				// Le coup est arrivé pendant que l'appui voyageait : on le rend.
				float pass = s.lastTier >= 4 ? rules.parryUltimate() : 0;
				p.heal(s.lastAmount * (1 - pass));
				LivingEntity from = s.lastFrom;
				s.denied = s.lastAttack;
				s.deniedUntil = s.now() + DENY_TICKS;
				float amount = s.lastAmount;
				s.lastAmount = 0;
				parried(p, s, rules, from, amount);
			}
		}
		s.guarding = true;
		var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(GUARD_SLOW, -0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		sync(p, s);
	}

	/** Touche de garde relâchée, ou garde impossible. */
	public static void lower(LivingEntity e) {
		CombatState s = CombatState.get(e);
		if (s != null) {
			lower(e, s);
		}
	}

	static void lower(LivingEntity e, CombatState s) {
		if (!s.guarding) {
			return;
		}
		s.guarding = false;
		var speed = e.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(GUARD_SLOW);
		}
		if (e instanceof ServerPlayer p) {
			sync(p, s);
		}
	}

	/** Esquive dans la direction des touches (en arrière sans touche). Vrai si elle part. */
	public static boolean dodge(ServerPlayer p) {
		CombatState s = CombatState.of(p);
		CombatRules rules = CombatRules.of(p);
		if (!able(p, s) || s.now() < s.dodgeReadyAt || s.heldBy != null || BladeDomeSpell.pinned(p) || SlowHourSpell.drags(p) || p.isPassenger()
				|| !p.onGround() && s.airDodged) {
			return false;
		}
		lower(p, s);
		s.airDodged = !p.onGround();
		s.dodgeReadyAt = s.now() + rules.dodgeCooldown();
		untouchable(p, rules.dodgeTicks());

		Input in = p.getLastClientInput();
		double fwd = (in.forward() ? 1 : 0) - (in.backward() ? 1 : 0);
		double side = (in.left() ? 1 : 0) - (in.right() ? 1 : 0);
		if (fwd == 0 && side == 0) {
			fwd = -1;
		}
		double yaw = Math.toRadians(p.getYRot());
		Vec3 dir = new Vec3(-Math.sin(yaw) * fwd + Math.cos(yaw) * side, 0, Math.cos(yaw) * fwd + Math.sin(yaw) * side).normalize();
		// L'élan déjà pris dans cette direction est gardé : une esquive prolonge une ruée au lieu de la casser.
		Vec3 now = p.getDeltaMovement();
		double speed = Math.max(DODGE_SPEED, now.x * dir.x + now.z * dir.z);
		Vec3 motion = new Vec3(dir.x * speed, p.onGround() ? 0.16 : Math.max(0.12, now.y * 0.4), dir.z * speed);
		p.setDeltaMovement(motion);
		p.resetFallDistance();
		p.needsSync = true;
		p.connection.send(new ClientboundSetEntityMotionPacket(p));

		ServerLevel level = p.level();
		Vec3 at = p.position().add(0, 0.9, 0);
		for (int i = 0; i < 12; i++) {
			Vec3 from = at.add((level.getRandom().nextDouble() - 0.5) * 0.7, (level.getRandom().nextDouble() - 0.5) * 1.5, (level.getRandom().nextDouble() - 0.5) * 0.7);
			ParticleShapes.moving(level, ArcanumParticles.of(ArcanumParticles.WIND_STREAK, 0xCDEBFF, 0.9F), from, dir, 0.25);
		}
		Combat.sound(level, at, "entity.breeze.jump", 0.7F, 1.7F);
		if (late(p, s)) {
			p.heal(s.lastAmount);
			s.denied = s.lastAttack;
			s.deniedUntil = s.now() + DENY_TICKS;
			s.lastAmount = 0;
			dodged(p, s, s.lastFrom);
		}
		sync(p, s);
		return true;
	}

	/** Intouchable pendant ce temps (esquive, sorts de mobilité). */
	public static void untouchable(LivingEntity e, int ticks) {
		CombatState s = CombatState.of(e);
		s.dodgeUntil = Math.max(s.dodgeUntil, s.now() + ticks);
	}

	/** Un coup reçu il y a si peu de temps que l'appui était déjà parti du client. */
	private static boolean late(ServerPlayer p, CombatState s) {
		int ticks = Math.min(CombatRules.MAX_LATENCY_TICKS, (p.connection.latency() + 49) / 50);
		return ticks > 0 && s.lastAmount > 0 && s.lastFrom != null && s.now() - s.lastAt <= ticks;
	}

	// ------------------------------------------------------------------ coups reçus

	private static boolean concerns(LivingEntity e, DamageSource source) {
		return !reflecting && source.getEntity() instanceof LivingEntity from && from != e && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	/** Appelé pour chaque coup, avant Minecraft. Rend les dégâts qui restent ; {@link #takeStopped} dit s'il est arrêté net. */
	public static float incoming(LivingEntity e, DamageSource source, float damage) {
		stopped = false;
		CombatState s = CombatState.get(e);
		if (s == null || damage <= 0 || !concerns(e, source)) {
			return damage;
		}
		LivingEntity from = (LivingEntity) source.getEntity();
		CombatRules rules = CombatRules.of(e);
		SpellContext ctx = Combat.striking();
		Object attack = ctx != null ? ctx : source.getDirectEntity();
		int tier = ctx == null ? 0 : SpellTiers.of(ctx.spell());
		if (s.now() < s.dodgeUntil) {
			if (s.denied != attack || s.now() >= s.deniedUntil) {
				dodged(e, s, from);
			}
			s.denied = attack;
			s.deniedUntil = s.now() + DENY_TICKS;
			stopped = true;
			return 0;
		}
		if (e instanceof ServerPlayer p && tier < 4 && Specials.absorbs(p, from, damage)) {
			s.denied = attack;
			s.deniedUntil = s.now() + DENY_TICKS;
			stopped = true;
			return 0;
		}
		float pass = tier >= 4 ? rules.parryUltimate() : 0;
		if (s.denied == attack && s.now() < s.deniedUntil) {
			stopped = pass == 0;
			return damage * pass;
		}
		if (s.now() < s.parryUntil) {
			s.denied = attack;
			s.deniedUntil = s.now() + DENY_TICKS;
			parried(e, s, rules, from, damage);
			stopped = pass == 0;
			return damage * pass;
		}
		if (s.guarding && faces(e, source)) {
			float absorbed = damage * (1 - (e instanceof ServerPlayer p ? Chains.guardTaken(p, rules.guardTaken()) : rules.guardTaken()));
			s.guardUsed += absorbed;
			s.guardAt = s.now();
			boolean broken = s.guardUsed >= e.getMaxHealth() * rules.guardMeter();
			Vec3 at = shieldPoint(e);
			ServerLevel level = (ServerLevel) e.level();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.WARD_CELL, broken ? 0xFF8A8A : 0xBFE8FF, 1.3F), at.x, at.y, at.z, broken ? 30 : 6, 0.4, 0.5, 0.4, broken ? 0.12 : 0);
			if (broken) {
				s.guardUsed = 0;
				s.brokenUntil = s.now() + rules.guardBroken();
				Combat.stagger(e, rules.staggerTicks());
				Combat.sound(level, at, "item.shield.break", 1.2F, 0.8F);
			} else {
				Combat.sound(level, at, "item.shield.block", 0.8F, 1.1F);
			}
			tell(e, from, broken ? CombatHitPayload.BREAK : CombatHitPayload.GUARD, absorbed);
			if (e instanceof ServerPlayer p) {
				sync(p, s);
			}
			return damage - absorbed;
		}
		return damage;
	}

	/** Le coup que {@link #incoming} vient de voir est-il arrêté ? À lire une seule fois. */
	public static boolean takeStopped() {
		boolean b = stopped;
		stopped = false;
		return b;
	}

	/** Un coup vient de porter : gardé un instant pour la latence. */
	public static void landed(LivingEntity e, DamageSource source, float amount) {
		if (!(e instanceof ServerPlayer) || !concerns(e, source) || amount <= 0) {
			return;
		}
		CombatState s = CombatState.of(e);
		SpellContext ctx = Combat.striking();
		s.lastAmount = amount;
		s.lastAt = s.now();
		s.lastFrom = (LivingEntity) source.getEntity();
		s.lastAttack = ctx != null ? ctx : source.getDirectEntity();
		s.lastTier = ctx == null ? 0 : SpellTiers.of(ctx.spell());
		if (ctx == null && s.now() - s.feedbackAt >= 3) {
			// Coup de monstre, de boss ou à la main : pour un sort, c'est Combat.impact qui prévient.
			s.feedbackAt = s.now();
			Combat.send((ServerPlayer) e, new CombatHitPayload(CombatHitPayload.HIT, e.getId(), amount, amount >= e.getMaxHealth() * 0.3F ? 3 : 1, -1, 0, 0, 1,
				CombatHitPayload.NO_SPELL, s.lastFrom.getDisplayName().getString(), true));
		}
	}

	/** La garde de cette créature est-elle levée, et tournée vers ce point ? */
	public static boolean guards(LivingEntity e, Vec3 from) {
		return guarding(e) && faces(e, from);
	}

	private static boolean faces(LivingEntity e, DamageSource source) {
		Vec3 at = source.getSourcePosition();
		return at != null && faces(e, at);
	}

	private static boolean faces(LivingEntity e, Vec3 at) {
		Vec3 to = at.subtract(e.position()).multiply(1, 0, 1);
		if (to.lengthSqr() < 1.0E-4) {
			return true;
		}
		double yaw = Math.toRadians(e.getYRot());
		return to.normalize().dot(new Vec3(-Math.sin(yaw), 0, Math.cos(yaw))) >= GUARD_COS;
	}

	private static Vec3 shieldPoint(LivingEntity e) {
		double yaw = Math.toRadians(e.getYRot());
		return e.position().add(-Math.sin(yaw) * 0.8, e.getBbHeight() * 0.6, Math.cos(yaw) * 0.8);
	}

	private static void parried(LivingEntity e, CombatState s, CombatRules rules, LivingEntity from, float damage) {
		s.parryReadyAt = s.now();
		ServerLevel level = (ServerLevel) e.level();
		Vec3 at = shieldPoint(e);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFF3C4, 1.4F), true, true, at.x, at.y, at.z, 22, 0.25, 0.35, 0.25, 0.4);
		Combat.sound(level, at, "block.anvil.land", 0.55F, 1.8F);
		Combat.sound(level, at, "block.amethyst_block.chime", 1.2F, 1.5F);
		ScreenFx.flash(level, at, 5, 0.18F, 0xFFF3C4);
		if (e instanceof ServerPlayer p) {
			Mana.refund(p, PARRY_MANA);
			Relics.parried(p);
			Feats.grant(p, "parry");
			Chains.parried(p, from);
			if (from instanceof RaidCreature c && c.brain() != null) {
				c.brain().parried(p);
			}
			sync(p, s);
		}
		tell(e, from, CombatHitPayload.PARRY, damage);
		if (from == null || !from.isAlive() || from.level() != level || e instanceof Player a && from instanceof Player b && !a.canHarmPlayer(b)) {
			return;
		}
		// Le renvoi : un trait de lumière jusqu'à l'attaquant.
		Vec3 to = from.getBoundingBox().getCenter();
		int dots = (int) Math.clamp(at.distanceTo(to) * 2, 4, 80);
		for (int i = 1; i <= dots; i++) {
			Vec3 q = at.lerp(to, i / (double) dots);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFF3C4, 0.9F), true, true, q.x, q.y, q.z, 1, 0, 0, 0, 0);
		}
		if (from.distanceTo(e) <= STAGGER_RANGE) {
			if (!(from instanceof ServerPlayer p) || !Combat.interrupt(p)) {
				Combat.stagger(from, rules.staggerTicks());
			}
		}
		float back = Math.min(damage * rules.reflect(), from.getMaxHealth() * CombatRules.of(from).reflectMax());
		reflecting = true;
		try {
			from.hurtServer(level, level.damageSources().indirectMagic(e, e), back);
		} finally {
			reflecting = false;
		}
	}

	private static void dodged(LivingEntity e, CombatState s, LivingEntity from) {
		ServerLevel level = (ServerLevel) e.level();
		Vec3 at = e.getBoundingBox().getCenter();
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xCDEBFF, 1.2F), at.x, at.y, at.z, 14, 0.4, 0.7, 0.4, 0.06);
		Combat.sound(level, at, "entity.player.attack.sweep", 0.9F, 1.8F);
		if (e instanceof ServerPlayer p) {
			Mana.refund(p, DODGE_MANA);
			Chains.dodged(p, from);
			s.dodgeReadyAt = Math.min(s.dodgeReadyAt, s.now() + 10); // esquive parfaite : la suivante revient vite
			sync(p, s);
		}
		tell(e, from, CombatHitPayload.DODGE, 0);
	}

	/** Prévient les deux joueurs, chacun de son point de vue. */
	private static void tell(LivingEntity e, LivingEntity from, int kind, float amount) {
		SpellContext ctx = Combat.striking();
		Identifier spell = ctx == null ? CombatHitPayload.NO_SPELL : ctx.spell().id();
		CombatHitPayload hit = new CombatHitPayload(kind, e.getId(), amount, ctx == null ? 1 : SpellTiers.of(ctx.spell()), -1, 0, 0, 1, spell,
			from == null ? "" : from.getName().getString(), false);
		if (from instanceof ServerPlayer p) {
			Combat.send(p, hit);
		}
		if (e instanceof ServerPlayer p) {
			Combat.send(p, hit.received());
		}
	}

	// ------------------------------------------------------------------ à chaque tick

	static void tick(LivingEntity e, CombatState s) {
		if (e.onGround()) {
			s.airDodged = false;
		}
		if (s.guarding && (!e.isAlive() || !(e instanceof Player p) || !Arms.guards(p))) {
			lower(e, s);
		}
		if (s.guardUsed > 0 && s.now() - s.guardAt > GUARD_REST) {
			s.guardUsed = Math.max(0, s.guardUsed - e.getMaxHealth() * CombatRules.of(e).guardMeter() / GUARD_REFILL);
			if (e instanceof ServerPlayer p && (s.guardUsed == 0 || s.now() % 10 == 0)) {
				sync(p, s);
			}
		}
		if (e.level() instanceof ServerLevel level && s.now() % 8 == 0) {
			for (Mark m : s.marks.keySet()) {
				if (s.has(m)) {
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, m.color, 0.7F), e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 2,
						e.getBbWidth() * 0.5, e.getBbHeight() * 0.3, e.getBbWidth() * 0.5, 0.01);
				}
			}
		}
	}

	/** Cette créature a-t-elle sa garde levée ? */
	public static boolean guarding(LivingEntity e) {
		CombatState s = CombatState.get(e);
		return s != null && s.guarding;
	}

	private static void sync(ServerPlayer p, CombatState s) {
		if (ServerPlayNetworking.canSend(p, CombatStatePayload.TYPE)) {
			float used = s.guardUsed / (p.getMaxHealth() * CombatRules.of(p).guardMeter());
			ServerPlayNetworking.send(p, new CombatStatePayload(Math.clamp(1 - used, 0F, 1F), s.guarding, left(s, s.parryReadyAt), left(s, s.dodgeReadyAt),
				left(s, s.brokenUntil)));
		}
	}

	private static int left(CombatState s, long until) {
		return (int) Math.max(0, until - s.now());
	}
}
