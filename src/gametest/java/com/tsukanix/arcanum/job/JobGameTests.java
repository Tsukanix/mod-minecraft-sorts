package com.tsukanix.arcanum.job;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Les métiers : le geste appris, l'expérience, et rien pour un bloc que l'on a posé soi-même. */
public class JobGameTests {
	private static final BlockPos AT = new BlockPos(3, 2, 3);

	private static ServerPlayer worker(GameTestHelper helper, Tree job, Item tool, Node... nodes) {
		ServerPlayer p = Guests.invite(helper);
		p.getInventory().clearContent();
		p.setGameMode(GameType.SURVIVAL);
		p.snapTo(helper.absoluteVec(new Vec3(1.5, 2, 1.5)), 0, 0);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
		Skills.setLevel(p, job, Tree.MAX_LEVEL - 1);
		for (Node n : nodes) {
			helper.assertTrue(Skills.take(p, job, n), job + " refuse " + n);
		}
		return p;
	}

	private static void dig(GameTestHelper helper, ServerPlayer p, BlockPos at) {
		helper.assertTrue(p.gameMode.destroyBlock(helper.absolutePos(at)), "Le bloc devrait se casser");
	}

	@GameTest
	public void wholeVein(GameTestHelper helper) {
		for (int i = 0; i < 4; i++) {
			helper.setBlock(AT.above(i), Blocks.IRON_ORE);
		}
		ServerPlayer p = worker(helper, Tree.MINER, Items.IRON_PICKAXE, Node.TRUNK1, Node.TRUNK2, Node.TRUNK3);
		int before = Skills.of(p).xp(Tree.MINER);
		dig(helper, p, AT);
		for (int i = 0; i < 4; i++) {
			helper.assertBlockPresent(Blocks.AIR, AT.above(i));
		}
		helper.succeedWhen(() -> helper.assertTrue(Skills.of(p).xp(Tree.MINER) >= before + 20, "Quatre minerais devraient compter"));
	}

	@GameTest
	public void threeWide(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(AT.offset(-1, 0, 0), AT.offset(1, 2, 0))) {
			helper.setBlock(b, Blocks.STONE);
		}
		ServerPlayer p = worker(helper, Tree.MINER, Items.IRON_PICKAXE, Node.TRUNK1, Node.TRUNK2, Node.TRUNK3, Node.LEFT1);
		dig(helper, p, AT.above());
		for (BlockPos b : BlockPos.betweenClosed(AT.offset(-1, 0, 0), AT.offset(1, 2, 0))) {
			helper.assertBlockPresent(Blocks.AIR, b);
		}
		helper.succeed();
	}

	/** Poser et casser le même bloc ne doit rien apprendre. */
	@GameTest(maxTicks = 100)
	public void placedBlocksTeachNothing(GameTestHelper helper) {
		helper.setBlock(AT, Blocks.IRON_ORE);
		ServerPlayer p = worker(helper, Tree.MINER, Items.IRON_PICKAXE, Node.TRUNK1);
		int before = Skills.of(p).xp(Tree.MINER);
		Placed.mark(helper.getLevel(), helper.absolutePos(AT));
		dig(helper, p, AT);
		helper.runAfterDelay(50, () -> {
			helper.assertTrue(Skills.of(p).xp(Tree.MINER) == before, "Un minerai posé a donné de l'expérience");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void wholeTree(GameTestHelper helper) {
		helper.setBlock(AT.below(), Blocks.DIRT);
		for (int i = 0; i < 4; i++) {
			helper.setBlock(AT.above(i), Blocks.OAK_LOG);
		}
		BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, false);
		helper.setBlock(AT.above(4), leaf);
		helper.setBlock(AT.above(3).east(), leaf);
		helper.setBlock(AT.above(3).east(2), leaf); // plus proche du tronc voisin : elle reste
		helper.setBlock(AT.above(3).east(3), Blocks.OAK_LOG);
		helper.setBlock(AT.above(3).west(), leaf.setValue(LeavesBlock.PERSISTENT, true)); // posée par quelqu'un : elle reste
		ServerPlayer p = worker(helper, Tree.LUMBERJACK, Items.IRON_AXE, Node.TRUNK1, Node.TRUNK2, Node.TRUNK3, Node.RIGHT1);
		dig(helper, p, AT);
		for (int i = 1; i < 4; i++) {
			helper.assertBlockPresent(Blocks.AIR, AT.above(i));
		}
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.OAK_SAPLING, AT);
			helper.assertBlockPresent(Blocks.AIR, AT.above(4));
			helper.assertBlockPresent(Blocks.AIR, AT.above(3).east());
			helper.assertBlockPresent(Blocks.OAK_LEAVES, AT.above(3).east(2));
			helper.assertBlockPresent(Blocks.OAK_LEAVES, AT.above(3).west());
		});
	}

	/** Un mur de bûches n'est pas un arbre. */
	@GameTest
	public void houseStands(GameTestHelper helper) {
		for (int i = 0; i < 4; i++) {
			helper.setBlock(AT.above(i), Blocks.OAK_LOG);
		}
		ServerPlayer p = worker(helper, Tree.LUMBERJACK, Items.IRON_AXE, Node.TRUNK1, Node.TRUNK2, Node.TRUNK3);
		dig(helper, p, AT);
		helper.assertBlockPresent(Blocks.OAK_LOG, AT.above());
		helper.succeed();
	}

	@GameTest
	public void harvestAndSow(GameTestHelper helper) {
		CropBlock wheat = (CropBlock) Blocks.WHEAT;
		for (int i = 0; i < 2; i++) {
			helper.setBlock(AT.offset(i, -1, 0), Blocks.FARMLAND);
			helper.setBlock(AT.offset(i, 0, 0), wheat.getStateForAge(wheat.getMaxAge()));
		}
		ServerPlayer p = worker(helper, Tree.FARMER, Items.IRON_HOE, Node.TRUNK1, Node.TRUNK2, Node.TRUNK3);
		dig(helper, p, AT);
		for (int i = 0; i < 2; i++) {
			BlockPos at = AT.offset(i, 0, 0);
			helper.assertBlockPresent(Blocks.WHEAT, at);
			helper.assertTrue(!wheat.isMaxAge(helper.getBlockState(at)), "La plante devrait être jeune");
		}
		helper.succeed();
	}

	@GameTest
	public void smithSigns(GameTestHelper helper) {
		ServerPlayer p = worker(helper, Tree.SMITH, Items.STICK, Node.TRUNK1, Node.TRUNK2, Node.TRUNK3, Node.LEFT1, Node.LEFT2, Node.LEFT3);
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		int before = sword.getMaxDamage();
		Smith.crafted(p, sword, 1);
		helper.assertTrue(sword.getMaxDamage() > before, "La trempe devrait durer plus longtemps");
		helper.assertTrue(!sword.get(net.minecraft.core.component.DataComponents.LORE).lines().isEmpty(), "La pièce devrait être signée");
		helper.succeed();
	}
}
