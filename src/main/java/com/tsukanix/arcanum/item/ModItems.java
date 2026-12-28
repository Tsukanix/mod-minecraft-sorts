package com.tsukanix.arcanum.item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.block.RechargeTable;
import com.tsukanix.arcanum.creature.SpawnEggs;
import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.gear.MageArmor;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.infusion.InfusionTable;
import com.tsukanix.arcanum.infusion.MemoryBasin;
import com.tsukanix.arcanum.infusion.WorldShelf;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.weapon.ElementArrowItem;
import com.tsukanix.arcanum.weapon.ModWeapons;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Objets du mod (bâtons, armures, tables, reliques) et onglet créatif. Un bâton par sort, créé à partir du registre des sorts. */
public final class ModItems {
	private static final List<SpellStaffItem> SPELL_STAFFS = new ArrayList<>();
	/** Bâton maître : tous les sorts (touche R), sans limite de lancements. Créatif seulement : il n'a pas de recette. */
	public static StaffItem STAFF;
	/** Bâton des souvenirs : comme le bâton maître, mais seulement les sorts appris dans le Bassin par celui qui le tient. */
	public static StaffItem MEMORY_STAFF;

	private ModItems() {
	}

	/**
	 * Bâton maître + un bâton « &lt;sort&gt;_staff » par sort (vague 11 : ils remplacent les livres), et l'onglet créatif
	 * Arcanum. À appeler après Spells.init().
	 */
	public static void init() {
		StaffCharges.init();
		ResourceKey<Item> staffKey = ResourceKey.create(Registries.ITEM, Arcanum.id("staff"));
		STAFF = Registry.register(BuiltInRegistries.ITEM, staffKey, new StaffItem(new Item.Properties().setId(staffKey).stacksTo(1)));
		ResourceKey<Item> memoryKey = ResourceKey.create(Registries.ITEM, Arcanum.id("memory_staff"));
		MEMORY_STAFF = Registry.register(BuiltInRegistries.ITEM, memoryKey, new MemoryStaffItem(new Item.Properties().setId(memoryKey).stacksTo(1)));

		for (Spell spell : SpellRegistry.all()) {
			if (spell.id().getPath().equals("test")) {
				continue;
			}
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(spell.id().getPath() + "_staff"));
			int max = StaffCharges.maxFor(spell);
			Item.Properties properties = new Item.Properties()
				.setId(key)
				.stacksTo(1)
				.component(StaffCharges.LEFT, max)
				.component(StaffCharges.MAX, max);
			SPELL_STAFFS.add(Registry.register(BuiltInRegistries.ITEM, key, new SpellStaffItem(spell, properties)));
		}
		// Sorts fondus dans un autre : les bâtons des anciens mondes deviennent celui du sort gardé.
		SpellRegistry.renamed().forEach((old, kept) -> BuiltInRegistries.ITEM.addAlias(old.withSuffix("_staff"), kept.withSuffix("_staff")));

		MageArmor.registerItems();
		ArchmageArmor.registerItems(); // vague 13
		RechargeTable.init(); // vague 13
		WorldOre.init(); // chantier de l'histoire
		Infusion.init();
		Relics.registerItems();
		ModWeapons.registerItems(); // 1.0 : les armes
		ElementArrowItem.registerItems(); // flèches élémentaires
		SpawnEggs.init();
		Colosseum.registerItems(); // vague 13 : bâtons vierges

		ResourceKey<CreativeModeTab> tab = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Arcanum.id("arcanum"));
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, tab, FabricCreativeModeTab.builder()
			.title(Component.translatable("itemGroup.arcanum"))
			.icon(() -> new ItemStack(STAFF))
			.displayItems((parameters, output) -> {
				output.accept(STAFF);
				output.accept(MEMORY_STAFF);
				SPELL_STAFFS.forEach(output::accept);
				for (var set : MageArmor.values()) {
					set.items().forEach(output::accept);
				}
				ArchmageArmor.items().forEach(output::accept);
				output.accept(RechargeTable.SMALL_ITEM);
				output.accept(InfusionTable.ITEM);
				output.accept(MemoryBasin.ITEM);
				WorldShelf.all().forEach(output::accept);
				for (WorldOre ore : WorldOre.values()) {
					ore.all().forEach(output::accept);
				}
				output.accept(RechargeTable.ITEM);
				Relics.items().forEach(output::accept);
				ModWeapons.all().forEach(output::accept);
				ElementArrowItem.all().forEach(output::accept);
				Colosseum.items().forEach(output::accept);
				SpawnEggs.all().values().forEach(output::accept);
			})
			.build());
	}

	/** Tous les bâtons de sort, dans l'ordre du registre des sorts. */
	public static ItemStack staff(Spell spell) {
		return SPELL_STAFFS.stream().filter(s -> s.spell() == spell).findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
	}

	/** Tous les bâtons de sort, un par sort. */
	public static List<SpellStaffItem> spellStaffs() {
		return Collections.unmodifiableList(SPELL_STAFFS);
	}
}
