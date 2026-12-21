package com.tsukanix.arcanum.client.fx.blast;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import org.joml.Vector3f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.BlastCloud;
import com.tsukanix.arcanum.network.BlastPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;

/**
 * Explosions du Soleil volé vues par ce client : reçoit {@link BlastPayload}, tient l'horloge de chaque explosion et fait
 * dessiner la fumée. L'âge avance à chaque image (jamais par à-coups d'un tick) et se recale en douceur sur le serveur.
 *
 * <p>Réglage : {@code config/arcanum-client.properties}, {@code smokeQuality=low|medium|high} (medium par défaut).
 */
public final class BlastRenderer {
	/** Niveaux de détail : part des sprites dessinés, et mélange des images de l'animation. */
	public enum Quality {
		LOW(0.42F, false), MEDIUM(0.75F, true), HIGH(1F, true);

		final float detail;
		final boolean blend;

		Quality(float detail, boolean blend) {
			this.detail = detail;
			this.blend = blend;
		}
	}

	private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("arcanum-client.properties");
	private static final String KEY = "smokeQuality";
	/** De loin, on enlève peu à peu des sprites, jusqu'à cette part, à partir de ces distances. */
	private static final double LOD_NEAR = 450;
	private static final double LOD_FAR = 1100;
	private static final float LOD_SHARE = 0.70F;

	private static final List<Blast> BLASTS = new ArrayList<>();
	private static SmokeBatch batch;
	private static ClientLevel level;
	private static Quality quality = Quality.MEDIUM;

	private static final class Blast {
		final BlastPayload info;
		final MushroomCloud cloud;
		/** Âge affiché, en ticks. */
		double age = -1;

		Blast(BlastPayload info) {
			this.info = info;
			this.cloud = new MushroomCloud(info.seed());
		}
	}

	private BlastRenderer() {
	}

