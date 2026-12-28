package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.arena.ArenaFalls;
import com.tsukanix.arcanum.arena.SkyIslesPlan;
import com.tsukanix.arcanum.arena.SkyIslesPlan.Isle;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Le Léviathan des nuées. D'abord il tourne autour des îles ; puis il les fait tomber une à une ; enfin le groupe monte sur son dos,
 * brise trois chaînes de sommeil et réveille Corvin Hale, qui dort sur sa tête.
 */
public final class LeviathanBrain extends RaidBrain {
	static final double SIZE = 3.6;
	private static final float SECOND = 0.68F;
	private static final float THIRD = 0.36F;
	/** Vie minimale sur le dos, selon le nombre de chaînes brisées. */
	private static final float[] CHAIN_FLOORS = { 0.24F, 0.12F, 0.04F, 0 };
	/** Une île tombe toutes les 40 s, après 8 s de tremblement. */
	private static final int FALL_EVERY = 20 * 40;
	private static final int SHAKE = 20 * 8;
	private static final int STORM = 0xBFE8FF;
	/** Demi-largeur du couloir de la plongée. */
	private static final double SPAN = 5;
	/** Essoufflé après une plongée : cinq secondes tout près de l'île, plus sensible. */
	private static final int WINDED = 100;
	private static final float OPEN = 1.6F;
	/** Essoufflé, il pose presque la tête sur l'île : son front est à portée d'une épée. */
	private static final double LOW = -0.4;

	private final List<RaidCreature> chains = new ArrayList<>();
	private final Set<UUID> struck = new HashSet<>();
	private int phase;
	private int attacks;
	private int fallen;
	private int clock;
	private double orbit;
	private Isle isle = SkyIslesPlan.ISLES.getFirst();
	/** Où il doit être pendant une attaque ; null : il tourne. */
	private Vec3 post;
	private float yaw;
	private int safe;
	private int openUntil;

	LeviathanBrain(RaidCreature body, Raid raid) {
		super(body, raid);
		body.setNoGravity(true);
		body.noPhysics = true;
		body.floor(SECOND);
		ArenaFalls falls = ArenaFalls.of(level);
		if (falls != null) {
			falls.restore(level, 1);
		}
		if (raid.reached() > 0) { // on était déjà monté sur son dos : on y retourne tout droit
			phase = 1;
			body.floor(THIRD);
			body.setHealth(body.getMaxHealth() * THIRD);
		}
	}

	@Override
	public int phase() {
		return phase;
	}

	/** Essoufflé, ou la gueule grande ouverte : c'est là qu'il faut frapper. */
	@Override
	public float taken(Vec3 from) {
		return phase < 2 && (age < openUntil || "suction".equals(current())) ? OPEN : 1;
	}

	/** Chaînes encore entières (tests). */
	public List<RaidCreature> chains() {
		return chains;
	}

	@Override
	protected void gone() {
		raid.refuge(null);
		ArenaFalls falls = ArenaFalls.of(level);
		if (falls != null && !body.isDeadOrDying()) { // vaincu : le groupe est encore sur son dos
			falls.restore(level, 1);
		}
	}

	/** Une chaîne de sommeil : elle attend d'être brisée. */
	private static final class Chain extends RaidBrain {
		Chain(RaidCreature body, Raid raid) {
			super(body, raid);
			body.setNoGravity(true);
		}

		@Override
		protected void always() {
			body.launch(Vec3.ZERO);
		}

		@Override
		protected void idle() {
		}
	}

