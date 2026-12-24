package com.tsukanix.arcanum.spell;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.fx.SpellMusic.SpellScore;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** Musiques de sorts à partition ({@link SpellScore}) : pistes livrées, un seul propriétaire, arrêt à l'annulation. */
public class SpellMusicGameTests {
	private static final List<String> TRACKS = List.of("annihilation.rise", "annihilation.shock", "star_sigils.rise", "star_sigils.burst", "world_tree.rise", "world_tree.bloom",
		"spectral_colossus.rise", "spectral_colossus.march", "spectral_colossus.end",
		"tempest_organ.rise", "tempest_organ.storm",
		"stone_cohort.rise", "stone_cohort.march", "stone_cohort.charge",
		"first_dawn.rise", "first_dawn.theme", "first_dawn.end",
		"sky_whale.rise", "sky_whale.swim", "sky_whale.plunge",
		"zenith_column.rise", "zenith_column.theme", "zenith_column.end",
		"sealed_court.rise", "sealed_court.march", "sealed_court.end");

	/** Chaque piste est enregistrée, déclarée en flux dans sounds.json, et son fichier OGG est dans le mod. */
	@GameTest
	public void tracksRegistered(GameTestHelper helper) throws java.io.IOException {
		com.google.gson.JsonObject sounds;
		try (var in = Arcanum.class.getResourceAsStream("/assets/arcanum/sounds.json")) {
			sounds = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
				.getAsJsonObject();
		}
		for (String track : TRACKS) {
			String key = "music." + track;
			helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(Arcanum.id(key)), "Son non enregistré : " + key);
			helper.assertTrue(sounds.has(key), "Absent de sounds.json : " + key);
			var entry = sounds.getAsJsonObject(key).getAsJsonArray("sounds").get(0).getAsJsonObject();
			helper.assertTrue(entry.get("stream").getAsBoolean(), "Piste sans flux : " + key);
			String file = "/assets/arcanum/sounds/" + entry.get("name").getAsString().substring("arcanum:".length()) + ".ogg";
			helper.assertTrue(Arcanum.class.getResource(file) != null, "Fichier manquant : " + file);
		}
		helper.succeed();
	}

	/** Chaque son du mod a son fichier et ses sous-titres : une lettre perdue dans sounds.json rendait quatre sorts muets. */
	@GameTest
	public void soundFiles(GameTestHelper helper) throws java.io.IOException {
		com.google.gson.JsonObject sounds = json("/assets/arcanum/sounds.json");
		com.google.gson.JsonObject french = json("/assets/arcanum/lang/fr_fr.json");
		for (String key : sounds.keySet()) {
			var entry = sounds.getAsJsonObject(key);
			for (var s : entry.getAsJsonArray("sounds")) {
				String name = s.isJsonObject() ? s.getAsJsonObject().get("name").getAsString() : s.getAsString();
				helper.assertTrue(!name.startsWith("arcanum:") || Arcanum.class.getResource("/assets/arcanum/sounds/" + name.substring(8) + ".ogg") != null, "Fichier manquant pour " + key + " : " + name);
			}
			String subtitle = entry.has("subtitle") ? entry.get("subtitle").getAsString() : "";
			helper.assertTrue(!subtitle.startsWith("subtitles.arcanum") || french.has(subtitle), "Sous-titre manquant : " + subtitle);
		}
		for (String spell : List.of("afterimage.dash", "mirror_palm.gong", "life_thread.bell", "frost_mines.burst", "rune_mill.shot", "ink_doubles.hit", "clear_rain.rain", "twin_gates.pass", "silence_chains.hit", "falcon_shell.blast", "copper_swarm.sting", "slow_hour.stop",
			"wind_road.blow", "oath_bell.chord", "heartwood_grove.heart")) {
			helper.assertTrue(sounds.has(spell), "Sort muet : " + spell);
		}
		helper.succeed();
	}

	private static com.google.gson.JsonObject json(String path) throws java.io.IOException {
		try (var in = Arcanum.class.getResourceAsStream(path)) {
			return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	/** Annihilation annulée pendant la charge, puis Colosse interrompu : plus personne n'écoute. */
	@GameTest(maxTicks = 100)
	public void cancelStopsMusic(GameTestHelper helper) {
		GameTestSupport.floor(helper);
		ServerPlayer player = GameTestSupport.player(helper);
		SpellCaster.press(player, SpellRegistry.get(Arcanum.id("annihilation")));
		SpellScore rise = SpellScore.heardBy(player);
		helper.assertTrue(rise != null && rise.isRunning(), "La charge d'Annihilation est muette");
		helper.runAfterDelay(5, () -> {
			SpellCaster.release(player, true);
			helper.assertTrue(SpellScore.heardBy(player) == null && !rise.isRunning(), "Annihilation annulée : la musique continue");
			SpellCaster.press(player, SpellRegistry.get(Arcanum.id("spectral_colossus")));
			SpellScore march = SpellScore.heardBy(player);
			helper.assertTrue(march != null && march.isRunning(), "Le Colosse est muet");
			helper.runAfterDelay(5, () -> {
				player.setHealth(0); // mort du lanceur : le moteur termine le sort (DIED)
				helper.runAfterDelay(3, () -> {
					helper.assertTrue(SpellScore.heardBy(player) == null && !march.isRunning(), "Lanceur mort : la musique continue");
					GameTestSupport.remove(helper, player);
					helper.succeed();
				});
			});
		});
	}

	/** Deux partitions pour le même auditeur : la dernière gagne, l'ancienne ne peut plus la couper ; la boucle tourne. */
	@GameTest
	public void singleOwner(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		var level = helper.getLevel();
		SpellScore first = new SpellScore(SpellMusic.COLOSSUS_RISE, 2, SpellMusic.COLOSSUS_MARCH, 3, SpellMusic.COLOSSUS_END);
		SpellScore second = new SpellScore(SpellMusic.ANNIHILATION_RISE, SpellMusic.ANNIHILATION_SHOCK);
		first.start(level, player, 1);
		for (int i = 0; i < 9; i++) {
			first.tick(level);
		}
		helper.assertTrue(SpellScore.heardBy(player) == first, "La boucle perd son auditeur");
		second.start(level, player, 1);
		first.tick(level);
		first.stop(level);
		helper.assertTrue(SpellScore.heardBy(player) == second, "L'ancienne partition coupe la nouvelle");
		second.finish(level);
		helper.assertTrue(SpellScore.heardBy(player) == second && !second.isRunning(), "La fin ne joue pas");
		second.stop(level);
		helper.assertTrue(SpellScore.heardBy(player) == null, "La fin n'est pas arrêtée");
		GameTestSupport.remove(helper, player);
		helper.succeed();
	}
}
