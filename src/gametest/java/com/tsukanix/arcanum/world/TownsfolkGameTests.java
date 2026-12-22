package com.tsukanix.arcanum.world;

import com.mojang.serialization.JsonOps;
import com.tsukanix.arcanum.progress.Townsfolk;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;

/** Les gens de Hautaccord : posés une seule fois, avec un dialogue que le jeu sait envoyer, et un cadeau par joueur. */
public class TownsfolkGameTests {
	@GameTest(maxTicks = 60)
	public void townsfolkSettleAndTalk(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos home = helper.absolutePos(BlockPos.ZERO).above(60);
		for (BlockPos q : BlockPos.betweenClosed(home.offset(-8, -1, -19), home.offset(8, -1, 8))) {
			level.setBlockAndUpdate(q, Blocks.STONE.defaultBlockState());
		}
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		helper.runAfterDelay(2, () -> {
			helper.assertTrue(Townsfolk.settle(level, home) == 4, "Il manque quelqu'un");
			helper.assertTrue(Townsfolk.settle(level, home) == 4 && Townsfolk.all(level, home).size() == 4, "Des doubles : " + Townsfolk.all(level, home).size());
			Townsfolk.all(level, home).forEach(m -> helper.assertTrue(m.isInvulnerable() && m.getProfile().skinPatch().body().isPresent(), "Texture ou protection absente"));
			var ops = RegistryOps.create(JsonOps.INSTANCE, level.registryAccess());
			int before = p.getInventory().getNonEquipmentItems().stream().mapToInt(i -> i.getCount()).sum();
			for (int turn = 0; turn < 2; turn++) {
				for (Townsfolk.Who w : Townsfolk.Who.values()) {
					Dialog.DIRECT_CODEC.encodeStart(ops, Townsfolk.dialog(p, w)).getOrThrow();
				}
			}
			int gifts = p.getInventory().getNonEquipmentItems().stream().mapToInt(i -> i.getCount()).sum() - before;
			helper.assertTrue(gifts == 3, "Cadeaux : " + gifts);
			Townsfolk.all(level, home).forEach(Entity::discard);
			for (BlockPos q : BlockPos.betweenClosed(home.offset(-8, -1, -19), home.offset(8, -1, 8))) {
				level.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
			}
			level.getServer().getPlayerList().remove(p);
			helper.succeed();
		});
	}
}
