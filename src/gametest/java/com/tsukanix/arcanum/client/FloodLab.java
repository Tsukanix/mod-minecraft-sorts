package com.tsukanix.arcanum.client;

import static com.tsukanix.arcanum.client.BlastLab.client;
import static com.tsukanix.arcanum.client.BlastLab.command;
import static com.tsukanix.arcanum.client.BlastLab.look;
import static com.tsukanix.arcanum.client.BlastLab.player;
import static com.tsukanix.arcanum.client.BlastLab.server;
import static com.tsukanix.arcanum.client.BlastLab.settle;
import static com.tsukanix.arcanum.client.BlastLab.shot;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.bar.SecondBar;
import com.tsukanix.arcanum.block.RechargeTable;
import com.tsukanix.arcanum.city.Outpost;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.creature.Heir;
import com.tsukanix.arcanum.infusion.InfusionTable;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Le laboratoire de la nuit de crue : les écrans qu'elle amène avec elle, le ciel, une ruine habitée et un avant-poste lointain. */
final class FloodLab {
	private static final Minecraft MC = Minecraft.getInstance();

	private FloodLab() {
	}

	static void run(String part) throws Exception {
		server(s -> {
			Adventure.set(s, true);
			return null;
		});
		if (part.isEmpty() || part.equals("ecrans")) {
			screens();
		}
		if (part.isEmpty() || part.equals("avant-poste")) {
			outpost();
		}
		if (part.isEmpty() || part.equals("ruine")) {
			ruin();
		}
		if (part.isEmpty() || part.equals("ciel")) {
			sky();
		}
	}

