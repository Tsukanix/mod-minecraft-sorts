package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.CombatRules;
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
import net.minecraft.world.entity.LivingEntity;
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
	/** Le bâton des parties : tous les sorts choisis. Pas dans l'onglet créatif, il ne sert qu'ici. */
	public static PvpStaffItem PVP_STAFF;

	/** La partie en cours, ou null. Une seule à la fois. */
	private static @Nullable ArenaMatch match;
	/** La carte en construction pour une partie. */
	private static @Nullable ArenaMap preparing;
	/** Le sort qui est en train de blesser quelqu'un ({@link #hurtBy}), ou null. */
	private static @Nullable Spell hurting;

	private Colosseum() {
	}

	/** Les 4 bâtons vierges (appelé par ModItems, avant l'onglet créatif). */
	public static void registerItems() {
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id("blank_staff_t" + tier));
			BLANKS[tier] = Registry.register(BuiltInRegistries.ITEM, key, new BlankStaffItem(tier, new Item.Properties().setId(key).stacksTo(1)));
		}
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id("pvp_staff"));
		PVP_STAFF = Registry.register(BuiltInRegistries.ITEM, key, new PvpStaffItem(new Item.Properties().setId(key).stacksTo(1)));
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
		Training.init();
		ArcanumMenu.init();
		// Partie interrompue par un plantage : le joueur retrouve ses affaires en revenant.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ArenaKit.rejoin(handler.player));
		PayloadTypeRegistry.clientboundPlay().register(OpenBlankStaffPayload.TYPE, OpenBlankStaffPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChooseBlankSpellPayload.TYPE, ChooseBlankSpellPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PvpStatePayload.TYPE, PvpStatePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenSpellChoicePayload.TYPE, OpenSpellChoicePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChooseSpellsPayload.TYPE, ChooseSpellsPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChooseSpellsPayload.TYPE,
			(payload, context) -> chooseSpells(context.player(), payload.chosen(), payload.ready()));
		ServerPlayNetworking.registerGlobalReceiver(ChooseBlankSpellPayload.TYPE, (payload, context) -> choose(context.player(), payload.spellId()));
		// STOPPING et non STOPPED : les joueurs doivent retrouver leur mode de jeu avant d'être sauvegardés.
		ServerLifecycleEvents.SERVER_STOPPING.register(Colosseum::stop);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ArenaKit.tickReturning(server);
			tick(server);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (!fights(handler.player)) {
				ArenaTeams.leave(handler.player); // après un plantage en pleine partie
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (match != null) {
				match.leave(handler.player, false);
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (match == null || !(entity instanceof Player p)) {
				return true;
			}
			Player attacker = source.getEntity() instanceof Player a && a != p && rivals(a, p) ? a : null;
			if (attacker == null && source.getEntity() instanceof Player friend && allies(friend, p)) {
				return false; // pas de tir ami
			}
			if (attacker != null && hurting == null) {
				match.attacks(attacker); // coup à la main ; pour un sort, c'est fait au lancement
			}
			if (isProtected(p)) {
				return false;
			}
			if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) && !source.is(net.minecraft.world.damagesource.DamageTypes.LAVA) && !match.burn(p, amount)) {
				p.clearFire();
				return false;
			}
			if (attacker != null) {
				match.hit(p, attacker, hurting);
			}
			match.hurt(p);
			return true;
		});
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
		return start(server, PvpOptions.solo(kills));
	}

	public static boolean start(MinecraftServer server, PvpOptions options) {
		ArenaMap map = ArenaMaps.byId(options.map());
		ServerLevel level = map == null || !ArenaMaps.pvp().contains(map) ? null : map.level(server);
		if (level == null || match != null || preparing != null || map.preparing()) {
			return false;
		}
		preparing = map;
		map.prepare(level, ready -> {
			preparing = null;
			if (match != null) {
				return;
			}
			List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
			players.removeIf(p -> p.isSpectator() || !p.isAlive());
			match = new ArenaMatch(map, ready, options, players);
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
		boolean building = preparing != null;
		if (building) {
			preparing.cancel(server);
			preparing = null;
		}
		if (match == null) {
			return building;
		}
		ArenaMap map = match.map;
		match.stop();
		match = null;
		map.release(server);
		return true;
	}

	static boolean canReturn(ServerPlayer p) {
		return match != null && match.waitsFor(p);
	}

	/** Deux combattants : ils peuvent se blesser, quelle que soit la règle JcJ du monde. */
	public static boolean rivals(Player a, Player b) {
		return match != null && match.rivals(a, b);
	}

	/** Deux combattants du même camp : les sorts de soutien les aident, les attaques les épargnent (sauf option). */
	public static boolean allies(Player a, Player b) {
		return match != null && match.allies(a, b);
	}

	/** Ce joueur est-il dans la partie ? */
	public static boolean fights(Player p) {
		return match != null && match.has(p);
	}

	/** Distance de l'esquive de l'armure d'archimage pour ce joueur. */
	public static double dodge(Player p, double normal) {
		return fights(p) ? ArenaRules.DODGE : normal;
	}

	// ---------- Bâton du Colisée ----------

	/** La recharge de ce sort finit au plus tard dans {@code ticks} (Paume-miroir réussie). */
	public static void shortenCooldown(ServerPlayer p, Spell spell, int ticks) {
		if (match != null) {
			match.shortenCooldown(p, spell, ticks);
		}
	}

	/** Un combattant ne peut pas se débarrasser du bâton : vrai s'il vient de lui être rendu. */
	public static boolean keepStaff(ServerPlayer p, ItemStack stack) {
		if (!stack.is(PVP_STAFF) || !fights(p)) {
			return false;
		}
		ArenaKit.returnStaff(p, stack);
		return true;
	}

	/** Choix des sorts de la partie ; sans effet hors de la loge. */
	public static void chooseSpells(ServerPlayer p, List<net.minecraft.resources.Identifier> wanted, boolean ready) {
		if (match != null) {
			match.choose(p, wanted, ready);
		}
	}

	/** Ouvre l'écran de choix ; faux hors de la loge. */
	public static boolean openChoice(ServerPlayer p) {
		return match != null && match.openChoice(p);
	}

	/** Les sorts de ce combattant. */
	public static List<net.minecraft.resources.Identifier> spells(ServerPlayer p) {
		return match == null ? List.of() : match.spells(p);
	}

	/** Recharge qui reste (ticks) sur ce sort en partie. */
	public static int cooldownLeft(ServerPlayer p, Spell spell) {
		return match == null ? 0 : match.cooldown(p, spell);
	}

	/** Clic droit avec le bâton du Colisée : vrai s'il peut lancer. Dans la loge il ouvre le choix, hors partie il ne fait rien. */
	public static boolean staffReady(ServerPlayer p) {
		if (!fights(p)) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.staff_outside").withStyle(ChatFormatting.GOLD), true);
			return false;
		}
		return !openChoice(p);
	}

	/** Classement en texte ; vide s'il n'y a pas de partie. */
	static List<Component> scores() {
		return match == null ? List.of() : match.scores();
	}

	/** Un sort vient de partir. Rend son compte de dégâts, ou null hors d'une partie. */
	public static ArenaDamage.@Nullable Cast castStarted(ServerPlayer p, Spell spell) {
		if (!fights(p)) {
			return Training.cast(p, spell);
		}
		if (!ArenaRules.PEACEFUL.contains(spell.id().getPath())) {
			match.attacks(p);
		}
		return match.cast(p, spell);
	}

	/** Un compte neuf pour un tir renvoyé, sans toucher au dernier lancement de ce joueur ; null hors d'une partie et de la salle. */
	public static ArenaDamage.@Nullable Cast echo(ServerPlayer p, Spell spell) {
		return fights(p) || Training.has(p) ? new ArenaDamage.Cast(spell) : null;
	}

	// ---------- Équilibrage (ArenaDamage) ----------

	/** Dégâts d'un sort entre combattants : vrai si {@link #strike} doit décider à la place des dégâts normaux. */
	public static boolean decides(LivingEntity target) {
		return target instanceof ServerPlayer p && fights(p) || CombatRules.pvpDummy(target);
	}

	/** Un coup normal d'un sort sur un combattant. */
	public static boolean strike(ArenaDamage.@Nullable Cast cast, ServerPlayer caster, LivingEntity target, Spell spell, float base) {
		return strike(cast, caster, target, ArenaDamage.hit(spell, base));
	}

	/** Une part d'un sort ultime, selon la distance à son centre. */
	public static boolean blast(ArenaDamage.@Nullable Cast cast, ServerPlayer caster, LivingEntity target, Spell spell, float fraction,
			double distance, double radius) {
		return strike(cast, caster, target, ArenaDamage.blast(spell, fraction, distance, radius));
	}

	/** Le dernier lancement de ce sort (piliers de la Lune volée, longtemps après l'impact). */
	public static ArenaDamage.@Nullable Cast lastCast(ServerPlayer caster, Spell spell) {
		return fights(caster) ? match.lastCast(caster, spell) : Training.lastCast(caster, spell);
	}

	private static boolean strike(ArenaDamage.@Nullable Cast cast, ServerPlayer caster, LivingEntity target, float wanted) {
		if (cast != null && CombatRules.pvpDummy(target)) {
			// Mannequin d'entraînement : mêmes dégâts et même plafond qu'un combattant.
			float amount = Math.min(wanted, cast.room(target.getUUID(), 1));
			if (amount < 0.01F) {
				return false;
			}
			target.damageCooldownTime = 0;
			boolean hurt = hurtBy(cast.spell, () -> target.hurtServer(caster.level(), caster.level().damageSources().indirectMagic(caster, caster), amount));
			if (hurt) {
				cast.charge(target.getUUID(), amount);
			}
			return hurt;
		}
		if (cast == null || !(target instanceof ServerPlayer victim) || !rivals(caster, victim) || isProtected(victim)) {
			return false; // p. ex. un sort dont le lanceur a quitté la partie
		}
		float boost = caster.hasEffect(com.tsukanix.arcanum.effect.ArcanumEffects.MOON_STRIDE) ? ArenaDamage.MOON_STRIDE : 1;
		float amount = Math.min(wanted * boost, cast.room(victim.getUUID(), boost));
		if (amount < 0.01F) {
			return false;
		}
		victim.damageCooldownTime = 0; // chaque coup compte : c'est le plafond qui limite, pas l'immunité de Minecraft
		boolean hurt = hurtBy(cast.spell, () -> victim.hurtServer(victim.level(), victim.level().damageSources().indirectMagic(caster, caster), amount));
		if (hurt) {
			cast.charge(victim.getUUID(), amount);
			match.struck(victim, cast);
		}
		return hurt;
	}

	/** Multiplicateur du Pas lunaire pour ce coup ; les sorts entre combattants l'ont déjà ({@link #strike}). */
	public static float moonStride(LivingEntity attacker, LivingEntity victim, float normal) {
		if (attacker instanceof Player a && victim instanceof Player v && rivals(a, v)) {
			return hurting == null ? ArenaDamage.MOON_STRIDE : 1;
		}
		return normal;
	}

	/** Le Rempart de mana peut-il encore sauver ce joueur ? Une fois par vie en partie. */
	public static boolean canBeSaved(Player p) {
		return !fights(p) || match.canBeSaved(p);
	}

	public static void saved(Player p) {
		if (fights(p)) {
			match.saved(p);
		}
	}

	public static int wardTicks(Player owner, int normal) {
		return fights(owner) ? ArenaRules.WARD_TICKS : normal;
	}

	public static int stasisTicks(Player caster, int normal) {
		return fights(caster) ? ArenaRules.STASIS_TICKS : normal;
	}

	public static double gustDistance(Player caster, double normal) {
		return fights(caster) ? ArenaRules.GUST_DISTANCE : normal;
	}

	public static int colossusResistance(Player caster, boolean guarding, int normal) {
		return !fights(caster) ? normal : guarding ? ArenaRules.COLOSSUS_GUARD : ArenaRules.COLOSSUS_RESISTANCE;
	}

	/** Un sort lancé pour de vrai dans ce monde est fini : sa recharge démarre. {@code more} : rafale à continuer. */
	public static void castEnded(ServerPlayer p, Spell spell, ServerLevel level, boolean more) {
		if (match != null && match.map.is(level)) {
			match.castEnded(p, spell, more);
		}
	}

	static @Nullable Spell hurting() {
		return hurting;
	}

	/** Fait des dégâts au nom d'un sort, pour les messages d'élimination. */
	public static boolean hurtBy(Spell spell, java.util.function.BooleanSupplier damage) {
		Spell before = hurting;
		hurting = spell;
		try {
			return damage.getAsBoolean();
		} finally {
			hurting = before;
		}
	}

	/**
	 * Le Colisée interdit-il ce sort maintenant (loge d'attente, autre bâton, recharge, ciel déjà pris) ? Prévient le joueur.
	 */
	public static boolean forbids(ServerPlayer p, Spell spell) {
		if (!fights(p)) {
			return false;
		}
		if (match.choosing(p)) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.wait").withStyle(ChatFormatting.GOLD), true);
			return true;
		}
		if (!p.getMainHandItem().is(PVP_STAFF) || !match.spells(p).contains(spell.id())) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.staff_only").withStyle(ChatFormatting.GOLD), true);
			return true;
		}
		int wait = match.cooldown(p, spell);
		if (wait > 0) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.cooldown", Component.translatable(spell.translationKey()),
				String.format(java.util.Locale.ROOT, "%.1f", wait / 20F)).withStyle(ChatFormatting.GOLD), true);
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
				ArenaMap map = match.map;
				match = null;
				map.release(server);
			}
		}
	}

	public static boolean active() {
		return match != null;
	}

	/** Une partie joue ou se prépare. */
	public static boolean busy() {
		return match != null || preparing != null;
	}

	static @Nullable ArenaMatch match() {
		return match;
	}


	/** Combattant intouchable en ce moment (préparation, réapparition) ? */
	public static boolean isProtected(Player p) {
		return match != null && match.isProtected(p);
	}
}
