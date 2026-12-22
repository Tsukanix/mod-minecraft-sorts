package com.tsukanix.arcanum.raid.boss;

import com.tsukanix.arcanum.raid.DefenseStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** Une statue de combattant : épée (coupe courte), lance (longue bande) ou marteau (petit disque). Trois au plus frappent en même temps. */
final class StatueBrain extends RaidBrain {
	static final int SWORD = 1;
	static final int SPEAR = 2;
	static final int HAMMER = 3;

	private static final int MAX_ATTACKERS = 3;

	private final int weapon;
	private final int patience;
	private float yaw;
	private Vec3 spot = Vec3.ZERO;

	StatueBrain(RaidCreature body, Raid raid, int weapon) {
		super(body, raid);
		this.weapon = weapon;
		this.patience = 25 + body.getRandom().nextInt(25);
	}

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null) {
			return;
		}
		double d = target.distanceTo(body);
		if (raid.stage() instanceof DefenseStage defense && defense.target() != null && d > 6) {
			walk(defense.target(), 0.9);
			return;
		}
		double reach = weapon == SPEAR ? 7 : 3;
		if (d > reach) {
			walk(target.position(), weapon == SWORD ? 1.05 : 0.85);
			return;
		}
		body.getNavigation().stop();
		yaw = yawTo(target.position());
		face(yaw);
		if (rest < patience || attackers() >= MAX_ATTACKERS) {
			return;
		}
		start(switch (weapon) {
			case SPEAR -> new Move("spear", 40, this::spear);
			case HAMMER -> new Move("hammer", 50, this::hammer);
			default -> new Move("sword", 34, this::sword);
		});
	}

	private long attackers() {
		return raid.creatures().stream().filter(c -> c != body && c.brain() instanceof StatueBrain b && b.current() != null).count();
	}

	private void sword(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLASH_READY, 18);
			dangerLane(yaw, 3.4, 3, 18);
		} else if (t == 18) {
			body.gesture(RaidPose.SLASH, 10);
			sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.7F);
			hitLane(yaw, 3.4, 3, 5, 0.4);
		}
	}

	private void spear(int t) {
		if (t == 0) {
			body.gesture(RaidPose.THRUST_READY, 22);
			dangerLane(yaw, 8.5, 1.6, 22);
		} else if (t == 22) {
			body.gesture(RaidPose.THRUST, 10);
			sound(SoundEvents.TRIDENT_THROW.value(), 1, 0.8F);
			hitLane(yaw, 8.5, 1.6, 6, 0.6);
		}
	}

	private void hammer(int t) {
		if (t == 0) {
			spot = body.position().add(Vec3.directionFromRotation(0, yaw).scale(2));
			body.gesture(RaidPose.SLAM_READY, 28);
			dangerDisc(spot, 3.2, 28);
		} else if (t == 28) {
			body.gesture(RaidPose.SLAM, 12);
			sound(SoundEvents.ANVIL_LAND, 0.7F, 0.6F);
			hitDisc(spot, 3.2, 8, 0.7, false);
		}
	}
}
