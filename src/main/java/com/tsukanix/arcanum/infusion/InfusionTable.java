package com.tsukanix.arcanum.infusion;

import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.Spell;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** La table d'infusion : une table d'enchantement où une rune tourne à la place du livre. */
public final class InfusionTable extends BaseEntityBlock {
	private static final VoxelShape SHAPE = Block.column(16, 0, 12);

	/**
	 * Ce que l'écran doit savoir en s'ouvrant.
	 *
	 * @param spells sorts que le Bassin voisin peut prêter, dans l'ordre
	 * @param shelves bibliothèques différentes autour
	 * @param basin y a-t-il un Bassin assez près ?
	 */
	public record Opening(List<Identifier> spells, int shelves, boolean basin) {
		private static final StreamCodec<RegistryFriendlyByteBuf, Opening> CODEC = StreamCodec.composite(
			Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Opening::spells, ByteBufCodecs.VAR_INT, Opening::shelves, ByteBufCodecs.BOOL, Opening::basin, Opening::new);
	}

	public static Block BLOCK;
	public static Item ITEM;
	public static BlockEntityType<Rune> ENTITY;
	public static MenuType<InfusionMenu> MENU;

	private InfusionTable(BlockBehaviour.Properties properties) {
		super(properties);
	}

	static void init() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Arcanum.id("infusion_table"));
		BLOCK = Registry.register(BuiltInRegistries.BLOCK, key, new InfusionTable(BlockBehaviour.Properties.of().setId(key).mapColor(MapColor.COLOR_PURPLE)
			.strength(4, 1200).requiresCorrectToolForDrops().sound(BlockSoundSets.AMETHYST_BLOCK).noOcclusion().lightLevel(s -> 8)));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, Arcanum.id("infusion_table"));
		ITEM = Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(BLOCK, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
		ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Arcanum.id("infusion_table"), new BlockEntityType<>(Rune::new, Set.of(BLOCK)));
		MENU = Registry.register(BuiltInRegistries.MENU, Arcanum.id("infusion_table"),
			new ExtendedMenuType<>((id, inventory, opening) -> new InfusionMenu(id, inventory, opening, ContainerLevelAccess.NULL), Opening.CODEC));
	}

	/** Sans données : il est là pour que la rune soit dessinée. */
	public static final class Rune extends BlockEntity {
		public Rune(BlockPos pos, BlockState state) {
			super(ENTITY, pos, state);
		}
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Rune(pos, state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer p) {
			p.openMenu(new Provider(opening(p, pos), ContainerLevelAccess.create(level, pos)));
		}
		return InteractionResult.SUCCESS;
	}

	/** Ce que cette table offre à ce joueur. */
	public static Opening opening(ServerPlayer p, BlockPos table) {
		boolean basin = MemoryBasin.near(p.level(), table);
		return new Opening(basin ? Memories.spells(p).stream().map(Spell::id).toList() : List.of(), WorldShelf.around(p.level(), table), basin);
	}

	private record Provider(Opening opening, ContainerLevelAccess access) implements ExtendedMenuProvider<Opening> {
		@Override
		public Opening getScreenOpeningData(ServerPlayer player) {
			return opening;
		}

		@Override
		public Component getDisplayName() {
			return Component.translatable("block.arcanum.infusion_table");
		}

		@Override
		public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
			return new InfusionMenu(id, inventory, opening, access);
		}
	}
}
