package com.tsukanix.arcanum.spell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.progress.Relics;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Murs levés (sort « Mur levé ») : ce qu'ils encaissent. Un mur est fait de barrières invisibles sous un modèle de pierre ;
 * il reçoit des coups de trois façons : un sort qui veut casser ses blocs ({@link #struck}) ou qui éclate à côté
 * ({@link #blast}), un projectile qui s'y arrête, un joueur qui le frappe. Le lanceur et ses alliés ne l'abîment pas.
 */
public final class Ramparts {
	/** Vie d'un mur, et au Colisée. */
	public static final float HEALTH = 60;
	public static final float ARENA_HEALTH = 24;
	/** Un même attaquant (ou le même sort) ne compte qu'une fois pendant ce temps. */
	private static final int GAP = 10;
	/** Dégâts d'un sort au mur, par tier (1 à 4). */
	private static final float[] BY_TIER = { 0, 10, 20, 35, 60 };
	private static final float PROJECTILE = 6;
	/** Un même lancement de tier 1 à 3 n'enlève pas plus que cela : seul un tier 4 brise un mur neuf. */
	private static final float CAST_MAX = 45;

	private static final List<Wall> WALLS = new ArrayList<>();

	/** Un mur debout. */
	public static final class Wall {
		private final ServerLevel level;
		private final ServerPlayer owner;
		private final float max;
		private float health;
		private final Set<BlockPos> blocks = new HashSet<>();
		private AABB box;
		private final Map<Object, Long> last = new HashMap<>();
		/** Ce que chaque lancement lui a déjà enlevé. */
		private final Map<SpellContext, Float> taken = new HashMap<>();
		private final Set<Entity> stopped = new HashSet<>();
		/** Endroit du dernier coup reçu, à lire une fois ({@link #takeHit}). */
		private Vec3 hit;

		private Wall(ServerPlayer owner) {
			this.level = owner.level();
			this.owner = owner;
			this.max = Colosseum.fights(owner) ? ARENA_HEALTH : HEALTH * Relics.wall(owner);
			this.health = max;
		}

		/** Ajoute un bloc du mur. */
		public void add(BlockPos pos) {
			blocks.add(pos.immutable());
			AABB b = new AABB(pos);
			box = box == null ? b : box.minmax(b);
		}

		public Set<BlockPos> blocks() {
			return blocks;
		}

		/** Ce qui reste, de 1 (neuf) à 0 (brisé). */
		public float part() {
			return Math.max(0, health / max);
		}

		/** Le dernier coup reçu depuis l'appel précédent, ou null. */
		public Vec3 takeHit() {
			Vec3 h = hit;
			hit = null;
			return h;
		}

		/** Un coup de {@code amount} de la part de {@code source}. */
		public boolean hurt(Object source, float amount, Vec3 at) {
			long now = level.getGameTime();
			Long before = last.get(source);
			if (health <= 0 || before != null && now - before < GAP) {
				return false;
			}
			last.put(source, now);
			health -= amount;
			hit = at;
			return true;
		}

		private boolean hostile(ServerPlayer attacker) {
			return attacker != owner && owner.canHarmPlayer(attacker);
		}

		/** Projectiles arrêtés par le mur : chacun compte une fois. */
		public void tick() {
			if (box == null) {
				return;
			}
			for (Projectile p : level.getEntitiesOfClass(Projectile.class, box.inflate(0.6), p -> !stopped.contains(p))) {
				stopped.add(p);
				if (p.getOwner() != owner && !(p.getOwner() instanceof ServerPlayer a && !hostile(a))) {
					hurt(p, PROJECTILE, p.position());
				}
			}
		}

		/** Le mur part ou disparaît : il n'encaisse plus rien. */
		public void close() {
			WALLS.remove(this);
		}
	}

	private Ramparts() {
	}

	/** Branche les coups donnés à la main sur les murs. */
	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> WALLS.clear());
		AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
			if (player instanceof ServerPlayer p && !p.isSpectator() && level.getBlockState(pos).is(Blocks.BARRIER)) {
				Wall w = at(p.level(), pos);
				if (w != null && w.hostile(p)) {
					w.hurt(p, (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE), Vec3.atCenterOf(pos));
				}
			}
			return InteractionResult.PASS;
		});
	}

	/** Crée un mur vide pour ce joueur ; le sort y ajoute ensuite ses colonnes. */
	public static Wall raise(ServerPlayer owner) {
		Wall w = new Wall(owner);
		WALLS.add(w);
		return w;
	}

	/** Le mur auquel appartient ce bloc, ou null. */
	public static Wall at(ServerLevel level, BlockPos pos) {
		for (Wall w : WALLS) {
			if (w.level == level && w.blocks.contains(pos)) {
				return w;
			}
		}
		return null;
	}

	/** Un sort de {@code attacker} veut casser ce bloc (appelé par SpellWorldEdits et BulkEdits). */
	static void struck(ServerLevel level, BlockPos pos, ServerPlayer attacker) {
		Wall w = WALLS.isEmpty() ? null : at(level, pos);
		if (w != null && w.hostile(attacker)) {
			hurtBySpell(w, attacker, Vec3.atCenterOf(pos));
		}
	}

	/**
	 * Premier point d'un mur adverse sur ce trajet, ou null : rien de ce sort ne passe derrière. Pour les sorts qui traversent la
	 * matière (Perce-soleil, Faille) ; le mur encaisse seulement si on appelle {@link #hit}.
	 */
	public static Vec3 stop(SpellContext ctx, Vec3 from, Vec3 to) {
		Vec3 best = null;
		for (Wall w : WALLS) {
			if (w.level != ctx.level() || w.health <= 0 || w.box == null || !w.hostile(ctx.caster()) || !w.box.contains(from) && w.box.clip(from, to).isEmpty()) {
				continue;
			}
			for (BlockPos p : w.blocks) {
				Vec3 at = new AABB(p).clip(from, to).orElse(null);
				if (at != null && (best == null || at.distanceToSqr(from) < best.distanceToSqr(from))) {
					best = at;
				}
			}
		}
		return best;
	}

	/** Le trajet de ce sort s'est arrêté en {@code at} ({@link #stop}) : ce mur encaisse. */
	public static void hit(SpellContext ctx, Vec3 at) {
		for (Wall w : List.copyOf(WALLS)) {
			if (w.level == ctx.level() && w.box != null && w.hostile(ctx.caster()) && w.box.inflate(0.01).contains(at)) {
				hurtBySpell(w, ctx.caster(), at);
			}
		}
	}

	/** Un sort éclate à {@code at} : les murs à portée encaissent. */
	public static void blast(SpellContext ctx, Vec3 at, double radius) {
		for (Wall w : List.copyOf(WALLS)) {
			if (w.level == ctx.level() && w.box != null && w.hostile(ctx.caster()) && w.box.distanceToSqr(at) <= radius * radius) {
				hurtBySpell(w, ctx.caster(), w.box.getCenter());
			}
		}
	}

	private static void hurtBySpell(Wall w, ServerPlayer attacker, Vec3 at) {
		SpellContext cast = SpellCaster.active(attacker);
		if (cast == null) {
			for (SpellContext ctx : SpellCaster.background(attacker)) {
				if (cast == null || SpellTiers.of(ctx.spell()) > SpellTiers.of(cast.spell())) {
					cast = ctx;
				}
			}
		}
		int tier = cast == null ? 1 : Math.clamp(SpellTiers.of(cast.spell()), 1, 4);
		float amount = BY_TIER[tier];
		if (cast != null && tier < 4) {
			amount = Math.min(amount, CAST_MAX - w.taken.getOrDefault(cast, 0F));
			if (amount <= 0) {
				return;
			}
		}
		if (w.hurt(attacker, amount * w.max / HEALTH, at) && cast != null) {
			w.taken.merge(cast, amount, Float::sum);
		}
	}
}
