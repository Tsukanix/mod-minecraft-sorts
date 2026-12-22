import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * Sons de Perce-soleil, entièrement calculés ici (aucun enregistrement) : le tir, la lunette, le rechargement.
 * Contient un petit encodeur Ogg Vorbis (mono, blocs de 2048) : il n'y a besoin d'aucun autre outil.
 * Lancer depuis la racine : {@code java tools/audio/PerceSoleilSons.java}
 */
public class PerceSoleilSons {
	static final int RATE = 44100;
	static final Path OUT = Path.of("src/main/resources/assets/arcanum/sounds/sunpiercer");

	public static void main(String[] args) throws Exception {
		Files.createDirectories(OUT);
		for (int i = 0; i < 3; i++) {
			write("shot" + (i + 1), shot(11 + i, 1 + (i - 1) * 0.045));
		}
		write("scope", scope());
		write("reload", reload());
	}

	static void write(String name, double[] pcm) throws Exception {
		byte[] ogg = new Vorbis(pcm).encode();
		Files.write(OUT.resolve(name + ".ogg"), ogg);
		System.out.println(name + " : " + pcm.length * 1000L / RATE + " ms, " + ogg.length + " octets");
	}

	// ---------- Synthèse ----------

	/** Claquement sec, coup de grave, déchirure de rayon qui descend, puis un grondement qui roule au loin. */
	static double[] shot(int seed, double pitch) {
		int n = (int) (RATE * 2.3);
		double[] out = new double[n];
		Random rnd = new Random(seed);
		double sub = 0;
		double saw = 0;
		double low = 0;
		double low2 = 0;
		double rumble = 0;
		double rumble2 = 0;
		for (int i = 0; i < n; i++) {
			double t = i / (double) RATE;
			double noise = rnd.nextGaussian();
			double crack = noise * Math.exp(-t / 0.006) * 1.3;
			sub += 2 * Math.PI * pitch * (38 + 120 * Math.exp(-t / 0.055)) / RATE;
			double thump = Math.sin(sub) * Math.exp(-t / 0.33) * 1.25;
			// Le rayon : bruit filtré qui s'assombrit, et une dent de scie grinçante qui plonge.
			double cut = 1 - Math.exp(-2 * Math.PI * (260 + 7500 * Math.exp(-t / 0.13)) / RATE);
			low += cut * (noise - low);
			low2 += cut * (low - low2);
			double tear = low2 * Math.exp(-t / 0.30) * 1.9;
			double f = pitch * (85 + 1500 * Math.exp(-t / 0.075));
			saw += f / RATE;
			double zap = (2 * (saw % 1) - 1) * (0.6 + 0.4 * Math.sin(2 * Math.PI * 47 * t)) * Math.exp(-t / 0.17) * 0.42;
			// Écho grave de l'arène.
			double rc = 1 - Math.exp(-2 * Math.PI * 95 / RATE);
			rumble += rc * (noise - rumble);
			rumble2 += rc * (rumble - rumble2);
			double tail = rumble2 * 9 * (1 - Math.exp(-t / 0.08)) * Math.exp(-t / 0.62);
			out[i] = Math.tanh((crack + thump + tear + zap + tail) * 1.15);
		}
		return finish(out, 0.8, 0.25);
	}

	/** Deux petits crans de métal et une montée claire : la lunette s'allume. */
	static double[] scope() {
		int n = (int) (RATE * 0.36);
		double[] out = new double[n];
		Random rnd = new Random(5);
		double phase = 0;
		for (int i = 0; i < n; i++) {
			double t = i / (double) RATE;
			out[i] = clack(t, 2300, rnd) * 0.55 + clack(t - 0.075, 3100, rnd) * 0.7;
			phase += 2 * Math.PI * (420 + 900 * Math.min(1, t / 0.2)) / RATE;
			out[i] += Math.sin(phase) * 0.13 * Math.sin(Math.PI * Math.min(1, t / 0.33));
		}
		return finish(out, 0.6, 0.04);
	}

