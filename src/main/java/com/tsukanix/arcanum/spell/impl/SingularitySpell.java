package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.LinkedHashSet;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.BlackHoleDisc;
import com.tsukanix.arcanum.fx.BlockDebris;
import com.tsukanix.arcanum.fx.Lightning;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.fx.SpellMusic;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Singularité (tier 4) : le grand trou noir. Visée libre tant qu'on tient, puis {@link #DURATION} ticks d'accrétion au
 * relâchement : il arrache les blocs couche par couche ({@link #SHELLS}), met les créatures en orbite, et prend aussi le lanceur
 * après {@link #CASTER_PULL_DELAY} ticks, sans le blesser. Seul un cycle terminé produit l'onde finale ; un sort coupé se referme
 * en silence. (Mode CHANNEL avec des chiffres de charge : le trou s'ouvre au relâchement.)
 */
public class SingularitySpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(80, 80, 20, 10, 300, 30);
	static final double AIM_RANGE = 30;
	/** Durée de vie du trou noir après le relâchement. */
	static final int DURATION = 300;
	/** Hauteur du trou noir au-dessus du sol visé. */
	static final double HOVER = 16.0;
	static final double PULL_RADIUS = 52;
	static final double SWALLOW_RADIUS = 4.8;
	/** Rayon final de la sphère de capture, atteint en {@link #GROW_TICKS}. */
	static final int BLOCK_RADIUS = 32;
	static final int GROW_TICKS = 220;
	/** Blocs arrachés par tick au plus (budget #29 : 256 / joueur / tick) et positions examinées au plus. */
	static final int CAPTURE_PER_TICK = 200;
	static final int SCAN_PER_TICK = 8000;
	static final double ORBIT_SPEED = 0.9;
	static final int MAX_ORBITERS = 64;
	static final double LAUNCH_UP = 3.4;
	static final double LAUNCH_OUT = 1.4;
	static final float CAPTURE_MAX_HARDNESS = 60F;
	private static final List<BlockPos> SHELLS = VoidMawSpell.shells(BLOCK_RADIUS);
	/** Rayon du disque noir : au départ et à pleine force. */
	static final float DISC_MIN = 2.4F;
	static final float DISC_MAX = 9.0F;
	static final int CONTRACT = 26;
	static final float HOLD_DAMAGE = 8;
	static final double COLLAPSE_RADIUS = 44;
	static final float COLLAPSE_DAMAGE = 80;
	/** Les blocs à moins de ce rayon des pieds du lanceur ne sont pas arrachés (il ne tombe pas dans son propre trou). */
	static final double CASTER_SAFE_RADIUS = 4;
	/** Demande de Tsukanix (21 déc. 2026) : après 5 s le lanceur est aspiré lui aussi, mais sans dégâts. */
	static final int CASTER_PULL_DELAY = 100;
	/** Le trou visé sur une surface naît au plus haut de ce nombre de blocs au-dessus d'elle. */
	static final double AIM_LIFT = 3;
	/** Plan du disque d'accrétion : incliné de 20° sur l'horizontale. */
	private static final Vec3 DISK_U = new Vec3(1, 0, 0);
	private static final Vec3 DISK_V = new Vec3(0, Math.sin(Math.toRadians(20)), Math.cos(Math.toRadians(20)));

	public SingularitySpell() {
		super(Arcanum.id("singularity"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHANNEL;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Hole {
		Vec3 center;
		BlackHoleDisc disc;
		/** Tick (activeTicks) de l'ouverture ; -1 tant qu'on vise. */
		int openedAt = -1;
		final LinkedHashSet<LivingEntity> orbiters = new LinkedHashSet<>();
		final SpellMusic.HorizonScore music = new SpellMusic.HorizonScore();
		final int quality = ArcanumConfig.singularityFx();
		Vec3 origin;
		Vec3 landing;
		int guard;
		boolean complete;
		/** Prochain décalage de {@link #SHELLS} à examiner. */
		int cursor;
		int devoured;
		/** Le lanceur a été pris dans l'orbite : on le protège de la chute à la fin. */
		boolean casterTaken;
	}

	@Override
	public void onPress(SpellContext ctx) {
		Hole hole = new Hole();
		hole.center = aim(ctx.caster());
		ctx.setState(hole);
	}

	/**
	 * Centre visé, <b>sur le viseur</b> (correctif du 21 déc. 2026 : avant, dès que le regard touchait le sol, le trou montait
	 * {@link #HOVER} blocs au-dessus du point visé, loin du viseur). Dans le vide : à {@link #AIM_RANGE} blocs. Sur une surface :
	 * juste devant le point visé, relevé au plus de {@link #AIM_LIFT} blocs pour ne pas naître enterré. Regard presque à la
	 * verticale vers le bas (on viserait ses propres pieds) : le trou flotte {@link #HOVER} blocs au-dessus, comme avant.
	 */
	static Vec3 aim(ServerPlayer caster) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 far = eye.add(look.scale(AIM_RANGE));
		BlockHitResult hit = caster.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
		if (hit.getType() == HitResult.Type.MISS) return far;
		Vec3 surface = hit.getLocation();
		if (look.y < -0.87) return surface.add(0, HOVER, 0);
		Vec3 p = surface.subtract(look.scale(Math.min(2.0, surface.distanceTo(eye) * 0.5)));
		return p.y < surface.y + AIM_LIFT ? new Vec3(p.x, surface.y + AIM_LIFT, p.z) : p;
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Hole hole = ctx.state();
		ServerLevel level = ctx.level();
		hole.center = aim(ctx.caster());
		hole.openedAt = ctx.activeTicks();
		ctx.keepAlive();
		hole.origin = ctx.caster().position();
		hole.music.start(level, hole.center, ctx.caster());
		escape(ctx.caster(), hole);
		hole.disc = ctx.fx().blackHole(hole.center, DISC_MIN, ctx.color());
		SpellFx.sound(level, hole.center, "block.respawn_anchor.deplete", 3.0F, 0.4F);
		SpellFx.sound(level, hole.center, "entity.warden.sonic_boom", 2.0F, 0.3F);
		ScreenFx.flash(level, hole.center, PULL_RADIUS * 2, 0.35F, 0x1A0630);
	}

	@Override
	public void onTick(SpellContext ctx) {
		Hole hole = ctx.state();
		if (hole == null) {
			ctx.end();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (hole.openedAt < 0) {
			// Visée : la sphère suit le regard ; rien ne se passe avant le relâchement.
			hole.center = aim(caster);
			Orbits.preview(level, hole.center, DISC_MIN * (0.8 + 0.5 * ctx.charge()), ctx.color(), ctx.charge(), ctx.activeTicks());
			return;
		}
		int ticks = ctx.activeTicks() - hole.openedAt;
		if (ticks >= DURATION) {
			hole.complete = true;
			ctx.end();
			return;
		}
		RandomSource random = level.getRandom();
		Vec3 c = hole.center;
		float t = Math.min(1F, ticks / (float) GROW_TICKS);
		if (hole.guard > 0) {
			hole.guard--;
			if ((ticks > 3 && caster.onGround()) || caster.isPassenger() || caster.isFallFlying()
					|| caster.getY() < hole.origin.y - 1.5 || caster.distanceToSqr(hole.origin) > 324) hole.guard = 0;
			else caster.resetFallDistance();
		}
		float u = Math.max(0F, (ticks - DURATION + CONTRACT) / (float) CONTRACT);
		float discRadius = (DISC_MIN + (DISC_MAX - DISC_MIN) * t) * (1F - 0.76F * u * u * u);
		if (hole.disc != null && !hole.disc.isRemoved()) {
			hole.disc.setRadius(discRadius);
		}

		stage(ctx, level, random, c, ticks, t, discRadius, hole.quality);
		pull(ctx, level, caster, hole, c, ticks, t, discRadius);
		if (ArcanumConfig.singularityTerrain()) devourBlocks(ctx, level, caster, random, hole, c, ticks);
	}

	/** Disque d'accrétion, traînées, éclairs, obscurité et grondement. Densité réglable sans changer les dégâts. */
	private static void stage(SpellContext ctx, ServerLevel level, RandomSource random, Vec3 c, int ticks, float t, float discRadius, int quality) {
		var wisp = ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 1.4F);
		var pale = ArcanumParticles.of(ArcanumParticles.VOID_WISP, 0xF0E6FF, 1.1F);
		double inner = discRadius * 1.3;
		double outer = discRadius * 3.2;
		for (int i = 0; i < 4 + quality * 8; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = inner + (outer - inner) * random.nextDouble();
			Vec3 radial = DISK_U.scale(Math.cos(a)).add(DISK_V.scale(Math.sin(a)));
			Vec3 tangent = DISK_U.scale(-Math.sin(a)).add(DISK_V.scale(Math.cos(a)));
			Vec3 p = c.add(radial.scale(r));
			Vec3 v = tangent.scale(0.55 + 0.25 * t).add(radial.scale(-0.12));
			level.sendParticles(i % 3 == 0 ? pale : wisp, true, true, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1.0);
		}
		// Lueurs qui tombent en spirale vers l'horizon.
		for (int i = 0; i < 2 + quality * 2; i++) {
			Vec3 dir = randomUnit(random);
			Vec3 p = c.add(dir.scale(outer * (1.0 + random.nextDouble())));
			Vec3 v = c.subtract(p).scale(0.08).add(dir.cross(new Vec3(0, 1, 0)).scale(0.25));
			level.sendParticles(SoftParticles.END_ROD, true, true, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1.0);
		}
		level.sendParticles(SoftParticles.SQUID_INK, c.x, c.y, c.z, 6, discRadius * 0.4, discRadius * 0.4, discRadius * 0.4, 0.0);
		// Éclairs autour de l'horizon, et de temps en temps un grand arc jusqu'au sol arraché.
		if (ticks % (8 - quality * 2) == 0) {
			Lightning.arc(level, c.add(randomUnit(random).scale(discRadius * 1.1)), c.add(randomUnit(random).scale(discRadius * 2.4)),
				random.nextBoolean() ? ctx.color() : 0xF0E4FF, 1.2F + t);
		}
		if (ticks % 12 == 6 && t > 0.25F) {
			Vec3 to = c.add(randomUnit(random).multiply(1, 0, 1).normalize().scale(BLOCK_RADIUS * t)).add(0, -HOVER, 0);
			Lightning.arc(level, c, to, 0xF4EEFF, 2.2F);
			SpellFx.sound(level, to, "entity.lightning_bolt.impact", 0.8F, 1.3F);
		}
		if (ticks % 10 == 1) {
			ScreenFx.vignette(level, c, PULL_RADIUS * 2, 0.60F * Math.max(0.3F, t), 0x14041F, 14);
		}
		if (ticks % 20 == 1) {
			ScreenFx.shake(level, c, PULL_RADIUS * 1.5, 0.12F + 0.24F * t, 20);
		}
		if (ticks % 40 == 1) {
			SpellFx.sound(level, c, "block.portal.ambient", 2.0F, 0.35F);
			SpellFx.sound(level, c, "block.beacon.ambient", 2.0F, 0.5F);
		}
	}

	/** Attire créatures et objets ; les créatures se mettent en orbite et souffrent, les objets avalés disparaissent. */
	private static void pull(SpellContext ctx, ServerLevel level, ServerPlayer caster, Hole hole, Vec3 c, int ticks, float t,
			float discRadius) {
		boolean takeCaster = ticks >= CASTER_PULL_DELAY && caster.isAlive() && !caster.isSpectator() && !caster.getAbilities().flying;
		hole.orbiters.removeIf(e -> !(e == caster ? takeCaster : ctx.canAffect(e) && Control.hold(e, ctx)) || e.distanceToSqr(c) > PULL_RADIUS * PULL_RADIUS);
		double orbitRadius = discRadius * 2.0 + 2.0;
		for (Entity e : level.getEntities((Entity) null, new AABB(c, c).inflate(PULL_RADIUS),
				e -> (e instanceof LivingEntity || e instanceof ItemEntity) && (e == caster ? takeCaster : ctx.canAffect(e))
						&& !(e != caster && e instanceof LivingEntity l && Control.immune(l))
						&& !hole.orbiters.contains(e))) {
			Vec3 to = c.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
			double dist = to.length();
			if (dist > PULL_RADIUS) {
				continue;
			}
			if (e instanceof LivingEntity living && dist < orbitRadius + 2.0) {
				if (hole.orbiters.size() < MAX_ORBITERS) {
					hole.orbiters.add(living);
				}
				continue;
			}
			if (e instanceof ItemEntity && dist < SWALLOW_RADIUS) {
				e.discard();
				continue;
			}
			// Champ adouci, accélération tangentielle faible pour ne pas bloquer les objets en orbite.
			double strength = (0.11 + 0.38 / (1 + dist * dist / 225)) * (0.52 + 0.48 * t);
			Vec3 radial = to.normalize();
			Vec3 side = DISK_U.scale(radial.dot(DISK_V)).subtract(DISK_V.scale(radial.dot(DISK_U)));
			Vec3 v = e.getDeltaMovement().scale(0.95).add(radial.scale(strength))
					.add(side.scale(strength * (e instanceof ItemEntity ? 0.08 : 0.35))).add(0, e instanceof ItemEntity ? 0.04 : 0.08, 0);
			move(e, v, 1.65);
		}
		for (LivingEntity e : hole.orbiters) {
			Vec3 offset = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(c);
			double a = offset.dot(DISK_U), b = offset.dot(DISK_V);
			double r = Math.hypot(a, b);
			Vec3 flat = DISK_U.scale(a).add(DISK_V.scale(b));
			Vec3 radial = r < 1.0e-5 ? DISK_U : flat.scale(1 / r);
			Vec3 tangent = DISK_V.scale(radial.dot(DISK_U)).subtract(DISK_U.scale(radial.dot(DISK_V)));
			double speed = ORBIT_SPEED * Math.clamp(Math.sqrt(15 / orbitRadius), 0.85, 1.55);
			Vec3 target = tangent.scale(speed).add(radial.scale(Math.clamp((orbitRadius - r) * 0.28, -2, 1)
					- speed * speed / (2 * Math.max(2, r)))).add(flat.subtract(offset).scale(0.23));
			move(e, e.getDeltaMovement().lerp(target, 0.49).add(0, 0.08, 0), 2.15);
			e.resetFallDistance();
			if (e == caster) {
				hole.casterTaken = true; // le lanceur tourne avec les autres, sans dégâts
			} else if (ticks % 20 == 0) {
				ctx.blast(e, HOLD_DAMAGE, 0.03F, 0, 1);
			}
		}
	}

	private static void move(Entity e, Vec3 v, double limit) {
		e.setDeltaMovement(v.lengthSqr() > limit * limit ? v.normalize().scale(limit) : v);
		e.needsSync = true;
		if (e instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
	}

	private static boolean protectedFooting(Vec3 block, Vec3 foot) {
		if (foot == null) return false;
		double dx = block.x - foot.x, dz = block.z - foot.z;
		return block.y <= foot.y + 1 && dx * dx + dz * dz <= CASTER_SAFE_RADIUS * CASTER_SAFE_RADIUS;
	}

	/** Un seul saut, seulement si le bord est accessible. À défaut, conserver la colonne d’appui. */
	private static void escape(ServerPlayer p, Hole hole) {
		if (!ArcanumConfig.singularityEscape() || !ArcanumConfig.singularityTerrain()
				|| !p.onGround() || p.isPassenger() || p.getAbilities().flying || p.isFallFlying()
				|| p.isInWater() || p.isInLava() || p.isShiftKeyDown() || p.isSleeping()) return;
		Vec3 from = hole.origin;
		if (from.distanceToSqr(hole.center) > (BLOCK_RADIUS + 1) * (BLOCK_RADIUS + 1)) return;
		Vec3 back = from.subtract(hole.center).multiply(1, 0, 1).normalize();
		if (back.lengthSqr() < 0.5 || Math.abs(from.y - Math.rint(from.y)) > 0.001) return;
		for (double speed : new double[] {0.93, 1.33, 1.67}) {
			Vec3 kick = back.scale(speed).add(0, 1.16, 0);
			Vec3 pad = landing(p, kick);
			if (pad == null || pad.distanceToSqr(hole.center) < (BLOCK_RADIUS + 2) * (BLOCK_RADIUS + 2)) continue;
			hole.landing = pad;
			hole.guard = 36;
			p.resetFallDistance();
			move(p, kick, 2.1);
			SpellFx.sound(p.level(), from, "block.beacon.activate", 0.75F, 1.65F);
			return;
		}
	}

	/** Modèle sans commande de direction. Le volume balayé doit rester dans les chunks chargés. */
	private static Vec3 landing(ServerPlayer p, Vec3 kick) {
		ServerLevel level = p.level();
		Vec3 start = p.position(), at = start, v = kick;
		for (int i = 0; i < 35; ++i) {
			Vec3 next = at.add(v);
			boolean down = v.y < 0 && next.y <= start.y;
			if (down) next = new Vec3(next.x, start.y, next.z);
			AABB box = p.getBoundingBox().move(at.subtract(start)).expandTowards(next.subtract(at)).deflate(0.001);
			if (!level.getWorldBorder().isWithinBounds(box)) return null;
			for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
					BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
				if (!level.isInWorldBounds(q) || !level.isLoaded(q)) return null;
				BlockState b = level.getBlockState(q);
				if (!b.getFluidState().isEmpty() || b.is(BlockTags.FIRE) || b.is(Blocks.CACTUS)
						|| b.is(Blocks.COBWEB) || b.is(Blocks.POWDER_SNOW) || b.is(Blocks.SWEET_BERRY_BUSH)) return null;
			}
			if (!level.noCollision(p, box)) return null;
			if (down) {
				BlockPos center = BlockPos.containing(next).below();
				for (BlockPos q : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
					if (!level.isLoaded(q) || !level.getWorldBorder().isWithinBounds(q)) return null;
					BlockState b = level.getBlockState(q);
					if (!b.isCollisionShapeFullBlock(level, q) || !b.getFluidState().isEmpty() || b.is(Blocks.MAGMA_BLOCK)
							|| b.is(Blocks.SLIME_BLOCK) || b.getBlock() instanceof FallingBlock) return null;
				}
				return next;
			}
			at = next;
			double drag = i == 0 ? 0.546 : 0.91;
			v = new Vec3(v.x * drag, (v.y - 0.08) * 0.98, v.z * drag);
		}
		return null;
	}

	/** Tous les blocs de la sphère qui grandit, du centre vers l'extérieur ; une partie s'envole en spirale vers le trou. */
	private static void devourBlocks(SpellContext ctx, ServerLevel level, ServerPlayer caster, RandomSource random, Hole hole, Vec3 c,
			int ticks) {
		double reach = 3.0 + (BLOCK_RADIUS - 3.0) * Math.min(1.0, ticks / (double) GROW_TICKS);
		BlockPos center = BlockPos.containing(c);
		Vec3 feet = caster.position();
		int done = 0;
		int scanned = 0;
		int debrisLeft = 2 * hole.quality;
		int chipsLeft = 4 * hole.quality;
		while (hole.cursor < SHELLS.size() && done < CAPTURE_PER_TICK && scanned < SCAN_PER_TICK) {
			BlockPos offset = SHELLS.get(hole.cursor);
			if (offset.distSqr(BlockPos.ZERO) > reach * reach) {
				break; // la suite attend que le trou grandisse
			}
			hole.cursor++;
			scanned++;
			BlockPos p = center.offset(offset);
			Vec3 mid = Vec3.atCenterOf(p);
			if (!level.isInWorldBounds(p) || !level.isLoaded(p) || protectedFooting(mid, feet)
					|| protectedFooting(mid, hole.origin) || protectedFooting(mid, hole.landing)) {
				continue;
			}
			BlockState state = level.getBlockState(p);
			if (state.isAir() || ctx.edits().take(p, CAPTURE_MAX_HARDNESS) == null) {
				continue;
			}
			done++;
			hole.devoured++;
			if (!state.getFluidState().isEmpty()) {
				continue;
			}
			if (chipsLeft > 0 && random.nextInt(3) == 0) {
				chipsLeft--;
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
					3, 0.3, 0.3, 0.3, 0.05);
			}
			if (debrisLeft > 0 && random.nextInt(2) == 0) {
				debrisLeft--;
				BlockDebris debris = ctx.fx().debrisTo(state, mid, c, 12 + (int) (mid.distanceTo(c) * 0.5), 0.9F);
				if (debris != null) {
					debris.shrink().swirl(300F + random.nextFloat() * 240F);
				}
			}
		}
		if (done > 0 && ticks % 5 == 0) {
			SpellFx.sound(level, c, "block.sculk.break", 1.5F, 0.4F);
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		Hole hole = ctx.state();
		if (hole == null || hole.openedAt < 0) {
			return; // annulé pendant la visée : rien ne s'est ouvert
		}
		ctx.setState(null);
		ServerLevel level = ctx.level();
		RandomSource random = level.getRandom();
		Vec3 c = hole.center;

		boolean collapse = hole.complete && reason == EndReason.RELEASED;
		hole.music.finish(level, collapse);
		ServerPlayer caster = ctx.caster();
		if (hole.casterTaken && caster.isAlive()) {
			// Aucun dégât pour le lanceur, chute comprise : il redescend doucement.
			caster.resetFallDistance();
			caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 240, 0, false, true));
			if (collapse) Orbits.launch(caster, c, random, LAUNCH_UP, LAUNCH_OUT);
		}
		if (!collapse) return;

		// Effondrement : les créatures en orbite sont projetées très haut, l'onde de choc frappe et repousse tout autour.
		for (LivingEntity e : hole.orbiters) {
			if (ctx.canAffect(e) && e.distanceToSqr(c) <= PULL_RADIUS * PULL_RADIUS) {
				ctx.blast(e, COLLAPSE_DAMAGE, 1, 0, 1); // au cœur
				Orbits.launch(e, c, random, LAUNCH_UP, LAUNCH_OUT);
			}
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(COLLAPSE_RADIUS),
				e -> ctx.canAffect(e) && !hole.orbiters.contains(e) && e.distanceToSqr(c) <= COLLAPSE_RADIUS * COLLAPSE_RADIUS)) {
			double falloff = 1.0 - Math.sqrt(e.distanceToSqr(c)) / COLLAPSE_RADIUS;
			ctx.blast(e, (float) (COLLAPSE_DAMAGE * Math.max(0.3, falloff)), 1, Math.sqrt(e.distanceToSqr(c)), COLLAPSE_RADIUS);
			Vec3 out = e.position().subtract(c);
			out = out.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : out.normalize();
			SpellFx.push(e, out.scale(0.6 + 1.8 * falloff).add(0, 0.4, 0));
		}

		level.sendParticles(SoftParticles.EXPLOSION_EMITTER, c.x, c.y, c.z, 3, 1.0, 1.0, 1.0, 0.0);
		SpellStage.far(level, SoftParticles.END_ROD, c, 140, 2.0, 0.9);
		SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 1.8F), c, 90, 3.0, 0.7);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, 0xF0E4FF, 1F), c.x, c.y, c.z, 0, COLLAPSE_RADIUS * 2, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), c.x, c.y - HOVER + 0.3, c.z, 0,
			COLLAPSE_RADIUS * 2.5, 0, 0, 1);
		for (int i = 0; i < 6; i++) {
			Lightning.arc(level, c, c.add(randomUnit(random).scale(COLLAPSE_RADIUS * 0.6)), i % 2 == 0 ? 0xF4EEFF : ctx.color(), 2.4F);
		}
		ScreenFx.flash(level, c, COLLAPSE_RADIUS * 3, 0.51F, 0xF0E4FF);
		ScreenFx.shake(level, c, COLLAPSE_RADIUS * 3, 1.8F, 25);
		SpellFx.sound(level, c, "entity.warden.sonic_boom", 4.0F, 0.5F);
		SpellFx.sound(level, c, "entity.generic.explode", 4.0F, 0.6F);
		SpellFx.sound(level, c, "block.beacon.deactivate", 3.0F, 0.5F);
		Arcanum.LOGGER.debug("Singularité : {} blocs engloutis", hole.devoured);
	}

	private static Vec3 randomUnit(RandomSource random) {
		Vec3 v = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
		return v.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : v.normalize();
	}
}
