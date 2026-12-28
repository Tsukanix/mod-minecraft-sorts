package com.tsukanix.arcanum.client;

import static com.tsukanix.arcanum.client.BlastLab.client;
import static com.tsukanix.arcanum.client.BlastLab.player;
import static com.tsukanix.arcanum.client.BlastLab.server;
import static com.tsukanix.arcanum.client.BlastLab.shot;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.creature.CreatureSpawns;
import com.tsukanix.arcanum.creature.Heirs;
import com.tsukanix.arcanum.creature.SpawnEggs;

import net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** Le laboratoire des œufs : les deux onglets du menu créatif, puis quatre œufs posés d'un vrai clic. */
final class EggLab {
	private static final Minecraft MC = Minecraft.getInstance();

	private EggLab() {
	}

	static void run() throws Exception {
		BlastLab.command("time set noon");
		server(s -> {
			player(s).setGameMode(GameType.CREATIVE);
			return null;
		});
		Thread.sleep(2000);
		tab(ResourceKey.create(Registries.CREATIVE_MODE_TAB, Arcanum.id("arcanum")), "oeufs_onglet_arcanum");
		tab(CreativeModeTabs.SPAWN_EGGS, "oeufs_onglet_du_jeu");
		for (EntityType<?> type : new EntityType<?>[] {CreatureSpawns.CABOTIN, CreatureSpawns.MEDUSE_DE_CLOCHER, CreatureSpawns.TAUREAU_FINALE, Heirs.NOTAIRE}) {
			hatch(type);
		}
	}

	private static void tab(ResourceKey<CreativeModeTab> tab, String name) throws Exception {
		client(() -> {
			CreativeModeInventoryScreen screen = new CreativeModeInventoryScreen(MC.player, MC.player.connection.enabledFeatures(), false);
			MC.gui.setScreen(screen);
			((FabricCreativeModeInventoryScreen) screen).setSelectedTab(BuiltInRegistries.CREATIVE_MODE_TAB.getValue(tab));
			for (int i = 0; i < 60; i++) {
				screen.mouseScrolled(screen.width / 2.0, screen.height / 2.0, 0, -1); // tout en bas : les œufs sont à la fin
			}
			return null;
		});
		Thread.sleep(1000);
		shot(name);
		client(() -> {
			MC.gui.setScreen(null);
			return null;
		});
	}

	/** Le joueur regarde le sol devant lui et clique, l'œuf en main. */
	private static void hatch(EntityType<?> type) throws Exception {
		String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
		server(s -> {
			player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SpawnEggs.all().get(type)));
			player(s).setXRot(38);
			player(s).connection.teleport(player(s).getX(), player(s).getY(), player(s).getZ(), player(s).getYRot(), 38);
			return null;
		});
		Thread.sleep(700);
		client(() -> {
			MC.options.keyUse.setDown(true);
			net.minecraft.client.KeyMapping.click(net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(MC.options.keyUse));
			return null;
		});
		Thread.sleep(80);
		client(() -> {
			MC.options.keyUse.setDown(false);
			return null;
		});
		Thread.sleep(700);
		client(() -> {
			MC.player.setXRot(12);
			return null;
		});
		Thread.sleep(500);
		shot("oeufs_pose_" + id);
		int born = server(s -> {
			var all = player(s).level().getEntities(type, player(s).getBoundingBox().inflate(24), e -> true);
			all.forEach(e -> e.discard());
			return all.size();
		});
		Arcanum.LOGGER.info("[labo] œuf de {} : {} né", id, born);
		if (born == 0) {
			throw new IllegalStateException("Rien n'est sorti de l'œuf de " + id);
		}
	}
}
