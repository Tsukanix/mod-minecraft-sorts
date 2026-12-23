package com.tsukanix.arcanum.raid;

import java.util.function.Predicate;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import com.tsukanix.arcanum.arena.PvpCommands;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /arcanum raid} : start et stop pour l'hôte (même sans triche), join et leave pour tout le monde. */
public final class RaidCommands {
	private static final Predicate<CommandSourceStack> HOST = PvpCommands.HOST;

	private RaidCommands() {
	}

	/** Commande {@code /arcanum <name> start|stop|skip|join|leave}. */
	public static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
		LiteralArgumentBuilder<CommandSourceStack> start = Commands.literal("start").requires(HOST);
		for (String id : Raids.ids()) {
			LiteralArgumentBuilder<CommandSourceStack> raid = Commands.literal(id)
				.executes(c -> start(c.getSource(), id, RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL));
			for (RaidOptions.Variant v : RaidOptions.Variant.values()) {
				LiteralArgumentBuilder<CommandSourceStack> variant = Commands.literal(v.id()).executes(c -> start(c.getSource(), id, v, RaidOptions.Difficulty.NORMAL));
				for (RaidOptions.Difficulty d : RaidOptions.Difficulty.values()) {
					variant.then(Commands.literal(d.id()).executes(c -> start(c.getSource(), id, v, d)));
				}
				raid.then(variant);
			}
			start.then(raid);
		}
		return Commands.literal(name)
			.then(start)
			.then(Commands.literal("stop").requires(HOST).executes(c -> {
				if (!Raids.stop(c.getSource().getServer())) {
					return fail(c.getSource(), "command.arcanum.raid.none");
				}
				c.getSource().sendSuccess(() -> Component.translatable("command.arcanum.raid.stop"), true);
				return 1;
			}))
			.then(Commands.literal("skip").requires(HOST).executes(c -> {
				Raid raid = Raids.any();
				if (raid == null || !raid.skip()) {
					return fail(c.getSource(), "command.arcanum.raid.cannot_skip");
				}
				c.getSource().sendSuccess(() -> Component.translatable("command.arcanum.raid.skip"), true);
				return 1;
			}))
			.then(Commands.literal("join").executes(c -> join(c.getSource())))
			.then(Commands.literal("leave").executes(c -> Raids.leave(c.getSource().getPlayerOrException()) ? 1 : fail(c.getSource(), "command.arcanum.raid.not_in")));
	}

	private static int start(CommandSourceStack source, String raid, RaidOptions.Variant variant, RaidOptions.Difficulty difficulty) {
		String error = Raids.start(source.getServer(), new RaidOptions(raid, variant, difficulty), source.getServer().getPlayerList().getPlayers());
		if (error != null) {
			return fail(source, error);
		}
		source.sendSuccess(() -> Component.translatable("command.arcanum.raid.start", Component.translatable("raid.arcanum.name." + raid),
			Component.translatable("raid.arcanum.variant." + variant.id()), Component.translatable("raid.arcanum.difficulty." + difficulty.id())), true);
		return 1;
	}

	private static int join(CommandSourceStack source) throws CommandSyntaxException {
		return Raids.join(source.getPlayerOrException()) ? 1 : fail(source, "command.arcanum.raid.cannot_join");
	}

	private static int fail(CommandSourceStack source, String key) {
		source.sendFailure(Component.translatable(key));
		return 0;
	}
}
