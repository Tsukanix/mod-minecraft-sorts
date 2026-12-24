package com.tsukanix.arcanum.client.screen;

import java.util.List;

import com.tsukanix.arcanum.arena.ChooseBlankSpellPayload;
import com.tsukanix.arcanum.arena.OpenBlankStaffPayload;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Vague 13 : choix du sort d'un bâton vierge du Colisée. N'affiche que les sorts du tier du bâton ; un clic envoie le
 * choix au serveur, qui transforme le bâton (définitivement).
 */
public final class BlankStaffScreen extends Screen {
	private static final int BUTTON_W = 150;
	private static final int BUTTON_H = 20;

	private final int tier;

	public BlankStaffScreen(int tier) {
		super(Component.translatable("screen.arcanum.blank_staff", Component.translatable("item.arcanum.tier." + tier)));
		this.tier = tier;
	}

	/** Ouvre l'écran quand le serveur le demande ({@code OpenBlankStaffPayload}). */
	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(OpenBlankStaffPayload.TYPE,
			(payload, context) -> Minecraft.getInstance().gui.setScreen(new BlankStaffScreen(payload.tier())));
	}

	@Override
	protected void init() {
		List<Spell> spells = SpellTiers.spells(tier);
		int cols = columns();
		int buttonW = Math.min(BUTTON_W, (width - 12) / cols - 6);
		int rows = (spells.size() + cols - 1) / cols;
		int left = (width - cols * (buttonW + 6)) / 2;
		int top = (height - rows * (BUTTON_H + 6)) / 2 + 8;
		for (int k = 0; k < spells.size(); k++) {
			Spell spell = spells.get(k);
			Component name = Component.translatable(spell.translationKey())
				.withColor(0xFF000000 | SpellColors.of(spell.id().getPath()));
			addRenderableWidget(Button.builder(name, b -> {
					ClientPlayNetworking.send(new ChooseBlankSpellPayload(spell.id()));
					onClose();
				})
				.pos(left + (k % cols) * (buttonW + 6), top + (k / cols) * (BUTTON_H + 6))
				.size(buttonW, BUTTON_H)
				.tooltip(Tooltip.create(Component.translatable(spell.translationKey() + ".desc")
					.append("\n\n").append(Component.translatable(spell.translationKey() + ".origin").withStyle(ChatFormatting.ITALIC))
					.append("\n\n").append(Component.translatable("item.arcanum.staff.damage", Component.translatable(spell.translationKey() + ".damage")))))
				.build());
		}
	}

	/** Quatre colonnes quand le tier est grand, sinon la liste sort de l'écran. */
	private int columns() {
		return SpellTiers.spells(tier).size() > 14 ? 4 : 2;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		int cols = columns();
		int rows = (SpellTiers.spells(tier).size() + cols - 1) / cols;
		int top = (height - rows * (BUTTON_H + 6)) / 2 + 8;
		g.centeredText(font, title, width / 2, top - 28, 0xFFFFFFFF);
		g.centeredText(font, Component.translatable("screen.arcanum.blank_staff.warning"), width / 2, top - 16, 0xFFFFC060);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
