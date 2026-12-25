package com.tsukanix.arcanum.client.infusion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.infusion.InfusionTable;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** La rune au-dessus de la table d'infusion : elle tourne et respire lentement. */
final class RuneRenderer implements BlockEntityRenderer<InfusionTable.Rune, RuneRenderer.State> {
	private static final RenderType TEXTURE = RenderTypes.entityTranslucentEmissive(Arcanum.id("textures/entity/infusion_rune.png"));
	private static final float SIZE = 0.36F;

	static final class State extends BlockEntityRenderState {
		private float time;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(InfusionTable.Rune rune, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(rune, s, partial, camera, breaking);
		s.time = rune.getLevel() == null ? 0 : (rune.getLevel().getGameTime() + Math.floorMod(rune.getBlockPos().asLong(), 200L)) % 72000 + partial;
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5F, 1.18F + 0.05F * Mth.sin(s.time * 0.06F), 0.5F);
		pose.rotateDegrees(Axis.YP, s.time * 2);
		out.submitCustomGeometry(pose, TEXTURE, (at, v) -> {
			for (int side = 1; side >= -1; side -= 2) { // les deux faces
				for (int i = 0; i < 4; i++) {
					int k = side > 0 ? i : 3 - i;
					float x = k == 0 || k == 3 ? -SIZE : SIZE;
					float y = k < 2 ? -SIZE : SIZE;
					v.addVertex(at, x, y, 0).setColor(0xFFFFFFFF).setUv(x < 0 ? 0 : 1, y < 0 ? 1 : 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(at, 0, 0, side);
				}
			}
		});
		pose.popPose();
	}
}
