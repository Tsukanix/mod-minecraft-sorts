package com.tsukanix.arcanum.ruin;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.infusion.Memories;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.Spells;

import io.netty.buffer.ByteBuf;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ce que toutes les ruines partagent : le Garde-sort ({@link SpellKeeper}), qui sert chaque joueur une fois, et les objets qu'on n'emporte pas. */
public final class Ruins {
	private static final StreamCodec<ByteBuf, Set<String>> SYNC = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.<ByteBuf, String>list()).map(Set::copyOf, List::copyOf);
	/** Les ruines dont ce joueur a pris la récompense. Son client le sait aussi : c'est lui qui dessine le Garde-sort plein ou vide. */
	private static final AttachmentType<Set<String>> OPENED = AttachmentRegistry.create(Arcanum.id("ruins_opened"),
		b -> b.persistent(Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf)).copyOnDeath().syncWith(SYNC.cast(), AttachmentSyncPredicate.targetOnly()));
	/** De quoi voir le Garde-sort : un joueur plus loin que cela ne le distingue pas. */
	private static final double SEEN = 96 * 96;
	/** Combien de minerais accompagnent le bâton : un par griffe du Garde-sort. */
	private static final int GEMS = 4;

	/** Ce qu'une ruine garde : le bâton de ce sort, et quatre minerais de son monde. */
	public record Gift(Spell spell, Item gem) {
	}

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
		SpellKeeper.init();
		Infestation.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 == 0) {
				replaceChests(server.overworld());
			}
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

	/** Les ruines créées avant le Garde-sort gardaient un coffre, que l'on croyait vide. */
	private static void replaceChests(ServerLevel level) {
		for (Ruin r : Ruin.values()) {
			if (r.exists()) {
				BlockPos at = r.spot("coffre");
				if (level.isLoaded(at) && level.players().stream().anyMatch(p -> p.blockPosition().distSqr(at) < SEEN)) {
					SpellKeeper.replaceChest(level, at, r);
				}
			}
		}
	}

	/** Le Garde-sort, le livre et l'objet de mémoire restent pour les suivants. */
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

	/** Ce joueur a-t-il pris la récompense d'une tour, n'importe laquelle ? */
	public static boolean climbed(ServerPlayer p) {
		return !p.getAttachedOrElse(OPENED, Set.of()).isEmpty();
	}

	/** Les ruines lui redonnent leur sort (commande d'essai). */
	public static void clear(ServerPlayer p) {
		p.removeAttached(OPENED);
	}

	/** Ce joueur a-t-il déjà pris ce que cette ruine garde ? Son propre client peut le demander aussi. */
	public static boolean taken(Player p, Ruin ruin) {
		return p.getAttachedOrElse(OPENED, Set.of()).contains(ruin.id());
	}

	/** Ce que garde cette ruine. */
	public static Gift gift(Ruin ruin) {
		return switch (ruin) {
			case FAUCONNIERS -> new Gift(Spells.FALCON_SHELL, WorldOre.FORGE_HEART.gem());
			case LAMES -> new Gift(Spells.BLADE_DOME, WorldOre.FEAST_AMBER.gem());
			case MACONS -> new Gift(Spells.STONE_COHORT, WorldOre.WATCHSTONE.gem());
			case PUISATIERS -> new Gift(Spells.VOID_MAW, WorldOre.SAPSTONE.gem());
			case CAVALIERS -> new Gift(Spells.THUNDER_DRAGON, WorldOre.PLUMESTONE.gem());
			case HORLOGERS -> new Gift(Spells.SLOW_HOUR, WorldOre.VIGIL_TEAR.gem());
			case ECLUSIERS -> new Gift(Spells.TIDAL_BORE, WorldOre.TIDE_PEARL.gem());
			case VIGIES -> new Gift(Spells.SUNPIERCER, WorldOre.NOON_GLASS.gem());
			case GEOMETRES -> new Gift(Spells.RIFT, WorldOre.GIANT_BONE.gem());
			case JUGES -> new Gift(Spells.SEALED_COURT, WorldOre.HARD_INK.gem());
			case CHORISTES -> new Gift(Spells.TEMPEST_ORGAN, WorldOre.CINDER_IRON.gem());
			case PORTEURS -> new Gift(Spells.ZENITH_COLUMN, Items.AMETHYST_SHARD);
		};
	}

	/** Le Garde-sort de la tour : chacun y prend le sort de la ruine, une seule fois. */
	static void open(ServerPlayer p, Ruin ruin) {
		if (taken(p, ruin)) {
			p.sendOverlayMessage(Component.translatable("message.arcanum.ruin.empty").withStyle(ChatFormatting.GRAY));
			return;
		}
		Set<String> now = new HashSet<>(p.getAttachedOrElse(OPENED, Set.of()));
		now.add(ruin.id());
		p.setAttached(OPENED, Set.copyOf(now));
		Gift gift = gift(ruin);
		Memories.learn(p, gift.spell());
		p.getInventory().placeItemBackInInventory(ModItems.staff(gift.spell()), Prediction.SERVER_ONLY);
		p.getInventory().placeItemBackInInventory(new ItemStack(gift.gem(), GEMS), Prediction.SERVER_ONLY);
		BlockPos at = ruin.spot("coffre");
		p.level().playSound(null, at, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1, 0.8F);
		p.level().sendParticles(SoftParticles.ENCHANT, at.getX() + 0.5, at.getY() + 1.4, at.getZ() + 0.5, 60, 0.3, 0.5, 0.3, 0.8);
		p.sendSystemMessage(Component.translatable("message.arcanum.ruin.rune", ModItems.staff(gift.spell()).getHoverName()).withStyle(ChatFormatting.GOLD));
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
