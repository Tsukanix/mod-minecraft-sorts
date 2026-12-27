package com.tsukanix.arcanum.ruin;

import java.util.HashSet;
import java.util.Set;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.spell.Spell;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/** Le Garde-sort des ruines : ce qu'il donne, à qui, et le coffre qu'il remplace. */
public class KeeperGameTests {
	/** Douze ruines, douze sorts différents, et chacun a son bâton à montrer. */
	@GameTest
	public void everyRuinKeepsItsOwnSpell(GameTestHelper helper) {
		Set<Spell> spells = new HashSet<>();
		for (Ruin r : Ruin.values()) {
			Ruins.Gift gift = Ruins.gift(r);
			helper.assertTrue(spells.add(gift.spell()) && !ModItems.staff(gift.spell()).isEmpty(), r + " : sort déjà gardé ailleurs, ou sans bâton");
		}
		helper.succeed();
	}

	/** Un bâton et quatre minerais, une seule fois ; l'autre joueur a encore les siens. */
	@GameTest
	public void keeperServesEachPlayerOnce(GameTestHelper helper) {
		ServerPlayer first = Guests.invite(helper);
		ServerPlayer second = Guests.invite(helper);
		Ruins.Gift gift = Ruins.gift(Ruin.LAMES);
		for (int i = 0; i < 2; i++) {
			Ruins.open(first, Ruin.LAMES);
			int staffs = first.getInventory().countItem(ModItems.staff(gift.spell()).getItem());
			int gems = first.getInventory().countItem(gift.gem());
			helper.assertTrue(staffs == 1 && gems == 4, "Clic " + (i + 1) + " : " + staffs + " bâton(s) et " + gems + " minerai(s), attendu 1 et 4");
		}
		helper.assertTrue(Ruins.taken(first, Ruin.LAMES) && !Ruins.taken(first, Ruin.JUGES), "Seule cette ruine est vide pour lui");
		helper.assertTrue(!Ruins.taken(second, Ruin.LAMES), "L'autre joueur n'a rien pris");
		helper.succeed();
	}

	/** Un monde commencé avec un coffre reçoit le Garde-sort ; tout autre bloc reste. */
	@GameTest
	public void oldChestBecomesKeeper(GameTestHelper helper) {
		BlockPos chest = new BlockPos(1, 1, 1);
		BlockPos copper = new BlockPos(3, 1, 1);
		BlockPos stone = new BlockPos(5, 1, 1);
		helper.setBlock(chest, Blocks.CHEST);
		helper.setBlock(copper, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("waxed_oxidized_copper_chest"))); // celui des Fauconniers
		helper.setBlock(stone, Blocks.STONE);
		for (BlockPos p : new BlockPos[] {chest, copper, stone}) {
			SpellKeeper.replaceChest(helper.getLevel(), helper.absolutePos(p), Ruin.FAUCONNIERS);
		}
		helper.assertTrue(helper.getBlockState(chest).is(SpellKeeper.BLOCK) && helper.getBlockState(copper).is(SpellKeeper.BLOCK), "Le coffre est resté");
		helper.assertTrue(helper.getBlockState(stone).is(Blocks.STONE), "La pierre a été remplacée");
		helper.succeed();
	}
}
