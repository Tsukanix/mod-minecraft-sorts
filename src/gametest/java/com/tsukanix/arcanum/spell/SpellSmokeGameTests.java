package com.tsukanix.arcanum.spell;

import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.Fx;
import com.tsukanix.arcanum.spell.impl.StolenMoonSpell;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tests « fumée » : chaque sort est lancé par un joueur de test, maintenu, clic gauche deux fois, relâché,
 * puis on attend qu'il se termine. Le test échoue si le sort lance une exception ou ne se termine jamais.
 *
 * <p><b>Nouveau sort = une ligne ici</b> (méthode + nom dans {@link #COVERED}), sinon {@link #everySpellIsCovered} échoue.
 */
public class SpellSmokeGameTests {
	/** Sorts qui ont un test fumée ci-dessous (chemin de l'identifiant, espace de noms « arcanum »). */
	static final Set<String> COVERED = Set.of(
		"test",
		// Vague 1 (équipe J)
		"ember", "rime", "gust", "bloom",
		// Vague 2 (équipe T)
		"starfall", "void_maw", "singularity", "cyclone", "abyss_orb",
		// Vague 3 (équipe T)
		"stasis", "rift", "blade_dome", "plunge", "amass",
		// Vague 3 (équipe J)
		"scarlet_shot", "star_sigils", "thunder_lance", "apogee", "watchers",
		// Ultime (équipe J)
		"stolen_sun",
		// Idées de Tommy-Jean (équipe J)
		"annihilation", "golden_stream",
		// Vague 8 (équipe T)
		"thunder_dragon", "spectral_colossus", "titan_drill", "stolen_moon",
		// Vague 10 (équipe T)
		"ward",
		// Vague 14 (équipe T)
		"mana_bulwark",
		// Perce-soleil (équipe J)
		"sunpiercer",
		// Vague 16 (équipe T)
		"cosmic_goal",
		// Premier lot des nouveaux sorts (effets précis : LotOneGameTests)
		"runic_grapple", "raised_rampart", "tidal_bore", "tempest_organ",
		// Deuxième lot, tier 1 (effets précis : LotTwoGameTests)
		"steel_fan", "water_lash", "wind_crescent", "snare_rune",
		// Troisième lot (effets précis : LotThreeGameTests)
		"afterimage", "mirror_palm", "life_thread", "frost_mines",
		// Quatrième lot, tier 2 (effets précis : LotFourGameTests)
		"rune_mill", "ink_doubles", "clear_rain", "twin_gates",
		// Cinquième lot, tier 3 (effets précis : LotFiveGameTests)
		"silence_chains", "falcon_shell", "copper_swarm", "slow_hour", "storm_regalia", "wind_road", "oath_bell", "heartwood_grove",
		// Ultimes des raids (effets précis : UltimatesGameTests)
		"stone_cohort", "first_dawn", "sky_whale",
		// Derniers ultimes (effets précis : LastUltimatesGameTests)
		"zenith_column", "horizon_cut", "sealed_court");

	/** Temps laissé à un sort pour se terminer après le relâchement (ticks). */
	private static final int LINGER = 400;
	/** Après la fin du sort, ses effets (cercles qui se referment, débris) doivent avoir disparu en moins de ce temps. */
	private static final int FX_LINGER = 60;
	private static final int MAX = 600;
	/**
	 * Sorts qui lancent de vrais blocs très loin (tornade) : après leur fin, le test attend que ces blocs soient tous
	 * retombés (rayon {@link #SETTLE_RADIUS}, au plus {@link #SETTLE_MAX} ticks). Sinon le lot de tests suivant démarre
	 * pendant qu'ils sont encore en l'air, et ils tombent chez lui (l'eau du test Frimas remplacée par de la terre, #56).
	 * De même pour les piliers de glace de la Lune volée : ils fondent sept secondes plus tard, et leurs 180 particules
	 * seraient comptées dans l'essai suivant.
	 */
	private static final Set<String> SETTLE = Set.of("cyclone", "stolen_moon");
	private static final double SETTLE_RADIUS = 96;
	private static final int SETTLE_MAX = 200;

	@GameTest
	public void everySpellIsCovered(GameTestHelper helper) {
		List<String> missing = SpellRegistry.all().stream()
			.map(Spell::id)
			.filter(id -> !id.getNamespace().equals(Arcanum.MOD_ID) || !COVERED.contains(id.getPath()))
			.map(Identifier::toString)
			.toList();
		helper.assertTrue(missing.isEmpty(), "Sorts sans test fumée (ajouter une méthode dans SpellSmokeGameTests) : " + missing);
		helper.succeed();
	}

	@GameTest(maxTicks = MAX)
	public void test(GameTestHelper helper) {
		run(helper, "test", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void runicGrapple(GameTestHelper helper) {
		run(helper, "runic_grapple", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void steelFan(GameTestHelper helper) {
		run(helper, "steel_fan", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void waterLash(GameTestHelper helper) {
		run(helper, "water_lash", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void windCrescent(GameTestHelper helper) {
		run(helper, "wind_crescent", -1, 30);
	}

	/** La rune vit 30 s après le lancement : on l'efface comme à la sortie d'une partie. */
	@GameTest(maxTicks = MAX)
	public void snareRune(GameTestHelper helper) {
		run(helper, "snare_rune", -1, 60, 60, new int[0], LINGER, (player, t) -> {
			if (t == 39) {
				com.tsukanix.arcanum.spell.impl.SnareRuneSpell.clear(player);
			}
		});
	}

	@GameTest(maxTicks = MAX)
	public void afterimage(GameTestHelper helper) {
		run(helper, "afterimage", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void mirrorPalm(GameTestHelper helper) {
		run(helper, "mirror_palm", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void lifeThread(GameTestHelper helper) {
		run(helper, "life_thread", 60, 30);
	}

	/** Les mines vivent sans le lancement : on les fait fondre quand il finit. */
	@GameTest(maxTicks = MAX)
	public void frostMines(GameTestHelper helper) {
		run(helper, "frost_mines", 40, 60, 60, new int[0], LINGER, (player, t) -> {
			if (t == 41) {
				com.tsukanix.arcanum.spell.impl.FrostMinesSpell.clear(player);
			}
		});
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot4_7")
	public void runeMill(GameTestHelper helper) {
		run(helper, "rune_mill", 60, 30);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot4_8")
	public void inkDoubles(GameTestHelper helper) {
		run(helper, "ink_doubles", 2, 30);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot4_9")
	public void clearRain(GameTestHelper helper) {
		run(helper, "clear_rain", 35, 60);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot4_10")
	public void twinGates(GameTestHelper helper) {
		run(helper, "twin_gates", 2, 30);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot5_11")
	public void silenceChains(GameTestHelper helper) {
		run(helper, "silence_chains", 30, 30);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot5_12")
	public void falconShell(GameTestHelper helper) {
		run(helper, "falcon_shell", 40, 5);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot5_13")
	public void copperSwarm(GameTestHelper helper) {
		run(helper, "copper_swarm", 2, 10);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot5_14")
	public void slowHour(GameTestHelper helper) {
		run(helper, "slow_hour", 25, 10);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot5_15")
	public void stormRegalia(GameTestHelper helper) {
		run(helper, "storm_regalia", 2, 10);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot5_16")
	public void windRoad(GameTestHelper helper) {
		run(helper, "wind_road", 85, 0);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot5_17")
	public void oathBell(GameTestHelper helper) {
		run(helper, "oath_bell", 20, 10);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot5_18")
	public void heartwoodGrove(GameTestHelper helper) {
		run(helper, "heartwood_grove", 35, 30);
	}

	@GameTest(maxTicks = MAX)
	public void raisedRampart(GameTestHelper helper) {
		run(helper, "raised_rampart", 2, 30);
	}

	// Lots à part : la vague et les éclairs iraient chez les voisins.
	@GameTest(maxTicks = MAX, environment = "arcanum:lot1_1")
	public void tidalBore(GameTestHelper helper) {
		run(helper, "tidal_bore", -1, 30);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:lot1_2")
	public void tempestOrgan(GameTestHelper helper) {
		run(helper, "tempest_organ", -1, 60);
	}

	@GameTest(maxTicks = 700, environment = "arcanum:ultimes_1")
	public void stoneCohort(GameTestHelper helper) {
		scripted(helper, "stone_cohort", -1, 10, 480, null);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:ultimes_6")
	public void firstDawn(GameTestHelper helper) {
		run(helper, "first_dawn", -1, 10);
	}

	@GameTest(maxTicks = 900, environment = "arcanum:ultimes_9")
	public void skyWhale(GameTestHelper helper) {
		scripted(helper, "sky_whale", 63, 10, 420, null);
	}

	/** Regard vers le haut : la colonne se pose en l'air, sinon elle vitrifierait le sol des essais suivants sur 250 blocs. */
	@GameTest(maxTicks = MAX, environment = "arcanum:ultimes_20")
	public void zenithColumn(GameTestHelper helper) {
		run(helper, "zenith_column", -1, -80);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:ultimes_21")
	public void horizonCut(GameTestHelper helper) {
		run(helper, "horizon_cut", -1, 45);
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:ultimes_22")
	public void sealedCourt(GameTestHelper helper) {
		run(helper, "sealed_court", -1, 10);
	}

	@GameTest(maxTicks = MAX)
	public void ember(GameTestHelper helper) {
		run(helper, "ember", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void rime(GameTestHelper helper) {
		run(helper, "rime", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void gust(GameTestHelper helper) {
		run(helper, "gust", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void bloom(GameTestHelper helper) {
		run(helper, "bloom", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void starfall(GameTestHelper helper) {
		run(helper, "starfall", -1, 30);
	}

	/** Vague 12 : on vise à 30 blocs (ici droit vers le bas), le trou s'ouvre au relâchement. À part : il attire de loin. */
	@GameTest(maxTicks = MAX, environment = "arcanum:isolated")
	public void voidMaw(GameTestHelper helper) {
		run(helper, "void_maw", -1, 90);
	}

	// Lot à part : les trous noirs de 32 blocs des tests voisins faussaient le résultat.
	@GameTest(maxTicks = MAX, environment = "arcanum:singularity_1")
	public void singularityFloor(GameTestHelper helper) {
		var start = helper.absolutePos(new net.minecraft.core.BlockPos(4, 0, 4));
		var edge = helper.absolutePos(new net.minecraft.core.BlockPos(0, 0, 0));
		scripted(helper, "singularity", 20, 90, LINGER, (player, t) -> {
			if (t == 19) helper.assertFalse(helper.getLevel().getBlockState(edge).isAir(), "Sol arraché pendant la visée");
			if (t == 22) player.snapTo(helper.absoluteVec(new Vec3(7.5, 1, 7.5)));
			if (t == 300) {
				helper.assertTrue(SpellCaster.isActive(player), "Fin prématurée");
				helper.assertFalse(helper.getLevel().getBlockState(start).isAir(), "Appui de départ perdu");
				helper.assertTrue(helper.getLevel().getBlockState(edge).isAir(), "Aucune destruction hors appui");
			}
		});
	}

	// Lot à part : les trous noirs de 32 blocs des tests voisins faussaient le résultat.
	@GameTest(maxTicks = MAX, environment = "arcanum:singularity_2")
	public void singularityCancel(GameTestHelper helper) {
		var pig = helper.spawn(net.minecraft.world.entity.EntityTypes.PIG, new Vec3(5.5, 1, 4.5));
		pig.setNoAi(true);
		float initial = pig.getHealth();
		scripted(helper, "singularity", 20, 90, LINGER, (player, t) -> {
			if (t == 23) {
				helper.assertTrue(SpellCaster.isActive(player), "Trou absent");
				helper.assertTrue(pig.getDeltaMovement().y > 0, "Aspiration absente");
				SpellCaster.active(player).cancel();
			}
			if (t == 25) {
				helper.assertFalse(SpellCaster.isActive(player), "Annulation ignorée");
				helper.assertTrue(pig.isAlive() && pig.getHealth() == initial, "Onde de choc pendant l’annulation");
				pig.discard();
			}
		});
	}

	// Lot à part : les trous noirs de 32 blocs des tests voisins faussaient le résultat.
	@GameTest(maxTicks = MAX, environment = "arcanum:singularity_3")
	public void singularityEscape(GameTestHelper helper) {
		jumpLane(helper, false);
	}

	// Lot à part : les trous noirs de 32 blocs des tests voisins faussaient le résultat.
	@GameTest(maxTicks = MAX, environment = "arcanum:singularity_4")
	public void singularityCeiling(GameTestHelper helper) {
		jumpLane(helper, true);
	}

	private static void jumpLane(GameTestHelper helper, boolean roof) {
		// Le gabarit du test est entouré de barrières. Même piste au-dessus dans les deux cas.
		var level = helper.getLevel();
		var floor = helper.absolutePos(new net.minecraft.core.BlockPos(4, 18, 7));
		var lane = net.minecraft.core.BlockPos.betweenClosed(floor.offset(-1, 0, -7), floor.offset(1, 0, 0));
		for (var pos : lane) {
			level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
			if (roof) level.setBlockAndUpdate(pos.above(3), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		}
		scripted(helper, "singularity", 20, 0, LINGER, (player, t) -> {
			if (t == 19) {
				player.snapTo(Vec3.atBottomCenterOf(floor.above()));
				player.setDeltaMovement(Vec3.ZERO);
				player.getAbilities().flying = false;
				player.setOnGround(true);
				// Mesurer immédiatement, avant toute impulsion d’un sort voisin.
				SpellCaster.release(player, false);
				Vec3 kick = player.getDeltaMovement();
				SpellCaster.active(player).cancel();
				for (var pos : lane) {
					level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
					if (roof) level.setBlockAndUpdate(pos.above(3), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
				}
				if (roof) helper.assertTrue(kick.y < 0.1, "Saut sous plafond " + kick);
				else helper.assertTrue(kick.y > 1 && kick.z < -0.5, "Pas de recul en terrain dégagé " + kick);
			}
		});
	}

	// Lot à part : les trous noirs de 32 blocs des tests voisins faussaient le résultat.
	@GameTest(maxTicks = MAX, environment = "arcanum:singularity_5")
	public void singularityOrbit(GameTestHelper helper) {
		var pig = helper.spawn(net.minecraft.world.entity.EntityTypes.PIG, new Vec3(5.5, 1, 4.5));
		pig.setNoAi(true);
		scripted(helper, "singularity", 20, 90, LINGER, (player, t) -> {
			if (t == 20) {
				pig.snapTo(player.position().add(5, 16 - pig.getBbHeight() / 2, 0));
				pig.setDeltaMovement(Vec3.ZERO);
			}
			if (t >= 22 && t <= 32) {
				Vec3 v = pig.getDeltaMovement();
				helper.assertTrue(v.lengthSqr() <= 2.16 * 2.16, "Orbite instable " + v);
				if (t == 22) helper.assertTrue(v.z > 0.1 && v.y > 0, "Tangente inclinée absente " + v);
			}
			if (t == 32) {
				pig.discard();
				SpellCaster.active(player).cancel();
			}
		});
	}

	/** 21 déc. 2026 : le lanceur est épargné 5 s, puis aspiré lui aussi, sans jamais perdre de vie ; il redescend doucement. */
	@GameTest(maxTicks = MAX, environment = "arcanum:singularity_6")
	public void singularityTakesCaster(GameTestHelper helper) {
		// Le faux joueur n'a pas de physique côté serveur : on regarde l'élan que le trou lui impose à chaque tick.
		float[] health = {0};
		Vec3[] last = {Vec3.ZERO};
		scripted(helper, "singularity", 20, 90, LINGER, (player, t) -> {
			if (t == 20) health[0] = player.getHealth();
			if (t == 104 || t == 199) last[0] = player.getDeltaMovement();
			if (t == 105) helper.assertTrue(player.getDeltaMovement().equals(last[0]), "Lanceur aspiré avant 5 s");
			if (t == 200) {
				helper.assertFalse(player.getDeltaMovement().equals(last[0]), "Lanceur pas aspiré après 5 s");
				helper.assertTrue(player.getDeltaMovement().y > 0, "Pas attiré vers le trou " + player.getDeltaMovement());
				helper.assertTrue(player.getHealth() >= health[0], "Le lanceur a pris des dégâts : " + player.getHealth());
				SpellCaster.active(player).cancel();
			}
			if (t == 202) {
				helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING), "Chute non protégée");
				helper.assertTrue(player.getHealth() >= health[0], "Dégâts à la fin : " + player.getHealth());
			}
		});
	}
	/** Vague 12 : deux fois plus gros (sphère de 32 blocs, aspiration à 52) : à part, comme la tornade. */
	@GameTest(maxTicks = MAX, environment = "arcanum:isolated")
	public void singularity(GameTestHelper helper) {
		run(helper, "singularity", -1, 90); // droit vers le bas ; le trou noir flotte 16 blocs au-dessus du sol
	}

	/**
	 * Vague 7b : la tornade lance des dizaines de vrais blocs à plus de 20 blocs (éjection depuis le haut de l'entonnoir).
	 * Elle passe donc seule, dans son propre environnement (data/arcanum/test_environment/isolated.json) : les tests d'un
	 * même environnement tournent ensemble, les environnements l'un après l'autre. Et le test attend que ses blocs soient
	 * retombés ({@link #SETTLE}) : sinon ils tombent sur le lot suivant, qui démarre aussitôt.
	 */
	@GameTest(maxTicks = MAX, environment = "arcanum:isolated")
	public void cyclone(GameTestHelper helper) {
		run(helper, "cyclone", -1, 90); // vague 6 : droit vers le bas, l'effet reste dans la zone du test (pas d'effet sur les tests voisins)
	}

	@GameTest(maxTicks = MAX)
	public void abyssOrb(GameTestHelper helper) {
		run(helper, "abyss_orb", -1, 30);
	}

	/** Maintien : rembobinage. */
	@GameTest(maxTicks = MAX)
	public void stasisHold(GameTestHelper helper) {
		run(helper, "stasis", 40, 30);
	}

	/** Appui bref : gel. */
	@GameTest(maxTicks = MAX)
	public void stasisTap(GameTestHelper helper) {
		run(helper, "stasis", 2, 30);
	}

	@GameTest(maxTicks = MAX)
	public void rift(GameTestHelper helper) {
		// Trait de 9° tracé avec le regard (80° → 89° vers le bas) : la lame tranche sous le lanceur, sans toucher les tests voisins.
		run(helper, "rift", 40, 80, 89);
	}

	@GameTest(maxTicks = MAX)
	public void bladeDome(GameTestHelper helper) {
		run(helper, "blade_dome", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void plunge(GameTestHelper helper) {
		run(helper, "plunge", -1, 30);
	}

	/** Regard vers le ciel : condition du sort (s'il fait nuit dans le monde de test, le sort s'annule proprement). */
	@GameTest(maxTicks = MAX)
	public void amass(GameTestHelper helper) {
		run(helper, "amass", -1, -60);
	}

	/** Égide : la bulle s'ouvre, le sort se termine (la bulle, elle, reste : elle n'appartient pas au sort). */
	@GameTest(maxTicks = MAX)
	public void ward(GameTestHelper helper) {
		run(helper, "ward", -1, 0);
	}

	/**
	 * Égide : dans la bulle, pas de dégâts (sauf /kill) et aucun bloc touché par un sort ; dehors, tout est normal ;
	 * bulle retirée, plus de protection.
	 */
	@GameTest(maxTicks = 40)
	public void wardProtects(GameTestHelper helper) {
		GameTestSupport.floor(helper);
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 4.5), 0);
		var level = helper.getLevel();
		Wards.raise(player, 0x5CE6F0);
		net.minecraft.core.BlockPos inside = helper.absolutePos(new net.minecraft.core.BlockPos(4, 0, 5));
		net.minecraft.core.BlockPos outside = helper.absolutePos(new net.minecraft.core.BlockPos(0, 0, 0));
		helper.assertTrue(Wards.protects(level, inside), "Le sol sous le lanceur devrait être protégé");
		helper.assertFalse(Wards.protects(level, outside), "Un bloc à 6 blocs du centre ne devrait pas être protégé");

		var near = helper.spawn(net.minecraft.world.entity.EntityTypes.PIG, new Vec3(5.5, 1, 4.5));
		var far = helper.spawn(net.minecraft.world.entity.EntityTypes.PIG, new Vec3(0.5, 1, 0.5));
		float nearHealth = near.getHealth();
		helper.assertFalse(near.hurtServer(level, level.damageSources().generic(), 4F), "Dégâts subis dans la bulle");
		helper.assertTrue(near.getHealth() == nearHealth, "La vie a baissé dans la bulle");
		helper.assertTrue(far.hurtServer(level, level.damageSources().generic(), 4F), "Hors de la bulle, les dégâts doivent passer");
		helper.assertTrue(near.hurtServer(level, level.damageSources().genericKill(), 1000F), "/kill doit passer la bulle");

		Wards.drop(player);
		helper.assertFalse(Wards.protects(level, inside), "Bulle retirée : le bloc ne devrait plus être protégé");
		GameTestSupport.remove(helper, player);
		far.discard();
		helper.succeed();
	}

	/**
	 * Vague 11 : un bâton par sort, 10 lancements chacun ; un lancement en retire un, à 0 plus rien ne part, la recharge
	 * remet à plein.
	 */
	@GameTest(maxTicks = 20)
	public void spellStaffs(GameTestHelper helper) {
		for (Spell spell : SpellRegistry.all()) {
			String path = spell.id().getPath();
			if (path.equals("test") || path.startsWith("gametest")) {
				continue;
			}
			var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Arcanum.id(path + "_staff"));
			helper.assertTrue(item instanceof com.tsukanix.arcanum.item.SpellStaffItem staff && staff.spell() == spell,
				"Pas de bâton pour le sort " + path);
			// Vague 13 : chaque sort a un tier, et son bâton neuf a les lancements de ce tier.
			int tier = com.tsukanix.arcanum.spell.SpellTiers.of(spell);
			helper.assertTrue(tier >= 1 && tier <= 4, "Pas de tier pour le sort " + path + " (SpellTiers)");
			helper.assertTrue(com.tsukanix.arcanum.item.StaffCharges.left(new net.minecraft.world.item.ItemStack(item))
				== com.tsukanix.arcanum.spell.SpellTiers.charges(tier), "Lancements du bâton " + path + " ≠ ceux de son tier");
		}
		// Vague 14 : un bâton de tier 1 ne s'use jamais.
		var free = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Arcanum.id("ember_staff")));
		for (int i = 0; i < 50; i++) {
			helper.assertTrue(com.tsukanix.arcanum.item.StaffCharges.consume(free), "Un bâton de tier 1 doit se lancer sans limite");
		}
		var stack = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Arcanum.id("starfall_staff")));
		int full = com.tsukanix.arcanum.item.StaffCharges.max(stack);
		helper.assertTrue(com.tsukanix.arcanum.item.StaffCharges.left(stack) == full, "Un bâton neuf doit être plein");
		for (int i = 0; i < full; i++) {
			helper.assertTrue(com.tsukanix.arcanum.item.StaffCharges.consume(stack), "Lancement " + (i + 1) + " refusé");
		}
		helper.assertFalse(com.tsukanix.arcanum.item.StaffCharges.consume(stack), "Un bâton vide ne doit plus lancer");
		com.tsukanix.arcanum.item.StaffCharges.refill(stack);
		helper.assertTrue(com.tsukanix.arcanum.item.StaffCharges.left(stack) == full, "La recharge doit remettre le bâton à plein");
		helper.succeed();
	}

	/** Tornade : la vitesse d'éjection fait bien retomber à la distance voulue (même physique qu'une créature en l'air). */
	@GameTest(maxTicks = 20)
	public void cycloneEjectDistance(GameTestHelper helper) {
		for (double height : new double[] {0, 6, 18}) {
			for (double distance : new double[] {25, 50}) {
				Vec3 v = com.tsukanix.arcanum.spell.impl.CycloneSpell.ejectVelocity(new Vec3(1, 0, 0), height, distance);
				double x = 0;
				double y = height;
				double vx = v.x;
				double vy = v.y;
				int n = 0;
				while ((y > 0 || vy > 0) && n < 400) {
					x += vx;
					y += vy;
					vx *= 0.91;
					vy = (vy - 0.08) * 0.98;
					n++;
				}
				helper.assertTrue(Math.abs(x - distance) < 1.0, "Éjection de " + height + " blocs de haut : " + x + " blocs au lieu de " + distance);
			}
		}
		helper.succeed();
	}

	/** Sans viser le soleil, le sort doit s'annuler proprement (mana rendue, pas d'erreur). */
	@GameTest(maxTicks = MAX)
	public void stolenSun(GameTestHelper helper) {
		run(helper, "stolen_sun", -1, 30);
	}

	/**
	 * Regard droit vers le bas : la sphère file 100 blocs, elle ne doit pas traverser les zones des tests voisins.
	 * Charge courte (rayon ~1,7) : à pleine charge le trou fait 14 blocs de large et toucherait les tests d'à côté.
	 */
	@GameTest(maxTicks = MAX)
	public void annihilation(GameTestHelper helper) {
		run(helper, "annihilation", 12, 90);
	}

	/** Charge complète en zone isolée. Le test court existant garde le chemin de fusion accélérée. */
	@GameTest(maxTicks = MAX, environment = "arcanum:isolated")
	public void annihilationPlasma(GameTestHelper helper) {
		scripted(helper, "annihilation", 64, 90, LINGER, (player, t) -> {
			if (t != 12 && t != 50 && t != 69) {
				return;
			}
			var models = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class,
				player.getBoundingBox().inflate(32)).stream()
				.map(d -> d.getSlot(0).get().get(net.minecraft.core.component.DataComponents.ITEM_MODEL))
				.filter(id -> id != null && id.getNamespace().equals("arcanum") && id.getPath().startsWith("fx/annihilation_"))
				.map(Identifier::getPath).sorted().toList();
			var expected = t == 12 ? List.of("fx/annihilation_blue", "fx/annihilation_red")
				: List.of("fx/annihilation_corona", "fx/annihilation_violet");
			helper.assertTrue(models.equals(expected), "Annihilation au tick " + t + " : " + models + " au lieu de " + expected);
		});
	}

	@GameTest(maxTicks = MAX)
	public void goldenStream(GameTestHelper helper) {
		run(helper, "golden_stream", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void scarletShot(GameTestHelper helper) {
		run(helper, "scarlet_shot", -1, 30);
	}

	@GameTest(maxTicks = MAX)
	public void starSigils(GameTestHelper helper) {
		run(helper, "star_sigils", -1, 30);
	}

	@GameTest(maxTicks = 200)
	public void manaBulwark(GameTestHelper helper) {
		run(helper, "mana_bulwark", -1, 30);
	}

	/** Vers le ciel : le rayon fait 200 blocs et ne doit pas traverser les tests voisins. */
	@GameTest(maxTicks = MAX)
	public void sunpiercer(GameTestHelper helper) {
		run(helper, "sunpiercer", 50, -80);
	}

	@GameTest(maxTicks = MAX)
	public void thunderLance(GameTestHelper helper) {
		run(helper, "thunder_lance", -1, 30);
	}

	/** Visée vers le bas : le lanceur monte puis plonge dans sa propre zone, sans toucher les tests voisins. */
	@GameTest(maxTicks = MAX)
	public void apogee(GameTestHelper helper) {
		run(helper, "apogee", -1, 90);
	}

	/** Maintien de 40 ticks : un écrasement pendant le maintien (à 30 ticks). */
	@GameTest(maxTicks = MAX)
	public void watchers(GameTestHelper helper) {
		run(helper, "watchers", -1, 30);
	}

	/**
	 * @param hold  ticks de maintien avant le relâchement ; -1 = selon les stats du sort (charge, incantation), 40 au moins
	 * @param pitch inclinaison du regard (positif = vers le bas)
	 */
	static void run(GameTestHelper helper, String path, int hold, float pitch) {
		run(helper, path, hold, pitch, pitch);
	}

	/**
	 * Comme {@link #run(GameTestHelper, String, int, float)}, mais le regard passe à {@code secondPitch} entre les deux
	 * clics gauches (ticks 10 et 15) : un glissé, pour les sorts qui tracent avec le regard (Faille).
	 */
	static void run(GameTestHelper helper, String path, int hold, float pitch, float secondPitch) {
		run(helper, path, hold, pitch, secondPitch, new int[] { 10, 15 });
	}

	/** Comme {@link #run(GameTestHelper, String, int, float)}, avec des clics gauches aux ticks donnés. */
	static void run(GameTestHelper helper, String path, int hold, float pitch, int... clicks) {
		run(helper, path, hold, pitch, pitch, clicks);
	}

	private static void run(GameTestHelper helper, String path, int hold, float pitch, float secondPitch, int[] clicks) {
		run(helper, path, hold, pitch, secondPitch, clicks, LINGER, null);
	}

	/**
	 * Sort piloté pas à pas : {@code script} reçoit le joueur et le numéro du tick (clics, clic droit, touche Q…) ;
	 * {@code linger} : temps laissé au sort pour finir après le relâchement.
	 */
	static void scripted(GameTestHelper helper, String path, int hold, float pitch, int linger,
			java.util.function.ObjIntConsumer<ServerPlayer> script) {
		run(helper, path, hold, pitch, pitch, new int[0], linger, script);
	}

	private static void run(GameTestHelper helper, String path, int hold, float pitch, float secondPitch, int[] clicks, int linger,
			java.util.function.ObjIntConsumer<ServerPlayer> script) {
		Spell spell = SpellRegistry.get(Arcanum.id(path));
		helper.assertTrue(spell != null, "Sort introuvable : arcanum:" + path);
		GameTestSupport.floor(helper);
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 4.5), pitch);

		SpellStats s = spell.stats();
		int holdTicks = hold > 0 ? hold
			: Math.min(100, Math.max(40, Math.max(s.chargeTicks(), Math.max(s.castTicks(), s.minChargeTicks())) + 5));
		int errorsBefore = SpellCaster.errorCount(spell.id());

		helper.assertTrue(SpellCaster.press(player, spell), "press() refusé pour " + path);
		int[] tick = {0};
		int[] activeTicks = {0};
		boolean[] done = {false};
		int[] maxFx = {0};
		int[] endedAt = {-1};
		helper.onEachTick(() -> {
			if (done[0]) {
				return;
			}
			tick[0]++;
			if (SpellCaster.isActive(player)) {
				activeTicks[0]++;
			}
			maxFx[0] = Math.max(maxFx[0], Fx.entityCount(player.getUUID()));
			if (tick[0] == 12 && secondPitch != pitch) {
				player.setXRot(secondPitch);
			}
			if (java.util.Arrays.stream(clicks).anyMatch(c -> c == tick[0])) {
				SpellCaster.secondary(player);
			}
			if (tick[0] == holdTicks) {
				SpellCaster.release(player, false);
			}
			if (script != null) {
				script.accept(player, tick[0]);
			}
			if (SpellCaster.errorCount(spell.id()) != errorsBefore) {
				done[0] = true;
				GameTestSupport.remove(helper, player);
				helper.fail("Exception dans le sort " + path + " (voir le log)");
			} else if (tick[0] > holdTicks && !SpellCaster.isActive(player)) {
				// Sort terminé : ses effets doivent disparaître (aucune entité d'effet qui fuit).
				if (endedAt[0] < 0) {
					endedAt[0] = tick[0];
				}
				int left = Fx.entityCount(player.getUUID());
				if (left == 0 && SETTLE.contains(path) && tick[0] - endedAt[0] < SETTLE_MAX && (blocksInFlight(helper) || StolenMoonSpell.pillars() > 0)) {
					return; // des blocs lancés par le sort sont encore en l'air, ou ses piliers debout
				}
				if (left == 0 || tick[0] - endedAt[0] > FX_LINGER) {
					done[0] = true;
					GameTestSupport.remove(helper, player);
					if (left > 0) {
						helper.fail("Le sort " + path + " laisse " + left + " entité(s) d'effet " + FX_LINGER + " ticks après sa fin");
					} else if (maxFx[0] == 0) {
						helper.fail("Le sort " + path + " n'a affiché aucun cercle de lancement");
					} else {
						Arcanum.LOGGER.info("Test fumée {} : actif {} ticks (relâché à {}), {} entité(s) d'effet au plus, fini {} ticks après le sort",
							path, activeTicks[0], holdTicks, maxFx[0], tick[0] - endedAt[0]);
						helper.succeed();
					}
				}
			} else if (tick[0] > holdTicks + linger) {
				done[0] = true;
				GameTestSupport.remove(helper, player);
				helper.fail("Le sort " + path + " ne se termine pas " + linger + " ticks après le relâchement");
			}
		});
	}

	// ---------- Vague 8 (équipe T) ----------

	/** Regard vers le bas : la ruée s'arrête sur place (le test ne part pas chez les voisins) ; dragon, katana et clac quand même. */
	@GameTest(maxTicks = MAX)
	public void thunderDragon(GameTestHelper helper) {
		run(helper, "thunder_dragon", -1, 90);
	}

	/**
	 * Les 30 s complètes : deux coups d'épée, la garde (clic droit maintenu puis relâché), deux souffles de feu (Q), puis
	 * la fin naturelle (le joueur doit retrouver ses capacités : plus de vol).
	 */
	@GameTest(maxTicks = 900)
	public void spectralColossus(GameTestHelper helper) {
		double[] groundY = {0};
		scripted(helper, "spectral_colossus", 5, 0, 700, (player, t) -> {
			switch (t) {
				case 30, 60 -> SpellCaster.secondary(player);
				case 80 -> helper.assertTrue(SpellCaster.use(player), "La garde du colosse est refusée");
				case 110 -> SpellCaster.release(player, false);
				case 120, 200 -> SpellCaster.ability(player);
				case 220 -> player.setLastClientInput(new net.minecraft.world.entity.player.Input(false, false, false, false, true, false, false));
				case 222 -> helper.assertFalse(player.getAbilities().flying, "Le géant ne saute pas");
				case 230 -> player.teleportTo(player.getX(), groundY[0] + 3, player.getZ()); // la chute, que le joueur de test ne fait pas
				case 240 -> helper.assertTrue(player.getAbilities().flying, "Le géant ne retombe pas de son saut");
				// Vague 9 : on vole librement, mais pas plus de 6 blocs au-dessus du sol (le géant garde les pieds au sol).
				case 5 -> groundY[0] = player.getY(); // encore au sol (le joueur de test ne bouge que par téléportation)
				case 150 -> player.teleportTo(player.getX() + 3, player.getY() + 15, player.getZ());
				case 154 -> helper.assertTrue(player.getY() - groundY[0] <= 6.2 && player.getY() - groundY[0] >= 2.8,
					"Le lanceur du colosse sort de la bande de 3 à 6 blocs : " + (player.getY() - groundY[0]));
				default -> {
				}
			}
			if (t > 10 && !SpellCaster.isActive(player) && !player.isCreative()) {
				helper.assertFalse(player.getAbilities().mayfly, "Le colosse fini laisse le joueur voler");
			}
		});
	}

	/**
	 * Vague 9 : la vue dégagée pendant la charge cache ce qui naît juste devant les yeux (ou y déborde), mais pas le bout
	 * du bâton (bas à droite de l'écran), ni ce qui est loin ou derrière. Regard vers +Z : la droite de l'écran est -X.
	 */
	@GameTest
	public void clearAimCone(GameTestHelper helper) {
		Vec3 eye = Vec3.ZERO;
		Vec3 look = new Vec3(0, 0, 1);
		helper.assertTrue(SpellViewGuard.inSight(eye, look, new Vec3(0, 0, 2), 0), "Une particule droit devant n'est pas cachée");
		helper.assertTrue(SpellViewGuard.inSight(eye, look, new Vec3(0.9, 0, 2), 0.6), "Un nuage qui déborde sur la visée n'est pas caché");
		helper.assertFalse(SpellViewGuard.inSight(eye, look, new Vec3(-0.5, -0.45, 0.9), 0.3), "Le bout du bâton est caché");
		helper.assertFalse(SpellViewGuard.inSight(eye, look, new Vec3(0, 0, 9), 0), "Une particule lointaine est cachée");
		helper.assertFalse(SpellViewGuard.inSight(eye, look, new Vec3(0, 0, -1), 0), "Une particule derrière le lanceur est cachée");
		helper.succeed();
	}

	/** La perceuse géante part vers le bas (40° au plus) : à part, comme la tornade, car elle creuse un énorme entonnoir. */
	@GameTest(maxTicks = MAX, environment = "arcanum:isolated")
	public void titanDrill(GameTestHelper helper) {
		run(helper, "titan_drill", 5, 90);
	}

	/**
	 * Regard droit vers le haut : la nuit tombe, la lune (au zénith à minuit) est arrachée puis jetée vers le ciel ;
	 * l'impact a lieu en l'air (donc pas de glace au sol ici). Le lanceur doit avoir Pas lunaire, et Q fait tomber deux
	 * piliers de glace. À part : la nuit tombe pour tout le monde et l'onde de froid porte loin.
	 */
	@GameTest(maxTicks = MAX, environment = "arcanum:isolated")
	public void stolenMoon(GameTestHelper helper) {
		GameTestSupport.time(helper, 6000);
		boolean[] stride = {false};
		scripted(helper, "stolen_moon", -1, -90, LINGER, (player, t) -> {
			if (!stride[0] && player.hasEffect(com.tsukanix.arcanum.effect.ArcanumEffects.MOON_STRIDE)) {
				stride[0] = true;
				SpellCaster.ability(player);
			} else if (stride[0] && t % 20 == 0 && SpellCaster.isActive(player)) {
				SpellCaster.ability(player);
			}
			if (t > 50 && !SpellCaster.isActive(player)) {
				helper.assertTrue(stride[0], "La Lune volée n'a pas donné Pas lunaire");
			}
		});
	}

	/** Combo : la lune jetée, un autre sort part aussitôt ; la Lune volée va au bout toute seule. Pas de soleil en même temps. */
	@GameTest(maxTicks = MAX, environment = "arcanum:moon_combo")
	public void stolenMoonCombo(GameTestHelper helper) {
		GameTestSupport.time(helper, 6000);
		GameTestSupport.floor(helper);
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 4.5), -90);
		Spell moon = SpellRegistry.get(Arcanum.id("stolen_moon"));
		boolean[] stride = {false};
		helper.assertTrue(SpellCaster.press(player, moon), "press() refusé");
		helper.runAfterDelay(20, () -> helper.assertFalse(SpellCaster.canCombo(player, Spells.EMBER), "Pas de combo pendant la charge"));
		helper.runAfterDelay(45, () -> SpellCaster.release(player, false));
		helper.runAfterDelay(47, () -> {
			helper.assertFalse(SpellCaster.press(player, SpellRegistry.get(Arcanum.id("stolen_sun"))), "Soleil et lune en même temps");
			helper.assertTrue(SpellCaster.press(player, Spells.EMBER), "Combo refusé après la Lune volée");
			helper.assertTrue(SpellCaster.background(player).stream().anyMatch(c -> c.spell() == moon), "La Lune volée s'est arrêtée");
			SpellCaster.release(player, true);
		});
		helper.onEachTick(() -> stride[0] |= player.hasEffect(com.tsukanix.arcanum.effect.ArcanumEffects.MOON_STRIDE));
		helper.startSequence().thenIdle(60)
			.thenWaitUntil(() -> helper.assertTrue(SpellCaster.background(player).isEmpty(), "La Lune volée ne finit pas"))
			.thenExecute(() -> {
				helper.assertTrue(stride[0], "La Lune volée n'a pas donné Pas lunaire");
				GameTestSupport.remove(helper, player);
			}).thenSucceed();
	}

	/** Dragon-Tonnerre : 60 blocs d'un coup, et ni le trou noir ni la tornade ne tiennent plus celui qui s'enfuit. */
	@GameTest(maxTicks = 200, environment = "arcanum:dragon_escape")
	public void thunderDragonEscapes(GameTestHelper helper) {
		GameTestSupport.floor(helper);
		ServerPlayer caster = GameTestSupport.player(helper, new Vec3(4.5, 1, 4.5), -90);
		ServerPlayer victim = GameTestSupport.player(helper, new Vec3(4.5, 33, 4.5), -90);
		ServerPlayer flier = GameTestSupport.player(helper, new Vec3(6.5, 1, 6.5), -90);
		// La salle de test a un plafond de barrières : on l'ouvre au-dessus du lanceur.
		for (int x = 3; x <= 5; x++) for (int z = 3; z <= 5; z++) helper.setBlock(x, 8, z, net.minecraft.world.level.block.Blocks.AIR);
		// Les faux joueurs ne gardent pas leur élan : on suit leur vie (le trou noir et la tornade blessent ce qu'ils tiennent).
		for (ServerPlayer p : new ServerPlayer[] { caster, victim }) {
			p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			p.getAbilities().invulnerable = false;
			p.hasChangedDimension();
			p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket()); // sinon, aucun dégât
			p.setHealth(20);
		}
		float[] life = {0};
		helper.assertTrue(SpellCaster.press(caster, SpellRegistry.get(Arcanum.id("void_maw"))), "press() refusé");
		helper.runAfterDelay(25, () -> SpellCaster.release(caster, false));
		helper.runAfterDelay(50, () -> {
			helper.assertTrue(victim.getHealth() < 20, "Le trou noir ne tient pas sa victime");
			Vec3 from = victim.position();
			helper.assertTrue(SpellCaster.press(victim, SpellRegistry.get(Arcanum.id("thunder_dragon"))), "Impossible de s'enfuir");
			helper.assertTrue(Math.abs(victim.position().distanceTo(from) - 60) < 0.5, "Distance : " + victim.position().distanceTo(from));
			victim.teleportTo(from.x, from.y, from.z); // de retour dans le trou : il ne doit pas le reprendre tout de suite
			life[0] = victim.getHealth();
		});
		helper.runAfterDelay(70, () -> {
			helper.assertTrue(victim.getHealth() >= life[0], "Repris par le trou noir");
			SpellCaster.active(caster).cancel();
		});
		helper.runAfterDelay(73, () -> {
			flier.setXRot(90);
			helper.assertTrue(SpellCaster.press(flier, SpellRegistry.get(Arcanum.id("cyclone"))), "Tornade refusée");
			victim.teleportTo(flier.getX(), flier.getY() + 8, flier.getZ()); // la tornade se pose sur le plafond de la salle
			caster.teleportTo(flier.getX(), flier.getY() + 8, flier.getZ());
			victim.setHealth(20);
			caster.setHealth(20);
		});
		helper.runAfterDelay(87, () -> { // après les dégâts de capture (84), avant le premier éclair au hasard (88)
			helper.assertTrue(caster.getHealth() < 20, "La tornade ne tient personne");
			helper.assertTrue(victim.getHealth() == 20, "Pris par la tornade");
			SpellCaster.active(flier).cancel();
		});
		helper.runAfterDelay(100, () -> {
			GameTestSupport.remove(helper, caster);
			GameTestSupport.remove(helper, victim);
			for (int x = 3; x <= 5; x++) for (int z = 3; z <= 5; z++) helper.setBlock(x, 8, z, net.minecraft.world.level.block.Blocks.BARRIER);
			GameTestSupport.remove(helper, flier);
			helper.succeed();
		});
	}

	/** Une charge complète doit réellement lancer la perceuse, même si le faux client ne simule pas le saut. */
	@GameTest(maxTicks = MAX, environment = "arcanum:isolated")
	public void titanDrillFires(GameTestHelper helper) {
		scripted(helper, "titan_drill", 5, 90, LINGER, (player, tick) -> {
			if (tick == 8) {
				helper.assertTrue(SpellCaster.isActive(player), "Tir annulé en terrain dégagé");
				helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class,
					player.getBoundingBox().inflate(34)).stream().anyMatch(d ->
					Arcanum.id("fx/mecha_drill").equals(d.getSlot(0).get().get(net.minecraft.core.component.DataComponents.ITEM_MODEL))),
					"Foreuse géante absente après le saut");
			}
		});
	}

	/** Tir écarlate à tête chercheuse : une cible à 24° de la ligne de tir est touchée. */
	@GameTest(maxTicks = 60, environment = "arcanum:isolated")
	public void scarletHoming(GameTestHelper helper) {
		GameTestSupport.floor(helper);
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 1.5), 0);
		var pig = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new Vec3(7, 1, 7));
		float life = pig.getHealth();
		helper.assertTrue(SpellCaster.press(player, SpellRegistry.get(Arcanum.id("scarlet_shot"))), "press() refusé");
		helper.runAfterDelay(15, () -> {
			helper.assertTrue(pig.getHealth() < life, "L'éclat n'a pas viré vers sa cible");
			GameTestSupport.remove(helper, player);
			helper.succeed();
		});
	}

	/** Dôme des lames : ralentit, bloque le saut, suit le lanceur, et rend le saut à ce qui en sort. */
	@GameTest(maxTicks = 120, environment = "arcanum:isolated")
	public void bladeDomePins(GameTestHelper helper) {
		GameTestSupport.floor(helper);
		ServerPlayer player = GameTestSupport.player(helper);
		var pig = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new Vec3(6.5, 1, 6.5));
		pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
		pig.setHealth(1000);
		var jump = net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH;
		helper.assertTrue(SpellCaster.press(player, SpellRegistry.get(Arcanum.id("blade_dome"))), "press() refusé");
		helper.runAfterDelay(25, () -> SpellCaster.release(player, false));
		helper.runAfterDelay(35, () -> {
			helper.assertTrue(pig.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS) && pig.getAttributeValue(jump) == 0, "Ni ralenti ni cloué au sol");
			// L'armure d'archimage n'y change rien : ni bond, ni esquive ; dehors, elle remarche.
			ServerPlayer victim = GameTestSupport.player(helper, new Vec3(2.5, 1, 2.5), 0);
			var slots = new net.minecraft.world.entity.EquipmentSlot[] { net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
				net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET };
			for (int i = 0; i < 4; i++) {
				victim.setItemSlot(slots[i], new net.minecraft.world.item.ItemStack(com.tsukanix.arcanum.gear.ArchmageArmor.items().get(i)));
			}
			var attribute = victim.getAttribute(jump);
			attribute.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(Arcanum.id("blade_dome_no_jump"), -1,
				net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			victim.setDeltaMovement(Vec3.ZERO);
			com.tsukanix.arcanum.gear.ArchmageArmor.move(victim, 0);
			com.tsukanix.arcanum.gear.ArchmageArmor.move(victim, 1);
			helper.assertTrue(victim.getDeltaMovement().length() < 0.1, "L'armure s'échappe du dôme");
			attribute.removeModifier(Arcanum.id("blade_dome_no_jump"));
			com.tsukanix.arcanum.gear.ArchmageArmor.move(victim, 0);
			helper.assertTrue(victim.getDeltaMovement().y > 2, "L'armure ne marche plus hors du dôme");
			GameTestSupport.remove(helper, victim);
			player.teleportTo(player.getX(), player.getY() + 30, player.getZ());
		});
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(pig.getAttributeValue(jump) > 0, "Le dôme n'a pas suivi le lanceur");
			SpellCaster.active(player).cancel();
			helper.runAfterDelay(2, () -> {
				GameTestSupport.remove(helper, player);
				helper.succeed();
			});
		});
	}

	/** Pilier de glace de la Lune volée : il fond après 7 s et rend le terrain. */
	@GameTest(maxTicks = 220, environment = "arcanum:moon_pillar")
	public void moonPillarMelts(GameTestHelper helper) {
		GameTestSupport.floor(helper);
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 2.5), 45);
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.tsukanix.arcanum.effect.ArcanumEffects.MOON_STRIDE, 100));
		SpellCaster.ability(player);
		helper.runAfterDelay(20, () -> helper.assertTrue(ice(helper) > 60, "Pilier trop petit : " + ice(helper)));
		helper.runAfterDelay(140, () -> helper.assertTrue(ice(helper) > 60, "Pilier fondu trop tôt"));
		helper.runAfterDelay(155, () -> {
			helper.assertTrue(ice(helper) == 0, "Il reste de la glace : " + ice(helper));
			helper.assertFalse(helper.getBlockState(new net.minecraft.core.BlockPos(4, 0, 4)).isAir(), "Le sol n'est pas rendu");
			GameTestSupport.remove(helper, player);
			helper.succeed();
		});
	}

	private static int ice(GameTestHelper helper) {
		int n = 0;
		for (var pos : net.minecraft.core.BlockPos.betweenClosed(-4, -2, -4, 12, 22, 12)) {
			var state = helper.getBlockState(pos);
			if (state.is(net.minecraft.world.level.block.Blocks.PACKED_ICE) || state.is(net.minecraft.world.level.block.Blocks.BLUE_ICE)) {
				n++;
			}
		}
		return n;
	}

	/** Demande de Tsukanix : 5 blocs en arrière et 20 de haut (élan rejoué avec la physique du joueur). */
	@GameTest(maxTicks = MAX, environment = "arcanum:drill_jump")
	public void titanDrillJump(GameTestHelper helper) {
		for (int x = 3; x <= 5; x++) for (int z = 0; z < 8; z++)
			helper.setBlock(x, 18, z, net.minecraft.world.level.block.Blocks.STONE);
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 19, 7.5), 0);
		player.getAbilities().flying = false;
		player.setOnGround(true);
		helper.assertTrue(SpellCaster.press(player, SpellRegistry.get(Arcanum.id("titan_drill"))), "press() refusé");
		helper.runAfterDelay(5, () -> SpellCaster.release(player, false));
		boolean[] done = {false};
		helper.onEachTick(() -> {
			Vec3 v = player.getDeltaMovement();
			if (done[0] || v.y < 0.4) return;
			done[0] = true;
			double y = 0, z = 0, top = 0;
			boolean first = true;
			do {
				y += v.y;
				z += v.z;
				top = Math.max(top, y);
				double drag = first ? 0.546 : 0.91;
				first = false;
				v = new Vec3(0, (v.y - 0.08) * 0.98, v.z * drag);
			} while (y > 0);
			SpellCaster.active(player).cancel();
			for (int x = 3; x <= 5; x++) for (int k = 0; k < 8; k++)
				helper.setBlock(x, 18, k, net.minecraft.world.level.block.Blocks.AIR);
			GameTestSupport.remove(helper, player);
			helper.assertTrue(Math.abs(top - 20) < 0.5, "Hauteur du saut : " + top);
			helper.assertTrue(Math.abs(z + 5) < 0.3, "Recul du saut : " + z);
			helper.succeed();
		});
	}

	/**
	 * But cosmique (vague 16) : le ballon tombe au point visé (ici aux pieds du lanceur), blesse la cible et pas le lanceur ;
	 * la démolition suit les ondes (rien à 30 blocs avant la 4e mesure), s'arrête à 48 blocs et épargne l'appui du lanceur.
	 */
	@GameTest(maxTicks = 700, environment = "arcanum:cosmic_goal_1")
	public void cosmicGoal(GameTestHelper helper) {
		var level = helper.getLevel();
		var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
		var foot = helper.absolutePos(new net.minecraft.core.BlockPos(4, 0, 4));
		var beside = helper.absolutePos(new net.minecraft.core.BlockPos(0, 0, 4));
		var near = foot.offset(0, 3, 30);
		var far = foot.offset(0, 3, 56);
		level.setBlockAndUpdate(near, stone);
		level.setBlockAndUpdate(far, stone);
		var pig = helper.spawn(net.minecraft.world.entity.EntityTypes.PIG, new Vec3(6.5, 1, 4.5));
		pig.setNoAi(true);
		pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
		pig.setHealth(1000);
		float[] health = {0};
		int hit = 20 + 16 + 20; // relâché au tick 20, frappe après 16, vol le plus court : 20
		scripted(helper, "cosmic_goal", 20, 90, 500, (player, t) -> {
			if (t == 20) health[0] = player.getHealth();
			if (t == hit - 3) {
				helper.assertTrue(pig.getHealth() == 1000, "Blessé avant l'impact");
				helper.assertFalse(level.getBlockState(beside).isAir(), "Sol détruit avant l'impact");
			}
			if (t == hit + 4) {
				helper.assertTrue(pig.getHealth() < 895 && pig.getHealth() > 835, "Dégâts du but : " + (1000 - pig.getHealth()));
				pig.snapTo(helper.absoluteVec(new Vec3(6.5, 1, 4.5)));
			}
			if (t == hit + 20) {
				helper.assertTrue(level.getBlockState(beside).isAir(), "Le but n'a rien détruit");
				helper.assertFalse(level.getBlockState(foot).isAir(), "Appui du lanceur détruit");
			}
			if (t == hit + 85) helper.assertFalse(level.getBlockState(near).isAir(), "Démoli avant l'onde");
			if (t == hit + 285) {
				helper.assertTrue(level.getBlockState(near).isAir(), "Bloc à 30 blocs intact après les ondes");
				helper.assertFalse(level.getBlockState(far).isAir(), "Bloc à 56 blocs détruit");
				helper.assertTrue(player.getHealth() >= health[0], "Lanceur blessé");
				level.setBlockAndUpdate(far, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
				pig.discard();
			}
		});
	}

	/** Annuler pendant le concert : la démolition s'arrête et tous les effets partent. */
	@GameTest(maxTicks = MAX, environment = "arcanum:cosmic_goal_2")
	public void cosmicGoalCancel(GameTestHelper helper) {
		var level = helper.getLevel();
		var edge = helper.absolutePos(new net.minecraft.core.BlockPos(4, 3, 26));
		level.setBlockAndUpdate(edge, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		int[] pending = {0};
		scripted(helper, "cosmic_goal", 20, 90, LINGER, (player, t) -> {
			if (t == 80) {
				helper.assertTrue(SpellCaster.isActive(player) && Fx.entityCount(player.getUUID()) > 10, "Pas de concert");
				pending[0] = BulkEdits.pending();
				helper.assertTrue(pending[0] > 0, "Aucune démolition en cours");
				SpellCaster.active(player).cancel();
			}
			if (t == 84) {
				helper.assertTrue(BulkEdits.pending() < pending[0], "Démolition toujours en cours");
				helper.assertFalse(level.getBlockState(edge).isAir(), "Démolition au-delà de l'onde");
				level.setBlockAndUpdate(edge, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			}
		});
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:isolated")
	public void titanDrillCeiling(GameTestHelper helper) {
		for (int z = 0; z < 8; z++) for (int x = 0; x < 8; x++)
			helper.setBlock(x, 3, z, net.minecraft.world.level.block.Blocks.STONE);
		scripted(helper, "titan_drill", 5, 90, LINGER, (player, tick) -> {
			if (tick == 4) helper.assertFalse(SpellCaster.isActive(player), "Tir sous plafond dangereux");
		});
	}

	@GameTest(maxTicks = MAX, environment = "arcanum:isolated")
	public void titanDrillCancel(GameTestHelper helper) {
		scripted(helper, "titan_drill", 20, 90, LINGER, (player, tick) -> {
			if (tick == 12) {
				helper.assertTrue(SpellCaster.isActive(player), "Aucun tir à interrompre");
				SpellCaster.release(player, true);
				helper.assertFalse(SpellCaster.isActive(player), "Foreuse toujours active");
			}
			if (tick == 30) helper.assertTrue(Fx.entityCount(player.getUUID()) == 0, "Effets résiduels après annulation");
		});
	}


	/** Des blocs qui tombent (lancés par un sort) près du test ? */
	private static boolean blocksInFlight(GameTestHelper helper) {
		Vec3 c = helper.absoluteVec(new Vec3(4, 1, 4));
		return !helper.getLevel().getEntitiesOfClass(FallingBlockEntity.class, new AABB(c, c).inflate(SETTLE_RADIUS)).isEmpty();
	}
}
