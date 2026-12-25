package com.tsukanix.arcanum.world;

import com.tsukanix.arcanum.raid.Raids;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;

/** La map de test : le type de monde existe, chaque raid y a son lieu, et la place d'arrivée porte tous ses panneaux. */
public class TestMapGameTests {
	@GameTest(environment = "arcanum:test_map")
	public void presetAndRaids(GameTestHelper helper) {
		helper.assertTrue(helper.getLevel().getServer().registryAccess().lookupOrThrow(Registries.WORLD_PRESET).containsKey(TestMap.PRESET.identifier()), "Le type de monde manque");
		for (String raid : Raids.ids()) {
			helper.assertTrue(TestMap.raid(raid) != null, "Pas de place pour le raid " + raid);
		}
		helper.assertTrue(TestMapSource.layer(TestMap.GROUND).is(Blocks.GRASS_BLOCK) && TestMapSource.layer(-64).is(Blocks.BEDROCK), "Le sol n'est pas à sa hauteur");
		for (TestMap.Panel p : TestMap.panels()) {
			for (int line = 1; line <= 2; line++) {
				helper.assertTrue(Language.getInstance().has(TestMap.key(p.key(), line)), "Texte absent : " + TestMap.key(p.key(), line));
			}
		}
		helper.succeed();
	}

	/** Bâtie très haut, loin des autres essais, puis retirée. */
	@GameTest(environment = "arcanum:test_map")
	public void arrivalPlace(GameTestHelper helper) {
		BlockPos mid = helper.absolutePos(BlockPos.ZERO).atY(250);
		try {
			TestMap.build(helper.getLevel(), mid);
			int signs = 0;
			for (BlockPos p : BlockPos.betweenClosed(mid.offset(-TestMap.RADIUS, 0, -TestMap.RADIUS), mid.offset(TestMap.RADIUS, 6, TestMap.RADIUS))) {
				if (helper.getLevel().getBlockEntity(p) instanceof SignBlockEntity sign) {
					helper.assertTrue(sign.saveCustomOnly(helper.getLevel().registryAccess()).getBooleanOr("allow_op_features", false), "Ce panneau ne lancera pas sa commande : " + p);
					signs++;
				}
			}
			helper.assertTrue(signs == TestMap.panels().size() + 6, "Panneaux posés : " + signs);
			helper.assertTrue(helper.getLevel().getBlockState(mid.above()).isAir(), "On ne tient pas debout au milieu");
		} finally {
			// sans prévenir les voisins : un panneau dont le mur part tomberait en objet, au milieu d'un autre essai
			for (BlockPos p : BlockPos.betweenClosed(mid.offset(-TestMap.RADIUS, 0, -TestMap.RADIUS), mid.offset(TestMap.RADIUS, 6, TestMap.RADIUS))) {
				helper.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
			}
		}
		helper.succeed();
	}
}
