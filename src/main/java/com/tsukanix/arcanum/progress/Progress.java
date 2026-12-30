package com.tsukanix.arcanum.progress;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ce qu'un joueur a accompli, sauvegardé avec lui.
 *
 * @param raids raids gagnés au moins une fois
 * @param relics reliques déjà reçues, « raid:difficulté »
 */
public record Progress(Set<String> raids, Set<String> relics) {
	private static final Codec<Set<String>> NAMES = Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf);
	private static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
		NAMES.optionalFieldOf("raids", Set.of()).forGetter(Progress::raids),
		NAMES.optionalFieldOf("relics", Set.of()).forGetter(Progress::relics)).apply(i, Progress::new));
	private static final Progress NEW = new Progress(Set.of(), Set.of());

	private static final AttachmentType<Progress> DATA = AttachmentRegistry.create(Arcanum.id("progress"), b -> b.persistent(CODEC).copyOnDeath());

	static void init() {
	}

	/** Progression de ce joueur (vide s'il n'a encore rien fait). */
	public static Progress of(ServerPlayer p) {
		return p.getAttachedOrElse(DATA, NEW);
	}

	/** Note une victoire. Vrai si c'est la première sur ce raid. */
	public static boolean won(ServerPlayer p, String raid) {
		Progress now = of(p);
		if (now.raids.contains(raid)) {
			return false;
		}
		p.setAttached(DATA, new Progress(with(now.raids, raid), now.relics));
		return true;
	}

	/** Note une relique. Vrai si elle n'avait pas encore été reçue à cette difficulté. */
	public static boolean relic(ServerPlayer p, String raid, String difficulty) {
		Progress now = of(p);
		String key = raid + ":" + difficulty;
		if (now.relics.contains(key)) {
			return false;
		}
		p.setAttached(DATA, new Progress(now.raids, with(now.relics, key)));
		return true;
	}

	/** Tous ces raids sont gagnés, dans toutes ces difficultés (commande d'essai). */
	static void all(ServerPlayer p, Collection<String> raids, Collection<String> difficulties) {
		Set<String> relics = new HashSet<>();
		raids.forEach(r -> difficulties.forEach(d -> relics.add(r + ":" + d)));
		p.setAttached(DATA, new Progress(Set.copyOf(raids), Set.copyOf(relics)));
	}

	/** Comme s'il n'avait encore rien fait (commande d'essai). */
	static void clear(ServerPlayer p) {
		p.removeAttached(DATA);
	}

	private static Set<String> with(Set<String> set, String more) {
		Set<String> out = new HashSet<>(set);
		out.add(more);
		return Set.copyOf(out);
	}
}
