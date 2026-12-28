package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Garance Rohl, le Champion sans couronne : lance, deux lames, marteau, puis mains nues. L'arme du mini-boss choisi par le
 * groupe vient en premier. Chaque coup est annoncé d'au moins 0,8 s.
 */
public final class ChampionBrain extends RaidBrain {
	public static final int LANCE = 1;
	public static final int BLADES = 2;
	public static final int HAMMER = 3;
	public static final int FISTS = 4;

	private static final float[] PHASES = {0.7F, 0.4F, 0.1F, 0};
	private static final double CHARGE = 1.15;
	private static final double CHARGE_LENGTH = 26;
	private static final double SAND_RADIUS = 7;
	private static final int DUEL_TICKS = 20 * 15;

	private final List<Integer> order = new ArrayList<>(List.of(LANCE, BLADES, HAMMER));
	private int phase;
	private int attacks;
	private float yaw;
	private Vec3 spot = Vec3.ZERO;
	private boolean struck;
	private int hasteUntil;
	private @Nullable ServerPlayer duelist;
	private int duelUntil;
	private int circling = 1;

	ChampionBrain(RaidCreature body, Raid raid, int first) {
		super(body, raid);
		if (first >= LANCE && first <= HAMMER) {
			order.remove(Integer.valueOf(first));
			order.addFirst(first);
		}
		order.add(FISTS);
		body.form(order.getFirst());
		body.floor(PHASES[0]);
	}

	/** Numéro de la phase, à partir de 0 (tests et laboratoire). */
	@Override
	public int phase() {
		return phase;
	}

	/** Arme de la phase en cours. */
	public int weapon() {
		return order.get(phase);
	}

	private boolean haste() {
		return age < hasteUntil;
	}

	/** Durée d'une annonce : plus courte après l'ovation, jamais sous 0,8 s. */
	private int windup(int ticks) {
		return haste() ? Math.max(16, Math.round(ticks * 0.8F)) : ticks;
	}

