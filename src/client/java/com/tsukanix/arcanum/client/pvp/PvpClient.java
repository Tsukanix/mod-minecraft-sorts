package com.tsukanix.arcanum.client.pvp;

import java.util.List;
import java.util.Locale;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.arena.OpenSpellChoicePayload;
import com.tsukanix.arcanum.arena.PvpStatePayload;
import com.tsukanix.arcanum.client.hud.ManaHud;
import com.tsukanix.arcanum.network.VersionPayload;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.Loadout;

import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/** Ce que voit un combattant du Colisée : tableau des scores en haut à droite, sorts et recharges sur le bord droit, écran de victoire. */
public final class PvpClient {
	private static final PvpStatePayload NOTHING = PvpStatePayload.nothing();
	private static PvpStatePayload state = NOTHING;

	private PvpClient() {
	}

	/** Branche le tableau de la partie et la réception de son état ({@code PvpStatePayload}). */
	public static void init() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.INFO_BAR, Arcanum.id("pvp"), PvpClient::extract);
		ClientPlayNetworking.registerGlobalReceiver(PvpStatePayload.TYPE, (payload, context) -> state = payload);
		ClientPlayNetworking.registerGlobalReceiver(OpenSpellChoicePayload.TYPE,
			(payload, context) -> context.client().gui.setScreen(new SpellChoiceScreen(payload.chosen())));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> state = NOTHING);
		// Jar différent de celui de l'hôte : on part avec un message clair.
		ClientConfigurationNetworking.registerGlobalReceiver(VersionPayload.TYPE, (payload, context) -> {
			if (!payload.version().equals(VersionPayload.mine())) {
				context.responseSender().disconnect(VersionPayload.mismatch(payload.version(), VersionPayload.mine()));
			}
		});
	}

	/** Dernier état de partie reçu du serveur. */
	public static PvpStatePayload state() {
		return state;
	}

	/** Est-on dans la loge, à choisir ses sorts ? */
	public static boolean choosing() {
		return state.phase() == PvpStatePayload.CHOOSING;
	}

	/** Un nombre de ticks écrit en minutes et secondes ({@code 3:07}). */
	public static String clock(int ticks) {
		int s = ticks / 20;
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}

	private static void extract(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Player player = mc.player;
		if (player == null || state.phase() == PvpStatePayload.NONE) {
			return;
		}
		if (state.phase() == PvpStatePayload.VICTORY) {
			board(g, mc.font, player, g.guiWidth() / 2 - 80, g.guiHeight() / 2 - 20, 160, 8);
			return;
		}
		board(g, mc.font, player, g.guiWidth() - 146, 4, 118, 5);
		if (player.getMainHandItem().is(Colosseum.PVP_STAFF)) {
			spells(g, mc.font, player);
		}
	}

	/** Les {@code max} premiers, et le joueur lui-même s'il est plus bas. */
	private static void board(GuiGraphicsExtractor g, Font font, Player player, int x, int y, int w, int max) {
		List<PvpStatePayload.Row> rows = state.rows();
		String me = player.getScoreboardName();
		int own = -1;
		for (int i = 0; i < rows.size(); i++) {
			own = rows.get(i).name().equals(me) ? i : own;
		}
		int shown = Math.min(max, rows.size());
		boolean extra = own >= shown;
		boolean teams = rows.stream().anyMatch(r -> r.team() != 0);
		int top = teams ? 25 : 14;
		int h = top + (shown + (extra ? 1 : 0)) * 10 + 2;
		g.fill(x, y, x + w, y + h, 0xA0100C1C);
		g.outline(x, y, w, h, 0xFF8A6A2A);
		g.text(font, Component.translatable("screen.arcanum.pvp.board." + state.mode(), state.goal()), x + 4, y + 3, 0xFFFFD27A, true);
		String clock = clock(state.ticksLeft());
		g.text(font, clock, x + w - 4 - font.width(clock), y + 3, 0xFFFFFFFF, true);
		if (teams) { // le score des camps, en grand au-dessus des joueurs
			String red = String.valueOf(state.red());
			String blue = String.valueOf(state.blue());
			g.fill(x + 1, y + 13, x + w / 2, y + 23, 0x80B02A2A);
			g.fill(x + w / 2, y + 13, x + w - 1, y + 23, 0x802A5AB0);
			g.text(font, red, x + w / 4 - font.width(red) / 2, y + 14, 0xFFFFFFFF, true);
			g.text(font, blue, x + w * 3 / 4 - font.width(blue) / 2, y + 14, 0xFFFFFFFF, true);
		}
		for (int i = 0; i < shown + (extra ? 1 : 0); i++) {
			int k = i < shown ? i : own;
			PvpStatePayload.Row row = rows.get(k);
			int color = row.team() == 1 ? k == own ? 0xFFFFC0B8 : 0xFFFF7A6E : row.team() == 2 ? k == own ? 0xFFC4DCFF : 0xFF7FB0FF : k == own ? 0xFFFFE9A0 : 0xFFD8D8E0;
			String score = row.kills() + " / " + (row.lives() < 0 ? row.deaths() : row.lives() + "\u2764");
			String name = k + 1 + ". " + row.name();
			g.text(font, font.plainSubstrByWidth(name, w - 14 - font.width(score)), x + 4, y + top + i * 10, color, true);
			g.text(font, score, x + w - 4 - font.width(score), y + top + i * 10, color, true);
		}
	}

	/** Une case par sort : icône, voile et secondes pendant la recharge ; le sort choisi est encadré, avec son nom. */
	private static void spells(GuiGraphicsExtractor g, Font font, Player player) {
		Loadout loadout = player.getAttached(Loadout.DATA);
		if (loadout == null || loadout.slots().isEmpty()) {
			return;
		}
		int n = loadout.slots().size();
		int step = Math.min(18, (g.guiHeight() - 84) / n);
		int x = g.guiWidth() - 20;
		int y = Math.max(76, (g.guiHeight() - n * step) / 2);
		for (int i = 0; i < n; i++) {
			Identifier id = loadout.slots().get(i);
			int top = y + i * step;
			int size = step - 2;
			boolean selected = id.equals(loadout.selectedId());
			g.fill(x, top, x + size, top + size, 0xA0100C1C);
			icon(g, id, x, top, size);
			cooldown(g, font, id, x, top, size, size);
			if (selected) {
				int color = 0xFF000000 | SpellColors.of(id.getPath());
				g.outline(x - 1, top - 1, size + 2, size + 2, color);
				Component name = Component.translatable("spell." + id.getNamespace() + "." + id.getPath());
				g.text(font, name, x - 5 - font.width(name), top + (size - 8) / 2, color, true);
			}
		}
	}

	/** Dessine l'icône d'un sort dans un carré de {@code size} pixels. */
	public static void icon(GuiGraphicsExtractor g, Identifier id, int x, int y, int size) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 16F, size / 16F);
		g.blit(GuiPipeline.TEXTURED, Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/spell/" + id.getPath() + ".png"), 0, 0, 0F, 0F, 16, 16, 16, 16);
		g.pose().popMatrix();
	}

	/** Voile qui se vide et temps qui reste, sur une case. Rien si le sort est prêt. */
	public static void cooldown(GuiGraphicsExtractor g, Font font, Identifier id, int x, int y, int w, int h) {
		float left = ManaHud.cooldownLeft(id);
		if (left <= 0) {
			return;
		}
		int veil = Math.max(1, Math.round(h * Math.min(1F, left / ManaHud.cooldownTotal(id))));
		g.fill(x, y, x + w, y + h, 0x70000000);
		g.fill(x, y + h - veil, x + w, y + h, 0xA0000000);
		String text = left >= 200 ? String.valueOf((int) Math.ceil(left / 20)) : String.format(Locale.ROOT, "%.1f", left / 20);
		g.pose().pushMatrix();
		g.pose().translate(x + w / 2F, y + h / 2F - 3);
		g.pose().scale(0.75F, 0.75F);
		g.centeredText(font, text, 0, 0, 0xFFFFFFFF);
		g.pose().popMatrix();
	}
}
