package com.tsukanix.arcanum.spell;

import static com.tsukanix.arcanum.spell.LotOneGameTests.TICK;
import static com.tsukanix.arcanum.spell.LotOneGameTests.lost;
import static com.tsukanix.arcanum.spell.LotOneGameTests.near;
import static com.tsukanix.arcanum.spell.LotOneGameTests.particles;
import static com.tsukanix.arcanum.spell.LotOneGameTests.timer;

import java.util.List;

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
	private static ServerPlayer foe(Stage s, double x, double z) {
		ServerPlayer p = GameTestSupport.player(s.helper);
		s.put(p, x, 0, z);
		p.setYRot(180);
		p.setXRot(0);
		return mortal(p);
	}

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

	private static List<Summon> summons(Stage s) {
		return s.level.getEntitiesOfClass(Summon.class, new AABB(s.o).inflate(70), e -> e.owner() == s.caster);
	}

	/** Le soldat le plus avancé. */
	private static double front(Stage s) {
		return summons(s).stream().mapToDouble(Summon::getZ).max().orElse(0);
	}

	private static void clean(Stage s) {
		s.helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets : " + Fx.entityCount(s.caster.getUUID()));
		s.helper.assertTrue(summons(s).isEmpty(), "Il reste des créatures : " + summons(s).size());
		s.helper.assertTrue(s.pristine(), "Le sol a changé");
		s.helper.assertFalse(SpellCaster.isActive(s.caster), "Le sort continue");
	}

	/** Un ultime promis par un raid existe, est de tier 4, et a son bâton : la récompense le donne. */
	@GameTest
	public void raidsGiveUltimates(GameTestHelper helper) {
		for (String id : List.of("citadel", "world_trees")) {
			String ultimate = Raids.def(id).ultimate();
			Spell spell = SpellRegistry.get(Arcanum.id(ultimate));
			helper.assertTrue(spell != null, "Raid " + id + " : le sort " + ultimate + " n'existe pas");
			helper.assertTrue(SpellTiers.of(spell) == 4, ultimate + " doit être de tier 4");
			helper.assertTrue(ModItems.spellStaffs().stream().anyMatch(i -> i.spell() == spell), ultimate + " n'a pas de bâton");
		}
		helper.succeed();
	}

	// ------------------------------------------------------------------ Cohorte de pierre

	/** 12 soldats à t90 ; charge sur une cible : 8 coups, 160 ; celle qui est en l'air est épargnée ; ni butin, ni reste ; au plus 180 particules par tick. */
	@GameTest(maxTicks = 2200, environment = "arcanum:ultimes_2")
	public void cohortCharge(GameTestHelper helper) {
		Stage s = new Stage(helper, 44);
		Zombie[] z = { null, null };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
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
				helper.assertTrue(summons(s).size() == 12, "Soldats debout : " + summons(s).size());
				Summon man = summons(s).getFirst();
				helper.assertFalse(SpellCaster.active(s.caster).canAffect(man), "Un soldat n'est pas une cible pour son lanceur");
				man.hurtServer(s.level, s.level.damageSources().indirectMagic(s.caster, s.caster), 10);
				near(helper, man.getHealth(), 40, 0, "Vie d'un soldat");
				man.hurtServer(s.level, s.level.damageSources().mobAttack(z[0]), 500);
				helper.assertTrue(summons(s).size() == 11, "Un soldat à bout de vie se brise");
			}
			if (k == 92) {
				SpellCaster.ability(s.caster);
			}
			if (k == 100) {
				near(helper, lost(z[0]), 0, 0, "Lances baissées : pas encore de coup");
			}
			if (k == 134) {
				Arcanum.LOGGER.info("[ultimes] cohorte : {} points, {} particules au plus, pire tick {} ms, moyen {} ms", lost(z[0]), most[0], TICK[1] / 1e6, TICK[2] / 1e6 / Math.max(1, TICK[3]));
				near(helper, lost(z[0]), 160, 0.5, "Huit soldats sur la même cible");
				near(helper, lost(z[1]), 0, 0, "On saute par-dessus la charge");
				helper.assertTrue(summons(s).isEmpty(), "Fin de la charge : plus de soldat");
				helper.assertTrue(most[0] <= 180, "Particules par tick : " + most[0]);
				AABB all = new AABB(s.o).inflate(60);
				helper.assertTrue(s.level.getEntitiesOfClass(ItemEntity.class, all).isEmpty() && s.level.getEntitiesOfClass(ExperienceOrb.class, all).isEmpty(), "Aucun butin");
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
				near(helper, z[0] - s.at(0, 0, 0.5 + 7 + 2.5).z, 10, 0.8, "40 ticks de marche");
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
				helper.assertTrue(SpellCaster.background(s.caster).size() + (SpellCaster.isActive(s.caster) ? 1 : 0) >= 1 && summons(s).size() == 12, "La cohorte marche pendant un autre sort");
				near(helper, summons(s).getFirst().getYRot(), 10, 3, "Deux degrés par tick");
				s.caster.setYRot(0);
			}
			if (k == 405) {
				helper.assertTrue(summons(s).size() == 12, "Encore debout : " + summons(s).size());
				double far = summons(s).stream().mapToDouble(e -> e.distanceTo(s.caster)).max().orElse(0);
				helper.assertTrue(far <= 29.5, "Trop loin : " + far);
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

	private static void aim(ServerPlayer p, Vec3 at) {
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
				helper.assertTrue(summons(s).size() == 12, "Debout");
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

	/** Marques effacées, bouclier de 10, 30 points en 200 ticks ; le mort-vivant ralentit sans être blessé ; dehors, rien ; tout s'en va. */
	@GameTest(maxTicks = 2400, environment = "arcanum:ultimes_7")
	public void dawnHeals(GameTestHelper helper) {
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
				near(helper, ally[0].getAbsorptionAmount(), 10, 0, "Bouclier");
				near(helper, s.caster.getAbsorptionAmount(), 10, 0, "Bouclier du lanceur");
				helper.assertFalse(Combat.has(ally[0], com.tsukanix.arcanum.combat.Mark.BURNING), "La marque doit tomber");
				near(helper, ally[1].getAbsorptionAmount(), 0, 0, "Dehors : rien");
			}
			if (k == 130) {
				helper.assertTrue(z[0].hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "Le mort-vivant ralentit");
			}
			if (k == 285) {
				near(helper, ally[0].getHealth(), 50, 0.5, "30 points rendus");
				near(helper, s.caster.getHealth(), 80, 0.5, "Le lanceur aussi");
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
}
