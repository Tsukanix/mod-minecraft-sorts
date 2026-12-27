package com.tsukanix.arcanum.weapon;

import java.util.List;

import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * La fusion : l'attaque spéciale, puis le sort de l'arme tout de suite après. L'arme donne la forme (ici), l'élément donne l'effet
 * ({@link Elements}). Un petit sort perd alors sa forme habituelle ; un grand part toujours comme d'habitude.
 */
public final class Fusions {
	/** Temps pour lancer le sort après l'attaque spéciale. */
	private static final int WINDOW = 24;
	private static final int MAX_TIER = 2;

	private Fusions() {
	}

	/** Le joueur lance le sort de cet objet : le fond avec son attaque spéciale si c'est le moment. Vrai si c'est fait. */
	public static boolean press(ServerPlayer p, ItemStack stack, Spell spell) {
		ArmsState s = ArmsState.of(p);
		Tree tree = s.specialTree;
		if (tree == null || tree != Arms.held(p) && tree != Tree.SHIELD || ArmsState.now() - s.specialAt > WINDOW || SpellTiers.of(spell) > MAX_TIER || SpellTiers.of(spell) == 0
				|| !Skills.has(p, tree, Node.RIGHT4)) {
			return false;
		}
		ItemStack shared = ModItems.staff(spell);
		if (p.getCooldowns().isOnCooldown(shared) || !StaffCharges.unlimited(stack) && StaffCharges.left(stack) <= 0 || !Mana.trySpend(p, spell.stats().manaMin())) {
			return false; // le sort normal dira ce qui manque
		}
		StaffCharges.consume(stack);
		int cooldown = StaffCharges.cooldownFor(stack, spell);
		if (cooldown > 0) {
			p.getCooldowns().addCooldown(shared, cooldown);
		}
		s.specialTree = null;
		Gesture g = Gesture.with(p, tree, spell);
		Infusion.launched(p, stack, spell);
		Look.sound(g.level, p.position(), "block.amethyst_block.resonate", 1.2F, 0.8F);
		Look.sound(g.level, p.position(), "entity.illusioner.cast_spell", 0.7F, 1.4F);
		shape(g);
		return true;
	}

	/** La forme que cette arme donne à la magie. */
	static void shape(Gesture g) {
		ServerPlayer p = g.player;
		Vec3 eye = p.getEyePosition().add(0, -0.3, 0);
		switch (g.tree) {
			case SWORD -> {
				Look.sweep(p, g.color, 6, 60);
				all(g, g.cone(6, 60), 1.3F);
				g.bless(p.position(), 6, 1.3F);
			}
			case AXE -> {
				LivingEntity t = g.target(12);
				if (t != null) {
					g.strike(t, 1);
					Arms.run(p, age -> { // l'entaille reste ouverte
						if (age % 15 == 14 && t.isAlive()) {
							Look.slash(g.level, t.getBoundingBox().getCenter(), g.color, 1.2F);
							g.strike(t, 0.35F);
						}
						return t.isAlive() && age < 75;
					});
				}
			}
			case SPEAR -> ray(g, eye, g.aim(14), 0.5, 1.4F);
			case MACE -> Finishers.shock(g, p.position(), 5, 1.3F);
			case TRIDENT -> {
				Vec3 at = ArmsState.of(p).planted;
				Zone.lay(g, at != null ? at : g.aim(14), 3.5, 120, 0.25F);
			}
			case BOW -> Zone.lay(g, g.aim(30), 4, 120, 0.3F);
			case CROSSBOW -> Arms.run(p, new Zone.Bolt(g, g.aim(28), 4.5, 1.7F, 30, n -> { }));
			case GREATSWORD -> Arms.run(p, wave(g));
			case KATANA -> ray(g, eye.subtract(g.flat().scale(2)), eye.add(g.flat().scale(8)), 1, 1.4F);
			case DAGGER -> {
				LivingEntity t = g.target(6);
				if (t != null) {
					g.strike(t, 2.2F);
					Look.burst(g.level, t.getBoundingBox().getCenter(), g.color, 30);
				}
			}
			case GREATAXE -> Arms.run(p, age -> {
				if (age % 8 == 0) {
					Look.sweep(p, g.color, 4.5, 180);
					all(g, g.around(p.position(), 4.5), 0.45F);
					g.bless(p.position(), 4.5, 0.4F);
				}
				return age < 40;
			});
			case SHORTBOW -> {
				for (int i = -2; i <= 2; i++) {
					Shot.from(g, i * 10, 1.6, 24, 0.8F).pierce(1).fly();
				}
			}
			case LONGBOW -> ray(g, eye, g.aim(60), 0.6, 1.7F);
			case WAND -> {
				for (int i = -2; i <= 2; i++) {
					Shot.from(g, i * 16, 0.9, 26, 0.8F).homing().fly();
				}
				g.bless(p.position(), 10, 1);
			}
			case SHIELD -> wall(g);
			default -> {
			}
		}
	}

	private static void all(Gesture g, List<LivingEntity> targets, float part) {
		targets.forEach(e -> g.strike(e, part));
	}

	private static void ray(Gesture g, Vec3 from, Vec3 to, double width, float part) {
		Look.line(g.level, from, to, g.color, 1.7F);
		all(g, g.line(from, to, width), part);
		int n = (int) Math.min(12, from.distanceTo(to) / 4);
		for (int i = 0; i <= n; i++) {
			g.bless(from.lerp(to, n == 0 ? 0 : i / (double) n), 2, part / 2);
		}
	}

	/** Une vague en éventail qui avance. */
	private static Arms.Act wave(Gesture g) {
		Vec3 from = g.player.position();
		Vec3 dir = g.flat();
		return age -> {
			double far = 2 + age;
			for (int i = -4; i <= 4; i++) {
				Vec3 at = from.add(dir.yRot((float) Math.toRadians(i * 11)).scale(far)).add(0, 0.7, 0);
				Look.slash(g.level, at, g.color, 1.4F);
				for (LivingEntity e : g.around(at.add(0, -0.7, 0), 1.2)) {
					if (!g.knows(e)) {
						g.strike(e, 1.5F);
					}
				}
			}
			return far < 9;
		};
	}

	/** Un mur court : qui le touche est frappé et repoussé. */
	static void wall(Gesture g) {
		Vec3 mid = Look.ground(g.level, g.player.position().add(g.flat().scale(2.5)));
		Vec3 side = g.flat().yRot((float) Math.PI / 2).scale(2.2);
		Vec3 out = g.flat();
		Arms.run(g.player, age -> {
			if (age % 5 == 0) {
				for (double h = 0.3; h < 2.4; h += 0.7) {
					Look.line(g.level, mid.add(side).add(0, h, 0), mid.subtract(side).add(0, h, 0), g.color, 1.3F);
				}
				for (LivingEntity e : g.line(mid.add(side).add(0, 1, 0), mid.subtract(side).add(0, 1, 0), 0.6)) {
					if (age % 10 == 0) {
						g.strike(e, 0.45F);
					}
					Elements.push(e, out.scale(0.6).add(0, 0.1, 0));
				}
			}
			return age < 80;
		});
	}
}
