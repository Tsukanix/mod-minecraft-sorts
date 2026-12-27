package com.tsukanix.arcanum.job;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.spell.SpellWorldEdits;
import com.tsukanix.arcanum.spell.TempBlocks;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Le cœur des métiers : l'outil en main dit quel arbre progresse et ce qu'il sait faire. Accroupi, un outil casse toujours un seul bloc :
 * on garde la main légère pour bâtir. Tout ce qui se casse en plus passe par la façon normale du jeu, protections comprises.
 */
public final class Jobs {
	private static final Identifier SPEED = Arcanum.id("job_speed");
	private static final double SPEED_BONUS = 0.2;
	private static final int EVERY = 20;
	private static final int HOLD_TICKS = 160;
	private static final int GLOW_TICKS = 120;

	private record Later(long at, Runnable act) {
	}

	private static final List<Later> LATER = new ArrayList<>();
	private static long clock;
	/** Un geste casse plusieurs blocs : les blocs en plus ne déclenchent pas un autre geste. */
	private static boolean busy;

	private Jobs() {
	}

	/** Branche les six métiers. */
	public static void init() {
		Placed.init();
		Fisher.init();
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
			if (player instanceof ServerPlayer p && level instanceof ServerLevel) {
				broken(p, pos.immutable(), state);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			clock++;
			for (Later l : List.copyOf(LATER)) {
				if (l.at <= clock) {
					LATER.remove(l);
					l.act.run();
				}
			}
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if ((server.getTickCount() + p.getId()) % EVERY == 0) {
					second(p);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			LATER.forEach(l -> l.act.run()); // les lueurs ne restent pas dans le monde
			LATER.clear();
		});
	}

	private static void broken(ServerPlayer p, BlockPos pos, BlockState state) {
		boolean placed = Placed.remove(p.level(), pos);
		Tree job = Tree.ofTool(p.getMainHandItem());
		if (job == null || Mana.creative(p) || !Skills.active(p)) {
			return;
		}
		boolean first = !busy;
		busy = true;
		try {
			switch (job) {
				case MINER -> Miner.broken(p, pos, state, placed, first);
				case LUMBERJACK -> Lumberjack.broken(p, pos, state, placed, first);
				case DIGGER -> Digger.broken(p, pos, state, placed, first);
				case FARMER -> Farmer.broken(p, pos, state, first);
				default -> {
				}
			}
		} finally {
			busy = busy && !first;
		}
	}

	/** Une fois par seconde : ce que l'outil en main change sans rien faire. */
	private static void second(ServerPlayer p) {
		Tree job = p.isAlive() && Skills.active(p) ? Tree.ofTool(p.getMainHandItem()) : null;
		var speed = p.getAttribute(Attributes.BLOCK_BREAK_SPEED);
		if (speed != null) {
			boolean fast = (job == Tree.MINER || job == Tree.LUMBERJACK || job == Tree.DIGGER) && Skills.has(p, job, Node.TRUNK1);
			if (fast && !speed.hasModifier(SPEED)) {
				speed.addOrUpdateTransientModifier(new AttributeModifier(SPEED, SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			} else if (!fast) {
				speed.removeModifier(SPEED);
			}
		}
		Digger.second(p, job == Tree.DIGGER);
		if (job == null) {
			return;
		}
		switch (job) {
			case MINER -> Miner.second(p);
			case LUMBERJACK -> Lumberjack.second(p);
			case FARMER -> Farmer.second(p);
			case FISHER -> Fisher.second(p);
			default -> {
			}
		}
	}

	/** Touche d'attaque spéciale avec un outil : le pouvoir du métier. Vrai si le métier a répondu. */
	public static boolean power(ServerPlayer p) {
		if (!Skills.active(p) || Mana.creative(p) && Tree.ofTool(p.getMainHandItem()) == null) {
			return false;
		}
		if (Smith.masterpiece(p)) {
			return true;
		}
		Tree job = Tree.ofTool(p.getMainHandItem());
		return job != null && switch (job) {
			case MINER -> Miner.power(p);
			case LUMBERJACK -> Lumberjack.power(p);
			case DIGGER -> Digger.power(p);
			case FARMER -> Farmer.power(p);
			case FISHER -> Fisher.power(p);
			default -> false;
		};
	}

	/** Un pouvoir « une fois par jour » : vrai s'il peut servir, et il est alors compté. */
	static boolean today(ServerPlayer p, String power) {
		if (Skills.today(p, power)) {
			return true;
		}
		say(p, Component.translatable("message.arcanum.job.today").withStyle(ChatFormatting.GRAY));
		return false;
	}

	// ------------------------------------------------------------------ outils communs

	static void say(ServerPlayer p, Component text) {
		p.sendOverlayMessage(text);
	}

	static boolean chance(ServerPlayer p, double part) {
		return p.getRandom().nextDouble() < part;
	}

	/** Un son de Minecraft que tous entendent. */
	static void sound(ServerPlayer p, Vec3 at, String id, float volume, float pitch) {
		p.level().playSound(null, at.x, at.y, at.z, SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id)), SoundSource.PLAYERS, volume, pitch);
	}

