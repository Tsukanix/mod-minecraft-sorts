package com.tsukanix.arcanum.arena;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.BossEvent;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * La dimension du grand Colisée (mode {@code /arcanum pvp}) : construction, ciel et règles du lieu. Aucun monde du joueur
 * n'est touché.
 *
 * <p><b>Ciel</b> : la dimension a sa propre horloge ({@link #CLOCK}), arrêtée le matin. Les sorts du soleil et de la lune
 * passent par {@link #clock} et {@link #time} : ils déplacent l'heure de l'arène, jamais celle du monde de l'hôte.
 */
public final class ArenaLevel {
	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, Arcanum.id("colosseum"));
	public static final ResourceKey<WorldClock> CLOCK = ResourceKey.create(Registries.WORLD_CLOCK, Arcanum.id("colosseum"));
	public static final TicketType TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE, Arcanum.id("colosseum"),
		new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING));
	/** Pendant un raid : les créatures vivent partout sur la carte, même loin des joueurs. */
	public static final TicketType SIMULATION = Registry.register(BuiltInRegistries.TICKET_TYPE, Arcanum.id("raid"),
		new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION));
	static final long DAY = ArenaMap.DAY;
	static final int SUN_RETURN_TICKS = ArenaMap.SUN_RETURN_TICKS;

	private ArenaLevel() {
	}

	public static void init() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Arcanum.id("colosseum"), ColosseumGenerator.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> ArenaMaps.all().forEach(map -> map.tick(server)));
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			for (ArenaMap map : ArenaMaps.all()) {
				if (map.level(server) == null) {
					Arcanum.LOGGER.warn("Carte {} absente de ce monde : elle n'est pas disponible", map.id);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ArenaMaps.all().forEach(ArenaMap::clear);
		});
		// Rien ne traîne dans l'arène : un bâton jeté revient à son joueur, le reste disparaît.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (!ArenaMaps.is(level)) {
				return;
			}
			if (entity instanceof ItemEntity item) {
				boolean staff = item.getItem().getItem() instanceof SpellStaffItem || item.getItem().getItem() instanceof BlankStaffItem;
				if (staff && item.getItem().has(ArenaKit.MATCH_ITEM) && item.getOwner() instanceof ServerPlayer owner) {
					owner.getInventory().add(item.getItem().copy());
				}
				// En raid, chacun a son propre équipement : ce qui est jeté lui revient.
				if (item.getOwner() instanceof ServerPlayer owner && com.tsukanix.arcanum.raid.Raids.of(owner) != null) {
					owner.getInventory().placeItemBackInInventory(item.getItem().copy(), net.minecraft.util.Prediction.SERVER_ONLY);
				}
				level.getServer().schedule(level.getServer().wrapRunnable(item::discard));
			} else if (entity instanceof ExperienceOrb) {
				level.getServer().schedule(level.getServer().wrapRunnable(entity::discard));
			}
		});
	}

	/** Le Colisée. Pour toutes les cartes : {@link ArenaMaps#is}. */
	public static boolean is(@Nullable Level level) {
		return level != null && level.dimension() == KEY;
	}

	// ------------------------------------------------------------------ ciel

	/** Ce monde a-t-il un soleil et une lune que les sorts peuvent prendre ? */
	public static boolean hasSky(Level level) {
		return level.dimension() == Level.OVERWORLD || ArenaMaps.is(level);
	}

	/** L'horloge qui fait tourner le ciel de ce monde. */
	public static Holder<WorldClock> clock(ServerLevel level) {
		ArenaMap map = ArenaMaps.of(level);
		return map != null ? map.clock(level) : level.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
	}

	public static long time(Level level) {
		return ArenaMaps.is(level) ? level.getDefaultClockTime() : level.getOverworldClockTime();
	}

	/** Le Soleil volé vient de tomber : sur une carte, un autre soleil se lèvera. */
	public static void sunFell(ServerLevel level) {
		ArenaMap map = ArenaMaps.of(level);
		if (map != null) {
			map.sunFell(level);
		}
	}

	/** Le ciel est-il déjà pris par un autre joueur (ou le soleil pas encore revenu) ? Sur les cartes seulement. */
	public static boolean skyBusy(ServerPlayer caster, Spell spell) {
		ArenaMap map = ArenaMaps.of(caster.level());
		if (map == null || !takesSky(spell)) {
			return false;
		}
		if (map.sunBack > 0) {
			return true;
		}
		for (ServerPlayer p : caster.level().players()) {
			if (p != caster && takingSky(p)) {
				return true;
			}
		}
		return false;
	}

	/** Ce joueur a-t-il un sort du ciel en cours, en main ou en combo derrière un autre sort ? */
	static boolean takingSky(ServerPlayer p) {
		SpellContext active = SpellCaster.active(p);
		return active != null && takesSky(active.spell()) || SpellCaster.background(p).stream().anyMatch(c -> takesSky(c.spell()));
	}

	/** Un même lanceur ne vole pas le soleil et la lune en même temps : les deux règlent l'heure du monde. */
	public static boolean ownSkyBusy(ServerPlayer caster, Spell spell) {
		return takesSky(spell) && takingSky(caster);
	}

	private static boolean takesSky(Spell spell) {
		String id = spell.id().getPath();
		return id.equals("stolen_sun") || id.equals("stolen_moon");
	}

	/** Message quand le ciel est pris. */
	public static Component skyMessage() {
		return Component.translatable("message.arcanum.pvp.sky_busy").withStyle(ChatFormatting.GOLD);
	}
}
