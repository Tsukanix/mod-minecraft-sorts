package com.tsukanix.arcanum.client.screen;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.client.input.StaffInput;
import com.tsukanix.arcanum.network.SelectSpellPayload;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Écran de choix des sorts (demande de Tommy-Jean) : bâton en main, touche R (configurable dans Contrôles > Arcanum).
 * Une case par sort (icône + nom à sa couleur), le sort choisi est encadré ; clic = ce sort devient le sort du bâton.
 * Le choix part au serveur ({@link SelectSpellPayload}), qui l'applique (refusé pendant qu'un sort est actif).
 */
public final class SpellSelectScreen extends Screen {
	private static final int COLUMNS = 6;
	private static final int CELL_W = 64;
	private static final int CELL_H = 48;
	private static final int ICON = 32;

	private static KeyMapping openKey;

	private List<Identifier> spells = List.of();
	private Identifier selected;
	private int left;
	private int top;

	private SpellSelectScreen() {
		super(Component.translatable("screen.arcanum.spells"));
	}

	public static void init() {
		KeyMapping.Category category = KeyMapping.Category.register(Arcanum.id("main"));
		openKey = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.arcanum.spell_wheel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, category));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (openKey.consumeClick()) {
				if (mc.gui.screen() == null && StaffInput.holdsStaff(mc.player)) {
					mc.setScreen(new SpellSelectScreen());
				}
			}
		});
	}

	@Override
	protected void init() {
		Player player = Minecraft.getInstance().player;
		Loadout loadout = player == null ? null : player.getAttached(Loadout.DATA);
		spells = loadout == null ? List.of() : loadout.slots();
		selected = loadout == null ? null : loadout.selectedId();
		int cols = Math.min(COLUMNS, Math.max(1, spells.size()));
		int rows = (spells.size() + COLUMNS - 1) / COLUMNS;
		left = (width - cols * CELL_W) / 2;
		top = Math.max(28, (height - rows * CELL_H) / 2);
	}

	private int indexAt(double mx, double my) {
		if (mx < left || my < top) {
			return -1;
		}
		int col = (int) ((mx - left) / CELL_W);
		int row = (int) ((my - top) / CELL_H);
		if (col >= COLUMNS) {
			return -1;
		}
		int i = row * COLUMNS + col;
		return i < spells.size() ? i : -1;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, title, width / 2, top - 18, 0xFFFFFFFF);
		int hovered = indexAt(mouseX, mouseY);
		for (int i = 0; i < spells.size(); i++) {
			Identifier id = spells.get(i);
			Spell spell = SpellRegistry.get(id);
			int x = left + (i % COLUMNS) * CELL_W;
			int y = top + (i / COLUMNS) * CELL_H;
			int color = 0xFF000000 | SpellColors.of(id.getPath());
			boolean isSelected = id.equals(selected);
			g.fill(x + 2, y + 2, x + CELL_W - 2, y + CELL_H - 2, i == hovered ? 0xC0302848 : 0xA0100C1C);
			if (isSelected) {
				g.outline(x + 2, y + 2, CELL_W - 4, CELL_H - 4, color);
				g.outline(x + 3, y + 3, CELL_W - 6, CELL_H - 6, color);
			} else if (i == hovered) {
				g.outline(x + 2, y + 2, CELL_W - 4, CELL_H - 4, 0xFFB0A0E0);
			}
			Identifier icon = Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/spell/" + id.getPath() + ".png");
			g.pose().pushMatrix();
			g.pose().translate(x + (CELL_W - ICON) / 2F, y + 4);
			g.pose().scale(ICON / 16F, ICON / 16F);
			g.blit(RenderPipelines.GUI_TEXTURED, icon, 0, 0, 0F, 0F, 16, 16, 16, 16);
			g.pose().popMatrix();
			Component name = Component.translatable(spell != null ? spell.translationKey() : id.toString());
			g.pose().pushMatrix();
			g.pose().translate(x + CELL_W / 2F, y + CELL_H - 10);
			g.pose().scale(0.75F, 0.75F);
			g.centeredText(font, name, 0, 0, color);
			g.pose().popMatrix();
		}
		// Description du sort survolé, en bas.
		if (hovered >= 0) {
			Spell spell = SpellRegistry.get(spells.get(hovered));
			if (spell != null) {
				Component desc = Component.translatable(spell.translationKey() + ".desc");
				int rows = (spells.size() + COLUMNS - 1) / COLUMNS;
				g.centeredText(font, desc, width / 2, Math.min(height - 14, top + rows * CELL_H + 8), 0xFFD0C8E8);
			}
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int i = indexAt(event.x(), event.y());
		if (i >= 0 && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			Identifier id = spells.get(i);
			if (Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(SelectSpellPayload.TYPE)) {
				ClientPlayNetworking.send(new SelectSpellPayload(id));
			}
			onClose();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
