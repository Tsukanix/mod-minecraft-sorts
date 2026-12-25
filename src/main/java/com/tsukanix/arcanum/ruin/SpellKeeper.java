package com.tsukanix.arcanum.ruin;

import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Ruin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Le Garde-sort, en haut de chaque ruine : un socle où flottent le bâton et les quatre minerais que la tour garde. Chaque joueur y voit
 * sa propre récompense : elle disparaît pour lui seul quand il la prend. Le don lui-même est dans {@link Ruins#open}.
 */
public final class SpellKeeper extends BaseEntityBlock {
	/** La ruine qu'il garde : le client en a besoin pour montrer le bon bâton. */
	public static final EnumProperty<Ruin> RUIN = EnumProperty.create("ruin", Ruin.class);
	private static final VoxelShape SHAPE = Block.column(12, 0, 14);

	public static Block BLOCK;
	public static BlockEntityType<Keeper> ENTITY;

	private SpellKeeper(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(RUIN, Ruin.FAUCONNIERS));
	}

	static void init() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Arcanum.id("spell_keeper"));
		BLOCK = Registry.register(BuiltInRegistries.BLOCK, key, new SpellKeeper(BlockBehaviour.Properties.of().setId(key).mapColor(MapColor.COLOR_BLACK)
			.strength(-1, 3600000).noLootTable().sound(BlockSoundSets.AMETHYST_BLOCK).noOcclusion().lightLevel(s -> 7)));
		ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Arcanum.id("spell_keeper"), new BlockEntityType<>(Keeper::new, Set.of(BLOCK)));
	}

	/** Le Garde-sort de cette ruine. */
	static BlockState of(Ruin ruin) {
		return BLOCK.defaultBlockState().setValue(RUIN, ruin);
	}

	/** Un monde créé avant lui a encore un coffre à cet endroit : il prend sa place. Le coffre est toujours vide, personne ne pouvait l'ouvrir. */
	static void replaceChest(Level level, BlockPos pos, Ruin ruin) {
		if (level.getBlockState(pos).getBlock() instanceof ChestBlock) {
			level.setBlock(pos, of(ruin), UPDATE_ALL);
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(RUIN);
	}

	/** Sans données : il est là pour que la récompense soit dessinée. */
	public static final class Keeper extends BlockEntity {
		public Keeper(BlockPos pos, BlockState state) {
			super(ENTITY, pos, state);
		}
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Keeper(pos, state);
	}

	/** {@link Ruins} répond avant, côté serveur. Ici, le client apprend seulement que le clic compte : il ne pose pas le bloc tenu en main. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return InteractionResult.SUCCESS;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
