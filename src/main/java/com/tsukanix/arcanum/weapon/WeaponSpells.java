package com.tsukanix.arcanum.weapon;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.Lightning;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.skill.Tree;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Les quinze sortilèges d'arme. Leurs origines sont dans docs/histoire/origines.md. */
public final class WeaponSpells {
	/** Mana et recharge, les mêmes pour tous : l'arme décide de l'effet, pas du prix. */
	static final float MANA = 35;
	static final int COOLDOWN = 20 * 25;

	private static final int ECHO_TICKS = 160;
	private static final int STAR_FUSE = 20 * 20;
	private static final int PIN_TICKS = 70;
	private static final int ROAD_TICKS = 160;
	private static final int MAX_ARROWS = 8;

	private static final Map<Tree, WeaponSpell> ALL = new EnumMap<>(Tree.class);

	static {
		add("returning_edge", Tree.SWORD, Element.STEEL, g -> {
			sound(g, "item.trident.throw", 0.7F);
			Shot.from(g, 0, 1.3, 20, 1.6F).wide(1.1).pierce(20).returns(null).fly();
		});
		add("split_echo", Tree.AXE, Element.FORCE, g -> {
			ArmsState.of(g.player).echoUntil = ArmsState.now() + ECHO_TICKS;
			sound(g, "block.bell.resonate", 1.4F);
			Look.ring(g.level, g.player.position(), g.color, 3);
		});
		add("far_point", Tree.SPEAR, Element.STEEL, g -> {
			Vec3 from = g.player.getEyePosition().add(0, -0.3, 0);
			Vec3 to = g.aim(20);
			Look.line(g.level, from, to, g.color, 1.8F);
			sound(g, "entity.warden.sonic_boom", 1.7F);
			g.line(from, to, 0.7).forEach(e -> g.strike(e, 2.2F));
		});
		add("heavy_sky", Tree.MACE, Element.FORCE, WeaponSpells::heavySky);
		add("drowned_anchor", Tree.TRIDENT, Element.WATER, g -> {
			sound(g, "item.trident.riptide_1", 0.7F);
			Zone.anchor(g, g.aim(18), 7, 100, 0.25F, 0.16);
		});
		add("echo_arrow", Tree.BOW, Element.STAR, WeaponSpells::echoArrow);
		add("buried_star", Tree.CROSSBOW, Element.STAR, g -> {
			Vec3 at = Look.ground(g.level, g.aim(28));
			ArmsState s = ArmsState.of(g.player);
			s.star = new Zone.Bolt(g, at.add(0, 0.3, 0), 6, 2.4F, STAR_FUSE, n -> { });
			Arms.run(g.player, s.star);
			sound(g, "block.respawn_anchor.charge", 1.3F);
		});
		add("falling_gate", Tree.GREATSWORD, Element.STEEL, WeaponSpells::fallingGate);
		add("silent_draw", Tree.KATANA, Element.STEEL, g -> {
			Vec3 from = g.player.getEyePosition().add(0, -0.4, 0);
			Vec3 to = from.add(g.flat().scale(11));
			List<LivingEntity> cut = g.line(from, to, 1.1);
			sound(g, "item.armor.equip_chain", 1.8F);
			Look.line(g.level, from, to, 0xFFFFFF, 0.5F);
			Arms.later(g.player, 20, () -> {
				Look.line(g.level, from, to, g.color, 1.9F);
				Look.sound(g.level, from, "entity.player.attack.sweep", 1.2F, 0.6F);
				cut.forEach(e -> g.strike(e, 3));
			});
		});
		add("pinned_shadow", Tree.DAGGER, Element.VOID, g -> {
			LivingEntity t = g.target(12);
			if (t != null) {
				g.strike(t, 1.8F);
				Control.root(t, PIN_TICKS);
				Combat.stagger(t, PIN_TICKS / 2);
				Look.ring(g.level, t.position(), g.color, 1.4);
			}
			sound(g, "entity.warden.attack_impact", 1.6F);
		});
		add("quake_line", Tree.GREATAXE, Element.FORCE, WeaponSpells::quakeLine);
		add("swallow_flight", Tree.SHORTBOW, Element.WIND, g -> {
			for (int i = 0; i < 8; i++) {
				double yaw = -70 + 20 * i;
				Arms.later(g.player, i * 2, () -> {
					Shot.from(g, yaw, 0.9, 34, 0.7F).homing().fly();
					Look.sound(g.level, g.player.position(), "entity.arrow.shoot", 0.6F, 1.7F);
				});
			}
		});
		add("star_road", Tree.LONGBOW, Element.STAR, WeaponSpells::starRoad);
		add("skipping_spark", Tree.WAND, Element.STORM, g -> {
			sound(g, "block.amethyst_block.chime", 1.6F);
			Shot.from(g, 0, 1.6, 26, 1.3F).homing().pierce(8).bounces(8).fly();
		});
		add("full_return", Tree.SHIELD, Element.FORCE, WeaponSpells::fullReturn);
	}

	private WeaponSpells() {
	}

	private static void add(String id, Tree tree, Element element, java.util.function.Consumer<Gesture> act) {
		ALL.put(tree, new WeaponSpell(id, tree, element, act));
	}

	/** Le sortilège de cette arme. */
	public static WeaponSpell of(Tree tree) {
		return ALL.get(tree);
	}