	/** Un éclair, vu de loin. */
	static void lightning(ServerLevel level, Vec3 at) {
		Vec3 p = at.add(0, 12, 0);
		var random = level.getRandom();
		for (int i = 0; i < 6; i++) {
			Vec3 q = i == 5 ? at : new Vec3(at.x + random.nextDouble() * 3 - 1.5, at.y + 10 - i * 2, at.z + random.nextDouble() * 3 - 1.5);
			ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xE8FAFF, 1.7F), p, q, 0.45);
			p = q;
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, STORM, 1.6F), true, true, at.x, at.y + 0.4, at.z, 14, 0.8, 0.3, 0.8, 0.2);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1.4F, 1.1F);
	}

	// ------------------------------------------------------------------ voler

	private void fly(Vec3 to, double speed) {
		Vec3 v = to.subtract(body.position()).scale(0.16);
		body.launch(v.length() > speed ? v.normalize().scale(speed) : v);
	}

	private void circle() {
		orbit += 0.022;
		double r = isle.radius() + 9;
		Vec3 c = Vec3.atBottomCenterOf(isle.at());
		Vec3 to = c.add(Math.cos(orbit) * r, 1.5 + Math.sin(age * 0.04) * 2.5, Math.sin(orbit) * r);
		fly(to, 1.3);
		Vec3 v = body.getDeltaMovement();
		if (v.horizontalDistance() > 0.1) {
			face((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
		}
	}

	private ArenaFalls falls() {
		return ArenaFalls.of(level);
	}

	/** L'île où se tient un joueur au hasard. */
	private void pick() {
		ServerPlayer p = random();
		if (p == null) {
			return;
		}
		double near = Double.MAX_VALUE;
		for (int i = 0; i < SkyIslesPlan.ISLES.size(); i++) {
			Isle one = SkyIslesPlan.ISLES.get(i);
			double d = flat(p.position(), Vec3.atBottomCenterOf(one.at())) / one.radius();
			if (d < near && (falls() == null || !falls().gone(i))) {
				near = d;
				isle = one;
			}
		}
	}

	private Vec3 center() {
		return Vec3.atBottomCenterOf(isle.at());
	}

	// ------------------------------------------------------------------ à chaque tick

	@Override
	protected void always() {
		if (phase == 2) {
			body.launch(Vec3.ZERO);
			back();
			return;
		}
		if (post == null) {
			circle();
		} else {
			fly(post, 2.4);
		}
		if (age % 90 == 0) {
			sound(SoundEvents.PHANTOM_FLAP, 4, 0.3F);
		}
		if (phase == 0 && body.atFloor()) {
			phase = 1;
			clock = FALL_EVERY - SHAKE - 60;
			body.floor(THIRD);
			raid.tell(Component.translatable("raid.arcanum.leviathan.second").withStyle(ChatFormatting.YELLOW));
			sound(SoundEvents.ENDER_DRAGON_GROWL, 5, 0.5F);
		} else if (phase == 1) {
			if (age < 50 && raid.reached() > 0) {
				if (age == 20) {
					raid.tell(Component.translatable("raid.arcanum.leviathan.again").withStyle(ChatFormatting.AQUA));
				}
				return;
			}
			if (body.atFloor() && !"board".equals(current())) {
				start(new Move("board", 96, this::board));
			}
			collapse();
		}
	}

	/** Une île tremble, puis tombe ; il en reste toujours trois. */
	private void collapse() {
		if (falls() == null || fallen >= SkyIslesPlan.FALLING.size() || "board".equals(current()) || ++clock % FALL_EVERY != FALL_EVERY - SHAKE) {
			return;
		}
		int next = SkyIslesPlan.FALLING.get(fallen++);
		falls().shake(next, SHAKE);
		Isle one = SkyIslesPlan.ISLES.get(next);
		Danger.disc(level, Vec3.atBottomCenterOf(one.at()), one.radius(), SHAKE, body);
		raid.tell(Component.translatable("raid.arcanum.leviathan.shake", Component.translatable("raid.arcanum.leviathan.isle." + next)).withStyle(ChatFormatting.RED));
	}

	// ------------------------------------------------------------------ choisir

	@Override
	protected void idle() {
		if (nearest() == null || age < 60 || rest < (phase == 0 ? 50 : 34)) {
			return;
		}
		if (phase == 2) {
			start(switch (attacks++ % 5) {
				case 0 -> new Move("spine", 60, this::spine);
				case 1 -> new Move("gust", 56, this::gust);
				case 2 -> new Move("arbor", 78, this::ribs);
				case 3 -> new Move("dream", 82, true, this::dream);
				default -> new Move("swarm", 30, this::swarm);
			});
			return;
		}
		pick();
		start(switch (attacks++ % 5) {
			case 0 -> new Move("dive", 100 + WINDED, this::dive);
			case 1 -> new Move("hail", 76, this::hail);
			case 2 -> new Move("arbor", 78, this::arbor);
			case 3 -> new Move("suction", 100, true, this::suction);
			default -> new Move("tail", 76, this::tail);
		});
	}

	@Override
	protected void interrupted() {
		post = null;
		openUntil = age + WINDED;
		sound(SoundEvents.ENDER_DRAGON_HURT, 4, 0.6F);
	}

	private boolean hidden(ServerPlayer p, Vec3 from) {
		Vec3 chest = p.position().add(0, 1, 0);
		return level.clip(new ClipContext(chest, chest.add(from.normalize().scale(5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS;
	}

	// ------------------------------------------------------------------ autour des îles

	/** Il traverse l'île d'un bord à l'autre. */
	private void dive(int t) {
		Vec3 c = center();
		if (t == 0) {
			struck.clear();
			ServerPlayer p = random();
			Vec3 aim = p == null ? c : new Vec3(p.getX(), c.y, p.getZ());
			yaw = yawTo(aim);
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			c = flat(aim, c) < isle.radius() - 3 ? aim : c;
			post = c.subtract(dir.scale(isle.radius() + 26)).add(0, 2, 0);
			spot = c;
			body.gesture(RaidPose.SLASH_READY, 56);
			raid.tell(Component.translatable("raid.arcanum.leviathan.dive").withStyle(ChatFormatting.YELLOW));
			sound(SoundEvents.ENDER_DRAGON_GROWL, 5, 0.7F);
			Danger.lane(level, c.subtract(dir.scale(isle.radius())), isle.radius() * 2, SPAN * 2, yaw, 56, body);
		}
		Vec3 dir = Vec3.directionFromRotation(0, yaw);
		if (t < 96) {
			face(yaw);
		}
		if (t == 50) {
			body.gesture(RaidPose.SLASH, 40);
			sound(SoundEvents.PHANTOM_SWOOP, 5, 0.4F);
		}
		if (t >= 50 && t < 96) {
			post = body.position().add(dir.scale(40)).with(Direction.Axis.Y, spot.y + 0.6);
			for (ServerPlayer p : raid.standing()) {
				Vec3 rel = p.position().subtract(body.position());
				double along = rel.x * dir.x + rel.z * dir.z;
				double aside = Math.abs(rel.x * dir.z - rel.z * dir.x);
				if (Math.abs(along) < 5 && aside < SPAN && Math.abs(rel.y) < 5 && struck.add(p.getUUID()) && !hidden(p, dir.scale(-1))) {
					raid.hit(body, p, 13, dir.add(0, 0.2, 0), 1.3);
				}
			}
			level.sendParticles(ParticleTypes.CLOUD, true, true, body.getX(), body.getY() + 1, body.getZ(), 16, 4, 1, 4, 0.05);
		} else if (t == 96) { // il plane au bord de l'île, à bout de souffle
			post = center().add(dir.scale(isle.radius() + 6)).add(0, LOW, 0);
			openUntil = age + WINDED;
			body.gesture(RaidPose.STUNNED, WINDED);
			body.setGlowingTag(true);
			sound(SoundEvents.ENDER_DRAGON_HURT, 4, 0.5F);
			raid.tell(Component.translatable("raid.arcanum.leviathan.winded").withStyle(ChatFormatting.GREEN));
		} else if (t > 96 && t < 96 + WINDED) {
			face(yawTo(center()));
		} else if (t == 96 + WINDED) {
			body.setGlowingTag(false);
			post = null;
		}
	}

	private Vec3 spot = Vec3.ZERO;

	/** Gueule ouverte : un cône de grêle, trois rafales. */
	private void hail(int t) {
		Vec3 c = center();
		if (t == 0) {
			Vec3 away = body.position().subtract(c).multiply(1, 0, 1).normalize();
			post = c.add(away.scale(isle.radius() + 5)).add(0, 1.5, 0);
			spot = post;
		}
		if (t < 14) {
			face(yawTo(c));
		} else if (t == 14) {
			ServerPlayer p = nearest();
			yaw = p == null ? yawTo(c) : yawTo(p.position());
			face(yaw);
			body.gesture(RaidPose.AIM, 32);
			sound(SoundEvents.BREEZE_INHALE, 4, 0.5F);
			for (int i = -1; i <= 1; i++) {
				Danger.lane(level, new Vec3(body.getX(), c.y, body.getZ()), 38, 7, yaw + i * 13, 32, body);
			}
		} else if (t >= 46 && t < 72) {
			if (t == 46) {
				body.gesture(RaidPose.SHOOT, 26);
				sound(SoundEvents.BREEZE_SHOOT, 4, 0.5F);
			}
			Vec3 mouth = body.position().add(Vec3.directionFromRotation(0, yaw).scale(6)).add(0, 1.6, 0);
			for (int i = 0; i < 16; i++) {
				Vec3 d = Vec3.directionFromRotation(3, yaw + (body.getRandom().nextFloat() - 0.5F) * 36);
				ParticleShapes.moving(level, ParticleTypes.SNOWFLAKE, mouth, d, 1.5);
			}
			level.sendParticles(ParticleTypes.CLOUD, true, true, mouth.x, mouth.y, mouth.z, 8, 1, 0.6, 1, 0.3);
			if ((t - 46) % 10 == 0) {
				Vec3 from = new Vec3(body.getX(), c.y, body.getZ());
				for (ServerPlayer p : raid.standing()) {
					Vec3 rel = p.position().subtract(from);
					double angle = Math.abs(Mth.wrapDegrees(yawTo(p.position()) - yaw));
					if (rel.horizontalDistance() < 38 && angle < 17 + 60 / Math.max(3, rel.horizontalDistance()) && Math.abs(rel.y) < 6 && !hidden(p, body.position().subtract(p.position()))) {
						raid.hit(body, p, 5, rel, 0.5);
					}
				}
			}
		} else if (t == 74) {
			post = null;
		}
	}

	/** Un coup de queue sur tout le bord : au centre, on ne risque rien. */
	private void tail(int t) {
		Vec3 c = center();
		double edge = isle.radius() - 3;
		if (t == 0) {
			Vec3 away = body.position().subtract(c).multiply(1, 0, 1).normalize();
			post = c.add(away.scale(isle.radius() + 6)).add(0, 0.5, 0);
			body.gesture(RaidPose.SLAM_READY, 40);
			int n = (int) (edge * 1.1);
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n;
				Danger.disc(level, c.add(Math.cos(a) * edge, 0, Math.sin(a) * edge), 3.6, 40, body);
			}
			raid.tell(Component.translatable("raid.arcanum.leviathan.tail").withStyle(ChatFormatting.YELLOW));
		}
		face(yawTo(c) + 180);
		if (t == 40) {
			body.gesture(RaidPose.SLAM, 18);
			sound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.6F);
			for (int i = 0; i < 40; i++) {
				double a = Math.PI * 2 * i / 40;
				level.sendParticles(ParticleTypes.CLOUD, true, true, c.x + Math.cos(a) * edge, c.y + 0.5, c.z + Math.sin(a) * edge, 3, 0.8, 0.4, 0.8, 0.1);
			}
			for (ServerPlayer p : raid.standing()) {
				double d = flat(p.position(), c);
				if (d > edge - 3.6 && d < isle.radius() + 4 && Math.abs(p.getY() - c.y) < 4) {
					raid.hit(body, p, 11, c.subtract(p.position()), 0.9); // vers le centre : jamais dans le vide
				}
			}
		} else if (t == 60) {
			post = null;
		}
	}

	/** Il aspire l'air de toute l'île, puis referme la gueule. */
	private void suction(int t) {
		Vec3 c = center();
		if (t == 0) {
			Vec3 away = body.position().subtract(c).multiply(1, 0, 1).normalize();
			post = c.add(away.scale(isle.radius() + 3)).add(0, LOW, 0);
			raid.tell(Component.translatable("raid.arcanum.leviathan.suction").withStyle(ChatFormatting.YELLOW));
			body.gesture(RaidPose.CALL, 92);
		}
		face(yawTo(c));
		Vec3 mouth = body.position().add(0, 1.4, 0);
		if (t > 24 && t < 88) {
			if (t % 10 == 5) {
				sound(SoundEvents.BREEZE_INHALE, 4, 0.5F + t * 0.004F);
			}
			for (int i = 0; i < 10; i++) {
				double a = body.getRandom().nextDouble() * Math.PI * 2;
				Vec3 from = c.add(Math.cos(a) * isle.radius() * 0.8, 0.5 + body.getRandom().nextDouble() * 3, Math.sin(a) * isle.radius() * 0.8);
				ParticleShapes.moving(level, ParticleTypes.CLOUD, from, mouth.subtract(from).normalize(), 0.9);
			}
			if (t % 2 == 0) {
				for (ServerPlayer p : raid.standing()) {
					Vec3 way = mouth.subtract(p.position());
					if (way.horizontalDistance() < isle.radius() * 2 + 8 && Math.abs(way.y) < 14 && !hidden(p, way)) {
						Vec3 pull = way.multiply(1, 0, 1).normalize().scale(p.onGround() ? 0.17 : 0.1);
						Vec3 v = p.getDeltaMovement();
						p.setDeltaMovement(v.x * 0.5 + pull.x, v.y, v.z * 0.5 + pull.z);
						p.connection.send(new ClientboundSetEntityMotionPacket(p));
					}
				}
			}
		} else if (t == 88) {
			sound(SoundEvents.PHANTOM_BITE, 5, 0.3F);
			for (ServerPlayer p : raid.standing()) {
				if (flat(p.position(), body.position()) < 13 && Math.abs(p.getY() - c.y) < 8) {
					raid.hit(body, p, 14, c.subtract(p.position()), 1.2);
				}
			}
			post = null;
		}
	}

	/** Des lignes d'éclairs parallèles : se tenir entre elles. Deux fois, décalées. */
	private void arbor(int t) {
		Vec3 c = center();
		if (t == 0) {
			yaw = body.getRandom().nextInt(8) * 22.5F;
			body.gesture(RaidPose.CALL, 66);
		}
		lines(t, c, isle.radius(), isle.radius());
	}

	private void lines(int t, Vec3 c, double half, double length) {
		if (t != 0 && t != 36 && t != 28 && t != 64) {
			return;
		}
		double shift = t >= 36 ? 3.5 : 0;
		Vec3 dir = Vec3.directionFromRotation(0, yaw);
		Vec3 aside = new Vec3(-dir.z, 0, dir.x);
		for (double s = shift - Math.floor(half / 7) * 7; s <= half; s += 7) {
			Vec3 from = c.add(aside.scale(s)).subtract(dir.scale(length));
			if (t == 0 || t == 36) {
				Danger.lane(level, from, length * 2, 3, yaw, 28, body);
				continue;
			}
			for (double d = 2; d < length * 2; d += Math.max(5, length / 2)) {
				lightning(level, from.add(dir.scale(d)));
			}
			for (ServerPlayer p : raid.standing()) {
				Vec3 rel = p.position().subtract(from);
				double along = rel.x * dir.x + rel.z * dir.z;
				if (along > 0 && along < length * 2 && Math.abs(rel.x * dir.z - rel.z * dir.x) < 1.8 && Math.abs(rel.y) < 4) {
					raid.hit(body, p, 9, Vec3.ZERO, 0);
				}
			}
		}
	}

	// ------------------------------------------------------------------ monter à bord

	private void board(int t) {
		BlockPos tail = SkyIslesPlan.TAIL;
		if (t == 0) {
			body.untouchable(true);
			body.setGlowingTag(false);
			body.gesture(RaidPose.CALL, 60);
			post = Vec3.atBottomCenterOf(SkyIslesPlan.ISLES.getFirst().at()).add(0, 16, 0);
			raid.creatures().stream().filter(c -> c != body && !c.isDeadOrDying()).toList().forEach(RaidCreature::discard);
			raid.tell(Component.translatable("raid.arcanum.leviathan.third").withStyle(ChatFormatting.LIGHT_PURPLE));
			sound(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.4F);
			if (falls() != null) {
				falls().raise(level, SkyIslesPlan.BACK, false);
			}
		}
		if (t > 20 && t < 60) { // un tourbillon les soulève tous
			for (ServerPlayer p : raid.players()) {
				p.setDeltaMovement(0, 0.35, 0);
				p.resetFallDistance();
				p.connection.send(new ClientboundSetEntityMotionPacket(p));
				ParticleShapes.spiral(level, ParticleTypes.CLOUD, p.position(), 1.2, 3, 2, 10, t * 0.3);
			}
		} else if (t == 60) {
			raid.refuge(Vec3.atBottomCenterOf(tail));
			raid.breath(0.5F); // le tourbillon relève ceux qui sont à terre
			int n = 0;
			for (ServerPlayer p : raid.players()) {
				p.teleportTo(level, tail.getX() + 0.5 + (n % 3 - 1) * 3, tail.getY() + 0.2, tail.getZ() + 0.5 - n / 3 * 2, Set.of(), 180, 0, true);
				p.resetFallDistance();
				n++;
			}
			phase = 2;
			raid.reach(1);
			body.shape("corvin", 2.2);
			body.noPhysics = false;
			post = null;
			Vec3 head = Vec3.atBottomCenterOf(SkyIslesPlan.HEAD);
			body.snapTo(head.x, head.y, head.z, 0, 0);
			face(0);
			for (BlockPos b : SkyIslesPlan.CHAINS) {
				RaidCreature c = raid.spawn("sleep_chain", Vec3.atBottomCenterOf(b), 110, true, 1.7, Chain::new);
				if (c != null) {
					c.setGlowingTag(true);
					chains.add(c);
				}
			}
			if (falls() != null) {
				for (int i = 0; i < SkyIslesPlan.ISLES.size(); i++) {
					falls().drop(level, i);
				}
			}
		} else if (t == 90) {
			body.floor(CHAIN_FLOORS[0]);
			body.untouchable(false);
			raid.tell(Component.translatable("raid.arcanum.leviathan.chains").withStyle(ChatFormatting.YELLOW));
		}
	}

	// ------------------------------------------------------------------ sur son dos

	/** Le vent de la course, et les chaînes brisées. */
	private void back() {
		if (age % 2 == 0) {
			for (int i = 0; i < 7; i++) {
				double x = (body.getRandom().nextDouble() - 0.5) * 34;
				Vec3 at = new Vec3(x, SkyIslesPlan.BACK_Y - 3 + body.getRandom().nextDouble() * 12, -34 + body.getRandom().nextDouble() * 50);
				ParticleShapes.moving(level, ParticleTypes.CLOUD, at, new Vec3(0, 0, 1), 1.6);
			}
		}
		if ("board".equals(current())) {
			return;
		}
		if (chains.removeIf(c -> c.isDeadOrDying() || c.isRemoved())) {
			int broken = SkyIslesPlan.CHAINS.size() - chains.size();
			body.floor(CHAIN_FLOORS[broken]);
			sound(SoundEvents.ANVIL_LAND, 3, 1.5F);
			for (RaidCreature ray : rays()) { // la chaîne claque : les raies s'enfuient, le temps de souffler
				level.sendParticles(ParticleTypes.CLOUD, true, true, ray.getX(), ray.getY() + 0.4, ray.getZ(), 12, 0.6, 0.3, 0.6, 0.12);
				ray.discard();
			}
			if (chains.isEmpty()) {
				body.form(1);
				raid.tell(Component.translatable("raid.arcanum.leviathan.wake").withStyle(ChatFormatting.AQUA));
			}
		}
	}

	/** Deux bandes sur trois du dos, de la tête à la queue. */
	private void spine(int t) {
		double third = SkyIslesPlan.BACK_WIDTH * 2 / 3.0;
		Vec3 start = Vec3.atBottomCenterOf(SkyIslesPlan.HEAD);
		if (t == 0) {
			safe = body.getRandom().nextInt(3) - 1;
			body.gesture(RaidPose.AIM, 34);
			for (int i = -1; i <= 1; i++) {
				if (i != safe) {
					Danger.lane(level, start.add(i * third, 0, 0), 66, third, 0, 34, body);
				}
			}
			sound(SoundEvents.BREEZE_INHALE, 3, 0.6F);
		} else if (t == 34) {
			body.gesture(RaidPose.SHOOT, 14);
			sound(SoundEvents.BREEZE_SHOOT, 4, 0.6F);
			for (int i = -1; i <= 1; i++) {
				if (i != safe) {
					for (int z = 0; z < 66; z += 3) {
						level.sendParticles(ParticleTypes.SNOWFLAKE, true, true, start.x + i * third, start.y + 0.8, start.z + z, 6, 1.6, 0.6, 1.2, 0.1);
					}
				}
			}
			for (ServerPlayer p : raid.standing()) {
				double x = p.getX() - start.x;
				int lane = x < -third / 2 ? -1 : x > third / 2 ? 1 : 0;
				if (lane != safe && p.getY() - start.y < 3) {
					raid.hit(body, p, 10, new Vec3(0, 0, 1), 0.5);
				}
			}
		}
	}

	/** Le vent de côté : s'abriter derrière une épine, ou être poussé vers le bord. */
	private void gust(int t) {
		if (t == 0) {
			safe = body.getRandom().nextBoolean() ? 1 : -1;
			body.gesture(RaidPose.SLASH_READY, 38);
			raid.tell(Component.translatable(safe > 0 ? "raid.arcanum.leviathan.gust.east" : "raid.arcanum.leviathan.gust.west").withStyle(ChatFormatting.YELLOW));
			sound(SoundEvents.ELYTRA_FLYING, 2, 0.8F);
		}
		Vec3 dir = new Vec3(safe, 0, 0);
		if (t < 52) {
			for (int i = 0; i < (t < 38 ? 4 : 16); i++) {
				Vec3 at = new Vec3(-safe * 12, SkyIslesPlan.BACK_Y + 0.4 + body.getRandom().nextDouble() * 2.4, SkyIslesPlan.HEAD.getZ() + body.getRandom().nextDouble() * 64);
				ParticleShapes.moving(level, t < 38 ? ParticleTypes.SMALL_GUST : ParticleTypes.CLOUD, at, dir, t < 38 ? 0.5 : 1.8);
			}
		}
		if (t == 38) {
			body.gesture(RaidPose.SLASH, 14);
			sound(SoundEvents.WIND_CHARGE_BURST.value(), 4, 0.5F);
			for (ServerPlayer p : raid.standing()) {
				if (!hidden(p, dir.scale(-1))) {
					raid.hit(body, p, 5, dir, 1.1);
				}
			}
		}
	}

	private void ribs(int t) {
		if (t == 0) {
			yaw = 90;
			body.gesture(RaidPose.CALL, 66);
		}
		lines(t, new Vec3(0.5, SkyIslesPlan.BACK_Y, 0.5), 32, SkyIslesPlan.BACK_WIDTH + 1);
	}

	/** Corvin rêve : si personne ne coupe sa berceuse, tout le monde s'engourdit et il se soigne un peu. */
	private void dream(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 78);
			raid.tell(Component.translatable("raid.arcanum.leviathan.dream").withStyle(ChatFormatting.YELLOW));
		}
		if (t < 76 && t % 6 == 0) {
			sound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 3, 1.2F - t * 0.007F);
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xC8B4FF, 2), body.position().add(0, 1.5, 0), new Vec3(0, 1, 0), 2 + t % 24 * 0.3, 26, t * 0.05);
		} else if (t == 76) {
			for (ServerPlayer p : raid.standing()) {
				if (raid.hit(body, p, 6, Vec3.ZERO, 0)) {
					p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2, false, false));
				}
			}
			if (!body.atFloor()) { // au palier, seules les chaînes comptent : il ne reprend plus de vie
				body.setHealth(Math.min(body.getMaxHealth() * THIRD, body.getHealth() + body.getMaxHealth() * 0.03F));
			}
		}
	}

	private List<RaidCreature> rays() {
		return raid.creatures().stream().filter(c -> c.model().equals("cloud_ray") && !c.isDeadOrDying()).toList();
	}

	/** Il rappelle des raies, jamais plus d'une par joueur et une de plus : les vagues ne s'ajoutent pas. */
	private void swarm(int t) {
		if (t == 0) {
			body.gesture(RaidPose.AIM, 20);
			for (int i = rays().size(); i < 1 + raid.players().size(); i++) {
				boolean storm = i % 3 == 2;
				RaidCreature c = raid.spawn("cloud_ray", new Vec3((i % 2 * 2 - 1) * 16, SkyIslesPlan.BACK_Y + 5, -10 + i * 4), 30, false, 1.3, (b, r) -> new RayBrain(b, r, storm));
				if (c != null) {
					c.form(storm ? 1 : 0);
				}
			}
		}
	}
}
