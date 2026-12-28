package com.tsukanix.arcanum.client.raid;

import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Les animations, par squelette. Tout est calculé depuis le geste envoyé par le serveur : l'annonce et le coup tombent au bon tick. */
final class RaidAnimator {
	private RaidAnimator() {
	}

	static void animate(String rig, RaidModel m, RaidRenderState s) {
		if (CreatureAnimator.animate(rig, m, s)) {
			return;
		}
		if (rig.equals("engine")) {
			turn(m, "spin", s.walkAnimationPos * 0.6F, 0, 0);
			turn(m, "spin_b", s.walkAnimationPos * 0.6F, 0, 0);
			float ready = s.gesture == RaidPose.SLAM_READY ? ease((float) s.gestureTime / s.gestureLength) : 0;
			float slam = s.gesture == RaidPose.SLAM ? 1 - ease((float) s.gestureTime / s.gestureLength) : 0;
			turn(m, "tilt", -0.45F * ready + 0.55F * slam + Mth.sin(s.walkAnimationPos * 0.8F) * 0.12F * Math.min(1, s.walkAnimationSpeed), 0, 0);
			turn(m, "root", s.gesture == RaidPose.STUNNED ? Mth.sin(s.gestureTime * 1.3F) * 0.06F : 0, 0, s.death > 0 ? ease(s.death / 15) * 1.2F : 0);
			return;
		}
		if (rig.equals("crystal")) {
			// Rose : il bat lentement. Doré : il clignote, vite, le temps de couper l'attaque.
			float k = s.form == 1 ? 1.15F + 0.25F * Mth.sin(s.ageInTicks * 0.9F) : 1 + 0.08F * Mth.sin(s.ageInTicks * 0.2F);
			ModelPart root = m.bone("root");
			root.xScale = k;
			root.yScale = k;
			root.zScale = k;
			root.zRot = s.ageInTicks * (s.form == 1 ? 0.12F : 0.03F);
			return;
		}
		if (rig.equals("plant")) {
			plant(m, s);
			return;
		}
		if (rig.equals("wings")) {
			wings(m, s);
			return;
		}
		look(m, s);
		humanoid(m, s);
	}

	/** Tiges « seg0 », « seg1 »… qui ondulent et fouettent ; « beat » bat comme un cœur ; « branch_* » se balancent. */
	private static void plant(RaidModel m, RaidRenderState s) {
		float age = s.ageInTicks;
		float t = s.gestureTime;
		boolean slam = s.gesture == RaidPose.SLAM || s.gesture == RaidPose.SLASH || s.gesture == RaidPose.SHOOT;
		boolean ready = s.gesture == RaidPose.SLAM_READY || s.gesture == RaidPose.SLASH_READY || s.gesture == RaidPose.AIM;
		float a = ready ? ease(t / s.gestureLength / 0.6F) : slam ? 1 - ease(t / 3) : 0;
		float b = slam ? ease(t / 3) * (1 - ease((t / s.gestureLength - 0.5F) / 0.5F)) : 0;
		float call = s.gesture == RaidPose.CALL ? Mth.sin(t * 0.5F) * 0.15F : 0;
		float droop = s.gesture == RaidPose.STUNNED ? 0.25F : 0;
		for (int i = 0; m.bone("seg" + i) != null; i++) {
			turn(m, "seg" + i, Mth.sin(age * 0.07F - i * 0.7F) * 0.09F - 0.28F * a + 0.42F * b + droop, 0, Mth.sin(age * 0.05F - i * 0.5F) * 0.08F);
		}
		for (int i = 0; m.bone("branch_" + i) != null; i++) {
			turn(m, "branch_" + i, Mth.sin(age * 0.06F + i * 1.7F) * 0.06F - 0.3F * a + 0.6F * b + droop, 0, Mth.sin(age * 0.045F + i) * 0.05F + call);
		}
		ModelPart beat = m.bone("beat");
		if (beat != null) {
			float k = 1 + 0.1F * Math.max(0, Mth.sin(age * (s.form == 1 ? 0.12F : 0.3F)));
			beat.xScale = k;
			beat.yScale = k;
			beat.zScale = k;
		}
		if (s.death > 0 && s.model.equals("chained_titan")) { // elle s'assoit : elle descend et baisse la tête
			float d = ease(s.death / 40);
			turn(m, "head", 0.45F * d, 0, 0);
			ModelPart root = m.bone("root");
			if (root != null) {
				root.y += 14 * d;
			}
		} else if (s.death > 0) {
			turn(m, "root", 0, 0, ease(s.death / 40) * 0.5F);
		}
	}

