package com.tsukanix.arcanum.client.map;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;

import org.jspecify.annotations.Nullable;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * Le terrain de la carte, en carreaux de 256 blocs. Chaque tick dessine cinq tronçons déjà chargés autour du joueur : la carte ne
 * montre que ce qu'il a vu. Les carreaux se gardent en images dans {@code arcanum/cartes/<monde>/<dimension>}.
 */
final class MapTiles {
	/** Côté d'un carreau, en blocs et en pixels. */
	static final int SIZE = 256;
	private static final int CHUNK = 16;
	/** Tronçons lointains dessinés par tick : le tour complet prend environ huit secondes. */
	private static final int FAR_PER_TICK = 4;
	/** Côté du carré redessiné sans cesse autour du joueur, en tronçons. */
	private static final int NEAR = 5;
	/** On redessine les tronçons jusqu'à cette distance, en tronçons. */
	private static final int RANGE = 12;
	private static final int SAVE_EVERY = 40;
	private static final int MAX = 96;
	private static final int DEEP = 14;
	private static final int ROOF_VIEW = 10;

	/** Un carreau : son image, et sa texture une fois montrée. */
	static final class Tile {
		final Identifier id;
		private final NativeImage image;
		private final TextureResources texture;
		private final Path file;
		private boolean changed;
		private boolean unsaved;
		private long used;

		Tile(Identifier id, NativeImage image, Path file) {
			this.id = id;
			this.image = image;
			this.file = file;
			texture = TextureResources.from2dImage(id::toString, image);
			Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
		}
	}

	private static final Map<Long, @Nullable Tile> TILES = new HashMap<>();
	private static @Nullable UUID world;
	private static @Nullable Identifier dimension;
	private static int step;
	private static long clock;

	private MapTiles() {
	}

