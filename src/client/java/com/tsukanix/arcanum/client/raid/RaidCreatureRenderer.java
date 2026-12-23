package com.tsukanix.arcanum.client.raid;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsukanix.arcanum.raid.RaidCreature;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/** Dessine toutes les créatures de raid : le modèle change selon la créature. */
public final class RaidCreatureRenderer extends LivingEntityRenderer<RaidCreature, RaidRenderState, RaidModel> {
	private RaidCreatureRenderer(EntityRendererProvider.Context context) {
		super(context, RaidModel.get("statue"), 0.6F);
		addLayer(new RenderLayer<>(this) {
			@Override
			public void submit(PoseStack pose, SubmitNodeCollector out, int light, RaidRenderState state, float yRot, float xRot) {
				Identifier glow = getParentModel().glow;
				if (glow != null) {
					out.order(1).submitModel(getParentModel(), state, pose, RenderTypes.eyes(glow), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
				}
			}
		});
	}

	/** Associe la créature de raid à son rendu. */
	public static void init() {
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RaidCreature.TYPE, RaidCreatureRenderer::new);
	}

	@Override
	public RaidRenderState createRenderState() {
		return new RaidRenderState();
	}

	@Override
	public void extractRenderState(RaidCreature e, RaidRenderState s, float partial) {
		super.extractRenderState(e, s, partial);
		s.model = e.model();
		s.form = e.form();
		s.gesture = e.gesture();
		s.gestureTime = e.tickCount - e.poseStart + partial;
		s.gestureLength = e.gestureLength();
		s.death = s.deathTime;
		s.deathTime = 0; // elle s'agenouille au lieu de basculer
		s.hasRedOverlay &= s.gestureTime % 4 < 2; // plusieurs joueurs la frappent sans arrêt : elle ne doit pas rester rouge
	}

	@Override
	public void submit(RaidRenderState s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		model = RaidModel.get(s.model);
		super.submit(s, pose, out, camera);
	}

	/** Les nageoires et la queue dépassent de loin la boîte de la créature. */
	@Override
	protected AABB getBoundingBoxForCulling(RaidCreature e, float partialTicks) {
		return super.getBoundingBoxForCulling(e, partialTicks).inflate(e.model().equals("leviathan") ? 12 : e.model().equals("chained_titan") || e.model().equals("titan_hand") ? 10 : 2);
	}

	@Override
	public Identifier getTextureLocation(RaidRenderState s) {
		return RaidModel.get(s.model).texture;
	}

	@Override
	protected boolean shouldShowName(RaidCreature e, double distance) {
		return false;
	}
}
