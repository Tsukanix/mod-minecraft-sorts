package com.tsukanix.arcanum.quest;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;

import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.ore.WorldOre;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Le foyer froid de Braséane : une maison où personne n'habite plus. Quand on y pose un Cœur de forge, les fenêtres de tout le quartier
 * s'éclairent une par une, de la plus proche à la plus lointaine.
 */
public final class ColdHearth {
	/** Lampes et fenêtres allumées à chaque tick : une façade entière prend moins d'une demi-seconde. */
	private static final int PACE = 2;
	/** Une fenêtre sans personne derrière, et la même quand la pièce est chaude. */
	private static final Block DARK = Blocks.STAINED_GLASS.gray();
	private static final Block BRIGHT = Blocks.OCHRE_FROGLIGHT;
	private static final Deque<BlockPos> WAITING = new ArrayDeque<>();

	private ColdHearth() {
	}

	/** Branche le foyer et la suite des lampes. */
	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || !Hautaccord.guards(level, hit.getBlockPos()) || !hit.getBlockPos().equals(Hautaccord.spot("foyer")) || player.isSpectator()) {
				return InteractionResult.PASS;
			}
			if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer p) {
				touch(p, (ServerLevel) level, hit.getBlockPos());
			}
			return InteractionResult.SUCCESS_SERVER; // ni briquet, ni eau, ni saucisse : ce feu-là attend autre chose
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (int i = 0; i < PACE && !WAITING.isEmpty(); i++) {
				BlockPos lamp = WAITING.poll();
				ServerLevel level = server.overworld();
				if (level.isLoaded(lamp) && light(level, lamp, true)) {
					level.playSound(null, lamp, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 1.6F, 0.8F + 0.5F * WAITING.size() / Math.max(1, Hautaccord.lamps().size()));
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
	}

	private static void touch(ServerPlayer p, ServerLevel level, BlockPos hearth) {
		ItemStack held = p.getMainHandItem();
		if (Quests.current(p, QuestStep.Line.BRASEANE) != QuestStep.HEARTH) {
			p.sendOverlayMessage(Component.translatable(Quests.passed(p, QuestStep.HEARTH) ? "message.arcanum.hearth.warm" : "message.arcanum.hearth.cold").withStyle(ChatFormatting.GRAY));
			return;
		}
		if (!held.is(WorldOre.FORGE_HEART.gem())) {
			p.sendOverlayMessage(Component.translatable("message.arcanum.hearth.needs").withStyle(ChatFormatting.GOLD));
			return;
		}
		held.consume(1, p);
		kindle(level, hearth);
		Quests.event(p, QuestStep.HEARTH);
	}

	/** Le feu reprend, et la rue répond. */
	public static void kindle(ServerLevel level, BlockPos hearth) {
		light(level, hearth, true);
		level.playSound(null, hearth, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1, 0.7F);
		level.sendParticles(ParticleTypes.LAVA, hearth.getX() + 0.5, hearth.getY() + 0.5, hearth.getZ() + 0.5, 24, 0.3, 0.2, 0.3, 0);
		level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, hearth.getX() + 0.5, hearth.getY() + 1, hearth.getZ() + 0.5, 6, 0.1, 0.1, 0.1, 0.02);
		WAITING.clear();
		Hautaccord.lamps().stream().sorted(Comparator.comparingDouble(l -> l.distSqr(hearth))).forEach(l -> {
			if (level.isLoaded(l)) {
				light(level, l, false); // à plusieurs, chacun a droit à son moment
			}
			WAITING.add(l);
		});
	}

	/** Reste-t-il des lampes à allumer ? */
	public static boolean busy() {
		return !WAITING.isEmpty();
	}

	/** Allume ou éteint une lampe, un feu ou une fenêtre. Rend vrai pour une lampe : une par façade, c'est elle qu'on entend. */
	private static boolean light(Level level, BlockPos pos, boolean on) {
		BlockState s = level.getBlockState(pos);
		if (s.hasProperty(BlockStateProperties.LIT)) {
			level.setBlock(pos, s.setValue(BlockStateProperties.LIT, on), Block.UPDATE_ALL);
			return true;
		}
		if (s.is(on ? DARK : BRIGHT)) {
			Hautaccord.work(() -> level.setBlock(pos, (on ? BRIGHT : DARK).defaultBlockState(), Block.UPDATE_ALL));
		}
		return false;
	}
}
