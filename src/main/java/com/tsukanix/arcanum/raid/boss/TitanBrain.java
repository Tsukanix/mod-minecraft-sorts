package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.tsukanix.arcanum.arena.ArenaFalls;
import com.tsukanix.arcanum.arena.BridgePlan;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Brume Oster, le Titan enchaîné. Ses mains s'abattent : en clouer une ouvre le chemin de son bras. Là-haut, trois sceaux à briser. Puis elle
 * soulève le pont, qui penche ; enfin les deux dernières chaînes doivent céder presque ensemble. Elle ne meurt pas : elle s'assoit.
 */
public final class TitanBrain extends RaidBrain {
	static final double SIZE = 4;
	private static final int GLOW = 0xFF9A4A;
	private static final float[] FLOORS = { 0.76F, 0.40F, 0.12F, 0.1F };
	private static final float SEAL = 0.12F;
	/** Écart permis entre les deux dernières chaînes. */
	private static final int TOGETHER = 160;
	/** Le même écart à deux ou trois. Seul, une chaîne coupée reste coupée. */
	private static final int TOGETHER_FEW = 300;

	private final RaidCreature[] hands = new RaidCreature[2];
	private final List<RaidCreature> seals = new ArrayList<>();
	private final RaidCreature[] chains = new RaidCreature[2];
	private int phase;
	private int broken;
	private int attacks;
	private int alone;
	private int side;
	private float yaw;
	private Vec3 spot = Vec3.ZERO;

	TitanBrain(RaidCreature body, Raid raid) {
		super(body, raid);
		body.floor(FLOORS[0]);
		body.setNoGravity(true);
	}

	@Override
	public int phase() {
		return phase;
	}

	/** Sceaux brisés (tests). */
	public int broken() {
		return broken;
	}

	@Override
	protected void gone() {
		ArenaFalls falls = ArenaFalls.of(level);
		if (falls != null) {
			falls.drop(level, 0);
		}
	}

	/** Une main, un sceau ou une chaîne : tient sa place, et ne craint les coups que quand {@code open}. */
	private final class Part extends RaidBrain {
		private Vec3 place;
		private boolean open;

		Part(RaidCreature body, Raid raid, boolean open) {
			super(body, raid);
			this.place = body.position();
			this.open = open;
			body.setNoGravity(true);
		}

		@Override
		public float taken(Vec3 from) {
			return open ? 1 : 0;
		}

		@Override
		protected boolean exposed() {
			return open;
		}

		/** Elle sent un coup d'arme jusque dans sa voix : là où sa tête est trop haute, sa main ou un sceau suffit. */
		@Override
		protected void blow(Entity by, boolean weak) {
			if (open) {
				TitanBrain.this.body.hinder(by, 1);
			}
		}

		@Override
		protected void struck(Element element) {
			if (open && (element == Element.FORCE || element == Element.STORM)) {
				TitanBrain.this.body.hinder(null, 1);
			}
		}

		@Override
		protected void always() {
			Vec3 way = place.subtract(body.position());
			body.launch(way.length() > 2.2 ? way.normalize().scale(2.2) : way);
		}

		@Override
		protected void idle() {
		}
	}

	private static @Nullable Part part(@Nullable RaidCreature c) {
		return c != null && c.brain() instanceof Part p ? p : null;
	}

	private static Vec3 rest(int i) {
		return new Vec3(i == 0 ? -21 : 21, BridgePlan.FLOOR + 3, -26);
	}

	// ------------------------------------------------------------------ à chaque tick

	@Override
	protected void always() {
		Vec3 home = Vec3.atBottomCenterOf(phase < 2 ? BridgePlan.HEAD : BridgePlan.LEAN);
		Vec3 way = home.subtract(body.position());
		body.launch(way.length() > 0.4 ? way.normalize().scale(0.4) : way);
		face(0);
		if (hands[0] == null) {
			for (int i = 0; i < 2; i++) {
				hands[i] = raid.spawn("titan_hand", rest(i), 260, true, 3, (b, r) -> new Part(b, r, false));
				hands[i].floor(0.02F);
			}
		}
		if (phase == 0) {
			for (int i = 0; i < 2; i++) {
				if (hands[i].atFloor()) {
					pinned(i);
					return;
				}
			}
		} else if (phase == 1) {
			seals();
		} else if (phase == 2) {
			if (body.atFloor()) {
				last();
			}
		} else {
			chains();
		}
	}

	/** Les mains et la tête sont le même corps : ses coups reçus là comptent pour elle. */
	@Override
	public float taken(Vec3 from) {
		return phase < 2 ? 0.35F : phase == 2 ? 1 : 0;
	}

