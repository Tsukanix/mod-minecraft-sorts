package com.tsukanix.arcanum.creature;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Voler, pour les monstres des Hautes-Brises : aller vers un point, connaître le sol sous soi, et pousser les autres. */
final class Flight {
	private static final int DEEP = 14;

	private Flight() {
	}

	/** Le sol ou l'eau sous lui ; sa propre hauteur moins {@value #DEEP} si le vide est plus profond. */
	static double floor(LivingEntity e) {
		BlockPos.MutableBlockPos p = e.blockPosition().mutable();
		for (int i = 0; i < DEEP; i++, p.move(0, -1, 0)) {
			var state = e.level().getBlockState(p);
			if (!state.getFluidState().isEmpty() || !state.getCollisionShape(e.level(), p).isEmpty()) {
				return p.getY() + 1;
			}
		}
		return e.getY() - DEEP;
	}

	/** Glisse vers ce point sans dépasser cette vitesse ; un mur le fait monter. */
	static void toward(LivingEntity e, Vec3 to, double speed) {
		Vec3 gap = to.subtract(e.position());
		Vec3 want = gap.scale(Math.min(0.22, speed / Math.max(0.01, gap.length())));
		Vec3 v = e.getDeltaMovement().lerp(want, 0.35);
		e.setDeltaMovement(e.horizontalCollision ? new Vec3(v.x, 0.3, v.z) : v);
	}

	/** Donne cet élan, joueurs compris. */
	static void push(LivingEntity e, Vec3 v) {
		e.setDeltaMovement(v);
		e.needsSync = true;
		if (e instanceof ServerPlayer p) {
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
		}
	}
}
