package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.arena.BattlefieldPlan;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Le Général des cendres. Il commande derrière ses porte-bannières, puis descend se battre. Un sort ultime, ou une lueur au sol, lui rend un
 * souvenir et l'affaiblit ; il en faut quatre. À la fin il ouvre un trou noir : on l'arrête en restant près de lui sans le frapper.
 */
public final class GeneralBrain extends RaidBrain {
	static final double SIZE = 1.9;
	private static final int EMBER = 0xFF7A3A;
	private static final int MEMORY = 0xBFE8FF;
	private static final float[] FLOORS = { 0.78F, 0.52F, 0.12F, 0.1F };
	private static final int MEMORIES = 4;
	private static final int WEAK = 20 * 8;
	/** Le temps passé près de lui, sans le frapper, pour finir. */
	private static final int CALM = 20 * 8;
	private static final double NEAR = 7;

	private final List<RaidCreature> bearers = new ArrayList<>();
	private final List<List<RaidCreature>> squads = new ArrayList<>();
	private final List<Vec3> glows = new ArrayList<>();
	private int phase;
	private int attacks;
	private int callAt;
	private int weakUntil;
	private int memories;
	private int glowAt;
	private int calm;
	private int hitAt = -100;
	private int horizons;
	private float yaw;

	GeneralBrain(RaidCreature body, Raid raid) {
		super(body, raid);
		body.floor(FLOORS[0]);
		raid.listener = this::heard;
	}

	@Override
	public int phase() {
		return phase;
	}

	/** Souvenirs rendus, et lueurs au sol (tests). */
	public int memories() {
		return memories;
	}

	/** Lueurs à atteindre pendant l'horizon noir (copie). */
	public List<Vec3> glows() {
		return List.copyOf(glows);
	}

	/** Bannières encore debout dans son armée (tests). */
	public long bearers() {
		return bearers.stream().filter(c -> !c.isDeadOrDying() && !c.isRemoved()).count();
	}

	@Override
	protected void gone() {
		raid.listener = null;
	}

	private void heard(ServerPlayer p, Spell spell) {
		if (phase == 2 && SpellTiers.of(spell) == 4 && age >= weakUntil) {
			remember();
		}
	}

	@Override
	public float taken(Vec3 from) {
		hitAt = age;
		return switch (phase) {
			case 0 -> bearers() > 0 ? 0.08F : 1.3F;
			case 1 -> 1;
			case 2 -> memories >= MEMORIES || age < weakUntil ? 1.3F : 0.15F; // les quatre souvenirs rendus, il ne se protège plus
			default -> 0;
		};
	}

	/** Le point faible dit quand frapper : jamais pendant que son armée ou l'oubli le protège. */
	@Override
	protected boolean exposed() {
		return switch (phase) {
			case 0 -> bearers() == 0;
			case 1 -> true;
			case 2 -> memories >= MEMORIES || age < weakUntil;
			default -> false;
		};
	}

