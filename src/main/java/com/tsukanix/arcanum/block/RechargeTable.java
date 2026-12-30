package com.tsukanix.arcanum.block;

import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Vague 13 : table de rechargement (docs/PROMPT-EQUILIBRAGE.md §2).
 *
 * <p>Un bloc à 9 cases, avec un écran qui montre la recette ({@link RechargeMenu}). On y pose un bâton de sort et les ingrédients de son
 * tier (8 sortes d'objets au plus) : dès que tout y est, les ingrédients sont consommés et le bâton est <b>rechargé à
 * plein</b>. Recharge totale et illimitée (décision de la vague 13, notée dans le journal du prompt). La recette de la
 * table elle-même : 1 catalyseur de sculk, 4 étoiles du Nether, 1 totem d'immortalité.
 */
public final class RechargeTable {
	/** Un ingrédient : un objet et sa quantité. */
	public record Need(Item item, int count) {
	}

	/** Ingrédients de recharge par tier (index 1 à 4). */
	private static List<List<Need>> needs;

	public static Block BLOCK;
	public static Item ITEM;
	/** Petite table du début de partie : tiers 1 et 2 seulement. */
	public static Block SMALL;
	public static Item SMALL_ITEM;
	static final int SMALL_TIER = 2;
	public static BlockEntityType<TableEntity> ENTITY;
	public static MenuType<RechargeMenu> MENU;

	private RechargeTable() {
	}

	/** Enregistre les tables, leurs objets et leur écran. */
	public static void init() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Arcanum.id("recharge_table"));
		BLOCK = Registry.register(BuiltInRegistries.BLOCK, key, new TableBlock(BlockBehaviour.Properties.of().setId(key)
			.mapColor(MapColor.COLOR_PURPLE).strength(5.0F, 1200.0F).requiresCorrectToolForDrops().sound(BlockSoundSets.AMETHYST_BLOCK)
			.lightLevel(state -> 7)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Arcanum.id("recharge_table"));
		ITEM = Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(BLOCK, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		ResourceKey<Block> smallKey = ResourceKey.create(Registries.BLOCK, Arcanum.id("small_recharge_table"));
		SMALL = Registry.register(BuiltInRegistries.BLOCK, smallKey, new TableBlock(BlockBehaviour.Properties.of().setId(smallKey)
			.mapColor(MapColor.COLOR_PURPLE).strength(2.5F, 6.0F).sound(BlockSoundSets.AMETHYST_BLOCK).lightLevel(state -> 4)));
		ResourceKey<Item> smallItem = ResourceKey.create(Registries.ITEM, Arcanum.id("small_recharge_table"));
		SMALL_ITEM = Registry.register(BuiltInRegistries.ITEM, smallItem, new BlockItem(SMALL, new Item.Properties().setId(smallItem).useBlockDescriptionPrefix()));
		ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Arcanum.id("recharge_table"),
			new BlockEntityType<>(TableEntity::new, Set.of(BLOCK, SMALL)));
		MENU = Registry.register(BuiltInRegistries.MENU, Arcanum.id("recharge_table"), new ExtendedMenuType<>(RechargeMenu::new, ByteBufCodecs.BOOL.cast()));
		needs = List.of(List.of(),
			List.of(new Need(Items.AMETHYST_SHARD, 2), new Need(Items.LAPIS_LAZULI, 2)),
			List.of(new Need(Items.AMETHYST_SHARD, 4), new Need(Items.GLOWSTONE_DUST, 4), new Need(Items.GOLD_INGOT, 1)),
			List.of(new Need(Items.DIAMOND, 2), new Need(Items.ENDER_PEARL, 4), new Need(Items.BLAZE_POWDER, 4), new Need(Items.AMETHYST_BLOCK, 1)),
			List.of(new Need(Items.NETHER_STAR, 1), new Need(Items.ECHO_SHARD, 2), new Need(Items.DIAMOND, 4), new Need(Items.ENDER_PEARL, 4),
				new Need(Items.AMETHYST_BLOCK, 2)));
	}

	/** Ingrédients pour recharger un bâton de ce tier. */
	public static List<Need> needs(int tier) {
		return tier >= SpellTiers.MIN && tier <= SpellTiers.MAX ? needs.get(tier) : List.of();
	}

	/** « 2 × Éclat d'améthyste, 2 × Lapis-lazuli » (info-bulle des bâtons). */
	public static Component describe(int tier) {
		MutableComponent text = Component.empty();
		List<Need> list = needs(tier);
		for (int i = 0; i < list.size(); i++) {
			if (i > 0) {
				text.append(", ");
			}
			text.append(list.get(i).count() + " × ").append(new ItemStack(list.get(i).item()).getHoverName());
		}
		return text;
	}

	/**
	 * Recharge si la table contient un seul bâton de sort pas plein et tous ses ingrédients. Retourne vrai si c'est fait.
	 * Public pour les tests.
	 */
	public static boolean tryRecharge(TableEntity table) {
		ItemStack staff = ItemStack.EMPTY;
		for (int i = 0; i < table.getContainerSize(); i++) {
			ItemStack s = table.getItem(i);
			if (StaffItem.spellOf(s) != null) {
				if (!staff.isEmpty()) {
					return false; // un seul bâton à la fois
				}
				staff = s;
			}
		}
		if (!staff.isEmpty() && improve(table, staff)) {
			return true;
		}
		if (staff.isEmpty() || StaffCharges.unlimited(staff) || StaffCharges.left(staff) >= StaffCharges.max(staff)) {
			return false;
		}
		int tier = SpellTiers.of(StaffItem.spellOf(staff));
		List<Need> list = needs(tier);
		if (list.isEmpty() || tier > SMALL_TIER && table.getBlockState().is(SMALL)) {
			return false;
		}
		for (Need need : list) {
			if (count(table, need.item()) < need.count()) {
				return false;
			}
		}
		list.forEach(need -> take(table, need.item(), need.count()));
		StaffCharges.refill(staff);
		glow(table);
		return true;
	}

	/**
	 * Amélioration : 3 éclats de serment, plus un bloc de lapis (un lancement de plus) ou une horloge (recharge 10 % plus
	 * courte). Deux au plus par bâton, sur n'importe quelle table.
	 */
	private static boolean improve(TableEntity table, ItemStack staff) {
		Item shard = Relics.OATH_SHARD;
		if (count(table, shard) < StaffCharges.SHARDS) {
			return false;
		}
		boolean haste = count(table, Items.CLOCK) > 0;
		Item choice = haste ? Items.CLOCK : Items.LAPIS_BLOCK;
		if (count(table, choice) == 0 || !StaffCharges.upgrade(staff, haste)) {
			return false;
		}
		take(table, shard, StaffCharges.SHARDS);
		take(table, choice, 1);
		glow(table);
		return true;
	}

	private static void take(TableEntity table, Item item, int count) {
		for (int i = 0; i < table.getContainerSize() && count > 0; i++) {
			ItemStack s = table.getItem(i);
			if (s.is(item)) {
				int n = Math.min(count, s.getCount());
				s.shrink(n);
				count -= n;
			}
		}
	}

	private static void glow(TableEntity table) {
		if (table.getLevel() instanceof ServerLevel level) {
			BlockPos p = table.getBlockPos();
			level.sendParticles(SoftParticles.ENCHANT, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 40, 0.3, 0.4, 0.3, 0.6);
			level.sendParticles(SoftParticles.END_ROD, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 16, 0.2, 0.3, 0.2, 0.08);
			level.playSound(null, p, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.0F, 1.2F);
			level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.8F);
		}
	}

	private static int count(TableEntity table, Item item) {
		int n = 0;
		for (int i = 0; i < table.getContainerSize(); i++) {
			ItemStack s = table.getItem(i);
			if (s.is(item)) {
				n += s.getCount();
			}
		}
		return n;
	}

	/** Le bloc : clic droit = ouvre la table. */
	public static final class TableBlock extends BaseEntityBlock {
		TableBlock(BlockBehaviour.Properties properties) {
			super(properties);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new TableEntity(pos, state);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && level.getBlockEntity(pos) instanceof TableEntity table) {
				player.openMenu(table);
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
			Containers.updateNeighboursAfterDestroy(state, level, pos);
		}
	}

	/** Contenu de la table : 9 cases, comme un distributeur ; recharge dès que le contenu change. */
	public static final class TableEntity extends DispenserBlockEntity implements ExtendedMenuProvider<Boolean> {
		private boolean recharging;

		public TableEntity(BlockPos pos, BlockState state) {
			super(ENTITY, pos, state);
		}

		@Override
		protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
			return new RechargeMenu(id, inventory, this, small());
		}

		@Override
		public Boolean getScreenOpeningData(ServerPlayer player) {
			return small();
		}

		private boolean small() {
			return getBlockState().is(SMALL);
		}

		@Override
		protected Component getDefaultName() {
			return Component.translatable(getBlockState().getBlock().getDescriptionId());
		}

		@Override
		public void setChanged() {
			super.setChanged();
			if (!recharging && level != null && !level.isClientSide()) {
				recharging = true;
				try {
					tryRecharge(this);
				} finally {
					recharging = false;
				}
			}
		}
	}
}