	private void lower(float part) {
		body.floor(0);
		body.setHealth(Math.max(1, Math.min(body.getHealth(), body.getMaxHealth() * part)));
	}

	private void pinned(int i) {
		phase = 1;
		lower(FLOORS[0]);
		body.floor(FLOORS[1]);
		hands[i].untouchable(true);
		hands[i].form(1);
		ArenaFalls falls = ArenaFalls.of(level);
		if (falls != null) {
			falls.raise(level, 0, false);
		}
		for (int k = 1; k < BridgePlan.CLIMB.size(); k++) {
			RaidCreature s = raid.spawn("body_seal", Vec3.atBottomCenterOf(BridgePlan.CLIMB.get(k)), 300, true, 1.6, (b, r) -> new Part(b, r, false));
			if (s != null) {
				seals.add(s);
			}
		}
		raid.tell(Component.translatable("raid.arcanum.titan.climb").withStyle(ChatFormatting.LIGHT_PURPLE));
		sound(SoundEvents.WARDEN_ROAR, 4, 0.5F);
		stun(60);
	}

	private void seals() {
		for (int i = 0; i < seals.size(); i++) {
			Part p = part(seals.get(i));
			boolean now = i == broken;
			if (p != null && p.open != now) {
				p.open = now;
				seals.get(i).form(now ? 1 : 0);
			}
		}
		if (broken < seals.size() && seals.get(broken).isDeadOrDying()) {
			broken++;
			lower(FLOORS[0] - SEAL * broken);
			body.floor(broken < 3 ? FLOORS[1] : 0);
			sound(SoundEvents.WARDEN_HURT, 4, 0.5F);
			raid.tell(Component.translatable("raid.arcanum.titan.seal", broken).withStyle(ChatFormatting.AQUA));
			if (broken == 3) {
				tilt();
			}
		} else if (broken < seals.size() && age % 10 == 0) {
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, GLOW, 1.8F), seals.get(broken).position().add(0, 0.3, 0), new Vec3(0, 1, 0), 3, 24, age * 0.03);
		}
	}

	/** Tout le monde revient sur le pont avant que le bras se retire. */
	private void tilt() {
		phase = 2;
		body.floor(FLOORS[2]);
		body.form(1);
		for (int i = 0; i < 2; i++) { // la main clouée se retire aussi : elle cachait le visage
			Part hand = part(hands[i]);
			if (hand != null) {
				hand.open = false;
				hand.place = rest(i);
				hands[i].setGlowingTag(false);
			}
		}
		Vec3 c = MagmaRaid.center(raid);
		int i = 0;
		for (ServerPlayer p : raid.players()) {
			if (p.getY() > BridgePlan.FLOOR + 2 || p.getZ() < -BridgePlan.STAGE) {
				double a = i++ * Math.PI / 4;
				p.teleportTo(c.x + Math.cos(a) * 5, c.y, c.z + 4 + Math.sin(a) * 4);
				p.fallDistance = 0;
			}
		}
		later(20, () -> {
			ArenaFalls falls = ArenaFalls.of(level);
			if (falls != null) {
				falls.drop(level, 0);
			}
		});
		raid.tell(Component.translatable("raid.arcanum.titan.tilt").withStyle(ChatFormatting.YELLOW));
	}

	private void last() {
		phase = 3;
		body.untouchable(true);
		raid.tell((raid.players().size() == 1 ? Component.translatable("raid.arcanum.titan.chains.alone")
			: Component.translatable("raid.arcanum.titan.chains", together() / 20)).withStyle(ChatFormatting.LIGHT_PURPLE));
		start(new Move("bow", 40, t -> {
			if (t == 0) {
				body.gesture(RaidPose.STUNNED, 40);
			}
		}));
	}

	private int together() {
		return raid.players().size() < 4 ? TOGETHER_FEW : TOGETHER;
	}

	/** Les deux chaînes : si l'une cède seule trop longtemps, elle se reforme. */
	private void chains() {
		int cut = 0;
		for (int i = 0; i < 2; i++) {
			if (chains[i] == null) {
				chains[i] = raid.spawn("last_chain", Vec3.atBottomCenterOf(BridgePlan.CHAINS.get(i)), 220, true, 1.8, (b, r) -> new Part(b, r, true));
				chains[i].floor(0.02F);
				chains[i].setGlowingTag(true);
			}
			boolean now = chains[i].atFloor();
			chains[i].form(now ? 1 : 0);
			cut += now ? 1 : 0;
		}
		if (cut == 1 && raid.players().size() > 1 && ++alone > together()) {
			alone = 0;
			for (RaidCreature c : chains) {
				c.setHealth(c.getMaxHealth());
			}
			raid.tell(Component.translatable("raid.arcanum.titan.again").withStyle(ChatFormatting.RED));
			sound(SoundEvents.ANVIL_LAND, 4, 0.5F);
		} else if (cut == 2) {
			for (RaidCreature c : chains) {
				c.discard();
			}
			for (RaidCreature h : hands) {
				h.discard();
			}
			sound(SoundEvents.ANVIL_DESTROY, 4, 0.5F);
			body.untouchable(false);
			body.kill(level); // elle s'assoit
		} else if (cut == 0) {
			alone = 0;
		}
	}

	// ------------------------------------------------------------------ choisir

	@Override
	protected void idle() {
		if (nearest() == null || age < 50 || rest < (phase == 0 ? 22 : 34)) {
			return;
		}
		int n = attacks++ % 5;
		if (phase == 0) {
			start(n % 5 == 3 ? new Move("sweep", 60, this::sweep) : n == 4 ? new Move("cry", 74, true, this::cry) : new Move("slam", 168, this::slam));
		} else if (phase == 1) {
			start(n % 3 == 0 ? new Move("quake", 48, this::quake) : n % 3 == 1 ? new Move("whip", 44, this::whip) : new Move("cry", 74, true, this::cry));
		} else {
			start(n % 3 == 0 ? new Move("lean", 130, this::lean) : n % 3 == 1 ? new Move("whip", 44, this::whip) : phase == 3 ? new Move("whip", 44, this::whip) : new Move("cry", 74, true, this::cry));
		}
	}

	// ------------------------------------------------------------------ attaques

	/** L'ombre d'une main, puis la main : elle reste au sol six secondes, c'est là qu'il faut la clouer. */
	private void slam(int t) {
		Part hand = part(hands[side]);
		if (t == 0) {
			side = 1 - side;
			ServerPlayer p = random();
			Vec3 at = p == null ? MagmaRaid.center(raid) : p.position();
			double r = Math.min(BridgePlan.STAGE - 4, Math.hypot(at.x, at.z));
			double a = Math.atan2(at.z, at.x);
			spot = new Vec3(Math.cos(a) * r + 0.5, BridgePlan.FLOOR, Math.sin(a) * r + 0.5);
			body.gesture(RaidPose.SLAM_READY, 40);
			dangerDisc(spot, 5, 40);
			sound(SoundEvents.WARDEN_ANGRY, 3, 0.5F);
			hand = part(hands[side]);
		}
		if (hand == null) {
			return;
		}
		if (t < 34) {
			hand.place = spot.add(0, 13, 0);
		} else if (t == 34) {
			hand.place = spot;
		} else if (t == 40) {
			body.gesture(RaidPose.SLAM, 14);
			hitDisc(spot, 5, 15, 1, false);
			TitanRaid.stones(level, spot, 90, 3);
			level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, 0.5F);
			hand.open = true;
			hands[side].setGlowingTag(true);
		} else if (t == 160) {
			hand.open = false;
			hands[side].setGlowingTag(false);
			hand.place = rest(side);
		}
	}

	/** Le bras balaie la place d'un bord à l'autre : sauter quand il passe. */
	private void sweep(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLASH_READY, 36);
			raid.tell(Component.translatable("raid.arcanum.titan.sweep").withStyle(ChatFormatting.YELLOW));
			sound(SoundEvents.WARDEN_ANGRY, 3, 0.7F);
			for (int k = -1; k <= 1; k++) {
				Danger.lane(level, new Vec3(-BridgePlan.STAGE, BridgePlan.FLOOR, k * 11), BridgePlan.STAGE * 2, 10, -90, 36, body);
			}
		}
		Part hand = part(hands[1]);
		if (hand == null) {
			return;
		}
		if (t >= 26 && t < 36) {
			hand.place = new Vec3(BridgePlan.STAGE + 2, BridgePlan.FLOOR, 0);
		} else if (t >= 36 && t <= 56) {
			if (t == 36) {
				body.gesture(RaidPose.SLASH, 20);
			}
			double x = BridgePlan.STAGE + 2 - (t - 36) * 2.1;
			hand.place = new Vec3(x, BridgePlan.FLOOR, 0);
			TitanRaid.stones(level, new Vec3(x, BridgePlan.FLOOR, 0), 12, 5);
			for (ServerPlayer p : raid.standing()) {
				if (Math.abs(p.getX() - x) < 1.2 && p.getY() < BridgePlan.FLOOR + 0.7) {
					raid.hit(body, p, 10, new Vec3(-1, 0, 0), 0.6);
				}
			}
		} else if (t > 56) {
			hand.place = rest(1);
		}
	}

	/** Pendant l'escalade : s'accroupir pour tenir. */
	private void quake(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SHIFT, 30);
			raid.tell(Component.translatable("raid.arcanum.titan.quake").withStyle(ChatFormatting.YELLOW));
			sound(SoundEvents.WARDEN_HEARTBEAT, 4, 0.6F);
		} else if (t == 30) {
			sound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.4F);
			for (ServerPlayer p : raid.standing()) {
				TitanRaid.stones(level, p.position(), 14, 1);
				if (!p.isShiftKeyDown() && p.onGround()) {
					double a = body.getRandom().nextDouble() * Math.PI * 2;
					raid.hit(body, p, 5, new Vec3(Math.cos(a), 0, Math.sin(a)), 1.1);
				}
			}
		}
	}

	private void whip(int t) {
		if (t == 0) {
			ServerPlayer p = random();
			spot = p == null ? MagmaRaid.center(raid) : p.position();
			yaw = body.getRandom().nextInt(8) * 45;
			spot = spot.subtract(Vec3.directionFromRotation(0, yaw).scale(9));
			Danger.lane(level, spot, 18, 2.4, yaw, 24, body);
			sound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 4, 0.6F);
		} else if (t == 24) {
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, GLOW, 1.8F), spot.add(0, 0.9, 0), spot.add(dir.scale(18)).add(0, 0.9, 0), 0.4);
			level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 3, 0.6F);
			for (ServerPlayer p : raid.standing()) {
				Vec3 rel = p.position().subtract(spot);
				double along = rel.x * dir.x + rel.z * dir.z;
				if (along > 0 && along < 18 && Math.abs(rel.x * dir.z - rel.z * dir.x) < 1.5 && Math.abs(rel.y) < 4) {
					raid.hit(body, p, 10, dir, 0.3);
				}
			}
		}
	}

	private void cry(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 66);
			raid.tell(Component.translatable("raid.arcanum.titan.cry").withStyle(ChatFormatting.YELLOW));
		}
		if (t < 60 && t % 10 == 0) {
			sound(SoundEvents.WARDEN_AGITATED, 4, 0.5F + t * 0.006F);
			ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.GLOW, GLOW, 2), body.position().add(0, 5, 0), 5 - t * 0.06, 40);
		} else if (t == 60) {
			sound(SoundEvents.WARDEN_SONIC_BOOM, 4, 0.5F);
			raid.standing().forEach(p -> raid.hit(body, p, 9, new Vec3(0, 0, 1), 1));
		}
	}

	/** Un coup sur un sceau arrête aussi le cri. */
	@Override
	protected void interrupted() {
		sound(SoundEvents.WARDEN_HURT, 4, 0.6F);
	}

	/** Le pont penche d'un côté, puis de l'autre : marcher à contre-pente, ou s'accroupir. */
	private void lean(int t) {
		int way = t < 65 ? 1 : -1;
		if (t == 0) {
			side = body.getRandom().nextBoolean() ? 1 : 0;
			body.gesture(RaidPose.SLAM_READY, 125);
			raid.tell(Component.translatable("raid.arcanum.titan.lean").withStyle(ChatFormatting.YELLOW));
		}
		double dir = (side == 1 ? 1 : -1) * way;
		if (t % 65 == 0) {
			sound(SoundEvents.WARDEN_ROAR, 3, 0.6F);
		}
		if (t % 3 == 0) {
			for (int k = 0; k < 5; k++) {
				double x = (body.getRandom().nextDouble() - 0.5) * 34;
				Vec3 a = new Vec3(x, BridgePlan.FLOOR + 0.2, -dir * 8);
				ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xD9CDB8, 1), a, a.add(0, 0, dir * 6), 1);
			}
		}
		if (t % 65 < 20) {
			return; // le temps de voir de quel côté
		}
		for (ServerPlayer p : raid.standing()) {
			if (p.onGround() && !p.isShiftKeyDown()) {
				Vec3 v = p.getDeltaMovement();
				p.setDeltaMovement(v.x, v.y, Math.clamp(v.z + dir * 0.07, -0.45, 0.45));
				p.connection.send(new ClientboundSetEntityMotionPacket(p));
			}
		}
	}
}
