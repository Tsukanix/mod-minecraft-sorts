package com.tsukanix.arcanum.skill;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.mana.Mana;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** Les arbres : niveaux, points, ordre des compétences, oubli et mana. */
public class SkillGameTests {
	@GameTest
	public void levels(GameTestHelper helper) {
		for (int i = 0; i <= Tree.MAX_LEVEL; i++) {
			helper.assertTrue(Tree.level(Tree.total(i)) == i, "Niveau faux à " + Tree.total(i) + " d'expérience");
		}
		helper.assertTrue(Tree.level(Tree.total(1) - 1) == 0, "Le premier niveau vient trop tôt");
		helper.assertTrue(Tree.level(Integer.MAX_VALUE) == Tree.MAX_LEVEL, "Le dernier niveau doit être un plafond");
		helper.succeed();
	}

	@GameTest
	public void orderAndPoints(GameTestHelper helper) {
		ServerPlayer p = Guests.invite(helper);
		helper.assertTrue(!Skills.take(p, Tree.SWORD, Node.TRUNK1), "Aucun point, donc rien à prendre");
		Skills.setLevel(p, Tree.SWORD, 8);
		helper.assertTrue(!Skills.take(p, Tree.SWORD, Node.LEFT1), "Le tronc passe d'abord");
		for (Node n : new Node[] {Node.TRUNK1, Node.TRUNK2, Node.TRUNK3, Node.LEFT1, Node.LEFT2, Node.LEFT3}) {
			helper.assertTrue(Skills.take(p, Tree.SWORD, n), "Refusé : " + n);
		}
		helper.assertTrue(!Skills.take(p, Tree.SWORD, Node.SUMMIT), "Le sommet demande une branche entière");
		helper.assertTrue(Skills.take(p, Tree.SWORD, Node.LEFT4) && Skills.take(p, Tree.SWORD, Node.SUMMIT), "Une branche suffit pour le sommet");
		helper.assertTrue(Skills.of(p).points(Tree.SWORD) == 0 && !Skills.take(p, Tree.SWORD, Node.RIGHT1), "Plus de point");
		helper.assertTrue(!Skills.take(p, Tree.SWORD, Node.LEFT4), "Une compétence ne se prend qu'une fois");
		Skills.forget(p);
		helper.assertTrue(Skills.of(p).level(Tree.SWORD) == 8 && Skills.of(p).points(Tree.SWORD) == 8, "Oublier rend les points et garde l'expérience");
		helper.succeed();
	}

	@GameTest
	public void manaGrows(GameTestHelper helper) {
		ServerPlayer p = Guests.invite(helper);
		float first = Skills.of(p).mana();
		for (Tree t : new Tree[] {Tree.SWORD, Tree.BOW, Tree.MINER, Tree.FARMER}) {
			Skills.setLevel(p, t, Tree.MAX_LEVEL);
		}
		helper.assertTrue(Skills.of(p).global() == 40 && Skills.of(p).mana() == first + 40, "Quarante niveaux doivent donner quarante de mana : " + Skills.of(p).mana());
		for (Node n : new Node[] {Node.TRUNK1, Node.TRUNK2, Node.TRUNK3, Node.LEFT1, Node.LEFT2, Node.LEFT_MANA}) {
			Skills.take(p, Tree.SWORD, n);
		}
		helper.assertTrue(Skills.of(p).mana() == first + 43, "Une option de mana vaut trois : " + Skills.of(p).mana());
		for (Tree t : Tree.values()) {
			Skills.setLevel(p, t, Tree.MAX_LEVEL);
		}
		helper.assertTrue(Skills.of(p).mana() <= 200 && Mana.get(p).max() == Skills.of(p).mana(), "Mana au-dessus du plafond, ou pas appliquée");
		helper.succeed();
	}

	/** Chaque compétence proposée a un nom et une phrase dans le jeu. */
	@GameTest
	public void everySkillHasWords(GameTestHelper helper) {
		JsonObject texts;
		try (var in = new InputStreamReader(SkillGameTests.class.getResourceAsStream("/assets/arcanum/lang/fr_fr.json"), StandardCharsets.UTF_8)) {
			texts = JsonParser.parseReader(in).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		for (Tree t : Tree.values()) {
			for (Node n : Node.values()) {
				if (t.offers(n)) {
					for (var c : new net.minecraft.network.chat.Component[] {t.title(), t.name(n), t.describe(n)}) {
						String key = ((TranslatableContents) c.getContents()).getKey();
						helper.assertTrue(texts.has(key), "Texte manquant : " + key);
					}
				}
			}
		}
		helper.succeed();
	}

	/** Une commande refusée par le jeu disparaît sans bruit : celles des arbres doivent répondre. */
	@GameTest
	public void commandsExist(GameTestHelper helper) {
		ServerPlayer p = Guests.invite(helper);
		var server = helper.getLevel().getServer();
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withEntity(p), "arcanum skills set sword 3");
		helper.assertTrue(Skills.of(p).level(Tree.SWORD) == 3, "La commande /arcanum skills set n'existe pas");
		helper.succeed();
	}

	/** Chaque compétence proposée a sa propre icône, faite d'objets et de dessins qui existent. */
	@GameTest
	public void everySkillHasAnIcon(GameTestHelper helper) {
		JsonObject all;
		try (var in = new InputStreamReader(SkillGameTests.class.getResourceAsStream("/assets/arcanum/skill_icons.json"), StandardCharsets.UTF_8)) {
			all = JsonParser.parseReader(in).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		icon(helper, "mana", all.getAsJsonArray("mana"));
		for (Tree t : Tree.values()) {
			JsonObject tree = all.getAsJsonObject("trees").getAsJsonObject(t.id());
			helper.assertTrue(tree != null && item(tree.get("item").getAsString()), "Arbre sans objet : " + t);
			Set<String> seen = new HashSet<>();
			for (Node n : Node.values()) {
				if (t.offers(n) && !n.mana()) {
					JsonArray layers = tree.getAsJsonObject("nodes").getAsJsonArray(n.id());
					helper.assertTrue(layers != null && !layers.isEmpty(), "Compétence sans icône : " + t + " " + n);
					icon(helper, t + " " + n, layers);
					helper.assertTrue(seen.add(layers.toString()), "Deux compétences avec la même icône : " + t + " " + n);
				}
			}
		}
		helper.succeed();
	}

	private static void icon(GameTestHelper helper, String who, JsonArray layers) {
		for (var e : layers) {
			String what = e.getAsString().replaceFirst("@(tl|tr|bl|br|c)$", "");
			String drawing = what.startsWith("*") ? "move_" : what.startsWith("+") ? "sign_" : null;
			boolean there = drawing == null ? item(what) : SkillGameTests.class.getResource("/assets/arcanum/textures/gui/sprites/skill/" + drawing + what.substring(1) + ".png") != null;
			helper.assertTrue(there, "Image inconnue pour " + who + " : " + e);
		}
	}

	private static boolean item(String id) {
		return BuiltInRegistries.ITEM.containsKey(Identifier.parse(id));
	}
}
