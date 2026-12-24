package com.tsukanix.arcanum.arena;

import java.util.Set;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.impl.attachment.AttachmentRegistryImpl;
import net.minecraft.resources.Identifier;

/** Ce que le mod a déclaré au démarrage, avant toute connexion : un client n'accepte que cela du serveur. */
public class EarlyAttachments implements ModInitializer {
	static Set<Identifier> synced = Set.of();
	static boolean stash;

	@Override
	public void onInitialize() {
		com.tsukanix.arcanum.progress.Adventure.byDefault = false;
		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			synced = Set.copyOf(AttachmentRegistryImpl.getSyncableAttachments());
			stash = AttachmentRegistryImpl.get(com.tsukanix.arcanum.Arcanum.id("colosseum_stash")) != null;
		});
		// Le monde des essais est gardé d'un lancement à l'autre : un essai d'aventure raté ne doit pas laisser 60 de mana aux suivants.
		ServerLifecycleEvents.SERVER_STARTED.register(server -> com.tsukanix.arcanum.progress.Adventure.set(server, false));
	}
}
