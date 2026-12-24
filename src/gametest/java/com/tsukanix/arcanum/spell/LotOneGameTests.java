package com.tsukanix.arcanum.spell;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.combat.Reaction;
import com.tsukanix.arcanum.fx.Fx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.mana.Mana;

import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Premier lot des nouveaux sorts (docs/FICHES-SORTS.md) : Grappin runique, Mur levé, Mascaret, Orgue des tempêtes.
 * Les chiffres vérifiés sont ceux des fiches. Chaque test a son terrain à lui, au-dessus du gabarit (qui ne fait que
 * 8 blocs), et son environnement : ils ne tournent donc jamais ensemble.
 */
public class LotOneGameTests {
	private static final int Y = 120;
	/** Tronçons voisins à charger autour du terrain pour que les créatures y bougent. */
	private static final int MARGIN = 2;

	/** Un terrain plat de pierre et d'herbe, vers +z, avec un lanceur ; tout est rendu à la fin. */
	static final class Stage {
		final GameTestHelper helper;
		final ServerLevel level;
		final BlockPos o;
		final ServerPlayer caster;
		final List<Entity> spawned = new ArrayList<>();
		private final Map<BlockPos, BlockState> before = new HashMap<>();
		private final List<long[]> forced = new ArrayList<>();
		private final int length;

		Stage(GameTestHelper helper, int length) {
			this.helper = helper;
			this.level = helper.getLevel();
			this.length = length;
			BlockPos base = helper.absolutePos(BlockPos.ZERO);
			o = new BlockPos(base.getX(), Y, base.getZ());
			for (int x = (o.getX() - 24) >> 4; x <= (o.getX() + 24) >> 4; x++) {
				for (int z = (o.getZ() - 24) >> 4; z <= (o.getZ() + length + 16) >> 4; z++) {
					level.setChunkForced(x, z, true);
					level.getChunk(x, z);
					forced.add(new long[] { x, z });
				}
			}
			// Le jeu n'anime un tronçon que si ses voisins, à deux de distance, sont prêts. Ils se génèrent en arrière-plan, et le serveur
			// d'essai peut finir tous les ticks du test avant eux : on les attend ici.
			for (int x = ((o.getX() - 24) >> 4) - MARGIN; x <= ((o.getX() + 24) >> 4) + MARGIN; x++) {
				for (int z = ((o.getZ() - 24) >> 4) - MARGIN; z <= ((o.getZ() + length + 16) >> 4) + MARGIN; z++) {
					level.getChunk(x, z);
				}
			}
			for (int x = -11; x <= 11; x++) {
				for (int z = -12; z <= length; z++) {
					block(x, -1, z, (x + z) % 3 == 0 ? Blocks.STONE : Blocks.GRASS_BLOCK);
				}
			}
			caster = GameTestSupport.player(helper);
			put(caster, 0.5, 0, 0.5);
			caster.setYRot(0);
			caster.setXRot(0);
		}

