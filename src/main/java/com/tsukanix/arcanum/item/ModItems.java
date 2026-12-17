package com.tsukanix.arcanum.item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

public final class ModItems {
	private static final List<SpellBookItem> SPELL_BOOKS = new ArrayList<>();
	public static StaffItem STAFF;

	private ModItems() {
	}

	/** Bâton + un livre « &lt;sort&gt;_book » pour chaque sort enregistré. À appeler après Spells.init(). */
	public static void init() {
		ResourceKey<Item> staffKey = ResourceKey.create(Registries.ITEM, Arcanum.id("staff"));
		STAFF = Registry.register(BuiltInRegistries.ITEM, staffKey, new StaffItem(new Item.Properties().setId(staffKey).stacksTo(1)));

		for (Spell spell : SpellRegistry.all()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(spell.id().getPath() + "_book"));
			Item.Properties properties = new Item.Properties()
				.setId(key)
				.stacksTo(1)
				.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
			SPELL_BOOKS.add(Registry.register(BuiltInRegistries.ITEM, key, new SpellBookItem(spell, properties)));
		}
	}

	public static List<SpellBookItem> spellBooks() {
		return Collections.unmodifiableList(SPELL_BOOKS);
	}
}
