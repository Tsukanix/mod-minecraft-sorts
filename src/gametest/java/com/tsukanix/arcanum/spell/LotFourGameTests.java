package com.tsukanix.arcanum.spell;

import static com.tsukanix.arcanum.spell.LotOneGameTests.TICK;
import static com.tsukanix.arcanum.spell.LotOneGameTests.lost;
import static com.tsukanix.arcanum.spell.LotOneGameTests.near;
import static com.tsukanix.arcanum.spell.LotOneGameTests.particles;
import static com.tsukanix.arcanum.spell.LotOneGameTests.timer;
import static com.tsukanix.arcanum.spell.UltimatesGameTests.foe;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.Fx;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.LotOneGameTests.Stage;
import com.tsukanix.arcanum.spell.impl.ClearRainSpell;
import com.tsukanix.arcanum.spell.impl.InkDoublesSpell;
import com.tsukanix.arcanum.spell.impl.RuneMillSpell;
import com.tsukanix.arcanum.spell.impl.TwinGatesSpell;
import com.tsukanix.arcanum.summon.InkDouble;
import com.tsukanix.arcanum.summon.Summon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Quatrième lot, tier 2 (docs/FICHES-SORTS.md, n° 9, 11, 12, 13) : Moulin à runes, Doubles d'encre, Pluie claire, Deux-Portes. */
public class LotFourGameTests {
	private static void quiet(Stage s) {
		s.helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets : " + Fx.entityCount(s.caster.getUUID()));
		s.helper.assertFalse(SpellCaster.isActive(s.caster), "Le sort continue");
		s.helper.assertTrue(s.caster.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.09, "Le lanceur reste lent");
		s.helper.assertTrue(TwinGatesSpell.count() == 0 && ClearRainSpell.open() == 0, "Une porte ou une pluie reste");
		s.helper.assertTrue(s.level.getEntitiesOfClass(Summon.class, new AABB(s.o).inflate(60)).isEmpty(), "Une créature du sort reste");
		s.helper.assertTrue(s.level.getEntitiesOfClass(Mannequin.class, new AABB(s.o).inflate(60)).isEmpty(), "Un double reste");
	}

	private static float mana(Stage s) {
		return Mana.get(s.caster).current();
	}

	private static void log(String what, float lost, int most) {
		Arcanum.LOGGER.info("[lot4] {} : {} points, {} particules au plus, pire tick {} ms, moyen {} ms", what, lost, most, TICK[1] / 1e6, TICK[2] / 1e6 / Math.max(1, TICK[3]));
	}

	// ------------------------------------------------------------------ Moulin à runes

