package com.tsukanix.arcanum.weapon;

import java.util.List;

import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Tree;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.phys.Vec3;

/** Le dernier coup de chaque suite, et ce que font les coups d'avant pour les armes qui balaient. Les parts sont celles de la force de l'arme. */
final class Finishers {
	private static final double SHOCK = 3;
	private static final int BREAK_STUN = 20;

	private Finishers() {
	}

	/** Un coup de la suite, avant le dernier. */
	static void step(Gesture g, LivingEntity target, int step) {
		if (g.tree == Tree.GREATSWORD && g.has(Node.TRUNK1)) {
			boolean sides = g.has(Node.LEFT1) && step >= 3;
			sweep(g.has(Node.RIGHT2) ? Gesture.infused(g.player, g.tree) : g, target, sides ? 180 : 65, 0.5F);
		} else if (g.tree == Tree.SHIELD || g.tree == Tree.CROSSBOW) {
			return;
		} else if (g.has(Node.TRUNK1) && step > 0) {
			Look.slash(g.level, target.getBoundingBox().getCenter(), g.color, 1);
		}
	}

	private static void sweep(Gesture g, LivingEntity target, double halfAngle, float part) {
		Look.sweep(g.player, g.color, 4, halfAngle);
		Look.sound(g.level, g.player.position(), "entity.player.attack.sweep", 1, 0.7F);
		int n = 1;
		for (LivingEntity e : g.cone(4, halfAngle)) {
			if (e != target && g.strike(e, part)) {
				n++;
			}
		}
		g.bless(g.player.position(), 4, part);
		if (n >= 3) {
			Chains.again(g.player, g.tree);
		}
	}

	/** Le dernier coup : {@code back} s'il a été donné dans le dos. */
	static void last(Gesture g, LivingEntity target, boolean back) {
		ServerPlayer p = g.player;
		Vec3 mid = target.getBoundingBox().getCenter();
		Look.burst(g.level, mid, g.color, 14);
		Look.sound(g.level, mid, "entity.player.attack.crit", 1, 0.9F);
		switch (g.tree) {
			case SWORD -> {
				line(g, target, 4, 0.6F);
				Chains.again(p, g.tree);
			}
			case AXE -> {
				boolean guarded = Defense.guarding(target) || target.isBlocking();
				g.strike(target, 0.7F);
				Combat.stagger(target, BREAK_STUN);
				if (g.has(Node.LEFT1)) {
					Elements.push(target, g.flat().scale(1.2).add(0, 0.25, 0));
				}
				if (guarded || target.getHealth() < target.getMaxHealth() / 2) {
					Chains.manaBack(p, g.tree);
					Chains.again(p, g.tree);
				}
			}
			case SPEAR -> line(g, target, 6.5, 0.6F);
			case MACE -> {
				int n = shock(g, target.position(), SHOCK, 0.6F);
				if (g.has(Node.RIGHT2) && g.spell != null) {
					Zone.lay(g, target.position(), SHOCK, 80, 0.12F);
				}
				if (g.has(Node.LEFT1)) {
					Vec3 at = target.position();
					Arms.later(p, 8, () -> shock(g, at, SHOCK * 0.7, 0.35F));
				}
				if (n > 1) {
					Chains.again(p, g.tree);
				}
			}
			case TRIDENT -> {
				g.strike(target, 0.3F);
				Shot.from(g, 0, 1.5, g.has(Node.LEFT1) ? 22 : 11, 0.6F).pierce(2).returns(null).fly();
			}
			case GREATSWORD -> {
				Look.slash(g.level, mid, g.color, 2.6F);
				g.strike(target, 0.9F);
				line(g, target, 5, 0.5F);
			}
			case KATANA -> {
				Look.motion(p, g.flat().scale(0.55).add(0, 0.05, 0));
				Look.sweep(p, g.color, 3.5, 40);
				g.strike(target, 0.7F);
				Chains.again(p, g.tree);
			}
			case DAGGER -> {
				g.strike(target, back ? 1.1F : 0.6F);
				if (back) {
					Chains.again(p, g.tree);
				}
			}
			case GREATAXE -> {
				Look.slash(g.level, mid, g.color, 2.4F);
				g.strike(target, 0.9F);
				Chains.manaBack(p, g.tree);
			}
			case BOW -> {
				g.strike(target, 0.6F);
				Chains.again(p, g.tree);
			}
			case SHORTBOW -> g.strike(target, 0.6F);
			case LONGBOW -> g.strike(target, 0.5F);
			case CROSSBOW -> {
				g.strike(target, 0.6F);
				Elements.push(target, g.flat().scale(0.9).add(0, 0.2, 0));
				if (g.has(Node.LEFT2)) {
					Combat.stagger(target, BREAK_STUN);
				}
				reload(p);
			}
			case WAND, SHIELD -> g.strike(target, 0.6F);
			default -> {
			}
		}
		g.bless(p.position(), 4, 0.5F);
	}

	/** La cible, et tout ce qui est derrière elle sur ce trait. */
	private static void line(Gesture g, LivingEntity target, double length, float part) {
		Vec3 from = g.player.getEyePosition().add(0, -0.3, 0);
		Vec3 to = from.add(g.player.getLookAngle().scale(length));
		Look.line(g.level, from, to, g.color, 1.1F);
		g.strike(target, part);
		for (LivingEntity e : g.line(from, to, 0.4)) {
			if (e != target) {
				g.strike(e, part);
			}
		}
	}

	/** Un choc au sol. Rend le nombre d'ennemis touchés. */
	static int shock(Gesture g, Vec3 at, double radius, float part) {
		Look.ring(g.level, at, g.color, radius);
		Look.sound(g.level, at, "item.mace.smash_ground", 0.9F, 1);
		List<LivingEntity> hit = g.around(at, radius);
		int n = 0;
		for (LivingEntity e : hit) {
			n += g.strike(e, part) ? 1 : 0;
			Elements.push(e, new Vec3(0, 0.28, 0));
		}
		g.bless(at, radius, part);
		return n;
	}

	/** Remet un carreau dans l'arbalète, s'il lui en reste un. */
	static void reload(ServerPlayer p) {
		ItemStack bow = p.getMainHandItem();
		if (!bow.is(Items.CROSSBOW) || net.minecraft.world.item.CrossbowItem.isCharged(bow)) {
			return;
		}
		ItemStack ammo = p.getProjectile(bow);
		if (ammo.isEmpty()) {
			return;
		}
		bow.set(DataComponents.CHARGED_PROJECTILES, new ChargedProjectiles(List.of(ItemStackTemplate.fromNonEmptyStack(ammo, 1))));
		if (!p.hasInfiniteMaterials()) {
			ammo.shrink(1);
		}
		Look.sound(p.level(), p.position(), "item.crossbow.loading_end", 1, 1.2F);
	}
}
