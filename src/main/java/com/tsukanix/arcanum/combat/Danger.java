package com.tsukanix.arcanum.combat;

import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Zones de danger : ce qui va frapper se voit au sol avant. Le disque se remplit, et l'attaque tombe quand il est plein.
 * Rouge pour ceux qu'elle peut blesser, bleu pour l'auteur et ses alliés. Obligatoire pour les attaques de boss.
 */
public final class Danger {
	private static final double SEEN = 96;

	/** Pour les essais : un faux joueur n'a pas d'écran où lire les zones. */
	public static @Nullable BiConsumer<ServerPlayer, DangerPayload> watcher;

	private Danger() {
	}

	/** Disque de {@code radius} blocs, plein dans {@code ticks}. */
	public static void disc(ServerLevel level, Vec3 at, double radius, int ticks, @Nullable LivingEntity owner) {
		send(level, at, (float) radius, 0, 0, ticks, owner);
	}

	/** Couloir de {@code length} × {@code width} blocs qui part de {@code at} vers {@code yaw} (degrés). */
	public static void lane(ServerLevel level, Vec3 at, double length, double width, float yaw, int ticks, @Nullable LivingEntity owner) {
		send(level, at, (float) length, (float) width, yaw, ticks, owner);
	}

	private static void send(ServerLevel level, Vec3 at, float radius, float width, float yaw, int ticks, @Nullable LivingEntity owner) {
		for (ServerPlayer p : level.players()) {
			if (watcher != null) {
				watcher.accept(p, new DangerPayload(at, radius, width, yaw, ticks, p != owner && !(owner instanceof Player o && !o.canHarmPlayer(p))));
			}
			double reach = SEEN + radius;
			if (p.distanceToSqr(at) > reach * reach || !ServerPlayNetworking.canSend(p, DangerPayload.TYPE)) {
				continue;
			}
			boolean hostile = p != owner && !(owner instanceof Player o && !o.canHarmPlayer(p));
			ServerPlayNetworking.send(p, new DangerPayload(at, radius, width, yaw, ticks, hostile));
		}
		Combat.sound(level, at, "block.note_block.bell", 1.0F, 0.6F);
	}
}
