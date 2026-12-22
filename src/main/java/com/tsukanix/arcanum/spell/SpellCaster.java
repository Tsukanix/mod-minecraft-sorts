package com.tsukanix.arcanum.spell;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.network.CooldownPayload;
import com.tsukanix.arcanum.mana.Mana;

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
 * Un seul sort actif par joueur. Gère : cooldown, mana, charge, paiement selon le mode, fin du sort.
 *
 * <p>Entrées : {@link #press}, {@link #release}, {@link #secondary} (paquets du bâton, livres, /arcanum cast).
 *
 * <p>Robustesse (#35) : une exception dans un sort arrête ce sort (log + message), jamais le serveur.
 * Un sort est aussi arrêté si le lanceur meurt, change de dimension, ou s'il dure plus de {@link #MAX_LIFETIME_TICKS}.
 */
public final class SpellCaster {
	/** Durée de vie maximale d'un sort, toutes phases confondues (garde-fou contre un sort qui ne finit jamais). */
	public static final int MAX_LIFETIME_TICKS = 20 * 60 * 5;

	private static final Map<UUID, SpellContext> ACTIVE = new HashMap<>();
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

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SpellCaster::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SpellContext ctx = ACTIVE.get(handler.player.getUUID());
			if (ctx != null) {
				finish(ctx, EndReason.CANCELLED);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ACTIVE.clear();
			COOLDOWNS.clear();
		});
	}

	public static boolean isActive(ServerPlayer player) {
		return ACTIVE.containsKey(player.getUUID());
	}

	public static SpellContext active(ServerPlayer player) {
		return ACTIVE.get(player.getUUID());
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

	public static boolean cooldownsEnabled() {
		return cooldownsEnabled;
	}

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
		if (!player.isAlive() || player.isSpectator() || isActive(player) || cooldownLeft(player, spell) > 0
				|| com.tsukanix.arcanum.arena.Colosseum.forbids(player, spell)) {
			return false;
		}
		SpellStats s = spell.stats();
		CastMode mode = spell.mode();

		// Paiement à l'appui : TAP, et ouverture de CHANNEL / STEER. Les autres vérifient seulement.
		boolean payNow = mode == CastMode.TAP || mode == CastMode.CHANNEL || mode == CastMode.STEER;
		if (payNow ? !Mana.trySpend(player, s.manaMin()) : !Mana.has(player, s.manaMin())) {
			player.sendSystemMessage(Component.translatable("message.arcanum.no_mana"), true);
			return false;
		}

		SpellContext ctx = new SpellContext(spell, player);
		ctx.fired = payNow;
		ctx.arenaCast = com.tsukanix.arcanum.arena.Colosseum.castStarted(player, spell);
		ctx.holdCondition = holdCondition;
		ACTIVE.put(player.getUUID(), ctx);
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

	/** Clic gauche pendant un sort. */
	public static void secondary(ServerPlayer player) {
		SpellContext ctx = ACTIVE.get(player.getUUID());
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
			release(player, true);
			return;
		}
		if (ctx.held) {
			ctx.heldTicks++;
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
		ctx.held = false;
		ctx.spell().onRelease(ctx);
		endUnlessKeptAlive(ctx);
	}

	private static void endUnlessKeptAlive(SpellContext ctx) {
		if (!ctx.keepAlive || ctx.ended) {
			finish(ctx, ctx.cancelled ? EndReason.CANCELLED : EndReason.RELEASED);
		}
	}

	private static void finish(SpellContext ctx, EndReason reason) {
		ServerPlayer player = ctx.caster();
		if (ACTIVE.remove(player.getUUID(), ctx)) {
			int cd = ctx.spell().stats().cooldownTicks();
			if (cooldownsEnabled && cd > 0 && reason != EndReason.CANCELLED) {
				setCooldown(player, ctx.spell().id(), cd);
			}
			if (!ctx.fired && ctx.unused != null) {
				ctx.unused.run();
			}
			if (ctx.fired && !ctx.cancelled) {
				com.tsukanix.arcanum.arena.Colosseum.castEnded(player, ctx.spell(), ctx.level(), ctx.spell().canContinue(player));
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
			Component.translatable(ctx.spell().translationKey())), true);
		finish(ctx, EndReason.CANCELLED);
		// Petite pause de sécurité (même sans recharges) : ne pas inonder le log si le joueur insiste sur un sort cassé.
		setCooldown(ctx.caster(), ctx.spell().id(), 40);
	}
}
