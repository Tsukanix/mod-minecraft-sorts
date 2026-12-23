package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.particle.ArcanumParticles;

import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Vue dégagée pendant la charge (vague 9, demande de Tsukanix : « les particules ne sont pas directement devant la vision,
 * pour pouvoir bouger et viser »). Tant que le lanceur maintient le clic d'un sort, les particules qui naîtraient juste
 * devant ses yeux (moins de {@link #NEAR} blocs, dans un cône de {@link #CONE_DEG}° autour du regard, en tenant compte de
 * leur dispersion) ne lui sont pas envoyées. Les autres joueurs voient tout ; ce qui est loin reste visible pour lui aussi.
 * Appelé pour chaque envoi de particules à un joueur (ServerLevelMixin). Réglage : {@code fx.clearAim}.
 */
public final class SpellViewGuard {
	/** Au-delà, une particule est petite à l'écran et ne gêne plus la visée. */
	static final double NEAR = 5.0;
	static final double CONE_DEG = 12.0;
	private static final double TAN = Math.tan(Math.toRadians(CONE_DEG));
	/** Marge autour de l'axe du regard (blocs), même tout près des yeux. */
	private static final double MARGIN = 0.1;

	private SpellViewGuard() {
	}

	/** Faut-il taire ce paquet de particules pour ce joueur ? */
	public static boolean hides(ServerPlayer viewer, ClientboundLevelParticlesPacket p) {
		SpellContext ctx = SpellCaster.active(viewer);
		if (ctx == null || !ctx.isHeld() || !ArcanumConfig.clearAim()) {
			return false;
		}
		if (p.particle().getType() == ArcanumParticles.WARD) {
			return false; // vague 10 : la bulle d'Égide part du centre du lanceur, elle ne doit pas disparaître pour lui
		}
		// count = 0 : une seule particule, lancée dans la direction (xDist, yDist, zDist) : pas de dispersion.
		double spread = p.count() == 0 ? 0.0 : 1.5 * Math.max(Math.abs(p.xDist()), Math.max(Math.abs(p.yDist()), Math.abs(p.zDist())));
		return inSight(viewer.getEyePosition(), viewer.getLookAngle().normalize(), new Vec3(p.x(), p.y(), p.z()), spread);
	}

	/** Le nuage de rayon {@code spread} autour de {@code at} touche-t-il le cône de visée proche ? */
	static boolean inSight(Vec3 eye, Vec3 look, Vec3 at, double spread) {
		Vec3 v = at.subtract(eye);
		double along = v.dot(look);
		if (along < -spread || along - spread > NEAR) {
			return false;
		}
		double perp = Math.sqrt(Math.max(0.0, v.lengthSqr() - along * along));
		double allowed = Math.max(0.0, along) * TAN + MARGIN;
		return perp - spread < allowed;
	}
}
