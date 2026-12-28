package com.tsukanix.arcanum.client.weapon;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.weapon.Arms;
import com.tsukanix.arcanum.weapon.ArmsPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Sous le viseur : un point par coup de la suite, le dernier plus gros, et deux petits traits pour les recharges de l'arme. */
public final class ChainHud {
	private static final int GAP = 7;
	private static final int DOWN = 26;
	private static final int BAR = 11;
	private static final int DARK = 0xB0100C1C;
	private static final int WHITE = 0xFFFFFFFF;

	private static ArmsPayload state = ArmsPayload.NOTHING;
	private static int clock;
	private static int at;
	private static int specialTotal = 1;
	private static int spellTotal = 1;

	private ChainHud() {
	}

	/** Branche le dessin et la réception. */
	public static void init() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Arcanum.id("chain"), ChainHud::extract);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> clock++);
		ClientPlayNetworking.registerGlobalReceiver(ArmsPayload.TYPE, (payload, context) -> {
			if (payload.special() > left(state.special())) {
				specialTotal = Math.max(1, payload.special());
			}
			if (payload.spell() > left(state.spell())) {
				spellTotal = Math.max(1, payload.spell());
			}
			state = payload;
			at = clock;
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> state = ArmsPayload.NOTHING));
	}

	/** Coups déjà donnés dans la suite en cours. */
	static int step() {
		return state.step();
	}

	/** Longueur de la suite de l'arme tenue, ou 0 si elle n'est pas apprise. */
	static int length() {
		return state.length();
	}

	private static int left(int ticks) {
		return Math.max(0, ticks - (clock - at));
	}

	private static void extract(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.player.isSpectator() || state.length() == 0) {
			return;
		}
		Tree tree = mc.player.isBlocking() ? Tree.SHIELD : Arms.held(mc.player);
		if (tree == null) {
			return;
		}
		int color = 0xFF000000 | tree.color;
		int x = g.guiWidth() / 2 - (state.length() - 1) * GAP / 2;
		int y = g.guiHeight() / 2 + DOWN;
		if (state.step() > 0) {
			for (int i = 0; i < state.length(); i++) {
				int size = i == state.length() - 1 ? 2 : 1;
				int cx = x + i * GAP;
				g.fill(cx - size - 1, y - size - 1, cx + size + 2, y + size + 2, DARK);
				if (i < state.step()) {
					g.fill(cx - size, y - size, cx + size + 1, y + size + 1, color);
				} else if (i == state.length() - 1 && state.runic() && clock / 3 % 2 == 0) {
					g.fill(cx - size, y - size, cx + size + 1, y + size + 1, WHITE); // lancer le sort maintenant
				}
			}
			for (int i = 0; i < state.flow(); i++) {
				g.fill(x + i * 3, y + 5, x + i * 3 + 2, y + 6, WHITE);
			}
		}
		bar(g, g.guiWidth() / 2 - BAR - 1, y + 8, left(state.special()), specialTotal, color);
		bar(g, g.guiWidth() / 2 + 1, y + 8, left(state.spell()), spellTotal, 0xFFFFD27A);
	}

	private static void bar(GuiGraphicsExtractor g, int x, int y, int left, int total, int color) {
		if (left > 0) {
			g.fill(x, y, x + BAR, y + 1, DARK);
			g.fill(x, y, x + Math.round(BAR * (1 - left / (float) total)), y + 1, color);
		}
	}
}
