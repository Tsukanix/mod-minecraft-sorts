package com.tsukanix.arcanum.spell;

import static com.tsukanix.arcanum.spell.LotOneGameTests.TICK;
import static com.tsukanix.arcanum.spell.LotOneGameTests.lost;
import static com.tsukanix.arcanum.spell.LotOneGameTests.near;
import static com.tsukanix.arcanum.spell.LotOneGameTests.particles;
import static com.tsukanix.arcanum.spell.LotOneGameTests.timer;
import static com.tsukanix.arcanum.spell.UltimatesGameTests.foe;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.fx.Fx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.spell.LotOneGameTests.Stage;
import com.tsukanix.arcanum.spell.impl.SealedCourtSpell;
import com.tsukanix.arcanum.summon.Summon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Derniers ultimes (docs/FICHES-SORTS.md, n° 24 et 26) : Colonne du zénith, Domaine du verdict. */
public class LastUltimatesGameTests {
	private static void quiet(Stage s) {
		s.helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets : " + Fx.entityCount(s.caster.getUUID()));
		s.helper.assertFalse(SpellCaster.isActive(s.caster), "Le sort continue");
		s.helper.assertTrue(s.caster.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.05 && s.caster.getAttributeValue(Attributes.JUMP_STRENGTH) > 0.1, "Le lanceur reste cloué");
		s.helper.assertTrue(SealedCourtSpell.open() == 0, "Un domaine reste ouvert");
	}

	private static int glass(Stage s) {
		return s.count(Blocks.TINTED_GLASS) + s.count(Blocks.STAINED_GLASS.black()) + s.count(Blocks.STAINED_GLASS.brown());
	}

	private static void log(String what, float lost, int most) {
		Arcanum.LOGGER.info("[ultimes] {} : {} points, {} particules au plus, pire tick {} ms, moyen {} ms", what, lost, most, TICK[1] / 1e6, TICK[2] / 1e6 / Math.max(1, TICK[3]));
	}

	// ------------------------------------------------------------------ Colonne du zénith

