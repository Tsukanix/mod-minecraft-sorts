package com.tsukanix.arcanum.arena;

import java.util.function.Predicate;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;

/**
 * {@code /arcanum pvp} : start et stop pour l'hôte (même sans triche), join, leave, spells et score pour tout le monde.
 * {@code /arcanum colisee} est la même commande, sous son premier nom.
 */
public final class PvpCommands {
	private PvpCommands() {
	}

	public static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
		return Commands.literal(name)
			.then(Commands.literal("start").requires(HOST)
				.executes(c -> start(c.getSource(), ArenaRules.KILLS))
				.then(Commands.argument("kills", FloatArgument.floatArg(1, 100))
					.executes(c -> start(c.getSource(), Math.round(FloatArgument.getFloat(c, "kills"))))))
			.then(Commands.literal("teams").requires(HOST)
				.executes(c -> start(c.getSource(), PvpOptions.teams(ArenaRules.KILLS, false)))
				.then(Commands.argument("kills", FloatArgument.floatArg(1, 100))
					.executes(c -> start(c.getSource(), PvpOptions.teams(Math.round(FloatArgument.getFloat(c, "kills")), false)))
					.then(Commands.literal("friendlyfire")
						.executes(c -> start(c.getSource(), PvpOptions.teams(Math.round(FloatArgument.getFloat(c, "kills")), true))))))
			.then(modes(Commands.literal("mode").requires(HOST)))
			.then(Commands.literal("stop").requires(HOST)
				.executes(c -> stop(c.getSource())))
			.then(Commands.literal("join")
				.executes(c -> join(c.getSource())))
			.then(Commands.literal("leave")
				.executes(c -> leave(c.getSource())))
			.then(Commands.literal("spells")
				.executes(c -> Colosseum.openChoice(c.getSource().getPlayerOrException()) ? 1 : fail(c.getSource(), "command.arcanum.pvp.cannot_choose")))
			.then(Commands.literal("score")
				.executes(c -> score(c.getSource())));
	}

	/** {@code pvp mode <variante> [but] [vies]}, avec les nombres du menu par défaut. */
	private static LiteralArgumentBuilder<CommandSourceStack> modes(LiteralArgumentBuilder<CommandSourceStack> root) {
		for (PvpMode mode : PvpMode.values()) {
			root.then(Commands.literal(mode.id())
				.executes(c -> start(c.getSource(), PvpOptions.of(mode)))
				.then(Commands.argument("goal", FloatArgument.floatArg(0, 1000))
					.executes(c -> start(c.getSource(), new PvpOptions(mode, "colosseum", Math.round(FloatArgument.getFloat(c, "goal")), mode.lives, false)))
					.then(Commands.argument("lives", FloatArgument.floatArg(0, 100))
						.executes(c -> start(c.getSource(), new PvpOptions(mode, "colosseum", Math.round(FloatArgument.getFloat(c, "goal")),
							Math.round(FloatArgument.getFloat(c, "lives")), false))))));
		}
		return root;
	}

	private static int score(CommandSourceStack source) {
		if (!Colosseum.active()) {
			return fail(source, "command.arcanum.pvp.no_match");
		}
		Colosseum.scores().forEach(line -> source.sendSuccess(() -> line, false));
		return 1;
	}

	/** Le propriétaire du monde ouvert en LAN, triche ou pas ; sur un serveur dédié, les opérateurs et la console. */
	private static boolean isHost(PermissionContext context) {
		MinecraftServer server = context.get(PermissionContext.SERVER);
		if (server == null || server.isDedicatedServer() || !(context.get(PermissionContext.ENTITY) instanceof ServerPlayer player)) {
			return context.permissionLevel().isEqualOrHigherThan(PermissionLevel.GAMEMASTERS);
		}
		return server.isSingleplayerOwner(player.nameAndId());
	}

	/** Depuis la 26.4, une condition de commande en lambda brute est refusée : il faut passer par Fabric. */
	static final Predicate<CommandSourceStack> HOST = PermissionPredicates.custom(PvpCommands::isHost, false);

	private static int start(CommandSourceStack source, int kills) {
		return start(source, PvpOptions.solo(kills));
	}

	private static int start(CommandSourceStack source, PvpOptions options) {
		ArenaMap map = ArenaMaps.byId(options.map());
		if (map == null || map.level(source.getServer()) == null) {
			return fail(source, "command.arcanum.pvp.no_dimension");
		}
		if (!Colosseum.start(source.getServer(), options)) {
			return fail(source, "command.arcanum.pvp.busy");
		}
		source.sendSuccess(() -> Component.translatable("command.arcanum.pvp.start", Component.translatable("pvp.arcanum.mode." + options.mode().id())), true);
		return 1;
	}

	private static int stop(CommandSourceStack source) {
		if (!Colosseum.stop(source.getServer())) {
			return fail(source, "command.arcanum.pvp.none");
		}
		source.sendSuccess(() -> Component.translatable("command.arcanum.pvp.stop"), true);
		return 1;
	}

	private static int join(CommandSourceStack source) throws CommandSyntaxException {
		return Colosseum.join(source.getPlayerOrException()) ? 1 : fail(source, "command.arcanum.pvp.cannot_join");
	}

	private static int leave(CommandSourceStack source) throws CommandSyntaxException {
		return Colosseum.leave(source.getPlayerOrException()) ? 1 : fail(source, "command.arcanum.pvp.cannot_leave");
	}

	private static int fail(CommandSourceStack source, String key) {
		source.sendFailure(Component.translatable(key));
		return 0;
	}
}
