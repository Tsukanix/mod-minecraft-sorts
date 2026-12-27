package com.tsukanix.arcanum.raid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.tsukanix.arcanum.arena.ArenaMap;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.raid.boss.ChampionRaid;
import com.tsukanix.arcanum.raid.boss.CantorRaid;
import com.tsukanix.arcanum.raid.boss.KingRaid;
import com.tsukanix.arcanum.raid.boss.MagmaRaid;
import com.tsukanix.arcanum.raid.boss.RootRaid;
import com.tsukanix.arcanum.raid.boss.SiegeRaid;
import com.tsukanix.arcanum.raid.boss.SkyRaid;
import com.tsukanix.arcanum.raid.boss.ArchivistRaid;
import com.tsukanix.arcanum.raid.boss.GeneralRaid;
import com.tsukanix.arcanum.raid.boss.TitanRaid;
import com.tsukanix.arcanum.raid.boss.WardenRaid;
import com.tsukanix.arcanum.spell.Spell;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Le mode Raid : la liste des raids, ceux en cours, et les règles qui ne valent que pour eux. Il ne partage avec le PVP que les
 * cartes : chaque raid se joue dans sa propre copie du décor, donc une partie PVP peut avoir lieu en même temps.
 */
public final class Raids {
	public static final int MAX_PLAYERS = 8;
	/** Objets posés par une étape (cristal, socle) : retirés avec elle, ou au chargement après un plantage. */
	static final String PROP_TAG = "arcanum.raid_prop";

	private static final Map<String, RaidDef> ALL = new LinkedHashMap<>();
	private static final List<Raid> RUNNING = new ArrayList<>();
	/** Cartes en construction pour un raid. */
	private static final List<ArenaMap> PREPARING = new ArrayList<>();

	private Raids() {
	}

	private static void add(RaidDef def) {
		ALL.put(def.id(), def);
	}

	public static @Nullable RaidDef def(String id) {
		return ALL.get(id);
	}

	/** Noms de tous les raids, dans l'ordre d'ajout. */
	public static List<String> ids() {
		return List.copyOf(ALL.keySet());
	}

