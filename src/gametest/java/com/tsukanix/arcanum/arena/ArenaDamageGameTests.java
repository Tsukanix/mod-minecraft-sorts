package com.tsukanix.arcanum.arena;

import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.effect.ArcanumEffects;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellTiers;
import com.tsukanix.arcanum.spell.Wards;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;

/** Équilibrage du Colisée ({@link ArenaDamage}) : le tableau, les plafonds avec les vrais sorts, le centre des sorts ultimes, les limites. */
public class ArenaDamageGameTests {
	private static final Set<String> HARMLESS = Set.of("gust", "bloom", "mana_bulwark", "ward", "stasis", "runic_grapple", "afterimage", "mirror_palm", "life_thread", "first_dawn", "clear_rain", "twin_gates", "slow_hour", "wind_road", "heartwood_grove", "world_tree");
	/** Sorts qui se posent là où l'on regarde : viser les pieds. Au niveau du torse, le regard finit au sol bien derrière la cible. */
	private static final Set<String> GROUND = Set.of("starfall", "watchers", "amass", "cyclone", "void_maw", "stolen_sun", "stolen_moon", "cosmic_goal",
		"tempest_organ", "snare_rune", "frost_mines", "sky_whale", "zenith_column");
	private static final Set<String> LOT_ONE = Set.of("raised_rampart", "tidal_bore", "tempest_organ",
		"steel_fan", "water_lash", "wind_crescent", "snare_rune", "frost_mines", "rune_mill", "ink_doubles", "silence_chains", "falcon_shell", "copper_swarm", "oath_bell", "stone_cohort", "sky_whale", "zenith_column", "sealed_court");
	/** Ticks où l'adversaire est cloué par la Rune-piège. */
	private static int rooted;
	private static final float[][] RANGES = { {}, { 10, 22 }, { 20, 36 }, { 35, 67 }, { 75, 90 } };

