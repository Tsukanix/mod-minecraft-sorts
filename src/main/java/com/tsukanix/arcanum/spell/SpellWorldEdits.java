package com.tsukanix.arcanum.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Seule façon pour un sort de modifier des blocs (docs/DESIGN-SORTS.md §5).
 *
 * <p>Version minimale : protection + liste noire, puis écriture directe.
 * À venir (#6) : budget par tick, journal de 30 s (pour la Stase), changements temporaires, config blockEffects.
 * Les sorts qui passent déjà par ici n'auront rien à changer.
 */
public final class SpellWorldEdits {
	/** Dureté maximale cassable par défaut (bloc de fer). */
	public static final float DEFAULT_MAX_HARDNESS = 5f;

	private final ServerPlayer caster;

	SpellWorldEdits(ServerPlayer caster) {
		this.caster = caster;
	}

	/** Le sort a-t-il le droit de modifier ce bloc ? (dureté max par défaut) */
	public boolean canEdit(BlockPos pos) {
		return canEdit(pos, DEFAULT_MAX_HARDNESS);
	}

	public boolean canEdit(BlockPos pos, float maxHardness) {
		ServerLevel level = caster.level();
		if (!level.isInWorldBounds(pos) || !caster.mayBuild() || !level.mayInteract(caster, pos)) {
			return false;
		}
		BlockState current = level.getBlockState(pos);
		if (current.hasBlockEntity() || isBlacklisted(current.getBlock())) {
			return false;
		}
		float hardness = current.getDestroySpeed(level, pos);
		return hardness >= 0 && hardness <= maxHardness;
	}

	/** Remplace un bloc. Retourne false si refusé. Aucun objet n'est lâché. */
	public boolean set(BlockPos pos, BlockState state) {
		if (!canEdit(pos)) {
			return false;
		}
		return caster.level().setBlock(pos, state, Block.UPDATE_ALL);
	}

	/** Casse un bloc comme un joueur : l'objet tombe (ex. herbes arrachées par Bourrasque). */
	public boolean breakWithDrops(BlockPos pos) {
		if (!canEdit(pos)) {
			return false;
		}
		return caster.level().destroyBlock(pos, true, caster);
	}

	/** Détruit un bloc (devient de l'air), sans objets. */
	public boolean destroy(BlockPos pos) {
		return set(pos, Blocks.AIR.defaultBlockState());
	}

	private static boolean isBlacklisted(Block block) {
		return block == Blocks.BEDROCK
			|| block == Blocks.OBSIDIAN
			|| block == Blocks.CRYING_OBSIDIAN
			|| block == Blocks.REINFORCED_DEEPSLATE
			|| block == Blocks.NETHER_PORTAL
			|| block == Blocks.END_PORTAL
			|| block == Blocks.END_PORTAL_FRAME
			|| block == Blocks.END_GATEWAY
			|| block == Blocks.COMMAND_BLOCK
			|| block == Blocks.CHAIN_COMMAND_BLOCK
			|| block == Blocks.REPEATING_COMMAND_BLOCK
			|| block == Blocks.STRUCTURE_BLOCK
			|| block == Blocks.JIGSAW
			|| block == Blocks.BARRIER;
	}
}