	/** 30 traits, au moins 26 au but à 15 blocs, brûlure au 8e ; collé : 60. Un mur arrête tout. Coupé à t12 : rien. */
	@GameTest(maxTicks = 1600, environment = "arcanum:lot4_1")
	public void runeMill(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		Zombie[] z = { null };
		int[] most = { 0, -1 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 15.5);
				particles(s.caster);
				timer();
				s.press(Spells.RUNE_MILL);
			}
			if (k >= 0 && k < 420) {
				s.put(s.caster, 0.5, 0, 0.5);
				s.look(s.at(0.5, 1, k < 110 ? 15.5 : 3.5));
			}
			if (k >= 0 && k <= 100) {
				s.put(z[0], 0.5, 0, 15.5);
				most[0] = Math.max(most[0], particles(s.caster));
				if (most[1] < 0 && Combat.has(z[0], Mark.BURNING)) {
					most[1] = Math.round(lost(z[0]) / 2);
				}
			}
			if (k == 19) {
				near(helper, lost(z[0]), 0, 0, "Rien pendant la première seconde");
				near(helper, (float) s.caster.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.06, 0.001, "Vitesse");
			}
			if (k == 78) {
				SpellContext ctx = SpellCaster.active(s.caster);
				helper.assertTrue(RuneMillSpell.fired(ctx) >= 28, "Traits tirés : " + RuneMillSpell.fired(ctx));
			}
			if (k == 105) {
				log("moulin", lost(z[0]), most[0]);
				helper.assertTrue(lost(z[0]) >= 51.9 && lost(z[0]) <= 60.1, "Au moins 26 traits sur 30 : " + lost(z[0]) / 2);
				helper.assertTrue(most[1] == 8, "Brûlure au 8e trait : " + most[1]);
				helper.assertTrue(most[0] <= 90, "Particules par tick : " + most[0]);
				quiet(s);
				SpellCaster.clearCooldowns(s.caster);
				Combat.reset(z[0]);
				z[0].setHealth(1000);
			}
			if (k >= 110 && k < 420) {
				s.put(z[0], 0.5, 0, 3.5);
			}
			if (k == 180) {
				s.press(Spells.RUNE_MILL);
			}
			if (k == 285) {
				near(helper, lost(z[0]), 60, 0.1, "De près, tout touche");
				SpellCaster.clearCooldowns(s.caster);
				Combat.reset(z[0]);
				z[0].setHealth(1000);
				s.press(Spells.RUNE_MILL);
			}
			if (k == 297) {
				helper.assertTrue(Combat.interrupt(s.caster), "On doit pouvoir le couper");
			}
			if (k == 330) {
				near(helper, lost(z[0]), 0, 0, "Coupé à t12 : aucun trait");
				quiet(s);
				for (int x = -1; x <= 1; x++) {
					for (int y = 0; y <= 3; y++) {
						s.block(x, y, 2, Blocks.STONE);
					}
				}
				Combat.reset(s.caster);
				SpellCaster.clearCooldowns(s.caster);
				s.press(Spells.RUNE_MILL);
			}
			if (k == 380) {
				near(helper, lost(z[0]), 0, 0, "Un mur arrête tout");
				SpellCaster.release(s.caster, false);
			}
			if (k == 415) {
				quiet(s);
			}
			return k == 415;
		});
	}

	// ------------------------------------------------------------------ Doubles d'encre

	/** Deux doubles à t10, quatre coups, marque ; deux échanges exacts, pas trois ; plus rien à t171. */
	@GameTest(maxTicks = 1200, environment = "arcanum:lot4_2")
	public void inkDoubles(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Zombie[] z = { null };
		int[] most = { 0 };
		boolean[] marked = { false };
		SpellContext[] ctx = { null };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 9.5);
				s.look(z[0].getEyePosition());
				particles(s.caster);
				timer();
				s.press(Spells.INK_DOUBLES);
				ctx[0] = SpellCaster.active(s.caster);
				helper.assertTrue(s.caster.hasEffect(MobEffects.INVISIBILITY), "Invisible un instant");
			}
			if (k >= 1 && k <= 172) {
				most[0] = Math.max(most[0], particles(s.caster));
				marked[0] |= Combat.has(z[0], Mark.MARKED);
				s.put(z[0], 0.5, 0, 9.5);
			}
			if (k == 9) {
				helper.assertTrue(InkDoublesSpell.alive(ctx[0]).isEmpty(), "Pas encore de doubles");
			}
			if (k == 12) {
				List<InkDouble> all = InkDoublesSpell.alive(ctx[0]);
				helper.assertTrue(all.size() == 2, "Deux doubles : " + all.size());
				helper.assertFalse(ctx[0].canAffect(all.getFirst()), "Le lanceur ne blesse pas ses doubles");
				helper.assertFalse(all.getFirst().hurtServer(s.level, s.level.damageSources().playerAttack(s.caster), 5), "Ni à la main");
			}
			if (k == 90 || k == 95 || k == 100) {
				InkDouble d = InkDoublesSpell.alive(ctx[0]).getFirst();
				Vec3 a = s.caster.position();
				Vec3 b = d.position();
				s.look(d.getEyePosition());
				SpellCaster.secondary(s.caster);
				boolean swapped = s.caster.position().distanceTo(b) < 0.1 && d.position().distanceTo(a) < 0.1;
				helper.assertTrue(swapped == (k < 100), "Échange à " + k + " : " + swapped);
				helper.assertTrue(s.caster.position().distanceTo(s.at(0.5, 0, 9.5)) < 20, "Il reste sur le terrain");
			}
			if (k == 160) {
				log("doubles", lost(z[0]), most[0]);
				near(helper, lost(z[0]), 50, 0.5, "Quatre coups");
				helper.assertTrue(marked[0], "Le quatrième coup marque");
			}
			if (k == 185) {
				helper.assertTrue(most[0] <= 110, "Particules par tick : " + most[0]);
				quiet(s);
			}
			return k == 185;
		});
	}

	/** Un double détruit éclate et aveugle ; les deux détruits, le sort finit. Lanceur parti : rien ne reste. */
	@GameTest(maxTicks = 900, environment = "arcanum:lot4_3")
	public void inkDoublesBurst(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		ServerPlayer[] p = { null };
		SpellContext[] ctx = { null };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				p[0] = foe(s, 0.5, 14.5);
				s.look(p[0].getEyePosition());
				s.press(Spells.INK_DOUBLES);
				ctx[0] = SpellCaster.active(s.caster);
			}
			if (k == 12) {
				InkDouble d = InkDoublesSpell.alive(ctx[0]).getFirst();
				s.put(p[0], d.getX() - s.o.getX() + 1, 0, d.getZ() - s.o.getZ());
				helper.assertTrue(d.hurtServer(s.level, s.level.damageSources().playerAttack(p[0]), 50), "Un adversaire le blesse");
				helper.assertTrue(p[0].hasEffect(MobEffects.BLINDNESS), "Il aveugle en éclatant");
				helper.assertTrue(InkDoublesSpell.alive(ctx[0]).size() == 1, "Il n'en reste qu'un");
			}
			if (k == 14) {
				InkDoublesSpell.alive(ctx[0]).getFirst().hurtServer(s.level, s.level.damageSources().playerAttack(p[0]), 50);
			}
			if (k == 40) {
				quiet(s);
				SpellCaster.clearCooldowns(s.caster);
				s.press(Spells.INK_DOUBLES);
				ctx[0] = SpellCaster.active(s.caster);
			}
			if (k == 70) {
				helper.assertTrue(InkDoublesSpell.alive(ctx[0]).size() == 2, "Deux doubles");
				ctx[0].cancel();
			}
			if (k == 90) {
				quiet(s);
				GameTestSupport.remove(helper, p[0]);
			}
			return k == 90;
		});
	}

	/** Sans ennemi, ils se comportent comme des joueurs : près du lanceur, souvent à l'arrêt, et ils le suivent quand il s'éloigne. */
	@GameTest(maxTicks = 900, environment = "arcanum:lot4_11")
	public void inkDoublesIdle(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		SpellContext[] ctx = { null };
		Vec3[] was = { null, null };
		int[] still = { 0, 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				s.press(Spells.INK_DOUBLES);
				ctx[0] = SpellCaster.active(s.caster);
			}
			if (k >= 40 && k <= 120) {
				List<InkDouble> all = InkDoublesSpell.alive(ctx[0]);
				helper.assertTrue(all.size() == 2, "Deux doubles : " + all.size());
				for (int i = 0; i < 2; i++) {
					Vec3 at = all.get(i).position();
					if (was[i] != null && at.distanceTo(was[i]) < 0.02) {
						still[i]++;
					}
					was[i] = at;
					helper.assertTrue(at.distanceTo(s.caster.position()) < 8, "Trop loin du lanceur : " + at.distanceTo(s.caster.position()));
				}
			}
			if (k == 120) {
				helper.assertTrue(still[0] >= 12 && still[1] >= 12, "Ils s'arrêtent, au lieu de tourner en rond : " + still[0] + ", " + still[1]);
				s.put(s.caster, 0.5, 0, 14.5);
			}
			if (k == 165) {
				for (InkDouble d : InkDoublesSpell.alive(ctx[0])) {
					helper.assertTrue(d.distanceTo(s.caster) < 6, "Ils rejoignent le lanceur : " + d.distanceTo(s.caster));
				}
			}
			if (k == 185) {
				quiet(s);
			}
			return k == 185;
		});
	}

	// ------------------------------------------------------------------ Pluie claire

	/** Soigne 16 points, éteint, mouille jusqu'à 4 s après, éteint les feux, remplit un chaudron. Un vent dans le nuage l'écourte de 3 s. */
	@GameTest(maxTicks = 1400, environment = "arcanum:lot4_4")
	public void clearRain(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		Zombie[] z = { null, null };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(2.5, 0, 8.5);
				z[1] = s.dummy(0.5, 0, 20.5);
				z[0].setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET)); // sinon le soleil le rallume
				z[0].setRemainingFireTicks(400);
				s.block(-3, 0, 8, Blocks.CAULDRON);
				s.block(-2, -1, 10, Blocks.NETHERRACK);
				s.block(-2, 0, 10, Blocks.FIRE);
				s.look(s.at(0.5, 0, 8.5));
				particles(s.caster);
				timer();
				s.press(Spells.CLEAR_RAIN);
			}
			if (k >= 1 && k <= 260) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 35) { // le lanceur entre sous sa pluie
				helper.assertFalse(SpellCaster.active(s.caster).isHeld(), "Elle tombe seule");
				s.put(s.caster, 0.5, 0, 6.5);
				s.caster.getFoodData().setFoodLevel(10); // pas de repos naturel
				s.caster.setHealth(4);
				Combat.mark(s.caster, Mark.CHILLED, 400);
			}
			if (k == 51) {
				helper.assertFalse(Combat.has(s.caster, Mark.CHILLED), "La pluie retire toutes les marques des siens");
				helper.assertFalse(z[0].isOnFire(), "Le feu s'éteint");
				helper.assertTrue(Combat.has(z[0], Mark.WET), "Mouillée");
				helper.assertFalse(Combat.has(z[1], Mark.WET), "Dehors : sèche");
			}
			if (k == 196) {
				near(helper, s.caster.getHealth(), 20, 0.6, "Soin complet");
				helper.assertTrue(s.level.getBlockState(s.o.offset(-3, 0, 8)).is(Blocks.WATER_CAULDRON), "Chaudron rempli");
				helper.assertTrue(s.level.getBlockState(s.o.offset(-2, 0, 10)).isAir(), "Feu éteint");
			}
			if (k == 260) {
				helper.assertTrue(Combat.has(z[0], Mark.WET), "Encore mouillée à t260");
				log("pluie", lost(z[0]), most[0]);
				near(helper, lost(z[0]), 41, 5, "5 points par seconde à un mort-vivant (et le feu du début)");
				near(helper, lost(z[1]), 0, 0, "Dehors : rien");
				helper.assertTrue(most[0] <= 180, "Particules par tick : " + most[0]);
			}
			if (k == 280) {
				helper.assertFalse(Combat.has(z[0], Mark.WET), "Sèche à t280");
				quiet(s);
				SpellCaster.clearCooldowns(s.caster);
				s.put(s.caster, 0.5, 0, 0.5);
				s.look(s.at(0.5, 0, 8.5));
				s.press(Spells.CLEAR_RAIN);
			}
			if (k == 280 + 60) {
				s.look(s.at(0.5, 9, 8.5));
				s.press(Spells.GUST);
			}
			if (k == 280 + 62) {
				SpellCaster.release(s.caster, false);
			}
			if (k == 280 + 165) {
				quiet(s); // finie vers t130 au lieu de t190
			}
			return k == 280 + 165;
		});
	}

	// ------------------------------------------------------------------ Deux-Portes

	/** Élan gardé et tourné d'un quart de tour, 10 ticks entre deux passages, flèches, chute vers un mur, 10 dégâts ferment tout. */
	@GameTest(maxTicks = 1400, environment = "arcanum:lot4_5")
	public void twinGates(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Zombie[] z = { null };
		Arrow[] arrow = { null };
		int[] most = { 0 };
		int[] passed = { -1 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				for (int y = 0; y <= 4; y++) { // un mur à l'ouest, à dix blocs devant
					for (int d = 6; d <= 14; d++) {
						s.block(-6, y, d, Blocks.STONE);
					}
				}
				particles(s.caster);
				timer();
				s.press(Spells.TWIN_GATES);
				helper.assertTrue(TwinGatesSpell.count() == 1, "Une porte posée");
			}
			if (k == 10) {
				s.look(s.at(-5, 1.6, 10.5)); // face est du mur
				SpellCaster.secondary(s.caster);
				s.put(s.caster, 6.5, 0, -6.5);
			}
			if (k >= 1 && k <= 100) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 20) {
				z[0] = s.dummy(0.5, 0.05, 5.6);
			}
			if (k >= 20 && passed[0] < 0) { // elle entre dans la première porte (à z = 2,5) vers le nord, à 1 bloc par tick
				if (z[0].getX() < s.o.getX() - 2) {
					passed[0] = k;
					Vec3 v = z[0].getDeltaMovement();
					helper.assertTrue(v.x > 0.9 && v.x < 1.05 && Math.abs(v.z) < 0.05, "Sortie vers l'est, élan gardé : " + v);
				} else {
					helper.assertTrue(k < 35, "Elle n'a pas passé la porte : " + z[0].position().subtract(Vec3.atLowerCornerOf(s.o)));
					z[0].setDeltaMovement(0, 0, -1);
				}
			}
			if (passed[0] > 0 && k > passed[0] && k <= passed[0] + 8) { // on la remet dans la porte : refusée pendant 10 ticks
				s.put(z[0], 0.5, 0, 2.7);
				z[0].setDeltaMovement(0, 0, -0.4);
			}
			if (passed[0] > 0 && k == passed[0] + 9) {
				helper.assertTrue(z[0].getX() > s.o.getX() - 2, "Second passage refusé avant 10 ticks");
				z[0].discard();
			}
			if (k == 60) {
				arrow[0] = EntityTypes.ARROW.create(s.level, EntitySpawnReason.TRIGGERED);
				s.put(arrow[0], 0.5, 1.5, 9.5);
				arrow[0].setDeltaMovement(0, 0, -2);
				arrow[0].setNoGravity(true);
				s.level.addFreshEntity(arrow[0]);
				s.spawned.add(arrow[0]);
			}
			if (k == 66) {
				helper.assertTrue(arrow[0].getDeltaMovement().x > 1.5 && arrow[0].getX() > s.o.getX() - 6, "La flèche ressort du mur : " + arrow[0].getDeltaMovement() + " à " + arrow[0].position().subtract(Vec3.atLowerCornerOf(s.o)));
			}
			if (k == 100) {
				log("portes", 0, most[0]);
				Summon g = s.level.getEntitiesOfClass(Summon.class, new AABB(s.o).inflate(40)).getFirst();
				Zombie foe = s.dummy(8, 0, 20);
				g.hurtServer(s.level, s.level.damageSources().mobAttack(foe), 6);
				helper.assertTrue(TwinGatesSpell.count() == 1, "6 dégâts ne suffisent pas");
				g.damageCooldownTime = 0;
				g.hurtServer(s.level, s.level.damageSources().mobAttack(foe), 6);
			}
			if (k == 130) {
				helper.assertTrue(most[0] <= 60, "Particules par tick : " + most[0]);
				quiet(s);
			}
			return k == 130;
		});
	}

	/** Sans seconde porte : 15 de mana rendues après 100 ticks. Pas de place devant : rien n'est payé. Porte au plafond : on tombe. */
	@GameTest(maxTicks = 1200, environment = "arcanum:lot4_6")
	public void twinGatesPlaces(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		float[] mana = { 0 };
		Zombie[] z = { null };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				Mana.setInfinite(s.caster, false);
				Mana.set(s.caster, 60);
				s.press(Spells.TWIN_GATES);
				mana[0] = mana(s);
				near(helper, mana[0], 30, 0.5, "Payé");
			}
			if (k == 99) {
				mana[0] = mana(s);
				helper.assertTrue(TwinGatesSpell.count() == 1, "La porte attend encore");
			}
			if (k == 103) {
				helper.assertTrue(mana(s) >= mana[0] + 14.9, "15 de mana rendues : " + mana[0] + " puis " + mana(s));
				helper.assertTrue(TwinGatesSpell.count() == 0, "La porte se ferme");
				Mana.set(s.caster, 60);
				SpellCaster.clearCooldowns(s.caster);
				for (int x = -1; x <= 1; x++) {
					for (int y = 0; y <= 4; y++) {
						s.block(x, y, 1, Blocks.STONE);
						s.block(x, y, 2, Blocks.STONE);
						s.block(x, y, 3, Blocks.STONE);
					}
				}
				SpellCaster.press(s.caster, Spells.TWIN_GATES);
				helper.assertTrue(TwinGatesSpell.count() == 0 && mana(s) >= 59, "Pas de place : pas de porte, rien de payé");
			}
			if (k == 120) {
				Mana.setInfinite(s.caster, true);
				for (int x = 3; x <= 7; x++) {
					for (int d = 6; d <= 10; d++) {
						s.block(x, 6, d, Blocks.STONE);
					}
				}
				s.put(s.caster, 5.5, 0, 0.5);
				s.caster.setYRot(180); // la première porte vers le nord
				s.caster.setXRot(0);
				s.press(Spells.TWIN_GATES);
			}
			if (k == 125) {
				s.look(s.at(5.5, 6, 8.5));
				SpellCaster.secondary(s.caster);
				z[0] = s.dummy(5.5, 0.05, -3.2);
			}
			if (k > 125 && k < 140 && z[0].getZ() < s.o.getZ() + 3) {
				z[0].setDeltaMovement(0, 0, 0.4);
			}
			if (k == 140) {
				helper.assertTrue(z[0].getZ() > s.o.getZ() + 6 && z[0].getY() < s.o.getY() + 4.2, "Elle tombe du plafond : " + z[0].position().subtract(Vec3.atLowerCornerOf(s.o)));
			}
			if (k == 340) {
				quiet(s); // fermée seule après 200 ticks
			}
			return k == 340;
		});
	}

	/** Quatre sorts de tier 2 de plus dans le tableau, un bâton pour chacun des nouveaux. */
	@GameTest
	public void lotFourExists(GameTestHelper helper) {
		for (Spell spell : List.of(Spells.RUNE_MILL, Spells.INK_DOUBLES, Spells.CLEAR_RAIN, Spells.TWIN_GATES)) {
			helper.assertTrue(SpellTiers.of(spell) == 2, spell.id() + " doit être de tier 2");
			helper.assertTrue(com.tsukanix.arcanum.item.ModItems.spellStaffs().stream().anyMatch(i -> i.spell() == spell), spell.id() + " n'a pas de bâton");
		}
		Arcanum.LOGGER.info("[lot4] sorts par tier : {} {} {} {}", SpellTiers.spells(1).size(), SpellTiers.spells(2).size(), SpellTiers.spells(3).size(), SpellTiers.spells(4).size());
		helper.succeed();
	}
}
