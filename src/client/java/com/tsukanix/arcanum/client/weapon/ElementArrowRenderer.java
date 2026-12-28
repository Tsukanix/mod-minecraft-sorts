package com.tsukanix.arcanum.client.weapon;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.weapon.ElementArrow;
import com.tsukanix.arcanum.weapon.ElementArrowItem;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;

/** La flèche de Minecraft, avec la texture de son élément. */
public final class ElementArrowRenderer extends ArrowRenderer<ElementArrow, ElementArrowRenderer.State> {
	/** Ce qu'il faut savoir pour la dessiner. */
	static final class State extends ArrowRenderState {
		private Element element = Element.FIRE;
	}

	private ElementArrowRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	/** Associe la flèche en vol à son dessin. */
	public static void init() {
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ElementArrow.TYPE, ElementArrowRenderer::new);
	}

	@Override
	protected Identifier getTextureLocation(State state) {
		return Arcanum.id("textures/entity/projectiles/" + ElementArrowItem.id(state.element) + ".png");
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ElementArrow arrow, State state, float partial) {
		super.extractRenderState(arrow, state, partial);
		state.element = arrow.element();
	}
}
