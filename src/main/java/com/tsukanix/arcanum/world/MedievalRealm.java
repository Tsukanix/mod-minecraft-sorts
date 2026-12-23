package com.tsukanix.arcanum.world;

import java.util.Comparator;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.progress.Townsfolk;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.LevelData;

/**
 * « Royaume médiéval » : pack de données intégré au mod, désactivé par défaut.
 *
 * <p>À la création d'un monde : Plus d'options… → Packs de données → passer « Royaume médiéval » à droite.
 * Le pack (resourcepacks/medieval_realm, généré par tools/medieval/generer_cite.py) rend les montagnes
 * bien plus hautes et pose <b>une seule métropole</b> (une quarantaine de quartiers fortifiés, ~830 blocs de rayon),
 * centrée sur l'origine du monde ; le point d'apparition est placé en son centre à la création du monde
 * (vague 15). Un monde créé sans le pack ne change pas.
 */
public final class MedievalRealm {
	public static final Identifier PACK_ID = Arcanum.id("medieval_realm");
	public static final Identifier CITY = Arcanum.id("medieval_city");
	public static final ResourceKey<StructureSet> CITY_SET =
			ResourceKey.create(Registries.STRUCTURE_SET, Arcanum.id("medieval_cities"));

	private MedievalRealm() {
	}

	/** Déclare le pack de données optionnel, le placement en grappe et la prégénération. */
	public static void init() {
		CityClusterPlacement.init(); // vague 14 : métropole en grappe de cités
		CityPregen.init(); // métropole générée pendant l'écran de chargement d'un monde neuf
		boolean ok = ResourceLoader.registerBuiltinPack(PACK_ID,
				FabricLoader.getInstance().getModContainer(Arcanum.MOD_ID).orElseThrow(),
				Component.translatable("pack.arcanum.medieval_realm"), PackActivationType.NORMAL);
		if (!ok) {
			Arcanum.LOGGER.warn("Pack intégré « Royaume médiéval » introuvable dans le jar");
		}
		ServerLifecycleEvents.SERVER_STARTED.register(MedievalRealm::spawnInCity);
	}

	/** Monde neuf avec le pack : le point d'apparition va au centre de la métropole (premier quartier, à l'origine). */
	private static void spawnInCity(MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (level.getGameTime() > 20) {
			return; // monde déjà joué : on ne déplace pas l'apparition
		}
		Structure city = server.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(CITY);
		if (city == null) {
			return; // pack non activé
		}
		BlockPos target = cityCenter(level, city);
		if (target == null) {
			Arcanum.LOGGER.warn("Royaume médiéval : pas de métropole à l'origine, apparition laissée telle quelle");
			return;
		}
		target = arrival(level, target);
		if (level.getGameRules().get(GameRules.RESPAWN_RADIUS) == 10) {
			level.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, server); // sinon le jeu tire une place à 10 blocs près, souvent un toit
		}
		level.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, target, 0F, 0F));
		Arcanum.LOGGER.info("Royaume médiéval : apparition au centre de la métropole ({})", target.toShortString());
	}

	/** La case de rue la plus proche du centre : la place peut être un château ou une cathédrale, et l'on arriverait sur son toit. */
	static BlockPos arrival(ServerLevel level, BlockPos center) {
		for (int x = center.getX() - 24 >> 4; x <= center.getX() + 24 >> 4; x++) {
			for (int z = center.getZ() - 24 >> 4; z <= center.getZ() + 24 >> 4; z++) {
				level.getChunk(x, z); // au démarrage d'un monde neuf seulement ; la métropole est déjà générée
			}
		}
		return Townsfolk.street(level, center).stream().min(Comparator.comparingDouble(p -> p.distSqr(center))).orElse(center);
	}

	/** Centre de la place du quartier central (posé au tronçon 0, 0), au-dessus du sol. */
	static BlockPos cityCenter(ServerLevel level, Structure city) {
		// Optimisation : le départ de la structure suffit (étape STRUCTURE_STARTS), sans forcer la génération complète.
		ChunkAccess chunk = level.getChunk(0, 0, ChunkStatus.STRUCTURE_STARTS, true);
		StructureStart start = chunk == null ? null : chunk.getStartForStructure(city);
		return start == null || start.getPieces().isEmpty() ? null : center(level, start);
	}

	/** Milieu de la première pièce de ce quartier : sa place, au ras du sol. */
	static BlockPos center(ServerLevel level, StructureStart start) {
		BoundingBox box = start.getPieces().get(0).getBoundingBox();
		int x = (box.minX() + box.maxX()) / 2;
		int z = (box.minZ() + box.maxZ()) / 2;
		int y;
		if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null) {
			y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		} else {
			// Tronçon pas encore construit : hauteur du relief calculée par le générateur, sans le construire.
			y = Math.max(box.minY() + 1, level.getChunkSource().getGenerator().getFirstFreeHeight(x, z,
					Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState()));
		}
		return new BlockPos(x, y, z);
	}
}
