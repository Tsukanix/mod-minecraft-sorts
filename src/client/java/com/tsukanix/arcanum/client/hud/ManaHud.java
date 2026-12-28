package com.tsukanix.arcanum.client.hud;

import java.util.HashMap;
import java.util.Map;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.client.creature.Oblivion;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.mana.ManaData;
import com.tsukanix.arcanum.network.CooldownPayload;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Spell;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Barre de mana (vague 6) : collée au-dessus de la barre d'expérience, sur toute sa largeur (182 px).
 * Elle est déclarée des deux côtés dans {@link HudStatusBarHeightRegistry} : les cœurs, l'armure, la nourriture
 * et l'air remontent d'autant, sans chevauchement. Le sort choisi (à sa couleur) s'affiche à droite de la barre d'objets.
 */
public final class ManaHud {
	public static final Identifier ID = Arcanum.id("mana_bar");
	private static final int WIDTH = 182;
	/** Hauteur de la barre (comme la barre d'expérience). */
	private static final int HEIGHT = 5;

	/** Fin de recharge par sort, en temps de jeu du client (vide tant que les recharges du moteur sont coupées ; celles des bâtons s'affichent sur l'objet). */
	private static final Map<Identifier, Long> COOLDOWN_END = new HashMap<>();
	/** Durée complète de cette recharge (ticks). */
	private static final Map<Identifier, Integer> COOLDOWN_TOTAL = new HashMap<>();
	/** Affichage lissé (la mana arrive par paquets de +1 toutes les 5 ticks). */
	private static float shown = -1;

	private ManaHud() {
	}

	/** Branche la barre de mana et réserve sa hauteur des deux côtés de la barre d'expérience. */
	public static void init() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.INFO_BAR, ID, ManaHud::extract);
		HudStatusBarHeightRegistry.addLeft(ID, player -> visible(player) ? HEIGHT : 0);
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
				COOLDOWN_TOTAL.put(payload.spellId(), payload.ticks());
			}
		});
	}

	/** Ticks de recharge qui restent (0 : prêt). */
	public static float cooldownLeft(Identifier id) {
		var level = Minecraft.getInstance().level;
		Long end = COOLDOWN_END.get(id);
		return level == null || end == null ? 0 : Math.max(0, end - level.getGameTime());
	}

	/** Durée totale de la dernière recharge de ce sort, en ticks (jamais 0 : on divise par elle). */
	public static float cooldownTotal(Identifier id) {
		return Math.max(1, COOLDOWN_TOTAL.getOrDefault(id, 1));
	}

	private static boolean visible(Player player) {
		return player != null && !player.isSpectator();
	}

	private static void extract(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Player player = mc.player;
		if (!visible(player) || mc.level == null || Oblivion.forgotten()) {
			return;
		}
		ManaData mana = player.getAttachedOrElse(Mana.DATA, ManaData.DEFAULT);
		Loadout loadout = player.getAttached(Loadout.source(player.getMainHandItem()));
		// Vague 11 : avec un bâton dédié, c'est son sort qui compte.
		Spell held = StaffItem.spellOf(player.getMainHandItem());
		Spell spell = held != null ? held : loadout == null ? null : loadout.selectedSpell();
		boolean full = mana.infinite() || player.isCreative();
		Font font = mc.font;

		// Bas de la barre = haut de la barre d'expérience (24 + 5 px du bas de l'écran en vanilla).
		int bottom;
		try {
			bottom = g.guiHeight() - HudStatusBarHeightRegistry.getHeight(ID);
		} catch (RuntimeException e) {
			bottom = g.guiHeight() - 29;
		}
		int top = bottom - HEIGHT;
		int x0 = g.guiWidth() / 2 - 91;
		int x1 = x0 + WIDTH;

		// ---- Barre ----
		float target = full ? mana.max() : mana.current();
		shown = shown < 0 ? target : Mth.lerp(0.25F, shown, target);
		float ratio = mana.max() <= 0 ? 0 : Math.clamp(shown / mana.max(), 0F, 1F);
		boolean lacking = spell != null && !full && mana.current() < spell.stats().manaMin();
		g.fill(x0, top, x1, bottom, 0xD0100C1C);
		g.outline(x0, top, WIDTH, HEIGHT, lacking ? 0xFF8A2A3A : 0xFF3A2C66);
		int fillW = Math.round((WIDTH - 2) * ratio);
		if (fillW > 0) {
			int hi = lacking ? 0xFFE0506A : 0xFFA88CFF;
			int lo = lacking ? 0xFF8A1E30 : 0xFF5A36D8;
			g.fillGradient(x0 + 1, top + 1, x0 + 1 + fillW, bottom - 1, hi, lo);
			g.fill(x0 + 1, top + 1, x0 + 1 + fillW, top + 2, 0x60FFFFFF); // reflet
			// Éclat qui parcourt la barre.
			int glint = x0 + 1 + (int) ((mc.level.getGameTime() % 80) / 80F * fillW);
			g.fill(glint, top + 1, Math.min(glint + 3, x0 + 1 + fillW), bottom - 1, 0x55FFFFFF);
		}
		// Valeur, petite, juste après la fin de la barre.
		String value = full ? "∞" : String.valueOf(Mth.floor(mana.current()));
		g.pose().pushMatrix();
		g.pose().translate(x1 + 3, top - 0.5F);
		g.pose().scale(0.75F, 0.75F);
		g.text(font, value, 0, 0, lacking ? 0xFFFF8A9A : 0xFFC8B8FF, true);
		g.pose().popMatrix();

		// ---- Sort choisi (+ recharge s'il y en a) : à droite de la barre d'objets ----
		if (spell == null) {
			return;
		}
		int color = 0xFF000000 | SpellColors.of(spell.id().getPath());
		Component name = spell.displayName();
		int nameX = g.guiWidth() / 2 + 91 + 8;
		int nameY = g.guiHeight() - 15;
		g.text(font, name, nameX, nameY, color, true);
		Long end = COOLDOWN_END.get(spell.id());
		long left = end == null ? 0 : end - mc.level.getGameTime();
		if (left > 0) {
			g.text(font, String.format("%.1f s", left / 20F), nameX + font.width(name) + 4, nameY, 0xFFA0A0B0, true);
		} else if (end != null) {
			COOLDOWN_END.remove(spell.id());
		}
	}
}
