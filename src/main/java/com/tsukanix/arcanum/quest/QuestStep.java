package com.tsukanix.arcanum.quest;

import java.util.Locale;
import java.util.function.Predicate;

import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.progress.Progress;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Les étapes de la quête principale, dans l'ordre (docs/histoire/quetes.md). Une étape n'entre ici que si son lieu existe déjà dans le
 * jeu. On garde en mémoire les noms des étapes, jamais leur rang : en ajouter une au milieu ne casse aucune partie.
 */
public enum QuestStep {
	MAUD(1),
	STAFF(1, QuestStep::holdsStaff),
	ANSELME(1),
	ACCORD(2),
	TIBALT(3),
	FIRST_GUARDIAN(3, 1),
	THREE_MORE(3, 4),
	VOICE(5, 7),
	LAST_THREE(6, 10),
	PAGE(6),
	GENERAL(7, p -> Progress.of(p).raids().contains("battlefield"));

	/** Dernier chapitre de l'histoire. */
	public static final int CHAPTERS = 7;

	private final int chapter;
	private final int guardians;
	private final Predicate<ServerPlayer> met;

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
		this.chapter = chapter;
		this.guardians = guardians;
		this.met = met;
	}

	/** Le chapitre de cette étape, de 1 à {@link #CHAPTERS}. */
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
			if (s.getItem() instanceof SpellStaffItem || s.is(ModItems.STAFF)) {
				return true;
			}
		}
		return false;
	}
}