	public static void init() {
		loadConfig();
		ClientPlayNetworking.registerGlobalReceiver(BlastPayload.TYPE, (payload, context) -> receive(payload));
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> SmokeTexture.preload());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(BlastRenderer::clear));
		LevelExtractionEvents.END_EXTRACTION.register(BlastRenderer::extract);
		LevelRenderEvents.BEFORE_RENDER_PASS.register(context -> {
			if (batch != null) {
				batch.upload();
			}
		});
		// Fin de la passe principale : le ciel, le relief, l'eau et les nuages y sont déjà, avec leur profondeur.
		LevelRenderEvents.END_MAIN.register(context -> {
			if (batch != null) {
				batch.draw(context.renderPass());
			}
		});
	}

	public static Quality quality() {
		return quality;
	}

	public static void setQuality(Quality q) {
		quality = q;
	}

	/** Oublie toutes les explosions (sortie du monde, captures de test). */
	public static void clear() {
		BLASTS.clear();
	}

	/** Sprites du dernier lot dessiné (mesures). */
	public static int sprites() {
		return batch == null ? 0 : batch.sprites();
	}

	private static void receive(BlastPayload payload) {
		// Le serveur peut redire une explosion (joueur réapparu) : on garde celle qui tourne déjà.
		if (BLASTS.stream().noneMatch(b -> b.info.id() == payload.id())) {
			BLASTS.add(new Blast(payload));
		}
	}

	private static void extract(LevelExtractionContext context) {
		if (level != context.level()) {
			level = context.level();
			BLASTS.removeIf(b -> Math.abs(level.getGameTime() - b.info.start()) > BlastCloud.LIFE_TICKS || b.age >= 0); // autre dimension
		}
		if (batch == null) {
			if (BLASTS.isEmpty()) {
				return;
			}
			batch = new SmokeBatch();
		}
		LevelRenderState state = context.levelState();
		float partial = context.deltaTracker().getGameTimeDeltaPartialTick(false);
		float step = context.deltaTracker().getGameTimeDeltaTicks();
		Vector3f forward = new Vector3f(context.camera().forwardVector());
		batch.begin(forward, state.cameraRenderState.depthFar, quality.blend);
		if (BLASTS.isEmpty()) {
			return;
		}
		light(state, partial);
		Vec3 camera = context.camera().position();
		BLASTS.removeIf(b -> b.age >= BlastCloud.LIFE_TICKS);
		for (Blast b : BLASTS) {
			double target = Math.max(0, level.getGameTime() - b.info.start() + partial);
			if (b.age < 0 || Math.abs(target - b.age) > 15) {
				b.age = target;
			} else {
				b.age += step;
				b.age += (target - b.age) * Math.min(1, step * 0.08); // recalage doux
			}
			double x = b.info.x() - camera.x;
			double y = b.info.y() - camera.y;
			double z = b.info.z() - camera.z;
			double distance = Math.sqrt(x * x + z * z);
			float far = (float) Math.clamp((distance - LOD_NEAR) / (LOD_FAR - LOD_NEAR), 0, 1);
			float detail = quality.detail * Mth.lerp(far, 1F, LOD_SHARE);
			b.cloud.emit(batch, b.age / 20.0, x, y, z, b.info.height(), detail);
		}
	}

	/** Lumière du moment : vrai soleil, ciel, pluie ; la nuit, il ne reste que la lune et la chaleur du nuage. */
	private static void light(LevelRenderState state, float partial) {
		SmokeBatch.Light light = batch.light;
		var fog = state.cameraRenderState.fogData.color;
		light.haze.set(fog.x, fog.y, fog.z);
		light.night = 0F;
		if (state.skyRenderState.skybox != DimensionType.Skybox.OVERWORLD) {
			light.sun.set(0, 1, 0);
			light.sunColor.set(0.35F, 0.33F, 0.32F);
			light.skyColor.set(0.40F, 0.38F, 0.38F);
			light.groundColor.set(0.28F, 0.25F, 0.24F);
			return;
		}
		float angle = state.skyRenderState.sunAngle;
		float height = Mth.cos(angle);
		light.sun.set(-Mth.sin(angle), height, 0F);
		float day = SmokeBatch.smooth((height + 0.10F) / 0.35F);
		float low = 1F - SmokeBatch.smooth((height - 0.05F) / 0.40F); // soleil rasant : lumière dorée
		float clear = 1F - 0.55F * level.getRainLevel(partial);
		light.sunColor.set(0.46F, 0.43F - 0.10F * low, 0.38F - 0.18F * low).mul(day * clear);
		light.skyColor.set(0.98F, 0.95F - 0.05F * low, 0.92F - 0.12F * low).mul(day * (0.55F + 0.45F * clear));
		light.groundColor.set(0.88F, 0.78F, 0.68F - 0.08F * low).mul(day * (0.55F + 0.45F * clear));
		float night = 1F - day;
		light.night = night;
		if (height < 0) {
			light.sun.negate(); // la lune
		}
		light.sunColor.add(0.045F * night, 0.055F * night, 0.085F * night);
		light.skyColor.add(0.030F * night, 0.036F * night, 0.058F * night);
		light.groundColor.add(0.016F * night, 0.018F * night, 0.028F * night);
	}

	private static void loadConfig() {
		Properties props = new Properties();
		try {
			if (Files.exists(CONFIG)) {
				try (Reader r = Files.newBufferedReader(CONFIG)) {
					props.load(r);
				}
			}
			String value = props.getProperty(KEY);
			if (value != null) {
				quality = Quality.valueOf(value.trim().toUpperCase(Locale.ROOT));
				return;
			}
			props.setProperty(KEY, "medium");
			try (Writer w = Files.newBufferedWriter(CONFIG)) {
				props.store(w, "Arcanum (client) : screenEffects = intensité des secousses, flashs et bords assombris, de 0 (coupés) à 1 ;"
					+ " smokeQuality = fumée du Soleil volé, low, medium ou high");
			}
		} catch (IOException | IllegalArgumentException e) {
			Arcanum.LOGGER.warn("Réglage {} illisible dans {} : medium", KEY, CONFIG, e);
		}
	}
}
