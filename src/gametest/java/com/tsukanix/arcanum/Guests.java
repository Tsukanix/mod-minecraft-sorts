package com.tsukanix.arcanum;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** Les joueurs d'un essai : ils repartent avec lui. Oubliés, ils entrent tous dans la partie du Colisée suivante, et la loge déborde. */
public final class Guests {
	private Guests() {
	}

	public static ServerPlayer invite(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		helper.runBeforeTestEnd(() -> {
			if (p.level().getServer().getPlayerList().getPlayers().contains(p)) {
				p.level().getServer().getPlayerList().remove(p);
			}
		});
		return p;
	}
}
