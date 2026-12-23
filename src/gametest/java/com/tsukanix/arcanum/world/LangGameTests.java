package com.tsukanix.arcanum.world;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Les trois fichiers de langue ont les mêmes textes : sinon le jeu mélange l'anglais et le français. */
public class LangGameTests {
	private static JsonObject texts(String lang) {
		try (InputStream in = LangGameTests.class.getResourceAsStream("/assets/arcanum/lang/" + lang + ".json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Set<String> keys(String lang) {
		return new TreeSet<>(texts(lang).keySet());
	}

	@GameTest
	public void sameTexts(GameTestHelper helper) {
		Set<String> french = keys("fr_fr");
		for (String lang : new String[] {"en_us", "fr_ca"}) {
			Set<String> other = keys(lang);
			Set<String> missing = new TreeSet<>(french);
			missing.removeAll(other);
			other.removeAll(french);
			helper.assertTrue(missing.isEmpty() && other.isEmpty(), lang + " : manquants " + missing + ", en trop " + other);
		}
		helper.succeed();
	}

	/** Les noms de sorts et les titres de musiques ne se traduisent pas : seuls les autres textes suivent la langue du jeu. */
	@GameTest
	public void sameNames(GameTestHelper helper) {
		JsonObject english = texts("en_us");
		for (String lang : new String[] {"fr_fr", "fr_ca"}) {
			JsonObject other = texts(lang);
			for (var spell : SpellRegistry.all()) {
				String key = spell.translationKey();
				String name = english.get(key).getAsString();
				helper.assertTrue(name.equals(other.get(key).getAsString()), lang + " : nom de sort traduit, " + key);
				String staff = "item.arcanum." + key.substring(key.lastIndexOf('.') + 1) + "_staff";
				helper.assertTrue(!other.has(staff) || other.get(staff).getAsString().contains(name), lang + " : nom de sort traduit, " + staff);
			}
			for (String key : english.keySet()) {
				if (key.startsWith("subtitles.arcanum.music.")) {
					String title = english.get(key).getAsString().replaceFirst("^Music: ", "");
					helper.assertTrue(other.get(key).getAsString().endsWith(title), lang + " : titre de musique traduit, " + key);
				}
			}
		}
		helper.succeed();
	}
}
