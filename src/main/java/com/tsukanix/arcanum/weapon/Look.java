package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Ce que l'on voit et entend des gestes d'arme, et la façon de déplacer quelqu'un. */
final class Look {
	private Look() {
	}

	/** Un grand croissant de lumière devant ce point. */
	static void slash(ServerLevel level, Vec3 at, int color, float size) {
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, color, size), true, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
	}

	/** Des croissants en éventail devant le joueur : le balayage d'une lame. */
	static void sweep(ServerPlayer p, int color, double range, double halfAngle) {
		int n = (int) Math.max(3, halfAngle / 14);
		for (int i = 0; i <= n; i++) {
			double yaw = Math.toRadians(p.getYRot() - halfAngle + 2 * halfAngle * i / n);
			Vec3 dir = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
			Vec3 at = p.position().add(dir.scale(range * 0.75)).add(0, p.getBbHeight() * 0.6, 0);
			slash(p.level(), at, color, (float) (0.8 + range * 0.12));
			ParticleShapes.moving(p.level(), ArcanumParticles.of(ArcanumParticles.WIND_STREAK, color, 0.9F), at, dir, 0.2);
		}
	}

	/** Un trait de lumière. */
	static void line(ServerLevel level, Vec3 from, Vec3 to, int color, float size) {
		ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.GLOW, color, size), from, to, 0.35);
	}

	/** Des éclats autour d'un point. */
	static void burst(ServerLevel level, Vec3 at, int color, int count) {
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, color, 1.1F), true, true, at.x, at.y, at.z, count, 0.25, 0.3, 0.25, 0.18);
	}

	/** Un anneau qui s'élargit au sol jusqu'à ce rayon. */
	static void ring(ServerLevel level, Vec3 at, int color, double radius) {
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, color, 1), true, true, at.x, at.y + 0.1, at.z, 0, radius, 0, 0, 1);
		ParticleShapes.ring(level, ArcanumParticles.of(ArcanumParticles.GLOW, color, 1), at.add(0, 0.15, 0), radius, (int) (12 + radius * 6), 0);
	}

	/** Un son de Minecraft, par son nom. */
	static void sound(ServerLevel level, Vec3 at, String id, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id)), SoundSource.PLAYERS, volume, Math.clamp(pitch, 0.5F, 2F));
	}

	/** Le sol sous ce point, à dix blocs près ; sinon le point lui-même. */
	static Vec3 ground(ServerLevel level, Vec3 at) {
		for (int dy = 2; dy >= -10; dy--) {
			BlockPos p = BlockPos.containing(at.x, at.y + 0.05 + dy, at.z);
			if (!level.isLoaded(p)) {
				return at;
			}
			var below = level.getBlockState(p.below()).getCollisionShape(level, p.below());
			if (!below.isEmpty() && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
				return new Vec3(at.x, p.getY() - 1 + below.max(Direction.Axis.Y), at.z);
			}
		}
		return at;
	}

	/** Ajoute cette poussée à la vitesse de quelqu'un. */
	static void push(Entity e, Vec3 force) {
		motion(e, e.getDeltaMovement().add(force));
	}

	/** Donne cette vitesse à quelqu'un ; un joueur la reçoit aussi chez lui. */
	static void motion(Entity e, Vec3 v) {
		e.setDeltaMovement(v);
		e.needsSync = true;
		if (e instanceof ServerPlayer p) {
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
		}
	}
}
