package com.tsukanix.arcanum.client.infusion;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.infusion.InfusionMenu;
import com.tsukanix.arcanum.infusion.InfusionTable;
import com.tsukanix.arcanum.infusion.SpellWorlds;
import com.tsukanix.arcanum.infusion.WorldShelf;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;
import com.tsukanix.arcanum.weapon.ElementArrowItem;

import net.minecraft.ChatFormatting;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** L'écran de la table : trois places à gauche, les sorts du Bassin à droite, et un bouton qui dit ce qui manque. */
public final class InfusionScreen extends AbstractContainerScreen<InfusionMenu> {
	private static final Identifier BACKGROUND = Arcanum.id("textures/gui/infusion_table.png");
	private static final int WIDTH = 200;
	private static final int HEIGHT = 212;
	/** Une bande de plus que l'image, pour la recette : l'image se coupe en deux ici. */
	private static final int STRIP_Y = 98;
	private static final int STRIP = 20;
	private static final int LIST_X = 41;
	private static final int LIST_Y = 22;
	private static final int LIST_W = 144;
	private static final int ROW = 14;
	private static final int ROWS = 4;

	private static final String[] ROMAN = {"", "I", "II", "III", "IV"};

	private int top;
	private Button infuse;

	private InfusionScreen(InfusionMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
		inventoryLabelX = InfusionMenu.INVENTORY_X;
		inventoryLabelY = InfusionMenu.INVENTORY_Y - 11;
	}

