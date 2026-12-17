package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.SoftParticles;

import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Vague 12 (demande de Tsukanix) : outils communs à la Gueule du vide et à la Singularité.
 * <ul>
 * <li>Visée : une sphère apparaît à {@code range} blocs dans la direction du regard (plus près si un bloc est sur le
 * chemin) et suit la visée tant qu'on maintient ; le sort se déclenche au relâchement, à cet endroit.</li>
 * <li>Orbite : les créatures prises tournoient autour du trou noir (elles souffrent pendant ce temps).</li>
 * <li>Projection : à la fin, elles sont lancées très haut dans les airs.</li>
 * </ul>
 */
final class Orbits {
	private Orbits() {
	}

	/** Point visé à {@code range} blocs au plus ; s'il y a un bloc avant, juste devant ce bloc. */
	static Vec3 aim(ServerPlayer caster, double range) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 far = eye.add(look.scale(range));
		BlockHitResult hit = caster.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
		return hit.getType() == HitResult.Type.MISS ? far : hit.getLocation().subtract(look.scale(0.5));
	}

	/** Sphère de visée (visible de loin) : coquille de lueurs, cœur sombre ; elle se remplit avec la charge. */
	static void preview(ServerLevel level, Vec3 c, double radius, int color, float charge, int ticks) {
		var wisp = ArcanumParticles.of(ArcanumParticles.VOID_WISP, color, 1.1F);
		var glow = ArcanumParticles.of(ArcanumParticles.GLOW, 0xF0E4FF, 0.8F);
		int points = 26;
		double golden = Math.PI * (3 - Math.sqrt(5));
		double spin = ticks * 0.08;
		for (int i = 0; i < points; i++) {
			double y = 1 - 2 * (i + 0.5) / points;
			double r = Math.sqrt(1 - y * y);
			double a = golden * i + spin;
			Vec3 p = c.add(Math.cos(a) * r * radius, y * radius, Math.sin(a) * r * radius);
			level.sendParticles(i % 4 == 0 ? glow : wisp, true, true, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		if (ticks % 2 == 0) {
			level.sendParticles(SoftParticles.SQUID_INK, true, true, c.x, c.y, c.z, 2, radius * 0.25, radius * 0.25, radius * 0.25, 0);
		}
		// Anneau horizontal qui tourne : la zone d'aspiration future, plus nette à pleine charge.
		int ring = 10 + (int) (charge * 14);
		for (int i = 0; i < ring; i++) {
			double a = Math.PI * 2 * i / ring - spin * 2;
			double rr = radius * (1.6 + 0.4 * charge);
			level.sendParticles(wisp, true, true, c.x + Math.cos(a) * rr, c.y, c.z + Math.sin(a) * rr, 1, 0, 0, 0, 0);
		}
	}

	/**
	 * Fait tourner une créature autour de {@code c} sur un cercle horizontal de rayon {@code radius} (elle ondule en
	 * hauteur). La vitesse est imposée chaque tick : la gravité et l'IA ne l'en sortent pas.
	 */
	static void orbit(LivingEntity e, Vec3 c, double radius, double speed, int ticks) {
		Vec3 mid = e.position().add(0, e.getBbHeight() / 2, 0);
		Vec3 rel = new Vec3(mid.x - c.x, 0, mid.z - c.z);
		if (rel.lengthSqr() < 1.0E-4) {
			rel = new Vec3(1, 0, 0);
		}
		double dist = rel.length();
		Vec3 radial = rel.scale(1 / dist);
		Vec3 tangent = new Vec3(-radial.z, 0, radial.x);
		double wave = Math.sin(ticks * 0.15 + e.getId()) * Math.min(2.0, radius * 0.25);
		double vy = (c.y + wave - mid.y) * 0.25;
		Vec3 v = tangent.scale(speed).add(radial.scale((radius - dist) * 0.3)).add(0, vy, 0);
		set(e, v);
	}

	/** Lance une créature très haut dans les airs, en l'écartant du centre. */
	static void launch(LivingEntity e, Vec3 c, RandomSource random, double up, double out) {
		Vec3 rel = new Vec3(e.getX() - c.x, 0, e.getZ() - c.z);
		if (rel.lengthSqr() < 1.0E-4) {
			double a = random.nextDouble() * Math.PI * 2;
			rel = new Vec3(Math.cos(a), 0, Math.sin(a));
		}
		set(e, rel.normalize().scale(out * (0.8 + 0.4 * random.nextDouble())).add(0, up * (0.85 + 0.3 * random.nextDouble()), 0));
	}

	private static void set(LivingEntity e, Vec3 v) {
		e.setDeltaMovement(v);
		e.resetFallDistance();
		e.needsSync = true;
		if (e instanceof ServerPlayer player) {
			player.connection.send(new ClientboundSetEntityMotionPacket(player));
		}
	}
}
