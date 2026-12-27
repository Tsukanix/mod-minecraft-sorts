package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.combat.Reaction;
import com.tsukanix.arcanum.item.ModItems;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Mécaniques de combat (docs/COMBAT.md) : réactions, suites, parade, garde, esquive, interruption, protection. */
public class CombatGameTests {
	/** Duelliste vulnérable : survie, bâton en main, sans les secondes d'invulnérabilité d'arrivée. */
	private static ServerPlayer duelist(GameTestHelper helper, double x, float yaw) {
		ServerPlayer p = GameTestSupport.player(helper, new Vec3(x, 1, 4.5), 0);
		p.setGameMode(GameType.SURVIVAL);
		p.hasChangedDimension();
		p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STAFF));
		p.setYRot(yaw);
		p.setHealth(p.getMaxHealth());
		return p;
	}

	private static Zombie dummy(GameTestHelper helper) {
		Zombie z = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(4.5, 1, 4.5));
		z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
		z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
		z.setHealth(500);
		return z;
	}

	/** Dégâts d'un coup de {@code spell}, sans l'invulnérabilité de Minecraft entre deux coups. */
	private static float hit(ServerPlayer caster, net.minecraft.world.entity.LivingEntity target, Spell spell, float base) {
		return hit(new SpellContext(spell, caster), target, base);
	}

	private static float hit(SpellContext ctx, net.minecraft.world.entity.LivingEntity target, float base) {
		target.damageCooldownTime = 0;
		float before = target.getHealth();
		ctx.damage(target, base);
		return before - target.getHealth();
	}

	private static void near(GameTestHelper helper, float got, float want, String what) {
		helper.assertTrue(Math.abs(got - want) < 0.06F, what + " : " + got + " au lieu de " + want);
	}

	private static void done(GameTestHelper helper, ServerPlayer... players) {
		for (ServerPlayer p : players) {
			Combat.reset(p);
			GameTestSupport.remove(helper, p);
		}
		helper.succeed();
	}

	@GameTest
	public void everySpellHasAnElement(GameTestHelper helper) {
		for (Spell s : SpellRegistry.all()) {
			helper.assertTrue(Element.of(s) != null, "élément de " + s.id());
		}
		helper.assertTrue(Reaction.of(Mark.WET, Element.STORM) == Reaction.OVERLOAD && Reaction.of(Mark.CHILLED, Element.STEEL) == Reaction.SHATTER
			&& Reaction.of(Mark.BURNING, Element.WIND) == Reaction.BLAZE && Reaction.of(Mark.MARKED, Element.STEEL) == Reaction.EXECUTION
			&& Reaction.of(Mark.WET, Element.FROST) == Reaction.ICEBOUND && Reaction.of(Mark.WET, Element.FIRE) == null, "table des réactions");
		helper.succeed();
	}

	@GameTest
	public void reactionConsumesTheMark(GameTestHelper helper) {
		ServerPlayer p = duelist(helper, 1.5, 0);
		Zombie z = dummy(helper);
		float bonus = 1 + CombatRules.WORLD.reaction();
		near(helper, hit(p, z, Spells.RIME, 4), 10, "givre");
		helper.assertTrue(Combat.has(z, Mark.CHILLED), "la cible doit être gelée");
		near(helper, hit(p, z, Spells.AMASS, 4), 10 * bonus, "éclat");
		helper.assertTrue(!Combat.has(z, Mark.CHILLED), "la réaction consomme la marque");
		near(helper, hit(p, z, Spells.RIFT, 4), 10, "sans marque, pas de réaction");
		done(helper, p);
	}

	@GameTest
	public void chainScalesByMode(GameTestHelper helper) {
		CombatRules pvp = CombatRules.PVP;
		helper.assertTrue(pvp.chainScale(1) == 1 && pvp.chainScale(3) == 1 && pvp.chainScale(4) < 1 && pvp.chainScale(50) == pvp.minScale(), "suite en PVP");
		helper.assertTrue(CombatRules.RAID.chainScale(2) == 1 && CombatRules.RAID.chainScale(4) > 1 && CombatRules.RAID.chainScale(50) == CombatRules.RAID.maxScale(),
			"suite en raid");
		// Dans le monde : 6 sorts différents à plein, puis −5 % ; les coups d'un même lancement gardent leur multiplicateur.
		ServerPlayer p = duelist(helper, 1.5, 0);
		Zombie z = dummy(helper);
		SpellContext first = new SpellContext(Spells.SCARLET_SHOT, p);
		near(helper, hit(first, z, 2), 5, "premier sort");
		for (int i = 0; i < 5; i++) {
			near(helper, hit(p, z, Spells.SCARLET_SHOT, 2), 5, "sort " + (i + 2));
		}
		near(helper, hit(p, z, Spells.SCARLET_SHOT, 2), 4.75F, "septième sort");
		near(helper, hit(first, z, 2), 5, "nouveau coup du premier sort");
		done(helper, p);
	}

	@GameTest
	public void parryStopsAndReflects(GameTestHelper helper) {
		ServerPlayer a = duelist(helper, 1.5, -90);
		ServerPlayer b = duelist(helper, 4.5, 90);
		Defense.raise(b);
		near(helper, hit(a, b, Spells.EMBER, 4), 0, "coup paré");
		helper.assertTrue(a.getHealth() < a.getMaxHealth(), "la parade renvoie une part des dégâts");
		helper.assertTrue(Combat.staggered(a), "un corps-à-corps paré déséquilibre l'attaquant");
		// Un tier 4 n'est que réduit.
		Combat.reset(b);
		b.setHealth(b.getMaxHealth());
		Defense.raise(b);
		near(helper, hit(a, b, Spells.COSMIC_GOAL, 4), 10 * CombatRules.WORLD.parryUltimate(), "tier 4 paré");
		done(helper, a, b);
	}

	@GameTest(maxTicks = 60)
	public void guardReducesThenBreaks(GameTestHelper helper) {
		ServerPlayer a = duelist(helper, 1.5, -90);
		ServerPlayer b = duelist(helper, 4.5, 90);
		Defense.raise(b);
		helper.runAfterDelay(CombatRules.WORLD.parryTicks() + 2, () -> {
			near(helper, hit(a, b, Spells.EMBER, 4), 5, "coup gardé de face");
			b.setYRot(-90);
			b.setHealth(b.getMaxHealth());
			near(helper, hit(a, b, Spells.EMBER, 2), 5, "coup dans le dos");
			b.setYRot(90);
			for (int i = 0; i < 3 && Defense.guarding(b); i++) {
				b.setHealth(b.getMaxHealth());
				hit(a, b, Spells.EMBER, 4);
			}
			helper.assertTrue(!Defense.guarding(b) && Combat.staggered(b), "la garde doit se briser");
			done(helper, a, b);
		});
	}

	/** À 100 ms, une parade arrivée deux ticks après le coup rend les dégâts ; quatre ticks après, ou sans latence, c'est trop tard. Joué à part : il n'échoue qu'au milieu des autres essais. */
	@GameTest(maxTicks = 200, environment = "arcanum:late_parry")
	public void lateParryCountsAt100ms(GameTestHelper helper) {
		ServerPlayer a = duelist(helper, 1.5, -90);
		ServerPlayer b = duelist(helper, 4.5, 90);
		int[][] cases = { { 100, 2, 1 }, { 100, 4, 0 }, { 0, 2, 0 } };
		for (int i = 0; i < cases.length; i++) {
			int[] c = cases[i];
			helper.runAfterDelay(1 + i * 50, () -> {
				Combat.reset(b);
				b.setHealth(b.getMaxHealth());
				latency(b, c[0]);
				near(helper, hit(a, b, Spells.EMBER, 4), 10, "le coup porte d'abord (cas " + c[0] + " ms ; vie " + b.getHealth() + " ; a " + a.isAlive() + " en " + a.position() + ", b " + b.isAlive() + " en " + b.position()
					+ " ; pvp " + a.canHarmPlayer(b) + " ; intouchable " + b.isInvulnerable() + ")"); // échoue une fois sur trois ou quatre suites : garder de quoi comprendre
			});
			helper.runAfterDelay(1 + i * 50 + c[1], () -> {
				Defense.raise(b);
				float lost = b.getMaxHealth() - b.getHealth();
				helper.assertTrue(c[2] == 1 ? lost < 0.1F : lost > 9, c[0] + " ms, " + c[1] + " ticks après : " + lost + " points perdus");
			});
		}
		helper.runAfterDelay(160, () -> done(helper, a, b));
	}

	private static void latency(ServerPlayer p, int ms) {
		try {
			var f = net.minecraft.server.network.ServerCommonPacketListenerImpl.class.getDeclaredField("latency");
			f.setAccessible(true);
			f.setInt(p.connection, ms);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	@GameTest(maxTicks = 60)
	public void dodgeIsBriefAndOncePerJump(GameTestHelper helper) {
		ServerPlayer a = duelist(helper, 1.5, -90);
		ServerPlayer b = duelist(helper, 4.5, 90);
		helper.assertTrue(Defense.dodge(b), "l'esquive doit partir");
		helper.assertTrue(!Defense.dodge(b), "pas deux esquives de suite");
		near(helper, hit(a, b, Spells.EMBER, 4), 0, "coup esquivé");
		helper.runAfterDelay(CombatRules.WORLD.dodgeTicks() + 4, () -> {
			near(helper, hit(a, b, Spells.RIFT, 4), 10, "après l'esquive");
			done(helper, a, b);
		});
	}

	@GameTest
	public void hitsInterruptACharge(GameTestHelper helper) {
		ServerPlayer a = duelist(helper, 1.5, -90);
		ServerPlayer b = duelist(helper, 4.5, 90);
		helper.assertTrue(SpellCaster.press(b, Spells.EMBER), "Braise doit se charger");
		hit(a, b, Spells.SCARLET_SHOT, 0.4F);
		helper.assertTrue(SpellCaster.isActive(b), "un petit coup ne coupe rien");
		hit(a, b, Spells.EMBER, 4);
		helper.assertTrue(!SpellCaster.isActive(b), "un gros coup coupe la charge");
		helper.assertTrue(!SpellCaster.press(b, Spells.EMBER), "pas de sort juste après");
		// Le Rempart de mana est une protection : il tient.
		Combat.reset(b);
		b.setHealth(b.getMaxHealth());
		helper.assertTrue(SpellCaster.press(b, Spells.MANA_BULWARK), "Rempart");
		hit(a, b, Spells.EMBER, 7);
		helper.assertTrue(SpellCaster.isActive(b), "le Rempart ne se coupe pas");
		SpellCaster.cancelAll(b);
		done(helper, a, b);
	}

	/** Seul dans son environnement : un sort de zone d'un test voisin pouvait ralentir ce joueur. */
	@GameTest(maxTicks = 200, environment = "arcanum:control")
	public void controlLeavesImmunity(GameTestHelper helper) {
		ServerPlayer b = duelist(helper, 4.5, 90);
		Object cyclone = new Object();
		Object maw = new Object();
		helper.assertTrue(Control.hold(b, cyclone) && !Control.hold(b, maw), "un seul contrôle à la fois");
		Control.free(b, cyclone);
		helper.assertTrue(Control.immune(b) && !Control.hold(b, maw) && !Control.root(b, 20), "protégé après un contrôle");
		helper.runAfterDelay(CombatRules.WORLD.immunityTicks() + 3, () -> {
			helper.assertTrue(Control.root(b, 5), "la protection a une fin");
			helper.runAfterDelay(12, () -> {
				helper.assertTrue(Control.immune(b), "protégé après l'enracinement");
				var speed = b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
				helper.assertTrue(speed.getValue() > 0.05, "la marche revient : " + speed.getValue() + " " + speed.getModifiers());
				done(helper, b);
			});
		});
	}

	@GameTest
	public void ultimateLeavesAnOpening(GameTestHelper helper) {
		ServerPlayer a = duelist(helper, 1.5, -90);
		ServerPlayer b = duelist(helper, 4.5, 90);
		Combat.launched(new SpellContext(Spells.EMBER, b));
		helper.assertTrue(!Combat.open(b), "pas d'ouverture en tier 1");
		Combat.launched(new SpellContext(Spells.TITAN_DRILL, b));
		helper.assertTrue(Combat.open(b) && !Defense.dodge(b), "ouvert après un tier 4");
		near(helper, hit(a, b, Spells.EMBER, 4), 10 * (1 + CombatRules.WORLD.openingBonus()), "coup dans l'ouverture");
		done(helper, a, b);
	}
}