	/** Ce qui vole en battant des nageoires : « fin_* », « tip_* », la queue « tail0 »…, la mâchoire « jaw ». */
	private static void wings(RaidModel m, RaidRenderState s) {
		float age = s.ageInTicks;
		float t = s.gestureTime;
		float part = t / s.gestureLength;
		float speed = s.model.equals("leviathan") ? 0.09F : 0.28F;
		float flap = Mth.sin(age * speed) * 0.32F;
		float late = Mth.sin(age * speed - 0.9F) * 0.36F;
		boolean diving = s.gesture == RaidPose.SLASH;
		float fold = diving ? ease(t / 5) * (1 - ease((part - 0.8F) / 0.2F)) : 0;
		turn(m, "fin_r", 0, 0.5F * fold, flap * (1 - fold));
		turn(m, "fin_l", 0, -0.5F * fold, -flap * (1 - fold));
		turn(m, "tip_r", 0, 0.35F * fold, late * (1 - fold));
		turn(m, "tip_l", 0, -0.35F * fold, -late * (1 - fold));
		boolean lift = s.gesture == RaidPose.SLAM_READY;
		float up = lift ? ease(part / 0.7F) : 0;
		float down = s.gesture == RaidPose.SLAM ? ease(t / 3) * (1 - ease((part - 0.6F) / 0.4F)) : 0;
		for (int i = 0; m.bone("tail" + i) != null; i++) {
			turn(m, "tail" + i, Mth.sin(age * speed - 0.7F * i) * 0.11F + 0.34F * up - 0.3F * down, 0, 0);
		}
		float open = s.gesture == RaidPose.AIM ? ease(part / 0.5F) : s.gesture == RaidPose.SHOOT || s.gesture == RaidPose.CALL ? 1 - ease((part - 0.9F) / 0.1F) : 0;
		turn(m, "jaw", 0.08F + 0.03F * Mth.sin(age * 0.05F) + 0.5F * open + Mth.sin(t * 1.6F) * 0.03F * open, 0, 0);
		turn(m, "root", s.gesture == RaidPose.SLASH_READY ? -0.18F * ease(part) : 0.12F * fold, 0, Mth.sin(age * 0.03F) * 0.07F + (s.gesture == RaidPose.STUNNED ? 0.3F * Mth.sin(t * 0.3F) : 0));
		if (s.death > 0) {
			turn(m, "root", 0.5F * ease(s.death / 30), 0, 1.4F * ease(s.death / 40));
		}
	}

	private static void look(RaidModel m, RaidRenderState s) {
		turn(m, "head", s.xRot * ((float) Math.PI / 180), Math.clamp(s.yRot, -70F, 70F) * ((float) Math.PI / 180), 0);
	}

	private static void turn(RaidModel m, String bone, float x, float y, float z) {
		ModelPart p = m.bone(bone);
		if (p != null) {
			p.xRot += x;
			p.yRot += y;
			p.zRot += z;
		}
	}

	private static void move(RaidModel m, String bone, float x, float y, float z) {
		ModelPart p = m.bone(bone);
		if (p != null) {
			p.x += x;
			p.y += y;
			p.z += z;
		}
	}

	/** Part d'un geste accomplie, adoucie : l'annonce prend 60 % de son temps pour se mettre en place, puis tremble. */
	static float ease(float t) {
		float c = Math.clamp(t, 0F, 1F);
		return c * c * (3 - 2 * c);
	}

