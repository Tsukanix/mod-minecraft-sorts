package com.tsukanix.arcanum.client.combat;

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
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import com.tsukanix.arcanum.combat.DangerPayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;

/**
 * Zones de danger au sol (Danger) : un disque ou un couloir au bord net qui se remplit jusqu'à l'attaque. Il suit le relief.
 * Rouge : ça va me blesser. Bleu : c'est à moi ou à mon camp.
 */
public final class DangerRenderer {
	private static final int SLICES = 48;
	private static final int RINGS = 6;
	private static final int MAX_QUADS = 12_000;
	private static final int MAX_ZONES = 32;
	private static final int VERTEX_BYTES = 16;
	/** La zone reste un instant après l'attaque, en s'effaçant (ticks). */
	private static final float FADE = 5;

	private static final RenderPipeline PIPELINE = RenderPipeline.builder()
		.withLocation(Arcanum.id("pipeline/danger"))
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

	/** {@code ground} : points du sol, [anneau][rayon] pour un disque, [long][large] pour un couloir. */
	private record Zone(DangerPayload zone, Vec3[][] ground, long born) {
		float age() {
			return (System.nanoTime() - born) / 5.0E7F;
		}
	}

	private static final List<Zone> ZONES = new ArrayList<>();
	private static ByteBuffer bytes;
	private static int quads;
	private static MappableRingBuffer vertices;
	private static GpuBuffer indices;

	private DangerRenderer() {
	}

