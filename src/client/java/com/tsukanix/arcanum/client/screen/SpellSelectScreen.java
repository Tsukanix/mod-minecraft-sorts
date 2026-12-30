package com.tsukanix.arcanum.client.screen;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.client.combat.CombatInput;
import com.tsukanix.arcanum.client.input.StaffInput;
import com.tsukanix.arcanum.client.lantern.LanternClient;
import com.tsukanix.arcanum.client.map.MapScreen;
import com.tsukanix.arcanum.client.pvp.ArcanumMenuScreen;
import com.tsukanix.arcanum.client.pvp.PvpClient;
import com.tsukanix.arcanum.client.pvp.SpellChoiceScreen;
import com.tsukanix.arcanum.client.skill.SkillScreen;
import com.tsukanix.arcanum.client.weapon.WeaponInput;
import com.tsukanix.arcanum.item.ModItems;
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
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Écran de choix des sorts (demande de Tommy-Jean) : bâton en main, touche R (configurable dans Contrôles > Arcanum).
 * Un bouton par sort (icône + nom à sa couleur, description en info-bulle), le sort choisi est encadré ;
 * clic = ce sort devient le sort du bâton. Le choix part au serveur ({@link SelectSpellPayload}), qui l'applique
 * (refusé pendant qu'un sort est actif).
 *
 * <p>Vague 10 (demande de Tsukanix) : <b>plusieurs pages</b>, pour que tous les sorts restent lisibles quelle que soit la
 * taille de l'interface. Autant de colonnes (6 au plus) et de rangées (3 au plus) que l'écran en tient ; on change de
 * page avec les flèches de part et d'autre, la molette, ou les touches ← → (Page préc. / Page suiv.). L'écran s'ouvre
 * sur la page du sort choisi.
 */
public final class SpellSelectScreen extends Screen {
	private static final int MAX_COLUMNS = 6;
	private static final int MAX_ROWS = 3;
	private static final int CELL_W = 72;
	private static final int CELL_H = 56;
	private static final int ICON = 28;
	private static final int NAV_W = 20;

	private static KeyMapping openKey;

	private final List<Button> buttons = new ArrayList<>();
	/** Les sorts des boutons de la page affichée, dans le même ordre que {@link #buttons}. */
	private final List<Identifier> shown = new ArrayList<>();
	private final List<Identifier> spells = new ArrayList<>();
	private Identifier selected;
	private int page = -1;
	private int pages = 1;
	private int gridBottom;

	private SpellSelectScreen() {
		super(Component.translatable("screen.arcanum.spells"));
	}

	/** Touche et ouverture de l'écran (appelé une fois par ArcanumClient). */
	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(Arcanum.id("main"));
		openKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.arcanum.spell_wheel", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, category));
		StaffInput.register(category);
		CombatInput.init(category);
		ArcanumMenuScreen.register(category);
		WeaponInput.register(category); // 1.0 : armes, arbres, carte et journal
		SkillScreen.register(category);
		MapScreen.register(category);
		LanternClient.register(category);
		com.tsukanix.arcanum.client.bar.BarClient.register(category);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (openKey.consumeClick()) {
				if (mc.gui.screen() == null && PvpClient.choosing()) {
					Loadout now = mc.player.getAttached(Loadout.DATA);
					mc.gui.setScreen(new SpellChoiceScreen(now == null ? List.of() : now.slots()));
				} else if (mc.gui.screen() == null && StaffInput.holdsMasterStaff(mc.player)) {
					mc.gui.setScreen(new SpellSelectScreen());
				}
			}
		});
	}

	@Override
	protected void init() {
		buttons.clear();
		shown.clear();
		spells.clear();
		Player player = Minecraft.getInstance().player;
		boolean memory = player != null && player.getMainHandItem().is(ModItems.MEMORY_STAFF);
		Loadout loadout = player == null ? null : player.getAttached(Loadout.source(player.getMainHandItem()));
		if (loadout != null && !loadout.slots().isEmpty()) {
			spells.addAll(loadout.slots());
			selected = loadout.selectedId();
		} else if (!memory) { // le bâton des souvenirs, lui, peut être vraiment vide
			// Équipement pas (encore) reçu du serveur (après une mort, un changement de monde…) :
			// on affiche quand même tous les sorts, le serveur applique le choix.
			spells.addAll(Loadout.defaultLoadout().slots());
		}
		// Grille : ce que l'écran tient (place gardée pour le titre, le numéro de page et les flèches).
		int cols = Math.clamp((width - 2 * NAV_W - 24) / CELL_W, 2, MAX_COLUMNS);
		int rows = Math.clamp((height - 80) / CELL_H, 1, MAX_ROWS);
		int perPage = cols * rows;
		pages = Math.max(1, (spells.size() + perPage - 1) / perPage);
		if (page < 0) {
			int index = selected == null ? -1 : spells.indexOf(selected);
			page = index < 0 ? 0 : index / perPage; // à l'ouverture : la page du sort choisi
		}
		page = Math.clamp(page, 0, pages - 1);
		int first = page * perPage;
		int count = Math.min(perPage, spells.size() - first);
		int usedRows = Math.max(1, (count + cols - 1) / cols);
		int left = (width - cols * CELL_W) / 2;
		int top = Math.max(24, (height - rows * CELL_H) / 2);
		gridBottom = top + usedRows * CELL_H;
		for (int k = 0; k < count; k++) {
			Identifier id = spells.get(first + k);
			Spell spell = SpellRegistry.get(id);
			Button.Builder b = Button.builder(Component.empty(), button -> choose(id))
				.pos(left + (k % cols) * CELL_W + 2, top + (k / cols) * CELL_H + 2)
				.size(CELL_W - 4, CELL_H - 4);
			if (spell != null) {
				b.tooltip(Tooltip.create(spell.displayName()
					.append("\n")
					.append(Component.translatable(spell.translationKey() + ".desc"))));
			}
			buttons.add(addRenderableWidget(b.build()));
			shown.add(id);
		}
		if (pages > 1) {
			int navY = top + (rows * CELL_H) / 2 - 10;
			addRenderableWidget(Button.builder(Component.literal("<"), button -> turn(-1))
				.pos(left - NAV_W - 6, navY).size(NAV_W, 20).build());
			addRenderableWidget(Button.builder(Component.literal(">"), button -> turn(1))
				.pos(left + cols * CELL_W + 6, navY).size(NAV_W, 20).build());
		}
	}

	/** Page suivante (+1) ou précédente (-1) ; on revient au début après la dernière. */
	private void turn(int step) {
		if (pages > 1) {
			page = Math.floorMod(page + step, pages);
			rebuildWidgets();
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (pages > 1 && scrollY != 0) {
			turn(scrollY < 0 ? 1 : -1);
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_PAGEDOWN) {
			turn(1);
			return true;
		}
		if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_PAGEUP) {
			turn(-1);
			return true;
		}
		return super.keyPressed(event);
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
		if (spells.isEmpty()) {
			g.centeredText(font, Component.translatable("item.arcanum.memory_staff.empty"), width / 2, top + 4, 0xFFB8B8C8);
		}
		if (pages > 1) {
			g.centeredText(font, Component.translatable("screen.arcanum.page", page + 1, pages), width / 2, gridBottom + 6, 0xFFB8B8C8);
		}
		for (int i = 0; i < buttons.size(); i++) {
			Button button = buttons.get(i);
			Identifier id = shown.get(i);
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
			Component name = spell != null ? spell.displayName() : Component.literal(id.toString());
			g.pose().pushMatrix();
			g.pose().translate(x + w / 2F, y + h - 11);
			g.pose().scale(0.75F, 0.75F);
			g.centeredText(font, name, 0, 0, button.isHovered() ? 0xFFFFFFFF : color);
			g.pose().popMatrix();
			PvpClient.cooldown(g, font, id, x, y, w, h);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
