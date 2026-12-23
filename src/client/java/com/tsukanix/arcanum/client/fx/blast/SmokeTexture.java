package com.tsukanix.arcanum.client.fx.blast;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;

import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.tsukanix.arcanum.Arcanum;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/**
 * Les 4 volutes de fumée animées (tools/textures/FumeeSoleil.java), réunies dans une seule texture de 4096 x 4096 : tous
 * les sprites se dessinent en un seul appel, bien triés, quelle que soit leur volute. Les PNG et les mipmaps sont préparés
 * hors du fil de rendu, puis envoyés à la carte graphique une planche par image, sans à-coup.
 */
final class SmokeTexture {
	static final int BILLOWS = 4;
	static final int FRAMES = 16;
	/** Images par côté de la texture complète (2 x 2 planches de 4 x 4 images). */
	private static final int CELLS = 8;
	private static final int SHEET = 2048;
	private static final int MIPS = 7;

	private static GpuTexture texture;
	private static GpuTextureView view;
	private static CompletableFuture<ByteBuffer[][]> loading;
	private static int uploaded;

	private SmokeTexture() {
	}

	/** Coin gauche (u) d'une image, de 0 à 1. */
	static float u(int billow, int frame) {
		return ((billow & 1) * 4 + (frame & 3)) / (float) CELLS;
	}

	static float v(int billow, int frame) {
		return ((billow >> 1) * 4 + (frame >> 2)) / (float) CELLS;
	}

	static final float CELL = 1F / CELLS;

	/** Commence à préparer la texture (à l'entrée dans un monde) ; sans effet si c'est déjà fait. */
	static void preload() {
		if (loading == null && view == null) {
			uploaded = 0;
			loading = CompletableFuture.supplyAsync(SmokeTexture::read, Util.backgroundExecutor());
		}
	}

	/** La texture si elle est prête, sinon null. Fil de rendu, hors de toute passe de rendu. */
	static GpuTextureView prepare() {
		if (view != null) {
			return view;
		}
		preload();
		if (!loading.isDone()) {
			return null;
		}
		if (loading.isCompletedExceptionally()) {
			if (uploaded == 0) {
				uploaded = -1; // une seule ligne dans le journal
				loading.whenComplete((ok, e) -> Arcanum.LOGGER.error("Textures de fumée illisibles : pas de champignon", e));
			}
			return null;
		}
		if (texture == null) {
			texture = RenderSystem.getDevice().createTexture(() -> "arcanum smoke", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
				GpuFormat.RGBA8_UNORM, SHEET * 2, SHEET * 2, 1, MIPS);
		}
		ByteBuffer[] mips = loading.join()[uploaded];
		var encoder = RenderSystem.getDevice().createCommandEncoder();
		for (int m = 0; m < MIPS; m++) {
			int size = SHEET >> m;
			encoder.writeToTexture(texture, mips[m], m, 0, (uploaded & 1) * size, (uploaded >> 1) * size, size, size);
			MemoryUtil.memFree(mips[m]);
		}
		if (++uploaded < BILLOWS) {
			return null;
		}
		view = RenderSystem.getDevice().createTextureView(texture);
		loading = null;
		return view;
	}

	private static ByteBuffer[][] read() {
		ByteBuffer[][] all = new ByteBuffer[BILLOWS][];
		for (int b = 0; b < BILLOWS; b++) {
			Identifier id = Arcanum.id("textures/fx/smoke/billow_" + b + ".png");
			try (InputStream in = Minecraft.getInstance().getResourceManager().open(id); NativeImage image = NativeImage.read(in)) {
				if (image.getWidth() != SHEET || image.getHeight() != SHEET) {
					throw new IOException(id + " : " + SHEET + " x " + SHEET + " attendu");
				}
				all[b] = mips(image);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		return all;
	}

	/** Réductions successives ; le gris est pondéré par la transparence, pour que les bords ne foncent pas de loin. */
	private static ByteBuffer[] mips(NativeImage image) {
		int n = SHEET * SHEET;
		byte[] gray = new byte[n];
		byte[] alpha = new byte[n];
		ByteBuffer pixels = image.getPixelBytes();
		for (int i = 0; i < n; i++) {
			gray[i] = pixels.get(i * 4);
			alpha[i] = pixels.get(i * 4 + 3);
		}
		ByteBuffer[] out = new ByteBuffer[MIPS];
		int size = SHEET;
		for (int m = 0; m < MIPS; m++) {
			if (m > 0) {
				int half = size / 2;
				byte[] g2 = new byte[half * half];
				byte[] a2 = new byte[half * half];
				for (int y = 0; y < half; y++) {
					for (int x = 0; x < half; x++) {
						int sumA = 0;
						int sumG = 0;
						int plain = 0;
						for (int k = 0; k < 4; k++) {
							int i = (y * 2 + (k >> 1)) * size + x * 2 + (k & 1);
							int a = alpha[i] & 255;
							int g = gray[i] & 255;
							sumA += a;
							sumG += g * a;
							plain += g;
						}
						g2[y * half + x] = (byte) (sumA > 0 ? sumG / sumA : plain / 4);
						a2[y * half + x] = (byte) ((sumA + 2) / 4);
					}
				}
				gray = g2;
				alpha = a2;
				size = half;
			}
			ByteBuffer buffer = MemoryUtil.memAlloc(size * size * 4);
			for (int i = 0; i < size * size; i++) {
				int g = gray[i] & 255;
				buffer.putInt(i * 4, (alpha[i] & 255) << 24 | g << 16 | g << 8 | g); // petit-boutiste : R, V, B, A
			}
			out[m] = buffer;
		}
		return out;
	}
}
