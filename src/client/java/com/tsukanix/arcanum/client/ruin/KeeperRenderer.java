package com.tsukanix.arcanum.client.ruin;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.ruin.Ruins;
import com.tsukanix.arcanum.ruin.SpellKeeper;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Registry;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Ce que le Garde-sort montre à ce joueur : le bâton debout au milieu, un minerai sur chaque griffe, une rune qui tourne sur le plateau.
 * Rien de tout cela s'il a déjà pris la récompense : le socle est vide, sans que les autres joueurs voient de différence.
 */
public final class KeeperRenderer implements BlockEntityRenderer<SpellKeeper.Keeper, KeeperRenderer.State> {
	private static final RenderType RUNE = RenderTypes.entityTranslucentEmissive(Arcanum.id("textures/entity/infusion_rune.png"));
	/** Dessus du plateau, et demi-largeur de la rune. */
	private static final float PLATE = 10.2F / 16;
	private static final float RUNE_SIZE = 0.26F;
	/** Les griffes : distance au centre et hauteur de leur pointe. */
	private static final float CLAW = 5F / 16;
	private static final float CLAW_TOP = 14F / 16;

	private record Shown(ItemStack staff, ItemStack gem) {
	}

	private static final Map<Ruin, Shown> SHOWN = new EnumMap<>(Ruin.class);

	private final ItemModelResolver items;

	private KeeperRenderer(ItemModelResolver items) {
		this.items = items;
	}

	/** Associe le bloc à son dessin. */
	public static void init() {
		BlockEntityRendererProvider<SpellKeeper.Keeper, State> keeper = context -> new KeeperRenderer(context.itemModelResolver());
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Arcanum.id("spell_keeper"), keeper);
	}

	static final class State extends BlockEntityRenderState {
		private final ItemStackRenderState staff = new ItemStackRenderState();
		private final ItemStackRenderState gem = new ItemStackRenderState();
		private boolean full;
		private float time;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SpellKeeper.Keeper keeper, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(keeper, s, partial, camera, breaking);
		Ruin ruin = keeper.getBlockState().getValue(SpellKeeper.RUIN);
		var player = Minecraft.getInstance().player;
		s.full = keeper.getLevel() != null && player != null && !Ruins.taken(player, ruin);
		if (!s.full) {
			return;
		}
		s.time = keeper.getLevel().getGameTime() % 72000 + partial;
		Shown shown = SHOWN.computeIfAbsent(ruin, r -> new Shown(ModItems.staff(Ruins.gift(r).spell()), new ItemStack(Ruins.gift(r).gem())));
		items.updateForTopItem(s.staff, shown.staff, ItemDisplayContext.NONE, keeper.getLevel(), null, 0);
		items.updateForTopItem(s.gem, shown.gem, ItemDisplayContext.NONE, keeper.getLevel(), null, 0);
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		if (!s.full) {
			return;
		}
		pose.pushPose();
		pose.translate(0.5F, 1.32F + 0.05F * Mth.sin(s.time * 0.06F), 0.5F);
		pose.rotateDegrees(Axis.YP, s.time * 1.5F);
		pose.rotateDegrees(Axis.ZP, 45); // l'image du bâton est en diagonale : ici il se tient debout
		pose.scale(0.8F, 0.8F, 0.8F);
		s.staff.submit(pose, out, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
		for (int i = 0; i < 4; i++) {
			pose.pushPose();
			pose.translate(0.5F + (i % 2 == 0 ? -CLAW : CLAW), CLAW_TOP + 0.17F + 0.02F * Mth.sin(s.time * 0.08F + i * 1.6F), 0.5F + (i < 2 ? -CLAW : CLAW));
			pose.rotateDegrees(Axis.YP, -s.time * 2 + i * 90);
			pose.scale(0.24F, 0.24F, 0.24F);
			s.gem.submit(pose, out, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
		pose.pushPose();
		pose.translate(0.5F, PLATE, 0.5F);
		pose.rotateDegrees(Axis.YP, s.time);
		out.submitCustomGeometry(pose, RUNE, (at, v) -> {
			for (int i = 0; i < 4; i++) {
				float x = i < 2 ? -RUNE_SIZE : RUNE_SIZE;
				float z = i == 0 || i == 3 ? -RUNE_SIZE : RUNE_SIZE;
				v.addVertex(at, x, 0, z).setColor(0xFFFFFFFF).setUv(x < 0 ? 0 : 1, z < 0 ? 0 : 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(at, 0, 1, 0);
			}
		});
		pose.popPose();
	}
}
