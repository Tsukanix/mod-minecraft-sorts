package com.tsukanix.arcanum.client.combat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Locale;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.client.fx.ScreenFxClient;
import com.tsukanix.arcanum.client.input.StaffInput;
import com.tsukanix.arcanum.combat.CombatHitPayload;
import com.tsukanix.arcanum.combat.CombatStatePayload;
import com.tsukanix.arcanum.combat.Reaction;
import com.tsukanix.arcanum.network.ScreenFxPayload;
import com.tsukanix.arcanum.particle.SpellColors;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Ce que le combat montre à l'écran : repère de coup autour du viseur, compteur de combo, nom de la réaction, ce qui vient
 * de me toucher (à gauche), garde et esquive sous le viseur. Rien quand il ne se passe rien.
 */
public final class CombatHud {
	private static final int MARKER_TICKS = 7;
	private static final int CHAIN_TICKS = 60;
	private static final int WORD_TICKS = 26;
	private static final int FEED_TICKS = 90;
	private static final int FEED_MAX = 4;
	private static final int[] TIER_COLOR = { 0xFFFFFF, 0xFFFFFF, 0xFFE27A, 0xFF9A3C, 0xFF4A5A };

	private record Line(Component text, int color, int born) {
	}

	private static int clock;
	private static int markerAt = -1000;
	private static int markerTier;
	private static int chainAt = -1000;
	private static int chain;
	private static float total;
	private static float scale = 1;
	private static int wordAt = -1000;
	private static Component word = Component.empty();
	private static int wordColor;
	private static final Deque<Line> FEED = new ArrayDeque<>();

	private static CombatStatePayload state = new CombatStatePayload(1, false, 0, 0, 0);
	private static int stateAt;
	private static int dodgeTotal = 1;

	private CombatHud() {
	}

