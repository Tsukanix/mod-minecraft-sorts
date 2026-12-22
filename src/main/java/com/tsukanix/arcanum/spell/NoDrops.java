package com.tsukanix.arcanum.spell;

import java.util.Map;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.ticks.BlackholeTickAccess;
import net.minecraft.world.ticks.LevelTickAccess;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;

/**
 * Le Soleil volé ne laisse rien par terre (demande de Tommy-Jean) : ni objets, ni orbes d'expérience, ni blocs qui tombent.
 * Rien n'est ramassé après coup : les objets ne sont jamais créés.
 *
 * <ul>
 * <li><b>Créatures</b> : celles que l'onde frappe sont marquées ({@link #strike}). Si elles meurent du coup, ou ensuite du
 * feu ou de la chute, elles ne laissent rien. Tuées par un joueur ou un monstre entre-temps, elles laissent leur butin
 * normal. Les joueurs gardent toujours leur butin de mort. Lu par LivingEntityMixin et EntityMixin.</li>
 * <li><b>Blocs</b> : ce qui ne tient plus (torche sans mur, moitié de porte ou de lit, rail, panneau, sable suspendu…) est
 * retiré tout de suite, sans objet ({@link #settle}), au lieu d'attendre une mise à jour qui le ferait tomber.</li>
 * </ul>
 */
public final class NoDrops {
	/** Une créature frappée reste marquée ce temps-là : le feu de l'onde dure 200 ticks. */
	static final int MARK_TICKS = 300;

	private static final Map<Entity, Long> MARKED = new WeakHashMap<>();
	private static @Nullable Entity striking;

	private NoDrops() {
	}

	/** Frappe cette créature : si elle en meurt, elle ne laisse rien (sauf un joueur). */
	public static void strike(LivingEntity target, Runnable blow) {
		if (target instanceof Player) {
			blow.run();
			return;
		}
		MARKED.put(target, target.level().getGameTime() + MARK_TICKS);
		Entity before = striking;
		striking = target;
		try {
			blow.run();
		} finally {
			striking = before;
		}
	}

	/** Cette mort est-elle celle du Soleil volé ? Sinon la créature n'est plus marquée : son butin est normal. */
	public static boolean silencesDeath(LivingEntity dead, DamageSource source) {
		if (!marked(dead)) {
			return false;
		}
		if (striking == dead || source.getEntity() == null) {
			return true;
		}
		MARKED.remove(dead);
		return false;
	}

	/** Un objet que cette entité allait laisser (laisse, selle…) : à taire si l'onde l'a tuée. */
	public static boolean silencesItem(Entity entity) {
		return !MARKED.isEmpty() && marked(entity) && (striking == entity || !entity.isAlive());
	}

	private static boolean marked(Entity entity) {
		Long until = MARKED.get(entity);
		return until != null && entity.level().getGameTime() <= until;
	}

	// ------------------------------------------------------------------ blocs

	/** Interroge les blocs sans rien programmer dans le monde. */
	private static final ScheduledTickAccess NO_TICKS = new ScheduledTickAccess() {
		@Override
		public <T> ScheduledTick<T> createTick(BlockPos pos, T type, int delay, TickPriority priority) {
			return new ScheduledTick<>(type, pos, delay, priority, 0L);
		}

		@Override
		public <T> ScheduledTick<T> createTick(BlockPos pos, T type, int delay) {
			return new ScheduledTick<>(type, pos, delay, 0L);
		}

		@Override
		public LevelTickAccess<Block> getBlockTicks() {
			return BlackholeTickAccess.emptyLevelList();
		}

		@Override
		public LevelTickAccess<Fluid> getFluidTicks() {
			return BlackholeTickAccess.emptyLevelList();
		}
	};

	/** Ce bloc peut-il tomber ou se détacher un jour ? (les blocs pleins ordinaires : jamais ; tri rapide) */
	static boolean fragile(BlockState s) {
		return !s.isAir() && (!s.isSolidRender() || falls(s));
	}

	private static boolean falls(BlockState s) {
		return s.getBlock() instanceof FallingBlock || s.getBlock() instanceof BrushableBlock;
	}

	/**
	 * Retire sans objet, parmi ces positions, les blocs qui ne tiennent plus, puis ceux qui tenaient à eux. Vide la file.
	 * Retourne le nombre de blocs retirés.
	 */
	static int settle(ServerLevel level, LongArrayFIFOQueue queue) {
		int removed = 0;
		BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
		while (!queue.isEmpty()) {
			BlockPos pos = BlockPos.of(queue.dequeueLong());
			if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
				continue;
			}
			BlockState s = level.getBlockState(pos);
			if (!fragile(s) || !doomed(level, pos, s, near) || Wards.protects(level, pos)) {
				continue;
			}
			// Bloc noyé : l'eau reste.
			if (level.setBlock(pos, s.getFluidState().createLegacyBlock(), BulkEdits.FLAGS)) {
				removed++;
				for (Direction d : Direction.values()) {
					queue.enqueue(near.setWithOffset(pos, d).asLong());
				}
			}
		}
		return removed;
	}

	private static boolean doomed(ServerLevel level, BlockPos pos, BlockState s, BlockPos.MutableBlockPos near) {
		if (falls(s)) {
			near.setWithOffset(pos, Direction.DOWN);
			return level.isInWorldBounds(near) && FallingBlock.isFree(level.getBlockState(near));
		}
		if (s.getBlock() instanceof LiquidBlock) {
			return false;
		}
		if (!s.canSurvive(level, pos)) {
			return true;
		}
		for (Direction d : Direction.values()) {
			near.setWithOffset(pos, d);
			if (level.isLoaded(near)
				&& s.updateShape(level, NO_TICKS, pos, d, near.immutable(), level.getBlockState(near), level.getRandom()).isAir()) {
				return true;
			}
		}
		return false;
	}
}
