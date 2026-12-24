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
			case "ivy" -> ivy(m, s);
			case "stag" -> stag(m, s);
			case "stump" -> stump(m, s);
			case "root" -> root(m, s);
			case "bell" -> bell(m, s);
			case "fisher" -> fisher(m, s);
			case "tide" -> tide(m, s);
			case "scarab" -> scarab(m, s);
			case "eye" -> eye(m, s);
			case "sphinx" -> sphinx(m, s);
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

	/** Grimpe-lierre : tout ondule, tout le temps ; pour lancer, il se tasse, puis son long bras file au ras du sol. */
	private static void ivy(RaidModel m, RaidRenderState s) {
		float walk = s.walkAnimationPos;
		float amount = Math.min(1, s.walkAnimationSpeed * 1.8F);
		float coil = ready(s, RaidPose.THRUST_READY);
		float out = s.gesture == RaidPose.THRUST ? RaidAnimator.ease(s.gestureTime / 6) * (1 - RaidAnimator.ease((s.gestureTime - 6) / 12)) : 0;
		float down = down(s);
		ModelPart body = m.bone("body");
		body.y += 3 * coil + 3 * down;
		body.xRot += -0.2F * coil + 0.25F * out;
		body.zRot += Mth.sin(walk * 0.8F) * 0.1F * amount;
		for (int i = 0; i < 4; i++) {
			turn(m, "leg_" + i, Mth.sin(walk + i * 1.6F) * 0.5F * amount, 0, Mth.cos(s.ageInTicks * 0.07F + i) * 0.08F);
		}
		for (int i = 0; i < 3; i++) {
			turn(m, "whip_" + i, (i == 0 ? -1.1F * coil + 0.5F * out : 0.7F * coil - 0.15F * out), Mth.sin(s.ageInTicks * 0.1F - i) * 0.12F * (1 - out), 0);
		}
		m.bone("whip_0").zScale = 1 + 2.6F * out;
		turn(m, "arm", -0.5F * coil + Mth.sin(s.ageInTicks * 0.08F) * 0.15F, 0, 0.2F * coil);
		turn(m, "head", s.xRot * Mth.DEG_TO_RAD * 0.5F + 0.4F * down, s.yRot * Mth.DEG_TO_RAD * 0.5F, 0);
	}

	/** Cerf-racine : il court comme une bête, et soigne comme un arbre, les bois plantés dans la terre. */
	private static void stag(RaidModel m, RaidRenderState s) {
		boolean run = s.gesture == RaidPose.THRUST && s.gestureTime < 14;
		float walk = run ? s.gestureTime * 1.1F : s.walkAnimationPos * 0.9F;
		float amount = run ? 1.2F : Math.min(1, s.walkAnimationSpeed * 1.7F);
		float aim = ready(s, RaidPose.THRUST_READY) + (run ? 1 : 0);
		float bow = ready(s, RaidPose.AIM) + (s.gesture == RaidPose.CALL ? 1 - RaidAnimator.ease((s.gestureTime - 52) / 8) : 0);
		float down = down(s);
		ModelPart body = m.bone("body");
		body.y += -Math.abs(Mth.sin(walk)) * amount * 1.2F + 2 * down;
		body.xRot += 0.1F * aim + 0.14F * bow;
		turn(m, "neck", 0.7F * aim + 1.35F * bow + 0.5F * down + s.xRot * Mth.DEG_TO_RAD * 0.3F, s.yRot * Mth.DEG_TO_RAD * 0.5F * (1 - Math.min(1, aim + bow)), down * Mth.sin(s.ageInTicks * 0.5F) * 0.2F);
		turn(m, "head", 0.35F * aim + 0.55F * bow, 0, 0);
		float scrape = s.gesture == RaidPose.THRUST_READY ? Math.max(0, Mth.sin(s.gestureTime * 0.8F)) : 0;
		turn(m, "leg_fr", Mth.sin(walk) * 0.7F * amount - 0.8F * scrape, 0, 0);
		turn(m, "leg_fl", -Mth.sin(walk) * 0.7F * amount, 0, 0);
		turn(m, "leg_br", -Mth.sin(walk) * 0.7F * amount, 0, 0);
		turn(m, "leg_bl", Mth.sin(walk) * 0.7F * amount, 0, 0);
		turn(m, "tail", 0, 0, Mth.sin(s.ageInTicks * 0.25F) * 0.25F);
	}

	/** La Vieille Souche : elle se hisse sur ses racines ; pour planter, elle lève les bras ; vidée, elle s'affaisse. */
	private static void stump(RaidModel m, RaidRenderState s) {
		float walk = s.walkAnimationPos * 0.6F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2.4F);
		float call = ready(s, RaidPose.CALL) - (s.gesture == RaidPose.SHIFT ? RaidAnimator.ease(s.gestureTime / 3) : 0);
		call = s.gesture == RaidPose.CALL ? RaidAnimator.ease(s.gestureTime / 24) : Math.max(0, call);
		float slam = s.gesture == RaidPose.SHIFT ? RaidAnimator.ease(s.gestureTime / 3) * (1 - RaidAnimator.ease((s.gestureTime - 4) / 6)) : 0;
		float point = ready(s, RaidPose.AIM) + (s.gesture == RaidPose.SHOOT ? 1 - RaidAnimator.ease((s.gestureTime - 50) / 10) : 0);
		float wind = ready(s, RaidPose.SLASH_READY);
		float swing = s.gesture == RaidPose.SLASH ? RaidAnimator.ease(s.gestureTime / 5) : 0;
		float rest = s.gesture == RaidPose.SLASH ? 1 - RaidAnimator.ease((s.gestureTime - 9) / 7) : 0;
		float down = down(s);
		float breath = Mth.sin(s.ageInTicks * 0.06F);
		ModelPart body = m.bone("body");
		body.y += 7 * down + 2 * slam;
		body.zRot += Mth.sin(walk) * 0.06F * amount;
		body.xRot += 0.2F * down;
		body.yRot += -0.7F * wind + swing * rest * 0.9F - (s.gesture == RaidPose.SLASH ? 0.7F * (1 - swing) : 0);
		turn(m, "arm_r", -2.5F * call - 0.5F * slam - 0.3F * wind - 0.4F * down, 0, 0.12F * breath + 0.9F * wind + 1.1F * swing * rest);
		turn(m, "arm_l", -2.5F * call - 0.5F * slam - 1.5F * point - 0.4F * down, 0, -0.12F * breath - 0.9F * wind - 1.1F * swing * rest);
		turn(m, "claw_r", -0.5F * call, 0, 0.3F * wind);
		turn(m, "claw_l", -0.5F * call + 0.3F * point, 0, -0.3F * wind);
		turn(m, "sprout", 0.05F * breath + 1.1F * down, 0, 0.12F * breath);
		for (int i = 0; i < 6; i++) {
			turn(m, "foot_" + i, Mth.sin(walk + i * TAU / 3) * 0.25F * amount, 0, 0);
		}
	}

	/** Méduse de clocher : elle respire comme une méduse et se balance comme une cloche ; avant de sonner, de plus en plus fort. */
	private static void bell(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float wind = ready(s, RaidPose.SLAM_READY);
		float ring = s.gesture == RaidPose.SLAM ? 1 - RaidAnimator.ease(s.gestureTime / 14) : 0;
		float down = down(s);
		float swing = Mth.sin(t * (0.08F + 0.3F * (wind > 0 ? 1 : 0))) * (0.08F + 0.42F * wind) + Mth.sin(s.gestureTime * 2.2F) * 0.3F * ring;
		ModelPart bell = m.bone("bell");
		bell.zRot += swing + 1.2F * down;
		bell.y += 9 * down;
		float pulse = Mth.sin(t * 0.13F) * 0.05F + 0.12F * ring;
		bell.xScale = 1 + pulse;
		bell.zScale = 1 + pulse;
		bell.yScale = 1 - pulse;
		turn(m, "clapper", 0, 0, -swing * 2.4F);
		for (int i = 0; i < 8; i++) {
			float drift = Mth.sin(t * 0.13F - 0.9F + i * 0.7F) * 0.14F;
			turn(m, "arm_" + i, 0.12F + drift + 0.9F * ring - 0.1F * wind, 0, 0);
			turn(m, "tip_" + i, drift * 1.6F + 0.7F * ring + 0.5F * down, 0, 0);
		}
	}

	/** Pêcheur de voix : voûté, le pas traînant ; il lance de tout son long, puis il mouline. */
	private static void fisher(RaidModel m, RaidRenderState s) {
		float walk = s.walkAnimationPos * 0.8F;
		float amount = Math.min(1, s.walkAnimationSpeed * 1.8F);
		float back = ready(s, RaidPose.THRUST_READY);
		float cast = s.gesture == RaidPose.THRUST ? RaidAnimator.ease(s.gestureTime / 4) * (1 - RaidAnimator.ease((s.gestureTime - 9) / 7)) : 0;
		float idle = Mth.sin(s.ageInTicks * 0.07F);
		ModelPart body = m.bone("body");
		body.y += -Math.abs(Mth.sin(walk)) * 0.8F * amount;
		body.xRot += -0.25F * back + 0.3F * cast + idle * 0.02F;
		body.yRot += 0.4F * back - 0.2F * cast;
		turn(m, "head", s.xRot * Mth.DEG_TO_RAD * 0.6F + idle * 0.05F, s.yRot * Mth.DEG_TO_RAD * 0.7F, 0);
		turn(m, "arm_r", -0.35F - 1.9F * back - 1.0F * cast + idle * 0.04F, 0, 0.1F);
		turn(m, "rod_1", -0.5F * back + 0.35F * cast + idle * 0.05F, 0, 0);
		turn(m, "rod_2", -0.7F * back + 0.5F * cast + idle * 0.08F, 0, 0);
		turn(m, "line", 0.35F - 1.4F * back - 0.9F * cast + Mth.sin(s.ageInTicks * 0.1F) * 0.12F, 0, Mth.sin(s.ageInTicks * 0.083F) * 0.12F);
		turn(m, "arm_l", -0.5F + Mth.sin(walk) * 0.3F * amount - 0.5F * cast, 0, -0.08F);
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			turn(m, "leg_" + n, side * Mth.sin(walk) * 0.55F * amount, 0, 0);
			turn(m, "tail_" + n, 0.15F + 0.3F * amount + Mth.sin(s.ageInTicks * 0.09F + side) * 0.05F, 0, 0);
		}
		for (int i = 0; i < 3; i++) {
			turn(m, "jar_" + i, Mth.sin(s.ageInTicks * 0.11F + i * 1.9F) * 0.12F + 0.3F * amount * Mth.sin(walk + i), 0, 0);
		}
	}

	/** La Marée debout : une vague qui ne se couche pas. Dressée, sa crête s'enroule ; gelée, plus rien ne bouge. */
	private static void tide(RaidModel m, RaidRenderState s) {
		boolean ice = s.form == 2;
		float t = ice ? 0 : s.ageInTicks;
		float rise = ice ? 1 : ready(s, RaidPose.SLAM_READY);
		float fall = s.gesture == RaidPose.SLAM ? RaidAnimator.ease(s.gestureTime / 5) * (1 - RaidAnimator.ease((s.gestureTime - 72) / 18)) : 0;
		float draw = ready(s, RaidPose.AIM) + (s.gesture == RaidPose.SHOOT ? 0.5F + 0.5F * Mth.cos(s.gestureTime * TAU / 14) : 0);
		float amount = Math.min(1, s.walkAnimationSpeed * 2);
		for (int i = 0; i < 4; i++) {
			ModelPart p = m.bone("swell_" + i);
			p.xRot += -0.13F * rise * (i < 3 ? 1 : -4) + fall * (i == 0 ? 0.95F : 0.14F) - 0.12F * draw + 0.1F * amount + Mth.sin(t * 0.08F - i * 0.7F) * 0.045F;
			p.zRot += Mth.sin(t * 0.065F - i * 0.9F) * 0.05F;
			p.yScale = 1 + 0.16F * rise + 0.12F * fall;
			p.xScale = 1 + 0.1F * fall + Mth.sin(t * 0.1F - i) * 0.025F;
		}
		for (int i = 0; i < 5; i++) {
			turn(m, "foam_" + i, 0.5F * rise + 0.35F * fall + Mth.sin(t * 0.15F + i * 1.3F) * 0.16F, 0, 0);
		}
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			turn(m, "arm_" + n, 0, side * (0.3F * rise - 0.5F * fall + 0.35F * draw + Mth.sin(t * 0.09F + side) * 0.08F), 0);
			turn(m, "hand_" + n, 0, side * (0.4F * rise - 0.5F * fall + Mth.sin(t * 0.09F - 0.8F + side) * 0.1F), 0);
			m.bone("arm_" + n).yScale = 1 + 0.25F * rise - 0.3F * fall;
		}
		turn(m, "lost", Mth.sin(t * 0.05F) * 0.2F, Mth.sin(t * 0.03F) * 0.4F, Mth.sin(t * 0.04F) * 0.15F);
		for (int i = 0; i < 6; i++) {
			float beat = 1 + Mth.sin(t * 0.12F + i * TAU / 3) * 0.1F + 0.3F * fall;
			ModelPart p = m.bone("surf_" + i);
			p.xScale = beat;
			p.zScale = beat;
		}
	}

	/** Scarabée-miroir : ses six pattes derrière son disque ; planté, il tire dessus, les ailes ouvertes. */
	private static void scarab(RaidModel m, RaidRenderState s) {
		float walk = s.walkAnimationPos * 1.5F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2);
		float wind = ready(s, RaidPose.THRUST_READY);
		float rush = s.gesture == RaidPose.THRUST ? RaidAnimator.ease(s.gestureTime / 3) : 0;
		float stuck = s.gesture == RaidPose.THRUST && s.gestureTime > 9 ? RaidAnimator.ease((s.gestureTime - 9) / 4) * (1 - RaidAnimator.ease((s.gestureTime - 48) / 6)) : 0;
		float down = down(s);
		float tug = Mth.sin(s.gestureTime * 0.57F) * stuck;
		ModelPart body = m.bone("body");
		body.z += 4 * wind - 1.5F * rush + 2 * tug;
		body.xRot += 0.12F * wind - 0.2F * stuck;
		body.y += Mth.sin(walk) * 0.4F * amount + 3 * down;
		ModelPart disc = m.bone("disc");
		disc.xRot += -0.2F * wind + 0.15F * rush + 0.75F * stuck + tug * 0.06F + 1.2F * down;
		disc.y += 5 * stuck;
		disc.zRot += walk * 0.12F;
		turn(m, "head", 0.1F * Mth.sin(s.ageInTicks * 0.1F) - 0.3F * stuck, 0, 0);
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			turn(m, "wing_" + n, 0, side * (0.8F * stuck + 0.3F * down), side * (0.7F * stuck + 0.3F * down + (stuck > 0 ? Mth.sin(s.ageInTicks * 1.9F) * 0.12F * stuck : 0)));
			for (int i = 0; i < 3; i++) {
				turn(m, "leg_" + n + i, 0, side * Mth.sin(walk + i * 2.1F + (side > 0 ? Mth.PI : 0)) * 0.5F * amount, side * Mth.cos(walk + i * 2.1F) * 0.15F * amount + side * 0.3F * down);
			}
		}
	}

	/** Œil errant : l'iris se serre quand il fixe, la paupière tombe quand il est perdu. */
	private static void eye(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float stare = ready(s, RaidPose.AIM);
		float shot = s.gesture == RaidPose.SHOOT ? 1 - RaidAnimator.ease(s.gestureTime / 14) : 0;
		float down = down(s);
		float blink = Math.max(0, 1 - Math.abs(t % 97 - 4) / 3) * (1 - stare);
		ModelPart body = m.bone("body");
		body.zRot += Mth.sin(t * 0.045F) * 0.08F + 0.5F * down;
		body.xRot += s.xRot * Mth.DEG_TO_RAD * 0.8F - 0.3F * shot;
		body.y += 6 * down;
		turn(m, "ball", 0, Mth.sin(t * 0.06F) * 0.25F * (1 - stare), 0);
		ModelPart iris = m.bone("iris");
		float k = 1 - 0.4F * stare + 0.6F * shot + Mth.sin(t * 1.3F) * 0.04F * stare;
		iris.xScale = k;
		iris.yScale = k;
		float close = Math.max(blink, 0.95F * down) - 0.25F * stare;
		turn(m, "lid_up", 0.95F * close, 0, 0);
		turn(m, "lid_low", -0.8F * close, 0, 0);
		turn(m, "ring", 0, 0, t * 0.012F + 1.2F * stare);
		for (int i = 0; i < 6; i++) {
			turn(m, "ray_" + i, -0.25F * stare + 0.5F * shot + 0.6F * down + Mth.sin(t * 0.09F + i) * 0.07F, 0, 0);
		}
		for (int i = 0; i < 3; i++) {
			turn(m, "tail_" + i, Mth.sin(t * 0.1F - i * 0.8F) * 0.16F + 0.25F, 0, Mth.sin(t * 0.07F - i) * 0.12F);
		}
	}

	/** Le Sphinx aveugle : une statue qui écoute, l'oreille au sable ; il se ramasse, bondit, et s'enfonce s'il s'est trompé. */
	private static void sphinx(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float walk = s.walkAnimationPos * 0.55F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2.2F);
		float wind = ready(s, RaidPose.SLAM_READY);
		boolean slam = s.gesture == RaidPose.SLAM;
		float air = slam ? RaidAnimator.ease(s.gestureTime / 3) * (1 - RaidAnimator.ease((s.gestureTime - 7) / 3)) : 0;
		float land = slam && s.gestureTime > 8 ? RaidAnimator.ease((s.gestureTime - 8) / 3) * (1 - RaidAnimator.ease((s.gestureTime - 22) / 12)) : 0;
		float claw = ready(s, RaidPose.SLASH_READY);
		float swipe = s.gesture == RaidPose.SLASH ? RaidAnimator.ease(s.gestureTime / 5) * (1 - RaidAnimator.ease((s.gestureTime - 10) / 9)) : 0;
		float down = down(s);
		float listen = (1 - Math.max(Math.max(wind, air), Math.max(land, down))) * (1 - amount);
		ModelPart body = m.bone("body");
		body.y += 5 * wind - 2 * air + 4 * land + 7 * down;
		body.xRot += 0.12F * wind - 0.35F * air + 0.2F * land + 0.12F * down;
		body.yRot += -0.5F * claw + 1.1F * swipe;
		ModelPart head = m.bone("head");
		head.zRot += listen * (0.32F * Mth.sin(t * 0.035F)) + down * 0.25F * Mth.sin(t * 0.3F);
		head.xRot += 0.25F * listen + 0.2F * wind - 0.2F * air + 0.35F * down;
		head.yRot += listen * Mth.sin(t * 0.02F) * 0.35F;
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			float step = Mth.sin(walk + (side > 0 ? Mth.PI : 0)) * 0.45F * amount;
			turn(m, "fore_" + n, step - 0.5F * wind - 1.5F * air + 0.35F * land + 0.5F * down + (side < 0 ? -1.2F * claw + 0.2F * swipe : 0), 0, side * (0.12F * land + 0.2F * down));
			turn(m, "paw_" + n, 0.4F * wind + 0.9F * air - 0.5F * land - 0.4F * down, 0, 0);
			turn(m, "hind_" + n, -step + 0.5F * wind + 0.8F * air - 0.1F * down, 0, 0);
			turn(m, "wing_" + n, -0.2F * wind, side * (0.25F * wind + 0.5F * air), side * (0.1F * Mth.sin(t * 0.05F) + 0.9F * air + 0.4F * swipe - 0.2F * down));
			turn(m, "veil_" + n, Mth.sin(t * 0.08F + side) * 0.05F + 0.6F * air, 0, side * 0.12F * air);
		}
		for (int i = 0; i < 3; i++) {
			turn(m, "tail_" + i, 0.12F * Mth.sin(t * 0.06F - i * 0.7F) - 0.3F * wind, 0.22F * Mth.sin(t * 0.05F - i * 0.8F), 0);
		}
	}

	/** Une racine : elle boit, par à-coups. */
	private static void root(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float grow = RaidAnimator.ease(t / 10);
		m.bone("root").y += 26 * (1 - grow);
		turn(m, "seg_0", Mth.sin(t * 0.09F) * 0.1F, 0, Mth.cos(t * 0.07F) * 0.1F);
		turn(m, "seg_1", Mth.sin(t * 0.09F - 0.8F) * 0.15F, 0, Mth.cos(t * 0.07F - 0.8F) * 0.12F);
		turn(m, "seg_2", Mth.sin(t * 0.09F - 1.6F) * 0.2F, 0, Mth.cos(t * 0.07F - 1.6F) * 0.15F);
		float pulse = 1 + 0.12F * Math.max(0, Mth.sin(t * TAU / 20));
		m.bone("sap").xScale = pulse;
		m.bone("sap").zScale = pulse;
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