	/**
	 * Branche l'affichage du combat (repère de coup, combo, réaction, coups reçus, garde) et la réception de {@code CombatHit} et {@code
	 * CombatState}.
	 */
	public static void init() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Arcanum.id("combat"), CombatHud::extract);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> clock++);
		ClientPlayNetworking.registerGlobalReceiver(CombatHitPayload.TYPE, (payload, context) -> hit(payload));
		ClientPlayNetworking.registerGlobalReceiver(CombatStatePayload.TYPE, (payload, context) -> {
			if (payload.dodgeIn() > left(state.dodgeIn())) {
				dodgeTotal = Math.max(1, payload.dodgeIn());
			}
			state = payload;
			stateAt = clock;
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			FEED.clear();
			HitStop.clear();
			state = new CombatStatePayload(1, false, 0, 0, 0);
			chainAt = markerAt = wordAt = -1000;
		}));
	}

	private static int left(int ticks) {
		return Math.max(0, ticks - (clock - stateAt));
	}

	private static void say(String key, int color) {
		word = Component.translatable("combat.arcanum." + key);
		wordColor = color;
		wordAt = clock;
	}

	private static void hit(CombatHitPayload p) {
		boolean touched = p.kind() == CombatHitPayload.HIT || p.kind() == CombatHitPayload.INTERRUPT;
		if (touched) {
			HitStop.hit(p.target(), p.tier());
			float shake = (p.mine() ? 0.35F : 0.12F) * p.tier();
			ScreenFxClient.play(new ScreenFxPayload(ScreenFxPayload.SHAKE, shake, 0, 3 + p.tier()));
		}
		if (p.mine()) {
			received(p, touched);
			return;
		}
		if (touched) {
			markerAt = clock;
			markerTier = p.tier();
			chain = p.chain();
			total = p.total();
			scale = p.scale();
			chainAt = clock;
			if (p.reaction() >= 0) {
				Reaction r = Reaction.values()[p.reaction()];
				say("reaction." + r.name().toLowerCase(Locale.ROOT), r.color);
			}
			if (p.kind() == CombatHitPayload.INTERRUPT) {
				say("interrupted", 0xFFB84A);
			}
			return;
		}
		switch (p.kind()) { // la défense de l'autre
			case CombatHitPayload.PARRY -> say("their_parry", 0xBFE8FF);
			case CombatHitPayload.BREAK -> say("their_break", 0xFFB84A);
			case CombatHitPayload.DODGE -> say("their_dodge", 0xCDEBFF);
			default -> {
			}
		}
	}

	private static void received(CombatHitPayload p, boolean touched) {
		switch (p.kind()) {
			case CombatHitPayload.PARRY -> say("parry", 0xFFF3C4);
			case CombatHitPayload.DODGE -> say("dodge", 0xCDEBFF);
			case CombatHitPayload.BREAK -> say("break", 0xFF6A6A);
			case CombatHitPayload.INTERRUPT -> say("cut", 0xFF6A6A);
			default -> {
			}
		}
		if (!touched || p.amount() < 0.05F) {
			return;
		}
		Component spell = p.spell().equals(CombatHitPayload.NO_SPELL) ? Component.translatable("combat.arcanum.melee")
			: Component.translatable("spell." + p.spell().getNamespace() + "." + p.spell().getPath());
		Component line = Component.translatable("combat.arcanum.feed", spell, p.from(), String.format(Locale.ROOT, "%.1f", p.amount()));
		FEED.addFirst(new Line(line, 0xFF000000 | SpellColors.of(p.spell().getPath()), clock));
		while (FEED.size() > FEED_MAX) {
			FEED.removeLast();
		}
	}

	// ------------------------------------------------------------------ dessin

	private static void extract(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.player.isSpectator()) {
			return;
		}
		Font font = mc.font;
		int cx = g.guiWidth() / 2;
		int cy = g.guiHeight() / 2;
		marker(g, cx, cy);
		counter(g, font, cx, cy);
		word(g, font, cx, cy);
		feed(g, font, cy);
		if (StaffInput.holdsStaff(mc.player)) {
			defense(g, cx, cy);
		}
	}

	/** Quatre traits en diagonale qui s'écartent : plus gros et plus colorés quand le tier monte. */
	private static void marker(GuiGraphicsExtractor g, int cx, int cy) {
		int age = clock - markerAt;
		if (age >= MARKER_TICKS) {
			return;
		}
		int color = alpha(TIER_COLOR[Math.clamp(markerTier, 0, 4)], 1F - age / (float) MARKER_TICKS);
		int from = 4 + age / 2;
		int length = 3 + markerTier;
		for (int i = 0; i < length; i++) {
			int d = from + i;
			g.fill(cx - d - 1, cy - d - 1, cx - d, cy - d, color);
			g.fill(cx + d, cy - d - 1, cx + d + 1, cy - d, color);
			g.fill(cx - d - 1, cy + d, cx - d, cy + d + 1, color);
			g.fill(cx + d, cy + d, cx + d + 1, cy + d + 1, color);
		}
	}

	private static void counter(GuiGraphicsExtractor g, Font font, int cx, int cy) {
		int age = clock - chainAt;
		if (age >= CHAIN_TICKS || chain < 2) {
			return;
		}
		float fade = age < CHAIN_TICKS - 15 ? 1F : (CHAIN_TICKS - age) / 15F;
		float pop = age < 5 ? 1.7F - 0.08F * age : 1.3F;
		int color = alpha(chain >= 6 ? 0xFF4A5A : chain >= 4 ? 0xFF9A3C : 0xFFE27A, fade);
		g.pose().pushMatrix();
		g.pose().translate(cx + 20, cy - 14);
		g.pose().scale(pop, pop);
		g.text(font, "×" + chain, 0, 0, color, true);
		g.pose().popMatrix();
		String detail = String.format(Locale.ROOT, "%.0f", total) + (Math.abs(scale - 1) < 0.01F ? "" : "  (" + Math.round(scale * 100) + " %)");
		g.pose().pushMatrix();
		g.pose().translate(cx + 20, cy + 1);
		g.pose().scale(0.75F, 0.75F);
		g.text(font, detail, 0, 0, alpha(scale < 0.99F ? 0xB0B0C0 : 0xFFFFFF, fade), true);
		g.pose().popMatrix();
	}

	private static void word(GuiGraphicsExtractor g, Font font, int cx, int cy) {
		int age = clock - wordAt;
		if (age >= WORD_TICKS) {
			return;
		}
		float fade = age < WORD_TICKS - 8 ? 1F : (WORD_TICKS - age) / 8F;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy - 30 - Math.min(6, age));
		float pop = age < 4 ? 1.5F - 0.09F * age : 1.15F;
		g.pose().scale(pop, pop);
		g.text(font, word, -font.width(word) / 2, 0, alpha(wordColor, fade), true);
		g.pose().popMatrix();
	}

	/** Ce qui vient de me toucher : sort, auteur, dégâts. */
	private static void feed(GuiGraphicsExtractor g, Font font, int cy) {
		int y = cy + 24;
		for (Iterator<Line> it = FEED.iterator(); it.hasNext();) {
			Line line = it.next();
			int age = clock - line.born;
			if (age >= FEED_TICKS) {
				it.remove();
				continue;
			}
			float fade = age < FEED_TICKS - 20 ? 1F : (FEED_TICKS - age) / 20F;
			g.pose().pushMatrix();
			g.pose().translate(6, y);
			g.pose().scale(0.85F, 0.85F);
			int w = font.width(line.text);
			g.fill(-3, -2, w + 3, 10, alpha(0x100C1C, 0.55F * fade));
			g.fill(-3, -2, -2, 10, alpha(line.color, fade));
			g.text(font, line.text, 0, 0, alpha(0xFFFFFF, fade), true);
			g.pose().popMatrix();
			y += 12;
		}
	}

	/** Sous le viseur : la garde qui reste (seulement si elle sert ou se recharge) et la recharge de l'esquive. */
	private static void defense(GuiGraphicsExtractor g, int cx, int cy) {
		int broken = left(state.brokenFor());
		if (state.guarding() || state.guard() < 0.999F || broken > 0) {
			int x = cx - 20;
			int y = cy + 14;
			g.fill(x - 1, y - 1, x + 41, y + 4, 0xB0100C1C);
			int w = Math.round(40 * (broken > 0 ? 0 : state.guard()));
			g.fill(x, y, x + w, y + 3, broken > 0 ? 0xFFFF6A6A : state.guard() < 0.3F ? 0xFFFFB84A : 0xFFBFE8FF);
			if (broken > 0 && broken / 4 % 2 == 0) {
				g.outline(x - 1, y - 1, 42, 5, 0xFFFF6A6A);
			}
		}
		int dodge = left(state.dodgeIn());
		if (dodge > 0) {
			int w = Math.round(24 * (1 - dodge / (float) dodgeTotal));
			g.fill(cx - 12, cy + 20, cx + 12, cy + 21, 0x80100C1C);
			g.fill(cx - 12, cy + 20, cx - 12 + w, cy + 21, 0xC0CDEBFF);
		}
	}

	private static int alpha(int rgb, float a) {
		return Math.clamp(Math.round(a * 255), 4, 255) << 24 | rgb & 0xFFFFFF;
	}
}
