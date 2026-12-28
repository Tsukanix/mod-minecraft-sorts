package com.tsukanix.arcanum.client.skill;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Tree;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Les images des arbres, lues dans {@code assets/arcanum/skill_icons.json} : l'objet et le fond de chaque arbre, et les couches de chaque
 * compétence. Une couche est un objet du jeu ({@code minecraft:bow}), un geste ({@code *slash3}) ou une pastille ({@code +shield}) ; un coin
 * peut suivre ({@code @tl}, {@code @tr}, {@code @bl}, {@code @br}, {@code @c}). Les dessins viennent de {@code tools/textures/competences.py}.
 */
final class SkillIcons {
	private static final Identifier FILE = Arcanum.id("skill_icons.json");
	private static final int ICON = 16;
	private static final int SIGN = 9;
	/** Un objet posé dans un coin est plus petit. */
	private static final int SMALL = 10;
	private static final Identifier STONE = Identifier.withDefaultNamespace("textures/block/stone.png");

	/** Une couche : un objet, ou une image de l'atlas des menus ; sa place et sa taille dans l'icône. */
	private record Layer(ItemStack item, Identifier sprite, int x, int y, int size) {
	}

	private record Look(ItemStack item, Identifier background, Map<Node, List<Layer>> nodes) {
	}

	private static final Map<Tree, Look> LOOKS = new EnumMap<>(Tree.class);
	private static List<Layer> mana = List.of();

	private SkillIcons() {
	}

	/** Relit le fichier : un pack de ressources peut le remplacer. */
	static void load() {
		LOOKS.clear();
		mana = List.of();
		try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(FILE)) {
			JsonObject all = JsonParser.parseReader(in).getAsJsonObject();
			mana = layers(all.get("mana"));
			JsonObject trees = all.getAsJsonObject("trees");
			for (Tree t : Tree.values()) {
				JsonObject o = trees.getAsJsonObject(t.id());
				Map<Node, List<Layer>> nodes = new EnumMap<>(Node.class);
				for (var e : o.getAsJsonObject("nodes").entrySet()) {
					Node n = Node.byId(e.getKey());
					if (n != null) {
						nodes.put(n, layers(e.getValue()));
					}
				}
				LOOKS.put(t, new Look(stack(o.get("item").getAsString()), Identifier.parse(o.get("background").getAsString()), nodes));
			}
		} catch (IOException | JsonParseException | IllegalStateException | NullPointerException e) {
			Arcanum.LOGGER.error("Icônes des compétences illisibles : {}", FILE, e);
		}
	}

	private static ItemStack stack(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
	}

	private static List<Layer> layers(JsonElement list) {
		List<Layer> out = new ArrayList<>();
		for (JsonElement e : list.getAsJsonArray()) {
			String text = e.getAsString();
			int at = text.indexOf('@');
			String what = at < 0 ? text : text.substring(0, at);
			String corner = at < 0 ? "" : text.substring(at + 1);
			char kind = what.charAt(0);
			if (kind == '*') {
				out.add(new Layer(ItemStack.EMPTY, Arcanum.id("skill/move_" + what.substring(1)), 0, 0, ICON));
			} else if (kind == '+') {
				out.add(placed(ItemStack.EMPTY, Arcanum.id("skill/sign_" + what.substring(1)), corner.isEmpty() ? "br" : corner, SIGN));
			} else {
				out.add(corner.isEmpty() ? new Layer(stack(what), FILE, 0, 0, ICON) : placed(stack(what), FILE, corner, SMALL));
			}
		}
		return out;
	}

	/** Dans un coin, une couche dépasse l'icône de deux pixels : le cadre a la place. */
	private static Layer placed(ItemStack item, Identifier sprite, String corner, int size) {
		int far = ICON + 2 - size;
		int middle = (ICON - size) / 2;
		int x = corner.equals("c") ? middle : corner.endsWith("l") ? -2 : far;
		int y = corner.equals("c") ? middle : corner.startsWith("t") ? -2 : far;
		return new Layer(item, sprite, x, y, size);
	}

	/** L'objet qui représente cet arbre. */
	static ItemStack item(Tree tree) {
		Look look = LOOKS.get(tree);
		return look == null ? ItemStack.EMPTY : look.item;
	}

	/** Le bloc qui tapisse le fond de cet arbre. */
	static Identifier background(Tree tree) {
		Look look = LOOKS.get(tree);
		return look == null ? STONE : look.background;
	}

	/** Dessine l'icône d'une compétence, 16 pixels de côté. Sans dessin, l'objet de l'arbre la remplace. */
	static void draw(GuiGraphicsExtractor g, Tree tree, Node node, int x, int y) {
		Look look = LOOKS.get(tree);
		List<Layer> layers = node.mana() ? mana : look == null ? null : look.nodes.get(node);
		if (layers == null) {
			g.item(item(tree), x, y);
			return;
		}
		for (Layer l : layers) {
			if (l.item.isEmpty()) {
				g.blitSprite(GuiPipeline.TEXTURED, l.sprite, x + l.x, y + l.y, l.size, l.size);
			} else {
				g.pose().pushMatrix();
				g.pose().translate(x + l.x, y + l.y);
				g.pose().scale(l.size / (float) ICON, l.size / (float) ICON);
				g.item(l.item, 0, 0);
				g.pose().popMatrix();
			}
		}
	}
}
