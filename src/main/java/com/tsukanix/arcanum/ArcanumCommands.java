package com.tsukanix.arcanum;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Commandes de test (op seulement) : /arcanum cast &lt;sort&gt; */
public final class ArcanumCommands {
	private ArcanumCommands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
			Commands.literal(Arcanum.MOD_ID)
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.literal("cast")
					.then(Commands.argument("spell", IdentifierArgument.id())
						.suggests((c, b) -> SuggestionContext.suggestResource(SpellRegistry.all().stream().map(Spell::id), b))
						.executes(c -> cast(c.getSource(), IdentifierArgument.getId(c, "spell")))))));
	}

	private static int cast(CommandSourceStack source, Identifier id) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		Spell spell = SpellRegistry.get(id);
		if (spell == null) {
			source.sendFailure(Component.translatable("commands.arcanum.unknown_spell", id.toString()));
			return 0;
		}
		if (!SpellCaster.castInstant(player, spell)) {
			source.sendFailure(Component.translatable("commands.arcanum.cast_failed", Component.translatable(spell.translationKey())));
			return 0;
		}
		return 1;
	}
}