	/** Culasse : clic, clac plus lourd, et le bourdonnement de la balle suivante. */
	static double[] reload() {
		int n = (int) (RATE * 0.42);
		double[] out = new double[n];
		Random rnd = new Random(8);
		for (int i = 0; i < n; i++) {
			double t = i / (double) RATE;
			out[i] = clack(t, 1700, rnd) * 0.8 + clack(t - 0.09, 950, rnd) * 1.1;
			out[i] += (Math.sin(2 * Math.PI * 140 * t) + 0.5 * Math.sin(2 * Math.PI * 283 * t)) * 0.16 * Math.sin(Math.PI * Math.min(1, t / 0.4));
		}
		return finish(out, 0.65, 0.05);
	}

	static double clack(double t, double f, Random rnd) {
		if (t < 0) {
			return 0;
		}
		double ring = Math.sin(2 * Math.PI * f * t) * 0.5 + Math.sin(2 * Math.PI * f * 1.52 * t) * 0.35 + Math.sin(2 * Math.PI * f * 2.71 * t) * 0.2;
		return ring * Math.exp(-t / 0.016) + rnd.nextGaussian() * 0.5 * Math.exp(-t / 0.004);
	}

	static double[] finish(double[] x, double peak, double fade) {
		double max = 0;
		for (double v : x) {
			max = Math.max(max, Math.abs(v));
		}
		int f = (int) (fade * RATE);
		for (int i = 0; i < x.length; i++) {
			x[i] *= peak / max * Math.min(1, (x.length - 1 - i) / (double) f);
		}
		return x;
	}

	// ---------- Ogg Vorbis ----------

	/** Encodeur minimal : un seul mode, plancher de type 1, résidu de type 1, un livre de codes calculé pour chaque son. */
	static final class Vorbis {
		static final int BLOCK = 2048;
		static final int HALF = BLOCK / 2;
		static final int PART = 32;
		/** Plus grande valeur codée. */
		static final int Q = 24;
		/** Points du plancher (sans 0 et 1024, implicites). */
		static final int[] POSTS = { 128, 32, 512, 8, 64, 256, 768, 16, 48, 96, 192, 384, 640, 896, 4, 24, 80, 160, 224, 320, 448, 576, 704, 832 };
		static final int CLASS_DIM = 8;
		static final double[] DB = new double[256];
		static {
			for (int i = 0; i < 256; i++) {
				DB[i] = Math.pow(1.0649863e-07, (255 - i) / 255.0);
			}
		}

		final double[] pcm;
		final int[] xs;
		final int[] order;

		static final class Packet {
			int[] codes;
			int[] values;
			int parts;
		}

		Vorbis(double[] pcm) {
			this.pcm = pcm;
			xs = new int[POSTS.length + 2];
			xs[1] = HALF;
			System.arraycopy(POSTS, 0, xs, 2, POSTS.length);
			Integer[] o = new Integer[xs.length];
			for (int i = 0; i < o.length; i++) {
				o[i] = i;
			}
			Arrays.sort(o, (a, b) -> xs[a] - xs[b]);
			order = Arrays.stream(o).mapToInt(Integer::intValue).toArray();
		}

		byte[] encode() {
			int blocks = (pcm.length + HALF - 1) / HALF + 1;
			List<Packet> packets = new ArrayList<>();
			long[] count = new long[2 * Q + 1];
			Arrays.fill(count, 1);
			for (int b = 0; b < blocks; b++) {
				Packet p = analyse((b - 1) * HALF);
				packets.add(p);
				for (int i = 0; i < p.parts * PART; i++) {
					count[p.values[i] + Q]++;
				}
			}
			int[] lengths = huffman(count);
			int[] words = words(lengths);

			Ogg ogg = new Ogg();
			ogg.page(List.of(identification()), 0, 2);
			ogg.page(List.of(comment(), setup(lengths)), 0, 0);
			List<byte[]> batch = new ArrayList<>();
			for (int b = 0; b < blocks; b++) {
				batch.add(audio(packets.get(b), lengths, words));
				boolean last = b == blocks - 1;
				if (batch.size() == 16 || last) {
					ogg.page(batch, last ? pcm.length : (long) b * HALF, last ? 4 : 0);
					batch.clear();
				}
			}
			return ogg.out.toByteArray();
		}

