package com.tsukanix.arcanum.spell;

import static com.tsukanix.arcanum.spell.LotOneGameTests.TICK;
import static com.tsukanix.arcanum.spell.LotOneGameTests.lost;
import static com.tsukanix.arcanum.spell.LotOneGameTests.near;
import static com.tsukanix.arcanum.spell.LotOneGameTests.particles;
import static com.tsukanix.arcanum.spell.LotOneGameTests.timer;
import static com.tsukanix.arcanum.spell.UltimatesGameTests.foe;
import static com.tsukanix.arcanum.spell.UltimatesGameTests.mortal;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.Fx;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.LotOneGameTests.Stage;
import com.tsukanix.arcanum.spell.impl.CopperSwarmSpell;
import com.tsukanix.arcanum.spell.impl.HeartwoodGroveSpell;
import com.tsukanix.arcanum.spell.impl.OathBellSpell;
import com.tsukanix.arcanum.spell.impl.SilenceChainsSpell;
import com.tsukanix.arcanum.spell.impl.SlowHourSpell;
import com.tsukanix.arcanum.spell.impl.StormRegaliaSpell;
import com.tsukanix.arcanum.spell.impl.WindRoadSpell;
import com.tsukanix.arcanum.summon.Summon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Cinquième lot, tier 3 (docs/FICHES-SORTS.md, n° 15 à 21 et 23). Les chiffres vérifiés sont ceux des fiches, hors Colisée. */
public class LotFiveGameTests {
	private static void quiet(Stage s) {
		s.helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets : " + Fx.entityCount(s.caster.getUUID()));
		s.helper.assertFalse(SpellCaster.isActive(s.caster), "Le sort continue");
		s.helper.assertTrue(SpellCaster.background(s.caster).isEmpty(), "Le sort continue derrière");
		near(s.helper, s.caster.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.1, 0.001, "Vitesse du lanceur");
		s.helper.assertTrue(summons(s).isEmpty(), "Une créature du sort reste");
		s.helper.assertTrue(SilenceChainsSpell.silent() == 0 && SlowHourSpell.open() == 0 && OathBellSpell.down() == 0, "Un sort retient encore quelqu'un");
	}

	private static List<Summon> summons(Stage s) {
		return s.level.getEntitiesOfClass(Summon.class, new AABB(s.o).inflate(90), Entity::isAlive);
	}

	/** Son dernier lancement, qu'il soit devant ou derrière un autre sort. */
	private static SpellContext cast(Stage s) {
		SpellContext ctx = SpellCaster.active(s.caster);
		return ctx != null ? ctx : SpellCaster.background(s.caster).iterator().next();
	}

	private static void log(String what, float lost, int most) {
		Arcanum.LOGGER.info("[lot5] {} : {} points, {} particules au plus, pire tick {} ms, moyen {} ms", what, lost, most, TICK[1] / 1e6, TICK[2] / 1e6 / Math.max(1, TICK[3]));
	}

	private static float hurt(ServerPlayer p, LivingEntity by, float amount) {
		float before = p.getHealth();
		p.damageCooldownTime = 0;
		p.hurtServer(p.level(), p.level().damageSources().mobAttack(by), amount);
		return before - p.getHealth();
	}

	private static Arrow arrow(Stage s, Entity by, double x, double y, double z, double speed) {
		Arrow a = new Arrow(EntityTypes.ARROW, s.level);
		s.put(a, x, y, z);
		a.setOwner(by);
		a.setNoGravity(true);
		a.setDeltaMovement(0, 0, speed);
		s.level.addFreshEntity(a);
		s.spawned.add(a);
		return a;
	}

	/** Un joueur de test n'a pas de client : on fait ici ce que ferait le sien. */
	private static void walk(ServerPlayer p) {
		Vec3 v = p.getDeltaMovement();
		p.setPos(p.position().add(v));
	}

	private static void again(Stage s, LivingEntity e) {
		SpellCaster.clearCooldowns(s.caster);
		Combat.reset(e);
		e.setHealth(e.getMaxHealth());
	}

	// ------------------------------------------------------------------ Chaînes du silence

