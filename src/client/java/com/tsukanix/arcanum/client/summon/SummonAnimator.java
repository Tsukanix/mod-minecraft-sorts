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
		float right = -swing; // angles des jambes et des genoux, gardés pour poser les pieds
		float left = swing;
		float kneeRight = Math.max(0, Mth.cos(a)) * lift;
		float kneeLeft = Math.max(0, -Mth.cos(a)) * lift;
		// Le pied d'appui claque : la jambe est raide vers l'arrière, pliée quand elle avance.
		if (g == SummonPose.LANCES) {
			right += 0.5F * ready;
			left -= 0.55F * ready;
			kneeLeft += 0.6F * ready;
		}
		m.turn("leg_r", right, 0, 0);
		m.turn("leg_l", left, 0, 0);
		m.turn("shin_r", kneeRight, 0, 0);
		m.turn("shin_l", kneeLeft, 0, 0);
		// Le corps monte et descend juste assez pour que le pied le plus bas touche toujours le sol.
		float drop = SOLE - Math.max(reach(right, kneeRight), reach(left, kneeLeft));
		m.move("root", 0, drop, 0);
		float body = 0.04F * march + 0.16F * ready + 0.3F * run;
		m.turn("body", body, Mth.sin(a) * 0.07F * (march + run), 0);
		m.turn("head", -body, 0, 0);
		// La lance : debout pendant la marche, à l'horizontale sous l'épaule pour la charge.
		float arm = -0.35F - 0.25F * ready + 0.12F * Mth.sin(a) * march;
		float fore = -1.15F + 0.35F * ready;
		m.turn("arm_r", arm, 0, 0.1F);
		m.turn("fore_r", fore, 0, 0);
		m.turn("lance", -(body + arm + fore) + 1.5F * ready, 0, -0.1F);
		m.turn("arm_l", -0.5F, 0.2F, -0.1F);
		m.turn("fore_l", -0.45F, 0.3F, 0);
		m.turn("shield", 0.05F - body * 0.6F, 0.28F * ready, 0);
		// Il le porte plus haut quand il fléchit : le bas du bouclier frôle le sol sans y entrer.
		float hold = drop + 0.6F * march + 1.8F * ready + 3 * run;
		m.move("shield", 1.2F * ready, -hold * Mth.cos(body), hold * Mth.sin(body));
		m.turn("cloth", 0.05F + 0.12F * march + 0.55F * run + Mth.sin(s.ageInTicks * 0.13F) * 0.05F, 0, Mth.sin(s.ageInTicks * 0.09F) * 0.03F);
	}

	/** De la hanche à la semelle, jambe tendue, en pixels du modèle : la cuisse en fait 6. */
	private static final float SOLE = 11.9F;
	private static final float THIGH = 6;

	/** Distance de la hanche au point le plus bas du pied, la cuisse tournée de {@code hip} et le genou plié de {@code knee}. */
	private static float reach(float hip, float knee) {
		float shin = hip + knee;
		return THIGH * Mth.cos(hip) + (SOLE - THIGH) * Mth.cos(shin) + 1.9F * Math.abs(Mth.sin(shin)); // la semelle dépasse de 1,9 devant et derrière
	}

	/** Combien il reste à sortir de terre, de 1 (dessous) à 0. */
	static float buried(SummonRenderState s) {
		if (s.gesture != SummonPose.RISE) {
			return 0;
		}
		float k = Math.clamp(s.gestureTime / s.gestureLength, 0F, 1F);
		return (1 - k) * (1 - k);
	}

	/** Baleine : la nage part du corps et se propage jusqu'à la queue ; les nageoires suivent, plus lentes. */
	static void whale(SummonModel m, SummonRenderState s) {
		SummonPose g = s.gesture;
		float t = Math.max(0, s.gestureTime);
		float in = ease(t / 12);
		float breach = g == SummonPose.BREACH ? 1 - ease((t - s.gestureLength + 14) / 14) : 0;
		float hang = g == SummonPose.TURN ? in : g == SummonPose.DIVE ? 1 - ease(t / 6) : 0;
		float dive = g == SummonPose.DIVE ? ease(t / 6) : 0;
		float a = s.ageInTicks * 0.105F;
		float power = 1 + 0.7F * breach - 0.75F * hang - 0.5F * dive;
		m.move("root", 0, Mth.sin(a) * 0.9F * power, 0);
		m.turn("body", Mth.sin(a + 0.6F) * 0.035F * power, 0, 0);
		m.turn("head", -Mth.sin(a + 0.6F) * 0.05F * power - 0.12F * breach + 0.10F * dive, -s.roll * 0.10F, 0);
		m.turn("tail1", Mth.sin(a - 0.7F) * 0.13F * power + 0.10F * hang, s.roll * 0.12F, 0);
		m.turn("tail2", Mth.sin(a - 1.4F) * 0.19F * power + 0.16F * hang, s.roll * 0.16F, 0);
		m.turn("tail3", Mth.sin(a - 2.0F) * 0.24F * power + 0.18F * hang, 0, 0);
		m.turn("fluke", Mth.sin(a - 2.6F) * 0.34F * power, 0, 0);
		// La gueule s'ouvre pour chanter : en jaillissant, et un peu au sommet.
		m.turn("jaw", 0.02F + 0.42F * breach + 0.16F * hang, 0, 0);
		float flap = Mth.sin(a * 0.62F);
		float late = Mth.sin(a * 0.62F - 0.9F);
		for (int i = -1; i <= 1; i += 2) {
			String side = i < 0 ? "_r" : "_l";
			float swept = 0.75F * breach + 0.95F * dive - 0.10F * hang;
			m.turn("fin" + side, 0.10F * hang, -i * (0.10F + swept), i * (0.10F + 0.17F * flap * power - 0.42F * hang + 0.25F * breach));
			m.turn("wing" + side, 0, -i * (0.12F + 0.35F * swept), i * (0.05F + 0.26F * late * power - 0.30F * hang));
			m.turn("veil" + side, 0, -i * 0.4F * swept, i * (0.10F + 0.15F * late));
			m.turn("fluke" + side, 0, -i * 0.25F * dive, i * 0.10F * late);
		}
	}
}
