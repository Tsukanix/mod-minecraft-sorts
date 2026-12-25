package com.tsukanix.arcanum.quest;

import java.util.HashSet;
import java.util.Set;

import com.mojang.serialization.JsonOps;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.progress.Tomes;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.raid.Raids;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** La quête principale : l'ordre des étapes, les événements qui comptent, et ceux qui avancent ensemble. */
public class QuestGameTests {
	private static void at(GameTestHelper helper, ServerPlayer p, QuestStep want) {
		QuestStep now = Quests.current(p);
		helper.assertTrue(now == want, "Étape attendue " + want + ", trouvée " + now);
		Dialog.DIRECT_CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess()), Quests.journal(p)).getOrThrow();
	}

	/** Sans ville, ni quartier à visiter, ni quête de quartier : l'histoire se vit quand même jusqu'au bout. */
	@GameTest
	public void noCityNoQuarter(GameTestHelper helper) {
		for (QuestStep s : QuestStep.values()) {
			helper.assertTrue(s.here() == (s.line() == QuestStep.Line.MAIN && s != QuestStep.DISTRICT && s != QuestStep.DEAD_TOWER && s != QuestStep.HEADQUARTERS), "Étape mal placée : " + s);
			for (String key : new String[] {"quest.arcanum." + s.id(), "quest.arcanum." + s.id() + ".desc"}) {
				helper.assertTrue(Language.getInstance().has(key), "Texte manquant : " + key);
			}
		}
		helper.succeed();
	}

	/** Tout se passe dans un seul tick : le mode aventure est remis comme avant sans gêner les essais voisins. */
	@GameTest
	public void wholeStory(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		boolean before = Adventure.on(server);
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		ServerPlayer friend = helper.makeMockServerPlayerInLevel();
		ServerPlayer far = helper.makeMockServerPlayerInLevel();
		try {
			Adventure.set(server, true);
			for (ServerPlayer q : new ServerPlayer[] {p, friend, far}) {
				q.getInventory().clearContent();
				q.snapTo(helper.absoluteVec(Vec3.ZERO));
			}
			far.snapTo(p.position().add(Quests.TOGETHER + 4, 0, 0));
			at(helper, p, QuestStep.MAUD);
			Quests.talked(p, Townsfolk.Who.TIBALT); // trop tôt : ne compte pas
			at(helper, p, QuestStep.MAUD);
			Quests.talked(p, Townsfolk.Who.MAUD);
			at(helper, p, QuestStep.STAFF);
			at(helper, friend, QuestStep.STAFF);
			at(helper, far, QuestStep.MAUD);
			p.getInventory().add(new ItemStack(ModItems.spellStaffs().getFirst()));
			Quests.check(p);
			at(helper, p, QuestStep.ANSELME);
			Quests.talked(p, Townsfolk.Who.ANSELME);
			Quests.read(p, Tomes.tome(1)); // un autre livre ne compte pas
			at(helper, p, QuestStep.ACCORD);
			Quests.read(p, Tomes.tome(2));
			at(helper, p, QuestStep.BASIN);
			Quests.basin(p);
			at(helper, p, QuestStep.INFUSE);
			Quests.infused(p);
			Quests.talked(p, Townsfolk.Who.TIBALT);
			at(helper, p, QuestStep.FIRST_GUARDIAN);
			int won = 0;
			for (String raid : Raids.ids()) {
				if (raid.equals("battlefield")) {
					continue;
				}
				Progress.won(p, raid);
				won++;
				Quests.check(p);
				at(helper, p, won < 4 ? QuestStep.THREE_MORE : won < 7 ? QuestStep.VOICE : won < 10 ? QuestStep.LAST_THREE : QuestStep.PAGE);
			}
			Quests.read(p, Tomes.tome(11));
			at(helper, p, QuestStep.GENERAL);
			Progress.won(p, "battlefield");
			Quests.check(p);
			at(helper, p, QuestStep.PLANT);
			Quests.event(p, QuestStep.PLANT);
			at(helper, p, null);
		} finally {
			Adventure.set(server, before);
			for (ServerPlayer q : new ServerPlayer[] {p, friend, far}) {
				server.getPlayerList().remove(q);
			}
		}
		helper.succeed();
	}

	/** Chaque étape et chaque chapitre a ses textes. Les trois langues sont comparées par LangGameTests. */
	@GameTest
	public void everyStepHasText(GameTestHelper helper) {
		Language lang = Language.getInstance();
		for (QuestStep s : QuestStep.values()) {
			for (String key : new String[] {"quest.arcanum." + s.id(), "quest.arcanum." + s.id() + ".desc", s.chapter() == 0 ? "quest.arcanum.line." + s.line().id() : "quest.arcanum.chapter." + s.chapter(), "quest.arcanum.learned." + Math.max(1, s.chapter())}) {
				helper.assertTrue(lang.has(key), "Texte manquant : " + key);
			}
		}
		helper.succeed();
	}

	/** Les étapes dont le lieu existe se vivent à leur place ; ajoutées après coup, elles ne ramènent personne en arrière. */
	@GameTest
	public void newStepsNeverPullBack(GameTestHelper helper) {
		Set<String> done = new HashSet<>();
		for (QuestStep s : QuestStep.values()) {
			if (s.line() == QuestStep.Line.MAIN) {
				helper.assertTrue(Quests.current(done, QuestStep.Line.MAIN, q -> true) == s, "Attendu " + s);
				done.add(s.id());
			}
		}
		helper.assertTrue(Quests.current(done, QuestStep.Line.MAIN, q -> true) == null, "L'histoire est finie");
		done.removeAll(Set.of("dead_tower", "last_three", "page", "general"));
		helper.assertTrue(Quests.current(done, QuestStep.Line.MAIN, q -> true) == QuestStep.LAST_THREE, "On ne revient pas à la tour morte : " + Quests.current(done, QuestStep.Line.MAIN, q -> true));
		done.remove("headquarters");
		helper.assertTrue(Quests.current(done, QuestStep.Line.MAIN, q -> q != QuestStep.HEADQUARTERS) == QuestStep.LAST_THREE, "Sans quartier général, l'étape se saute");
		helper.succeed();
	}
}