	/** Enregistre les onze raids et branche leur suivi. */
	public static void init() {
		RaidReturn.init();
		RaidCreature.init();
		add(ChampionRaid.DEF);
		add(SiegeRaid.DEF);
		add(MagmaRaid.DEF);
		add(RootRaid.DEF);
		add(CantorRaid.DEF);
		add(SkyRaid.DEF);
		add(KingRaid.DEF);
		add(WardenRaid.DEF);
		add(TitanRaid.DEF);
		add(ArchivistRaid.DEF);
		add(GeneralRaid.DEF);
		ServerTickEvents.END_SERVER_TICK.register(Raids::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(Raids::stopAll);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> back(handler.player)));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Raid raid = of(handler.player);
			if (raid != null) {
				raid.leave(handler.player, false);
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(Raids::allowDamage);
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			Raid raid = entity instanceof ServerPlayer p ? of(p) : null;
			if (raid == null) {
				return true;
			}
			raid.fall((ServerPlayer) entity);
			return false;
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.entityTags().contains(PROP_TAG) && RUNNING.stream().noneMatch(r -> r.level() == level)) {
				level.getServer().schedule(level.getServer().wrapRunnable(entity::discard));
			}
		});
	}

	/** Reconnexion : il reprend sa place si le raid dure encore, sinon il rentre chez lui. */
	private static void back(ServerPlayer p) {
		for (Raid raid : RUNNING) {
			if (raid.knows(p) && raid.enter(p)) {
				return;
			}
		}
		if (of(p) == null) {
			RaidReturn.home(p);
		}
	}

	private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer p)) {
			return true;
		}
		Raid raid = of(p);
		if (raid == null) {
			return true;
		}
		Entity from = source.getEntity();
		return !raid.isShielded(p) && !(from instanceof ServerPlayer other && other != p);
	}

	// ------------------------------------------------------------------ questions

	/** Un joueur vient de lancer un sort : son raid le retient. */
	public static void launched(ServerPlayer p, Spell spell) {
		Raid raid = of(p);
		if (raid != null) {
			raid.launched(p, spell);
		}
	}

	/** Ce sort lui a-t-il été emprunté pour l'instant ? */
	public static boolean borrowed(ServerPlayer p, Spell spell) {
		Raid raid = of(p);
		if (raid == null || !raid.borrowed(p, spell)) {
			return false;
		}
		p.sendOverlayMessage(Component.translatable("raid.arcanum.archivist.taken").withStyle(ChatFormatting.RED));
		return true;
	}

	/** Un raid en cours (il n'y en a qu'un hors des tests), ou null. */
	static @Nullable Raid any() {
		return RUNNING.isEmpty() ? null : RUNNING.getFirst();
	}

	/** Le raid où joue ce joueur, ou null. */
	public static @Nullable Raid of(@Nullable Entity e) {
		if (e instanceof ServerPlayer p) {
			for (Raid raid : RUNNING) {
				if (raid.has(p)) {
					return raid;
				}
			}
		}
		return null;
	}

	/** Deux joueurs du même raid : ils ne peuvent pas se blesser. */
	public static boolean together(ServerPlayer a, Entity b) {
		return !RUNNING.isEmpty() && of(a) != null && of(a) == of(b);
	}

	/** À terre dans un raid : il attend un allié. */
	public static boolean isDown(ServerPlayer p) {
		Raid raid = RUNNING.isEmpty() ? null : of(p);
		return raid != null && raid.isDown(p);
	}

	/** Relève un joueur à terre du même raid que {@code by} (Aube première), avec 40 % de sa vie. Faux s'il n'est pas à terre. */
	public static boolean raise(ServerPlayer fallen, ServerPlayer by) {
		Raid raid = RUNNING.isEmpty() ? null : of(by);
		return raid != null && raid == of(fallen) && raid.raise(fallen, by);
	}

	/** Un raid est-il en cours ou en préparation ? */
	public static boolean busy() {
		return !RUNNING.isEmpty() || !PREPARING.isEmpty();
	}

	/** Raids en cours (deux pour une course). */
	public static List<Raid> running() {
		return RUNNING;
	}

	// ------------------------------------------------------------------ lancer, arrêter

	/** Lance un raid avec ces joueurs. Null si c'est parti, sinon la raison (clé de traduction). */
	public static @Nullable String start(MinecraftServer server, RaidOptions options, List<ServerPlayer> players) {
		RaidDef def = ALL.get(options.raid());
		if (def == null) {
			return "command.arcanum.raid.unknown";
		}
		if (busy()) {
			return "command.arcanum.raid.busy";
		}
		List<ServerPlayer> ready = players.stream().filter(p -> p.isAlive() && !p.isSpectator() && !Colosseum.fights(p)).toList();
		boolean race = options.variant() == RaidOptions.Variant.RACE;
		if (ready.isEmpty() || race && ready.size() < 2) {
			return race ? "command.arcanum.raid.race_players" : "command.arcanum.raid.nobody";
		}
		for (int team = 0; team < (race ? 2 : 1); team++) {
			ArenaMap map = ArenaMaps.byId(def.id() + (team == 0 ? "_raid" : "_raid_2"));
			ServerLevel level = map == null ? null : map.level(server);
			if (level == null || map.preparing()) {
				return "command.arcanum.raid.no_dimension";
			}
			List<ServerPlayer> side = new ArrayList<>();
			for (int i = team; i < ready.size(); i += race ? 2 : 1) {
				side.add(ready.get(i));
			}
			PREPARING.add(map);
			map.prepare(level, l -> {
				PREPARING.remove(map);
				RUNNING.add(new Raid(def, options, map, l, side.stream().filter(p -> !p.hasDisconnected() && !Colosseum.fights(p)).limit(MAX_PLAYERS).toList()));
			});
		}
		return null;
	}

	/** Entre dans le raid en cours (le premier qui a de la place). */
	public static boolean join(ServerPlayer p) {
		if (of(p) != null || Colosseum.fights(p)) {
			return false;
		}
		for (Raid raid : RUNNING) {
			if (raid.enter(p)) {
				return true;
			}
		}
		return false;
	}

	/** Fait sortir ce joueur de son raid et le ramène chez lui. Faux s'il n'y était pas. */
	public static boolean leave(ServerPlayer p) {
		Raid raid = of(p);
		return raid != null && raid.leave(p, true);
	}

	/** Arrête tous les raids. Faux s'il n'y en avait pas. */
	public static boolean stop(MinecraftServer server) {
		if (!busy()) {
			return false;
		}
		stopAll(server);
		return true;
	}

	private static void stopAll(MinecraftServer server) {
		for (ArenaMap map : List.copyOf(PREPARING)) {
			map.cancel(server);
		}
		PREPARING.clear();
		for (Raid raid : List.copyOf(RUNNING)) {
			raid.end(Raid.Result.STOPPED);
			raid.finish();
			raid.map().release(server);
		}
		RUNNING.clear();
	}

	private static void tick(MinecraftServer server) {
		for (Raid raid : List.copyOf(RUNNING)) {
			raid.tick();
			if (raid.over()) {
				RUNNING.remove(raid);
				raid.map().release(server);
			}
		}
		RaidRewards.tick(server); // après les retours
	}

	/** Victoire : les récompenses, et la fin de la course pour l'autre équipe. */
	static void won(Raid raid) {
		RaidRewards.give(raid);
		if (raid.options().variant() == RaidOptions.Variant.RACE) {
			for (Raid other : RUNNING) {
				if (other != raid && other.result() == null) {
					other.tell(Component.translatable("message.arcanum.raid.race_lost").withStyle(ChatFormatting.RED));
					other.end(Raid.Result.LOST);
				}
			}
		}
	}
}
