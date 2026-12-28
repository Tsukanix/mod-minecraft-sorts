package com.tsukanix.arcanum.client;

import static com.tsukanix.arcanum.client.BlastLab.client;
import static com.tsukanix.arcanum.client.BlastLab.player;
import static com.tsukanix.arcanum.client.BlastLab.server;
import static com.tsukanix.arcanum.client.BlastLab.shot;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.lantern.Lanterns;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

/** Le laboratoire des lanternes : une galerie noire, chaque lumière, la ceinture, puis ce que tout cela coûte en images par seconde. */
final class LanternLab {
	private static final Minecraft MC = Minecraft.getInstance();
	private static final int FLOOR = -44;

	private LanternLab() {
	}

	static void run() throws Exception {
		server(s -> {
			for (BlockPos p : BlockPos.betweenClosed(-16, FLOOR - 1, -26, 16, FLOOR + 9, 8)) {
				boolean wall = p.getY() < FLOOR || p.getY() > FLOOR + 8 || Math.abs(p.getX()) == 16 || p.getZ() == 8 || p.getZ() == -26;
				boolean pillar = Math.abs(p.getX()) % 6 == 4 && Math.floorMod(p.getZ(), 6) == 2;
				s.overworld().setBlock(p, (wall ? Blocks.STONE_BRICKS : pillar ? Blocks.QUARTZ_BLOCK : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
			}
			s.overworld().setBlockAndUpdate(new BlockPos(2, FLOOR, -5), Blocks.CHEST.defaultBlockState());
			s.getGameRules().set(GameRules.SPAWN_MOBS, false, s);
			var sheep = EntityTypes.SHEEP.create(s.overworld(), EntitySpawnReason.COMMAND);
			sheep.snapTo(-1.5, FLOOR, -5.5, 30, 0);
			sheep.setNoAi(true);
			s.overworld().addFreshEntity(sheep);
			player(s).setGameMode(GameType.SURVIVAL);
			return null;
		});
		BlastLab.look(0.5, 2, FLOOR, 0.5, -12, FLOOR + 1);
		BlastLab.settle();
		hold(ItemStack.EMPTY);
		shot("lanternes_0_sans");
		cost("sans lanterne");
		hold(new ItemStack(Items.LANTERN));
		shot("lanternes_1_ordinaire");
		cost("une lanterne");
		hold(ItemStack.EMPTY);
		server(s -> s.overworld().setBlockAndUpdate(new BlockPos(0, FLOOR, 1), Blocks.LANTERN.defaultBlockState()));
		Thread.sleep(1500);
		shot("lanternes_1_posee_pour_comparer");
		server(s -> s.overworld().setBlockAndUpdate(new BlockPos(0, FLOOR, 1), Blocks.AIR.defaultBlockState()));
		Thread.sleep(1000);
		hold(new ItemStack(Items.SOUL_LANTERN));
		shot("lanternes_2_ames");
		for (String id : new String[] {"ember", "rime", "gust", "thunder_lance", "abyss_orb", "bloom", "starfall", "void_maw", "blade_dome", "apogee"}) {
			hold(infused(id));
			shot("lanternes_3_" + id);
		}
		// la ceinture, par la vraie touche
		press();
		check("La lanterne devrait être à la ceinture", server(s -> !Lanterns.belt(player(s)).isEmpty() && player(s).getMainHandItem().isEmpty()));
		client(() -> {
			MC.options.fov().set(30); // de près
			MC.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			return null;
		});
		Thread.sleep(800);
		shot("lanternes_4_ceinture_face");
		client(() -> {
			MC.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			return null;
		});
		Thread.sleep(800);
		shot("lanternes_5_ceinture_dos");
		client(() -> {
			MC.options.fov().set(70);
			MC.options.setCameraType(CameraType.FIRST_PERSON);
			return null;
		});
		press();
		check("La lanterne devrait être revenue en main", server(s -> Lanterns.is(player(s).getMainHandItem())));
		BlastLab.command("time set midnight");
		int ground = server(s -> s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 40, 40));
		BlastLab.look(40.5, 40.5, ground + 4, 40.5, 28, ground);
		BlastLab.settle();
		hold(infused("ember"));
		shot("lanternes_6_nuit");
		BlastLab.command("time set noon");
		Thread.sleep(800);
		shot("lanternes_7_jour");
	}

	private static ItemStack infused(String id) {
		Spell spell = SpellRegistry.all().stream().filter(s -> s.id().getPath().equals(id)).findFirst().orElseThrow();
		return server(s -> {
			ItemStack stack = new ItemStack(Items.LANTERN);
			Infusion.infuse(player(s), stack, spell, null, ItemStack.EMPTY);
			return stack;
		});
	}

	private static void hold(ItemStack stack) throws Exception {
		server(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, stack);
			return null;
		});
		Thread.sleep(1300); // le bienfait passe une fois par seconde
	}

	private static void press() throws Exception {
		client(() -> {
			for (var key : MC.options.keyMappings) {
				if (key.getName().equals("key.arcanum.lantern")) {
					net.minecraft.client.KeyMapping.click(key.getDefaultKey());
				}
			}
			return null;
		});
		Thread.sleep(1300);
	}

	private static void cost(String what) throws Exception {
		Arcanum.LOGGER.info("[labo] lanternes, {} : {}", what, BlastLab.fps(8));
	}

	private static void check(String what, boolean ok) {
		if (!ok) {
			throw new IllegalStateException(what);
		}
		Arcanum.LOGGER.info("[labo] vérifié, {}", what);
	}
}
