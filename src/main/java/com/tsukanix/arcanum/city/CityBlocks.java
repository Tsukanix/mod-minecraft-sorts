package com.tsukanix.arcanum.city;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.InflaterInputStream;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import org.jspecify.annotations.Nullable;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Les blocs de Hautaccord ou d'une ruine, tels que tools/hautaccord/construire.py les a écrits : une liste d'états, puis chaque tronçon compressé.
 * Lus une seule fois, gardés compressés (moins d'un Mo) et ouverts tronçon par tronçon : plusieurs fils peuvent lire en même temps.
 */
final class CityBlocks {
	/** Hors de la ville : le terrain ne change pas. Tous les autres numéros sont de vrais états, l'air compris. */
	static final int OUTSIDE = 0;

	/** Hauteur du sol des rues dans le dessin, et hauteur totale. */
	final int ground;
	final int height;
	final BlockState[] states;
	private final Map<Long, byte[]> chunks = new HashMap<>();
	/** Les lieux nommés : décalage depuis le pied de la tour, et vers où l'on regarde. */
	final Map<String, Spot> spots = new HashMap<>();
	/** Les lampes de cuivre de Braséane, qui s'allument avec le foyer froid. */
	final List<BlockPos> lamps = new ArrayList<>();

	/** Un lieu : {@code at} part du pied de la tour, y = 0 est le sol des rues. */
	record Spot(BlockPos at, float yaw) {
	}

	private static final class Holder {
		static final CityBlocks CITY = new CityBlocks("hautaccord");
	}

	static CityBlocks get() {
		return Holder.CITY;
	}

	private final String folder;

	/** Lit le dossier {@code data/arcanum/<folder>}. */
	CityBlocks(String folder) {
		this.folder = "/data/arcanum/" + folder + "/";
		List<String> unknown = new ArrayList<>();
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(open("ville.bin")))) {
			ground = in.readInt();
			height = in.readInt();
			states = new BlockState[in.readInt()];
			for (int i = 0; i < states.length; i++) {
				String name = in.readUTF();
				if (i != OUTSIDE) {
					try {
						states[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, name, false).blockState();
					} catch (CommandSyntaxException e) {
						unknown.add(name + " (" + e.getMessage() + ")");
					}
				}
			}
			if (!unknown.isEmpty()) {
				throw new IllegalStateException(folder + " : blocs inconnus : " + unknown);
			}
			for (int n = in.readInt(); n > 0; n--) {
				long key = ChunkPos.pack(in.readByte(), in.readByte());
				chunks.put(key, in.readNBytes(in.readInt()));
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		try (InputStream in = open("lieux.json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("lieux").entrySet()) {
				spots.put(e.getKey(), new Spot(pos(e.getValue().getAsJsonArray()), e.getValue().getAsJsonArray().get(3).getAsFloat()));
			}
			o.getAsJsonArray("lampes").forEach(e -> lamps.add(pos(e.getAsJsonArray())));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static BlockPos pos(JsonArray a) {
		return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
	}

	private InputStream open(String file) throws IOException {
		InputStream in = CityBlocks.class.getResourceAsStream(folder + file);
		if (in == null) {
			throw new IOException(folder + file + " manque dans le mod");
		}
		return in;
	}

	/** Les numéros d'états de ce tronçon, rangés par x, puis z, puis y ; null si la ville n'y est pas. */
	int @Nullable [] chunk(int x, int z) {
		byte[] packed = chunks.get(ChunkPos.pack(x, z));
		if (packed == null) {
			return null;
		}
		int[] out = new int[256 * height];
		try (InputStream in = new BufferedInputStream(new InflaterInputStream(new ByteArrayInputStream(packed)))) {
			for (int i = 0; i < out.length;) {
				int length = varint(in);
				int state = varint(in);
				Arrays.fill(out, i, i + length, state);
				i += length;
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return out;
	}

	private static int varint(InputStream in) throws IOException {
		int n = 0;
		for (int shift = 0;; shift += 7) {
			int b = in.read();
			if (b < 0) {
				throw new IOException("Hautaccord : tronçon coupé");
			}
			n |= (b & 127) << shift;
			if (b < 128) {
				return n;
			}
		}
	}
}
