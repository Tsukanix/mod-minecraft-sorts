package com.tsukanix.arcanum.bar;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.lantern.Lanterns;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** La deuxième barre : jamais un objet perdu, jamais un objet en double. */
public class SecondBarGameTests {
	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = Guests.invite(helper);
		p.getInventory().clearContent();
		p.setGameMode(GameType.SURVIVAL);
		p.snapTo(helper.absoluteVec(new Vec3(3.5, 2, 3.5)));
		return p;
	}

	private static ItemStack bar(ServerPlayer p, int i) {
		return p.inventoryMenu.getSlot(ExtraSlots.BAR + i).getItem();
	}

	/** Tout ce que porte ce joueur, partout. */
	private static int total(ServerPlayer p) {
		return p.inventoryMenu.slots.stream().mapToInt(s -> s.getItem().getCount()).sum() + p.inventoryMenu.getCarried().getCount();
	}

	@GameTest
	public void swapsBothBars(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		helper.assertTrue(p.inventoryMenu.slots.size() == ExtraSlots.LAST + 1, "Places : " + p.inventoryMenu.slots.size());
		p.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
		p.getInventory().setItem(8, new ItemStack(Items.BREAD, 12));
		p.inventoryMenu.getSlot(ExtraSlots.BAR).set(new ItemStack(Items.IRON_PICKAXE));
		int before = total(p);
		helper.assertTrue(SecondBar.swap(p) && SecondBar.flipped(p), "L'échange devrait se faire");
		helper.assertTrue(p.getInventory().getItem(0).is(Items.IRON_PICKAXE) && p.getInventory().getItem(8).isEmpty(), "Mauvaise barre en main");
		helper.assertTrue(bar(p, 0).is(Items.IRON_SWORD) && bar(p, 8).getCount() == 12 && total(p) == before, "Un objet manque");
		SecondBar.swap(p);
		helper.assertTrue(p.getInventory().getItem(0).is(Items.IRON_SWORD) && bar(p, 0).is(Items.IRON_PICKAXE) && total(p) == before && !SecondBar.flipped(p), "Deux appuis : tout revient");
		p.containerMenu = ChestMenu.threeRows(9, p.getInventory());
		helper.assertTrue(!SecondBar.swap(p) && p.getInventory().getItem(0).is(Items.IRON_SWORD), "Écran ouvert : rien ne bouge");
		p.containerMenu = p.inventoryMenu;
		helper.succeed();
	}

	@GameTest
	public void survivesTheReturn(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		p.inventoryMenu.getSlot(ExtraSlots.BAR + 3).set(new ItemStack(Items.DIAMOND, 5));
		var saved = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
		p.saveWithoutId(saved);
		ServerPlayer back = player(helper);
		back.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
		helper.assertTrue(bar(back, 3).is(Items.DIAMOND) && bar(back, 3).getCount() == 5, "La barre devrait être sauvée");
		helper.succeed();
	}

	@GameTest
	public void dropsOnceAtDeath(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		p.inventoryMenu.getSlot(ExtraSlots.BAR + 4).set(new ItemStack(Items.EMERALD, 7));
		p.die(helper.getLevel().damageSources().generic());
		int fallen = helper.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(4), e -> e.getItem().is(Items.EMERALD)).stream().mapToInt(e -> e.getItem().getCount()).sum();
		helper.assertTrue(fallen == 7 && bar(p, 4).isEmpty(), "Tombés : " + fallen + ", restés : " + bar(p, 4));
		helper.succeed();
	}

	/** La place de la lanterne et la touche B montrent la même lanterne. */
	@GameTest
	public void lanternSlot(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		p.getInventory().setItem(9, new ItemStack(Items.LANTERN, 3));
		p.inventoryMenu.clicked(9, 0, ContainerInput.QUICK_MOVE, p);
		helper.assertTrue(Lanterns.belt(p).is(Items.LANTERN) && Lanterns.belt(p).getCount() == 1 && total(p) == 3, "Une seule lanterne à la ceinture, total " + total(p));
		p.inventoryMenu.clicked(ExtraSlots.LANTERN, 0, ContainerInput.PICKUP, p);
		helper.assertTrue(Lanterns.belt(p).isEmpty() && p.inventoryMenu.getCarried().is(Items.LANTERN) && total(p) == 3, "Elle devrait être au bout de la souris");
		p.inventoryMenu.setCarried(new ItemStack(Items.TORCH));
		p.inventoryMenu.clicked(ExtraSlots.LANTERN, 0, ContainerInput.PICKUP, p);
		helper.assertTrue(Lanterns.belt(p).isEmpty(), "Une torche n'a pas sa place là");
		helper.succeed();
	}
}
