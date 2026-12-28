package com.tsukanix.arcanum.client.weapon;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Ease;
import net.minecraft.util.Mth;

/** Le mouvement d'un coup : des places de l'arme à des instants de 0 à 1. Avant la première et après la dernière, l'arme est au repos. */
final class Motion {
	private record Key(float at, Pose pose) {
	}

	private static final int ARC_STEPS = 10;

	/** Durée, en ticks. */
	final int ticks;
	/** L'autre main tient aussi l'arme. */
	private boolean twoHands;
	/** Un geste tenu garde sa durée ; les autres se pressent si l'arme frappe plus vite. */
	private boolean held;
	private final List<Key> keys = new ArrayList<>();

	Motion(int ticks) {
		this.ticks = ticks;
	}

	Motion twoHands() {
		twoHands = true;
		return this;
	}

	Motion held() {
		held = true;
		return this;
	}

	boolean isTwoHands() {
		return twoHands;
	}

	boolean isHeld() {
		return held;
	}

	/** L'arme est ici à cet instant. */
	Motion key(double at, Pose pose) {
		keys.add(new Key((float) at, pose));
		return this;
	}

	/**
	 * Une lame qui fend l'air d'une direction à l'autre, tranchant en avant. La main accompagne la pointe et s'avance au milieu.
	 *
	 * @param from instant où l'arme part
	 * @param to instant où elle arrive
	 * @param reach de combien le bras se tend
	 */
	Motion arc(double from, double to, double yaw0, double pitch0, double yaw1, double pitch1, double reach) {
		double roll = Math.toDegrees(Math.atan2(yaw0 - yaw1, pitch0 - pitch1));
		for (int i = 0; i <= ARC_STEPS; i++) {
			double u = i / (double) ARC_STEPS;
			double s = Ease.inOutSine((float) Math.pow(u, 0.75)); // part vite : le coup porte au moment du clic
			double yaw = Mth.lerp(s, yaw0, yaw1);
			double pitch = Mth.lerp(s, pitch0, pitch1);
			double side = Math.sin(Math.toRadians(yaw));
			double up = Math.sin(Math.toRadians(pitch));
			key(from + (to - from) * u, new Pose(-0.3 + 0.38 * side, 0.2 + 0.2 * up, -reach * Math.sin(Math.PI * s), yaw, pitch, roll));
		}
		return this;
	}

	/** La place de l'arme à cet instant, entre celle d'où elle vient et son repos. */
	Pose at(float t, Pose from, Pose rest) {
		Key before = new Key(0, from);
		for (Key k : keys) {
			if (t < k.at) {
				return Pose.lerp((t - before.at) / Math.max(1e-4F, k.at - before.at), before.pose, k.pose);
			}
			before = k;
		}
		Pose last = before.pose.turned(before.pose.turn() % 360); // un tour complet est fini : le corps ne le défait pas
		return Pose.lerp(Ease.inOutSine(Math.clamp((t - before.at) / Math.max(1e-4F, 1 - before.at), 0, 1)), last, rest);
	}

	/** De 0 à 1 : combien le bras suit l'arme au lieu de sa pose habituelle ; {@code from} est sa valeur au départ. */
	float weight(float t, float from) {
		float first = keys.isEmpty() ? 1 : Math.max(0.01F, keys.getFirst().at);
		float last = keys.isEmpty() ? 0 : keys.getLast().at;
		return t < first ? Mth.lerp(t / first, from, 1) : t <= last ? 1 : 1 - Ease.inOutSine(Math.clamp((t - last) / Math.max(1e-4F, 1 - last), 0, 1));
	}
}
