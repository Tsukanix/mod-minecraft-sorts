package com.tsukanix.arcanum.job;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.map.Markers;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Le bûcheron : la hache, contre les arbres. À gauche, abattre ; à droite, entretenir la forêt. */
final class Lumberjack {
	private static final float LOG_XP = 2.5F;
	private static final int TREE = 64;
	private static final int GIANT = 256;
	private static final int BATCH = 64;
	private static final int FALL_TICKS = 26;
	private static final int FLYING = 24;
	private static final double MAX_LINE = 14;
	private static final float FALL_DAMAGE = 10;
	private static final double GROW_RADIUS = 8;
	private static final double FRUIT = 0.35;
	private static final double FOREIGN = 0.08;
	private static final int REPLANT_TICKS = 30;
	private static final double REACH = 5;

	/** Bois qui ne pousse pas ici : il vient d'ailleurs. */
	private static final List<Item> ELSEWHERE = List.of(Items.CRIMSON_STEM, Items.WARPED_STEM, Items.CHERRY_LOG, Items.PALE_OAK_LOG, Items.MANGROVE_LOG);
	/** Les arbres dont la pousse ne porte pas le nom du bois. */
	private static final Map<String, String> SAPLINGS = Map.of("mangrove", "mangrove_propagule");

	private Lumberjack() {
	}

	static void broken(ServerPlayer p, BlockPos pos, BlockState state, boolean placed, boolean first) {
		if (!state.is(BlockTags.LOGS)) {
			return;
		}
		if (!placed) {
			Skills.award(p, Tree.LUMBERJACK, LOG_XP);
		}
		if (!first || p.isShiftKeyDown()) {
			return;
		}
		if (!placed && Skills.has(p, Tree.LUMBERJACK, Node.TRUNK3)) {
			fell(p, pos, state);
		} else if (Skills.has(p, Tree.LUMBERJACK, Node.TRUNK2)) {
			Vec3 feet = p.position();
			Jobs.later(1, () -> Jobs.gather(p, new AABB(pos).inflate(1), feet));
		}
	}

