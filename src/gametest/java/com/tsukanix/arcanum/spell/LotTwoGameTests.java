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
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.combat.Reaction;
import com.tsukanix.arcanum.fx.Fx;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.LotOneGameTests.Stage;
import com.tsukanix.arcanum.spell.impl.SnareRuneSpell;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Deuxième lot, tier 1 (docs/FICHES-SORTS.md) : Éventail d'acier, Fouet d'eau, Croissant de vent, Rune-piège. */
public class LotTwoGameTests {
	/** Les coups portés par ce lanceur, dans l'ordre. L'écoute s'arrête avec {@code stop}. */
	private static final class Hits {
		final List<Combat.Hit> list = new ArrayList<>();
		boolean on = true;

		Hits(ServerPlayer caster) {
			Combat.listen(hit -> {
				if (on && hit.attacker() == caster) {
					list.add(hit);
				}
			});
		}

		long on(LivingEntity e) {
			return list.stream().filter(h -> h.target() == e).count();
		}

		long reactions(Reaction r) {
			return list.stream().filter(h -> h.reaction() == r).count();
		}
	}

	/** Un joueur en survie, qu'on peut blesser, face au lanceur. */
	private static ServerPlayer foe(Stage s, double x, double z) {
		ServerPlayer p = GameTestSupport.player(s.helper);
		s.put(p, x, 0, z);
		p.setYRot(180);
		p.setXRot(0);
		p.getAbilities().invulnerable = false;
		p.hasChangedDimension();
		p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		p.setGameMode(GameType.SURVIVAL);
		p.setHealth(20);
		p.damageCooldownTime = 0;
		return p;
	}

