package com.tsukanix.arcanum.arena;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Couleurs des deux camps. Les noms au-dessus des têtes sont teintés par une équipe du tableau de Minecraft, le temps de la
 * partie ; celle que le joueur avait avant lui est rendue en sortant. Qui peut blesser qui se décide dans {@link ArenaMatch}.
 */
final class ArenaTeams {
	private static final ChatFormatting[] COLORS = { ChatFormatting.WHITE, ChatFormatting.RED, ChatFormatting.BLUE };
	/** Équipe d'avant la partie, par joueur (chaîne vide : aucune). */
	private static final Map<UUID, String> BEFORE = new HashMap<>();

	private ArenaTeams() {
	}

	static MutableComponent name(int team) {
		return Component.translatable("team.arcanum." + team).withStyle(COLORS[team]);
	}

	static Component paint(String player, int team) {
		return team == 0 ? Component.literal(player) : Component.literal(player).withStyle(COLORS[team]);
	}

	static void join(ServerPlayer p, int team) {
		if (team == 0) {
			return;
		}
		Scoreboard board = p.level().getServer().getScoreboard();
		PlayerTeam before = board.getPlayersTeam(p.getScoreboardName());
		String id = "arcanum_" + team;
		if (before == null || !before.getName().startsWith("arcanum_")) {
			BEFORE.put(p.getUUID(), before == null ? "" : before.getName());
		}
		PlayerTeam mine = board.getPlayerTeam(id);
		if (mine == null) {
			mine = board.addPlayerTeam(id);
			mine.setDisplayName(name(team));
			mine.setColor(java.util.Optional.of(net.minecraft.world.scores.TeamColor.valueOf(COLORS[team].name())));
		}
		board.addPlayerToTeam(p.getScoreboardName(), mine);
	}

	static void leave(ServerPlayer p) {
		Scoreboard board = p.level().getServer().getScoreboard();
		PlayerTeam now = board.getPlayersTeam(p.getScoreboardName());
		String before = BEFORE.remove(p.getUUID());
		if (now == null || !now.getName().startsWith("arcanum_")) {
			return;
		}
		board.removePlayerFromTeam(p.getScoreboardName(), now);
		PlayerTeam old = before == null || before.isEmpty() ? null : board.getPlayerTeam(before);
		if (old != null) {
			board.addPlayerToTeam(p.getScoreboardName(), old);
		}
		if (now.getPlayers().isEmpty()) {
			board.removePlayerTeam(now);
		}
	}
}
