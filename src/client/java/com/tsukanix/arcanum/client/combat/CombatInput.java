package com.tsukanix.arcanum.client.combat;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.client.weapon.WeaponInput;
import com.tsukanix.arcanum.combat.CombatInputPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Touches de défense, bâton ou arme en main (Options → Contrôles) : V = parade puis garde, C = esquive. */
public final class CombatInput {
	private static KeyMapping guard;
	private static KeyMapping dodge;
	private static boolean guarding;

	private CombatInput() {
	}

	/** Déclare les touches de garde (V) et d'esquive (C) dans la catégorie d'Arcanum. */
	public static void init(KeyMapping.Category category) {
		guard = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanum.guard", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, category));
		dodge = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanum.dodge", InputConstants.Type.KEYBOARD, InputConstants.KEY_C, category));
		// Au début du tick, comme le bâton : la direction des touches part juste avant, avec le mouvement.
		ClientTickEvents.START_CLIENT_TICK.register(CombatInput::tick);
	}

	private static void tick(Minecraft mc) {
		boolean active = WeaponInput.guards(mc.player) && mc.gui.screen() == null;
		boolean down = active && guard.isDown();
		if (down != guarding) {
			guarding = down;
			send(down ? CombatInputPayload.GUARD_DOWN : CombatInputPayload.GUARD_UP);
		}
		while (dodge.consumeClick()) {
			if (active) {
				send(CombatInputPayload.DODGE);
			}
		}
	}

	private static void send(int action) {
		if (Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(CombatInputPayload.TYPE)) {
			ClientPlayNetworking.send(new CombatInputPayload(action));
		}
	}
}
