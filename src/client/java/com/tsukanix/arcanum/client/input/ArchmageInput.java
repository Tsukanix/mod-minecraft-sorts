package com.tsukanix.arcanum.client.input;

import java.util.Arrays;

import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.gear.ArmorMovePayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Vague 13 : repère les doubles appuis de l'armure d'archimage (Sauter, et les 4 touches de déplacement, configurables
 * dans Contrôles) et prévient le serveur. Le serveur vérifie l'armure et le temps de recharge.
 */
public final class ArchmageInput {
	/** Deux appuis à moins de ce nombre de ticks = double appui. */
	static final int DOUBLE_TAP_TICKS = 7;

	/** Pour chaque touche (saut, avant, arrière, gauche, droite) : état au tick précédent et tick du dernier appui. */
	private static final boolean[] WAS_DOWN = new boolean[5];
	private static final long[] LAST_PRESS = { -100, -100, -100, -100, -100 };
	private static long tick;

	private ArchmageInput() {
	}

	/** Surveille à chaque tick les doubles appuis de la panoplie d'archimage. */
	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ArchmageInput::tick);
	}

	private static void tick(Minecraft mc) {
		tick++;
		LocalPlayer player = mc.player;
		if (player == null || mc.gui.screen() != null || !ArchmageArmor.wearsFullSet(player)) {
			Arrays.fill(WAS_DOWN, false);
			return;
		}
		KeyMapping[] keys = { mc.options.keyJump, mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight };
		for (int i = 0; i < keys.length; i++) {
			boolean down = keys[i].isDown();
			if (down && !WAS_DOWN[i]) {
				if (tick - LAST_PRESS[i] <= DOUBLE_TAP_TICKS) {
					ClientPlayNetworking.send(new ArmorMovePayload(i));
					LAST_PRESS[i] = -100; // un triple appui ne relance pas
				} else {
					LAST_PRESS[i] = tick;
				}
			}
			WAS_DOWN[i] = down;
		}
	}
}
