package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxGlow;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Colonne du zénith (docs/FICHES-SORTS.md, n° 24) — PRIMED, tier 4, feu.
 *
 * <p>Un point s'allume tout en haut du ciel, quatre fils cherchent la cible, puis une colonne de lumière descend. Pendant huit
 * secondes elle suit le regard du lanceur, moins vite qu'un joueur qui marche, frappe une fois par seconde et vitrifie le sol.
 * Le lanceur ne bouge pas, et des coups peuvent l'interrompre jusqu'à la fin.
 */
public class ZenithColumnSpell extends Spell {
	static final int CAST = 60;
	/** La colonne touche le sol ; dernier coup ; plus rien. */
	static final int FALL = 80;
	static final int FADE = 240;
	static final int END = 280;
	private static final double RANGE = 120;
	private static final SpellStats STATS = SpellStats.primed(90, CAST, 500, RANGE);
	static final double RADIUS = 5;
	private static final double CORE = 2;
	private static final double SPEED = 0.2;
	static final int BEAT = 20;
	private static final float DAMAGE = 10;
	private static final double ABOVE = 60;
	static final int GLASS_MAX = 1500;
	private static final int COLUMNS_PER_TICK = 24;
	private static final int RINGS = 6;
	private static final int THREADS = 4;
	private static final double SKY = 46;
	/** Hauteur de la colonne : 22 modèles de 3 blocs. */
	private static final float TALL = 22;
	/** Bandes : largeur en blocs, couleur avec transparence. */
	private static final float[] WIDE = { 5.2F, 3.9F, 2.7F };
	private static final int[] LIGHT = { 0x70FF8A2E, 0xA0FFC98A, 0xF8FFFDF0 };
	private static final int WHITE = 0xFFFDF0;
	private static final int ORANGE = 0xFF9A3D;
	private static final int RED = 0xD9341E;

	public ZenithColumnSpell() {
		super(Arcanum.id("zenith_column"));
	}

	@Override
	public CastMode mode() {
		return CastMode.PRIMED;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** On peut le couper tant qu'il guide la colonne, pas seulement pendant l'incantation. */
	@Override
	public boolean exposed(SpellContext ctx) {
		return ctx.activeTicks() < FADE;
	}

	private static final class State {
		Vec3 at;
		FxModel star;
		final FxModel[] threads = new FxModel[THREADS];
		/** Du dehors vers le cœur : trois bandes de lumière, de plus en plus blanches. */
		final FxGlow[] light = new FxGlow[LIGHT.length];
		FxModel sheath;
		FxModel veil;
		FxModel melt;
		final FxModel[] rings = new FxModel[RINGS];
		final Set<LivingEntity> struck = new HashSet<>();
		final Set<Long> seen = new HashSet<>();
		final ArrayDeque<BlockPos> glaze = new ArrayDeque<>();
		int glazed;
		boolean planted;
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.ZENITH_RISE, FALL, SpellMusic.ZENITH_THEME, 4000, SpellMusic.ZENITH_END);
	}

	private static Vec3 aim(SpellContext ctx) {
		Vec3 at = SpellFx.aimPoint(ctx, RANGE);
		ServerPlayer p = ctx.caster();
		LivingEntity e = SpellFx.firstEntityOnLine(ctx, p.getEyePosition(), at, 0.5); // un ennemi dans la mire : à ses pieds, pas derrière lui
		return SpellFx.ground(ctx.level(), e == null ? at : e.position(), 2, 40);
	}

