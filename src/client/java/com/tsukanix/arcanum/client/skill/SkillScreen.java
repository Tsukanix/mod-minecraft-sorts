package com.tsukanix.arcanum.client.skill;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.mojang.blaze3d.platform.InputConstants;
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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Les arbres de compétences (touche K) : la liste à gauche, l'arbre choisi à droite. Un clic sur une place ouverte la prend. */
public final class SkillScreen extends Screen {
	private static final int LIST = 132;
	private static final int ROW = 12;
	private static final int COLUMN = 30;
	private static final int LINE = 24;
	private static final int SIZE = 16;
	private static final int HEAD = 34;
	private static final int TREE_LINES = 8;
	private static final int TEXT = 180;
	private static final int BACK = 0xE0100C1C;
	private static final int EDGE = 0xFF8A6A2A;
	private static final int DIM = 0xFF6A6480;
	private static final int GOLD = 0xFFFFD27A;
	private static final int SOFT = 0xFFD8D8E0;

	private static KeyMapping key;
	/** L'arbre regardé en dernier. */
	private static Tree tree = Tree.SWORD;

	private int left;
	private int top;
	private int rows;
	private int scroll;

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
		left = Math.max(4, (width - LIST - COLUMN * 8) / 2);
		top = Math.max(4, (height - HEAD - LINE * TREE_LINES) / 2);
		rows = Math.min(Tree.values().length, (Math.min(height - 8, HEAD + LINE * TREE_LINES) - 40) / ROW);
		scroll = Math.clamp(tree.ordinal() - rows / 2, 0, Tree.values().length - rows);
	}

	private int middle() {
		return left + LIST + COLUMN * 4;
	}

	private int x(Node n) {
		return middle() + n.column * COLUMN - SIZE / 2;
	}

	private int y(Node n) {
		return top + HEAD + (n.row + 2) * LINE;
	}

	private int mouseX() {
		return (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
	}

	private int mouseY() {
		return (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
	}

	private @Nullable Node node(double mx, double my) {
		for (Node n : Node.values()) {
			if (tree.offers(n) && mx >= x(n) && mx < x(n) + SIZE && my >= y(n) && my < y(n) + SIZE) {
				return n;
			}
		}
		return null;
	}

	/** La ligne de la liste sous la souris, ou null. */
	private @Nullable Tree row(double mx, double my) {
		int i = Math.floorDiv((int) my - top - 38, ROW);
		return mx >= left && mx < left + LIST - 6 && i >= 0 && i < rows && scroll + i < Tree.values().length ? Tree.values()[scroll + i] : null;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int bottom = top + HEAD + LINE * TREE_LINES;
		g.fill(left - 4, top - 2, left + LIST + COLUMN * 8, bottom + 2, BACK);
		g.outline(left - 4, top - 2, LIST + COLUMN * 8 + 4, bottom - top + 4, EDGE);
		g.fill(left + LIST - 5, top + 2, left + LIST - 4, bottom - 2, 0x608A6A2A);
		super.extractRenderState(g);
		if (minecraft.player == null) {
			return;
		}
		Skills mine = Skills.of(minecraft.player);
		g.text(font, Component.translatable("screen.arcanum.skills.global", mine.global()), left + 2, top + 4, GOLD, true);
		g.text(font, Component.translatable("screen.arcanum.skills.mana", Math.round(mine.mana())), left + 2, top + 16, 0xFFA88CFF, true);
		list(g, mine);
		tree(g, mine);
	}

	private void list(GuiGraphicsExtractor g, Skills mine) {
		Tree hover = row(mouseX(), mouseY());
		// La liste est plus longue que la fenêtre : les flèches disent de quel côté rouler.
		if (rows < Tree.values().length) {
			g.text(font, "▲", left + LIST - 28, top + 27, scroll > 0 ? GOLD : 0xFF4A4658, true);
			g.text(font, "▼", left + LIST - 17, top + 27, scroll < Tree.values().length - rows ? GOLD : 0xFF4A4658, true);
		}
		for (int i = 0; i < rows; i++) {
			Tree t = Tree.values()[scroll + i];
			int y = top + 38 + i * ROW;
			if (t == tree || t == hover) {
				g.fill(left, y - 1, left + LIST - 6, y + ROW - 1, t == tree ? 0xFF4A3A7A : 0xFF2A2244);
			}
			g.fill(left + 2, y + 2, left + 6, y + 6, 0xFF000000 | t.color);
			g.text(font, t.title(), left + 10, y + 1, t == tree ? 0xFFFFFFFF : SOFT, false);
			String level = String.valueOf(mine.level(t));
			int points = mine.points(t);
			g.text(font, level, left + LIST - 9 - font.width(level), y + 1, points > 0 ? 0xFF7BD36A : DIM, false); // vert : un point à placer
		}
	}

	private void tree(GuiGraphicsExtractor g, Skills mine) {
		int level = mine.level(tree);
		int color = 0xFF000000 | tree.color;
		int x0 = left + LIST + 6;
		g.text(font, tree.title(), x0, top + 4, color, true);
		Component points = Component.translatable("screen.arcanum.skills.points", mine.points(tree));
		g.text(font, points, left + LIST + COLUMN * 8 - 6 - font.width(points), top + 4, mine.points(tree) > 0 ? 0xFF7BD36A : DIM, true);
		int full = COLUMN * 8 - 12;
		boolean end = level >= Tree.MAX_LEVEL;
		float part = end ? 1 : (mine.xp(tree) - Tree.total(level)) / (float) Tree.step(level);
		g.fill(x0, top + 16, x0 + full, top + 20, 0xFF241A40);
		g.fill(x0, top + 16, x0 + Math.round(full * part), top + 20, color);
		g.text(font, end ? Component.translatable("screen.arcanum.skills.max", level) : Component.translatable("screen.arcanum.skills.level", level, mine.xp(tree) - Tree.total(level), Tree.step(level)),
			x0, top + 23, SOFT, false);

		Set<Node> taken = mine.taken(tree);
		for (Node n : Node.values()) {
			if (n.before() != null && tree.offers(n)) {
				link(g, n.before(), n, taken.contains(n) ? color : DIM);
			}
		}
		for (Node n : List.of(Node.LEFT4, Node.RIGHT4)) {
			link(g, tree.offers(n) ? n : n == Node.LEFT4 ? Node.LEFT3 : Node.RIGHT2, Node.SUMMIT, taken.contains(Node.SUMMIT) && taken.contains(n) ? color : DIM);
		}
		Node over = node(mouseX(), mouseY());
		for (Node n : Node.values()) {
			if (!tree.offers(n)) {
				continue;
			}
			boolean has = taken.contains(n);
			boolean can = mine.canTake(tree, n);
			int x = x(n);
			int y = y(n);
			g.fill(x, y, x + SIZE, y + SIZE, has ? color : 0xFF1A1430);
			g.outline(x, y, SIZE, SIZE, can ? 0xFF7BD36A : has ? 0xFFFFFFFF : DIM);
			if (n == over) {
				g.outline(x - 1, y - 1, SIZE + 2, SIZE + 2, 0xFFFFFFFF);
			}
			String sign = n == Node.SUMMIT ? "★" : n.mana() ? "✦" : n.name().substring(n.name().length() - 1);
			g.text(font, sign, x + (SIZE - font.width(sign)) / 2 + 1, y + 4, has ? 0xFF100C1C : can ? 0xFFFFFFFF : DIM, false);
		}
		if (over != null) {
			tooltip(g, over, taken.contains(over), mine.canTake(tree, over));
		}
	}

	/** Un trait coudé entre deux places. */
	private void link(GuiGraphicsExtractor g, Node a, Node b, int color) {
		int ax = x(a) + SIZE / 2;
		int ay = y(a) + SIZE / 2;
		int bx = x(b) + SIZE / 2;
		int by = y(b) + SIZE / 2;
		g.fill(Math.min(ax, bx), ay, Math.max(ax, bx) + 1, ay + 1, color);
		g.fill(bx, Math.min(ay, by), bx + 1, Math.max(ay, by) + 1, color);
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
		Tree t = row(event.x(), event.y());
		if (t != null) {
			tree = t;
			return true;
		}
		Node n = node(event.x(), event.y());
		if (n != null && minecraft.player != null && Skills.of(minecraft.player).canTake(tree, n) && ClientPlayNetworking.canSend(SkillPayload.TYPE)) {
			ClientPlayNetworking.send(new SkillPayload(tree.id(), n.id()));
			return true;
		}
		return super.mouseClicked(event, twice);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, Tree.values().length - rows);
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
