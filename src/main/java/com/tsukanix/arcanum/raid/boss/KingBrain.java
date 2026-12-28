package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.tsukanix.arcanum.arena.ArenaFalls;
import com.tsukanix.arcanum.arena.NecropolisPlan;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Hector Lys, le Roi sans tombe. Il relève ses morts, sauf ceux qui tombent près d'un brasero allumé ; puis il souffle les braseros un à
 * un, et on n'y voit plus qu'à côté des flammes ; enfin une fosse s'ouvre au centre : il faut l'y pousser trois fois.
 */
public final class KingBrain extends RaidBrain {
	static final int COLD = 0x8FD4FF;
	private static final int FIRE = 0xFFB04A;
	private static final float SECOND = 0.66F;
	private static final float THIRD = 0.33F;
	/** Vie minimale en dernière phase, selon le nombre de chutes dans la fosse. */
	private static final float[] PIT_FLOORS = { 0.22F, 0.11F, 0.02F, 0 };
	/** Un brasero réchauffe et empêche les morts de se relever à cette distance. */
	private static final double WARM = 7;
	private static final int RISE_TICKS = 20 * 10;
	/** Temps à rester près d'un brasero éteint pour le rallumer. */
	private static final int LIGHT_TICKS = 35;
	private static final int SNUFF_EVERY = 20 * 14;

	private final boolean[] lit = new boolean[NecropolisPlan.BRAZIERS.size()];
	private final int[] warming = new int[lit.length];
	private final List<RaidCreature> fires = new ArrayList<>();
	/** Ses morts encore debout. */
	private final Map<RaidCreature, Integer> dead = new HashMap<>();
	private final List<Vec3> fallen = new ArrayList<>();
	private int phase;
	private int attacks;
	private int pits;
	private boolean shoved;
	private Vec3 slide = Vec3.ZERO;
	private float yaw;
	private Vec3 spot = Vec3.ZERO;

	KingBrain(RaidCreature body, Raid raid) {
		super(body, raid);
		body.floor(SECOND);
		Arrays.fill(lit, true);
	}

	@Override
	public int phase() {
		return phase;
	}

	/** Chutes dans la fosse (tests). */
	public int pits() {
		return pits;
	}

	/** Braseros allumés (tests). */
	public int burning() {
		int n = 0;
		for (boolean b : lit) {
			n += b ? 1 : 0;
		}
		return n;
	}

	@Override
	protected void gone() {
		ArenaFalls falls = ArenaFalls.of(level);
		if (falls != null) {
			falls.raise(level, 0, false);
		}
	}

	/** Un brasero : ne sent aucun coup, sauf le feu qui le rallume. */
	private final class Brazier extends RaidBrain {
		private final int n;

		Brazier(RaidCreature body, Raid raid, int n) {
			super(body, raid);
			this.n = n;
		}

		@Override
		public float taken(Vec3 from) {
			return 0;
		}

		@Override
		protected void struck(Element element) {
			if (element == Element.FIRE) {
				warming[n] = LIGHT_TICKS;
			}
		}

		@Override
		protected void always() {
			body.launch(Vec3.ZERO);
		}

		@Override
		protected void idle() {
		}
	}