		void block(int x, int y, int z, Block b) {
			BlockPos p = o.offset(x, y, z);
			before.putIfAbsent(p, level.getBlockState(p));
			level.setBlock(p, b.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
		}

		Vec3 at(double x, double y, double z) {
			return new Vec3(o.getX() + x, o.getY() + y, o.getZ() + z);
		}

		void put(Entity e, double x, double y, double z) {
			Vec3 v = at(x, y, z);
			e.snapTo(v.x, v.y, v.z);
		}

		/** Cible sans volonté, qui garde la physique du jeu (elle tombe et se fait pousser). */
		Zombie dummy(double x, double y, double z) {
			Zombie e = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.TRIGGERED);
			put(e, x, y, z);
			e.removeFreeWill();
			e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
			e.getAttribute(Attributes.ARMOR).setBaseValue(0);
			e.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
			e.setHealth(1000);
			e.setSilent(true);
			e.setPersistenceRequired();
			e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 9999, 0, false, false));
			level.addFreshEntity(e);
			spawned.add(e);
			return e;
		}

		void look(Vec3 target) {
			Vec3 to = target.subtract(caster.getEyePosition()).normalize();
			caster.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
			caster.setYHeadRot(caster.getYRot());
			caster.setXRot((float) -Math.toDegrees(Math.asin(to.y)));
		}

		void press(Spell spell) {
			helper.assertTrue(SpellCaster.press(caster, spell), spell.id() + " : press() refusé ; vie " + caster.getHealth() + ", mana " + Mana.get(caster) + ", sonné " + Combat.staggered(caster) + ", actif " + SpellCaster.isActive(caster) + ", recharge " + SpellCaster.cooldownLeft(caster, spell));
		}

		int count(Block b) {
			int n = 0;
			for (BlockPos p : BlockPos.betweenClosed(o.offset(-12, -2, -12), o.offset(12, 8, length))) {
				n += level.getBlockState(p).is(b) ? 1 : 0;
			}
			return n;
		}

		/** Blocs provisoires de ce terrain (le monde de test en garde parfois d'un essai précédent, coupé ailleurs). */
		int temporary() {
			int n = 0;
			for (BlockPos p : BlockPos.betweenClosed(o.offset(-24, -8, -24), o.offset(24, 12, length + 16))) {
				n += TempBlocks.holds(level, p) ? 1 : 0;
			}
			return n;
		}

		/** Le terrain est-il exactement comme au début ? */
		boolean pristine() {
			for (int x = -11; x <= 11; x++) {
				for (int z = -12; z <= length; z++) {
					if (!level.getBlockState(o.offset(x, -1, z)).is((x + z) % 3 == 0 ? Blocks.STONE : Blocks.GRASS_BLOCK)) {
						return false;
					}
				}
			}
			return true;
		}

		void close() {
			SpellCaster.cancelAll(caster);
			SpellCaster.background(caster).forEach(SpellContext::cancel);
			GameTestSupport.remove(helper, caster);
			spawned.forEach(Entity::discard);
			before.keySet().forEach(p -> TempBlocks.restore(level, p));
			before.forEach((p, b) -> level.setBlock(p, b, Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS));
			forced.forEach(c -> level.setChunkForced((int) c[0], (int) c[1], false));
		}

		/** Les tronçons viennent d'être chargés : avant quelques ticks, le jeu n'y fait pas encore bouger les créatures. */
		private boolean ready() {
			for (int z = 0; z <= length; z += 8) {
				if (!level.isPositionEntityTicking(o.offset(0, 0, z))) {
					return false;
				}
			}
			// Les sorts du groupe d'essais précédent finissent parfois au même endroit : on attend cinq ticks sans une particule (100 au plus).
			calm = particles(caster) == 0 ? calm + 1 : 0;
			return calm >= 5 || ++patience > 100;
		}

		private int calm;
		private int patience;

		/** Appelle {@code step} à chaque tick, à partir de 1 ; {@code true} = fini. Une erreur rend aussi le terrain. */
		void run(java.util.function.IntPredicate step) {
			int[] t = { 0 };
			boolean[] over = { false };
			helper.onEachTick(() -> {
				if (over[0]) {
					return;
				}
				if (t[0] == 0 && !ready()) {
					return;
				}
				try {
					if (step.test(++t[0])) {
						over[0] = true;
						close();
						helper.succeed();
					}
				} catch (RuntimeException e) {
					over[0] = true;
					close();
					throw e;
				}
			});
		}
	}

	static void near(GameTestHelper helper, double got, double want, double off, String what) {
		helper.assertTrue(Math.abs(got - want) <= off, what + " : " + got + " au lieu de " + want);
	}

	static float lost(LivingEntity e) {
		return e.getMaxHealth() - e.getHealth();
	}

	// ------------------------------------------------------------------ Grappin runique

	/** Ancre à 20 blocs : au moins 16 blocs en 40 ticks, 1,4 au plus ; aucun dégât ; un allié protégé ne s'accroche pas. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot1_1")
	public void grapplePulls(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		for (int x = -2; x <= 2; x++) {
			for (int y = 0; y < 6; y++) {
				s.block(x, y, 20, Blocks.STONE);
			}
		}
		Vec3 start = s.caster.position();
		double[] fastest = { 0 };
		double[] cable = { 0 };
		s.run(t -> {
			if (t == 5) {
				s.look(s.at(0.5, 4, 20));
				s.press(Spells.RUNIC_GRAPPLE);
			}
			// Un joueur de test n'a pas de client : on fait ici ce que ferait le sien.
			Vec3 v = s.caster.getDeltaMovement();
			if (t > 5 && SpellCaster.isActive(s.caster)) {
				fastest[0] = Math.max(fastest[0], v.length());
				Vec3 next = s.caster.position().add(v);
				if (next.z < s.o.getZ() + 19.6) {
					s.caster.setPos(next.x, Math.max(next.y, s.o.getY()), next.z);
				}
				cable[0] = Math.max(cable[0], Fx.entityCount(s.caster.getUUID()));
			}
			if (t == 45) {
				double far = s.caster.position().distanceTo(start);
				helper.assertTrue(far >= 16, "Parcouru seulement " + far);
				helper.assertTrue(fastest[0] <= 1.4001 && fastest[0] > 1, "Vitesse : " + fastest[0]);
				helper.assertTrue(cable[0] <= 14, "Trop d'entités d'effet : " + cable[0]);
				SpellCaster.release(s.caster, false);
				helper.assertFalse(SpellCaster.isActive(s.caster), "Relâché : le sort finit");
				helper.assertTrue(s.caster.getDeltaMovement().length() > 0.05, "L'élan est gardé");
			}
			if (t == 60) {
				helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets");
				return true;
			}
			return false;
		});
	}

	/** Sans cible, 4 mana rendues ; sur une créature, aucun dégât et c'est le lanceur qui bouge ; un coup d'acier coupe. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot1_2")
	public void grappleRefundsAndCuts(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Zombie[] target = { null };
		float[] mana = { 0 };
		s.run(t -> {
			switch (t) {
				case 5 -> {
					Mana.setInfinite(s.caster, false);
					Mana.set(s.caster, 50);
					mana[0] = Mana.get(s.caster).current();
					s.caster.setXRot(-40);
					s.press(Spells.RUNIC_GRAPPLE);
				}
				case 28 -> {
					helper.assertFalse(SpellCaster.isActive(s.caster), "Chaîne revenue à vide : sort fini");
					// 8 à l'ouverture, 0,2 par tick tenu (20 ticks), 4 rendues ; la mana remonte un peu toute seule.
					float spent = mana[0] - Mana.get(s.caster).current();
					helper.assertTrue(spent > 0 && spent < 8 - 4 + 0.2F * 20 + 0.1F, "Mana dépensée : " + spent);
					Mana.setInfinite(s.caster, true);
					target[0] = s.dummy(0.5, 0, 12.5);
				}
				case 33 -> {
					s.look(target[0].getBoundingBox().getCenter());
					s.press(Spells.RUNIC_GRAPPLE);
				}
				case 43 -> {
					helper.assertTrue(s.caster.getDeltaMovement().z > 0.3, "Le lanceur doit être tiré : " + s.caster.getDeltaMovement());
					helper.assertTrue(lost(target[0]) == 0 && target[0].getDeltaMovement().horizontalDistance() < 0.01, "La cible ne doit rien subir");
					// Un coup d'acier de 4 ou plus sur le lanceur (ici, annoncé directement au combat).
					ServerPlayer foe = GameTestSupport.player(helper);
					s.spawned.add(foe);
					s.caster.getAbilities().invulnerable = false;
					s.caster.hasChangedDimension();
					s.caster.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
					s.caster.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
					s.caster.setHealth(20);
					s.caster.damageCooldownTime = 0;
					helper.assertTrue(new SpellContext(Spells.RIFT, foe).damage(s.caster, 3), "Le coup doit porter");
				}
				case 46 -> {
					helper.assertFalse(SpellCaster.isActive(s.caster), "Chaîne coupée : sort fini");
					GameTestSupport.remove(helper, (ServerPlayer) s.spawned.removeLast());
				}
				default -> {
				}
			}
			return t == 68;
		});
	}

	// ------------------------------------------------------------------ Mur levé

	/** 28 blocs à t8, projectile arrêté, 60 dégâts le brisent, et 0 bloc à la fin, terrain identique. */
	@GameTest(maxTicks = 2500, environment = "arcanum:lot1_3")
	public void rampartStands(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Arrow[] arrow = { null };
		s.run(t -> {
			if (t == 5) {
				s.look(s.at(0.5, 0, 6.5));
				s.press(Spells.RAISED_RAMPART);
				SpellCaster.release(s.caster, false);
			}
			int k = t - 5;
			if (k == 8) {
				helper.assertTrue(s.count(Blocks.BARRIER) == 28, "Blocs à t8 : " + s.count(Blocks.BARRIER));
				helper.assertTrue(s.temporary() == 28, "Blocs provisoires suivis");
				helper.assertTrue(Spells.RAISED_RAMPART.combo() && SpellCaster.canCombo(s.caster, Spells.RIME), "On doit pouvoir lancer à l'abri");
			}
			if (k == 12) {
				arrow[0] = new Arrow(EntityTypes.ARROW, s.level);
				s.put(arrow[0], 0.5, 1.5, 12);
				arrow[0].setDeltaMovement(0, 0, -2);
				s.level.addFreshEntity(arrow[0]);
				s.spawned.add(arrow[0]);
			}
			if (k == 30) {
				helper.assertTrue(arrow[0].isRemoved() || arrow[0].getZ() > s.o.getZ() + 6.5, "La flèche a traversé : " + arrow[0].position());
				Ramparts.Wall w = Ramparts.at(s.level, s.o.offset(0, 1, 6));
				helper.assertTrue(w != null && w.part() < 1 && w.part() > 0.85F, "La flèche doit abîmer un peu le mur");
			}
			if (k == 251) {
				helper.assertTrue(s.count(Blocks.BARRIER) == 0 && s.temporary() == 0, "Blocs restants : " + s.count(Blocks.BARRIER));
				helper.assertTrue(s.pristine(), "Le sol a changé");
			}
			if (k == 262) {
				helper.assertFalse(SpellCaster.isActive(s.caster), "Le sort doit être fini");
				helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets");
				arrow[0].discard(); // tombée au pied, elle compterait encore
				s.press(Spells.RAISED_RAMPART);
			}
			if (k == 280) {
				Ramparts.Wall w = Ramparts.at(s.level, s.o.offset(0, 1, 6));
				helper.assertTrue(w != null, "Deuxième mur");
				w.hurt("a", 30, Vec3.ZERO);
				w.hurt("b", 29, Vec3.ZERO);
			}
			if (k == 283) {
				helper.assertTrue(s.count(Blocks.BARRIER) == 28, "59 dégâts : il tient");
				Ramparts.at(s.level, s.o.offset(0, 1, 6)).hurt("c", 1, Vec3.ZERO);
			}
			if (k == 286) {
				helper.assertTrue(s.count(Blocks.BARRIER) == 0, "60 dégâts : il se brise");
			}
			return k == 330;
		});
	}

	/** Clic gauche : un coup de 35, recul de 5 blocs à 1 près ; annulé (mort, départ), il ne reste rien. */
	@GameTest(maxTicks = 2300, environment = "arcanum:lot1_4")
	public void rampartPushes(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		Zombie[] z = { null, null };
		double[] from = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 12.5);
				z[1] = s.dummy(-8.5, 0, 12.5); // hors de la largeur du mur
				s.look(s.at(0.5, 0, 6.5));
				s.press(Spells.RAISED_RAMPART);
				SpellCaster.release(s.caster, false);
			}
			if (k == 20) {
				from[0] = z[0].getZ();
				SpellCaster.secondary(s.caster);
			}
			if (k == 60) {
				near(helper, lost(z[0]), 35, 0.5, "Dégâts du mur");
				near(helper, z[0].getZ() - from[0], 5, 1, "Recul");
				helper.assertTrue(lost(z[1]) == 0, "Hors du couloir : rien");
				helper.assertTrue(s.count(Blocks.BARRIER) == 0 && s.pristine(), "Terrain");
				helper.assertFalse(SpellCaster.isActive(s.caster), "Fini après la poussée");
				s.press(Spells.RAISED_RAMPART);
			}
			if (k == 80) {
				helper.assertTrue(s.count(Blocks.BARRIER) == 28, "Troisième mur");
				SpellCaster.active(s.caster).cancel();
			}
			if (k == 82) {
				helper.assertTrue(s.count(Blocks.BARRIER) == 0 && s.temporary() == 0, "Annulé : plus de blocs");
			}
			return k == 100;
		});
	}

	/** Perce-soleil et Faille s'arrêtent sur un mur adverse : devant, on est touché ; derrière, jamais ; un tier 3 ne brise pas un mur neuf. */
	@GameTest(maxTicks = 2300, environment = "arcanum:lot1_12")
	public void rampartShelters(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		Zombie[] z = { null, null };
		ServerPlayer[] owner = { null };
		float[] before = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 3.5);
				z[1] = s.dummy(0.5, 0, 9.5);
				owner[0] = UltimatesGameTests.foe(s, 0.5, 12.5);
				s.spawned.add(owner[0]);
				Mana.setInfinite(owner[0], true);
			}
			if (k == 1 || k == 100) {
				SpellCaster.clearCooldowns(owner[0]);
				UltimatesGameTests.aim(owner[0], s.at(0.5, 0, 6.5));
				helper.assertTrue(SpellCaster.press(owner[0], Spells.RAISED_RAMPART), "Mur refusé");
				SpellCaster.release(owner[0], false);
			}
			if (k >= 1) {
				s.put(z[0], 0.5, 0, 3.5); // le recul la pousserait
			}
			if (k == 15 || k == 115) {
				helper.assertTrue(s.count(Blocks.BARRIER) == 28, "Mur debout : " + s.count(Blocks.BARRIER));
				before[0] = lost(z[0]);
				s.look(s.at(0.5, 1.6, 9.5));
				s.press(k == 15 ? Spells.SUNPIERCER : Spells.RIFT);
			}
			if (k > 20 && k <= 60) {
				SpellCaster.secondary(s.caster); // ses trois balles
			}
			if (k >= 120 && k < 150 && (k - 120) % 5 == 0) { // trois traits, de gauche à droite puis retour
				int i = (k - 120) / 5;
				s.look(s.at(i % 4 == 0 || i % 4 == 3 ? -2.5 : 3.5, 1.6, 8.5));
				SpellCaster.secondary(s.caster);
			}
			if (k == 152) {
				SpellCaster.release(s.caster, false);
			}
			if (k == 70 || k == 230) {
				String what = k == 70 ? "Perce-soleil" : "Faille";
				helper.assertTrue(lost(z[0]) - before[0] >= 35, what + " doit toucher devant le mur : " + (lost(z[0]) - before[0]));
				near(helper, lost(z[1]), 0, 0, what + " derrière le mur");
				near(helper, lost(owner[0]), 0, 0, what + " : le maître du mur");
				helper.assertTrue(s.count(Blocks.BARRIER) == 28, what + " ne brise pas un mur neuf : " + s.count(Blocks.BARRIER));
				Ramparts.Wall w = Ramparts.at(s.level, s.o.offset(0, 1, 6));
				helper.assertTrue(w != null && w.part() < 0.6F, what + " doit entamer le mur");
				if (k == 70) {
					helper.assertTrue(s.pristine(), "Aucun tunnel derrière le mur");
				}
				for (SpellContext c : List.copyOf(SpellCaster.background(owner[0]))) {
					c.cancel();
				}
				if (SpellCaster.active(owner[0]) != null) {
					SpellCaster.active(owner[0]).cancel();
				}
			}
			if (k == 300) {
				GameTestSupport.remove(helper, owner[0]);
			}
			return k == 300;
		});
	}

	// ------------------------------------------------------------------ Mascaret

	/** Pleine charge, cible à 15 blocs : 3 coups (52,5), portée de 15 à 26 blocs, mouillée ; le feu s'éteint, pas d'eau. */
	@GameTest(maxTicks = 2300, environment = "arcanum:lot1_5")
	public void tidalBoreCarries(GameTestHelper helper) {
		Stage s = new Stage(helper, 58);
		Zombie[] z = { null, null };
		double[] from = { 0 };
		boolean[] wet = { false };
		float[] seen = { 0, 0 };
		s.block(3, 0, 20, Blocks.FIRE);
		for (int x = -11; x <= 11; x++) {
			for (int k = 30; k <= 34; k++) {
				s.block(x, 0, k, Blocks.STONE); // une marche à monter
			}
		}
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 15.5);
				z[1] = s.dummy(-10.5, 0, 15.5);
				from[0] = z[0].getZ();
				s.press(Spells.TIDAL_BORE);
			}
			if (k == 42) {
				SpellCaster.release(s.caster, false);
			}
			if (k > 42 && lost(z[0]) > seen[0]) {
				seen[0] = lost(z[0]);
				seen[1]++;
			}
			wet[0] |= k > 42 && Combat.has(z[0], Mark.WET);
			if (k == 130) {
				near(helper, lost(z[0]), 105, 0.5, "Dégâts du Mascaret");
				helper.assertTrue(seen[1] == 3, "Coups : " + seen[1]);
				double far = z[0].getZ() - from[0];
				helper.assertTrue(far >= 15 && far <= 26, "Portée de " + far);
				helper.assertTrue(wet[0] && Combat.has(z[0], Mark.WET), "Elle doit rester mouillée");
				helper.assertTrue(lost(z[1]) == 0, "Hors de la largeur : rien");
				helper.assertTrue(s.count(Blocks.WATER) == 0, "Eau laissée");
				helper.assertTrue(s.count(Blocks.FIRE) == 0, "Feu pas éteint");
			}
			if (k == 145) {
				helper.assertFalse(SpellCaster.isActive(s.caster), "Fini");
				helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets");
			}
			return k == 215;
		});
	}

	/** Derrière un mur de 7 blocs : rien, et la vague s'arrête là. */
	@GameTest(maxTicks = 2300, environment = "arcanum:lot1_6")
	public void tidalBoreBreaks(GameTestHelper helper) {
		Stage s = new Stage(helper, 58);
		for (int x = -11; x <= 11; x++) {
			for (int y = 0; y < 7; y++) {
				s.block(x, y, 14, Blocks.STONE);
			}
		}
		Zombie[] z = { null };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 16.5);
				s.press(Spells.TIDAL_BORE);
			}
			if (k == 42) {
				SpellCaster.release(s.caster, false);
			}
			if (k == 100) {
				helper.assertTrue(lost(z[0]) == 0, "Le mur doit arrêter la vague : " + lost(z[0]));
				helper.assertFalse(SpellCaster.isActive(s.caster), "Vague brisée : sort fini");
			}
			return k == 130;
		});
	}

	// ------------------------------------------------------------------ Orgue des tempêtes

	/** Cible fixe visée : 9 coups (500) entre t56 et t152 ; neuf clics justes : l'orage la frappe une fois de plus ; roussi remis. */
	@GameTest(maxTicks = 2700, environment = "arcanum:lot1_7")
	public void organStrikes(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		Zombie[] z = { null };
		float[] seen = { 0, 0, 0, 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(0.5, 0, 16.5);
				s.press(Spells.TEMPEST_ORGAN);
				helper.assertTrue(SpellMusic.SpellScore.heardBy(s.caster) != null, "La montée est muette");
			}
			if (k < 0 || k > 215 && k < 420) {
				return false;
			}
			if (k <= 215) {
				if (k <= 152) {
					s.put(z[0], 0.5, 0, 16.5);
				}
				s.look(z[0].position());
				if (k == 60) {
					SpellCaster.release(s.caster, false);
				}
				if (k >= 39 && k <= 136 && (k - 39) % 12 == 0) {
					SpellCaster.secondary(s.caster); // un tick d'avance : dans la fenêtre
				}
				if (lost(z[0]) > seen[0] + 0.01F) {
					seen[0] = lost(z[0]);
					seen[1]++;
					seen[2] = seen[2] == 0 ? k : seen[2];
					seen[3] = k;
				}
			}
			if (k == 150) {
				helper.assertTrue(com.tsukanix.arcanum.spell.impl.LotOneAccess.rightNotes(SpellCaster.active(s.caster)) == 9, "Neuf notes justes : "
					+ com.tsukanix.arcanum.spell.impl.LotOneAccess.rightNotes(SpellCaster.active(s.caster)));
			}
			if (k == 160) {
				near(helper, lost(z[0]), 500.6, 0.5, "Dégâts de l'orgue");
				helper.assertTrue(seen[1] == 9 && seen[2] >= 56 && seen[2] <= 58 && seen[3] >= 152 && seen[3] <= 154,
					"Coups : " + seen[1] + ", de t" + seen[2] + " à t" + seen[3]);
				helper.assertTrue(s.count(Blocks.COARSE_DIRT) > 0, "Le sol doit roussir");
			}
			if (k == 175) {
				helper.assertTrue(z[0].getZ() > s.o.getZ() + 19, "Accord final : la cible doit être repoussée, " + z[0].position());
			}
			if (k == 215) {
				near(helper, lost(z[0]), 550.6, 0.5, "L'orage des neuf notes justes");
				helper.assertFalse(SpellCaster.isActive(s.caster), "Fini");
				helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets");
			}
			if (k == 420) {
				helper.assertTrue(s.pristine() && s.temporary() == 0, "L'herbe roussie doit repousser");
				return true;
			}
			return false;
		});
	}

	/** Une cible qui bouge à 0,3 bloc par tick prend 2 pleins coups au plus ; la foudre qui se répand la touche quand même. */
	@GameTest(maxTicks = 2400, environment = "arcanum:lot1_8")
	public void organMissesMovers(GameTestHelper helper) {
		Stage s = new Stage(helper, 40);
		Zombie[] z = { null };
		int[] hits = { 0 };
		float[] seen = { 0 };
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				z[0] = s.dummy(-8, 0, 16.5);
				s.press(Spells.TEMPEST_ORGAN);
			}
			if (k >= 0 && k <= 160) {
				// Un cercle de 8 blocs de rayon, à 0,3 bloc par tick.
				double a = k * 0.3 / 8;
				s.put(z[0], 0.5 + 8 * Math.cos(a), 0, 16.5 + 8 * Math.sin(a));
				s.look(z[0].position());
				if (lost(z[0]) > seen[0] + 20) {
					hits[0]++;
				}
				seen[0] = lost(z[0]);
			}
			if (k == 160) {
				helper.assertTrue(hits[0] <= 2, "Coups sur une cible qui bouge : " + hits[0]);
				helper.assertTrue(lost(z[0]) > 80 && lost(z[0]) < 260, "Elle prend ce qui se répand : " + lost(z[0]));
				SpellCaster.active(s.caster).cancel(); // le reste du sort est vérifié ailleurs
			}
			return k == 190;
		});
	}

	/** Coupé à t30 : aucune note, aucun tuyau, rien de payé, plus de musique. */
	@GameTest(maxTicks = 2200, environment = "arcanum:lot1_9")
	public void organInterrupted(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				Mana.setInfinite(s.caster, false);
				Mana.set(s.caster, 100);
				s.press(Spells.TEMPEST_ORGAN);
			}
			if (k == 30) {
				helper.assertTrue(Combat.interrupt(s.caster), "On doit pouvoir le couper pendant la montée");
				helper.assertFalse(SpellCaster.isActive(s.caster), "Coupé");
				helper.assertTrue(SpellMusic.SpellScore.heardBy(s.caster) == null, "La musique continue");
				helper.assertTrue(Mana.get(s.caster).current() >= 99, "Rien ne doit être payé : " + Mana.get(s.caster).current());
			}
			if (k == 45) {
				helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Tuyaux restants : " + Fx.entityCount(s.caster.getUUID()));
				s.press(Spells.TEMPEST_ORGAN);
			}
			if (k == 60) {
				SpellCaster.release(s.caster, false); // lâché trop tôt : annulé
				helper.assertFalse(SpellCaster.isActive(s.caster), "Lâché avant la fin de la montée");
			}
			return k == 80;
		});
	}

	// ------------------------------------------------------------------ Les quatre ensemble

	/** Un allié (équipe sans tir ami) au milieu des quatre sorts : ni blessé, ni poussé, ni mouillé, ni accroché. */
	@GameTest(maxTicks = 2700, environment = "arcanum:lot1_11")
	public void allyIsSpared(GameTestHelper helper) {
		Stage s = new Stage(helper, 58);
		var board = s.level.getScoreboard();
		var team = board.addPlayerTeam("arcanum_lot1");
		team.setAllowFriendlyFire(false);
		ServerPlayer ally = GameTestSupport.player(helper);
		s.put(ally, 0.5, 0, 12.5);
		ally.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		ally.hasChangedDimension();
		ally.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		ally.setHealth(20);
		board.addPlayerToTeam(ally.getScoreboardName(), team);
		board.addPlayerToTeam(s.caster.getScoreboardName(), team);
		Vec3 spot = ally.position();
		s.run(t -> {
			int k = t - 5;
			helper.assertTrue(ally.getHealth() == 20 && ally.position().distanceTo(spot) < 0.01 && ally.getDeltaMovement().horizontalDistance() < 0.01
				&& !Combat.has(ally, Mark.WET), "Allié touché au tick " + k + " : " + ally.getHealth() + " " + ally.getDeltaMovement());
			switch (k) {
				case 0 -> {
					helper.assertFalse(new SpellContext(Spells.RIFT, s.caster).canAffect(ally), "L'allié doit être protégé");
					s.look(ally.getEyePosition()); // à plat : le crochet, qui porte loin, ne doit pas finir dans le sol derrière lui
					s.press(Spells.RUNIC_GRAPPLE);
				}
				case 8 -> helper.assertTrue(s.caster.getDeltaMovement().length() < 0.3, "Accroché à un allié : " + s.caster.getDeltaMovement());
				case 30 -> {
					SpellCaster.release(s.caster, false);
					s.look(s.at(0.5, 0, 6.5));
					s.press(Spells.RAISED_RAMPART);
					SpellCaster.release(s.caster, false);
				}
				case 50 -> SpellCaster.secondary(s.caster);
				case 100 -> {
					s.caster.setXRot(0);
					s.press(Spells.TIDAL_BORE);
				}
				case 142 -> SpellCaster.release(s.caster, false);
				case 250 -> {
					s.look(spot);
					s.press(Spells.TEMPEST_ORGAN);
				}
				case 310 -> SpellCaster.release(s.caster, false);
				case 470 -> {
					board.removePlayerTeam(team);
					GameTestSupport.remove(helper, ally);
				}
				default -> {
				}
			}
			return k == 470;
		});
	}

	static final long[] TICK = { 0, 0, 0, 0 }; // début, pire, somme, nombre
	private static boolean timed;

	static void timer() {
		if (!timed) {
			timed = true;
			ServerTickEvents.START_SERVER_TICK.register(server -> TICK[0] = System.nanoTime());
			ServerTickEvents.END_SERVER_TICK.register(server -> {
				if (TICK[0] == 0) {
					return; // inscrit au milieu d'un tick
				}
				long d = System.nanoTime() - TICK[0];
				TICK[1] = Math.max(TICK[1], d);
				TICK[2] += d;
				TICK[3]++;
			});
		}
		TICK[1] = TICK[2] = TICK[3] = 0;
	}

	/** Particules envoyées à ce joueur depuis le dernier appel (un joueur de test garde ses paquets dans une file), sans celles d'un essai voisin. */
	static int particles(ServerPlayer p) {
		try {
			Field c = ServerCommonPacketListenerImpl.class.getDeclaredField("connection");
			c.setAccessible(true);
			Field ch = Connection.class.getDeclaredField("channel");
			ch.setAccessible(true);
			EmbeddedChannel channel = (EmbeddedChannel) ch.get(c.get(p.connection));
			channel.runPendingTasks();
			int n = 0;
			for (Object o; (o = channel.readOutbound()) != null;) {
				if (o instanceof ClientboundLevelParticlesPacket q && p.distanceToSqr(q.x(), q.y(), q.z()) < 110 * 110) {
					n += Math.max(1, q.count());
				}
			}
			return n;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Mur, puis Mascaret, puis Orgue sur trois mannequins, comme dans la fiche : trois surcharges, moins de 300 particules
	 * par tick, moins de 50 ms par tick, et plus rien à la fin.
	 */
	@GameTest(maxTicks = 2900, environment = "arcanum:lot1_10")
	public void lotCombo(GameTestHelper helper) {
		Stage s = new Stage(helper, 58);
		List<Zombie> targets = new ArrayList<>();
		int[] overloads = { 0 };
		int[] most = { 0, 0, 0 };
		boolean[] listening = { true };
		Combat.listen(hit -> {
			if (listening[0] && hit.attacker() == s.caster && hit.reaction() == Reaction.OVERLOAD && targets.contains(hit.target())) {
				overloads[0]++;
			}
		});
		s.run(t -> {
			int k = t - 5;
			if (k == 0) {
				for (int i = 0; i < 3; i++) {
					targets.add(s.dummy(-1 + i * 1.5, 0, 12.5));
				}
				s.press(Spells.TIDAL_BORE);
				particles(s.caster);
				timer();
			}
			if (k == 42) {
				SpellCaster.release(s.caster, false);
			}
			if (k >= 0) {
				int n = particles(s.caster);
				int phase = k <= 125 ? 0 : k <= 345 ? 1 : 2;
				most[phase] = Math.max(most[phase], n);
			}
			if (k == 90) {
				// La vague les a lâchés : ils sont encore mouillés quand l'orgue frappe (marque reposée pour la durée de sa montée).
				targets.forEach(e -> helper.assertTrue(lost(e) > 50 && Combat.has(e, Mark.WET), "Emportés et mouillés : " + lost(e)));
			}
			if (k == 126) {
				s.press(Spells.TEMPEST_ORGAN);
			}
			if (k == 180) {
				targets.forEach(e -> Combat.mark(e, Mark.WET));
			}
			if (k > 126 && k < 290) {
				for (int i = 0; i < 3; i++) {
					s.put(targets.get(i), -0.5 + i, 0, 20.5);
				}
				s.look(s.at(0.5, 0, 20.5));
			}
			if (k == 126 + 60) {
				SpellCaster.release(s.caster, false);
			}
			if (k == 345) {
				s.look(s.at(0.5, 0, 6.5));
				s.press(Spells.RAISED_RAMPART);
				SpellCaster.release(s.caster, false);
			}
			if (k == 365) {
				SpellCaster.secondary(s.caster);
			}
			if (k == 600) {
				listening[0] = false;
				double worst = TICK[1] / 1e6;
				double mean = TICK[2] / 1e6 / Math.max(1, TICK[3]);
				Arcanum.LOGGER.info("[lot 1] particules par tick : mascaret {}, orgue {}, mur {} ; tick moyen {} ms, pire {} ms", most[0], most[1], most[2],
					String.format("%.2f", mean), String.format("%.1f", worst));
				helper.assertTrue(overloads[0] == 3, "Surcharges : " + overloads[0]);
				helper.assertTrue(most[0] <= 280 && most[1] <= 240 && most[2] <= 110, "Trop de particules : " + java.util.Arrays.toString(most));
				helper.assertTrue(mean < 50, "Tick moyen : " + mean + " ms");
				helper.assertTrue(s.temporary() == 0 && s.pristine(), "Blocs provisoires restants");
				helper.assertTrue(Fx.entityCount(s.caster.getUUID()) == 0, "Il reste des effets");
				return true;
			}
			return false;
		});
	}
}
