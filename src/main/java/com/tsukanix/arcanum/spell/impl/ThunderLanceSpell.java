package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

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
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lance-tonnerre (docs/DESIGN-SORTS.md §7.3, n° 13) — CHARGE. Inspiré de « Zeus's Spear ».
 * Maintenir : une lance d'éclair se forme au-dessus du lanceur. Relâcher : elle part comme un trident (vitesse 2,5)
 * et se plante dans le premier bloc ou la première créature. Puis 3 → 7 éclairs tombent à intervalles réguliers
 * le long de la ligne lanceur → lance, en commençant par la lance.
 *
 * <p>Les éclairs sont de vrais {@link LightningBolt} vanilla, mais en « visuel seulement » : leurs dégâts et leur feu
 * sont faits par le sort ({@code ctx.damage}, {@code ctx.edits()}), pour que le lanceur ne soit jamais touché et que
 * la protection du terrain et le PvP soient respectés.
 *
 * <p>Vague 10 (demande de Tsukanix) : au lancement, le lanceur <b>s'élève de {@link #LIFT} blocs</b> et reste en l'air,
 * immobile, pendant la charge (il vise de haut). Une fois la lance partie, il <b>redescend</b> en chute lente, sans
 * dégâts de chute. Annulé en l'air (relâché trop tôt, objet changé), il redescend de la même façon.
 */
