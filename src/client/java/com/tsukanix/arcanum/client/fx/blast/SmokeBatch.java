package com.tsukanix.arcanum.client.fx.blast;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.Optional;

import org.joml.Vector3f;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.tsukanix.arcanum.Arcanum;

import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.MappableRingBuffer;

/**
 * Lot de grands sprites de fumée face à la caméra : le champignon et l'onde de choc
 * y ajoutent leurs sprites à chaque image ; le lot les éclaire, les trie du plus loin au plus proche et les dessine en un appel.
 *
 * <ul>
 * <li>Shader de Minecraft {@code position_tex_color} : pas de shader à nous, et pas de brouillard de terrain.</li>
 * <li>Test de profondeur sans écriture : les collines devant cachent la fumée, les sprites ne se coupent pas entre eux.</li>
 * <li>Au-delà d'une partie du plan lointain, chaque sprite est rapproché et rétréci d'autant : même taille à l'écran.</li>
 * <li>Lumière par coin de sprite, selon le vrai soleil : un sprite est clair d'un côté et sombre de l'autre.</li>
 * </ul>
 */
final class SmokeBatch {
	/** 16 380 quads au plus : les indices tiennent sur 16 bits. */
	private static final int MAX_QUADS = 8000;
	private static final int VERTEX_BYTES = 24;

