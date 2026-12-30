package com.tsukanix.arcanum.weapon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.skill.Tree;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.UseEffects;

/**
 * Les armes que le mod ajoute : quatre de mêlée, dans les matières des épées, deux arcs et la baguette. Leurs textures, leurs modèles et
 * leurs recettes sont écrits par {@code tools/textures/armes.py}.
 */
public final class ModWeapons {
	/** Une matière : son nom dans l'identifiant de l'objet, et ce que le jeu en fait. */
	private record Matter(String id, ToolMaterial material, boolean fireproof) {
	}

	private static final List<Matter> MATTERS = List.of(
		new Matter("wooden", ToolMaterial.WOOD, false), new Matter("stone", ToolMaterial.STONE, false), new Matter("copper", ToolMaterial.COPPER, false),
		new Matter("golden", ToolMaterial.GOLD, false), new Matter("iron", ToolMaterial.IRON, false), new Matter("diamond", ToolMaterial.DIAMOND, false),
		new Matter("netherite", ToolMaterial.NETHERITE, true));

	private static final int SHORTBOW_DURABILITY = 420;
	private static final int LONGBOW_DURABILITY = 460;
	private static final int WAND_DURABILITY = 900;

	private static final Map<Item, Tree> TREES = new HashMap<>();
	private static final List<Item> ALL = new ArrayList<>();
	public static Item SHORTBOW;
	public static Item LONGBOW;
	public static Item WAND;

	private ModWeapons() {
	}

	/** Enregistre les armes. Dégâts et vitesses s'ajoutent à ceux de la matière, comme pour une épée (3 et -2,4). */
	public static void registerItems() {
		for (Matter m : MATTERS) {
			melee(Tree.GREATSWORD, m, 5.5F, -3.0F);
			melee(Tree.KATANA, m, 2.5F, -2.2F);
			melee(Tree.DAGGER, m, 1, -1.2F);
			melee(Tree.GREATAXE, m, 7.5F, -3.3F);
		}
		// L'arc court ne ralentit pas son tireur et le laisse courir ; l'arc long le cloue sur place.
		// Dans l'ordre, comparés à l'arc de Minecraft : bander, vitesse des flèches, chute, dégâts.
		SHORTBOW = ranged("shortbow", Tree.SHORTBOW, p -> new LightBowItem(p, 1.7F, 0.75F, 1.3F, 0.9F), new Item.Properties().durability(SHORTBOW_DURABILITY).enchantable(1)
			.component(DataComponents.USE_EFFECTS, new UseEffects(true, true, 1)));
		LONGBOW = ranged("longbow", Tree.LONGBOW, p -> new LightBowItem(p, 0.65F, 1.35F, 0.6F, 1.35F), new Item.Properties().durability(LONGBOW_DURABILITY).enchantable(1)
			.component(DataComponents.USE_EFFECTS, new UseEffects(false, true, 0.05F)));
		WAND = ranged("wand", Tree.WAND, WandItem::new, new Item.Properties().durability(WAND_DURABILITY).enchantable(10));
	}

	private static void melee(Tree tree, Matter m, float damage, float speed) {
		Item.Properties p = new Item.Properties().sword(m.material, damage, speed);
		register(m.id + "_" + tree.id(), tree, tree == Tree.DAGGER ? DaggerItem::new : Item::new, m.fireproof ? p.fireResistant() : p);
	}

	private static Item ranged(String id, Tree tree, Function<Item.Properties, Item> make, Item.Properties p) {
		return register(id, tree, make, p);
	}

	private static Item register(String id, Tree tree, Function<Item.Properties, Item> make, Item.Properties p) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(id));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, make.apply(p.setId(key)));
		TREES.put(item, tree);
		ALL.add(item);
		return item;
	}

	/** L'arbre de cette arme du mod, ou null pour tout autre objet. */
	public static @Nullable Tree tree(Item item) {
		return TREES.get(item);
	}

	/** Toutes les armes du mod, pour l'onglet créatif et les tests. */
	public static List<Item> all() {
		return Collections.unmodifiableList(ALL);
	}

	/** Est-ce la baguette ? */
	public static boolean wand(ItemStack stack) {
		return stack.is(WAND);
	}
}
