package com.tsukanix.arcanum.map;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.quest.QuestStep;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Les repères de la carte, et les quêtes suivies. */
public class MapGameTests {
	private static long count(ServerPlayer p, Markers.Kind kind) {
		return Markers.of(p).stream().filter(m -> m.type() == kind).count();
	}

	@GameTest
	public void markers(GameTestHelper helper) {
		ServerPlayer p = Guests.invite(helper);
		Markers.add(p, Markers.Kind.LASTING, Markers.named("  Ma maison  "), p.blockPosition());
		Markers.add(p, Markers.Kind.LASTING, Markers.named(""), p.blockPosition().east(40));
		helper.assertTrue(count(p, Markers.Kind.LASTING) == 2, "Deux repères attendus");
		Marker home = Markers.of(p).stream().filter(m -> m.name().getString().equals("Ma maison")).findFirst().orElseThrow();
		Markers.remove(p, home.id());
		helper.assertTrue(count(p, Markers.Kind.LASTING) == 1, "Le repère devrait être effacé");
		helper.succeed();
	}

	/** Un nouveau point à rejoindre remplace l'ancien, et s'efface quand on y arrive. */
	@GameTest(maxTicks = 100)
	public void waypoint(GameTestHelper helper) {
		ServerPlayer p = Guests.invite(helper);
		Markers.add(p, Markers.Kind.POINT, Component.literal("loin"), p.blockPosition().east(500));
		helper.assertTrue(count(p, Markers.Kind.POINT) == 1, "Le point manque");
		Markers.add(p, Markers.Kind.POINT, Component.literal("ici"), p.blockPosition());
		helper.succeedWhen(() -> helper.assertTrue(Markers.of(p).stream().noneMatch(m -> m.name().getString().equals("ici")), "Arrivé, le point devrait s'effacer"));
	}

	@GameTest
	public void atMostThreeQuests(GameTestHelper helper) {
		ServerPlayer p = Guests.invite(helper);
		for (QuestStep.Line line : QuestStep.Line.values()) {
			if (!Followed.is(p, line)) {
				Followed.toggle(p, line);
			}
		}
		long n = java.util.Arrays.stream(QuestStep.Line.values()).filter(l -> Followed.is(p, l)).count();
		helper.assertTrue(n == Followed.MAX, "Quêtes suivies : " + n);
		helper.succeed();
	}
}
