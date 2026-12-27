package com.tsukanix.arcanum.map;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Les quêtes choisies dans le journal : la barre du haut les suit. La quête principale est suivie au départ. */
public final class Followed {
	/** Au plus : au-delà, la barre ne se lit plus. */
	public static final int MAX = 3;

	private static final AttachmentType<List<String>> DATA = AttachmentRegistry.create(Arcanum.id("followed"), b -> b.persistent(Codec.STRING.listOf()).copyOnDeath());

	private Followed() {
	}

	static void init() {
		// La classe chargée, l'attachement est déclaré avant le premier joueur.
	}

	private static List<String> of(ServerPlayer p) {
		return p.getAttachedOrElse(DATA, List.of(QuestStep.Line.MAIN.id()));
	}

	/** Suit-il cette suite d'étapes ? */
	public static boolean is(ServerPlayer p, QuestStep.Line line) {
		return of(p).contains(line.id());
	}

	/** Suit cette quête, ou arrête de la suivre. */
	static void toggle(ServerPlayer p, QuestStep.Line line) {
		List<String> now = new ArrayList<>(of(p));
		if (!now.remove(line.id())) {
			if (now.size() >= MAX) {
				p.sendSystemMessage(Component.translatable("message.arcanum.map.full", MAX).withStyle(ChatFormatting.GRAY));
				return;
			}
			now.add(line.id());
		}
		p.setAttached(DATA, List.copyOf(now));
		Maps.goals(p);
	}

	/** {@code /arcanum follow <suite>} : les cases du journal. */
	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("follow").then(Commands.argument("line", StringArgument.word()).executes(c -> {
			ServerPlayer p = c.getSource().getPlayerOrException();
			for (QuestStep.Line line : QuestStep.Line.values()) {
				if (line.id().equals(StringArgument.getString(c, "line")) && Quests.started(p, line)) {
					toggle(p, line);
					Quests.open(p);
					return 1;
				}
			}
			return 0;
		}));
	}
}
