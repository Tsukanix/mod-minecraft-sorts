package com.tsukanix.arcanum.spell.impl;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.spell.SpellContext;

import net.minecraft.world.phys.Vec3;

/**
 * Les images d'{@link AnnihilationSpell} : deux noyaux (rouge et bleu), l'orbe mauve de leur fusion, sa couronne, et les
 * particules de secours si le plafond d'effets est atteint. Une instance par lancement. Aucun calcul de dégâts, de portée ou
 * de trajectoire ici.
 */
final class AnnihilationVisuals {
	// Bord du plasma à 56 % du demi-côté du PNG. Au-delà, ce ne sont que des étincelles.
	private static final float EDGE = 0.56F;
	private FxModel red;
	private FxModel blue;
	private FxModel violet;
	private FxModel corona;
	private float spin;
	private boolean particlesOnly;

	private static FxModel place(SpellContext ctx, FxModel old, String name, Vec3 at,
			double radius, float angle, float depth) {
		// Le modèle arcanum:fx/plane est dans XZ. On le redresse, puis on le tourne face caméra.
		Matrix4f pose = new Matrix4f().translation(0F, 0F, depth)
			.rotateZ(angle).rotateX((float) (Math.PI / 2)).scale((float) (2 * radius) / EDGE);
		if (old != null && !old.isRemoved() && !old.isClosing()) {
			return old.moveTo(at).pose(pose);
		}
		FxModel next = ctx.fx().model("annihilation_" + name, at, pose, 0xFFFFFF, 3F);
		return next == null ? null : next.faceViewer().everyTick().interpolation(1);
	}

	/** Pendant les derniers 30 % de l'approche, la lumière mauve prend la place des deux noyaux. */
	boolean twins(SpellContext ctx, Vec3 a, Vec3 b, Vec3 center, double radius, double angle, float blend) {
		// Ne pas recréer puis supprimer un orbe à chaque tick si une seule place est libre.
		if (particlesOnly) return false;
		if (blend > 0) {
			spin += 0.16F;
			violet = place(ctx, violet, "violet", center, AnnihilationSpell.FUSED_RADIUS * blend, spin, 0.035F);
		}
		// Si le plafond empêche le troisième modèle, conserver les jumeaux à pleine taille.
		double size = violet == null ? radius : radius * (1 - 0.85 * blend);
		red = place(ctx, red, "red", a, size, (float) angle * 0.55F, -0.012F);
		blue = place(ctx, blue, "blue", b, size, (float) -angle * 0.55F, 0.012F);
		if (red == null || blue == null) {
			clearTwins();
			if (violet != null) violet.removeNow();
			violet = null;
			particlesOnly = true;
			return false;
		}
		return true;
	}

	private void clearTwins() {
		if (red != null) red.removeNow();
		if (blue != null) blue.removeNow();
		red = blue = null;
	}

	/** Même noyau pendant la croissance et le vol. La couronne tourne à contresens. */
	boolean fused(SpellContext ctx, Vec3 at, double radius, boolean flying) {
		clearTwins();
		spin += flying ? 0.18F : 0.105F;
		violet = place(ctx, violet, "violet", at, radius, spin, 0.035F);
		if (violet == null) {
			if (corona != null) corona.removeNow();
			corona = null;
			return false;
		}
		double pulse = 1 + 0.025 * Math.sin(spin * 4);
		corona = place(ctx, corona, "corona", at, radius * pulse, -1.45F * spin, 0.075F);
		return true;
	}
}