	/** Associe la table à son écran et à sa rune. */
	public static void register() {
		Identifier id = Arcanum.id("infusion_table"); // ces registres suivent les noms des menus et des blocs
		RechargeScreen.register();
		MenuScreens.ScreenConstructor<InfusionMenu, InfusionScreen> screen = InfusionScreen::new;
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, id, screen);
		BlockEntityRendererProvider<InfusionTable.Rune, RuneRenderer.State> rune = context -> new RuneRenderer();
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, id, rune);
	}

	@Override
	protected void init() {
		super.init();
		infuse = addRenderableWidget(Button.builder(Component.empty(), b -> click(InfusionMenu.INFUSE)).pos(leftPos + LIST_X - 1, topPos + 80).size(LIST_W + 8, 16).build());
	}

	private void click(int button) {
		if (menu.clickMenuButton(minecraft.player, button)) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
		}
	}

	/** Les sorts montrés : celui de la source s'il y en a une, sinon tout ce que prête le Bassin. */
	private List<Spell> shown() {
		return menu.getSlot(InfusionMenu.SOURCE).hasItem() && menu.spell() != null ? List.of(menu.spell()) : menu.lent();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		InfusionMenu.Problem problem = menu.problem();
		Spell spell = menu.spell();
		infuse.active = problem == InfusionMenu.Problem.NONE;
		infuse.setMessage(switch (problem) {
			case NONE -> menu.arrow() != null ? Component.translatable("screen.arcanum.infusion.arrow") : Component.translatable("screen.arcanum.infusion.go", menu.cost(spell));
			case SAME -> Component.translatable("screen.arcanum.infusion.same");
			case SHELVES -> Component.translatable("screen.arcanum.infusion.shelves", menu.shelves(), WorldShelf.needed(SpellTiers.of(spell)));
			case WAND -> Component.translatable("screen.arcanum.infusion.wand");
			case ORE -> Component.translatable("screen.arcanum.infusion.ore", InfusionMenu.ores(spell));
			case WRONG_ORE -> Component.translatable("screen.arcanum.infusion.wrong_ore", Component.translatable("world.arcanum." + SpellWorlds.of(spell)));
			case LEVELS -> Component.translatable("screen.arcanum.infusion.levels", menu.cost(spell));
			case OBJECT -> Component.translatable("screen.arcanum.infusion.object");
			case SPELL -> Component.translatable("screen.arcanum.infusion.spell");
		});
		top = Math.clamp(top, 0, Math.max(0, shown().size() - ROWS));
	}

	@Override
	public void extractContents(GuiGraphicsExtractor g) {
		g.blit(GuiPipeline.TEXTURED, BACKGROUND, leftPos, topPos, 0F, 0F, WIDTH, STRIP_Y, 256, 256);
		for (int y = 0; y < STRIP; y++) {
			g.blit(GuiPipeline.TEXTURED, BACKGROUND, leftPos, topPos + STRIP_Y + y, 0F, STRIP_Y - 1F, WIDTH, 1, 256, 256);
		}
		g.blit(GuiPipeline.TEXTURED, BACKGROUND, leftPos, topPos + STRIP_Y + STRIP, 0F, STRIP_Y, WIDTH, HEIGHT - STRIP_Y - STRIP, 256, 256);
		list(g);
		super.extractContents(g);
		recipe(g);
	}

	/** Le prix du sort choisi, avec ce qu'on en a. Sans sort : la flèche élémentaire, qui se fait aussi ici. */
	private void recipe(GuiGraphicsExtractor g) {
		int x = leftPos + 14;
		int y = topPos + STRIP_Y - 1;
		g.fill(x - 4, y - 1, leftPos + LIST_X + LIST_W + 7, y + 17, 0xFF1A1230);
		Spell spell = menu.arrow() != null ? null : menu.spell();
		if (spell != null) {
			int tier = SpellTiers.of(spell);
			Recipes.need(g, font, InfusionMenu.oreFor(spell), menu.oresHeld(spell), InfusionMenu.ores(spell), x, y, mouseX(), mouseY());
			Recipes.need(g, font, new ItemStack(Items.EXPERIENCE_BOTTLE), menu.levelsHeld(spell), menu.cost(spell), x + 48, y, mouseX(), mouseY());
			Recipes.need(g, font, new ItemStack(Items.BOOKSHELF), menu.shelves(), WorldShelf.needed(tier), x + 102, y, mouseX(), mouseY());
			return;
		}
		ItemStack staff = menu.getSlot(InfusionMenu.SOURCE).getItem();
		Element element = menu.arrow() != null ? menu.arrow() : Element.FIRE;
		Recipes.icon(g, font, new ItemStack(Items.ARROW), "", x, y, mouseX(), mouseY());
		g.text(font, "+", x + 19, y + 4, Recipes.DIM, false);
		Recipes.icon(g, font, staff.isEmpty() ? new ItemStack(ModItems.spellStaffs().getFirst()) : staff, "", x + 28, y, mouseX(), mouseY(), Component.translatable("screen.arcanum.infusion.any_staff"));
		g.text(font, "→", x + 47, y + 4, Recipes.DIM, false);
		Recipes.icon(g, font, new ItemStack(ElementArrowItem.of(element)), "", x + 58, y, mouseX(), mouseY());
		g.text(font, Component.translatable("screen.arcanum.infusion.arrow_recipe"), x + 78, y + 4, Recipes.DIM, false);
	}

	private void list(GuiGraphicsExtractor g) {
		List<Spell> spells = shown();
		int x = leftPos + LIST_X;
		if (spells.isEmpty()) {
			tiers(g, x);
			return;
		}
		for (int i = 0; i < ROWS && top + i < spells.size(); i++) {
			Spell s = spells.get(top + i);
			int y = topPos + LIST_Y + i * ROW;
			boolean on = s == menu.spell();
			boolean hover = row(mouseX(), mouseY()) == top + i;
			g.fill(x, y, x + LIST_W, y + ROW - 1, on ? 0xFF5A3FA0 : hover ? 0xFF3A2C66 : 0xFF241A40);
			g.text(font, s.displayName(), x + 4, y + 3, 0xFF000000 | SpellColors.of(s.id().getPath()), true);
			String tier = ROMAN[SpellTiers.of(s)];
			g.text(font, tier, x + LIST_W - 4 - font.width(tier), y + 3, 0xFFB8A8E0, false);
			if (hover) {
				tooltip(g, s);
			}
		}
		if (spells.size() > ROWS) {
			int track = ROWS * ROW - 1;
			int size = Math.max(8, track * ROWS / spells.size());
			int y = topPos + LIST_Y + (track - size) * top / (spells.size() - ROWS);
			g.fill(x + LIST_W + 2, y, x + LIST_W + 5, y + size, 0xFF8A6AE0);
		}
	}

	/** Aucun sort à montrer : le prix de chaque tier, et sous la souris, d'où vient un sort. */
	private void tiers(GuiGraphicsExtractor g, int x) {
		boolean icon = false;
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			Spell any = SpellTiers.spells(tier).getFirst();
			int y = topPos + LIST_Y - 2 + (tier - SpellTiers.MIN) * (ROW + 1);
			g.text(font, ROMAN[tier], x + 4, y + 4, 0xFFB8A8E0, false);
			ItemStack[] icons = {InfusionMenu.oreFor(any), new ItemStack(Items.EXPERIENCE_BOTTLE), new ItemStack(Items.BOOKSHELF)};
			int[] counts = {InfusionMenu.ores(any), menu.cost(any), WorldShelf.needed(tier)};
			for (int i = 0; i < icons.length; i++) {
				if (counts[i] > 0) {
					int at = x + 24 + i * 40;
					Recipes.icon(g, font, icons[i], "", at, y, mouseX(), mouseY());
					g.text(font, "×" + counts[i], at + 17, y + 4, 0xFFD8CCFF, false);
					icon |= mouseX() >= at && mouseX() < at + 16;
				}
			}
		}
		if (!icon && mouseX() >= x && mouseX() < x + LIST_W && mouseY() >= topPos + LIST_Y && mouseY() < topPos + LIST_Y + ROWS * ROW) {
			g.setTooltipForNextFrame(font, Component.translatable(menu.basin() ? "screen.arcanum.infusion.empty" : "screen.arcanum.infusion.no_basin"), mouseX(), mouseY());
		}
	}

	private void tooltip(GuiGraphicsExtractor g, Spell s) {
		int tier = SpellTiers.of(s);
		List<Component> lines = new ArrayList<>(List.of(s.displayName(), Component.translatable("item.arcanum.tier." + tier).withStyle(ChatFormatting.LIGHT_PURPLE)));
		lines.add(Component.translatable("screen.arcanum.infusion.cost", InfusionMenu.ores(s), menu.cost(s)).withStyle(ChatFormatting.GOLD));
		if (WorldShelf.needed(tier) > 0) {
			lines.add(Component.translatable("screen.arcanum.infusion.shelves", menu.shelves(), WorldShelf.needed(tier)).withStyle(ChatFormatting.AQUA));
		}
		if (!SpellWorlds.of(s).isEmpty()) {
			lines.add(Component.translatable("screen.arcanum.infusion.wrong_ore", Component.translatable("world.arcanum." + SpellWorlds.of(s))).withStyle(ChatFormatting.AQUA));
		}
		g.setComponentTooltipForNextFrame(font, lines, mouseX(), mouseY());
	}

	private int mouseX() {
		return (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
	}

	private int mouseY() {
		return (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
	}

	/** Rang du sort sous la souris, ou -1. */
	private int row(double x, double y) {
		int i = Math.floorDiv((int) y - topPos - LIST_Y, ROW);
		return x >= leftPos + LIST_X && x < leftPos + LIST_X + LIST_W && i >= 0 && i < ROWS && top + i < shown().size() ? top + i : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
		int row = row(event.x(), event.y());
		if (row >= 0 && !menu.getSlot(InfusionMenu.SOURCE).hasItem()) {
			click(row);
			return true;
		}
		return super.mouseClicked(event, twice);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (shown().size() > ROWS && x >= leftPos + LIST_X && y < topPos + LIST_Y + ROWS * ROW) {
			top = Math.clamp(top - (int) Math.signum(dy), 0, shown().size() - ROWS);
			return true;
		}
		return super.mouseScrolled(x, y, dx, dy);
	}
}