	static void later(int ticks, Runnable act) {
		LATER.add(new Later(clock + ticks, act));
	}

	/** Casse un bloc de plus avec l'outil en main : usure, objets, protections et événements comme à la main. */
	static boolean dig(ServerPlayer p, BlockPos pos) {
		return !p.getMainHandItem().isEmpty() && !p.level().getBlockState(pos).hasBlockEntity() && p.level().mayInteract(p, pos) && p.gameMode.destroyBlock(pos);
	}

	/** Casse ces blocs, comme un seul geste. */
	static void digAll(ServerPlayer p, List<BlockPos> blocks) {
		boolean before = busy;
		busy = true;
		try {
			blocks.forEach(b -> dig(p, b));
		} finally {
			busy = before;
		}
	}

	/** Les huit blocs autour de celui-ci, sur le plan que le joueur regarde ; {@code depth} plans vers l'avant. */
	static List<BlockPos> wide(ServerPlayer p, BlockPos pos, int depth) {
		Direction front = facing(p);
		List<BlockPos> out = new ArrayList<>();
		for (int d = 0; d < depth; d++) {
			for (int a = -1; a <= 1; a++) {
				for (int b = -1; b <= 1; b++) {
					BlockPos at = switch (front.getAxis()) {
						case X -> pos.offset(0, a, b);
						case Y -> pos.offset(a, 0, b);
						case Z -> pos.offset(a, b, 0);
					};
					at = at.relative(front, d);
					if (!at.equals(pos)) {
						out.add(at);
					}
				}
			}
		}
		return out;
	}

	static Direction facing(ServerPlayer p) {
		return Direction.getApproximateNearest(p.getLookAngle());
	}

	/** Donne un objet au joueur ; ce qui n'entre pas tombe à ses pieds. */
	static void give(ServerPlayer p, ItemStack stack) {
		drop(p, p.position(), stack);
	}

	/** Laisse tomber un objet ici. */
	static void drop(ServerPlayer p, Vec3 at, ItemStack stack) {
		if (!stack.isEmpty()) {
			p.level().addFreshEntity(new ItemEntity(p.level(), at.x, at.y + 0.25, at.z, stack));
		}
	}

	/** Les objets qui viennent de tomber dans cette boîte se retrouvent ici. */
	static void gather(ServerPlayer p, AABB box, Vec3 to) {
		for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, box, e -> e.tickCount <= 1)) {
			e.setPos(to.x, to.y + 0.1, to.z);
			e.setDeltaMovement(Vec3.ZERO);
			e.needsSync = true;
		}
	}

	/** Fait briller ces blocs à travers les murs, un moment. */
	static void glow(ServerPlayer p, List<BlockPos> blocks, java.util.function.ToIntFunction<BlockPos> color) {
		FxScope fx = new FxScope(p.level(), p.getUUID());
		for (BlockPos b : blocks) {
			Vec3 foot = Vec3.atBottomCenterOf(b);
			fx.beam(p.level().getBlockState(b), foot.add(0, 0.02, 0), foot.add(0, 0.98, 0), 0.96F, color.applyAsInt(b));
		}
		later(GLOW_TICKS, fx::close);
	}

	/** Autour de ce trou, la lave et ce qui pourrait tomber restent en place un instant, derrière une vitre. */
	static void hold(ServerPlayer p, BlockPos pos, boolean fluids) {
		ServerLevel level = p.level();
		for (Direction d : Direction.values()) {
			BlockPos at = pos.relative(d);
			BlockState state = level.getBlockState(at);
			FluidState fluid = state.getFluidState();
			boolean lava = fluids && fluid.is(FluidTags.LAVA) && state.canBeReplaced();
			boolean falls = d == Direction.UP && state.getBlock() instanceof FallingBlock;
			if ((lava || falls) && !TempBlocks.holds(level, at) && SpellWorldEdits.of(p).canEdit(at)) {
				BlockState glass = Blocks.GLASS.defaultBlockState();
				if (level.setBlock(at, glass, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) {
					TempBlocks.track(level, at, glass, state, HOLD_TICKS);
				}
			}
		}
	}

	/** De combien cet outil s'use vraiment. */
	public static int wear(@Nullable ServerPlayer p, ItemStack stack, int amount) {
		return p != null && Tree.ofTool(stack) == Tree.MINER ? Miner.wear(p, amount) : amount;
	}
}
