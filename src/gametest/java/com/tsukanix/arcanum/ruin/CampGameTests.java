package com.tsukanix.arcanum.ruin;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.tsukanix.arcanum.creature.Heir;
import com.tsukanix.arcanum.creature.Heirs;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;

/** Les camps des Héritiers : ce que donne leur coffre, et la garnison qui ne revient pas. */
public class CampGameTests {
	/** Aucun sort de l'histoire principale, jamais un tier hors des bornes, et tous les tiers sortent. */
	@GameTest
	public void campChestsKeepTheStorySafe(GameTestHelper helper) {
		Set<String> known = new HashSet<>();
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			SpellTiers.spells(tier).forEach(s -> known.add(s.id().getPath()));
			helper.assertTrue(!Camps.pool(tier).isEmpty() && Camps.pool(tier).stream().noneMatch(s -> Camps.STORY.contains(s.id().getPath())), "Mauvaise liste au tier " + tier);
		}
		helper.assertTrue(Camps.STORY.size() == 12 && known.containsAll(Camps.STORY), "Un des douze grands rêves n'existe pas : " + Camps.STORY.stream().filter(s -> !known.contains(s)).toList());
		for (int least = 1; least <= 2; least++) {
			Set<Integer> tiers = new HashSet<>();
			for (int i = 0; i < 600; i++) {
				Spell s = Camps.draw(helper.getLevel().getRandom(), least, List.of());
				int tier = SpellTiers.of(s);
				helper.assertTrue(tier >= least && tier <= least + 2 && !Camps.STORY.contains(s.id().getPath()), "Le coffre a donné " + s.id() + ", tier " + tier);
				tiers.add(tier);
			}
			helper.assertTrue(tiers.size() == 3, "Tous les tiers doivent sortir : " + tiers);
		}
		List<Spell> all = Camps.pool(1);
		for (int i = 0; i < 60; i++) { // il n'en manque qu'un : c'est lui qu'on trouve
			Spell s = Camps.draw(helper.getLevel().getRandom(), 1, all.subList(0, all.size() - 1));
			helper.assertTrue(s == all.getLast() || !all.contains(s), "Un sort déjà connu : " + s.id());
		}
		helper.succeed();
	}

	/** La garnison est comptée : s'éloigner ne la vide pas, la battre la vide pour toujours. */
	@GameTest
	public void campGarrisonNeverComesBack(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (BlockPos p : BlockPos.betweenClosed(0, 0, 0, 7, 0, 7)) {
			helper.setBlock(p, Blocks.STONE);
		}
		String camp = "essai_" + helper.absolutePos(BlockPos.ZERO).toShortString();
		helper.assertTrue(!Camps.posted(level, camp), "Personne n'est encore venu");
		Camps.post(level, camp, helper.absolutePos(new BlockPos(3, 1, 3)), 12, Map.of(helper.absolutePos(new BlockPos(2, 1, 2)), Heirs.RAMASSEUR, helper.absolutePos(new BlockPos(5, 1, 5)), Heirs.RECITANT));
		List<Heir> guards = level.getEntitiesOfClass(Heir.class, helper.getBounds());
		helper.assertTrue(Camps.posted(level, camp) && Camps.left(level, camp) == 2 && guards.size() == 2, "Deux gardes attendus : " + guards.size());
		helper.assertTrue(guards.stream().allMatch(g -> g.isPersistenceRequired() && g.hasHome()), "Ils gardent leur camp");
		guards.get(0).remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
		helper.assertTrue(Camps.left(level, camp) == 2, "S'éloigner ne bat personne");
		guards.get(1).discard();
		helper.assertTrue(Camps.posted(level, camp) && Camps.left(level, camp) == 1, "Un garde de moins : " + Camps.left(level, camp));
		helper.succeed();
	}
}
