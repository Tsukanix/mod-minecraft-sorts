package com.tsukanix.arcanum.job;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.map.Markers;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Le terrassier : la pelle. À gauche, le chantier ; à droite, ce que la terre cache. */
final class Digger {
	private static final float XP = 0.6F;
	private static final double FIND = 0.012;
	private static final double RUIN_FACTOR = 3;
	private static final double RUNE_SHARD = 0.004;
	private static final double BURIED_MAP = 0.12;
	private static final int NEAR_RUIN = 48;
	private static final int LEVEL_RADIUS = 2;
	private static final int LEVEL_HEIGHT = 3;
	private static final int TRENCH = 8;
	private static final int REVEAL = 12;
	private static final int REVEAL_MAX = 24;
	private static final double REACH = 6;
	private static final double DOWN = -0.7;
	private static final Identifier SOFT = Arcanum.id("job_soft_ground");
	private static final Identifier PATH = Arcanum.id("job_path");
	private static final double PATH_SPEED = 0.2;

	/** Ce que la terre rend, du plus courant au plus rare. */
	private static final List<Item> FINDS = List.of(Items.CLAY_BALL, Items.FLINT, Items.BONE, Items.COAL, Items.IRON_NUGGET, Items.BRICK, Items.GOLD_NUGGET, Items.ARROW,
		Items.LAPIS_LAZULI, Items.NAME_TAG, Items.EMERALD, Items.DIAMOND);

	private Digger() {
	}

	private static boolean soil(BlockState s) {
		return s.is(BlockTags.MINEABLE_WITH_SHOVEL) && !s.hasBlockEntity();
	}

	static void broken(ServerPlayer p, BlockPos pos, BlockState state, boolean placed, boolean first) {
		if (!soil(state)) {
			return;
		}
		if (!placed) {
			Skills.award(p, Tree.DIGGER, XP);
			find(p, pos);
		}
		if (Skills.has(p, Tree.DIGGER, Node.LEFT3)) {
			Jobs.hold(p, pos, false);
		}
		if (first && !p.isShiftKeyDown() && Skills.has(p, Tree.DIGGER, Node.TRUNK3)) {
			List<BlockPos> wide = Jobs.wide(p, pos, 1);
			wide.removeIf(b -> !soil(p.level().getBlockState(b)) || Placed.is(p.level(), b));
			Jobs.digAll(p, wide);
		}
	}

	private static void find(ServerPlayer p, BlockPos pos) {
		if (!Skills.has(p, Tree.DIGGER, Node.RIGHT1)) {
			return;
		}
		double luck = Skills.has(p, Tree.DIGGER, Node.RIGHT2) && nearRuin(p.level(), pos) ? RUIN_FACTOR : 1;
		Vec3 at = Vec3.atCenterOf(pos);
		if (Skills.has(p, Tree.DIGGER, Node.RIGHT3) && Jobs.chance(p, RUNE_SHARD * luck)) {
			Jobs.drop(p, at, new ItemStack(Items.AMETHYST_SHARD));
		}
		if (!Jobs.chance(p, FIND * luck)) {
			return;
		}
		// Le plus petit de deux tirages : le rare reste rare.
		int i = Math.min(p.getRandom().nextInt(FINDS.size()), p.getRandom().nextInt(FINDS.size()));
		Jobs.drop(p, at, new ItemStack(FINDS.get(i)));
		Jobs.sound(p, at, "item.brush.brushing.generic", 1, 1.4F);
		if (Skills.has(p, Tree.DIGGER, Node.RIGHT4) && Jobs.chance(p, BURIED_MAP)) {
			Markers.hint(p, "message.arcanum.job.buried_map");
		}
	}

	private static boolean nearRuin(ServerLevel level, BlockPos pos) {
		if (level.dimension() != Level.OVERWORLD) {
			return false;
		}
		for (Ruin r : Ruin.values()) {
			double far = r.radius() + NEAR_RUIN;
			if (r.exists() && Math.abs(r.x() - pos.getX()) < far && Math.abs(r.z() - pos.getZ()) < far) {
				return true;
			}
		}
		return false;
	}