	private static void fell(ServerPlayer p, BlockPos start, BlockState state) {
		ServerLevel level = p.level();
		int max = Skills.has(p, Tree.LUMBERJACK, Node.LEFT3) ? GIANT : TREE;
		List<BlockPos> logs = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>(Set.of(start));
		Deque<BlockPos> next = new ArrayDeque<>(List.of(start));
		boolean leaves = false;
		while (!next.isEmpty() && logs.size() < max) {
			BlockPos at = next.poll();
			for (BlockPos b : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 1, 1))) {
				BlockState s = level.getBlockState(b);
				leaves |= s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT) || s.is(BlockTags.WART_BLOCKS);
				if (logs.size() < max && s.is(state.getBlock()) && seen.add(b.immutable())) {
					if (Placed.is(level, b)) {
						return; // une maison touche l'arbre : on ne prend qu'une bûche à la fois
					}
					logs.add(b.immutable());
					next.add(b.immutable());
				}
			}
		}
		if (!leaves) {
			return; // des bûches sans feuilles ne sont pas un arbre
		}
		int top = logs.stream().mapToInt(BlockPos::getY).max().orElse(start.getY()) - start.getY() + 1;
		Vec3 look = p.getLookAngle().multiply(1, 0, 1);
		boolean chooses = Skills.has(p, Tree.LUMBERJACK, Node.LEFT1);
		Vec3 dir = look.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : look.normalize();
		Vec3 base = Vec3.atBottomCenterOf(start);
		Vec3 land = chooses ? base.add(dir.scale(Math.min(3, top / 2.0))) : p.position();
		show(p, logs, state, base, dir);
		Jobs.sound(p, base, "block.wood.break", 1.4F, 0.5F);
		for (int i = 0; i < logs.size(); i += BATCH) {
			List<BlockPos> some = List.copyOf(logs.subList(i, Math.min(logs.size(), i + BATCH)));
			Runnable cut = () -> {
				if (p.level() == level && p.isAlive() && Tree.ofTool(p.getMainHandItem()) == Tree.LUMBERJACK) {
					Jobs.digAll(p, some);
					AABB box = new AABB(start);
					for (BlockPos b : some) {
						box = box.minmax(new AABB(b));
					}
					Jobs.gather(p, box.inflate(1), land);
				}
			};
			if (i == 0) {
				cut.run();
			} else {
				Jobs.later(i / BATCH, cut);
			}
		}
		Jobs.later(1, () -> Jobs.gather(p, new AABB(start).inflate(1), land));
		if (Skills.has(p, Tree.LUMBERJACK, Node.LEFT2)) {
			Jobs.later(FALL_TICKS / 2, () -> crush(p, level, base, dir, Math.min(MAX_LINE, top)));
		}
		extras(p, state, land, start);
	}

	/** Les bûches volent du côté de la chute : seulement un dessin. */
	private static void show(ServerPlayer p, List<BlockPos> logs, BlockState state, Vec3 base, Vec3 dir) {
		FxScope fx = new FxScope(p.level(), p.getUUID());
		int step = Math.max(1, logs.size() / FLYING);
		for (int i = 0; i < logs.size(); i += step) {
			Vec3 at = Vec3.atCenterOf(logs.get(i));
			double high = at.y - base.y;
			fx.debrisTo(state, at, base.add(dir.scale(high + 0.5)).add(at.subtract(base).multiply(0.4, 0, 0.4)).add(0, 0.3, 0), FALL_TICKS, 0.95F);
		}
		Jobs.later(FALL_TICKS + 4, fx::close);
	}

	private static void crush(ServerPlayer p, ServerLevel level, Vec3 base, Vec3 dir, double length) {
		Vec3 end = base.add(dir.scale(length));
		Jobs.sound(p, end, "entity.generic.big_fall", 1.2F, 0.6F);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(base, end).inflate(1.5, 2, 1.5), e -> e instanceof Enemy && e.isAlive())) {
			double along = Math.clamp(e.position().subtract(base).dot(dir), 0, length);
			if (e.position().distanceTo(base.add(dir.scale(along)).with(net.minecraft.core.Direction.Axis.Y, e.getY())) < 1.6) {
				e.hurtServer(level, level.damageSources().playerAttack(p), FALL_DAMAGE);
			}
		}
	}

	private static void extras(ServerPlayer p, BlockState log, Vec3 at, BlockPos stump) {
		Item sapling = sapling(log.getBlock());
		if (Skills.has(p, Tree.LUMBERJACK, Node.RIGHT1) && Block.byItem(sapling) instanceof SaplingBlock young) {
			Jobs.later(REPLANT_TICKS, () -> {
				ServerLevel level = p.level();
				BlockState s = young.defaultBlockState();
				if (level.isLoaded(stump) && level.getBlockState(stump).isAir() && s.canSurvive(level, stump) && level.mayInteract(p, stump)) {
					level.setBlock(stump, s, Block.UPDATE_ALL);
				}
			});
		}
		if (Skills.has(p, Tree.LUMBERJACK, Node.RIGHT3) && Jobs.chance(p, FRUIT)) {
			Jobs.drop(p, at, new ItemStack(Items.APPLE, 1 + p.getRandom().nextInt(2)));
			if (sapling != Items.AIR) {
				Jobs.drop(p, at, new ItemStack(sapling));
			}
		}
		if (Skills.has(p, Tree.LUMBERJACK, Node.RIGHT4) && Jobs.chance(p, FOREIGN)) {
			Jobs.drop(p, at, new ItemStack(ELSEWHERE.get(p.getRandom().nextInt(ELSEWHERE.size())), 2));
		}
	}

	/** La pousse de ce bois, ou de l'air. */
	private static Item sapling(Block log) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(log);
		String wood = id.getPath().replace("stripped_", "").replace("_log", "").replace("_wood", "");
		return BuiltInRegistries.ITEM.getValue(id.withPath(SAPLINGS.getOrDefault(wood, wood + "_sapling")));
	}

	/** Hache en main, les jeunes arbres d'à côté poussent plus vite. */
	static void second(ServerPlayer p) {
		if (!Skills.has(p, Tree.LUMBERJACK, Node.RIGHT2)) {
			return;
		}
		ServerLevel level = p.level();
		int r = (int) GROW_RADIUS;
		BlockPos at = p.blockPosition();
		for (BlockPos b : BlockPos.betweenClosed(at.offset(-r, -2, -r), at.offset(r, 2, r))) {
			BlockState s = level.getBlockState(b);
			if (s.is(BlockTags.SAPLINGS) && Jobs.chance(p, 0.2)) {
				s.randomTick(level, b.immutable(), level.getRandom());
			}
		}
	}

	/** Accroupi, une pousse de chêne dans l'autre main, face à la terre : le vieux chêne. */
	static boolean power(ServerPlayer p) {
		if (!p.isShiftKeyDown() || !p.getOffhandItem().is(Items.OAK_SAPLING) || !Skills.has(p, Tree.LUMBERJACK, Node.SUMMIT)
				|| !(p.pick(REACH, 1, false) instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) {
			return false;
		}
		ServerLevel level = p.level();
		BlockPos at = hit.getBlockPos().above();
		var oak = level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(TreeFeatures.FANCY_OAK_BEES_005);
		if (!level.getBlockState(at).canBeReplaced() || !level.mayInteract(p, at) || com.tsukanix.arcanum.city.Hautaccord.guards(level, at)) {
			Jobs.say(p, Component.translatable("message.arcanum.job.oak.no"));
			return true;
		}
		if (!Jobs.today(p, "lumberjack")) {
			return true;
		}
		if (oak.value().place(level, level.getChunkSource().getGenerator(), level.getRandom(), at)) {
			p.getOffhandItem().consume(1, p);
			Markers.add(p, Markers.Kind.OAK, Component.translatable("marker.arcanum.oak"), at);
			Jobs.sound(p, Vec3.atCenterOf(at), "block.azalea.place", 1.5F, 0.6F);
		} else {
			Jobs.say(p, Component.translatable("message.arcanum.job.oak.no"));
		}
		return true;
	}
}
