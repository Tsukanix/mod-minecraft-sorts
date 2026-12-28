package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.phys.Vec3;

/**
 * Les suites de coups : frapper en rythme mène à un dernier coup plus fort, qui porte l'élément du sort infusé. C'est aussi ici que les
 * armes gagnent leur expérience, et que les compétences réagissent à une parade, une esquive ou un blocage.
 */
public final class Chains {
	/** Temps laissé, après la recharge de l'arme, pour donner le coup suivant. */
	private static final int WINDOW = 18;
	/** Les armes à distance attendent plus : il faut le temps de viser. */
	private static final int RANGED_WINDOW = 70;
	private static final int WAND_WINDOW = 25;
	/** Un clic trop pressé, avant que l'arme soit prête, casse la suite. */
	public static final float READY = 0.8F;
	private static final int MAX_FLOW = 3;
	private static final float FLOW = 0.1F;

	/** Expérience : un point par point de dégât, au plus tant par coup, et une prime pour une victoire. */
	private static final float MAX_XP_HIT = 25;
	private static final float KILL_PART = 0.4F;
	private static final float MAX_XP_KILL = 80;
	private static final float SPELL_XP = 0.5F;
	/** Un coup plus faible que ça ne donne rien au bouclier. */
	private static final float WEAK_BLOW = 2;

	private static final float MANA_BACK = 6;
	private static final int MANA_EVERY = 30;
	private static final int RUNIC_TICKS = 60;
	private static final float RUNIC = 1.25F;
	private static final float BACK_STAB = 0.6F;
	private static final float RIPOSTE = 0.6F;
	private static final double BEHIND = 0.35;
	private static final int PERFECT_BLOCK = 6;
	private static final int STUN = 25;
	private static final float MAX_STORED = 40;
	private static final int MOMENTUM_MAX = 5;
	private static final double MOMENTUM_SPEED = 0.14;
	private static final int MOMENTUM_TICKS = 50;
	private static final int RAGE_TICKS = 120;
	private static final int SERIES_MAX = 5;
	private static final float SERIES_PART = 0.12F;
	private static final Identifier SPEED = Arcanum.id("arms_momentum");
	private static final Identifier STEADY = Arcanum.id("arms_steady");
	private static final Identifier HAMPERED = Arcanum.id("arms_hampered");
	private static final double HAMPERED_DAMAGE = -0.5;
	private static final int SYNC_EVERY = 2;

	private Chains() {
	}

