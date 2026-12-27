package com.tsukanix.arcanum.quest;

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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le Mur des petits, rue de Murval. Une de ses sept niches bouchées sonne creux, jamais la même. On frappe, on écoute : plus c'est grave,
 * plus on est près. Une Veilleuse posée là, et les sept s'ouvrent l'une après l'autre, une bougie dans chacune.
 */
public final class SmallWall {
	static final int NICHES = 7;
	/** Entre deux bougies. */
	private static final int BEAT = 14;

	/** La niche creuse, ou -1 tant que personne n'a frappé. */
	private static int hollow = -1;
	/** Ticks depuis la première bougie, ou -1. */
	private static int lighting = -1;

	private SmallWall() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer p) || !Hautaccord.guards(level, hit.getBlockPos())) {
				return InteractionResult.PASS;
			}
			return touch(p, (ServerLevel) level, hand, hit.getBlockPos());
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (lighting >= 0) {
				light(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			hollow = -1;
			lighting = -1;
		});
	}

	private static BlockPos niche(int i) {
		return Hautaccord.spot("niche_" + i);
	}

	/** Ce bloc est-il sur la face du mur, à portée d'enfant ? */
	private static boolean face(BlockPos pos) {
		BlockPos a = niche(0);
		return pos.getX() == a.getX() && Math.abs(pos.getY() - a.getY()) <= 1 && pos.getZ() >= a.getZ() - 1 && pos.getZ() <= niche(NICHES - 1).getZ() + 1;
	}

	private static InteractionResult touch(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		if (!face(pos) || Quests.current(p, QuestStep.Line.MURVAL) != QuestStep.NICHE) {
			return InteractionResult.PASS;
		}
		if (hand == InteractionHand.MAIN_HAND && lighting < 0) {
			knock(p, level, pos);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	private static void knock(ServerPlayer p, ServerLevel level, BlockPos pos) {
		if (hollow < 0) {
			hollow = level.getRandom().nextInt(NICHES);
			for (int i = 0; i < NICHES; i++) { // quelqu'un d'autre a pu les ouvrir : le mur se referme pour celui-ci
				set(level, niche(i), Blocks.TUFF_BRICKS.defaultBlockState());
			}
		}
		int far = Math.abs(pos.getZ() - niche(hollow).getZ());
		boolean here = far == 0 && pos.getY() == niche(hollow).getY();
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS, 1.6F, here ? 0.5F : Math.min(2, 0.7F + far * 0.13F));
		level.playSound(null, pos, SoundEvents.SHIELD_BLOCK.value(), SoundSource.BLOCKS, 0.4F, here ? 0.5F : 1.5F);
		level.sendParticles(ParticleTypes.WHITE_ASH, pos.getX() - 0.1, pos.getY() + 0.5, pos.getZ() + 0.5, here ? 40 : 8, 0.05, 0.3, 0.3, 0);
		if (!here) {
			say(p, far <= 2 ? "near" : "full", ChatFormatting.GRAY);
		} else if (!p.getMainHandItem().is(WorldOre.WATCHSTONE.gem())) {
			say(p, "needs", ChatFormatting.GOLD);
		} else {
			p.getMainHandItem().consume(1, p);
			say(p, "lit", ChatFormatting.GOLD);
			lighting = 0;
			Quests.event(p, QuestStep.NICHE);
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.wall." + key).withStyle(color));
	}

	/** De la niche trouvée vers les deux bouts : une bougie de plus à chaque battement. */
	private static void light(ServerLevel level) {
		int t = lighting++;
		if (t % BEAT != 0) {
			return;
		}
		int step = t / BEAT;
		for (int i = 0; i < NICHES; i++) {
			if (Math.abs(i - hollow) == step) {
				BlockPos at = niche(i);
				set(level, at, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 1 + i % 3).setValue(CandleBlock.LIT, true));
				level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.6F, 0.7F + step * 0.12F);
				level.sendParticles(ParticleTypes.POOF, at.getX(), at.getY() + 0.5, at.getZ() + 0.5, 6, 0.1, 0.2, 0.2, 0.01);
				level.sendParticles(ParticleTypes.END_ROD, at.getX() - 0.2, at.getY() + 0.6, at.getZ() + 0.5, 5, 0.05, 0.2, 0.2, 0.02);
			}
		}
		if (step >= NICHES) {
			lighting = -1;
			hollow = -1; // elles restent allumées jusqu'au prochain qui cherche
		}
	}

	private static void set(ServerLevel level, BlockPos at, BlockState state) {
		if (level.isLoaded(at) && !level.getBlockState(at).equals(state)) {
			Hautaccord.work(() -> level.setBlock(at, state, Block.UPDATE_ALL));
		}
	}

	/** La niche creuse, ou -1. Pour les essais. */
	public static int hollow() {
		return hollow;
	}
}
