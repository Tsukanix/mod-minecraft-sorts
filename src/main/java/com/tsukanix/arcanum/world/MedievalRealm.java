package com.tsukanix.arcanum.world;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * « Royaume médiéval » : pack de données intégré au mod, désactivé par défaut.
 *
 * <p>À la création d'un monde : Plus d'options… → Packs de données → passer « Royaume médiéval » à droite.
 * Le pack (resourcepacks/medieval_realm, généré par tools/medieval/generer_cite.py) rend les montagnes
 * bien plus hautes et fait apparaître des cités fortifiées dans les plaines, prés et savanes
 * ({@code /locate structure arcanum:medieval_city}). Un monde créé sans le pack ne change pas.
 */
public final class MedievalRealm {
	public static final Identifier PACK_ID = Arcanum.id("medieval_realm");
	public static final Identifier CITY = Arcanum.id("medieval_city");

	private MedievalRealm() {
	}

	public static void init() {
		CityClusterPlacement.init(); // vague 14 : métropole en grappe de cités
		boolean ok = ResourceLoader.registerBuiltinPack(PACK_ID,
				FabricLoader.getInstance().getModContainer(Arcanum.MOD_ID).orElseThrow(),
				Component.translatable("pack.arcanum.medieval_realm"), PackActivationType.NORMAL);
		if (!ok) {
			Arcanum.LOGGER.warn("Pack intégré « Royaume médiéval » introuvable dans le jar");
		}
	}
}
