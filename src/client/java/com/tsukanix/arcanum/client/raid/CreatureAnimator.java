package com.tsukanix.arcanum.client.raid;

import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Les animations des monstres des mondes. L'annonce et le coup suivent la durée envoyée par le serveur. */
final class CreatureAnimator {
	private static final float TAU = Mth.TWO_PI;

	private CreatureAnimator() {
	}

	/** Anime ce squelette ; faux s'il n'est pas d'ici. */
	static boolean animate(String rig, RaidModel m, RaidRenderState s) {
		switch (rig) {
			case "crab" -> crab(m, s);
			case "bellows" -> bellows(m, s);
			case "furnace" -> furnace(m, s);
			default -> {
				return false;
			}
		}
		return true;
	}

	/** Avancement de 0 à 1 dans l'annonce, puis retour à 0 pendant le coup. */
	private static float ready(RaidRenderState s, RaidPose warn) {
		return s.gesture == warn ? RaidAnimator.ease(s.gestureTime / s.gestureLength / 0.7F) : 0;
	}

	/** Le coup : monte en 3 ticks, puis revient. */
	private static float hit(RaidRenderState s, RaidPose pose) {
		return s.gesture == pose ? RaidAnimator.ease(s.gestureTime / 3) * (1 - RaidAnimator.ease((s.gestureTime / s.gestureLength - 0.5F) / 0.5F)) : 0;
	}

	private static void turn(RaidModel m, String bone, float x, float y, float z) {
		ModelPart p = m.bone(bone);
		if (p != null) {
			p.xRot += x;
			p.yRot += y;
			p.zRot += z;
		}
	}

