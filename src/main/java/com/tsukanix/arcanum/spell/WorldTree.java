package com.tsukanix.arcanum.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.block.WorldTreeBlocks;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Les arbres du monde plantés, gardés avec le monde : où ils sont et leur graine, donc leur dessin exact. Relancer le sort près
 * d'un arbre le complète au lieu d'en planter un second.
 *
 * <p>L'arbre ne prend que les places vides (air, herbe, eau) : il pousse autour des constructions sans rien casser. Il est écrit par
 * {@link BulkEdits}, jamais noté au journal des sorts : la Stase ne le fait pas disparaître.
 */
public final class WorldTree {
	public static final int HEIGHT = 200;
	/** Au-dessous, le ciel est trop bas pour un arbre du monde. */
	public static final int LEAST = 60;
	/** Deux arbres ne poussent pas plus près que cela. */
	public static final double APART = 100;
	/** Durée de la pousse. */
	public static final int GROW = WorldTreeShape.STEPS;
	/** Sur une carte de combat : petit, et provisoire. */
	public static final int SMALL = 40;

	/** Un arbre : sa graine, le premier bloc vide au-dessus du sol, sa hauteur. */
	public record Tree(long seed, int x, int y, int z, int height) {
		static final Codec<Tree> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.fieldOf("seed").forGetter(Tree::seed),
			Codec.INT.fieldOf("x").forGetter(Tree::x),
			Codec.INT.fieldOf("y").forGetter(Tree::y),
			Codec.INT.fieldOf("z").forGetter(Tree::z),
			Codec.INT.fieldOf("height").forGetter(Tree::height)).apply(i, Tree::new));

		public Vec3 foot() {
			return new Vec3(x + 0.5, y, z + 0.5);
		}

		double distance(double px, double pz) {
			return Math.hypot(px - x - 0.5, pz - z - 0.5);
		}
	}

	private static final AttachmentType<List<Tree>> TREES = AttachmentRegistry.create(Arcanum.id("world_trees"),
		builder -> builder.persistent(Tree.CODEC.listOf()));
	/** Arbres qui poussent en ce moment. */
	private static final List<Growth> GROWING = new ArrayList<>();

	private WorldTree() {
	}

	public static void init() {
		// Partie quittée pendant la pousse : l'arbre finit de pousser avant la sauvegarde.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Growth g : List.copyOf(GROWING)) {
				if (g.temporary == 0) {
					g.write(g.shape.join().size(), Long.MAX_VALUE);
				}
			}
			GROWING.clear();
		});
	}

	/** L'arbre planté le plus proche à moins de {@code radius} blocs, ou null. */
	public static @Nullable Tree near(ServerLevel level, double x, double z, double radius) {
		Tree best = null;
		for (Tree t : level.getAttachedOrElse(TREES, List.of())) {
			if (t.distance(x, z) < radius && (best == null || t.distance(x, z) < best.distance(x, z))) {
				best = t;
			}
		}
		return best;
	}

	/** Hauteur possible d'un arbre dont le pied est à {@code y}. */
	public static int room(ServerLevel level, int y) {
		return Math.min(HEIGHT, level.getMaxY() - y + 1);
	}

	/** Un nouvel arbre, permanent, gardé avec le monde ; {@link #grow} le fait pousser. */
	public static Tree plant(ServerLevel level, BlockPos foot) {
		Tree t = new Tree(level.getRandom().nextLong(), foot.getX(), foot.getY(), foot.getZ(), room(level, foot.getY()));
		List<Tree> all = new ArrayList<>(level.getAttachedOrElse(TREES, List.of()));
		all.add(t);
		level.setAttached(TREES, List.copyOf(all));
		return t;
	}

	/** Fait pousser l'arbre, ou le complète. {@code temporary} : tout disparaît après tant de ticks ; 0 : il reste. */
	public static Growth grow(ServerPlayer caster, Tree tree, int temporary) {
		Growth g = new Growth(caster, tree, temporary);
		GROWING.add(g);
		BulkEdits.submit(g);
		return g;
	}

	/** Retire l'arbre et l'oublie. Seuls ses propres blocs partent. */
	public static void uproot(ServerPlayer by, Tree tree) {
		ServerLevel level = by.level();
		List<Tree> all = new ArrayList<>(level.getAttachedOrElse(TREES, List.of()));
		all.remove(tree);
		level.setAttached(TREES, List.copyOf(all));
		GROWING.stream().filter(g -> g.tree.equals(tree)).forEach(g -> g.stopped = true);
		BulkEdits.Writer writer = new BulkEdits.Writer(by);
		CompletableFuture<WorldTreeShape> shape = CompletableFuture.supplyAsync(() -> WorldTreeShape.grow(tree.seed, tree.height));
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		int[] next = { 0 };
		BulkEdits.submit(deadline -> {
			if (!shape.isDone()) {
				return false;
			}
			WorldTreeShape s = shape.join();
			while (next[0] < s.size()) {
				int i = next[0]++;
				m.set(tree.x + s.x(i), tree.y + s.y(i), tree.z + s.z(i));
				if (level.isInWorldBounds(m) && writer.allowed(m.getX(), m.getZ()) && WorldTreeBlocks.is(writer.get(m))) {
					writer.set(m, Blocks.AIR.defaultBlockState());
				}
				if ((i & 63) == 0 && System.nanoTime() >= deadline) {
					return false;
				}
			}
			return true;
		});
	}

	/** Écarte quelqu'un que l'arbre a pris dans son bois : hors du tronc, sinon au-dessus de la racine ou de la branche. */
	public static void free(ServerLevel level, Tree tree, Entity e) {
		if (e.isPassenger() || !WorldTreeBlocks.is(level.getBlockState(e.blockPosition()))
				&& !WorldTreeBlocks.is(level.getBlockState(BlockPos.containing(e.getEyePosition())))) {
			return;
		}
		Vec3 out = new Vec3(e.getX() - tree.x - 0.5, 0, e.getZ() - tree.z - 0.5);
		double wide = WorldTreeShape.trunkRadius(e.getY() - tree.y, tree.height) * 1.2 + 1.5;
		Vec3 at = e.position();
		if (out.length() < wide) {
			out = out.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : out.normalize();
			at = new Vec3(tree.x + 0.5 + out.x * wide, e.getY(), tree.z + 0.5 + out.z * wide);
		}
		for (int up = 0; up <= 24; up++) {
			if (level.noCollision(e, e.getBoundingBox().move(at.subtract(e.position()).add(0, up, 0)))) {
				at = at.add(0, up, 0);
				if (e instanceof ServerPlayer p) {
					p.teleportTo(at.x, at.y, at.z);
				} else {
					e.setPos(at);
				}
				return;
			}
		}
	}

	/** La pousse : une étape du dessin par tick, dans le budget de {@link BulkEdits}. Seuls les tronçons chargés sont écrits. */
	public static final class Growth implements BulkEdits.Job {
		private final Tree tree;
		private final int temporary;
		private final ServerLevel level;
		private final BulkEdits.Writer writer;
		private final CompletableFuture<WorldTreeShape> shape;
		private final long start;
		private final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		private int next;
		private boolean stopped;

		private Growth(ServerPlayer caster, Tree tree, int temporary) {
			this.tree = tree;
			this.temporary = temporary;
			this.level = caster.level();
			this.writer = new BulkEdits.Writer(caster);
			this.start = level.getGameTime();
			this.shape = CompletableFuture.supplyAsync(() -> WorldTreeShape.grow(tree.seed, tree.height));
		}

		public Tree tree() {
			return tree;
		}

		/** Blocs posés jusqu'ici. */
		public int placed() {
			return writer.changed();
		}

		public boolean done() {
			return stopped || shape.isDone() && next >= shape.join().size();
		}

		@Override
		public boolean step(long deadline) {
			if (!stopped && !shape.isDone()) {
				return false;
			}
			if (!stopped) {
				write(shape.join().upTo((int) Math.min(GROW, level.getGameTime() - start)), deadline);
			}
			if (done()) {
				GROWING.remove(this);
				return true;
			}
			return false;
		}

		private void write(int until, long deadline) {
			WorldTreeShape s = shape.join();
			while (next < until) {
				int i = next++;
				place(tree.x + s.x(i), tree.y + s.y(i), tree.z + s.z(i), WorldTreeBlocks.of(s.kind(i)));
				if ((i & 63) == 0 && System.nanoTime() >= deadline) {
					return;
				}
			}
		}

		private void place(int x, int y, int z, BlockState state) {
			m.set(x, y, z);
			if (!level.isInWorldBounds(m) || !writer.allowed(x, z)) {
				return;
			}
			if (temporary > 0) {
				TempBlocks.place(writer, m, state, (int) Math.max(1, temporary - (level.getGameTime() - start)));
				return;
			}
			BlockState old = writer.get(m);
			if (old.canBeReplaced() && (old.getFluidState().isEmpty() || old.is(Blocks.WATER)) && !old.hasBlockEntity()) {
				writer.set(m, state);
			}
		}
	}
}
