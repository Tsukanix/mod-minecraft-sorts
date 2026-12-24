package com.tsukanix.arcanum.client;

import static com.tsukanix.arcanum.client.BlastLab.client;
import static com.tsukanix.arcanum.client.BlastLab.player;
import static com.tsukanix.arcanum.client.BlastLab.server;
import static com.tsukanix.arcanum.client.BlastLab.shot;

import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.progress.Tomes;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.raid.Raids;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Le laboratoire du mode histoire : le journal, puis les lieux. */
final class StoryLab {
	private static final Minecraft MC = Minecraft.getInstance();

	private StoryLab() {
	}

	/** Le journal au départ, au milieu et à la fin de l'histoire. */
	static void journal() throws Exception {
		server(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			Adventure.set(s, true);
			return null;
		});
		page("journal_1_depart");
		server(s -> {
			ServerPlayer p = player(s);
			Quests.talked(p, Townsfolk.Who.MAUD);
			p.getInventory().add(ModItems.spellStaffs().getFirst().getDefaultInstance());
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.ANSELME);
			Quests.read(p, Tomes.tome(2));
			Quests.talked(p, Townsfolk.Who.TIBALT);
			Raids.ids().stream().filter(r -> !r.equals("battlefield")).limit(5).forEach(r -> Progress.won(p, r));
			return null;
		});
		page("journal_2_gardiens");
		client(() -> { MC.gui.setScreen(null); return null; });
		Thread.sleep(400);
		shot("journal_3_messages");
		server(s -> {
			ServerPlayer p = player(s);
			Raids.ids().forEach(r -> Progress.won(p, r));
			Quests.check(p);
			Quests.read(p, Tomes.tome(11));
			if (Quests.current(p) != null) {
				throw new IllegalStateException("Étape restante : " + Quests.current(p));
			}
			return null;
		});
		page("journal_4_fin");
	}

	private static void page(String name) throws Exception {
		server(s -> {
			Quests.open(player(s));
			return null;
		});
		Thread.sleep(900);
		shot(name);
	}
}
