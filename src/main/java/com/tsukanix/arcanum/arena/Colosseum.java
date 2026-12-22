package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Vague 13 : le Colisée, mode de combat (docs/PROMPT-EQUILIBRAGE.md §4).
 *
 * <p>La <b>carte</b> est cherchée par Thom (équipe J) : ce code marche sur n'importe quelle carte. {@code /arcanum colisee
 * start [rayon] [vies]} lance une partie centrée sur la position de celui qui tape la commande. Les règles (préparation,
 * vies, score, réapparition, fin) sont dans {@link ArenaMatch}, l'équipement dans {@link ArenaKit} ; ici : les bâtons vierges et la
 * partie en cours.
 *
 * <p>Décision de Tsukanix : <b>pas de protection des blocs</b> dans l'arène (les sorts y cassent tout, comme ailleurs).
 */
public final class Colosseum {
	public static final int DEFAULT_RADIUS = 40;

	private static final BlankStaffItem[] BLANKS = new BlankStaffItem[SpellTiers.MAX + 1];

	/** La partie en cours, ou null. Une seule à la fois. */
	private static ArenaMatch match;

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
		// Partie interrompue par un plantage : le joueur retrouve ses affaires en revenant.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ArenaKit.unstash(handler.player));
		PayloadTypeRegistry.clientboundPlay().register(OpenBlankStaffPayload.TYPE, OpenBlankStaffPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChooseBlankSpellPayload.TYPE, ChooseBlankSpellPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChooseBlankSpellPayload.TYPE, (payload, context) -> choose(context.player(), payload.spellId()));
		// STOPPING et non STOPPED : les joueurs doivent retrouver leur mode de jeu avant d'être sauvegardés.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> stop());
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (match != null) {
				match.leave(handler.player);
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
		}
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, bound);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.2F);
		player.sendSystemMessage(Component.translatable("message.arcanum.blank_staff.bound", Component.translatable(spell.translationKey()))
			.withStyle(ChatFormatting.LIGHT_PURPLE), true);
		return true;
	}

	/** Lance une partie avec tous les joueurs de la dimension (sauf spectateurs). Une partie en cours est arrêtée. */
	public static int start(ServerLevel level, BlockPos center, double radius, int lives) {
		stop(); // d'abord : les éliminés de la partie précédente ne sont plus spectateurs
		List<ServerPlayer> players = new ArrayList<>(level.players());
		players.removeIf(ServerPlayer::isSpectator);
		if (!players.isEmpty()) {
			start(level, center, radius, lives, players);
		}
		return players.size();
	}

	/** Lance une partie avec ces joueurs-là (tests, futures équipes). */
	public static ArenaMatch start(ServerLevel level, BlockPos center, double radius, int lives, List<ServerPlayer> players) {
		stop();
		match = new ArenaMatch(level, center, radius, lives, players);
		return match;
	}

	/** L'équipement de Colisée, à garder ({@link ArenaKit}). Ce qui ne rentre pas tombe au sol. */
	public static void giveKit(ServerPlayer p) {
		ArenaKit.give(p);
	}

	/** Arrête la partie sans classement ; chacun retrouve son mode de jeu et sa place. */
	public static void stop() {
		if (match != null) {
			ArenaMatch m = match;
			match = null;
			m.finish(false);
		}
	}

	private static void tick() {
		if (match != null) {
			match.tick();
			if (match != null && match.over()) {
				match = null;
			}
		}
	}

	public static boolean active() {
		return match != null;
	}

	/** Rayon de la partie en cours (0 sans partie). */
	public static double radius() {
		return match == null ? 0 : match.radius();
	}

	/** Combattant intouchable en ce moment (préparation, réapparition) ? */
	public static boolean isProtected(Player p) {
		return match != null && match.isProtected(p);
	}
}
