package com.tsukanix.arcanum;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.mana.ManaData;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Commandes de test (op seulement) : /arcanum cast &lt;sort&gt; */
public final class ArcanumCommands {
	/**
	 * Auto-complétion des sorts. En 26.4, une suggestion en lambda brute est refusée (#33) :
	 * il faut passer par SuggestionProviders.serverOnly, comme les commandes vanilla.
	 */
	private static final SuggestionProvider<CommandSourceStack> SUGGEST_SPELLS = SuggestionProviders.serverOnly(
		(server, context, builder) -> SuggestionContext.suggestResource(SpellRegistry.all().stream().map(Spell::id), builder));

	private ArcanumCommands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			// Une commande refusée par le jeu ne doit jamais bloquer l'ouverture du monde.
			try {
				dispatcher.register(
			Commands.literal(Arcanum.MOD_ID)
				// Le droit d'opérateur est demandé par sous-commande : join et leave du grand Colisée sont pour tous.
				.then(com.tsukanix.arcanum.arena.PvpCommands.build())
				.then(op("cast")
					.then(Commands.argument("spell", IdentifierArgument.id())
						.suggests(SUGGEST_SPELLS)
						.executes(c -> cast(c.getSource(), IdentifierArgument.getId(c, "spell")))))
				// Vague 11 : les livres sont devenus des bâtons ; « books » reste pour les habitudes.
				.then(op("staffs")
					.executes(c -> {
						StarterBooks.giveAll(c.getSource().getPlayerOrException());
						return 1;
					}))
				.then(op("books")
					.executes(c -> {
						StarterBooks.giveAll(c.getSource().getPlayerOrException());
						return 1;
					}))
				// Vague 11 : remet à plein le bâton en main (en attendant la table de rechargement).
				.then(op("recharge")
					.executes(c -> {
						var stack = c.getSource().getPlayerOrException().getMainHandItem();
						if (!(stack.getItem() instanceof com.tsukanix.arcanum.item.SpellStaffItem)) {
							c.getSource().sendFailure(net.minecraft.network.chat.Component.translatable("command.arcanum.recharge.no_staff"));
							return 0;
						}
						com.tsukanix.arcanum.item.StaffCharges.refill(stack);
						return 1;
					}))
				// Vague 13 : Colisée. La carte vient de Thom ; la partie se centre sur celui qui tape la commande.
				.then(op("colisee")
					.then(Commands.literal("start")
						.executes(c -> startArena(c.getSource(), com.tsukanix.arcanum.arena.Colosseum.DEFAULT_RADIUS, com.tsukanix.arcanum.arena.ArenaMatch.DEFAULT_LIVES))
						.then(Commands.argument("rayon", FloatArgument.floatArg(5, 500))
							.executes(c -> startArena(c.getSource(), FloatArgument.getFloat(c, "rayon"), com.tsukanix.arcanum.arena.ArenaMatch.DEFAULT_LIVES))
							.then(Commands.argument("vies", FloatArgument.floatArg(1, 20))
								.executes(c -> startArena(c.getSource(), FloatArgument.getFloat(c, "rayon"), (int) FloatArgument.getFloat(c, "vies"))))))
					.then(Commands.literal("stop")
						.executes(c -> {
							com.tsukanix.arcanum.arena.Colosseum.stop();
							c.getSource().sendSuccess(() -> Component.translatable("command.arcanum.colosseum.stop"), true);
							return 1;
						}))
					.then(Commands.literal("kit")
						.executes(c -> {
							com.tsukanix.arcanum.arena.Colosseum.giveKit(c.getSource().getPlayerOrException());
							return 1;
						})))
				.then(op("mana")
					.executes(c -> showMana(c.getSource()))
					// 26.4 refuse les types Brigadier bruts (FloatArgumentType) : il faut ceux de Minecraft (FloatArgument).
					.then(Commands.literal("set")
						.then(Commands.argument("amount", FloatArgument.floatArg(0))
							.executes(c -> setMana(c.getSource(), FloatArgument.getFloat(c, "amount")))))
					.then(Commands.literal("full")
						.executes(c -> setMana(c.getSource(), ManaData.DEFAULT_MAX)))
					.then(Commands.literal("half")
						.executes(c -> setMana(c.getSource(), ManaData.DEFAULT_MAX / 2)))
					.then(Commands.literal("empty")
						.executes(c -> setMana(c.getSource(), 0f)))
					.then(Commands.literal("infinite")
						.executes(c -> toggleInfinite(c.getSource())))));
			} catch (RuntimeException e) {
				Arcanum.LOGGER.error("Commandes /arcanum non enregistrées", e);
			}
		});
	}

	/** Sous-commande réservée aux opérateurs. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> op(String name) {
		return Commands.literal(name).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
	}

	private static int startArena(CommandSourceStack source, double radius, int lives) {
		int n = com.tsukanix.arcanum.arena.Colosseum.start(source.getLevel(), net.minecraft.core.BlockPos.containing(source.getPosition()), radius, lives);
		source.sendSuccess(() -> Component.translatable("command.arcanum.colosseum.start", n, (int) radius), true);
		if (!source.getLevel().isPvpAllowed()) {
			source.sendFailure(Component.translatable("command.arcanum.colosseum.no_pvp"));
		}
		return n;
	}

	private static int showMana(CommandSourceStack source) throws CommandSyntaxException {
		ManaData data = Mana.get(source.getPlayerOrException());
		source.sendSuccess(() -> Component.translatable("commands.arcanum.mana.show",
			Math.round(data.current()), Math.round(data.max()), data.infinite() ? "∞" : ""), false);
		return Math.round(data.current());
	}

	private static int setMana(CommandSourceStack source, float amount) throws CommandSyntaxException {
		Mana.set(source.getPlayerOrException(), amount);
		return showMana(source);
	}

	private static int toggleInfinite(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		boolean infinite = !Mana.get(player).infinite();
		Mana.setInfinite(player, infinite);
		source.sendSuccess(() -> Component.translatable(infinite ? "commands.arcanum.mana.infinite_on" : "commands.arcanum.mana.infinite_off"), false);
		return 1;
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