	private static void humanoid(RaidModel m, RaidRenderState s) {
		float walk = Math.min(1, s.walkAnimationSpeed);
		float step = s.walkAnimationPos * 0.6662F;
		float age = s.ageInTicks;
		turn(m, "leg_r", Mth.cos(step) * 1.1F * walk, 0, 0);
		turn(m, "leg_l", -Mth.cos(step) * 1.1F * walk, 0, 0);
		turn(m, "shin_r", Math.max(0, Mth.sin(step)) * 0.9F * walk, 0, 0);
		turn(m, "shin_l", Math.max(0, -Mth.sin(step)) * 0.9F * walk, 0, 0);
		turn(m, "arm_r", -Mth.cos(step) * 0.5F * walk, 0, 0);
		turn(m, "arm_l", Mth.cos(step) * 0.5F * walk, 0, 0);
		turn(m, "body", 0.12F * walk, Mth.cos(step) * 0.08F * walk, 0);
		turn(m, "cape", 0.12F + walk * 0.7F + Mth.sin(age * 0.09F) * 0.05F, 0, Mth.sin(age * 0.06F) * 0.03F);
		turn(m, "plume", Mth.sin(age * 0.12F) * 0.08F + walk * 0.25F, 0, 0);
		turn(m, "ribbon", 0.2F + walk * 0.9F, 0, Mth.sin(age * 0.15F) * 0.25F);
		turn(m, "skirt_f", -Math.abs(Mth.cos(step)) * 0.5F * walk, 0, 0);
		turn(m, "skirt_b", Math.abs(Mth.cos(step)) * 0.5F * walk, 0, 0);
		for (int i = 0; m.bone("hang" + i) != null; i++) { // traîne et cheveux qui flottent
			turn(m, "hang" + i, 0.1F + walk * 0.4F + Mth.sin(age * 0.07F - i * 0.8F) * 0.13F, 0, Mth.sin(age * 0.05F - i * 0.6F) * 0.1F);
		}
		for (int i = 0; m.bone("pipe" + i) != null; i++) { // les tuyaux d'orgue montent quand elle chante
			float sing = s.gesture == RaidPose.CALL ? ease(s.gestureTime / 8) : 0;
			move(m, "pipe" + i, 0, Mth.sin(age * 0.06F + i) * 0.4F - sing * (2.5F + 2.5F * Math.abs(Mth.sin(age * 0.35F + i * 1.3F))), 0);
		}
		// respiration et garde
		turn(m, "arm_r", -0.25F, 0, 0.08F + Mth.cos(age * 0.07F) * 0.03F);
		turn(m, "arm_l", -0.1F, 0, -0.08F - Mth.cos(age * 0.07F) * 0.03F);
		if (s.form == 2) {
			turn(m, "arm_l", -0.35F, 0, -0.1F);
		}
		gesture(m, s);
		if (s.death > 0) {
			float d = ease(s.death / 20);
			turn(m, "body", 0.5F * d, 0, 0);
			turn(m, "head", 0.7F * d, 0, 0);
			kneel(m, d);
		}
		drag(m, s);
	}

	/** La chaîne à boulet du geôlier : hors des coups, il la traîne derrière lui, le boulet posé par terre ; pour frapper, elle passe par-dessus sa tête. */
	private static void drag(RaidModel m, RaidRenderState s) {
		ModelPart flail = m.bone("flail");
		if (flail == null) {
			return;
		}
		float t = s.gestureTime;
		boolean ready = s.gesture.name().endsWith("_READY") || s.gesture == RaidPose.AIM;
		float k = s.gesture == RaidPose.NONE || s.gesture == RaidPose.STUNNED ? 1 : ready ? 1 - ease(t / s.gestureLength / 0.6F) : ease((t / s.gestureLength - 0.5F) / 0.5F);
		k = Math.max(k, ease(s.death / 10));
		ModelPart root = m.bone("root");
		float body = m.bone("body").xRot;
		float arm = body + m.bone("arm_r").xRot;
		float fore = arm + m.bone("fore_r").xRot;
		// hauteur de la main, puis pente qui pose le coin du boulet (à 41 pixels de la main, 5 de rayon) sur le sol
		float hand = 24 - root.y - (12 - 10.5F * Mth.cos(body) + 5 * Mth.cos(arm) + 6 * Mth.cos(fore));
		float slope = (float) Math.asin(Math.clamp((hand - 5) / 41, -0.9F, 0.9F));
		flail.xRot = Mth.lerp(k, flail.xRot, -Mth.HALF_PI - slope - fore);
	}

	private static void kneel(RaidModel m, float k) {
		move(m, "root", 0, 6 * k, 0);
		turn(m, "leg_r", -1.5F * k, 0, 0);
		turn(m, "shin_r", 1.5F * k, 0, 0);
		turn(m, "leg_l", 0.1F * k, 0, 0);
		turn(m, "shin_l", 1.45F * k, 0, 0);
	}

