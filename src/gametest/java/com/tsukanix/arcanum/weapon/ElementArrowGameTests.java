package com.tsukanix.arcanum.weapon;

import java.util.List;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.combat.Mark;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Les flèches élémentaires : elles ne s'épuisent jamais, ne se multiplient pas, et chacune a l'effet de son élément. */
public class ElementArrowGameTests {
	private static final int SHOTS = 5;

	private static ServerPlayer archer(GameTestHelper helper, Item bow) {
		ServerPlayer p = Guests.invite(helper);
		p.getInventory().clearContent();
		p.setGameMode(GameType.SURVIVAL);
		p.snapTo(helper.absoluteVec(new Vec3(1.5, 2, 1.5)), 0, 0);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bow));
		return p;
	}

	private static List<ElementArrow> flying(GameTestHelper helper, ServerPlayer p) {
		return helper.getLevel().getEntitiesOfClass(ElementArrow.class, p.getBoundingBox().inflate(20), a -> a.getOwner() == p);
	}

	/** Cinq tirs avec chaque arc : la flèche est encore là, et personne ne peut ramasser les copies. */
	private static void endless(GameTestHelper helper, Item bow) {
		ServerPlayer p = archer(helper, bow);
		p.getInventory().setItem(9, new ItemStack(ElementArrowItem.of(Element.STORM)));
		ItemStack weapon = p.getMainHandItem();
		for (int i = 0; i < SHOTS; i++) {
			if (weapon.getItem() instanceof CrossbowItem crossbow) {
				crossbow.onUseTick(helper.getLevel(), p, weapon, 0); // assez longtemps bandée
				helper.assertTrue(CrossbowItem.isCharged(weapon), "L'arbalète devrait être chargée");
				crossbow.use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
			} else {
				weapon.getItem().releaseUsing(weapon, helper.getLevel(), p, weapon.getUseDuration(p) - 60);
			}
		}
		List<ElementArrow> shots = flying(helper, p);
		helper.assertTrue(shots.size() == SHOTS, bow + " : flèches parties " + shots.size());
		helper.assertTrue(shots.stream().allMatch(a -> a.element() == Element.STORM && a.pickup == AbstractArrow.Pickup.CREATIVE_ONLY), bow + " : une copie se ramasse");
		ItemStack left = p.getInventory().getItem(9);
		helper.assertTrue(left.is(ElementArrowItem.of(Element.STORM)) && left.getCount() == 1, bow + " : la flèche s'est épuisée");
		shots.forEach(ElementArrow::discard);
		helper.succeed();
	}

	@GameTest
	public void endlessBow(GameTestHelper helper) {
		endless(helper, Items.BOW);
	}

	@GameTest
	public void endlessShortbow(GameTestHelper helper) {
		endless(helper, ModWeapons.SHORTBOW);
	}

	@GameTest
	public void endlessLongbow(GameTestHelper helper) {
		endless(helper, ModWeapons.LONGBOW);
	}

	@GameTest
	public void endlessCrossbow(GameTestHelper helper) {
		endless(helper, Items.CROSSBOW);
	}

	/** Une flèche ordinaire, elle, s'use toujours. */
	@GameTest
	public void plainArrowIsSpent(GameTestHelper helper) {
		ServerPlayer p = archer(helper, Items.BOW);
		p.getInventory().setItem(9, new ItemStack(Items.ARROW, 3));
		p.getMainHandItem().getItem().releaseUsing(p.getMainHandItem(), helper.getLevel(), p, p.getMainHandItem().getUseDuration(p) - 60);
		helper.assertTrue(p.getInventory().getItem(9).getCount() == 2, "Flèches ordinaires : " + p.getInventory().getItem(9).getCount());
		helper.succeed();
	}

	/** Tire une vraie flèche de cet élément sur une cible à quatre blocs, puis regarde ce qu'elle a fait. */
	private static void effect(GameTestHelper helper, Element element, Check check) {
		ServerPlayer p = archer(helper, Items.BOW);
		p.setHealth(10);
		Zombie z = helper.spawn(EntityTypes.ZOMBIE, new Vec3(1.5, 2, 5.5));
		Zombie near = helper.spawn(EntityTypes.ZOMBIE, new Vec3(4.5, 2, 5.5));
		for (Zombie each : List.of(z, near)) {
			each.setNoAi(true);
			each.setHealth(20);
		}
		Vec3 from = z.position();
		ElementArrow arrow = new ElementArrow(helper.getLevel(), p, new ItemStack(ElementArrowItem.of(element)), p.getMainHandItem());
		arrow.shoot(0, 0, 1, 1.5F, 0);
		helper.getLevel().addFreshEntity(arrow);
		helper.succeedWhen(() -> {
			helper.assertTrue(z.getHealth() < 20, element + " : la flèche n'a pas touché");
			helper.assertTrue(check.done(p, z, near, z.position().subtract(from).add(z.getDeltaMovement())), element + " : sans effet");
		});
	}

	/** {@code moved} : le déplacement de la cible, et son élan. */
	private interface Check {
		boolean done(ServerPlayer p, Zombie z, Zombie near, Vec3 moved);
	}

	@GameTest
	public void fire(GameTestHelper helper) {
		effect(helper, Element.FIRE, (p, z, near, moved) -> z.isOnFire() && Combat.has(z, Mark.BURNING));
	}

	@GameTest
	public void frost(GameTestHelper helper) {
		effect(helper, Element.FROST, (p, z, near, moved) -> z.hasEffect(MobEffects.SLOWNESS) && Combat.has(z, Mark.CHILLED));
	}

	@GameTest
	public void wind(GameTestHelper helper) {
		effect(helper, Element.WIND, (p, z, near, moved) -> moved.z > 0.7);
	}

	@GameTest
	public void storm(GameTestHelper helper) {
		effect(helper, Element.STORM, (p, z, near, moved) -> near.getHealth() < 20);
	}

	@GameTest
	public void water(GameTestHelper helper) {
		effect(helper, Element.WATER, (p, z, near, moved) -> Combat.has(z, Mark.WET));
	}

	@GameTest
	public void life(GameTestHelper helper) {
		effect(helper, Element.LIFE, (p, z, near, moved) -> p.getHealth() == 11);
	}

	@GameTest
	public void star(GameTestHelper helper) {
		effect(helper, Element.STAR, (p, z, near, moved) -> z.hasEffect(MobEffects.GLOWING) && Combat.has(z, Mark.MARKED));
	}

	@GameTest
	public void voids(GameTestHelper helper) {
		effect(helper, Element.VOID, (p, z, near, moved) -> moved.z < 0);
	}

	/** 3 de dégâts à cette vitesse, puis un quart de coup d'arc. */
	@GameTest
	public void steel(GameTestHelper helper) {
		effect(helper, Element.STEEL, (p, z, near, moved) -> z.getHealth() < 17);
	}

	@GameTest
	public void force(GameTestHelper helper) {
		effect(helper, Element.FORCE, (p, z, near, moved) -> moved.y > 0.3);
	}
}
