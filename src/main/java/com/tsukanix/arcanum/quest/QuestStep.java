package com.tsukanix.arcanum.quest;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import com.tsukanix.arcanum.city.Camp;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.ruin.Camps;
import com.tsukanix.arcanum.ruin.Ruins;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/**
 * Les étapes de la quête principale, dans l'ordre (docs/histoire/quetes.md). Une étape n'entre ici que si son lieu existe déjà dans le
 * jeu. On garde en mémoire les noms des étapes, jamais leur rang : en ajouter une au milieu ne casse aucune partie.
 */
public enum QuestStep {
	MAUD(1),
	STAFF(1, QuestStep::holdsStaff),
	ANSELME(1),
	DISTRICT(1, 0, p -> Hautaccord.quarter(p) != null, Hautaccord::exists),
	ACCORD(2),
	BASIN(2),
	INFUSE(2),
	TIBALT(3),
	FIRST_GUARDIAN(3, 1),
	THREE_MORE(3, 4),
	DEAD_TOWER(4, 0, Ruins::climbed, () -> Arrays.stream(Ruin.values()).anyMatch(Ruin::exists)),
	VOICE(5, 7),
	HEADQUARTERS(5, 0, Camps::raided, Camp.SIEGE::exists),
	LAST_THREE(6, 10),
	PAGE(6),
	GENERAL(7, p -> Progress.of(p).raids().contains("battlefield")),
	PLANT(7),

	ORSANE(Line.BRASEANE),
	HEART(Line.BRASEANE, p -> p.getInventory().contains(s -> s.is(WorldOre.FORGE_HEART.gem()))),
	HEARTH(Line.BRASEANE),
	NEST(Line.BRASEANE, p -> false, Ruin.FAUCONNIERS::exists),
	TELL(Line.BRASEANE, p -> false, Ruin.FAUCONNIERS::exists),

	BASILE(Line.LIESSE),
	AMBER(Line.LIESSE, p -> p.getInventory().contains(s -> s.is(WorldOre.FEAST_AMBER.gem()))),
	LAST_ROUND(Line.LIESSE),
	OATH(Line.LIESSE, p -> false, Ruin.LAMES::exists),
	SCORE(Line.LIESSE, p -> false, Ruin.LAMES::exists),

	GERSENDE(Line.MURVAL),
	WATCHSTONE(Line.MURVAL, p -> p.getInventory().contains(s -> s.is(WorldOre.WATCHSTONE.gem()))),
	NICHE(Line.MURVAL),
	ORDER(Line.MURVAL, p -> false, Ruin.MACONS::exists),
	WHISTLE(Line.MURVAL, p -> false, Ruin.MACONS::exists),

	GARANCE(Line.SEVE),
	SAPSTONE(Line.SEVE, p -> p.getInventory().contains(s -> s.is(WorldOre.SAPSTONE.gem()))),
	BRANCH(Line.SEVE),
	WELL(Line.SEVE, p -> false, Ruin.PUISATIERS::exists),
	SEED(Line.SEVE, p -> false, Ruin.PUISATIERS::exists),

	ISAUT(Line.BRISES),
	PLUMESTONE(Line.BRISES, p -> p.getInventory().contains(s -> s.is(WorldOre.PLUMESTONE.gem()))),
	MAIL(Line.BRISES),
	RELAY(Line.BRISES, p -> false, Ruin.CAVALIERS::exists),
	LETTER(Line.BRISES, p -> false, Ruin.CAVALIERS::exists),

	AMBROISE(Line.BLANCVEILLE),
	VIGIL_TEAR(Line.BLANCVEILLE, p -> p.getInventory().contains(s -> s.is(WorldOre.VIGIL_TEAR.gem()))),
	VIGIL(Line.BLANCVEILLE),
	SLOW_TOWN(Line.BLANCVEILLE, p -> false, Ruin.HORLOGERS::exists),
	TOMORROW(Line.BLANCVEILLE, p -> false, Ruin.HORLOGERS::exists),

	FIRMIN(Line.ONDELUNE),
	TIDE_PEARL(Line.ONDELUNE, p -> p.getInventory().contains(s -> s.is(WorldOre.TIDE_PEARL.gem()))),
	HIGH_TIDE(Line.ONDELUNE),
	HARBOUR(Line.ONDELUNE, p -> false, Ruin.ECLUSIERS::exists),
	TABLE(Line.ONDELUNE, p -> false, Ruin.ECLUSIERS::exists),

	ISARDE(Line.MIDI),
	NOON_GLASS(Line.MIDI, p -> p.getInventory().contains(s -> s.is(WorldOre.NOON_GLASS.gem()))),
	HORIZON(Line.MIDI),
	VIGIES(Line.MIDI, p -> false, Ruin.VIGIES::exists),
	WAGON(Line.MIDI, p -> false, Ruin.VIGIES::exists),

	FERREOL(Line.COLOSSIE),
	GIANT_BONE(Line.COLOSSIE, p -> p.getInventory().contains(s -> s.is(WorldOre.GIANT_BONE.gem()))),
	SEESAW(Line.COLOSSIE),
	SLICED_FORT(Line.COLOSSIE, p -> false, Ruin.GEOMETRES::exists),
	HALF_RULER(Line.COLOSSIE, p -> false, Ruin.GEOMETRES::exists),

