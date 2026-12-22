package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.spell.impl.AbyssOrbSpell;
import com.tsukanix.arcanum.spell.impl.AnnihilationSpell;
import com.tsukanix.arcanum.spell.impl.GoldenStreamSpell;
import com.tsukanix.arcanum.spell.impl.SpectralColossusSpell;
import com.tsukanix.arcanum.spell.impl.ThunderDragonSpell;
import com.tsukanix.arcanum.spell.impl.TitanDrillSpell;
import com.tsukanix.arcanum.spell.impl.AmassSpell;
import com.tsukanix.arcanum.spell.impl.BladeDomeSpell;
import com.tsukanix.arcanum.spell.impl.PlungeSpell;
import com.tsukanix.arcanum.spell.impl.RiftSpell;
import com.tsukanix.arcanum.spell.impl.StasisSpell;
import com.tsukanix.arcanum.spell.impl.BloomSpell;
import com.tsukanix.arcanum.spell.impl.CycloneSpell;
import com.tsukanix.arcanum.spell.impl.StarfallSpell;
import com.tsukanix.arcanum.spell.impl.VoidMawSpell;
import com.tsukanix.arcanum.spell.impl.EmberSpell;
import com.tsukanix.arcanum.spell.impl.GustSpell;
import com.tsukanix.arcanum.spell.impl.RimeSpell;
import com.tsukanix.arcanum.spell.impl.SingularitySpell;
import com.tsukanix.arcanum.spell.impl.StolenMoonSpell;
import com.tsukanix.arcanum.spell.impl.WardSpell;
import com.tsukanix.arcanum.spell.impl.StolenSunSpell;
import com.tsukanix.arcanum.spell.impl.TestSpell;
import com.tsukanix.arcanum.spell.impl.ScarletShotSpell;
import com.tsukanix.arcanum.spell.impl.StarSigilsSpell;
import com.tsukanix.arcanum.spell.impl.ThunderLanceSpell;
import com.tsukanix.arcanum.spell.impl.ApogeeSpell;
import com.tsukanix.arcanum.spell.impl.WatchersSpell;

/**
 * Enregistrement des sorts. Chaque équipe ajoute ici une ligne par sort.
 * Un livre est créé automatiquement pour chaque sort enregistré.
 */
public final class Spells {
	// Vague 1 : élémentaires (équipe J, #12)
	public static final Spell EMBER = SpellRegistry.register(new EmberSpell());
	public static final Spell RIME = SpellRegistry.register(new RimeSpell());
	public static final Spell GUST = SpellRegistry.register(new GustSpell());
	public static final Spell BLOOM = SpellRegistry.register(new BloomSpell());

	// Vague 2 : zone et gravité (équipe T, #6)
	public static final Spell STARFALL = SpellRegistry.register(new StarfallSpell());
	public static final Spell VOID_MAW = SpellRegistry.register(new VoidMawSpell());
	public static final Spell CYCLONE = SpellRegistry.register(new CycloneSpell());
	public static final Spell ABYSS_ORB = SpellRegistry.register(new AbyssOrbSpell());

	// Vague 3 (#13) : ajouter ici, chaque équipe dans sa section.
	// Équipe J :
	public static final Spell SCARLET_SHOT = SpellRegistry.register(new ScarletShotSpell());
	public static final Spell STAR_SIGILS = SpellRegistry.register(new StarSigilsSpell());
	public static final Spell THUNDER_LANCE = SpellRegistry.register(new ThunderLanceSpell());
	public static final Spell APOGEE = SpellRegistry.register(new ApogeeSpell());
	public static final Spell WATCHERS = SpellRegistry.register(new WatchersSpell());

	// Équipe T :
	public static final Spell STASIS = SpellRegistry.register(new StasisSpell());
	public static final Spell RIFT = SpellRegistry.register(new RiftSpell());
	public static final Spell BLADE_DOME = SpellRegistry.register(new BladeDomeSpell());
	public static final Spell PLUNGE = SpellRegistry.register(new PlungeSpell());
	public static final Spell AMASS = SpellRegistry.register(new AmassSpell());
	// Vague 7 (#51) : le grand trou noir
	public static final Spell SINGULARITY = SpellRegistry.register(new SingularitySpell());

