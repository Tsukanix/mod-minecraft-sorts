package com.tsukanix.arcanum.infusion;

import java.util.List;
import java.util.stream.IntStream;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Le Bassin des souvenirs : une vasque d'améthyste pleine d'eau claire. Un bâton posé dedans est consommé, et son sort est appris pour
 * toujours. Chaque joueur y voit sa propre mémoire.
 */
public final class MemoryBasin extends Block {
	/** Le Bassin prête ses sorts à une table posée à cette distance au plus. */
	private static final int REACH = 8;
	private static final VoxelShape SHAPE = Block.column(14, 0, 13);

	public static Block BLOCK;
	public static Item ITEM;

	private MemoryBasin(BlockBehaviour.Properties properties) {
		super(properties);
	}

	static void init() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Arcanum.id("memory_basin"));
		BLOCK = Registry.register(BuiltInRegistries.BLOCK, key, new MemoryBasin(BlockBehaviour.Properties.of().setId(key).mapColor(MapColor.COLOR_PURPLE)
			.strength(2.5F, 6).sound(BlockSoundSets.AMETHYST_BLOCK).noOcclusion().lightLevel(s -> 9)));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, Arcanum.id("memory_basin"));
		ITEM = Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(BLOCK, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
	}

	/** Y a-t-il un Bassin assez près de cette table ? Celui de la tour prête à toutes les tables de Hautaccord. */
	static boolean near(Level level, BlockPos table) {
		return Hautaccord.guards(level, table) || BlockPos.betweenClosedStream(table.offset(-REACH, -3, -REACH), table.offset(REACH, 3, REACH)).anyMatch(p -> level.getBlockState(p).is(BLOCK));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		if (by instanceof ServerPlayer p) {
			Quests.basin(p);
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(stack.getItem() instanceof SpellStaffItem staff)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (player instanceof ServerPlayer p) {
			Quests.basin(p);
			if (Memories.learn(p, staff.spell())) {
				stack.consume(1, p);
				((ServerLevel) level).sendParticles(SoftParticles.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 60, 0.3, 0.5, 0.3, 0.8);
				level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.4F, 0.8F);
			} else {
				p.sendOverlayMessage(Component.translatable("message.arcanum.basin.known").withStyle(ChatFormatting.GRAY)); // le bâton reste au joueur
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer p) {
			Quests.basin(p);
			p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("block.arcanum.memory_basin").withStyle(ChatFormatting.LIGHT_PURPLE), summary(p), tiers(p))));
		}
		return InteractionResult.SUCCESS;
	}

	private static Component summary(ServerPlayer p) {
		int known = Memories.spells(p).size();
		MutableComponent text = Component.translatable(known == 0 ? "message.arcanum.basin.empty" : "message.arcanum.basin.count", known);
		return text.append("\n\n").append(Component.translatable("message.arcanum.basin.help").withStyle(ChatFormatting.GRAY));
	}

	/** Un bouton par tier : les sorts appris, puis les formes floues avec le monde où les chercher. */
	private static List<ActionButton> tiers(ServerPlayer p) {
		List<Spell> known = Memories.spells(p);
		Memories memory = Memories.of(p.level().getServer(), p.getUUID());
		return IntStream.rangeClosed(SpellTiers.MIN, SpellTiers.MAX).mapToObj(tier -> {
			MutableComponent text = Component.empty();
			for (Spell s : SpellTiers.spells(tier)) {
				String world = SpellWorlds.of(s);
				text.append(text.getSiblings().isEmpty() ? "" : "\n").append(known.contains(s)
					? s.displayName().withStyle(SpellStaffItem.TIER_COLORS[tier]).append(memory.bound().containsKey(s.id()) ? Component.translatable("message.arcanum.basin.out").withStyle(ChatFormatting.GRAY) : Component.empty())
					: Component.literal("~ ~ ~  ").append(Component.translatable("world.arcanum." + (world.isEmpty() ? "people" : world))).withStyle(ChatFormatting.DARK_GRAY));
			}
			long have = known.stream().filter(s -> SpellTiers.of(s) == tier).count();
			return Townsfolk.topic(Component.translatable("item.arcanum.tier." + tier).append(" : " + have + " / " + SpellTiers.spells(tier).size()), text);
		}).toList();
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0) {
			level.addParticle(SoftParticles.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, random.nextFloat() - 0.5, -0.6, random.nextFloat() - 0.5);
		}
	}
}