		Packet analyse(int start) {
			double[] w = new double[BLOCK];
			for (int i = 0; i < BLOCK; i++) {
				double s = Math.sin((i + 0.5) / BLOCK * Math.PI);
				int at = start + i;
				w[i] = at < 0 || at >= pcm.length ? 0 : pcm[at] * Math.sin(Math.PI / 2 * s * s);
			}
			double[] spec = new double[HALF];
			double[] cos = COS;
			for (int k = 0; k < HALF; k++) {
				double sum = 0;
				for (int i = 0; i < BLOCK; i++) {
					// cos(2π/N · (i + 1/2 + N/4)(k + 1/2)), par table
					sum += w[i] * cos[(int) ((long) (2 * i + 1 + HALF) * (2 * k + 1) % (4 * BLOCK))];
				}
				spec[k] = sum * 4 / BLOCK;
			}
			// Plancher : une part du niveau moyen autour de chaque point.
			int[] y = new int[xs.length];
			for (int i = 0; i < xs.length; i++) {
				int lo = Math.max(0, xs[i] * 3 / 4 - 3);
				int hi = Math.min(HALF, xs[i] * 5 / 4 + 4);
				double e = 0;
				for (int k = lo; k < hi; k++) {
					e += spec[k] * spec[k];
				}
				double level = Math.sqrt(e / (hi - lo)) * 0.33;
				level = Math.max(level, 2.5e-4); // en dessous : silence
				y[i] = (int) Math.clamp(Math.round(255 + 255 * Math.log(level) / -Math.log(1.0649863e-07)), 0, 255);
			}
			Packet p = new Packet();
			p.codes = new int[xs.length];
			int[] floor = floor(y, p.codes);
			p.values = new int[HALF];
			int top = 0;
			for (int k = 0; k < HALF; k++) {
				p.values[k] = (int) Math.clamp(Math.round(spec[k] / DB[floor[k]]), -Q, Q);
				if (p.values[k] != 0) {
					top = k + 1;
				}
			}
			p.parts = (top + PART - 1) / PART;
			return p;
		}

		static final double[] COS = new double[4 * BLOCK];
		static {
			for (int i = 0; i < COS.length; i++) {
				COS[i] = Math.cos(Math.PI * i / (2 * BLOCK));
			}
		}

		/** Codes du plancher (norme Vorbis, 7.2.4), et la courbe exacte que le lecteur dessinera. */
		int[] floor(int[] y, int[] codes) {
			boolean[] used = new boolean[xs.length];
			int[] fin = new int[xs.length];
			codes[0] = fin[0] = y[0];
			codes[1] = fin[1] = y[1];
			used[0] = used[1] = true;
			for (int i = 2; i < xs.length; i++) {
				int lo = 0;
				int hi = 1;
				for (int j = 0; j < i; j++) {
					if (xs[j] < xs[i] && xs[j] > xs[lo]) {
						lo = j;
					}
					if (xs[j] > xs[i] && xs[j] < xs[hi]) {
						hi = j;
					}
				}
				int dy = fin[hi] - fin[lo];
				int off = Math.abs(dy) * (xs[i] - xs[lo]) / (xs[hi] - xs[lo]);
				int pred = dy < 0 ? fin[lo] - off : fin[lo] + off;
				int high = 256 - pred;
				int low = pred;
				int room = Math.min(high, low) * 2;
				int d = y[i] - pred;
				if (Math.abs(d) <= 1) {
					fin[i] = pred;
					continue;
				}
				int code = d > 0 ? 2 * d : -2 * d - 1;
				if (code >= room) {
					code = high > low ? d + low : -d + high - 1;
				}
				codes[i] = code;
				fin[i] = y[i];
				used[i] = used[lo] = used[hi] = true;
			}
			int[] curve = new int[HALF];
			int lx = 0;
			int ly = fin[0];
			for (int k = 1; k < order.length; k++) {
				int i = order[k];
				if (!used[i]) {
					continue;
				}
				int hx = xs[i];
				int hy = fin[i];
				int dy = hy - ly;
				int adx = hx - lx;
				int base = dy / adx;
				int sy = dy < 0 ? base - 1 : base + 1;
				int ady = Math.abs(dy) - Math.abs(base) * adx;
				int err = 0;
				int yy = ly;
				for (int x = lx; x < hx && x < HALF; x++) {
					if (x > lx) {
						err += ady;
						if (err >= adx) {
							err -= adx;
							yy += sy;
						} else {
							yy += base;
						}
					}
					curve[x] = yy;
				}
				lx = hx;
				ly = hy;
			}
			return curve;
		}

