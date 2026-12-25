package com.tsukanix.arcanum.quest;

import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.ore.WorldOre;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * La dernière manche, dans l'arène de Liesse. On pose un Ambre de fête au centre ; les quatre cloches jouent un air, on le répète. Trois
 * notes, puis quatre, puis cinq. Une erreur le fait rejouer, sans rien perdre. À la fin, les gradins vides s'éclairent, rang par rang.
 */
public final class LastRound {
	static final int BELLS = 4;
	private static final int FIRST = 3;
	private static final int LAST = 5;
	/** Entre deux notes. */
	private static final int BEAT = 13;
	/** Sans une note pendant ce temps, l'arène oublie la partie. */
	private static final int PATIENCE = 20 * 40;
	private static final float[] PITCH = {0.7F, 0.94F, 1.19F, 1.41F};

	private static final List<Integer> TUNE = new ArrayList<>();
	private static final Deque<BlockPos> STANDS = new ArrayDeque<>();
	private static int size;
	/** Note que l'arène joue, ou -1 quand c'est à nous. */
	private static int playing;
	private static int heard;
	private static int clock;
	private static int applause;

	private LastRound() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || !Hautaccord.guards(level, hit.getBlockPos()) || player.isSpectator() || !(player instanceof ServerPlayer p)) {
				return InteractionResult.PASS;
			}
			return touch(p, (ServerLevel) level, hand, hit.getBlockPos());
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (size > 0 || applause > 0) {
				tick(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			forget();
			STANDS.clear();
			applause = 0;
		});
	}

	private static void forget() {
		size = 0;
		TUNE.clear();
	}

	private static InteractionResult touch(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		if (pos.equals(Hautaccord.spot("centre"))) {
			if (hand == InteractionHand.MAIN_HAND) {
				centre(p, level, pos);
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (size == 0) {
			return InteractionResult.PASS; // une cloche reste une cloche
		}
		for (int i = 0; i < BELLS; i++) {
			if (pos.equals(Hautaccord.spot("cloche_" + i))) {
				if (hand == InteractionHand.MAIN_HAND && playing < 0) {
					strike(p, level, i);
				}
				return InteractionResult.SUCCESS_SERVER;
			}
		}
		return InteractionResult.PASS;
	}

	private static void centre(ServerPlayer p, ServerLevel level, BlockPos pos) {
		if (Quests.current(p, QuestStep.Line.LIESSE) != QuestStep.LAST_ROUND) {
			say(p, Quests.passed(p, QuestStep.LAST_ROUND) ? "over" : "wait", ChatFormatting.GRAY);
			return;
		}
		if (size > 0) {
			if (playing < 0) {
				replay(); // on a le droit de réécouter
			}
			return;
		}
		if (!p.getMainHandItem().is(WorldOre.FEAST_AMBER.gem())) {
			say(p, "needs", ChatFormatting.GOLD);
			return;
		}
		start(level, pos);
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.round." + key).withStyle(color));
	}

	/** Une partie commence : un air neuf, et les gradins s'éteignent. */
	static void start(ServerLevel level, BlockPos pos) {
		forget();
		STANDS.clear();
		applause = 0;
		for (BlockPos s : stands()) {
			light(level, s, false);
		}
		for (int i = 0; i < LAST; i++) {
			int note = level.getRandom().nextInt(BELLS - 1);
			TUNE.add(i > 0 && note >= TUNE.get(i - 1) ? note + 1 : note); // jamais deux fois la même cloche de suite
		}
		size = FIRST;
		level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1, 1.4F);
		level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 20, 0.3, 0.2, 0.3, 0.1);
		replay();
	}

	private static void replay() {
		playing = 0;
		heard = 0;
		clock = -BEAT;
	}

	private static void tick(ServerLevel level) {
		if (applause > 0) {
			cheer(level);
		}
		if (size == 0) {
			return;
		}
		clock++;
		if (playing >= 0) {
			if (clock >= BEAT) {
				clock = 0;
				if (playing == size) {
					playing = -1;
				} else {
					ring(level, TUNE.get(playing++));
				}
			}
		} else if (clock > PATIENCE) {
			forget();
		}
	}

	private static void strike(ServerPlayer p, ServerLevel level, int bell) {
		clock = 0;
		ring(level, bell);
		if (TUNE.get(heard) != bell) {
			say(p, "wrong", ChatFormatting.RED);
			level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1, 0.5F);
			replay();
			clock = -BEAT * 2;
			return;
		}
		if (++heard < size) {
			return;
		}
		if (size < LAST) {
			size++;
			say(p, "more", ChatFormatting.GREEN);
			replay();
			clock = -BEAT * 2;
			return;
		}
		forget();
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) { // l'ambre brûle avec le dernier point, pas avant
			ItemStack s = p.getInventory().getItem(i);
			if (s.is(WorldOre.FEAST_AMBER.gem())) {
				s.consume(1, p);
				break;
			}
		}
		win(level);
		Quests.around(level, Vec3.atCenterOf(Hautaccord.spot("centre")), QuestStep.LAST_ROUND); // le dernier sonneur a peut-être déjà fini la sienne
	}

	/** Le dernier point est marqué : quelqu'un, là-haut, applaudit. */
	static void win(ServerLevel level) {
		STANDS.clear();
		STANDS.addAll(stands());
		applause = 200;
	}

	private static void cheer(ServerLevel level) {
		applause--;
		BlockPos c = Hautaccord.spot("centre");
		BlockPos lamp = applause % 2 == 0 ? STANDS.poll() : null;
		if (lamp != null && level.isLoaded(lamp)) {
			light(level, lamp, true);
			level.playSound(null, lamp, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.8F, 1.3F);
			level.sendParticles(ParticleTypes.NOTE, lamp.getX() + 0.5, lamp.getY() + 1.4, lamp.getZ() + 0.5, 1, 0, 0, 0, 1);
		}
		int hands = Math.min(4, Math.min(200 - applause, applause) / 12); // les applaudissements montent, puis retombent
		for (int i = 0; i < hands; i++) {
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			level.playSound(null, c.getX() + Math.cos(a) * 12, c.getY() + 4, c.getZ() + Math.sin(a) * 12, SoundEvents.BAMBOO_WOOD_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5F, 0.9F + level.getRandom().nextFloat() * 0.7F);
		}
		if (applause % 25 == 0 && applause > 40) {
			level.sendParticles(ParticleTypes.FIREWORK, c.getX() + 0.5, c.getY() + 14, c.getZ() + 0.5, 60, 5, 2, 5, 0.08);
		}
	}

	private static void ring(ServerLevel level, int bell) {
		BlockPos at = Hautaccord.spot("cloche_" + bell);
		if (level.getBlockState(at).getBlock() instanceof BellBlock b) {
			b.attemptToRing(level, at, Direction.NORTH);
		}
		level.playSound(null, at, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.6F, PITCH[bell]);
		level.sendParticles(ParticleTypes.WAX_ON, at.getX() + 0.5, at.getY() + 0.7, at.getZ() + 0.5, 14, 0.35, 0.35, 0.35, 0.2);
		level.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 1.2, at.getZ() + 0.5, 6, 0.1, 0.3, 0.1, 0.05);
	}

	private static void light(ServerLevel level, BlockPos pos, boolean on) {
		BlockState s = level.getBlockState(pos);
		if (s.hasProperty(BlockStateProperties.LIT)) {
			level.setBlock(pos, s.setValue(BlockStateProperties.LIT, on), Block.UPDATE_ALL);
		}
	}

	/** Les lampes des gradins, du premier rang au dernier. */
	static List<BlockPos> stands() {
		return Hautaccord.spots("gradin_").stream().sorted(Comparator.comparingInt(BlockPos::getY)).toList();
	}

	/** La cloche attendue, ou -1 pendant que l'arène joue. Pour les essais. */
	public static int expected() {
		return size == 0 || playing >= 0 ? -1 : TUNE.get(heard);
	}

	/** Une partie est-elle en cours ? */
	public static boolean on() {
		return size > 0;
	}
}
