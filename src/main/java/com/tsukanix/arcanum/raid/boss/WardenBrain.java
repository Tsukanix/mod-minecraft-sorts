package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.tsukanix.arcanum.arena.ArenaFalls;
import com.tsukanix.arcanum.arena.SandTemplePlan;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Nadir Sol, le Gardien aux mille yeux. Il ne quitte pas le milieu de la cour. Crever ses yeux qui brillent l'affaiblit ; son regard mortel
 * ne traverse pas les piliers, mais les use ; à la fin il n'a plus qu'un œil, et il faut lui renvoyer son regard trois fois.
 */
public final class WardenBrain extends RaidBrain {
	static final double SIZE = 1.9;
	private static final int SUN = WardenRaid.SUN;
	private static final int DEATH = 0xFF5A3A;
	/** Hauteur de son regard au-dessus du sol. */
	private static final double LOOK = 7;
	private static final float SECOND = 0.66F;
	private static final float THIRD = 0.33F;
	/** Vie minimale en dernière phase, selon le nombre de regards renvoyés. */
	private static final float[] STARE_FLOORS = { 0.22F, 0.11F, 0.02F, 0 };
	/** Un œil qui brille descend regarder de près : à portée d'une épée. */
	private static final double LOW = 1.2;
	private static final int GAZE = 60;
	private static final int WEAR = 2;
	private static final int PILLAR_BACK = 20 * 24;
	private static final int MIRROR_BACK = 20 * 12;
	private static final double MIRROR_REACH = 2.6;

	private final List<RaidCreature> eyes = new ArrayList<>();
	private final List<RaidCreature> mirrors = new ArrayList<>();
	private final int[] worn = new int[SandTemplePlan.PILLARS.size()];
	/** Ce que chaque pilier attend : 0 debout, 1 va tomber, 2 par terre. */
	private final int[] pillar = new int[worn.length];
	private int phase;
	private int attacks;
	private int returned;
	private boolean parried;
	private boolean staring;
	private final List<ServerPlayer> targets = new ArrayList<>();
	private final List<Vec3> aims = new ArrayList<>();
	private float yaw;
	private Vec3 spot = Vec3.ZERO;

	WardenBrain(RaidCreature body, Raid raid) {
		super(body, raid);
		body.floor(SECOND);
	}

	@Override
	public int phase() {
		return phase;
	}

	/** Regards renvoyés (tests). */
	public int returned() {
		return returned;
	}

	/** Piliers par terre (tests). */
	public int fallen() {
		int n = 0;
		for (int p : pillar) {
			n += p == 2 ? 1 : 0;
		}
		return n;
	}

	@Override
	protected void gone() {
		ArenaFalls falls = ArenaFalls.of(level);
		if (falls != null) {
			for (int i = 0; i < pillar.length; i++) {
				falls.raise(level, i, false);
			}
		}
	}

	private Vec3 look() {
		return MagmaRaid.center(raid).add(0, LOOK, 0);
	}