	private static boolean clean(Stage s) {
		s.helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets : " + Fx.entityCount(s.caster.getUUID()));
		for (int x = -11; x <= 11; x++) {
			for (int z = -12; z <= 30; z++) {
				var b = s.level.getBlockState(s.o.offset(x, -1, z));
				s.helper.assertTrue(b.is((x + z) % 3 == 0 ? Blocks.STONE : Blocks.GRASS_BLOCK), "Le sol a changé en " + x + ", " + z + " : " + b);
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ Éventail d'acier

	/** À 2 blocs : 7 coups, 35 dégâts ; à 10 blocs : 1 ou 2 ; à 33 blocs : 1 encore ; cible marquée : une seule exécution ; un mur arrête tout. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot2_1")
	public void fanBlades(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		Hits hits = new Hits(s.caster);
		Zombie[] e = new Zombie[1];
		s.run(t -> {
			switch (t) {
				case 5 -> {
					e[0] = s.dummy(0.5, 0, 2.5);
					s.press(Spells.STEEL_FAN);
				}
				case 35 -> {
					helper.assertTrue(hits.on(e[0]) == 7, "Coups à 2 blocs : " + hits.on(e[0]));
					near(helper, lost(e[0]), 35, 0.5, "Dégâts à 2 blocs");
					helper.assertFalse(SpellCaster.isActive(s.caster), "Le sort est fini");
					e[0].discard();
					e[0] = s.dummy(0.5, 0, 10.5);
					s.press(Spells.STEEL_FAN);
				}
				case 65 -> {
					helper.assertTrue(hits.on(e[0]) >= 1 && hits.on(e[0]) <= 2, "Coups à 10 blocs : " + hits.on(e[0]));
					e[0].discard();
					e[0] = s.dummy(0.5, 0, 2.5);
					Combat.mark(e[0], Mark.MARKED);
					s.press(Spells.STEEL_FAN);
				}
				case 95 -> {
					helper.assertTrue(hits.on(e[0]) == 7 && hits.reactions(Reaction.EXECUTION) == 1, "Exécutions : " + hits.reactions(Reaction.EXECUTION));
					helper.assertFalse(Combat.has(e[0], Mark.MARKED), "La marque est consommée");
					e[0].discard();
					e[0] = s.dummy(0.5, 0, 6.5);
					for (int x = -4; x <= 4; x++) {
						for (int y = 0; y < 4; y++) {
							s.block(x, y, 4, Blocks.GLASS);
						}
					}
					s.press(Spells.STEEL_FAN);
				}
				case 150 -> {
					helper.assertTrue(lost(e[0]) == 0, "Le mur arrête les lames");
					for (int x = -4; x <= 4; x++) {
						for (int y = 0; y < 4; y++) {
							s.block(x, y, 4, Blocks.AIR);
						}
					}
					e[0].discard();
					e[0] = s.dummy(0.5, 0, 33.5);
					s.press(Spells.STEEL_FAN);
				}
				case 190 -> {
					hits.on = false;
					helper.assertTrue(hits.on(e[0]) == 1, "Coups à 33 blocs : " + hits.on(e[0]));
					return clean(s);
				}
				default -> {
				}
			}
			return false;
		});
	}

	/** Une garde levée de face n'encaisse qu'une lame, les autres rebondissent ; de dos, elle ne sert à rien. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot2_2")
	public void fanGuard(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Hits hits = new Hits(s.caster);
		ServerPlayer[] p = new ServerPlayer[1];
		s.run(t -> {
			if (t == 5) {
				p[0] = foe(s, 0.5, 2.5);
				s.spawned.add(p[0]);
				p[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
				p[0].setHealth(200);
				p[0].setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STAFF));
				Defense.raise(p[0]);
				helper.assertTrue(Defense.guarding(p[0]), "La garde doit se lever");
			}
			if (t == 20) { // la fenêtre de parade (8 ticks) est passée
				s.press(Spells.STEEL_FAN);
			}
			if (t == 50) {
				helper.assertTrue(hits.on(p[0]) == 1, "Lames encaissées par la garde : " + hits.on(p[0]));
				near(helper, 200 - p[0].getHealth(), 2.5, 0.3, "Une demi-lame passe");
				p[0].setYRot(0); // de dos
				p[0].setHealth(200);
				s.press(Spells.STEEL_FAN);
			}
			if (t == 80) {
				hits.on = false;
				helper.assertTrue(hits.on(p[0]) == 8, "De dos, les sept lames portent : " + (hits.on(p[0]) - 1));
				GameTestSupport.remove(helper, p[0]);
				s.spawned.remove(p[0]);
			}
			return t == 110 && clean(s);
		});
	}

	// ------------------------------------------------------------------ Fouet d'eau

	/** À 5 blocs : 2 coups, 25 dégâts, mouillé puis sec 5 s après ; à 9 blocs et derrière : rien. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot2_3")
	public void lashTwice(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Hits hits = new Hits(s.caster);
		Zombie[] e = new Zombie[3];
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				e[0] = s.dummy(0.5, 0, 5.5);
				e[1] = s.dummy(4, 0, 9.0); // à 9,2 blocs
				e[2] = s.dummy(0.5, 0, -2.5);
				s.press(Spells.WATER_LASH);
			}
			if (k == 6) {
				helper.assertTrue(hits.on(e[0]) == 1 && Combat.has(e[0], Mark.WET), "Aller : un coup, mouillé");
			}
			if (k == 25) {
				helper.assertTrue(hits.on(e[0]) == 2, "Coups : " + hits.on(e[0]));
				near(helper, lost(e[0]), 25, 0.5, "Dégâts");
				double moved = s.at(0, 0, 5.5).z - e[0].getZ();
				helper.assertTrue(Math.abs(moved - 1.2) < 0.3, "Ramené de " + moved + " blocs");
				helper.assertTrue(lost(e[1]) == 0 && lost(e[2]) == 0, "Hors de portée et derrière : rien");
			}
			if (k == 112) {
				hits.on = false;
				helper.assertFalse(Combat.has(e[0], Mark.WET), "Sec 100 ticks après le retour");
				return clean(s);
			}
			return false;
		});
	}

	/** Reculer entre les deux coups évite le retour ; un allié en feu est éteint, sans être blessé. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot2_4")
	public void lashDodgedAndAlly(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Hits hits = new Hits(s.caster);
		var board = s.level.getServer().getScoreboard();
		Zombie[] e = new Zombie[1];
		ServerPlayer[] ally = new ServerPlayer[1];
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				e[0] = s.dummy(0.5, 0, 7.5);
				ally[0] = foe(s, 2.5, 4.5);
				s.spawned.add(ally[0]);
				var team = board.addPlayerTeam("lot2_fouet");
				team.setAllowFriendlyFire(false);
				board.addPlayerToTeam(s.caster.getScoreboardName(), team);
				board.addPlayerToTeam(ally[0].getScoreboardName(), team);
				ally[0].igniteForSeconds(20);
				s.press(Spells.WATER_LASH);
			}
			if (k == 6) {
				helper.assertFalse(ally[0].isOnFire(), "L'allié est éteint");
				s.put(e[0], 0.5, 0, 9.5); // un pas en arrière
			}
			if (k == 30) {
				hits.on = false;
				helper.assertTrue(hits.on(e[0]) == 1, "Un seul coup : " + hits.on(e[0]));
				helper.assertTrue(hits.on(ally[0]) == 0, "L'allié n'est pas frappé");
				board.removePlayerTeam(board.getPlayerTeam("lot2_fouet"));
				GameTestSupport.remove(helper, ally[0]);
				s.spawned.remove(ally[0]);
			}
			return k == 60 && clean(s);
		});
	}

	// ------------------------------------------------------------------ Croissant de vent

	/** Instantané : 2 coups, 25, même relâché aussitôt ; rattrapé : 4 mana rendues ; un mur derrière lui : perdu. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot2_5")
	public void crescentReturns(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Hits hits = new Hits(s.caster);
		Zombie[] e = new Zombie[1];
		float[] mana = { 0, 0 };
		s.run(t -> {
			if (t == 5 || t == 105) {
				e[0] = s.dummy(0.5, 0, 10.5);
				s.press(Spells.WIND_CRESCENT);
			}
			if (t == 5 + 1 || t == 105 + 1 || t == 205 + 1) {
				SpellCaster.release(s.caster, false);
				helper.assertTrue(SpellCaster.isActive(s.caster), "Le croissant part");
			}
			if (t == 95) {
				helper.assertTrue(hits.on(e[0]) == 2, "Coups : " + hits.on(e[0]));
				near(helper, lost(e[0]), 25, 0.5, "Dégâts");
				helper.assertFalse(SpellCaster.isActive(s.caster), "Rattrapé");
				e[0].discard();
			}
			if (t == 107) {
				Mana.setInfinite(s.caster, false);
				Mana.set(s.caster, 40);
				mana[0] = 0;
			}
			if (t > 107 && t < 195) { // le plus grand saut de mana en un tick : le remboursement
				float now = Mana.get(s.caster).current();
				mana[0] = Math.max(mana[0], now - (t == 108 ? now : mana[1]));
				mana[1] = now;
			}
			if (t == 195) {
				helper.assertTrue(hits.on(e[0]) == 2, "Coups : " + hits.on(e[0]));
				near(helper, lost(e[0]), 25, 0.5, "Dégâts");
				helper.assertTrue(mana[0] >= 4 && mana[0] < 5.5, "Mana rendue : " + mana[0]);
				Mana.setInfinite(s.caster, true);
				e[0].discard();
			}
			if (t == 205) {
				s.press(Spells.WIND_CRESCENT);
			}
			if (t == 205 + 16) {
				for (int x = -4; x <= 4; x++) {
					for (int y = 0; y < 5; y++) {
						s.block(x, y, 4, Blocks.GLASS);
					}
				}
			}
			if (t == 205 + 20) {
				Mana.setInfinite(s.caster, false);
				Mana.set(s.caster, 40);
				mana[0] = 0;
				mana[1] = 40;
			}
			if (t > 205 + 20 && t < 300) {
				float now = Mana.get(s.caster).current();
				mana[0] = Math.max(mana[0], now - mana[1]);
				mana[1] = now;
			}
			if (t == 300) {
				hits.on = false;
				helper.assertFalse(SpellCaster.isActive(s.caster), "Dispersé par le mur");
				helper.assertTrue(mana[0] < 2, "Rien n'est rendu : " + mana[0]);
				return clean(s);
			}
			return false;
		});
	}

	// ------------------------------------------------------------------ Rune-piège

	/** Pas armée à t10 ; à t30 : un coup, cloué 2 s, marqué ; deux runes au plus ; tout s'efface après 30 s. */
	@GameTest(maxTicks = 3000, environment = "arcanum:lot2_6")
	public void snareCatches(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Hits hits = new Hits(s.caster);
		Zombie[] e = new Zombie[2];
		int[] rooted = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				s.look(s.at(0.5, 0, 6.5));
				s.press(Spells.SNARE_RUNE);
				helper.assertFalse(SpellCaster.isActive(s.caster), "Le lancement finit tout de suite");
				helper.assertTrue(SnareRuneSpell.count(s.caster) == 1, "Une rune");
			}
			if (k == 10) {
				e[0] = s.dummy(0.5, 0, 6.5);
			}
			if (k == 18) {
				helper.assertTrue(lost(e[0]) == 0 && SnareRuneSpell.count(s.caster) == 1, "Pas encore armée");
				s.put(e[0], 0.5, 0, 20.5);
			}
			if (k == 30) {
				s.put(e[0], 5.5, 0, 6.5); // à 5 blocs du centre
				e[1] = s.dummy(-5.5, 0, 6.5); // à 6 blocs : dedans aussi, mais plus loin
			}
			if (k > 30 && k < 100 && e[0].getAttributeValue(Attributes.MOVEMENT_SPEED) == 0) {
				rooted[0]++;
			}
			if (k == 45) {
				helper.assertTrue(hits.on(e[0]) == 1, "Coups : " + hits.on(e[0]));
				near(helper, lost(e[0]), 15, 0.5, "Dégâts");
				helper.assertTrue(Combat.has(e[0], Mark.MARKED), "Marqué");
				helper.assertTrue(hits.on(e[1]) == 0 && lost(e[1]) == 0, "Une seule cible par rune");
				e[1].discard();
			}
			if (k == 100) {
				near(helper, rooted[0], 40, 1, "Ticks cloué");
				helper.assertTrue(SnareRuneSpell.count(s.caster) == 0 && Fx.entityCount(s.caster.getUUID()) == 0, "La rune refermée s'efface");
				for (int i = 0; i < 3; i++) {
					s.look(s.at(-4 + 4 * i, 0, 7.5));
					s.press(Spells.SNARE_RUNE);
				}
				helper.assertTrue(SnareRuneSpell.count(s.caster) == 2, "Deux runes au plus : " + SnareRuneSpell.count(s.caster));
				s.put(e[0], -9.5, 0, 7.5); // la plus vieille a disparu : il ne risque rien
			}
			if (k == 100 + RUNE_LIFE - 20) {
				helper.assertTrue(hits.on(e[0]) == 1 && SnareRuneSpell.count(s.caster) == 2, "Encore là juste avant 30 s");
			}
			if (k == 100 + RUNE_LIFE + 15) {
				hits.on = false;
				helper.assertTrue(SnareRuneSpell.count(s.caster) == 0, "Effacées après 30 s");
				return clean(s);
			}
			return false;
		});
	}

