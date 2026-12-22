package com.tsukanix.arcanum.gear;

import com.tsukanix.arcanum.arena.ArenaGameTests;
import com.tsukanix.arcanum.block.RechargeTable;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Les armures de mage : l'effet demande les quatre pièces, et la rune de garde a son temps de repos. */
public final class MageArmorGameTests {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private static void wear(ServerPlayer p, MageArmor set, int pieces) {
		for (int i = 0; i < SLOTS.length; i++) {
			p.setItemSlot(SLOTS[i], i < pieces ? new ItemStack(set.items().get(i)) : ItemStack.EMPTY);
		}
	}

	/** Trois éclats et un objet améliorent un bâton, deux fois au plus ; un bâton illimité ne gagne pas de lancement. */
	@GameTest
	public void staffUpgrades(GameTestHelper helper) {
		BlockPos at = new BlockPos(1, 2, 1);
		helper.setBlock(at, RechargeTable.SMALL);
		var table = helper.getBlockEntity(at, RechargeTable.TableEntity.class);
		ItemStack staff = new ItemStack(ModItems.spellStaffs().stream().filter(s -> SpellTiers.of(s.spell()) == 3).findFirst().orElseThrow());
		var spell = ((SpellStaffItem) staff.getItem()).spell();
		int max = StaffCharges.max(staff);
		table.setItem(0, staff);
		table.setItem(1, new ItemStack(Relics.OATH_SHARD, 10));
		helper.assertTrue(StaffCharges.upgrades(table.getItem(0)) == 0, "Il faut choisir une amélioration");
		table.setItem(2, new ItemStack(Items.LAPIS_BLOCK));
		helper.assertTrue(StaffCharges.max(table.getItem(0)) == max + 1 && StaffCharges.left(table.getItem(0)) == max + 1, "Un lancement de plus");
		helper.assertTrue(table.getItem(1).getCount() == 7 && table.getItem(2).isEmpty(), "Trois éclats et le bloc de lapis sont pris");
		table.setItem(2, new ItemStack(Items.CLOCK, 2));
		helper.assertTrue(StaffCharges.cooldownFor(table.getItem(0), spell) == Math.round(StaffCharges.cooldownFor(spell) * 0.9), "Recharge 10 % plus courte");
		helper.assertTrue(StaffCharges.upgrades(table.getItem(0)) == 2 && table.getItem(1).getCount() == 4 && table.getItem(2).getCount() == 1, "Deux au plus");
		ItemStack first = new ItemStack(ModItems.spellStaffs().stream().filter(s -> SpellTiers.of(s.spell()) == 1).findFirst().orElseThrow());
		helper.assertFalse(StaffCharges.upgrade(first, false), "Un bâton illimité n'a pas de lancement à gagner");
		helper.succeed();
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
