package com.tsukanix.arcanum.spell;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.function.BiConsumer;

import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.city.Hautaccord;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Seule façon pour un sort de modifier des blocs (docs/DESIGN-SORTS.md §5).
 *
 * <p>Protection + liste noire, puis écriture directe. Chaque changement est noté 5 min dans un journal ({@link #rewind}).
 * Ordre des vérifications : réglage {@code terrain}, limites du monde, Égide d'un autre, bloc déjà en attente, liste noire,
 * dureté, protections. Le budget par tick est tenu par {@link SpellBudget}, les blocs provisoires par {@link TempBlocks} et les
 * très grands chantiers par {@link BulkEdits}.
 */
public final class SpellWorldEdits {
	/** Dureté maximale cassable par défaut (bloc de fer). */
	public static final float DEFAULT_MAX_HARDNESS = 5f;

	/** La Stase rembobine les 30 dernières secondes. Le journal garde plus longtemps ({@link BulkJournal#KEEP}), pour l'arbre du monde. */
	public static final int JOURNAL_TICKS = 600;
	/** Taille max du journal (les plus anciennes entrées partent en premier). ~100 octets par entrée. */
	public static final int JOURNAL_MAX = 100_000;

	private record Entry(ResourceKey<Level> dimension, BlockPos pos, BlockState before, BlockState after, long tick) {
	}

	private static final Deque<Entry> JOURNAL = new ArrayDeque<>();

	private final ServerPlayer caster;

	/** Pour un effet qui survit à son sort (ex. pilier de glace de la Lune volée) : mêmes règles et même budget. */
	public static SpellWorldEdits of(ServerPlayer caster) {
		return new SpellWorldEdits(caster);
	}

	SpellWorldEdits(ServerPlayer caster) {
		this.caster = caster;
	}

	/** Le sort a-t-il le droit de modifier ce bloc ? (dureté max par défaut) */
	public boolean canEdit(BlockPos pos) {
		return canEdit(pos, DEFAULT_MAX_HARDNESS);
	}

	/**
	 * Même question avec une autre dureté maximale : réglage {@code terrain}, limites du monde, bloc chargé,
	 * protections, liste noire.
	 */
	public boolean canEdit(BlockPos pos, float maxHardness) {
		if (!ArcanumConfig.terrain()) {
			return false; // config/arcanum.properties : terrain=false
		}
		ServerLevel level = caster.level();
		// isLoaded : ne jamais forcer le chargement / la génération d'un chunk (gel du serveur).
		if (!level.isInWorldBounds(pos) || !level.isLoaded(pos) || !caster.mayBuild() || !level.mayInteract(caster, pos)) {
			return false;
		}
		if (Hautaccord.guards(level, pos)) {
			return false; // Hautaccord : les sorts s'y voient, mais n'abîment rien
		}
		if (Wards.protects(level, pos)) {
			return false; // vague 10 : dans une bulle d'Égide, aucun sort ne touche aux blocs
		}
		// Déjà en file d'attente : on ne le compte pas deux fois (sinon un bloc « pris » serait dupliqué).
		if (SpellBudget.isPending(level, pos)) {
			return false;
		}
		BlockState current = level.getBlockState(pos);
		if (current.hasBlockEntity() || isBlacklisted(current.getBlock())) {
			if (current.is(Blocks.BARRIER)) {
				Ramparts.struck(level, pos, caster);
			}
			return false;
		}
		float hardness = current.getDestroySpeed(level, pos);
		if (current.getBlock() instanceof LiquidBlock) {
			// Eau, lave : dureté vanilla 100 (incassables à la main), mais un sort doit pouvoir les geler ou les figer (#38).
			hardness = 0;
		}
		if (hardness < 0 || hardness > maxHardness) {
			return false;
		}
		// Compatibilité : les mods de protection de terrain (claims) écoutent cet événement Fabric.
		// S'ils refusent que le lanceur casse ce bloc, le sort ne le touche pas non plus.
		return current.isAir() || PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, caster, pos, current, null);
	}

	/**
	 * Remplace un bloc. Retourne false si refusé. Aucun objet n'est lâché.
	 * Si le budget du lanceur pour ce tick est épuisé, le changement est mis en file (fait aux ticks suivants)
	 * et la méthode retourne true ; il sera revérifié au moment de l'appliquer.
	 */
	public boolean set(BlockPos pos, BlockState state) {
		return apply(pos, state, Block.UPDATE_ALL);
	}

	private boolean apply(BlockPos pos, BlockState state, int flags) {
		if (!canEdit(pos)) {
			return false;
		}
		if (!SpellBudget.tryUse(caster, 1)) {
			return SpellBudget.enqueue(caster, pos, state, flags);
		}
		return applyNow(caster, pos, state, flags);
	}

	/** Applique un changement tout de suite (déjà vérifié). Utilisé aussi par la file de SpellBudget. */
	static boolean applyNow(ServerPlayer caster, BlockPos pos, BlockState state, int flags) {
		ServerLevel level = caster.level();
		BlockState before = level.getBlockState(pos);
		if (Wards.protects(level, pos)) {
			return false; // vague 10 : une bulle d'Égide a pu s'ouvrir pendant que le changement attendait dans la file
		}
		if (before.equals(state) || !level.setBlock(pos, state, flags)) {
			return false;
		}
		record(level, pos, before, state);
		return true;
	}

	/**
	 * Casse un bloc comme un joueur : l'objet tombe (ex. herbes arrachées par Bourrasque).
	 * Jamais mis en file (false si le budget du tick est épuisé). Pas noté au journal : la Stase ne doit pas
	 * restaurer un bloc dont l'objet existe déjà (duplication).
	 */
	public boolean breakWithDrops(BlockPos pos) {
		if (!canEdit(pos) || !SpellBudget.tryUse(caster, 1)) {
			return false;
		}
		return caster.level().destroyBlock(pos, true, caster);
	}

	/**
	 * Retire un bloc tout de suite et le renvoie, pour les sorts qui « prennent » des blocs
	 * (Gueule du vide, Amas). null si refusé ou si le budget du tick est épuisé ; jamais mis en file.
	 * Pas noté au journal (même raison que {@link #breakWithDrops}).
	 */
	public BlockState take(BlockPos pos, float maxHardness) {
		if (!canEdit(pos, maxHardness) || !SpellBudget.tryUse(caster, 1)) {
			return null;
		}
		ServerLevel level = caster.level();
		BlockState before = level.getBlockState(pos);
		if (before.isAir() || !level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) {
			return null;
		}
		return before;
	}

	/**
	 * Fait tomber un bloc existant (FallingBlockEntity), ex. un bloc qui ne repose plus sur rien.
	 * Pas noté au journal (le bloc qui tombe existe déjà ailleurs).
	 */
	public boolean fall(BlockPos pos) {
		ServerLevel level = caster.level();
		BlockState before = level.getBlockState(pos);
		if (before.isAir() || !canEdit(pos) || !SpellBudget.tryFall(caster)) {
			return false;
		}
		FallingBlockEntity.fall(level, pos, before);
		return true;
	}

	/**
	 * Lance un vrai bloc qui tombe depuis une position vide (bloc emporté par un sort, avec {@link #take}, qui retombe).
	 * Pas de journal : comme {@code take}, la Stase ne le rembobine pas (sinon duplication). Budget de chutes du lanceur.
	 */
	public boolean launch(BlockPos pos, BlockState state, Vec3 velocity) {
		ServerLevel level = caster.level();
		if (state.isAir() || !level.getBlockState(pos).isAir() || !canEdit(pos) || !SpellBudget.tryFall(caster)) {
			return false;
		}
		FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, state);
		falling.setDeltaMovement(velocity);
		return true;
	}

	private static void record(ServerLevel level, BlockPos pos, BlockState before, BlockState after) {
		long now = level.getGameTime();
		while (!JOURNAL.isEmpty() && now - JOURNAL.peekFirst().tick() > BulkJournal.KEEP) {
			JOURNAL.pollFirst();
		}
		JOURNAL.addLast(new Entry(level.dimension(), pos.immutable(), before, after, now));
		while (JOURNAL.size() > JOURNAL_MAX) {
			JOURNAL.pollFirst();
		}
	}

	/**
	 * Comme {@link #destroy} mais sans mise à jour des voisins (UPDATE_CLIENTS seulement) : pour les très gros volumes
	 * (ex. cratère du Soleil volé). Pas d'eau qui coule ni de sable qui tombe tant qu'un voisin ne bouge pas.
	 */
	public boolean destroyQuiet(BlockPos pos) {
		return apply(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
	}

	/**
	 * Comme {@link #destroyQuiet} mais tout de suite, <b>hors budget</b> (ni compté ni mis en file).
	 * Réservé aux effets « instantanés » voulus (cratère du Soleil volé d'un seul coup, demande de Tommy-Jean) :
	 * l'appelant décide lui-même du volume. Mêmes vérifications que les autres méthodes ({@link #canEdit}).
	 */
	public boolean destroyNow(BlockPos pos) {
		if (!canEdit(pos)) {
			return false;
		}
		return applyNow(caster, pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
	}

	/**
	 * Annule les derniers changements faits par des sorts autour de {@code center}, du plus récent au plus ancien.
	 * Un bloc modifié depuis par autre chose n'est pas touché. Retourne le nombre de blocs restaurés.
	 */
	public static int rewind(ServerLevel level, Vec3 center, double radius, int max) {
		return rewind(level, center, radius, max, null);
	}

	/** Comme {@link #rewind(ServerLevel, Vec3, double, int)}, en signalant chaque bloc restauré (effets visuels). */
	public static int rewind(ServerLevel level, Vec3 center, double radius, int max,
			@Nullable BiConsumer<BlockPos, BlockState> onRestore) {
		return rewind(level, center, radius, max, JOURNAL_TICKS, onRestore);
	}

	/** Avec l'âge maximal des changements à annuler ({@link BulkJournal#KEEP} au plus). */
	public static int rewind(ServerLevel level, Vec3 center, double radius, int max, int age,
			@Nullable BiConsumer<BlockPos, BlockState> onRestore) {
		long now = level.getGameTime();
		int restored = 0;
		Iterator<Entry> it = JOURNAL.descendingIterator();
		while (it.hasNext() && restored < max) {
			Entry e = it.next();
			if (now - e.tick() > age) {
				break;
			}
			if (e.dimension() != level.dimension() || Vec3.atCenterOf(e.pos()).distanceToSqr(center) > radius * radius) {
				continue;
			}
			if (!level.isLoaded(e.pos())) {
				continue;
			}
			it.remove();
			if (level.getBlockState(e.pos()).equals(e.after())) {
				level.setBlock(e.pos(), e.before(), Block.UPDATE_ALL);
				restored++;
				if (onRestore != null) {
					onRestore.accept(e.pos(), e.before());
				}
			}
		}
		return restored;
	}

	/** Détruit un bloc (devient de l'air), sans objets. */
	public boolean destroy(BlockPos pos) {
		return set(pos, Blocks.AIR.defaultBlockState());
	}

	static boolean isBlacklisted(Block block) {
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
