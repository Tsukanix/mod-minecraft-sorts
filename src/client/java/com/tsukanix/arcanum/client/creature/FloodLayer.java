package com.tsukanix.arcanum.client.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.creature.Flood;
import com.tsukanix.arcanum.particle.ArcanumParticles;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Les fissures de la crue : violettes, ou rouge vif sous la couche -32. La même peau de fissures va sur tous les monstres. */
public final class FloodLayer<S extends LivingEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {
	private static final RenderStateDataKey<Integer> FORCE = RenderStateDataKey.create(() -> "arcanum:flood");
	private static final RenderType[] CRACKS = {null, RenderTypes.eyes(Arcanum.id("textures/entity/flood_violet.png")), RenderTypes.eyes(Arcanum.id("textures/entity/flood_red.png"))};
	private static final ParticleOptions[] SPARKS = {null, ArcanumParticles.of(ArcanumParticles.GLOW, 0xA45CFF, 0.7F), ArcanumParticles.of(ArcanumParticles.GLOW, 0xFF2A2A, 0.8F)};
	private static final double SEEN = 40 * 40;

	private FloodLayer(RenderLayerParent<S, M> parent) {
		super(parent);
	}

	static void init() {
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> add(renderer, helper));
		ClientTickEvents.END_CLIENT_TICK.register(FloodLayer::sparks);
	}

	@SuppressWarnings("unchecked") // un modèle qui dessine un état plus large dessine aussi celui-ci
	private static <S extends LivingEntityRenderState, M extends EntityModel<S>> void add(RenderLayerParent<?, ?> renderer, LivingEntityRenderLayerRegistrationCallback.RegistrationHelper helper) {
		helper.register(new FloodLayer<>((RenderLayerParent<S, M>) renderer));
	}

	/** Note la force de la crue pour l'image à venir. */
	public static void extract(LivingEntity e, LivingEntityRenderState state) {
		state.setData(FORCE, Flood.of(e));
	}

	/** Quelques étincelles qui montent, visibles de loin dans le noir. */
	private static void sparks(Minecraft mc) {
		if (mc.level == null || mc.player == null || mc.isPaused() || mc.level.getGameTime() % 2 != 0) {
			return;
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			int force = e instanceof LivingEntity ? Flood.of(e) : Flood.NONE;
			if (force > Flood.NONE && e.distanceToSqr(mc.player) < SEEN && e.getRandom().nextInt(force == Flood.RED ? 2 : 5) == 0) {
				mc.level.addParticle(SPARKS[force], e.getRandomX(0.6), e.getRandomY(), e.getRandomZ(0.6), 0, 0.04, 0);
			}
		}
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, S state, float yRot, float xRot) {
		int force = state.getDataOrDefault(FORCE, Flood.NONE);
		if (force > Flood.NONE && !state.isInvisible) {
			out.order(1).submitModel(getParentModel(), state, pose, CRACKS[force], light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		}
	}
}
