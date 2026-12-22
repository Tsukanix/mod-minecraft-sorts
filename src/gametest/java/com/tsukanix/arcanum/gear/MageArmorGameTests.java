package com.tsukanix.arcanum.gear;

import com.tsukanix.arcanum.arena.ArenaGameTests;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Les armures de mage : l'effet demande les quatre pièces, et la rune de garde a son temps de repos. */
public final class MageArmorGameTests {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private static void wear(ServerPlayer p, MageArmor set, int pieces) {
		for (int i = 0; i < SLOTS.length; i++) {
			p.setItemSlot(SLOTS[i], i < pieces ? new ItemStack(set.items().get(i)) : ItemStack.EMPTY);
		}
	}

	@GameTest
	public void setEffects(GameTestHelper helper) {
		ServerPlayer p = ArenaGameTests.player(helper);
		ServerPlayer foe = ArenaGameTests.player(helper);
		var blow = helper.getLevel().damageSources().playerAttack(foe);
		wear(p, MageArmor.APPRENTICE, 3);
		helper.assertTrue(MageArmor.regen(p) == 1, "Trois pièces ne suffisent pas");
		wear(p, MageArmor.APPRENTICE, 4);
		helper.assertTrue(MageArmor.regen(p) == 1.25F && MageArmor.raid(p) == 1, "Apprenti : mana 25 % plus vite, rien d'autre");
		wear(p, MageArmor.OATH, 4);
		helper.assertTrue(MageArmor.raid(p) == 0.85F && MageArmor.regen(p) == 1, "Serment : 15 % de dégâts en moins en raid");
		wear(p, MageArmor.RUNEGUARD, 4);
		helper.assertTrue(MageArmor.rune(p, blow, 2) == 2, "Un petit coup ne réveille pas la rune");
		helper.assertTrue(MageArmor.rune(p, helper.getLevel().damageSources().fall(), 10) == 10, "Une chute non plus");
		helper.assertTrue(MageArmor.rune(p, blow, 10) == 5, "La rune arrête la moitié du coup");
		helper.assertTrue(MageArmor.rune(p, blow, 10) == 10, "Puis elle se repose");
		helper.getLevel().getServer().getPlayerList().remove(p);
		helper.getLevel().getServer().getPlayerList().remove(foe);
		helper.succeed();
	}
}