	private void remember() {
		memories++;
		weakUntil = age + WEAK;
		glows.clear();
		glowAt = age + WEAK + 60;
		body.floor(memories >= MEMORIES ? FLOORS[2] : FLOORS[1] - (FLOORS[1] - FLOORS[2]) * memories / MEMORIES);
		raid.tell(Component.translatable("raid.arcanum.general.memory." + memories).withStyle(ChatFormatting.AQUA));
		ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.GLOW, MEMORY, 2.6F), body.position().add(0, 2, 0), 4, 110);
		sound(SoundEvents.AMETHYST_BLOCK_CHIME, 4, 0.6F + memories * 0.15F);
		stun(WEAK);
	}

	// ------------------------------------------------------------------ à chaque tick

	@Override
	protected void always() {
		if (phase == 0) {
			army();
		} else if (phase == 2) {
			memoriesTick();
		} else if (phase == 3) {
			end3();
		}
		if (body.atFloor() && phase < 3 && (phase != 2 || memories >= MEMORIES)) {
			phase++;
			body.floor(FLOORS[phase]);
			body.form(phase);
			raid.tell(Component.translatable("raid.arcanum.general.phase." + phase).withStyle(ChatFormatting.LIGHT_PURPLE));
			sound(SoundEvents.WITHER_SPAWN, 2, 0.7F);
			glowAt = age + 80;
			if (phase == 1) {
				squads.forEach(q -> q.forEach(c -> c.kill(level)));
				bearers.forEach(c -> c.kill(level));
			}
			stun(50);
		}
	}

	/** Deux porte-bannières et leurs soldats ; une bannière qui tombe emporte sa troupe. */
	private void army() {
		for (int i = 0; i < bearers.size(); i++) {
			if (bearers.get(i).isDeadOrDying()) {
				squads.get(i).stream().filter(c -> !c.isDeadOrDying()).forEach(c -> c.kill(level));
			}
		}
		if (bearers() == 0) {
			if (callAt == 0) {
				callAt = age + (bearers.isEmpty() ? 30 : 20 * 25); // vingt-cinq secondes sans protection
				if (!bearers.isEmpty()) {
					GeneralRaid.order(raid, "bare");
				}
			} else if (age >= callAt) {
				callAt = 0;
				bearers.clear();
				squads.clear();
				call(2);
			}
		}
	}

	private void call(int n) {
		sound(SoundEvents.WITHER_SKELETON_AMBIENT, 4, 0.5F);
		int each = Math.min(12, 3 + raid.players().size());
		for (int i = 0; i < n; i++) {
			Vec3 at = body.position().add(i % 2 == 0 ? -9 : 9, 0, 4);
			RaidCreature b = SiegeRaid.soldier(raid, "banner_bearer", at, StatueBrain.SPEAR);
			if (b == null) {
				return;
			}
			b.setGlowingTag(true);
			List<RaidCreature> squad = new ArrayList<>();
			for (int k = 0; k < each; k++) {
				RaidCreature c = SiegeRaid.soldier(raid, "ash_soldier", at.add((k % 4 - 1.5) * 1.5, 0, 2 + k / 4 * 1.5), k % 4 == 3 ? StatueBrain.BOW : k % 2 == 0 ? StatueBrain.SWORD : StatueBrain.SPEAR);
				if (c != null) {
					squad.add(c);
				}
			}
			bearers.add(b);
			squads.add(squad);
		}
	}

	/** Des lueurs au sol font le même effet qu'un ultime : personne n'est bloqué sans sort de tier 4. */
	private void memoriesTick() {
		if (age < weakUntil || memories >= MEMORIES) {
			return;
		}
		if (glows.isEmpty() && age >= glowAt) {
			double a = body.getRandom().nextDouble() * Math.PI * 2;
			for (int i = 0; i < 3; i++) {
				double b = a + i * Math.PI * 2 / 3;
				glows.add(MagmaRaid.center(raid).add(Math.cos(b) * 15, 0, Math.sin(b) * 15));
			}
			GeneralRaid.order(raid, "glows");
		}
		for (Vec3 g : glows) {
			if (age % 5 == 0) {
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, MEMORY, 2), g.add(0, 0.3, 0), new Vec3(0, 1, 0), 1.6, 16, age * 0.05);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, MEMORY, 2), true, true, g.x, g.y + 2, g.z, 6, 0.2, 1.4, 0.2, 0);
			}
			if (raid.standing().stream().anyMatch(p -> p.position().distanceTo(g) < 2)) {
				remember();
				return;
			}
		}
	}

	/** La fin : rester près de lui, sans le frapper. */
	private void end3() {
		if (horizons == 0 || "horizon".equals(current())) {
			return;
		}
		boolean near = raid.standing().stream().anyMatch(p -> flat(p.position(), body.position()) < NEAR);
		boolean peace = age - hitAt > 20;
		calm = near && peace ? calm + 1 : Math.max(0, calm - (peace ? 1 : 3));
		if (age % 6 == 0) {
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, peace ? MEMORY : EMBER, 2), body.position().add(0, 0.3, 0), new Vec3(0, 1, 0), NEAR, 40, age * 0.02);
			int lit = calm * 13 / CALM;
			for (int i = 0; i < lit; i++) { // les grands rêves, un à un
				double a = i * Math.PI * 2 / 13;
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, MEMORY, 3), true, true, body.getX() + Math.cos(a) * 3, body.getY() + 3.4, body.getZ() + Math.sin(a) * 3, 1, 0, 0, 0, 0);
			}
		}
		if (calm > 0 && calm % (CALM / 13) == 0 && peace && near) {
			sound(SoundEvents.AMETHYST_BLOCK_CHIME, 3, 0.6F + calm * 1.0F / CALM);
		}
		if (calm >= CALM) {
			body.floor(0);
			body.kill(level); // elle retire son casque
		}
	}

	// ------------------------------------------------------------------ choisir

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null || age < 50) {
			return;
		}
		double d = flat(target.position(), body.position());
		if (phase == 0) {
			face(yawTo(target.position()));
		} else if (phase < 3 && d > 4) {
			walk(target.position(), 0.95);
		} else if (phase == 3) {
			Vec3 c = MagmaRaid.center(raid);
			if (flat(c, body.position()) > 1.5) {
				walk(c, 1);
				if (rest < 100) {
					return;
				}
			}
		} else {
			face(yawTo(target.position()));
		}
		if (rest < (phase == 0 ? 50 : phase == 3 ? 40 : 18)) {
			return;
		}
		int n = attacks++;
		if (phase == 0) {
			start(n % 2 == 0 ? new Move("charge", 66, this::charge) : new Move("embers", 60, this::embers));
		} else if (phase == 3) {
			start(horizons == 0 || n % 4 == 0 ? new Move("horizon", 150, this::horizon) : new Move("embers", 60, this::embers));
		} else {
			start(switch (n % 5) {
				case 0, 2 -> new Move("cleave", 42, this::cleave);
				case 1 -> new Move("embers", 60, this::embers);
				case 3 -> new Move("charge", 66, this::charge);
				default -> new Move("relief", 84, true, this::relief);
			});
		}
	}

	// ------------------------------------------------------------------ attaques

	/** Un cor, un couloir, puis une ligne de cavaliers de cendre qui le traverse. */
	private void charge(int t) {
		if (t == 0) {
			ServerPlayer p = random();
			yaw = p == null ? body.getYRot() : yawTo(p.position());
			face(yaw);
			body.gesture(RaidPose.AIM, 48);
			dangerLane(yaw, 44, 6, 50);
			sound(SoundEvents.RAVAGER_ROAR, 4, 0.6F);
			GeneralRaid.order(raid, "charge");
		} else if (t >= 50 && t < 62) {
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			double far = (t - 50) * 4;
			for (int k = -2; k <= 2; k++) {
				Vec3 q = body.position().add(dir.scale(far)).add(-dir.z * k * 1.3, 1, dir.x * k * 1.3);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0x6A625C, 4), true, true, q.x, q.y, q.z, 8, 0.4, 0.8, 0.4, 0.02);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EMBER, 2), true, true, q.x, q.y + 0.6, q.z, 2, 0.3, 0.4, 0.3, 0);
			}
			if (t == 50) {
				sound(SoundEvents.RAVAGER_STEP, 4, 0.5F);
			}
			for (ServerPlayer p : raid.standing()) {
				Vec3 rel = p.position().subtract(body.position());
				double along = rel.x * dir.x + rel.z * dir.z;
				if (Math.abs(along - far) < 2.5 && Math.abs(rel.x * dir.z - rel.z * dir.x) < 3.2 && Math.abs(rel.y) < 3) {
					raid.hit(body, p, 12, dir, 1.2);
				}
			}
		}
	}

	/** Un demi-cercle devant lui : passer dans son dos, ou parer. */
	private void cleave(int t) {
		if (t == 0) {
			ServerPlayer p = nearest();
			yaw = p == null ? body.getYRot() : yawTo(p.position());
			face(yaw);
			body.gesture(RaidPose.SLASH_READY, 24);
			for (int k = -2; k <= 2; k++) {
				dangerLane(yaw + k * 36, 7, 3, 24);
			}
		} else if (t == 24) {
			body.gesture(RaidPose.SLASH, 12);
			sound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.5F);
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			for (int k = -9; k <= 9; k++) {
				Vec3 q = body.position().add(Vec3.directionFromRotation(0, yaw + k * 10).scale(6)).add(0, 1.3, 0);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EMBER, 1.6F), true, true, q.x, q.y, q.z, 3, 0.2, 0.2, 0.2, 0);
			}
			for (ServerPlayer p : raid.standing()) {
				Vec3 rel = p.position().subtract(body.position());
				if (Math.hypot(rel.x, rel.z) < 7.2 && rel.x * dir.x + rel.z * dir.z > -0.3 && Math.abs(rel.y) < 3) {
					raid.hit(body, p, 13, rel, 0.7);
				}
			}
		}
	}

	private void embers(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 40);
			sound(SoundEvents.FIRECHARGE_USE, 3, 0.5F);
		}
		if (t < 24 && t % 8 == 0) {
			for (ServerPlayer p : raid.standing()) {
				double s = t / 8 * 2.5;
				Vec3 at = new Vec3(p.getX() + body.getRandom().nextGaussian() * s, BattlefieldPlan.FLOOR, p.getZ() + body.getRandom().nextGaussian() * s);
				for (int k = 0; k < 36; k += 3) {
					double h = 20 * (1 - k / 36.0);
					later(k + 1, () -> level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EMBER, 1.8F), true, true, at.x, at.y + h, at.z, 4, 0.25, 0.3, 0.25, 0));
				}
				drop(at, 3, 9, 36, b -> ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EMBER, 1.2F), b.add(0, 0.6, 0), 2.2, 22));
			}
		}
	}

	private void relief(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 70);
			GeneralRaid.order(raid, "relief");
			sound(SoundEvents.WITHER_SKELETON_AMBIENT, 4, 0.5F);
		}
		if (t < 70 && t % 8 == 0) {
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, EMBER, 2), body.position().add(0, 0.3, 0), new Vec3(0, 1, 0), 1 + t * 0.07, 30, t * 0.05);
		} else if (t == 70) {
			for (int i = 0; i < 8 && raid.alive() < 40; i++) {
				double a = i * Math.PI / 4;
				SiegeRaid.soldier(raid, "ash_soldier", body.position().add(Math.cos(a) * 5, 0, Math.sin(a) * 5), i % 4 == 3 ? StatueBrain.BOW : StatueBrain.SWORD);
			}
		}
	}

	@Override
	protected void interrupted() {
		sound(SoundEvents.WITHER_SKELETON_HURT, 4, 0.5F);
	}

	/** L'Horizon noir : tout est attiré vers lui, sauf qui tient une bannière plantée. */
	private void horizon(int t) {
		Vec3 c = body.position();
		if (t == 0) {
			body.gesture(RaidPose.CALL, 140);
			GeneralRaid.order(raid, "horizon");
			sound(SoundEvents.WARDEN_SONIC_CHARGE, 4, 0.5F);
			dangerDisc(c, 5, 80);
		}
		if (t % 4 == 0) {
			ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0x1A1024, 4), c.add(0, 5, 0), 1 + Math.min(80, t) * 0.03, 40);
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EMBER, 2), c.add(0, 5, 0), new Vec3(0.3, 1, 0), 5, 40, t * 0.08);
			for (var h : BattlefieldPlan.HOLDS) {
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, MEMORY, 2), Vec3.atBottomCenterOf(h).add(0, 0.3, 0), new Vec3(0, 1, 0), 2.6, 16, t * 0.05);
			}
		}
		if (t < 80) {
			return;
		}
		if (t == 80) {
			sound(SoundEvents.WARDEN_SONIC_BOOM, 4, 0.5F);
		}
		if (t == 149) {
			horizons++;
			raid.tell(Component.translatable("raid.arcanum.general.calm").withStyle(ChatFormatting.AQUA));
		}
		for (ServerPlayer p : raid.standing()) {
			if (BattlefieldPlan.HOLDS.stream().anyMatch(h -> flat(p.position(), Vec3.atBottomCenterOf(h)) < 2.7)) {
				continue;
			}
			Vec3 pull = c.subtract(p.position());
			double d = Math.max(1, Math.hypot(pull.x, pull.z));
			Vec3 v = p.getDeltaMovement();
			p.setDeltaMovement(Math.clamp(v.x + pull.x / d * 0.09, -0.6, 0.6), v.y, Math.clamp(v.z + pull.z / d * 0.09, -0.6, 0.6));
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
			if (d < 5 && t % 15 == 0) {
				raid.hit(body, p, 6, Vec3.ZERO, 0);
			}
		}
	}
}
