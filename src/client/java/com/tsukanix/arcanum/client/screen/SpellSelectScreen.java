package com.tsukanix.arcanum.client.screen;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.client.input.StaffInput;
import com.tsukanix.arcanum.network.SelectSpellPayload;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Écran de choix des sorts (demande de Tommy-Jean) : bâton en main, touche R (configurable dans Contrôles > Arcanum).
 * Un bouton par sort (icône + nom à sa couleur, description en info-bulle), le sort choisi est encadré ;
 * clic = ce sort devient le sort du bâton. Le choix part au serveur ({@link SelectSpellPayload}), qui l'applique
 * (refusé pendant qu'un sort est actif).
 */
public final class SpellSelectScreen extends Screen {
	private static final int COLUMNS = 6;
	private static final int CELL_W = 64;
	private static final int CELL_H = 48;
	private static final int ICON = 24;

	private static KeyMapping openKey;

	private final List<Button> buttons = new ArrayList<>();
	private final List<Identifier> spells = new ArrayList<>();
	private Identifier selected;

	private SpellSelectScreen() {
		super(Component.translatable("screen.arcanum.spells"));
	}

	/** Touche et ouverture de l'écran (appelé une fois par ArcanumClient). */
	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(Arcanum.id("main"));
		openKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.arcanum.spell_wheel", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, category));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (openKey.consumeClick()) {
				if (mc.gui.screen() == null && StaffInput.holdsStaff(mc.player)) {
					mc.gui.setScreen(new SpellSelectScreen());
				}
			}
		});
	}

	@Override
	protected void init() {
		buttons.clear();
		spells.clear();
		Player player = Minecraft.getInstance().player;
		Loadout loadout = player == null ? null : player.getAttached(Loadout.DATA);
		if (loadout != null && !loadout.slots().isEmpty()) {
			spells.addAll(loadout.slots());
			selected = loadout.selectedId();
		} else {
			// Équipement pas (encore) reçu du serveur (après une mort, un changement de monde…) :
			// on affiche quand même tous les sorts, le serveur applique le choix.
			spells.addAll(Loadout.defaultLoadout().slots());
		}
		int cols = Math.min(COLUMNS, Math.max(1, spells.size()));
		int rows = (spells.size() + COLUMNS - 1) / COLUMNS;
		int left = (width - cols * CELL_W) / 2;
		int top = Math.max(24, (height - rows * CELL_H) / 2);
		for (int i = 0; i < spells.size(); i++) {
			Identifier id = spells.get(i);
			Spell spell = SpellRegistry.get(id);
			Button.Builder b = Button.builder(Component.empty(), button -> choose(id))
				.pos(left + (i % COLUMNS) * CELL_W + 2, top + (i / COLUMNS) * CELL_H + 2)
				.size(CELL_W - 4, CELL_H - 4);
			if (spell != null) {
				b.tooltip(Tooltip.create(Component.translatable(spell.translationKey())
					.append("\n")
					.append(Component.translatable(spell.translationKey() + ".desc"))));
			}
			buttons.add(addRenderableWidget(b.build()));
		}
	}

	private void choose(Identifier id) {
		if (Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(SelectSpellPayload.TYPE)) {
			ClientPlayNetworking.send(new SelectSpellPayload(id));
		}
		onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		// Pas d'extractBackground ici : Screen l'appelle déjà avant extractRenderState (flou),
		// un 2e appel plante le jeu (« Can only blur once per frame »).
		super.extractRenderState(g);
		int top = buttons.isEmpty() ? height / 2 : buttons.get(0).getY();
		g.centeredText(font, title, width / 2, top - 16, 0xFFFFFFFF);
		for (int i = 0; i < buttons.size(); i++) {
			Button button = buttons.get(i);
			Identifier id = spells.get(i);
			Spell spell = SpellRegistry.get(id);
			int x = button.getX();
			int y = button.getY();
			int w = button.getWidth();
			int h = button.getHeight();
			int color = 0xFF000000 | SpellColors.of(id.getPath());
			if (id.equals(selected)) {
				g.outline(x - 1, y - 1, w + 2, h + 2, color);
				g.outline(x, y, w, h, color);
			}
			Identifier icon = Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/spell/" + id.getPath() + ".png");
			g.pose().pushMatrix();
			g.pose().translate(x + (w - ICON) / 2F, y + 4);
			g.pose().scale(ICON / 16F, ICON / 16F);
			g.blit(GuiPipeline.TEXTURED, icon, 0, 0, 0F, 0F, 16, 16, 16, 16);
			g.pose().popMatrix();
			Component name = Component.translatable(spell != null ? spell.translationKey() : id.toString());
			g.pose().pushMatrix();
			g.pose().translate(x + w / 2F, y + h - 11);
			g.pose().scale(0.75F, 0.75F);
			g.centeredText(font, name, 0, 0, button.isHovered() ? 0xFFFFFFFF : color);
			g.pose().popMatrix();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
