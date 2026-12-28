package com.tsukanix.arcanum.client.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsukanix.arcanum.city.Citizen;
import com.tsukanix.arcanum.client.raid.RaidModel;
import com.tsukanix.arcanum.client.raid.RaidRenderState;
import com.tsukanix.arcanum.creature.CreatureSpawns;
import com.tsukanix.arcanum.creature.Heirs;
import com.tsukanix.arcanum.creature.WorldCreature;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/** Dessine un monstre d'un monde : son modèle, ce qui brille sur lui, son geste. */
public final class CreatureRenderer<T extends WorldCreature> extends LivingEntityRenderer<T, RaidRenderState, RaidModel> {
	private CreatureRenderer(EntityRendererProvider.Context context, String model, float shadow) {
		super(context, RaidModel.get(model), shadow);
		addLayer(new RenderLayer<>(this) {
			@Override
			public void submit(PoseStack pose, SubmitNodeCollector out, int light, RaidRenderState state, float yRot, float xRot) {
				Identifier glow = getParentModel().glow;
				if (glow != null && !state.isInvisible) { // à peine visible : rien ne brille
					out.order(1).submitModel(getParentModel(), state, pose, RenderTypes.eyes(glow), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
				}
			}
		});
	}

	/** Associe chaque monstre à son rendu, et la crue à tous les monstres. */
	public static void init() {
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Citizen.TYPE, VillagerRenderer::new); // les passants de Hautaccord
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.SCORION, c -> new CreatureRenderer<>(c, "scorion", 0.6F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.SOUFFLEUR, c -> new CreatureRenderer<>(c, "souffleur", 0.5F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.HAUT_FOURNEAU, c -> new CreatureRenderer<>(c, "haut_fourneau", 1.4F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.CABOTIN, c -> new CreatureRenderer<>(c, "cabotin", 0.4F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.PORTE_FANFARE, c -> new CreatureRenderer<>(c, "porte_fanfare", 0.5F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.TAUREAU_FINALE, c -> new CreatureRenderer<>(c, "taureau_finale", 1.6F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.MARCHE_MUR, c -> new CreatureRenderer<>(c, "marche_mur", 0.6F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.BELIER_DE_TUF, c -> new CreatureRenderer<>(c, "belier_de_tuf", 0.6F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.PORTE_QUI_MARCHE, c -> new CreatureRenderer<>(c, "porte_qui_marche", 1.8F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.GRIMPE_LIERRE, c -> new CreatureRenderer<>(c, "grimpe_lierre", 0.6F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.CERF_RACINE, c -> new CreatureRenderer<>(c, "cerf_racine", 0.7F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.VIEILLE_SOUCHE, c -> new CreatureRenderer<>(c, "vieille_souche", 1.7F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.RACINE, c -> new CreatureRenderer<>(c, "racine", 0.5F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.MEDUSE_DE_CLOCHER, c -> new CreatureRenderer<>(c, "meduse_de_clocher", 0.6F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.PECHEUR_DE_VOIX, c -> new CreatureRenderer<>(c, "pecheur_de_voix", 0.5F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.MAREE_DEBOUT, c -> new CreatureRenderer<>(c, "maree_debout", 1.7F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.VOLEVENT, c -> new CreatureRenderer<>(c, "volevent", 0.5F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.COUPE_CORDE, c -> new CreatureRenderer<>(c, "coupe_corde", 0.7F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.ROC_DES_ILES, c -> new CreatureRenderer<>(c, "roc_des_iles", 2.2F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.LANTERNIER, c -> new CreatureRenderer<>(c, "lanternier", 0.4F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.DORT_SOUS_NEIGE, c -> new CreatureRenderer<>(c, "dort_sous_neige", 0.8F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.VEUVE_DE_GLACE, c -> new CreatureRenderer<>(c, "veuve_de_glace", 1.3F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.CIERGE, c -> new CreatureRenderer<>(c, "cierge", 0.4F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.SCARABEE_MIROIR, c -> new CreatureRenderer<>(c, "scarabee_miroir", 0.7F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.OEIL_ERRANT, c -> new CreatureRenderer<>(c, "oeil_errant", 0.6F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.SPHINX_AVEUGLE, c -> new CreatureRenderer<>(c, "sphinx_aveugle", 1.7F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.MAIN_PERDUE, c -> new CreatureRenderer<>(c, "main_perdue", 0.8F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.PORTE_CHAINES, c -> new CreatureRenderer<>(c, "porte_chaines", 0.6F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.ORPHELIN, c -> new CreatureRenderer<>(c, "orphelin", 2.4F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.ROCHER, c -> new CreatureRenderer<>(c, "rocher", 0.9F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.FEUILLE_FOLLE, c -> new CreatureRenderer<>(c, "feuille_folle", 0.5F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.CORRECTEUR, c -> new CreatureRenderer<>(c, "correcteur", 0.5F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.CHAPITRE_MANQUANT, c -> new CreatureRenderer<>(c, "chapitre_manquant", 1.6F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.CASQUE_VIDE, c -> new CreatureRenderer<>(c, "casque_vide", 0.9F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.GUEULE_DE_TRANCHEE, c -> new CreatureRenderer<>(c, "gueule_de_tranchee", 0.1F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.CANON_SOURD, c -> new CreatureRenderer<>(c, "canon_sourd", 1.7F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.BOULET, c -> new CreatureRenderer<>(c, "boulet", 0.8F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.SANS_VISAGE, c -> new CreatureRenderer<>(c, "sans_visage", 0.5F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.BRUME_OUBLI, c -> new CreatureRenderer<>(c, "brume_oubli", 0));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, CreatureSpawns.GRAND_BLANC, c -> new CreatureRenderer<>(c, "grand_blanc", 1.3F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Heirs.RAMASSEUR, c -> new CreatureRenderer<>(c, "ramasseur", 0.6F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Heirs.RECITANT, c -> new CreatureRenderer<>(c, "recitant", 0.5F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Heirs.PORTE_CAGE, c -> new CreatureRenderer<>(c, "porte_cage", 0.8F));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Heirs.NOTAIRE, c -> new CreatureRenderer<>(c, "notaire", 0.6F));
		FloodLayer.init();
		Oblivion.init();
	}

	@Override
	public RaidRenderState createRenderState() {
		return new RaidRenderState();
	}

	@Override
	public void extractRenderState(T e, RaidRenderState s, float partial) {
		super.extractRenderState(e, s, partial);
		s.model = e.model();
		s.form = e.form();
		s.gesture = e.gesture();
		s.gestureTime = e.tickCount - e.poseStart + partial;
		s.gestureLength = e.gestureLength();
		if (e.faint()) { // comme un joueur invisible vu par ses alliés : un voile
			s.isInvisible = true;
			s.isInvisibleToPlayer = false;
		}
	}

	@Override
	protected AABB getBoundingBoxForCulling(T e, float partialTicks) {
		return super.getBoundingBoxForCulling(e, partialTicks).inflate(1);
	}

	@Override
	public Identifier getTextureLocation(RaidRenderState s) {
		return model.texture;
	}

	@Override
	protected boolean shouldShowName(T e, double distance) {
		return e.hasCustomName() && super.shouldShowName(e, distance);
	}
}
