package com.tsukanix.arcanum.city;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tsukanix.arcanum.Guests;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Les villageois de Hautaccord marchent sans jamais tomber ni passer un mur, et rien d'eux ne reste dans la partie. */
public class CitizenGameTests {
	private static final int SIZE = 9;

	/** Une cour en l'air, avec un trou, un bassin, un mur et une marche : dix villageois s'y promènent vingt secondes. */
	@GameTest(maxTicks = 500)
	public void citizensStayOnTheirFeet(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos home = helper.absolutePos(BlockPos.ZERO).above(70);
		for (BlockPos p : BlockPos.betweenClosed(home.offset(-SIZE, -1, -SIZE), home.offset(SIZE, -1, SIZE))) {
			level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
		}
		level.setBlockAndUpdate(home.offset(3, -1, 3), Blocks.AIR.defaultBlockState());
		level.setBlockAndUpdate(home.offset(-3, -1, 3), Blocks.WATER.defaultBlockState());
		for (int i = -4; i <= 4; i++) {
			level.setBlockAndUpdate(home.offset(i, 0, -4), Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(home.offset(i, 1, -4), Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(home.offset(SIZE, 0, i), Blocks.STONE.defaultBlockState());
		}
		List<Citizen> people = new ArrayList<>();
		List<Vec3> from = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			Citizen c = Citizens.spawn(level, home.offset(i - 5, 0, 0));
			helper.assertTrue(c != null, "Le villageois " + i + " n'est pas apparu");
			people.add(c);
			from.add(c.position());
		}
		double[] walked = new double[1];
		helper.onEachTick(() -> {
			for (int i = 0; i < people.size(); i++) {
				Citizen c = people.get(i);
				if (c.isRemoved()) {
					continue;
				}
				helper.assertTrue(Citizen.stands(level, c.blockPosition()), "Il ne tient pas debout en " + c.blockPosition().subtract(home));
				// un pied peut mordre dans une marche, jamais la tête ; un enfant est plus bas que la marche
				helper.assertTrue(c.isBaby() || level.noCollision(c, c.getBoundingBox().deflate(0.01).setMinY(c.getY() + 1.01)), "La tête dans un mur en " + c.position().subtract(Vec3.atLowerCornerOf(home)));
				walked[0] += c.position().distanceTo(from.get(i));
				from.set(i, c.position());
			}
		});
		helper.runAfterDelay(400, () -> {
			helper.assertTrue(people.stream().noneMatch(Citizen::isRemoved), "Un villageois a disparu");
			helper.assertTrue(walked[0] > 60, "Ils ne marchent presque pas : " + walked[0] + " blocs à dix");
			people.forEach(Citizen::discard);
			for (BlockPos p : BlockPos.betweenClosed(home.offset(-SIZE, -1, -SIZE), home.offset(SIZE, 1, SIZE))) {
				level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
			}
			helper.succeed();
		});
	}

	/** Ni coup, ni échange, ni sauvegarde ; il répond quand on lui parle. */
	@GameTest(maxTicks = 40)
	public void citizensAreHarmless(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
		level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
		Citizen c = Citizens.spawn(level, at);
		ServerPlayer p = Guests.invite(helper);
		helper.runAfterDelay(2, () -> {
			float before = c.getHealth();
			helper.assertFalse(c.hurtServer(level, level.damageSources().playerAttack(p), 1000), "On l'a blessé");
			helper.assertTrue(c.getHealth() == before && c.isAlive(), "Il a perdu de la vie");
			helper.assertTrue(c.mobInteract(p, InteractionHand.MAIN_HAND).consumesAction() && !c.isTrading(), "Il devrait répondre, et ne rien vendre");
			helper.assertFalse(c.shouldBeSaved() || Citizen.TYPE.canSerialize(), "Il serait écrit dans la partie");
			c.discard();
			level.setBlockAndUpdate(at.below(), Blocks.AIR.defaultBlockState());
			level.getServer().getPlayerList().remove(p);
			helper.succeed();
		});
	}

	/** Chaque quartier a ses phrases, dans les trois langues. */
	@GameTest
	public void citizensHaveWords(GameTestHelper helper) throws Exception {
		for (String lang : List.of("fr_fr", "fr_ca", "en_us")) {
			try (var in = new java.io.InputStreamReader(CitizenGameTests.class.getResourceAsStream("/assets/arcanum/lang/" + lang + ".json"), java.nio.charset.StandardCharsets.UTF_8)) {
				JsonObject words = JsonParser.parseReader(in).getAsJsonObject();
				for (String quarter : Citizens.quarters()) {
					for (int i = 0; i < Citizens.WORDS; i++) {
						helper.assertTrue(words.has("citizen.arcanum." + quarter + "." + i), lang + " : il manque la phrase " + i + " de " + quarter);
					}
				}
			}
		}
		helper.assertTrue(Citizens.quarters().size() == 12, "Un quartier n'a pas de villageois");
		helper.succeed();
	}
}
