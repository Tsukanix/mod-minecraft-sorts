package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.mana.Mana;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Outils communs aux tests automatiques (joueur de test, sol de test). */
final class GameTestSupport {
	private GameTestSupport() {
	}

	/**
	 * Joueur de test (faux joueur Minecraft, mode créatif) placé dans la zone du test, mana infinie, sans cooldown.
	 * À retirer avec {@link #remove} à la fin du test.
	 */
	static ServerPlayer player(GameTestHelper helper, Vec3 relative, float pitch) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		// Le joueur de test est créé en créatif ; en vague 6, la mana ignore les joueurs créatifs (toujours 100 %).
		// On lui retire les pouvoirs de construction du créatif pour que la mana se comporte comme pour un joueur normal.
		player.getAbilities().instabuild = false;
		player.snapTo(helper.absoluteVec(relative));
		player.setYRot(0);
		player.setXRot(pitch);
		Mana.setInfinite(player, true);
		SpellCaster.clearCooldowns(player);
		return player;
	}

	static ServerPlayer player(GameTestHelper helper) {
		return player(helper, new Vec3(4.5, 1, 4.5), 30);
	}

	/** Règle l'heure du monde. Un sort qui dépend du ciel ne doit pas dépendre de l'heure laissée par les tests d'avant. */
	static void time(GameTestHelper helper, long ticks) {
		var level = helper.getLevel();
		level.getServer().clockManager().setTotalTicks(com.tsukanix.arcanum.arena.ArenaLevel.clock(level), ticks);
	}

	static void remove(GameTestHelper helper, ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().remove(player);
	}

	/** Sol varié de 8 × 8 (herbe, terre, pierre, un peu d'herbes hautes et d'eau) pour que les sorts aient de quoi agir. */
	static void floor(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 0, z, (x + z) % 5 == 0 ? Blocks.STONE : x < 2 ? Blocks.DIRT : Blocks.GRASS_BLOCK);
			}
		}
		helper.setBlock(6, 1, 6, Blocks.SHORT_GRASS);
		helper.setBlock(6, 1, 2, Blocks.SHORT_GRASS);
		helper.setBlock(1, 0, 6, Blocks.WATER);
	}
}
