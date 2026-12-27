package com.tsukanix.arcanum.world;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.SpellSources;
import com.tsukanix.arcanum.progress.Tomes;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Vague 13 : sanctuaire de sorts (docs/PROMPT-EQUILIBRAGE.md §3). Un petit autel de 7 × 7 blocs (dalles de deepslate,
 * cœur d'améthyste, 4 piliers coiffés de grappes d'améthyste) avec un coffre qui contient <b>de 1 à 4 bâtons de sort</b>,
 * pleins, tirés selon le tier (les tiers 3 et 4 sont rares).
 *
 * <p>Il est posé par le code quand un tronçon (chunk) de la surface est généré pour la première fois, environ une fois
 * tous les {@link #CHANCE} tronçons, sur un sol ferme et sec. Le tirage dépend de la graine du monde et de la position :
 * un même monde a toujours ses sanctuaires aux mêmes endroits. (Le format des « features » de génération a changé en
 * 26.4 ; ce chemin évite d'en dépendre.)
 */
public final class Sanctuary {
	/** Un tronçon sur CHANCE reçoit un sanctuaire (si le terrain s'y prête). */
	public static final int CHANCE = 450;
	/** Poids des tiers dans le coffre (tier 1 à 4). */
	static final int[] TIER_WEIGHTS = { 0, 50, 30, 15, 5 };
	/** En aventure : jamais de tier 4, il se gagne en raid ; le tier 3 est très rare. */
	static final int[] ADVENTURE_WEIGHTS = { 0, 35, 57, 8, 0 };

	/** En aventure avec les ruines : les sorts majeurs viennent des gardiens et des ruines. */
	static final int[] SEALED_WEIGHTS = { 0, 38, 62, 0, 0 };

	private Sanctuary() {
	}

	/**
	 * Sanctuaires à construire au prochain tick. On ne touche pas au monde pendant l'événement de génération : un
	 * {@code level.getBlockState} à ce moment-là redemande le tronçon en cours de génération et bloque le serveur.
	 */
	private static final ConcurrentLinkedQueue<Pending> PENDING = new ConcurrentLinkedQueue<>();

	private record Pending(ServerLevel level, BlockPos ground, long seed) {
	}

	/** Branche la pose des sanctuaires, au tick qui suit la génération du tronçon. */
	public static void init() {
		ServerChunkEvents.CHUNK_GENERATE.register(Sanctuary::onGenerate);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Pending p;
			while ((p = PENDING.poll()) != null) {
				if (p.level().hasChunkAt(p.ground())) {
					tryBuild(p.level(), p.ground(), RandomSource.create(p.seed()));
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PENDING.clear());
	}

	private static void onGenerate(ServerLevel level, LevelChunk chunk) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		int cx = chunk.getPos().x();
		int cz = chunk.getPos().z();
		RandomSource random = RandomSource.create(level.getSeed() ^ (cx * 341873128712L) ^ (cz * 132897987541L) ^ 0x5A4C7L);
		if (random.nextInt(CHANCE) != 0) {
			return;
		}
		int x = (cx << 4) + 8;
		int z = (cz << 4) + 8;
		// Lecture dans le tronçon lui-même (jamais via le monde ici, voir PENDING).
		int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
		BlockPos ground = new BlockPos(x, y - 1, z);
		BlockState below = chunk.getBlockState(ground);
		if (!below.getFluidState().isEmpty() || !below.isSolidRender() || y <= level.getSeaLevel() - 1 || y >= level.getMaxY() - 12) {
			return;
		}
		PENDING.add(new Pending(level, ground, random.nextLong()));
	}

	private static void tryBuild(ServerLevel level, BlockPos ground, RandomSource random) {
		build(level, ground, random);
	}

	/** Construit le sanctuaire : {@code floor} est le bloc central du sol. Retourne la position du coffre. */
	public static BlockPos build(ServerLevel level, BlockPos floor, RandomSource random) {
		int flags = Block.UPDATE_CLIENTS;
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				boolean border = Math.abs(dx) == 3 || Math.abs(dz) == 3;
				boolean core = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
				BlockState f = core ? Blocks.AMETHYST_BLOCK.defaultBlockState()
					: border ? Blocks.CHISELED_DEEPSLATE.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState();
				level.setBlock(floor.offset(dx, 0, dz), f, flags);
				// Fondations jusqu'au sol (4 blocs au plus), et de l'air au-dessus.
				for (int dy = 1; dy <= 4; dy++) {
					BlockPos p = floor.offset(dx, -dy, dz);
					if (level.getBlockState(p).isSolidRender()) {
						break;
					}
					level.setBlock(p, Blocks.COBBLED_DEEPSLATE.defaultBlockState(), flags);
				}
				for (int dy = 1; dy <= 6; dy++) {
					level.setBlock(floor.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), flags);
				}
			}
		}
		for (int sx = -3; sx <= 3; sx += 6) {
			for (int sz = -3; sz <= 3; sz += 6) {
				for (int dy = 1; dy <= 3; dy++) {
					level.setBlock(floor.offset(sx, dy, sz), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), flags);
				}
				level.setBlock(floor.offset(sx, 4, sz),
					Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP), flags);
			}
		}
		BlockPos chest = floor.above();
		level.setBlock(chest, Blocks.CHEST.defaultBlockState(), flags);
		if (level.getBlockEntity(chest) instanceof ChestBlockEntity box) {
			List<Integer> slots = new ArrayList<>();
			for (int i = 0; i < box.getContainerSize(); i++) {
				slots.add(i);
			}
			int count = 1 + random.nextInt(4);
			box.setItem(slots.remove(random.nextInt(slots.size())), new ItemStack(Tomes.tome(1 + random.nextInt(3)))); // histoire : livres 1 à 3
			for (int i = 0; i < count; i++) {
				int slot = slots.remove(random.nextInt(slots.size()));
				box.setItem(slot, new ItemStack(pickStaff(random, SpellSources.sealed(level.getServer()) ? SEALED_WEIGHTS : Adventure.on(level.getServer()) ? ADVENTURE_WEIGHTS : TIER_WEIGHTS)));
			}
		}
		return chest;
	}

	/** Un bâton de sort tiré au hasard, pondéré par tier. */
	static SpellStaffItem pickStaff(RandomSource random) {
		return pickStaff(random, TIER_WEIGHTS);
	}

	private static SpellStaffItem pickStaff(RandomSource random, int[] weights) {
		int total = 0;
		for (int w : weights) {
			total += w;
		}
		int roll = random.nextInt(total);
		int tier = 1;
		for (int t = 1; t <= SpellTiers.MAX; t++) {
			roll -= weights[t];
			if (roll < 0) {
				tier = t;
				break;
			}
		}
		List<SpellStaffItem> pool = new ArrayList<>();
		for (SpellStaffItem staff : ModItems.spellStaffs()) {
			if (SpellTiers.of(staff.spell()) == tier) {
				pool.add(staff);
			}
		}
		if (pool.isEmpty()) {
			pool.addAll(ModItems.spellStaffs());
		}
		return pool.get(random.nextInt(pool.size()));
	}
}
