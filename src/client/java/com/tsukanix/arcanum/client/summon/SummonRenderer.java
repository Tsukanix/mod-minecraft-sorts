package com.tsukanix.arcanum.client.summon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsukanix.arcanum.summon.Summon;
import com.tsukanix.arcanum.summon.SummonPose;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Dessine les créatures des sorts : modèle, parties qui brillent, et bannières à la couleur de l'équipe. */
public final class SummonRenderer extends LivingEntityRenderer<Summon, SummonRenderState, SummonModel> {
	private SummonRenderer(EntityRendererProvider.Context context, SummonModel model, float shadow) {
		super(context, model, shadow);
		addLayer(new RenderLayer<>(this) {
			@Override
			public void submit(PoseStack pose, SubmitNodeCollector out, int light, SummonRenderState s, float yRot, float xRot) {
				SummonModel m = getParentModel();
				if (m.team != null && s.form == 1) {
					out.order(1).submitModel(m, s, pose, RenderTypes.entityCutout(m.team), light, OverlayTexture.NO_OVERLAY, s.color, null, s.outlineColor);
				}
				if (m.glow != null) {
					out.order(1).submitModel(m, s, pose, RenderTypes.eyes(m.glow), light, OverlayTexture.NO_OVERLAY, s.outlineColor);
				}
			}
		});
	}

	public static void init() {
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Summon.SOLDIER,
			c -> new SummonRenderer(c, SummonModel.load("stone_soldier", true, RenderTypes::entityCutout), 0.6F));
	}

	@Override
	public SummonRenderState createRenderState() {
		return new SummonRenderState();
	}

	@Override
	public void extractRenderState(Summon e, SummonRenderState s, float partial) {
		super.extractRenderState(e, s, partial);
		s.form = e.form();
		s.color = 0xFF000000 | e.color();
		s.gesture = e.gesture();
		s.gestureTime = e.tickCount - e.poseStart + partial - (e.gesture() == SummonPose.RISE ? e.delay() : 0);
		s.gestureLength = e.gestureLength();
		s.pitch = e.getXRot(partial);
		s.hasRedOverlay = false; // la pierre ne rougit pas
	}

	@Override
	protected void setupRotations(SummonRenderState s, PoseStack pose, float bodyRot, float scale) {
		float down = SummonAnimator.buried(s);
		if (down > 0) {
			// Il sort de terre en tremblant.
			pose.translate(down * 0.06 * Math.sin(s.gestureTime * 2.3), -2.9 * down * scale, 0);
		}
		super.setupRotations(s, pose, bodyRot, scale);
	}

	@Override
	public Identifier getTextureLocation(SummonRenderState s) {
		return getModel().texture;
	}

	@Override
	protected boolean shouldShowName(Summon e, double distance) {
		return false;
	}
}