	/** Tous, dans l'ordre des arbres. */
	public static Collection<WeaponSpell> all() {
		return List.copyOf(ALL.values());
	}

	private static void sound(Gesture g, String id, float pitch) {
		Look.sound(g.level, g.player.position(), id, 1, pitch);
	}

	private static void heavySky(Gesture g) {
		Vec3 at = g.player.position();
		List<LivingEntity> up = g.around(at, 7);
		Look.ring(g.level, at, g.color, 7);
		sound(g, "entity.breeze.wind_burst", 0.6F);
		up.forEach(e -> Elements.push(e, new Vec3(0, 1.05, 0)));
		Arms.later(g.player, 24, () -> {
			for (LivingEntity e : up) {
				if (e.isAlive()) {
					Elements.push(e, new Vec3(0, -2.2, 0));
				}
			}
			Look.sound(g.level, at, "item.mace.smash_ground_heavy", 1.2F, 0.8F);
			Look.ring(g.level, at, g.color, 7);
		});
		Arms.later(g.player, 28, () -> up.forEach(e -> g.strike(e, 1.9F)));
	}

	private static void echoArrow(Gesture g) {
		List<LivingEntity> marked = new ArrayList<>();
		for (LivingEntity e : g.around(g.player.position(), 30)) {
			for (Mark m : Mark.values()) {
				if (Combat.has(e, m)) {
					marked.add(e);
					break;
				}
			}
		}
		LivingEntity aimed = g.target(40);
		if (aimed != null && !marked.contains(aimed)) {
			marked.addFirst(aimed);
		}
		sound(g, "entity.arrow.shoot", 0.7F);
		marked.stream().limit(MAX_ARROWS).forEach(e -> {
			Vec3 from = g.player.getEyePosition().add(0, 0.6, 0);
			Shot.at(g, from, e.getBoundingBox().getCenter().subtract(from), 1.7, 42, 1.3F).homing().fly();
		});
	}

	private static void fallingGate(Gesture g) {
		Vec3 at = Look.ground(g.level, g.player.position().add(g.flat().scale(4.5)));
		sound(g, "item.trident.return", 0.5F);
		Arms.run(g.player, age -> {
			double high = 9 - age * 0.9;
			Look.slash(g.level, at.add(0, Math.max(0.5, high), 0), g.color, 4);
			Look.line(g.level, at.add(0, Math.max(0, high), 0), at.add(0, Math.max(0, high) + 4, 0), g.color, 2);
			if (high > 0) {
				return true;
			}
			Look.sound(g.level, at, "block.anvil.land", 1, 0.5F);
			Look.ring(g.level, at, g.color, 4.5);
			for (LivingEntity e : g.around(at, 4.5)) {
				g.strike(e, 2.1F);
				Combat.stagger(e, 20);
			}
			return false;
		});
	}

	private static void quakeLine(Gesture g) {
		Vec3 from = g.player.position();
		Vec3 dir = g.flat();
		sound(g, "entity.iron_golem.damage", 0.5F);
		Arms.run(g.player, age -> {
			Vec3 at = Look.ground(g.level, from.add(dir.scale(1.5 + age * 1.2)));
			g.level.sendParticles(ArcanumParticles.of(ArcanumParticles.MAGMA, g.color, 1.2F), true, true, at.x, at.y + 0.2, at.z, 8, 0.4, 0.1, 0.4, 0.15);
			Look.ring(g.level, at, g.color, 1.4);
			for (LivingEntity e : g.around(at, 1.5)) {
				if (!g.knows(e) && g.strike(e, 1.7F)) {
					Elements.push(e, new Vec3(0, 0.75, 0));
				}
			}
			return age < 13;
		});
	}

	private static void starRoad(Gesture g) {
		Vec3 from = g.player.position().add(0, 0.2, 0);
		Vec3 to = from.add(g.flat().scale(32));
		sound(g, "entity.arrow.shoot", 0.5F);
		g.line(from.add(0, 0.9, 0), to.add(0, 0.9, 0), 0.8).forEach(e -> g.strike(e, 1.6F));
		Arms.run(g.player, age -> {
			if (age % 5 == 0) {
				Look.line(g.level, from, to, g.color, 1.2F);
				for (int i = 0; i <= 32; i += 3) {
					for (Player friend : g.friends(from.lerp(to, i / 32.0), 2)) {
						friend.addEffect(new MobEffectInstance(MobEffects.SPEED, 30, 1, false, false, true));
					}
				}
			}
			return age < ROAD_TICKS;
		});
	}

	private static void fullReturn(Gesture g) {
		ArmsState s = ArmsState.of(g.player);
		float part = 0.8F + s.stored / g.power() * 0.6F;
		s.stored = 0;
		Look.sweep(g.player, g.color, 8, 60);
		Look.ring(g.level, g.player.position(), g.color, 6);
		sound(g, "item.shield.block", 0.5F);
		for (LivingEntity e : g.cone(9, 60)) {
			g.strike(e, part);
			Elements.push(e, g.flat().scale(1.4).add(0, 0.3, 0));
			Lightning.arc(g.level, g.player.getBoundingBox().getCenter(), e.getBoundingBox().getCenter(), g.color, 1);
		}
	}
}
