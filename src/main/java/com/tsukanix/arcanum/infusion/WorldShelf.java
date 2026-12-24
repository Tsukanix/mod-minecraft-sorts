package com.tsukanix.arcanum.infusion;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Les bibliothèques enchantées, une par monde. Autour de la table d'infusion, elles permettent des sorts plus puissants ; la même ne
 * compte qu'une fois. En ajouter une : une ligne ici, son dessin dans {@code tools/textures/infusion.py}, sa recette.
 */
public enum WorldShelf {
	BRASEANE(MapColor.COLOR_BLACK, 9),
	NOM(MapColor.QUARTZ, 5),
	LIESSE(MapColor.SAND, 6),
	MURVAL(MapColor.STONE, 4),
	SEVE(MapColor.GRASS, 5),
	ONDELUNE(MapColor.DIAMOND, 7),
	BRISES(MapColor.SNOW, 5),
	BLANCVEILLE(MapColor.ICE, 7),
	MIDI(MapColor.GOLD, 9),
	COLOSSIE(MapColor.STONE, 3),
	MARGE(MapColor.WOOD, 5),
	CENDREVAL(MapColor.METAL, 4);

	/** Bibliothèques différentes qu'il faut, par tier de sort (1 à 4). */
	private static final int[] NEEDED = {0, 0, 1, 5, 8};
	private static final int REACH = 3;
	private static final int HEIGHT = 2;

	private final MapColor color;
	private final int glow;
	private Block block;

	WorldShelf(MapColor color, int glow) {
		this.color = color;
		this.glow = glow;
	}

	/** Le bloc. */
	public Block block() {
		return block;
	}

	static void init() {
		for (WorldShelf s : values()) {
			String id = "library_" + s.name().toLowerCase(Locale.ROOT);
			ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Arcanum.id(id));
			s.block = Registry.register(BuiltInRegistries.BLOCK, key, new Block(BlockBehaviour.Properties.of().setId(key).mapColor(s.color).strength(2).sound(BlockSoundSets.CHISELED_BOOKSHELF).lightLevel(x -> s.glow)));
			ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, Arcanum.id(id));
			Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(s.block, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
		}
	}

	/** Combien il en faut pour un sort de ce tier. */
	public static int needed(int tier) {
		return NEEDED[tier];
	}

	/** Combien de bibliothèques différentes entourent cette table. */
	public static int around(BlockGetter level, BlockPos table) {
		Set<WorldShelf> found = EnumSet.noneOf(WorldShelf.class);
		for (BlockPos p : BlockPos.betweenClosed(table.offset(-REACH, 0, -REACH), table.offset(REACH, HEIGHT, REACH))) {
			for (WorldShelf s : values()) {
				if (level.getBlockState(p).is(s.block)) {
					found.add(s);
				}
			}
		}
		return found.size();
	}

	/** Pour l'onglet créatif. */
	public static List<Block> all() {
		return Arrays.stream(values()).map(WorldShelf::block).toList();
	}
}
