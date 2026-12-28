package com.tsukanix.arcanum.client.lantern;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.lantern.Lanterns;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * La lumière des lanternes portées. Refaire les tronçons à chaque pas coûterait cher : ici la carte graphique ajoute la lumière en
 * dessinant le sol, et rien n'est reconstruit. Les positions voyagent dans le bloc de réglages que le jeu envoie déjà à chaque image.
 *
 * <p>Le nuanceur du terrain est complété au chargement, pas remplacé : si un pack de ressources apporte le sien et que la ligne visée n'y
 * est plus, le sol n'est pas éclairé et tout le reste marche. Les créatures et les blocs animés passent par {@link #level}.
 */
public final class LanternLights {
	/** Lanternes dessinées en même temps, les plus proches d'abord. */
	private static final int MAX = 8;
	private static final int VEC4_BYTES = 16;
	/** Place prise à la suite des réglages du jeu : deux vecteurs par lanterne. */
	public static final int BYTES = MAX * 2 * VEC4_BYTES;
	/** Au-delà, la lumière d'un autre joueur ne se voit plus. */
	private static final double SEEN = 96 * 96;
	/** Hauteur de la lanterne sur le joueur. */
	private static final double HEIGHT = 0.6;
	private static final int FULL = 15;

	private static final String GLOBALS = "shaders/include/globals.glsl";
	private static final String GLOBALS_END = "int UseRgss;\n};";
	private static final String TERRAIN = "shaders/core/terrain.vsh";
	private static final String TERRAIN_LIGHT = "sample_lightmap(Sampler2, vertexData.UV2)";

	private record Source(Player bearer, Vec3 at, Lanterns.Light light) {
	}

	/** Refaite à chaque tick, jamais modifiée : d'autres fils d'exécution la lisent. */
	private static volatile List<Source> sources = List.of();

	private LanternLights() {
	}

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(LanternLights::collect);
	}

	private static void collect(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			sources = List.of();
			return;
		}
		List<Source> found = new ArrayList<>();
		for (Player p : mc.level.players()) {
			Lanterns.Light light = p.distanceToSqr(mc.player) < SEEN ? Lanterns.light(p) : null;
			if (light != null) {
				found.add(new Source(p, p.position().add(0, p.getBbHeight() * HEIGHT, 0), light));
			}
		}
		if (found.size() > MAX) {
			found.sort(Comparator.comparingDouble(s -> s.bearer.distanceToSqr(mc.player)));
			found = found.subList(0, MAX);
		}
		sources = List.copyOf(found);
	}

	/** La lumière de bloc à cet endroit (0 à 15) : celle du monde, ou celle d'une lanterne si elle est plus forte. */
	public static int level(int block, BlockPos pos) {
		int best = block;
		for (Source s : sources) {
			double d = Math.sqrt(pos.distToCenterSqr(s.at));
			best = Math.max(best, (int) Math.round(FULL * (1 - d / s.light.range())));
		}
		return best;
	}

	/** Écrit les lanternes à la suite des réglages de l'image, par rapport à la caméra. Une portée nulle ferme la liste. */
	public static void write(Std140Builder out, Vec3 camera, float partialTicks) {
		List<Source> now = sources;
		for (int i = 0; i < MAX; i++) {
			if (i >= now.size()) {
				out.putVec4(0, 0, 0, 0).putVec4(0, 0, 0, 0);
				continue;
			}
			Source s = now.get(i);
			Vec3 at = s.bearer.getPosition(partialTicks).add(0, s.bearer.getBbHeight() * HEIGHT, 0).subtract(camera);
			int c = s.light.color();
			out.putVec4((float) at.x, (float) at.y, (float) at.z, s.light.range())
				.putVec4((c >> 16 & 0xFF) / 255F, (c >> 8 & 0xFF) / 255F, (c & 0xFF) / 255F, 0);
		}
	}

	/** Complète un nuanceur du jeu au chargement ; les autres passent sans changement. */
	public static String patch(String path, String source) {
		return switch (path) {
			case GLOBALS -> replace(path, source, GLOBALS_END, """
				int UseRgss;
				    vec4 ArcanumLanterns[%d];
				};

				#define ARCANUM_LANTERNS

				// lit : lumière du monde ; la lanterne ne remplit que ce qui manque, donc rien ne change en plein jour
				vec4 arcanum_lanterns(vec3 pos, vec4 lit) {
				    for (int i = 0; i < %d; i++) {
				        vec4 at = ArcanumLanterns[i * 2];
				        if (at.w <= 0.0) {
				            break;
				        }
				        float near = max(0.0, 1.0 - distance(pos, at.xyz) / at.w);
				        lit.rgb += max(vec3(0.0), 1.0 - lit.rgb) * ArcanumLanterns[i * 2 + 1].rgb * (near * (1.6 - 0.6 * near));
				    }
				    return lit;
				}
				""".formatted(MAX * 2, MAX).stripTrailing());
			case TERRAIN -> replace(path, source, TERRAIN_LIGHT, "ARCANUM_LIT(pos, " + TERRAIN_LIGHT + ")")
				.replaceFirst("void main\\(\\) \\{", """
					#ifdef ARCANUM_LANTERNS
					#define ARCANUM_LIT(pos, lit) arcanum_lanterns(pos, lit)
					#else
					#define ARCANUM_LIT(pos, lit) (lit)
					#endif

					void main() {""");
			default -> source;
		};
	}

	private static String replace(String path, String source, String from, String to) {
		String text = source.replace("\r\n", "\n");
		if (!text.contains(from)) {
			Arcanum.LOGGER.warn("Lanternes : {} a changé (pack de ressources ?), le sol ne sera pas éclairé.", path);
		}
		return text.replace(from, to);
	}
}
