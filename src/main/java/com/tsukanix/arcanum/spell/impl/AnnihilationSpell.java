package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Annihilation (n° 21) — CHARGE. Idée de Tommy-Jean.
 * Maintenir : une sphère violette grossit au bout du bâton, de plus en plus instable. Relâcher : elle part en ligne
 * droite sur 100 blocs et efface tout ce qu'elle traverse (blocs et créatures), sans s'arrêter.
 * La sphère est simulée par le sort (keepAlive + onTick), sans entité.
 *
 * <p>Vague 7 (demande de Tsukanix) : la charge commence par <b>une sphère rouge et une sphère bleue</b> qui tournent l'une
 * autour de l'autre, de plus en plus vite en se rapprochant, et virent au mauve juste avant le contact. À
 * {@link #FUSE_AT} de la charge, elles <b>fusionnent</b> (éclat des deux couleurs, flash) en la sphère mauve, qui grossit
 * jusqu'au tir. Relâché avant la fusion : les deux sphères se rejoignent en {@link #RUSH_TICKS} ticks, puis le sort part.
 */
public class AnnihilationSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(30, 80, 60, 10, 400, 100);
	static final double SPEED = 2.5;
	static final double MIN_RADIUS = 1.5;
	static final double MAX_RADIUS = 7.0;
	static final float MIN_DAMAGE = 50F;
	static final float MAX_DAMAGE = 200F;
	/** Débris visuels aspirés dans la sphère, au plus, par tick. */
	static final int DEBRIS_PER_TICK = 8;
	/** Taille de la sphère pendant la charge, par rapport à sa taille au lancement. */
	static final double CHARGE_SCALE = 0.5;
	/** Vague 7 : part de la charge où la sphère rouge et la sphère bleue fusionnent en mauve. */
	static final float FUSE_AT = 0.6F;
	static final int RED = 0xFF2A1F;
	static final int BLUE = 0x1F6BFF;
	static final int RED_CORE = 0xFFC8BE;
	static final int BLUE_CORE = 0xBED6FF;
	/** Écart au centre de chaque sphère au début de la charge ; rayon de chacune, au début et juste avant la fusion. */
	static final double TWIN_SPREAD = 2.4;
	static final double TWIN_MIN_RADIUS = 0.3;
	static final double TWIN_MAX_RADIUS = 0.9;
	/** Rayon de la sphère mauve à sa naissance (elle grossit ensuite jusqu'à MAX_RADIUS × CHARGE_SCALE). */
	static final double FUSED_RADIUS = 1.4;
	/** Relâché avant la fusion : les deux sphères se rejoignent pendant ce nombre de ticks, puis le sort part. */
	static final int RUSH_TICKS = 6;
	/**
	 * Vague 9 : la charge se forme devant, mais au-dessus de la ligne de visée : à {@link #CHARGE_DISTANCE} blocs plus son
	 * rayon, et levée pour que son point le plus bas (sphère ou orbite des deux sphères) reste {@link #AIM_CLEARANCE} au-dessus.
	 */
	static final double CHARGE_DISTANCE = 4.0;
	static final double AIM_CLEARANCE = 0.8;
	/** La musique s'entend jusqu'à cette distance du lanceur (la sphère file sur 100 blocs). */
	static final double MUSIC_RADIUS = 96;

	public AnnihilationSpell() {
		super(Arcanum.id("annihilation"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Sphere {
		final AnnihilationVisuals visuals = new AnnihilationVisuals();
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.ANNIHILATION_RISE, SpellMusic.ANNIHILATION_SHOCK);
		MagicCircle front;
		Vec3 pos;
		Vec3 dir;
		double radius;
		float damage;
		double travelled;
		final Set<UUID> hit = new HashSet<>();
		/** Charge : les deux sphères ont fusionné. */
		boolean fused;
		/** Charge : angle de l'orbite, écart de chaque sphère au centre, avancée vers la fusion (0 à 1). */
		double angle;
		double spread = TWIN_SPREAD;
		double progress;
		/** Relâché avant la fusion : ticks restants avant le contact, écart et avancée au moment du relâchement. */
		int rushLeft;
		double rushSpread;
		double rushProgress;
	}

	/** Centre de la charge (vague 9) : devant, levé pour que rien de ce qui a ce rayon ne passe sous {@link #AIM_CLEARANCE}. */
	private static Vec3 chargeCenter(ServerPlayer caster, double reach) {
		Vec3 look = caster.getLookAngle().normalize();
		return caster.getEyePosition().add(look.scale(CHARGE_DISTANCE + reach)).add(SpellFx.up(caster).scale(reach + AIM_CLEARANCE));
	}

	private static double twinRadius(double progress) {
		return TWIN_MIN_RADIUS + (TWIN_MAX_RADIUS - TWIN_MIN_RADIUS) * progress;
	}

	static double radiusFor(float charge) {
		return SpellFx.lerp(charge, MIN_RADIUS, MAX_RADIUS);
	}

	@Override
	public void onPress(SpellContext ctx) {
		Sphere s = new Sphere();
		ctx.setState(s);
		s.music.start(ctx.level(), ctx.caster(), MUSIC_RADIUS);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		Sphere s = ctx.state();
		if (s != null && reason != EndReason.RELEASED) {
			s.music.stop(ctx.level()); // annulé ou lanceur mort ; sinon la retombée s'éteint d'elle-même
		}
	}

	@Override
	public void onTick(SpellContext ctx) {
		Sphere s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		if (ctx.isHeld()) {
			tickCharge(ctx, s);
		} else if (s.rushLeft > 0) {
			tickRush(ctx, s);
		} else if (s.dir != null) {
			tickFlight(ctx, s);
		}
	}

	/**
	 * Charge. Vague 7 : d'abord une sphère rouge et une sphère bleue qui tournent l'une autour de l'autre en se rapprochant ;
	 * à {@link #FUSE_AT} elles fusionnent, et la sphère mauve grossit devant le lanceur (coquille qui tourne, matière
	 * aspirée, éclairs d'instabilité).
	 */
	private void tickCharge(SpellContext ctx, Sphere s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		float k = ctx.charge();
		Vec3 look = caster.getLookAngle().normalize();
		double r;
		Vec3 at;
		if (!s.fused && k < FUSE_AT) {
			// Les deux sphères : l'écart fond, l'orbite accélère. Le centre est là où la sphère mauve va naître.
			r = FUSED_RADIUS;
			s.progress = k / FUSE_AT;
			s.spread = TWIN_SPREAD * Math.pow(1 - s.progress, 1.3);
			s.angle += 0.18 + s.progress * 0.5;
			at = chargeCenter(caster, Math.max(r, s.spread + twinRadius(s.progress)));
			drawTwins(ctx, at, look, s);
		} else {
			if (!s.fused) {
				s.fused = true;
				fusion(ctx, chargeCenter(caster, FUSED_RADIUS), look);
			}
			// De 1,4 à 3,5 blocs : la croissance se voit nettement. Le centre recule et monte : la visée reste libre.
			float q = (k - FUSE_AT) / (1F - FUSE_AT);
			r = SpellFx.lerp(q, FUSED_RADIUS, MAX_RADIUS * CHARGE_SCALE);
			at = chargeCenter(caster, r);
			drawSphere(ctx, at, r, ctx.heldTicks(), 1.0F + k * 2.0F, s.visuals.fused(ctx, at, r, false));
			// Cœur blanc qui grossit avec la charge, anneau équatorial qui tourne (bien lisible de face).
			level.sendParticles(SpellColors.dust(0xF2E6FF, 1.0F + k * 2.5F), at.x, at.y, at.z, 2 + (int) (k * 6), r * 0.2, r * 0.2, r * 0.2, 0.0);
			ParticleShapes.circle(level, SpellColors.dust(0x5A0FA0, 1.2F + k), at, look, r * 1.25, 16 + (int) (k * 24), ctx.heldTicks() * 0.3);
		}
		// Matière aspirée vers la sphère, de plus en plus loin avec la charge.
		var random = level.getRandom();
		int inflow = 4 + (int) (k * 12);
		for (int i = 0; i < inflow; i++) {
			Vec3 from = at.add((random.nextDouble() - 0.5) * 6, (random.nextDouble() - 0.5) * 6, (random.nextDouble() - 0.5) * 6);
			ParticleShapes.moving(level, SoftParticles.REVERSE_PORTAL, from, at.subtract(from), 0.25);
		}
		if (s.front == null || s.front.isRemoved()) {
			s.front = ctx.fx().circle("annihilation", at.add(look.scale(-r - 0.3)), look, (float) (r + 0.4), ctx.color());
		} else if (ctx.heldTicks() % 3 == 0) {
			s.front.moveTo(at.add(look.scale(-r - 0.3))).setRadius((float) (r + 0.4)).setCharge(k);
		}
		if (ctx.heldTicks() % 10 == 0) {
			SpellFx.sound(level, at, "block.beacon.ambient", 1.0F, 0.5F + k);
		}
		if (ctx.heldTicks() == STATS.chargeTicks()) {
			SpellFx.sound(level, at, "block.end_portal.spawn", 0.8F, 1.6F); // charge pleine
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Sphere s = ctx.state();
		ServerPlayer caster = ctx.caster();
		float k = ctx.charge();
		s.radius = radiusFor(k);
		// Vague 10 (demande de Tsukanix) : la charge garde son animation au-dessus de la visée, mais l'attaque reprend
		// l'alignement d'avant la vague 9 : elle part devant les yeux, dans la direction du regard.
		s.dir = caster.getLookAngle().normalize();
		s.damage = SpellFx.lerp(k, MIN_DAMAGE, MAX_DAMAGE);
		ctx.keepAlive();
		if (!s.fused) {
			// Relâché avant la fusion : les deux sphères se rejoignent d'abord (tickRush), puis le sort part.
			s.pos = caster.getEyePosition().add(s.dir.scale(2.2 + FUSED_RADIUS));
			s.rushLeft = RUSH_TICKS;
			s.rushSpread = s.spread;
			s.rushProgress = s.progress;
			return;
		}
		s.pos = caster.getEyePosition().add(s.dir.scale(2.2 + s.radius * CHARGE_SCALE));
		launch(ctx, s);
	}

	/** Relâché avant la fusion : les deux sphères se précipitent l'une sur l'autre, fusionnent, et le sort part aussitôt. */
	private void tickRush(SpellContext ctx, Sphere s) {
		s.rushLeft--;
		double t = 1.0 - (double) s.rushLeft / RUSH_TICKS;
		s.progress = s.rushProgress + (1 - s.rushProgress) * t;
		s.spread = s.rushSpread * (1 - t);
		s.angle += 0.8;
		drawTwins(ctx, s.pos, s.dir, s);
		if (s.rushLeft == 0) {
			s.fused = true;
			fusion(ctx, s.pos, s.dir);
			launch(ctx, s);
		}
	}

	/** Les deux sphères de la charge, de part et d'autre du centre dans le plan face au regard, avec leurs traînées. */
	private static void drawTwins(SpellContext ctx, Vec3 at, Vec3 look, Sphere s) {
		ServerLevel level = ctx.level();
		Vec3 u = look.cross(new Vec3(0, 1, 0));
		u = u.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : u.normalize();
		Vec3 v = look.cross(u).normalize();
		double p = s.progress;
		double rs = TWIN_MIN_RADIUS + (TWIN_MAX_RADIUS - TWIN_MIN_RADIUS) * p;
		// Juste avant le contact, le rouge et le bleu virent déjà au mauve.
		float blend = (float) Math.max(0, (p - 0.7) / 0.3);
		int red = mix(RED, ctx.color(), blend);
		int blue = mix(BLUE, ctx.color(), blend);
		float dust = (float) (0.9 + p * 0.9);
		for (int j = 5; j >= 0; j--) {
			double a = s.angle - j * 0.22;
			Vec3 off = u.scale(Math.cos(a) * s.spread).add(v.scale(Math.sin(a) * s.spread));
			Vec3 pr = at.add(off);
			Vec3 pb = at.subtract(off);
			if (j == 0) {
				if (!s.visuals.twins(ctx, pr, pb, at, rs, s.angle, blend)) {
					ball(level, pr, rs, red, RED_CORE, dust, s.angle);
					ball(level, pb, rs, blue, BLUE_CORE, dust, -s.angle);
				}
			} else {
				// Traînées : la course de chaque sphère reste dessinée un instant.
				float sc = dust * (1F - j * 0.14F);
				level.sendParticles(SpellColors.dust(red, sc), pr.x, pr.y, pr.z, 1, 0, 0, 0, 0);
				level.sendParticles(SpellColors.dust(blue, sc), pb.x, pb.y, pb.z, 1, 0, 0, 0, 0);
			}
		}
		// Près du contact, des étincelles sautent de l'une à l'autre.
		if (s.spread < 1.3 && s.spread > 0.05) {
			Vec3 off = u.scale(Math.cos(s.angle) * s.spread).add(v.scale(Math.sin(s.angle) * s.spread));
			ParticleShapes.line(level, SoftParticles.ELECTRIC_SPARK, at.add(off), at.subtract(off), 0.35);
		}
	}

	/** Petite sphère pleine : coquille qui tourne et cœur clair. Au plus ~45 particules. */
	private static void ball(ServerLevel level, Vec3 at, double r, int color, int core, float dust, double spin) {
		int n = (int) Math.min(44, 16 + r * 30);
		for (int i = 0; i < n; i++) {
			double y = 1 - 2.0 * (i + 0.5) / n;
			double ring = Math.sqrt(1 - y * y);
			double a = i * Math.PI * (3 - Math.sqrt(5)) + spin;
			level.sendParticles(SpellColors.dust(color, dust), at.x + Math.cos(a) * ring * r, at.y + y * r, at.z + Math.sin(a) * ring * r,
				1, 0, 0, 0, 0);
		}
		level.sendParticles(SpellColors.dust(core, dust + 0.6F), at.x, at.y, at.z, 2, r * 0.25, r * 0.25, r * 0.25, 0.0);
	}

	/** Le contact : les deux couleurs éclatent en anneaux et le mauve naît dans un flash. */
	private static void fusion(SpellContext ctx, Vec3 at, Vec3 look) {
		ServerLevel level = ctx.level();
		int purple = ctx.color();
		ParticleShapes.burst(level, SpellColors.dust(purple, 2.2F), at, 50, 0.35);
		ParticleShapes.burst(level, SoftParticles.END_ROD, at, 24, 0.25);
		ParticleShapes.circle(level, SpellColors.dust(RED, 1.8F), at, look, 1.8, 24, 0);
		ParticleShapes.circle(level, SpellColors.dust(BLUE, 1.8F), at, look, 2.4, 28, 0.5);
		ParticleShapes.circle(level, SpellColors.dust(purple, 2.4F), at, look, 3.2, 36, 0.2);
		ScreenFx.flash(level, at, 16, 0.3F, purple);
		SpellFx.sound(level, at, "block.respawn_anchor.charge", 1.2F, 0.7F);
		SpellFx.sound(level, at, "block.beacon.activate", 1.0F, 1.4F);
	}

	/** Mélange de deux couleurs RGB ({@code t} = 0 : a, 1 : b). */
	static int mix(int a, int b, float t) {
		int r = (int) (((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
		int g = (int) (((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
		int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
		return (r << 16) | (g << 8) | bl;
	}

	/** Le tir : le cercle s'éteint dans un éclair, la sphère mauve part avec un grondement. */
	private static void launch(SpellContext ctx, Sphere s) {
		s.visuals.fused(ctx, s.pos, s.radius * CHARGE_SCALE, true);
		if (s.front != null && !s.front.isRemoved()) {
			s.front.flash().close(6);
		}
		ServerLevel level = ctx.level();
		s.music.finish(level); // le choc tombe sur le tir
		ParticleShapes.burst(level, SoftParticles.END_ROD, s.pos, 40, 0.4);
		SpellStage.far(level, SpellColors.dust(ctx.color(), 2.5F), s.pos, 60, s.radius * 0.5, 0.2);
		SpellFx.sound(level, s.pos, "entity.warden.sonic_boom", 1.5F, 0.6F);
		SpellFx.sound(level, s.pos, "entity.wither.shoot", 1.0F, 0.5F);
	}

	private void tickFlight(SpellContext ctx, Sphere s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 next = s.pos.add(s.dir.scale(SPEED));
		if (!level.isLoaded(BlockPos.containing(next)) || s.travelled >= STATS.range()) {
			collapse(ctx, s);
			return;
		}

		// Tout ce que la sphère touche est effacé : créatures (une fois chacune) puis blocs.
		double r = s.radius + 0.5;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.pos, next).inflate(r),
				e -> ctx.canAffect(e) && !s.hit.contains(e.getUUID()))) {
			if (distanceToSegment(e.getBoundingBox().getCenter(), s.pos, next) > r + e.getBbWidth() * 0.5) {
				continue;
			}
			s.hit.add(e.getUUID());
			Vec3 off = e.getBoundingBox().getCenter().subtract(s.pos);
			ctx.blast(e, s.damage, s.damage / MAX_DAMAGE, off.subtract(s.dir.scale(off.dot(s.dir))).length(), r + e.getBbWidth() * 0.5);
			SpellFx.push(e, s.dir.scale(1.2).add(0, 0.4, 0));
			ParticleShapes.burst(level, SpellColors.dust(ctx.color(), 1.5F), e.getBoundingBox().getCenter(), 30, 0.3);
		}
		int debris = 0;
		int rr = (int) Math.ceil(s.radius);
		BlockPos c = BlockPos.containing(next);
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-rr, -rr, -rr), c.offset(rr, rr, rr))) {
			if (Vec3.atCenterOf(pos).distanceToSqr(next) > s.radius * s.radius || !level.isLoaded(pos)) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			if (state.isAir()) {
				continue;
			}
			if (ctx.edits().destroyQuiet(p) && debris < DEBRIS_PER_TICK && state.getFluidState().isEmpty()) {
				// Le bloc est déchiqueté : sa copie est aspirée au centre et disparaît.
				if (ctx.fx().debrisTo(state, Vec3.atCenterOf(p), next.add(s.dir.scale(SPEED * 4)), 8, 0.6F) != null) {
					debris++;
				}
			}
		}

		drawSphere(ctx, next, s.radius, (int) (s.travelled * 4), 2.5F, s.visuals.fused(ctx, next, s.radius, true));
		// Bord tranchant : un cercle perpendiculaire à la course, au rayon exact de ce qui est effacé.
		ParticleShapes.circle(level, SpellColors.dust(0x5A0FA0, 2.5F), next, s.dir, s.radius, (int) Math.min(48, 12 + s.radius * 5),
			s.travelled * 0.4);
		ParticleShapes.circle(level, SoftParticles.REVERSE_PORTAL, next.subtract(s.dir.scale(s.radius * 0.5)), s.dir, s.radius * 1.15,
			(int) Math.min(30, 8 + s.radius * 3), -s.travelled * 0.4);
		// Sillage : un tunnel de poussière violette et d'étincelles.
		ParticleShapes.line(level, SpellColors.dust(ctx.color(), 2.0F), s.pos, next, 0.5);
		level.sendParticles(SoftParticles.PORTAL, s.pos.x, s.pos.y, s.pos.z, 30, s.radius * 0.6, s.radius * 0.6, s.radius * 0.6, 0.6);
		SpellStage.far(level, SpellColors.dust(ctx.color(), 3.0F), s.pos, 12, s.radius * 0.5, 0.0);
		level.sendParticles(SoftParticles.SQUID_INK, s.pos.x, s.pos.y, s.pos.z, 4, s.radius * 0.3, s.radius * 0.3, s.radius * 0.3, 0.02);
		if ((int) (s.travelled / SPEED) % 5 == 0) {
			SpellFx.sound(level, next, "entity.wither.ambient", 0.8F, 1.6F);
		}
		s.pos = next;
		s.travelled += SPEED;
	}

	/** Coquille violette qui tourne, cœur blanc, accents violet foncé. Au plus ~150 particules. */
	private static void drawSphere(SpellContext ctx, Vec3 at, double r, int phase, float dustScale, boolean hd) {
		ServerLevel level = ctx.level();
		// Avec le plasma HD, seules quelques particules en volume restent nécessaires.
		int shell = hd ? 12 : (int) Math.min(130, 30 + r * 18);
		double spin = phase * 0.25;
		for (int i = 0; i < shell; i++) {
			// Spirale de Fibonacci qui tourne autour de l'axe vertical.
			double y = 1 - 2.0 * (i + 0.5) / shell;
			double ring = Math.sqrt(1 - y * y);
			double a = i * Math.PI * (3 - Math.sqrt(5)) + spin;
			Vec3 p = at.add(Math.cos(a) * ring * r, y * r, Math.sin(a) * ring * r);
			level.sendParticles(SpellColors.dust(i % 3 == 0 ? 0x5A0FA0 : ctx.color(), dustScale), p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(SoftParticles.END_ROD, at.x, at.y, at.z, 3, r * 0.25, r * 0.25, r * 0.25, 0.0);
		level.sendParticles(SoftParticles.WITCH, at.x, at.y, at.z, 6, r * 0.5, r * 0.5, r * 0.5, 0.0);
		if (phase % 4 == 0) {
			level.sendParticles(SoftParticles.ELECTRIC_SPARK, at.x, at.y, at.z, 6, r * 0.7, r * 0.7, r * 0.7, 0.3);
		}
	}

	/** Fin de course : la sphère s'effondre sur elle-même dans un éclair violet et une onde. */
	private static void collapse(SpellContext ctx, Sphere s) {
		ServerLevel level = ctx.level();
		ParticleShapes.burst(level, SpellColors.dust(ctx.color(), 2.0F), s.pos, 80, 0.5);
		ParticleShapes.burst(level, SoftParticles.REVERSE_PORTAL, s.pos, 60, 0.6);
		ParticleShapes.shockwave(level, SoftParticles.PORTAL, s.pos, 0.5, 60, 1.0);
		SpellStage.shockwave(ctx, "annihilation", s.pos, (float) (s.radius * 3), SpellColors.dust(ctx.color(), 2.5F));
		SpellFx.sound(level, s.pos, "entity.generic.explode", 1.0F, 0.5F);
		SpellFx.sound(level, s.pos, "block.respawn_anchor.deplete", 1.0F, 0.6F);
		ctx.end();
	}

	static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double len = ab.lengthSqr();
		double t = len < 1.0E-9 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len));
		return p.distanceTo(a.add(ab.scale(t)));
	}
}
