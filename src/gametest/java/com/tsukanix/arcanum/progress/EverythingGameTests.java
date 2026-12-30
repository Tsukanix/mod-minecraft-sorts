package com.tsukanix.arcanum.progress;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.infusion.Memories;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** La commande d'essai qui finit tout, et son retour en arrière. */
public class EverythingGameTests {
	@GameTest
	public void everythingAndBack(GameTestHelper helper) {
		ServerPlayer p = Guests.invite(helper);
		for (int i = 0; i < 2; i++) { // deux fois de suite : le même résultat
			Everything.unlock(p);
			helper.assertTrue(Raids.ids().stream().allMatch(r -> Progress.of(p).raids().contains(r)), "Un raid manque");
			for (QuestStep s : QuestStep.values()) {
				helper.assertTrue(Quests.passed(p, s), "Étape oubliée : " + s.id());
			}
			for (Tree t : Tree.values()) {
				helper.assertTrue(Skills.of(p).level(t) == Tree.MAX_LEVEL && Skills.of(p).points(t) == 0, "Arbre incomplet : " + t);
			}
			helper.assertTrue(Feats.has(p, "raid_forge"), "Un succès manque");
			helper.assertTrue(!Memories.of(p.level().getServer(), p.getUUID()).learned().isEmpty(), "Le Bassin est vide");
		}
		Everything.clear(p);
		helper.assertTrue(Raids.ids().stream().noneMatch(r -> Progress.of(p).raids().contains(r)) && !Quests.passed(p, QuestStep.values()[0]), "L'histoire devrait recommencer");
		helper.assertTrue(Skills.of(p).level(Tree.LUMBERJACK) == 0 && !Feats.has(p, "raid_forge"), "Tout devrait être oublié");
		helper.assertTrue(Memories.of(p.level().getServer(), p.getUUID()).learned().isEmpty(), "Le Bassin devrait être vide");
		helper.succeed();
	}
}
