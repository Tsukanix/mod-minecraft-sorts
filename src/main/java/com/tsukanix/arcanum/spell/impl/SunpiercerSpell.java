package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.network.ScopePayload;
import com.tsukanix.arcanum.network.SunbeamPayload;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Perce-soleil — SEQUENCE. Idée de Tommy-Jean : un fusil de précision à rayons.
 * Clic droit maintenu : lunette (zoom ×3, dessinée par le client). Clic gauche : un tir par clic, trois balles, 0,4 s entre
 * deux. Chaque tir est un rayon droit de 200 blocs, instantané : il traverse tout, touche une fois chaque créature sur la
 * ligne et creuse un tunnel de 2 × 2, sans objets. L'Égide protège comme contre les autres sorts.
 *
 * <p>La mana est payée au premier tir : relâcher sans tirer ne coûte rien.
 */
public class SunpiercerSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(40, 40, 0, 240, 0, 0, 0, 0, 200);
	public static final int BULLETS = 3;
	/** Entre deux tirs (0,4 s). */
	static final int SHOT_TICKS = 8;
	/** Le temps que la lunette s'ouvre. */
	static final int AIM_TICKS = 4;
	/** Un clic un peu trop tôt part dès que possible. */
	static final int EARLY_CLICK = 3;
	/** 40 par balle avec le multiplicateur ×2,5. */
	public static final float DAMAGE = 16F;
	/** Demi-épaisseur du rayon pour toucher une créature. */
	static final double HIT_RADIUS = 0.9;
	/** Le tunnel commence un peu devant le tireur : il ne tombe pas dans son propre trou. */
	static final double TUNNEL_START = 1.3;
	/** On voit le rayon jusqu'à cette distance de sa ligne. */
	static final double SEEN_FROM = 400;

	private static final Holder<SoundEvent> SHOT = sound("sunpiercer.shot");
	private static final Holder<SoundEvent> SCOPE = sound("sunpiercer.scope");
	private static final Holder<SoundEvent> RELOAD = sound("sunpiercer.reload");

	private static final class Rifle {
		int fired;
		int readyAt = AIM_TICKS;
		boolean wanted;
	}

	public SunpiercerSpell() {
		super(Arcanum.id("sunpiercer"));
	}

	private static Holder<SoundEvent> sound(String name) {
		return Holder.direct(SoundEvent.createVariableRangeEvent(Arcanum.id(name)));
	}

	@Override
	public CastMode mode() {
		return CastMode.SEQUENCE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public boolean refundsUnused() {
		return true;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ctx.setState(new Rifle());
		MagicCircle ground = ctx.castCircle();
		if (ground != null) {
			ground.close(6); // pas de cercle au milieu de la lunette
		}
		scope(ctx.caster(), BULLETS, false);
		play(ctx.level(), ctx.caster().getEyePosition(), SCOPE, 0.7F);
	}

	@Override
	public void onSecondary(SpellContext ctx) {
		Rifle r = ctx.state();
		if (!ctx.isHeld() || r.fired >= BULLETS) {
			return; // pas de tir sans viser
		}
		int wait = r.readyAt - ctx.activeTicks();
		if (wait <= 0) {
			fire(ctx, r);
		} else if (wait <= EARLY_CLICK) {
			r.wanted = true;
		}
	}

	@Override
	public void onTick(SpellContext ctx) {
		Rifle r = ctx.state();
		if (!ctx.isHeld()) {
			ctx.end();
			return;
		}
		if (ctx.activeTicks() == r.readyAt && r.fired > 0 && r.fired < BULLETS) {
			play(ctx.level(), ctx.caster().getEyePosition(), RELOAD, 0.6F);
		}
		if (r.fired >= BULLETS) {
			if (ctx.activeTicks() >= r.readyAt) {
				ctx.end();
			}
		} else if (r.wanted && ctx.activeTicks() >= r.readyAt) {
			fire(ctx, r);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		if (ctx.<Rifle>state().fired == 0) {
			ctx.cancel();
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		scope(ctx.caster(), -1, false);
	}

	private void fire(SpellContext ctx, Rifle r) {
		r.wanted = false;
		if (r.fired == 0 && !ctx.spendMana(STATS.manaMin())) {
			ctx.cancel();
			return;
		}
		r.fired++;
		r.readyAt = ctx.activeTicks() + SHOT_TICKS;
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 eye = caster.getEyePosition();
		Vec3 dir = caster.getLookAngle().normalize();
		Vec3 end = eye.add(dir.scale(reach(level, eye, dir)));
		Vec3 wall = Ramparts.stop(ctx, eye, end);
		if (wall != null) { // un mur levé adverse arrête le rayon : rien derrière, ni dégâts ni tunnel
			end = wall;
			Ramparts.hit(ctx, wall);
		}

		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(HIT_RADIUS + 1), ctx::canAffect)) {
			AABB box = e.getBoundingBox().inflate(HIT_RADIUS);
			if (box.contains(eye) || box.clip(eye, end).isPresent()) {
				e.damageCooldownTime = 0; // trois balles en moins d'une seconde : chacune compte
				ctx.damage(e, DAMAGE);
				SpellFx.push(e, new Vec3(dir.x * 0.5, 0.15, dir.z * 0.5));
			}
		}
		tunnel(ctx, eye, dir, eye.distanceTo(end));

		SunbeamPayload beam = new SunbeamPayload(SpellFx.hand(caster, 0.9, 0.35, 0.35), end);
		for (ServerPlayer p : level.players()) {
			if (distance(p.getEyePosition(), eye, end) <= SEEN_FROM && ServerPlayNetworking.canSend(p, SunbeamPayload.TYPE)) {
				ServerPlayNetworking.send(p, beam);
			}
		}
		scope(caster, BULLETS - r.fired, true);
		ScreenFx.flashPlayer(caster, 0.35F, 0xFFD9A0);
		ScreenFx.shake(level, eye, 40, 0.9F, 6);
		play(level, eye, SHOT, 8F); // porte à 128 blocs
	}

	/** Longueur du rayon : sa portée, ou jusqu'au premier endroit pas chargé (on ne charge jamais de tronçon). */
	private static double reach(ServerLevel level, Vec3 eye, Vec3 dir) {
		for (double d = 0; d < STATS.range(); d += 4) {
			if (!level.isLoaded(BlockPos.containing(eye.add(dir.scale(d))))) {
				return Math.max(0, d - 4);
			}
		}
		return STATS.range();
	}

	/** Tunnel de 2 × 2 : une tranche de quatre blocs à chaque pas le long de l'axe principal du tir. */
	private static void tunnel(SpellContext ctx, Vec3 eye, Vec3 dir, double length) {
		Direction.Axis main = Direction.getApproximateNearest(dir).getAxis();
		double speed = Math.abs(dir.get(main));
		int step = dir.get(main) > 0 ? 1 : -1;
		Vec3 start = eye.add(dir.scale(TUNNEL_START));
		int first = (int) Math.floor(start.get(main));
		int slices = (int) Math.floor((length - TUNNEL_START) * speed);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i <= slices; i++) {
			int layer = first + i * step;
			Vec3 p = eye.add(dir.scale((layer + 0.5 - eye.get(main)) / dir.get(main))); // la ligne au milieu de la tranche
			for (int a = -1; a <= 0; a++) {
				for (int b = -1; b <= 0; b++) {
					switch (main) {
						case X -> pos.set(layer, (int) Math.round(p.y) + a, (int) Math.round(p.z) + b);
						case Y -> pos.set((int) Math.round(p.x) + a, layer, (int) Math.round(p.z) + b);
						default -> pos.set((int) Math.round(p.x) + a, (int) Math.round(p.y) + b, layer);
					}
					if (level(ctx).isLoaded(pos) && !level(ctx).getBlockState(pos).isAir()) {
						ctx.edits().destroyNow(pos.immutable());
					}
				}
			}
		}
	}

	private static ServerLevel level(SpellContext ctx) {
		return ctx.level();
	}

	/** Distance d'un point au segment. */
	private static double distance(Vec3 p, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double t = Math.clamp(p.subtract(a).dot(ab) / Math.max(1.0E-6, ab.lengthSqr()), 0, 1);
		return p.distanceTo(a.add(ab.scale(t)));
	}

	private static void scope(ServerPlayer p, int bullets, boolean shot) {
		if (ServerPlayNetworking.canSend(p, ScopePayload.TYPE)) {
			ServerPlayNetworking.send(p, new ScopePayload(bullets, shot));
		}
	}

	private static void play(ServerLevel level, Vec3 at, Holder<SoundEvent> sound, float volume) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, 1F);
	}
}