	@GameTest
	public void pvpTable(GameTestHelper helper) {
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			for (Spell spell : SpellTiers.spells(tier)) {
				String id = spell.id().getPath();
				float percent = ArenaDamage.rule(spell).percent();
				if (HARMLESS.contains(id)) {
					helper.assertTrue(percent == 0, id + " ne doit pas blesser");
				} else {
					helper.assertTrue(percent >= RANGES[tier][0] && percent <= RANGES[tier][1], id + " (tier " + tier + ") : " + percent + " %");
				}
				helper.assertTrue(ArenaDamage.cap(spell, ArenaDamage.MOON_STRIDE) < ArenaRules.HEALTH, id + " tuerait d'un seul lancement");
			}
		}
		for (double radius : new double[] { 7.5, 11, 44, 102, 136 }) {
			helper.assertTrue(ArenaDamage.falloff(0, radius) == 1 && ArenaDamage.falloff(Math.min(3, radius * 0.12), radius) == 1, "Plein centre");
			helper.assertTrue(Math.abs(ArenaDamage.falloff(radius / 4, radius) - 0.5) < 0.01, "Au quart du rayon : la moitié");
			helper.assertTrue(Math.abs(ArenaDamage.falloff(radius, radius) - 0.1) < 0.01, "Au bord : un dixième");
		}
		ArenaDamage.table().forEach(line -> Arcanum.LOGGER.info("[tableau] {}", line));
		helper.succeed();
	}

	/** Un vrai lancement : à quelle distance est la cible, combien de temps on appuie. */
	private record Shot(String id, double distance, int hold) {
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_8")
	public void pvpCaps1(GameTestHelper helper) {
		caps(helper, new Shot("ember", 6, 32), new Shot("rime", 4, 130), new Shot("scarlet_shot", 6, 1), new Shot("apogee", 5, 42),
			new Shot("starfall", 8, 100), new Shot("thunder_lance", 12, 42), new Shot("watchers", 10, 200),
			new Shot("blade_dome", 6, 25), new Shot("rift", 10, 60), new Shot("annihilation", 15, 65), new Shot("singularity", 12, 25));
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_9")
	public void pvpCaps2(GameTestHelper helper) {
		caps(helper, new Shot("plunge", 5, 62), new Shot("amass", 10, 65), new Shot("abyss_orb", 8, 60),
			new Shot("thunder_dragon", 7, 32), new Shot("titan_drill", 40, 1), new Shot("spectral_colossus", 5, 1));
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_10")
	public void pvpCaps3(GameTestHelper helper) {
		caps(helper, new Shot("cyclone", 8, 120), new Shot("void_maw", 6, 22), new Shot("stolen_sun", 25, 60));
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_11")
	public void pvpCaps4(GameTestHelper helper) {
		caps(helper, new Shot("golden_stream", 8, 42), new Shot("sunpiercer", 60, 60), new Shot("stolen_moon", 25, 60), new Shot("cosmic_goal", 25, 30));
	}

	/** Premier lot des nouveaux sorts : un lancement complet vaut son plafond, à 0,5 point près (docs/FICHES-SORTS.md). La vague part de près : elle se brise au milieu de la piste. */
	@GameTest(maxTicks = 20000, environment = "arcanum:arena_19")
	public void pvpCaps5(GameTestHelper helper) {
		caps(helper, new Shot("raised_rampart", 14, 2), new Shot("tidal_bore", 6, 42), new Shot("tempest_organ", 15, 60));
	}

	/** Deuxième lot, tier 1 : mêmes règles ; la Rune-piège cloue 1,2 s au Colisée. */
	@GameTest(maxTicks = 20000, environment = "arcanum:arena_20")
	public void pvpCaps6(GameTestHelper helper) {
		rooted = 0;
		caps(helper, new Shot("steel_fan", 2, 1), new Shot("water_lash", 5, 1), new Shot("wind_crescent", 8, 1), new Shot("snare_rune", 6, 40));
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_21")
	public void pvpCaps7(GameTestHelper helper) {
		caps(helper, new Shot("frost_mines", 10, 42), new Shot("star_sigils", 15, 62));
	}

	/** Ultimes des raids : la cohorte charge dès qu'elle est debout. */
	@GameTest(maxTicks = 20000, environment = "arcanum:arena_ultimes_1")
	public void pvpCaps8(GameTestHelper helper) {
		caps(helper, new Shot("stone_cohort", 16, 52));
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_ultimes_3")
	public void pvpCaps9(GameTestHelper helper) {
		caps(helper, new Shot("sky_whale", 16, 63));
	}

	/** Derniers ultimes : la colonne reste sur sa cible, l'accusé lance quatre sorts dans le domaine. */
	@GameTest(maxTicks = 20000, environment = "arcanum:arena_ultimes_4")
	public void pvpCaps10(GameTestHelper helper) {
		caps(helper, new Shot("zenith_column", 16, 62));
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_ultimes_5")
	public void pvpCaps11(GameTestHelper helper) {
		caps(helper, new Shot("sealed_court", 10, 52));
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_lot4_1")
	public void pvpCaps12(GameTestHelper helper) {
		caps(helper, new Shot("rune_mill", 6, 84), new Shot("ink_doubles", 8, 1));
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_lot5_1")
	public void pvpCaps13(GameTestHelper helper) {
		caps(helper, new Shot("silence_chains", 8, 30), new Shot("falcon_shell", 15, 90));
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_lot5_2")
	public void pvpCaps14(GameTestHelper helper) {
		caps(helper, new Shot("copper_swarm", 8, 1));
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_lot5_3")
	public void pvpCaps15(GameTestHelper helper) {
		caps(helper, new Shot("oath_bell", 9, 20));
	}

	/** Au Colisée, l'Arbre du monde : 20 points de vie à un allié, trois secondes sans dégâts, rien pour l'adversaire, aucun arbre gardé. */
	@GameTest(maxTicks = 6000, environment = "arcanum:world_tree_3")
	public void pvpWorldTree(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		java.util.List<ServerPlayer> all = java.util.List.of(ArenaGameTests.player(helper), ArenaGameTests.player(helper), ArenaGameTests.player(helper), ArenaGameTests.player(helper));
		ServerPlayer a = all.getFirst();
		ServerPlayer[] who = new ServerPlayer[2];
		ServerLevel arena = server.getLevel(ArenaLevel.KEY);
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, PvpOptions.teams(5, false)), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecute(() -> ArenaGameTests.pick(a, "world_tree"))
			.thenExecuteAfter(ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5, () -> {
				who[0] = all.stream().filter(p -> Colosseum.allies(a, p)).findFirst().orElseThrow();
				who[1] = all.stream().filter(p -> p != a && !Colosseum.allies(a, p)).findFirst().orElseThrow();
				Mana.setInfinite(a, true);
				a.teleportTo(arena, 0.5, ColosseumPlan.FLOOR, 30.5, Set.of(), 180F, 0F, true);
				who[0].teleportTo(arena, 8.5, ColosseumPlan.FLOOR, 30.5, Set.of(), 0F, 0F, true);
				who[1].teleportTo(arena, -8.5, ColosseumPlan.FLOOR, 30.5, Set.of(), 0F, 0F, true);
				vulnerable(who[0]);
				vulnerable(who[1]);
				vulnerable(a);
			})
			.thenExecuteAfter(2, () -> {
				aim(a, new net.minecraft.world.phys.Vec3(0.5, ColosseumPlan.FLOOR, 16.5));
				helper.assertTrue(SpellCaster.press(a, ArenaGameTests.spell("world_tree")), "Arbre du monde ne part pas");
			})
			.thenExecuteAfter(62, () -> {
				who[0].setHealth(20);
				who[1].setHealth(20);
				SpellCaster.release(a, false);
			})
			.thenExecuteAfter(20, () -> {
				helper.assertTrue(who[0].getHealth() >= 40 && who[0].getHealth() <= 42, // le repos rend un point de temps en temps
					 "Vie de l'allié : " + who[0].getHealth());
				helper.assertTrue(who[1].getHealth() >= 20 && who[1].getHealth() <= 22, "Vie de l'adversaire : " + who[1].getHealth());
				helper.assertTrue(com.tsukanix.arcanum.spell.Wards.blessed(who[0]) && !com.tsukanix.arcanum.spell.Wards.blessed(who[1]), "Seul l'allié est protégé");
			})
			.thenExecuteAfter(60, () -> {
				helper.assertFalse(com.tsukanix.arcanum.spell.Wards.blessed(who[0]), "Trois secondes, pas plus");
				helper.assertTrue(com.tsukanix.arcanum.spell.WorldTree.near(arena, 0.5, 16.5, 200) == null, "Aucun arbre gardé sur une carte de combat");
			})
			.thenExecute(() -> {
				Colosseum.stop(server);
				all.forEach(p -> server.getPlayerList().remove(p));
			})
			.thenSucceed();
	}

	/** Au Colisée : Fil de vie rend 12 points en 160 ticks à un allié ; une Paume-miroir réussie n'attend plus que 20 ticks. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_22")
	public void pvpSupport(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		java.util.List<ServerPlayer> all = java.util.List.of(ArenaGameTests.player(helper), ArenaGameTests.player(helper), ArenaGameTests.player(helper), ArenaGameTests.player(helper));
		ServerPlayer a = all.getFirst();
		ServerPlayer[] who = new ServerPlayer[2];
		ServerLevel arena = server.getLevel(ArenaLevel.KEY);
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, PvpOptions.teams(5, false)), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecute(() -> ArenaGameTests.pick(a, "life_thread", "mirror_palm"))
			.thenExecuteAfter(ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5, () -> {
				who[0] = all.stream().filter(p -> Colosseum.allies(a, p)).findFirst().orElseThrow();
				who[1] = all.stream().filter(p -> p != a && !Colosseum.allies(a, p)).findFirst().orElseThrow();
				Mana.setInfinite(a, true);
				a.teleportTo(arena, 0.5, ColosseumPlan.FLOOR, 30.5, Set.of(), 180F, 0F, true);
				who[0].teleportTo(arena, 0.5, ColosseumPlan.FLOOR, 22.5, Set.of(), 0F, 0F, true);
				vulnerable(who[0]);
				vulnerable(a);
			})
			.thenExecuteAfter(2, () -> {
				who[0].hurtServer(arena, arena.damageSources().indirectMagic(who[1], who[1]), 1); // la vie rendue par le repos repart de zéro
				who[0].setHealth(20);
				aim(a, who[0].getBoundingBox().getCenter());
				helper.assertTrue(SpellCaster.press(a, ArenaGameTests.spell("life_thread")), "Fil de vie ne part pas");
			})
			.thenExecuteAfter(156, () -> { // à 160 ticks, le repos rendrait déjà un point
				float health = who[0].getHealth();
				Arcanum.LOGGER.info("[plafond] Fil de vie : 20 -> {}", health);
				helper.assertTrue(Math.abs(health - 31.25) <= 0.1, "Vie de l'allié : " + health + " au lieu de 31,25 (15 battements sur 16)");
				SpellCaster.release(a, false);
				helper.assertTrue(SpellCaster.press(a, ArenaGameTests.spell("mirror_palm")), "Paume-miroir ne part pas");
			})
			.thenExecuteAfter(3, () -> {
				var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(net.minecraft.world.entity.EntityTypes.ARROW, arena);
				arrow.setPos(0.5, ColosseumPlan.FLOOR + 1.2, 27);
				arrow.setOwner(who[1]);
				arrow.setDeltaMovement(0, 0, 2);
				arena.addFreshEntity(arrow);
			})
			.thenExecuteAfter(20, () -> {
				int left = Colosseum.cooldownLeft(a, ArenaGameTests.spell("mirror_palm"));
				float health = a.getHealth();
				Colosseum.stop(server);
				all.forEach(p -> server.getPlayerList().remove(p));
				helper.assertTrue(left <= 20, "Recharge : encore " + left + " ticks");
				helper.assertTrue(health == 60, "La flèche est renvoyée : " + health);
			})
			.thenSucceed();
	}

	/** Aube première au Colisée : bouclier de 6 pendant 200 ticks pour un allié, aucun soin. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_ultimes_2")
	public void pvpDawn(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		java.util.List<ServerPlayer> all = java.util.List.of(ArenaGameTests.player(helper), ArenaGameTests.player(helper), ArenaGameTests.player(helper), ArenaGameTests.player(helper));
		ServerPlayer a = all.getFirst();
		ServerPlayer[] who = new ServerPlayer[2];
		ServerLevel arena = server.getLevel(ArenaLevel.KEY);
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, PvpOptions.teams(5, false)), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecute(() -> ArenaGameTests.pick(a, "first_dawn"))
			.thenExecuteAfter(ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5, () -> {
				who[0] = all.stream().filter(p -> Colosseum.allies(a, p)).findFirst().orElseThrow();
				who[1] = all.stream().filter(p -> p != a && !Colosseum.allies(a, p)).findFirst().orElseThrow();
				Mana.setInfinite(a, true);
				a.teleportTo(arena, 0.5, ColosseumPlan.FLOOR, 30.5, Set.of(), 180F, 0F, true);
				who[0].teleportTo(arena, 0.5, ColosseumPlan.FLOOR, 22.5, Set.of(), 0F, 0F, true);
				who[1].teleportTo(arena, 5.5, ColosseumPlan.FLOOR, 24.5, Set.of(), 0F, 0F, true);
				vulnerable(who[0]);
				vulnerable(who[1]);
				vulnerable(a);
			})
			.thenExecuteAfter(2, () -> helper.assertTrue(SpellCaster.press(a, ArenaGameTests.spell("first_dawn")), "Aube première ne part pas"))
			.thenExecuteAfter(75, () -> {
				who[0].hurtServer(arena, arena.damageSources().indirectMagic(who[1], who[1]), 1); // la vie rendue par le repos repart de zéro
				who[1].hurtServer(arena, arena.damageSources().indirectMagic(who[0], who[0]), 1);
				who[0].setHealth(20);
				who[1].setHealth(20);
			})
			.thenExecuteAfter(8, () -> {
				helper.assertTrue(who[0].getAbsorptionAmount() == 6 && who[1].getAbsorptionAmount() == 0, "Bouclier : " + who[0].getAbsorptionAmount() + " / " + who[1].getAbsorptionAmount());
				helper.assertTrue(who[0].getHealth() == 20, "Pas de soin");
			})
			.thenExecuteAfter(100, () -> { // le repos rend de la vie après un moment sans coup : un coup nul le retarde
				for (int i = 0; i < 2; i++) {
					float before = who[i].getHealth();
					who[i].hurtServer(arena, arena.damageSources().indirectMagic(who[1 - i], who[1 - i]), 1);
					who[i].setHealth(before);
				}
			})
			.thenExecuteAfter(100, () -> {
				float health = who[0].getHealth();
				float other = who[1].getHealth();
				float shield = who[0].getAbsorptionAmount();
				Arcanum.LOGGER.info("[plafond] Aube première : 20 -> {} (adversaire {})", health, other);
				Colosseum.stop(server);
				all.forEach(p -> server.getPlayerList().remove(p));
				helper.assertTrue(health == 20, "Aucun soin : " + health);
				helper.assertTrue(other == 20, "L'adversaire n'est pas soigné : " + other);
				helper.assertTrue(shield == 0, "Le bouclier s'en va : " + shield);
			})
			.thenSucceed();
	}

	/** Chaque sort, lancé pour de vrai sur un adversaire immobile : il blesse, et jamais plus que son plafond. */
	private static void caps(GameTestHelper helper, Shot... shots) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel arena = server.getLevel(ArenaLevel.KEY);
		ServerPlayer a = ArenaGameTests.player(helper);
		ServerPlayer b = ArenaGameTests.player(helper);
		int[] at = { 0, 0, 0 }; // sort, tick dans ce sort, ticks depuis sa fin
		float[] health = { 0, 0 }; // dernière vie vue, total perdu
		StringBuilder problems = new StringBuilder();
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, 10), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Colosseum.fights(a) && Colosseum.fights(b)))
			.thenExecute(() -> {
				ArenaGameTests.pick(a, java.util.Arrays.stream(shots).map(Shot::id).toArray(String[]::new));
				ArenaGameTests.pick(b);
			})
			.thenExecuteAfter(ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5, () -> {
				Mana.setInfinite(a, true);
				vulnerable(b);
			})
			.thenWaitUntil(() -> {
				if (at[0] < shots.length && play(arena, a, b, shots[at[0]], at, health)) {
					Shot s = shots[at[0]];
					float cap = ArenaDamage.cap(ArenaGameTests.spell(s.id), 1);
					Arcanum.LOGGER.info("[plafond] {} : {} sur {} (à {} blocs)", s.id, health[1], cap, s.distance);
					if (s.id.equals("titan_drill") && health[1] < cap - 0.05F) {
						problems.append("titan_drill trop faible au bord ").append(health[1]).append(" ; ");
					}
					if (LOT_ONE.contains(s.id) && health[1] < cap - 0.5F) {
						problems.append(s.id).append(" trop faible ").append(health[1]).append(" ; ");
					}
					if (health[1] <= 0 || health[1] > cap + 0.05F) {
						problems.append(s.id).append(' ').append(health[1]).append(" / ").append(cap).append(" ; ");
					}
					if (s.id.equals("snare_rune") && Math.abs(rooted - 24) > 1) {
						problems.append("cloué ").append(rooted).append(" ticks ; ");
					}
					at[0]++;
					at[1] = 0;
					at[2] = 0;
				}
				helper.assertTrue(at[0] >= shots.length, "En cours");
			})
			.thenExecute(() -> {
				// Avant de vérifier : une partie laissée ouverte ferait échouer les tests suivants.
				Colosseum.stop(server);
				server.getPlayerList().remove(a);
				server.getPlayerList().remove(b);
				helper.assertTrue(problems.isEmpty(), "Hors plafond, ou sans effet : " + problems);
			})
			.thenSucceed();
	}

	/** Un tick de ce lancement ; vrai quand il est fini et que ses suites (feu compris) sont passées. */
	private static boolean play(ServerLevel arena, ServerPlayer a, ServerPlayer b, Shot s, int[] at, float[] health) {
		int t = at[1]++;
		if (t == 0) {
			a.teleportTo(arena, 0.5, ColosseumPlan.FLOOR, 30.5, Set.of(), 180F, 0F, true);
			b.clearFire();
			b.setHealth(b.getMaxHealth());
			health[0] = b.getHealth();
			health[1] = 0;
		}
		if (s.id.equals("tidal_bore") && t > s.hold) {
			// Sauf dans la vague, qui frappe en portant. Un joueur de test n'a pas de client : on fait ce que ferait le sien.
			Vec3 v = b.getDeltaMovement();
			b.setPos(b.getX() + v.x, b.getY(), b.getZ() + v.z);
			b.setDeltaMovement(v.scale(0.6));
		} else {
			b.teleportTo(arena, 0.5, ColosseumPlan.FLOOR, 30.5 - s.distance, Set.of(), 0F, 0F, true); // immobile, quoi qu'il arrive
		}
		if (s.id.equals("snare_rune") && b.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == 0) {
			rooted++;
		}
		float now = b.getHealth();
		health[1] += Math.max(0, health[0] - now);
		health[0] = now;
		// Mines de givre : entre deux mines, pour que les deux partent.
		aim(a, b.position().add(0, GROUND.contains(s.id) ? 0.1 : 1.0, s.id.equals("frost_mines") ? 2.2 : 0));
		if (s.id.equals("titan_drill")) {
			a.setYRot(a.getYRot() + 20); // cible à 14 blocs de l'axe : plein effet quand même
		}
		if (s.id.equals("amass") && t < s.hold) {
			a.setXRot(-45); // l'Amas ne commence qu'en regardant vers le ciel ; on vise la cible au relâchement
		}
		if (s.id.startsWith("stolen") && t < s.hold) {
			ArenaGameTests.look(a, s.id);
		}
		if (s.id.equals("rift")) {
			a.setYRot(a.getYRot() + (t / 5 % 2 == 0 ? -12 : 12));
		}
		Spell spell = ArenaGameTests.spell(s.id);
		if (t == 1 || s.id.equals("scarlet_shot") && (t == 6 || t == 11)) {
			if (!SpellCaster.press(a, spell)) {
				throw new IllegalStateException(s.id + " ne part pas");
			}
		}
		if (t > 1 && SpellCaster.isActive(a) && switch (s.id) {
			case "rift" -> t >= 10 && t < 40 && t % 5 == 2;
			case "sunpiercer" -> true;
			case "spectral_colossus" -> t % 20 == 0;
			case "blade_dome" -> t == 10;
			case "raised_rampart" -> t == 20;
			default -> false;
		}) {
			SpellCaster.secondary(a);
		}
		if (s.id.equals("oath_bell") && t >= 24 && t <= 64 && t % 8 == 0) { // il frappe la cloche jusqu'à la remplir
			vulnerable(a);
			a.damageCooldownTime = 0;
			a.hurtServer(arena, arena.damageSources().playerAttack(b), 12);
		}
		if (t == 96 && s.id.equals("stone_cohort") || t == 24 && s.id.equals("copper_swarm")) {
			SpellCaster.ability(a);
		}
		if (s.id.equals("sealed_court") && t >= 80 && t <= 200 && t % 20 == 0) {
			com.tsukanix.arcanum.spell.impl.SealedCourtSpell.noted(b); // l'accusé lance un sort
		}
		if (t == 1 + s.hold && spell.mode() != CastMode.TAP) {
			SpellCaster.release(a, false);
		}
		return t > s.hold + 20 && !SpellCaster.isActive(a) && ++at[2] > 160;
	}

	private static void aim(ServerPlayer a, Vec3 target) {
		Vec3 to = target.subtract(a.getEyePosition()).normalize();
		a.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
		a.setYHeadRot(a.getYRot()); // porté par une créature, un joueur de test ne la tourne pas seul
		a.setXRot((float) -Math.toDegrees(Math.asin(to.y)));
	}

	/** Plafond par lancement (feu et Pas lunaire compris), soin lent, Égide, Rempart, et rien de changé pour qui n'est pas en partie. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_14")
	public void pvpLimits(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerPlayer a = ArenaGameTests.player(helper);
		ServerPlayer b = ArenaGameTests.player(helper);
		Spell ember = ArenaGameTests.spell("ember");
		Spell sun = ArenaGameTests.spell("stolen_sun");
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, 10), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Colosseum.fights(a) && Colosseum.fights(b)))
			.thenExecuteAfter(ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5, () -> {
				vulnerable(b);
				ArenaDamage.Cast cast = Colosseum.castStarted(a, ember);
				lost(helper, b, 4.2F, "Boule de feu à moitié", () -> Colosseum.strike(cast, a, b, ember, 5));
				lost(helper, b, 1, "Son feu compte", () -> burn(b));
				lost(helper, b, 7.4F, "Le reste du plafond", () -> Colosseum.strike(cast, a, b, ember, 100));
				lost(helper, b, 0, "Plafond atteint, feu compris", () -> burn(b));
				lost(helper, b, 0, "Plafond atteint", () -> Colosseum.strike(cast, a, b, ember, 100));
				lost(helper, b, 8.4F, "Nouveau lancement", () -> Colosseum.strike(Colosseum.castStarted(a, ember), a, b, ember, 10));
				helper.assertTrue(b.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING) == false, "Un sort de tier 1 n'est pas annoncé");
				for (double[] at : new double[][] { { 0, 54 }, { 3, 54 }, { 34, 27 }, { 136, 5.4 } }) {
					lost(helper, b, (float) at[1], "Soleil volé à " + at[0] + " blocs",
						() -> Colosseum.blast(Colosseum.castStarted(a, sun), a, b, sun, 1, at[0], 136));
				}
				helper.assertTrue(a.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "Le lanceur d'un sort ultime doit briller");
				a.addEffect(new MobEffectInstance(ArcanumEffects.MOON_STRIDE, 200));
				lost(helper, b, 10.5F, "Pas lunaire : +25 %", () -> Colosseum.strike(Colosseum.castStarted(a, ember), a, b, ember, 10));
				lost(helper, b, 54, "Pas lunaire : jamais plus de 90 %", () -> Colosseum.blast(Colosseum.castStarted(a, sun), a, b, sun, 1, 0, 136));
				a.removeEffect(ArcanumEffects.MOON_STRIDE);
				helper.assertTrue(Colosseum.stasisTicks(a, 120) == 40 && Colosseum.gustDistance(a, 100) == 25, "Stase 2 s, Bourrasque 25 blocs");
				helper.assertTrue(Colosseum.canBeSaved(b), "Rempart : une fois par vie");
				Colosseum.saved(b);
				helper.assertFalse(Colosseum.canBeSaved(b), "Rempart : pas deux fois");
				b.setHealth(30);
				Wards.raise(b, 0x5CE6F0);
			})
			.thenExecuteAfter(110, () -> helper.assertTrue(Wards.has(b), "Égide encore là après 5,5 s"))
			.thenExecuteAfter(35, () -> helper.assertTrue(b.getHealth() == 30, "Pas encore de soin : " + b.getHealth()))
			.thenExecuteAfter(85, () -> helper.assertTrue(Wards.has(b), "Égide encore là après 11,5 s"))
			.thenExecuteAfter(15, () -> {
				helper.assertFalse(Wards.has(b), "Égide finie après 12 s");
				helper.assertTrue(b.getHealth() > 31 && b.getHealth() < 40, "Soin lent après 8 s : " + b.getHealth());
				helper.assertFalse(ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(b, b.level().damageSources().indirectMagic(a, a), 100F), "Mort refusée");
			})
			.thenExecuteAfter(ArenaRules.RESPAWN_TICKS + 5, () -> {
				helper.assertTrue(Colosseum.canBeSaved(b), "Nouvelle vie : le Rempart peut sauver de nouveau");
				Colosseum.stop(server);
				helper.assertTrue(Colosseum.castStarted(a, sun) == null && !Colosseum.decides(b), "Hors partie : dégâts normaux");
				helper.assertTrue(Colosseum.stasisTicks(a, 120) == 120 && Colosseum.gustDistance(a, 100) == 100 && Colosseum.wardTicks(a, 600) == 600
					&& Colosseum.moonStride(a, b, 2) == 2 && Colosseum.canBeSaved(b), "Hors partie : rien ne change");
				server.getPlayerList().remove(a);
				server.getPlayerList().remove(b);
			})
			.thenSucceed();
	}

	/** Ce qu'un vrai client annonce en arrivant dans l'arène ; sans cela, Minecraft refuse tous les dégâts. */
	private static void vulnerable(ServerPlayer p) {
		p.getAbilities().invulnerable = false;
		p.hasChangedDimension();
		p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
	}

	private static void burn(ServerPlayer p) {
		p.damageCooldownTime = 0;
		p.hurtServer(p.level(), p.level().damageSources().onFire(), 1);
	}

	private static void lost(GameTestHelper helper, ServerPlayer p, float expected, String what, Runnable action) {
		p.setHealth(p.getMaxHealth());
		action.run();
		float lost = p.getMaxHealth() - p.getHealth();
		helper.assertTrue(Math.abs(lost - expected) < 0.02, what + " : " + lost + " au lieu de " + expected);
	}
}