	// Ultime : idée de Tommy-Jean (équipe J)
	public static final Spell STOLEN_SUN = SpellRegistry.register(new StolenSunSpell());
	public static final Spell ANNIHILATION = SpellRegistry.register(new AnnihilationSpell());
	public static final Spell GOLDEN_STREAM = SpellRegistry.register(new GoldenStreamSpell());
	// Vague 8 (équipe T) : trois attaques inspirées d'animés, nos propres designs
	public static final Spell THUNDER_DRAGON = SpellRegistry.register(new ThunderDragonSpell());
	public static final Spell SPECTRAL_COLOSSUS = SpellRegistry.register(new SpectralColossusSpell());
	public static final Spell TITAN_DRILL = SpellRegistry.register(new TitanDrillSpell());
	// Vague 8b : le pendant du Soleil volé
	public static final Spell STOLEN_MOON = SpellRegistry.register(new StolenMoonSpell());
	// Vague 10 : la bulle de protection
	public static final Spell WARD = SpellRegistry.register(new WardSpell());
	// Vague 14 : Rempart de mana (tier 1, défense qui coûte de la mana en continu)
	public static final Spell MANA_BULWARK = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.ManaBulwarkSpell());
	// Vague 16 : But cosmique (voiture-fusée, ballon, chanteuse)
	public static final Spell COSMIC_GOAL = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.CosmicGoalSpell());

	// Perce-soleil : fusil de précision à rayons (tier 3), idée de Tommy-Jean
	public static final Spell SUNPIERCER = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.SunpiercerSpell());

	// Premier lot des nouveaux sorts (docs/FICHES-SORTS.md) : un par tier
	public static final Spell RUNIC_GRAPPLE = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.RunicGrappleSpell());
	public static final Spell RAISED_RAMPART = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.RaisedRampartSpell());
	public static final Spell TIDAL_BORE = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.TidalBoreSpell());
	public static final Spell TEMPEST_ORGAN = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.TempestOrganSpell());

	// Deuxième lot, tier 1 (docs/FICHES-SORTS.md)
	public static final Spell STEEL_FAN = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.SteelFanSpell());
	public static final Spell WATER_LASH = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.WaterLashSpell());
	public static final Spell WIND_CRESCENT = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.WindCrescentSpell());
	public static final Spell SNARE_RUNE = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.SnareRuneSpell());

	// Troisième lot (docs/FICHES-SORTS.md)
	public static final Spell AFTERIMAGE = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.AfterimageSpell());
	public static final Spell MIRROR_PALM = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.MirrorPalmSpell());
	public static final Spell LIFE_THREAD = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.LifeThreadSpell());
	public static final Spell FROST_MINES = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.FrostMinesSpell());

	// Ultimes des raids (docs/FICHES-SORTS.md, n° 27, 28 et 30)
	public static final Spell STONE_COHORT = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.StoneCohortSpell());
	public static final Spell FIRST_DAWN = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.FirstDawnSpell());
	public static final Spell SKY_WHALE = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.SkyWhaleSpell());

	// Derniers ultimes (docs/FICHES-SORTS.md, n° 24 à 26)
	public static final Spell ZENITH_COLUMN = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.ZenithColumnSpell());
	public static final Spell HORIZON_CUT = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.HorizonCutSpell());
	public static final Spell SEALED_COURT = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.SealedCourtSpell());

	// Quatrième lot, tier 2 (docs/FICHES-SORTS.md, n° 9, 11, 12, 13)
	public static final Spell RUNE_MILL = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.RuneMillSpell());
	public static final Spell INK_DOUBLES = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.InkDoublesSpell());
	public static final Spell CLEAR_RAIN = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.ClearRainSpell());
	public static final Spell TWIN_GATES = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.TwinGatesSpell());

	// Cinquième lot, tier 3 (docs/FICHES-SORTS.md, n° 15 à 21 et 23)
	public static final Spell SILENCE_CHAINS = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.SilenceChainsSpell());
	public static final Spell FALCON_SHELL = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.FalconShellSpell());
	public static final Spell COPPER_SWARM = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.CopperSwarmSpell());
	public static final Spell SLOW_HOUR = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.SlowHourSpell());
	public static final Spell STORM_REGALIA = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.StormRegaliaSpell());
	public static final Spell WIND_ROAD = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.WindRoadSpell());
	public static final Spell OATH_BELL = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.OathBellSpell());
	public static final Spell HEARTWOOD_GROVE = SpellRegistry.register(new com.tsukanix.arcanum.spell.impl.HeartwoodGroveSpell());

	// Sort de debug, en dernier pour ne pas prendre un des 8 emplacements du bâton.
	public static final Spell TEST = SpellRegistry.register(new TestSpell());

	private Spells() {
	}

	/** Force le chargement de la classe (et donc l'enregistrement des sorts). */
	public static void init() {
	}
}
