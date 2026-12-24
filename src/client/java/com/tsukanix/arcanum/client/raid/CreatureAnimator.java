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
			case "mask" -> mask(m, s);
			case "drum" -> drum(m, s);
			case "bull" -> bull(m, s);
			case "clinger" -> clinger(m, s);
			case "ram" -> ram(m, s);
			case "gate" -> gate(m, s);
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

	/** Une courbe qui monte pendant l'étourdissement, et redescend à la fin. */
	private static float down(RaidRenderState s) {
		return s.gesture == RaidPose.STUNNED ? RaidAnimator.ease(s.gestureTime / 8) * (1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 10) / 10)) : 0;
	}

	/** Cabotin : tout dans la révérence. Il s'accroupit, saute, et salue. */
	private static void mask(RaidModel m, RaidRenderState s) {
		float walk = s.walkAnimationPos * 1.3F;
		float amount = Math.min(1, s.walkAnimationSpeed * 1.8F);
		float crouch = ready(s, RaidPose.SLAM_READY);
		boolean air = s.gesture == RaidPose.SLAM && s.gestureTime < 9 || s.gesture == RaidPose.SHIFT;
		float fly = air ? RaidAnimator.ease(s.gestureTime / 3) : 0;
		float idle = Mth.sin(s.ageInTicks * 0.12F);
		ModelPart body = m.bone("body");
		body.y += 4 * crouch - 2 * fly - Math.abs(Mth.sin(walk)) * 2.2F * amount;
		body.zRot += Mth.sin(walk) * 0.14F * amount + idle * 0.04F;
		body.xRot += 0.35F * crouch - 0.25F * fly;
		turn(m, "head", s.xRot * Mth.DEG_TO_RAD - 0.3F * crouch, s.yRot * Mth.DEG_TO_RAD, idle * 0.1F + 0.35F * crouch * Mth.sin(s.ageInTicks * 0.8F));
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			turn(m, "leg_" + n, side * Mth.sin(walk) * 0.9F * amount - 0.9F * crouch + 0.7F * fly, 0, 0);
			turn(m, "shin_" + n, 1.5F * crouch + Math.max(0, side * Mth.cos(walk)) * 0.8F * amount + 0.3F * fly, 0, 0);
			turn(m, "arm_" + n, -side * Mth.sin(walk) * 0.7F * amount + 0.9F * crouch - 1.9F * fly, 0, side * (-0.5F - 0.5F * crouch - 0.5F * fly + idle * 0.1F));
		}
	}

	/** Porte-fanfare : il marche au pas, les genoux hauts ; pendant le roulement, les baguettes ne s'arrêtent plus. */
	private static void drum(RaidModel m, RaidRenderState s) {
		float walk = s.walkAnimationPos;
		float amount = Math.min(1, s.walkAnimationSpeed * 2);
		float swing = ready(s, RaidPose.SLASH_READY);
		float swung = hit(s, RaidPose.SLASH);
		boolean roll = s.gesture == RaidPose.CALL;
		float shout = hit(s, RaidPose.SHIFT);
		float down = down(s);
		ModelPart body = m.bone("body");
		body.y += -Math.abs(Mth.sin(walk)) * 1.6F * amount + 4 * down;
		body.xRot += 0.3F * down - 0.18F * shout + (roll ? Mth.sin(s.ageInTicks * 1.1F) * 0.05F : 0);
		body.yRot += 0.5F * swing - 0.7F * swung;
		turn(m, "head", s.xRot * Mth.DEG_TO_RAD + 0.5F * down - 0.3F * shout, s.yRot * Mth.DEG_TO_RAD, 0);
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			float step = side * Mth.sin(walk);
			turn(m, "leg_" + n, -Math.max(0, step) * 1.2F * amount + Math.max(0, -step) * 0.3F * amount - 0.8F * down, 0, 0);
			turn(m, "shin_" + n, Math.max(0, step) * 1.2F * amount + 1.3F * down, 0, 0);
			float beat = roll ? Mth.sin(s.ageInTicks * 1.05F + (side > 0 ? TAU / 2 : 0)) * 0.55F : Mth.sin(walk * 2 + (side > 0 ? TAU / 2 : 0)) * 0.2F * amount;
			turn(m, "arm_" + n, -0.9F + beat - 1.4F * shout + (side < 0 ? -1.3F * swing + 0.4F * swung : 0) + 0.7F * down, side * 0.35F, 0);
		}
	}

	/** Taureau de la Finale : il gratte le sol, baisse la tête, et part ; les bannières suivent avec retard. */
	private static void bull(RaidModel m, RaidRenderState s) {
		boolean run = s.gesture == RaidPose.THRUST;
		float walk = run ? s.gestureTime * 0.9F : s.walkAnimationPos * 0.7F;
		float amount = run ? 1.2F : Math.min(1, s.walkAnimationSpeed * 1.8F);
		float aim = ready(s, RaidPose.THRUST_READY) + (run ? 1 : 0);
		float rear = ready(s, RaidPose.SLAM_READY);
		float slam = hit(s, RaidPose.SLAM);
		float down = down(s);
		ModelPart body = m.bone("body");
		body.xRot += -0.55F * rear + 0.14F * slam + 0.08F * aim + (run ? Mth.sin(walk) * 0.1F : 0);
		body.y += -5 * rear + (run ? Math.abs(Mth.sin(walk)) * -2 : 0) + 2 * down;
		turn(m, "neck", 0.75F * aim - 0.3F * rear + 0.35F * slam + 0.6F * down + (down > 0 ? Mth.sin(s.ageInTicks * 0.9F) * 0.08F : 0), 0, 0);
		turn(m, "head", 0.35F * aim + s.xRot * Mth.DEG_TO_RAD * 0.5F, s.yRot * Mth.DEG_TO_RAD * 0.6F * (1 - Math.min(1, aim)), down * Mth.sin(s.ageInTicks * 0.7F) * 0.14F);
		float scrape = s.gesture == RaidPose.THRUST_READY ? Math.max(0, Mth.sin(s.gestureTime * 0.7F)) : 0;
		turn(m, "leg_fr", Mth.sin(walk) * 0.75F * amount - 0.9F * rear + 0.8F * scrape, 0, 0);
		turn(m, "leg_fl", (run ? Mth.sin(walk + 0.5F) : -Mth.sin(walk)) * 0.75F * amount - 1.1F * rear, 0, 0);
		turn(m, "leg_br", (run ? -Mth.sin(walk) : -Mth.sin(walk)) * 0.75F * amount + 0.45F * rear, 0, 0);
		turn(m, "leg_bl", (run ? -Mth.sin(walk + 0.5F) : Mth.sin(walk)) * 0.75F * amount + 0.45F * rear, 0, 0);
		float wind = Mth.sin(s.ageInTicks * (run ? 0.9F : 0.15F));
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			turn(m, "flag_" + n, 0.12F * wind + (run ? 0.9F : 0.25F * amount), 0, side * (0.08F * wind - (run ? 0.3F : 0)));
			turn(m, "cloth_" + n, 0, 0, side * (-0.06F - 0.05F * wind - (run ? 0.35F : 0)));
		}
		turn(m, "tail", 0.2F * wind + (run ? 0.9F : 0), 0, 0.3F * Mth.sin(s.ageInTicks * 0.11F));
	}

	/** Marche-mur : trois pattes tiennent pendant que les trois autres cherchent ; quand il lâche, elles se rentrent d'un coup. */
	private static void clinger(RaidModel m, RaidRenderState s) {
		float walk = s.walkAnimationPos * 1.5F;
		float amount = Math.min(1, s.walkAnimationSpeed * 1.6F);
		float let = ready(s, RaidPose.SLAM_READY) + (s.gesture == RaidPose.SLAM ? 1 : 0);
		float bite = ready(s, RaidPose.SLASH_READY);
		float down = down(s);
		for (int i = 0; i < 3; i++) {
			for (int side = -1; side <= 1; side += 2) {
				float phase = walk + ((i + (side > 0 ? 1 : 0)) % 2) * TAU / 2;
				turn(m, "leg_" + (side < 0 ? "r" : "l") + i, 0, Mth.sin(phase) * 0.4F * amount, side * (-Math.max(0, Mth.cos(phase)) * 0.45F * amount - 0.8F * let + 0.5F * down));
			}
		}
		ModelPart body = m.bone("body");
		body.y += 1.5F * down * 2 + (s.gesture == RaidPose.SLAM_READY ? Mth.sin(s.ageInTicks * 2.2F) * 0.4F : 0);
		turn(m, "head", s.xRot * Mth.DEG_TO_RAD * 0.5F - 0.4F * bite + 0.3F * down, s.yRot * Mth.DEG_TO_RAD * 0.5F, 0);
		turn(m, "jaw", 0.7F * bite + 0.5F * let + Math.max(0, Mth.sin(s.ageInTicks * 0.1F)) * 0.1F, 0, 0);
	}

	/** Bélier de tuf : il baisse son mur, et il part. Après sa course, il se secoue. */
	private static void ram(RaidModel m, RaidRenderState s) {
		boolean run = s.gesture == RaidPose.THRUST && s.gestureTime < 16;
		float walk = run ? s.gestureTime * 1.2F : s.walkAnimationPos;
		float amount = run ? 1.2F : Math.min(1, s.walkAnimationSpeed * 1.8F);
		float aim = ready(s, RaidPose.THRUST_READY) + (run ? 1 : 0);
		float down = down(s);
		ModelPart body = m.bone("body");
		body.y += -Math.abs(Mth.sin(walk)) * amount + 2 * down;
		body.xRot += 0.12F * aim;
		body.zRot += s.gesture == RaidPose.THRUST && !run ? Mth.sin(s.gestureTime * 1.6F) * 0.12F : 0;
		turn(m, "head", 0.45F * aim + 0.4F * down + s.xRot * Mth.DEG_TO_RAD * 0.4F, s.yRot * Mth.DEG_TO_RAD * 0.5F * (1 - Math.min(1, aim)), down * Mth.sin(s.ageInTicks * 0.6F) * 0.2F);
		float scrape = s.gesture == RaidPose.THRUST_READY ? Math.max(0, Mth.sin(s.gestureTime * 0.8F)) : 0;
		turn(m, "leg_fr", Mth.sin(walk) * 0.7F * amount + 0.8F * scrape, 0, 0);
		turn(m, "leg_fl", -Mth.sin(walk) * 0.7F * amount, 0, 0);
		turn(m, "leg_br", -Mth.sin(walk) * 0.7F * amount, 0, 0);
		turn(m, "leg_bl", Mth.sin(walk) * 0.7F * amount, 0, 0);
		turn(m, "tail", 0, 0, Mth.sin(s.ageInTicks * 0.3F) * 0.2F);
	}

	/** La Porte qui marche : une tour avance, puis l'autre. Les battants ne s'ouvrent que pour avaler. */
	private static void gate(RaidModel m, RaidRenderState s) {
		float walk = s.walkAnimationPos * 0.55F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2.4F);
		float rear = ready(s, RaidPose.SLAM_READY);
		float fall = s.gesture == RaidPose.SLAM ? RaidAnimator.ease(s.gestureTime / 3) * (1 - RaidAnimator.ease((s.gestureTime - 20) / 14)) : 0;
		float warn = ready(s, RaidPose.AIM);
		float open = s.gesture == RaidPose.SHOOT ? RaidAnimator.ease(s.gestureTime / 5) * (1 - RaidAnimator.ease((s.gestureTime - 57) / 3)) : 0.12F * warn * Math.abs(Mth.sin(s.ageInTicks * 0.9F));
		ModelPart root = m.bone("root");
		root.xRot += -0.22F * rear + 1.35F * fall;
		root.y += 14 * fall;
		ModelPart body = m.bone("body");
		body.zRot += Mth.sin(walk) * 0.07F * amount;
		body.yRot += Mth.cos(walk) * 0.1F * amount;
		body.x += open > 0.5F ? Mth.sin(s.ageInTicks * 1.7F) * 0.5F : 0;
		turn(m, "leaf_r", 0, 1.75F * open, 0);
		turn(m, "leaf_l", 0, -1.75F * open, 0);
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			ModelPart leg = m.bone("leg_" + n);
			leg.z += side * Mth.cos(walk) * 5 * amount;
			leg.y -= Math.max(0, side * Mth.sin(walk)) * 4 * amount;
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
