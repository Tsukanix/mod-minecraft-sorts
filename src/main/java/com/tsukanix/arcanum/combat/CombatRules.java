package com.tsukanix.arcanum.combat;

import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.Raids;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Les chiffres du combat (docs/COMBAT.md), un jeu par mode : {@link #WORLD} (monde), {@link #PVP} (parties entre joueurs),
 * {@link #RAID} (contre les boss). Changer un nombre d'un mode ne change jamais l'autre. Durées en ticks (20 = 1 s).
 *
 * @param parryTicks fenêtre de la parade, à partir de l'appui
 * @param parryCooldown attente après une parade ratée (réussie : aucune)
 * @param parryUltimate part des dégâts d'un tier 4 qui passe malgré la parade
 * @param reflect part des dégâts parés renvoyée à l'attaquant
 * @param reflectMax plafond de ce renvoi, en part de la vie maximale de l'attaquant
 * @param guardTaken part des dégâts qui passe à travers la garde
 * @param guardMeter dégâts absorbés avant que la garde se brise, en part de la vie maximale
 * @param guardBroken temps sans défense après une garde brisée
 * @param dodgeTicks durée de l'invulnérabilité de l'esquive
 * @param dodgeCooldown attente entre deux esquives
 * @param immunityTicks protection contre les contrôles, après un contrôle
 * @param interruptBase part de la vie à enlever pour interrompre un sort de tier 1 ; chaque tier au-dessus en demande moitié plus
 * @param staggerTicks temps sans sort après une interruption
 * @param openingTicks ouverture laissée par un sort de tier 4 : ni parade, ni esquive
 * @param openingBonus dégâts reçus en plus pendant l'ouverture
 * @param freeCasts sorts différents d'une même suite avant que les dégâts baissent
 * @param decay baisse par sort en plus (négative en raid : l'équipe est récompensée)
 * @param minScale dégâts les plus bas d'une suite
 * @param maxScale dégâts les plus hauts d'une suite
 * @param reaction dégâts en plus d'une réaction entre deux éléments
 */
public record CombatRules(
	int parryTicks, int parryCooldown, float parryUltimate, float reflect, float reflectMax,
	float guardTaken, float guardMeter, int guardBroken,
	int dodgeTicks, int dodgeCooldown,
	int immunityTicks, float interruptBase, int staggerTicks,
	int openingTicks, float openingBonus,
	int freeCasts, float decay, float minScale, float maxScale, float reaction) {

	public static final CombatRules WORLD = new CombatRules(
		8, 40, 0.4F, 0.3F, 0.25F,
		0.5F, 0.6F, 60,
		8, 30,
		60, 0.30F, 15,
		20, 0.10F,
		6, 0.05F, 0.7F, 1F, 0.25F);

	public static final CombatRules PVP = new CombatRules(
		6, 60, 0.5F, 0.3F, 0.10F,
		0.5F, 0.4F, 80,
		7, 40,
		80, 0.12F, 15,
		25, 0.15F,
		3, 0.12F, 0.5F, 1F, 0.20F);

	public static final CombatRules RAID = new CombatRules(
		8, 40, 0.4F, 0.3F, 0.02F,
		0.4F, 0.7F, 60,
		9, 30,
		60, 0.25F, 15,
		20, 0.10F,
		2, -0.05F, 1F, 1.3F, 0.30F);

	/** Une suite de coups s'arrête après ce temps sans nouveau coup. */
	public static final int CHAIN_TICKS = 60;
	/** Latence rattrapée au plus : une parade ou une esquive arrivée juste après le coup compte encore. */
	public static final int MAX_LATENCY_TICKS = 3;

	/** Marque d'une créature de raid (posée par le mode Raid) : elle se bat avec les règles {@link #RAID}. */
	public static final String RAID_TAG = "arcanum.raid";
	/** Marque d'un mannequin qui se bat comme un joueur du Colisée : règles {@link #PVP}, dégâts d'ArenaDamage. */
	public static final String PVP_TAG = "arcanum.pvp_dummy";

	/** Les règles qui s'appliquent à cette créature. */
	public static CombatRules of(LivingEntity e) {
		if (e instanceof Player p && Colosseum.fights(p) || pvpDummy(e)) {
			return PVP;
		}
		return raids(e) || Raids.of(e) != null ? RAID : WORLD;
	}

	/** Mannequin d'entraînement qui suit les règles du PVP ? */
	public static boolean pvpDummy(LivingEntity e) {
		return e.entityTags().contains(PVP_TAG);
	}

	/** Un boss de raid : trop lourd pour être retenu ou déplacé. */
	public static boolean boss(LivingEntity e) {
		return e instanceof RaidCreature c && c.boss();
	}

	static boolean raids(LivingEntity e) {
		return e.entityTags().contains(RAID_TAG);
	}

	/** Part de la vie à enlever pour interrompre un sort de ce tier. */
	public float interruptAt(int tier) {
		return interruptBase * (1 + 0.5F * Math.max(0, tier - 1));
	}

	/** Multiplicateur du n-ième sort différent d'une suite (à partir de 1). */
	public float chainScale(int cast) {
		return Math.clamp(1 - decay * Math.max(0, cast - freeCasts), minScale, maxScale);
	}
}