		byte[] identification() {
			Bits b = header(1);
			b.put(0, 32);
			b.put(1, 8);
			b.put(RATE, 32);
			b.put(0, 32);
			b.put(0, 32);
			b.put(0, 32);
			b.put(11, 4);
			b.put(11, 4);
			b.put(1, 1);
			return b.bytes();
		}

		byte[] comment() {
			Bits b = header(3);
			byte[] vendor = "Arcanum".getBytes(StandardCharsets.UTF_8);
			b.put(vendor.length, 32);
			for (byte v : vendor) {
				b.put(v & 255, 8);
			}
			b.put(0, 32);
			b.put(1, 1);
			return b.bytes();
		}

		byte[] setup(int[] lengths) {
			Bits b = header(5);
			b.put(2, 8); // trois livres
			// 0 : plancher, 256 valeurs sur 8 bits
			book(b, 256);
			for (int i = 0; i < 256; i++) {
				b.put(7, 5);
			}
			b.put(0, 4);
			// 1 : classe d'une partition (0 vide, 1 codée)
			book(b, 2);
			b.put(0, 5);
			b.put(0, 5);
			b.put(0, 4);
			// 2 : valeurs du résidu, de −Q à Q
			book(b, lengths.length);
			for (int l : lengths) {
				b.put(l - 1, 5);
			}
			b.put(1, 4);
			b.put(0x80000000 | 788 << 21 | Q, 32); // −Q
			b.put(788 << 21 | 1, 32); // pas de 1
			b.put(5, 4); // valeurs sur 6 bits
			b.put(0, 1);
			for (int i = 0; i < lengths.length; i++) {
				b.put(i, 6);
			}
			b.put(0, 6);
			b.put(0, 16);
			// Plancher de type 1
			b.put(0, 6);
			b.put(1, 16);
			int parts = POSTS.length / CLASS_DIM;
			b.put(parts, 5);
			for (int i = 0; i < parts; i++) {
				b.put(0, 4);
			}
			b.put(CLASS_DIM - 1, 3);
			b.put(0, 2);
			b.put(1, 8); // livre 0
			b.put(0, 2); // multiplicateur 1
			b.put(10, 4);
			for (int x : POSTS) {
				b.put(x, 10);
			}
			// Résidu de type 1
			b.put(0, 6);
			b.put(1, 16);
			b.put(0, 24);
			b.put(HALF, 24);
			b.put(PART - 1, 24);
			b.put(1, 6);
			b.put(1, 8);
			b.put(0, 3);
			b.put(0, 1);
			b.put(1, 3);
			b.put(0, 1);
			b.put(2, 8);
			// Une association, un mode
			b.put(0, 6);
			b.put(0, 16);
			b.put(0, 1);
			b.put(0, 1);
			b.put(0, 2);
			b.put(0, 8);
			b.put(0, 8);
			b.put(0, 8);
			b.put(0, 6);
			b.put(0, 1);
			b.put(0, 16);
			b.put(0, 16);
			b.put(0, 8);
			b.put(1, 1);
			return b.bytes();
		}

		static void book(Bits b, int entries) {
			b.put(0x564342, 24);
			b.put(1, 16);
			b.put(entries, 24);
			b.put(0, 1);
			b.put(0, 1);
		}

		static Bits header(int type) {
			Bits b = new Bits();
			b.put(type, 8);
			for (char c : "vorbis".toCharArray()) {
				b.put(c, 8);
			}
			return b;
		}

		byte[] audio(Packet p, int[] lengths, int[] words) {
			Bits b = new Bits();
			b.put(0, 1);
			b.put(1, 1);
			b.put(p.codes[0], 8);
			b.put(p.codes[1], 8);
			for (int i = 2; i < p.codes.length; i++) {
				b.word(p.codes[i], 8);
			}
			for (int part = 0; part < HALF / PART; part++) {
				boolean coded = part < p.parts;
				b.word(coded ? 1 : 0, 1);
				for (int i = 0; coded && i < PART; i++) {
					int v = p.values[part * PART + i] + Q;
					b.word(words[v], lengths[v]);
				}
			}
			return b.bytes();
		}