public class ThunderLanceSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(20, 40, 40, 20, 160, 64);
	static final double SPEED = 2.5;
	static final double GRAVITY = 0.03;
	static final int MAX_FLIGHT_TICKS = 40;
	static final int MIN_BOLTS = 3;
	static final int MAX_BOLTS = 7;
	/** Ticks entre deux éclairs. */
	static final int BOLT_INTERVAL = 5;
	/** Dégâts de la lance qui se plante dans une créature (choix de l'équipe J : le design n'en donne pas). */
	static final float LANCE_DAMAGE = 6F;
	/** Dégâts de chaque éclair, rayon 2,5 (choix de l'équipe J : 5 de base, ×2,5 = proche d'un éclair vanilla renforcé). */
	static final float BOLT_DAMAGE = 5F;
	static final double BOLT_RADIUS = 2.5;
	/** Zone d'éclairs là où la lance se plante (demande de Tsukanix) : 5 × 5 éclairs, un rang par tick. */
	static final int GRID = 5;
	static final double GRID_STEP = 2.0;
	static final double LANCE_LENGTH = 3.2;
	/** Vague 10 : hauteur de la montée au lancement, vitesse de montée maximale (blocs par tick), durée de la chute lente. */
	static final double LIFT = 20.0;
	static final double LIFT_SPEED = 1.0;
	static final int DESCENT_TICKS = 200;

	public ThunderLanceSpell() {
		super(Arcanum.id("thunder_lance"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		MagicCircle halo;
		Vec3 pos;
		Vec3 vel;
		Vec3 origin;
		int age;
		boolean stuck;
		int bolts;
		int boltsDone;
		int strikeTimer;
		int gridRow;
		float charge;
		final Set<UUID> struck = new HashSet<>();
		/** Vague 10 : hauteur visée, vol prêté au lanceur (et ses réglages d'avant), chute lente en cours. */
		double liftY;
		boolean flightGranted;
		boolean prevMayfly;
		boolean prevFlying;
		float prevFlySpeed;
		boolean descending;
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ServerPlayer caster = ctx.caster();
		s.liftY = caster.getY() + LIFT;
		Abilities ab = caster.getAbilities();
		s.prevMayfly = ab.mayfly;
		s.prevFlying = ab.flying;
		s.prevFlySpeed = ab.getFlyingSpeed();
		s.flightGranted = true;
		ctx.setState(s);
		ServerLevel level = ctx.level();
		Vec3 feet = caster.position();
		level.sendParticles(SoftParticles.ELECTRIC_SPARK, feet.x, feet.y + 0.2, feet.z, 40, 0.8, 0.1, 0.8, 0.5);
		level.sendParticles(SoftParticles.CLOUD, feet.x, feet.y + 0.2, feet.z, 20, 0.6, 0.1, 0.6, 0.15);
		SpellFx.sound(level, feet, "item.trident.riptide_3", 1.0F, 1.2F);
	}

	/**
	 * Vague 10 : le lanceur monte jusqu'à {@code liftY}, puis y reste. Il reçoit le vol à vitesse nulle (il ne dérive pas et
	 * ne tombe pas) ; la montée part en paquets de vitesse, comme pour le Colosse spectral.
	 */
	private static void lift(ServerPlayer caster, State s) {
		Abilities ab = caster.getAbilities();
		if (!ab.mayfly || !ab.flying || ab.getFlyingSpeed() != 0F) {
			ab.mayfly = true;
			ab.flying = true;
			ab.setFlyingSpeed(0F);
			caster.onUpdateAbilities();
		}
		double y = caster.getY();
		if (y < s.liftY - 0.05) {
			caster.setDeltaMovement(0, Math.min(LIFT_SPEED, (s.liftY - y) * 0.3 + 0.1), 0);
			caster.connection.send(new ClientboundSetEntityMotionPacket(caster));
			if (caster.tickCount % 2 == 0) {
				caster.level().sendParticles(SoftParticles.ELECTRIC_SPARK, caster.getX(), y, caster.getZ(), 4, 0.3, 0.1, 0.3, 0.05);
			}
		}
		caster.resetFallDistance();
	}

	/** Vague 10 : rend le vol tel qu'il était et laisse redescendre en chute lente (aucun dégât de chute). */
	private static void descend(ServerPlayer caster, State s) {
		if (!s.flightGranted) {
			return;
		}
		s.flightGranted = false;
		Abilities ab = caster.getAbilities();
		ab.mayfly = s.prevMayfly;
		ab.flying = s.prevFlying && s.prevMayfly;
		ab.setFlyingSpeed(s.prevFlySpeed);
		caster.onUpdateAbilities();
		caster.resetFallDistance();
		if (!caster.onGround()) {
			caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, DESCENT_TICKS, 0, false, false, true), caster);
			s.descending = true;
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s != null) {
			descend(ctx.caster(), s);
		}
	}

	/** Lance au-dessus de la tête, pointée dans la direction du regard. */
	private static Vec3 lanceCenter(ServerPlayer caster) {
		return caster.getEyePosition().add(0, 1.3, 0).add(caster.getLookAngle().scale(0.3));
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		if (s.descending && ctx.caster().onGround()) {
			s.descending = false; // posé : la chute lente n'a plus lieu d'être
			ctx.caster().removeEffect(MobEffects.SLOW_FALLING);
		}
		if (ctx.isHeld()) {
			lift(ctx.caster(), s);
			tickCharge(ctx, s);
		} else if (!s.stuck) {
			tickFlight(ctx, s);
		} else {
			tickStrikes(ctx, s);
		}
	}

	private void tickCharge(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		float k = ctx.charge();
		Vec3 c = lanceCenter(caster);
		Vec3 dir = caster.getLookAngle().normalize();
		double len = LANCE_LENGTH * (0.35 + 0.65 * k);
		drawLance(ctx, c.subtract(dir.scale(len / 2)), c.add(dir.scale(len / 2)), k);
		// Halo qui tourne au-dessus de la tête.
		if (s.halo == null || s.halo.isRemoved()) {
			s.halo = ctx.fx().circle("thunder_lance", c.add(0, 0.6, 0), new Vec3(0, 1, 0), 0.8F, ctx.color());
		} else if (ctx.heldTicks() % 2 == 0) {
			s.halo.moveTo(c.add(0, 0.6, 0)).setRadius(0.8F + 0.9F * k).setSpin(6F + 20F * k).setCharge(k);
		}
		// Arcs électriques qui sautent vers la lance.
		var random = level.getRandom();
		for (int i = 0; i < 2 + (int) (k * 4); i++) {
			Vec3 from = c.add((random.nextDouble() - 0.5) * 3, (random.nextDouble() - 0.5) * 2, (random.nextDouble() - 0.5) * 3);
			ParticleShapes.moving(level, SoftParticles.ELECTRIC_SPARK, from, c.subtract(from), 0.35);
		}
		if (ctx.heldTicks() % 8 == 0) {
			SpellFx.sound(level, c, "block.beacon.ambient", 0.6F, 1.2F + k);
		}
		if (ctx.heldTicks() == STATS.minChargeTicks()) {
			SpellFx.sound(level, c, "item.trident.return", 0.8F, 1.2F); // assez chargée pour partir
		}
		if (ctx.heldTicks() == STATS.chargeTicks()) {
			SpellFx.sound(level, c, "item.trident.thunder", 0.6F, 1.6F); // charge pleine
		}
	}

	/** La lance : fil lumineux jaune pâle, étincelles, pointe blanche. */
	private static void drawLance(SpellContext ctx, Vec3 tail, Vec3 tip, float k) {
		ServerLevel level = ctx.level();
		ParticleShapes.line(level, SpellColors.dust(ctx.color(), 1.0F + k * 0.6F), tail, tip, 0.18);
		ParticleShapes.line(level, SoftParticles.ELECTRIC_SPARK, tail, tip, 0.5);
		level.sendParticles(SpellColors.dust(0xFFFFFF, 1.4F), tip.x, tip.y, tip.z, 2, 0.03, 0.03, 0.03, 0);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		ServerPlayer caster = ctx.caster();
		s.charge = ctx.charge();
		s.bolts = Math.round(SpellFx.lerp(s.charge, (float) MIN_BOLTS, (float) MAX_BOLTS));
		// Vague 10 : les éclairs reviennent vers le sol sous le lanceur (il est en l'air), qui redescend.
		Vec3 below = ThunderDragonSpell.groundBelow(ctx.level(), caster.position().add(0, 0.5, 0), LIFT + 16);
		s.origin = below != null ? below : caster.position();
		descend(caster, s);
		s.pos = lanceCenter(caster);
		s.vel = caster.getLookAngle().normalize().scale(SPEED);
		ctx.keepAlive();
		if (s.halo != null && !s.halo.isRemoved()) {
			s.halo.flash().close(8);
		}
		SpellFx.sound(ctx.level(), s.pos, "item.trident.throw", 1.2F, 0.8F);
		SpellFx.sound(ctx.level(), s.pos, "item.trident.thunder", 0.5F, 1.4F);
	}

	private void tickFlight(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 next = s.pos.add(s.vel);
		if (!level.isLoaded(BlockPos.containing(next)) || ++s.age > MAX_FLIGHT_TICKS) {
			plant(ctx, s, s.pos); // hors de portée : la foudre tombe là où la lance s'est arrêtée
			return;
		}
		BlockHitResult blockHit = level.clip(new ClipContext(s.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
		Vec3 end = blockHit.getType() == HitResult.Type.MISS ? next : blockHit.getLocation();
		LivingEntity target = SpellFx.firstEntityOnLine(ctx, s.pos, end, 0.4);
		Vec3 dir = s.vel.normalize();
		drawLance(ctx, end.subtract(dir.scale(LANCE_LENGTH)), end, 1F);
		ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 0.6F), s.pos, end, 0.8);

		if (target != null) {
			ctx.damage(target, LANCE_DAMAGE);
			target.damageCooldownTime = 0; // la foudre frappe juste après
			plant(ctx, s, target.getBoundingBox().getCenter());
			return;
		}
		if (blockHit.getType() != HitResult.Type.MISS) {
			plant(ctx, s, end);
			return;
		}
		s.pos = next;
		s.vel = s.vel.add(0, -GRAVITY, 0);
	}

	private void plant(SpellContext ctx, State s, Vec3 at) {
		ServerLevel level = ctx.level();
		s.stuck = true;
		s.pos = at;
		s.strikeTimer = 0;
		SpellFx.sound(level, at, "item.trident.hit_ground", 1.2F, 0.8F);
		level.sendParticles(SoftParticles.ELECTRIC_SPARK, at.x, at.y, at.z, 30, 0.4, 0.4, 0.4, 0.4);
		MagicCircle mark = ctx.fx().groundCircle(at.add(0, 0.1, 0), 1.5F, ctx.color());
		if (mark != null) {
			mark.flash().setCharge(1F).setSpin(18F);
		}
	}

	private void tickStrikes(SpellContext ctx, State s) {
		// La lance plantée reste visible et crépite jusqu'au dernier éclair.
		Vec3 dir = s.vel.normalize();
		drawLance(ctx, s.pos.subtract(dir.scale(LANCE_LENGTH)), s.pos, 1F);
		if (s.gridRow < GRID) {
			gridRow(ctx, s, s.gridRow++);
		}
		if (s.strikeTimer-- > 0) {
			return;
		}
		s.strikeTimer = BOLT_INTERVAL;
		// i = 0 : la lance ; puis on revient vers le lanceur, sans jamais l'atteindre.
		double t = 1.0 - (double) s.boltsDone / s.bolts;
		Vec3 along = s.origin.add(s.pos.subtract(s.origin).scale(t));
		strike(ctx, s, along, s.boltsDone == 0);
		if (++s.boltsDone >= s.bolts) {
			ctx.end();
		}
	}

	/** Un rang de la zone de 5 × 5 éclairs ; au dernier, chaque créature de la zone prend un éclair (une seule fois). */
	private static void gridRow(SpellContext ctx, State s, int row) {
		ServerLevel level = ctx.level();
		double half = (GRID - 1) / 2.0 * GRID_STEP;
		for (int i = 0; i < GRID; i++) {
			Vec3 at = s.pos.add(i * GRID_STEP - half, 0, row * GRID_STEP - half);
			if (!level.isLoaded(BlockPos.containing(at))) {
				continue;
			}
			Vec3 ground = groundBelow(level, at);
			LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
			bolt.snapTo(ground);
			bolt.setVisualOnly(true);
			bolt.setCause(ctx.caster());
			level.addFreshEntity(bolt);
			level.sendParticles(SoftParticles.ELECTRIC_SPARK, ground.x, ground.y + 0.5, ground.z, 10, 0.5, 0.8, 0.5, 0.4);
			scorch(ctx, BlockPos.containing(ground));
		}
		if (row == GRID - 1) {
			double r = half + GRID_STEP / 2;
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.pos, s.pos).inflate(r, 5, r), ctx::canAffect)) {
				ctx.damage(e, BOLT_DAMAGE);
				e.damageCooldownTime = 0;
				e.igniteForSeconds(5F);
			}
		}
	}

	/** Un éclair : position au sol sous le point de la ligne, foudre vanilla en visuel, dégâts et feu faits par le sort. */
	private void strike(SpellContext ctx, State s, Vec3 along, boolean first) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		BlockPos column = BlockPos.containing(along);
		if (!level.isLoaded(column)) {
			return;
		}
		Vec3 ground = first ? s.pos : groundBelow(level, along);

		LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
		bolt.snapTo(ground);
		bolt.setVisualOnly(true);
		bolt.setCause(caster);
		level.addFreshEntity(bolt);

		SpellFx.sound(level, ground, "entity.lightning_bolt.impact", 2.0F, 1.0F);
		level.sendParticles(SoftParticles.ELECTRIC_SPARK, ground.x, ground.y + 0.5, ground.z, 40, 0.6, 1.2, 0.6, 0.5);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), ground.x, ground.y + 0.2, ground.z, 0,
			BOLT_RADIUS * 2, 0, 0, 1);
		ParticleShapes.shockwave(level, SpellColors.dust(ctx.color(), 1.3F), ground.add(0, 0.3, 0), 0.4, 32, 0.5);
		if (first) {
			ScreenFx.flash(level, ground, 24, 0.35F, ctx.color());
			ScreenFx.shake(level, ground, 20, 0.8F, 8);
		}

		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(ground, ground).inflate(BOLT_RADIUS, 4, BOLT_RADIUS),
				e -> ctx.canAffect(e) && horizontalDistSqr(e.position(), ground) <= BOLT_RADIUS * BOLT_RADIUS)) {
			ctx.damage(e, BOLT_DAMAGE);
			e.damageCooldownTime = 0; // chaque éclair compte, même 5 ticks après le précédent
			e.igniteForSeconds(5F);
		}
		scorch(ctx, BlockPos.containing(ground));
	}

	private static double horizontalDistSqr(Vec3 a, Vec3 b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return dx * dx + dz * dz;
	}

	/** Premier bloc solide sous le point (8 blocs au plus), sinon le point lui-même. */
	private static Vec3 groundBelow(ServerLevel level, Vec3 p) {
		int x = (int) Math.floor(p.x);
		int z = (int) Math.floor(p.z);
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		if (top <= p.y + 1 && top >= p.y - 8) {
			return new Vec3(p.x, top, p.z);
		}
		return p;
	}

	/**
	 * Foudre sur le terrain (vague 5 : chaque sort casse selon son élément) : herbe brûlée, sable fondu en verre,
	 * verre et feuilles éclatés, feu posé autour (respecte la règle de feu via BaseFireBlock).
	 */
	private static void scorch(SpellContext ctx, BlockPos center) {
		ServerLevel level = ctx.level();
		var random = level.getRandom();
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
			BlockPos p = pos.immutable();
			if (!level.isLoaded(p)) {
				continue;
			}
			BlockState state = level.getBlockState(p);
			if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)) {
				ctx.edits().set(p, Blocks.COARSE_DIRT.defaultBlockState());
			} else if (state.is(BlockTags.SAND)) {
				ctx.edits().set(p, Blocks.GLASS.defaultBlockState()); // fulgurite
			} else if (state.is(BlockTags.LEAVES) || state.is(BlockTags.IMPERMEABLE)) {
				ctx.edits().destroy(p);
			} else if (state.isAir() && random.nextInt(3) == 0 && BaseFireBlock.canBePlacedAt(level, p, Direction.UP)) {
				ctx.edits().set(p, BaseFireBlock.getState(level, p));
			}
		}
	}
}