	/** Branche la réception et le dessin des zones de danger au sol ({@code DangerPayload}). */
	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(DangerPayload.TYPE, (payload, context) -> add(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ZONES::clear));
		LevelExtractionEvents.END_EXTRACTION.register(DangerRenderer::extract);
		LevelRenderEvents.BEFORE_RENDER_PASS.register(context -> upload());
		LevelRenderEvents.END_MAIN.register(context -> render(context.renderPass()));
	}

	/** Une zone est-elle affichée en ce moment ? (laboratoire) */
	public static boolean active() {
		return !ZONES.isEmpty();
	}

	private static void add(DangerPayload p) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		if (ZONES.size() >= MAX_ZONES) {
			ZONES.removeFirst();
		}
		Vec3[][] ground;
		if (p.width() > 0) {
			int steps = Math.clamp(Math.round(p.radius()), 4, 64);
			ground = new Vec3[steps + 1][5];
			double yaw = Math.toRadians(p.yaw());
			Vec3 along = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
			Vec3 side = new Vec3(along.z, 0, -along.x);
			for (int i = 0; i <= steps; i++) {
				for (int j = 0; j < 5; j++) {
					ground[i][j] = drop(level, p.at().add(along.scale(p.radius() * i / (double) steps)).add(side.scale(p.width() * (j / 4.0 - 0.5))));
				}
			}
		} else {
			ground = new Vec3[RINGS + 1][SLICES + 1];
			for (int r = 0; r <= RINGS; r++) {
				for (int a = 0; a <= SLICES; a++) {
					double angle = Math.PI * 2 * a / SLICES;
					double d = p.radius() * r / (double) RINGS;
					ground[r][a] = drop(level, p.at().add(Math.cos(angle) * d, 0, Math.sin(angle) * d));
				}
			}
		}
		ZONES.add(new Zone(p, ground, System.nanoTime()));
	}

	/** Le sol sous ce point, de 4 blocs au-dessus à 5 en dessous ; sinon la hauteur donnée. */
	private static Vec3 drop(ClientLevel level, Vec3 at) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int x = Mth.floor(at.x);
		int z = Mth.floor(at.z);
		int top = Mth.floor(at.y + 0.01);
		for (int y = top + 3; y >= top - 5; y--) {
			var shape = level.getBlockState(pos.set(x, y, z)).getCollisionShape(level, pos);
			if (!shape.isEmpty() && level.getBlockState(pos.set(x, y + 1, z)).getCollisionShape(level, pos).isEmpty()) {
				return new Vec3(at.x, y + shape.max(Direction.Axis.Y) + 0.07, at.z);
			}
		}
		return at.add(0, 0.07, 0);
	}

	private static void extract(LevelExtractionContext context) {
		ZONES.removeIf(z -> z.age() > z.zone.ticks() + FADE);
		quads = 0;
		if (ZONES.isEmpty()) {
			return;
		}
		if (bytes == null) {
			bytes = ByteBuffer.allocateDirect(MAX_QUADS * 4 * VERTEX_BYTES).order(ByteOrder.nativeOrder());
		}
		bytes.clear();
		Vec3 cam = context.camera().position();
		for (Zone z : ZONES) {
			draw(z, cam);
		}
	}

	private static void draw(Zone z, Vec3 cam) {
		float age = z.age();
		float t = Math.min(1F, age / Math.max(1, z.zone.ticks()));
		float fade = age <= z.zone.ticks() ? Math.min(1F, age / 3F) : 1F - (age - z.zone.ticks()) / FADE;
		// Les dernières ticks clignotent : c'est le moment d'esquiver ou de parer.
		boolean last = z.zone.ticks() - age < 8 && age < z.zone.ticks();
		float pulse = last && (int) age % 2 == 0 ? 1.5F : 1F;
		float r = z.zone.hostile() ? 1F : 0.25F;
		float g = z.zone.hostile() ? 0.16F : 0.62F;
		float b = z.zone.hostile() ? 0.12F : 1F;
		Vec3[][] p = z.ground;
		int rows = p.length - 1;
		for (int i = 0; i < rows; i++) {
			boolean lane = z.zone.width() > 0;
			for (int j = 0; j + 1 < p[i].length; j++) {
				float a0 = fill(i / (float) rows, t) * fade * pulse;
				float a1 = fill((i + 1) / (float) rows, t) * fade * pulse;
				quad(cam, r, g, b, p[i][j], a0, p[i][j + 1], a0, p[i + 1][j + 1], a1, p[i + 1][j], a1);
				if (i == rows - 1) {
					edge(cam, z.zone, p[i + 1][j], p[i + 1][j + 1], r, g, b, 0.95F * fade);
				}
			}
			if (lane) {
				edge(cam, z.zone, p[i][0], p[i + 1][0], r, g, b, 0.95F * fade);
				edge(cam, z.zone, p[i][4], p[i + 1][4], r, g, b, 0.95F * fade);
			}
		}
	}

	/** Le remplissage part du centre (ou du début du couloir) et atteint le bord à l'attaque. */
	private static float fill(float where, float t) {
		return where <= t ? 0.38F : 0.13F;
	}

	/** Bord net : un trait debout de 25 cm, visible aussi au ras du sol, et sa base. */
	private static void edge(Vec3 cam, DangerPayload zone, Vec3 a, Vec3 b, float r, float g, float bl, float alpha) {
		quad(cam, r, g, bl, a, alpha, b, alpha, b.add(0, 0.28, 0), 0F, a.add(0, 0.28, 0), 0F);
		Vec3 in = zone.at().subtract(a).multiply(1, 0, 1);
		in = in.lengthSqr() < 1.0E-4 ? Vec3.ZERO : in.normalize().scale(0.16);
		quad(cam, r, g, bl, a, alpha, b, alpha, b.add(in), alpha, a.add(in), alpha);
	}

	private static void quad(Vec3 cam, float r, float g, float b, Vec3 p0, float a0, Vec3 p1, float a1, Vec3 p2, float a2, Vec3 p3, float a3) {
		if (quads >= MAX_QUADS) {
			return;
		}
		quads++;
		vertex(cam, p0, r, g, b, a0);
		vertex(cam, p1, r, g, b, a1);
		vertex(cam, p2, r, g, b, a2);
		vertex(cam, p3, r, g, b, a3);
	}

	private static void vertex(Vec3 cam, Vec3 p, float r, float g, float b, float a) {
		bytes.putFloat((float) (p.x - cam.x)).putFloat((float) (p.y - cam.y)).putFloat((float) (p.z - cam.z));
		bytes.put(channel(r)).put(channel(g)).put(channel(b)).put(channel(a));
	}

	private static byte channel(float x) {
		return (byte) Math.round(Math.clamp(x, 0F, 1F) * 255F);
	}

	private static void upload() {
		if (quads == 0) {
			return;
		}
		if (vertices == null) {
			vertices = new MappableRingBuffer(() -> "arcanum danger vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, MAX_QUADS * 4 * VERTEX_BYTES);
			ByteBuffer index = ByteBuffer.allocateDirect(MAX_QUADS * 6 * 2).order(ByteOrder.nativeOrder());
			for (int q = 0; q < MAX_QUADS; q++) {
				int v = q * 4;
				index.putShort((short) v).putShort((short) (v + 1)).putShort((short) (v + 2));
				index.putShort((short) (v + 2)).putShort((short) (v + 3)).putShort((short) v);
			}
			indices = RenderSystem.getDevice().createBuffer(() -> "arcanum danger indices", GpuBuffer.USAGE_INDEX, index.flip());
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
		pass.pushDebugGroup(() -> "arcanum danger");
		pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
		pass.setUniform("DynamicTransforms", transform);
		pass.setIndexBuffer(indices, IndexType.SHORT);
		pass.setVertexBuffer(0, vertices.currentBuffer().slice());
		pass.drawIndexed(quads * 6, 1, 0, 0, 0);
		pass.popDebugGroup();
	}
}
