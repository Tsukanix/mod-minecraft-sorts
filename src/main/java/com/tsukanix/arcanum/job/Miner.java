package com.tsukanix.arcanum.job;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Le mineur : la pioche. À gauche, creuser plus large ; à droite, l'écho qui montre les minerais. */
final class Miner {
	private static final float STONE_XP = 0.5F;
	private static final float ORE_XP = 5;
	private static final float WORLD_XP = 12;
	private static final int VEIN = 32;
	private static final int CHIME = 6;
	private static final int ECHO = 10;
	private static final int ECHO_BLOCKS = 24;
	private static final int ECHO_TICKS = 160;
	private static final double MORE_GEM = 0.25;
	private static final float WEAR = 0.7F;
	/** Un mot de moins de cette longueur ne dit pas quel minerai chercher (« ore », « raw »). */
	private static final int WORD = 4;

	/** Le dernier filon cassé par chaque mineur, que le Cœur du filon sait refermer. */
	private record Vein(ResourceKey<Level> world, Map<BlockPos, BlockState> blocks) {
	}

	private static final Map<UUID, Vein> LAST = new HashMap<>();
	private static final Map<UUID, Long> ECHO_READY = new HashMap<>();

	private Miner() {
	}

	static boolean ore(BlockState state) {
		return state.is(ConventionalBlockTags.ORES) || world(state) != null;
	}

	static @Nullable WorldOre world(BlockState state) {
		for (WorldOre o : WorldOre.values()) {
			if (state.is(o.ore())) {
				return o;
			}
		}
		return null;
	}

