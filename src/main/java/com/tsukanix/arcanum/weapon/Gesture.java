package com.tsukanix.arcanum.weapon;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import com.tsukanix.arcanum.combat.Beasts;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellDamage;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Un geste d'arme : qui, avec quoi, et la magie qu'il porte. Tous ses coups comptent comme un seul lancement pour les suites de sorts.
 * Les dégâts se comptent en parts de la force de l'arme : une meilleure arme rend toute sa magie plus forte.
 */
final class Gesture {
	/** Force des armes qui ne frappent pas : celle d'une flèche bien tirée, d'un trait de baguette, d'un coup de bouclier. */
	private static final float ARROW = 7;
	private static final float BOLT = 9;
	private static final float SPARK = 5;
	private static final float BASH = 5;
	private static final float LIGHT_ARROW = 5;
	private static final float HEAVY_ARROW = 9;
	/** Avec la bonne compétence, la marque de l'élément reste ce nombre de fois plus longtemps. */
	private static final float LONG_MARK = 1.6F;
	private static final float HEAL = 0.35F;

	final ServerPlayer player;
	final Tree tree;
	final ServerLevel level;
	/** Le sort qui donne son élément au geste, ou null : le geste est alors un simple coup d'arme. */
	final @Nullable Spell spell;
	final @Nullable Element element;
	final int color;
	private final @Nullable SpellContext ctx;
	private final Set<LivingEntity> struck = new HashSet<>();
	/** Combien de cibles différentes il a touchées. */
	int touched;

	private Gesture(ServerPlayer player, Tree tree, @Nullable Spell spell, @Nullable Element element, int color) {
		this.player = player;
		this.tree = tree;
		this.level = player.level();
		this.spell = spell;
		this.element = element;
		this.color = color;
		ctx = spell == null ? null : new SpellContext(spell, player);
	}

	/** Un simple geste de l'arme. */
	static Gesture plain(ServerPlayer p, Tree tree) {
		return new Gesture(p, tree, null, null, tree.color);
	}

	/** Un coup qui porte un élément sans porter de sort : une flèche élémentaire. */
	static Gesture elemental(ServerPlayer p, Tree tree, Element element) {
		return new Gesture(p, tree, null, element, element.color);
	}

	/** Le geste porte l'élément du sort infusé dans l'arme, si le joueur a appris à s'en servir ; sinon c'est un simple geste. */
	static Gesture infused(ServerPlayer p, Tree tree) {
		Spell spell = Skills.has(p, tree, Node.TRUNK2) && Infusion.ready(p, p.getMainHandItem()) ? Infusion.spellOf(p.getMainHandItem()) : null;
		return spell == null ? plain(p, tree) : with(p, tree, spell);
	}

	/** Le geste porte ce sort. */
	static Gesture with(ServerPlayer p, Tree tree, Spell spell) {
		if (Infusion.spellOf(p.getMainHandItem()) == spell) {
			Infusion.casting(p, p.getMainHandItem(), spell); // le cadeau du minerai suit
		}
		return new Gesture(p, tree, spell, Element.of(spell), SpellColors.of(spell.id().getPath()));
	}

	/** Le sortilège de l'arme. */
	static Gesture art(ServerPlayer p, WeaponSpell spell) {
		return new Gesture(p, spell.tree(), spell, Element.of(spell), spell.color());
	}

	/** La force de l'arme en main. */
	float power() {
		return switch (tree) {
			case BOW -> ARROW;
			case CROSSBOW -> BOLT;
			case SHORTBOW -> LIGHT_ARROW;
			case LONGBOW -> HEAVY_ARROW;
			case WAND -> SPARK;
			case SHIELD -> BASH;
			default -> (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
		};
	}

	boolean has(Node node) {
		return Skills.has(player, tree, node);
	}

	// ------------------------------------------------------------------ les cibles

	/** Un geste large n'atteint que ce qui se bat : ni villageois, ni bête apprivoisée, ni allié. Les autres bêtes comptent comme des monstres. */
	boolean foe(LivingEntity e) {
		if (e == player || !e.isAlive() || e.isSpectator() || e.level() != level || e instanceof Player other && !player.canHarmPlayer(other) || ctx != null && !ctx.canAffect(e)) {
			return false;
		}
		return e instanceof Player || e instanceof Enemy || Beasts.game(e) || e instanceof Mannequin && e.entityTags().contains(CombatRules.PVP_TAG) || e.entityTags().contains(CombatRules.RAID_TAG)
			|| e instanceof Mob m && m.getTarget() != null && !Beasts.kept(e);
	}

	/** Un joueur du même camp, lui compris. */
	boolean friend(LivingEntity e) {
		return e == player || e instanceof Player other && e.isAlive() && !other.isSpectator() && !player.canHarmPlayer(other);
	}

	private List<LivingEntity> foes(AABB box, Predicate<LivingEntity> where) {
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> foe(e) && where.test(e));
	}

