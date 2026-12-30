package com.tsukanix.arcanum.infusion;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ce que chaque joueur a appris, gardé avec le monde : le souvenir d'un joueur absent peut donc revenir dans le Bassin.
 *
 * @param learned les sorts appris, pour toujours
 * @param bound pour chaque sort de tier 3 ou 4 en service, le numéro du seul objet vivant
 */
public record Memories(Set<Identifier> learned, Map<Identifier, Long> bound) {
	private static final Memories NONE = new Memories(Set.of(), Map.of());
	private static final Codec<Memories> CODEC = RecordCodecBuilder.create(i -> i.group(
		Identifier.CODEC.listOf().<Set<Identifier>>xmap(Set::copyOf, List::copyOf).optionalFieldOf("learned", Set.of()).forGetter(Memories::learned),
		Codec.unboundedMap(Identifier.CODEC, Codec.LONG).optionalFieldOf("bound", Map.of()).forGetter(Memories::bound)).apply(i, Memories::new));
	private static final AttachmentType<Map<UUID, Memories>> DATA = AttachmentRegistry.create(Arcanum.id("memories"),
		b -> b.persistent(Codec.unboundedMap(UUIDUtil.STRING_CODEC, CODEC)));

	static void init() {
	}

	/** La mémoire de ce joueur. */
	public static Memories of(MinecraftServer server, UUID player) {
		return server.overworld().getAttachedOrElse(DATA, Map.of()).getOrDefault(player, NONE);
	}

	private static void save(MinecraftServer server, UUID player, Memories m) {
		Map<UUID, Memories> all = new HashMap<>(server.overworld().getAttachedOrElse(DATA, Map.of()));
		all.put(player, m);
		server.overworld().setAttached(DATA, Map.copyOf(all));
	}

	/** Les sorts appris, du plus simple au plus grand, dans l'ordre du registre. */
	public static List<Spell> spells(ServerPlayer p) {
		Set<Identifier> learned = of(p.level().getServer(), p.getUUID()).learned;
		return SpellRegistry.all().stream().filter(s -> learned.contains(s.id())).sorted(Comparator.comparingInt(SpellTiers::of)).toList();
	}

	/** Donne au bâton des souvenirs (et au client) la liste à jour, sans changer le sort choisi. */
	public static void share(ServerPlayer p) {
		Identifier chosen = p.getAttachedOrCreate(Loadout.MEMORY).selectedId();
		Loadout now = new Loadout(spells(p).stream().map(Spell::id).toList(), 0);
		p.removeAttached(Loadout.MEMORY); // retirer puis remettre : force l'envoi au client
		p.setAttached(Loadout.MEMORY, chosen == null ? now : now.select(chosen));
	}

	/** Apprend un sort. Vrai s'il ne le connaissait pas. */
	public static boolean learn(ServerPlayer p, Spell spell) {
		MinecraftServer server = p.level().getServer();
		Memories m = of(server, p.getUUID());
		if (m.learned.contains(spell.id()) || SpellTiers.of(spell) == 0) {
			return false;
		}
		Set<Identifier> learned = new HashSet<>(m.learned);
		learned.add(spell.id());
		save(server, p.getUUID(), new Memories(Set.copyOf(learned), m.bound));
		share(p);
		p.sendSystemMessage(Component.translatable("message.arcanum.basin.learned", spell.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
		return true;
	}

	/** Le Bassin connaît tous les sorts, ou plus aucun (commande d'essai). Les objets déjà infusés gardent le leur. */
	public static void all(ServerPlayer p, boolean known) {
		MinecraftServer server = p.level().getServer();
		Set<Identifier> learned = known ? SpellRegistry.all().stream().filter(s -> SpellTiers.of(s) > 0).map(Spell::id).collect(Collectors.toUnmodifiableSet()) : Set.of();
		save(server, p.getUUID(), new Memories(learned, of(server, p.getUUID()).bound));
		share(p);
	}

	/** Donne un nouveau numéro à ce souvenir : l'objet qui portait l'ancien s'éteint. */
	static long bind(MinecraftServer server, UUID player, Identifier spell) {
		Memories m = of(server, player);
		long serial = UUID.randomUUID().getMostSignificantBits(); // jamais 0 : un UUID porte sa version
		Map<Identifier, Long> bound = new HashMap<>(m.bound);
		bound.put(spell, serial);
		save(server, player, new Memories(m.learned, Map.copyOf(bound)));
		return serial;
	}

	/** Cet objet porte-t-il encore le souvenir, ou a-t-il été rappelé depuis ? */
	static boolean alive(MinecraftServer server, Infusion i) {
		return Long.valueOf(i.serial()).equals(of(server, i.owner()).bound.get(i.spell()));
	}

	/** L'objet n'existe plus : son grand souvenir revient dans le Bassin de celui qui l'avait infusé. */
	static void lost(MinecraftServer server, Infusion i) {
		if (i.serial() == 0 || !alive(server, i)) {
			return; // tiers 1 et 2 : on les infuse autant qu'on veut
		}
		Memories m = of(server, i.owner());
		Map<Identifier, Long> bound = new HashMap<>(m.bound);
		bound.remove(i.spell());
		save(server, i.owner(), new Memories(m.learned, Map.copyOf(bound)));
		ServerPlayer owner = server.getPlayerList().getPlayer(i.owner());
		Spell spell = SpellRegistry.get(i.spell());
		if (owner != null && spell != null) {
			owner.sendSystemMessage(Component.translatable("message.arcanum.basin.back", spell.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
		}
	}
}
