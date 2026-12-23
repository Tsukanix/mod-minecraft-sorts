package com.tsukanix.arcanum.fx;

import com.tsukanix.arcanum.network.ScreenFxPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Effets à l'écran des joueurs proches (vague 5) : secousse de caméra, flash, bords assombris.
 * L'intensité baisse avec la distance ; chaque joueur peut les réduire ou les couper côté client
 * ({@code config/arcanum-client.properties}, clé {@code screenEffects}, de 0 à 1).
 */
public final class ScreenFx {
	private ScreenFx() {
	}

	/** Secousse : {@code degrees} = amplitude max (≈ 0,5 léger, 2 très fort), pendant {@code ticks}. */
	public static void shake(ServerLevel level, Vec3 at, double radius, float degrees, int ticks) {
		send(level, at, radius, ScreenFxPayload.SHAKE, degrees, 0, ticks);
	}

	/** Flash bref : {@code strength} de 0 à 1 (opacité max), couleur RGB. */
	public static void flash(ServerLevel level, Vec3 at, double radius, float strength, int color) {
		send(level, at, radius, ScreenFxPayload.FLASH, strength, color, 8);
	}

	/** Bords de l'écran assombris / teintés (près d'un trou noir, d'une zone de stase…). */
	public static void vignette(ServerLevel level, Vec3 at, double radius, float strength, int color, int ticks) {
		send(level, at, radius, ScreenFxPayload.VIGNETTE, strength, color, ticks);
	}

	/**
	 * Voile de lumière plein écran (vague 7, Soleil volé) : il couvre l'écran au moins {@code ticks}, puis reste tant que
	 * le jeu du joueur reconstruit l'affichage des blocs (gros cratère), et se lève doucement. Le renvoyer le prolonge.
	 * Pleine force jusqu'à la moitié de {@code radius}, puis de moins en moins (30 % au bord).
	 */
	public static void veil(ServerLevel level, Vec3 at, double radius, float strength, int color, int ticks) {
		for (ServerPlayer player : level.players()) {
			double d = player.position().distanceTo(at);
			if (d > radius || !ServerPlayNetworking.canSend(player, ScreenFxPayload.TYPE)) {
				continue;
			}
			float k = d <= radius / 2 ? 1F : (float) (1.0 - 0.7 * (d - radius / 2) / (radius / 2));
			ServerPlayNetworking.send(player, new ScreenFxPayload(ScreenFxPayload.VEIL, strength * k, color & 0xFFFFFF, ticks));
		}
	}

	/** Lignes de vitesse (« flou de vitesse ») pendant {@code ticks} : traits radiaux depuis les bords, {@code strength} de 0 à 1. */
	public static void speed(ServerLevel level, Vec3 at, double radius, float strength, int color, int ticks) {
		send(level, at, radius, ScreenFxPayload.SPEED, strength, color, ticks);
	}

	/** Un effet pour un seul joueur (ex. onde de choc qui l'atteint plus tard que les autres). */
	public static void shakePlayer(ServerPlayer player, float degrees, int ticks) {
		sendTo(player, ScreenFxPayload.SHAKE, degrees, 0, ticks);
	}

	/** Éclair à l'écran de ce seul joueur ({@code strength} de 0 à 1). */
	public static void flashPlayer(ServerPlayer player, float strength, int color) {
		sendTo(player, ScreenFxPayload.FLASH, strength, color, 8);
	}

	private static void sendTo(ServerPlayer player, int kind, float strength, int color, int ticks) {
		if (ServerPlayNetworking.canSend(player, ScreenFxPayload.TYPE)) {
			ServerPlayNetworking.send(player, new ScreenFxPayload(kind, strength, color & 0xFFFFFF, ticks));
		}
	}

	private static void send(ServerLevel level, Vec3 at, double radius, int kind, float strength, int color, int ticks) {
		for (ServerPlayer player : level.players()) {
			double d = player.position().distanceTo(at);
			if (d > radius || !ServerPlayNetworking.canSend(player, ScreenFxPayload.TYPE)) {
				continue;
			}
			float falloff = (float) (1.0 - d / radius);
			ServerPlayNetworking.send(player, new ScreenFxPayload(kind, strength * (0.25F + 0.75F * falloff), color & 0xFFFFFF, ticks));
		}
	}
}
