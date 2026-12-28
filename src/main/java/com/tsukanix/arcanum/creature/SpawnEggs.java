package com.tsukanix.arcanum.creature;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

/**
 * Un œuf d'apparition par monstre des mondes et par Héritier, en créatif seulement. Ce qui ne vit pas sans son maître (racine, cierge,
 * rocher, boulet) n'en a pas : il disparaîtrait aussitôt. Leurs images : {@code tools/textures/oeufs.py}.
 */
public final class SpawnEggs {
	private static final Map<EntityType<?>, Item> EGGS = new LinkedHashMap<>();

	private SpawnEggs() {
	}

	/** Crée les œufs et les range aussi dans l'onglet des œufs du jeu. */
	public static void init() {
		Stream.concat(CreatureSpawns.all().stream(), Heirs.all().stream()).forEach(SpawnEggs::register);
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> EGGS.values().forEach(output::accept));
	}

	private static void register(EntityType<? extends WorldCreature> type) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.ENTITY_TYPE.getKey(type).withSuffix("_spawn_egg"));
		Item.Properties properties = new Item.Properties().setId(key).spawns(type).dispensed(DispenseBehaviorIds.SPAWN_EGG);
		if (CreatureSpawns.great(type)) {
			properties.rarity(Rarity.RARE); // son nom est en bleu : on sait qu'on pose un petit boss
		}
		EGGS.put(type, Registry.register(BuiltInRegistries.ITEM, key, new SpawnEggItem(properties)));
	}

	/** L'œuf de chaque créature : les trois monstres de chaque monde, puis les Héritiers. */
	public static Map<EntityType<?>, Item> all() {
		return Collections.unmodifiableMap(EGGS);
	}
}
