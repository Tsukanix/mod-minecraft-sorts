package com.tsukanix.arcanum.ore;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Le minerai d'un monde : la pierre qui le contient, le morceau qu'on en tire, et le bloc de neuf morceaux. Ajouter un minerai :
 * une ligne ici, sa place dans {@link OreVeins}, puis {@code tools/textures/minerais.py} écrit ses textures et ses fichiers.
 */
public enum WorldOre {
	/** Braséane : noir, fendu de rouge, encore chaud. */
	FORGE_HEART("braseane", MapColor.COLOR_BLACK, 7);

	/** Le monde d'où il vient, comme les quartiers de Hautaccord. */
	public final String world;
	private final MapColor color;
	private final int glow;
	private Block ore;
	private Block block;
	private Item gem;

	WorldOre(String world, MapColor color, int glow) {
		this.world = world;
		this.color = color;
		this.glow = glow;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** La pierre à miner. */
	public Block ore() {
		return ore;
	}

	/** Neuf morceaux serrés ensemble. */
	public Block block() {
		return block;
	}

	/** Le morceau, qui sert aux fabrications. */
	public Item gem() {
		return gem;
	}

	/** Enregistre tous les minerais. */
	public static void init() {
		for (WorldOre o : values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(o.id()));
			o.gem = Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
			o.ore = block(o.id() + "_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p.strength(4.5F, 3).sound(BlockSoundSets.DEEPSLATE).lightLevel(s -> o.glow)), o.color);
			o.block = block(o.id() + "_block", p -> new Block(p.strength(5, 6).sound(BlockSoundSets.NETHERITE_BLOCK).lightLevel(s -> o.glow + 3)), o.color);
		}
	}

	private static Block block(String id, Function<BlockBehaviour.Properties, Block> make, MapColor color) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Arcanum.id(id));
		Block b = Registry.register(BuiltInRegistries.BLOCK, key, make.apply(BlockBehaviour.Properties.of().setId(key).mapColor(color).requiresCorrectToolForDrops()));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, Arcanum.id(id));
		Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(b, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
		return b;
	}

	/** Pour l'onglet créatif. */
	public List<ItemLike> all() {
		return List.of(gem, ore, block);
	}
}
