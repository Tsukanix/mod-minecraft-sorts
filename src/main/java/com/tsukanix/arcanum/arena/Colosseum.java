package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.mana.ManaData;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Vague 13 : le Colisée, mode de combat (docs/PROMPT-EQUILIBRAGE.md §4).
 *
 * <p>La <b>carte</b> est cherchée par Thom (équipe J) : ce code marche sur n'importe quelle carte. {@code /arcanum colisee
 * start [rayon]} lance une partie centrée sur la position de celui qui tape la commande :
 * <ul>
 * <li>chaque joueur de la dimension est téléporté à un point au hasard dans le rayon (au sol) ;</li>
 * <li>il reçoit 10 bâtons vierges ({@link #KIT} : 4 de tier 1, 3 de tier 2, 2 de tier 3, 1 de tier 4), sa vie et sa
 * mana pleines ;</li>
 * </ul>
 * Décision de Tsukanix : <b>pas de protection des blocs</b> dans l'arène (les sorts y cassent tout, comme ailleurs).
 * {@code /arcanum colisee stop} termine la partie. Score, réapparition et fin de partie automatique : à faire.
 */
public final class Colosseum {
	/** Bâtons vierges donnés à chaque joueur, par tier (index 1 à 4). */
	public static final int[] KIT = { 0, 4, 3, 2, 1 };
	public static final int DEFAULT_RADIUS = 40;

	private static final BlankStaffItem[] BLANKS = new BlankStaffItem[SpellTiers.MAX + 1];

	private static ResourceKey<Level> arenaLevel;
	private static BlockPos arenaCenter;
	private static double arenaRadius;

	private Colosseum() {
	}

	/** Les 4 bâtons vierges (appelé par ModItems, avant l'onglet créatif). */
	public static void registerItems() {
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id("blank_staff_t" + tier));
			BLANKS[tier] = Registry.register(BuiltInRegistries.ITEM, key, new BlankStaffItem(tier, new Item.Properties().setId(key).stacksTo(1)));
		}
	}

	public static List<Item> items() {
		List<Item> list = new ArrayList<>();
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			list.add(BLANKS[tier]);
		}
		return list;
	}

	public static BlankStaffItem blank(int tier) {
		return BLANKS[tier];
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(OpenBlankStaffPayload.TYPE, OpenBlankStaffPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChooseBlankSpellPayload.TYPE, ChooseBlankSpellPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChooseBlankSpellPayload.TYPE, (payload, context) -> choose(context.player(), payload.spellId()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> stop());
	}

	/**
	 * Choix du sort pour le bâton vierge en main : seulement un sort de son tier. Le bâton devient le bâton dédié, plein ;
	 * le choix est définitif. Retourne vrai si c'est fait.
	 */
	public static boolean choose(ServerPlayer player, net.minecraft.resources.Identifier spellId) {
		ItemStack held = player.getMainHandItem();
		Spell spell = SpellRegistry.get(spellId);
		if (!(held.getItem() instanceof BlankStaffItem blank) || spell == null || SpellTiers.of(spell) != blank.tier()) {
			return false;
		}
		SpellStaffItem staff = null;
		for (SpellStaffItem s : ModItems.spellStaffs()) {
			if (s.spell() == spell) {
				staff = s;
			}
		}
		if (staff == null) {
			return false;
		}
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(staff));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.2F);
		player.sendSystemMessage(Component.translatable("message.arcanum.blank_staff.bound", Component.translatable(spell.translationKey()))
			.withStyle(ChatFormatting.LIGHT_PURPLE), true);
		return true;
	}

	/** Lance une partie : téléporte les joueurs de la dimension au hasard dans le rayon et leur donne le kit. */
	public static int start(ServerLevel level, BlockPos center, double radius) {
		arenaLevel = level.dimension();
		arenaCenter = center;
		arenaRadius = radius;
		RandomSource random = level.getRandom();
		int n = 0;
		for (ServerPlayer p : new ArrayList<>(level.players())) {
			if (p.isSpectator()) {
				continue;
			}
			double a = random.nextDouble() * Math.PI * 2;
			double r = Math.sqrt(random.nextDouble()) * radius * 0.9;
			int x = center.getX() + (int) Math.round(Math.cos(a) * r);
			int z = center.getZ() + (int) Math.round(Math.sin(a) * r);
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			p.teleportTo(level, x + 0.5, y, z + 0.5, java.util.Set.of(), random.nextFloat() * 360F, 0F, true);
			giveKit(p);
			p.setHealth(p.getMaxHealth());
			Mana.set(p, ManaData.DEFAULT_MAX);
			p.sendSystemMessage(Component.translatable("message.arcanum.colosseum.start").withStyle(ChatFormatting.GOLD));
			n++;
		}
		return n;
	}

	/** Les 10 bâtons vierges (4 / 3 / 2 / 1). Ce qui ne rentre pas tombe au sol. */
	public static void giveKit(ServerPlayer p) {
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			for (int i = 0; i < KIT[tier]; i++) {
				ItemStack stack = new ItemStack(BLANKS[tier]);
				if (!p.getInventory().add(stack)) {
					p.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), stack));
				}
			}
		}
	}

	public static void stop() {
		arenaLevel = null;
		arenaCenter = null;
	}

	public static boolean active() {
		return arenaCenter != null;
	}

	/** Rayon de la partie en cours (0 sans partie). */
	public static double radius() {
		return arenaCenter == null ? 0 : arenaRadius;
	}
}
