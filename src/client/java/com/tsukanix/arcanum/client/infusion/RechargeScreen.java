package com.tsukanix.arcanum.client.infusion;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.block.RechargeMenu;
import com.tsukanix.arcanum.block.RechargeTable;
import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** L'écran de la table de rechargement : la recette du bâton posé, ou celle de chaque tier quand la table est vide. */
public final class RechargeScreen extends AbstractContainerScreen<RechargeMenu> {
	private static final int WIDTH = 232;
	private static final int HEIGHT = 227;
	private static final int PANEL_X = 72;
	private static final int PANEL_W = 152;
	private static final int COLUMN = 50;
	private static final int UPGRADE_W = 104;
	private static final int UPGRADE_Y = 98;
	private static final String[] ROMAN = {"", "I", "II", "III", "IV"};

	private Button fill;
	private Button cast;
	private Button haste;

	private RechargeScreen(RechargeMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
		inventoryLabelX = RechargeMenu.INVENTORY_X;
		inventoryLabelY = RechargeMenu.INVENTORY_Y - 11;
	}

	/** Associe la table à son écran. */
	public static void register() {
		MenuScreens.ScreenConstructor<RechargeMenu, RechargeScreen> screen = RechargeScreen::new;
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, Arcanum.id("recharge_table"), screen);
	}

	@Override
	protected void init() {
		super.init();
		fill = button("screen.arcanum.recharge.fill", RechargeMenu.RECHARGE, PANEL_X, 70, PANEL_W);
		cast = button("screen.arcanum.recharge.cast", RechargeMenu.CAST, 10, UPGRADE_Y + 18, UPGRADE_W);
		haste = button("screen.arcanum.recharge.haste", RechargeMenu.HASTE, 10 + UPGRADE_W + 4, UPGRADE_Y + 18, UPGRADE_W);
	}

	private Button button(String text, int id, int x, int y, int w) {
		return addRenderableWidget(Button.builder(Component.translatable(text), b -> {
			if (menu.clickMenuButton(minecraft.player, id)) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
			}
		}).pos(leftPos + x, topPos + y).size(w, 14).build());
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		fill.setVisible(!menu.asks(RechargeMenu.RECHARGE).isEmpty());
		fill.active = menu.ready(RechargeMenu.RECHARGE);
		cast.active = menu.ready(RechargeMenu.CAST);
		haste.active = menu.ready(RechargeMenu.HASTE);
	}

	@Override
	public void extractContents(GuiGraphicsExtractor g) {
		g.fillGradient(leftPos, topPos, leftPos + WIDTH, topPos + HEIGHT, 0xF0261C44, 0xF0160F2A);
		g.outline(leftPos, topPos, WIDTH, HEIGHT, 0xFF8A6AE0);
		g.fill(leftPos + PANEL_X - 3, topPos + 18, leftPos + PANEL_X + PANEL_W + 3, topPos + 87, 0xFF1A1230);
		for (Slot s : menu.slots) {
			g.fill(leftPos + s.x - 1, topPos + s.y - 1, leftPos + s.x + 17, topPos + s.y + 17, 0xFF4A3A80);
			g.fill(leftPos + s.x, topPos + s.y, leftPos + s.x + 16, topPos + s.y + 16, 0xFF120C22);
		}
		super.extractContents(g);
		ItemStack staff = menu.staff();
		if (staff.isEmpty()) {
			tiers(g);
		} else {
			recipe(g, staff);
		}
		upgrades(g, staff);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g) {
		g.text(font, title, titleLabelX, titleLabelY, 0xFFFFD27A, false);
		g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFFB8A8E0, false);
	}

	/** La recette de ce bâton, avec ce que le joueur en a. */
	private void recipe(GuiGraphicsExtractor g, ItemStack staff) {
		int x = leftPos + PANEL_X;
		int y = topPos + 21;
		int tier = SpellTiers.of(StaffItem.spellOf(staff));
		List<RechargeTable.Need> asks = menu.asks(RechargeMenu.RECHARGE);
		if (asks.isEmpty()) {
			boolean full = StaffCharges.unlimited(staff) || StaffCharges.left(staff) >= StaffCharges.max(staff);
			for (FormattedCharSequence line : font.split(Component.translatable(StaffCharges.unlimited(staff) ? "screen.arcanum.recharge.endless" : full ? "screen.arcanum.recharge.full" : "screen.arcanum.recharge.small", ROMAN[tier]), PANEL_W)) {
				g.text(font, line, x, y, full ? Recipes.ENOUGH : Recipes.MISSING, false);
				y += 10;
			}
			if (full && !StaffCharges.unlimited(staff)) { // la recette reste à lire, pour la prochaine fois
				needs(g, RechargeTable.needs(tier), x, y + 3);
			}
			return;
		}
		g.text(font, Component.translatable("screen.arcanum.recharge.recipe", ROMAN[tier]), x, y, 0xFFD8CCFF, false);
		needs(g, asks, x, y + 11);
	}

	private void needs(GuiGraphicsExtractor g, List<RechargeTable.Need> asks, int x, int y) {
		for (int i = 0; i < asks.size(); i++) {
			RechargeTable.Need n = asks.get(i);
			Recipes.need(g, font, new ItemStack(n.item()), menu.have(n.item()), n.count(), x + i % 3 * COLUMN, y + i / 3 * 18, mouseX(), mouseY());
		}
	}

	/** Sans bâton : les quatre recettes, pour savoir quoi chercher. */
	private void tiers(GuiGraphicsExtractor g) {
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			int x = leftPos + PANEL_X;
			int y = topPos + 20 + (tier - SpellTiers.MIN) * 16;
			boolean here = tier <= menu.highest();
			g.text(font, ROMAN[tier], x + 2, y + 4, here ? 0xFFD8CCFF : 0xFF6A5C90, false);
			x += 22;
			if (SpellTiers.unlimited(tier)) {
				g.text(font, Component.translatable("screen.arcanum.recharge.unlimited"), x, y + 4, Recipes.ENOUGH, false);
				continue;
			}
			for (RechargeTable.Need n : RechargeTable.needs(tier)) {
				Recipes.icon(g, font, new ItemStack(n.item()), String.valueOf(n.count()), x, y, mouseX(), mouseY());
				x += 20;
			}
			if (!here) {
				g.text(font, "✖", leftPos + PANEL_X + PANEL_W - 8, y + 4, Recipes.MISSING, false);
				if (inside(PANEL_X, y - topPos, PANEL_W, 16) && mouseX() > x) {
					g.setTooltipForNextFrame(font, Component.translatable("screen.arcanum.recharge.small", ROMAN[tier]), mouseX(), mouseY());
				}
			}
		}
	}

	private void upgrades(GuiGraphicsExtractor g, ItemStack staff) {
		g.text(font, Component.translatable("screen.arcanum.recharge.upgrades", staff.isEmpty() ? 0 : StaffCharges.upgrades(staff), StaffCharges.UPGRADES), leftPos + 10, topPos + UPGRADE_Y - 9, 0xFFD8CCFF, false);
		for (int b = RechargeMenu.CAST; b <= RechargeMenu.HASTE; b++) {
			int x = leftPos + 10 + (b - RechargeMenu.CAST) * (UPGRADE_W + 4);
			for (RechargeTable.Need n : RechargeMenu.upgrade(b)) {
				Recipes.need(g, font, new ItemStack(n.item()), menu.have(n.item()), n.count(), x, topPos + UPGRADE_Y + 1, mouseX(), mouseY());
				x += COLUMN;
			}
		}
	}

	private boolean inside(int x, int y, int w, int h) {
		return mouseX() >= leftPos + x && mouseX() < leftPos + x + w && mouseY() >= topPos + y && mouseY() < topPos + y + h;
	}

	private int mouseX() {
		return (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
	}

	private int mouseY() {
		return (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
	}
}
