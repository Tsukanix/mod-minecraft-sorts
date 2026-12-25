package com.tsukanix.arcanum.spell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaLevel;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.creature.PecheurDeVoix;
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.network.CooldownPayload;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.impl.FrostMinesSpell;
import com.tsukanix.arcanum.spell.impl.SealedCourtSpell;
import com.tsukanix.arcanum.spell.impl.SilenceChainsSpell;
import com.tsukanix.arcanum.spell.impl.SlowHourSpell;
import com.tsukanix.arcanum.spell.impl.SnareRuneSpell;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Le moteur de lancement, côté serveur (docs/DESIGN-SORTS.md §2.3 et §3).
 * Un seul sort aux commandes par joueur ; ceux qui le permettent ({@link Spell#combo()}) continuent à côté. Gère : cooldown,
 * mana, charge, paiement selon le mode, fin du sort. Logigrammes : docs/guide/03-moteur-de-sorts.md.
 *
 * <p>Entrées : {@link #press}, {@link #release}, {@link #secondary} (paquets du bâton, /arcanum cast).
 *
 * <p>Robustesse (#35) : une exception dans un sort arrête ce sort (log + message), jamais le serveur.
 * Un sort est aussi arrêté si le lanceur meurt, change de dimension, ou s'il dure plus de {@link #MAX_LIFETIME_TICKS}.
 */
public final class SpellCaster {
	/** Durée de vie maximale d'un sort, toutes phases confondues (garde-fou contre un sort qui ne finit jamais). */
	public static final int MAX_LIFETIME_TICKS = 20 * 60 * 5;

	private static final Map<UUID, SpellContext> ACTIVE = new HashMap<>();
	/** Combos : sorts qui continuent leur effet pendant que le joueur en lance un autre. */
	private static final Map<UUID, List<SpellContext>> BACKGROUND = new HashMap<>();
	private static final Map<UUID, Map<Identifier, Long>> COOLDOWNS = new HashMap<>();
	/**
	 * Temps de recharge des sorts (vague 6 : retirés à la demande de Tsukanix). Les stats {@code cooldownTicks}
	 * restent dans chaque sort pour un futur équilibrage : il suffira de repasser ceci à true.
	 */
	private static boolean cooldownsEnabled = false;
	private static long now;
	/** Exceptions attrapées, par sort. */
	private static final Map<Identifier, Integer> ERRORS = new HashMap<>();

	private SpellCaster() {
	}

	/** Branche le tick des sorts et leur arrêt quand un joueur part. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SpellCaster::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SpellContext ctx = ACTIVE.get(handler.player.getUUID());
			if (ctx != null) {
				finish(ctx, EndReason.CANCELLED);
			}
			background(handler.player).forEach(c -> finish(c, EndReason.CANCELLED));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ACTIVE.clear();
			BACKGROUND.clear();
			COOLDOWNS.clear();
		});
	}

	/** Ce joueur a-t-il un sort aux commandes (hors combos en arrière-plan) ? */
	public static boolean isActive(ServerPlayer player) {
		return ACTIVE.containsKey(player.getUUID());
	}

	/** Sort aux commandes de ce joueur, ou null. */
	public static SpellContext active(ServerPlayer player) {
		return ACTIVE.get(player.getUUID());
	}

	/** Sorts de ce joueur qui continuent à côté du sort en main (copie). */
	public static List<SpellContext> background(ServerPlayer player) {
		return List.copyOf(BACKGROUND.getOrDefault(player.getUUID(), List.of()));
	}

	/** Le sort en cours laisse-t-il lancer {@code next} pendant qu'il continue ? (vrai aussi sans sort en cours) */
	public static boolean canCombo(ServerPlayer player, Spell next) {
		SpellContext ctx = active(player);
		if (ctx == null) {
			return true;
		}
		return next != null && ctx.spell() != next && ctx.spell().combo() && (!ctx.held || runsAlone(ctx.spell()));
	}

	/** Un sort maintenu qui peut continuer sans le clic (canalisé), ou qui est déjà parti (TAP). */
	private static boolean runsAlone(Spell spell) {
		return spell.mode() == CastMode.CHANNEL || spell.mode() == CastMode.STEER || spell.mode() == CastMode.TAP;
	}

	/**
	 * Le joueur change de sort sans relâcher : un sort canalisé à combos continue tout seul (il coûte toujours sa mana, et
	 * s'arrête à sa durée maximale ou si on le relance). Vrai si la main est libre.
	 */
	public static boolean switchAway(ServerPlayer player) {
		SpellContext ctx = active(player);
		if (ctx == null) {
			return true;
		}
		if (!ctx.spell().combo() || !ctx.held || !runsAlone(ctx.spell())) {
			return false;
		}
		toBackground(ctx);
		return true;
	}

	private static void toBackground(SpellContext ctx) {
		UUID id = ctx.caster().getUUID();
		if (ACTIVE.remove(id, ctx)) {
			ctx.holdCondition = null;
			ctx.using = false;
			BACKGROUND.computeIfAbsent(id, k -> new ArrayList<>()).add(ctx);
		}
	}

	/** Arrête le sort maintenu, y compris ceux qui continuent seuls (mort ou sortie du Colisée). */
	public static void cancelAll(ServerPlayer player) {
		SnareRuneSpell.clear(player);
		FrostMinesSpell.clear(player);
		release(player, true);
		for (SpellContext ctx : background(player)) {
			if (ctx.held) {
				finish(ctx, EndReason.CANCELLED);
			}
		}
	}

	/** Coupe le sort encore tenu par ce joueur (combat : assez de coups reçus). Faux s'il n'y en a pas, ou s'il ne se coupe pas. */
	public static boolean interrupt(ServerPlayer player) {
		SpellContext ctx = ACTIVE.get(player.getUUID());
		if (ctx == null || !ctx.spell().exposed(ctx) || !ctx.spell().interruptible()) {
			return false;
		}
		ctx.held = false;
		finish(ctx, EndReason.CANCELLED);
		return true;
	}

	/** Ticks de cooldown restants pour ce sort (0 = prêt). */
	public static long cooldownLeft(ServerPlayer player, Spell spell) {
		Long end = COOLDOWNS.getOrDefault(player.getUUID(), Map.of()).get(spell.id());
		return end == null ? 0 : Math.max(0, end - now);
	}

	/** Nombre d'exceptions attrapées dans des sorts depuis le démarrage (tests automatiques, debug). */
	public static int errorCount() {
		return ERRORS.values().stream().mapToInt(Integer::intValue).sum();
	}

	/** Nombre d'exceptions attrapées dans ce sort. */
	public static int errorCount(Identifier spellId) {
		return ERRORS.getOrDefault(spellId, 0);
	}

	/** Le moteur applique-t-il les recharges ? (Celles des bâtons sont à part, voir {@code ArcanumNetwork}.) */
	public static boolean cooldownsEnabled() {
		return cooldownsEnabled;
	}

	/** Allume ou coupe les recharges du moteur (tests). */
	public static void setCooldownsEnabled(boolean enabled) {
		cooldownsEnabled = enabled;
	}

	/** Remet à zéro les cooldowns d'un joueur (tests, commandes). */
	public static void clearCooldowns(ServerPlayer player) {
		Map<Identifier, Long> cds = COOLDOWNS.remove(player.getUUID());
		if (cds != null) {
			for (Identifier id : cds.keySet()) {
				sendCooldown(player, id, 0);
			}
		}
	}

	private static void setCooldown(ServerPlayer player, Identifier spellId, int ticks) {
		COOLDOWNS.computeIfAbsent(player.getUUID(), k -> new HashMap<>()).put(spellId, now + ticks);
		sendCooldown(player, spellId, ticks);
	}

	/** La recharge de ce sort finit au plus tard dans {@code ticks} (ex. Paume-miroir réussie). À appeler dans onEnd. */
	public static void shortenCooldown(ServerPlayer player, Spell spell, int ticks) {
		if (cooldownLeft(player, spell) > ticks) {
			setCooldown(player, spell.id(), ticks);
		}
		Colosseum.shortenCooldown(player, spell, ticks);
	}

	/** Ce sort ne revient pas avant {@code ticks} : le trait rouge du Correcteur. */
	public static void delay(ServerPlayer player, Spell spell, int ticks) {
		if (cooldownLeft(player, spell) < ticks) {
			setCooldown(player, spell.id(), ticks);
		}
	}

	/** Pour la barre de mana du client (temps de recharge du sort choisi). */
	public static void sendCooldown(ServerPlayer player, Identifier spellId, int ticks) {
		if (ServerPlayNetworking.canSend(player, CooldownPayload.TYPE)) {
			ServerPlayNetworking.send(player, new CooldownPayload(spellId, ticks));
		}
	}

	/** Appui. Retourne false si le sort ne peut pas partir (sort déjà actif, cooldown, mana). */
	public static boolean press(ServerPlayer player, Spell spell) {
		return press(player, spell, (Predicate<ServerPlayer>) null);
	}

	/**
	 * @param whileUsingItem true si le maintien correspond à « utiliser l'objet en main » (livres de test) :
	 *                       si le joueur arrête de l'utiliser sans relâcher (changement d'objet), le sort est annulé.
	 */
	public static boolean press(ServerPlayer player, Spell spell, boolean whileUsingItem) {
		return press(player, spell, whileUsingItem ? ServerPlayer::isUsingItem : null);
	}

	/**
	 * @param holdCondition condition pour que le maintien reste valide (ex. bâton en main). Si elle devient fausse
	 *                      pendant le maintien, le sort est annulé. null = aucune.
	 */
	public static boolean press(ServerPlayer player, Spell spell, Predicate<ServerPlayer> holdCondition) {
		if (!player.isAlive() || player.isSpectator() || !canCombo(player, spell) || cooldownLeft(player, spell) > 0
				|| Colosseum.forbids(player, spell) || Raids.borrowed(player, spell)) {
			return false;
		}
		if (Combat.staggered(player)) {
			return false; // interrompu ou garde brisée : un instant sans sort
		}
		if (SealedCourtSpell.forbids(player, spell) || SilenceChainsSpell.forbids(player) || PecheurDeVoix.forbids(player) || SlowHourSpell.forbids(player, spell)) {
			return false;
		}
		if (ArenaLevel.ownSkyBusy(player, spell)) {
			player.sendSystemMessage(ArenaLevel.skyMessage(), true);
			return false;
		}
		SpellContext same = null;
		for (SpellContext b : background(player)) {
			if (b.spell() == spell) {
				if (!b.held) {
					return false; // ce sort-là agit encore : un combo se fait avec un autre sort
				}
				same = b;
			}
		}
		SpellStats s = spell.stats();
		CastMode mode = spell.mode();

		// Paiement à l'appui : TAP, et ouverture de CHANNEL / STEER. Les autres vérifient seulement.
		boolean payNow = mode == CastMode.TAP || mode == CastMode.CHANNEL || mode == CastMode.STEER;
		if (payNow ? !Mana.trySpend(player, s.manaMin()) : !Mana.has(player, s.manaMin())) {
			player.sendSystemMessage(Component.translatable("message.arcanum.no_mana"), true);
			return false;
		}

		if (same != null) {
			finish(same, EndReason.RELEASED); // canalisé qui continuait seul : on le reprend en main
		}
		SpellContext running = active(player);
		if (running != null) {
			toBackground(running);
		}
		SpellContext ctx = new SpellContext(spell, player);
		ctx.fired = payNow;
		ctx.arenaCast = Colosseum.castStarted(player, spell);
		ctx.holdCondition = holdCondition;
		ACTIVE.put(player.getUUID(), ctx);
		Defense.lower(player); // lancer un sort baisse la garde
		if (payNow) {
			Combat.launched(ctx);
		}
		ctx.openCastCircle();
		try {
			spell.onPress(ctx);
			if ((mode == CastMode.TAP && !ctx.keepAlive) || ctx.ended) {
				finish(ctx, ctx.cancelled ? EndReason.CANCELLED : EndReason.RELEASED);
			}
		} catch (RuntimeException e) {
			crash(ctx, "onPress", e);
		}
		return true;
	}

	/** Si le sort en cours de ce joueur finit sans avoir été payé, faire ceci (rendre le lancement du bâton). */
	public static void ifUnused(ServerPlayer player, Runnable refund) {
		SpellContext ctx = ACTIVE.get(player.getUUID());
		if (ctx != null) {
			ctx.unused = refund;
		}
	}

	/** Relâchement. {@code cancel} = changement d'objet en main. */
	public static void release(ServerPlayer player, boolean cancel) {
		SpellContext ctx = ACTIVE.get(player.getUUID());
		if (ctx == null) {
			return;
		}
		if (!ctx.held) {
			// Sort à contrôles : fin du clic droit maintenu après le lancement (garde du Colosse).
			if (ctx.using) {
				ctx.using = false;
				try {
					ctx.spell().onUseRelease(ctx);
					if (ctx.ended) {
						finish(ctx, ctx.cancelled ? EndReason.CANCELLED : EndReason.RELEASED);
					}
				} catch (RuntimeException e) {
					crash(ctx, "onUseRelease", e);
				}
			}
			return;
		}
		ctx.held = false;
		if (cancel) {
			finish(ctx, EndReason.CANCELLED);
			return;
		}
		try {
			Spell spell = ctx.spell();
			SpellStats s = spell.stats();
			switch (spell.mode()) {
				case TAP -> {
					// Rien : un TAP gardé en vie (keepAlive) continue avec onTick.
				}
				case CHARGE -> {
					if (ctx.heldTicks < s.minChargeTicks() || !Mana.trySpend(player, s.chargeCost(ctx.charge()))) {
						finish(ctx, EndReason.CANCELLED);
						return;
					}
					ctx.fired = true;
					Combat.launched(ctx);
					spell.onRelease(ctx);
					endUnlessKeptAlive(ctx);
				}
				case PRIMED -> finish(ctx, EndReason.CANCELLED); // relâché avant la fin : rien n'a été payé
				case CHANNEL, STEER, SEQUENCE -> {
					spell.onRelease(ctx);
					endUnlessKeptAlive(ctx);
				}
			}
		} catch (RuntimeException e) {
			crash(ctx, "onRelease", e);
		}
	}

	/**
	 * Clic droit pendant un sort déjà lancé. Seuls les sorts à contrôles ({@link SpellContext#useControls()}) le
	 * reçoivent ; retourne true si un sort l'a pris (le clic ne lance alors rien d'autre).
	 */
	public static boolean use(ServerPlayer player) {
		SpellContext ctx = ACTIVE.get(player.getUUID());
		if (ctx == null || ctx.held || !ctx.controls) {
			return ctx != null;
		}
		ctx.using = true;
		try {
			ctx.spell().onUse(ctx);
			if (ctx.ended) {
				finish(ctx, ctx.cancelled ? EndReason.CANCELLED : EndReason.RELEASED);
			}
		} catch (RuntimeException e) {
			crash(ctx, "onUse", e);
		}
		return true;
	}

	/** Touche Q avec le bâton : d'abord le sort à contrôles en cours, sinon un pouvoir actif (SpellControls). */
	public static void ability(ServerPlayer player) {
		SpellContext ctx = ACTIVE.get(player.getUUID());
		if (ctx != null && ctx.controls) {
			try {
				ctx.spell().onAbility(ctx);
				if (ctx.ended) {
					finish(ctx, ctx.cancelled ? EndReason.CANCELLED : EndReason.RELEASED);
				}
			} catch (RuntimeException e) {
				crash(ctx, "onAbility", e);
			}
			return;
		}
		SpellControls.useAbility(player);
	}

	/**
	 * Le sort qui reçoit le clic gauche : celui qu'on tient ou qui a pris les commandes ; sinon un sort à contrôles qui continue
	 * à côté (ex. Mur levé, qu'on peut pousser après avoir lancé autre chose à l'abri).
	 */
	static SpellContext clicked(ServerPlayer player) {
		SpellContext ctx = ACTIVE.get(player.getUUID());
		if (ctx == null || !ctx.held && !ctx.controls) {
			for (SpellContext other : background(player)) {
				if (other.controls) {
					return other;
				}
			}
		}
		return ctx;
	}

	/** Clic gauche pendant un sort. */
	public static void secondary(ServerPlayer player) {
		SpellContext ctx = clicked(player);
		if (ctx == null) {
			return;
		}
		try {
			ctx.spell().onSecondary(ctx);
			if (ctx.ended) {
				finish(ctx, ctx.cancelled ? EndReason.CANCELLED : EndReason.RELEASED);
			}
		} catch (RuntimeException e) {
			crash(ctx, "onSecondary", e);
		}
	}

	/** Clic gauche relâché pendant un sort. */
	public static void secondaryRelease(ServerPlayer player) {
		SpellContext ctx = ACTIVE.get(player.getUUID());
		if (ctx == null) {
			return;
		}
		try {
			ctx.spell().onSecondaryRelease(ctx);
			if (ctx.ended) {
				finish(ctx, ctx.cancelled ? EndReason.CANCELLED : EndReason.RELEASED);
			}
		} catch (RuntimeException e) {
			crash(ctx, "onSecondaryRelease", e);
		}
	}

	/** Pour /arcanum cast : appui, charge pleine instantanée, relâchement. */
	public static boolean castInstant(ServerPlayer player, Spell spell) {
		if (!press(player, spell)) {
			return false;
		}
		SpellContext ctx = ACTIVE.get(player.getUUID());
		if (ctx != null && ctx.spell() == spell) {
			SpellStats s = spell.stats();
			ctx.heldTicks = Math.max(Math.max(s.chargeTicks(), s.minChargeTicks()), s.castTicks());
			if (spell.mode() == CastMode.PRIMED) {
				try {
					firePrimed(ctx);
				} catch (RuntimeException e) {
					crash(ctx, "onRelease", e);
				}
			} else {
				release(player, false);
			}
		}
		return true;
	}

	private static void tick(MinecraftServer server) {
		now++;
		// Copie pour pouvoir terminer des sorts pendant la boucle.
		for (SpellContext ctx : ACTIVE.values().toArray(new SpellContext[0])) {
			try {
				tickOne(ctx);
			} catch (RuntimeException e) {
				crash(ctx, "onTick", e);
			}
		}
		for (List<SpellContext> list : List.copyOf(BACKGROUND.values())) {
			for (SpellContext ctx : List.copyOf(list)) {
				try {
					tickOne(ctx);
				} catch (RuntimeException e) {
					crash(ctx, "onTick", e);
				}
			}
		}
	}

	private static void tickOne(SpellContext ctx) {
		ServerPlayer player = ctx.caster();
		if (!player.isAlive() || player.isRemoved()) {
			finish(ctx, EndReason.DIED);
			return;
		}
		if (player.level() != ctx.level() || player.isSpectator()) {
			finish(ctx, EndReason.CANCELLED);
			return;
		}
		Spell spell = ctx.spell();
		SpellStats s = spell.stats();
		ctx.activeTicks++;
		if (ctx.activeTicks > MAX_LIFETIME_TICKS) {
			Arcanum.LOGGER.warn("Sort {} arrêté après {} ticks (garde-fou)", spell.id(), MAX_LIFETIME_TICKS);
			finish(ctx, EndReason.MAX_TIME);
			return;
		}

		if (ctx.held && ctx.holdCondition != null && !ctx.holdCondition.test(player)) {
			// Autre bâton pris en main : un sort canalisé à combos continue ; sinon il est annulé.
			if (!StaffItem.isStaff(player.getMainHandItem()) || !switchAway(player)) {
				release(player, true);
				return;
			}
		}
		if (ctx.held) {
			boolean loads = spell.mode() == CastMode.CHARGE || spell.mode() == CastMode.PRIMED;
			if (!loads || ctx.activeTicks % 2 == 0 || !SlowHourSpell.drags(player)) { // l'Heure lente adverse : la charge monte deux fois moins vite
				ctx.heldTicks++;
			}
			switch (spell.mode()) {
				case CHANNEL, STEER -> {
					if (s.maxChannelTicks() > 0 && ctx.heldTicks > s.maxChannelTicks()) {
						ctx.held = false;
						spell.onRelease(ctx);
						if (!ctx.keepAlive || ctx.ended) {
							finish(ctx, ctx.cancelled ? EndReason.CANCELLED : EndReason.MAX_TIME);
							return;
						}
					} else if (!Mana.trySpend(player, s.manaPerTick())) {
						finish(ctx, EndReason.NO_MANA);
						return;
					}
				}
				case PRIMED -> {
					if (ctx.heldTicks >= s.castTicks()) {
						firePrimed(ctx);
						if (!ACTIVE.containsKey(player.getUUID())) {
							return;
						}
					}
				}
				default -> {
				}
			}
		}

		ctx.tickCastCircle();
		spell.onTick(ctx);
		if (ctx.ended) {
			finish(ctx, ctx.cancelled ? EndReason.CANCELLED : EndReason.RELEASED);
		}
	}

	private static void firePrimed(SpellContext ctx) {
		if (!Mana.trySpend(ctx.caster(), ctx.spell().stats().manaMin())) {
			finish(ctx, EndReason.NO_MANA);
			return;
		}
		ctx.fired = true;
		Combat.launched(ctx);
		ctx.held = false;
		ctx.spell().onRelease(ctx);
		endUnlessKeptAlive(ctx);
	}

	private static void endUnlessKeptAlive(SpellContext ctx) {
		if (!ctx.keepAlive || ctx.ended) {
			finish(ctx, ctx.cancelled ? EndReason.CANCELLED : EndReason.RELEASED);
		}
	}

	private static boolean leaveBackground(SpellContext ctx) {
		UUID id = ctx.caster().getUUID();
		List<SpellContext> list = BACKGROUND.get(id);
		if (list == null || !list.remove(ctx)) {
			return false;
		}
		if (list.isEmpty()) {
			BACKGROUND.remove(id);
		}
		return true;
	}

	private static void finish(SpellContext ctx, EndReason reason) {
		ServerPlayer player = ctx.caster();
		if (ACTIVE.remove(player.getUUID(), ctx) || leaveBackground(ctx)) {
			int cd = ctx.spell().stats().cooldownTicks();
			if (cooldownsEnabled && cd > 0 && reason != EndReason.CANCELLED) {
				setCooldown(player, ctx.spell().id(), cd);
			}
			if (!ctx.fired && ctx.unused != null) {
				ctx.unused.run();
			}
			if (ctx.fired && !ctx.cancelled) {
				Colosseum.castEnded(player, ctx.spell(), ctx.level(), ctx.spell().canContinue(player));
			}
			try {
				ctx.spell().onEnd(ctx, reason);
			} catch (RuntimeException e) {
				ERRORS.merge(ctx.spell().id(), 1, Integer::sum);
				Arcanum.LOGGER.error("Sort {} : exception dans onEnd ({})", ctx.spell().id(), reason, e);
			}
			ctx.closeFx();
		}
	}

	/** Un sort a lancé une exception : on l'arrête proprement, le serveur continue. */
	private static void crash(SpellContext ctx, String hook, RuntimeException e) {
		ERRORS.merge(ctx.spell().id(), 1, Integer::sum);
		Arcanum.LOGGER.error("Sort {} : exception dans {}, sort arrêté", ctx.spell().id(), hook, e);
		ctx.caster().sendSystemMessage(Component.translatable("message.arcanum.spell_error",
			ctx.spell().displayName()), true);
		finish(ctx, EndReason.CANCELLED);
		// Petite pause de sécurité (même sans recharges) : ne pas inonder le log si le joueur insiste sur un sort cassé.
		setCooldown(ctx.caster(), ctx.spell().id(), 40);
	}
}
