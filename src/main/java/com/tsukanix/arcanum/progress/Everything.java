package com.tsukanix.arcanum.progress;

import java.util.Arrays;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.tsukanix.arcanum.infusion.Memories;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.raid.RaidOptions;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.ruin.Camps;
import com.tsukanix.arcanum.ruin.Ruins;
import com.tsukanix.arcanum.skill.Skills;

import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Pour essayer le mod sans tout rejouer : {@code /arcanum tout} finit l'histoire et met tout au plus haut, {@code /arcanum tout annuler}
 * remet le joueur à zéro. Ni objets donnés, ni monde changé.
 */
public final class Everything {
	private Everything() {
	}

	/** Commande {@code /arcanum <name> [annuler] [joueur]}, réservée aux opérateurs. */
	public static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(name).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.executes(c -> run(c.getSource(), c.getSource().getPlayerOrException(), true));
		for (String undo : new String[] {"annuler", "undo"}) {
			root.then(Commands.literal(undo)
				.executes(c -> run(c.getSource(), c.getSource().getPlayerOrException(), false))
				.then(Commands.argument("player", EntityArgument.player()).executes(c -> run(c.getSource(), EntityArgument.getPlayer(c, "player"), false))));
		}
		return root.then(Commands.argument("player", EntityArgument.player()).executes(c -> run(c.getSource(), EntityArgument.getPlayer(c, "player"), true)));
	}

	private static int run(CommandSourceStack source, ServerPlayer p, boolean have) {
		if (have) {
			unlock(p);
		} else {
			clear(p);
		}
		source.sendSuccess(() -> Component.translatable(have ? "command.arcanum.everything.done" : "command.arcanum.everything.undone", p.getDisplayName()), true);
		return 1;
	}

	/** Histoire, raids, succès, arbres, métiers, mana et sorts du Bassin. */
	static void unlock(ServerPlayer p) {
		Progress.all(p, Raids.ids(), Arrays.stream(RaidOptions.Difficulty.values()).map(RaidOptions.Difficulty::id).toList());
		Quests.all(p);
		Skills.all(p);
		Memories.all(p, true);
		Feats.all(p, true);
	}

	/** Ce joueur redevient un débutant ; ce qu'il porte lui reste. */
	static void clear(ServerPlayer p) {
		Progress.clear(p);
		Quests.clear(p);
		Skills.clear(p);
		Memories.all(p, false);
		Ruins.clear(p);
		Camps.clear(p);
		Feats.all(p, false);
	}
}
