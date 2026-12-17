package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Faille (docs/DESIGN-SORTS.md §7.3, n° 10) — SEQUENCE. Inspiré de « Cleave ».
 *
 * <p><b>Tracé</b> (clic droit maintenu, 8 s max) : le lanceur est immobilisé, les entités autour très ralenties.
 * Clic gauche <b>enfoncé</b> = début d'une coupe, <b>relâché</b> = fin (tracé en glissant, demande de Tommy-Jean) ;
 * le clic-clic marche aussi (2e clic = fin). 3 coupes au plus. Les coupes posées et celle en cours de tracé
 * sont dessinées en rouge pendant tout le tracé.
 *
 * <p><b>Coupe</b> (relâchement du clic droit) : une ligne rouge part du corps du lanceur, file jusqu'au début de la
 * 1re coupe puis la parcourt en tranchant au passage, et ainsi de suite pour chaque coupe. Chaque coupe est un plan
 * vertical fin, de 6 blocs au-dessus du sol jusqu'à <b>50 blocs de profondeur</b> : entités traversées 14 dégâts
 * (×2,5), blocs détruits sans objets, et ce qui ne repose plus sur rien au-dessus de la coupe tombe.
 */
public class RiftSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(40, 40, 0, 300, 0, 0, 0, 0, 48);
	static final int MAX_TRACE_TICKS = 160;
	static final int MAX_LINES = 3;
	static final double SLOW_RADIUS = 24;
	/** Hauteur de la coupe au-dessus du sol. */
	static final int CUT_HEIGHT = 6;
	/** Profondeur de la coupe sous le sol (demande de Tommy-Jean). */
	static final int CUT_DEPTH = 50;
	static final float CUT_DAMAGE = 14;
	static final int MAX_FALLING = 200;
	static final int MAX_SHARDS = 16;
	/** Vitesse de la ligne entre deux coupes, et pendant qu'elle tranche (blocs par tick). */
	static final double TRAVEL_SPEED = 4.0;
	static final double SWEEP_SPEED = 1.2;
	/** En dessous, un relâché du clic gauche ne ferme pas la coupe (c'était un simple clic : clic-clic). */
	static final double MIN_DRAG = 1.5;

	public RiftSpell() {
		super(Arcanum.id("rift"));
	}

	@Override
	public CastMode mode() {
		return CastMode.SEQUENCE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		final List<Vec3[]> cuts = new ArrayList<>();
		final List<MagicCircle> marks = new ArrayList<>();
		/** Début de la coupe en cours de tracé (clic gauche enfoncé), sinon null. */
		Vec3 dragStart;
		// Coupe animée
		boolean sweeping;
		int cutIndex;
		boolean onCut;
		double progress;
		int baseY;
		Vec3 head;
		final Set<Long> columns = new HashSet<>();
		final List<Long> segmentColumns = new ArrayList<>();
		final Set<Integer> hit = new HashSet<>();
		int shards;
		int falling;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ctx.setState(new State());
		SpellFx.sound(ctx.level(), ctx.caster().position(), "block.beacon.power_select", 1.0F, 1.8F);
	}

	// ---------- Tracé ----------

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || !ctx.isHeld() || s.sweeping) {
			return;
		}
		Vec3 aim = aim(ctx);
		if (s.dragStart == null) {
			if (s.cuts.size() >= MAX_LINES) {
				return;
			}
			s.dragStart = aim;
			addMark(ctx, s, aim);
			SpellFx.sound(ctx.level(), ctx.caster().position(), "block.amethyst_block.hit", 1.0F, 1.4F + s.cuts.size() * 0.15F);
		} else {
			finishCut(ctx, s, aim); // clic-clic : le 2e clic ferme la coupe
		}
	}

	@Override
	public void onSecondaryRelease(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || !ctx.isHeld() || s.sweeping || s.dragStart == null) {
			return;
		}
		Vec3 aim = aim(ctx);
		if (aim.distanceTo(s.dragStart) >= MIN_DRAG) {
			finishCut(ctx, s, aim);
		}
	}

	private static Vec3 aim(SpellContext ctx) {
		return ctx.aimHit(STATS.range()).getLocation();
	}

	private static void addMark(SpellContext ctx, State s, Vec3 at) {
		MagicCircle mark = ctx.fx().groundCircle(at.add(0, 0.08, 0), 0.9F, ctx.color());
		if (mark != null) {
			s.marks.add(mark.setSpin(8F));
		}
	}

	private static void finishCut(SpellContext ctx, State s, Vec3 end) {
		s.cuts.add(new Vec3[] {s.dragStart, end});
		s.dragStart = null;
		addMark(ctx, s, end);
		ServerLevel level = ctx.level();
		SpellFx.sound(level, end, "entity.player.attack.sweep", 0.9F, 1.4F);
		ParticleShapes.burst(level, ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, ctx.color(), 1.2F), end.add(0, 0.5, 0), 10, 0.15);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		// Immobilisation du lanceur (pendant le tracé et la coupe) et ralentissement des autres pendant le tracé.
		caster.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 5, 9, false, false));
		if (s.sweeping) {
			tickSweep(ctx, s);
			return;
		}
		if (!ctx.isHeld()) {
			return;
		}
		if (ctx.heldTicks() % 10 == 1) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(SLOW_RADIUS),
					e -> ctx.canAffect(e))) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 15, 3, false, false));
			}
		}

		// Aperçu : coupes posées (trait rouge au sol + rideau rouge pâle), coupe en cours jusqu'au point visé.
		Vec3 aim = aim(ctx);
		for (Vec3[] cut : s.cuts) {
			previewCut(ctx, cut[0], cut[1], false);
		}
		if (s.dragStart != null) {
			previewCut(ctx, s.dragStart, aim, true);
		}
		level.sendParticles(SpellColors.dust(ctx.color(), 1.2F), aim.x, aim.y + 0.2, aim.z, 2, 0.05, 0.05, 0.05, 0);
		level.sendParticles(ParticleTypes.CRIT, aim.x, aim.y + 0.3, aim.z, 1, 0.05, 0.05, 0.05, 0);

		if (ctx.heldTicks() >= MAX_TRACE_TICKS) {
			startSweep(ctx, s, aim);
		}
	}

	/** Trait rouge au sol, et un rideau qui monte (coupe posée) ; plus dense et plus vif pour la coupe en cours. */
	private static void previewCut(SpellContext ctx, Vec3 a, Vec3 b, boolean live) {
		ServerLevel level = ctx.level();
		double len = a.distanceTo(b);
		double spacing = live ? 0.35 : 0.6;
		for (double t = 0; t <= len; t += spacing) {
			Vec3 p = len == 0 ? a : a.add(b.subtract(a).scale(t / len));
			level.sendParticles(SpellColors.dust(ctx.color(), live ? 1.4F : 1.0F), p.x, p.y + 0.15, p.z, 1, 0, 0, 0, 0);
		}
		if (ctx.activeTicks() % 3 == 0) {
			// Quelques braises qui montent du trait : on voit le plan de la future coupe.
			var random = level.getRandom();
			for (int i = 0; i < (live ? 6 : 3); i++) {
				Vec3 p = a.add(b.subtract(a).scale(random.nextDouble()));
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, ctx.color(), 0.7F), p.x, p.y + 0.3, p.z, 0,
					0, 1, 0, 0.12);
			}
		}
	}

	// ---------- Coupe ----------

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || s.sweeping) {
			return;
		}
		Vec3 aim = aim(ctx);
		startSweep(ctx, s, aim);
	}

	private void startSweep(SpellContext ctx, State s, Vec3 aim) {
		if (s.dragStart != null && aim.distanceTo(s.dragStart) >= MIN_DRAG) {
			finishCut(ctx, s, aim); // relâché les deux clics ensemble : la coupe en cours compte
		}
		s.dragStart = null;
		if (s.cuts.isEmpty() || !ctx.spendMana(STATS.manaMin())) {
			ctx.cancel();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		s.sweeping = true;
		s.head = chest(caster);
		ctx.keepAlive();
		for (MagicCircle mark : s.marks) {
			if (!mark.isRemoved()) {
				mark.flash().setSpin(30F);
			}
		}
		Vec3 at = caster.position();
		SpellFx.sound(level, at, "entity.warden.sonic_boom", 1.0F, 1.6F);
		SpellFx.sound(level, at, "item.trident.riptide_3", 1.2F, 1.3F);
		ScreenFx.flash(level, at, 24, 0.35F, ctx.color());
		ScreenFx.shake(level, at, 24, 0.8F, 6);
		ParticleShapes.burst(level, SpellColors.dust(ctx.color(), 2.0F), chest(caster), 40, 0.3);
	}

	private static Vec3 chest(ServerPlayer caster) {
		return caster.position().add(0, caster.getBbHeight() * 0.6, 0);
	}

	private void tickSweep(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (s.cutIndex >= s.cuts.size()) {
			for (MagicCircle mark : s.marks) {
				if (!mark.isRemoved()) {
					mark.close(10);
				}
			}
			SpellFx.sound(level, caster.position(), "block.glass.break", 1.0F, 0.5F);
			ctx.end();
			return;
		}
		Vec3[] cut = s.cuts.get(s.cutIndex);
		Vec3 a = cut[0];
		Vec3 b = cut[1];
		if (!s.onCut) {
			// La ligne file vers le début de la coupe.
			Vec3 to = a.subtract(s.head);
			if (to.length() <= TRAVEL_SPEED) {
				s.head = a;
				s.onCut = true;
				s.progress = 0;
				s.baseY = (int) Math.floor(Math.min(a.y, b.y)) - 1;
				s.segmentColumns.clear();
				beginCutFx(ctx, a, b, s.baseY);
			} else {
				s.head = s.head.add(to.normalize().scale(TRAVEL_SPEED));
			}
		} else {
			double len = a.distanceTo(b);
			double end = Math.min(len, s.progress + SWEEP_SPEED);
			for (double t = s.progress; t <= end + 1.0E-6; t += 0.5) {
				Vec3 p = len == 0 ? a : a.add(b.subtract(a).scale(t / len));
				cutColumn(ctx, s, p, a, b);
			}
			s.progress = end + 0.5;
			s.head = len == 0 ? a : a.add(b.subtract(a).scale(end / len));
			if (s.progress > len) {
				dropUnsupported(ctx, s);
				s.cutIndex++;
				s.onCut = false;
				SpellFx.sound(level, s.head, "entity.player.attack.sweep", 1.5F, 0.5F);
			}
		}
		drawTether(ctx, s);
	}

	/** La ligne rouge : du corps du lanceur jusqu'à la tête qui tranche, et la lame verticale à la tête. */
	private static void drawTether(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		Vec3 from = chest(ctx.caster());
		Vec3 head = s.head;
		ParticleShapes.line(level, SpellColors.dust(ctx.color(), 1.3F), from, head.add(0, 0.5, 0), 0.35);
		ParticleShapes.line(level, SpellColors.dust(0xFFD0D0, 0.6F), from, head.add(0, 0.5, 0), 1.2); // cœur clair
		if (s.onCut) {
			// Lame : un trait vertical qui va du haut de la coupe jusque sous le sol.
			Vec3 top = new Vec3(head.x, s.baseY + CUT_HEIGHT + 1, head.z);
			Vec3 bottom = new Vec3(head.x, s.baseY - 3, head.z);
			ParticleShapes.line(level, SpellColors.dust(ctx.color(), 2.0F), bottom, top, 0.3);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, ctx.color(), 1.8F), head.x, s.baseY + CUT_HEIGHT / 2.0,
				head.z, 4, 0.15, CUT_HEIGHT / 3.0, 0.15, 0);
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, head.x, s.baseY + 1.5, head.z, 2, 0.3, 1.0, 0.3, 0);
			level.sendParticles(ParticleTypes.CRIT, head.x, s.baseY + 1, head.z, 8, 0.2, 1.5, 0.2, 0.4);
			level.sendParticles(ParticleTypes.LAVA, head.x, s.baseY + 1, head.z, 1, 0.1, 0.1, 0.1, 0);
		} else {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1.2F), head.x, head.y + 0.5, head.z, 3,
				0.1, 0.1, 0.1, 0);
		}
	}

	/** Début d'une coupe : cercle vertical rouge dans le plan de la lame, son et secousse. */
	private static void beginCutFx(SpellContext ctx, Vec3 a, Vec3 b, int baseY) {
		ServerLevel level = ctx.level();
		Vec3 along = b.subtract(a);
		if (along.horizontalDistanceSqr() > 1.0E-4) {
			Vec3 normal = new Vec3(-along.z, 0, along.x);
			Vec3 mid = a.add(b).scale(0.5);
			float radius = (float) Math.max(CUT_HEIGHT, along.horizontalDistance() / 2.0);
			MagicCircle blade = ctx.fx().circle(new Vec3(mid.x, baseY + CUT_HEIGHT / 2.0, mid.z), normal, radius, ctx.color());
			if (blade != null) {
				blade.setSpin(20F).flash().close(16);
			}
		}
		SpellFx.sound(level, a, "entity.warden.sonic_boom", 0.8F, 1.9F);
		SpellFx.sound(level, a, "item.trident.throw", 1.2F, 0.6F);
		ScreenFx.shake(level, a, 28, 1.2F, 10);
		ScreenFx.flash(level, a, 16, 0.25F, ctx.color());
	}

	/** Tranche une colonne : de 50 blocs sous le sol à 6 au-dessus. Dégâts une fois par entité et par lancement. */
	private static void cutColumn(SpellContext ctx, State s, Vec3 p, Vec3 a, Vec3 b) {
		ServerLevel level = ctx.level();
		BlockPos surface = BlockPos.containing(p.x, s.baseY, p.z);
		long key = BlockPos.asLong(surface.getX(), 0, surface.getZ());
		if (s.columns.add(key)) {
			s.segmentColumns.add(surface.asLong());
			if (level.isLoaded(surface)) {
				Vec3 side = new Vec3(-(b.z - a.z), 0, b.x - a.x);
				side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
				for (int y = s.baseY + CUT_HEIGHT - 1; y > s.baseY - CUT_DEPTH; y--) {
					BlockPos pos = new BlockPos(surface.getX(), y, surface.getZ());
					BlockState state = level.getBlockState(pos);
					if (state.isAir()) {
						continue;
					}
					if (ctx.edits().destroy(pos) && s.shards < MAX_SHARDS && y >= s.baseY - 2 && level.getRandom().nextInt(3) == 0) {
						// Éclat de la coupe, projeté de part et d'autre de la lame.
						Vec3 out = side.scale(level.getRandom().nextBoolean() ? 0.3 : -0.3);
						ctx.fx().debrisThrown(state, Vec3.atCenterOf(pos), out.add(0, 0.4, 0), 30, 0.5F);
						s.shards++;
					}
				}
				// Lueur rouge qui descend dans la fente.
				level.sendParticles(SpellColors.dust(ctx.color(), 1.6F), p.x, s.baseY - CUT_DEPTH / 2.0, p.z, 6, 0.05, CUT_DEPTH / 4.0, 0.05, 0);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, s.baseY + 1.2, p.z, 1, 0.1, 0.2, 0.1, 0.02);
			}
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(p.x - 0.7, s.baseY - CUT_DEPTH, p.z - 0.7, p.x + 0.7, s.baseY + CUT_HEIGHT, p.z + 0.7),
				e -> ctx.canAffect(e) && !s.hit.contains(e.getId()))) {
			s.hit.add(e.getId());
			ctx.damage(e, CUT_DAMAGE);
			level.sendParticles(SpellColors.dust(0x8A0010, 2.0F), e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 20, 0.3, 0.4, 0.3, 0);
			SpellFx.sound(level, e.position(), "entity.player.attack.crit", 1.0F, 0.8F);
		}
	}

	/** Ce qui ne repose plus sur rien au-dessus de la coupe qui vient d'être faite tombe dans la fente. */
	private static void dropUnsupported(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		int topY = s.baseY + CUT_HEIGHT;
		for (long packed : s.segmentColumns) {
			BlockPos cut = BlockPos.of(packed);
			for (int y = topY; y < topY + 24 && s.falling < MAX_FALLING; y++) {
				BlockPos pos = new BlockPos(cut.getX(), y, cut.getZ());
				if (!level.isLoaded(pos) || level.getBlockState(pos).isAir()) {
					continue;
				}
				if (level.getBlockState(pos.below()).isAir() && ctx.edits().fall(pos)) {
					s.falling++;
				}
			}
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		ctx.caster().removeEffect(MobEffects.SLOWNESS);
	}
}
