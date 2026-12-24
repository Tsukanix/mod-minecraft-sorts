package com.tsukanix.arcanum.fx;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;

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
		private static final Map<ServerPlayer, HorizonScore> OWNERS = new WeakHashMap<>();
		private Set<UUID> audience = Set.of();

		public void start(ServerLevel level, Vec3 center, ServerPlayer caster) {
			if (!ArcanumConfig.singularityMusic()) return;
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
		private static final Map<ServerPlayer, DrillScore> OWNERS = new WeakHashMap<>();
		private final Set<UUID> audience = new HashSet<>();
		private Holder<SoundEvent> track;

		public void start(ServerLevel level, ServerPlayer caster, Holder<SoundEvent> first) {
			if (!ArcanumConfig.titanDrillMusic()) return;
			track = first;
			for (ServerPlayer p : level.players()) {
				if (p != caster && p.distanceToSqr(caster) > 48 * 48) continue;
				p.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
				stopAll(p);
				OWNERS.put(p, this);
				audience.add(p.getUUID());
				heard(p);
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

	/**
	 * Annihilation : composition synthétisée par nous (tools/audio/annihilation.py). Montée : fusion à 1,8 s (tick 36), charge
	 * pleine et silence à 3 s (tick 60). Choc : le tir à 0 s, l'effondrement à 2,05 s (tick 41), puis la retombée.
	 */
	public static final Holder<SoundEvent> ANNIHILATION_RISE = register("music.annihilation.rise");
	public static final Holder<SoundEvent> ANNIHILATION_SHOCK = register("music.annihilation.shock");

	/**
	 * Colosse spectral : marche synthétisée par nous (tools/audio/colosse_spectral.py), 120 BPM (un temps = 10 ticks).
	 * Apparition de {@link #COLOSSUS_RISE_TICKS}, marche de {@link #COLOSSUS_MARCH_TICKS} : ensemble, les 600 ticks du sort.
	 */
	public static final Holder<SoundEvent> COLOSSUS_RISE = register("music.spectral_colossus.rise");
	public static final Holder<SoundEvent> COLOSSUS_MARCH = register("music.spectral_colossus.march");
	public static final Holder<SoundEvent> COLOSSUS_END = register("music.spectral_colossus.end");
	public static final int COLOSSUS_RISE_TICKS = 120;
	public static final int COLOSSUS_MARCH_TICKS = 480;

	/**
	 * Orgue des tempêtes : composition synthétisée par nous (tools/audio/orgue_tempetes.py), 100 BPM (un temps = 12 ticks).
	 * Montée : du lancement au premier éclair (tick 56). Tempête : neuf accords, un par éclair, le dernier au tick 152.
	 */
	public static final Holder<SoundEvent> ORGAN_RISE = register("music.tempest_organ.rise");
	public static final Holder<SoundEvent> ORGAN_STORM = register("music.tempest_organ.storm");

	/** Cohorte de pierre (tools/audio/cohorte_pierre.py) : levée (90 ticks), marche (320 ticks, un cuivre de plus par tour), charge. */
	public static final Holder<SoundEvent> COHORT_RISE = register("music.stone_cohort.rise");
	public static final Holder<SoundEvent> COHORT_MARCH = register("music.stone_cohort.march");
	public static final Holder<SoundEvent> COHORT_CHARGE = register("music.stone_cohort.charge");

	/** Aube première (tools/audio/aube_premiere.py) : prière (80 ticks), thème (200 ticks), retombée. */
	public static final Holder<SoundEvent> DAWN_RISE = register("music.first_dawn.rise");
	public static final Holder<SoundEvent> DAWN_THEME = register("music.first_dawn.theme");
	public static final Holder<SoundEvent> DAWN_END = register("music.first_dawn.end");

	/** Baleine céleste (tools/audio/baleine_celeste.py) : montée (100 ticks), nage (160 ticks), plongeon (choc à 30 ticks). */
	public static final Holder<SoundEvent> WHALE_RISE = register("music.sky_whale.rise");
	public static final Holder<SoundEvent> WHALE_SWIM = register("music.sky_whale.swim");
	public static final Holder<SoundEvent> WHALE_PLUNGE = register("music.sky_whale.plunge");

	/** Colonne du zénith (tools/audio/derniers_ultimes.py) : montée (80 ticks), brasier (160 ticks, une frappe toutes les 20), fin. */
	public static final Holder<SoundEvent> ZENITH_RISE = register("music.zenith_column.rise");
	public static final Holder<SoundEvent> ZENITH_THEME = register("music.zenith_column.theme");
	public static final Holder<SoundEvent> ZENITH_END = register("music.zenith_column.end");

	/** Domaine du verdict (tools/audio/derniers_ultimes.py) : porte (50 ticks), marche (260 ticks ; les lames tombent à la fin), accord. */
	public static final Holder<SoundEvent> COURT_RISE = register("music.sealed_court.rise");
	public static final Holder<SoundEvent> COURT_MARCH = register("music.sealed_court.march");
	public static final Holder<SoundEvent> COURT_END = register("music.sealed_court.end");

	/** Sceaux stellaires (tools/audio/sceaux_stellaires.py) : une note par cercle (toutes les 12 ticks), puis la rafale (70 ticks) et sa retombée. */
	public static final Holder<SoundEvent> SIGILS_RISE = register("music.star_sigils.rise");
	public static final Holder<SoundEvent> SIGILS_BURST = register("music.star_sigils.burst");

	/** Arbre du monde (tools/audio/arbre_du_monde.py) : la graine (60 ticks), puis la pousse et la bénédiction (320 ticks). */
	public static final Holder<SoundEvent> TREE_RISE = register("music.world_tree.rise");
	public static final Holder<SoundEvent> TREE_BLOOM = register("music.world_tree.bloom");

	/**
	 * Musique d'un sort en trois parties, réutilisable : début, boucle (facultative), fin (facultative). Une instance par
	 * lancer, gardée dans l'état du sort :
	 * <ul>
	 * <li>{@link #start} au lancement ;</li>
	 * <li>{@link #tick} à chaque tick du sort s'il y a une boucle ;</li>
	 * <li>{@link #finish} au dénouement : la fin remplace ce qui joue ;</li>
	 * <li>{@link #stop} dans onEnd si le sort est annulé ou si le lanceur meurt : tout se tait, la fin aussi.</li>
	 * </ul>
	 * Un auditeur n'a qu'une musique de sort à la fois : la dernière lancée. L'ancienne ne peut plus rien lui jouer ni couper.
	 */
	public static final class SpellScore {
		/** Par identifiant de joueur : l'objet joueur change à la réapparition. */
		private static final Map<UUID, SpellScore> OWNERS = new HashMap<>();
		/** Pistes de toutes les partitions déjà jouées, pour {@link SpellMusic#stopAll}. */
		private static final Set<Holder<SoundEvent>> TRACKS = new LinkedHashSet<>();

		private final Holder<SoundEvent> start;
		private final int startTicks;
		private final Holder<SoundEvent> loop;
		private final int loopTicks;
		private final Holder<SoundEvent> end;
		private final Set<UUID> audience = new HashSet<>();
		private int ticks;
		/** Le début ou la boucle joue (ni finie, ni arrêtée). */
		private boolean running;

		/**
		 * @param startTicks tick où la boucle prend le relais du début
		 * @param loop       boucle, relancée tous les {@code loopTicks} ; son fichier peut durer un peu plus (queue de réverbération)
		 */
		public SpellScore(Holder<SoundEvent> start, int startTicks, Holder<SoundEvent> loop, int loopTicks, Holder<SoundEvent> end) {
			if (loop != null && loopTicks <= 0) {
				throw new IllegalArgumentException("Boucle sans durée");
			}
			this.start = start;
			this.startTicks = startTicks;
			this.loop = loop;
			this.loopTicks = loopTicks;
			this.end = end;
		}

		/** Sans boucle : un début, puis une fin. */
		public SpellScore(Holder<SoundEvent> start, Holder<SoundEvent> end) {
			this(start, 0, null, 0, end);
		}

		/** Lance le début pour le lanceur et les joueurs à moins de {@code radius} blocs de lui. */
		public void start(ServerLevel level, ServerPlayer caster, double radius) {
			stop(level);
			Set<UUID> heard = play(level, caster.position(), radius, start, caster);
			if (heard.isEmpty()) {
				return; // musiques coupées (réglage spellMusic)
			}
			for (Holder<SoundEvent> track : Arrays.asList(start, loop, end)) {
				if (track != null) TRACKS.add(track);
			}
			audience.addAll(heard);
			for (UUID id : heard) {
				OWNERS.put(id, this);
			}
			ticks = 0;
			running = true;
		}

		/** À chaque tick du sort : lance la boucle, puis la relance à chaque tour. */
		public void tick(ServerLevel level) {
			if (!running) {
				return;
			}
			ticks++;
			if (loop != null && ticks >= startTicks && (ticks - startTicks) % loopTicks == 0) {
				// La piste d'avant n'est pas coupée : sa queue passe sous le nouveau tour.
				send(level, loop, false);
			}
		}

		/** Dénouement : coupe le début et la boucle, joue la fin (s'il y en a une). */
		public void finish(ServerLevel level) {
			if (!running) {
				return;
			}
			running = false;
			send(level, end, true);
		}

		/** Arrêt immédiat chez tous ceux qui écoutent encore cette partition, fin comprise. Sans effet si rien ne joue. */
		public void stop(ServerLevel level) {
			running = false;
			send(level, null, true);
		}

		/** Coupe (si demandé) puis joue {@code next} ; un auditeur parti, mort ou sans piste suivante est libéré. */
		private void send(ServerLevel level, Holder<SoundEvent> next, boolean cut) {
			for (var it = audience.iterator(); it.hasNext();) {
				UUID id = it.next();
				ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
				boolean mine = OWNERS.get(id) == this;
				boolean hears = mine && p != null && next != null && p.level() == level && p.isAlive();
				if (mine && p != null && (cut || !hears)) {
					silence(p, start);
					silence(p, loop);
					silence(p, end);
				}
				if (hears) {
					p.connection.send(new ClientboundSoundPacket(next, SoundSource.RECORDS, p.getX(), p.getY(), p.getZ(), 1F, 1F,
						level.getRandom().nextLong()));
				} else {
					OWNERS.remove(id, this);
					it.remove();
				}
			}
		}

		private static void silence(ServerPlayer p, Holder<SoundEvent> track) {
			if (track != null) {
				p.connection.send(new ClientboundStopSoundPacket(track.value().location(), SoundSource.RECORDS));
			}
		}

		private static void stopAll(ServerPlayer p) {
			OWNERS.remove(p.getUUID());
			TRACKS.forEach(track -> silence(p, track));
		}

		/** Le début ou la boucle joue encore (le dénouement n'a pas eu lieu). */
		public boolean isRunning() {
			return running;
		}

		/** La partition que ce joueur entend (ou a entendue en dernier jusqu'au bout), null si aucune. */
		public static SpellScore heardBy(ServerPlayer p) {
			return OWNERS.get(p.getUUID());
		}
	}

	/** Tick du serveur où ce joueur a reçu sa dernière musique de sort. */
	private static final Map<UUID, Integer> LAST = new HashMap<>();

	private static void heard(ServerPlayer p) {
		LAST.put(p.getUUID(), p.level().getServer().getTickCount());
	}

	/** Un sort chante pour ce joueur depuis moins de {@code ticks} (la musique des raids se tait pendant ce temps). */
	public static boolean busy(ServerPlayer p, int ticks) {
		Integer at = LAST.get(p.getUUID());
		int now = p.level().getServer().getTickCount();
		if (at == null || at > now || now - at >= ticks) { // plus tard que maintenant : un autre monde, dans la même partie
			LAST.remove(p.getUUID());
			return false;
		}
		return true;
	}

	private SpellMusic() {
	}

	/** Enregistre les sons (la classe se charge ici, avant le gel des registres). */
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
	 * coupé la musique du jeu et les autres pistes d'Arcanum. Renvoie les joueurs servis, pour {@link #stop} plus tard
	 * (aucun si le réglage {@code spellMusic} coupe les musiques de sorts).
	 */
	public static Set<UUID> play(ServerLevel level, Vec3 at, double radius, Holder<SoundEvent> track, ServerPlayer alsoFor) {
		Set<UUID> heard = new HashSet<>();
		if (!ArcanumConfig.spellMusic()) {
			return heard;
		}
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
			heard(p);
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
		SpellScore.stopAll(p);
		DrillScore.OWNERS.remove(p);
		for (var cue : List.of(DRILL_RISE, DRILL_DRIVE, DRILL_END, GOAL_RISE, GOAL_ANTHEM)) {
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