	private static final int RUNE_LIFE = 600;

	/** Une vache qui porte un nom passe, un saut passe, une flèche la déclenche à vide, et tout s'efface quand le lanceur s'en va. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot2_7")
	public void snareCountered(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Hits hits = new Hits(s.caster);
		Zombie[] e = new Zombie[1];
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				s.look(s.at(0.5, 0, 6.5));
				s.press(Spells.SNARE_RUNE);
				var cow = EntityTypes.COW.create(s.level, EntitySpawnReason.TRIGGERED);
				cow.setNoAi(true);
				cow.setCustomName(net.minecraft.network.chat.Component.literal("Rose"));
				s.put(cow, 0.5, 0, 6.5);
				s.level.addFreshEntity(cow);
				s.spawned.add(cow);
			}
			if (k == 30) {
				helper.assertTrue(SnareRuneSpell.count(s.caster) == 1, "Une vache qui porte un nom ne la déclenche pas");
				s.spawned.removeLast().discard();
				e[0] = s.dummy(0.5, 1.4, 6.5);
				e[0].setNoGravity(true);
			}
			if (k == 40) {
				helper.assertTrue(SnareRuneSpell.count(s.caster) == 1 && lost(e[0]) == 0, "On passe par-dessus");
				s.put(e[0], 8.5, 0, 6.5);
				Arrow arrow = new Arrow(EntityTypes.ARROW, s.level);
				s.put(arrow, 0.5, 4, 6.5);
				arrow.setDeltaMovement(0, -2, 0);
				s.level.addFreshEntity(arrow);
				s.spawned.add(arrow);
			}
			if (k == 50) {
				helper.assertTrue(SnareRuneSpell.count(s.caster) == 0, "La flèche la déclenche");
			}
			if (k == 70) {
				helper.assertTrue(hits.list.isEmpty(), "Personne n'est touché");
				s.press(Spells.SNARE_RUNE);
			}
			if (k == 95) {
				helper.assertTrue(SnareRuneSpell.count(s.caster) == 1, "La vieille flèche plantée là ne déclenche rien");
				SpellCaster.cancelAll(s.caster);
				helper.assertTrue(SnareRuneSpell.count(s.caster) == 0, "Effacée");
			}
			if (k == 110) {
				hits.on = false;
				return clean(s);
			}
			return false;
		});
	}

	// ------------------------------------------------------------------ mesures

	/** Les quatre à la suite sur la même cible : particules et temps par tick, limites des fiches. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot2_8")
	public void lotTwoCost(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		int[] most = new int[4];
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				s.dummy(0.5, 0, 6.5);
				s.look(s.at(0.5, 1, 6.5));
				particles(s.caster);
				timer();
				s.press(Spells.STEEL_FAN);
			}
			if (k == 40) {
				s.press(Spells.WATER_LASH);
			}
			if (k == 80) {
				s.press(Spells.WIND_CRESCENT);
			}
			if (k == 180) {
				s.look(s.at(0.5, 0, 6.5));
				s.spawned.forEach(e -> s.put(e, 6.5, 0, 12.5));
				s.press(Spells.SNARE_RUNE);
			}
			if (k == 210) {
				s.spawned.forEach(e -> s.put(e, 0.5, 0, 6.5));
			}
			if (k >= 0) {
				int phase = k < 40 ? 0 : k < 80 ? 1 : k < 180 ? 2 : 3;
				most[phase] = Math.max(most[phase], particles(s.caster));
			}
			if (k == 270) {
				double mean = TICK[2] / 1e6 / Math.max(1, TICK[3]);
				Arcanum.LOGGER.info("[lot 2] particules par tick au plus : éventail {}, fouet {}, croissant {}, rune {} ; tick moyen {} ms, pire {} ms", most[0], most[1],
					most[2], most[3], String.format("%.2f", mean), String.format("%.1f", TICK[1] / 1e6));
				helper.assertTrue(most[0] <= 35 && most[1] <= 60 && most[2] <= 60 && most[3] <= 20, "Particules : " + java.util.Arrays.toString(most));
				helper.assertTrue(mean < 50, "Tick moyen : " + mean + " ms");
				return clean(s);
			}
			return false;
		});
	}
}