	COLOMBE(Line.MARGE),
	HARD_INK(Line.MARGE, p -> p.getInventory().contains(s -> s.is(WorldOre.HARD_INK.gem()))),
	FORGOTTEN(Line.MARGE),
	COURT(Line.MARGE, p -> false, Ruin.JUGES::exists),
	ERASER(Line.MARGE, p -> false, Ruin.JUGES::exists),

	URSULE(Line.CENDREVAL),
	CINDER_IRON(Line.CENDREVAL, p -> p.getInventory().contains(s -> s.is(WorldOre.CINDER_IRON.gem()))),
	MORTAR(Line.CENDREVAL),
	OPERA(Line.CENDREVAL, p -> false, Ruin.CHORISTES::exists),
	CHILD_SCORE(Line.CENDREVAL, p -> false, Ruin.CHORISTES::exists),

	ODILON(Line.NOM),
	AMETHYST(Line.NOM, p -> p.getInventory().contains(s -> s.is(net.minecraft.world.item.Items.AMETHYST_SHARD))),
	BY_HEART(Line.NOM),
	WHITE_TOWN(Line.NOM, p -> false, Ruin.PORTEURS::exists),
	SMOKED_GLASSES(Line.NOM, p -> false, Ruin.PORTEURS::exists);

	/** Une suite d'étapes. Les quartiers ont la leur, à côté de la quête principale ; elle s'ouvre quand on entre dans le quartier. */
	public enum Line {
		MAIN, BRASEANE, LIESSE, MURVAL, SEVE, BRISES, BLANCVEILLE, ONDELUNE, MIDI, COLOSSIE, MARGE, CENDREVAL, NOM;

		/** Nom du quartier (tools/hautaccord) et de la clé de langue. */
		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** Dernier chapitre de l'histoire. */
	public static final int CHAPTERS = 7;

	private final int chapter;
	private final int guardians;
	private final Predicate<ServerPlayer> met;
	/** Son lieu existe-t-il dans cette partie ? Une étape sans lieu se saute sans bruit. */
	private final BooleanSupplier here;
	private final Line line;

	/** Une étape que seul un événement valide : parler, lire. */
	QuestStep(int chapter) {
		this(chapter, 0, p -> false);
	}

	/** Une étape que l'état du joueur valide : elle est franchie toute seule s'il l'a déjà faite. */
	QuestStep(int chapter, Predicate<ServerPlayer> met) {
		this(chapter, 0, met);
	}

	/** Une étape qui demande ce nombre de gardiens apaisés en tout. */
	QuestStep(int chapter, int guardians) {
		this(chapter, guardians, p -> Progress.of(p).raids().size() >= guardians);
	}

	QuestStep(int chapter, int guardians, Predicate<ServerPlayer> met) {
		this(chapter, guardians, met, () -> true);
	}

	QuestStep(int chapter, int guardians, Predicate<ServerPlayer> met, BooleanSupplier here) {
		this.chapter = chapter;
		this.guardians = guardians;
		this.met = met;
		this.here = here;
		line = Line.MAIN;
	}

	/** Une étape de quartier, que seul un événement valide. */
	QuestStep(Line line) {
		this(line, p -> false);
	}

	/** Une étape de quartier, que l'état du joueur valide. */
	QuestStep(Line line, Predicate<ServerPlayer> met) {
		this(line, met, Hautaccord::exists);
	}

	/** Une étape de quartier dont le lieu n'est pas dans tous les mondes. */
	QuestStep(Line line, Predicate<ServerPlayer> met, BooleanSupplier here) {
		chapter = 0;
		guardians = 0;
		this.met = met;
		this.here = here;
		this.line = line;
	}

	/** La suite dont elle fait partie. */
	public Line line() {
		return line;
	}

	/** Le minerai que cette épreuve demande : l'étape d'avant, celle qui dit où le trouver. Null pour les autres étapes. */
	public @Nullable QuestStep ore() {
		return switch (this) {
			case HEARTH, LAST_ROUND, NICHE, BRANCH, MAIL, VIGIL, HIGH_TIDE, HORIZON, SEESAW, FORGOTTEN, MORTAR, BY_HEART -> values()[ordinal() - 1];
			default -> null;
		};
	}

	/** Peut-on la vivre dans cette partie ? */
	public boolean here() {
		return here.getAsBoolean();
	}

	/** Le chapitre de cette étape, de 1 à {@link #CHAPTERS} ; 0 pour un quartier. */
	public int chapter() {
		return chapter;
	}

	/** Gardiens à apaiser en tout, ou 0 si l'étape n'en demande pas. */
	public int guardians() {
		return guardians;
	}

	/** Nom gardé dans la sauvegarde et dans les clés de langue. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	boolean met(ServerPlayer p) {
		return met.test(p);
	}

	/** Le but, en quelques mots. */
	public Component title() {
		return Component.translatable("quest.arcanum." + id());
	}

	/** Où aller et quoi faire, en une ou deux phrases. */
	public Component text() {
		return Component.translatable("quest.arcanum." + id() + ".desc");
	}

	private static boolean holdsStaff(ServerPlayer p) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.getItem() instanceof SpellStaffItem || s.is(ModItems.STAFF) || s.is(ModItems.MEMORY_STAFF)) {
				return true;
			}
		}
		return false;
	}
}
