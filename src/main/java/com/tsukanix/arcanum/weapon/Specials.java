package com.tsukanix.arcanum.weapon;

import java.util.Comparator;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.spell.FallGuard;
import com.tsukanix.arcanum.spell.SpellCaster;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** L'attaque spéciale de chaque arme, les coups de bouclier et les traits de la baguette. */
public final class Specials {
	private static final float MANA = 8;
	private static final int COOLDOWN = 100;
	/** Temps pour enchaîner une deuxième attaque spéciale, quand l'arme le permet. */
	private static final int AGAIN = 40;
	private static final int ABSORB_TICKS = 40;
	private static final int SPIN_TICKS = 60;
	private static final int SPIN_EVERY = 6;
	private static final double SPIN_RADIUS = 3.4;
	private static final Identifier SPIN_SLOW = Arcanum.id("arms_spin");
	private static final int PLANT_TICKS = 200;
	private static final int BOLT_FUSE = 40;
	private static final int SHOT_EVERY = 5;
	private static final double WAND_RANGE = 24;
	private static final int BASH_EVERY = 10;
	private static final double BASH_RANGE = 3.2;

	private Specials() {
	}

	/** Peut-il encore se servir de ce qu'il tient ? */
	static boolean canHold(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !Combat.staggered(p) && !Arms.hampered(p);
	}

	/** L'arbre qui répond à la touche : le bouclier quand on bloque, sinon l'arme en main. */
	private static @Nullable Tree tree(ServerPlayer p) {
		return p.isBlocking() ? Tree.SHIELD : Arms.held(p);
	}

	/** Touche d'attaque spéciale appuyée. Accroupi : le sortilège de l'arme. */
	static void down(ServerPlayer p) {
		Tree tree = tree(p);
		if (tree == null || !canHold(p) || !Skills.active(p) || SpellCaster.isActive(p)) {
			return;
		}
		if (p.isShiftKeyDown() && Skills.has(p, tree, Node.SUMMIT)) {
			spell(p, tree);
			return;
		}
		if (!Skills.has(p, tree, Node.TRUNK3)) {
			return;
		}
		ArmsState s = ArmsState.of(p);
		if (tree == Tree.TRIDENT && s.planted != null) {
			recall(p, s);
			return;
		}
		boolean again = ArmsState.now() < s.againUntil && s.specialTree == tree;
		if (!again && (ArmsState.left(s.specialReady.getOrDefault(tree, 0L)) > 0 || !pay(p, MANA))) {
			return;
		}
		s.againUntil = 0;
		s.specialReady.put(tree, ArmsState.now() + COOLDOWN);
		s.specialAt = ArmsState.now();
		s.specialTree = tree;
		s.held = true;
		Strokes.play(p, Strokes.of(tree).special());
		go(Gesture.infused(p, tree), s, !again);
	}

	/** Touche relâchée : seul le tournoiement s'en sert. */
	static void up(ServerPlayer p) {
		ArmsState.of(p).held = false;
	}

	private static boolean pay(ServerPlayer p, float mana) {
		if (Mana.trySpend(p, mana)) {
			return true;
		}
		p.sendOverlayMessage(Component.translatable("message.arcanum.no_mana"));
		return false;
	}

	private static void spell(ServerPlayer p, Tree tree) {
		ArmsState s = ArmsState.of(p);
		if (tree == Tree.CROSSBOW && s.star != null && !s.star.over()) {
			s.star.burst(); // l'étoile enfouie éclate quand on le décide
			s.star = null;
			return;
		}
		if (ArmsState.left(s.spellReady.getOrDefault(tree, 0L)) > 0 || !pay(p, WeaponSpells.MANA)) {
			return;
		}
		s.spellReady.put(tree, ArmsState.now() + WeaponSpells.COOLDOWN);
		Strokes.play(p, Stroke.INVOKE);
		WeaponSpell spell = WeaponSpells.of(tree);
		p.sendOverlayMessage(spell.displayName().withStyle(ChatFormatting.GOLD));
		spell.cast(p);
	}

