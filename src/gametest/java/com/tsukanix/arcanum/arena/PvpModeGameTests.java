package com.tsukanix.arcanum.arena;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Les variantes PVP : vies comptées, colline, drapeau, duel. */
public final class PvpModeGameTests {
	private static final int FIGHT = ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5;

	private static List<ServerPlayer> start(GameTestHelper helper, int players, PvpOptions options) {
		// Une partie prend tous les joueurs connectés : un faux joueur oublié par un autre essai compterait comme un camp de plus.
		var list = helper.getLevel().getServer().getPlayerList();
		List.copyOf(list.getPlayers()).forEach(list::remove);
		List<ServerPlayer> all = IntStream.range(0, players).mapToObj(i -> ArenaGameTests.player(helper)).toList();
		helper.assertTrue(Colosseum.start(helper.getLevel().getServer(), options), "La partie doit se préparer");
		return all;
	}

	private static void to(ServerPlayer p, Vec3 at) {
		p.teleportTo(p.level(), at.x, at.y, at.z, Set.of(), 0F, 0F, true);
	}

	private static void kill(ServerPlayer victim, ServerPlayer killer) {
		ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(victim, victim.level().damageSources().indirectMagic(killer, killer), 1000F);
	}

	private static void end(MinecraftServer server, List<ServerPlayer> all) {
		Colosseum.stop(server);
		all.forEach(server.getPlayerList()::remove);
	}

	/** Deux vies chacun : l'éliminé regarde, le dernier camp gagne, et personne ne reste spectateur à la fin. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_16")
	public void lastTeam(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = start(helper, 2, new PvpOptions(PvpMode.LAST, "colosseum", 0, 2, false));
		ServerPlayer a = all.get(0);
		ServerPlayer b = all.get(1);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(FIGHT, () -> kill(b, a))
			.thenExecuteAfter(ArenaRules.RESPAWN_TICKS + ArenaRules.SHIELD_TICKS + 10, () -> {
				helper.assertTrue(b.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && Colosseum.active(), "Une vie de moins, il revient");
				kill(b, a);
			})
			.thenExecuteAfter(ArenaRules.RESPAWN_TICKS + 10, () -> helper.assertTrue(b.gameMode.getGameModeForPlayer() == GameType.SPECTATOR, "Plus de vies : il regarde"))
			.thenExecuteAfter(ArenaRules.VICTORY_TICKS, () -> {
				helper.assertFalse(Colosseum.active(), "Le dernier camp a gagné ; joueurs connectés : " + server.getPlayerList().getPlayerCount());
				helper.assertTrue(b.gameMode.getGameModeForPlayer() != GameType.SPECTATOR, "Rendu à son mode de jeu");
				end(server, all);
			})
			.thenSucceed();
	}

	/** Seul sur la colline : un point par seconde. À deux camps : rien. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_17")
	public void hill(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = start(helper, 2, PvpOptions.of(PvpMode.HILL));
		Vec3 hill = Vec3.atBottomCenterOf(ColosseumPlan.PLAN.center());
		int[] before = new int[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(FIGHT, () -> {
				helper.assertTrue(ColosseumPlan.PLAN.outside(hill.x, hill.z) < 0, "La colline est dans la zone de jeu");
				to(all.get(0), hill.add(4, 0, 0));
			})
			.thenExecuteAfter(105, () -> {
				before[0] = points();
				helper.assertTrue(before[0] >= 4 && before[0] <= 6, "Cinq secondes, cinq points : " + before[0]);
				to(all.get(1), hill.add(-4, 0, 0));
			})
			.thenExecuteAfter(100, () -> {
				helper.assertTrue(points() <= before[0] + 1, "Disputée : personne ne marque (" + before[0] + " puis " + points() + ")");
				end(server, all);
			})
			.thenSucceed();
	}

	private static int points() {
		ArenaMatch m = Colosseum.match();
		return m.score(1) + m.score(2);
	}

	/** Prendre, tomber, reprendre, rapporter. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_18")
	public void flag(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = start(helper, 2, PvpOptions.of(PvpMode.FLAG));
		ServerPlayer a = all.get(0);
		ServerPlayer b = all.get(1);
		Vec3[] base = {null, Vec3.atBottomCenterOf(ColosseumPlan.PLAN.base(1)), Vec3.atBottomCenterOf(ColosseumPlan.PLAN.base(2))};
		int[] team = new int[2];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(FIGHT, () -> {
				helper.assertTrue(base[1].distanceTo(base[2]) > 60, "Les bases sont loin l'une de l'autre");
				team[0] = Colosseum.match().team(a);
				team[1] = 3 - team[0];
				to(b, new Vec3(0.5, 64, 60.5));
				to(a, base[team[1]]);
			})
			.thenExecuteAfter(3, () -> to(a, new Vec3(0.5, 64, -40.5)))
			.thenExecuteAfter(3, () -> {
				helper.assertTrue(flag(team[1]).distanceTo(a.position()) < 1, "Il porte le drapeau");
				kill(a, b);
			})
			.thenExecuteAfter(4, () -> {
				helper.assertTrue(flag(team[1]).distanceTo(new Vec3(0.5, 64, -40.5)) < 3, "Le drapeau reste où il est tombé");
				to(b, flag(team[1]));
			})
			.thenExecuteAfter(3, () -> {
				helper.assertTrue(flag(team[1]).equals(base[team[1]]), "Son camp le ramène");
				to(b, new Vec3(0.5, 64, 60.5));
			})
			.thenExecuteAfter(ArenaRules.RESPAWN_TICKS + 5, () -> to(a, base[team[1]]))
			.thenExecuteAfter(3, () -> to(a, base[team[0]]))
			.thenExecuteAfter(3, () -> {
				helper.assertTrue(Colosseum.match().score(team[0]) == 1 && Colosseum.match().score(team[1]) == 0, "Un drapeau rapporté");
				helper.assertTrue(flag(team[1]).equals(base[team[1]]), "Il est revenu à sa base");
				end(server, all);
			})
			.thenSucceed();
	}

	private static Vec3 flag(int team) {
		return Colosseum.match().objective().flagAt(team);
	}
}
