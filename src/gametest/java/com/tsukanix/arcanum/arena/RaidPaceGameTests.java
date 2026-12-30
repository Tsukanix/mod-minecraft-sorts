package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidOptions;
import com.tsukanix.arcanum.raid.Raids;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Le poids des onze raids à huit joueurs : quinze secondes de boss, puis quinze de vagues, l'un après l'autre. Chiffres dans le journal ([allure]). */
public class RaidPaceGameTests {
	private static final int FIGHT = 300;
	private static boolean listening;
	private static boolean measuring;
	private static long began;
	private static long sum;
	private static long worst;
	private static int count;

	private static void listen() {
		if (listening) {
			return;
		}
		listening = true;
		ServerTickEvents.START_SERVER_TICK.register(s -> {
			if (measuring) {
				TickPause.start();
				began = System.nanoTime();
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (measuring && began != 0) {
				long own = TickPause.without(System.nanoTime() - began);
				sum += own;
				worst = Math.max(worst, own);
				count++;
			}
		});
	}

	@GameTest(maxTicks = 60000, environment = "arcanum:raid_pace")
	public void eightPlayersInEveryRaid(GameTestHelper helper) {
		listen();
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = IntStream.range(0, 8).mapToObj(i -> com.tsukanix.arcanum.Guests.survival(ArenaGameTests.player(helper))).toList();
		List<RaidOptions> plan = new ArrayList<>();
		for (String id : Raids.ids()) {
			plan.add(new RaidOptions(id, RaidOptions.Variant.BOSS, RaidOptions.Difficulty.NORMAL));
			plan.add(new RaidOptions(id, RaidOptions.Variant.WAVES, RaidOptions.Difficulty.NORMAL));
		}
		int[] step = { 0, 0, 0 }; // raid, ticks de combat, créatures au plus
		List<String> slow = new ArrayList<>();
		Raids.stop(server);
		helper.onEachTick(() -> {
			if (step[0] >= plan.size()) {
				return;
			}
			RaidOptions o = plan.get(step[0]);
			Raid raid = Raids.of(all.getFirst());
			if (step[1] == 0 && raid == null) {
				if (!Raids.busy()) {
					String error = Raids.start(server, o, all);
					helper.assertTrue(error == null, o + " : " + error);
				}
				return;
			}
			if (raid == null || !raid.fighting() && step[1] == 0 || raid.alive() == 0 && step[1] == 0) {
				return;
			}
			for (int i = 0; i < all.size(); i++) { // autour de la créature la plus importante, jamais à terre
				ServerPlayer p = all.get(i);
				p.setHealth(p.getMaxHealth());
				RaidCreature c = raid.creatures().stream().filter(e -> !e.isDeadOrDying()).findFirst().orElse(null);
				if (c != null && step[1] % 40 == 0) {
					double a = i * Math.PI / 4;
					Vec3 spawn = raid.spawnPoint();
					p.teleportTo(p.level(), Math.clamp(c.getX() + Math.cos(a) * 7, spawn.x - 40, spawn.x + 40), spawn.y, c.getZ() + Math.sin(a) * 7, Set.of(), i * 45F, 0F, true);
				}
			}
			if (step[1]++ == 0) {
				sum = worst = began = 0;
				count = 0;
				step[2] = 0;
				measuring = true;
			}
			step[2] = Math.max(step[2], (int) raid.alive());
			if (step[1] >= FIGHT || raid.result() != null) {
				measuring = false;
				double mean = sum / Math.max(1, count) / 10_000 / 100.0;
				Arcanum.LOGGER.info("[allure] {} {} : {} ms par tick en moyenne, {} au pire, sur {} ticks à 8 joueurs, {} créatures au plus", o.raid(), o.variant().id(), mean,
					worst / 10_000 / 100.0, count, step[2]);
				if (mean > 25 || step[2] > 60) {
					slow.add(o.raid() + " " + o.variant().id() + " " + mean + " ms, " + step[2] + " créatures");
				}
				Raids.stop(server);
				step[0]++;
				step[1] = 0;
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(step[0] >= plan.size() && !Raids.busy(), "Raid " + step[0] + " sur " + plan.size());
			all.forEach(server.getPlayerList()::remove);
			helper.assertTrue(slow.isEmpty(), "Trop lourds : " + slow);
		});
	}
}