	@Override
	protected void always() {
		if (body.atFloor() && phase < PHASES.length - 1 && !"shift".equals(current())) {
			start(new Move("shift", 60, this::shift));
		}
		if (duelist != null && age % 4 == 0) {
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFD27A, 1.3F), duelist.position().add(0, 0.2, 0), new Vec3(0, 1, 0), 1.1, 16, age * 0.05);
		}
	}

	private void shift(int t) {
		if (t == 0) {
			phase++;
			duelist = null;
			body.untouchable(true);
			body.gesture(RaidPose.SHIFT, 50);
			sound(SoundEvents.ARMOR_EQUIP_IRON.value(), 2, 0.7F);
		} else if (t == 25) {
			body.form(weapon());
			body.floor(PHASES[phase]);
			sound(SoundEvents.ANVIL_LAND, 1, 1.4F);
			raid.tell(Component.translatable("raid.arcanum.champion.weapon." + weapon()).withStyle(ChatFormatting.GOLD));
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFD27A, 1.4F), body.position().add(0, 1, 0), new Vec3(0, 1, 0), 1.6, 32, 0);
		} else if (t == 50) {
			body.untouchable(false);
		}
	}

	@Override
	protected void idle() {
		ServerPlayer target = target();
		if (target == null) {
			return;
		}
		double d = target.distanceTo(body);
		int wait = haste() ? 12 : 22;
		if (rest >= wait && attacks > 0 && attacks % 6 == 0 && weapon() != FISTS) {
			attacks++;
			start(new Move("ovation", 64, true, this::ovation));
			return;
		}
		switch (weapon()) {
			case LANCE -> {
				boolean close = d < 5; // collé à elle, on reçoit l'estoc : elle ne tourne plus sans fin hors de portée d'une épée
				if (rest < (close ? wait : wait + 8)) {
					circle(target, close ? 4 : 11);
				} else {
					aim(target);
					start(close && attacks % 3 != 2 || d < 9 && attacks % 2 == 1 ? new Move("lance_thrust", 40, this::lanceThrust) : new Move("lance_charge", 90, this::charge));
				}
			}
			case BLADES -> {
				if (d > 3.5) {
					walk(target.position(), 1.5);
				} else if (rest >= wait) {
					start(new Move("triple", 74, this::triple));
				}
			}
			case HAMMER -> {
				if (d > 6) {
					walk(target.position(), 0.8);
				} else if (rest >= wait) {
					start(new Move("sand", 66, this::sand));
				}
			}
			default -> {
				if (d > 3) {
					walk(target.position(), 1.4);
				} else if (rest >= wait) {
					start(new Move("fists", 50, this::fists));
				}
			}
		}
	}

	/** Le duelliste, à mains nues ; sinon le plus proche. */
	private @Nullable ServerPlayer target() {
		if (weapon() != FISTS) {
			return nearest();
		}
		if (duelist == null || age >= duelUntil || !raid.standing().contains(duelist)) {
			duelist = random();
			duelUntil = age + DUEL_TICKS;
			if (duelist != null) {
				raid.tell(Component.translatable("raid.arcanum.champion.duel", duelist.getScoreboardName()).withStyle(ChatFormatting.GOLD));
			}
		}
		return duelist;
	}

	private void aim(ServerPlayer target) {
		yaw = yawTo(target.position());
		face(yaw);
	}

	/** Tourne autour du groupe, à distance de lance. */
	private void circle(ServerPlayer target, double distance) {
		if (age % 90 == 0) {
			circling = -circling;
		}
		Vec3 out = body.position().subtract(target.position()).multiply(1, 0, 1).normalize();
		double a = Math.atan2(out.z, out.x) + circling * 0.35;
		walk(target.position().add(Math.cos(a) * distance, 0, Math.sin(a) * distance), 1.2);
	}

	// ------------------------------------------------------------------ attaques

	private void charge(int t) {
		int ready = windup(24);
		if (t == 0) {
			attacks++;
			struck = false;
			body.gesture(RaidPose.THRUST_READY, ready);
			dangerLane(yaw, CHARGE_LENGTH, 2.6, ready);
			sound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 1, 0.6F);
		} else if (t == ready) {
			body.gesture(RaidPose.THRUST, 24);
			sound(SoundEvents.TRIDENT_THROW.value(), 2, 0.6F);
		} else if (t > ready && t <= ready + (int) (CHARGE_LENGTH / CHARGE)) {
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			Vec3 before = body.position();
			body.launch(new Vec3(dir.x * CHARGE, body.getDeltaMovement().y, dir.z * CHARGE));
			dust(before, 6);
			if (!struck && hitLane(yaw, 2.2, 2.6, 12, 1.1) > 0) {
				struck = true;
			}
			if (body.horizontalCollision && t > ready + 2 || raid.map().plan.outside(body.getX() + dir.x * 2, body.getZ() + dir.z * 2) > -1) {
				body.launch(Vec3.ZERO);
				sound(SoundEvents.TRIDENT_HIT_GROUND, 2, 0.6F);
				stun(60); // la lance est plantée dans le mur
			}
		} else if (t == ready + (int) (CHARGE_LENGTH / CHARGE) + 1) {
			body.launch(Vec3.ZERO);
		} else if (t > ready + (int) (CHARGE_LENGTH / CHARGE) + 14) {
			end();
		}
	}

	private void lanceThrust(int t) {
		int ready = windup(18);
		if (t == 0) {
			attacks++;
			body.gesture(RaidPose.THRUST_READY, ready);
			dangerLane(yaw, 9, 2, ready);
		} else if (t == ready) {
			body.gesture(RaidPose.THRUST, 10);
			sound(SoundEvents.TRIDENT_THROW.value(), 1.4F, 0.9F);
			hitLane(yaw, 9, 2, 9, 0.6);
		}
	}

	private void triple(int t) {
		int beat = windup(17);
		if (t == 0) {
			attacks++;
		}
		int n = t / beat;
		if (n > 2) {
			if (t == beat * 3) {
				blow(2);
			}
			return;
		}
		if (t % beat == 0) {
			if (n > 0) {
				blow(n - 1);
			}
			ServerPlayer target = target();
			if (target != null) {
				aim(target);
			}
			body.gesture(n == 1 ? RaidPose.SLASH_BACK_READY : n == 2 ? RaidPose.SLAM_READY : RaidPose.SLASH_READY, beat);
			dangerLane(yaw, 4.6, n == 2 ? 2.2 : 4, beat);
			sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 1.2F + n * 0.3F);
		}
	}

	/** Le coup annoncé au temps précédent. Paré, le dernier l'étourdit : {@link com.tsukanix.arcanum.combat.Defense} le fait. */
	private void blow(int n) {
		sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.3F, 1 + n * 0.15F);
		Vec3 dir = Vec3.directionFromRotation(0, yaw);
		for (int i = -3; i <= 3; i++) {
			Vec3 side = Vec3.directionFromRotation(0, yaw + i * (n == 2 ? 4 : 14)).scale(3.2);
			Vec3 p = body.position().add(side).add(0, 1.1, 0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFE3A0, 1.4F), true, true, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.02);
		}
		lunge(dir, 0.35);
		hitLane(yaw, 4.6, n == 2 ? 2.2 : 4, n == 2 ? 11 : 6, n == 2 ? 1 : 0.2);
	}

	/** Un pas en avant avec le coup, sans finir dans sa cible. */
	private void lunge(Vec3 dir, double speed) {
		ServerPlayer near = nearest();
		if (near == null || flat(near.position(), body.position()) > 2) {
			body.launch(new Vec3(dir.x * speed, 0, dir.z * speed));
		}
	}

	private void sand(int t) {
		int ready = windup(30);
		if (t == 0) {
			attacks++;
			spot = body.position();
			body.gesture(RaidPose.SLAM_READY, ready);
			dangerDisc(spot, SAND_RADIUS, ready);
			sound(SoundEvents.IRON_GOLEM_DAMAGE, 1.6F, 0.5F);
		} else if (t == ready) {
			body.gesture(RaidPose.SLAM, 14);
			sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.7F);
			hitDisc(spot, SAND_RADIUS, 14, 1.2, true); // sauter l'onde suffit
		}
		if (t >= ready && t < ready + 8) {
			double r = (t - ready + 1) * SAND_RADIUS / 8;
			var sand = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
			ParticleShapes.circle(level, sand, spot.add(0, 0.3, 0), new Vec3(0, 1, 0), r, 40, 0);
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xE9C98A, 1.5F), spot.add(0, 0.6, 0), new Vec3(0, 1, 0), r, 24, 0);
		}
	}

	private void ovation(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 60);
			raid.tell(Component.translatable("raid.arcanum.champion.ovation").withStyle(ChatFormatting.YELLOW));
		}
		if (t < 60 && t % 10 == 0) { // la foule tape des pieds
			sound(SoundEvents.WARDEN_HEARTBEAT, 3, 0.8F + t * 0.008F);
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFC84A, 1.6F), body.position().add(0, 0.2, 0), new Vec3(0, 1, 0), 5 - t * 0.07, 32, 0);
		} else if (t == 60) {
			hasteUntil = age + 20 * 15;
			sound(SoundEvents.RAID_HORN.value(), 4, 1.3F);
			raid.tell(Component.translatable("raid.arcanum.champion.haste").withStyle(ChatFormatting.RED));
		}
	}

	private void fists(int t) {
		int ready = windup(16);
		if (t % ready == 0 && t / ready < 3) {
			if (t > 0) {
				punch(t / ready - 1);
			} else {
				attacks++;
			}
			if (t / ready < 2) {
				ServerPlayer target = target();
				if (target != null) {
					aim(target);
				}
				body.gesture(RaidPose.THRUST_READY, ready);
				dangerLane(yaw, 3.6, 2, ready);
			}
		}
	}

	private void punch(int n) {
		body.gesture(RaidPose.THRUST, 8);
		sound(SoundEvents.PLAYER_ATTACK_STRONG, 1.4F, 0.8F + n * 0.2F);
		Vec3 dir = Vec3.directionFromRotation(0, yaw);
		lunge(dir, 0.4);
		hitLane(yaw, 3.6, 2, 8, 0.8);
	}

	private void dust(Vec3 at, int n) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), at.x, at.y + 0.2, at.z, n, 0.4, 0.1, 0.4, 0.05);
	}
}
