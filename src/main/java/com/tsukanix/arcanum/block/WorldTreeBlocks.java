package com.tsukanix.arcanum.block;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.WorldTreeShape;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * Les blocs de l'arbre du monde. Des blocs à nous, et pas ceux des forêts, parce que l'arbre est permanent et immense : il ne brûle
 * pas, ses feuilles laissent passer la lumière du ciel (pas de nuit, donc pas de monstres, dessous), rien n'apparaît sur ses
 * branches, personne n'y étouffe, et l'on reconnaît ses blocs pour le compléter ou le retirer. Ils ne laissent rien en se cassant.
 */
public final class WorldTreeBlocks {
	public static Block WOOD;
	/** Veine de sève : du bois qui luit. */
	public static Block SAP;
	public static Block LEAVES;
	/** Fleur de lumière dans le feuillage. */
	public static Block BLOOM;

	private WorldTreeBlocks() {
	}

	/** Feuillage : comme le verre pour la lumière, et les faces entre deux feuilles ne se dessinent pas. */
	private static final class Leaves extends TransparentBlock {
		Leaves(BlockBehaviour.Properties properties) {
			super(properties);
		}
	}

	public static void init() {
		WOOD = register("world_tree_wood", new Block(solid("world_tree_wood", 3)));
		SAP = register("world_tree_sap", new Block(solid("world_tree_sap", 3).lightLevel(state -> 13)));
		LEAVES = register("world_tree_leaves", new Leaves(leafy("world_tree_leaves")));
		BLOOM = register("world_tree_bloom", new Leaves(leafy("world_tree_bloom").lightLevel(state -> 14)));
	}

	private static ResourceKey<Block> key(String name) {
		return ResourceKey.create(Registries.BLOCK, Arcanum.id(name));
	}

	private static Block register(String name, Block block) {
		return Registry.register(BuiltInRegistries.BLOCK, key(name), block);
	}

	private static BlockBehaviour.Properties solid(String name, float strength) {
		return BlockBehaviour.Properties.of().setId(key(name)).mapColor(MapColor.WOOD).strength(strength).noLootTable()
			.isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false);
	}

	private static BlockBehaviour.Properties leafy(String name) {
		return BlockBehaviour.Properties.of().setId(key(name)).mapColor(MapColor.PLANT).strength(0.2F).noLootTable().noOcclusion()
			.isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false)
			.isViewBlocking((state, level, pos) -> false);
	}

	/** Le bloc d'une place du dessin ({@link WorldTreeShape#kind}). */
	public static BlockState of(byte kind) {
		return (switch (kind) {
			case WorldTreeShape.WOOD -> WOOD;
			case WorldTreeShape.SAP -> SAP;
			case WorldTreeShape.LEAF -> LEAVES;
			default -> BLOOM;
		}).defaultBlockState();
	}

	public static boolean is(BlockState state) {
		return state.is(WOOD) || state.is(SAP) || state.is(LEAVES) || state.is(BLOOM);
	}
}
