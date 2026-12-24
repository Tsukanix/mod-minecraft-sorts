package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Rémanence (docs/FICHES-SORTS.md, n° 1) — TAP, tier 1, mobilité.
 *
 * <p>Une ruée droite et horizontale de {@link SpellStats#range()} blocs en {@link #DASH} ticks, dans le sens des touches de marche
 * (du regard à l'arrêt), arrêtée avant le premier mur : le chemin est mesuré d'avance avec la boîte du joueur. Intouchable
 * pendant la ruée seulement. Trois silhouettes restent sur le trajet ; les monstres ordinaires s'y trompent {@link #DECOY} ticks.
 */
public class AfterimageSpell extends Spell {
	private static final SpellStats STATS = SpellStats.tap(10, 40, 20);
	static final int DASH = 6;
	/** Fin des silhouettes, en ticks après l'appui. */
	static final int FADE = 28;
	static final int DECOY = 20;
	/** Distance au lanceur à laquelle une silhouette naît derrière lui : jamais autour de ses yeux, même s'il a du retard. */
	private static final double BEHIND = 1.3;
	/** Un client en retard finit sa ruée au plus tard à ce tick. */
	private static final int LATEST = DASH + 7;
	/** Part de l'élan gardée à la sortie. */
	private static final double KEEP = 0.4;
	/** Élan gardé au plus, en blocs par tick : la ruée est longue, la glissade reste courte. */
	private static final double KEEP_MAX = 0.9;
	/** Plus court que cela, un mur est collé au lanceur : rien ne part, rien n'est payé. */
	private static final double SHORTEST = 0.6;
	private static final double STEP = 0.25;
	private static final double FOOLED = 24;
	/** Une ruée lancée moins de ce temps après la précédente sonne plus haut. */
	private static final int CHAIN = 60;
	private static final int PALE = 0xF2FBFF;

	/** Par joueur : tick de la dernière ruée, et combien se suivent. */
	private static final Map<UUID, long[]> CHAINS = new HashMap<>();

	static {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> CHAINS.clear());
	}

	public AfterimageSpell() {
		super(Arcanum.id("afterimage"));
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
		Vec3 dir;
		Vec3 start;
		double length;
		/** Hauteur gagnée au bout de chaque pas (marches et dalles). */
		final List<Double> rise = new ArrayList<>();
		boolean blocked;
		boolean landed;
		boolean pushed;
		float pitch;
		final FxModel[] ghosts = new FxModel[3];
		final List<Mob> fooled = new ArrayList<>();

		Vec3 at(double part) {
			double d = length * part;
			int i = Math.clamp((int) Math.round(d / STEP), 0, rise.size() - 1);
			return start.add(dir.scale(d)).add(0, rise.get(i), 0);
		}
	}

	@Override
	public void onPress(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		State s = new State();
		s.dir = heading(p);
		s.start = p.position();
		measure(ctx.level(), p, s);
		if (s.length < SHORTEST || p.isPassenger() || p.getAttributeValue(Attributes.MOVEMENT_SPEED) <= 0 || BladeDomeSpell.pinned(p)) {
			Mana.refund(p, STATS.manaMin()); // mur collé, ou cloué sur place
			SpellFx.sound(ctx.level(), p.position(), "block.fire.extinguish", 0.3F, 1.8F);
			ctx.cancel();
			return;
		}
		ctx.setState(s);
		ctx.keepAlive();
		Defense.untouchable(p, DASH + 1); // du tick de l'appui au tick d'arrivée compris
		long now = ctx.level().getGameTime();
		long[] chain = CHAINS.computeIfAbsent(p.getUUID(), k -> new long[2]);
		chain[1] = now - chain[0] <= CHAIN ? Math.min(6, chain[1] + 1) : 0;
		chain[0] = now;
		s.pitch = (float) Math.min(2, Math.pow(1.1, chain[1]));
		if (ctx.castCircle() != null) {
			ctx.castCircle().flash().close(6);
		}
		SpellFx.ownSound(ctx.level(), s.start, "afterimage.dash", 0.9F, s.pitch);
		for (Mob m : ctx.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(FOOLED), m -> m.getTarget() == p
				&& !m.entityTags().contains(CombatRules.RAID_TAG))) {
			s.fooled.add(m);
		}
	}

	/** Sens des touches de marche, à plat ; sans touche, celui du regard. */
	private static Vec3 heading(ServerPlayer p) {
		Input in = p.getLastClientInput();
		double fwd = (in.forward() ? 1 : 0) - (in.backward() ? 1 : 0);
		double side = (in.left() ? 1 : 0) - (in.right() ? 1 : 0);
		if (fwd == 0 && side == 0) {
			fwd = 1;
		}
		double yaw = Math.toRadians(p.getYRot());
		return new Vec3(-Math.sin(yaw) * fwd + Math.cos(yaw) * side, 0, Math.cos(yaw) * fwd + Math.sin(yaw) * side).normalize();
	}

	/** Avance la boîte du joueur par petits pas ; elle monte ce qu'il monterait en marchant, et s'arrête au premier mur. */
	private static void measure(ServerLevel level, ServerPlayer p, State s) {
		AABB body = p.getBoundingBox().deflate(0.01);
		double up = 0;
		s.rise.add(0.0);
		for (double d = STEP; d <= STATS.range() + 1.0E-6; d += STEP) {
			Vec3 to = s.dir.scale(d);
			AABB next = body.move(to.x, up, to.z);
			if (!level.isLoaded(BlockPos.containing(next.getCenter()))) {
				break;
			}
			if (!level.noCollision(p, next)) {
				double step = up + p.maxUpStep();
				next = body.move(to.x, step, to.z);
				if (!p.onGround() || step > p.maxUpStep() * 4 || !level.noCollision(p, next)) {
					break;
				}
				up = step;
			}
			s.length = d;
			s.rise.add(up);
		}
		s.blocked = s.length < STATS.range() - 1.0E-6;
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		int t = ctx.activeTicks();
		if (t == 1) {
			streak(ctx, s);
		}
		if (t <= DASH) {
			// La vitesse est renvoyée à chaque tick : le frottement du sol ou de la glace n'y change rien.
			SpellFx.motion(p, s.dir.scale(s.length / DASH));
			p.resetFallDistance();
			Vec3 at = s.at((t - 0.5) / DASH).add(0, 0.4, 0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.ZAP, PALE, 0.9F), at.x, at.y, at.z, 2, 0.4, 0.3, 0.4, 0.05);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, ctx.color(), 0.7F), at.x, at.y, at.z, 2, 0.4, 0.3, 0.4, 0.05);
		} else if (!s.landed && t < LATEST && late(p, s) > 1) {
			// Des vitesses reçues d'un coup par un client qui a un à-coup n'en font qu'une : il lui manque du chemin.
			// On le pousse un tick, on l'arrête le suivant pour voir où il en est : il ne dépasse donc pas la fin mesurée.
			double step = s.length / DASH;
			Defense.untouchable(p, 1); // sa ruée n'est pas finie
			if ((t - DASH) % 2 == 0) {
				SpellFx.motion(p, s.dir.scale(Math.min(step, late(p, s))));
				s.pushed = true;
			} else if (s.pushed || late(p, s) > step + 0.5) { // sinon, c'est seulement le dernier pas qui arrive
				SpellFx.motion(p, Vec3.ZERO);
			}
		} else if (!s.landed) {
			s.landed = true;
			SpellFx.motion(p, s.blocked || s.pushed ? Vec3.ZERO : s.dir.scale(Math.min(KEEP_MAX, s.length / DASH * KEEP)));
			Vec3 at = s.at(1);
			SpellFx.ownSound(level, at, "afterimage.land", 0.8F, s.pitch);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), at.x, at.y + 0.08, at.z, 0, 1.4, 0, 0, 1);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.ZAP, PALE, 1F), at.x, at.y + 0.2, at.z, 4, 0.4, 0.1, 0.4, 0.12);
		}
		double done = p.position().subtract(s.start).dot(s.dir);
		for (int i = 0; i < 3; i++) {
			if (s.ghosts[i] == null && t < 13 && done >= s.length * i / 3 + BEHIND) {
				ghost(ctx, s, i);
			}
		}
		if (t == 13) {
			for (FxModel g : s.ghosts) {
				if (g != null) {
					g.swap("remnant_b"); // le bleu électrique vire à l'indigo
				}
			}
		} else if (t > 4 && t % 3 == 0) {
			int i = t / 3 % 3;
			Vec3 at = s.at(i / 3.0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.ZAP, ctx.color(), 0.8F), at.x, at.y + 1, at.z, 1, 0.35, 0.6, 0.35, 0.03);
		}
		if (t > DASH && t <= DASH + DECOY) {
			lure(s, p);
		}
		if (t >= FADE) {
			ctx.end();
		}
	}

	/** Chemin qui manque au lanceur, sans compter celui qui est encore en route entre le client et le serveur. */
	private static double late(ServerPlayer p, State s) {
		int ticks = (p.connection.latency() + 25) / 50;
		return s.length - p.position().subtract(s.start).dot(s.dir) - ticks * s.length / DASH;
	}

	/** Une silhouette là où le lanceur vient de passer, jamais devant lui. */
	private static void ghost(SpellContext ctx, State s, int i) {
		Vec3 at = s.at(i / 3.0).add(0, 1.12, 0);
		Quaternionf turn = ThunderDragonSpell.facing(s.dir);
		FxModel g = ctx.fx().model("remnant_a", at, new Matrix4f().rotate(turn).scale(1F, 1.05F, 1.6F), 0xFFFFFF, 3F);
		if (g != null) {
			g.interpolation(6).pose(new Matrix4f().rotate(turn).scale(1.12F));
			s.ghosts[i] = g;
		}
	}

	private static void streak(SpellContext ctx, State s) {
		Vec3 mid = s.at(0.5).add(0, 0.05, 0);
		ctx.fx().model("remnant_streak", mid, new Matrix4f().rotate(ThunderDragonSpell.facing(s.dir)).scale(0.6F, 1F, (float) (s.length / 3)), 0xFFFFFF, 3F);
	}

	/** Les monstres trompés courent vers la dernière silhouette au lieu du lanceur. */
	private static void lure(State s, ServerPlayer p) {
		Vec3 to = s.at(2 / 3.0);
		for (Mob m : s.fooled) {
			if (m.isAlive() && !m.isRemoved() && (m.getTarget() == p || m.getTarget() == null)) {
				m.setTarget(null);
				m.getNavigation().moveTo(to.x, to.y, to.z, 1.1);
				m.getLookControl().setLookAt(to.x, to.y + 1.5, to.z);
			}
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		ServerPlayer p = ctx.caster();
		for (Mob m : s.fooled) {
			if (m.isAlive() && !m.isRemoved() && m.getTarget() == null && p.isAlive() && !p.isRemoved() && m.level() == p.level() && m.canAttack(p)) {
				m.setTarget(p);
			}
		}
	}
}
