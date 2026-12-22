package com.tsukanix.arcanum.fx;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Musiques de sorts (vague 9). Pistes stéréo en flux (sounds.json, {@code "stream": true}) : le jeu ne les place pas
 * dans l'espace, chaque joueur qui les reçoit les entend en entier, où qu'il aille. Elles passent sur le canal
 * « Juke-box / blocs musicaux » (réglable dans les options du son), et la musique de fond du jeu se tait pour elles.
 *
 * <p>Soleil volé : « Caelum Ruens », piste fournie par Tsukanix (générée par IA, à lui), coupée en deux
 * (tools/audio/soleil_vole_musique.ps1) : la montée pendant qu'on arrache le soleil, la chute à l'impact.
 */
public final class SpellMusic {
	private static final Holder<SoundEvent> PULL = register("music.singularity.pull");
	private static final Holder<SoundEvent> COLLAPSE = register("music.singularity.collapse");

	/** Seule la dernière musique entendue peut lancer son dénouement. */
	public static final class HorizonScore {
		private static final java.util.Map<ServerPlayer, HorizonScore> OWNERS = new java.util.WeakHashMap<>();
		private Set<UUID> audience = Set.of();

		public void start(ServerLevel level, Vec3 center, ServerPlayer caster) {
			if (!com.tsukanix.arcanum.ArcanumConfig.singularityMusic()) return;
			audience = play(level, center, 52, PULL, caster);
			for (ServerPlayer p : level.players()) {
				if (audience.contains(p.getUUID())) OWNERS.put(p, this);
			}
		}

		public void finish(ServerLevel level, boolean completed) {
			for (UUID id : audience) {
				ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
				if (p == null || !OWNERS.remove(p, this)) continue;
				p.connection.send(new ClientboundStopSoundPacket(PULL.value().location(), SoundSource.RECORDS));
				if (completed && p.level() == level && p.isAlive()) {
					p.connection.send(new ClientboundSoundPacket(COLLAPSE, SoundSource.RECORDS,
						p.getX(), p.getY(), p.getZ(), 1F, 1F, level.getRandom().nextLong()));
				}
			}
			audience = Set.of();
		}
	}

	/** Montée : de 0 à 31 s de la piste (31 s, fondu de sortie 0,5 s). */
	public static final Holder<SoundEvent> STOLEN_SUN_RISE = register("music.stolen_sun.rise");
	/** Chute : de 38 s à la fin (24,35 s) ; la reprise forte tombe à 0,15 s, le dernier coup à {@link #FALL_FINAL_HIT_TICKS}. */
	public static final Holder<SoundEvent> STOLEN_SUN_FALL = register("music.stolen_sun.fall");
	/** Le dernier coup de la chute (54,18 s de la piste, soit 16,18 s après son début). */
	public static final int FALL_FINAL_HIT_TICKS = 324;
	/**
	 * Lune volée (vague 13) : « L'Astre de Givre », piste fournie par Tsukanix (générée par IA, à lui), coupée en deux
	 * (tools/audio/lune_volee_musique.ps1). Montée : de 0 à 25,6 s (on arrache la lune, on la jette). Chute : de 25,65 s
	 * à la fin ; l'entrée du final tombe sur l'impact et la musique s'éteint avec le retour du jour.
	 */
	public static final Holder<SoundEvent> STOLEN_MOON_RISE = register("music.stolen_moon.rise");
	public static final Holder<SoundEvent> STOLEN_MOON_FALL = register("music.stolen_moon.fall");

	public static final Holder<SoundEvent> DRILL_RISE = register("music.titan_drill.rise");
	public static final Holder<SoundEvent> DRILL_DRIVE = register("music.titan_drill.drive");
	public static final Holder<SoundEvent> DRILL_END = register("music.titan_drill.end");

	/**
	 * But cosmique (vague 16) : chanson et voix synthétisées par nous (tools/audio/but_cosmique.py). Montée : du relâchement à
	 * l'impact. Hymne : part à l'impact, 150 BPM (un temps = 8 ticks), voir CosmicGoalSpell.
	 */
	public static final Holder<SoundEvent> GOAL_RISE = register("music.cosmic_goal.rise");
	public static final Holder<SoundEvent> GOAL_ANTHEM = register("music.cosmic_goal.anthem");

	/** Un seul lancement musical à la fois par auditeur, même avec deux foreuses simultanées. */
	public static final class DrillScore {
		private static final java.util.Map<ServerPlayer, DrillScore> OWNERS = new java.util.WeakHashMap<>();
		private final Set<UUID> audience = new HashSet<>();
		private Holder<SoundEvent> track;

