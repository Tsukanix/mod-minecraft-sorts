package com.tsukanix.arcanum.client.fx;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.network.ScreenFxPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/**
 * Effets à l'écran reçus du serveur : secousse (appliquée à la caméra par CameraMixin), flash, bords assombris et voile (HUD).
 *
 * <p>Voile (vague 7) : il couvre l'écran au moins le temps demandé, puis tant que le jeu reconstruit l'affichage des
 * blocs (file de compilation des sections non vide, ou vide depuis moins de {@link #VEIL_QUIET} ticks), au plus
 * {@link #VEIL_MAX_WAIT} ticks de plus, puis il se lève en {@link #VEIL_FADE} ticks.
 * Réglage d'accessibilité : {@code config/arcanum-client.properties}, {@code screenEffects=1.0} (0 = coupés).
 */
public final class ScreenFxClient {
	private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("arcanum-client.properties");
	private static float intensity = 1F;
	static final int VEIL_QUIET = 10;
	static final int VEIL_MAX_WAIT = 160;
	static final int VEIL_FADE = 30;

	private static float shakeDegrees;
	private static int shakeLeft;
	private static int shakeTotal;
	private static float flashAlpha;
	private static int flashColor = 0xFFFFFF;
	private static float vignetteStrength;
	private static int vignetteLeft;
	private static int vignetteColor;
	private static float veilAlpha;
	private static float veilTarget;
	private static int veilColor = 0xFFFFFF;
	private static int veilHold;
	private static int veilWait;
	private static int veilQuiet;
	private static int clock;
	private static float speedStrength;
	private static int speedLeft;
	private static int speedColor = 0xFFFFFF;
	/** Lignes de vitesse : nombre de rayons et de points par rayon. */
	private static final int SPEED_RAYS = 36;
	private static final int SPEED_DOTS = 22;

	private ScreenFxClient() {
	}

	/** Lit les réglages du client, puis branche la réception et le dessin des effets d'écran. */
	public static void init() {
		loadConfig();
		ClientPlayNetworking.registerGlobalReceiver(ScreenFxPayload.TYPE, (payload, context) -> play(payload));
		ClientTickEvents.END_CLIENT_TICK.register(ScreenFxClient::tick);
		HudElementRegistry.addFirst(Arcanum.id("screen_fx"), ScreenFxClient::extract);
	}

	/** Joue cet effet ; aussi appelé par le client lui-même (passage de l'onde du Soleil volé). */
	public static void play(ScreenFxPayload p) {
		float s = p.strength() * intensity;
		if (s <= 0.001F) {
			return;
		}
		switch (p.kind()) {
			case ScreenFxPayload.SHAKE -> {
				if (s >= shakeDegrees * shakeLeft / (float) Math.max(1, shakeTotal)) {
					shakeDegrees = Math.min(3F, s);
					shakeLeft = shakeTotal = Math.max(1, p.ticks());
				}
			}
			case ScreenFxPayload.FLASH -> {
				flashAlpha = Math.min(0.85F, Math.max(flashAlpha, s));
				flashColor = p.color();
			}
			case ScreenFxPayload.VIGNETTE -> {
				vignetteStrength = Math.min(0.9F, Math.max(vignetteStrength, s));
				vignetteColor = p.color();
				vignetteLeft = Math.max(vignetteLeft, p.ticks());
			}
			case ScreenFxPayload.SPEED -> {
				speedStrength = Math.min(1F, Math.max(speedStrength, s));
				speedColor = p.color();
				speedLeft = Math.max(speedLeft, p.ticks());
			}
			case ScreenFxPayload.VEIL -> {
				veilTarget = Math.min(0.97F, Math.max(veilTarget, s));
				veilColor = p.color();
				veilHold = Math.max(veilHold, p.ticks());
				veilWait = 0;
				veilQuiet = 0;
			}
			default -> {
			}
		}
	}

	private static void tick(Minecraft client) {
		clock++;
		tickVeil(client);
		if (shakeLeft > 0) {
			shakeLeft--;
		}
		flashAlpha = Math.max(0F, flashAlpha - 0.11F);
		if (speedLeft > 0) {
			speedLeft--;
		} else {
			speedStrength = Math.max(0F, speedStrength - 0.12F);
		}
		if (vignetteLeft > 0) {
			vignetteLeft--;
		} else {
			vignetteStrength = Math.max(0F, vignetteStrength - 0.05F);
		}
	}

	/** Le voile tient tant que le jeu reconstruit l'affichage des blocs, puis se lève. */
	private static void tickVeil(Minecraft client) {
		if (veilTarget <= 0F) {
			return;
		}
		boolean queueEmpty = client.levelRenderer == null || client.levelRenderer.hasRenderedAllSections();
		veilQuiet = queueEmpty ? veilQuiet + 1 : 0;
		boolean hold = veilHold > 0;
		if (hold) {
			veilHold--;
		} else if (veilQuiet < VEIL_QUIET && veilWait < VEIL_MAX_WAIT) {
			veilWait++;
			hold = true; // les blocs ne sont pas encore tous affichés
		}
		if (hold) {
			veilAlpha = Math.min(veilTarget, veilAlpha + 0.34F);
			return;
		}
		veilAlpha -= veilTarget / VEIL_FADE;
		if (veilAlpha <= 0F) {
			veilAlpha = 0F;
			veilTarget = 0F;
		}
	}

