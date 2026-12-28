package com.tsukanix.arcanum.client.skill;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.SkillPayload;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Les arbres de compétences (touche K), dans le style des menus de Minecraft : à gauche, une case d'inventaire par arbre ; à droite, l'arbre
 * choisi, avec les cadres de l'écran des progrès. Il pousse de gauche à droite. Un clic sur une place ouverte la prend. Les icônes viennent
 * de {@link SkillIcons}.
 */
public final class SkillScreen extends Screen {
	private static final int EDGE = 8;
	private static final int SLOT = 18;
	private static final int SLOTS = 3;
	private static final int WEAPONS_Y = 28;
	private static final int JOBS_Y = 133;
	private static final int TOTALS_Y = 178;
	/** Où commence la partie de droite. */
	private static final int RIGHT = EDGE + SLOT * SLOTS + 6;
	private static final int TREE_Y = 39;
	private static final int PAD = 5;
	private static final int STEPS = 8;
	private static final int LANES = 7;
	private static final int FRAME = 26;
	private static final int ICON = 16;
	private static final int BAR = 182;
	private static final int BAR_HEIGHT = 5;
	private static final int BAR_Y = 31;
	private static final int TILE = 16;
	private static final int TEXT = 180;

	private static final int PANEL = 0xFFC6C6C6;
	private static final int LIGHT = 0xFFFFFFFF;
	private static final int SHADE = 0xFF555555;
	private static final int BLACK = 0xFF000000;
	private static final int INK = 0xFF404040;
	private static final int READY_INK = 0xFF1F7A1F;
	private static final int READY = 0x55FF55;
	private static final int GOLD = 0xFFFFD83C;
	private static final int LEVEL = 0xFF80FF20;
	private static final int LINK = 0xFF9A9A9A;
	/** Le fond est assombri, pour que les cadres ressortent. */
	private static final int BACK_TINT = 0xFF6A6A6A;
	private static final int LOCKED = 0x98202020;

	private static final Identifier SLOT_SPRITE = Identifier.withDefaultNamespace("container/slot");
	private static final Identifier BAR_BACK = Identifier.withDefaultNamespace("hud/experience_bar_background");
	private static final Identifier BAR_FULL = Identifier.withDefaultNamespace("hud/experience_bar_progress");
	private static final Identifier MANA_SIGN = Arcanum.id("skill/sign_mana");

	private static KeyMapping key;
	/** L'arbre regardé en dernier. */
	private static Tree tree = Tree.SWORD;

	/** Pas en constante : cette classe est chargée au lancement, avant que les objets soient prêts. */
	private final ItemStack bottle = new ItemStack(Items.EXPERIENCE_BOTTLE);
	private int left;
	private int top;
	private int step;
	private int lane;
	private int treeWidth;
	private int treeHeight;

	private SkillScreen() {
		super(Component.translatable("screen.arcanum.skills"));
	}

