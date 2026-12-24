package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.combat.Element;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Un sort (API v1, docs/DESIGN-SORTS.md §8).
 *
 * <p>Le moteur ({@link SpellCaster}) vérifie le cooldown et la mana, calcule la charge, paie selon le mode
 * et appelle les méthodes {@code on...}. Le sort ne fait que ses effets. Tout est côté serveur.
 *
 * <p>Pour créer un sort : un fichier dans spell/impl/ qui hérite de Spell, puis une ligne dans {@link Spells}.
 *
 * <p>Compatibilité v0 : un sort qui ne redéfinit que {@link #cast} est un sort {@link CastMode#TAP}.
 */
public abstract class Spell {
	/** Texte qui ajoute « bêta » à un nom (sort ou bâton). */
	public static final String BETA_KEY = "item.arcanum.staff.beta";

	private final Identifier id;

	protected Spell(Identifier id) {
		this.id = id;
	}

	/** Identifiant {@code arcanum:<nom>} : il donne aussi le bâton, les textes et la couleur. */
	public Identifier id() {
		return id;
	}

	/** Façon de lancer le sort : décide de quand il est payé et de quand il finit. */
	public CastMode mode() {
		return CastMode.TAP;
	}

	/** Tous les chiffres du sort (mana, recharge, charge, portée). */
	public SpellStats stats() {
		return SpellStats.NONE;
	}

	/** Clé de traduction du nom du sort : spell.arcanum.&lt;nom&gt; */
	public String translationKey() {
		return "spell." + id.getNamespace() + "." + id.getPath();
	}

	/** Nom affiché au joueur : celui du sort, suivi de « bêta » tant qu'il n'est pas officiel ({@link SpellTiers#beta}). */
	public MutableComponent displayName() {
		MutableComponent name = Component.translatable(translationKey());
		return SpellTiers.beta(this) ? Component.translatable(BETA_KEY, name) : name;
	}

	/** Appui reçu ; cooldown et mana déjà vérifiés. Par défaut, un sort TAP appelle {@link #cast}. */
	public void onPress(SpellContext ctx) {
		if (mode() == CastMode.TAP) {
			cast(ctx.level(), ctx.caster());
		}
	}

	/** Chaque tick tant que le sort est actif. */
	public void onTick(SpellContext ctx) {
	}

	/** Clic gauche pendant le sort (mode SEQUENCE surtout). Branché avec le bâton (#4). */
	public void onSecondary(SpellContext ctx) {
	}

	/** Clic gauche relâché pendant le sort (ex. Faille : fin du trait tracé en glissant). Vide par défaut. */
	public void onSecondaryRelease(SpellContext ctx) {
	}

	/**
	 * Sort « à contrôles » ({@link SpellContext#useControls()}) : clic droit appuyé pendant que le sort dure, après le
	 * lancement (ex. Colosse spectral : garde). Vide par défaut.
	 */
	public void onUse(SpellContext ctx) {
	}

	/** Clic droit relâché après {@link #onUse}. Vide par défaut. */
	public void onUseRelease(SpellContext ctx) {
	}

	/** Sort « à contrôles » : touche Q (jeter) avec le bâton (ex. Colosse spectral : souffle de feu). Vide par défaut. */
	public void onAbility(SpellContext ctx) {
	}

	/** Relâchement (ou fin de préparation pour PRIMED). {@code ctx.charge()} est entre 0 et 1. */
	public void onRelease(SpellContext ctx) {
	}

	/** Terminé sans que rien ne soit payé ni tiré (ex. Perce-soleil relâché sans tir) : le bâton récupère son lancement. */
	public boolean refundsUnused() {
		return false;
	}

	/** Rafale commencée que ce joueur peut encore continuer (ex. Tir écarlate) : au Colisée, la recharge attend sa fin. */
	public boolean canContinue(ServerPlayer caster) {
		return false;
	}

	/**
	 * Combos (demande de Tsukanix) : ce sort continue son effet pendant que son lanceur en lance un autre. Les sorts de
	 * tier 1 par défaut ; un sort canalisé continue tout seul quand on change de sort sans relâcher.
	 */
	public boolean combo() {
		return SpellTiers.of(this) == 1;
	}

	/** Élément du sort pour les réactions (docs/COMBAT.md) ; null = celui de la table {@link com.tsukanix.arcanum.combat.Element}. */
	public Element element() {
		return null;
	}

	/** Peut-on encore couper ce sort par des coups ? Tant qu'il est tenu, sauf pour un ultime que son lanceur guide sans bouger. */
	public boolean exposed(SpellContext ctx) {
		return ctx.isHeld();
	}

	/** Ce coup laisse-t-il la marque de l'élément ? Non pour les premiers traits d'une rafale (Moulin à runes). */
	public boolean marks(SpellContext ctx, LivingEntity target) {
		return true;
	}

	/** Des coups reçus pendant qu'il est tenu peuvent-ils couper ce sort ? Non pour une protection. */
	public boolean interruptible() {
		return true;
	}

	/** Le sort se termine, quelle qu'en soit la raison. Nettoyer ici (entités, effets temporaires). */
	public void onEnd(SpellContext ctx, EndReason reason) {
	}

	/** API v0 : effet immédiat d'un sort TAP. Gardé pour la compatibilité. */
	public void cast(ServerLevel level, ServerPlayer caster) {
	}
}
