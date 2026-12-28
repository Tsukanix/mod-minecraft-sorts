package com.tsukanix.arcanum.client.lantern;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsukanix.arcanum.lantern.Lanterns;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;

/** La lanterne accrochée devant, à gauche de la ceinture : le vrai bloc du jeu, en petit, qui suit le corps. */
public final class BeltLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final RenderStateDataKey<BlockModelRenderState> LANTERN = RenderStateDataKey.create(() -> "arcanum:lantern_belt");
	private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
	private static final float SIZE = 0.55F;
	/** Du haut du corps à la ceinture, en blocs, devant et à gauche pour ne pas toucher le bras ; dans le modèle, y descend et z va vers le dos. */
	private static final float SIDE = 0.15F;
	private static final float DOWN = 0.66F;
	private static final float BACK = -0.24F;

	private BeltLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	static void init() {
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) {
				helper.register(new BeltLayer(avatar));
			}
		});
	}

	/** Note la lanterne de ce joueur pour l'image à venir. */
	public static void extract(Player p, AvatarRenderState state, BlockModelResolver models) {
		if (Lanterns.belt(p).getItem() instanceof BlockItem item) {
			BlockModelRenderState lantern = new BlockModelRenderState();
			models.update(lantern, item.getBlock().defaultBlockState(), CONTEXT);
			state.setData(LANTERN, lantern);
		} else {
			state.setData(LANTERN, null);
		}
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
		BlockModelRenderState lantern = state.getData(LANTERN);
		if (lantern == null || state.isInvisible) {
			return;
		}
		pose.pushPose();
		getParentModel().body.translateAndRotate(pose);
		pose.translate(SIDE, DOWN, BACK);
		pose.scale(SIZE, -SIZE, -SIZE);
		pose.translate(-0.5F, -0.5F, -0.5F);
		lantern.submit(pose, out, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
	}
}