	/** Les ennemis dans ce disque, à trois blocs de haut ou de bas. */
	List<LivingEntity> around(Vec3 at, double radius) {
		return foes(new AABB(at, at).inflate(radius + 1, 3, radius + 1), e -> e.position().subtract(at).horizontalDistance() <= radius + e.getBbWidth() / 2);
	}

	/** Les ennemis devant le joueur, dans cet éventail à plat. */
	List<LivingEntity> cone(double range, double halfAngle) {
		Vec3 look = flat();
		double cos = Math.cos(Math.toRadians(halfAngle));
		return foes(player.getBoundingBox().inflate(range, 2.5, range), e -> {
			Vec3 to = e.position().subtract(player.position()).multiply(1, 0, 1);
			return to.length() <= range + e.getBbWidth() / 2 && (to.lengthSqr() < 0.5 || to.normalize().dot(look) >= cos);
		});
	}

	/** Les ennemis sur ce trait. */
	List<LivingEntity> line(Vec3 from, Vec3 to, double width) {
		return foes(new AABB(from, to).inflate(width + 1), e -> {
			AABB box = e.getBoundingBox().inflate(width);
			return box.contains(from) || box.clip(from, to).isPresent();
		});
	}

	/** Les alliés proches de ce point. */
	List<Player> friends(Vec3 at, double radius) {
		return level.getEntitiesOfClass(Player.class, new AABB(at, at).inflate(radius), e -> friend(e) && e.position().distanceTo(at) <= radius + 1);
	}

	/** Le regard, à plat. */
	Vec3 flat() {
		double yaw = Math.toRadians(player.getYRot());
		return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
	}

	/** Le point visé, bloc ou bout de la portée. */
	Vec3 aim(double range) {
		HitResult hit = player.pick(range, 1, false);
		return hit.getType() == HitResult.Type.MISS ? player.getEyePosition().add(player.getLookAngle().scale(range)) : hit.getLocation();
	}

	/** L'ennemi visé, un peu largement, sans traverser les murs. */
	@Nullable LivingEntity target(double range) {
		Vec3 from = player.getEyePosition();
		Vec3 to = aim(range);
		LivingEntity best = null;
		double near = Double.MAX_VALUE;
		for (LivingEntity e : line(from, to, 0.6)) {
			double d = e.distanceToSqr(player);
			if (d < near) {
				near = d;
				best = e;
			}
		}
		return best;
	}

	// ------------------------------------------------------------------ les coups

	/** Un coup de cette part de la force de l'arme, avec la magie du geste s'il en a une. Vrai s'il a porté. */
	boolean strike(LivingEntity target, float part) {
		return ctx == null ? hit(target, part) : cast(target, part);
	}

	/** Un coup de l'arme elle-même, sans magie. */
	boolean hit(LivingEntity target, float part) {
		if (!target.isAlive()) {
			return false;
		}
		boolean[] done = {false};
		Arms.scoped(tree, () -> {
			target.damageCooldownTime = 0;
			done[0] = target.hurtServer(level, level.damageSources().playerAttack(player), power() * part);
		});
		return count(target, done[0]);
	}

	private boolean cast(LivingEntity target, float part) {
		if (!target.isAlive() || !ctx.canAffect(target)) {
			return false;
		}
		boolean[] done = {false};
		Arms.scoped(tree, () -> {
			target.damageCooldownTime = 0;
			done[0] = ctx.damage(target, power() * part / Math.max(0.1F, SpellDamage.multiplier()));
		});
		if (done[0]) {
			Elements.touch(this, target);
			if (element.mark() != null && has(Node.RIGHT2)) {
				Combat.mark(target, element.mark(), Math.round(element.mark().ticks * LONG_MARK));
			}
		}
		return count(target, done[0]);
	}

	private boolean count(LivingEntity target, boolean done) {
		if (done && struck.add(target)) {
			touched++;
		}
		return done;
	}

	/** A-t-il déjà touché cette cible ? */
	boolean knows(LivingEntity e) {
		return struck.contains(e);
	}

	/** La vie soigne au lieu de blesser : les alliés dans la forme du geste en profitent. */
	void bless(Vec3 at, double radius, float part) {
		if (element == Element.LIFE) {
			for (Player friend : friends(at, radius)) {
				friend.heal(power() * part * HEAL);
				Look.burst(level, friend.getBoundingBox().getCenter(), color, 6);
			}
		}
	}
}