	private static void screens() throws Exception {
		client(() -> {
			if (MC.gui.hud.isHidden()) {
				MC.gui.hud.toggle();
			}
			return null;
		});
		BlockPos at = server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().clearContent();
			for (var item : List.of(Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.TORCH, Items.WATER_BUCKET)) {
				p.getInventory().add(new ItemStack(item));
			}
			return p.blockPosition();
		});
		settle();
		press("key.arcanum.second_bar");
		server(s -> {
			ServerPlayer p = player(s);
			for (var item : List.of(Items.DIAMOND_SWORD, Items.BOW, Items.SHIELD, Items.GOLDEN_APPLE)) {
				p.getInventory().add(new ItemStack(item));
			}
			p.inventoryMenu.getSlot(46).set(new ItemStack(Items.LANTERN));
			return null;
		});
		Thread.sleep(1000);
		shot("crue_01_barre_combat");
		client(() -> { MC.gui.setScreen(new InventoryScreen(MC.player)); return null; });
		Thread.sleep(800);
		shot("crue_02_inventaire");
		client(() -> { MC.player.closeContainer(); return null; });
		press("key.arcanum.second_bar");
		shot("crue_03_barre_outils");
		String bar = server(s -> player(s).getInventory().getItem(0).getItem().toString());
		Arcanum.LOGGER.info("[labo] {} première case après deux échanges : {}", bar.contains("pickaxe") ? "bon" : "ERROR", bar);
		server(s -> { player(s).setGameMode(GameType.CREATIVE); return null; });
		Thread.sleep(500);
		press("key.inventory");
		client(() -> {
			try {
				var show = net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.class.getDeclaredMethod("showTab", net.minecraft.world.item.CreativeModeTab.class);
				show.setAccessible(true);
				show.invoke(MC.gui.screen(), net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getValue(net.minecraft.world.item.CreativeModeTabs.INVENTORY));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			return null;
		});
		Thread.sleep(600);
		shot("crue_04_creatif");
		client(() -> { MC.player.closeContainer(); return null; });
		server(s -> { player(s).setGameMode(GameType.SURVIVAL); return null; });

		open(at, RechargeTable.BLOCK, ItemStack.EMPTY);
		shot("crue_05_recharge_vide");
		client(() -> { MC.player.closeContainer(); return null; });
		open(at, RechargeTable.BLOCK, server(s -> ModItems.staff(SpellRegistry.get(Arcanum.id("thunder_lance")))));
		client(() -> {
			var menu = MC.player.containerMenu;
			for (int i = menu.slots.size() - 1; i >= 0; i--) {
				if (menu.getSlot(i).container == MC.player.getInventory() && menu.getSlot(i).getItem().getItem() instanceof com.tsukanix.arcanum.item.StaffItem) {
					MC.gameMode.handleContainerInput(menu.containerId, i, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, MC.player);
				}
			}
			return null;
		});
		Thread.sleep(700);
		shot("crue_06_recharge_baton");
		client(() -> { MC.player.closeContainer(); return null; });
		open(at, InfusionTable.BLOCK, new ItemStack(Items.IRON_SWORD));
		shot("crue_07_infusion");
		client(() -> { MC.player.closeContainer(); return null; });
		press("key.arcanum.menu");
		client(() -> { ((com.tsukanix.arcanum.client.pvp.ArcanumMenuScreen) MC.gui.screen()).show(2); return null; });
		Thread.sleep(500);
		shot("crue_08_menu");
		client(() -> { MC.gui.setScreen(null); return null; });
	}

	private static void open(BlockPos at, Block block, ItemStack held) throws Exception {
		server(s -> {
			ServerPlayer p = player(s);
			BlockPos b = at.above(6);
			com.tsukanix.arcanum.city.Hautaccord.work(() -> s.overworld().setBlockAndUpdate(b, block.defaultBlockState()));
			p.setItemInHand(InteractionHand.MAIN_HAND, held);
			p.teleportTo(b.getX() + 1.5, b.getY(), b.getZ() + 0.5);
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			s.overworld().getBlockState(b).useWithoutItem(s.overworld(), p, new BlockHitResult(Vec3.atCenterOf(b), Direction.UP, b, false));
			return null;
		});
		Thread.sleep(900);
	}

	private static void sky() throws Exception {
		command("gamemode spectator " + server(s -> player(s).getScoreboardName()));
		look(0.5, 180.5, server(s -> com.tsukanix.arcanum.city.Hautaccord.ground()) + 40, 0.5, 0.5, 110);
		command("time set 13500");
		settle();
		shot("crue_20_avant");
		command("arcanum crue");
		Thread.sleep(2500);
		shot("crue_21_message");
		Thread.sleep(9000);
		shot("crue_22_ville");
		look(700, 0, 160, 760, 0, 110);
		settle();
		int ground = server(s -> s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 700, 0));
		command("time set 15000");
		look(700, 0, ground + 6, 760, 0, ground + 4);
		Thread.sleep(2500);
		shot("crue_23_campagne");
		BlastLab.turn(700, ground + 6, 0, -90, -36);
		Thread.sleep(1500);
		shot("crue_24_lune");
		command("arcanum crue stop");
		Thread.sleep(9000);
		shot("crue_25_apres");
	}

	private static void ruin() throws Exception {
		command("time set noon");
		command("gamerule spawn_mobs true"); // coupée dans tout le laboratoire
		Ruin r = Ruin.MACONS;
		BlockPos c = new BlockPos(r.x(), r.spot("entree").getY(), r.z());
		BlockPos e = r.spot("entree");
		look(e.getX() + 0.5, e.getZ() + 0.5, e.getY(), c.getX(), c.getZ(), c.getY() + 4);
		settle();
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 20_000, 4));
			return null;
		});
		look(e.getX() + 0.5, e.getZ() + 0.5, e.getY(), c.getX(), c.getZ(), c.getY() + 4);
		Thread.sleep(45_000);
		List<String> mobs = server(s -> s.overworld().getEntitiesOfClass(Mob.class, new AABB(c).inflate(90), com.tsukanix.arcanum.ruin.Infestation::lives).stream()
			.map(m -> m.getType().toShortString() + (com.tsukanix.arcanum.creature.Flood.of(m) > 0 ? "*" : "")).sorted().toList());
		Arcanum.LOGGER.info("[labo] ruine en plein jour : {}", mobs);
		shot("crue_40_ruine");
		command("gamemode spectator " + server(s -> player(s).getScoreboardName()));
		look(e.getX() + 0.5, e.getZ() + 0.5, e.getY() + 14, c.getX(), c.getZ(), c.getY() + 2);
		Thread.sleep(1500);
		shot("crue_41_ruine_haut");
	}

	private static void outpost() throws Exception {
		command("time set noon");
		command("gamemode spectator " + server(s -> player(s).getScoreboardName()));
		long start = System.nanoTime();
		BlockPos found = server(s -> {
			var structure = s.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, Arcanum.id("sect_outpost")));
			var pair = s.overworld().getChunkSource().getGenerator().findNearestMapStructure(s.overworld(), HolderSet.direct(List.of(structure)), new BlockPos(3200, 70, 0), 30, false);
			return pair == null ? null : pair.getFirst();
		});
		Arcanum.LOGGER.info("[labo] {} avant-poste le plus proche : {} en {} ms", found == null ? "ERROR" : "bon", found, (System.nanoTime() - start) / 1_000_000);
		if (found == null) {
			return;
		}
		int x = found.getX() >> 4 << 4;
		int z = found.getZ() >> 4 << 4;
		look(x - 75, z - 75, 150, x, z, 90);
		settle();
		Outpost.Found o = server(s -> Outpost.at(s.overworld(), new BlockPos(x, 70, z)));
		look(x - 62, z - 62, o.ground() + 34, x, z, o.ground() + 14);
		settle();
		shot("crue_30_avant_poste_loin");
		BlockPos in = o.spot("entree");
		look(in.getX() + (in.getX() - x) * 0.5, in.getZ() + (in.getZ() - z) * 0.5, o.ground() + 3, x, z, o.ground() + 12);
		server(s -> { player(s).setGameMode(GameType.CREATIVE); return null; });
		Thread.sleep(4000);
		String chest = server(s -> s.overworld().getBlockState(o.spot("coffre")).toString());
		int guards = server(s -> s.overworld().getEntitiesOfClass(Heir.class, new AABB(x - 40, o.ground() - 5, z - 40, x + 40, o.ground() + 50, z + 40)).size());
		Arcanum.LOGGER.info("[labo] {} {} : coffre {}, {} gardes", chest.contains("chest") || chest.contains("barrel") ? "bon" : "ERROR", o, chest, guards);
		shot("crue_31_avant_poste_entree");
		BlockPos c = o.spot("coffre");
		server(s -> {
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			p.teleportTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 2.5);
			return null;
		});
		look(c.getX() + 0.5, c.getZ() + 3.5, c.getY(), c.getX() + 0.5, c.getZ() + 0.5, c.getY());
		Thread.sleep(1500);
		client(() -> MC.gameMode.useItemOn(MC.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(c), Direction.SOUTH, c, false)));
		Thread.sleep(1000);
		String loot = server(s -> {
			ServerPlayer p = player(s);
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				if (p.getInventory().getItem(i).getItem() instanceof com.tsukanix.arcanum.item.StaffItem) {
					return p.getInventory().getItem(i).getHoverName().getString();
				}
			}
			return "rien";
		});
		Arcanum.LOGGER.info("[labo] {} coffre de l'avant-poste : {}", loot.equals("rien") ? "ERROR" : "bon", loot);
		shot("crue_32_avant_poste_coffre");
	}

	private static void press(String name) throws Exception {
		client(() -> {
			for (var key : MC.options.keyMappings) {
				if (key.getName().equals(name)) {
					net.minecraft.client.KeyMapping.click(key.getDefaultKey());
				}
			}
			return null;
		});
		Thread.sleep(1000);
	}
}
