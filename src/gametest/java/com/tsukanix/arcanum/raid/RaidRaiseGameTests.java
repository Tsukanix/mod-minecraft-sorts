package com.tsukanix.arcanum.raid;

import com.tsukanix.arcanum.Guests;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaGameTests;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Relever un allié à terre avec un sort ({@link Raids#raise}, Aube première). */
public class RaidRaiseGameTests {
	/** Trois alliés à terre : l'aube en relève deux, avec 40 % de leur vie ; le troisième attend. */
	@GameTest(maxTicks = 6000, environment = "arcanum:raid_ultimes_1")
	public void dawnRaisesTwo(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = java.util.stream.Stream.generate(() -> Guests.survival(Guests.leaving(helper, ArenaGameTests.player(helper)))).limit(4).toList();
		ServerPlayer a = all.getFirst();
		List<ServerPlayer> others = all.subList(1, 4);
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("colosseum", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenWaitUntil(() -> helper.assertTrue(Raids.of(a).fighting(), "Le combat commence"))
			.thenExecuteAfter(2, () -> {
				Mana.setInfinite(a, true);
				for (ServerPlayer p : others) {
					p.teleportTo(p.level(), a.getX() + 1 + others.indexOf(p), a.getY(), a.getZ() + 1, java.util.Set.of(), 0F, 0F, true);
					ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(p, p.level().damageSources().generic(), 1000F);
				}
			})
			.thenExecuteAfter(1, () -> {
				long down = others.stream().filter(Raids::isDown).count();
				boolean standing = Raids.raise(a, others.getFirst());
				boolean cast = SpellCaster.castInstant(a, SpellRegistry.get(Arcanum.id("first_dawn")));
				List<ServerPlayer> up = others.stream().filter(p -> !Raids.isDown(p)).toList();
				String health = up.stream().map(p -> p.getHealth() + "/" + p.getMaxHealth()).toList().toString();
				boolean right = up.stream().allMatch(p -> Math.abs(p.getHealth() - 0.4F * p.getMaxHealth()) < 0.01F);
				SpellCaster.cancelAll(a);
				Raids.stop(server);
				all.forEach(server.getPlayerList()::remove);
				Arcanum.LOGGER.info("[ultimes] aube en raid : {} à terre, {} relevés, vie {}", down, up.size(), health);
				helper.assertTrue(down == 3, "Trois à terre : " + down);
				helper.assertFalse(standing, "On ne relève pas quelqu'un qui est debout");
				helper.assertTrue(cast, "Le sort ne part pas");
				helper.assertTrue(up.size() == 2 && right, "Deux relevés à 40 % : " + health);
			})
			.thenSucceed();
	}
}
