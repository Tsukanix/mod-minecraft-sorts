package com.tsukanix.arcanum.spell;

import static com.tsukanix.arcanum.spell.LotOneGameTests.TICK;
import static com.tsukanix.arcanum.spell.LotOneGameTests.lost;
import static com.tsukanix.arcanum.spell.LotOneGameTests.near;
import static com.tsukanix.arcanum.spell.LotOneGameTests.particles;
import static com.tsukanix.arcanum.spell.LotOneGameTests.timer;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.fx.Fx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.LotOneGameTests.Stage;
import com.tsukanix.arcanum.summon.Summon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Ultimes des raids (docs/FICHES-SORTS.md, n° 27, 28 et 30) : Cohorte de pierre, Aube première, Baleine céleste. */
public class UltimatesGameTests {
	/** Un adversaire blessable, tourné vers le lanceur. */
	static ServerPlayer foe(Stage s, double x, double z) {
		ServerPlayer p = GameTestSupport.player(s.helper);
		s.put(p, x, 0, z);
		p.setYRot(180);
		p.setXRot(0);
		return mortal(p);
	}

	static ServerPlayer mortal(ServerPlayer p) {
		p.getAbilities().invulnerable = false;
		p.hasChangedDimension();
		p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		p.setGameMode(GameType.SURVIVAL);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		p.setHealth(100);
		p.damageCooldownTime = 0;
		return p;
	}

	private static List<Summon> summons(Stage s) {
		return s.level.getEntitiesOfClass(Summon.class, new AABB(s.o).inflate(70), e -> e.owner() == s.caster);
	}

	/** Le soldat le plus avancé. */
	private static double front(Stage s) {
		return summons(s).stream().mapToDouble(Summon::getZ).max().orElse(0);
	}

	/** Objets et orbes d'expérience à 60 blocs du terrain. */
	private static List<Entity> loot(Stage s) {
		return s.level.getEntitiesOfClass(Entity.class, new AABB(s.o).inflate(60), e -> e instanceof ItemEntity || e instanceof ExperienceOrb);
	}

	private static void clean(Stage s) {
		s.helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets : " + Fx.entityCount(s.caster.getUUID()));
		s.helper.assertTrue(summons(s).isEmpty(), "Il reste des créatures : " + summons(s).size());
		s.helper.assertTrue(s.pristine(), "Le sol a changé");
		s.helper.assertFalse(SpellCaster.isActive(s.caster), "Le sort continue");
	}

	/** Chaque sort promis par un raid, une ruine ou la graine existe, est de tier 3 ou 4 et a son bâton ; et aucun de ces sorts n'est introuvable. */
	@GameTest
	public void storyGivesEveryGreatSpell(GameTestHelper helper) {
		var told = com.tsukanix.arcanum.progress.SpellSources.told();
		for (int tier = 3; tier <= 4; tier++) {
			for (Spell spell : SpellTiers.spells(tier)) {
				helper.assertTrue(told.contains(spell.id().getPath()), "Introuvable en aventure : " + spell.id());
			}
		}
		for (String ultimate : told) {
			Spell spell = SpellRegistry.get(Arcanum.id(ultimate));
			helper.assertTrue(spell != null, "Le sort " + ultimate + " n'existe pas");
			helper.assertTrue(SpellTiers.of(spell) >= 3, ultimate + " doit être de tier 3 ou 4");
			helper.assertTrue(ModItems.spellStaffs().stream().anyMatch(i -> i.spell() == spell), ultimate + " n'a pas de bâton");
		}
		helper.succeed();
	}

	// ------------------------------------------------------------------ Cohorte de pierre

