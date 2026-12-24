package com.tsukanix.arcanum.fx;

import org.joml.Matrix4f;

import com.mojang.math.Transformation;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;

/**
 * Bande de lumière pure : un rectangle debout, d'une seule couleur, tourné vers chaque observateur. Un modèle d'objet est
 * toujours ombré selon son orientation (un cylindre blanc paraît gris) ; le fond d'un affichage de texte, jamais. Mise à jour
 * à chaque tick.
 */
public final class FxGlow extends FxObject {
	/** Taille du fond d'une espace, en blocs, et son décalage vers la droite. */
	private static final float WIDE = 0.125F;
	private static final float HIGH = 0.25F;
	private static final float OFF = 0.0125F;
	private final Display.TextDisplay display;
	private int closing = -1;

	FxGlow(ServerLevel level, FxScope scope, Vec3 foot, float width, float height, float ahead, int argb, float viewRange) {
		super(level, scope);
		Display.TextDisplay d = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
		d.setText(Component.literal(" "));
		d.setBackgroundColor(argb);
		d.setBillboardConstraints(Display.BillboardConstraints.VERTICAL);
		d.setPosRotInterpolationDuration(1);
		d.setTransformation(new Transformation(pose(width, height, ahead)));
		display = Fx.spawn(level, d, foot, viewRange);
		entities.add(d);
	}

	private static Matrix4f pose(float width, float height, float ahead) {
		return new Matrix4f().translate(-OFF * width / WIDE, 0, ahead).scale(width / WIDE, height / HIGH, 1);
	}

	/** {@code ahead} : décalage vers l'observateur, pour superposer plusieurs bandes. */
	public FxGlow shape(Vec3 foot, float width, float height, float ahead, int blend) {
		if (closing < 0) {
			display.setPos(foot.x, foot.y, foot.z);
			display.setTransformationInterpolationDelay(0);
			display.setTransformationInterpolationDuration(blend);
			display.setTransformation(new Transformation(pose(width, height, ahead)));
		}
		return this;
	}

	/** Éteint la lueur en douceur. */
	public void close() {
		if (closing < 0) {
			closing = 1;
		}
	}

	@Override
	protected void onScopeClosed() {
		close();
	}

	@Override
	protected boolean tick() {
		return !display.isRemoved() && (closing < 0 || closing-- > 0);
	}
}
