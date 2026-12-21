import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * Outil NBT minimal pour les gabarits du Royaume médiéval (sans dépendance ; lancer avec {@code java NbtTool.java ...}).
 * Optimisation du 21 décembre 2026 (docs/PROMPT-OPTIMISATION-CITE.md) : à relancer après tools/medieval/generer_cite.py,
 * qui réécrit les gabarits. Voir tools/medieval/optimiser_cite.ps1.
 *
 * <pre>
 * report  &lt;dossier&gt;                          tailles et jigsaws de chaque gabarit
 * thin    &lt;fichier&gt; &lt;suffixe de pool&gt; &lt;n&gt;     garde 1 jigsaw sur n vers ce pool (n &lt; 0 : les |n| premiers ; 0 : aucun)
 * compose &lt;sortie&gt; &lt;gabarit&gt;...               accole des maisons (façade en z = 0) en un îlot ; seule l'entrée du milieu reste
 * </pre>
 */
public class NbtTool {
	record Tag(byte type, Object value) {
	}

	static Tag read(DataInput in, byte type) throws IOException {
		switch (type) {
			case 1: return new Tag(type, in.readByte());
			case 2: return new Tag(type, in.readShort());
			case 3: return new Tag(type, in.readInt());
			case 4: return new Tag(type, in.readLong());
			case 5: return new Tag(type, in.readFloat());
			case 6: return new Tag(type, in.readDouble());
			case 7: { byte[] b = new byte[in.readInt()]; in.readFully(b); return new Tag(type, b); }
			case 8: return new Tag(type, in.readUTF());
			case 9: {
				byte et = in.readByte();
				int n = in.readInt();
				List<Tag> l = new ArrayList<>();
				for (int i = 0; i < n; i++) l.add(read(in, et));
				return new Tag(type, new Object[] { et, l });
			}
			case 10: {
				LinkedHashMap<String, Tag> m = new LinkedHashMap<>();
				while (true) {
					byte t = in.readByte();
					if (t == 0) break;
					String k = in.readUTF();
					m.put(k, read(in, t));
				}
				return new Tag(type, m);
			}
			case 11: { int[] a = new int[in.readInt()]; for (int i = 0; i < a.length; i++) a[i] = in.readInt(); return new Tag(type, a); }
			case 12: { long[] a = new long[in.readInt()]; for (int i = 0; i < a.length; i++) a[i] = in.readLong(); return new Tag(type, a); }
			default: throw new IOException("type NBT inconnu " + type);
		}
	}

	@SuppressWarnings("unchecked")
	static void write(DataOutput out, Tag t) throws IOException {
		switch (t.type) {
			case 1 -> out.writeByte((Byte) t.value);
			case 2 -> out.writeShort((Short) t.value);
			case 3 -> out.writeInt((Integer) t.value);
			case 4 -> out.writeLong((Long) t.value);
			case 5 -> out.writeFloat((Float) t.value);
			case 6 -> out.writeDouble((Double) t.value);
			case 7 -> { byte[] b = (byte[]) t.value; out.writeInt(b.length); out.write(b); }
			case 8 -> out.writeUTF((String) t.value);
			case 9 -> {
				Object[] o = (Object[]) t.value;
				List<Tag> l = (List<Tag>) o[1];
				out.writeByte(l.isEmpty() ? (Byte) o[0] : l.get(0).type);
				out.writeInt(l.size());
				for (Tag e : l) write(out, e);
			}
			case 10 -> {
				for (var e : ((Map<String, Tag>) t.value).entrySet()) {
					out.writeByte(e.getValue().type);
					out.writeUTF(e.getKey());
					write(out, e.getValue());
				}
				out.writeByte(0);
			}
			case 11 -> { int[] a = (int[]) t.value; out.writeInt(a.length); for (int v : a) out.writeInt(v); }
			case 12 -> { long[] a = (long[]) t.value; out.writeInt(a.length); for (long v : a) out.writeLong(v); }
			default -> throw new IOException("type NBT inconnu " + t.type);
		}
	}