	/** Six chaînes, sorts refusés à t60, permis à t90, marque ; parti à t16 : rien ; cadenas brisé : libre tout de suite. */
	@GameTest(maxTicks = 1600, environment = "arcanum:lot5_1")
	public void silenceChains(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		ServerPlayer[] p = { null };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				p[0] = foe(s, 0.5, 10.5);
				s.spawned.add(p[0]);
				p[0].getFoodData().setFoodLevel(10);
				particles(s.caster);
				timer();
			}
			if (k == 0 || k == 200 || k == 400) {
				s.look(s.at(0.5, 1, 10.5));
				s.press(Spells.SILENCE_CHAINS);
			}
			if (k >= 0 && k <= 100) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 60) {
				near(helper, lost(p[0]), 60, 0.5, "Six chaînes");
				near(helper, p[0].getAttributeValue(Attributes.MOVEMENT_SPEED), 0, 0.001, "Cloué");
				helper.assertFalse(SpellCaster.press(p[0], Spells.EMBER), "Aucun sort sous les chaînes");
			}
			if (k == 91) {
				log("chaînes", lost(p[0]), most[0]);
				helper.assertTrue(Combat.has(p[0], Mark.MARKED), "Marqué à la fin");
				helper.assertTrue(SpellCaster.press(p[0], Spells.EMBER), "Les sorts reviennent");
				SpellCaster.cancelAll(p[0]);
				helper.assertTrue(most[0] <= 90, "Particules par tick : " + most[0]);
			}
			if (k == 150) {
				quiet(s);
				again(s, p[0]);
			}
			if (k == 216) {
				s.put(p[0], 6.5, 0, 10.5);
			}
			if (k == 300) {
				near(helper, lost(p[0]), 0, 0, "Parti avant que le cercle se fige... ou juste après");
				again(s, p[0]);
				s.put(p[0], 0.5, 0, 10.5);
			}
			if (k == 440) {
				helper.assertTrue(SilenceChainsSpell.forbids(p[0]), "Tenu");
				Summon lock = summons(s).getFirst();
				lock.hurtServer(s.level, s.level.damageSources().mobAttack(s.dummy(8.5, 0, 20.5)), 15);
			}
			if (k == 442) {
				helper.assertFalse(SilenceChainsSpell.forbids(p[0]), "Le cadenas brisé le libère");
				near(helper, p[0].getAttributeValue(Attributes.MOVEMENT_SPEED), 0.1, 0.001, "Il remarche");
			}
			if (k == 500) {
				quiet(s);
				GameTestSupport.remove(helper, p[0]);
			}
			return k == 500;
		});
	}

	// ------------------------------------------------------------------ Obus-faucon

	/** Guidé sur une cible à 90° : 65 et brûlure ; lâché : raté ; 6 dégâts l'abattent sans explosion. */
	@GameTest(maxTicks = 1800, environment = "arcanum:lot5_2")
	public void falconShell(GameTestHelper helper) {
		Stage s = new Stage(helper, 45);
		boolean[] burning = { false };
		Zombie[] z = { null };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 38.5);
				particles(s.caster);
				timer();
			}
			if (k == 0 || k == 250 || k == 500) {
				s.look(s.at(20, 2.5, 0.5));
				s.press(Spells.FALCON_SHELL);
			}
			if (k >= 0 && k < 140) {
				if (k > 12) {
					s.look(z[0].getBoundingBox().getCenter());
				}
				most[0] = Math.max(most[0], particles(s.caster));
				burning[0] |= Combat.has(z[0], Mark.BURNING);
				if (lost(z[0]) == 0) {
					s.put(z[0], 0.5, 0, 38.5);
				}
			}
			if (k == 30) {
				near(helper, s.caster.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.05, 0.002, "Au ralenti en guidant");
			}
			if (k == 145) {
				log("faucon", lost(z[0]), most[0]);
				near(helper, lost(z[0]), 65, 0.5, "Plein effet au contact");
				helper.assertTrue(burning[0], "Brûlure");
				int holes = 0;
				for (int x = -11; x <= 11; x++) {
					for (int y = -4; y < 0; y++) {
						for (int d = 25; d <= 45; d++) {
							holes += y == -1 && s.level.getBlockState(s.o.offset(x, y, d)).isAir() ? 1 : 0;
						}
					}
				}
				helper.assertTrue(holes <= 60, "Cratère : " + holes);
				helper.assertTrue(most[0] <= 120, "Particules par tick : " + most[0]);
				quiet(s);
				again(s, z[0]);
			}
			if (k == 264) {
				SpellCaster.release(s.caster, false);
			}
			if (k == 420) {
				near(helper, lost(z[0]), 0, 0, "Sans guider : raté");
				quiet(s);
				again(s, z[0]);
			}
			if (k == 520) {
				Summon bird = summons(s).getFirst();
				bird.hurtServer(s.level, s.level.damageSources().mobAttack(z[0]), 6);
			}
			if (k == 525) {
				helper.assertFalse(SpellCaster.isActive(s.caster), "Abattu");
				near(helper, lost(z[0]), 0, 0, "Pas d'explosion");
			}
			if (k == 560) {
				quiet(s);
			}
			return k == 560;
		});
	}

	// ------------------------------------------------------------------ Essaim de cuivre

	/** Quatre flèches : quatre insectes perdus. Q avec huit : huit coups en moins de 60 ticks. Rien à la fin. */
	@GameTest(maxTicks = 1600, environment = "arcanum:lot5_3")
	public void copperSwarm(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Zombie[] z = { null };
		int[] most = { 0, 0 };
		SpellContext[] ctx = { null };
		Arrow[] shots = new Arrow[4];
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 14.5);
				particles(s.caster);
				timer();
			}
			if (k == 0 || k == 330) {
				s.look(z[0].getBoundingBox().getCenter());
				s.press(Spells.COPPER_SWARM);
				ctx[0] = cast(s);
			}
			if (k >= 1) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k >= 30 && k < 70 && k % 10 == 0) {
				shots[(k - 30) / 10] = arrow(s, z[0], 0.5, 1.2, 11.5, -1.2);
			}
			if (k == 90) {
				helper.assertTrue(CopperSwarmSpell.left(ctx[0]) == 4, "Un insecte par flèche : il en reste " + CopperSwarmSpell.left(ctx[0]));
				for (Arrow a : shots) {
					helper.assertFalse(a.isAlive() && a.getZ() < s.o.getZ() + 1.5, "Une flèche a passé");
				}
			}
			if (k == 262) {
				helper.assertTrue(CopperSwarmSpell.left(ctx[0]) == 0 || !SpellCaster.isActive(s.caster), "L'essaim s'éteint");
			}
			if (k == 300) {
				near(helper, lost(z[0]), 0, 0, "Rien envoyé, rien piqué");
				quiet(s);
				again(s, z[0]);
			}
			if (k >= 330) {
				s.put(z[0], 0.5, 0, 14.5);
				most[1]++;
			}
			if (k == 350) {
				helper.assertTrue(CopperSwarmSpell.left(ctx[0]) == 8, "Huit insectes");
				SpellCaster.ability(s.caster);
			}
			if (k == 410) {
				log("essaim", lost(z[0]), most[0]);
				near(helper, lost(z[0]), 80, 0.5, "Huit piqûres en moins de 60 ticks");
				helper.assertTrue(most[0] <= 50, "Particules par tick : " + most[0]);
			}
			if (k == 450) {
				quiet(s);
			}
			return k == 450;
		});
	}

	// ------------------------------------------------------------------ Heure lente

	/** Flèche à 2 blocs par tick : un quart dedans, tout à la sortie. Ralentis de 40 % à l'entrée, arrêtés après 4 s, sans saut ni ruée ; tout est rendu. */
	@GameTest(maxTicks = 900, environment = "arcanum:lot5_4")
	public void slowHour(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		Arrow[] a = { null, null };
		double[] was = { 0, 0 };
		Zombie[] z = { null };
		ServerPlayer[] p = { null };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(5.5, 0, 4.5);
				was[1] = z[0].getAttributeValue(Attributes.MOVEMENT_SPEED);
				p[0] = foe(s, -4.5, 4.5);
				s.spawned.add(p[0]);
				particles(s.caster);
				timer();
				s.press(Spells.SLOW_HOUR);
			}
			if (k >= 1 && k < 190) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 30) {
				helper.assertTrue(SlowHourSpell.open() == 1, "Ouverte");
				near(helper, z[0].getAttributeValue(Attributes.MOVEMENT_SPEED) / was[1], 0.56, 0.05, "Monstre à l'entrée");
				near(helper, p[0].getAttributeValue(Attributes.MOVEMENT_SPEED), 0.056, 0.005, "Joueur ennemi à l'entrée");
				near(helper, s.caster.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.1, 0.001, "Le lanceur garde sa vitesse");
				helper.assertTrue(SlowHourSpell.drags(p[0]) && !SlowHourSpell.drags(s.caster), "Seules les charges ennemies traînent");
				a[0] = arrow(s, z[0], 2.5, 1.5, 38.5, -2);
				a[1] = arrow(s, s.caster, -2.5, 1.5, -5.5, 2);
			}
			if (k == 34) {
				helper.assertTrue(!a[1].isAlive() || a[1].getZ() > s.o.getZ() + 1.5, "La flèche du lanceur file");
				was[0] = a[0].getZ();
			}
			if (k == 44) {
				near(helper, (was[0] - a[0].getZ()) / 10, 0.5, 0.06, "Flèche ennemie dans la zone");
			}
			if (k == 112) {
				near(helper, z[0].getAttributeValue(Attributes.MOVEMENT_SPEED), 0, 0.001, "Monstre arrêté");
				near(helper, p[0].getAttributeValue(Attributes.MOVEMENT_SPEED), 0, 0.001, "Joueur ennemi arrêté");
				near(helper, p[0].getAttributeValue(Attributes.JUMP_STRENGTH), 0, 0.001, "Aucun saut");
				Mana.setInfinite(p[0], true);
				helper.assertFalse(SpellCaster.press(p[0], Spells.AFTERIMAGE), "Aucune ruée");
				helper.assertFalse(Defense.dodge(p[0]), "Aucune esquive");
			}
			if (k == 145) {
				Arcanum.LOGGER.info("[lot5] flèche à la fin : {} {}", a[0].isAlive(), a[0].getDeltaMovement());
				near(helper, a[0].getDeltaMovement().length(), 2, 0.35, "Elle reprend toute sa vitesse");
			}
			if (k == 160) {
				near(helper, z[0].getAttributeValue(Attributes.MOVEMENT_SPEED), was[1], 0.001, "Monstre rendu");
				near(helper, p[0].getAttributeValue(Attributes.MOVEMENT_SPEED), 0.1, 0.001, "Joueur rendu");
				helper.assertTrue(p[0].getAttributeValue(Attributes.JUMP_STRENGTH) > 0.4, "Le saut est rendu");
				log("heure lente", 0, most[0]);
				helper.assertTrue(most[0] <= 120, "Particules par tick : " + most[0]);
			}
			if (k == 190) {
				quiet(s);
				GameTestSupport.remove(helper, p[0]);
			}
			return k == 190;
		});
	}

	// ------------------------------------------------------------------ Parure d'orage

	/** Un bond de 14 blocs en 6 ticks, puis cinq bonds sur une cible : 75, le sixième refusé ; −20 % reçus, pas de chute. */
	@GameTest(maxTicks = 1200, environment = "arcanum:lot5_5")
	public void stormRegalia(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		Zombie[] z = { null };
		int[] most = { 0 };
		SpellContext[] ctx = { null };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(6.5, 0, 25.5);
				mortal(s.caster);
				s.caster.getFoodData().setFoodLevel(10);
				particles(s.caster);
				timer();
			}
			if (k == 0 || k == 320) {
				s.put(s.caster, 0.5, 0, 0.5);
				s.caster.setDeltaMovement(Vec3.ZERO);
				s.press(Spells.STORM_REGALIA);
				ctx[0] = cast(s);
			}
			if (k > 0) {
				walk(s.caster);
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 20) {
				near(helper, hurt(s.caster, z[0], 10), 8, 0.05, "Un cinquième de moins");
				s.look(s.at(0.5, 1.62, 40));
				SpellCaster.secondary(s.caster);
				SpellCaster.secondary(s.caster);
				helper.assertTrue(StormRegaliaSpell.leaps(ctx[0]) == 1, "Un bond à la fois");
			}
			if (k == 27) {
				near(helper, s.caster.getZ() - s.o.getZ() - 0.5, 14, 0.6, "Bond de 14 blocs en 6 ticks");
				s.caster.fallDistance = 20;
			}
			if (k == 29) {
				near(helper, s.caster.fallDistance, 0, 0.5, "La chute est oubliée");
			}
			if (k == 215) {
				near(helper, s.caster.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.07, 0.002, "Ralenti à la fin");
			}
			if (k == 260) {
				quiet(s);
				again(s, z[0]);
				s.put(z[0], 0.5, 0, 9.5);
			}
			if (k > 320) {
				s.put(z[0], 0.5, 0, 9.5);
			}
			if (k > 334 && k < 440 && k % 14 == 0) {
				s.look(z[0].getBoundingBox().getCenter());
				SpellCaster.secondary(s.caster);
			}
			if (k == 440) {
				log("parure", lost(z[0]), most[0]);
				near(helper, lost(z[0]), 75, 0.5, "Cinq bonds, cinq coups");
				helper.assertTrue(most[0] <= 110, "Particules par tick : " + most[0]);
			}
			if (k == 470) {
				quiet(s);
			}
			return k == 470;
		});
	}

	// ------------------------------------------------------------------ Route des vents

	/** Regarder un peu vers le bas ne l'enterre pas : elle se pose et court sur le sol. */
	@GameTest(maxTicks = 700, environment = "arcanum:lot5_19")
	public void windRoadStaysAboveGround(GameTestHelper helper) {
		Stage s = new Stage(helper, 80);
		s.run(t -> {
			if (t == 5) {
				s.look(s.at(0.5, 0, 6));
				s.press(Spells.WIND_ROAD);
			}
			if (t == 60) {
				SpellContext ctx = cast(s);
				int n = WindRoadSpell.pieces(ctx);
				helper.assertTrue(n >= 15, "Tronçons : " + n);
				for (int i = 0; i < n; i++) {
					double y = WindRoadSpell.piece(ctx, i).getY() - s.caster.getY();
					helper.assertTrue(y > -0.2 && y < 0.3, "Tronçon " + i + " à la hauteur " + y);
				}
				ctx.cancel();
			}
			if (t == 90) {
				quiet(s);
			}
			return t == 95;
		});
	}

	/** 64 blocs parcourus en une minute de moins : environ 58 ticks ; tronçon 10 rompu, les autres restent ; montée à 30°. */
	@GameTest(maxTicks = 1600, environment = "arcanum:lot5_6")
	public void windRoad(GameTestHelper helper) {
		Stage s = new Stage(helper, 80);
		Zombie[] z = { null };
		int[] most = { 0 };
		int[] ride = { -1, -1 };
		SpellContext[] ctx = { null };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				s.look(s.at(0.5, 1.62, 60));
				particles(s.caster);
				timer();
				s.press(Spells.WIND_ROAD);
				ctx[0] = cast(s);
			}
			if (k >= 1 && k < 365) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 85) {
				helper.assertTrue(WindRoadSpell.pieces(ctx[0]) >= 31 && WindRoadSpell.pieces(ctx[0]) <= 32, "Tronçons : " + WindRoadSpell.pieces(ctx[0]));
				z[0] = s.dummy(0.5, 0.05, 1.5);
				z[0].setYRot(0);
				z[0].setYHeadRot(0);
				ride[0] = k;
			}
			if (ride[0] > 0 && ride[1] < 0 && z[0].getZ() - s.o.getZ() >= 63) {
				ride[1] = k;
				Arcanum.LOGGER.info("[lot5] route parcourue en {} ticks", ride[1] - ride[0]);
				near(helper, ride[1] - ride[0], 58, 5, "Durée du trajet");
			}
			if (k == 150) {
				helper.assertTrue(ride[1] > 0, "Pas arrivé : " + z[0].position().subtract(Vec3.atLowerCornerOf(s.o)));
				Summon q = WindRoadSpell.piece(ctx[0], 10);
				int n = WindRoadSpell.pieces(ctx[0]);
				q.hurtServer(s.level, s.level.damageSources().mobAttack(z[0]), 12);
				helper.assertTrue(WindRoadSpell.piece(ctx[0], 10) == null && WindRoadSpell.piece(ctx[0], 11) != null && WindRoadSpell.pieces(ctx[0]) == n - 1, "Seul le dixième rompt");
			}
			if (k == 366) {
				log("route", 0, most[0]);
				helper.assertTrue(most[0] <= 150, "Particules par tick : " + most[0]);
				quiet(s);
				z[0].discard();
				SpellCaster.clearCooldowns(s.caster);
				s.caster.setXRot(-30);
				s.press(Spells.WIND_ROAD);
				ctx[0] = cast(s);
			}
			if (k == 410) {
				SpellCaster.release(s.caster, false);
				z[0] = s.dummy(0.5, 0.4, 2.0);
				z[0].setYRot(0);
				z[0].setYHeadRot(0);
			}
			if (k == 436) {
				helper.assertTrue(z[0].getY() - s.o.getY() > 10, "La route monte : " + z[0].position().subtract(Vec3.atLowerCornerOf(s.o)));
				ctx[0].cancel();
			}
			if (k == 460) {
				quiet(s);
			}
			return k == 460;
		});
	}

	// ------------------------------------------------------------------ Cloche du serment

	/** Tout est retenu, rien ne sort ; pleine : onde de 75 ; vide : 8,3 ; qui saute l'anneau n'a rien. */
	@GameTest(maxTicks = 1400, environment = "arcanum:lot5_7")
	public void oathBell(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Zombie[] z = { null, null };
		Arrow[] a = { null };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 10.5);
				z[1] = s.dummy(2.5, 0, 0.5);
				mortal(s.caster);
				s.caster.getFoodData().setFoodLevel(10);
				particles(s.caster);
				timer();
			}
			if (k == 0 || k == 200 || k == 400) {
				s.put(s.caster, 0.5, 0, 0.5);
				s.press(Spells.OATH_BELL);
			}
			if (k >= 1) {
				most[0] = Math.max(most[0], particles(s.caster));
				if (k != 400) {
					s.put(z[0], 0.5, k > 400 ? 1.5 : 0, 10.5);
				}
			}
			if (k == 20) {
				helper.assertTrue(OathBellSpell.down() == 1, "Tombée");
				helper.assertTrue(OathBellSpell.seals(new SpellContext(Spells.EMBER, s.caster), z[0]), "Aucun sort ne sort");
				a[0] = arrow(s, s.caster, 0.5, 1.5, 1.5, 1);
			}
			if (k >= 24 && k <= 40 && k % 4 == 0) {
				near(helper, hurt(s.caster, z[0], 30), 0, 0, "Retenu");
			}
			if (k == 30) {
				helper.assertFalse(a[0].isAlive(), "La flèche alliée ne sort pas");
				double d = z[1].position().subtract(s.at(0.5, 0, 0.5)).horizontalDistance();
				helper.assertTrue(d > 4.9, "L'ennemi est poussé dehors : " + d);
				z[1].discard();
			}
			if (k == 80) {
				log("cloche", lost(z[0]), most[0]);
				near(helper, lost(z[0]), 75, 0.5, "Onde pleine");
				quiet(s);
				again(s, z[0]);
			}
			if (k == 340) {
				near(helper, lost(z[0]), 30 / 9.0 * 2.5, 0.3, "Onde vide");
				quiet(s);
				again(s, z[0]);
				z[0].setNoGravity(true);
			}
			if (k == 540) {
				near(helper, lost(z[0]), 0, 0, "L'anneau sauté");
				helper.assertTrue(most[0] <= 100, "Particules par tick : " + most[0]);
				quiet(s);
			}
			return k == 540;
		});
	}

	// ------------------------------------------------------------------ Bosquet-cœur

	/** 36 points de soin, cinq fruits, un fruit rend 15 ; abattu, il ne soigne plus. */
	@GameTest(maxTicks = 1400, environment = "arcanum:lot5_8")
	public void heartwoodGrove(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		int[] most = { 0 };
		float[] was = { 0 };
		SpellContext[] ctx = { null };
		s.run(t -> {
			int k = t - 5;
			if (k == 0 || k == 400) {
				mortal(s.caster);
				s.caster.getFoodData().setFoodLevel(10);
				s.caster.setHealth(40);
				SpellCaster.clearCooldowns(s.caster);
				s.look(s.at(0.5, 0, 6.5));
				s.press(Spells.HEARTWOOD_GROVE);
				ctx[0] = cast(s);
			}
			if (k == 1) {
				particles(s.caster);
				timer();
			}
			if (k > 1 && k < 335) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 60) {
				helper.assertTrue(HeartwoodGroveSpell.tree(ctx[0]) != null && HeartwoodGroveSpell.tree(ctx[0]).isAlive(), "L'arbre est là");
			}
			if (k == 130) {
				Vec3 f = HeartwoodGroveSpell.fruit(ctx[0], 0);
				Mana.setInfinite(s.caster, false);
				Mana.set(s.caster, 20);
				was[0] = Mana.get(s.caster).current();
				s.caster.setPos(f);
			}
			if (k == 132) {
				helper.assertTrue(HeartwoodGroveSpell.fruit(ctx[0], 0) == null, "Fruit cueilli");
				float got = Mana.get(s.caster).current() - was[0];
				helper.assertTrue(got >= 15 && got < 17, "15 de mana : " + got);
				Mana.setInfinite(s.caster, true);
				s.put(s.caster, 0.5, 0, 0.5);
			}
			if (k == 293) {
				log("bosquet", s.caster.getHealth(), most[0]);
				near(helper, s.caster.getHealth(), 76, 0.5, "36 points de soin");
				helper.assertTrue(HeartwoodGroveSpell.fruits(ctx[0]) == 5, "Fruits : " + HeartwoodGroveSpell.fruits(ctx[0]));
				helper.assertTrue(most[0] <= 90, "Particules par tick : " + most[0]);
			}
			if (k == 345) {
				quiet(s);
			}
			if (k == 500) {
				was[0] = s.caster.getHealth();
				Summon tree = HeartwoodGroveSpell.tree(ctx[0]);
				tree.hurtServer(s.level, s.level.damageSources().mobAttack(s.dummy(8.5, 0, 20.5)), 40);
			}
			if (k == 560) {
				helper.assertTrue(was[0] > 45, "Il soignait : " + was[0]);
				near(helper, s.caster.getHealth(), was[0], 0, "Abattu : plus aucun soin");
				quiet(s);
			}
			return k == 560;
		});
	}

	/** Dix-huit sorts de tier 3 dans le tableau, un bâton pour chacun des nouveaux. */
	@GameTest
	public void lotFiveExists(GameTestHelper helper) {
		for (Spell spell : List.of(Spells.SILENCE_CHAINS, Spells.FALCON_SHELL, Spells.COPPER_SWARM, Spells.SLOW_HOUR, Spells.STORM_REGALIA, Spells.WIND_ROAD, Spells.OATH_BELL, Spells.HEARTWOOD_GROVE)) {
			helper.assertTrue(SpellTiers.of(spell) == 3, spell.id() + " doit être de tier 3");
			helper.assertTrue(com.tsukanix.arcanum.item.ModItems.spellStaffs().stream().anyMatch(i -> i.spell() == spell), spell.id() + " n'a pas de bâton");
		}
		int[] n = { SpellTiers.spells(1).size(), SpellTiers.spells(2).size(), SpellTiers.spells(3).size(), SpellTiers.spells(4).size() };
		Arcanum.LOGGER.info("[lot5] sorts par tier : {} {} {} {}", n[0], n[1], n[2], n[3]);
		helper.succeed();
	}
}
