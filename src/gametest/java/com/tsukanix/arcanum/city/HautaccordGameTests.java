package com.tsukanix.arcanum.city;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** La ville livrée avec le mod se lit en entier, et chaque habitant a une place où tenir debout. Les interdits se testent dans le vrai jeu : ARCANUM_LAB=garde. */
public class HautaccordGameTests {
	private static BlockState at(BlockPos p) {
		CityBlocks city = CityBlocks.get();
		int[] cells = city.chunk(p.getX() >> 4, p.getZ() >> 4);
		return city.states[cells[((p.getX() & 15) * 16 + (p.getZ() & 15)) * city.height + p.getY() + city.ground]];
	}

	private static boolean solid(BlockPos p) {
		return !at(p).getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
	}

	@GameTest
	public void wholeCity(GameTestHelper helper) {
		helper.assertTrue(CityGen.count() > 900, "Il manque un morceau de la ville");
		for (String name : new String[] {"apparition", "maud", "anselme", "tibalt", "passante", "orsane", "taule", "foyer_devant", "dortoir", "accord"}) {
			BlockPos p = CityBlocks.get().spots.get(name).at();
			helper.assertTrue(!solid(p) && !solid(p.above()) && solid(p.below()), "On ne tient pas debout à la place " + name + " : " + at(p) + " sur " + at(p.below()));
		}
		helper.assertTrue(CityBlocks.get().lamps.size() > 40, "Les lampes de Braséane manquent");
		helper.assertFalse(Hautaccord.exists(), "Un monde de test n'a pas la ville"); // sinon tous les essais voisins seraient protégés
		helper.succeed();
	}

	/** Personne ne marche dans la lave sans l'avoir vue : au ras de la rue, elle a une margelle ou une grille. */
	@GameTest
	public void noHiddenLava(GameTestHelper helper) {
		int bad = 0;
		BlockPos last = BlockPos.ZERO;
		for (int x = 40; x < 260; x++) {
			for (int z = -200; z < 40; z++) {
				BlockPos p = new BlockPos(x, 0, z);
				if (Math.hypot(x, z) > 255 || !at(p).is(Blocks.LAVA) || solid(p.above())) {
					continue;
				}
				for (BlockPos q : new BlockPos[] {p.north(), p.south(), p.east(), p.west()}) {
					if (solid(q) && !solid(q.above()) && !at(q).getBlock().getDescriptionId().contains("grate")) {
						bad++;
						last = p;
					}
				}
			}
		}
		helper.assertTrue(bad == 0, bad + " bords de lave sans margelle, dont " + last);
		helper.succeed();
	}
}