	private static boolean stone(BlockState state) {
		return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER) || state.is(ConventionalBlockTags.STONES)
			|| state.is(Blocks.END_STONE);
	}

	static void broken(ServerPlayer p, BlockPos pos, BlockState state, boolean placed, boolean first) {
		if (!placed) {
			WorldOre gem = world(state);
			Skills.award(p, Tree.MINER, gem != null ? WORLD_XP : ore(state) ? ORE_XP : stone(state) ? STONE_XP : 0);
			if (gem != null && Skills.has(p, Tree.MINER, Node.RIGHT3) && Jobs.chance(p, MORE_GEM)) {
				Jobs.drop(p, Vec3.atCenterOf(pos), new ItemStack(gem.gem()));
			}
		}
		if (Skills.has(p, Tree.MINER, Node.LEFT3)) {
			Jobs.hold(p, pos, true);
		}
		if (!first || p.isShiftKeyDown()) {
			return;
		}
		if (ore(state) && !placed && Skills.has(p, Tree.MINER, Node.TRUNK3)) {
			vein(p, pos, state);
		} else if (stone(state) && Skills.has(p, Tree.MINER, Node.LEFT1)) {
			List<BlockPos> wide = Jobs.wide(p, pos, Skills.has(p, Tree.MINER, Node.LEFT4) ? 2 : 1);
			if (Skills.has(p, Tree.MINER, Node.LEFT4)) {
				wide.add(pos.relative(Jobs.facing(p)));
			}
			wide.removeIf(b -> !stone(p.level().getBlockState(b)) || Placed.is(p.level(), b));
			Jobs.digAll(p, wide);
		}
	}

	private static void vein(ServerPlayer p, BlockPos start, BlockState state) {
		ServerLevel level = p.level();
		Map<BlockPos, BlockState> vein = new LinkedHashMap<>();
		vein.put(start, state);
		Deque<BlockPos> next = new ArrayDeque<>(List.of(start));
		Block kind = state.getBlock();
		String metal = metal(kind);
		while (!next.isEmpty() && vein.size() < VEIN) {
			for (BlockPos b : BlockPos.betweenClosed(next.peek().offset(-1, -1, -1), next.poll().offset(1, 1, 1))) {
				BlockState s = level.getBlockState(b);
				if (vein.size() < VEIN && ore(s) && metal(s.getBlock()).equals(metal) && !vein.containsKey(b) && !Placed.is(level, b)) {
					vein.put(b.immutable(), s);
					next.add(b.immutable());
				}
			}
		}
		List<BlockPos> more = new ArrayList<>(vein.keySet());
		more.remove(start);
		Jobs.digAll(p, more);
		LAST.put(p.getUUID(), new Vein(level.dimension(), vein));
	}

	/** Le nom du minerai sans sa pierre : le fer de la pierre et celui des ardoises sont le même filon. */
	private static String metal(Block ore) {
		return BuiltInRegistries.BLOCK.getKey(ore).getPath().replace("deepslate_", "");
	}

	/** Une fois par seconde, pioche en main : un tintement du côté du minerai le plus proche. */
	static void second(ServerPlayer p) {
		if (p.level().getGameTime() / 20 % 3 != 0 || !Skills.has(p, Tree.MINER, Node.TRUNK2)) {
			return;
		}
		around(p, CHIME, 1, s -> true).stream().findFirst().ifPresent(b -> {
			float near = 1 - (float) Math.sqrt(b.distToCenterSqr(p.position())) / (CHIME * 2);
			p.connection.send(new ClientboundSoundPacket(Holder.direct(SoundEvents.AMETHYST_BLOCK_CHIME), SoundSource.BLOCKS, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5,
				0.6F, 0.7F + Math.max(0, near) * 0.8F, p.getRandom().nextLong()));
		});
	}

	private static List<BlockPos> around(ServerPlayer p, int radius, int max, java.util.function.Predicate<BlockState> wanted) {
		BlockPos at = p.blockPosition();
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos b : BlockPos.betweenClosed(at.offset(-radius, -radius, -radius), at.offset(radius, radius, radius))) {
			BlockState s = p.level().getBlockState(b);
			if (!s.isAir() && ore(s) && wanted.test(s)) {
				out.add(b.immutable());
			}
		}
		out.sort(Comparator.comparingDouble(b -> b.distToCenterSqr(p.position())));
		return out.size() > max ? out.subList(0, max) : out;
	}

	static boolean power(ServerPlayer p) {
		if (p.isShiftKeyDown() && Skills.has(p, Tree.MINER, Node.SUMMIT)) {
			refill(p);
			return true;
		}
		if (!Skills.has(p, Tree.MINER, Node.RIGHT1)) {
			return false;
		}
		long now = p.level().getGameTime();
		if (Math.abs(ECHO_READY.getOrDefault(p.getUUID(), 0L) - now) <= ECHO_TICKS && ECHO_READY.getOrDefault(p.getUUID(), 0L) > now) {
			return true;
		}
		ECHO_READY.put(p.getUUID(), now + ECHO_TICKS);
		Jobs.sound(p, p.position(), "block.amethyst_block.resonate", 1.2F, 0.7F);
		ItemStack sample = p.getOffhandItem();
		boolean chosen = !sample.isEmpty() && Skills.has(p, Tree.MINER, Node.RIGHT2);
		List<BlockPos> found = around(p, ECHO, ECHO_BLOCKS, s -> !chosen || like(sample, s));
		Jobs.glow(p, found, b -> world(p.level().getBlockState(b)) != null ? 0xFFD34D : 0x9BE8FF);
		if (found.isEmpty()) {
			Jobs.say(p, Component.translatable("message.arcanum.job.echo.none").withStyle(ChatFormatting.GRAY));
		} else if (Skills.has(p, Tree.MINER, Node.RIGHT4)) {
			Set<String> worlds = found.stream().map(b -> world(p.level().getBlockState(b))).filter(o -> o != null).map(o -> o.world).collect(Collectors.toCollection(LinkedHashSet::new));
			if (!worlds.isEmpty()) {
				var names = Component.empty();
				worlds.forEach(w -> names.append(names.getSiblings().isEmpty() ? "" : ", ").append(Component.translatable("world.arcanum." + w)));
				Jobs.say(p, Component.translatable("message.arcanum.job.echo.world", names).withStyle(ChatFormatting.GOLD));
			}
		}
		return true;
	}

	/** Cet objet dans l'autre main désigne-t-il ce minerai ? Le minerai lui-même, sa matière brute, son lingot ou son morceau. */
	private static boolean like(ItemStack sample, BlockState state) {
		WorldOre gem = world(state);
		if (gem != null) {
			return sample.is(gem.gem()) || sample.is(gem.ore().asItem());
		}
		String metal = metal(state.getBlock());
		Set<String> words = new HashSet<>(List.of(BuiltInRegistries.ITEM.getKey(sample.getItem()).getPath().split("_")));
		return words.stream().anyMatch(w -> w.length() >= WORD && !w.equals("deepslate") && !w.equals("ingot") && !w.equals("nugget") && metal.contains(w));
	}

	private static void refill(ServerPlayer p) {
		Vein vein = LAST.get(p.getUUID());
		if (vein == null || vein.world != p.level().dimension()) {
			Jobs.say(p, Component.translatable("message.arcanum.job.vein.none").withStyle(ChatFormatting.GRAY));
			return;
		}
		if (!Jobs.today(p, "miner")) {
			return;
		}
		LAST.remove(p.getUUID());
		vein.blocks.forEach((pos, state) -> {
			if (p.level().isLoaded(pos) && p.level().getBlockState(pos).canBeReplaced() && p.level().mayInteract(p, pos)
					&& p.level().noCollision(new net.minecraft.world.phys.AABB(pos))) {
				p.level().setBlock(pos, state, Block.UPDATE_ALL);
			}
		});
		Jobs.sound(p, Vec3.atCenterOf(vein.blocks.keySet().iterator().next()), "block.amethyst_cluster.place", 1.5F, 0.6F);
	}

	static int wear(ServerPlayer p, int amount) {
		return Skills.has(p, Tree.MINER, Node.LEFT2) && p.getRandom().nextFloat() > WEAR ? Math.max(0, amount - 1) : amount;
	}
}
