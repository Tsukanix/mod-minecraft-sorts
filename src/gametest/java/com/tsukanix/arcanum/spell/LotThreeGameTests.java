package com.tsukanix.arcanum.spell;

import static com.tsukanix.arcanum.spell.LotOneGameTests.TICK;
import static com.tsukanix.arcanum.spell.LotOneGameTests.lost;
import static com.tsukanix.arcanum.spell.LotOneGameTests.near;
import static com.tsukanix.arcanum.spell.LotOneGameTests.particles;
import static com.tsukanix.arcanum.spell.LotOneGameTests.timer;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.Fx;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.LotOneGameTests.Stage;
import com.tsukanix.arcanum.spell.impl.FrostMinesSpell;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Troisième lot (docs/FICHES-SORTS.md) : Rémanence, Paume-miroir, Fil de vie, Mines de givre. */
public class LotThreeGameTests {
	/** Rend ce joueur blessable. */
	private static ServerPlayer mortal(ServerPlayer p) {
		p.getAbilities().invulnerable = false;
		p.hasChangedDimension();
		p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		p.setGameMode(GameType.SURVIVAL);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		p.setHealth(100);
		p.damageCooldownTime = 0;
		return p;
	}

	private static ServerPlayer foe(Stage s, double x, double z) {
		ServerPlayer p = GameTestSupport.player(s.helper);
		s.put(p, x, 0, z);
		p.setYRot(180);
		p.setXRot(0);
		return mortal(p);
	}

	private static void clean(Stage s) {
		s.helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets : " + Fx.entityCount(s.caster.getUUID()));
		s.helper.assertTrue(s.pristine(), "Le sol a changé");
	}

	private static float hurt(ServerPlayer p, LivingEntity by, float amount) {
		float before = p.getHealth();
		p.damageCooldownTime = 0;
		p.hurtServer(p.level(), p.level().damageSources().mobAttack(by), amount);
		return before - p.getHealth();
	}

	private static void wall(Stage s, int z, net.minecraft.world.level.block.Block b) {
		for (int x = -4; x <= 4; x++) {
			for (int y = 0; y < 4; y++) {
				s.block(x, y, z, b);
			}
		}
	}

	// ------------------------------------------------------------------ Rémanence