	/** 50 soldats à t90 ; charge sur une cible : 25 coups, 500 ; celle qui est en l'air est épargnée ; ni butin, ni reste ; au plus 180 particules par tick. */
	@GameTest(maxTicks = 2200, environment = "arcanum:ultimes_2")
	public void cohortCharge(GameTestHelper helper) {
		Stage s = new Stage(helper, 44);
		Zombie[] z = { null, null };
		int[] most = { 0 };
		Set<UUID> old = new HashSet<>(); // des joueurs morts dans un essai voisin laissent parfois leurs objets ici
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				loot(s).forEach(e -> old.add(e.getUUID()));
				z[0] = s.dummy(0.5, 0, 22.5);
				z[1] = s.dummy(4.5, 1.4, 20);
				z[1].setNoGravity(true);
				particles(s.caster);
				timer();
				s.press(Spells.STONE_COHORT);
			}
			if (k >= 1 && k <= 200) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 49) {
				helper.assertTrue(summons(s).isEmpty(), "Rien ne sort avant la fin du lancement");
			}
			if (k == 90) {
				helper.assertTrue(summons(s).size() == 50, "Soldats debout : " + summons(s).size());
				Summon man = summons(s).getFirst();
				helper.assertFalse(SpellCaster.active(s.caster).canAffect(man), "Un soldat n'est pas une cible pour son lanceur");
				man.hurtServer(s.level, s.level.damageSources().indirectMagic(s.caster, s.caster), 10);
				near(helper, man.getHealth(), 40, 0, "Vie d'un soldat");
				man.hurtServer(s.level, s.level.damageSources().mobAttack(z[0]), 500);
				helper.assertTrue(summons(s).size() == 49, "Un soldat à bout de vie se brise");
			}
			if (k == 92) {
				SpellCaster.ability(s.caster);
			}
			if (k == 100) {
				near(helper, lost(z[0]), 0, 0, "Lances baissées : pas encore de coup");
			}
			if (k == 134) {
				helper.assertTrue(TICK[2] / 1e6 / Math.max(1, TICK[3]) < 8, "Trop lourd pour le serveur : " + TICK[2] / 1e6 / Math.max(1, TICK[3]) + " ms par tick");
				Arcanum.LOGGER.info("[ultimes] cohorte : {} points, {} particules au plus, pire tick {} ms, moyen {} ms", lost(z[0]), most[0], TICK[1] / 1e6, TICK[2] / 1e6 / Math.max(1, TICK[3]));
				near(helper, lost(z[0]), 500, 1, "Vingt-cinq soldats sur la même cible");
				near(helper, lost(z[1]), 0, 0, "On saute par-dessus la charge");
				helper.assertTrue(summons(s).isEmpty(), "Fin de la charge : plus de soldat");
				helper.assertTrue(most[0] <= 180, "Particules par tick : " + most[0]);
				List<Entity> fresh = loot(s).stream().filter(e -> !old.contains(e.getUUID())).toList();
				helper.assertTrue(fresh.isEmpty(), "Aucun butin : " + fresh);
			}
			if (k == 200) {
				clean(s);
			}
			return k == 200;
		});
	}

	/** Halte au clic gauche ; sans ordre, la charge part à t410 et il ne reste personne à t460 ; un autre sort peut partir pendant la marche. */
	@GameTest(maxTicks = 2600, environment = "arcanum:ultimes_3")
	public void cohortMarch(GameTestHelper helper) {
		Stage s = new Stage(helper, 60);
		double[] z = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				s.press(Spells.STONE_COHORT);
			}
			if (k == 130) {
				z[0] = front(s);
				near(helper, z[0] - s.at(0, 0, 0.5 + 9 + 4.6).z, 10, 0.8, "40 ticks de marche");
				SpellCaster.secondary(s.caster);
			}
			if (k == 150) {
				near(helper, front(s), z[0], 0.4, "Halte");
				SpellCaster.secondary(s.caster);
				s.caster.setYRot(90);
				s.press(Spells.EMBER);
				SpellCaster.release(s.caster, false);
			}
			if (k == 155) {
				helper.assertTrue(SpellCaster.background(s.caster).size() + (SpellCaster.isActive(s.caster) ? 1 : 0) >= 1 && summons(s).size() == 50, "La cohorte marche pendant un autre sort");
				near(helper, summons(s).getFirst().getYRot(), 10, 3, "Deux degrés par tick");
				s.caster.setYRot(0);
			}
			if (k == 405) {
				helper.assertTrue(summons(s).size() == 50, "Encore debout : " + summons(s).size());
				double far = summons(s).stream().mapToDouble(e -> e.distanceTo(s.caster)).max().orElse(0);
				helper.assertTrue(far <= 32.5, "Trop loin : " + far);
			}
			if (k == 460) {
				helper.assertTrue(summons(s).isEmpty(), "Il reste des soldats à t460");
			}
			if (k == 520) {
				clean(s);
			}
			return k == 520;
		});
	}

	/** Une flèche et une Lance-foudre venues de face s'arrêtent sur les boucliers ; une flèche venue du dos passe. */
	@GameTest(maxTicks = 2400, environment = "arcanum:ultimes_4")
	public void cohortShields(GameTestHelper helper) {
		Stage s = new Stage(helper, 34);
		ServerPlayer[] foe = { null };
		Arrow[] shot = { null, null };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				mortal(s.caster);
				foe[0] = foe(s, 0.5, 26.5);
				s.press(Spells.STONE_COHORT);
			}
			if (k == 95) {
				SpellCaster.secondary(s.caster);
				Mana.setInfinite(foe[0], true);
				aim(foe[0], s.caster.getEyePosition());
				helper.assertTrue(SpellCaster.press(foe[0], Spells.THUNDER_LANCE), "Lance-foudre refusée");
				shot[0] = arrow(s, foe[0], 0.5, 18, -1);
				shot[1] = arrow(s, foe[0], 0.5, 4, 1);
			}
			if (k == 104) {
				helper.assertTrue(shot[0].isRemoved(), "La flèche de face doit être arrêtée");
				helper.assertFalse(shot[1].isRemoved(), "La flèche venue du dos passe");
				shot[1].discard();
			}
			if (k == 140) {
				SpellCaster.release(foe[0], false);
			}
			if (k == 175) {
				near(helper, lost(s.caster), 0, 0, "Le lanceur est derrière ses boucliers");
				helper.assertTrue(lost(foe[0]) == 0, "Personne n'a chargé");
				SpellCaster.active(s.caster).cancel();
			}
			if (k == 200) {
				GameTestSupport.remove(helper, foe[0]);
				helper.assertTrue(summons(s).isEmpty() && Fx.entityCount(s.caster.getUUID()) == 0, "Il reste quelque chose"); // la Lance-foudre creuse le sol
			}
			return k == 200;
		});
	}

	/** Aucune flèche ne rebondit : très rapide de face, arrêtée net ; dans le dos, elle blesse puis se brise ; celle du lanceur traverse ; un trident tombe au pied. */
	@GameTest(maxTicks = 2400, environment = "arcanum:ultimes_23")
	public void cohortArrows(GameTestHelper helper) {
		Stage s = new Stage(helper, 34);
		ServerPlayer[] foe = { null };
		Summon[] men = new Summon[4];
		Entity[] shot = new Entity[5];
		double[] from = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				mortal(s.caster);
				foe[0] = foe(s, 0.5, 30.5);
				s.press(Spells.STONE_COHORT);
			}
			if (k == 95) {
				SpellCaster.secondary(s.caster); // halte
			}
			if (k == 98) {
				List<Summon> all = summons(s);
				helper.assertTrue(all.size() == 50, "Soldats debout : " + all.size());
				double front = front(s);
				double back = all.stream().mapToDouble(Summon::getZ).min().orElseThrow();
				java.util.Comparator<Summon> x = java.util.Comparator.comparingDouble(Summon::getX);
				List<Summon> first = all.stream().filter(m -> m.getZ() > front - 0.5).sorted(x).toList();
				List<Summon> last = all.stream().filter(m -> m.getZ() < back + 0.5).sorted(x).toList();
				men[0] = first.get(2);
				men[1] = last.get(3);
				men[2] = last.getFirst();
				men[3] = first.get(1);
				shot[0] = arrow(s, foe[0], men[0].getX() - s.o.getX(), front - s.o.getZ() + 9, -3);
				shot[1] = arrow(s, foe[0], men[1].getX() - s.o.getX(), back - s.o.getZ() - 2.5, 1);
				shot[2] = arrow(s, s.caster, men[2].getX() - s.o.getX(), back - s.o.getZ() - 2.5, 1.6);
				from[0] = front;
				var trident = new net.minecraft.world.entity.projectile.arrow.ThrownTrident(EntityTypes.TRIDENT, s.level);
				s.put(trident, men[3].getX() - s.o.getX(), 1.6, front - s.o.getZ() + 9);
				trident.setOwner(foe[0]);
				trident.setDeltaMovement(0, 0, -2.5);
				s.level.addFreshEntity(trident);
				s.spawned.add(trident);
				shot[3] = trident;
			}
			if (k == 101) { // la deuxième arrive pendant le temps où les coups ne comptent plus
				shot[4] = arrow(s, foe[0], men[1].getX() - s.o.getX(), men[1].getZ() - s.o.getZ() - 2.5, 1);
			}
			if (k == 112) {
				helper.assertTrue(shot[0].isRemoved(), "De face, très rapide : arrêtée net, pas renvoyée");
				near(helper, men[0].getHealth(), 40, 0, "Le bouclier prend tout");
				helper.assertTrue(shot[1].isRemoved() && men[1].getHealth() < 40, "Dans le dos, elle blesse : " + men[1].getHealth());
				helper.assertTrue(shot[4].isRemoved(), "Trop tôt après la première : elle se brise, sans rebondir");
				helper.assertTrue(!shot[2].isRemoved() && shot[2].getZ() > from[0] + 1 && shot[2].getDeltaMovement().z > 0.5, "La flèche du lanceur traverse ses rangs : " + shot[2].position());
				near(helper, men[2].getHealth(), 40, 0, "Elle ne blesse personne de son camp");
				shot[2].discard();
			}
			if (k == 125) {
				double ahead = shot[3].getZ() - men[3].getZ();
				helper.assertTrue(!shot[3].isRemoved() && ahead > 0 && ahead < 3 && shot[3].getY() < s.o.getY() + 0.6, "Le trident est tombé au pied du soldat : " + ahead + " devant, " + shot[3].position());
				near(helper, men[3].getHealth(), 40, 0, "Le trident ne passe pas le bouclier");
				shot[3].discard();
				SpellCaster.active(s.caster).cancel();
			}
			if (k == 140) {
				GameTestSupport.remove(helper, foe[0]);
				clean(s);
			}
			return k == 140;
		});
	}

	static void aim(ServerPlayer p, Vec3 at) {
		Vec3 to = at.subtract(p.getEyePosition()).normalize();
		p.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
		p.setYHeadRot(p.getYRot());
		p.setXRot((float) -Math.toDegrees(Math.asin(to.y)));
	}

	private static Arrow arrow(Stage s, Entity by, double x, double z, double speed) {
		Arrow a = new Arrow(EntityTypes.ARROW, s.level);
		s.put(a, x, 1.4, z);
		a.setOwner(by);
		a.setNoGravity(true);
		a.setDeltaMovement(0, 0, speed);
		s.level.addFreshEntity(a);
		s.spawned.add(a);
		return a;
	}

	/** Coupée avant la fin du lancement : rien de payé, rien ne sort. Mort du lanceur en pleine marche : tout disparaît. */
	@GameTest(maxTicks = 2200, environment = "arcanum:ultimes_5")
	public void cohortInterrupted(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				Mana.setInfinite(s.caster, false);
				Mana.set(s.caster, 100);
				s.press(Spells.STONE_COHORT);
			}
			if (k == 40) {
				helper.assertTrue(Combat.interrupt(s.caster), "On doit pouvoir la couper pendant le lancement");
				helper.assertTrue(SpellMusic.SpellScore.heardBy(s.caster) == null, "La musique continue");
				helper.assertTrue(Mana.get(s.caster).current() >= 99, "Rien ne doit être payé : " + Mana.get(s.caster).current());
			}
			if (k == 60) {
				clean(s);
				Mana.setInfinite(s.caster, true);
				s.press(Spells.STONE_COHORT);
			}
			if (k == 180) {
				helper.assertTrue(summons(s).size() == 50, "Debout");
				SpellCaster.active(s.caster).cancel();
			}
			if (k == 183) {
				helper.assertTrue(summons(s).isEmpty(), "Le sort coupé emporte ses soldats");
				helper.assertTrue(SpellMusic.SpellScore.heardBy(s.caster) == null, "La musique continue");
			}
			if (k == 200) {
				clean(s);
			}
			return k == 200;
		});
	}

	// ------------------------------------------------------------------ Aube première

	/** Marques effacées, bouclier de 20 pendant 200 ticks, aucun soin ; le mort-vivant ralentit sans être blessé ; dehors, rien ; tout s'en va. */
	@GameTest(maxTicks = 2400, environment = "arcanum:ultimes_7")
	public void dawnShields(GameTestHelper helper) {
		Stage s = new Stage(helper, 34);
		ServerPlayer[] ally = { null, null };
		Zombie[] z = { null };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				mortal(s.caster);
				s.caster.setHealth(50);
				ally[0] = foe(s, 3.5, 12.5);
				ally[1] = foe(s, 0.5, 30.5);
				for (ServerPlayer p : ally) {
					p.setHealth(20);
				}
				z[0] = s.dummy(-5, 0, 10);
				Combat.mark(ally[0], com.tsukanix.arcanum.combat.Mark.BURNING, 400);
				particles(s.caster);
				timer();
				s.press(Spells.FIRST_DAWN);
			}
			if (k >= 1 && k <= 340) {
				most[0] = Math.max(most[0], particles(s.caster));
				ally[0].getFoodData().setFoodLevel(10); // pas de vie rendue par la faim comblée
				s.caster.getFoodData().setFoodLevel(10);
				ally[1].getFoodData().setFoodLevel(10);
			}
			if (k == 78) {
				near(helper, ally[0].getAbsorptionAmount(), 0, 0, "Rien avant le lever");
			}
			if (k == 82) {
				near(helper, ally[0].getAbsorptionAmount(), 20, 0, "Bouclier");
				near(helper, s.caster.getAbsorptionAmount(), 20, 0, "Bouclier du lanceur");
				helper.assertFalse(Combat.has(ally[0], com.tsukanix.arcanum.combat.Mark.BURNING), "La marque doit tomber");
				near(helper, ally[1].getAbsorptionAmount(), 0, 0, "Dehors : rien");
			}
			if (k == 130) {
				helper.assertTrue(z[0].hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "Le mort-vivant ralentit");
			}
			if (k == 285) {
				near(helper, ally[0].getHealth(), 20, 0.5, "Elle ne soigne pas");
				near(helper, s.caster.getHealth(), 50, 0.5, "Le lanceur non plus");
				near(helper, ally[1].getHealth(), 20, 0, "Dehors : pas de soin");
				near(helper, lost(z[0]), 0, 0, "Aucun dégât");
				near(helper, ally[0].getAbsorptionAmount(), 0, 0, "Le bouclier s'en va");
			}
			if (k == 340) {
				Arcanum.LOGGER.info("[ultimes] aube : {} particules au plus, pire tick {} ms, moyen {} ms", most[0], TICK[1] / 1e6, TICK[2] / 1e6 / Math.max(1, TICK[3]));
				helper.assertTrue(most[0] <= 220, "Particules par tick : " + most[0]);
			}
			if (k == 370) {
				for (ServerPlayer p : ally) {
					GameTestSupport.remove(helper, p);
				}
				clean(s);
			}
			return k == 370;
		});
	}

	/** Coupée à t60, ou quittée en marchant : aucun effet, rien de payé. */
	@GameTest(maxTicks = 2200, environment = "arcanum:ultimes_8")
	public void dawnInterrupted(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		s.run(t -> {
			int k = t - 5;
			if (k == 0 || k == 90) {
				Mana.setInfinite(s.caster, false);
				Mana.set(s.caster, 100);
				s.press(Spells.FIRST_DAWN);
			}
			if (k == 60) {
				helper.assertTrue(Combat.interrupt(s.caster), "On doit pouvoir couper la prière");
			}
			if (k == 120) {
				s.put(s.caster, 0.5, 0, 4);
			}
			if (k == 82 || k == 125) {
				helper.assertFalse(SpellCaster.isActive(s.caster), "La prière est rompue");
				helper.assertTrue(SpellMusic.SpellScore.heardBy(s.caster) == null, "La musique continue");
				helper.assertTrue(s.caster.getAbsorptionAmount() == 0 && Mana.get(s.caster).current() >= 99, "Aucun effet, rien de payé");
			}
			if (k == 160) {
				clean(s);
			}
			return k == 160;
		});
	}

	// ------------------------------------------------------------------ Baleine céleste

	private static Summon whale(Stage s) {
		return summons(s).stream().findFirst().orElse(null);
	}

	/** Un sol épais sous la cible : la cuvette ne la fait pas tomber dans le vide. */
	private static void thick(Stage s, int z) {
		for (int x = -9; x <= 9; x++) {
			for (int dz = -9; dz <= 9; dz++) {
				for (int y = -6; y <= -2; y++) {
					s.block(x, y, z + dz, net.minecraft.world.level.block.Blocks.STONE);
				}
			}
		}
	}

	private static int holes(Stage s, int z) {
		int n = 0;
		for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(s.o.offset(-9, -6, z - 9), s.o.offset(9, -1, z + 9))) {
			n += s.level.getBlockState(p).isAir() ? 1 : 0;
		}
		return n;
	}

	/** Le lanceur et un allié sont portés jusqu'au plongeon d'office (t260) ; 180 au centre, rien à 25 blocs ; chute lente ; tout est propre à t360. */
	@GameTest(maxTicks = 2600, environment = "arcanum:ultimes_10")
	public void whaleCarries(GameTestHelper helper) {
		Stage s = new Stage(helper, 34);
		ServerPlayer[] ally = { null };
		Zombie[] z = { null, null };
		int[] most = { 0, 0 };
		thick(s, 8);
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				mortal(s.caster);
				ally[0] = foe(s, 2.5, -1.5);
				z[0] = s.dummy(0.5, 0, 8.5);
				z[1] = s.dummy(0.5, 0, 33.5);
				particles(s.caster);
				timer();
				s.press(Spells.SKY_WHALE);
			}
			if (k >= 0 && k <= 262) {
				aim(s.caster, z[0].position().add(0, 0.1, 0));
			}
			if (k >= 1 && k <= 350) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 58) {
				helper.assertTrue(whale(s) == null && ally[0].getVehicle() == null, "Pas de baleine pendant l'appel");
			}
			if (k >= 68 && k <= 261) {
				Summon w = whale(s);
				helper.assertTrue(w != null && ally[0].getVehicle() == w && s.caster.getVehicle() == w, "Tick " + k + " : tout le monde est sur son dos");
				most[1] += k >= 100 && k < 260 ? 1 : 0;
				if (k >= 104) {
					near(helper, ally[0].getY() - s.o.getY(), 22.8, 1.5, "Hauteur de l'allié au tick " + k);
				}
			}
			if (k == 120) { // au passage : elle est bien au-dessus d'un ennemi à portée de pluie
				helper.assertFalse(SpellCaster.background(s.caster).isEmpty() && SpellCaster.active(s.caster) == null, "Le sort dure");
			}
			if (k == 240) {
				helper.assertTrue(Combat.has(z[0], com.tsukanix.arcanum.combat.Mark.WET), "L'ennemi sous la pluie est mouillé");
				near(helper, lost(z[0]), 0, 0, "La pluie ne blesse pas");
			}
			if (k == 275) {
				helper.assertTrue(ally[0].getVehicle() == null && ally[0].hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING), "Lâché en chute lente");
			}
			if (k == 288) {
				near(helper, lost(z[0]), 0, 0, "Pas encore d'impact");
			}
			if (k == 293) {
				near(helper, lost(z[0]), 150, 0.5, "Plongeon");
			}
			if (k == 318) {
				int dug = holes(s, 8);
				Arcanum.LOGGER.info("[ultimes] baleine : {} points, portée {} ticks, {} blocs creusés, {} particules au plus, pire tick {} ms, moyen {} ms", lost(z[0]), most[1], dug, most[0], TICK[1] / 1e6, TICK[2] / 1e6 / Math.max(1, TICK[3]));
				near(helper, lost(z[0]), 180, 0.5, "Plongeon et vague");
				near(helper, lost(z[1]), 0, 0, "Rien à 25 blocs");
				near(helper, ally[0].getHealth(), 100, 0, "L'allié n'a rien");
				helper.assertTrue(most[1] == 160, "Porté 160 ticks : " + most[1]);
				helper.assertTrue(dug > 100 && dug <= 900, "Cuvette : " + dug);
			}
			if (k == 356) {
				helper.assertTrue(most[0] <= 280, "Particules par tick : " + most[0]);
				helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0 && summons(s).isEmpty() && !SpellCaster.isActive(s.caster), "Tout doit être propre");
				GameTestSupport.remove(helper, ally[0]);
			}
			return k == 356;
		});
	}

	/** Clic dès t140 : impact à t170. Blessée de 80 avant : le plongeon et la vague perdent la moitié. On saute la vague. */
	@GameTest(maxTicks = 2400, environment = "arcanum:ultimes_11")
	public void whaleDivesEarly(GameTestHelper helper) {
		Stage s = new Stage(helper, 34);
		Zombie[] z = { null, null };
		thick(s, 8);
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 8.5);
				z[1] = s.dummy(0.5, 0, 26);
				s.press(Spells.SKY_WHALE);
			}
			if (k >= 0 && k <= 142) {
				aim(s.caster, z[0].position().add(0, 0.1, 0));
			}
			if (k == 110) {
				Summon w = whale(s);
				w.hurtServer(s.level, s.level.damageSources().indirectMagic(s.caster, s.caster), 200);
				near(helper, w.getHealth(), 1000, 0, "Son lanceur ne la blesse pas");
				w.hurtServer(s.level, s.level.damageSources().mobAttack(z[0]), 80);
				near(helper, w.getHealth(), 920, 0.1, "Un ennemi la blesse");
				SpellCaster.secondary(s.caster);
			}
			if (k == 140) {
				SpellCaster.secondary(s.caster);
			}
			if (k == 168) {
				near(helper, lost(z[0]), 0, 0, "Trop tôt");
			}
			if (k >= 176 && k <= 200) {
				s.put(z[1], 0.5, 1.6, 26); // il saute
			}
			if (k == 173) {
				near(helper, lost(z[0]), 75, 0.5, "Plongeon affaibli");
			}
			if (k == 200) {
				near(helper, lost(z[0]), 90, 0.5, "Plongeon et vague affaiblis");
				near(helper, lost(z[1]), 0, 0, "La vague se saute");
			}
			return k == 240;
		});
	}

	/** Coupée pendant l'appel : la moitié de la mana revient. Sous un toit : refusée, tout revient. Coupée en vol : elle disparaît, chute lente. */
	@GameTest(maxTicks = 2400, environment = "arcanum:ultimes_12")
	public void whaleInterrupted(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				Mana.setInfinite(s.caster, false);
				Mana.set(s.caster, 100);
				s.press(Spells.SKY_WHALE);
			}
			if (k == 1) {
				near(helper, Mana.get(s.caster).current(), 40, 1, "Payée à l'appui");
			}
			if (k == 30) {
				float before = Mana.get(s.caster).current();
				helper.assertTrue(Combat.interrupt(s.caster), "On doit pouvoir couper l'appel");
				near(helper, Mana.get(s.caster).current() - before, 30, 0.5, "La moitié revient");
			}
			if (k == 92) {
				helper.assertFalse(SpellCaster.isActive(s.caster), "Le sort continue");
				helper.assertTrue(SpellMusic.SpellScore.heardBy(s.caster) == null, "La musique continue");
				s.block(0, 9, 0, net.minecraft.world.level.block.Blocks.STONE);
				Mana.set(s.caster, 100);
				s.press(Spells.SKY_WHALE);
			}
			if (k == 94) {
				helper.assertFalse(SpellCaster.isActive(s.caster), "Sous un toit : refusée");
				near(helper, Mana.get(s.caster).current(), 100, 0.5, "Tout revient");
				s.block(0, 9, 0, net.minecraft.world.level.block.Blocks.AIR);
				Mana.setInfinite(s.caster, true);
				s.press(Spells.SKY_WHALE);
			}
			if (k == 94 + 130) {
				helper.assertTrue(s.caster.getVehicle() == whale(s) && whale(s) != null, "En vol");
				SpellCaster.active(s.caster).end();
			}
			if (k == 94 + 132) {
				helper.assertTrue(s.caster.getVehicle() == null && s.caster.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING), "Lâché en chute lente");
				helper.assertTrue(summons(s).isEmpty() && !SpellCaster.isActive(s.caster), "Elle disparaît avec le sort");
				helper.assertTrue(SpellMusic.SpellScore.heardBy(s.caster) == null, "La musique continue");
			}
			if (k == 94 + 160) {
				helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets");
			}
			return k == 94 + 160;
		});
	}
}
