package com.tsukanix.arcanum.client.infusion;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Un ingrédient à l'écran : son image, ce qu'on en a sur ce qu'il en faut, et son nom sous la souris. */
final class Recipes {
	static final int ENOUGH = 0xFF8CE08C;
	static final int MISSING = 0xFFFF8A8A;
	static final int DIM = 0xFF9A8CC0;

	private Recipes() {
	}

	/** Dessine l'ingrédient ; « 3/4 », vert s'il y en a assez. Rend la place prise en largeur. */
	static int need(GuiGraphicsExtractor g, Font font, ItemStack icon, int have, int need, int x, int y, int mx, int my) {
		String text = Math.min(have, 999) + "/" + need;
		g.text(font, text, x + 18, y + 4, have >= need ? ENOUGH : MISSING, true);
		return 18 + font.width(text) + icon(g, font, icon, "", x, y, mx, my, Component.literal(text).withStyle(have >= need ? ChatFormatting.GREEN : ChatFormatting.RED));
	}

	/** Une image avec ce nombre dessus, son nom sous la souris, et ces lignes en dessous. */
	static int icon(GuiGraphicsExtractor g, Font font, ItemStack icon, String count, int x, int y, int mx, int my, Component... more) {
		g.item(icon, x, y);
		if (!count.isEmpty()) {
			g.itemDecorations(font, icon, x, y, count);
		}
		if (mx >= x && mx < x + 16 && my >= y && my < y + 16) {
			List<Component> lines = new java.util.ArrayList<>(List.of(icon.getHoverName()));
			lines.addAll(List.of(more));
			g.setComponentTooltipForNextFrame(font, lines, mx, my);
		}
		return 0;
	}
}