	/** 20 blocs en 6 ticks ; intouchable à t2 et t5, plus à t8 ; un monstre court vers la silhouette ; au plus 40 particules ; rien ne reste. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot3_1")
	public void remnantDash(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Vec3 start = s.caster.position();
		int[] sent = { 0 };
		Zombie[] z = { null };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				mortal(s.caster);
				z[0] = new Zombie(s.level) {
					@Override
					protected LivingEntity asValidTarget(LivingEntity target) {
						return target; // un joueur de test se dit toujours créatif : le jeu refuserait de le viser
					}
				};
				s.put(z[0], -8.5, 0, 6.5);
				z[0].setSilent(true);
				s.level.addFreshEntity(z[0]);
				s.spawned.add(z[0]);
				z[0].setTarget(s.caster);
				particles(s.caster);
				s.press(Spells.AFTERIMAGE);
			}
			if (k >= 1 && k <= 40) {
				sent[0] += particles(s.caster);
			}
			if (k >= 1 && k <= 6) { // ce que ferait le client
				s.caster.setPos(s.caster.position().add(s.caster.getDeltaMovement()));
			}
			if (k == 2 || k == 5) {
				near(helper, hurt(s.caster, z[0], 5), 0, 0, "Intouchable pendant la ruée");
			}
			if (k == 6) {
				near(helper, s.caster.position().distanceTo(start), 20, 0.5, "Longueur de la ruée");
			}
			if (k == 7) {
				near(helper, s.caster.getDeltaMovement().z, 0.9, 0.02, "Un peu d'élan");
			}
			if (k == 8) {
				helper.assertTrue(hurt(s.caster, s.dummy(8.5, 0, 0.5), 5) > 0, "L'arrivée ne protège plus");
				helper.assertTrue(Fx.entityCount(s.caster.getUUID()) >= 3, "Trois silhouettes");
			}
			if (k == 12) {
				var to = z[0].getNavigation().getTargetPos();
				helper.assertTrue(to != null && net.minecraft.world.phys.Vec3.atCenterOf(to).distanceTo(s.at(0.5, 0.5, 13.8)) < 1.6, "Le monstre vise la silhouette : " + to);
			}
			if (k == 30) {
				helper.assertTrue(z[0].getTarget() == s.caster, "Le monstre retrouve sa cible");
			}
			if (k == 50) {
				helper.assertFalse(SpellCaster.isActive(s.caster), "Sort fini");
				Arcanum.LOGGER.info("[lot 3] Rémanence : {} particules en tout", sent[0]);
				helper.assertTrue(sent[0] <= 42, "Trop de particules : " + sent[0]);
				clean(s);
				return true;
			}
			return false;
		});
	}

	/** Mur à 5 blocs : arrêt avant, jamais dedans, sans élan. Collé au mur : rien ne part et la mana est rendue. Une marche se monte. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot3_2")
	public void remnantWall(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		float[] mana = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				wall(s, 5, Blocks.GLASS);
				s.press(Spells.AFTERIMAGE);
			}
			if (k >= 1 && k <= 8) {
				s.caster.setPos(s.caster.position().add(s.caster.getDeltaMovement()));
				helper.assertTrue(s.level.noCollision(s.caster, s.caster.getBoundingBox()), "Dans le mur : " + s.caster.position());
			}
			if (k == 8) {
				double far = s.caster.getZ() - s.at(0, 0, 0.5).z;
				helper.assertTrue(far > 3.7 && far <= 4.21, "Arrêt devant le mur : " + far);
			}
			if (k == 60) {
				clean(s);
				s.put(s.caster, 0.5, 0, 4.65);
				Mana.setInfinite(s.caster, false);
				Mana.set(s.caster, 50);
				mana[0] = Mana.get(s.caster).current();
				SpellCaster.press(s.caster, Spells.AFTERIMAGE);
			}
			if (k == 62) {
				Mana.setInfinite(s.caster, true);
				wall(s, 5, Blocks.AIR);
				s.put(s.caster, 0.5, 0, 0.5);
				s.press(Spells.AFTERIMAGE);
			}
			if (k >= 65 && k <= 74) { // un client qui a un à-coup : les deux premières vitesses sont perdues
				s.caster.setPos(s.caster.position().add(s.caster.getDeltaMovement()));
				s.caster.setDeltaMovement(Vec3.ZERO);
			}
			if (k == 75) {
				double far = s.caster.getZ() - s.at(0, 0, 0.5).z;
				helper.assertTrue(far >= 19 && far <= 21, "Ruée finie malgré l'à-coup : " + far);
			}
			if (k == 110) {
				clean(s);
				return true;
			}
			if (k == 61) {
				helper.assertFalse(SpellCaster.isActive(s.caster) || !SpellCaster.background(s.caster).isEmpty(), "Collé au mur : rien ne part");
				helper.assertTrue(Mana.get(s.caster).current() >= mana[0], "La mana est rendue");
			}
			return false;
		});
	}

	// ------------------------------------------------------------------ Paume-miroir

	private static Arrow arrow(Stage s, ServerPlayer owner, double x, double y, double z, double vz) {
		Arrow a = new Arrow(EntityTypes.ARROW, s.level);
		s.put(a, x, y, z);
		a.setOwner(owner);
		a.setDeltaMovement(0, 0, vz);
		s.level.addFreshEntity(a);
		s.spawned.add(a);
		return a;
	}

	/** Quatre flèches à t4 : trois repartent, plus vite, et touchent le tireur sans blesser plus fort ; la quatrième passe. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot3_3")
	public void palmReturns(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		ServerPlayer[] foe = { null };
		List<Arrow> arrows = new ArrayList<>();
		float[] mana = { 0 };
		int[] sent = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				mortal(s.caster);
				foe[0] = foe(s, 0.5, 14.5);
				Mana.setInfinite(s.caster, false);
				Mana.set(s.caster, 50);
				mana[0] = Mana.get(s.caster).current();
				particles(s.caster);
				s.press(Spells.MIRROR_PALM);
			}
			if (k >= 1 && k <= 30) {
				sent[0] += particles(s.caster);
			}
			if (k == 3) {
				for (int i = 0; i < 4; i++) {
					arrows.add(arrow(s, foe[0], 0.35 + 0.1 * i, 0.9 + 0.1 * i, 6, -2));
				}
			}
			if (k == 6) {
				helper.assertTrue(arrows.stream().filter(a -> a.getOwner() == s.caster && a.getDeltaMovement().z > 1.5).count() == 3, "Trois flèches renvoyées, pas quatre : "
					+ arrows.stream().map(Entity::getDeltaMovement).toList());
				helper.assertTrue(arrows.stream().filter(a -> a.getOwner() == s.caster).allMatch(a -> a.getDeltaMovement().length() < 2.45), "120 % de la vitesse, pas plus");
			}
			if (k == 9) {
				helper.assertTrue(lost(s.caster) > 0, "La quatrième passe");
			}
			if (k == 25) {
				float self = lost(s.caster);
				float back = lost(foe[0]);
				Arcanum.LOGGER.info("[lot 3] Paume-miroir : reçu {}, rendu {}, {} particules", self, back, sent[0]);
				helper.assertTrue(back > 0 && back <= self + 1.01F, "Une flèche renvoyée blesse autant, pas plus : " + back + " contre " + self);
				// 12 payées, 6 rendues, plus la remontée normale.
				helper.assertTrue(mana[0] - Mana.get(s.caster).current() <= 6, "6 mana rendues");
				helper.assertTrue(s.caster.getAttribute(Attributes.MOVEMENT_SPEED).getModifiers().stream().noneMatch(m -> m.id().getPath().equals("mirror_palm_miss")), "Réussi : pas ralenti");
				GameTestSupport.remove(helper, foe[0]);
			}
			if (k == 60) {
				clean(s);
				return true;
			}
			return false;
		});
	}

	/** Trop tôt (t1), trop tard (t20) ou dans le dos : la flèche blesse. Raté : ralenti jusqu'à t28, puis plus rien. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot3_4")
	public void palmMisses(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		s.run(t -> {
			int turn = (t - 5) / 60;
			int k = (t - 5) % 60;
			if (t < 5) {
				return false;
			}
			int hit = new int[] { 1, 20, 5 }[Math.min(turn, 2)];
			if (k == 0) {
				mortal(s.caster);
				s.press(Spells.MIRROR_PALM);
			}
			if (k == hit - 1) {
				arrow(s, null, 0.5, 1, turn == 2 ? -0.8 : 1.8, turn == 2 ? 2 : -2);
			}
			if (k == hit + 2) {
				helper.assertTrue(lost(s.caster) > 0, "Cas " + turn + " : la flèche devait blesser");
			}
			double speed = s.caster.getAttributeValue(Attributes.MOVEMENT_SPEED);
			if (k == 22) {
				near(helper, speed / s.caster.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), 0.7, 0.01, "Ralenti de 30 %");
			}
			if (k == 32) {
				near(helper, speed / s.caster.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), 1, 0.01, "Plus ralenti");
				s.spawned.forEach(Entity::discard);
			}
			if (turn == 2 && k == 50) {
				clean(s);
				return true;
			}
			return false;
		});
	}

	/** Un tir de sort est rendu avec ses dégâts, au nom de celui qui renvoie ; un tier 4 passe ; un corps-à-corps blesse mais repousse. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot3_5")
	public void palmSpells(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		ServerPlayer[] foe = { null };
		float[] plain = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				mortal(s.caster);
				foe[0] = foe(s, 0.5, 8.5);
				new SpellContext(Spells.EMBER, foe[0]).damage(s.caster, 5);
				plain[0] = lost(s.caster);
				helper.assertTrue(plain[0] > 0, "Sans paume, le sort blesse");
			}
			if (k == 80) { // loin de tout élan de combo
				mortal(s.caster);
				s.press(Spells.MIRROR_PALM);
			}
			if (k == 84) {
				helper.assertFalse(new SpellContext(Spells.EMBER, foe[0]).damage(s.caster, 5), "Renvoyé");
				near(helper, lost(s.caster), 0, 0, "Aucun dégât");
				helper.assertTrue(new SpellContext(Spells.STOLEN_SUN, foe[0]).damage(s.caster, 1), "Un tier 4 passe");
			}
			if (k == 95) {
				near(helper, lost(foe[0]), plain[0], 0.6, "Mêmes dégâts rendus");
				helper.assertTrue(foe[0].getLastDamageSource() != null && foe[0].getLastDamageSource().getEntity() == s.caster, "Au nom de celui qui renvoie");
			}
			if (k == 160) {
				mortal(s.caster);
				s.put(foe[0], 0.5, 0, 2.5);
				foe[0].setDeltaMovement(Vec3.ZERO);
				s.press(Spells.MIRROR_PALM);
			}
			if (k == 164) {
				s.caster.damageCooldownTime = 0;
				s.caster.hurtServer(s.level, s.level.damageSources().playerAttack(foe[0]), 4);
				near(helper, lost(s.caster), 4, 0.01, "Le coup au corps-à-corps blesse");
				helper.assertTrue(foe[0].getDeltaMovement().z > 0.5, "L'attaquant est repoussé : " + foe[0].getDeltaMovement());
			}
			if (k == 220) {
				GameTestSupport.remove(helper, foe[0]);
				clean(s);
				return true;
			}
			return false;
		});
	}

	// ------------------------------------------------------------------ Fil de vie

	private static LivingEntity villager(Stage s, double x, double z) {
		var v = EntityTypes.VILLAGER.create(s.level, EntitySpawnReason.TRIGGERED);
		s.put(v, x, 0, z);
		v.setNoAi(true);
		v.setSilent(true);
		v.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
		v.setHealth(20);
		s.level.addFreshEntity(v);
		s.spawned.add(v);
		return v;
	}

	/** Allié à 20 sur 60 : 36 après 160 ticks (1 par demi-seconde) ; une marque en moins ; 8 dégâts : 6 pour lui, 2 pour le lanceur. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot3_6")
	public void threadHeals(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		LivingEntity[] v = { null };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				mortal(s.caster);
				v[0] = villager(s, 0.5, 8.5);
				Combat.mark(v[0], Mark.CHILLED, 300);
				Combat.mark(v[0], Mark.MARKED, 300);
				s.look(v[0].getBoundingBox().getCenter());
				particles(s.caster);
				s.press(Spells.LIFE_THREAD);
			}
			if (k >= 1 && k <= 170) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 25) {
				helper.assertTrue(!Combat.has(v[0], Mark.CHILLED) && Combat.has(v[0], Mark.MARKED), "Une seule marque retirée");
			}
			if (k == 175) {
				near(helper, v[0].getHealth(), 36, 0.5, "Vie rendue");
				helper.assertFalse(SpellCaster.isActive(s.caster), "Fini après 8 s");
				SpellCaster.release(s.caster, false);
				Arcanum.LOGGER.info("[lot 3] Fil de vie : au plus {} particules par tick", most[0]);
				helper.assertTrue(most[0] <= 15, "Trop de particules : " + most[0]);
			}
			if (k == 200) {
				s.press(Spells.LIFE_THREAD);
			}
			if (k == 205) {
				mortal(s.caster);
				v[0].setHealth(50);
				v[0].hurtServer(s.level, s.level.damageSources().generic(), 8);
				near(helper, v[0].getHealth(), 44, 0.01, "Trois quarts pour l'allié");
				near(helper, s.caster.getHealth(), 98, 0.01, "Un quart pour le lanceur");
				SpellCaster.release(s.caster, false);
			}
			if (k == 210) {
				v[0].damageCooldownTime = 0;
				v[0].hurtServer(s.level, s.level.damageSources().generic(), 8);
				near(helper, s.caster.getHealth(), 98, 0.01, "Fil relâché : plus rien n'est partagé");
			}
			if (k == 240) {
				clean(s);
				return true;
			}
			return false;
		});
	}

	/** Un mur coupe le fil en 20 ticks ; 16 blocs aussi, tout de suite ; un monstre n'est pas un allié : on se soigne à moitié. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot3_7")
	public void threadBreaks(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		LivingEntity[] v = { null };
		s.run(t -> {
			switch (t - 5) {
				case 0 -> {
					mortal(s.caster);
					v[0] = villager(s, 0.5, 8.5);
					s.look(v[0].getBoundingBox().getCenter());
					s.press(Spells.LIFE_THREAD);
				}
				case 15 -> wall(s, 5, Blocks.GLASS); // pas de pierre : sans lumière, l'herbe dessous devient parfois de la terre
				case 30 -> helper.assertTrue(SpellCaster.isActive(s.caster), "Encore tendu après 15 ticks");
				case 38 -> {
					helper.assertFalse(SpellCaster.isActive(s.caster), "Coupé par le mur");
					SpellCaster.release(s.caster, false);
					wall(s, 5, Blocks.AIR);
				}
				case 60 -> s.press(Spells.LIFE_THREAD);
				case 70 -> s.put(v[0], 0.5, 0, 17.5);
				case 72 -> {
					helper.assertFalse(SpellCaster.isActive(s.caster), "Coupé par la distance");
					SpellCaster.release(s.caster, false);
					v[0].discard();
					s.dummy(0.5, 0, 6.5);
				}
				case 90 -> {
					s.caster.setHealth(50);
					s.caster.getFoodData().setFoodLevel(10); // pas de vie rendue par la faim
					s.press(Spells.LIFE_THREAD);
				}
				case 151 -> {
					near(helper, s.caster.getHealth(), 53, 0.01, "Soin de soi, à moitié, pendant 60 ticks");
					near(helper, lost((LivingEntity) s.spawned.getLast()), 0, 0, "Le monstre n'est pas touché");
					SpellCaster.release(s.caster, false);
				}
				case 180 -> {
					clean(s);
					return true;
				}
				default -> {
				}
			}
			return false;
		});
	}

	// ------------------------------------------------------------------ Mines de givre

	/** Une mine à t8, cinq à pleine charge ; une créature qui en traverse trois est touchée deux fois, 50 dégâts, à 8 ticks ou plus. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot3_8")
	public void minesBurst(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Zombie[] e = { null };
		List<Integer> hits = new ArrayList<>();
		float[] last = { 0 };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				s.look(s.at(0.5, 0, 8.5));
				s.press(Spells.FROST_MINES);
			}
			if (k == 9) {
				SpellCaster.release(s.caster, false);
				helper.assertTrue(FrostMinesSpell.count(s.caster) == 1, "Une mine à t8 : " + FrostMinesSpell.count(s.caster));
				FrostMinesSpell.clear(s.caster);
			}
			if (k == 15) {
				s.press(Spells.FROST_MINES);
			}
			if (k == 56) {
				SpellCaster.release(s.caster, false);
				helper.assertTrue(FrostMinesSpell.count(s.caster) == 5, "Cinq mines : " + FrostMinesSpell.count(s.caster));
				e[0] = s.dummy(-7.5, 0, 8.5);
				particles(s.caster);
				timer();
			}
			if (k > 75) {
				most[0] = Math.max(most[0], particles(s.caster));
				s.put(e[0], Math.min(9, -7.5 + (k - 75) * 0.15), 0, 8.5); // elle marche, gelée ou non
				if (lost(e[0]) > last[0] + 0.01) {
					hits.add(k);
					last[0] = lost(e[0]);
				}
			}
			if (k == 200) {
				Arcanum.LOGGER.info("[lot 3] Mines : coups à {}, {} dégâts, {} particules par tick au plus, tick au pire {} ms", hits, last[0], most[0], TICK[1] / 1000000.0);
				helper.assertTrue(hits.size() == 2 && hits.get(1) - hits.get(0) >= 8, "Deux coups espacés : " + hits);
				near(helper, last[0], 50, 0.5, "Dégâts");
				helper.assertTrue(most[0] <= 120, "Trop de particules : " + most[0]);
				helper.assertTrue(Combat.has(e[0], Mark.CHILLED) || k > hits.get(1) + 60, "Marque de gel");
				FrostMinesSpell.clear(s.caster);
			}
			if (k == 230) {
				clean(s);
				return true;
			}
			return false;
		});
	}

	/** Une flèche fait partir une mine ; une bête qui porte un nom passe, une bête sauvage non ; à t400 il ne reste rien ; un lanceur parti non plus. */
	@GameTest(maxTicks = 2600, environment = "arcanum:lot3_9")
	public void minesMelt(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		s.run(t -> {
			switch (t - 5) {
				case 0 -> {
					s.look(s.at(0.5, 0, 8.5));
					s.press(Spells.FROST_MINES);
				}
				case 41 -> SpellCaster.release(s.caster, false);
				case 60 -> {
					var pig = EntityTypes.PIG.create(s.level, EntitySpawnReason.TRIGGERED);
					s.put(pig, 0.5, 0, 8.5);
					pig.setNoAi(true);
					pig.setCustomName(net.minecraft.network.chat.Component.literal("Rose"));
					s.level.addFreshEntity(pig);
					s.spawned.add(pig);
				}
				case 90 -> {
					helper.assertTrue(FrostMinesSpell.count(s.caster) == 5, "Une bête qui porte un nom ne fait rien partir");
					arrow(s, s.caster, 3.8, 3, 8.5, 0).setDeltaMovement(0, -1.5, 0);
				}
				case 115 -> {
					helper.assertTrue(FrostMinesSpell.count(s.caster) == 4, "La flèche fait partir une mine : " + FrostMinesSpell.count(s.caster));
					near(helper, lost((LivingEntity) s.spawned.getFirst()), 0, 0, "La bête nommée n'est pas blessée");
				}
				case 395 -> {
					helper.assertTrue(FrostMinesSpell.count(s.caster) == 4, "Encore là, et la bête nommée n'y a pas touché");
					s.spawned.getFirst().setCustomName(null);
				}
				case 435 -> {
					int left = FrostMinesSpell.count(s.caster);
					helper.assertTrue(left > 0 && left < 4, "Sans nom, elle fait partir une mine comme un monstre, et les autres durent 400 ticks : " + left);
				}
				case 446 -> helper.assertTrue(FrostMinesSpell.count(s.caster) == 0, "Fondues à 400 ticks");
				case 470 -> {
					clean(s);
					s.press(Spells.FROST_MINES);
				}
				case 511 -> SpellCaster.release(s.caster, false);
				case 530 -> {
					helper.assertTrue(FrostMinesSpell.count(s.caster) == 5, "Posées");
					SpellCaster.cancelAll(s.caster);
					helper.assertTrue(FrostMinesSpell.count(s.caster) == 0, "Lanceur sorti : tout fond");
				}
				case 560 -> {
					clean(s);
					return true;
				}
				default -> {
				}
			}
			return false;
		});
	}
}
