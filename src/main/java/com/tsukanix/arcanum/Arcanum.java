package com.tsukanix.arcanum;

import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.block.WorldTreeBlocks;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.creature.CreatureSpawns;
import com.tsukanix.arcanum.creature.Heirs;
import com.tsukanix.arcanum.effect.ArcanumEffects;
import com.tsukanix.arcanum.fx.Fx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.gear.MageArmor;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.job.Jobs;
import com.tsukanix.arcanum.lantern.Lanterns;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.map.Maps;
import com.tsukanix.arcanum.network.ArcanumNetwork;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.BulkEdits;
import com.tsukanix.arcanum.spell.EntityHold;
import com.tsukanix.arcanum.spell.FallGuard;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.SpellBudget;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellControls;
import com.tsukanix.arcanum.ruin.Camps;
import com.tsukanix.arcanum.ruin.Ruins;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.Spells;
import com.tsukanix.arcanum.spell.TempBlocks;
import com.tsukanix.arcanum.spell.Wards;
import com.tsukanix.arcanum.spell.Wasteland;
import com.tsukanix.arcanum.spell.WorldTree;
import com.tsukanix.arcanum.spell.impl.FrostMinesSpell;
import com.tsukanix.arcanum.spell.impl.MirrorPalmSpell;
import com.tsukanix.arcanum.spell.impl.SealedCourtSpell;
import com.tsukanix.arcanum.spell.impl.SnareRuneSpell;
import com.tsukanix.arcanum.spell.impl.StolenMoonSpell;
import com.tsukanix.arcanum.spell.impl.StolenSunSpell;
import com.tsukanix.arcanum.spell.impl.StoneCohortSpell;
import com.tsukanix.arcanum.summon.Summon;
import com.tsukanix.arcanum.weapon.Arms;
import com.tsukanix.arcanum.world.MedievalRealm;
import com.tsukanix.arcanum.world.RaidSites;
import com.tsukanix.arcanum.world.Sanctuary;
import com.tsukanix.arcanum.world.SoftSave;
import com.tsukanix.arcanum.world.TestMap;

import net.fabricmc.api.ModInitializer;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entrée du mod, des deux côtés (client et serveur). Tout est enregistré ici, une seule fois, avant le gel des registres.
 *
 * <p><b>L'ordre compte</b> : les réglages d'abord, puis la mana et les sorts équipés (données suivies par le client), les sorts,
 * et enfin les objets, car il y a un bâton par sort enregistré. Un nouveau système s'ajoute par une ligne {@code X.init()} à la
 * fin de son groupe. Schéma : docs/guide/02-demarrage-et-reglages.md.
 */
public class Arcanum implements ModInitializer {
	/** Identifiant du mod : espace de noms de tout ce qu'il enregistre. */
	public static final String MOD_ID = "arcanum";

	/** Journal du mod (console et {@code logs/latest.log}). */
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// Les ressources (textures, données) ne sont pas encore chargées à ce moment : on ne fait qu'enregistrer.
		ArcanumConfig.load(); // config/arcanum.properties (vague 8)
		ArcanumEffects.init(); // vague 8b
		Mana.init();
		// Déclarés avant toute connexion : un client n'accepte du serveur que ce qu'il connaissait en se connectant.
		Loadout.init();
		Spells.init();
		SpellBudget.init();
		EntityHold.init();
		Fx.init();
		SpellMusic.init(); // vague 9
		RaidSites.init(); // grand chantier : lieux des raids
		Wards.init(); // vague 10 : Égide
		WorldTreeBlocks.init();
		WorldTree.init(); // arbre du monde : les arbres plantés restent avec le monde
		ArcanumParticles.init();
		ModItems.init();
		StarterBooks.init();
		SpellCaster.init();
		SpellControls.init(); // vague 8b
		BulkEdits.init(); // vague 8b
		TempBlocks.init(); // nouveaux sorts : blocs provisoires, toujours remis
		Ramparts.init(); // Mur levé : coups reçus
		SnareRuneSpell.init(); // Rune-piège : les runes vivent après le lancement
		FrostMinesSpell.init(); // Mines de givre : elles vivent après le lancement
		MirrorPalmSpell.init(); // Paume-miroir : corps-à-corps reçus
		Summon.init(); // soldats de pierre, baleine céleste
		StoneCohortSpell.init(); // Cohorte de pierre : Q ordonne la charge
		SealedCourtSpell.init(); // Domaine du verdict : coups portés par les créatures
		FallGuard.init(); // nouveaux sorts : pas de dégâts de chute après un élan
		StolenMoonSpell.init(); // vague 8b : touche Q du Pas lunaire
		StolenSunSpell.init(); // décembre 2026 : champignon du Soleil volé
		Wasteland.init(); // décembre 2026 : terre brûlée du Soleil volé
		Combat.init(); // grand chantier : mécaniques de combat
		ArcanumCommands.init();
		ArcanumNetwork.init();
		ArchmageArmor.init(); // vague 13 : saut et esquive
		MageArmor.init();
		Hautaccord.init(); // la ville de l'histoire, dans les mondes neufs
		Adventure.init(); // grand chantier : progression
		Skills.init(); // 1.0 : arbres de compétences, niveau global et mana
		Arms.init(); // 1.0 : suites, attaques spéciales et sortilèges d'arme
		Jobs.init(); // 1.0 : métiers des outils
		Maps.init(); // 1.0 : carte, repères et quêtes suivies
		Lanterns.init(); // lanternes portées et leurs bienfaits
		com.tsukanix.arcanum.bar.SecondBar.init(); // deuxième barre d'objets
		CreatureSpawns.init(); // monstres des mondes, et la crue
		Heirs.init(); // les gens de la secte
		Ruins.init(); // ruines des factions
		Camps.init(); // camps des Héritiers
		Raids.init(); // grand chantier : mode Raid
		Colosseum.init(); // vague 13 : bâtons vierges, parties
		Sanctuary.init(); // vague 13 : sanctuaires de sorts
		SoftSave.init(); // sauvegarde automatique sans à-coup à plusieurs
		MedievalRealm.init(); // monde « Royaume médiéval » (pack de données optionnel)
		TestMap.init(); // type de monde « map de test » : tout près de l'arrivée

		LOGGER.info("Arcanum chargé : {} sort(s) enregistré(s).", SpellRegistry.all().size());
	}

	/** Identifiant {@code arcanum:<path>} : à utiliser pour tout ce que le mod enregistre. */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
