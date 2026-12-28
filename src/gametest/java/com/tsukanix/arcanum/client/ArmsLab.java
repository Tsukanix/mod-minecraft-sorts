package com.tsukanix.arcanum.client;

import static com.tsukanix.arcanum.client.BlastLab.client;
import static com.tsukanix.arcanum.client.BlastLab.player;
import static com.tsukanix.arcanum.client.BlastLab.server;
import static com.tsukanix.arcanum.client.BlastLab.shot;

import java.util.Locale;

import com.tsukanix.arcanum.weapon.ElementArrowItem;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.infusion.InfusionTable;
import com.tsukanix.arcanum.infusion.InfusionMenu;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.map.Markers;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.weapon.ModWeapons;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Le laboratoire des armes : l'écran des arbres, la carte, la barre du haut, puis chaque arme en main, par de vraies touches. */
final class ArmsLab {
	private static final Minecraft MC = Minecraft.getInstance();
	private static final Node[] LEFT = {Node.TRUNK1, Node.TRUNK2, Node.TRUNK3, Node.LEFT1, Node.LEFT2, Node.LEFT3, Node.LEFT4, Node.SUMMIT};

	private ArmsLab() {
	}

	static void run() throws Exception {
		BlastLab.command("time set noon");
		BlastLab.command("difficulty normal");
		client(() -> {
			if (MC.gui.hud.isHidden()) {
				MC.gui.hud.toggle();
			}
			return null;
		});
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			Adventure.set(s, true);
			p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 100000, 4, false, false, false));
			for (Tree t : Tree.values()) {
				Skills.setLevel(p, t, t == Tree.KATANA ? 6 : Tree.MAX_LEVEL);
				for (int i = 0; i < (t == Tree.KATANA ? 5 : LEFT.length); i++) {
					Skills.take(p, t, LEFT[i]);
				}
			}
			Markers.add(p, Markers.Kind.POINT, Component.translatable("marker.arcanum.point"), p.blockPosition().offset(60, 0, 80));
			Markers.add(p, Markers.Kind.LASTING, Component.literal("Ma maison"), p.blockPosition().offset(-40, 0, 20));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModWeapons.WAND));
			return null;
		});
		Thread.sleep(9000); // la carte se dessine
		shot("armes_barre_du_haut");
		screen("key.arcanum.skills", "armes_arbres");
		screen("key.arcanum.journal", "armes_journal");
		screen("key.arcanum.map", "armes_carte");
		for (Item item : ModWeapons.all()) {
			String id = item.toString().replaceAll(".*:", "");
			if (id.contains("_") && !id.startsWith("diamond")) {
				continue;
			}
			fight(new ItemStack(item), id);
		}
		fight(new ItemStack(Items.IRON_SWORD), "iron_sword");
		chain();
		fight(new ItemStack(Items.TRIDENT), "trident");
	}

	/** Les vingt et un arbres, un par un, à des niveaux différents ; puis une petite fenêtre, où tout doit encore tenir. */
	static void trees() throws Exception {
		server(s -> {
			ServerPlayer p = player(s);
			Adventure.set(s, true);
			for (Tree t : Tree.values()) {
				int level = t == Tree.SWORD || t == Tree.MINER ? Tree.MAX_LEVEL : 2 + t.ordinal() % 9;
				Skills.setLevel(p, t, level);
				for (int i = 0; i < Math.min(level - 1, LEFT.length); i++) {
					Skills.take(p, t, LEFT[i]);
				}
			}
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			return null;
		});
		for (int i = 0; i < 60 && client(() -> MC.gui.screen() != null); i++) {
			Thread.sleep(1000); // le terrain se charge
		}
		Thread.sleep(1500);
		press("key.arcanum.skills", 100);
		for (Tree t : Tree.values()) {
			Thread.sleep(400);
			shot("arbres_" + t.id());
			client(() -> MC.gui.screen().mouseScrolled(0, 0, 0, -1));
		}
		// Une info-bulle sur une compétence, une autre sur une case, puis un vrai clic qui prend une place.
		mouse(253, 178);
		Thread.sleep(300);
		shot("arbres_infobulle");
		mouse(105, 102);
		Thread.sleep(1500);
		shot("arbres_infobulle_case");
		client(() -> MC.gui.screen().mouseClicked(new MouseButtonEvent(253, 178, new MouseButtonInfo(0, 0)), false));
		Thread.sleep(1000);
		boolean taken = server(s -> Skills.of(player(s)).taken(Tree.SWORD).contains(Node.RIGHT1));
		Arcanum.LOGGER.info("[labo] clic sur Estoc runique : {} (attendu true)", taken);
		shot("arbres_clic");
		client(() -> {
			MC.getWindow().setWindowed(1280, 960);
			return null;
		});
		Thread.sleep(1500);
		shot("arbres_petite_fenetre");
		client(() -> {
			MC.gui.setScreen(null);
			return null;
		});
	}

	/** Les flèches élémentaires : la fusion à la table, l'inventaire, puis les dix en vol, vues de côté. */
	static void arrows() throws Exception {
		BlastLab.command("time set noon");
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			var at = p.blockPosition().offset(0, 0, 2);
			p.level().setBlockAndUpdate(at, InfusionTable.BLOCK.defaultBlockState());
			p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
			p.containerMenu.getSlot(InfusionMenu.OBJECT).set(new ItemStack(Items.ARROW));
			p.containerMenu.getSlot(InfusionMenu.SOURCE).set(ModItems.staff(SpellRegistry.get(Arcanum.id("ember"))));
			return null;
		});
		Thread.sleep(1500);
		shot("fleches_1_table_avant");
		client(() -> {
			MC.gameMode.handleInventoryButtonClick(MC.player.containerMenu.containerId, InfusionMenu.INFUSE);
			return null;
		});
		Thread.sleep(1500);
		shot("fleches_2_table_apres");
		server(s -> {
			ServerPlayer p = player(s);
			p.closeContainer();
			p.getInventory().clearContent();
			int slot = 0;
			for (Item arrow : ElementArrowItem.all()) {
				p.getInventory().setItem(slot++ + (slot > 8 ? 1 : 0), new ItemStack(arrow));
			}
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ElementArrowItem.of(Element.FIRE)));
			p.setXRot(0);
			Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
			Vec3 side = new Vec3(-look.z, 0, look.x);
			int i = 0;
			for (Item item : ElementArrowItem.all()) {
				var arrow = ((ElementArrowItem) item).createArrow(p.level(), new ItemStack(item), p, null);
				Vec3 from = p.getEyePosition().add(look.scale(3.2)).add(side.scale(i % 2 * 1.6 - 1.8)).add(0, 1 - i / 2 * 0.5, 0);
				arrow.setPos(from);
				arrow.setNoGravity(true);
				arrow.shoot(side.x, 0, side.z, 0.04F, 0);
				p.level().addFreshEntity(arrow);
				i++;
			}
			return null;
		});
		Thread.sleep(1200);
		shot("fleches_3_en_vol");
	}

	/** Pose la souris à cet endroit de l'interface. */
	private static void mouse(double x, double y) throws Exception {
		var fx = net.minecraft.client.MouseHandler.class.getDeclaredField("xpos");
		var fy = net.minecraft.client.MouseHandler.class.getDeclaredField("ypos");
		fx.setAccessible(true);
		fy.setAccessible(true);
		fx.setDouble(MC.mouseHandler, x * MC.getWindow().getGuiScale());
		fy.setDouble(MC.mouseHandler, y * MC.getWindow().getGuiScale());
	}

	/** Une vraie attaque spéciale puis un sortilège, devant deux zombies. */
	private static void fight(ItemStack stack, String name) throws Exception {
		server(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
			p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			p.level().getEntities(p, p.getBoundingBox().inflate(40), e -> e.getType() == EntityTypes.ZOMBIE).forEach(e -> e.discard());
			p.setXRot(5);
			Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
			for (int i = 0; i < 2; i++) {
				var z = EntityTypes.ZOMBIE.spawn(p.level(), p.blockPosition().offset((int) Math.round(look.x * (4 + 2 * i)), 0, (int) Math.round(look.z * (4 + 2 * i))), EntitySpawnReason.COMMAND);
				if (z != null) {
					z.setNoAi(true);
				}
			}
			Mana.refund(p, 200);
			return null;
		});
		Thread.sleep(1200);
		shot("armes_" + name.toLowerCase(Locale.ROOT) + "_1_en_main");
		press("key.arcanum.special", 450);
		shot("armes_" + name + "_2_speciale");
		Thread.sleep(1500);
		client(() -> {
			MC.options.keyShift.setDown(true);
			return null;
		});
		Thread.sleep(200);
		press("key.arcanum.special", 500);
		shot("armes_" + name + "_3_sortilege");
		client(() -> {
			MC.options.keyShift.setDown(false);
			return null;
		});
		Thread.sleep(2500);
	}

	/** Deux coups d'épée qui touchent : les points de la suite doivent s'allumer. */
	private static void chain() throws Exception {
		server(s -> {
			ServerPlayer p = player(s);
			Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
			var golem = EntityTypes.IRON_GOLEM.spawn(p.level(), p.blockPosition().offset((int) Math.round(look.x * 2), 0, (int) Math.round(look.z * 2)), EntitySpawnReason.COMMAND);
			if (golem != null) {
				golem.setNoAi(true);
			}
			return null;
		});
		Thread.sleep(600);
		press("key.attack", 60);
		Thread.sleep(700);
		press("key.attack", 60);
		Thread.sleep(150);
		shot("armes_suite_de_coups");
		server(s -> {
			player(s).level().getEntities(player(s), player(s).getBoundingBox().inflate(40), e -> e.getType() == EntityTypes.IRON_GOLEM).forEach(e -> e.discard());
			return null;
		});
	}

	private static KeyMapping key(String name) {
		return java.util.Arrays.stream(MC.options.keyMappings).filter(k -> k.getName().equals(name)).findFirst().orElseThrow();
	}

	private static void press(String name, int millis) throws Exception {
		client(() -> {
			KeyMapping k = key(name);
			k.setDown(true);
			KeyMapping.click(net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(k));
			return null;
		});
		Thread.sleep(millis);
		client(() -> {
			key(name).setDown(false);
			return null;
		});
	}

	private static void screen(String key, String name) throws Exception {
		press(key, 100);
		Thread.sleep(1200);
		if (client(() -> MC.gui.screen() == null)) {
			throw new IllegalStateException("Écran jamais ouvert : " + key);
		}
		shot(name);
		client(() -> {
			MC.gui.setScreen(null);
			return null;
		});
		Thread.sleep(400);
	}
}