	/** Déclare la touche K. */
	public static void register(KeyMapping.Category category) {
		key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanum.skills", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, category));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (key.consumeClick()) {
				if (mc.gui.screen() == null && mc.player != null) {
					Tree held = Tree.ofWeapon(mc.player.getMainHandItem());
					tree = held != null ? held : Tree.ofTool(mc.player.getMainHandItem()) != null ? Tree.ofTool(mc.player.getMainHandItem()) : tree;
					mc.gui.setScreen(new SkillScreen());
				}
			}
		});
	}

	@Override
	protected void init() {
		SkillIcons.load();
		step = Math.clamp((width - RIGHT - EDGE - 2 * PAD - 4) / STEPS, FRAME + 2, FRAME + 8);
		lane = Math.clamp((height - TREE_Y - EDGE - 4) / LANES, FRAME, FRAME + 2);
		treeWidth = step * STEPS + 2 * PAD;
		treeHeight = lane * LANES + 2;
		left = (width - RIGHT - treeWidth - EDGE) / 2;
		top = (height - TREE_Y - treeHeight - EDGE) / 2;
	}

	/** Le tronc part de la gauche, le sommet est à droite : les lignes du plan deviennent des pas. */
	private int x(Node n) {
		return left + RIGHT + PAD + (Node.TRUNK1.row - n.row) * step + (step - FRAME) / 2;
	}

	private int y(Node n) {
		return top + TREE_Y + 1 + (n.column + LANES / 2) * lane + (lane - FRAME) / 2;
	}

	private static int slotX(Tree t) {
		return EDGE + place(t) % SLOTS * SLOT;
	}

	private static int slotY(Tree t) {
		return (t.job() ? JOBS_Y : WEAPONS_Y) + place(t) / SLOTS * SLOT;
	}

	/** Le rang de la case, parmi les armes ou parmi les métiers. */
	private static int place(Tree t) {
		return t.job() ? t.ordinal() - Tree.MINER.ordinal() : t.ordinal();
	}

	private int mouseX() {
		return (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
	}

	private int mouseY() {
		return (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
	}

	private @Nullable Node node(double mx, double my) {
		for (Node n : Node.values()) {
			if (tree.offers(n) && mx >= x(n) && mx < x(n) + FRAME && my >= y(n) && my < y(n) + FRAME) {
				return n;
			}
		}
		return null;
	}

	/** L'arbre dont la case est sous la souris, ou null. */
	private @Nullable Tree slot(double mx, double my) {
		for (Tree t : Tree.values()) {
			if (inside(mx, my, slotX(t), slotY(t), SLOT, SLOT)) {
				return t;
			}
		}
		return null;
	}

	/** La souris est-elle dans ce rectangle de la fenêtre ? */
	private boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= left + x && mx < left + x + w && my >= top + y && my < top + y + h;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		panel(g, left, top, RIGHT + treeWidth + EDGE, TREE_Y + treeHeight + EDGE);
		super.extractRenderState(g);
		if (minecraft.player == null) {
			return;
		}
		Skills mine = Skills.of(minecraft.player);
		g.text(font, title, left + EDGE, top + 5, INK, false);
		slots(g, mine);
		totals(g, mine);
		header(g, mine);
		tree(g, mine);
	}

	/** Le panneau gris des inventaires : bord noir aux coins coupés, lumière en haut à gauche, ombre en bas à droite. */
	private static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x + 2, y, x + w - 2, y + h, BLACK);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BLACK);
		g.fill(x, y + 2, x + w, y + h - 2, BLACK);
		g.fill(x + 1, y + 2, x + w - 3, y + h - 3, LIGHT);
		g.fill(x + 2, y + 1, x + w - 3, y + 2, LIGHT);
		g.fill(x + 3, y + 3, x + w - 1, y + h - 2, SHADE);
		g.fill(x + 3, y + h - 3, x + w - 2, y + h - 1, SHADE);
		g.fill(x + 3, y + 3, x + w - 3, y + h - 3, PANEL);
	}

	/** Une case par arbre, avec son niveau comme un nombre d'objets : vert quand un point attend. */
	private void slots(GuiGraphicsExtractor g, Skills mine) {
		g.text(font, Component.translatable("screen.arcanum.skills.weapons"), left + EDGE, top + WEAPONS_Y - 10, INK, false);
		g.text(font, Component.translatable("screen.arcanum.skills.jobs"), left + EDGE, top + JOBS_Y - 10, INK, false);
		Tree hover = slot(mouseX(), mouseY());
		for (Tree t : Tree.values()) {
			int x = left + slotX(t);
			int y = top + slotY(t);
			g.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE, x, y, SLOT, SLOT);
			if (t == tree) {
				g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0xFFE8D48A);
			}
			g.item(SkillIcons.item(t), x + 1, y + 1);
			if (t == hover) {
				g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x60FFFFFF);
			}
			if (t == tree) {
				g.outline(x, y, SLOT, SLOT, LIGHT);
			}
			if (mine.level(t) > 0) {
				String level = String.valueOf(mine.level(t));
				g.text(font, level, x + SLOT - font.width(level), y + 10, mine.points(t) > 0 ? BLACK | READY : LIGHT, true);
			}
		}
		if (hover != null) {
			g.setComponentTooltipForNextFrame(font, List.of(hover.title(), level(mine, hover).copy().withStyle(ChatFormatting.GRAY),
				Component.translatable("screen.arcanum.skills.points", mine.points(hover)).withStyle(mine.points(hover) > 0 ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)), mouseX(), mouseY());
		}
	}

	/** Sous les cases : le niveau global et la mana. Le détail est dans l'info-bulle. */
	private void totals(GuiGraphicsExtractor g, Skills mine) {
		int x = left + EDGE;
		int y = top + TOTALS_Y;
		g.item(bottle, x, y);
		g.text(font, String.valueOf(mine.global()), x + 20, y + 5, INK, false);
		g.blitSprite(GuiPipeline.TEXTURED, MANA_SIGN, x + 4, y + 20, 9, 9);
		String mana = String.valueOf(Math.round(mine.mana()));
		g.text(font, mana, x + 20, y + 21, INK, false);
		if (inside(mouseX(), mouseY(), EDGE, TOTALS_Y, SLOT * SLOTS, 32)) {
			g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("screen.arcanum.skills.global", mine.global()),
				Component.translatable("screen.arcanum.skills.mana", mana).withStyle(ChatFormatting.AQUA)), mouseX(), mouseY());
		}
	}

	private static Component level(Skills mine, Tree t) {
		int level = mine.level(t);
		return level >= Tree.MAX_LEVEL ? Component.translatable("screen.arcanum.skills.max", level)
			: Component.translatable("screen.arcanum.skills.level", level, mine.xp(t) - Tree.total(level), Tree.step(level));
	}

	/** Le nom de l'arbre, ses points, et la barre d'expérience du jeu. */
	private void header(GuiGraphicsExtractor g, Skills mine) {
		int x = left + RIGHT;
		int points = mine.points(tree);
		g.text(font, tree.title(), x, top + 18, INK, false);
		Component text = Component.translatable("screen.arcanum.skills.points", points);
		g.text(font, text, x + treeWidth - font.width(text), top + 18, points > 0 ? READY_INK : INK, false);

		int level = mine.level(tree);
		boolean end = level >= Tree.MAX_LEVEL;
		int gained = mine.xp(tree) - Tree.total(level);
		int y = top + BAR_Y;
		g.blitSprite(GuiPipeline.TEXTURED, BAR_BACK, x, y, BAR, BAR_HEIGHT);
		int full = end ? BAR : BAR * gained / Tree.step(level);
		if (full > 0) {
			g.blitSprite(GuiPipeline.TEXTURED, BAR_FULL, BAR, BAR_HEIGHT, 0, 0, x, y, full, BAR_HEIGHT);
		}
		String number = String.valueOf(level);
		int nx = x + (BAR - font.width(number)) / 2;
		for (int i = -1; i <= 1; i += 2) {
			g.text(font, number, nx + i, y - 3, BLACK, false);
			g.text(font, number, nx, y - 3 + i, BLACK, false);
		}
		g.text(font, number, nx, y - 3, LEVEL, false);
		if (!end) {
			String left = gained + "/" + Tree.step(level);
			g.text(font, left, x + treeWidth - font.width(left), y - 1, INK, false);
		}
		if (inside(mouseX(), mouseY(), RIGHT, BAR_Y - 3, treeWidth, BAR_HEIGHT + 5)) {
			g.setComponentTooltipForNextFrame(font, List.of(level(mine, tree)), mouseX(), mouseY());
		}
	}

	private void tree(GuiGraphicsExtractor g, Skills mine) {
		int x0 = left + RIGHT;
		int y0 = top + TREE_Y;
		g.fill(x0 - 1, y0 - 1, x0 + treeWidth, y0 + treeHeight, 0xFF373737);
		g.fill(x0, y0, x0 + treeWidth + 1, y0 + treeHeight + 1, LIGHT);
		g.enableScissor(x0, y0, x0 + treeWidth, y0 + treeHeight);
		Identifier block = SkillIcons.background(tree);
		for (int x = 0; x < treeWidth; x += TILE) {
			for (int y = 0; y < treeHeight; y += TILE) {
				g.blit(GuiPipeline.TEXTURED, block, x0 + x, y0 + y, 0F, 0F, TILE, TILE, TILE, TILE, BACK_TINT);
			}
		}
		g.disableScissor();
		g.outline(x0, y0, treeWidth, treeHeight, 0x70000000);

		Set<Node> taken = mine.taken(tree);
		// Les bords noirs, puis les traits gris, puis les dorés : le chemin appris reste entier aux croisements.
		links(g, taken, BLACK, 1);
		links(g, taken, LINK, 0);
		links(g, taken, GOLD, 0);
		Node over = node(mouseX(), mouseY());
		for (Node n : Node.values()) {
			if (tree.offers(n)) {
				place(g, n, taken.contains(n), mine.canTake(tree, n), n == over);
			}
		}
		if (over != null) {
			tooltip(g, over, taken.contains(over), mine.canTake(tree, over));
		}
	}

	/** Une place : cadre doré si elle est apprise, halo vert qui bat si un clic la prend, icône éteinte sinon. */
	private void place(GuiGraphicsExtractor g, Node n, boolean has, boolean can, boolean over) {
		int x = x(n);
		int y = y(n);
		if (can) {
			int alpha = (int) (150 + 100 * Math.sin(Util.getMillis() / 250.0));
			g.fill(x, y, x + FRAME, y + FRAME, alpha << 24 | READY);
		}
		String shape = n == Node.SUMMIT ? "challenge" : n.mana() ? "goal" : "task";
		g.blitSprite(GuiPipeline.TEXTURED, Identifier.withDefaultNamespace("advancements/" + shape + (has ? "_frame_obtained" : "_frame_unobtained")), x, y, FRAME, FRAME);
		int inner = (FRAME - ICON) / 2;
		SkillIcons.draw(g, tree, n, x + inner, y + inner);
		if (!has && !can) {
			g.fill(x + inner - 2, y + inner - 2, x + FRAME - inner + 2, y + FRAME - inner + 2, LOCKED);
		}
		if (over) {
			g.fill(x + inner - 2, y + inner - 2, x + FRAME - inner + 2, y + FRAME - inner + 2, 0x40FFFFFF);
		}
	}

	/** Tous les traits de cette couleur ; les bords noirs passent partout. */
	private void links(GuiGraphicsExtractor g, Set<Node> taken, int color, int edge) {
		for (Node n : Node.values()) {
			if (n.before() != null && tree.offers(n) && (edge > 0 || taken.contains(n) == (color == GOLD))) {
				link(g, n.before(), n, color, edge);
			}
		}
		for (Node n : List.of(Node.LEFT4, Node.RIGHT4)) {
			Node end = tree.offers(n) ? n : n == Node.LEFT4 ? Node.LEFT3 : Node.RIGHT2;
			if (edge > 0 || (taken.contains(Node.SUMMIT) && taken.contains(end)) == (color == GOLD)) {
				link(g, end, Node.SUMMIT, color, edge);
			}
		}
	}

	/** Un trait coudé à mi-chemin, comme dans l'écran des progrès. */
	private void link(GuiGraphicsExtractor g, Node a, Node b, int color, int edge) {
		int ax = x(a) + FRAME / 2;
		int ay = y(a) + FRAME / 2;
		int bx = x(b) + FRAME / 2;
		int by = y(b) + FRAME / 2;
		int mx = (ax + bx) / 2;
		g.fill(ax - edge, ay - edge, mx + 1 + edge, ay + 1 + edge, color);
		g.fill(mx - edge, Math.min(ay, by) - edge, mx + 1 + edge, Math.max(ay, by) + 1 + edge, color);
		g.fill(mx - edge, by - edge, bx + 1 + edge, by + 1 + edge, color);
	}

	private void tooltip(GuiGraphicsExtractor g, Node n, boolean has, boolean can) {
		List<Component> lines = new ArrayList<>();
		lines.add(tree.name(n).copy().withStyle(n == Node.SUMMIT ? ChatFormatting.GOLD : n.mana() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.WHITE));
		StringBuilder line = new StringBuilder();
		for (String word : tree.describe(n).getString().split(" ")) {
			if (!line.isEmpty() && font.width(line + " " + word) > TEXT) {
				lines.add(Component.literal(line.toString()).withStyle(ChatFormatting.GRAY));
				line.setLength(0);
			}
			line.append(line.isEmpty() ? "" : " ").append(word);
		}
		lines.add(Component.literal(line.toString()).withStyle(ChatFormatting.GRAY));
		String state = has ? "taken" : can ? "take" : n == Node.SUMMIT ? "summit" : "locked";
		lines.add(Component.translatable("screen.arcanum.skills." + state).withStyle(has ? ChatFormatting.AQUA : can ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
		g.setComponentTooltipForNextFrame(font, lines, mouseX(), mouseY());
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
		Tree t = slot(event.x(), event.y());
		if (t != null) {
			tree = t;
			click();
			return true;
		}
		Node n = node(event.x(), event.y());
		if (n != null && minecraft.player != null && Skills.of(minecraft.player).canTake(tree, n) && ClientPlayNetworking.canSend(SkillPayload.TYPE)) {
			ClientPlayNetworking.send(new SkillPayload(tree.id(), n.id()));
			click();
			return true;
		}
		return super.mouseClicked(event, twice);
	}

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
	}

	/** La molette passe à l'arbre voisin. */
	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		tree = Tree.values()[Math.floorMod(tree.ordinal() - (int) Math.signum(dy), Tree.values().length)];
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (key.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