	/** Une fois par seconde, pour tous : retire aussi les avantages quand la pelle n'est plus en main. */
	static void second(ServerPlayer p, boolean shovel) {
		modify(p, Attributes.MOVEMENT_EFFICIENCY, SOFT, 1, AttributeModifier.Operation.ADD_VALUE, shovel && Skills.has(p, Tree.DIGGER, Node.TRUNK2));
		boolean path = p.level().getBlockState(p.getBlockPosBelowThatAffectsMyMovement()).is(Blocks.DIRT_PATH);
		modify(p, Attributes.MOVEMENT_SPEED, PATH, PATH_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, path && Skills.has(p, Tree.DIGGER, Node.LEFT4));
	}

	private static void modify(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, Identifier id, double amount,
			AttributeModifier.Operation how, boolean on) {
		var a = p.getAttribute(what);
		if (a == null || a.hasModifier(id) == on) {
			return;
		}
		if (on) {
			a.addOrUpdateTransientModifier(new AttributeModifier(id, amount, how));
		} else {
			a.removeModifier(id);
		}
	}

	/** Vers le sol : niveler. Devant soi : une tranchée. Accroupi : la mémoire du sol. */
	static boolean power(ServerPlayer p) {
		if (p.isShiftKeyDown() && Skills.has(p, Tree.DIGGER, Node.SUMMIT)) {
			reveal(p);
			return true;
		}
		if (!Skills.has(p, Tree.DIGGER, Node.LEFT1) || !(p.pick(REACH, 1, false) instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS
				|| p.getCooldowns().isOnCooldown(p.getMainHandItem())) {
			return false;
		}
		BlockPos at = hit.getBlockPos();
		List<BlockPos> dig = new ArrayList<>();
		if (p.getLookAngle().y > DOWN && Skills.has(p, Tree.DIGGER, Node.LEFT2)) {
			Direction front = p.getDirection();
			for (int i = 0; i < TRENCH; i++) {
				dig.add(at.relative(front, i));
				dig.add(at.relative(front, i).above());
			}
		} else {
			// La hauteur visée reste : tout ce qui dépasse autour s'en va.
			for (BlockPos b : BlockPos.betweenClosed(at.offset(-LEVEL_RADIUS, 1, -LEVEL_RADIUS), at.offset(LEVEL_RADIUS, LEVEL_HEIGHT, LEVEL_RADIUS))) {
				dig.add(b.immutable());
			}
			dig.sort(Comparator.comparingInt(b -> -b.getY()));
		}
		dig.removeIf(b -> !soil(p.level().getBlockState(b)) || Placed.is(p.level(), b));
		Jobs.digAll(p, dig);
		if (!dig.isEmpty()) {
			p.getCooldowns().addCooldown(p.getMainHandItem(), 20);
			Jobs.sound(p, Vec3.atCenterOf(at), "item.shovel.flatten", 1, 0.7F);
		}
		return true;
	}

	private static void reveal(ServerPlayer p) {
		if (!Jobs.today(p, "digger")) {
			return;
		}
		BlockPos at = p.blockPosition();
		List<BlockPos> found = new ArrayList<>();
		for (BlockPos b : BlockPos.betweenClosed(at.offset(-REVEAL, -REVEAL, -REVEAL), at.offset(REVEAL, 0, REVEAL))) {
			BlockState s = p.level().getBlockState(b);
			if (s.hasBlockEntity() && !s.is(BlockTags.SHULKER_BOXES) || s.is(Blocks.SUSPICIOUS_SAND) || s.is(Blocks.SUSPICIOUS_GRAVEL) || s.is(Blocks.AMETHYST_BLOCK)) {
				found.add(b.immutable());
			}
		}
		found.sort(Comparator.comparingDouble(b -> b.distSqr(at)));
		Jobs.glow(p, found.size() > REVEAL_MAX ? found.subList(0, REVEAL_MAX) : found, b -> 0xE8C07A);
		Jobs.sound(p, p.position(), "block.sculk_sensor.clicking", 1.3F, 0.6F);
		Jobs.say(p, Component.translatable("message.arcanum.job.ground", found.size()).withStyle(ChatFormatting.GOLD));
	}
}
