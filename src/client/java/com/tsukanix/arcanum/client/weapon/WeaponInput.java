package com.tsukanix.arcanum.client.weapon;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.weapon.Arms;
import com.tsukanix.arcanum.weapon.ArmsInputPayload;
import com.tsukanix.arcanum.weapon.ModWeapons;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Les touches des armes : X pour l'attaque spéciale (accroupi : le sortilège de l'arme) et le pouvoir d'un outil, le clic d'attaque en
 * bloquant pour un coup de bouclier, et le même clic pour les traits de la baguette.
 */
public final class WeaponInput {
	private static final int WAND_EVERY = 5;

	private static KeyMapping special;
	private static boolean down;
	private static int wait;
	/** Le clic d'attaque est caché au jeu le temps d'un tick : il est rendu à la fin. */
	private static boolean hidden;

	private WeaponInput() {
	}

	/** Déclare la touche X dans la catégorie d'Arcanum. */
	public static void register(KeyMapping.Category category) {
		special = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanum.special", InputConstants.Type.KEYBOARD, InputConstants.KEY_X, category));
		ClientTickEvents.START_CLIENT_TICK.register(WeaponInput::tick);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (hidden) {
				hidden = false;
				mc.options.keyAttack.setDown(true);
			}
		});
	}

	/** Ce joueur tient-il une arme avec laquelle on pare et on esquive ? */
	public static boolean guards(LocalPlayer p) {
		return p != null && Arms.guards(p);
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		boolean active = p != null && mc.gui.screen() == null && !p.isSpectator();
		boolean now = active && special.isDown() && (p.isBlocking() || Arms.held(p) != null || Tree.ofTool(p.getMainHandItem()) != null || p.getMainHandItem().isDamageableItem());
		if (now != down) {
			down = now;
			send(now ? ArmsInputPayload.SPECIAL_DOWN : ArmsInputPayload.SPECIAL_UP);
		}
		if (!active) {
			return;
		}
		wait = Math.max(0, wait - 1);
		if (p.isBlocking()) {
			while (mc.options.keyAttack.consumeClick()) {
				send(ArmsInputPayload.BASH);
			}
		} else if (ModWeapons.wand(p.getMainHandItem())) {
			boolean click = mc.options.keyAttack.isDown();
			hidden = click;
			while (mc.options.keyAttack.consumeClick()) {
				click = true;
			}
			mc.options.keyAttack.setDown(false); // la baguette ne frappe pas et ne mine pas
			if (click && wait == 0) {
				wait = WAND_EVERY;
				send(ArmsInputPayload.SHOOT);
			}
		}
	}

	private static void send(int action) {
		if (Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(ArmsInputPayload.TYPE)) {
			ClientPlayNetworking.send(new ArmsInputPayload(action));
		}
	}
}
