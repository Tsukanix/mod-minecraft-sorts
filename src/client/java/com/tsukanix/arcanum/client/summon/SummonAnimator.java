package com.tsukanix.arcanum.client.summon;

import com.tsukanix.arcanum.summon.SummonPose;

import net.minecraft.util.Mth;

/** Animations des créatures invoquées, calculées depuis le geste envoyé par le serveur. */
final class SummonAnimator {
	private static final float TURN = (float) (Math.PI * 2);
	/** Un pas toutes les 10 ticks (120 à la minute, comme la musique), une foulée toutes les 4 ticks pendant la charge. */
	private static final float MARCH = TURN / 20;
	private static final float RUN = TURN / 8;

	private SummonAnimator() {
	}

	static float ease(float t) {
		float c = Math.clamp(t, 0F, 1F);
		return c * c * (3 - 2 * c);
	}

	/** Soldat de pierre : gestes lourds, d'un bloc. */
	static void soldier(SummonModel m, SummonRenderState s) {
		SummonPose g = s.gesture;
		float t = Math.max(0, s.gestureTime);
		float march = g == SummonPose.MARCH ? ease(t / 5) : 0;
		float run = g == SummonPose.CHARGE ? ease(t / 3) : 0;
		float ready = g == SummonPose.LANCES ? ease(t / 7) : g == SummonPose.CHARGE ? 1 : 0;
		float a = march > 0 ? t * MARCH : t * RUN;
		float swing = Mth.sin(a) * (0.72F * march + 1.05F * run);
		float lift = 0.75F * march + 1.2F * run;
		// Le pied d'appui claque : la jambe est raide vers l'arrière, pliée quand elle avance.
		m.turn("leg_r", -swing, 0, 0);
		m.turn("leg_l", swing, 0, 0);
		m.turn("shin_r", Math.max(0, Mth.cos(a)) * lift, 0, 0);
		m.turn("shin_l", Math.max(0, -Mth.cos(a)) * lift, 0, 0);
		m.move("root", 0, -Math.abs(Mth.cos(a)) * (0.9F * march + 1.4F * run), 0);
		float body = 0.04F * march + 0.16F * ready + 0.3F * run;
		m.turn("body", body, Mth.sin(a) * 0.07F * (march + run), 0);
		m.turn("head", -body, 0, 0);
		if (g == SummonPose.LANCES) {
			m.turn("leg_r", 0.5F * ready, 0, 0);
			m.turn("leg_l", -0.55F * ready, 0, 0);
			m.turn("shin_l", 0.6F * ready, 0, 0);
			m.move("root", 0, 1.4F * ready, 0);
		}
		// La lance : debout pendant la marche, à l'horizontale sous l'épaule pour la charge.
		float arm = -0.35F - 0.25F * ready + 0.12F * Mth.sin(a) * march;
		float fore = -1.15F + 0.35F * ready;
		m.turn("arm_r", arm, 0, 0.1F);
		m.turn("fore_r", fore, 0, 0);
		m.turn("lance", -(body + arm + fore) + 1.5F * ready, 0, -0.1F);
		m.turn("arm_l", -0.5F, 0.2F, -0.1F);
		m.turn("fore_l", -0.45F, 0.3F, 0);
		m.turn("shield", 0.05F - body * 0.6F, 0.28F * ready, 0);
		m.move("shield", 1.2F * ready, 0, 0);
		m.turn("cloth", 0.05F + 0.12F * march + 0.55F * run + Mth.sin(s.ageInTicks * 0.13F) * 0.05F, 0, Mth.sin(s.ageInTicks * 0.09F) * 0.03F);
	}

	/** Combien il reste à sortir de terre, de 1 (dessous) à 0. */
	static float buried(SummonRenderState s) {
		if (s.gesture != SummonPose.RISE) {
			return 0;
		}
		float k = Math.clamp(s.gestureTime / s.gestureLength, 0F, 1F);
		return (1 - k) * (1 - k);
	}

	static void whale(SummonModel m, SummonRenderState s) {
	}
}