	static Tag load(Path p) throws IOException {
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(p))))) {
			byte t = in.readByte();
			in.readUTF();
			return read(in, t);
		}
	}

	static void save(Path p, Tag root) throws IOException {
		try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(p))))) {
			out.writeByte(10);
			out.writeUTF("");
			write(out, root);
		}
	}

	@SuppressWarnings("unchecked")
	static Map<String, Tag> map(Tag t) {
		return (Map<String, Tag>) t.value;
	}

	@SuppressWarnings("unchecked")
	static List<Tag> list(Tag t) {
		return (List<Tag>) ((Object[]) t.value)[1];
	}

	static Tag listOf(byte type, List<Tag> l) {
		return new Tag((byte) 9, new Object[] { type, l });
	}

	static int i(Tag t) {
		return (Integer) t.value;
	}

	static String jigsawPool(Map<String, Tag> block) {
		Tag nbt = block.get("nbt");
		if (nbt == null) return null;
		Tag id = map(nbt).get("id");
		return id != null && "minecraft:jigsaw".equals(id.value) ? (String) map(nbt).get("pool").value : null;
	}

	public static void main(String[] args) throws Exception {
		switch (args[0]) {
			case "report" -> report(Paths.get(args[1]));
			case "dump" -> { Map<String, Tag> r = map(load(Paths.get(args[1]))); System.out.println(r.keySet()); list(r.get("palette")).stream().filter(p -> map(p).size() > 1).limit(1).forEach(p -> System.out.println(map(p))); }
			case "thin" -> thin(Paths.get(args[1]), args[2], Integer.parseInt(args[3]));
			case "compose" -> compose(Paths.get(args[1]), Arrays.stream(args, 2, args.length).map(Paths::get).toList());
			default -> throw new IllegalArgumentException(args[0]);
		}
	}

	static void report(Path dir) throws IOException {
		List<Path> files = new ArrayList<>();
		try (var s = Files.walk(dir)) {
			s.filter(f -> f.toString().endsWith(".nbt")).sorted().forEach(files::add);
		}
		for (Path f : files) {
			Map<String, Tag> root = map(load(f));
			List<Tag> size = list(root.get("size"));
			Map<String, Integer> pools = new TreeMap<>();
			for (Tag b : list(root.get("blocks"))) {
				String pool = jigsawPool(map(b));
				if (pool != null) pools.merge(pool, 1, Integer::sum);
			}
			System.out.printf("%-34s %sx%sx%s %s%n", dir.relativize(f), size.get(0).value, size.get(1).value, size.get(2).value, pools);
		}
	}

	static void thin(Path file, String suffix, int keepEvery) throws IOException {
		Tag rootTag = load(file);
		int seen = 0;
		int kept = 0;
		for (Tag b : list(map(rootTag).get("blocks"))) {
			String pool = jigsawPool(map(b));
			if (pool == null || !pool.endsWith(suffix)) continue;
			// n > 0 : garde 1 sur n ; n < 0 : garde seulement les |n| premiers ; 0 : aucun.
			boolean keep = keepEvery > 0 ? seen % keepEvery == 0 : seen < -keepEvery;
			seen++;
			if (keep) {
				kept++;
			} else {
				map(map(b).get("nbt")).put("pool", new Tag((byte) 8, "minecraft:empty"));
			}
		}
		save(file, rootTag);
		System.out.println(file.getFileName() + " : " + suffix + " gardés " + kept);
	}

	/** Index de palette d'un état « id[prop=val,...] », ajouté au besoin. */
	static int paletteIndex(List<Tag> palette, String state) {
		String name = state;
		LinkedHashMap<String, Tag> props = new LinkedHashMap<>();
		int br = state.indexOf('[');
		if (br >= 0) {
			name = state.substring(0, br);
			for (String kv : state.substring(br + 1, state.length() - 1).split(",")) {
				String[] p = kv.split("=");
				props.put(p[0].trim(), new Tag((byte) 8, p[1].trim()));
			}
		}
		for (int k = 0; k < palette.size(); k++) {
			Map<String, Tag> e = map(palette.get(k));
			Map<String, Tag> ep = e.containsKey("properties") ? map(e.get("properties")) : Map.of();
			if (name.equals(e.get("id").value) && ep.keySet().equals(props.keySet())
					&& props.entrySet().stream().allMatch(x -> x.getValue().value.equals(ep.get(x.getKey()).value))) {
				return k;
			}
		}
		LinkedHashMap<String, Tag> e = new LinkedHashMap<>();
		e.put("id", new Tag((byte) 8, name)); // 26.4 : « id » (plus « Name »)
		if (!props.isEmpty()) e.put("properties", new Tag((byte) 10, props));
		palette.add(new Tag((byte) 10, e));
		return palette.size() - 1;
	}

	static void compose(Path out, List<Path> parts) throws IOException {
		List<Tag> palette = new ArrayList<>();
		List<Tag> blocks = new ArrayList<>();
		List<Tag> entities = new ArrayList<>();
		int x0 = 0;
		int height = 0;
		int depth = 0;
		Tag dataVersion = null;
		int middle = parts.size() / 2;
		for (int n = 0; n < parts.size(); n++) {
			Map<String, Tag> root = map(load(parts.get(n)));
			dataVersion = root.get("DataVersion");
			List<Tag> size = list(root.get("size"));
			List<Tag> pal = list(root.get("palette"));
			int[] remap = new int[pal.size()];
			for (int k = 0; k < pal.size(); k++) {
				palette.add(pal.get(k));
				remap[k] = palette.size() - 1;
			}
			for (Tag b : list(root.get("blocks"))) {
				Map<String, Tag> bm = new LinkedHashMap<>(map(b));
				List<Tag> pos = list(bm.get("pos"));
				String pool = jigsawPool(bm);
				int state = remap[i(bm.get("state"))];
				if (pool != null) {
					Map<String, Tag> nbt = map(bm.get("nbt"));
					boolean entrance = "minecraft:empty".equals(pool) && i(pos.get(2)) == 0 && i(pos.get(1)) == 0;
					boolean keep = entrance ? n == middle : (n == middle && pool.endsWith("/villagers"));
					if (!keep) {
						// Le jigsaw devient son bloc final : une seule entrée et au plus un villageois par îlot.
						state = paletteIndex(palette, (String) nbt.get("final_state").value);
						bm.remove("nbt");
					}
				}
				bm.put("state", new Tag((byte) 3, state));
				bm.put("pos", listOf((byte) 3, List.of(new Tag((byte) 3, i(pos.get(0)) + x0), pos.get(1), pos.get(2))));
				blocks.add(new Tag((byte) 10, bm));
			}
			x0 += i(size.get(0));
			height = Math.max(height, i(size.get(1)));
			depth = Math.max(depth, i(size.get(2)));
		}
		LinkedHashMap<String, Tag> root = new LinkedHashMap<>();
		root.put("size", listOf((byte) 3, List.of(new Tag((byte) 3, x0), new Tag((byte) 3, height), new Tag((byte) 3, depth))));
		root.put("entities", listOf((byte) 10, entities));
		root.put("blocks", listOf((byte) 10, blocks));
		root.put("palette", listOf((byte) 10, palette));
		root.put("DataVersion", dataVersion);
		save(out, new Tag((byte) 10, root));
		System.out.println(out.getFileName() + " : îlot " + x0 + "x" + height + "x" + depth + ", " + blocks.size() + " blocs");
	}
}