	/** Une deuxième fois tout de suite, si la première a touché et que l'arme l'a appris. */
	private static void allowAgain(Gesture g, boolean first) {
		if (first && g.touched > 0 && g.has(Node.LEFT3)) {
			ArmsState.of(g.player).againUntil = ArmsState.now() + AGAIN;
		}
	}

	private static void go(Gesture g, ArmsState s, boolean first) {
		ServerPlayer p = g.player;
		Look.sound(g.level, p.position(), "entity.player.attack.sweep", 0.9F, 0.8F);
		switch (g.tree) {
			case SWORD -> {
				Defense.untouchable(p, 8);
				dash(g, 0.95, 7, 0.9F, false, () -> allowAgain(g, first));
			}
			case AXE -> {
				Look.sound(g.level, p.position(), "item.trident.throw", 1, 0.8F);
				Shot.from(g, 0, 1.3, 16, 1).pierce(g.has(Node.LEFT3) ? 1 : 0).wide(0.6).returns(null).fly();
			}
			case SPEAR -> dash(g, 1.05, 12, 1, g.has(Node.LEFT3), () -> { });
			case MACE -> leap(g, first);
			case TRIDENT -> {
				Look.sound(g.level, p.position(), "item.trident.throw", 1, 1);
				Shot.from(g, 0, 1.6, g.has(Node.LEFT1) ? 30 : 18, 1.1F).onEnd(at -> {
					s.planted = at;
					s.plantedUntil = ArmsState.now() + PLANT_TICKS;
					Arms.run(p, age -> {
						if (age % 4 == 0 && s.planted != null) {
							Look.line(g.level, s.planted, s.planted.add(0, 1.4, 0), g.color, 1);
						}
						if (ArmsState.now() >= s.plantedUntil) {
							s.planted = null;
						}
						return s.planted != null;
					});
				}).fly();
				s.specialReady.put(g.tree, ArmsState.now() + 10); // le rappel doit pouvoir suivre
			}
			case BOW -> {
				Look.sound(g.level, p.position(), "entity.arrow.shoot", 1, 0.8F);
				Shot.from(g, 0, 1.9, 40, 0.8F).falls().onEnd(at -> Zone.lay(g, at, g.has(Node.LEFT3) ? 4.5 : 3, 100, 0.2F)).fly();
			}
			case CROSSBOW -> plant(g, s);
			case GREATSWORD -> {
				s.absorbs = g.has(Node.LEFT3) ? 2 : 1;
				s.absorbsUntil = ArmsState.now() + ABSORB_TICKS;
				Look.ring(g.level, p.position(), g.color, 1.5);
				Look.sound(g.level, p.position(), "item.armor.equip_netherite", 1, 0.7F);
			}
			case KATANA -> {
				Look.sound(g.level, p.position(), "item.armor.equip_chain", 1, 1.6F);
				p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 9, 3, false, false, false));
				Arms.later(p, 8, () -> {
					Defense.untouchable(p, 7);
					dash(g, 1.5, 5, 1.5F, false, () -> allowAgain(g, first));
				});
			}
			case DAGGER -> {
				LivingEntity t = g.target(9);
				if (t != null) {
					stepBehind(p, t);
					g.strike(t, 0.9F);
				} else {
					Look.motion(p, g.flat().scale(0.9).add(0, 0.1, 0));
				}
				allowAgain(g, first);
			}
			case GREATAXE -> spin(g, s);
			case SHORTBOW -> {
				int side = g.has(Node.LEFT3) ? 2 : 1;
				for (int i = -side; i <= side; i++) {
					Shot.from(g, i * 9, 1.8, 26, 0.75F).fly();
				}
				Look.sound(g.level, p.position(), "entity.arrow.shoot", 1, 1.4F);
			}
			case LONGBOW -> {
				p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 14, 5, false, false, false));
				Look.sound(g.level, p.position(), "item.crossbow.loading_middle", 1, 0.8F);
				Arms.later(p, 14, () -> {
					Look.sound(g.level, p.position(), "entity.arrow.shoot", 1.2F, 0.6F);
					Shot.from(g, 0, 4, g.has(Node.LEFT3) ? 90 : 50, 1.7F).pierce(20).fly();
				});
			}
			case WAND -> burst(g);
			case SHIELD -> dash(g, 0.95, g.has(Node.LEFT3) ? 14 : 8, 0.8F, false, () -> {
				if (g.has(Node.RIGHT4) && g.spell != null) {
					Fusions.wall(g);
				}
			});
			default -> {
			}
		}
	}

	/** Une ruée tout droit, qui frappe une fois chaque ennemi sur son passage. */
	private static void dash(Gesture g, double speed, int ticks, float part, boolean turns, Runnable after) {
		ServerPlayer p = g.player;
		Vec3 start = g.flat();
		boolean carries = g.tree == Tree.SHIELD;
		boolean trail = g.tree == Tree.SPEAR && g.has(Node.RIGHT4) && g.spell != null;
		Arms.run(p, age -> {
			Vec3 dir = turns ? g.flat() : start;
			if (age == 0 || turns || age % 3 == 0) {
				Look.motion(p, dir.scale(speed).add(0, p.onGround() ? 0.02 : -0.1, 0));
			}
			Vec3 mid = p.position().add(0, 0.9, 0);
			Look.slash(g.level, mid.add(dir), g.color, 1.3F);
			for (LivingEntity e : g.around(p.position().add(dir.scale(0.8)), 1.5)) {
				if (!g.knows(e)) {
					g.strike(e, part);
				}
				if (carries) {
					Elements.push(e, dir.scale(0.5));
				}
			}
			if (trail && age % 4 == 0) {
				Zone.lay(g, p.position(), 1.3, 40, 0.15F);
			}
			if (age < ticks) {
				return true;
			}
			after.run();
			return false;
		});
	}

	private static void leap(Gesture g, boolean first) {
		ServerPlayer p = g.player;
		FallGuard.protect(p, 60);
		Look.motion(p, g.flat().scale(0.6).add(0, 0.95, 0));
		Arms.run(p, age -> {
			FallGuard.protect(p, 10);
			if (age < 6 || !p.onGround() && age < 60) {
				if (age == 12) {
					Look.push(p, new Vec3(0, -0.6, 0));
				}
				return true;
			}
			Strokes.play(p, Stroke.MACE_SLAM); // la masse retombe avec son porteur
			Finishers.shock(g, p.position(), 4, 1.2F);
			allowAgain(g, first);
			return false;
		});
	}

	/** Le trident revient, et ramène ce qu'il a touché. */
	private static void recall(ServerPlayer p, ArmsState s) {
		Gesture g = Gesture.infused(p, Tree.TRIDENT);
		Strokes.play(p, Stroke.TRIDENT_RECALL);
		Vec3 at = s.planted;
		s.planted = null;
		s.specialAt = ArmsState.now();
		s.specialTree = Tree.TRIDENT;
		s.specialReady.put(Tree.TRIDENT, ArmsState.now() + COOLDOWN);
		Look.sound(g.level, p.position(), "item.trident.return", 1, 1);
		Look.line(g.level, at, p.position().add(0, 1, 0), g.color, 1.2F);
		List<LivingEntity> near = g.around(at, 3).stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(at))).limit(g.has(Node.LEFT3) ? 2 : 1).toList();
		for (LivingEntity e : near) {
			Vec3 to = p.position().subtract(e.position());
			g.strike(e, 0.7F);
			Elements.push(e, to.normalize().scale(Math.min(2, 0.35 + to.length() * 0.13)).add(0, 0.3, 0));
		}
		if (!near.isEmpty()) {
			Chains.manaBack(p, Tree.TRIDENT);
			Chains.again(p, Tree.TRIDENT);
		}
	}

	private static void plant(Gesture g, ArmsState s) {
		ServerPlayer p = g.player;
		Look.sound(g.level, p.position(), "item.crossbow.shoot", 1, 0.8F);
		int bolts = g.has(Node.LEFT3) ? 2 : 1;
		for (int i = 0; i < bolts; i++) {
			Shot.from(g, bolts == 1 ? 0 : i * 10 - 5, 2.2, 36, 0.6F).onEnd(at -> {
				Zone.Bolt bolt = new Zone.Bolt(g, at, 3.2, 1.2F, BOLT_FUSE, n -> {
					if (n > 0 && g.has(Node.LEFT4)) {
						Finishers.reload(p);
						Chains.again(p, g.tree);
					}
				});
				s.bolts.removeIf(Zone.Bolt::over);
				s.bolts.add(bolt);
				Arms.run(p, bolt);
			}).fly();
		}
	}

	private static void spin(Gesture g, ArmsState s) {
		ServerPlayer p = g.player;
		double slow = g.has(Node.LEFT3) ? 0.1 : -0.3;
		var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(SPIN_SLOW, slow, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		Gesture blows = g.has(Node.RIGHT2) || g.has(Node.RIGHT4) ? g : Gesture.plain(p, g.tree);
		Arms.run(p, age -> {
			boolean go = age < SPIN_TICKS && (s.held || age < SPIN_EVERY) && Arms.held(p) == Tree.GREATAXE && canHold(p);
			if (go && age % SPIN_EVERY == 0) {
				Strokes.play(p, Stroke.GREATAXE_WHIRL);
				Look.sweep(p, g.color, SPIN_RADIUS, 180);
				Look.sound(g.level, p.position(), "entity.player.attack.sweep", 0.8F, 0.7F + age * 0.008F);
				blows.around(p.position(), SPIN_RADIUS).forEach(e -> blows.strike(e, 0.5F));
				if (age >= SPIN_TICKS / 2) {
					Chains.manaBack(p, g.tree);
				}
			}
			if (!go && speed != null) {
				speed.removeModifier(SPIN_SLOW);
			}
			if (!go) {
				Strokes.play(p, Stroke.REST);
			}
			return go;
		});
	}

	/** Passe derrière cette créature, s'il y a la place. */
	static void stepBehind(ServerPlayer p, LivingEntity t) {
		double yaw = Math.toRadians(t.getYRot());
		Vec3 back = t.position().add(Math.sin(yaw) * (t.getBbWidth() / 2 + 1), 0.05, -Math.cos(yaw) * (t.getBbWidth() / 2 + 1));
		Vec3 from = p.position();
		if (!p.level().noCollision(p, p.getBoundingBox().move(back.subtract(from)))) {
			return;
		}
		Look.line(p.level(), from.add(0, 1, 0), back.add(0, 1, 0), Tree.DAGGER.color, 1);
		p.connection.teleport(back.x, back.y, back.z, t.getYRot(), p.getXRot());
		p.resetFallDistance();
		Look.sound(p.level(), back, "entity.player.teleport", 0.6F, 1.6F);
	}

	private static void burst(Gesture g) {
		int bolts = g.has(Node.LEFT3) ? 5 : 3;
		int[] hits = {0};
		for (int i = 0; i < bolts; i++) {
			double yaw = (i - bolts / 2) * 12;
			Arms.later(g.player, i * 3, () -> {
				Look.sound(g.level, g.player.position(), "block.amethyst_block.hit", 0.8F, 1.7F);
				Shot.from(g, yaw, 1.1, WAND_RANGE, 0.8F).homing().onHit((e, shot) -> {
					if (++hits[0] == bolts) {
						Chains.again(g.player, g.tree);
					}
				}).fly();
			});
		}
	}

	// ------------------------------------------------------------------ garde haute de l'épée à deux mains

	/** La garde haute encaisse ce coup et le rend tout de suite. Vrai si le coup est arrêté. */
	public static boolean absorbs(ServerPlayer p, LivingEntity from, float damage) {
		ArmsState s = ArmsState.of(p);
		if (s.absorbs <= 0 || ArmsState.now() >= s.absorbsUntil || Arms.held(p) != Tree.GREATSWORD) {
			return false;
		}
		s.absorbs--;
		Arms.later(p, 0, () -> {
			Gesture g = Gesture.infused(p, Tree.GREATSWORD);
			float part = 1.1F + Math.min(1, damage / 20);
			Strokes.play(p, Stroke.GREATSWORD_LEFT);
			Look.sweep(p, g.color, 4.5, 70);
			Look.sound(g.level, p.position(), "block.anvil.land", 0.6F, 1.5F);
			List<LivingEntity> front = g.cone(4.5, 70);
			front.forEach(e -> g.strike(e, part));
			if (!front.contains(from) && from.distanceTo(p) < 6) {
				g.strike(from, part);
			}
			Chains.manaBack(p, g.tree);
		});
		return true;
	}

	// ------------------------------------------------------------------ bouclier et baguette

	/** Clic d'attaque en bloquant : coup, coup, poussée. */
	static void bash(ServerPlayer p) {
		ArmsState s = ArmsState.of(p);
		if (!p.isBlocking() || !canHold(p) || !Skills.active(p) || !Skills.has(p, Tree.SHIELD, Node.TRUNK1) || s.tree == Tree.SHIELD && ArmsState.now() - s.hitAt < BASH_EVERY) {
			return;
		}
		Gesture plain = Gesture.plain(p, Tree.SHIELD);
		Look.sound(plain.level, p.position(), "item.shield.block", 0.8F, 0.7F);
		LivingEntity t = plain.cone(BASH_RANGE, 45).stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
		boolean chain = s.tree == Tree.SHIELD && Chains.follows(p, s, Tree.SHIELD);
		Strokes.play(p, Strokes.next(Tree.SHIELD, chain ? s.step : 0, Chains.length(p, Tree.SHIELD)));
		if (t == null) {
			s.hitAt = s.tree == Tree.SHIELD ? ArmsState.now() - 5 : s.hitAt; // dans le vide : la suite attend un peu, puis se perd
			return;
		}
		boolean last = Chains.advance(p, s, Tree.SHIELD, true);
		Gesture g = last || plain.has(Node.RIGHT2) ? Gesture.infused(p, Tree.SHIELD) : plain;
		Vec3 out = g.flat();
		if (last) {
			for (LivingEntity e : plain.has(Node.LEFT1) ? g.cone(BASH_RANGE + 1, 70) : List.of(t)) {
				g.strike(e, 1.2F);
				Elements.push(e, out.scale(1.3).add(0, 0.3, 0));
			}
			Look.sweep(p, g.color, BASH_RANGE, 50);
		} else {
			g.strike(t, 0.6F + s.flow * 0.1F);
			Elements.push(t, out.scale(0.35));
			Look.burst(g.level, t.getBoundingBox().getCenter(), g.color, 6);
		}
	}

	/** Clic gauche avec la baguette : un trait gratuit. Toutes les quatre ou cinq fois, il porte l'élément. */
	static void shoot(ServerPlayer p) {
		ArmsState s = ArmsState.of(p);
		if (Arms.held(p) != Tree.WAND || !canHold(p) || p.isUsingItem() || Defense.guarding(p) || !Skills.active(p) || ArmsState.now() - s.shotAt < SHOT_EVERY) {
			return;
		}
		s.shotAt = ArmsState.now();
		boolean last = s.tree == Tree.WAND && s.step == Chains.length(p, Tree.WAND) - 1;
		Gesture g = last ? Gesture.infused(p, Tree.WAND) : Gesture.plain(p, Tree.WAND);
		Strokes.play(p, last ? Strokes.of(Tree.WAND).last() : Strokes.free(Tree.WAND, s.shots++));
		Look.sound(g.level, p.position(), "block.amethyst_block.hit", 0.6F, last ? 1.2F : 1.8F);
		Shot.from(g, 0, 2.4, WAND_RANGE, last ? 1.5F : 0.8F + s.flow * 0.08F).onHit((e, shot) -> {
			if (Chains.advance(p, s, Tree.WAND, true)) {
				Chains.manaBack(p, Tree.WAND);
			}
		}).onEnd(at -> Look.burst(g.level, at, g.color, 3)).fly();
		p.getMainHandItem().hurtAndBreak(1, p, InteractionHand.MAIN_HAND);
	}
}