		public void start(ServerLevel level, ServerPlayer caster, Holder<SoundEvent> first) {
			if (!com.tsukanix.arcanum.ArcanumConfig.titanDrillMusic()) return;
			track = first;
			for (ServerPlayer p : level.players()) {
				if (p != caster && p.distanceToSqr(caster) > 48 * 48) continue;
				p.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
				stopAll(p);
				OWNERS.put(p, this);
				audience.add(p.getUUID());
				send(p);
			}
		}

		private void send(ServerPlayer p) {
			p.connection.send(new ClientboundSoundPacket(track, SoundSource.RECORDS, p.getX(), p.getY(), p.getZ(),
				0.73F, 1.0F, p.level().getRandom().nextLong()));
		}

		public void change(ServerLevel level, Holder<SoundEvent> next) {
			if (track == null) return;
			Holder<SoundEvent> old = track;
			track = next;
			for (UUID id : audience) {
				ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
				if (p == null || OWNERS.get(p) != this) continue;
				p.connection.send(new ClientboundStopSoundPacket(old.value().location(), SoundSource.RECORDS));
				if (p.level() == level && p.isAlive() && next != null) send(p);
				else OWNERS.remove(p);
			}
		}

		public void stop(ServerLevel level) {
			change(level, null);
			audience.clear();
		}
	}

	private SpellMusic() {
	}

	public static void init() {
		// charge la classe : les sons sont enregistrés par les champs statiques
	}

	private static Holder<SoundEvent> register(String path) {
		var id = Arcanum.id(path);
		return Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, ResourceKey.create(Registries.SOUND_EVENT, id),
			SoundEvent.createVariableRangeEvent(id));
	}

	/**
	 * Joue une piste pour chaque joueur à moins de {@code radius} blocs de {@code at} (et pour {@code alsoFor}), après avoir
	 * coupé la musique du jeu et les autres pistes d'Arcanum. Renvoie les joueurs servis, pour {@link #stop} plus tard.
	 */
	public static Set<UUID> play(ServerLevel level, Vec3 at, double radius, Holder<SoundEvent> track, ServerPlayer alsoFor) {
		Set<UUID> heard = new HashSet<>();
		double r2 = radius * radius;
		for (ServerPlayer p : level.players()) {
			if (p != alsoFor && p.distanceToSqr(at) > r2) {
				continue;
			}
			p.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
			stopAll(p);
			p.connection.send(new ClientboundSoundPacket(track, SoundSource.RECORDS, p.getX(), p.getY(), p.getZ(), 1.0F, 1.0F,
				level.getRandom().nextLong()));
			heard.add(p.getUUID());
		}
		return heard;
	}

	/** Arrête une piste chez les joueurs qui l'ont reçue (ceux qui sont encore là). */
	public static void stop(ServerLevel level, Holder<SoundEvent> track, Set<UUID> heard) {
		if (heard == null) {
			return;
		}
		for (UUID id : heard) {
			if (level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p) {
				p.connection.send(new ClientboundStopSoundPacket(track.value().location(), SoundSource.RECORDS));
			}
		}
	}

	private static void stopAll(ServerPlayer p) {
		DrillScore.OWNERS.remove(p);
		for (var cue : java.util.List.of(DRILL_RISE, DRILL_DRIVE, DRILL_END, GOAL_RISE, GOAL_ANTHEM)) {
			p.connection.send(new ClientboundStopSoundPacket(cue.value().location(), SoundSource.RECORDS));
		}
		p.connection.send(new ClientboundStopSoundPacket(STOLEN_SUN_RISE.value().location(), SoundSource.RECORDS));
		p.connection.send(new ClientboundStopSoundPacket(STOLEN_SUN_FALL.value().location(), SoundSource.RECORDS));
		p.connection.send(new ClientboundStopSoundPacket(STOLEN_MOON_RISE.value().location(), SoundSource.RECORDS));
		p.connection.send(new ClientboundStopSoundPacket(STOLEN_MOON_FALL.value().location(), SoundSource.RECORDS));
		HorizonScore.OWNERS.remove(p);
		p.connection.send(new ClientboundStopSoundPacket(PULL.value().location(), SoundSource.RECORDS));
		p.connection.send(new ClientboundStopSoundPacket(COLLAPSE.value().location(), SoundSource.RECORDS));
	}
}
