package com.tsukanix.arcanum.progress;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.raid.Raids;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Les récompenses des raids : une relique par boss, active quand on la porte dans l'inventaire, et les éclats de serment.
 * Aucune n'a d'effet en JcJ.
 */
public final class Relics {
	/** Relique de chaque raid. */
	private static final Map<String, Item> BY_RAID = new LinkedHashMap<>();
	public static Item OATH_SHARD;
	public static Item RIBBON;
	public static Item KEYSTONE;
	public static Item TONGS;
	public static Item SEED;
	public static Item MOUTH;
	public static Item FEATHER;
	public static Item KEY;

	/** Le ruban de Garance : la première parade réussie toutes les 20 s rend 15 de mana. */
	private static final int RIBBON_TICKS = 400;
	private static final float RIBBON_MANA = 15;
	private static final float MOUTH_MANA = 10;
	private static final float KEY_MANA = 3;
	private static final int FEATHER_TICKS = 20 * 60 * 5;

	private Relics() {
	}

	private static final class RelicItem extends Item {
		private final String id;

		RelicItem(String id, Properties properties) {
			super(properties);
			this.id = id;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
			out.accept(Component.translatable("item.arcanum." + id + ".desc").withStyle(ChatFormatting.GRAY));
			if (this != OATH_SHARD) {
				out.accept(Component.translatable("item.arcanum.relic").withStyle(ChatFormatting.DARK_PURPLE));
			} else {
				for (String line : new String[] {"use", "reserve", "haste"}) {
					out.accept(Component.translatable("item.arcanum.oath_shard." + line).withStyle(ChatFormatting.DARK_AQUA));
				}
			}
		}
	}

	private static Item item(String id, boolean relic) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(id));
		Item.Properties p = new Item.Properties().setId(key).fireResistant().rarity(relic ? Rarity.EPIC : Rarity.UNCOMMON);
		return Registry.register(BuiltInRegistries.ITEM, key, new RelicItem(id, relic ? p.stacksTo(1) : p));
	}

	private static Item relic(String raid, String id) {
		Item item = item(id, true);
		BY_RAID.put(raid, item);
		return item;
	}

	public static void registerItems() {
		OATH_SHARD = item("oath_shard", false);
		GuardianCompass.register();
		Tomes.register();
		RIBBON = relic("colosseum", "garance_ribbon");
		KEYSTONE = relic("citadel", "vault_nail");
		TONGS = relic("forge", "ildric_tongs");
		SEED = relic("world_trees", "patient_seed");
		MOUTH = relic("cathedral", "silver_mouth");
		FEATHER = relic("sky_isles", "anchor_feather");
		KEY = relic("necropolis", "pit_key");
	}

	public static @Nullable Item of(String raid) {
		return BY_RAID.get(raid);
	}

	public static List<Item> items() {
		List<Item> out = new java.util.ArrayList<>(BY_RAID.values());
		out.addFirst(OATH_SHARD);
		out.addFirst(GuardianCompass.ITEM);
		out.addAll(0, Tomes.items());
		return out;
	}

	/** Porte-t-il cette relique, là où elle compte (partout sauf en JcJ) ? */
	public static boolean has(ServerPlayer p, Item relic) {
		return (!ArenaMaps.is(p.level()) || Raids.of(p) != null) && p.getInventory().hasAnyMatching(s -> s.is(relic));
	}

	/** Clou de voûte : les murs invoqués tiennent mieux. */
	public static float wall(ServerPlayer p) {
		return has(p, KEYSTONE) ? 1.25F : 1;
	}

	/** Pince d'Ildric : le premier coup d'un sort sur une cible gelée ou mouillée. */
	public static float quenched(ServerPlayer p, boolean first, boolean cold) {
		return first && cold && has(p, TONGS) ? 1.15F : 1;
	}

	/** Porte-t-il cette relique, hors JcJ, et est-elle prête ? L'utilise si oui. */
	private static boolean use(ServerPlayer p, Item relic, int cooldown) {
		if (!has(p, relic)) {
			return false;
		}
		ItemStack stack = new ItemStack(relic);
		if (p.getCooldowns().isOnCooldown(stack)) {
			return false;
		}
		p.getCooldowns().addCooldown(stack, cooldown);
		return true;
	}

	/** Bouche d'argent : couper une attaque rend un peu de mana. */
	public static void interrupted(ServerPlayer p) {
		if (has(p, MOUTH)) {
			Mana.refund(p, MOUTH_MANA);
		}
	}

	/** Bouche d'argent : on respire sous l'eau. */
	public static void breathe(ServerPlayer p) {
		if (p.isUnderWater() && has(p, MOUTH)) {
			p.setAirSupply(p.getMaxAirSupply());
		}
	}

	/** Plume d'ancre : la première chute dans le vide de chaque raid ne blesse pas. */
	public static boolean anchored(ServerPlayer p, com.tsukanix.arcanum.raid.Raid raid) {
		return has(p, FEATHER) && raid.firstFall(p);
	}

	/** Plume d'ancre : hors d'un raid, une chute mortelle est annulée, toutes les 5 minutes. */
	public static boolean caught(ServerPlayer p) {
		return use(p, FEATHER, FEATHER_TICKS);
	}

	/** Clé de fosse : celui qu'il achève ne se relève pas, et rend un peu de mana. */
	public static boolean sealed(ServerPlayer p) {
		if (!has(p, KEY)) {
			return false;
		}
		Mana.refund(p, KEY_MANA);
		return true;
	}

	/** Une parade réussie. */
	public static void parried(ServerPlayer p) {
		if (use(p, RIBBON, RIBBON_TICKS)) {
			Mana.refund(p, RIBBON_MANA);
		}
	}
}
