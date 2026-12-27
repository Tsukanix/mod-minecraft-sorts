package com.tsukanix.arcanum.client.map;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.client.ClientSettings;
import com.tsukanix.arcanum.map.GoalsPayload;
import com.tsukanix.arcanum.map.Marker;
import com.tsukanix.arcanum.map.Markers;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * La barre du haut : une boussole où glissent les quêtes suivies et les points de la carte. Jamais un autre joueur. Elle ne se montre que
 * s'il y a quelque chose à suivre, et les barres de boss descendent alors dessous.
 */
public final class GoalBar {
	/** Réglage du joueur, dans arcanum-client.properties. */
	static final String SETTING = "goal_bar";
	private static final int HALF = 100;
	private static final int TOP = 5;
	private static final int HIGH = 11;
	/** Place prise en haut de l'écran quand elle se montre. */
	private static final int ROOM = 27;
	/** Angle montré de chaque côté. */
	private static final float VIEW = 100;
	private static final float FOCUS = 14;
	private static final int STEP = 6;
	private static final String[] WINDS = {"s", "w", "n", "e"};
	private static final int QUEST = 0xFFD27A;

	private record Target(Component name, BlockPos at, int radius, int color) {
	}

	private static List<GoalsPayload.Goal> goals = List.of();

	private GoalBar() {
	}

	/** Branche la barre, et fait descendre celles des boss. */
	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(GoalsPayload.TYPE, (payload, context) -> goals = payload.goals());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> goals = List.of()));
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Arcanum.id("goals"), GoalBar::extract);
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, vanilla -> new HudElement() {
			@Override
			public void update(DeltaTracker delta) {
				vanilla.update(delta);
			}

			@Override
			public void extractRenderState(GuiGraphicsExtractor g) {
				g.pose().pushMatrix();
				g.pose().translate(0, shown() ? ROOM : 0);
				vanilla.extractRenderState(g);
				g.pose().popMatrix();
			}
		});
	}

	/** Les buts des quêtes suivies, pour la carte. */
	static List<GoalsPayload.Goal> goals() {
		return goals;
	}

	private static List<Target> targets(LocalPlayer p) {
		List<Target> out = new ArrayList<>();
		for (GoalsPayload.Goal goal : goals) {
			goal.at().ifPresent(at -> out.add(new Target(goal.title(), at, goal.radius(), QUEST)));
		}
		for (Marker m : Markers.of(p)) {
			if (m.type().guides() && m.world().equals(p.level().dimension().identifier())) {
				out.add(new Target(m.name(), m.pos(), 0, m.type().color));
			}
		}
		return out;
	}

	/** Se montre-t-elle en ce moment ? */
	private static boolean shown() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && !p.isSpectator() && ClientSettings.on(SETTING) && !ArenaMaps.is(p.level()) && (!goals.isEmpty() || !targets(p).isEmpty());
	}

	private static void extract(GuiGraphicsExtractor g) {
		if (!shown()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		Font font = mc.font;
		int cx = g.guiWidth() / 2;
		g.fillGradient(cx - HALF, TOP, cx + HALF, TOP + HIGH, 0xA0100C1C, 0x60100C1C);
		g.fill(cx - HALF, TOP + HIGH, cx + HALF, TOP + HIGH + 1, 0xFF8A6A2A);
		g.fill(cx, TOP + HIGH - 2, cx + 1, TOP + HIGH + 2, 0xFFFFFFFF);
		for (int i = 0; i < WINDS.length; i++) {
			float turn = Mth.wrapDegrees(i * 90 - p.getYRot());
			if (Math.abs(turn) < VIEW) {
				Component wind = Component.translatable("compass.arcanum." + WINDS[i]);
				g.centeredText(font, wind, cx + Math.round(turn / VIEW * HALF), TOP + 2, 0xFF8A84A8);
			}
		}
		Target focus = null;
		float nearest = FOCUS;
		for (Target t : targets(p)) {
			double dx = t.at.getX() + 0.5 - p.getX();
			double dz = t.at.getZ() + 0.5 - p.getZ();
			if (t.radius > 0 && dx * dx + dz * dz < t.radius * t.radius) {
				if (focus == null) {
					focus = t; // déjà dans la zone : plus de direction, seulement le but
				}
				continue;
			}
			float turn = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - p.getYRot());
			int x = cx + Math.round(Math.clamp(turn / VIEW, -1F, 1F) * (HALF - 4));
			icon(g, x, TOP + 5, 0xFF000000 | t.color, t.radius > 0);
			double dy = t.at.getY() - p.getY();
			if (t.radius == 0 && Math.abs(dy) > STEP) {
				g.text(font, dy > 0 ? "▲" : "▼", x + 5, TOP + 2, 0xFF000000 | t.color, false);
			}
			if (Math.abs(turn) < nearest) {
				nearest = Math.abs(turn);
				focus = t;
			}
		}
		Component text = focus == null ? goals.isEmpty() ? null : goals.getFirst().title() : line(p, focus);
		if (text != null) {
			g.pose().pushMatrix();
			g.pose().translate(cx, TOP + HIGH + 4);
			g.pose().scale(0.8F, 0.8F);
			g.centeredText(font, text, 0, 0, 0xFF000000 | (focus == null ? QUEST : focus.color));
			g.pose().popMatrix();
		}
	}

	private static Component line(LocalPlayer p, Target t) {
		int far = (int) Math.hypot(t.at.getX() + 0.5 - p.getX(), t.at.getZ() + 0.5 - p.getZ());
		return t.radius > 0 && far < t.radius ? Component.translatable("hud.arcanum.goal.here", t.name) : Component.translatable("hud.arcanum.goal", t.name, far);
	}

	/** Un losange pour un lieu exact, un losange creux pour une zone. */
	static void icon(GuiGraphicsExtractor g, int x, int y, int color, boolean hollow) {
		for (int i = -3; i <= 3; i++) {
			int w = 3 - Math.abs(i);
			g.fill(x - w - 1, y + i, x + w + 2, y + i + 1, 0xFF100C1C);
		}
		for (int i = -2; i <= 2; i++) {
			int w = 2 - Math.abs(i);
			if (hollow && w > 0) {
				g.fill(x - w, y + i, x - w + 1, y + i + 1, color);
				g.fill(x + w, y + i, x + w + 1, y + i + 1, color);
			} else {
				g.fill(x - w, y + i, x + w + 1, y + i + 1, color);
			}
		}
	}
}
