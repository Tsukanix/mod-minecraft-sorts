package com.tsukanix.arcanum.infusion;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Les façons de perdre un objet infusé. Au sol (feu, vide, explosion, oubli) : l'entité disparaît avec son objet. Dans la main (usure,
 * repas, bloc posé) : la pile se vide pendant l'action. Un cas oublié n'est pas grave : infuser de nouveau rappelle le souvenir.
 */
public final class Losses {
	private Losses() {
	}

	static void init() {
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			Entity.RemovalReason why = entity.getRemovalReason();
			if (why != null && why.shouldDestroy() && entity instanceof ItemEntity item) {
				Infusion i = Infusion.of(item.getItem()); // ramassé, il est déjà vide
				if (i != null) {
					Memories.lost(level.getServer(), i);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Infusion.clear());
	}

	/** Fait une action qui peut consommer cet objet, et rend son souvenir s'il n'en reste rien. */
	public static <T> T during(@Nullable Level level, ItemStack stack, Supplier<T> action) {
		Infusion i = level == null || level.isClientSide() ? null : Infusion.of(stack);
		T result = action.get();
		if (i != null && stack.isEmpty()) {
			Memories.lost(level.getServer(), i);
		}
		return result;
	}
}
