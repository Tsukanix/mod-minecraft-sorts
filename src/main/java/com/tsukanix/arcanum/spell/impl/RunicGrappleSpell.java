package com.tsukanix.arcanum.spell.impl;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.FallGuard;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Grappin runique (docs/FICHES-SORTS.md, n° 2) — CHANNEL, tier 1, mobilité.
 *
 * <p>Un crochet part à {@link #HOOK_SPEED} blocs par tick. Ancré dans un bloc ou une créature, il tire le lanceur : élan de
 * {@link #PULL} par tick, {@link #MAX_SPEED} au plus de près (plus vite si l'ancre est loin, {@link #top}), courbé par le regard (balancier). Relâché, l'élan reste. Clic gauche :
 * bond de fin. Aucun dégât, et c'est toujours le lanceur qui bouge. Un coup d'acier assez fort coupe la chaîne.
 */
public class RunicGrappleSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(8, 0.2F, 135, 50, 224);
	static final double HOOK_SPEED = 16;
	static final int FLY_TICKS = 14;
	static final double HOOK_RADIUS = 0.4;
	static final double PULL = 0.12;
	static final double MAX_SPEED = 1.4;
	/** Vitesse au plus vers une ancre lointaine : elle baisse à l'approche. */
	static final double FAR_SPEED = 4;
	/** Ticks de traction jusqu'à {@link #NEAR} blocs, puis en plus par bloc. */
	static final int PULL_TICKS = 40;
	static final double NEAR = 28;
	static final double PER_BLOCK = 0.4;
	static final double HOP = 0.6;
	static final int SAFE_TICKS = 30;
	/** Après une longue traction, on peut lâcher de très haut. */
	static final int SAFE_FAR = 120;
	static final float REFUND = 4;
	private static final float CUT_AT = 4;
	private static final int BACK_TICKS = 5;
	/** Morceaux de chaîne au plus ; chacun fait 3 blocs avant d'être étiré. */
	private static final int LINKS = 16;
	private static final int STEEL = 0xC9D1DC;
	private static final int SPARK = 0xFFE2A8;

	public RunicGrappleSpell() {
		super(Arcanum.id("runic_grapple"));
		Combat.listen(hit -> {
			if (hit.amount() >= CUT_AT && hit.spell() != null && Element.of(hit.spell()) == Element.STEEL && hit.target() instanceof ServerPlayer p) {
				cut(SpellCaster.active(p));
				SpellCaster.background(p).forEach(this::cut);
			}
		});
	}

	private void cut(SpellContext ctx) {
		if (ctx != null && ctx.spell() == this && ctx.state() instanceof State s) {
			s.cut = true;
		}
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
		Vec3 dir;
		Vec3 hook;
		/** Ce que tient le crochet : un point fixe, ou une créature (point au-dessus de ses pieds). */
		boolean anchored;
		BlockPos block;
		LivingEntity victim;
		int anchoredAt;
		/** Fin de la traction, en ticks après l'ancrage. */
		int limit;
		boolean far;
		Vec3 velocity;
		/** Tick où la chaîne revient à vide. */
		int back = -1;
		boolean cut;
		FxModel head;
		final FxModel[] chain = new FxModel[LINKS];
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		s.dir = p.getLookAngle().normalize();
		s.hook = p.getEyePosition();
		s.velocity = p.getDeltaMovement();
		Vec3 from = SpellFx.staffTip(p);
		s.head = ctx.fx().model("grapple_hook", from, new Matrix4f().scale(0.05F), 0xFFFFFF, 4F);
		if (s.head != null) {
			s.head.everyTick().interpolation(1);
		}
		SpellFx.sound(level, from, "item.crossbow.shoot", 0.7F, 0.8F);
		SpellFx.sound(level, from, "block.chain.place", 1F, 0.7F);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, SPARK, 0.7F), from.x, from.y, from.z, 6, 0.05, 0.05, 0.05, 0.15);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		if (s.back >= 0) {
			comeBack(ctx, s, t);
			return;
		}
		if (s.cut) {
			snap(ctx, s);
			return;
		}
		if (!s.anchored) {
			fly(ctx, s, t);
		} else {
			pull(ctx, s, t);
		}
		draw(ctx, s);
	}

	// ---------- Le crochet part ----------

	private static void fly(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		Vec3 to = s.hook.add(s.dir.scale(HOOK_SPEED));
		if (!level.isLoaded(BlockPos.containing(to))) {
			giveUp(ctx, s, t);
			return;
		}
		BlockHitResult wall = level.clip(new ClipContext(s.hook, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster()));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
		LivingEntity e = SpellFx.firstEntityOnLine(ctx, s.hook, end, HOOK_RADIUS);
		if (e != null) {
			s.victim = e;
			s.hook = grip(e);
		} else if (wall.getType() != HitResult.Type.MISS) {
			s.block = wall.getBlockPos();
			s.hook = end;
		} else {
			s.hook = to;
			if (t % 2 == 0) {
				SpellFx.sound(level, s.hook, "block.chain.step", 0.6F, 0.8F + t * 0.12F);
			}
			if (t >= FLY_TICKS) {
				giveUp(ctx, s, t);
			}
			return;
		}
		s.anchored = true;
		s.anchoredAt = t;
		double beyond = Math.max(0, s.hook.distanceTo(ctx.caster().position()) - NEAR);
		s.far = beyond > 0;
		s.limit = PULL_TICKS + (int) (beyond * PER_BLOCK);
		s.velocity = ctx.caster().getDeltaMovement();
		SpellFx.sound(level, s.hook, "item.trident.hit_ground", 1F, 1.3F);
		SpellFx.sound(level, s.hook, "block.anvil.land", 0.35F, 1.9F);
		SpellFx.sound(level, s.hook, "block.amethyst_block.hit", 1F, 1.2F);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, SPARK, 1F), true, true, s.hook.x, s.hook.y, s.hook.z, 18, 0.1, 0.1, 0.1, 0.3);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFB347, 1.6F), true, true, s.hook.x, s.hook.y, s.hook.z, 3, 0.1, 0.1, 0.1, 0.02);
		var ring = ctx.fx().circle(s.hook.subtract(s.dir.scale(0.15)), s.dir.scale(-1), 0.4F, ctx.color());
		if (ring != null) {
			ring.flash().setRadius(1.5F).setSpin(8F).close(12);
		}
	}

	private static Vec3 grip(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.6, 0);
	}

	private static void giveUp(SpellContext ctx, State s, int t) {
		s.back = t;
		Mana.refund(ctx.caster(), REFUND);
		SpellFx.sound(ctx.level(), ctx.caster().position(), "block.chain.fall", 0.9F, 0.9F);
	}

	// ---------- La chaîne tire ----------

	/** Vitesse au plus à cette distance de l'ancre. */
	static double top(double dist) {
		return Math.clamp(dist / 20, MAX_SPEED, FAR_SPEED);
	}

	private static void pull(SpellContext ctx, State s, int t) {
		if (t - s.anchoredAt > s.limit) {
			ctx.end();
			return;
		}
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		if (s.victim != null) {
			if (!ctx.canAffect(s.victim)) {
				s.back = t; // morte, partie ou protégée : plus rien à tenir
				return;
			}
			s.hook = grip(s.victim);
		} else if (!level.isLoaded(s.block) || level.getBlockState(s.block).getCollisionShape(level, s.block).isEmpty()) {
			s.back = t;
			return;
		}
		Vec3 body = p.position().add(0, p.getBbHeight() * 0.6, 0);
		Vec3 rope = s.hook.subtract(body);
		double dist = rope.length();
		double top = top(dist);
		Vec3 v = s.velocity;
		if (p.onGround() && v.y < 0) {
			v = new Vec3(v.x, 0, v.z);
		}
		if (p.horizontalCollision) {
			v = new Vec3(v.x * 0.5, v.y, v.z * 0.5);
		}
		if (dist > 2) {
			v = v.add(rope.scale(PULL * top / MAX_SPEED / dist)).add(0, -0.025, 0);
			double speed = v.length();
			if (speed > 0.05) {
				v = v.add(p.getLookAngle().normalize().scale(speed).subtract(v).scale(0.07)); // le regard courbe l'élan
			}
		} else {
			v = v.scale(0.6).add(rope.scale(0.08)); // arrivé : suspendu à la chaîne
		}
		double speed = v.length();
		if (speed > top) {
			v = v.scale(top / speed);
			speed = top;
		}
		s.velocity = v;
		SpellFx.motion(p, v);
		p.resetFallDistance();

		int k = t - s.anchoredAt;
		if (dist > 2 && k % Math.max(2, 6 - (int) (speed * 3)) == 0) {
			SpellFx.sound(level, body, "block.chain.step", 0.7F, (float) (0.9 + Math.min(speed, MAX_SPEED) * 0.6)); // cliquetis qui accélère
		}
		if (speed > 0.7 && k % 6 == 0) {
			SpellFx.sound(level, body, "entity.player.attack.sweep", (float) (0.25 + 0.25 * Math.min(speed, MAX_SPEED)), (float) (0.5 + 0.3 * Math.min(speed, MAX_SPEED)));
		}
		if (speed > 0.5) {
			Vec3 back = v.normalize().scale(-0.6);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, STEEL, 0.8F), body.x + back.x, body.y + back.y, body.z + back.z, 3, 0.35, 0.5, 0.35, 0.02);
			Vec3 on = body.add(rope.scale(0.25 + level.getRandom().nextDouble() * 0.7));
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, SPARK, 0.7F), on.x, on.y, on.z, 1, 0.05, 0.05, 0.05, 0.01);
		}
	}

	/** La chaîne est coupée : elle éclate et le lanceur garde seulement ce qu'il avait. */
	private static void snap(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		Vec3 hand = SpellFx.staffTip(ctx.caster());
		for (int i = 1; i <= 4; i++) {
			Vec3 at = hand.add(s.hook.subtract(hand).scale(i / 5.0));
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, STEEL, 0.9F), at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.2);
		}
		SpellFx.sound(level, hand, "block.chain.break", 1.2F, 0.8F);
		SpellFx.sound(level, hand, "item.shield.break", 0.7F, 1.4F);
		ctx.caster().sendSystemMessage(Component.translatable("message.arcanum.grapple_cut"), true);
		ctx.end();
	}

	private static void comeBack(SpellContext ctx, State s, int t) {
		int k = t - s.back;
		if (k >= BACK_TICKS) {
			ctx.end();
			return;
		}
		Vec3 hand = SpellFx.staffTip(ctx.caster());
		s.hook = s.hook.add(hand.subtract(s.hook).scale(1.0 / (BACK_TICKS - k + 0.5)));
		draw(ctx, s);
	}

	private static void draw(SpellContext ctx, State s) {
		// Le client du lanceur est un peu en avance sur le serveur : on part de sa position prévue.
		Vec3 hand = SpellFx.staffTip(ctx.caster()).add(s.anchored ? s.velocity : Vec3.ZERO);
		Vec3 line = s.hook.subtract(hand);
		double len = line.length();
		if (len < 0.3) {
			return;
		}
		Vec3 dir = line.scale(1 / len);
		Quaternionf rot = ThunderDragonSpell.facing(dir);
		if (s.head != null) {
			s.head.moveTo(s.hook.subtract(dir.scale(0.45))).pose(new Matrix4f().rotate(rot).scale(1.05F));
		}
		double chain = Math.max(0.1, len - 0.8);
		int n = Math.clamp((int) Math.ceil(chain / 4.5), 1, LINKS);
		double part = chain / n;
		for (int i = 0; i < LINKS; i++) {
			if (s.chain[i] == null && i < n) {
				s.chain[i] = ctx.fx().model("grapple_chain", hand, new Matrix4f().scale(0.001F), 0xFFFFFF, 4F);
				if (s.chain[i] != null) {
					s.chain[i].everyTick().interpolation(1);
				}
			}
			if (s.chain[i] == null) {
				continue;
			}
			if (i >= n) {
				s.chain[i].moveTo(hand).pose(new Matrix4f().scale(0.001F));
			} else {
				s.chain[i].moveTo(hand.add(dir.scale(part * (i + 0.5)))).pose(new Matrix4f().rotate(rot).scale(1.5F, 1.5F, (float) (part / 3)));
			}
		}
	}

	// ---------- Fin ----------

	/** Bond de fin. */
	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || !s.anchored || s.back >= 0) {
			return;
		}
		s.velocity = s.velocity.add(0, HOP, 0);
		SpellFx.motion(ctx.caster(), s.velocity);
		Vec3 at = ctx.caster().position();
		SpellFx.sound(ctx.level(), at, "entity.breeze.jump", 0.8F, 1.2F);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GUST, 0xFFFFFF, 0.7F), at.x, at.y + 0.2, at.z, 1, 0, 0, 0, 0);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, SPARK, 0.8F), at.x, at.y + 0.3, at.z, 12, 0.3, 0.1, 0.3, 0.15);
		ctx.end();
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null || !s.anchored || reason == EndReason.DIED) {
			return;
		}
		double speed = s.velocity.length();
		if (speed > MAX_SPEED) {
			SpellFx.motion(ctx.caster(), s.velocity.scale(MAX_SPEED / speed)); // lâché en pleine course lointaine : un élan normal
		}
		FallGuard.protect(ctx.caster(), s.far ? SAFE_FAR : SAFE_TICKS);
		SpellFx.sound(ctx.level(), ctx.caster().position(), "block.chain.hit", 0.8F, 1.2F);
	}
}