	/** Scorion : les pattes par trois, comme un vrai crabe ; les pinces s'ouvrent grand, puis claquent. */
	private static void crab(RaidModel m, RaidRenderState s) {
		float walk = s.walkAnimationPos * 1.6F;
		float amount = Math.min(1, s.walkAnimationSpeed * 1.6F);
		float idle = Mth.sin(s.ageInTicks * 0.09F);
		for (int i = 0; i < 3; i++) {
			for (int side = -1; side <= 1; side += 2) {
				float step = Mth.sin(walk + i * TAU / 3 + (side > 0 ? TAU / 2 : 0));
				turn(m, "leg_" + (side < 0 ? "r" : "l") + i, 0, step * 0.35F * amount, side * (-0.12F + Math.max(0, Mth.cos(walk + i * TAU / 3 + (side > 0 ? TAU / 2 : 0))) * -0.4F * amount));
			}
		}
		float open = ready(s, RaidPose.SLASH_READY);
		float snap = hit(s, RaidPose.SLASH);
		ModelPart body = m.bone("body");
		body.y += idle * 0.3F - open * 1.5F + snap;
		body.z += open * 2 - snap * 4;
		body.xRot += -0.22F * open + 0.16F * snap;
		body.zRot += Mth.sin(walk) * 0.05F * amount;
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			turn(m, "claw_" + n, -0.75F * open + 0.1F * snap + idle * 0.05F, side * (-0.55F * open + 0.35F * snap), 0);
			turn(m, "jaw_" + n, 0.55F * open - 0.2F * snap + Math.max(0, Mth.sin(s.ageInTicks * 0.13F + side)) * 0.12F, 0, 0);
			turn(m, "eye_" + n, Mth.sin(s.ageInTicks * 0.07F + side) * 0.12F, s.yRot * Mth.DEG_TO_RAD * 0.4F, 0);
		}
	}

	/** Souffleur : tout son corps est un poumon. */
	private static void bellows(RaidModel m, RaidRenderState s) {
		float breath = Mth.sin(s.ageInTicks * 0.1F) * 0.07F;
		float in = ready(s, RaidPose.AIM);
		float out = s.gesture == RaidPose.SHOOT ? RaidAnimator.ease(s.gestureTime / s.gestureLength) : 0;
		float cough = s.gesture == RaidPose.STUNNED ? Math.max(0, Mth.sin(s.gestureTime * 0.9F)) : 0;
		float full = s.gesture == RaidPose.SHOOT ? 0.7F - out * 1.15F : in * 0.7F + breath - cough * 0.35F;
		ModelPart bag = m.bone("bag");
		bag.zScale = 1 + full;
		bag.xScale = 1 + full * 0.18F;
		bag.yScale = 1 + full * 0.12F;
		m.bone("back").z += 10 * full;
		ModelPart body = m.bone("body");
		body.xRot += -0.22F * in + (s.gesture == RaidPose.SHOOT ? 0.12F + Mth.sin(s.gestureTime * 2) * 0.03F : 0) + cough * 0.25F;
		body.z -= 2 * full;
		m.bone("head").z += s.gesture == RaidPose.SHOOT ? -1 + Mth.sin(s.gestureTime * 2.4F) * 0.5F : in;
		float walk = s.walkAnimationPos * 1.1F;
		float amount = Math.min(1, s.walkAnimationSpeed * 1.5F);
		body.y += Math.abs(Mth.sin(walk)) * -1.2F * amount;
		turn(m, "leg_r0", Mth.sin(walk) * 0.7F * amount, 0, 0);
		turn(m, "leg_l1", Mth.sin(walk) * 0.7F * amount, 0, 0);
		turn(m, "leg_l0", -Mth.sin(walk) * 0.7F * amount, 0, 0);
		turn(m, "leg_r1", -Mth.sin(walk) * 0.7F * amount, 0, 0);
	}

	/** Haut-Fourneau : lourd ; chaque pas compte, chaque coup vient de très haut. */
	private static void furnace(RaidModel m, RaidRenderState s) {
		float walk = s.walkAnimationPos * 0.55F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2);
		float slam = ready(s, RaidPose.SLAM_READY);
		float slammed = hit(s, RaidPose.SLAM);
		float pour = ready(s, RaidPose.AIM);
		float poured = s.gesture == RaidPose.SHOOT ? 1 - RaidAnimator.ease((s.gestureTime / s.gestureLength - 0.7F) / 0.3F) : 0;
		float gather = ready(s, RaidPose.CALL);
		float burst = hit(s, RaidPose.SHIFT);
		float down = s.gesture == RaidPose.STUNNED ? RaidAnimator.ease(s.gestureTime / 8) * (1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 10) / 10)) : 0;
		float shiver = gather * Mth.sin(s.ageInTicks * 2.3F) * 0.02F;
		ModelPart body = m.bone("body");
		body.xRot += -0.2F * slam + 0.42F * slammed - 0.16F * pour + 0.3F * poured + 0.12F * gather - 0.14F * burst + 0.34F * down + Mth.sin(s.ageInTicks * 0.05F) * 0.015F;
		body.zRot += Mth.sin(walk) * 0.07F * amount + shiver;
		body.y += 6 * down + Math.abs(Mth.sin(walk)) * -1.2F * amount + 2 * gather;
		turn(m, "leg_r", Mth.sin(walk) * 0.55F * amount - 0.5F * down, 0, 0);
		turn(m, "leg_l", -Mth.sin(walk) * 0.55F * amount - 0.5F * down, 0, 0);
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			turn(m, "arm_" + n, side * Mth.sin(walk) * 0.3F * amount - 2.7F * slam - 1.15F * slammed + 0.35F * pour - 0.5F * poured - 0.9F * gather + 0.4F * burst - 0.2F * down, 0,
				side * (-0.12F - 0.6F * burst + 0.25F * gather));
			turn(m, "fore_" + n, -0.25F - 0.35F * slam + 0.2F * slammed - 1.1F * gather + 0.9F * burst, 0, 0);
		}
		ModelPart core = m.bone("core");
		core.visible = s.form == 2;
		float beat = 1 + 0.12F * Math.max(0, Mth.sin(s.ageInTicks * 0.45F));
		core.xScale = beat;
		core.yScale = beat;
	}
}
