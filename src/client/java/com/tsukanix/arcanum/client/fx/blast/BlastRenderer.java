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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.joml.Vector3f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.client.fx.ScreenFxClient;
import com.tsukanix.arcanum.fx.BlastCloud;
import com.tsukanix.arcanum.network.BlastPayload;
import com.tsukanix.arcanum.network.ScreenFxPayload;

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
	private static long cpuNanos;
	private static volatile long workNanos;
	/** Calcule les sprites : un seul fil à nous, donc le rendu du jeu n'attend jamais la fumée. */
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "arcanum-smoke");
		thread.setDaemon(true);
		return thread;
	});
	private static SmokeBatch batch;
	/** Image dessinée, et image en cours de calcul (elles s'échangent). */
	private static SmokeBatch.Frame front;
	private static SmokeBatch.Frame back;
	private static Future<?> job;
	private static Vec3 eye = Vec3.ZERO;
	private static boolean fresh;
	private static ClientLevel level;
	private static Quality quality = Quality.MEDIUM;

	private static final class Blast {
		final BlastPayload info;
		final MushroomCloud cloud;
		final ShockRing ring;
		/** L'onde a-t-elle déjà atteint ce joueur ? */
		boolean passed;
		/** Âge affiché, en ticks. */
		double age = -1;

		Blast(BlastPayload info) {
			this.info = info;
			this.cloud = new MushroomCloud(info.seed());
			this.ring = new ShockRing(info.x(), info.y(), info.z());
		}
	}

	private BlastRenderer() {
	}

	/** Branche la réception ({@code BlastPayload}), la préparation des textures et le dessin des explosions. */
	public static void init() {
		loadConfig();
		ClientPlayNetworking.registerGlobalReceiver(BlastPayload.TYPE, (payload, context) -> receive(payload));
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> SmokeTexture.preload());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(BlastRenderer::clear));
		LevelExtractionEvents.END_EXTRACTION.register(context -> {
			long t0 = System.nanoTime();
			extract(context);
			cpuNanos = System.nanoTime() - t0;
		});
		LevelRenderEvents.BEFORE_RENDER_PASS.register(context -> {
			if (batch != null && fresh) {
				long t0 = System.nanoTime();
				fresh = false;
				batch.upload(front);
				cpuNanos += System.nanoTime() - t0;
			}
		});
		// Fin de la passe principale : le ciel, le relief, l'eau et les nuages y sont déjà, avec leur profondeur.
		LevelRenderEvents.END_MAIN.register(context -> {
			if (batch != null) {
				batch.draw(context.renderPass(), (float) (front.camX - eye.x), (float) (front.camY - eye.y), (float) (front.camZ - eye.z));
			}
		});
	}

	/** Finesse de la fumée, lue dans {@code arcanum-client.properties}. */
	public static Quality quality() {
		return quality;
	}

	/** Change la finesse de la fumée pour les prochaines explosions (utile au laboratoire). */
	public static void setQuality(Quality q) {
		quality = q;
	}

	/** Oublie toutes les explosions (sortie du monde, captures de test). */
	public static void clear() {
		BLASTS.clear();
	}

	/** Sprites du dernier lot dessiné (mesures). */
	public static int sprites() {
		return front == null ? 0 : front.sprites;
	}

	/** Temps de calcul de la dernière image par le fil de la fumée, en ns (mesures). */
	public static long workNanos() {
		return workNanos;
	}

	/** Temps pris au fil de rendu par la fumée à la dernière image, en ns (mesures). */
	public static long cpuNanos() {
		return cpuNanos;
	}

	/** Sprites de l'onde de choc à la dernière image (mesures). */
	public static int ringSprites() {
		return front == null ? 0 : front.ring;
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
			front = new SmokeBatch.Frame();
			back = new SmokeBatch.Frame();
		}
		eye = context.camera().position();
		float partial = context.deltaTracker().getGameTimeDeltaPartialTick(false);
		float step = context.deltaTracker().getGameTimeDeltaTicks();
		BLASTS.removeIf(b -> b.age >= BlastCloud.LIFE_TICKS);
		for (Blast b : BLASTS) {
			double target = Math.max(0, level.getGameTime() - b.info.start() + partial);
			if (b.age < 0 || Math.abs(target - b.age) > 15) {
				b.age = target;
			} else {
				b.age += step;
				b.age += (target - b.age) * Math.min(1, step * 0.08); // recalage doux
			}
			passing(b, Math.hypot(b.info.x() - eye.x, b.info.z() - eye.z));
		}
		// L'image calculée depuis la dernière fois est prête : on la montre et on lance la suivante. Elle a une image de
		// retard, compensée au dessin par le déplacement de la caméra. Pas prête (très rare) : on garde l'ancienne.
		if (job != null) {
			if (!job.isDone()) {
				return;
			}
			finish();
		}
		if (BLASTS.isEmpty()) {
			if (front.sprites > 0) {
				start(context, List.of(), partial); // une dernière image, vide
			}
			return;
		}
		List<Seen> seen = new ArrayList<>(BLASTS.size());
		for (Blast b : BLASTS) {
			seen.add(new Seen(b, b.age / 20.0));
		}
		start(context, seen, partial);
	}

	/** Une explosion et son âge, en secondes, pour l'image à calculer. */
	private record Seen(Blast blast, double age) {
	}

	private static void finish() {
		try {
			job.get();
			SmokeBatch.Frame done = back;
			back = front;
			front = done;
			fresh = true;
		} catch (ExecutionException e) {
			Arcanum.LOGGER.error("Fumée du Soleil volé arrêtée", e.getCause());
			BLASTS.clear();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		job = null;
	}

	/** Lance le calcul d'une image. Tout ce qui vient du rendu est lu ici ; le fil de la fumée ne lit que les hauteurs du sol. */
	private static void start(LevelExtractionContext context, List<Seen> seen, float partial) {
		LevelRenderState state = context.levelState();
		Vector3f forward = new Vector3f(context.camera().forwardVector());
		Quality q = quality;
		batch.begin(forward, state.cameraRenderState.depthFar, q.blend);
		light(state, partial);
		SmokeBatch.Frame out = back;
		Vec3 camera = eye;
		ClientLevel world = level;
		job = WORKER.submit(() -> {
			long t0 = System.nanoTime();
			out.camX = camera.x;
			out.camY = camera.y;
			out.camZ = camera.z;
			out.ring = 0;
			for (Seen s : seen) {
				BlastPayload info = s.blast.info;
				double x = info.x() - camera.x;
				double y = info.y() - camera.y;
				double z = info.z() - camera.z;
				float far = (float) Math.clamp((Math.sqrt(x * x + z * z) - LOD_NEAR) / (LOD_FAR - LOD_NEAR), 0, 1);
				s.blast.cloud.emit(batch, s.age, x, y, z, info.height(), q.detail * Mth.lerp(far, 1F, LOD_SHARE));
				out.ring += s.blast.ring.emit(batch, world, s.age, camera.x, camera.y, camera.z, forward, q.detail);
			}
			batch.write(out);
			workNanos = System.nanoTime() - t0;
		});
	}

	/** Le front atteint le joueur : secousse et bouffée de poussière, plus faibles avec la distance. */
	private static void passing(Blast b, double distance) {
		double front = BlastCloud.waveRadius(b.age / 20.0);
		if (b.passed || front < distance) {
			return;
		}
		b.passed = true;
		if (distance > 1000 || front - distance > BlastCloud.WAVE_SPEED) {
			return; // hors de portée, ou explosion apprise bien après le passage de l'onde
		}
		float k = (float) Math.pow(1 - distance / 1000, 1.5);
		ScreenFxClient.play(new ScreenFxPayload(ScreenFxPayload.SHAKE, 0.25F + 2.2F * k, 0, 12 + (int) (14 * k)));
		ScreenFxClient.play(new ScreenFxPayload(ScreenFxPayload.VIGNETTE, 0.15F + 0.65F * k, 0xB59A78, 6 + (int) (10 * k)));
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