	private static final RenderPipeline PIPELINE = RenderPipeline.builder()
		.withLocation(Arcanum.id("pipeline/smoke"))
		.withVertexShader("core/position_tex_color")
		.withFragmentShader("core/position_tex_color")
		.withBindGroupLayout(BindGroupLayouts.GLOBALS)
		.withBindGroupLayout(BindGroupLayouts.PROJECTION)
		.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
		.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
		.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
		.withDepthStencilState(Optional.of(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))) // profondeur inversée en 26.4
		.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
		.withPrimitiveTopology(PrimitiveTopology.QUADS)
		.withCull(false)
		.build();

	/** Lumière de la scène pour cette image (mêmes valeurs pour tous les sprites). */
	static final class Light {
		final Vector3f sun = new Vector3f(0, 1, 0);
		final Vector3f sunColor = new Vector3f();
		final Vector3f skyColor = new Vector3f();
		final Vector3f groundColor = new Vector3f();
		final Vector3f haze = new Vector3f();
		/** Part de nuit, de 0 à 1 : le nuage n'est alors éclairé que par son propre feu. */
		float night;
	}

	/** Un sprite à ajouter ; réutilisé d'un appel à l'autre, sans allocation. Couleurs de 0 à 1. */
	static final class Sprite {
		/** Position relative à la caméra. */
		double x;
		double y;
		double z;
		/** Demi-côté, en blocs. */
		float size;
		/** Demi-longueur le long de la direction horizontale (alongX, alongZ), en blocs ; 0 = sprite carré. */
		float stretch;
		float alongX;
		float alongZ;
		/** Rotation à l'écran ; NaN = alignée sur la direction d'étirement. */
		float roll;
		int billow;
		/** Temps d'animation, en images (la partie décimale mélange deux images). */
		float frame;
		float alpha;
		/** Direction vers l'extérieur du volume (longueur 1). */
		float nx;
		float ny;
		float nz;
		/** Couleur de la fumée vue de face, puis sur les bords éclairés. */
		final Vector3f core = new Vector3f();
		final Vector3f rim = new Vector3f();
		/** 1 = à l'air libre, 0 = au fond d'un creux. */
		float open;
		/** Lumière propre (chaleur). */
		final Vector3f heat = new Vector3f();
		/** Lumière du feu de l'explosion reçue par la fumée (surtout visible la nuit). */
		final Vector3f fire = new Vector3f();
		/** Hauteur du sol sous le sprite, relative à la caméra (NaN = sans objet) : fondu au contact du sol. */
		float ground;
	}

	final Light light = new Light();
	private final Vector3f forward = new Vector3f();
	private float far;
	private boolean blendFrames;

	private float[] data = new float[1024 * 33];
	private int count;
	private long[] order = new long[1024];
	/** Couleurs calculées des 4 coins, puis données communes, par sprite. */
	private MappableRingBuffer vertices;
	private GpuBuffer indices;
	private GpuTextureView texture;
	private int quads;
	/** Quads envoyés, à dessiner (fil de rendu). */
	private int shown;

	/** Nouvelle image : vide le lot. {@code far} : plan lointain de la caméra. */
	void begin(Vector3f forward, float far, boolean blendFrames) {
		this.forward.set(forward);
		this.far = far;
		this.blendFrames = blendFrames;
		count = 0;
		quads = 0;
	}

	private static final int FLOATS = 5 + 16 + 12; // u, v, u2, v2, mélange ; 4 coins RVBA ; 4 coins XYZ

	/** Ajoute ce sprite ; faux s'il est invisible (derrière la caméra, transparent). */
	boolean add(Sprite s) {
		double dist = Math.sqrt(s.x * s.x + s.y * s.y + s.z * s.z);
		if (s.alpha <= 0.004F || s.size <= 0.05F || dist < 0.01 || s.x * forward.x + s.y * forward.y + s.z * forward.z < -Math.max(s.size, s.stretch) * 1.5F) {
			return false;
		}
		// Caméra dans la fumée : les sprites tout proches s'effacent au lieu de se couper net.
		float alpha = s.alpha * smooth((float) ((dist - s.size * 0.25) / (s.size * 0.9)));
		if (alpha <= 0.004F) {
			return false;
		}
		// Base face à la caméra (et non au plan de l'écran) : tourner la tête ne fait pas tourner la fumée.
		float vx = (float) (s.x / dist);
		float vy = (float) (s.y / dist);
		float vz = (float) (s.z / dist);
		float rx = -vz;
		float rz = vx;
		float rl = (float) Math.sqrt(rx * rx + rz * rz);
		if (rl < 0.02F) {
			rx = 1;
			rz = 0;
			rl = 1;
		}
		rx /= rl;
		rz /= rl;
		// haut = droite × vue
		float ux = -rz * vy;
		float uy = rz * vx - rx * vz;
		float uz = rx * vy;
		// Étirement : la direction voulue, vue à l'écran (raccourcie si on la regarde en enfilade).
		float ea = 1;
		float eb = 0;
		float wide = 1;
		if (s.stretch > 0) {
			ea = s.alongX * rx + s.alongZ * rz;
			eb = s.alongX * ux + s.alongZ * uz;
			float el = (float) Math.sqrt(ea * ea + eb * eb);
			if (el > 0.01F) {
				ea /= el;
				eb /= el;
				wide = Math.max(1F, s.stretch * el / s.size);
			} else {
				ea = 1;
				eb = 0;
			}
		}
		float cos = Float.isNaN(s.roll) ? ea : (float) Math.cos(s.roll);
		float sin = Float.isNaN(s.roll) ? eb : (float) Math.sin(s.roll);
		// Trop loin pour le plan lointain : on rapproche le sprite et on le rétrécit d'autant.
		double knee = far * 0.6;
		double shown = dist;
		if (dist > knee) {
			double room = far * 0.32;
			shown = knee + room * (1 - Math.exp(-(dist - knee) / room));
		}
		float k = (float) (shown / dist);
		float hazeAmount = (float) (1 - Math.exp(-dist / 4200.0));

		if ((count + 1) * FLOATS > data.length) {
			data = Arrays.copyOf(data, data.length * 2);
		}
		if (count >= order.length) {
			order = Arrays.copyOf(order, order.length * 2);
		}
		int o = count * FLOATS;
		int f0 = Math.floorMod((int) Math.floor(s.frame), SmokeTexture.FRAMES);
		int f1 = (f0 + 1) % SmokeTexture.FRAMES;
		data[o] = SmokeTexture.u(s.billow, f0);
		data[o + 1] = SmokeTexture.v(s.billow, f0);
		data[o + 2] = SmokeTexture.u(s.billow, f1);
		data[o + 3] = SmokeTexture.v(s.billow, f1);
		// Sprite minuscule à l'écran : le mélange des images ne se voit plus, un seul quad suffit.
		data[o + 4] = blendFrames && s.size / dist > 0.012 ? s.frame - (float) Math.floor(s.frame) : -1F;
		for (int c = 0; c < 4; c++) {
			float cx = c == 0 || c == 3 ? -1 : 1;
			float cy = c < 2 ? -1 : 1;
			float a = cx * cos - cy * sin;
			float b = cx * sin + cy * cos;
			float ox = rx * a + ux * b;
			float oy = uy * b;
			float oz = rz * a + uz * b;
			// Coin poussé le long de la direction d'étirement.
			float extra = (a * ea + b * eb) * (wide - 1F) * s.size;
			float more = extra * eb;
			extra *= ea;
			float py = (float) s.y + oy * s.size + uy * more;
			data[o + 21 + c * 3] = ((float) s.x + ox * s.size + rx * extra + ux * more) * k;
			data[o + 22 + c * 3] = py * k;
			data[o + 23 + c * 3] = ((float) s.z + oz * s.size + rz * extra + uz * more) * k;
			float cornerAlpha = alpha;
			if (!Float.isNaN(s.ground)) {
				cornerAlpha *= smooth((py - s.ground + s.size * 0.35F) / (s.size * 1.1F));
			}
			shade(s, o + 5 + c * 4, ox, oy, oz, vx, vy, vz, hazeAmount, cornerAlpha);
		}
		// Tri décroissant par distance : clé négative, indice dans les bits bas.
		order[count] = (long) -Float.floatToIntBits((float) dist) << 32 | count;
		count++;
		return true;
	}

	/** Couleur d'un coin : le sprite est traité comme une boule, dont la normale penche vers ce coin. */
	private void shade(Sprite s, int at, float ox, float oy, float oz, float vx, float vy, float vz, float hazeAmount, float alpha) {
		float nx = s.nx + ox * 0.42F;
		float ny = s.ny + oy * 0.42F;
		float nz = s.nz + oz * 0.42F;
		float l = 1F / (float) Math.sqrt(nx * nx + ny * ny + nz * nz + 1e-6F);
		nx *= l;
		ny *= l;
		nz *= l;
		Vector3f sun = light.sun;
		float facing = nx * sun.x + ny * sun.y + nz * sun.z;
		float direct = Math.clamp((facing + 0.35F) / 1.35F, 0F, 1F);
		direct *= direct * (0.45F + 0.55F * s.open);
		float up = 0.5F + 0.5F * ny;
		float edge = 1F - Math.abs(nx * vx + ny * vy + nz * vz);
		edge = edge * edge * s.open;
		// Contre-jour : la lumière traverse les bords minces quand le soleil est derrière.
		float through = Math.max(0F, vx * sun.x + vy * sun.y + vz * sun.z);
		float back = edge * (0.25F + 0.75F * through);
		float mix = Math.clamp(edge * 0.75F + direct * 0.55F, 0F, 1F);
		float ambient = 0.66F + 0.34F * s.open;
		for (int i = 0; i < 3; i++) {
			float albedo = s.core.get(i) + (s.rim.get(i) - s.core.get(i)) * mix;
			float lit = light.sunColor.get(i) * (direct + back * 0.45F)
				+ (light.groundColor.get(i) + (light.skyColor.get(i) - light.groundColor.get(i)) * up) * ambient;
			lit += s.fire.get(i) * (1.15F - 0.5F * up) * (1F - 0.45F * edge);
			float color = albedo * lit;
			color += (light.haze.get(i) - color) * hazeAmount;
			color += s.heat.get(i);
			data[at + i] = color > 0.8F ? 0.8F + 0.2F * (1F - (float) Math.exp(-(color - 0.8F) / 0.2F)) : color; // jamais brûlé d'un coup
		}
		data[at + 3] = alpha;
	}

	static float smooth(float x) {
		float t = Math.clamp(x, 0F, 1F);
		return t * t * (3 - 2 * t);
	}

	/** Image de fumée prête à envoyer : ses sommets, relatifs à la caméra qu'elle avait. Remplie par le fil de la fumée. */
	static final class Frame {
		private final ByteBuffer bytes = ByteBuffer.allocateDirect(MAX_QUADS * 4 * VERTEX_BYTES).order(ByteOrder.nativeOrder());
		private int quads;
		double camX;
		double camY;
		double camZ;
		int sprites;
		int ring;
	}

	/** Trie les sprites et écrit leurs sommets dans cette image (fil de la fumée). */
	void write(Frame frame) {
		quads = 0;
		Arrays.sort(order, 0, count);
		int skip = Math.max(0, count - MAX_QUADS / 2); // trop de fumée : on garde la plus proche
		for (int i = skip; i < count; i++) {
			int o = (int) order[i] * FLOATS;
			float blend = data[o + 4];
			if (blend < 0) {
				quad(frame.bytes, o, data[o], data[o + 1], 1F);
			} else {
				// Racines : à mi-chemin, les deux images ensemble restent presque aussi opaques qu'une seule.
				quad(frame.bytes, o, data[o], data[o + 1], (float) Math.sqrt(1 - blend));
				quad(frame.bytes, o, data[o + 2], data[o + 3], (float) Math.sqrt(blend));
			}
		}
		frame.quads = quads;
		frame.sprites = count;
	}

	/** Envoie les sommets de cette image à la carte graphique : une simple copie. Fil de rendu, avant la passe. */
	void upload(Frame frame) {
		shown = 0;
		if (frame.quads == 0) {
			return;
		}
		texture = SmokeTexture.prepare();
		if (texture == null) {
			return;
		}
		if (vertices == null) {
			vertices = new MappableRingBuffer(() -> "arcanum smoke vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, MAX_QUADS * 4 * VERTEX_BYTES);
			ByteBuffer index = ByteBuffer.allocateDirect(MAX_QUADS * 6 * 2).order(ByteOrder.nativeOrder());
			for (int q = 0; q < MAX_QUADS; q++) {
				int v = q * 4;
				index.putShort((short) v).putShort((short) (v + 1)).putShort((short) (v + 2));
				index.putShort((short) (v + 2)).putShort((short) (v + 3)).putShort((short) v);
			}
			indices = RenderSystem.getDevice().createBuffer(() -> "arcanum smoke indices", GpuBuffer.USAGE_INDEX, index.flip());
		} else {
			vertices.rotate();
		}
		try (var mapped = vertices.currentBuffer().map(false, true)) {
			mapped.data().put(0, frame.bytes, 0, frame.quads * 4 * VERTEX_BYTES);
		}
		shown = frame.quads;
	}

	private void quad(ByteBuffer out, int o, float u, float v, float weight) {
		int p = quads * 4 * VERTEX_BYTES;
		for (int c = 0; c < 4; c++) {
			int pos = o + 21 + c * 3;
			int col = o + 5 + c * 4;
			out.putFloat(p, data[pos]);
			out.putFloat(p + 4, data[pos + 1]);
			out.putFloat(p + 8, data[pos + 2]);
			out.putFloat(p + 12, u + (c == 1 || c == 2 ? SmokeTexture.CELL : 0));
			out.putFloat(p + 16, v + (c < 2 ? SmokeTexture.CELL : 0));
			for (int i = 0; i < 4; i++) {
				float x = i == 3 ? data[col + 3] * weight : data[col + i];
				out.put(p + 20 + i, (byte) Math.round(Math.clamp(x, 0F, 1F) * 255F));
			}
			p += VERTEX_BYTES;
		}
		quads++;
	}

	/** Dessine dans la passe principale du monde ; (dx, dy, dz) : de la caméra actuelle à celle de l'image calculée. */
	void draw(RenderPass pass, float dx, float dy, float dz) {
		if (shown == 0) {
			return;
		}
		var transform = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy().translate(dx, dy, dz));
		pass.pushDebugGroup(() -> "arcanum smoke");
		pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
		pass.setUniform("DynamicTransforms", transform);
		pass.setUniform("Sampler0", texture, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, true));
		pass.setIndexBuffer(indices, IndexType.SHORT);
		pass.setVertexBuffer(0, vertices.currentBuffer().slice());
		pass.drawIndexed(shown * 6, 1, 0, 0, 0);
		pass.popDebugGroup();
	}
}