	private void light(Vec3 a, Vec3 b, int color, float size, double step) {
		ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.GLOW, color, size), a, b, step);
	}

	// ------------------------------------------------------------------ les yeux

	/** Un œil : il tourne autour du Gardien. Il ne craint les coups que quand il brille. */
	private final class Eye extends RaidBrain {
		private final int n;

		Eye(RaidCreature body, Raid raid, int n) {
			super(body, raid);
			this.n = n;
			body.setNoGravity(true);
		}

		@Override
		public float taken(Vec3 from) {
			return body.form() == 1 ? 1 : 0.1F;
		}

		@Override
		protected void always() {
			double a = n * 2.4 + age * 0.012 * (n % 2 == 0 ? 1 : -1);
			double r = 5.5 + n % 3 * 1.6;
			Vec3 to = MagmaRaid.center(raid).add(Math.cos(a) * r, (body.form() == 1 ? LOW + n % 2 * 0.5 : 2.2 + n % 4 * 1.3) + Math.sin(age * 0.06 + n) * 0.4, Math.sin(a) * r);
			Vec3 v = to.subtract(body.position()).scale(0.15);
			body.launch(v.length() > 0.8 ? v.normalize().scale(0.8) : v);
			ServerPlayer p = nearest();
			if (p != null) {
				face(yawTo(p.position()));
			}
		}

		@Override
		protected void idle() {
		}
	}

	private int open() {
		int n = 0;
		for (RaidCreature c : eyes) {
			n += c.isDeadOrDying() || c.isRemoved() ? 0 : 1;
		}
		return n;
	}

	private void grow() {
		int most = Math.min(16, 6 + raid.players().size() * 2);
		for (int i = open(); i < most; i++) {
			int n = eyes.size() + i;
			RaidCreature c = raid.spawn("watch_eye", look().add(body.getRandom().nextGaussian(), 0, body.getRandom().nextGaussian()), 60, false, 1.1, (b, r) -> new Eye(b, r, n));
			if (c != null) {
				eyes.add(c);
			}
		}
	}

	private void blink() {
		for (int i = 0; i < eyes.size(); i++) {
			RaidCreature c = eyes.get(i);
			c.form((i + age / 100) % 2);
		}
	}

	/** Un miroir du bord de la cour. */
	private static final class Still extends RaidBrain {
		Still(RaidCreature body, Raid raid) {
			super(body, raid);
			body.untouchable(true);
		}

		@Override
		protected void always() {
			body.launch(Vec3.ZERO);
			face(yawTo(MagmaRaid.center(raid)));
		}

		@Override
		protected void idle() {
		}
	}

	// ------------------------------------------------------------------ à chaque tick

	@Override
	protected void always() {
		body.launch(Vec3.ZERO);
		if (mirrors.isEmpty()) {
			SandTemplePlan.MIRRORS.forEach(m -> {
				RaidCreature c = raid.spawn("sun_mirror", Vec3.atBottomCenterOf(m), 100, true, 1.5, Still::new);
				if (c != null) {
					mirrors.add(c);
				}
			});
		}
		if (phase < 2) {
			if (age == 1 || age % (20 * 28) == 0) { // jamais plus tôt : crever tous ses yeux donne un vrai répit
				grow();
			}
			int before = eyes.size();
			eyes.removeIf(c -> c.isDeadOrDying() || c.isRemoved());
			if (eyes.size() < before) { // chaque œil crevé lui coûte un peu de vie
				body.setHealth(Math.max(body.getMaxHealth() * (phase == 0 ? SECOND : THIRD), body.getHealth() - (before - eyes.size()) * body.getMaxHealth() * 0.008F));
				sound(SoundEvents.ELDER_GUARDIAN_HURT, 2, 0.7F);
			}
			if (age % 20 == 0) {
				blink();
			}
		}
		if (phase == 0 && body.atFloor()) {
			phase = 1;
			body.floor(THIRD);
			raid.tell(Component.translatable("raid.arcanum.warden.second").withStyle(ChatFormatting.YELLOW));
			start(new Move("gaze", 100, this::gaze));
		} else if (phase == 1 && body.atFloor()) {
			phase = 2;
			body.untouchable(true);
			start(new Move("single", 60, this::single));
		}
		if (phase == 2 && age % 10 == 0) {
			for (RaidCreature m : mirrors) {
				if (m.form() == 1) {
					ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, SUN, 1.4F), m.position().add(0, 0.2, 0), new Vec3(0, 1, 0), MIRROR_REACH, 24, age * 0.02);
				}
			}
		}
	}

	/** Ses yeux ouverts le protègent ; à la fin, seul son propre regard l'ouvre. */
	@Override
	public float taken(Vec3 from) {
		if (phase == 2) {
			return returned >= 3 ? 1 : 0.4F;
		}
		return Math.max(0.45F, 1 - open() * 0.06F);
	}

	@Override
	protected boolean exposed() {
		return phase < 2 || returned >= 3;
	}

	// ------------------------------------------------------------------ choisir

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null || age < 40) {
			return;
		}
		face(yawTo(target.position()));
		if (rest < (phase == 0 ? 34 : 24)) {
			return;
		}
		int n = attacks++ % 6;
		if (phase == 2 && n % 2 == 0 && returned < 3) {
			start(new Move("stare", 96, this::stare));
			return;
		}
		start(switch (n) {
			case 0, 3 -> new Move("ray", 70, this::ray);
			case 1 -> new Move("whirl", 100, this::whirl);
			case 2 -> phase == 2 ? new Move("ray", 70, this::ray) : new Move("gaze", 100, this::gaze);
			case 4 -> new Move("lids", 62, this::lids);
			default -> new Move("tears", 60, this::tears);
		});
	}

	// ------------------------------------------------------------------ attaques

	/** Tout s'éclaire : trois secondes pour passer derrière un pilier. */
	private void gaze(int t) {
		Vec3 eye = look();
		if (t == 0) {
			body.gesture(RaidPose.CALL, GAZE);
			raid.tell(Component.translatable("raid.arcanum.warden.gaze").withStyle(ChatFormatting.RED));
			sound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.5F, 0.6F);
		}
		if (t < GAZE) {
			if (t % 4 == 0) {
				for (int i = 0; i < 6; i++) {
					double a = i * Math.PI / 3 + t * 0.05;
					light(eye, MagmaRaid.center(raid).add(Math.cos(a) * SandTemplePlan.STAGE, 0.2, Math.sin(a) * SandTemplePlan.STAGE), t > 40 ? DEATH : SUN, 1.3F, 1.3);
				}
			}
			if (t % 8 == 0) { // l'ombre des piliers : c'est là qu'il faut être
				for (int i = 0; i < pillar.length; i++) {
					if (pillar[i] == 0) {
						Vec3 p = Vec3.atBottomCenterOf(SandTemplePlan.PILLARS.get(i));
						Vec3 out = p.subtract(MagmaRaid.center(raid)).normalize();
						ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0x7AD0FF, 1.4F), p.add(out.scale(3.4)).add(0, 0.2, 0), new Vec3(0, 1, 0), 1.5, 14, t);
					}
				}
			}
			if (t % 20 == 0) {
				sound(SoundEvents.BEACON_AMBIENT, 3, 0.6F + t * 0.012F);
			}
			return;
		}
		if (t == GAZE) {
			body.gesture(RaidPose.SHOOT, 16);
			sound(SoundEvents.WARDEN_SONIC_BOOM, 2, 1.3F);
			ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFF4D0, 2.4F), eye, 3, 80);
			boolean[] used = new boolean[pillar.length];
			for (ServerPlayer p : raid.standing()) {
				int by = cover(eye, p);
				if (by == -2) {
					light(eye, p.getEyePosition(), DEATH, 2, 0.6);
					raid.hit(body, p, 22, p.position().subtract(body.position()), 0.8);
				} else if (by >= 0) {
					used[by] = true;
				}
			}
			if (phase == 1) {
				wear(used);
			}
		}
	}

	/** -2 : vu ; -1 : caché par autre chose ; sinon le numéro du pilier qui le cache. */
	private int cover(Vec3 eye, ServerPlayer p) {
		BlockHitResult hit = level.clip(new ClipContext(eye, p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
		if (hit.getType() == HitResult.Type.MISS) {
			return -2;
		}
		var b = hit.getBlockPos();
		return raid.map().plan.piece(b.getX(), b.getY(), b.getZ());
	}

	private void wear(boolean[] used) {
		ArenaFalls falls = ArenaFalls.of(level);
		if (falls == null) {
			return;
		}
		int standing = 0;
		for (int i = 0; i < pillar.length; i++) {
			standing += pillar[i] == 0 ? 1 : 0;
		}
		for (int i = 0; i < used.length; i++) {
			if (!used[i] || pillar[i] != 0) {
				continue;
			}
			Vec3 at = Vec3.atBottomCenterOf(SandTemplePlan.PILLARS.get(i));
			dust(at.add(0, 3, 0), 40, 1.4);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.DECORATED_POT_SHATTER.value(), SoundSource.HOSTILE, 2, 0.5F);
			if (++worn[i] < WEAR || standing <= 2) {
				continue;
			}
			standing--;
			int n = i;
			pillar[n] = 1;
			falls.shake(n, 30);
			dangerDisc(at, 3.6, 30);
			later(30, () -> {
				falls.drop(level, n);
				pillar[n] = 2;
				dust(at.add(0, 1, 0), 80, 2);
				level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6F, 0.6F);
				hitDisc(at, 3.6, 8, 0.8, false);
			});
			later(PILLAR_BACK, () -> dangerDisc(at, 2.8, 30));
			later(PILLAR_BACK + 30, () -> {
				for (ServerPlayer p : raid.standing()) { // personne ne reste dans la pierre
					if (Math.abs(p.getX() - at.x) < 2 && Math.abs(p.getZ() - at.z) < 2 && p.getY() < at.y + SandTemplePlan.PILLAR_HEIGHT) {
						Vec3 out = at.subtract(MagmaRaid.center(raid)).normalize().scale(3.2);
						p.teleportTo(at.x + out.x, at.y, at.z + out.z);
					}
				}
				falls.raise(level, n, false);
				pillar[n] = 0;
				worn[n] = 0;
				dust(at, 50, 1.6);
			});
		}
	}

	private void dust(Vec3 at, int n, double spread) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState()), true, true, at.x, at.y, at.z, n, spread, 1, spread, 0.1);
	}

	/** Un trait clair suit chaque cible, puis se fige : c'est là qu'il part. Plus il a d'yeux, plus il vise de monde. */
	private void ray(int t) {
		if (t == 0) {
			targets.clear();
			aims.clear();
			List<ServerPlayer> all = new ArrayList<>(raid.standing());
			Collections.shuffle(all, new Random(body.getRandom().nextLong()));
			int n = Math.min(all.size(), 1 + open() / 5);
			targets.addAll(all.subList(0, n));
			targets.forEach(p -> aims.add(p.position()));
			body.gesture(RaidPose.AIM, 54);
		}
		for (int i = 0; i < targets.size(); i++) {
			ServerPlayer p = targets.get(i);
			if (t <= 38 && raid.standing().contains(p)) {
				aims.set(i, p.position());
				if (t % 2 == 0) {
					light(look(), p.position().add(0, 1, 0), SUN, 0.8F, 0.8);
				}
			}
			Vec3 aim = aims.get(i);
			float to = yawTo(aim);
			if (t == 38) {
				dangerLane(to, 32, 1.8, 16);
				sound(SoundEvents.CROSSBOW_LOADING_END.value(), 2, 1.6F);
			} else if (t == 54) {
				if (i == 0) {
					body.gesture(RaidPose.SHOOT, 12);
					sound(SoundEvents.GUARDIAN_ATTACK, 3, 1.4F);
				}
				Vec3 dir = Vec3.directionFromRotation(0, to);
				Vec3 end = body.position().add(dir.scale(32)).add(0, 1, 0);
				light(look(), aim.add(0, 1, 0), 0xFFF4D0, 2, 0.4);
				light(aim.add(0, 1, 0), end, 0xFFF4D0, 1.5F, 0.7);
				for (ServerPlayer q : raid.standing()) {
					Vec3 rel = q.position().subtract(body.position());
					if (rel.x * dir.x + rel.z * dir.z > 0 && Math.abs(rel.x * dir.z - rel.z * dir.x) < 1.2 && cover(look(), q) == -2) {
						raid.hit(body, q, 11, dir, 0.4);
					}
				}
			}
		}
	}

	/** Le sol tourne et attire : sortir vers le bord. */
	private void whirl(int t) {
		if (t == 0) {
			ServerPlayer p = random();
			spot = p == null ? body.position() : new Vec3(p.getX(), SandTemplePlan.FLOOR, p.getZ());
			body.gesture(RaidPose.CALL, 90);
			dangerDisc(spot, 7, 30);
			sound(SoundEvents.BRUSH_SAND_COMPLETED, 2, 0.5F);
		}
		if (t % 2 == 0) {
			double turn = t * 0.22;
			for (int arm = 0; arm < 3; arm++) {
				for (double r = 1; r <= 7; r += 1) {
					double a = turn + arm * Math.PI * 2 / 3 - r * 0.4;
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xE8C27A, 1.3F), true, true, spot.x + Math.cos(a) * r, spot.y + 0.2, spot.z + Math.sin(a) * r, 1, 0.1, 0.05, 0.1, 0);
				}
			}
			level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), true, true, spot.x, spot.y + 1.5, spot.z, 4, 2.5, 1, 2.5, 0);
		}
		if (t < 30 || t > 90) {
			return;
		}
		for (ServerPlayer p : raid.standing()) {
			double d = flat(p.position(), spot);
			if (d > 7.3 || Math.abs(p.getY() - spot.y) > 3) {
				continue;
			}
			if (d > 0.6) {
				Vec3 in = spot.subtract(p.position()).multiply(1, 0, 1).normalize();
				Vec3 v = p.getDeltaMovement();
				p.setDeltaMovement(v.x * 0.7 + in.x * 0.13, v.y, v.z * 0.7 + in.z * 0.13);
				p.connection.send(new ClientboundSetEntityMotionPacket(p));
			}
			if (d < 2.4 && t % 12 == 0) {
				raid.hit(body, p, 5, Vec3.ZERO, 0);
			}
		}
	}

	/** Deux dalles se referment comme des paupières : ne pas rester entre elles. */
	private void lids(int t) {
		if (t == 0) {
			ServerPlayer p = random();
			spot = p == null ? body.position().add(6, 0, 0) : new Vec3(p.getX(), SandTemplePlan.FLOOR, p.getZ());
			yaw = body.getRandom().nextInt(4) * 45;
			body.gesture(RaidPose.SLAM_READY, 26);
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			Danger.lane(level, spot.subtract(dir.scale(5)), 10, 9, yaw, 26, body);
			for (int side = -1; side <= 1; side += 2) {
				int s = side;
				raid.spawn("stone_lid", beside(s, 5.5), 100, true, 2.2, (b, r) -> new Lid(b, r, s, yaw, spot));
			}
			sound(SoundEvents.PISTON_EXTEND, 2, 0.4F);
		} else if (t == 28) {
			body.gesture(RaidPose.SLAM, 14);
			sound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8F);
			dust(spot.add(0, 1, 0), 60, 2.5);
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			for (ServerPlayer p : raid.standing()) {
				Vec3 rel = p.position().subtract(spot);
				if (Math.abs(rel.x * dir.x + rel.z * dir.z) < 5.3 && Math.abs(rel.x * dir.z - rel.z * dir.x) < 4.8 && Math.abs(rel.y) < 4) {
					raid.hit(body, p, 13, Vec3.ZERO, 0);
				}
			}
		}
	}

	private Vec3 beside(int side, double d) {
		Vec3 dir = Vec3.directionFromRotation(0, yaw + 90);
		return spot.add(dir.scale(side * d));
	}

	/** Une des deux dalles : elle se lève, claque, puis redescend dans le sable. */
	private static final class Lid extends RaidBrain {
		private final int side;
		private final float yaw;
		private final Vec3 middle;

		Lid(RaidCreature body, Raid raid, int side, float yaw, Vec3 middle) {
			super(body, raid);
			this.side = side;
			this.yaw = yaw;
			this.middle = middle;
			body.untouchable(true);
			body.setNoGravity(true);
			body.noPhysics = true;
		}

		@Override
		protected void always() {
			double open = age < 20 ? 5.5 : age < 28 ? 5.5 - (age - 20) * 0.62 : 0.6;
			double rise = age < 14 ? -3.4 + age * 0.24 : age < 40 ? 0 : -(age - 40) * 0.25;
			Vec3 out = Vec3.directionFromRotation(0, yaw + 90).scale(side * open);
			body.launch(Vec3.ZERO);
			body.setPos(middle.x + out.x, middle.y + rise, middle.z + out.z);
			face(yaw + (side > 0 ? 90 : -90));
			if (age > 55) {
				body.discard();
			}
		}

		@Override
		protected void idle() {
		}
	}

	/** Des larmes brûlantes tombent de haut, deux fois. */
	private void tears(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 50);
			sound(SoundEvents.ELDER_GUARDIAN_AMBIENT, 2, 0.6F);
		}
		if (t != 0 && t != 24) {
			return;
		}
		for (ServerPlayer p : raid.standing()) {
			for (int i = 0; i < 2 + phase; i++) {
				double s = i == 0 ? 0 : 4;
				Vec3 at = new Vec3(p.getX() + body.getRandom().nextGaussian() * s, SandTemplePlan.FLOOR, p.getZ() + body.getRandom().nextGaussian() * s);
				for (int k = 0; k < 30; k += 2) {
					double h = 16 * (1 - k / 30.0);
					later(k + 1, () -> level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFB04A, 2.4F), true, true, at.x, at.y + h, at.z, 3, 0.1, 0.4, 0.1, 0));
				}
				drop(at, 2.5, 9, 30, b -> {
					level.sendParticles(ParticleTypes.LAVA, true, true, b.x, b.y + 0.3, b.z, 12, 0.8, 0.2, 0.8, 0);
					ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFB04A, 2), b.add(0, 0.2, 0), new Vec3(0, 1, 0), 2.3, 26, 0);
					level.playSound(null, b.x, b.y, b.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.2F, 0.7F);
				});
			}
		}
	}

	// ------------------------------------------------------------------ l'œil unique

	private void single(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SHIFT, 56);
			raid.tell(Component.translatable("raid.arcanum.warden.third").withStyle(ChatFormatting.LIGHT_PURPLE));
			sound(SoundEvents.ELDER_GUARDIAN_DEATH, 3, 0.5F);
		}
		if (t < 40) {
			for (RaidCreature c : eyes) {
				if (!c.isRemoved()) {
					light(c.position().add(0, 0.5, 0), look(), SUN, 1, 0.9);
				}
			}
		} else if (t == 40) {
			eyes.forEach(RaidCreature::discard);
			eyes.clear();
			body.form(1);
			mirrors.forEach(m -> m.form(1));
			ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFF4D0, 2.4F), look(), 4, 100);
		} else if (t == 56) {
			body.floor(STARE_FLOORS[0]);
			body.untouchable(false);
		}
	}

	/** Tout son regard sur une seule personne : elle le renvoie par une parade, ou en se tenant près d'un miroir. */
	private void stare(int t) {
		if (t == 0) {
			targets.clear();
			ServerPlayer p = random();
			if (p == null) {
				end();
				return;
			}
			targets.add(p);
			spot = p.position();
			body.gesture(RaidPose.AIM, 76);
			raid.tell(Component.translatable("raid.arcanum.warden.stare", p.getDisplayName()).withStyle(ChatFormatting.RED));
			sound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.4F, 0.9F);
		}
		ServerPlayer p = targets.getFirst();
		if (t <= 60) {
			if (raid.standing().contains(p)) {
				spot = p.position();
			}
			face(yawTo(spot));
			if (t % 2 == 0) {
				light(look(), spot.add(0, 1, 0), t > 40 ? DEATH : SUN, 1 + t * 0.015F, 0.6);
			}
		}
		if (t == 60) {
			yaw = yawTo(spot);
			dangerLane(yaw, 34, 3.2, 16);
			sound(SoundEvents.CROSSBOW_LOADING_END.value(), 3, 1.2F);
		} else if (t == 76) {
			body.gesture(RaidPose.SHOOT, 14);
			sound(SoundEvents.WARDEN_SONIC_BOOM, 2.4F, 1.1F);
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			light(look(), spot.add(0, 1, 0), 0xFFF4D0, 3, 0.35);
			parried = false;
			staring = true;
			RaidCreature mirror = null;
			for (ServerPlayer q : raid.standing()) {
				Vec3 rel = q.position().subtract(body.position());
				if (rel.x * dir.x + rel.z * dir.z <= 0 || Math.abs(rel.x * dir.z - rel.z * dir.x) > 1.9 || cover(look(), q) != -2) {
					continue;
				}
				RaidCreature near = mirror(q.position());
				if (near != null) {
					mirror = near;
				} else {
					raid.hit(body, q, 17, dir, 0.8);
				}
			}
			staring = false;
			if (mirror != null) {
				RaidCreature m = mirror;
				m.form(0);
				later(MIRROR_BACK, () -> m.form(1));
				back(m.position().add(0, 2.2, 0));
			} else if (parried) {
				back(spot.add(0, 1.2, 0));
			}
		}
	}

	private @org.jspecify.annotations.Nullable RaidCreature mirror(Vec3 at) {
		return mirrors.stream().filter(m -> m.form() == 1 && flat(m.position(), at) <= MIRROR_REACH).findFirst().orElse(null);
	}

	@Override
	public void parried(ServerPlayer p) {
		parried |= staring;
	}

	/** Son propre regard lui revient. */
	private void back(Vec3 from) {
		returned++;
		light(from, look(), 0xFFF4D0, 3, 0.35);
		ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, SUN, 2.4F), look(), 3, 80);
		sound(SoundEvents.ELDER_GUARDIAN_HURT, 4, 0.5F);
		body.setHealth(Math.max(1, body.getHealth() - body.getMaxHealth() * 0.1F));
		body.floor(STARE_FLOORS[Math.min(3, returned)]);
		raid.tell(Component.translatable("raid.arcanum.warden.back", returned).withStyle(ChatFormatting.AQUA));
		stun(100);
	}

	/** Pour les tests : où se tenir pour renvoyer le regard. */
	public Vec3 safe() {
		for (RaidCreature m : mirrors) {
			if (m.form() == 1) {
				Vec3 in = MagmaRaid.center(raid).subtract(m.position()).normalize();
				return m.position().add(in.scale(1.6));
			}
		}
		return body.position().add(0, 0, Mth.floor(SandTemplePlan.STAGE / 2.0));
	}
}
