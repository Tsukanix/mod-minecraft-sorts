package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Mines de givre (docs/FICHES-SORTS.md, n° 10) — CHARGE, tier 2, contrôle.
 *
 * <p>Une mine toutes les {@link #EACH} ticks de charge, {@link #MAX} au plus, montrées au sol là où elles iront. Relâchées, elles
 * volent en cloche, roulent, puis s'enfoncent et s'arment à {@link #ARM}. Une créature hostile à {@link #TRIGGER} blocs, ou un
 * tir : carillon, puis explosion {@link #FUSE} ticks plus tard. Deux explosions d'un même lancement sont toujours espacées de
 * {@link #GAP} ticks, et ne touchent chaque victime que {@link #HITS} fois. Le champ vit sans le lancement ; il fond à
 * {@link #LIFE}, ou si son lanceur meurt, part ou change de monde. Aucun bloc n'est changé.
 */
public class FrostMinesSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(20, 38, 40, 8, 200, 24);
	static final float DAMAGE = 10;
	static final int EACH = 8;
	static final int MAX = 5;
	static final int ARM = 15;
	static final int FUSE = 10;
	static final int GAP = 8;
	static final int LIFE = 400;
	static final int HITS = 2;
	static final double TRIGGER = 2;
	static final double BLAST = 3;
	static final int CHILL = 60;
	static final int FREEZE = 60;
	static final int FREEZE_ARENA = 20;
	/** Champs posés à la fois par un lanceur ; le plus vieux fond. */
	static final int FIELDS_MAX = 2;
	/** Écart entre la mine du milieu et les autres. */
	private static final double SPREAD = 3.3;
	private static final int DEEP = 0x3F9FE0;
	private static final int PALE = 0xF4FDFF;

	private static final List<Field> FIELDS = new ArrayList<>();

	public FrostMinesSpell() {
		super(Arcanum.id("frost_mines"));
	}

	/** Branche la vie des mines, qui continue après le lancement. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Field f : List.copyOf(FIELDS)) {
				try {
					if (!f.tick()) {
						f.melt();
					}
				} catch (RuntimeException e) {
					Arcanum.LOGGER.error("Mines de givre : exception, champ retiré", e);
					f.melt();
				}
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> clear(handler.player));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> FIELDS.clear());
	}

	/** Fait fondre toutes les mines de ce joueur (sortie d'une partie, déconnexion). */
	public static void clear(ServerPlayer owner) {
		for (Field f : List.copyOf(FIELDS)) {
			if (f.owner.getUUID().equals(owner.getUUID())) {
				f.melt();
			}
		}
	}

	/** Mines encore posées par ce joueur, armées ou non. */
	public static int count(ServerPlayer owner) {
		return FIELDS.stream().filter(f -> f.owner == owner).mapToInt(f -> f.mines.size()).sum();
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** Nombre de mines pour cette durée de charge. */
	static int mines(int held) {
		return Math.clamp(held / EACH, 1, MAX);
	}

	// ---------- Charge ----------

	private static final class Plan {
		final FxModel[] spots = new FxModel[MAX];
		final int[] born = new int[MAX];
		FxModel ball;
	}

	@Override
	public void onPress(SpellContext ctx) {
		Plan plan = new Plan();
		ctx.setState(plan);
		plan.ball = ctx.fx().model("mine_ball", SpellFx.staffTip(ctx.caster()), new Matrix4f().scale(0.05F), 0xFFFFFF, 2F);
		if (plan.ball != null) {
			plan.ball.everyTick().interpolation(1);
		}
	}

	@Override
	public void onTick(SpellContext ctx) {
		Plan plan = ctx.state();
		int held = ctx.heldTicks();
		if (plan.ball != null) {
			plan.ball.moveTo(SpellFx.hand(ctx.caster(), 0.95, 0.55, 0.45)).pose(new Matrix4f().rotateY(held * 0.15F).rotateX(0.5F).scale(0.1F + 0.2F * ctx.charge()));
		}
		int n = held / EACH;
		if (held % EACH == 0 && n >= 1 && n <= MAX) {
			SpellFx.sound(ctx.level(), ctx.caster().position(), "block.amethyst_block.chime", 0.7F, 0.9F + 0.15F * n);
		}
		if (held % 2 != 0 || n < 1) {
			return;
		}
		BlockHitResult[] at = places(ctx);
		for (int i = 0; i < Math.min(n, MAX); i++) {
			if (at[i] == null) {
				if (plan.spots[i] != null) {
					plan.spots[i].pose(new Matrix4f().scale(0.001F));
				}
				continue;
			}
			Vec3 on = at[i].getLocation().add(0, 0.05, 0);
			if (plan.spots[i] == null) {
				plan.born[i] = held;
				plan.spots[i] = ctx.fx().model("mine_spot", on, new Matrix4f().scale(0.2F, 1F, 0.2F), 0xFFFFFF, 3F);
			}
			if (plan.spots[i] != null) {
				float k = 0.6F + 0.7F * Math.min(1F, (held - plan.born[i]) / 6F);
				plan.spots[i].moveTo(on).pose(new Matrix4f().rotateY(held * 0.03F).scale(k, 1F, k));
			}
			if (held % 4 == 0) {
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.SNOW, PALE, 0.7F), on.x, on.y + 0.2, on.z, 1, 0.8, 0.1, 0.8, 0.01);
			}
		}
	}

	/** Une au milieu, puis à gauche, à droite, derrière et devant. Null : pas de sol à cet endroit. */
	private static BlockHitResult[] places(SpellContext ctx) {
		BlockHitResult[] at = new BlockHitResult[MAX];
		ServerPlayer p = ctx.caster();
		HitResult aim = ctx.aimHit(STATS.range());
		Vec3 c = aim.getLocation();
		if (aim instanceof BlockHitResult b && aim.getType() == HitResult.Type.BLOCK) {
			c = c.add(new Vec3(b.getDirection().step()).scale(0.3)); // contre un mur : à son pied
		}
		Vec3 right = SpellFx.right(p);
		Vec3 ahead = new Vec3(right.z, 0, -right.x);
		Vec3[] off = { Vec3.ZERO, right.scale(-SPREAD), right.scale(SPREAD), ahead.scale(SPREAD), ahead.scale(-SPREAD) };
		for (int i = 0; i < MAX; i++) {
			at[i] = floor(ctx.level(), p, c, c.add(off[i]));
		}
		return at;
	}

	/** Le sol sous ce point, s'il n'est pas de l'autre côté d'un mur. */
	private static BlockHitResult floor(ServerLevel level, ServerPlayer p, Vec3 center, Vec3 at) {
		Vec3 from = at.add(0, 1.6, 0);
		if (!level.isLoaded(BlockPos.containing(at))) {
			return null;
		}
		if (at != center && level.clip(new ClipContext(center.add(0, 1.2, 0), at.add(0, 1.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) {
			return null;
		}
		BlockHitResult down = level.clip(new ClipContext(from, at.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return down.getType() == HitResult.Type.BLOCK && !down.isInside() && down.getDirection() == Direction.UP ? down : null;
	}

	@Override
	public void onRelease(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		BlockHitResult[] at = places(ctx);
		List<BlockHitResult> kept = new ArrayList<>();
		for (int i = 0; i < mines(ctx.heldTicks()); i++) {
			if (at[i] != null) {
				kept.add(at[i]);
			}
		}
		if (kept.isEmpty()) {
			Mana.refund(p, STATS.chargeCost(ctx.charge()));
			p.sendSystemMessage(Component.translatable("message.arcanum.no_mine_floor"), true);
			ctx.cancel();
			return;
		}
		List<Field> mine = FIELDS.stream().filter(f -> f.owner == p).toList();
		for (int i = 0; i <= mine.size() - FIELDS_MAX; i++) {
			mine.get(i).melt();
		}
		FIELDS.add(new Field(ctx, kept));
		SpellFx.ownSound(ctx.level(), p.position(), "frost_mines.throw", 0.9F, 1F);
	}

	// ---------- Le champ ----------

	private static final class Mine {
		Vec3 at;
		BlockPos block;
		Vec3 from;
		FxModel ball;
		FxModel star;
		float turn;
		/** Âge du champ où elle explose, ou -1. */
		int boom = -1;
	}

	private static final class Field {
		final SpellContext ctx;
		final ServerPlayer owner;
		final ServerLevel level;
		final FxScope fx;
		final List<Mine> mines = new ArrayList<>();
		final Map<LivingEntity, Integer> hits = new HashMap<>();
		final Set<LivingEntity> struck = new HashSet<>();
		/** Tirs déjà vus : une vieille flèche plantée là ne déclenche rien. */
		final Set<Integer> known = new HashSet<>();
		int age;
		int lastBoom = -GAP;

		Field(SpellContext ctx, List<BlockHitResult> spots) {
			this.ctx = ctx;
			this.owner = ctx.caster();
			this.level = ctx.level();
			this.fx = new FxScope(level, owner.getUUID());
			Vec3 hand = SpellFx.staffTip(owner);
			for (BlockHitResult h : spots) {
				Mine m = new Mine();
				m.at = h.getLocation();
				m.block = h.getBlockPos();
				m.from = hand;
				m.turn = mines.size() * 1.3F;
				m.ball = fx.model("mine_ball", hand, new Matrix4f().scale(0.2F), 0xFFFFFF, 3F);
				if (m.ball != null) {
					m.ball.everyTick().interpolation(1);
				}
				mines.add(m);
			}
		}

		void melt() {
			if (FIELDS.remove(this)) {
				for (Mine m : mines) {
					if (level.isLoaded(m.block)) {
						level.sendParticles(ArcanumParticles.of(ArcanumParticles.SNOW, PALE, 0.8F), m.at.x, m.at.y + 0.3, m.at.z, 8, 0.5, 0.1, 0.5, 0.02);
					}
				}
				mines.clear();
				fx.close();
			}
		}

		/** Faux : le champ a fini. */
		boolean tick() {
			if (!owner.isAlive() || owner.isRemoved() || owner.level() != level || owner.isSpectator() || ++age > LIFE) {
				return false;
			}
			for (Mine m : List.copyOf(mines)) {
				if (!level.isLoaded(m.block)) {
					continue;
				}
				if (age <= ARM) {
					roll(m);
				} else if (level.getBlockState(m.block).getCollisionShape(level, m.block).isEmpty()) {
					remove(m, 4); // plus de sol dessous
				} else if (m.boom < 0) {
					watch(m);
				} else if (age >= m.boom) {
					explode(m);
				} else if (age > m.boom - FUSE) {
					shiver(m);
				}
			}
			return !mines.isEmpty() || age < lastBoom + 12;
		}

		private void remove(Mine m, int ticks) {
			mines.remove(m);
			for (FxModel part : new FxModel[] { m.ball, m.star }) {
				if (part != null) {
					part.close(ticks);
				}
			}
		}

		// ---------- Vol et armement ----------

		private void roll(Mine m) {
			float u = age / (float) ARM;
			Vec3 flat = m.at.subtract(m.from).multiply(1, 0, 1);
			Vec3 dir = flat.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : flat.normalize();
			Vec3 land = m.at.subtract(dir.scale(Math.min(1.4, flat.length() * 0.3)));
			Vec3 pos;
			if (u < 0.7F) { // en cloche
				double k = u / 0.7;
				double high = 1.2 + flat.length() * 0.16;
				pos = m.from.lerp(land.add(0, 0.35, 0), k).add(0, 4 * high * k * (1 - k), 0);
			} else { // puis elle roule
				double k = (u - 0.7) / 0.3;
				pos = land.lerp(m.at, 1 - (1 - k) * (1 - k)).add(0, 0.35, 0);
			}
			if (m.ball != null) {
				m.ball.moveTo(pos).pose(new Matrix4f().rotate(ThunderDragonSpell.facing(dir)).rotateX(age * 0.55F).scale(0.3F + 0.5F * Math.min(1F, u * 2)));
			}
			if (age % 2 == 0) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.SNOW, PALE, 0.7F), pos.x, pos.y, pos.z, 2, 0.1, 0.1, 0.1, 0.01);
			}
			if (age == ARM) {
				arm(m);
			}
		}

		private void arm(Mine m) {
			if (m.ball != null) {
				m.ball.swap("mine_armed").interpolation(4).moveTo(m.at.add(0, -0.08, 0)).pose(new Matrix4f().rotateY(m.turn).scale(0.95F));
			}
			m.star = fx.model("mine_star", m.at.add(0, 0.05, 0), new Matrix4f().rotateY(m.turn).scale(0.2F, 1F, 0.2F), 0xFFFFFF, 3F);
			if (m.star != null) {
				m.star.interpolation(6).pose(new Matrix4f().rotateY(m.turn).scale(1.35F, 1F, 1.35F));
			}
			SpellFx.ownSound(level, m.at, "frost_mines.arm", 0.7F, 0.9F + 0.2F * level.getRandom().nextFloat());
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.ICE_SHARD, PALE, 0.8F), m.at.x, m.at.y + 0.2, m.at.z, 8, 0.4, 0.1, 0.4, 0.08);
			for (Projectile p : level.getEntitiesOfClass(Projectile.class, near(m, 1.2))) {
				known.add(p.getId());
			}
		}

		// ---------- Déclenchement ----------

		private static AABB near(Mine m, double r) {
			return new AABB(m.at.x - r, m.at.y - 1, m.at.z - r, m.at.x + r, m.at.y + r, m.at.z + r);
		}

		private void watch(Mine m) {
			if (age % 20 == 0) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, PALE, 1F), m.at.x, m.at.y + 0.6, m.at.z, 2, 0.4, 0.3, 0.4, 0.01);
			}
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, near(m, TRIGGER), e -> SpellFx.hostile(ctx, e))) {
				if (e.position().subtract(m.at).horizontalDistance() <= TRIGGER) {
					light(m);
					return;
				}
			}
			for (Projectile p : level.getEntitiesOfClass(Projectile.class, near(m, 5))) {
				Vec3 now = p.position();
				Vec3 before = now.subtract(p.getDeltaMovement());
				AABB body = near(m, 1);
				if ((body.contains(now) || body.clip(before, now).isPresent()) && known.add(p.getId())) {
					light(m);
					return;
				}
			}
		}

		/** Mise à feu ; jamais à moins de {@link #GAP} ticks d'une autre. */
		private void light(Mine m) {
			m.boom = Math.max(age + FUSE, lastBoom + GAP);
			lastBoom = m.boom;
		}

		private void shiver(Mine m) {
			int left = m.boom - age;
			if (left == FUSE - 1) {
				SpellFx.ownSound(level, m.at, "frost_mines.alarm", 1F, 1F);
			}
			float k = 1 - left / (float) FUSE;
			if (m.ball != null) {
				m.ball.interpolation(1).moveTo(m.at.add(0, 0.1 + 0.35 * k, 0)).pose(new Matrix4f().rotateY(m.turn + 6 * k * k).scale(0.95F + 0.3F * k + (left % 2 == 0 ? 0.12F : 0)));
			}
			if (m.star != null) {
				m.star.interpolation(2).pose(new Matrix4f().rotateY(m.turn - 2 * k).scale(1.35F + 0.65F * k, 1F, 1.35F + 0.65F * k)); // jusqu'au bord des éclats
			}
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.MOTE_IN, DEEP, 0.9F), m.at.x, m.at.y + 0.5, m.at.z, 4, 0.8, 0.5, 0.8, 0.05);
		}

		private void explode(Mine m) {
			remove(m, 2);
			Vec3 c = m.at.add(0, 0.5, 0);
			FxModel burst = fx.model("frost_burst", m.at.add(0, 0.2, 0), new Matrix4f().rotateY(m.turn).scale(0.4F), 0xFFFFFF, 4F);
			if (burst != null) {
				burst.everyTick().interpolation(3).lifetime(11).pose(new Matrix4f().rotateY(m.turn + 0.5F).scale(2F));
			}
			SpellFx.ownSound(level, c, "frost_mines.burst", 1.3F, 0.95F + 0.1F * level.getRandom().nextFloat());
			SpellFx.sound(level, c, "block.glass.break", 0.8F, 0.8F);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), true, true, m.at.x, m.at.y + 0.1, m.at.z, 0, BLAST, 0, 0, 1);
			for (int i = 0; i < 12; i++) { // douze éclats en couronne
				double a = Math.PI * 2 * i / 12 + m.turn;
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.ICE_SHARD, i % 2 == 0 ? PALE : ctx.color(), 1.3F), true, true, c.x, c.y, c.z, 0, Math.cos(a), 0.45, Math.sin(a), 0.42);
			}
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SNOW, PALE, 1.1F), c.x, c.y + 0.5, c.z, 24, 1.1, 0.7, 1.1, 0.05);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, 0xD9F3FF, 1.4F), c.x, c.y, c.z, 10, 1.0, 0.4, 1.0, 0.03);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, DEEP, 2.4F), true, true, c.x, c.y + 0.4, c.z, 4, 0.4, 0.3, 0.4, 0.02);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(BLAST), e -> SpellFx.hostile(ctx, e))) {
				Vec3 body = e.getBoundingBox().getCenter();
				if (hits.getOrDefault(e, 0) >= HITS || e.position().subtract(m.at).horizontalDistance() > BLAST
						|| level.clip(new ClipContext(c, body, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getType() != HitResult.Type.MISS) {
					continue;
				}
				SpellFx.again(e, struck);
				if (!ctx.damage(e, DAMAGE)) {
					continue; // parée ou esquivée
				}
				hits.merge(e, 1, Integer::sum);
				Combat.mark(e, Mark.CHILLED, CHILL);
				if (Control.root(e, Colosseum.decides(e) ? FREEZE_ARENA : FREEZE)) {
					SpellFx.motion(e, new Vec3(0, Math.min(0, e.getDeltaMovement().y), 0));
				}
			}
		}
	}
}
