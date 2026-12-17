package com.tsukanix.arcanum.client.hud;

import java.util.HashMap;
import java.util.Map;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.mana.ManaData;
import com.tsukanix.arcanum.network.CooldownPayload;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Barre de mana (#5, vague 5) : à droite, au-dessus de la faim (et de l'air), largeur d'une rangée vanilla.
 * Au-dessus de la barre : le sort choisi, à sa couleur, et son temps de recharge.
 * Lit la mana et l'équipement synchronisés par le serveur (attachements) ; les recharges arrivent par {@link CooldownPayload}.
 */
public final class ManaHud {
	public static final Identifier ID = Arcanum.id("mana_bar");
	private static final int WIDTH = 81;
	/** Rangée du nom du sort (9) + rangée de la barre (10). */
	private static final int HEIGHT = 20;

	/** Fin de recharge par sort, en temps de jeu du client. */
	private static final Map<Identifier, Long> COOLDOWN_END = new HashMap<>();
	/** Affichage lissé (la mana arrive par paquets de +1 toutes les 5 ticks). */
	private static float shown = -1;

	private ManaHud() {
	}

	public static void init() {
		HudElementRegistry.addLast(ID, ManaHud::extract);
		HudStatusBarHeightRegistry.addRight(ID, player -> visible(player) ? HEIGHT : 0);
		ClientPlayNetworking.registerGlobalReceiver(CooldownPayload.TYPE, (payload, context) -> {
			var level = context.client().level;
			if (level == null) {
				return;
			}
			if (payload.ticks() <= 0) {
				COOLDOWN_END.remove(payload.spellId());
			} else {
				COOLDOWN_END.put(payload.spellId(), level.getGameTime() + payload.ticks());
			}
		});
	}

	private static boolean visible(Player player) {
		return player != null && !player.isSpectator();
	}

	private static void extract(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Player player = mc.player;
		if (!visible(player) || mc.level == null) {
			return;
		}
		ManaData mana = player.getAttachedOrElse(Mana.DATA, ManaData.DEFAULT);
		Loadout loadout = player.getAttached(Loadout.DATA);
		Spell spell = loadout == null ? null : loadout.selectedSpell();

		int base;
		try {
			base = g.guiHeight() - HudStatusBarHeightRegistry.getHeight(ID);
		} catch (RuntimeException e) {
			base = g.guiHeight() - 49;
		}
		int x1 = g.guiWidth() / 2 + 91;
		int x0 = x1 - WIDTH;
		Font font = mc.font;

		// ---- Barre ----
		float target = mana.infinite() ? mana.max() : mana.current();
		shown = shown < 0 ? target : Mth.lerp(0.25F, shown, target);
		float ratio = mana.max() <= 0 ? 0 : Math.clamp(shown / mana.max(), 0F, 1F);
		boolean lacking = spell != null && !mana.infinite() && mana.current() < spell.stats().manaMin();
		int y0 = base + 1;
		int y1 = base + 8;
		g.fill(x0, y0, x1, y1, 0xC0100C1C);
		g.outline(x0, y0, WIDTH, y1 - y0, lacking ? 0xFF8A2A3A : 0xFF4A3A78);
		int fillW = Math.round((WIDTH - 2) * ratio);
		if (fillW > 0) {
			int top = lacking ? 0xFFE0506A : 0xFF9B7BFF;
			int bottom = lacking ? 0xFF8A1E30 : 0xFF4B2BC8;
			g.fillGradient(x0 + 1, y0 + 1, x0 + 1 + fillW, y1 - 1, top, bottom);
			g.fill(x0 + 1, y0 + 1, x0 + 1 + fillW, y0 + 2, 0x70FFFFFF); // reflet
			// Petit éclat qui parcourt la barre.
			int glint = x0 + 1 + (int) ((mc.level.getGameTime() % 60) / 60F * fillW);
			g.fill(glint, y0 + 1, Math.min(glint + 2, x0 + 1 + fillW), y1 - 1, 0x50FFFFFF);
		}
		String value = mana.infinite() ? "∞" : Mth.floor(mana.current()) + " / " + Mth.floor(mana.max());
		g.pose().pushMatrix();
		g.pose().translate(x0 + WIDTH / 2F, y0 + 1.5F);
		g.pose().scale(0.5F, 0.5F);
		g.centeredText(font, value, 0, 0, 0xFFFFFFFF);
		g.pose().popMatrix();

		// ---- Sort choisi + recharge ----
		if (spell == null) {
			return;
		}
		int color = 0xFF000000 | SpellColors.of(spell.id().getPath());
		Component name = Component.translatable(spell.translationKey());
		int textY = base - 9;
		int nameW = font.width(name);
		g.text(font, name, x1 - nameW, textY, color, true);
		Long end = COOLDOWN_END.get(spell.id());
		long left = end == null ? 0 : end - mc.level.getGameTime();
		if (left > 0) {
			String cd = String.format("%.1f s", left / 20F);
			g.text(font, cd, x1 - nameW - 4 - font.width(cd), textY, 0xFFA0A0B0, true);
		} else if (end != null) {
			COOLDOWN_END.remove(spell.id());
		}
	}
}