	private boolean warm(Vec3 at) {
		for (int i = 0; i < lit.length; i++) {
			if (lit[i] && flat(at, Vec3.atBottomCenterOf(NecropolisPlan.BRAZIERS.get(i))) <= WARM) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ à chaque tick

	@Override
	protected void always() {
		if (fires.isEmpty()) {
			for (int i = 0; i < lit.length; i++) {
				int n = i;
				RaidCreature c = raid.spawn("brazier", Vec3.atBottomCenterOf(NecropolisPlan.BRAZIERS.get(i)), 100, true, 1.4, (b, r) -> new Brazier(b, r, n));
				if (c != null) {
					c.form(1);
					fires.add(c);
				}
			}
		}
		braziers();
		watch();
		Vec3 c = MagmaRaid.center(raid);
		if (phase < 2 && age % 10 == 0 && body.getY() < c.y - 2) { // après un essai perdu : tombé dans la fosse avant que sa dalle revienne
			body.snapTo(c.x, c.y, c.z, body.getYRot(), 0);
		}
		if (phase == 0 && body.atFloor()) {
			phase = 1;
			body.floor(THIRD);
			raid.tell(Component.translatable("raid.arcanum.king.second").withStyle(ChatFormatting.YELLOW));
			sound(SoundEvents.WITHER_SPAWN, 1.4F, 0.6F);
			snuff();
			snuff();
		} else if (phase == 1) {
			if (body.atFloor()) {
				start(new Move("grave", 60, this::grave));
				phase = 2;
				body.untouchable(true);
				return;
			}
			if (age % SNUFF_EVERY == 0) {
				snuff();
			}
			if (age % 10 == 0) {
				fog();
			}
		} else if (phase == 2 && !"grave".equals(current())) {
			pit();
		}
	}

	private void braziers() {
		for (int i = 0; i < fires.size(); i++) {
			Vec3 at = Vec3.atBottomCenterOf(NecropolisPlan.BRAZIERS.get(i));
			if (lit[i]) {
				if (age % 3 == 0) {
					level.sendParticles(ParticleTypes.FLAME, true, true, at.x, at.y + 1.9, at.z, 3, 0.25, 0.2, 0.25, 0.02);
				}
				if (age % 20 == 0) {
					ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, FIRE, 1.1F), at.add(0, 0.15, 0), new Vec3(0, 1, 0), WARM, 40, 0);
				}
				continue;
			}
			boolean near = raid.standing().stream().anyMatch(p -> flat(p.position(), at) < 2.8);
			warming[i] = near || warming[i] >= LIGHT_TICKS ? warming[i] + 1 : Math.max(0, warming[i] - 1);
			if (near && age % 4 == 0) {
				level.sendParticles(ParticleTypes.SMOKE, true, true, at.x, at.y + 1.8, at.z, 4, 0.2, 0.2, 0.2, 0.02);
			}
			if (warming[i] >= LIGHT_TICKS) {
				warming[i] = 0;
				lit[i] = true;
				fires.get(i).form(1);
				level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.5F, 0.9F);
				ParticleShapes.burst(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, FIRE, 1.6F), at.add(0, 2, 0), 24, 0.25);
			}
		}
	}

	/** Il souffle un brasero au hasard ; il en laisse toujours un. */
	private void snuff() {
		if (burning() <= 1) {
			return;
		}
		int i = body.getRandom().nextInt(lit.length);
		while (!lit[i]) {
			i = (i + 1) % lit.length;
		}
		lit[i] = false;
		warming[i] = 0;
		fires.get(i).form(0);
		Vec3 at = Vec3.atBottomCenterOf(NecropolisPlan.BRAZIERS.get(i));
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 2, 0.6F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, at.x, at.y + 2, at.z, 20, 0.3, 0.4, 0.3, 0.03);
	}

	/** Loin des flammes, on n'y voit plus. */
	private void fog() {
		for (ServerPlayer p : raid.standing()) {
			if (!warm(p.position())) {
				p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, true, false, false));
			} else {
				p.removeEffect(MobEffects.BLINDNESS);
			}
			level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.4, p.getZ(), 4, 5, 0.3, 5, 0.01);
		}
	}

	/** Ses morts : ceux qui tombent loin d'un brasero se relèvent 10 s après. */
	private void watch() {
		dead.entrySet().removeIf(e -> {
			RaidCreature c = e.getKey();
			if (!c.isDeadOrDying() && !c.isRemoved()) {
				return false;
			}
			if (c.isDeadOrDying() && !c.sealed() && !warm(c.position())) {
				Vec3 at = c.position();
				int weapon = e.getValue();
				fallen.add(at);
				for (int i = 10; i < RISE_TICKS; i += 10) {
					later(i, () -> {
						if (fallen.contains(at)) {
							level.sendParticles(ParticleTypes.SOUL, true, true, at.x, at.y + 0.2, at.z, 2, 0.3, 0.1, 0.3, 0.02);
						}
					});
				}
				later(RISE_TICKS, () -> {
					if (fallen.remove(at)) {
						if (warm(at)) {
							return; // le brasero a été rallumé à temps
						}
						raise(at, weapon);
					}
				});
			}
			return true;
		});
	}

	private void raise(Vec3 at, int weapon) {
		RaidCreature c = SiegeRaid.soldier(raid, "frozen_dead", at, weapon);
		if (c != null) {
			dead.put(c, weapon);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 2, 0.7F);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, COLD, 1.6F), true, true, at.x, at.y + 1, at.z, 16, 0.4, 0.8, 0.4, 0.03);
		}
	}

	// ------------------------------------------------------------------ choisir

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null || age < 40) {
			return;
		}
		if (phase < 2 || pits >= 3) {
			if (flat(target.position(), body.position()) > 4) {
				walk(target.position(), 0.62);
			} else {
				face(yawTo(target.position()));
			}
		} else {
			face(yawTo(target.position()));
		}
		if (rest < (phase == 0 ? 34 : 24)) {
			return;
		}
		int n = attacks++ % 6;
		if (n == 0 && phase < 2 && dead.size() < 4 + raid.players().size() * 2) {
			start(new Move("summon", 40, this::summon));
			return;
		}
		start(switch (n) {
			case 0, 3 -> new Move("lance", 62, this::lance);
			case 1 -> new Move("crown", 58, this::crown);
			case 2 -> new Move("frost", 84, this::frost);
			case 4 -> new Move("recall", 72, true, this::recall);
			default -> new Move("kiss", 40, this::kiss);
		});
	}

	// ------------------------------------------------------------------ attaques

	private void summon(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 36);
			sound(SoundEvents.BELL_BLOCK, 3, 0.5F);
		} else if (t == 26) {
			int kind = raid.choice == 0 ? StatueBrain.SWORD : raid.choice;
			int n = 3 + raid.players().size();
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n;
				raise(MagmaRaid.center(raid).add(Math.cos(a) * 11, 0, Math.sin(a) * 11), kind);
			}
		}
	}

	/** Main levée : s'il finit, tous les morts tombés se relèvent d'un coup. */
	private void recall(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 68);
			raid.tell(Component.translatable("raid.arcanum.king.recall").withStyle(ChatFormatting.YELLOW));
		}
		if (t < 64 && t % 8 == 0) {
			sound(SoundEvents.SOUL_ESCAPE.value(), 3, 0.5F + t * 0.01F);
			ParticleShapes.spiral(level, ArcanumParticles.of(ArcanumParticles.GLOW, COLD, 1.8F), body.position(), 1.8, 5, 2, 30, t * 0.1);
			for (Vec3 at : fallen) {
				ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.GLOW, COLD, 1), at.add(0, 0.3, 0), body.position().add(0, 3, 0), 1);
			}
		} else if (t == 64) {
			List<Vec3> all = List.copyOf(fallen);
			fallen.clear();
			int kind = raid.choice == 0 ? StatueBrain.SWORD : raid.choice;
			all.forEach(at -> raise(at, kind));
			for (ServerPlayer p : raid.standing()) {
				if (!warm(p.position())) {
					raid.hit(body, p, 7, Vec3.ZERO, 0);
				}
			}
		}
	}

	@Override
	protected void interrupted() {
		fallen.clear(); // ceux-là ne se relèveront plus
		sound(SoundEvents.TRIAL_SPAWNER_CLOSE_SHUTTER, 2, 0.6F);
	}

	private void lance(int t) {
		if (t == 0 || t == 30) {
			ServerPlayer p = t == 0 ? nearest() : random();
			yaw = p == null ? body.getYRot() : yawTo(p.position());
			face(yaw);
			body.gesture(RaidPose.THRUST_READY, 20);
			dangerLane(yaw, 26, 2.6, 20);
		} else if (t == 20 || t == 50) {
			body.gesture(RaidPose.THRUST, 10);
			sound(SoundEvents.PLAYER_HURT_FREEZE, 2, 0.6F);
			hitLane(yaw, 26, 2.6, 10, 0.6);
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, COLD, 1.8F), body.position().add(0, 1.2, 0), body.position().add(dir.scale(26)).add(0, 1.2, 0), 0.4);
			ParticleShapes.line(level, ParticleTypes.SNOWFLAKE, body.position().add(0, 0.6, 0), body.position().add(dir.scale(26)).add(0, 0.6, 0), 0.8);
		}
	}

	/** Un anneau de froid : contre lui ou très loin, on ne sent rien. */
	private void crown(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLAM_READY, 36);
			spot = body.position();
			for (int i = 0; i < 14; i++) {
				double a = Math.PI * 2 * i / 14;
				Danger.disc(level, spot.add(Math.cos(a) * 7, 0, Math.sin(a) * 7), 3, 36, body);
			}
			raid.tell(Component.translatable("raid.arcanum.king.crown").withStyle(ChatFormatting.YELLOW));
		} else if (t == 36) {
			body.gesture(RaidPose.SLAM, 14);
			sound(SoundEvents.PLAYER_HURT_FREEZE, 3, 0.6F);
			for (double r = 4.5; r < 10; r += 1.6) {
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, COLD, 1.7F), spot.add(0, 0.6, 0), new Vec3(0, 1, 0), r, 40, r);
			}
			for (ServerPlayer p : raid.standing()) {
				double d = flat(p.position(), spot);
				if (d > 3.8 && d < 10.2 && Math.abs(p.getY() - spot.y) < 4) {
					raid.hit(body, p, 12, p.position().subtract(spot), 0.7);
				}
			}
		}
	}

	/** Le givre avance en cercles : sauter quand il passe, ou se tenir près d'une flamme. */
	private void frost(int t) {
		if (t == 0) {
			spot = body.position();
			body.gesture(RaidPose.SLAM_READY, 30);
			raid.tell(Component.translatable("raid.arcanum.king.frost").withStyle(ChatFormatting.YELLOW));
			dangerDisc(spot, 3, 30);
		}
		if (t == 30) {
			body.gesture(RaidPose.SLAM, 14);
			sound(SoundEvents.PLAYER_HURT_FREEZE, 3, 0.5F);
		}
		for (int wave = 0; wave < 2; wave++) {
			int at = t - 30 - wave * 18;
			if (at < 0 || at > 32) {
				continue;
			}
			double r = 1 + at * 0.72;
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xDDF4FF, 2), spot.add(0, 0.25, 0), new Vec3(0, 1, 0), r, (int) (12 + r * 4), at);
			for (ServerPlayer p : raid.standing()) {
				if (Math.abs(flat(p.position(), spot) - r) < 0.55 && p.getY() - spot.y < 0.45 && p.getY() - spot.y > -1.5 && !warm(p.position())) {
					if (raid.hit(body, p, 7, Vec3.ZERO, 0)) {
						p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 2, false, false));
					}
				}
			}
		}
	}

	/** Une marque : quatre secondes pour atteindre une flamme. */
	private void kiss(int t) {
		if (t == 0) {
			body.gesture(RaidPose.AIM, 30);
			ServerPlayer p = random();
			if (p == null) {
				end();
				return;
			}
			raid.tell(Component.translatable("raid.arcanum.king.kiss", p.getDisplayName()).withStyle(ChatFormatting.AQUA));
			for (int i = 0; i < 80; i += 4) {
				int left = 80 - i;
				later(i + 1, () -> {
					if (raid.standing().contains(p)) {
						ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, COLD, 1.4F), p.position().add(0, 2.3, 0), new Vec3(0, 1, 0), 0.3 + left * 0.012, 12, left * 0.1);
					}
				});
			}
			later(80, () -> {
				if (!raid.standing().contains(p)) {
					return;
				}
				if (warm(p.position())) {
					level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1, 1.2F);
					return;
				}
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.HOSTILE, 2, 0.6F);
				ParticleShapes.sphere(level, ParticleTypes.SNOWFLAKE, p.position().add(0, 1, 0), 1.2, 30);
				if (raid.hit(body, p, 13, Vec3.ZERO, 0)) {
					p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3, false, false));
				}
			});
		} else if (t == 30) {
			body.gesture(RaidPose.SHOOT, 10);
		}
	}

	// ------------------------------------------------------------------ la fosse

	/** La dalle du centre tombe : il recule jusqu'au bord de la place. */
	private void grave(int t) {
		Vec3 c = MagmaRaid.center(raid);
		if (t == 0) {
			body.gesture(RaidPose.CALL, 50);
			raid.tell(Component.translatable("raid.arcanum.king.third").withStyle(ChatFormatting.LIGHT_PURPLE));
			dangerDisc(c, NecropolisPlan.PIT + 1, 40);
			for (int i = 0; i < lit.length; i++) {
				warming[i] = lit[i] ? 0 : LIGHT_TICKS; // les braseros se rallument : la fin se voit
			}
			raid.standing().forEach(p -> p.removeEffect(MobEffects.BLINDNESS));
			out();
		} else if (t == 40) {
			ArenaFalls falls = ArenaFalls.of(level);
			if (falls != null) {
				falls.drop(level, 0);
			}
			sound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.5F);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, c.x, c.y, c.z, 40, 3, 0.5, 3, 0.04);
		} else if (t == 56) {
			body.floor(PIT_FLOORS[0]);
			body.untouchable(false);
		}
	}

	/** Il se tient au bord de la place, du côté du joueur le plus proche : on le pousse en se mettant derrière lui. */
	private void out() {
		Vec3 c = MagmaRaid.center(raid);
		double a = body.getRandom().nextInt(6) * Math.PI / 3 + Math.PI / 6;
		Vec3 to = c.add(Math.cos(a) * 11, 0, Math.sin(a) * 11);
		level.sendParticles(ParticleTypes.CLOUD, true, true, body.getX(), body.getY() + 1.5, body.getZ(), 30, 0.6, 1.2, 0.6, 0.05);
		body.teleportTo(to.x, to.y, to.z);
		body.launch(Vec3.ZERO);
		slide = Vec3.ZERO;
	}

	@Override
	protected void struck(Element element) {
		shoved = element == Element.FORCE || element == Element.STORM || element == Element.WIND;
	}

	/** Un coup d'arme au point faible le pousse autant qu'un sort de FORCE. */
	@Override
	protected void blow(Entity by, boolean weak) {
		shoved |= weak;
	}

	/** Au bord de sa fosse, il garde sa vie de palier, mais il faut encore le pousser. */
	@Override
	protected boolean usefulAtFloor() {
		return phase == 2 && pits < 3;
	}

	/** Un coup de FORCE, de FOUDRE ou de VENT le fait glisser ; les autres coups le font reculer un peu. */
	@Override
	public float taken(Vec3 from) {
		if (phase == 2 && pits < 3 && !"grave".equals(current())) {
			Vec3 push = body.position().subtract(from).multiply(1, 0, 1);
			if (push.lengthSqr() > 0.01) {
				slide = slide.add(push.normalize().scale(shoved ? 0.55 : 0.12));
				slide = slide.length() > 0.9 ? slide.normalize().scale(0.9) : slide;
			}
		}
		shoved = false;
		return 1;
	}

	private void pit() {
		Vec3 c = MagmaRaid.center(raid);
		if (pits >= 3) {
			return;
		}
		if (age % 4 == 0) {
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xB89AFF, 1.6F), c.add(0, 0.2, 0), new Vec3(0, 1, 0), NecropolisPlan.PIT + 0.6, 26, age * 0.05);
			level.sendParticles(ParticleTypes.SOUL, true, true, c.x, c.y - 2, c.z, 2, 1.5, 0.5, 1.5, 0.03);
		}
		if (slide.length() > 0.03) {
			Vec3 next = body.position().add(slide);
			if (flat(next, c) > NecropolisPlan.STAGE - 3) {
				slide = Vec3.ZERO; // il ne sort jamais de la place
			}
			body.launch(new Vec3(slide.x, body.getDeltaMovement().y, slide.z));
			slide = slide.scale(0.86);
		} else {
			body.launch(new Vec3(0, body.getDeltaMovement().y, 0));
		}
		if (flat(body.position(), c) < NecropolisPlan.PIT) {
			pits++;
			body.teleportTo(c.x, c.y - NecropolisPlan.PIT_DEPTH, c.z);
			body.launch(Vec3.ZERO);
			slide = Vec3.ZERO;
			body.setHealth(Math.max(1, body.getHealth() - body.getMaxHealth() * 0.1F));
			body.floor(PIT_FLOORS[pits]);
			stun(100);
			sound(SoundEvents.BELL_BLOCK, 4, 0.5F);
			ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xB89AFF, 2), c.add(0, -1, 0), 4, 80);
			raid.tell(Component.translatable("raid.arcanum.king.pit", pits).withStyle(ChatFormatting.AQUA));
			if (pits < 3) {
				later(100, this::out);
			} else {
				later(100, () -> {
					ArenaFalls falls = ArenaFalls.of(level);
					if (falls != null) {
						falls.raise(level, 0, false); // « Il restait… une place. »
					}
					body.teleportTo(c.x, c.y, c.z);
				});
			}
		}
	}
}
