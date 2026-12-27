package com.tsukanix.arcanum.progress;

import java.util.List;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.arena.PvpCommands;
import com.tsukanix.arcanum.arena.Training;
import com.tsukanix.arcanum.mana.ManaData;
import com.tsukanix.arcanum.quest.Quests;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Le mode aventure : on commence sans rien, la mana part de 60, les sorts se fabriquent, se trouvent et se gagnent. Actif dans
 * un nouveau monde ; un monde déjà commencé garde l'ancien mode (bâton maître offert, 100 de mana), utile pour tester.
 * {@code /arcanum adventure on|off} change de mode.
 */
public final class Adventure {
	/** Mana du début, gain par raid gagné, et nombre de raids qui comptent. */
	static final float FIRST_MANA = 60;
	static final float MANA_PER_RAID = 10;
	static final int MANA_RAIDS = 4;

	/** Les tests et le laboratoire tournent dans des mondes neufs, en mode test. */
	public static boolean byDefault = true;

	private static final AttachmentType<Boolean> DATA = AttachmentRegistry.create(Arcanum.id("adventure"), b -> b.persistent(Codec.BOOL));

	private Adventure() {
	}

	/** Branche la progression, les succès, les habitants, et décide du mode à la création du monde. */
	public static void init() {
		Progress.init();
		Feats.init();
		Townsfolk.init();
		Quests.init();
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			ServerLevel world = server.overworld();
			if (!world.hasAttached(DATA)) {
				world.setAttached(DATA, byDefault && world.getGameTime() == 0);
			}
		});
	}

	/** Le mode aventure est-il actif dans ce monde ? */
	public static boolean on(MinecraftServer server) {
		return Boolean.TRUE.equals(server.overworld().getAttached(DATA));
	}

	/** Active ou coupe le mode aventure ; le choix est gardé avec le monde. */
	public static void set(MinecraftServer server, boolean on) {
		server.overworld().setAttached(DATA, on);
	}

	/** Mana maximale de ce joueur en ce moment. En JcJ et à l'entraînement, tout le monde a la même. */
	public static float maxMana(ServerPlayer p) {
		if (!on(p.level().getServer()) || Colosseum.fights(p) || Training.has(p)) {
			return ManaData.DEFAULT_MAX;
		}
		return FIRST_MANA + MANA_PER_RAID * Math.min(MANA_RAIDS, Progress.of(p).raids().size());
	}

	/** Commande {@code /arcanum <name> on|off}. */
	public static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
		var root = Commands.literal(name).requires(PvpCommands.HOST).executes(c -> tell(c.getSource()));
		for (boolean on : List.of(true, false)) {
			root.then(Commands.literal(on ? "on" : "off").executes(c -> {
				set(c.getSource().getServer(), on);
				return tell(c.getSource());
			}));
		}
		return root;
	}

	private static int tell(CommandSourceStack source) {
		boolean on = on(source.getServer());
		source.sendSuccess(() -> Component.translatable(on ? "command.arcanum.adventure.on" : "command.arcanum.adventure.off"), true);
		return on ? 1 : 0;
	}
}
