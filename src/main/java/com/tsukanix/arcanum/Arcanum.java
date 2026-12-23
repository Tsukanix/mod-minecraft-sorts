package com.tsukanix.arcanum;

import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.network.ArcanumNetwork;
import com.tsukanix.arcanum.spell.EntityHold;
import com.tsukanix.arcanum.spell.SpellBudget;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.Spells;

import net.fabricmc.api.ModInitializer;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Arcanum implements ModInitializer {
	public static final String MOD_ID = "arcanum";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.

		ArcanumConfig.load(); // config/arcanum.properties (vague 8)
		com.tsukanix.arcanum.effect.ArcanumEffects.init(); // vague 8b
		Mana.init();
		// Déclarés avant toute connexion : un client n'accepte du serveur que ce qu'il connaissait en se connectant.
		com.tsukanix.arcanum.spell.Loadout.init();
		Spells.init();
		SpellBudget.init();
		EntityHold.init();
		com.tsukanix.arcanum.fx.Fx.init();
		com.tsukanix.arcanum.fx.SpellMusic.init(); // vague 9
		com.tsukanix.arcanum.world.RaidSites.init(); // grand chantier : lieux des raids
		com.tsukanix.arcanum.spell.Wards.init(); // vague 10 : Égide
		com.tsukanix.arcanum.particle.ArcanumParticles.init();
		ModItems.init();
		StarterBooks.init();
		SpellCaster.init();
		com.tsukanix.arcanum.spell.SpellControls.init(); // vague 8b
		com.tsukanix.arcanum.spell.BulkEdits.init(); // vague 8b
		com.tsukanix.arcanum.spell.TempBlocks.init(); // nouveaux sorts : blocs provisoires, toujours remis
		com.tsukanix.arcanum.spell.Ramparts.init(); // Mur levé : coups reçus
		com.tsukanix.arcanum.spell.impl.SnareRuneSpell.init(); // Rune-piège : les runes vivent après le lancement
		com.tsukanix.arcanum.spell.impl.FrostMinesSpell.init(); // Mines de givre : elles vivent après le lancement
		com.tsukanix.arcanum.spell.impl.MirrorPalmSpell.init(); // Paume-miroir : corps-à-corps reçus
		com.tsukanix.arcanum.summon.Summon.init(); // soldats de pierre, baleine céleste
		com.tsukanix.arcanum.spell.impl.StoneCohortSpell.init(); // Cohorte de pierre : Q ordonne la charge
		com.tsukanix.arcanum.spell.impl.SealedCourtSpell.init(); // Domaine du verdict : coups portés par les créatures
		com.tsukanix.arcanum.spell.FallGuard.init(); // nouveaux sorts : pas de dégâts de chute après un élan
		com.tsukanix.arcanum.spell.impl.StolenMoonSpell.init(); // vague 8b : touche Q du Pas lunaire
		com.tsukanix.arcanum.spell.impl.StolenSunSpell.init(); // décembre 2026 : champignon du Soleil volé
		com.tsukanix.arcanum.spell.Wasteland.init(); // décembre 2026 : terre brûlée du Soleil volé
		com.tsukanix.arcanum.combat.Combat.init(); // grand chantier : mécaniques de combat
		ArcanumCommands.init();
		ArcanumNetwork.init();
		com.tsukanix.arcanum.gear.ArchmageArmor.init(); // vague 13 : saut et esquive
		com.tsukanix.arcanum.gear.MageArmor.init();
		com.tsukanix.arcanum.progress.Adventure.init(); // grand chantier : progression
		com.tsukanix.arcanum.raid.Raids.init(); // grand chantier : mode Raid
		com.tsukanix.arcanum.arena.Colosseum.init(); // vague 13 : bâtons vierges, parties
		com.tsukanix.arcanum.world.Sanctuary.init(); // vague 13 : sanctuaires de sorts
		com.tsukanix.arcanum.world.SoftSave.init(); // sauvegarde automatique sans à-coup à plusieurs
		com.tsukanix.arcanum.world.MedievalRealm.init(); // monde « Royaume médiéval » (pack de données optionnel)

		LOGGER.info("Arcanum chargé : {} sort(s) enregistré(s).", SpellRegistry.all().size());
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
