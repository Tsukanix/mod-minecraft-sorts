package com.tsukanix.arcanum.skill;

import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.tsukanix.arcanum.arena.PvpCommands;
import com.tsukanix.arcanum.progress.Townsfolk;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Le choix d'une compétence depuis l'écran, et les commandes des arbres. */
public final class SkillNetwork {
	/** Distance à laquelle on parle encore à celui qui fait oublier. */
	private static final double TALK = 8;

	private static final SuggestionProvider<CommandSourceStack> TREES = SuggestionProviders.serverOnly(
		(server, context, builder) -> SuggestionContext.suggest(Tree.all().stream().map(Tree::id), builder));

	private SkillNetwork() {
	}

	static void init() {
		PayloadTypeRegistry.serverboundPlay().register(SkillPayload.TYPE, SkillPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SkillPayload.TYPE, (payload, context) -> {
			Tree tree = Tree.byId(payload.tree());
			Node node = Node.byId(payload.node());
			ServerPlayer p = context.player();
			if (tree != null && node != null && Skills.take(p, tree, node)) {
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.7F, 1.3F);
			}
		});
	}

	/** {@code /arcanum skills forget} (bouton d'Odilon) et {@code /arcanum skills set <arbre> <niveau>} (hôte, pour essayer). */
	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("skills")
			.then(Commands.literal("forget").executes(c -> forget(c.getSource().getPlayerOrException())))
			.then(Commands.literal("set").requires(PvpCommands.HOST).then(Commands.argument("tree", StringArgument.word())
				.suggests(TREES)
				.then(Commands.argument("level", IntegerArgument.integer(0, Tree.MAX_LEVEL)).executes(c -> {
					Tree tree = Tree.byId(StringArgument.getString(c, "tree"));
					if (tree == null) {
						return 0;
					}
					int level = IntegerArgument.getInteger(c, "level");
					Skills.setLevel(c.getSource().getPlayerOrException(), tree, level);
					c.getSource().sendSuccess(() -> Component.translatable("command.arcanum.skills.set", tree.title(), level), false);
					return 1;
				}))));
	}

	private static int forget(ServerPlayer p) {
		if (!Townsfolk.untangler(p, TALK)) {
			p.sendSystemMessage(Component.translatable("message.arcanum.skill.odilon").withStyle(ChatFormatting.GRAY));
			return 0;
		}
		Skills.forget(p);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 0.7F);
		p.sendSystemMessage(Component.translatable("message.arcanum.skill.forgot").withStyle(ChatFormatting.AQUA));
		return 1;
	}
}