	static void init() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player instanceof ServerPlayer p) {
				ArmsState s = ArmsState.of(p);
				s.aimed = entity;
				s.aimedAt = ArmsState.now();
				s.strength = p.getAttackStrengthScale(0.5F);
			}
			return InteractionResult.PASS;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (blocked && entity instanceof ServerPlayer p) {
				blocked(p, source, base);
			} else if (taken > 0) {
				hurt(entity, source, taken, false);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> hurt(entity, source, 0, true));
		Combat.listen(hit -> {
			if (hit.attacker() != null && hit.reaction() != null) {
				Tree tree = Arms.held(hit.attacker());
				if (tree == Tree.SWORD || tree == Tree.KATANA || tree == Tree.BOW) {
					manaBack(hit.attacker(), tree);
				}
			}
		});
	}

	// ------------------------------------------------------------------ à qui revient ce coup

	private static @Nullable Tree credit(ServerPlayer p, DamageSource source) {
		if (Arms.scope() != null) {
			return Arms.scope();
		}
		if (source.getDirectEntity() instanceof ThrownTrident) {
			return Tree.TRIDENT;
		} else if (source.getDirectEntity() instanceof AbstractArrow arrow) {
			return arrow.getWeaponItem() == null ? null : Tree.ofWeapon(arrow.getWeaponItem());
		}
		return source.getDirectEntity() == p || source.is(DamageTypes.INDIRECT_MAGIC) && !StaffItem.isStaff(p.getMainHandItem()) ? Arms.held(p) : null;
	}

	private static void hurt(LivingEntity target, DamageSource source, float amount, boolean dead) {
		if (!(source.getEntity() instanceof ServerPlayer p) || p == target) {
			return;
		}
		Tree tree = credit(p, source);
		if (tree == null) {
			return;
		}
		if (target instanceof Enemy || target.entityTags().contains(CombatRules.RAID_TAG)) {
			float xp = dead ? Math.min(MAX_XP_KILL, target.getMaxHealth() * KILL_PART) : Math.min(MAX_XP_HIT, amount);
			Skills.award(p, tree, source.is(DamageTypes.INDIRECT_MAGIC) && Arms.scope() == null ? xp * SPELL_XP : xp);
		}
		if (dead && tree == Tree.GREATAXE && Skills.has(p, tree, Node.LEFT4)) {
			ArmsState s = ArmsState.of(p);
			s.momentum = MOMENTUM_MAX;
			s.momentumUntil = ArmsState.now() + RAGE_TICKS;
		}
		if (Arms.scope() != null || !Skills.active(p) || Arms.hampered(p)) {
			return;
		}
		ArmsState s = ArmsState.of(p);
		if (source.getDirectEntity() == p && s.aimed == target && s.aimedAt == ArmsState.now()) {
			s.aimed = null; // un clic, un seul coup de la suite, même s'il touche tout autour
			melee(p, s, tree, target);
		} else if (source.getDirectEntity() instanceof AbstractArrow) {
			arrow(p, s, tree, target);
		}
	}

	// ------------------------------------------------------------------ la suite

	/** Combien de coups dans la suite de cette arme, pour ce joueur. */
	static int length(ServerPlayer p, Tree tree) {
		boolean more = Skills.has(p, tree, Node.LEFT1);
		return switch (tree) {
			case AXE -> more ? 3 : 2;
			case SWORD, SPEAR, BOW, GREATSWORD -> more ? 4 : 3;
			case CROSSBOW -> more ? 3 : 2;
			case KATANA -> more ? 5 : 4;
			case DAGGER, SHORTBOW -> more ? 6 : 5;
			case WAND -> more ? 4 : 5;
			case GREATAXE -> 4;
			default -> 3;
		};
	}

	/** Temps pour enchaîner après un coup. */
	private static int window(ServerPlayer p, Tree tree) {
		return switch (tree.kind) {
			case RANGED -> RANGED_WINDOW;
			case WAND -> WAND_WINDOW;
			default -> Math.round(p.getCurrentItemAttackStrengthDelay()) + WINDOW;
		};
	}

	/** Le prochain coup de cette arme suivrait-il encore les autres ? */
	static boolean follows(ServerPlayer p, ArmsState s, Tree tree) {
		return s.tree == tree && s.step > 0 && ArmsState.now() - s.hitAt <= window(p, tree);
	}

	/** Un coup de plus. Rend vrai si c'est le dernier de la suite. */
	static boolean advance(ServerPlayer p, ArmsState s, Tree tree, boolean ready) {
		if (!Skills.has(p, tree, Node.TRUNK1)) {
			return false;
		}
		boolean late = ArmsState.now() - s.hitAt > window(p, tree);
		if (tree == Tree.LONGBOW && late && Skills.has(p, tree, Node.LEFT1) && s.tree == tree) {
			late = false;
		}
		if (s.tree != tree || late || !ready) {
			s.step = 0;
			s.flow = 0;
		}
		s.tree = tree;
		s.hitAt = ArmsState.now();
		if (++s.step < length(p, tree)) {
			return false;
		}
		s.step = 0;
		return true;
	}

	/** La suite repart sans s'arrêter, un peu plus forte, et l'attaque spéciale revient plus vite. */
	static void again(ServerPlayer p, Tree tree) {
		if (!Skills.has(p, tree, Node.LEFT4)) {
			return;
		}
		ArmsState s = ArmsState.of(p);
		s.tree = tree;
		s.step = 1;
		s.hitAt = ArmsState.now();
		s.flow = Math.min(MAX_FLOW, s.flow + 1);
		s.specialReady.computeIfPresent(tree, (t, at) -> ArmsState.now() + ArmsState.left(at) / 2);
	}

	/** Rend un peu de mana, si cette arme l'a appris. */
	static void manaBack(ServerPlayer p, Tree tree) {
		ArmsState s = ArmsState.of(p);
		if (ArmsState.now() - s.manaAt >= MANA_EVERY && Skills.has(p, tree, Node.RIGHT3)) {
			s.manaAt = ArmsState.now();
			Mana.refund(p, MANA_BACK);
			Look.burst(p.level(), p.position().add(0, 1.2, 0), 0xA88CFF, 6);
		}
	}

	private static void melee(ServerPlayer p, ArmsState s, Tree tree, LivingEntity target) {
		boolean ready = s.strength >= READY;
		boolean last = advance(p, s, tree, ready);
		float extra = s.flow * FLOW;
		boolean echo = tree == Tree.AXE && ArmsState.now() < s.echoUntil;
		if (ArmsState.now() < s.riposteUntil) {
			s.riposteUntil = 0;
			extra += RIPOSTE;
		}
		boolean back = tree == Tree.DAGGER && ready && behind(p, target);
		if (back) {
			extra += BACK_STAB;
			manaBack(p, tree);
		}
		if (tree == Tree.SPEAR && p.distanceTo(target) > p.entityInteractionRange() * 0.8) {
			manaBack(p, tree);
			if (last) {
				again(p, tree);
			}
		}
		if (tree == Tree.MACE && p.fallDistance > 1.5) {
			manaBack(p, tree);
		}
		if (tree == Tree.GREATAXE && ready && Skills.has(p, tree, Node.TRUNK1)) {
			s.momentum = Math.min(MOMENTUM_MAX, s.momentum + 1);
			s.momentumUntil = ArmsState.now() + MOMENTUM_TICKS + (Skills.has(p, tree, Node.LEFT1) ? MOMENTUM_TICKS : 0);
		}
		float bonus = extra * Twin.part(p);
		// Le coup du jeu n'est pas encore réglé : la suite du geste attend la fin du tick.
		Arms.later(p, 0, () -> {
			if (bonus > 0 && target.isAlive()) {
				Gesture.plain(p, tree).hit(target, bonus);
			}
			if (last) {
				Finishers.last(Gesture.infused(p, tree), target, back);
			} else {
				Finishers.step(Gesture.plain(p, tree), target, ArmsState.of(p).step);
			}
		});
		if (echo) {
			Arms.later(p, 10, () -> {
				Gesture g = Gesture.art(p, WeaponSpells.of(Tree.AXE));
				if (target.isAlive() && g.strike(target, 0.6F)) {
					Look.slash(g.level, target.getBoundingBox().getCenter(), g.color, 1.6F);
				}
			});
		}
	}

	private static void arrow(ServerPlayer p, ArmsState s, Tree tree, LivingEntity target) {
		boolean last = advance(p, s, tree, true);
		float extra = s.flow * FLOW;
		if (tree == Tree.LONGBOW && Skills.has(p, tree, Node.TRUNK1)) {
			s.momentum = ArmsState.now() < s.momentumUntil || Skills.has(p, tree, Node.LEFT1) ? Math.min(SERIES_MAX, s.momentum + 1) : 1;
			s.momentumUntil = ArmsState.now() + RANGED_WINDOW * (Skills.has(p, tree, Node.LEFT4) ? 3 : 1);
			extra += SERIES_PART * (s.momentum - 1);
			manaBack(p, tree);
		}
		if (tree == Tree.SHORTBOW) {
			if (p.isSprinting()) {
				manaBack(p, tree);
			}
			if (!p.onGround() && last) {
				again(p, tree);
			}
		}
		if (tree == Tree.CROSSBOW && ArmsState.now() - s.loadedSince > RANGED_WINDOW) {
			manaBack(p, tree);
		}
		float bonus = extra;
		Arms.later(p, 0, () -> {
			if (bonus > 0 && target.isAlive()) {
				Gesture.plain(p, tree).hit(target, bonus);
			}
			if (last) {
				Finishers.last(Gesture.infused(p, tree), target, false);
			}
		});
	}

	/** Une flèche de lumière part avec la vraie, si une esquive l'a gagnée. */
	static void freeArrow(ServerPlayer p) {
		ArmsState s = ArmsState.of(p);
		if (ArmsState.now() < s.freeArrowUntil && Arms.held(p) == Tree.SHORTBOW) {
			s.freeArrowUntil = 0;
			Shot.from(Gesture.infused(p, Tree.SHORTBOW), 4, 2, 26, 0.8F).fly();
		}
	}

	/** Est-il dans le dos de sa cible ? */
	static boolean behind(LivingEntity p, LivingEntity target) {
		Vec3 to = p.position().subtract(target.position()).multiply(1, 0, 1);
		double yaw = Math.toRadians(target.getYRot());
		return to.lengthSqr() > 0.01 && to.normalize().dot(new Vec3(-Math.sin(yaw), 0, Math.cos(yaw))) < -BEHIND;
	}

	// ------------------------------------------------------------------ G au bon moment

	/** Le joueur lance le sort de son arme : en dernier coup de la suite, il frappe plus fort. */
	public static void runicPress(ServerPlayer p) {
		Tree tree = p.isBlocking() ? Tree.SHIELD : Arms.held(p);
		ArmsState s = ArmsState.of(p);
		if (tree == null || s.tree != tree || s.step != length(p, tree) - 1 || ArmsState.now() - s.hitAt > window(p, tree) || !Skills.has(p, tree, Node.RIGHT1)) {
			return;
		}
		s.step = 0;
		s.runicUntil = ArmsState.now() + RUNIC_TICKS;
		Look.ring(p.level(), p.position(), tree.color, 2);
		Look.sound(p.level(), p.position(), "block.amethyst_block.resonate", 1, 1.4F);
	}

	/** De combien les sorts de ce joueur sont plus forts en ce moment. */
	public static float runic(ServerPlayer p) {
		return ArmsState.now() < ArmsState.of(p).runicUntil ? RUNIC : 1;
	}

	// ------------------------------------------------------------------ défense

	/** Une parade réussie avec une arme. */
	public static void parried(ServerPlayer p, @Nullable LivingEntity from) {
		Tree tree = Arms.held(p);
		if (from == null || !Skills.has(p, tree, Node.LEFT2)) {
			return;
		}
		Vec3 away = from.position().subtract(p.position()).multiply(1, 0, 1).normalize();
		ArmsState s = ArmsState.of(p);
		switch (tree) {
			case SWORD -> Combat.stagger(from, STUN);
			case AXE -> Elements.push(from, away.scale(1.1).add(0, 0.25, 0));
			case SPEAR -> Elements.push(from, away.scale(1.6).add(0, 0.15, 0));
			case MACE -> Arms.later(p, 0, () -> Finishers.shock(Gesture.plain(p, tree), p.position(), 2.5, 0.4F));
			case TRIDENT -> from.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), p);
			case KATANA -> s.riposteUntil = ArmsState.now() + 30;
			case WAND -> Arms.later(p, 0, () -> Shot.at(Gesture.infused(p, tree), p.getEyePosition(), from.getEyePosition().subtract(p.getEyePosition()), 1.6, 24, 1.2F).homing().fly());
			default -> {
			}
		}
	}

	/** Une esquive qui a évité un coup. */
	public static void dodged(ServerPlayer p, @Nullable LivingEntity from) {
		Tree tree = Arms.held(p);
		ArmsState s = ArmsState.of(p);
		if (tree == Tree.SHORTBOW && Skills.has(p, tree, Node.TRUNK1)) {
			s.freeArrowUntil = ArmsState.now() + 60;
		}
		if (!Skills.has(p, tree, Node.LEFT2)) {
			return;
		}
		switch (tree) {
			case BOW, SHORTBOW -> Arms.later(p, 4, () -> {
				LivingEntity to = from != null && from.isAlive() ? from : Gesture.plain(p, tree).target(20);
				if (to != null) {
					Shot.at(Gesture.infused(p, tree), p.getEyePosition(), to.getBoundingBox().getCenter().subtract(p.getEyePosition()), 1.8, 30, 0.8F).fly();
				}
			});
			case DAGGER -> {
				if (from != null && from.distanceTo(p) < 5) {
					Arms.later(p, 2, () -> Specials.stepBehind(p, from));
				}
			}
			default -> {
			}
		}
	}

	/** Ce que l'arme change à la part de dégâts qui traverse la garde ; {@code usual} est celle du bâton. */
	public static float guardTaken(ServerPlayer p, float usual) {
		Tree tree = Arms.held(p);
		if (tree == null || StaffItem.isStaff(p.getMainHandItem())) {
			return usual;
		}
		return switch (tree) {
			case GREATSWORD -> Skills.has(p, tree, Node.LEFT2) ? 0.35F : usual;
			case GREATAXE -> usual;
			case BOW, CROSSBOW, SHORTBOW, LONGBOW, KATANA -> 0.75F;
			case DAGGER -> Twin.daggers(p) ? Twin.GUARD : 0.75F;
			default -> 0.65F;
		};
	}

	/** Un coup arrêté par le bouclier du jeu. */
	private static void blocked(ServerPlayer p, DamageSource source, float amount) {
		if (!(source.getEntity() instanceof LivingEntity from) || from == p || !Skills.active(p)) {
			return;
		}
		ArmsState s = ArmsState.of(p);
		s.stored = Math.min(MAX_STORED, s.stored + amount);
		if (from instanceof Enemy && amount >= WEAK_BLOW) {
			Skills.award(p, Tree.SHIELD, Math.min(MAX_XP_HIT, amount));
			manaBack(p, Tree.SHIELD);
		}
		if (ArmsState.now() - s.raisedAt <= PERFECT_BLOCK && Skills.has(p, Tree.SHIELD, Node.LEFT2)) {
			Combat.stagger(from, STUN);
			from.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STUN, 4), p);
			Look.burst(p.level(), from.getBoundingBox().getCenter(), 0xFFF3C4, 16);
			Look.sound(p.level(), p.position(), "block.anvil.land", 0.5F, 1.8F);
			again(p, Tree.SHIELD);
		}
	}

	// ------------------------------------------------------------------ à chaque tick

	static void tick(ServerPlayer p) {
		ArmsState s = ArmsState.of(p);
		boolean up = p.isBlocking();
		if (up && !s.raised) {
			s.raisedAt = ArmsState.now();
		}
		s.raised = up;
		if (s.held && !Specials.canHold(p)) {
			s.held = false;
		}
		Tree tree = Arms.held(p);
		if (tree == Tree.CROSSBOW && net.minecraft.world.item.CrossbowItem.isCharged(p.getMainHandItem())) {
			s.loadedSince = s.loadedSince == 0 ? ArmsState.now() : s.loadedSince;
		} else if (ArmsState.now() - s.hitAt > 1) {
			s.loadedSince = 0;
		}
		if (ArmsState.now() % SYNC_EVERY == 0) {
			momentum(p, s, tree);
			Twin.tick(p);
			sync(p, s, up ? Tree.SHIELD : tree);
		}
	}

	private static void momentum(ServerPlayer p, ArmsState s, @Nullable Tree tree) {
		var speed = p.getAttribute(Attributes.ATTACK_SPEED);
		var damage = p.getAttribute(Attributes.ATTACK_DAMAGE);
		var steady = p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
		if (speed == null || damage == null || steady == null) {
			return;
		}
		if (tree == Tree.LONGBOW && p.isUsingItem() && Skills.has(p, tree, Node.LEFT2)) {
			steady.addOrUpdateTransientModifier(new AttributeModifier(STEADY, 1, AttributeModifier.Operation.ADD_VALUE));
		} else {
			steady.removeModifier(STEADY);
		}
		if (tree == Tree.GREATAXE && Defense.guarding(p)) {
			if (Skills.has(p, tree, Node.LEFT2)) {
				s.momentumUntil += SYNC_EVERY; // bloquer ne casse pas l'élan
			} else {
				s.momentum = 0;
			}
		}
		if (tree == Tree.GREATAXE && s.momentum > 0 && ArmsState.now() < s.momentumUntil) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(SPEED, MOMENTUM_SPEED * s.momentum, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else if (speed.hasModifier(SPEED)) {
			speed.removeModifier(SPEED);
			s.momentum = 0;
		}
		if (Arms.hampered(p)) {
			damage.addOrUpdateTransientModifier(new AttributeModifier(HAMPERED, HAMPERED_DAMAGE, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			Defense.lower(p);
		} else if (damage.hasModifier(HAMPERED)) {
			damage.removeModifier(HAMPERED);
		}
	}

	private static void sync(ServerPlayer p, ArmsState s, @Nullable Tree tree) {
		ArmsPayload now;
		if (tree == null || !Skills.active(p) || !Skills.has(p, tree, Node.TRUNK1)) {
			now = ArmsPayload.NOTHING;
		} else {
			int length = length(p, tree);
			boolean on = follows(p, s, tree);
			boolean runic = on && s.step == length - 1 && Skills.has(p, tree, Node.RIGHT1) && Infusion.of(p.getMainHandItem()) != null;
			now = new ArmsPayload(on ? s.step : 0, length, s.flow, runic, ArmsState.left(s.specialReady.getOrDefault(tree, 0L)), ArmsState.left(s.spellReady.getOrDefault(tree, 0L)));
		}
		if (!now.like(s.sent) && ServerPlayNetworking.canSend(p, ArmsPayload.TYPE)) {
			s.sent = now;
			ServerPlayNetworking.send(p, now);
		}
	}
}
