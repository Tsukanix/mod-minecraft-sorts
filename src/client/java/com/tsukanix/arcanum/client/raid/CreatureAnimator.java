package com.tsukanix.arcanum.client.raid;

import com.tsukanix.arcanum.creature.GrandBlanc;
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
			case "kite" -> kite(m, s);
			case "shears" -> shears(m, s);
			case "roc" -> roc(m, s);
			case "lamp" -> lamp(m, s);
			case "sleeper" -> sleeper(m, s);
			case "widow" -> widow(m, s);
			case "taper" -> taper(m, s);
			case "scarab" -> scarab(m, s);
			case "eye" -> eye(m, s);
			case "sphinx" -> sphinx(m, s);
			case "palm" -> palm(m, s);
			case "hauler" -> hauler(m, s);
			case "child" -> child(m, s);
			case "ball" -> ball(m, s);
			case "pages" -> pages(m, s);
			case "corrector" -> corrector(m, s);
			case "chapter" -> chapter(m, s);
			case "helm" -> helm(m, s);
			case "trench" -> trench(m, s);
			case "cannon" -> cannon(m, s);
			case "shot" -> ball(m, s);
			case "coat" -> coat(m, s);
			case "fog" -> fog(m, s);
			case "easel" -> easel(m, s);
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

	/** Lanternier : il marche plié sur sa flamme, les mains refermées dessus ; pour frapper, il les ouvre et lève la tête. */
	private static void lamp(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float amount = Math.min(1, s.walkAnimationSpeed * 1.8F);
		float walk = s.walkAnimationPos * 0.7F;
		boolean dark = s.form == 0;
		float wind = ready(s, RaidPose.SLAM_READY);
		float flash = s.gesture == RaidPose.SLAM ? 1 - RaidAnimator.ease((s.gestureTime - 5) / 9) : 0;
		float down = down(s);
		float open = Math.max(wind, flash);
		turn(m, "robe", 0.12F * amount - 0.12F * wind + 0.18F * flash + 0.35F * down, 0, Mth.sin(walk) * 0.07F * amount);
		turn(m, "neck", -0.42F * wind + 0.3F * flash + 0.5F * down + Mth.sin(t * 0.06F) * 0.03F, s.yRot * Mth.DEG_TO_RAD * 0.4F, 0);
		turn(m, "crook", -0.2F * wind + 0.25F * flash + 0.25F * down, 0, 0);
		turn(m, "lamp", 0.42F * wind - 0.4F * flash - 0.8F * down + Mth.sin(t * 0.11F) * 0.07F + 0.2F * amount * Mth.sin(walk * 2), 0, Mth.sin(t * 0.09F) * 0.08F);
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			float shut = dark ? 1 : 0.35F;
			turn(m, "arm_" + n, -0.25F * open + 0.7F * down, side * (0.42F * shut - 1.15F * open), side * -0.35F * open);
			turn(m, "fore_" + n, -0.45F * open, side * (0.85F * shut - 0.9F * open), 0);
		}
		for (int i = 0; i < 8; i++) {
			turn(m, "hem_" + i, 0.1F + 0.3F * amount * Math.max(0, Mth.sin(walk * 2 + i)) + Mth.sin(t * 0.08F + i * 1.7F) * 0.06F, 0, 0);
		}
		ModelPart flame = m.bone("form_1_flame");
		float beat = 1 + Mth.sin(t * 0.7F) * 0.06F + 0.25F * open;
		flame.yScale = beat;
		flame.xScale = 1 + 0.2F * flash;
		flame.zScale = flame.xScale;
	}

	/** Dort-sous-neige : une bosse qui ronfle ; elle tremble, puis se dresse en bâillant. */
	private static void sleeper(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float shake = ready(s, RaidPose.SLAM_READY);
		ModelPart mound = m.bone("form_0_mound");
		float snore = Mth.sin(t * 0.07F);
		mound.yScale = 1 + snore * 0.07F + 0.35F * shake;
		mound.xScale = 1 - snore * 0.02F;
		mound.zRot += Mth.sin(t * 1.9F) * 0.07F * shake;
		mound.xRot += Mth.cos(t * 2.3F) * 0.05F * shake;
		float up = s.gesture == RaidPose.SLAM ? RaidAnimator.ease(s.gestureTime / 5) : 1;
		float roar = s.gesture == RaidPose.SLAM ? 1 - RaidAnimator.ease((s.gestureTime - 6) / 10) : 0;
		float back = ready(s, RaidPose.SLASH_READY);
		float hit = hit(s, RaidPose.SLASH);
		float down = down(s);
		float walk = s.walkAnimationPos * 0.8F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2);
		ModelPart body = m.bone("body");
		body.y += 22 * (1 - up) + Mth.abs(Mth.sin(walk)) * -1.2F * amount + 3 * down;
		body.xRot += -0.35F * roar + 0.25F * down + 0.25F * hit + snore * 0.02F;
		body.yRot += 0.45F * back - 0.7F * hit;
		body.zRot += Mth.sin(walk) * 0.08F * amount + Mth.sin(t * 0.25F) * 0.12F * down;
		turn(m, "head", 0.12F + snore * 0.06F - 0.3F * roar + 0.3F * down, s.yRot * Mth.DEG_TO_RAD * 0.5F, 0.08F * snore + Mth.sin(t * 0.25F) * 0.25F * down);
		turn(m, "jaw", 0.08F + 0.75F * roar + 0.3F * hit + 0.12F * Math.max(0, snore), 0, 0);
		turn(m, "arm_r", -0.2F - 1.6F * back - 0.9F * hit - 2.2F * roar + Mth.sin(walk) * 0.4F * amount, 0, 0.12F + 0.9F * back - 0.4F * hit + 0.4F * roar);
		turn(m, "arm_l", -0.2F - 2.2F * roar - Mth.sin(walk) * 0.4F * amount - 0.3F * hit, 0, -0.12F - 0.4F * roar);
		turn(m, "leg_r", -Mth.sin(walk) * 0.5F * amount, 0, 0);
		turn(m, "leg_l", Mth.sin(walk) * 0.5F * amount, 0, 0);
		for (int i = 0; i < 3; i++) {
			turn(m, "quilt_" + i, 0.08F + Mth.sin(t * 0.07F + i) * 0.04F + 0.3F * roar + 0.15F * amount, 0, 0);
		}
	}

	/** Veuve de glace : elle glisse, sa chaise racle derrière elle. Elle pleure pliée en deux, les mains sur le visage. */
	private static void widow(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float amount = Math.min(1, s.walkAnimationSpeed * 2.5F);
		float breath = ready(s, RaidPose.AIM);
		float blow = s.gesture == RaidPose.SHOOT ? 1 - RaidAnimator.ease((s.gestureTime - 9) / 9) : 0;
		float lift = ready(s, RaidPose.THRUST_READY) + (s.gesture == RaidPose.THRUST ? 0.55F + 0.45F * Mth.cos(s.gestureTime * TAU / 15) : 0);
		float open = ready(s, RaidPose.SLASH_READY);
		float close = hit(s, RaidPose.SLASH);
		float swell = ready(s, RaidPose.SLAM_READY);
		float cry = s.gesture == RaidPose.SLAM ? 1 - RaidAnimator.ease((s.gestureTime - 8) / 12) : 0;
		float call = s.gesture == RaidPose.CALL ? RaidAnimator.ease(s.gestureTime / 10) : 0;
		float weep = Math.max(down(s), s.gesture == RaidPose.SLAM_READY ? 1 - RaidAnimator.ease(s.gestureTime / 12) : 0);
		float sob = weep * Mth.sin(t * 0.55F) * 0.05F;
		float sway = Mth.sin(t * 0.05F);
		ModelPart skirt = m.bone("skirt");
		skirt.xScale = 1 + 0.06F * swell + 0.14F * cry + sway * 0.012F;
		skirt.zScale = skirt.xScale;
		skirt.zRot += sway * 0.02F;
		ModelPart torso = m.bone("torso");
		torso.xRot += 0.12F * amount - 0.35F * breath + 0.55F * blow + 0.6F * weep + sob - 0.35F * swell - 0.2F * cry + 0.35F * close - 0.2F * open;
		torso.zRot += sway * 0.04F;
		turn(m, "head", 0.1F - 0.35F * breath + 0.3F * blow + 0.55F * weep + sob * 2 - 0.5F * cry + s.xRot * Mth.DEG_TO_RAD * 0.4F, s.yRot * Mth.DEG_TO_RAD * 0.6F * (1 - weep), Mth.sin(t * 0.04F) * 0.08F);
		turn(m, "arm_r", 0.15F - 2.3F * lift - 0.6F * open - 1.2F * close - 1.6F * weep - 0.9F * swell - 1.2F * cry, 0, 0.15F + 1.1F * open - 0.5F * close - 0.25F * weep + 0.9F * cry);
		turn(m, "fore_r", -0.25F - 0.3F * lift - 1.35F * weep - 0.4F * close, 0, 0);
		turn(m, "arm_l", -0.3F - 1.3F * breath - 0.8F * blow - 0.6F * open - 1.2F * close - 1.6F * weep - 1.9F * call - 0.9F * swell - 1.2F * cry, 0, -0.15F - 1.1F * open + 0.5F * close + 0.25F * weep - 0.9F * cry);
		turn(m, "fore_l", -0.7F - 0.5F * breath + 0.6F * blow - 0.9F * weep - 0.4F * close + 0.4F * call, 0, 0);
		ModelPart chair = m.bone("chair");
		chair.visible = weep < 0.5F;
		turn(m, "chair", 0.55F * (1 - Math.min(1, lift)) + 0.1F * amount * Mth.sin(t * 0.9F) - 0.6F * lift, 0, 0);
		turn(m, "veil_0", -(torso.xRot + m.bone("head").xRot) * 0.9F, 0, 0); // le voile pend, même quand elle se plie
		for (int i = 0; i < 4; i++) {
			turn(m, "veil_" + i, 0.01F + 0.07F * amount + 0.05F * blow + 0.2F * cry + Mth.sin(t * 0.07F - i * 0.8F) * 0.06F, 0, Mth.sin(t * 0.05F - i * 0.7F) * 0.04F);
		}
		for (int i = 0; i < 8; i++) {
			turn(m, "fringe_" + i, Mth.sin(t * 0.06F + i * 0.8F) * 0.03F + 0.12F * amount + 0.3F * cry, 0, 0);
		}
	}

	/** Feuille folle : une vis de pages ; pliée, un oiseau qui recule avant de filer ; soufflée, un tas par terre. */
	private static void pages(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float down = down(s);
		ModelPart swirl = m.bone("form_0_swirl");
		swirl.y -= 1.5F * (1 - down);
		swirl.yScale = 1 - 0.82F * down;
		swirl.xScale = 1 + 0.7F * down;
		swirl.zScale = swirl.xScale;
		for (int i = 0; i < 18; i++) {
			float fast = (0.16F - i * 0.004F) * (1 - down);
			ModelPart n = m.bone("leaf_" + i);
			n.yRot += t * fast;
			n.y += Mth.sin(t * 0.11F + i * 1.3F) * 0.9F * (1 - down);
			turn(m, "sheet_" + i, Mth.sin(t * 0.23F + i * 2.1F) * 0.35F * (1 - down) + 1.2F * down, Mth.cos(t * 0.17F + i) * 0.3F, Mth.sin(t * 0.19F + i * 0.7F) * 0.25F);
		}
		ModelPart face = m.bone("face");
		face.yRot += s.yRot * Mth.DEG_TO_RAD * 0.4F;
		face.zRot += Mth.sin(t * 0.09F) * 0.14F + 0.5F * down;
		face.xRot += 0.9F * down;
		ModelPart bird = m.bone("form_1_bird");
		float wind = ready(s, RaidPose.AIM);
		float dart = s.gesture == RaidPose.SHOOT ? 1 : 0;
		float born = s.gesture == RaidPose.AIM ? RaidAnimator.ease(s.gestureTime / 6) : 1;
		bird.xScale = 0.3F + 0.7F * born;
		bird.yScale = bird.xScale;
		bird.zScale = bird.xScale;
		bird.z += 5 * wind;
		bird.xRot += -0.3F * wind + 0.1F * dart + Mth.sin(t * 0.13F) * 0.06F;
		bird.zRot += dart * s.gestureTime * 0.63F;
		for (int side = -1; side <= 1; side += 2) {
			float beat = dart > 0 ? 0.1F : wind > 0 ? 0.75F * wind + Mth.sin(t * 1.4F) * 0.12F : 0.15F + Mth.sin(t * 0.45F) * 0.45F;
			turn(m, "wing_" + (side < 0 ? "r" : "l"), 0, side * -0.35F * dart, side * -beat);
		}
		turn(m, "tail", Mth.sin(t * 0.2F) * 0.1F + 0.4F * dart, 0, 0);
		turn(m, "beak", Mth.sin(t * 0.3F) * 0.05F, s.yRot * Mth.DEG_TO_RAD * 0.3F * (1 - wind), 0);
	}

	/** Correcteur : il trottine sur trois plumes, lève la sienne, puis tire un trait. Sonné, son binocle pend. */
	private static void corrector(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float walk = s.walkAnimationPos * 1.1F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2);
		float wind = ready(s, RaidPose.SLASH_READY);
		float cut = hit(s, RaidPose.SLASH);
		float down = down(s);
		ModelPart body = m.bone("body");
		body.y += -Mth.abs(Mth.sin(walk)) * 1.2F * amount + 4 * down;
		body.zRot += Mth.sin(walk) * 0.1F * amount + Mth.sin(t * 0.3F) * 0.1F * down;
		body.xRot += -0.14F * wind + 0.3F * cut + 0.12F * amount;
		body.yRot += 0.35F * wind - 0.55F * cut;
		for (int i = 0; i < 3; i++) {
			turn(m, "leg_" + i, Mth.sin(walk + i * 2.1F) * 0.5F * amount + 0.5F * down, 0, 0);
		}
		turn(m, "head", 0.08F * Mth.sin(t * 0.07F), s.yRot * Mth.DEG_TO_RAD * 0.6F, 0);
		ModelPart specs = m.bone("specs");
		specs.y += 5 * down - 0.6F * wind;
		specs.z -= 1.4F * wind;
		specs.zRot += 0.6F * down;
		turn(m, "brow_r", 0, 0, -0.35F * wind);
		turn(m, "brow_l", 0, 0, 0.35F * wind);
		turn(m, "arm_r", -0.35F - 2.1F * wind - 0.9F * cut + 0.15F * Mth.sin(walk) * amount, 0, 0.2F + 0.5F * wind - 0.7F * cut);
		turn(m, "fore_r", -0.6F + 0.3F * wind + 0.4F * cut, 0, 0);
		turn(m, "quill", -0.75F + 0.35F * wind + 0.5F * cut + 0.04F * Mth.sin(t * 0.1F), 0, 0);
		turn(m, "arm_l", -0.5F - 0.5F * wind + 0.4F * down + 0.12F * Mth.sin(t * 0.4F), 0, -0.25F - 0.3F * cut);
		turn(m, "fore_l", -0.7F * (1 - down), 0, 0);
		for (int i = 0; i < 7; i++) {
			float bend = 0.05F * Mth.sin(t * 0.16F - i * 0.5F) + 0.15F * cut;
			turn(m, "vane_" + i + "_r", bend, 0, 0);
			turn(m, "vane_" + i + "_l", bend, 0, 0);
		}
	}

	/** Chapitre manquant : ses plats respirent ; il s'ouvre grand pour lire, se referme pour mordre, et bâille quand il déborde. */
	private static void chapter(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float amount = Math.min(1, s.walkAnimationSpeed * 2.5F);
		float open = ready(s, RaidPose.SLAM_READY);
		float shut = s.gesture == RaidPose.SLAM ? RaidAnimator.ease(s.gestureTime / 2) * (1 - RaidAnimator.ease((s.gestureTime - 9) / 11)) : 0;
		float read = Math.max(ready(s, RaidPose.AIM), s.gesture == RaidPose.SHOOT ? 1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 8) / 8) : 0);
		float tear = ready(s, RaidPose.THRUST_READY);
		float fling = hit(s, RaidPose.THRUST);
		float down = down(s);
		float breath = Mth.sin(t * 0.055F);
		ModelPart body = m.bone("body");
		body.y += breath * 0.8F - 3 * read + 5 * down;
		body.zRot += Mth.sin(t * 0.04F) * 0.035F + Mth.sin(t * 0.13F) * 0.1F * down + Mth.sin(t * 0.3F) * 0.05F * amount;
		body.xRot += 0.08F * amount - 0.16F * open + 0.3F * shut - 0.12F * read + 0.25F * fling - 0.5F * down;
		float spread = 0.07F * breath - 0.35F * open + 1.15F * shut - 0.3F * read - 0.2F * tear + 0.25F * fling - 0.45F * down;
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			turn(m, "cover_" + n, 0, side * -spread, 0);
			for (int i = 0; i < 4; i++) {
				float flutter = Mth.sin(t * (0.09F + 0.5F * read + 0.3F * down) + i * 1.4F + side) * (0.05F + 0.12F * read + 0.2F * down);
				turn(m, "page_" + n + i, 0, side * -(spread * (0.95F - i * 0.13F) + flutter), 0);
			}
			for (int i = 0; i < 9; i++) {
				turn(m, "stub_" + n + i, 0, side * (-0.45F * shut + 0.3F * open + 0.2F * read) + Mth.sin(t * 0.12F + i * 1.9F) * 0.08F, 0);
			}
			turn(m, "clasp_" + n, Mth.sin(t * 0.08F + side) * 0.1F, side * (Mth.sin(t * 0.07F) * 0.2F - 0.5F * open), 0);
		}
		for (int i = 0; i < 7; i++) {
			turn(m, "hem_" + i, Mth.sin(t * 0.08F + i * 1.7F) * 0.12F - 0.25F * amount, 0, 0);
		}
		for (int i = 0; i < 6; i++) {
			turn(m, "ribbon_" + i, Mth.sin(t * 0.09F - i * 0.7F) * 0.1F - 0.12F * read, 0, Mth.sin(t * 0.06F - i * 0.9F) * 0.09F);
		}
		ModelPart ink = m.bone("ink");
		ink.xScale = 1 + 0.05F * Mth.sin(t * 0.1F);
		ink.zScale = 1 - 0.05F * Mth.sin(t * 0.1F);
		for (int i = 0; i < 5; i++) {
			ModelPart mark = m.bone("form_" + (i + 1) + "_mark");
			mark.z -= 2 * read - 6 * shut;
			mark.xScale = 1 + 0.07F * Mth.sin(t * 0.15F) + 0.45F * read - 0.6F * shut;
			mark.yScale = mark.xScale;
			turn(m, "glyph_" + i, 0, 0, Mth.sin(t * 0.05F) * 0.1F + read * t * 0.12F);
		}
	}

	/** Cierge : seule la flamme vit. */
	private static void taper(RaidModel m, RaidRenderState s) {
		ModelPart flame = m.bone("form_1_flame");
		flame.yScale = 1 + Mth.sin(s.ageInTicks * 0.5F) * 0.1F + Mth.sin(s.ageInTicks * 0.83F) * 0.07F;
		flame.zRot += Mth.sin(s.ageInTicks * 0.21F) * 0.12F;
		flame.yRot += s.ageInTicks * 0.05F;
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

	/** Main perdue : elle trotte sur ses doigts ; elle se cabre, s'abat à plat ; retournée, elle gigote comme un scarabée. */
	private static void palm(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float walk = s.walkAnimationPos * 1.4F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2);
		float rear = ready(s, RaidPose.SLAM_READY);
		boolean slam = s.gesture == RaidPose.SLAM;
		float fly = slam ? 1 - RaidAnimator.ease((s.gestureTime - 6) / 3) : 0;
		float flat = slam ? RaidAnimator.ease((s.gestureTime - 6) / 3) * (1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 8) / 8)) : 0;
		float over = down(s);
		float open = Math.max(rear, Math.max(fly, flat));
		ModelPart hand = m.bone("hand");
		hand.y += -3 * rear + 7.5F * flat - 1.5F * over + Mth.sin(walk * 2) * 0.8F * amount + Mth.sin(t * 0.08F) * 0.4F;
		hand.xRot += -0.85F * rear - 0.45F * fly + Mth.sin(t * 1.7F) * 0.03F * rear;
		hand.zRot += Mth.PI * over + Mth.sin(t * 0.35F) * 0.12F * over + Mth.sin(walk) * 0.06F * amount;
		for (int i = 0; i < 5; i++) {
			float step = Mth.sin(walk + i * 1.9F);
			float itch = Mth.sin(t * 0.8F + i * 1.3F) * over;
			float spread = i < 4 ? (1.5F - i) * 0.12F : 0.25F;
			turn(m, "finger_" + i, (i < 4 ? 0.52F : 0) * flat - 0.2F * rear + 0.3F * step * amount + 0.35F * itch, spread * open, 0);
			turn(m, "tip_" + i, (i < 4 ? -1.52F : -0.7F) * open - 0.25F * step * amount - 0.5F * over + 0.4F * itch, 0, 0);
		}
		if (amount < 0.1F && open == 0 && over == 0) { // elle s'impatiente : les doigts tambourinent
			for (int i = 0; i < 4; i++) {
				turn(m, "finger_" + i, -0.22F * Math.max(0, Mth.sin(t * 0.35F - i * 0.7F) - 0.4F), 0, 0);
			}
		}
		turn(m, "shackle", 0.3F * Mth.sin(t * 0.12F) + 0.5F * rear, 0, 0.3F * amount * Mth.sin(walk));
	}

	/** Porte-chaînes : tout son poids est derrière quand il tire ; si la chaîne casse, il part à la renverse. */
	private static void hauler(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float walk = s.walkAnimationPos * 0.8F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2);
		float wind = ready(s, RaidPose.THRUST_READY);
		float lift = ready(s, RaidPose.SLAM_READY);
		float smash = hit(s, RaidPose.SLAM);
		float down = down(s);
		int out = s.form;
		float cast = Math.min(1, out / 3F);
		float haul = cast > 0 && s.gesture != RaidPose.THRUST ? 1 : 0;
		float tug = haul * Mth.sin(t * 0.6F) * 0.08F;
		ModelPart body = m.bone("body");
		body.xRot += -0.35F * wind + 0.25F * cast - 0.65F * haul + tug - 0.45F * lift + 0.75F * smash - 1.5F * down;
		body.y += 5 * down + Mth.abs(Mth.sin(walk)) * -0.8F * amount;
		body.z += 4 * down;
		body.yRot += 0.5F * wind - 0.25F * cast;
		body.zRot += Mth.sin(walk) * 0.07F * amount;
		turn(m, "head", 0.1F * Mth.sin(t * 0.06F) + 0.35F * smash - 0.2F * lift + 0.3F * haul, s.yRot * Mth.DEG_TO_RAD * 0.5F, 0.4F * down * Mth.sin(t * 0.3F));
		turn(m, "lock", 0.14F * Mth.sin(t * 0.13F) + 0.25F * amount * Mth.sin(walk * 2) - 0.6F * lift, 0, 0.12F * Mth.sin(t * 0.09F) + 0.5F * down * Mth.sin(t * 0.5F));
		turn(m, "arm_r", 0.3F * Mth.sin(walk) * amount + 1.3F * wind - 1.55F * cast + 0.4F * haul - 0.6F * lift + 0.5F * smash - 0.8F * down, 0, 0.3F * wind + 0.9F * down);
		turn(m, "fore_r", -0.5F * wind + 0.35F * cast - 0.5F * haul, 0, 0);
		turn(m, "arm_l", -0.3F * Mth.sin(walk) * amount - 1.0F * haul - 0.6F * lift + 0.5F * smash - 0.8F * down, 0.5F * haul, -0.9F * down);
		turn(m, "fore_l", -0.6F * haul, 0, 0);
		turn(m, "anchor", 0.2F * Mth.sin(walk + 1) * amount + 0.05F * Mth.sin(t * 0.1F), 0, 0);
		m.bone("hook").visible = out == 0;
		turn(m, "leg_r", -Mth.sin(walk) * 0.6F * amount - 0.5F * haul - 1.2F * down + 0.15F * down * Mth.sin(t * 0.6F), 0, 0.2F * down);
		turn(m, "leg_l", Mth.sin(walk) * 0.6F * amount + 0.35F * haul - 1.2F * down - 0.15F * down * Mth.sin(t * 0.6F), 0, -0.2F * down);
		for (int i = 0; i < 22; i++) {
			ModelPart link = m.bone("link_" + i);
			link.visible = i < out;
			link.y += haul > 0 ? 0 : Mth.sin(i * 0.8F + t) * 0.8F * Math.min(1, i / 4F);
		}
	}

	/** L'Orphelin : il marche comme on marche à quatre ans, les bras un peu écartés. Assis, il se frotte les yeux. */
	private static void child(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float walk = s.walkAnimationPos * 0.35F;
		float amount = Math.min(1, s.walkAnimationSpeed * 1.6F);
		float pick = s.gesture == RaidPose.AIM ? Mth.sin(Mth.PI * RaidAnimator.ease(s.gestureTime / s.gestureLength / 0.8F)) : 0;
		float held = s.gesture == RaidPose.AIM ? RaidAnimator.ease(s.gestureTime / s.gestureLength * 2 - 1) : s.gesture == RaidPose.SHOOT ? 1 - RaidAnimator.ease((s.gestureTime - 9) / 3) : 0;
		float follow = s.gesture == RaidPose.SHOOT ? RaidAnimator.ease((s.gestureTime - 9) / 3) * (1 - RaidAnimator.ease((s.gestureTime - 14) / 12)) : 0;
		float rage = ready(s, RaidPose.SLAM_READY);
		float stamp = hit(s, RaidPose.SLAM);
		float ask = ready(s, RaidPose.THRUST_READY);
		boolean hops = s.gesture == RaidPose.THRUST;
		float beat = hops ? Mth.sin(Mth.PI * (s.gestureTime % 16) / 16) : 0;
		float fall = s.gesture == RaidPose.FALL ? RaidAnimator.ease(s.gestureTime / s.gestureLength) : 0;
		float sit = s.form == 1 ? 1 : fall * fall * fall;
		float wobble = fall * (1 - sit) * Mth.sin(t * 0.9F);
		float sob = s.form == 1 ? Mth.sin(t * 0.7F) * 0.05F : 0;
		ModelPart root = m.bone("root");
		root.y += 46 * sit - (hops ? 0 : Mth.abs(Mth.sin(walk)) * 2.5F * amount);
		root.zRot += Mth.sin(walk) * 0.05F * amount + 0.1F * wobble;
		turn(m, "body", 0.04F + 0.75F * pick - 0.22F * held + 0.35F * follow - 0.12F * rage + 0.2F * stamp + 0.08F * sit + sob, 0.35F * held - 0.3F * follow, Mth.sin(t * 0.04F) * 0.015F);
		turn(m, "head", -0.3F * pick + 0.1F * held + 0.3F * rage * Mth.sin(t * 0.8F) * 0 + 0.3F * sit + sob * 1.6F - 0.1F * ask + s.xRot * Mth.DEG_TO_RAD * 0.5F * (1 - sit),
			s.yRot * Mth.DEG_TO_RAD * 0.6F * (1 - sit) + 0.35F * rage * Mth.sin(t * 0.7F), Mth.sin(t * 0.035F) * 0.05F + 0.12F * ask);
		float swing = Mth.sin(walk) * 0.45F * amount;
		turn(m, "arm_r", swing - 0.9F * pick - 2.75F * held - 0.6F * follow - 0.5F * rage + 0.4F * stamp - 1.35F * sit + 0.5F * wobble, 0,
			0.12F + 0.5F * rage + 0.8F * beat + 0.4F * ask - 0.42F * sit);
		turn(m, "fore_r", -0.25F * amount - 0.3F * held - 0.9F * rage - 1.55F * sit + sob * 3, 0, 0);
		turn(m, "arm_l", -swing * 0.5F - 0.35F * held - 0.4F * rage + 0.3F * stamp - 0.5F * wobble + 0.25F * sit, 0, -0.14F - 0.45F * rage - 0.8F * beat - 0.4F * ask - 0.35F * sit);
		turn(m, "fore_l", -0.15F * amount - 0.6F * rage - 0.3F * sit, 0, 0);
		float still = -(m.bone("arm_l").xRot + m.bone("fore_l").xRot + m.bone("body").xRot);
		turn(m, "leash", still * 0.85F + 0.12F * Mth.sin(walk + 1) * amount + 0.03F * Mth.sin(t * 0.06F), 0, 0.2F * beat);
		m.bone("house").visible = true;
		m.bone("rock").visible = s.gesture == RaidPose.AIM && s.gestureTime > s.gestureLength * 0.4F || s.gesture == RaidPose.SHOOT && s.gestureTime < 10;
		turn(m, "leg_r", -Mth.sin(walk) * 0.5F * amount - 1.5F * sit - 1.1F * rage + 0.1F * stamp - 0.25F * wobble, 0.25F * sit, 0);
		turn(m, "shin_r", 0.35F * amount * Math.max(0, Mth.sin(walk + 1)) + 1.1F * rage + 0.35F * fall * (1 - sit) + 0.1F * sit, 0, 0);
		turn(m, "leg_l", Mth.sin(walk) * 0.5F * amount - 1.5F * sit - 0.5F * (hops ? 1 : ask) + 0.25F * wobble, -0.25F * sit, 0);
		turn(m, "shin_l", 0.35F * amount * Math.max(0, -Mth.sin(walk + 1)) + 1.5F * (hops ? 1 : ask) + 0.35F * fall * (1 - sit) + 0.1F * sit, 0, 0);
	}

	/** Casque vide : il marche au pas, tout d'un bloc ; la visière se lève, et il n'y a personne. */
	private static void helm(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float walk = s.walkAnimationPos * 0.9F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2.6F);
		float open = s.gesture == RaidPose.CALL ? RaidAnimator.ease(s.gestureTime / s.gestureLength / 0.5F)
			: s.gesture == RaidPose.SHOOT ? 1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 5) / 4) : 0;
		float lean = s.gesture == RaidPose.CALL ? RaidAnimator.ease(s.gestureTime / s.gestureLength) : 0;
		float blow = s.gesture == RaidPose.SHOOT ? 1 - RaidAnimator.ease((s.gestureTime - 12) / 10) : 0;
		float lift = ready(s, RaidPose.SLAM_READY);
		float smash = hit(s, RaidPose.SLAM);
		float shiver = s.form == 2 ? Mth.sin(t * 2.1F) * 0.03F : 0;
		ModelPart body = m.bone("body");
		body.y += -Mth.abs(Mth.sin(walk)) * 1.2F * amount + Mth.sin(t * 0.07F) * 0.4F + 2 * smash;
		body.zRot += Mth.sin(walk) * 0.08F * amount + shiver;
		body.xRot += -0.18F * lean + 0.3F * blow - 0.2F * lift + 0.35F * smash;
		turn(m, "head", -0.2F * lean + 0.2F * blow + 0.15F * smash + s.xRot * Mth.DEG_TO_RAD * 0.3F, s.yRot * Mth.DEG_TO_RAD * 0.5F, -Mth.sin(walk) * 0.05F * amount + shiver);
		turn(m, "visor", -2.0F * open - 0.05F * Mth.abs(Mth.sin(walk * 2)) * amount, 0, 0);
		turn(m, "flower", 0.1F * Mth.sin(t * 0.09F) + 0.3F * blow * Mth.sin(t * 1.1F), 0, 0.12F * Mth.sin(t * 0.07F));
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			float step = side * Mth.sin(walk);
			ModelPart boot = m.bone("boot_" + n);
			boot.y -= Math.max(0, step) * 3.5F * amount;
			boot.z += side * Mth.cos(walk) * 4 * amount;
			boot.xRot += Math.max(0, step) * -0.3F * amount;
			turn(m, "arm_" + n, -step * 0.4F * amount - 2.4F * lift - 0.9F * smash - 0.3F * blow, 0, side * (-0.1F - 0.15F * lift + 0.35F * lean));
			m.bone("arm_" + n).y += -7 * lift + 7 * smash + Mth.sin(t * 0.08F + side) * 0.5F;
		}
	}

	/** Gueule de tranchée : sous terre, un dos de boue et son périscope ; ouverte à plat ; puis refermée d'un coup. */
	private static void trench(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		boolean wide = s.gesture == RaidPose.CALL || s.gesture == RaidPose.SHIFT || s.gesture == RaidPose.STUNNED;
		float out;
		float shut;
		if (s.gesture == RaidPose.SLAM_READY || s.gesture == RaidPose.CALL) {
			out = RaidAnimator.ease(s.gestureTime / 9);
			shut = 1 - RaidAnimator.ease((s.gestureTime - 2) / 9);
		} else if (s.gesture == RaidPose.SLAM) {
			out = 1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 10) / 10);
			shut = RaidAnimator.ease(s.gestureTime / 2);
		} else if (wide) {
			out = 1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 8) / 8);
			shut = 0;
		} else {
			out = 0;
			shut = 1;
		}
		float gag = s.gesture == RaidPose.STUNNED ? Mth.sin(t * 0.9F) : 0;
		float chew = s.gesture == RaidPose.SLAM && s.gestureTime > 6 ? Mth.sin(t * 0.55F) * 0.07F : 0;
		m.bone("jaws").visible = out > 0.02F;
		m.bone("jaws").y += 26 * (1 - out);
		turn(m, "jaw_r", 0, 0, 1.36F * shut + 0.12F * (1 - shut) + chew + 0.14F * gag * out);
		turn(m, "jaw_l", 0, 0, -1.36F * shut - 0.12F * (1 - shut) - chew + 0.14F * gag * out);
		turn(m, "tongue", -0.12F * (1 - shut) - 0.12F * Mth.sin(t * 0.2F) * (1 - shut) - 0.5F * Math.abs(gag), 0, 0.1F * Mth.sin(t * 0.13F) * (1 - shut));
		ModelPart mound = m.bone("mound");
		mound.y += 6 * out + Mth.sin(t * 0.3F) * 0.4F;
		mound.visible = out < 0.9F;
		ModelPart scope = m.bone("scope");
		scope.y += 3 * out + Mth.sin(t * 0.11F) * 1.2F + 5 * (s.gesture == RaidPose.SLAM ? 1 : 0);
		turn(m, "scope", 0.35F * shut * out, 0, 0.3F * gag);
		turn(m, "lens", 0, wide ? 0 : s.yRot * Mth.DEG_TO_RAD * 0.8F + Mth.sin(t * 0.05F) * 0.5F, 0);
		m.bone("lens").xRot += s.gesture == RaidPose.CALL || s.gesture == RaidPose.SHIFT ? -0.9F : 0;
	}

	/** Le Canon sourd : quatre pas lourds ; la mèche brûle, il recule sous son propre tir ; son boulet revenu, il s'assoit. */
	private static void cannon(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float walk = s.walkAnimationPos * 0.6F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2.4F);
		float aim = s.gesture == RaidPose.AIM ? RaidAnimator.ease(s.gestureTime / s.gestureLength) : s.gesture == RaidPose.SHOOT && s.gestureTime < 14 ? 1 : 0;
		float kick = s.gesture == RaidPose.SHOOT ? RaidAnimator.ease((s.gestureTime - 14) / 2) * (1 - RaidAnimator.ease((s.gestureTime - 18) / 18)) : 0;
		boolean sky = s.gesture == RaidPose.THRUST;
		float up = ready(s, RaidPose.THRUST_READY) + (sky ? 1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 9) / 9) : 0);
		float pump = sky && s.gestureTime < 27 ? 1 - RaidAnimator.ease((s.gestureTime % 9) / 6) : 0;
		float rear = ready(s, RaidPose.SLAM_READY);
		float slam = hit(s, RaidPose.SLAM);
		float down = down(s);
		ModelPart body = m.bone("body");
		body.y += -Mth.abs(Mth.sin(walk)) * 1.6F * amount + 9 * down + 3 * kick + 2 * pump;
		body.z += 9 * kick;
		body.zRot += Mth.sin(walk) * 0.05F * amount + 0.06F * down * Mth.sin(t * 0.35F);
		body.xRot += -0.42F * rear + 0.12F * slam - 0.16F * kick - 0.24F * down;
		turn(m, "barrel", s.xRot * Mth.DEG_TO_RAD * 0.4F * (1 - down) - 1.05F * up + 0.25F * pump - 0.12F * kick + 0.42F * down + 0.3F * rear + Mth.sin(t * 0.05F) * 0.02F + (aim > 0 ? Mth.sin(t * 1.6F) * 0.012F * aim : 0), 0,
			0.05F * down * Mth.sin(t * 1.2F) * Math.max(0, 1 - s.gestureTime / 60));
		m.bone("spark").visible = aim > 0 || s.gesture == RaidPose.THRUST_READY;
		m.bone("fuse").yScale = 1 - 0.75F * (s.gesture == RaidPose.SHOOT || sky ? 1 - RaidAnimator.ease((s.gestureTime - 30) / 14) : aim);
		turn(m, "rag_r", 0.2F * Mth.sin(t * 0.1F), 0, 0.12F * Mth.sin(t * 0.08F) + 0.4F * kick);
		turn(m, "rag_l", 0.2F * Mth.sin(t * 0.1F + 1), 0, 0.12F * Mth.sin(t * 0.08F + 1) - 0.4F * kick);
		turn(m, "wheel_r", walk * 0.25F, 0, 0);
		turn(m, "wheel_l", walk * 0.25F, 0, 0);
		for (int i = 0; i < 4; i++) {
			boolean front = i < 2;
			float step = Mth.sin(walk + (i == 0 || i == 3 ? 0 : Mth.PI));
			float bend = Math.max(0, Mth.cos(walk + (i == 0 || i == 3 ? 0 : Mth.PI)));
			turn(m, "leg_" + i, step * 0.42F * amount + (front ? -0.85F * rear - 0.5F * down + 0.25F * kick : 0.42F * rear - 0.7F * down + 0.35F * kick), 0, 0);
			turn(m, "shin_" + i, bend * 0.5F * amount + (front ? 1.1F * rear + 0.7F * down : 0.9F * down), 0, 0);
		}
	}

	/** Un rocher qui tourne en l'air. */
	private static void ball(RaidModel m, RaidRenderState s) {
		turn(m, "ball", s.ageInTicks * 0.35F, 0, s.ageInTicks * 0.13F);
	}

	/** Sans-visage : il glisse, penche la tête comme pour se rappeler, puis tend les mains vers un visage. */
	private static void coat(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float amount = Math.min(1, s.walkAnimationSpeed * 2);
		float ask = ready(s, RaidPose.THRUST_READY);
		float grab = s.gesture == RaidPose.THRUST ? 1 - RaidAnimator.ease((s.gestureTime - 8) / 10) : 0;
		float reach = Math.max(ask * 0.75F, grab);
		m.bone("coat").y += Mth.sin(t * 0.09F) * 0.8F - 1.5F * grab;
		turn(m, "coat", 0.12F * amount - 0.12F * ask + 0.5F * grab, 0, Mth.sin(t * 0.05F) * 0.03F);
		turn(m, "head", s.xRot * Mth.DEG_TO_RAD * 0.4F - 0.4F * grab, s.yRot * Mth.DEG_TO_RAD * 0.7F, Mth.sin(t * 0.045F) * 0.16F + 0.3F * ask);
		turn(m, "skirt_0", 0.18F * amount + 0.35F * grab + Mth.sin(t * 0.11F) * 0.05F, 0, 0);
		turn(m, "skirt_1", 0.22F * amount + 0.4F * grab + Mth.sin(t * 0.11F - 0.8F) * 0.08F, 0, 0);
		for (int i = 0; i < 4; i++) {
			turn(m, "hem_" + i, Mth.sin(t * 0.17F + i * 1.7F) * 0.25F + 0.4F * amount, 0, 0);
		}
		for (int side = -1; side <= 1; side += 2) {
			String name = side < 0 ? "r" : "l";
			turn(m, "arm_" + name, -1.55F * reach + Mth.sin(t * 0.07F + side) * 0.06F, side * 0.22F * reach, side * 0.05F);
			turn(m, "fore_" + name, 0.05F * reach - 0.15F * (1 - reach), 0, 0);
			turn(m, "hand_" + name, -0.5F * ask + Mth.sin(t * 0.2F + side) * 0.1F, 0, side * 0.15F * reach);
		}
	}

	/** Brume d'oubli : les objets tournent dedans ; serrée, tout se ramasse ; levée par l'aube, tout tombe par terre. */
	private static void fog(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float call = ready(s, RaidPose.CALL);
		float in = s.gesture == RaidPose.SLAM ? RaidAnimator.ease(s.gestureTime / 4) * (1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 12) / 12)) : 0;
		float down = down(s);
		float wide = 1 + 0.45F * call - 0.6F * in;
		for (int i = 0; i < 11; i++) {
			ModelPart p = m.bone("puff_" + i);
			float size = (1 + 0.08F * Mth.sin(t * 0.06F + i * 1.3F) - 0.25F * call + 0.1F * in) * (1 - 0.85F * down);
			p.x *= wide;
			p.z *= wide;
			p.y += Mth.sin(t * 0.05F + i * 2.1F) * 1.2F - 9 * in * (i % 3) / 2F + 4 * down;
			p.yRot += t * (i % 2 == 0 ? 0.008F : -0.006F);
			p.xScale = p.zScale = size;
			p.yScale = size * (1 - 0.25F * call + 0.5F * in);
		}
		for (int i = 0; i < 5; i++) {
			ModelPart p = m.bone("thing_" + i);
			float a = t * (0.03F + 0.12F * call) + i * TAU / 5;
			float far = (13 - 6 * in + 5 * call) * (1 - 0.35F * down);
			p.x += Mth.cos(a) * far;
			p.z += Mth.sin(a) * far;
			p.y += (Mth.sin(t * 0.08F + i * 1.9F) * 3 + (i % 2) * 4 - 6 * call) * (1 - down) + 15 * down;
			p.yRot += -a + t * 0.02F;
			p.xRot += Mth.sin(t * 0.05F + i) * 0.4F * (1 - down) + 1.5F * down;
			p.zRot += Mth.cos(t * 0.04F + i * 2) * 0.4F * (1 - down);
		}
	}

	/** Le Grand Blanc : trois jambes de bois, et une toile qu'il penche comme un visage. Pleine de couleurs, il s'écroule sur le dos. */
	private static void easel(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float walk = s.walkAnimationPos * 0.7F;
		float amount = Math.min(1, s.walkAnimationSpeed * 2);
		float lean = ready(s, RaidPose.SLAM_READY);
		float flop = s.gesture == RaidPose.SLAM ? RaidAnimator.ease(s.gestureTime / 3) * (1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 14) / 14)) : 0;
		float dip = ready(s, RaidPose.AIM);
		float fling = s.gesture == RaidPose.SHOOT && s.gestureTime < 40 ? Mth.sin(Mth.PI * (s.gestureTime % 12) / 12) : 0;
		float sweep = ready(s, RaidPose.CALL);
		float wipe = s.gesture == RaidPose.SHIFT ? 1 - RaidAnimator.ease(s.gestureTime / s.gestureLength) : 0;
		float down = down(s);
		ModelPart frame = m.bone("frame");
		frame.y += -Mth.abs(Mth.sin(walk)) * 2 * amount + 34 * down + 10 * flop - 2 * sweep;
		frame.zRot += Mth.sin(walk) * 0.07F * amount;
		frame.xRot += -0.18F * lean + 0.55F * flop - 0.25F * down;
		ModelPart board = m.bone("board");
		board.xRot += -0.12F * lean + 0.95F * flop - 0.95F * down + Mth.sin(t * 0.05F) * 0.02F;
		board.yRot += s.yRot * Mth.DEG_TO_RAD * 0.25F * (1 - down) + 0.5F * Mth.sin(t * 0.5F) * 0.3F * sweep;
		board.zRot += Mth.sin(t * 0.04F) * 0.05F * (1 - down) + 0.12F * down;
		turn(m, "leg_r", Mth.sin(walk) * 0.35F * amount - 0.5F * flop + 0.9F * down, 0, 0.9F * down);
		turn(m, "leg_l", -Mth.sin(walk) * 0.35F * amount - 0.5F * flop + 0.7F * down, 0, -0.9F * down);
		turn(m, "leg_b", -Mth.cos(walk) * 0.2F * amount + 0.25F * lean - 0.35F * flop + 0.9F * down, 0, 0);
		turn(m, "shin_r", 0.4F * amount * Math.max(0, -Mth.sin(walk + 0.8F)) + 0.2F * down, 0, 0);
		turn(m, "shin_l", 0.4F * amount * Math.max(0, Mth.sin(walk + 0.8F)) - 0.3F * down, 0, 0);
		turn(m, "arm_r", -0.5F * dip - 2.4F * fling - 1.1F * sweep - 0.8F * flop + Mth.sin(walk) * 0.3F * amount + 0.3F * down, 0, 0.1F + 1.2F * sweep * (0.6F + 0.4F * Mth.sin(t * 0.5F)) + 1.5F * wipe + 0.5F * lean + 0.8F * down);
		turn(m, "fore_r", -0.4F * dip + 0.3F * fling, 0, 0);
		turn(m, "arm_l", -0.9F * dip - 0.5F * sweep - 0.8F * flop - Mth.sin(walk) * 0.3F * amount + 0.2F * down, 0, -0.1F - 0.9F * sweep - 1.2F * wipe - 0.5F * lean - 0.9F * down);
		turn(m, "bucket", 0.12F * Mth.sin(t * 0.1F) + 0.3F * amount * Mth.sin(walk + 1), 0, 0);
		for (int place = 0; place < GrandBlanc.SPOTS; place++) {
			int e = GrandBlanc.spot(s.form, place) - 1;
			for (int i = 0; i < 10; i++) {
				m.bone("spot_" + place + "_" + i).visible = i == e;
			}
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

	/** Volevent : tout en toile. Il bat, il ondule ; quand il se cabre, il se tend ; en piqué, il est droit comme une flèche. */
	private static void kite(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float lean = ready(s, RaidPose.THRUST_READY);
		float dive = s.gesture == RaidPose.THRUST ? RaidAnimator.ease(s.gestureTime / 2) * (1 - RaidAnimator.ease((s.gestureTime - 9) / 4)) : 0;
		float down = down(s);
		boolean torn = s.form == 1;
		ModelPart body = m.bone("body");
		body.xRot += Mth.sin(t * 0.13F) * 0.12F - 0.55F * lean + 1.75F * dive - 1.2F * down + 0.25F * Math.min(1, s.walkAnimationSpeed * 2);
		body.zRot += Mth.sin(t * 0.17F) * (torn ? 0.4F : 0.16F) + (lean > 0 ? Mth.sin(t * 1.9F) * 0.06F : 0);
		body.y += Mth.sin(t * 0.21F) * 0.8F + 9 * down;
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			float flap = Mth.sin(t * (torn ? 1.1F : 0.55F) + (torn && side > 0 ? 1.4F : 0)) * (0.2F + 0.1F * lean) * (1 - dive);
			turn(m, "wing_" + n, 0, side * (0.22F + flap + 0.35F * dive - 0.2F * lean), 0);
			turn(m, "ribbon_" + n, 0.3F + Mth.sin(t * 0.3F + side) * 0.35F, 0, Mth.sin(t * 0.23F + side) * 0.3F);
			turn(m, "streamer_" + n, Mth.sin(t * 0.3F - 1 + side) * 0.5F, 0, 0);
		}
		for (int i = 0; i < 6; i++) {
			turn(m, "tail_" + i, (i == 0 ? 0.45F : 0.08F) * (1 - dive) + Mth.sin(t * 0.26F - i * 0.8F) * 0.13F, 0, Mth.sin(t * 0.2F - i * 0.9F) * 0.22F * (1 - 0.7F * dive));
		}
		turn(m, "string", Mth.sin(t * 0.19F) * 0.2F + 0.8F * dive, 0, Mth.sin(t * 0.15F) * 0.2F);
		turn(m, "string_1", Mth.sin(t * 0.19F - 0.9F) * 0.4F, 0, Mth.sin(t * 0.15F - 0.9F) * 0.3F);
	}

	/** Coupe-corde : ses lames s'ouvrent quand il vise et claquent quand il tombe. Posé, il souffle, les ailes à demi ouvertes. */
	private static void shears(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		float aim = ready(s, RaidPose.AIM);
		float fall = s.gesture == RaidPose.THRUST ? RaidAnimator.ease(s.gestureTime / 2) * (1 - RaidAnimator.ease((s.gestureTime - 6) / 3)) : 0;
		boolean lift = s.gesture == RaidPose.SLAM;
		float down = down(s);
		float beat = Mth.sin(t * (lift ? 0.85F : aim > 0 ? 0.7F : 0.38F));
		float wide = (lift ? 0.75F : 0.45F) * (1 - fall) * (1 - down);
		ModelPart body = m.bone("body");
		body.y += -beat * 1.2F * (1 - down) + 1.5F * down;
		body.xRot += -0.35F * aim + 1.1F * fall - 0.25F * down + down * Mth.sin(t * 0.45F) * 0.04F;
		turn(m, "neck", 0.55F * aim - 0.5F * fall - 0.55F * down + beat * 0.05F, 0, 0);
		turn(m, "head", 0.35F * aim + 0.35F * down + s.xRot * Mth.DEG_TO_RAD * 0.3F, s.yRot * Mth.DEG_TO_RAD * 0.4F, 0);
		float open = 0.06F + 0.42F * aim + (aim > 0 ? Mth.sin(t * 0.6F) * 0.05F : 0) + 0.3F * down * Math.max(0, Mth.sin(t * 0.45F));
		if (s.gesture == RaidPose.THRUST) {
			open = 0.45F * (1 - RaidAnimator.ease((s.gestureTime - 5) / 2));
		}
		turn(m, "blade_up", -open, 0, 0);
		turn(m, "blade_down", open, 0, 0);
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			turn(m, "wing_" + n, 0, side * (-0.7F * fall - 0.55F * down), side * (-0.15F - beat * wide + 0.5F * down));
			turn(m, "tip_" + n, 0, side * (-0.6F * fall - 1.5F * down), side * (0.1F - Mth.sin(t * (lift ? 0.85F : 0.38F) - 0.8F) * wide * 0.8F));
			turn(m, "leg_" + n, (lift ? 0 : 0.7F) * (1 - down) - 0.5F * aim - 0.3F * down - 0.8F * fall, 0, side * -0.06F);
			turn(m, "claw_" + n, 0.4F * aim, 0, 0);
			turn(m, "cord_" + n, Mth.sin(t * 0.2F + side) * 0.3F, 0, Mth.sin(t * 0.16F + side) * 0.2F);
		}
		turn(m, "tail", -0.3F * aim + 0.3F * down + beat * 0.08F, 0, 0);
	}

	/** Le Roc des îles : de longs battements. Pris au sol, il s'étale et tire sur ses serres ; les ailes nues, il marche. */
	private static void roc(RaidModel m, RaidRenderState s) {
		float t = s.ageInTicks;
		boolean bare = s.form == 3;
		float call = ready(s, RaidPose.AIM) + (s.gesture == RaidPose.SHOOT ? 1 - RaidAnimator.ease((s.gestureTime - s.gestureLength + 12) / 12) : 0);
		float stare = ready(s, RaidPose.THRUST_READY);
		float fall = s.gesture == RaidPose.THRUST ? 1 - RaidAnimator.ease((s.gestureTime - 9) / 6) : 0;
		float down = down(s);
		float gust = ready(s, RaidPose.SLASH_READY);
		float blown = hit(s, RaidPose.SLASH);
		float crouch = ready(s, RaidPose.SLAM_READY);
		float hop = s.gesture == RaidPose.SLAM ? 1 - RaidAnimator.ease((s.gestureTime - 8) / 6) : 0;
		float fly = bare ? 0 : (1 - down) * (1 - fall);
		float pull = down * Math.max(0, Mth.sin(t * 0.3F)); // il tire
		float beat = Mth.sin(t * (stare > 0 ? 0.42F : 0.26F));
		float walk = s.walkAnimationPos * 0.6F;
		float amount = bare ? Math.min(1, s.walkAnimationSpeed * 2) : 0;
		ModelPart body = m.bone("body");
		body.y += -beat * 3 * fly + 7 * down - 2.5F * pull + 5 * crouch - Math.abs(Mth.sin(walk)) * 1.5F * amount;
		body.xRot += 0.12F * down - 0.18F * pull - 0.5F * stare + 0.35F * fall - 0.3F * gust + 0.3F * blown + 0.2F * crouch - 0.35F * call * fly;
		body.zRot += Mth.sin(walk) * 0.06F * amount;
		turn(m, "neck", 0.25F * down + 0.4F * pull + 0.65F * stare - 0.3F * fall - 0.4F * call + 0.25F * gust, 0, 0);
		turn(m, "throat", 0.3F * stare - 0.2F * call + Mth.sin(t * 0.09F) * 0.04F, s.yRot * Mth.DEG_TO_RAD * 0.25F, 0);
		turn(m, "head", 0.25F * stare + s.xRot * Mth.DEG_TO_RAD * 0.3F, s.yRot * Mth.DEG_TO_RAD * 0.35F, 0);
		turn(m, "jaw", 0.06F + 0.55F * Math.min(1, call + pull + fall + 0.7F * gust), 0, 0);
		for (int side = -1; side <= 1; side += 2) {
			String n = side < 0 ? "r" : "l";
			boolean plucked = (s.form & (side < 0 ? 1 : 2)) != 0;
			for (int k = 0; k < 3; k++) {
				ModelPart volt = m.bone("volt_" + n + k);
				volt.visible = !plucked;
				volt.yScale = 1 + 0.5F * call * Math.max(0, Mth.sin(t * 1.7F + k));
			}
			// en l'air il bat ; pris, il étale tout au ras du sol ; nu, il replie
			float fold = bare ? 1 - Math.max(gust, blown) : 0;
			turn(m, "wing_" + n, 0, side * (-0.75F * fall - 0.35F * fold + 0.5F * blown), side * (-0.1F - beat * 0.45F * fly - 0.5F * call * fly - 0.75F * fall + 0.42F * down - 0.35F * pull + 0.3F * fold - 0.8F * gust + 0.6F * blown));
			turn(m, "fore_" + n, 0, side * (0.1F * fall - 1.25F * fold), side * (0.12F - Mth.sin(t * (stare > 0 ? 0.42F : 0.26F) - 0.7F) * 0.35F * fly - 0.22F * down + 0.15F * pull));
			turn(m, "tip_" + n, 0, side * (-0.4F * fall - 1.1F * fold), side * (0.05F - Mth.sin(t * (stare > 0 ? 0.42F : 0.26F) - 1.4F) * 0.4F * fly - 0.15F * down));
			turn(m, "leg_" + n, side * Mth.sin(walk) * 0.6F * amount + (bare ? 0 : 0.75F * (1 - down) * (1 - Math.max(stare, fall))) - 0.7F * stare - 0.9F * fall - 0.6F * crouch - 0.6F * hop - 0.12F * down, 0, 0);
			turn(m, "shin_" + n, Math.max(0, side * Mth.cos(walk)) * 0.6F * amount + 0.9F * crouch + (bare ? 0 : 0.3F * (1 - down) * (1 - Math.max(stare, fall))), 0, 0);
			turn(m, "claw_" + n, -0.5F * Math.max(stare, fall), 0, 0);
		}
		for (int i = 0; i < 3; i++) {
			turn(m, "crest_" + i, 0.35F * Math.min(1, call + stare) + Mth.sin(t * 0.17F + i) * 0.06F - 0.3F * down, 0, 0);
		}
		turn(m, "tail", 0.15F * beat * fly - 0.35F * stare - 0.2F * fall + 0.25F * down, 0, 0);
		turn(m, "ladder", Mth.sin(t * 0.13F) * 0.2F, 0, Mth.sin(t * 0.11F) * 0.12F - 0.15F);
	}
}
