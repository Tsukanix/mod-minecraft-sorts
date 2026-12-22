package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Vague 13 : le Colisée, mode de combat (docs/PROMPT-EQUILIBRAGE.md §4).
 *
 * <p>{@code /arcanum pvp start [éliminations]} (ou {@code colisee}) : l'arène a sa propre dimension ({@link ArenaLevel}), son
 * plan est dans {@link ColosseumPlan}. Les nombres sont dans {@link ArenaRules}, le déroulement dans {@link ArenaMatch},
 * l'équipement dans {@link ArenaKit} ; ici : les bâtons vierges et la partie en cours.
 *
 * <p>Décision de Tsukanix : <b>pas de protection des blocs</b> dans l'arène (les sorts y cassent tout, comme ailleurs). Elle se
 * répare ensuite toute seule ({@link ArenaRepair}).
 */
public final class Colosseum {

	private static final BlankStaffItem[] BLANKS = new BlankStaffItem[SpellTiers.MAX + 1];

	/** La partie en cours, ou null. Une seule à la fois. */
	private static @Nullable ArenaMatch match;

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
		ArenaKit.init();
		ArenaLevel.init();
		// Partie interrompue par un plantage : le joueur retrouve ses affaires en revenant.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ArenaKit.rejoin(handler.player));
		PayloadTypeRegistry.clientboundPlay().register(OpenBlankStaffPayload.TYPE, OpenBlankStaffPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChooseBlankSpellPayload.TYPE, ChooseBlankSpellPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChooseBlankSpellPayload.TYPE, (payload, context) -> choose(context.player(), payload.spellId()));
		// STOPPING et non STOPPED : les joueurs doivent retrouver leur mode de jeu avant d'être sauvegardés.
		ServerLifecycleEvents.SERVER_STOPPING.register(Colosseum::stop);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ArenaKit.tickReturning(server);
			tick(server);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (match != null) {
				match.leave(handler.player, false);
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof Player p && isProtected(p)));
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !(entity instanceof ServerPlayer p && match != null && match.die(p, source)));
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
		ItemStack bound = new ItemStack(staff);
		if (held.has(ArenaKit.MATCH_ITEM)) {
			bound.set(ArenaKit.MATCH_ITEM, true);
			ArenaKit.fill(bound);
		}
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, bound);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.2F);
		player.sendSystemMessage(Component.translatable("message.arcanum.blank_staff.bound", Component.translatable(spell.translationKey()))
			.withStyle(ChatFormatting.LIGHT_PURPLE), true);
		return true;
	}

	/**
	 * Construit ou répare l'arène, puis fait entrer tous les joueurs du serveur (sauf spectateurs).
	 * Faux si le monde n'a pas la dimension, ou si une partie ou une construction est déjà en cours.
	 */
	public static boolean start(MinecraftServer server, int kills) {
		ServerLevel level = server.getLevel(ArenaLevel.KEY);
		if (level == null || match != null || ArenaLevel.preparing()) {
			return false;
		}
		ArenaLevel.prepare(level, ready -> {
			if (match != null) {
				return;
			}
			List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
			players.removeIf(p -> p.isSpectator() || !p.isAlive());
			match = new ArenaMatch(ready, kills, players);
		});
		return true;
	}

	/** Entrer dans la partie en cours, ou y revenir. */
	public static boolean join(ServerPlayer p) {
		return match != null && match.enter(p);
	}

	/** Sortir : le joueur retrouve tout tout de suite, son score et ses sorts l'attendent. */
	public static boolean leave(ServerPlayer p) {
		return match != null && match.leave(p, true);
	}

	/** Résultats, puis chacun rentre. Faux s'il n'y avait rien à arrêter. */
	public static boolean stop(MinecraftServer server) {
		boolean building = ArenaLevel.preparing();
		if (building) {
			ArenaLevel.cancel(server);
		}
		if (match == null) {
			return building;
		}
		match.stop();
		match = null;
		ArenaLevel.release(server);
		return true;
	}

	static boolean canReturn(ServerPlayer p) {
		return match != null && match.waitsFor(p);
	}

	/** Deux combattants : ils peuvent se blesser, quelle que soit la règle JcJ du monde. */
	public static boolean rivals(Player a, Player b) {
		return a != b && fights(a) && fights(b);
	}

	/** Ce joueur est-il dans la partie ? */
	public static boolean fights(Player p) {
		return match != null && match.has(p);
	}

	/** Distance de l'esquive de l'armure d'archimage pour ce joueur. */
	public static double dodge(Player p, double normal) {
		return fights(p) ? ArenaRules.DODGE : normal;
	}

	/** Le Colisée interdit-il ce sort maintenant (loge d'attente, ciel déjà pris) ? Prévient le joueur. */
	public static boolean forbids(ServerPlayer p, Spell spell) {
		if (!fights(p)) {
			return false;
		}
		if (match.preparing()) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.wait").withStyle(ChatFormatting.GOLD), true);
			return true;
		}
		if (ArenaLevel.skyBusy(p, spell)) {
			p.sendSystemMessage(ArenaLevel.skyMessage(), true);
			return true;
		}
		return false;
	}

	/** L'équipement de Colisée, à garder ({@link ArenaKit}). Ce qui ne rentre pas tombe au sol. */
	public static void giveKit(ServerPlayer p) {
		ArenaKit.give(p);
	}

	private static void tick(MinecraftServer server) {
		if (match != null) {
			match.tick();
			if (match.over()) {
				match = null;
				ArenaLevel.release(server);
			}
		}
	}

	public static boolean active() {
		return match != null;
	}


	/** Combattant intouchable en ce moment (préparation, réapparition) ? */
	public static boolean isProtected(Player p) {
		return match != null && match.isProtected(p);
	}
}