	/** Le serveur dit de quel monde il s'agit : sans lui, rien ne se dessine. */
	static void world(@Nullable UUID id) {
		clear();
		world = id;
	}

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}

	static void tick(Minecraft mc) {
		clock++;
		if (mc.level == null || mc.player == null || world == null || ArenaMaps.is(mc.level)) {
			return;
		}
		Identifier now = mc.level.dimension().identifier();
		if (!now.equals(dimension)) {
			clear();
			dimension = now;
			step = 0;
		}
		int side = RANGE * 2 + 1;
		int cx = mc.player.chunkPosition().x();
		int cz = mc.player.chunkPosition().z();
		step++;
		around(mc, cx, cz, NEAR, step); // tout près du joueur : ce qu'il change se voit vite
		for (int i = 0; i < FAR_PER_TICK; i++) {
			around(mc, cx, cz, side, step * FAR_PER_TICK + i);
		}
		if (clock % SAVE_EVERY == 0) {
			TILES.values().stream().filter(t -> t != null && t.unsaved).findFirst().ifPresent(MapTiles::save);
			trim();
		}
	}

	/** Dessine le n-ième tronçon d'un carré de {@code side} tronçons centré sur le joueur ; n avance de 1 en 1 pour n'en sauter aucun. */
	private static void around(Minecraft mc, int cx, int cz, int side, int n) {
		int i = Math.floorMod(n, side * side);
		draw(mc.level, cx + i % side - side / 2, cz + i / side - side / 2, mc.player.getBlockY());
	}

	private static Path file(int tx, int tz) {
		return FabricLoader.getInstance().getGameDir().resolve("arcanum/cartes").resolve(world.toString()).resolve(dimension.getNamespace() + "_" + dimension.getPath().replace('/', '_'))
			.resolve(tx + "_" + tz + ".png");
	}

	/** Ce carreau, ou null s'il n'a jamais été vu. */
	static @Nullable Tile get(int tx, int tz) {
		if (world == null || dimension == null) {
			return null;
		}
		long k = key(tx, tz);
		if (!TILES.containsKey(k)) {
			TILES.put(k, load(tx, tz));
		}
		Tile t = TILES.get(k);
		if (t != null) {
			t.used = clock;
			if (t.changed) {
				t.changed = false;
				t.image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), t.texture.texture());
			}
		}
		return t;
	}

	private static Identifier id(int tx, int tz) {
		return Arcanum.id("map/" + (tx < 0 ? "m" : "p") + Math.abs(tx) + "_" + (tz < 0 ? "m" : "p") + Math.abs(tz));
	}

	private static @Nullable Tile load(int tx, int tz) {
		Path file = file(tx, tz);
		if (!Files.exists(file)) {
			return null;
		}
		try (InputStream in = Files.newInputStream(file)) {
			NativeImage image = NativeImage.read(in);
			if (image.getWidth() == SIZE && image.getHeight() == SIZE) {
				return new Tile(id(tx, tz), image, file);
			}
			image.close();
		} catch (IOException e) {
			Arcanum.LOGGER.warn("Carreau de carte illisible : {}", file, e);
		}
		return null;
	}

	private static void draw(ClientLevel level, int cx, int cz, int eye) {
		if (!(level.getChunkSource().getChunk(cx, cz, false) instanceof LevelChunk chunk) || chunk.isEmpty()) {
			return;
		}
		int tx = Math.floorDiv(cx, SIZE / CHUNK);
		int tz = Math.floorDiv(cz, SIZE / CHUNK);
		Tile tile = get(tx, tz);
		if (tile == null) {
			tile = new Tile(id(tx, tz), new NativeImage(SIZE, SIZE, true), file(tx, tz));
			TILES.put(key(tx, tz), tile);
		}
		boolean roof = level.dimensionType().hasCeiling();
		BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
		int x0 = Math.floorMod(cx, SIZE / CHUNK) * CHUNK;
		int z0 = Math.floorMod(cz, SIZE / CHUNK) * CHUNK;
		boolean changed = false;
		for (int x = 0; x < CHUNK; x++) {
			int north = top(level, chunk, b.set(cx * CHUNK + x, 0, cz * CHUNK), roof, eye);
			for (int z = 0; z < CHUNK; z++) {
				b.set(cx * CHUNK + x, 0, cz * CHUNK + z);
				int y = top(level, chunk, b, roof, eye);
				int argb = color(level, chunk, b.setY(y), y - north);
				north = y;
				if (argb != 0 && tile.image.getPixel(x0 + x, z0 + z) != argb) {
					tile.image.setPixel(x0 + x, z0 + z, argb);
					changed = true;
				}
			}
		}
		tile.changed |= changed;
		tile.unsaved |= changed;
	}

	/** Le premier bloc que l'on voit d'en haut ; sous un plafond, le premier sol au niveau du joueur. */
	private static int top(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos b, boolean roof, int eye) {
		int y = roof ? Math.min(eye + ROOF_VIEW, level.getMaxY()) : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, b.getX() & 15, b.getZ() & 15);
		boolean air = !roof;
		for (; y > level.getMinY(); y--) {
			BlockState s = chunk.getBlockState(b.setY(y));
			if (s.isAir()) {
				air = true;
			} else if (air && s.getMapColor(level, b) != MapColor.NONE) {
				return y;
			}
		}
		return y;
	}

	private static int color(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos b, int climb) {
		BlockState s = chunk.getBlockState(b);
		MapColor c = s.getMapColor(level, b);
		if (c == MapColor.NONE) {
			return 0;
		}
		float light = climb > 0 ? 1.06F : climb < 0 ? 0.8F : 0.93F;
		if (!s.getFluidState().isEmpty()) {
			int depth = 0;
			int y = b.getY();
			while (depth < DEEP && !chunk.getBlockState(b.setY(y - depth)).getFluidState().isEmpty()) {
				depth++;
			}
			light = 1 - depth * 0.03F;
		}
		int r = Math.min(255, Math.round((c.col >> 16 & 255) * light));
		int g = Math.min(255, Math.round((c.col >> 8 & 255) * light));
		int bl = Math.min(255, Math.round((c.col & 255) * light));
		return 0xFF000000 | r << 16 | g << 8 | bl;
	}

	private static void save(Tile t) {
		t.unsaved = false;
		try {
			Files.createDirectories(t.file.getParent());
			t.image.writeToFile(t.file);
		} catch (IOException e) {
			Arcanum.LOGGER.warn("Carreau de carte non enregistré : {}", t.file, e);
		}
	}

	private static void trim() {
		TILES.values().removeIf(t -> t == null); // un carreau vide a pu être vu depuis
		for (Iterator<Tile> it = TILES.values().iterator(); TILES.size() > MAX && it.hasNext();) {
			Tile t = it.next();
			if (clock - t.used > SAVE_EVERY * 2L) {
				free(t);
				it.remove();
			}
		}
	}

	private static void free(Tile t) {
		if (t.unsaved) {
			save(t);
		}
		Minecraft.getInstance().getTextureManager().release(t.id);
		t.texture.close();
		t.image.close();
	}

	/** Enregistre tout, et rend la mémoire. */
	static void clear() {
		List.copyOf(TILES.values().stream().filter(t -> t != null).toList()).forEach(MapTiles::free);
		TILES.clear();
		dimension = null;
	}
}