	// ---------- Visée ----------

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ServerPlayer p = ctx.caster();
		s.at = aim(ctx);
		s.star = model(ctx, "zenith_star", s.at.add(0, SKY, 0), new Matrix4f().scale(0.05F), 4);
		if (s.star != null) {
			s.star.faceViewer();
		}
		for (int i = 0; i < THREADS; i++) {
			s.threads[i] = model(ctx, "zenith_thread", s.at, thread(s, i, 0), 2);
		}
		SpellFx.plant(p, true);
		s.planted = true;
		s.music.start(ctx.level(), p, 96);
	}

	private static FxModel model(SpellContext ctx, String name, Vec3 at, Matrix4f pose, int blend) {
		FxModel m = ctx.fx().model(name, at, pose, 0xFFFFFF, 10F);
		return m == null ? null : m.everyTick().interpolation(blend);
	}

	/** Un fil part du ciel et cherche la cible : son pied tourne de plus en plus près du centre. Repère : {@code s.at}. */
	private static Matrix4f thread(State s, int i, int t) {
		double turn = i * Math.PI / 2 + t * 0.035;
		double wide = 7 * (1 - Math.min(1, t / (double) FALL)) * (1 + 0.25 * Math.sin(t * 0.21 + i * 2.4));
		Vector3f foot = new Vector3f((float) (Math.cos(turn) * wide), 0.1F, (float) (Math.sin(turn) * wide));
		Vector3f top = new Vector3f((float) (Math.cos(turn) * 2.5), (float) SKY, (float) (Math.sin(turn) * 2.5));
		Vector3f way = new Vector3f(top).sub(foot);
		float len = way.length();
		Vector3f mid = new Vector3f(foot).add(top).mul(0.5F);
		float thick = 0.30F + 0.30F * Math.min(1, t / (float) FALL);
		return new Matrix4f().translate(mid).rotate(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way.normalize())).scale(thick, len / 3, thick);
	}

	private static void seek(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		ServerPlayer p = ctx.caster();
		if (t < CAST) {
			s.at = aim(ctx);
		}
		if (s.star != null) {
			s.star.moveTo(s.at.add(0, SKY, 0));
			if (t % 4 == 0) {
				float k = Math.min(1, t / (float) FALL);
				s.star.pose(new Matrix4f().rotateZ(t * 0.02F).scale(0.6F + 4.2F * k * k));
			}
		}
		for (int i = 0; i < THREADS; i++) {
			if (s.threads[i] != null) {
				s.threads[i].moveTo(s.at);
				if (t % 2 == 0) {
					s.threads[i].pose(thread(s, i, t));
				}
			}
		}
		RandomSource r = level.getRandom();
		if (t % 2 == 0) { // l'air se vide autour de la cible, la lumière monte du bâton
			double a = r.nextDouble() * Math.PI * 2;
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, ORANGE, 1F), true, true, s.at.x + Math.cos(a) * RADIUS, s.at.y + 0.2, s.at.z + Math.sin(a) * RADIUS, 0, 0, 1, 0, 0.25);
			Vec3 tip = SpellFx.staffTip(p);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, WHITE, 0.8F), true, true, tip.x, tip.y, tip.z, 0, 0, 1, 0, 0.35);
		}
		if (t % 15 == 0 && t < CAST) {
			SpellFx.sound(level, p.position(), "block.beacon.ambient", 1.2F, 1.2F + 0.012F * t);
		}
	}

	// ---------- Verrou ----------

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		ctx.keepAlive();
		s.at = aim(ctx);
		Danger.disc(ctx.level(), s.at, RADIUS, FALL - CAST, ctx.caster());
		SpellFx.sound(ctx.level(), s.at, "block.beacon.power_select", 2.5F, 1.8F);
	}

	// ---------- Colonne ----------

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		s.music.tick(ctx.level());
		if (t < FALL) {
			seek(ctx, s, t);
			return;
		}
		if (t == FALL) {
			land(ctx, s);
		}
		if (t < FADE) {
			follow(ctx, s);
			glow(ctx, s, t);
		}
		draw(s, t);
		glaze(ctx, s);
		if (t > FALL && t <= FADE && (t - FALL) % BEAT == 0) {
			beat(ctx, s);
		}
		if (t == FADE) {
			fade(ctx, s);
		}
		if (t >= END) {
			ctx.end();
		}
	}

	private static void land(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		for (FxModel m : s.threads) {
			if (m != null) {
				m.close(4);
			}
		}
		if (s.star != null) {
			s.star.close(6);
		}
		for (int i = 0; i < LIGHT.length; i++) {
			s.light[i] = ctx.fx().glow(s.at.add(0, -0.5, 0), WIDE[i] * 0.2F, 3 * TALL, 0.3F * i, LIGHT[i], 10F);
		}
		s.sheath = model(ctx, "zenith_sheath", s.at, column(0.8F, 0, 1), 2);
		s.veil = model(ctx, "zenith_veil", s.at, column(1.4F, 0, 1), 2);
		s.melt = model(ctx, "zenith_melt", s.at.add(0, 0.12, 0), new Matrix4f().scale(0.2F), 5);
		for (int i = 0; i < RINGS; i++) {
			s.rings[i] = model(ctx, "zenith_ring", s.at.add(0, 40, 0), new Matrix4f().scale(0.02F), 2);
		}
		ScreenFx.flash(level, s.at, 60, 0.55F, WHITE);
		ScreenFx.shake(level, s.at, 60, 1.4F, 14);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ORANGE, 1F), true, true, s.at.x, s.at.y + 0.2, s.at.z, 0, 12, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, 0x8A5A44, 3F), true, true, s.at.x, s.at.y + 0.4, s.at.z, 40, 3, 0.3, 3, 0.18);
		SpellFx.sound(level, s.at, "entity.generic.explode", 3F, 0.6F);
		SpellFx.sound(level, s.at, "item.firecharge.use", 3F, 0.5F);
	}

	/** Vers le point regardé, sans dépasser {@link #SPEED}, et jamais hors de la zone chargée. */
	private static void follow(SpellContext ctx, State s) {
		Vec3 way = aim(ctx).subtract(s.at).multiply(1, 0, 1);
		double len = way.length();
		if (len < 0.05) {
			return;
		}
		Vec3 next = SpellFx.ground(ctx.level(), s.at.add(way.scale(Math.min(SPEED, len) / len)), 4, 8);
		if (ctx.level().isLoaded(BlockPos.containing(next.add(way.scale(RADIUS / len))))) {
			s.at = new Vec3(next.x, s.at.y + Math.clamp(next.y - s.at.y, -0.6, 0.6), next.z); // elle suit le relief sans sauter
		}
	}

	/** {@code r} : rayon par rapport au modèle (1,5 bloc) ; {@code k} : hauteur, de 0 (encore en haut) à 1. */
	private static Matrix4f column(float r, float spin, float k) {
		float h = TALL * k;
		return new Matrix4f().translate(0, 3 * TALL - 1.5F * h - 1, 0).rotateY(spin).scale(r, h, r);
	}

	private static void draw(State s, int t) {
		int u = t - FALL;
		float open = Math.min(1, (u + 1) / 5F);
		float left = t < FADE ? 1 : Math.max(0.02F, 1 - (t - FADE) / 34F);
		float beat = t < FADE ? 1 + 0.10F * Math.max(0, 1 - u % BEAT / 6F) : left * left;
		for (int i = 0; i < LIGHT.length; i++) {
			if (s.light[i] == null) {
				continue;
			}
			if (left <= 0.03F) {
				s.light[i].close();
			} else {
				float thin = i == 0 ? 1 + 0.06F * (float) Math.sin(u * 0.7) : i == 1 ? 1 + 0.05F * (float) Math.sin(u * 1.1 + 2) : 1;
				s.light[i].shape(s.at.add(0, -0.5, 0), WIDE[i] * open * beat * thin, 3 * TALL, 0.3F * i, 2);
			}
		}
		put(s.sheath, s.at, column(2.15F * open * (t < FADE ? 1 + 0.03F * (float) Math.sin(u * 0.5) : left), -u * 0.035F, 1));
		put(s.veil, s.at, column(3.33F * open * left, u * 0.02F, 1));
		if (s.melt != null) {
			s.melt.moveTo(s.at.add(0, 0.12, 0));
			if (u % 5 == 0) {
				s.melt.pose(new Matrix4f().rotateY(u * 0.01F).scale(Math.max(0.05F, 3.9F * open * left)));
			}
		}
		for (int i = 0; i < RINGS; i++) {
			if (s.rings[i] == null) {
				continue;
			}
			float v = ((u * 1.6F + i * 48F / RINGS) % 48) / 48; // de haut en bas ; minuscule quand il remonte
			float size = (float) Math.sin(Math.PI * Math.min(1, v * 1.02)) * (1.7F + 1.3F * v) * left;
			s.rings[i].moveTo(s.at.add(0, 0.6 + 44 * (1 - v), 0));
			s.rings[i].pose(new Matrix4f().rotateY(u * 0.06F + i).scale(Math.max(0.02F, size), 1, Math.max(0.02F, size)));
		}
	}

	private static void put(FxModel m, Vec3 at, Matrix4f pose) {
		if (m != null) {
			m.moveTo(at).pose(pose);
		}
	}

	private static void glow(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		for (int i = 0; i < 5; i++) { // gouttes de sol fondu au bord
			double a = r.nextDouble() * Math.PI * 2;
			double d = 2.5 + 2.5 * r.nextDouble();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, i % 2 == 0 ? ORANGE : RED, 1.4F), true, true, s.at.x + Math.cos(a) * d, s.at.y + 0.3, s.at.z + Math.sin(a) * d, 0, Math.cos(a) * 0.5, 1, Math.sin(a) * 0.5, 0.35);
		}
		if (t % 3 == 0) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, 0x5B463F, 2.2F), true, true, s.at.x, s.at.y + 0.4, s.at.z, 5, 3, 0.2, 3, 0.06);
		}
		if (t % 10 == 0) {
			ScreenFx.shake(level, s.at, 28, 0.4F, 10);
			ScreenFx.vignette(level, s.at, 22, 0.35F, ORANGE, 12);
			SpellFx.sound(level, s.at, "block.beacon.ambient", 3F, 0.5F);
			SpellFx.sound(level, s.at, "block.fire.ambient", 2F, 0.5F);
		}
	}

	/** Toute la hauteur compte : un toit n'arrête rien. */
	private static void beat(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		AABB box = new AABB(s.at.x - RADIUS, s.at.y - 4, s.at.z - RADIUS, s.at.x + RADIUS, s.at.y + ABOVE, s.at.z + RADIUS);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, ctx::canAffect)) {
			double d = Math.hypot(e.getX() - s.at.x, e.getZ() - s.at.z);
			if (d > RADIUS) {
				continue;
			}
			SpellFx.again(e, s.struck);
			ctx.damage(e, DAMAGE * (float) (d <= CORE ? 1 : 1 - 0.5 * (d - CORE) / (RADIUS - CORE)));
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.FLARE, WHITE, 1.2F), true, true, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 6, 0.3, 0.5, 0.3, 0.05);
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, WHITE, 1F), true, true, s.at.x, s.at.y + 0.2, s.at.z, 0, RADIUS + 1, 0, 0, 1);
		SpellFx.sound(level, s.at, "entity.warden.sonic_boom", 1.1F, 0.6F);
	}

	private static void fade(SpellContext ctx, State s) {
		SpellFx.plant(ctx.caster(), false);
		s.planted = false;
		Combat.stagger(ctx.caster(), 30);
		s.music.finish(ctx.level());
		SpellFx.sound(ctx.level(), s.at, "block.fire.extinguish", 2F, 0.5F);
		for (int i = 0; i < 4; i++) {
			SpellFx.sound(ctx.level(), s.at, "block.glass.break", 1.2F, 0.5F + 0.15F * i);
		}
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, 0xB8A79C, 2.6F), true, true, s.at.x, s.at.y + 0.5, s.at.z, 30, 3, 0.4, 3, 0.05);
	}

	// ---------- Sol vitrifié ----------

	/** Une couche de verre sombre sous la colonne ; l'herbe, la neige et les feuilles basses brûlent. */
	private static void glaze(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		int t = ctx.activeTicks();
		if (t < FADE && t % 2 == 0) {
			double reach = Math.min(RADIUS - 0.4, 1 + (t - FALL) * 0.5);
			for (int dx = -5; dx <= 5; dx++) {
				for (int dz = -5; dz <= 5; dz++) {
					if (dx * dx + dz * dz > reach * reach) {
						continue;
					}
					BlockPos p = BlockPos.containing(s.at.x + dx, s.at.y + 5, s.at.z + dz);
					if (s.seen.add(BlockPos.asLong(p.getX(), 0, p.getZ()))) {
						s.glaze.add(p);
					}
				}
			}
		}
		for (int n = 0; n < COLUMNS_PER_TICK && !s.glaze.isEmpty() && s.glazed < GLASS_MAX; n++) {
			melt(ctx, s, s.glaze.poll());
		}
	}

	private static void melt(SpellContext ctx, State s, BlockPos top) {
		ServerLevel level = ctx.level();
		BlockPos.MutableBlockPos m = top.mutable();
		for (int down = 0; down < 12 && level.isLoaded(m); down++, m.move(0, -1, 0)) {
			BlockState state = level.getBlockState(m);
			if (state.isAir()) {
				continue;
			}
			if (!state.getFluidState().isEmpty()) {
				return;
			}
			if (state.getCollisionShape(level, m).isEmpty() || state.is(BlockTags.LEAVES) || state.is(Blocks.SNOW)) {
				if (s.glazed < GLASS_MAX && ctx.edits().set(m.immutable(), Blocks.AIR.defaultBlockState())) {
					s.glazed++;
				}
				continue;
			}
			if (state.isCollisionShapeFullBlock(level, m) && s.glazed < GLASS_MAX) {
				int k = Math.floorMod(m.getX() * 31 + m.getZ() * 17 + m.getX() * m.getZ(), 7);
				BlockState glass = (k < 4 ? Blocks.TINTED_GLASS : k < 6 ? Blocks.STAINED_GLASS.black() : Blocks.STAINED_GLASS.brown()).defaultBlockState();
				if (ctx.edits().set(m.immutable(), glass)) {
					s.glazed++;
				}
			}
			return;
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		if (s.planted) {
			SpellFx.plant(ctx.caster(), false);
		}
		if (ctx.activeTicks() < FADE) {
			s.music.stop(ctx.level());
		}
	}
}
