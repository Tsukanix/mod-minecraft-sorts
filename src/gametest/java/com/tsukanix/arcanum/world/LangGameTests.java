package com.tsukanix.arcanum.world;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Les trois fichiers de langue ont les mêmes textes : sinon le jeu mélange l'anglais et le français. */
public class LangGameTests {
	private static Set<String> keys(String lang) {
		try (InputStream in = LangGameTests.class.getResourceAsStream("/assets/arcanum/lang/" + lang + ".json")) {
			JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			return new TreeSet<>(json.keySet());
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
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
}
