package com.tsukanix.arcanum;

import java.lang.reflect.Field;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

/** Les joueurs d'un essai : ils repartent avec lui. Oubliés, ils entrent tous dans la partie du Colisée suivante, et la loge déborde. */
public final class Guests {
	private Guests() {
	}

	public static ServerPlayer invite(GameTestHelper helper) {
		return leaving(helper, helper.makeMockServerPlayerInLevel());
	}

	/** Un joueur déjà créé, qui partira lui aussi à la fin, que l'essai soit réussi ou raté. */
	public static ServerPlayer leaving(GameTestHelper helper, ServerPlayer p) {
		info(helper).addListener(new GameTestListener() {
			@Override
			public void testStructureLoaded(GameTestInfo test) {
			}

			@Override
			public void testPassed(GameTestInfo test, GameTestRunner runner) {
				leave(p);
			}

			@Override
			public void testFailed(GameTestInfo test, GameTestRunner runner) {
				leave(p);
			}

			@Override
			public void testAddedForRerun(GameTestInfo test, GameTestInfo again, GameTestRunner runner) {
			}
		});
		return p;
	}

	private static void leave(ServerPlayer p) {
		PlayerList list = p.level().getServer().getPlayerList();
		if (list.getPlayers().contains(p)) {
			list.remove(p);
		}
	}

	/** L'essai ne montre pas sa fin à son aide : {@code runBeforeTestEnd} n'agit qu'à l'expiration du délai. */
	private static GameTestInfo info(GameTestHelper helper) {
		try {
			Field f = GameTestHelper.class.getDeclaredField("testInfo");
			f.setAccessible(true);
			return (GameTestInfo) f.get(helper);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
