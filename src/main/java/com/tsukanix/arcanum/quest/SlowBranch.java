package com.tsukanix.arcanum.quest;

import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.creature.WorldCreature;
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
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * L'arbre de la cour de Haute-Sève. On lui donne une Sève-pierre, puis on se tient sur la mousse sans bouger : une branche s'avance au-dessus
 * de la tête jusqu'à la maison d'en face, et l'on peut marcher dessus. Qui bouge la fait hésiter, qui court ou frappe la fait reculer.
 */
public final class SlowBranch {
	public static final int BRANCHES = 3;
	/** Ticks entre deux regards de l'arbre. */
	private static final int EVERY = 4;
	/** Regards immobiles pour un bloc de plus. */
	private static final int PATIENCE = 4;
	/** Une branche part de cette distance du milieu du tronc. */
	private static final int TRUNK = 2;
	/** On est « sous » la branche à cette distance du rond de mousse. */
	private static final double MOSS = 2;

	/** L'arbre a-t-il reçu sa pierre ? */
	private static boolean asked;
	private static final int[] GROWN = new int[BRANCHES];
	private static final int[] CALM = new int[BRANCHES];
	/** Où était chacun au dernier regard. */
	private static final Map<UUID, Vec3> SEEN = new HashMap<>();

	private SlowBranch() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer p) || !Hautaccord.guards(level, hit.getBlockPos())) {
				return InteractionResult.PASS;
			}
			return touch(p, (ServerLevel) level, hand, hit.getBlockPos());
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (asked && server.getTickCount() % EVERY == 0) {
				look(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> forget());
	}

	private static void forget() {
		asked = false;
		SEEN.clear();
		for (int i = 0; i < BRANCHES; i++) {
			GROWN[i] = CALM[i] = 0;
		}
	}

	private static BlockPos tree() {
		return Hautaccord.spot("arbre");
	}

	private static BlockPos door(int i) {
		return Hautaccord.spot("branche_" + i);
	}

	/** Le chemin d'une branche, du tronc à la porte du haut. */
	public static List<BlockPos> path(BlockPos tree, BlockPos door) {
		double dx = door.getX() - tree.getX();
		double dz = door.getZ() - tree.getZ();
		double far = Math.sqrt(dx * dx + dz * dz);
		List<BlockPos> all = new ArrayList<>();
		for (double r = TRUNK; r <= far; r += 0.5) {
			BlockPos at = new BlockPos((int) Math.round(tree.getX() + dx / far * r), door.getY(), (int) Math.round(tree.getZ() + dz / far * r));
			if (all.isEmpty() || !all.getLast().equals(at)) {
				all.add(at);
			}
		}
		return all;
	}

	/** Le rond de mousse sous une branche : la case des pieds. */
	public static BlockPos under(BlockPos tree, BlockPos door) {
		double dx = door.getX() - tree.getX();
		double dz = door.getZ() - tree.getZ();
		double far = Math.sqrt(dx * dx + dz * dz);
		return new BlockPos((int) Math.round(tree.getX() + dx / far * 5.5), tree.getY(), (int) Math.round(tree.getZ() + dz / far * 5.5));
	}

	private static InteractionResult touch(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		BlockPos tree = tree();
		int dy = pos.getY() - tree.getY();
		if (Quests.current(p, QuestStep.Line.SEVE) != QuestStep.BRANCH || dy < 0 || dy > 4 || Math.hypot(pos.getX() - tree.getX(), pos.getZ() - tree.getZ()) > 4) {
			return InteractionResult.PASS;
		}
		if (hand != InteractionHand.MAIN_HAND || asked) {
			return InteractionResult.SUCCESS_SERVER;
		}
		if (!p.getMainHandItem().is(WorldOre.SAPSTONE.gem())) {
			say(p, "asks.needs", ChatFormatting.GOLD);
			return InteractionResult.SUCCESS_SERVER;
		}
		p.getMainHandItem().consume(1, p);
		for (int i = 0; i < BRANCHES; i++) { // quelqu'un d'autre l'a déjà fait : l'arbre recommence pour celui-ci
			for (BlockPos at : path(tree, door(i))) {
				cell(level, at, i, false);
			}
			GROWN[i] = CALM[i] = 0;
		}
		asked = true;
		say(p, "asks", ChatFormatting.GREEN);
		level.playSound(null, tree, WorldCreature.block(SoundEvents.ROOTED_DIRT.breakSound()), SoundSource.BLOCKS, 2, 0.5F);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, tree.getX() + 0.5, tree.getY() + 3, tree.getZ() + 0.5, 40, 1.5, 2, 1.5, 0);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static void look(ServerLevel level) {
		BlockPos tree = tree();
		if (!level.isLoaded(tree)) {
			return;
		}
		Map<UUID, Vec3> now = new HashMap<>();
		boolean fright = false;
		ServerPlayer[] patient = new ServerPlayer[BRANCHES];
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || p.distanceToSqr(Vec3.atCenterOf(tree)) > 18 * 18 || Quests.current(p, QuestStep.Line.SEVE) != QuestStep.BRANCH) {
				continue;
			}
			now.put(p.getUUID(), p.position());
			Vec3 was = SEEN.get(p.getUUID());
			boolean still = was != null && was.distanceToSqr(p.position()) < 1.0E-3;
			fright |= p.isSprinting() || p.isSwinging() || p.isUsingItem();
			for (int i = 0; i < BRANCHES; i++) {
				if (still && p.position().distanceTo(Vec3.atBottomCenterOf(under(tree, door(i)))) < MOSS) {
					patient[i] = p;
				}
			}
		}
		SEEN.clear();
		SEEN.putAll(now);
		int whole = 0;
		for (int i = 0; i < BRANCHES; i++) {
			List<BlockPos> path = path(tree, door(i));
			if (GROWN[i] >= path.size()) {
				whole++;
				continue;
			}
			if (fright && GROWN[i] > 0) {
				cell(level, path.get(--GROWN[i]), i, false);
				CALM[i] = 0;
				near(level, "back", ChatFormatting.GRAY);
			} else if (patient[i] != null && !fright) {
				if (++CALM[i] >= PATIENCE) {
					CALM[i] = 0;
					cell(level, path.get(GROWN[i]++), i, true);
					say(patient[i], GROWN[i] == path.size() ? "done" : "still", ChatFormatting.GREEN);
					whole += GROWN[i] == path.size() ? 1 : 0;
				}
			}
		}
		if (whole == BRANCHES) {
			bloom(level);
		}
	}

	/** Un bloc de branche, et les feuilles qui viennent avec. Rien d'autre que de l'air n'est jamais remplacé. */
	private static void cell(ServerLevel level, BlockPos at, int branch, boolean grow) {
		BlockState leaf = (branch % 2 == 0 ? Blocks.OAK_LEAVES : Blocks.AZALEA_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		Hautaccord.work(() -> {
			put(level, at, Blocks.OAK_WOOD.defaultBlockState(), grow);
			BlockPos tree = tree();
			boolean alongX = Math.abs(at.getX() - tree.getX()) > Math.abs(at.getZ() - tree.getZ());
			put(level, alongX ? at.north() : at.east(), leaf, grow);
			put(level, alongX ? at.south() : at.west(), leaf, grow);
			if ((at.getX() * 7 + at.getZ() * 3 & 3) == 0) {
				put(level, at.below(), leaf, grow);
			}
		});
		level.playSound(null, at, WorldCreature.block(grow ? SoundEvents.VINE.placeSound() : SoundEvents.VINE.breakSound()), SoundSource.BLOCKS, 1, grow ? 0.8F : 1.4F);
		level.sendParticles(grow ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 5, 0.5, 0.3, 0.5, 0.01);
	}

	private static void put(ServerLevel level, BlockPos at, BlockState state, boolean grow) {
		BlockState is = level.getBlockState(at);
		if (grow ? is.isAir() : is.is(state.getBlock()) || is.is(Blocks.FLOWERING_AZALEA_LEAVES)) {
			level.setBlock(at, grow ? state : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	/** Les trois tiennent : tout fleurit d'un coup, et les pétales tombent sur qui est resté. */
	private static void bloom(ServerLevel level) {
		asked = false;
		BlockPos tree = tree();
		BlockState flower = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		Hautaccord.work(() -> {
			for (int i = 0; i < BRANCHES; i++) {
				for (BlockPos at : path(tree, door(i))) {
					for (BlockPos b : List.of(at.north(), at.south(), at.east(), at.west(), at.below())) {
						if (level.getBlockState(b).getBlock() instanceof LeavesBlock) {
							level.setBlock(b, flower, Block.UPDATE_ALL);
						}
					}
				}
			}
		});
		for (int i = 0; i < BRANCHES; i++) {
			BlockPos u = under(tree, door(i));
			level.sendParticles(ParticleTypes.CHERRY_LEAVES, u.getX() + 0.5, u.getY() + 4, u.getZ() + 0.5, 60, 2.5, 0.5, 2.5, 0);
		}
		level.playSound(null, tree, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2, 0.8F);
		level.playSound(null, tree, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6F, 0.6F);
		near(level, "bloom", ChatFormatting.LIGHT_PURPLE);
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (p.distanceToSqr(Vec3.atCenterOf(tree)) < 18 * 18) {
				Quests.event(p, QuestStep.BRANCH);
			}
		}
	}

	private static void near(ServerLevel level, String key, ChatFormatting color) {
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(Vec3.atCenterOf(tree())) < 18 * 18) {
				say(p, key, color);
			}
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.tree." + key).withStyle(color));
	}

	/** Blocs déjà poussés de cette branche. Pour les essais. */
	public static int grown(int branch) {
		return GROWN[branch];
	}
}
