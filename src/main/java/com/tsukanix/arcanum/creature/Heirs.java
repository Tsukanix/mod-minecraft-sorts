package com.tsukanix.arcanum.creature;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Les gens de la secte. Ils ne viennent d'aucun monde : ils ont leur propre liste, à côté de {@link CreatureSpawns}, et n'apparaissent
 * jamais tout seuls. Seuls leurs camps les postent, en mode aventure.
 */
public final class Heirs {
	public static final EntityType<Ramasseur> RAMASSEUR = type("ramasseur", EntityType.Builder.<Ramasseur>of(Ramasseur::new, MobCategory.MONSTER).sized(0.7F, 1.9F));
	public static final EntityType<Recitant> RECITANT = type("recitant", EntityType.Builder.<Recitant>of(Recitant::new, MobCategory.MONSTER).sized(0.7F, 1.9F));
	public static final EntityType<PorteCage> PORTE_CAGE = type("porte_cage", EntityType.Builder.<PorteCage>of(PorteCage::new, MobCategory.MONSTER).sized(1, 2));
	public static final EntityType<Notaire> NOTAIRE = type("notaire", EntityType.Builder.<Notaire>of(Notaire::new, MobCategory.MONSTER).sized(0.8F, 2.2F));

	private Heirs() {
	}

	private static <T extends Heir> EntityType<T> type(String id, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Arcanum.id(id));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.clientTrackingRange(8).build(key));
	}

	/** Déclare les quatre rangs. */
	public static void init() {
		FabricDefaultAttributeRegistry.register(RAMASSEUR, Ramasseur.attributes());
		FabricDefaultAttributeRegistry.register(RECITANT, Recitant.attributes());
		FabricDefaultAttributeRegistry.register(PORTE_CAGE, PorteCage.attributes());
		FabricDefaultAttributeRegistry.register(NOTAIRE, Notaire.attributes());
	}

	/** Les quatre rangs, du plus humble au chef. */
	public static List<EntityType<? extends Heir>> all() {
		return List.of(RAMASSEUR, RECITANT, PORTE_CAGE, NOTAIRE);
	}
}
