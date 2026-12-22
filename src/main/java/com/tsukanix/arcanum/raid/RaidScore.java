package com.tsukanix.arcanum.raid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.fx.SpellMusic;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * La musique d'un raid (tools/audio/raids.py) : une boucle avant le boss, une par phase, une fin. Toutes ont le même tempo, et le
 * changement se fait sur une mesure. La musique d'un ultime passe devant : le raid reprend quand elle a fini.
 */
public final class RaidScore {
	private static final int BARS = 8;
	/** Silence laissé à la musique d'un ultime. */
	private static final int SPELL_TICKS = 20 * 20;

	/** Les pistes d'un raid. {@code beat} : ticks par temps, comme dans la fiche de raids.py. */
	public record Tracks(int beat, Holder<SoundEvent> stages, List<Holder<SoundEvent>> phases, Holder<SoundEvent> end) {
		public static Tracks of(String raid, int beat, int phases) {
			List<Holder<SoundEvent>> all = new ArrayList<>();
			for (int i = 1; i <= phases; i++) {
				all.add(register(raid + ".boss_" + i));
			}
			return new Tracks(beat, register(raid + ".stages"), List.copyOf(all), register(raid + ".end"));
		}

		private static Holder<SoundEvent> register(String path) {
			var id = Arcanum.id("music.raid." + path);
			return Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, ResourceKey.create(Registries.SOUND_EVENT, id), SoundEvent.createVariableRangeEvent(id));
		}
	}

	private static final class Ear {
		@Nullable Holder<SoundEvent> track;
		int since;
	}

	private final Tracks tracks;
	private final Map<UUID, Ear> ears = new HashMap<>();
	private int ticks;

	RaidScore(Tracks tracks) {
		this.tracks = tracks;
	}

	/** Ce que ce joueur entend du raid, null si rien (tests). */
	public @Nullable Holder<SoundEvent> heardBy(ServerPlayer p) {
		Ear ear = ears.get(p.getUUID());
		return ear == null ? null : ear.track;
	}

	/** @param phase phase du boss, ou -1 avant lui */
	void tick(List<ServerPlayer> players, int phase) {
		int bar = tracks.beat * 4;
		Holder<SoundEvent> wanted = phase < 0 ? tracks.stages : tracks.phases.get(Math.min(phase, tracks.phases.size() - 1));
		for (ServerPlayer p : players) {
			Ear ear = ears.computeIfAbsent(p.getUUID(), id -> new Ear());
			if (SpellMusic.busy(p, SPELL_TICKS)) {
				hush(p, ear); // un ultime chante
				continue;
			}
			int age = ticks - ear.since;
			if (ear.track == null ? ticks % bar == 0 : ear.track != wanted && age % bar == 0) {
				hush(p, ear);
				p.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
				send(p, ear, wanted);
			} else if (ear.track == wanted && age >= bar * BARS) {
				send(p, ear, wanted); // la queue du tour d'avant passe dessous
			}
		}
		ticks++;
	}

	private void send(ServerPlayer p, Ear ear, Holder<SoundEvent> track) {
		if (!ArcanumConfig.spellMusic()) {
			return;
		}
		ear.track = track;
		ear.since = ticks;
		p.connection.send(new ClientboundSoundPacket(track, SoundSource.RECORDS, p.getX(), p.getY(), p.getZ(), 0.7F, 1, p.getRandom().nextLong()));
	}

	private void hush(ServerPlayer p, Ear ear) {
		if (ear.track != null) {
			p.connection.send(new ClientboundStopSoundPacket(ear.track.value().location(), SoundSource.RECORDS));
			ear.track = null;
		}
	}

	/** Victoire : la fin remplace la boucle. */
	void finish(List<ServerPlayer> players) {
		for (ServerPlayer p : players) {
			Ear ear = ears.computeIfAbsent(p.getUUID(), id -> new Ear());
			hush(p, ear);
			send(p, ear, tracks.end);
		}
	}

	/** Il s'en va, ou le raid s'arrête. */
	void stop(ServerPlayer p) {
		Ear ear = ears.remove(p.getUUID());
		if (ear != null) {
			hush(p, ear);
		}
	}
}
