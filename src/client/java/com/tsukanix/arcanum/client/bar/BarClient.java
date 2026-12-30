package com.tsukanix.arcanum.client.bar;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.bar.ExtraSlots;
import com.tsukanix.arcanum.bar.SecondBar;
import com.tsukanix.arcanum.bar.SwapPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;

/** La touche ALT, le repère à côté de la barre d'objets, et le dessin des places ajoutées à l'inventaire. */
public final class BarClient {
	/** Le panneau sous l'inventaire. */
	private static final int PANEL_X = 1;
	private static final int PANEL_W = 174;
	private static final int PANEL_H = 28;
	/** Dans l'inventaire créatif, les onglets prennent le bas : la barre se range à gauche, debout. */
	public static final int CREATIVE_BAR_X = -22;
	public static final int CREATIVE_BAR_Y = -13;
	public static final int CREATIVE_LANTERN_X = 17;
	public static final int CREATIVE_LANTERN_Y = 20;

	private static final int EDGE = 0xFF000000;
	private static final int FACE = 0xFFC6C6C6;
	private static final int LIGHT = 0xFFFFFFFF;
	private static final int SHADE = 0xFF555555;
	private static final int HOLE = 0xFF8B8B8B;
	private static final int HOLE_DARK = 0xFF373737;

	private static final int MARK_W = 11;
	private static final int MARK_H = 9;
	/** À gauche de l'autre main. */
	private static final int MARK_X = -91 - 29 - 3 - MARK_W;
	private static final int ON = 0xFFFFD27A;
	private static final int OFF = 0xFF6A6480;

	private BarClient() {
	}

	/** Branche le repère. */
	public static void init() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Arcanum.id("second_bar"), BarClient::mark);
	}

	/** Déclare la touche ALT de gauche dans la catégorie d'Arcanum. */
	public static void register(KeyMapping.Category category) {
		KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanum.second_bar", InputConstants.Type.KEYBOARD, InputConstants.KEY_LALT, category));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (key.consumeClick()) {
				if (mc.player != null && ClientPlayNetworking.canSend(SwapPayload.TYPE)) {
					ClientPlayNetworking.send(new SwapPayload());
				}
			}
		});
	}

	/** « 1 » et « 2 » : la barre en main est allumée. */
	private static void mark(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Player p = mc.player;
		if (p == null || SecondBar.locked(p)) {
			return;
		}
		boolean second = SecondBar.flipped(p);
		int x = g.guiWidth() / 2 + MARK_X;
		int y = g.guiHeight() - 1 - 2 * MARK_H - 2;
		for (int i = 0; i < 2; i++) {
			boolean on = second == (i == 1);
			int top = y + i * (MARK_H + 1);
			g.fill(x, top, x + MARK_W, top + MARK_H, on ? 0xD03A2C66 : 0x90100C1C);
			g.outline(x, top, MARK_W, MARK_H, on ? ON : OFF);
			g.text(mc.font, String.valueOf(i + 1), x + 3, top + 1, on ? ON : OFF, false);
		}
	}

	/** Le fond des places dans l'inventaire de survie. */
	public static void survival(GuiGraphicsExtractor g, int left, int top) {
		hole(g, left + ExtraSlots.LANTERN_X, top + ExtraSlots.LANTERN_Y);
		panel(g, left + PANEL_X, top + ExtraSlots.BAR_Y - 6, PANEL_W, PANEL_H);
		for (int i = 0; i < SecondBar.SIZE; i++) {
			hole(g, left + ExtraSlots.BAR_X + i * 18, top + ExtraSlots.BAR_Y);
		}
	}

	/** Le fond des places dans l'inventaire créatif. */
	public static void creative(GuiGraphicsExtractor g, int left, int top) {
		hole(g, left + CREATIVE_LANTERN_X, top + CREATIVE_LANTERN_Y);
		panel(g, left + CREATIVE_BAR_X - 6, top + CREATIVE_BAR_Y - 6, PANEL_H, PANEL_W);
		for (int i = 0; i < SecondBar.SIZE; i++) {
			hole(g, left + CREATIVE_BAR_X, top + CREATIVE_BAR_Y + i * 18);
		}
	}

	/** La souris est-elle sur le panneau ajouté ? Y cliquer ne jette pas l'objet tenu. */
	public static boolean overSurvival(double x, double y, int left, int top) {
		return in(x, y, left + PANEL_X, top + ExtraSlots.BAR_Y - 6, PANEL_W, PANEL_H);
	}

	/** Pareil, dans l'inventaire créatif. */
	public static boolean overCreative(double x, double y, int left, int top) {
		return in(x, y, left + CREATIVE_BAR_X - 6, top + CREATIVE_BAR_Y - 6, PANEL_H, PANEL_W);
	}

	private static boolean in(double x, double y, int x0, int y0, int w, int h) {
		return x >= x0 && x < x0 + w && y >= y0 && y < y0 + h;
	}

	private static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, FACE);
		g.outline(x, y, w, h, EDGE);
		g.fill(x + 1, y + 1, x + w - 2, y + 3, LIGHT);
		g.fill(x + 1, y + 1, x + 3, y + h - 2, LIGHT);
		g.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, SHADE);
		g.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, SHADE);
	}

	/** Une case creuse, comme celles du jeu. */
	private static void hole(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x - 1, y - 1, x + 17, y + 17, HOLE);
		g.fill(x - 1, y - 1, x + 16, y, HOLE_DARK);
		g.fill(x - 1, y - 1, x, y + 16, HOLE_DARK);
		g.fill(x, y + 16, x + 17, y + 17, LIGHT);
		g.fill(x + 16, y, x + 17, y + 17, LIGHT);
	}
}