		static int[] huffman(long[] count) {
			record Node(long n, int id, Node a, Node b) {
			}
			PriorityQueue<Node> heap = new PriorityQueue<>((p, q) -> p.n != q.n ? Long.compare(p.n, q.n) : p.id - q.id);
			for (int i = 0; i < count.length; i++) {
				heap.add(new Node(count[i], i, null, null));
			}
			int id = count.length;
			while (heap.size() > 1) {
				Node a = heap.poll();
				Node b = heap.poll();
				heap.add(new Node(a.n + b.n, id++, a, b));
			}
			int[] lengths = new int[count.length];
			List<Object[]> stack = new ArrayList<>();
			stack.add(new Object[] { heap.poll(), 0 });
			while (!stack.isEmpty()) {
				Object[] top = stack.removeLast();
				Node node = (Node) top[0];
				int depth = (Integer) top[1];
				if (node.a == null) {
					lengths[node.id] = depth;
				} else {
					stack.add(new Object[] { node.a, depth + 1 });
					stack.add(new Object[] { node.b, depth + 1 });
				}
			}
			return lengths;
		}

		/** Mots de code : chaque entrée prend le plus petit mot libre de sa longueur (norme, 3.2.1). */
		static int[] words(int[] lengths) {
			int[] words = new int[lengths.length];
			for (int i = 0; i < lengths.length; i++) {
				search:
				for (int w = 0;; w++) {
					for (int j = 0; j < i; j++) {
						int l = Math.min(lengths[i], lengths[j]);
						if (w >> (lengths[i] - l) == words[j] >> (lengths[j] - l)) {
							continue search;
						}
					}
					words[i] = w;
					break;
				}
			}
			return words;
		}
	}

	/** Bits de poids faible d'abord. */
	static final class Bits {
		private final ByteArrayOutputStream out = new ByteArrayOutputStream();
		private int current;
		private int filled;

		void put(int value, int bits) {
			for (int i = 0; i < bits; i++) {
				bit(value >>> i & 1);
			}
		}

		/** Mot de code : bit de tête d'abord. */
		void word(int value, int bits) {
			for (int i = bits - 1; i >= 0; i--) {
				bit(value >>> i & 1);
			}
		}

		private void bit(int b) {
			current |= b << filled;
			if (++filled == 8) {
				out.write(current);
				current = 0;
				filled = 0;
			}
		}

		byte[] bytes() {
			if (filled > 0) {
				out.write(current);
				current = 0;
				filled = 0;
			}
			return out.toByteArray();
		}
	}

	static final class Ogg {
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		private int sequence;

		void page(List<byte[]> packets, long granule, int flags) {
			ByteArrayOutputStream lacing = new ByteArrayOutputStream();
			ByteArrayOutputStream body = new ByteArrayOutputStream();
			for (byte[] p : packets) {
				int left = p.length;
				while (left >= 255) {
					lacing.write(255);
					left -= 255;
				}
				lacing.write(left);
				body.writeBytes(p);
			}
			if (lacing.size() > 255) {
				throw new IllegalStateException("page trop longue");
			}
			Bits h = new Bits();
			for (char c : "OggS".toCharArray()) {
				h.put(c, 8);
			}
			h.put(0, 8);
			h.put(flags, 8);
			h.put((int) granule, 32);
			h.put((int) (granule >>> 32), 32);
			h.put(0x5A17, 32);
			h.put(sequence++, 32);
			h.put(0, 32);
			h.put(lacing.size(), 8);
			ByteArrayOutputStream page = new ByteArrayOutputStream();
			page.writeBytes(h.bytes());
			page.writeBytes(lacing.toByteArray());
			page.writeBytes(body.toByteArray());
			byte[] all = page.toByteArray();
			int crc = 0;
			for (byte b : all) {
				crc ^= (b & 255) << 24;
				for (int i = 0; i < 8; i++) {
					crc = crc < 0 ? crc << 1 ^ 0x04C11DB7 : crc << 1;
				}
			}
			for (int i = 0; i < 4; i++) {
				all[22 + i] = (byte) (crc >>> 8 * i);
			}
			out.writeBytes(all);
		}
	}
}