	/** Dans la colonne, même sous un toit : 8 coups, 500. À 7 blocs : un peu moins ; à 14 blocs sous un toit : rien. Rien avant t100. Le sol devient du verre. */
	@GameTest(maxTicks = 1600, environment = "arcanum:ultimes_13")
	public void zenithHits(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		Zombie[] z = { null, null, null, null };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[3] = s.dummy(-6.5, 0, 28.5);
				for (int x = -9; x <= -5; x++) {
					for (int d = 26; d <= 30; d++) {
						s.block(x, 4, d, Blocks.STONE);
					}
				}
				z[0] = s.dummy(0.5, 0, 16.5);
				z[1] = s.dummy(4.5, 0, 16.5);
				z[2] = s.dummy(0.5, 0, 23.5);
				for (int x = -1; x <= 1; x++) {
					for (int d = 15; d <= 17; d++) {
						s.block(x, 7, d, Blocks.STONE);
					}
				}
				particles(s.caster);
				timer();
				s.press(Spells.ZENITH_COLUMN);
			}
			if (k >= 0 && k <= 245) {
				s.put(z[0], 0.5, 0, 16.5);
				s.put(z[1], 4.5, 0, 16.5);
				s.put(z[2], 0.5, 0, 23.5); // chaque coup la repousse un peu
				s.look(s.at(0.5, 0, 16.5));
			}
			if (k >= 1 && k <= 282) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 98) {
				near(helper, lost(z[0]), 0, 0, "Rien avant la première seconde de colonne");
				helper.assertTrue(s.caster.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "Le lanceur ne marche pas");
			}
			if (k == 246) {
				log("colonne", lost(z[0]), most[0]);
				near(helper, lost(z[0]), 500, 1, "Huit coups au centre");
				near(helper, lost(z[1]), 500, 1, "Dans la colonne, à quatre blocs du centre");
				near(helper, lost(z[2]), 484, 8, "À sept blocs, la chaleur");
				near(helper, lost(z[3]), 0, 0, "À l'abri sous un toit");
				helper.assertTrue(glass(s) > 1000 && glass(s) <= 1400, "Sol vitrifié : " + glass(s));
			}
			if (k == 290) {
				helper.assertTrue(most[0] <= 260, "Particules par tick : " + most[0]);
				quiet(s);
			}
			return k == 290;
		});
	}

	/** Une cible qui court (0,28 bloc par tick) dès le verrou sort de la colonne et ne prend que sa chaleur ; ralentie à 0,17, elle prend tout. */
	@GameTest(maxTicks = 2400, environment = "arcanum:ultimes_14")
	public void zenithChase(GameTestHelper helper) {
		Stage s = new Stage(helper, 76);
		Zombie[] z = { null };
		int[] hits = { 0 };
		float[] last = { 0 };
		s.run(t -> {
			int k = (t - 5) % 320;
			boolean slow = t - 5 >= 320;
			double from = 14.5;
			if (k == 0 && t >= 5) {
				if (z[0] != null) {
					near(helper, lost(z[0]), 435, 45, "Elle court plus vite que la colonne : la chaleur seulement");
					z[0].discard();
				}
				SpellCaster.clearCooldowns(s.caster);
				z[0] = s.dummy(0.5, 0, from);
				last[0] = 0;
				hits[0] = 0;
				s.press(Spells.ZENITH_COLUMN);
			}
			if (k >= 0 && t >= 5) {
				double at = from + Math.clamp(k - 60, 0, 185) * (slow ? 0.17 : 0.28);
				s.put(z[0], 0.5, 0, at);
				s.look(s.at(0.5, 0, at));
				if (lost(z[0]) - last[0] > 62) { // un coup entier
					hits[0]++;
				}
				last[0] = lost(z[0]);
			}
			if (slow && k == 300) {
				helper.assertTrue(hits[0] >= 6, "Coups entiers sur une cible lente : " + hits[0]);
				quiet(s);
			}
			return slow && k == 300;
		});
	}

	/** Coupée pendant l'incantation ou pendant la colonne : plus un dégât, plus un effet, plus de musique. */
	@GameTest(maxTicks = 1200, environment = "arcanum:ultimes_15")
	public void zenithInterrupted(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		Zombie[] z = { null };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 16.5);
				s.look(s.at(0.5, 0, 16.5));
				s.press(Spells.ZENITH_COLUMN);
			}
			if (k == 40) {
				helper.assertTrue(Combat.interrupt(s.caster), "On doit pouvoir couper l'incantation");
			}
			if (k == 90) {
				near(helper, lost(z[0]), 0, 0, "Coupée : aucun dégât");
				helper.assertTrue(glass(s) == 0, "Coupée : sol intact");
				quiet(s);
				SpellCaster.clearCooldowns(s.caster);
				s.press(Spells.ZENITH_COLUMN);
			}
			if (k == 90 + 130) {
				near(helper, lost(z[0]), 125, 0.5, "Deux coups");
				helper.assertTrue(Combat.interrupt(s.caster), "On doit pouvoir couper le lanceur pendant qu'il guide la colonne");
			}
			if (k == 90 + 180) {
				near(helper, lost(z[0]), 125, 0.5, "Coupée : plus de coup");
				helper.assertTrue(SpellMusic.SpellScore.heardBy(s.caster) == null, "La musique continue");
				quiet(s);
			}
			return k == 90 + 180;
		});
	}

	// ------------------------------------------------------------------ Domaine du verdict

	private static ServerPlayer accused(Stage s, double x, double z) {
		ServerPlayer p = foe(s, x, z);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		p.setHealth(1000);
		return p;
	}

	private static java.util.List<Summon> seals(Stage s) {
		return s.level.getEntitiesOfClass(Summon.class, new AABB(s.o).inflate(40), e -> e.getType() == Summon.SEAL);
	}

	private static void leave(GameTestHelper helper, ServerPlayer... all) {
		for (ServerPlayer p : all) {
			GameTestSupport.remove(helper, p);
		}
	}

	/** 0, 2 et 6 sorts : 0, 2 et 4 lames. Une créature : une lame par coup porté. Personne ne sort ; le lanceur n'a droit qu'aux petits sorts. */
	@GameTest(maxTicks = 1600, environment = "arcanum:ultimes_18")
	public void courtCounts(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		ServerPlayer[] p = new ServerPlayer[3];
		Zombie[] z = { null };
		int[] most = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				p[0] = accused(s, 5, 6);
				p[1] = accused(s, -5, 6);
				p[2] = accused(s, 0.5, 10);
				z[0] = s.dummy(6, 0, -5);
				particles(s.caster);
				timer();
				s.press(Spells.SEALED_COURT);
			}
			if (k >= 1 && k <= 350) {
				most[0] = Math.max(most[0], particles(s.caster));
			}
			if (k == 40) {
				SealedCourtSpell.noted(p[2]); // le domaine n'est pas encore fermé : ne compte pas
				helper.assertTrue(seals(s).isEmpty(), "Pas de sceau avant la fermeture");
			}
			if (k == 60) {
				helper.assertTrue(seals(s).size() == 3 && SealedCourtSpell.open() == 1, "Trois sceaux : " + seals(s).size());
				helper.assertFalse(SpellCaster.press(s.caster, Spells.STOLEN_SUN), "Pas de grand sort dans son domaine");
				helper.assertTrue(SpellCaster.press(s.caster, Spells.EMBER), "Un petit sort est permis");
				SpellCaster.release(s.caster, false);
				s.put(p[1], 30, 0, 6); // un élan le porte dehors
			}
			if (k == 64) {
				helper.assertTrue(Math.hypot(p[1].getX() - s.caster.getX(), p[1].getZ() - s.caster.getZ()) < 20.6, "On ne sort pas");
				helper.assertTrue(s.level.noCollision(p[1]) && Math.abs(p[1].getY() - s.o.getY()) < 4.5, "Ramené là où il tient debout : " + p[1].position());
			}
			if (k == 80) {
				helper.assertTrue(SpellCaster.press(p[1], Spells.GUST), "L'accusé peut lancer"); // un vrai lancement
			}
			if (k == 100) {
				SpellCaster.release(p[1], false);
			}
			if (k == 110) {
				SealedCourtSpell.noted(p[1]);
			}
			if (k >= 120 && k < 240 && k % 20 == 0) {
				SealedCourtSpell.noted(p[2]);
			}
			if (k == 150 || k == 155 || k == 200) { // deux coups comptés : un par seconde au plus
				p[0].damageCooldownTime = 0;
				p[0].hurtServer(s.level, s.level.damageSources().mobAttack(z[0]), 1);
			}
			if (k == 306) {
				p[0].setHealth(1000);
				p[1].setHealth(1000);
				p[2].setHealth(1000);
				z[0].setHealth(1000);
			}
			if (k == 330) {
				log("verdict", lost(p[2]), most[0]);
				near(helper, lost(p[0]), 0, 0, "Aucun sort");
				near(helper, lost(p[1]), 250, 0.5, "Deux sorts");
				near(helper, lost(p[2]), 500, 0.5, "Six sorts, quatre lames");
				near(helper, lost(z[0]), 250, 0.5, "Créature : deux coups comptés");
			}
			if (k == 365) {
				helper.assertTrue(most[0] <= 200, "Particules par tick : " + most[0]);
				helper.assertTrue(seals(s).isEmpty(), "Il reste un sceau");
				helper.assertTrue(s.pristine(), "Le sol a changé");
				quiet(s);
				leave(helper, p);
			}
			return k == 365;
		});
	}

	/** Trois sceaux brisés : pas de verdict, on sort. Puis un accusé déconnecté et un lanceur interrompu : rien ne reste. */
	@GameTest(maxTicks = 1600, environment = "arcanum:ultimes_19")
	public void courtOpens(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		ServerPlayer[] p = new ServerPlayer[2];
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				p[0] = accused(s, 5, 6);
				p[1] = accused(s, -5, 6);
				s.press(Spells.SEALED_COURT);
			}
			if (k == 70) {
				for (int i = 0; i < 4; i++) {
					SealedCourtSpell.noted(p[0]);
				}
				Summon seal = seals(s).getFirst();
				seal.hurtServer(s.level, s.level.damageSources().playerAttack(s.caster), 50);
				helper.assertTrue(seals(s).size() == 3, "Le lanceur ne brise pas ses sceaux");
			}
			if (k == 80 || k == 90 || k == 100) {
				seals(s).getFirst().hurtServer(s.level, s.level.damageSources().playerAttack(p[0]), 50);
			}
			if (k == 104) {
				helper.assertTrue(SealedCourtSpell.open() == 0, "Tous brisés : ouvert");
				s.put(p[0], 5, 0, 30);
			}
			if (k == 110) {
				helper.assertTrue(p[0].getZ() - s.o.getZ() > 29, "On peut sortir");
			}
			if (k == 180) {
				near(helper, lost(p[0]), 0, 0, "Pas de verdict");
				quiet(s);
				s.put(p[0], 5, 0, 6);
				SpellCaster.clearCooldowns(s.caster);
				s.press(Spells.SEALED_COURT);
			}
			if (k == 180 + 70) {
				SealedCourtSpell.noted(p[0]);
				SealedCourtSpell.noted(p[1]);
				GameTestSupport.remove(helper, p[1]);
			}
			if (k == 180 + 100) {
				SpellCaster.cancelAll(s.caster);
				SpellCaster.active(s.caster).cancel();
			}
			if (k == 180 + 130) {
				helper.assertTrue(seals(s).isEmpty(), "Il reste un sceau");
				near(helper, lost(p[0]), 0, 0, "Arrêté : pas de verdict");
				quiet(s);
				leave(helper, p[0]);
			}
			return k == 180 + 130;
		});
	}

	/** Deux ultimes de plus : tier 4, un bâton chacun. */
	@GameTest
	public void lastUltimatesExist(GameTestHelper helper) {
		for (Spell spell : new Spell[] { Spells.ZENITH_COLUMN, Spells.SEALED_COURT }) {
			helper.assertTrue(SpellTiers.of(spell) == 4, spell.id() + " doit être de tier 4");
			helper.assertTrue(com.tsukanix.arcanum.item.ModItems.spellStaffs().stream().anyMatch(i -> i.spell() == spell), spell.id() + " n'a pas de bâton");
		}
		helper.assertTrue(SpellTiers.spells(4).size() == 13, "Treize ultimes : " + SpellTiers.spells(4).size());
		helper.succeed();
	}
}