	private static void gesture(RaidModel m, RaidRenderState s) {
		RaidPose g = s.gesture;
		if (g == RaidPose.NONE) {
			return;
		}
		float t = s.gestureTime;
		float part = t / s.gestureLength;
		boolean ready = g.name().endsWith("_READY") || g == RaidPose.AIM;
		// annonce : 0 → 1 ; coup : l'élan (1) devient le coup (b) en 3 ticks, puis tout retombe
		float a = ready ? ease(part / 0.6F) : 1 - ease(t / 3);
		float b = ready ? 0 : ease(t / 3) * (1 - ease((part - 0.5F) / 0.5F));
		float shake = ready && part > 0.6F ? Mth.sin(t * 2.2F) * 0.025F : 0;
		switch (g) {
			case THRUST_READY, THRUST -> {
				turn(m, "body", 0.1F * a + 0.35F * b, 0.75F * a - 0.5F * b, 0);
				turn(m, "head", -0.1F * a - 0.35F * b, -0.75F * a + 0.5F * b, 0);
				turn(m, "arm_r", 0.75F * a - 1.3F * b + shake, 0.2F * a, 0.25F * a);
				turn(m, "fore_r", -1.5F * a - 0.05F * b, 0, 0);
				turn(m, "arm_l", -1.2F * a + 0.7F * b, 0, 0.2F * a);
				turn(m, "leg_r", 0.6F * a + 0.7F * b, 0, 0);
				turn(m, "leg_l", -0.5F * a - 0.9F * b, 0, 0);
				turn(m, "shin_l", 0.6F * a + 0.7F * b, 0, 0);
				move(m, "root", 0, 1.5F * a + 2.5F * b, -3 * b);
			}
			case SLASH_READY, SLASH -> slash(m, a, b, shake, 1);
			case SLASH_BACK_READY, SLASH_BACK -> slash(m, a, b, shake, -1);
			case SLAM_READY, SLAM -> {
				turn(m, "body", -0.35F * a + 0.9F * b, 0, 0);
				turn(m, "head", 0.2F * a - 0.5F * b, 0, 0);
				turn(m, "arm_r", -2.6F * a - 0.7F * b + shake, -0.25F * (a + b), 0);
				turn(m, "arm_l", -2.6F * a - 0.7F * b + shake, 0.35F * (a + b), 0);
				turn(m, "fore_r", -0.5F * a, 0, 0);
				turn(m, "fore_l", -0.5F * a, 0, 0);
				turn(m, "leg_r", -0.2F * a - 0.9F * b, 0, 0);
				turn(m, "shin_r", 0.3F * a + 1.1F * b, 0, 0);
				turn(m, "leg_l", 0.2F * a + 0.4F * b, 0, 0);
				turn(m, "shin_l", 0.6F * b, 0, 0);
				move(m, "root", 0, 4 * b, 0);
			}
			case CALL -> {
				float k = ease(t / 10) * (1 - ease((part - 0.9F) / 0.1F));
				float wave = Mth.sin(t * 0.35F) * 0.12F;
				turn(m, "body", -0.2F * k, 0, 0);
				turn(m, "head", -0.5F * k, 0, 0);
				turn(m, "arm_r", -0.4F * k, 0, (1.9F + wave) * k);
				turn(m, "arm_l", -0.4F * k, 0, -(1.9F + wave) * k);
			}
			case STUNNED -> {
				float k = ease(t / 6) * (1 - ease((part - 0.85F) / 0.15F));
				kneel(m, k);
				turn(m, "body", 0.55F * k + Mth.sin(t * 0.2F) * 0.05F, 0, 0);
				turn(m, "head", 0.4F * k, Mth.sin(t * 0.25F) * 0.25F * k, 0);
				turn(m, "arm_r", -0.5F * k, 0, 0);
				turn(m, "arm_l", -0.6F * k, 0, 0);
			}
			case SHIFT -> {
				float k = Mth.sin(Math.clamp(part, 0F, 1F) * (float) Math.PI);
				turn(m, "body", 0.5F * k, Mth.sin(part * 12.5F) * 0.3F * k, 0);
				turn(m, "arm_r", -1.4F * k, 0.9F * k, 0);
				turn(m, "arm_l", -1.4F * k, -0.9F * k, 0);
			}
			case AIM, SHOOT -> {
				turn(m, "arm_r", -1.5F * a - 1.8F * b + shake, 0, 0);
				turn(m, "arm_l", -1.4F * a - 1.4F * b, 0.5F * (a + b), 0);
				turn(m, "body", -0.15F * b, 0, 0);
			}
			default -> {
			}
		}
	}

	private static void slash(RaidModel m, float a, float b, float shake, int side) {
		turn(m, "body", 0.1F * a + 0.25F * b, side * (0.8F * a - 0.9F * b), 0);
		turn(m, "head", 0, side * (-0.8F * a + 0.9F * b), 0);
		String lead = side > 0 ? "r" : "l";
		turn(m, "arm_" + lead, -1.5F * a - 1.3F * b + shake, side * (0.9F * a - 0.9F * b), side * (0.6F * a + 0.2F * b));
		turn(m, "fore_" + lead, -0.7F * a, 0, 0);
		turn(m, "arm_" + (side > 0 ? "l" : "r"), 0.5F * a - 0.3F * b, 0, -side * 0.35F * (a + b));
		turn(m, "leg_r", side * (0.3F * a - 0.5F * b), 0, 0);
		turn(m, "leg_l", side * (-0.3F * a + 0.5F * b), 0, 0);
		move(m, "root", 0, 1.2F * (a + b), -1.5F * b);
	}
}