	/** Décalage {lacet, tangage} en degrés pour cette image, ou null sans secousse. */
	public static float[] shake(float partialTicks) {
		if (shakeLeft <= 0 || shakeDegrees <= 0) {
			return null;
		}
		float t = clock + partialTicks;
		float fade = (shakeLeft - partialTicks) / (float) shakeTotal;
		float a = shakeDegrees * Math.max(0F, fade);
		// Somme de sinus à fréquences sans rapport simple : tremblement irrégulier, sans aléatoire par image.
		float yaw = a * (Mth.sin(t * 2.3F) * 0.6F + Mth.sin(t * 5.1F + 1.3F) * 0.4F);
		float pitch = a * (Mth.sin(t * 2.9F + 0.7F) * 0.6F + Mth.sin(t * 4.3F + 2.1F) * 0.4F);
		return new float[] {yaw, pitch};
	}

	private static void extract(GuiGraphicsExtractor g) {
		int w = g.guiWidth();
		int h = g.guiHeight();
		if (vignetteStrength > 0.01F) {
			int rgb = vignetteColor & 0xFFFFFF;
			int bands = 10;
			int depthX = w / 5;
			int depthY = h / 5;
			for (int i = 0; i < bands; i++) {
				float k = 1F - i / (float) bands;
				int alpha = (int) (vignetteStrength * 255 * k * k * 0.35F);
				if (alpha <= 0) {
					continue;
				}
				int col = (alpha << 24) | rgb;
				int dx = depthX * i / bands;
				int dy = depthY * i / bands;
				int sx = Math.max(1, depthX / bands);
				int sy = Math.max(1, depthY / bands);
				g.fill(dx, dy, w - dx, dy + sy, col); // haut
				g.fill(dx, h - dy - sy, w - dx, h - dy, col); // bas
				g.fill(dx, dy + sy, dx + sx, h - dy - sy, col); // gauche
				g.fill(w - dx - sx, dy + sy, w - dx, h - dy - sy, col); // droite
			}
		}
		if (speedStrength > 0.01F) {
			extractSpeedLines(g, w, h);
		}
		if (veilAlpha > 0.01F) {
			g.fill(0, 0, w, h, ((int) (veilAlpha * 255) << 24) | (veilColor & 0xFFFFFF));
		}
		if (flashAlpha > 0.01F) {
			g.fill(0, 0, w, h, ((int) (flashAlpha * 255) << 24) | (flashColor & 0xFFFFFF));
		}
	}

	/**
	 * Lignes de vitesse : des rayons qui partent des bords vers le centre, en points de plus en plus fins et transparents.
	 * Chaque rayon change de longueur et de place à chaque tick (scintillement), le centre de l'écran reste libre.
	 */
	private static void extractSpeedLines(GuiGraphicsExtractor g, int w, int h) {
		int rgb = speedColor & 0xFFFFFF;
		float cx = w / 2F;
		float cy = h / 2F;
		float reach = (float) Math.sqrt(cx * cx + cy * cy);
		for (int i = 0; i < SPEED_RAYS; i++) {
			// Pseudo-hasard stable pendant un tick : angle, longueur et épaisseur de chaque rayon.
			int seed = i * 73 + clock * 31;
			float jitter = ((seed * 1103515245 + 12345) >>> 16 & 0xFF) / 255F;
			float a = (float) (i * Math.PI * 2 / SPEED_RAYS + jitter * 0.25F);
			float len = 0.18F + 0.3F * jitter * speedStrength;
			float dx = Mth.cos(a);
			float dy = Mth.sin(a);
			int thick = jitter > 0.6F ? 2 : 1;
			for (int k = 0; k < SPEED_DOTS; k++) {
				float f = k / (float) SPEED_DOTS; // 0 = bord, 1 = bout du rayon
				float r = reach * (1F - len * f);
				int x = (int) (cx + dx * r);
				int y = (int) (cy + dy * r);
				int alpha = (int) (speedStrength * 200 * (1F - f) * (0.55F + 0.45F * jitter));
				if (alpha <= 2 || x < -2 || y < -2 || x > w + 2 || y > h + 2) {
					continue;
				}
				g.fill(x, y, x + thick + 1, y + thick, (alpha << 24) | rgb);
			}
		}
	}

	private static void loadConfig() {
		Properties props = new Properties();
		try {
			if (Files.exists(CONFIG)) {
				try (Reader r = Files.newBufferedReader(CONFIG)) {
					props.load(r);
				}
			}
			intensity = Math.clamp(Float.parseFloat(props.getProperty("screenEffects", "1.0")), 0F, 1F);
			if (!Files.exists(CONFIG)) {
				props.setProperty("screenEffects", "1.0");
				try (Writer wr = Files.newBufferedWriter(CONFIG)) {
					props.store(wr, "Arcanum (client) : screenEffects = intensité des secousses, flashs et bords assombris, de 0 (coupés) à 1");
				}
			}
		} catch (IOException | NumberFormatException e) {
			Arcanum.LOGGER.warn("Réglages client d'Arcanum illisibles ({}), valeurs par défaut", CONFIG, e);
			intensity = 1F;
		}
	}
}
