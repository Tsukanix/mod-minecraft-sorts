package com.tsukanix.arcanum.client;

import static com.tsukanix.arcanum.client.BlastLab.client;
import static com.tsukanix.arcanum.client.BlastLab.player;
import static com.tsukanix.arcanum.client.BlastLab.server;
import static com.tsukanix.arcanum.client.BlastLab.shot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.progress.Tomes;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.raid.Raids;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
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

	/** Une vue de la ville : d'où, vers quoi, par rapport au pied de la tour. */
	private record View(String name, double x, double z, double y, double tx, double tz, double ty) {
	}

	/**
	 * Hautaccord vue du ciel, de la rue et de l'intérieur. {@code ARCANUM_LAB_VUES} garde celles dont le nom commence par un des
	 * mots donnés, séparés par des virgules ; {@code nom=x/z/y/x/z/y} en ajoute une.
	 */
	static void city() throws Exception {
		int ground = server(s -> Hautaccord.ground());
		List<View> views = new ArrayList<>(List.of(
			new View("ciel_ouest", -250, -170, 170, 0, 0, 30), new View("ciel_braseane", 215, -170, 90, 120, -50, 15), new View("ciel_porte", 330, -170, 50, 240, -109, 10), new View("ciel_canal", 60, -90, 60, 0, 0, 10),
			new View("porte", 292, -133, 6, 200, -91, 22), new View("talus", 345, -150, 40, 300, -137, 0), new View("couronne", 60, 45, 165, 0, 0, 160), new View("passante", 4, -70, 4, 0, 0, 60),
			new View("tour_hall", -10, 9, 9, 6, -4, 9), new View("tour_bassin", 4, 4, 9, -12, 0, 7),
			new View("tour_accord", -9, 8, 30, 4, -4, 29), new View("tour_archives", 1, 9, 54, -4, -4, 53),
			new View("tour_coffre", 4, 5, 79, -5, -4, 77), new View("tour_dortoir", -6, 5, 104, 5, 2, 101),
			new View("tour_horloge", -6, 7, 130, 4, -5, 130), new View("tour_cloche", 0, 9, 153, 0, -8, 153),
			new View("maud", 7, 0, 5.2, 11, 0, 5.8), new View("orsane", 134, -58, 1.5, 138, -60, 2), new View("taule", 131, -69, 1.5, 131, -74, 2), new View("vue_haut", 7, -7, 152, 160, -80, 10),
			new View("rue_braseane", 88, -40, 4, 150, -68, 12), new View("foyer_dehors", 96, -45, 4, 99, -65, 5), new View("foyer_dedans", 99, -57, 3, 99, -66, 3)));
		for (String quarter : List.of("blancveille", "murval", "braseane", "midi", "liesse", "cendreval", "ondelune", "seve", "marge", "colossie", "brises")) {
			BlockPos p = Hautaccord.spot("quartier_" + quarter);
			views.add(new View("quartier_" + quarter, p.getX() * 0.86, p.getZ() * 0.86, 6, p.getX() * 1.25, p.getZ() * 1.25, 18));
		}
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		if (!only.isBlank()) {
			List<String> words = List.of(only.split(","));
			views.removeIf(v -> words.stream().noneMatch(v.name()::startsWith));
			for (String w : words) {
				if (w.contains("=")) {
					double[] n = Arrays.stream(w.substring(w.indexOf('=') + 1).split("/")).mapToDouble(Double::parseDouble).toArray();
					views.add(new View(w.substring(0, w.indexOf('=')), n[0], n[1], n[2], n[3], n[4], n[5]));
				}
			}
		}
		String born = server(s -> player(s).position().toString());
		Arcanum.LOGGER.info("[labo] apparu en {}, sol {}", born, ground);
		server(s -> {
			Adventure.set(s, true);
			return null;
		});
		BlastLab.command("time set noon");
		BlastLab.command("gamemode spectator " + server(s -> player(s).getScoreboardName()));
		for (View v : views) {
			BlastLab.look(v.x() + 0.5, v.z() + 0.5, ground + v.y(), v.tx() + 0.5, v.tz() + 0.5, ground + v.ty());
			BlastLab.settle();
			shot("ville_" + v.name());
			Arcanum.LOGGER.info("[labo] {} : {}", v.name(), BlastLab.fps(1));
		}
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
