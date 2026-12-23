package com.tsukanix.arcanum.client.scope;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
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
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.network.SunbeamPayload;
import com.tsukanix.arcanum.particle.ArcanumParticles;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Le rayon de Perce-soleil : trois rubans de lumière l'un dans l'autre (cœur blanc, orange, lueur rouge), toujours tournés
 * vers la caméra, aux bords fondus. Ni blocs ni cubes. Il s'éteint en une demi-seconde.
 */
public final class SunbeamRenderer {
	private static final float LIFE = 0.55F;
	/** Points le long du rayon, serrés près de la caméra. */
	private static final int POINTS = 48;
	/** Travers d'un ruban : position (−1 à 1) et force. */
	private static final float[] ACROSS = { -1F, -0.62F, -0.3F, 0F, 0.3F, 0.62F, 1F };
	private static final float[] SOFT = { 0F, 0.16F, 0.62F, 1F, 0.62F, 0.16F, 0F };
	private static final int FAN = 24;
	/** Les indices tiennent sur 16 bits. */
	private static final int MAX_QUADS = 16_000;
	private static final int MAX_SHOTS = 16;
	private static final int VERTEX_BYTES = 16;

	/** Comme la fumée du Soleil volé : profondeur testée mais pas écrite, deux faces, et pas de brouillard. */
	private static final RenderPipeline PIPELINE = RenderPipeline.builder()
		.withLocation(Arcanum.id("pipeline/sunbeam"))
		.withVertexShader("core/position_color")
		.withFragmentShader("core/position_color")
		.withBindGroupLayout(BindGroupLayouts.GLOBALS)
		.withBindGroupLayout(BindGroupLayouts.PROJECTION)
		.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
		.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
		.withDepthStencilState(Optional.of(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false)))
		.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
		.withPrimitiveTopology(PrimitiveTopology.QUADS)
		.withCull(false)
		.build();

	private static ByteBuffer bytes;
	private static int quads;
	private static MappableRingBuffer vertices;
	private static GpuBuffer indices;

	private record Shot(Vec3 from, Vec3 to, long born) {
	}

	private static final List<Shot> SHOTS = new ArrayList<>();

	private SunbeamRenderer() {
	}

	/** Branche la réception et le dessin des rayons de Perce-soleil. */
	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(SunbeamPayload.TYPE, (payload, context) -> receive(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(SHOTS::clear));
		LevelExtractionEvents.END_EXTRACTION.register(SunbeamRenderer::extract);
		LevelRenderEvents.BEFORE_RENDER_PASS.register(context -> upload());
		// Fin de la passe principale : le relief est déjà là, avec sa profondeur.
		LevelRenderEvents.END_MAIN.register(context -> render(context.renderPass()));
	}

	private static void receive(SunbeamPayload payload) {
		if (SHOTS.size() >= MAX_SHOTS) {
			SHOTS.removeFirst();
		}
		SHOTS.add(new Shot(payload.from(), payload.to(), System.nanoTime()));
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null && mc.player != null) {
			particles(mc.level, mc.player.getEyePosition(), payload.from(), payload.to());
		}
	}

	/** Calcule les sommets de cette image, relatifs à la caméra. */
	private static void extract(LevelExtractionContext context) {
		long now = System.nanoTime();
		SHOTS.removeIf(s -> (now - s.born) / 1.0E9F > LIFE);
		quads = 0;
		if (SHOTS.isEmpty()) {
			return;
		}
		if (bytes == null) {
			bytes = ByteBuffer.allocateDirect(MAX_QUADS * 4 * VERTEX_BYTES).order(ByteOrder.nativeOrder());
		}
		bytes.clear();
		Vec3 cam = context.camera().position();
		for (Shot s : SHOTS) {
			draw(s, cam, (now - s.born) / 1.0E9F / LIFE);
		}
	}

	private static void upload() {
		if (quads == 0) {
			return;
		}
		if (vertices == null) {
			vertices = new MappableRingBuffer(() -> "arcanum sunbeam vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, MAX_QUADS * 4 * VERTEX_BYTES);
			ByteBuffer index = ByteBuffer.allocateDirect(MAX_QUADS * 6 * 2).order(ByteOrder.nativeOrder());
			for (int q = 0; q < MAX_QUADS; q++) {
				int v = q * 4;
				index.putShort((short) v).putShort((short) (v + 1)).putShort((short) (v + 2));
				index.putShort((short) (v + 2)).putShort((short) (v + 3)).putShort((short) v);
			}
			indices = RenderSystem.getDevice().createBuffer(() -> "arcanum sunbeam indices", GpuBuffer.USAGE_INDEX, index.flip());
		} else {
			vertices.rotate();
		}
		try (var mapped = vertices.currentBuffer().map(false, true)) {
			mapped.data().put(0, bytes, 0, quads * 4 * VERTEX_BYTES);
		}
	}

	private static void render(RenderPass pass) {
		if (quads == 0) {
			return;
		}
		var transform = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy());
		pass.pushDebugGroup(() -> "arcanum sunbeam");
		pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
		pass.setUniform("DynamicTransforms", transform);
		pass.setIndexBuffer(indices, IndexType.SHORT);
		pass.setVertexBuffer(0, vertices.currentBuffer().slice());
		pass.drawIndexed(quads * 6, 1, 0, 0, 0);
		pass.popDebugGroup();
	}

	private static void draw(Shot s, Vec3 cam, float t) {
		Vector3f a = s.from.subtract(cam).toVector3f();
		Vector3f axis = s.to.subtract(s.from).toVector3f();
		float length = axis.length();
		if (length < 0.5F) {
			return;
		}
		axis.div(length);
		float near = Math.clamp(-a.dot(axis), 0F, length);
		Vector3f[] line = new Vector3f[POINTS + 1];
		Vector3f[] side = new Vector3f[POINTS + 1];
		for (int i = 0; i <= POINTS; i++) {
			float u = 2F * i / POINTS - 1F;
			float k = (float) Math.pow(Math.abs(u), 2.4);
			float d = u < 0 ? near * (1 - k) : near + (length - near) * k;
			line[i] = new Vector3f(axis).mul(d).add(a);
			side[i] = new Vector3f(axis).cross(line[i]);
			if (side[i].lengthSquared() < 1.0E-6F) {
				side[i].set(0, 1, 0);
			}
			side[i].normalize();
		}
		float fade = (1 - t) * (1 - t);
		float swell = 1 + 0.5F * (1 - (float) Math.exp(-6 * t)); // la lueur gonfle en s'éteignant
		ribbon(line, side, 1.9F * swell, 1F, 0.10F, 0.03F, 0.50F * fade);
		ribbon(line, side, 1.15F * swell, 1F, 0.42F, 0.07F, 0.85F * fade);
		ribbon(line, side, 0.62F * (1 - 0.7F * t), 1F, 0.96F, 0.86F, Math.min(1F, 1.6F * fade));
		// Éclat au bout, et au départ.
		burst(line[POINTS], 3F + 7F * (float) Math.sqrt(t), 1F, 0.45F, 0.10F, 0.8F * fade);
		burst(line[POINTS], 1.6F + 2.5F * (float) Math.sqrt(t), 1F, 0.93F, 0.75F, fade);
		burst(line[0], 0.5F + 0.9F * t, 1F, 0.7F, 0.3F, 0.7F * fade * fade);
	}

	private static void ribbon(Vector3f[] line, Vector3f[] side, float half, float r, float g, float b, float alpha) {
		Vector3f p = new Vector3f();
		for (int i = 0; i + 1 < line.length; i++) {
			for (int j = 0; j + 1 < ACROSS.length; j++) {
				quad(r, g, b,
					at(p, line[i], side[i], ACROSS[j] * half), SOFT[j] * alpha, at(new Vector3f(), line[i], side[i], ACROSS[j + 1] * half), SOFT[j + 1] * alpha,
					at(new Vector3f(), line[i + 1], side[i + 1], ACROSS[j + 1] * half), SOFT[j + 1] * alpha,
					at(new Vector3f(), line[i + 1], side[i + 1], ACROSS[j] * half), SOFT[j] * alpha);
			}
		}
	}

	/** De loin, le rayon garde au moins quelques pixels de large : tout le monde le voit. */
	private static Vector3f at(Vector3f into, Vector3f point, Vector3f side, float offset) {
		return into.set(side).mul(offset * Math.max(1F, point.length() / 260F)).add(point);
	}

	/** Disque de lumière face à la caméra, fondu vers le bord. */
	private static void burst(Vector3f center, float radius, float r, float g, float b, float alpha) {
		Vector3f view = new Vector3f(center).normalize();
		Vector3f right = new Vector3f(view).cross(0, 1, 0);
		if (right.lengthSquared() < 1.0E-4F) {
			right.set(1, 0, 0);
		}
		right.normalize();
		Vector3f up = new Vector3f(right).cross(view);
		for (int i = 0; i < FAN; i++) {
			Vector3f in0 = spoke(center, right, up, i, radius * 0.4F);
			Vector3f in1 = spoke(center, right, up, i + 1, radius * 0.4F);
			quad(r, g, b, center, alpha, center, alpha, in1, alpha * 0.35F, in0, alpha * 0.35F);
			quad(r, g, b, in0, alpha * 0.35F, in1, alpha * 0.35F, spoke(center, right, up, i + 1, radius), 0,
				spoke(center, right, up, i, radius), 0);
		}
	}

	private static Vector3f spoke(Vector3f center, Vector3f right, Vector3f up, int i, float radius) {
		double angle = Math.PI * 2 * i / FAN;
		return new Vector3f(center).add(new Vector3f(right).mul((float) Math.cos(angle) * radius)).add(new Vector3f(up).mul((float) Math.sin(angle) * radius));
	}

	private static void quad(float r, float g, float b, Vector3f p0, float a0, Vector3f p1, float a1,
			Vector3f p2, float a2, Vector3f p3, float a3) {
		if (quads >= MAX_QUADS) {
			return;
		}
		quads++;
		vertex(p0, r, g, b, a0);
		vertex(p1, r, g, b, a1);
		vertex(p2, r, g, b, a2);
		vertex(p3, r, g, b, a3);
	}

	private static void vertex(Vector3f p, float r, float g, float b, float a) {
		bytes.putFloat(p.x).putFloat(p.y).putFloat(p.z);
		bytes.put(channel(r)).put(channel(g)).put(channel(b)).put(channel(a * near(p)));
	}

	private static byte channel(float x) {
		return (byte) Math.round(Math.clamp(x, 0F, 1F) * 255F);
	}

	/** Tout près des yeux, le rayon s'efface : le tireur voit encore ce qu'il vise. */
	private static float near(Vector3f p) {
		float t = Math.clamp((p.length() - 1.5F) / 8F, 0F, 1F);
		return 0.12F + 0.88F * t * t * (3 - 2 * t);
	}

	/** Braises et chaleur le long du rayon, bords du tunnel qui rougeoient, gerbe au bout. */
	private static void particles(ClientLevel level, Vec3 eye, Vec3 from, Vec3 to) {
		RandomSource random = level.getRandom();
		Vec3 axis = to.subtract(from);
		double length = axis.length();
		axis = axis.normalize();
		Vec3 right = axis.cross(Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
		Vec3 up = right.cross(axis);
		for (double d = 2; d < length; d += 0.8) {
			Vec3 p = from.add(axis.scale(d));
			if (p.distanceToSqr(eye) > 110 * 110) {
				continue;
			}
			double angle = random.nextDouble() * Math.PI * 2;
			Vec3 out = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
			Vec3 q = p.add(out.scale(0.3 + random.nextDouble() * 0.7));
			level.addParticle(ArcanumParticles.of(random.nextInt(3) == 0 ? ArcanumParticles.EMBER : ArcanumParticles.GLOW, random.nextBoolean() ? 0xFF8A2A : 0xFF4A18,
				0.7F + random.nextFloat() * 0.6F), true, true, q.x, q.y, q.z, out.x * 0.05, 0.03 + out.y * 0.05, out.z * 0.05);
			// Un bloc reste au bord du tunnel : il rougeoie.
			if (level.getBlockState(BlockPos.containing(p.add(out.scale(1.7)))).isSolidRender()) {
				Vec3 edge = p.add(out.scale(1.1));
				level.addParticle(ArcanumParticles.of(ArcanumParticles.GLOW, 0xFF6A1E, 1.6F), true, true, edge.x, edge.y, edge.z, 0, 0.004, 0);
			}
		}
		for (int i = 0; i < 50; i++) {
			Vec3 v = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(0.25 + random.nextDouble() * 0.5);
			level.addParticle(ArcanumParticles.of(i % 3 == 0 ? ArcanumParticles.STAR_SPARK : ArcanumParticles.EMBER, i % 2 == 0 ? 0xFFD27A : 0xFF6A1E, 1.4F), true, true,
				to.x, to.y, to.z, v.x, v.y, v.z);
		}
	}
}
