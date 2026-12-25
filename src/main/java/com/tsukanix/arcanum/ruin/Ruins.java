package com.tsukanix.arcanum.ruin;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.infusion.Memories;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.spell.Spell;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ce que toutes les ruines partagent : le coffre de la tour, qui sert chaque joueur une fois, et les objets qu'on n'emporte pas. */
public final class Ruins {
	private static final AttachmentType<Set<String>> OPENED = AttachmentRegistry.create(Arcanum.id("ruins_opened"),
		b -> b.persistent(Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf)).copyOnDeath());

	/** Ce que chaque ruine fait d'un clic : la première concernée répond. */
	private interface Use {
		InteractionResult use(ServerPlayer player, ServerLevel level, InteractionHand hand, BlockPos pos);
	}

	private static final List<Use> TRIALS = List.of(FalconNest::use, SwornBlades::use, StoneMarch::use, BreathingWell::use, HarbourWave::use, NoonStorm::use, StoppedHour::use, ReturnedRay::use, SlidingCut::use, WrittenLaw::use, OldTune::use, TurningShadows::use);

	private Ruins() {
	}

	/** Déclare les objets de mémoire et branche les épreuves. */
	public static void init() {
		for (String id : new String[] {"falconer_perch", "oath_sword", "lookout_whistle", "child_watering_can", "undelivered_mailbag", "stopped_cup", "folded_blanket", "table_for_two", "watch_glass", "split_ruler", "worn_eraser", "child_score", "bare_nail", "smoked_glasses"}) {
			ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Arcanum.id(id));
			Registry.register(BuiltInRegistries.BLOCK, key, new Memento(BlockBehaviour.Properties.of().setId(key).strength(1.5F).noOcclusion().noLootTable()));
		}
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> player.isCreative() || level.isClientSide() || !keeps(level, pos));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || player.isSpectator() || level.dimension() != Level.OVERWORLD || !(player instanceof ServerPlayer p)) {
				return InteractionResult.PASS;
			}
			InteractionResult done = InteractionResult.PASS;
			for (int i = 0; i < TRIALS.size() && done == InteractionResult.PASS; i++) {
				done = TRIALS.get(i).use(p, (ServerLevel) level, hand, hit.getBlockPos());
			}
			return done;
		});
		FalconNest.init();
		SwornBlades.init();
		StoneMarch.init();
		BreathingWell.init();
		NoonStorm.init();
		StoppedHour.init();
		HarbourWave.init();
		ReturnedRay.init();
		SlidingCut.init();
		WrittenLaw.init();
		OldTune.init();
		TurningShadows.init();
	}

	/** Le coffre, le livre et l'objet de mémoire restent pour les suivants. */
	private static boolean keeps(Level level, BlockPos pos) {
		if (level.dimension() == Level.OVERWORLD) {
			for (Ruin r : Ruin.values()) {
				if (r.holds(pos) && (pos.equals(r.spot("coffre")) || pos.equals(r.spot("carnet")) || pos.equals(r.spot("perchoir")))) {
					return true;
				}
			}
		}
		return false;
	}

	/** Ce joueur a-t-il ouvert le coffre d'une tour, n'importe laquelle ? */
	public static boolean climbed(ServerPlayer p) {
		return !p.getAttachedOrElse(OPENED, Set.of()).isEmpty();
	}

	/** Le coffre de la tour : chacun y trouve le sort de la ruine, une seule fois. */
	static void open(ServerPlayer p, Ruin ruin, Spell spell, ItemStack... more) {
		Set<String> done = p.getAttachedOrElse(OPENED, Set.of());
		BlockPos at = ruin.spot("coffre");
		if (done.contains(ruin.id())) {
			p.sendOverlayMessage(Component.translatable("message.arcanum.ruin.empty").withStyle(ChatFormatting.GRAY));
			return;
		}
		Set<String> now = new HashSet<>(done);
		now.add(ruin.id());
		p.setAttached(OPENED, Set.copyOf(now));
		Memories.learn(p, spell);
		p.getInventory().placeItemBackInInventory(ModItems.staff(spell), Prediction.SERVER_ONLY);
		for (ItemStack s : more) {
			p.getInventory().placeItemBackInInventory(s, Prediction.SERVER_ONLY);
		}
		p.level().playSound(null, at, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1, 0.8F);
		p.sendSystemMessage(Component.translatable("message.arcanum.ruin.rune", ModItems.staff(spell).getHoverName()).withStyle(ChatFormatting.GOLD));
	}

	/** Un petit objet qu'on regarde et qu'on contourne. */
	private static final class Memento extends Block {
		private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

		Memento(Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPE;
		}
	}
}
