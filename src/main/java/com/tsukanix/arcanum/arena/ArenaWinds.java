package com.tsukanix.arcanum.arena;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Les courants d'air d'une carte ({@link ArenaPlan#winds}) : marcher dessus porte jusqu'à l'autre bout. S'accroupir fait lâcher prise. */
public final class ArenaWinds {
	/** Blocs par tick, à plat. */
	private static final double SPEED = 1.15;
	private static final double REACH = 1.7;

	/** @param from pieds, au départ ; @param to pieds, à l'arrivée ; @param a, b morceaux reliés (le vent tombe avec eux) */
	public record Wind(BlockPos from, BlockPos to, int a, int b) {
	}

	private static final class Flight {
		final Vec3 from;
		final Vec3 to;
		final int length;
		int at;

		Flight(Vec3 from, Vec3 to) {
			this.from = from;
			this.to = to;
			this.length = Math.max(12, (int) (Math.hypot(to.x - from.x, to.z - from.z) / SPEED));
		}

		Vec3 point(double t) {
			double arc = 4 * t * (1 - t) * (3 + from.distanceTo(to) * 0.12);
			return from.lerp(to, t).add(0, arc, 0);
		}
	}

	private final ArenaMap map;
	private final Map<UUID, Flight> flights = new HashMap<>();
	/** Vient d'atterrir : pas repris tout de suite. */
	private final Map<UUID, Long> landed = new HashMap<>();

	ArenaWinds(ArenaMap map) {
		this.map = map;
	}

	void clear() {
		flights.clear();
		landed.clear();
	}

	/** En vol, porté par un courant (tests). */
	public boolean carries(ServerPlayer p) {
		return flights.containsKey(p.getUUID());
	}

	private boolean blows(Wind w) {
		return map.falls == null || !map.falls.gone(w.a) && !map.falls.gone(w.b);
	}

	void tick(ServerLevel level) {
		long now = level.getGameTime();
		if (now % 4 == 0) {
			for (Wind w : map.plan.winds()) {
				if (blows(w) && level.hasNearbyAlivePlayer(w.from.getX(), w.from.getY(), w.from.getZ(), 48)) {
					Vec3 at = Vec3.atBottomCenterOf(w.from);
					Vec3 dir = Vec3.atBottomCenterOf(w.to).subtract(at).normalize();
					double k = now % 24 / 24.0;
					ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xD8F4FF, 1.3F), at.add(dir.x * k * 5, 0.3 + k * 4, dir.z * k * 5), new Vec3(0, 1, 0), 1.3 - k * 0.5, 8, now * 0.1);
				}
			}
		}
		flights.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
		for (ServerPlayer p : level.players()) {
			Flight f = flights.get(p.getUUID());
			if (f != null) {
				fly(level, p, f);
				continue;
			}
			if (p.isSpectator() || !p.onGround() || p.isShiftKeyDown() || now - landed.getOrDefault(p.getUUID(), 0L) < 15) {
				continue;
			}
			for (Wind w : map.plan.winds()) {
				Vec3 at = Vec3.atBottomCenterOf(w.from);
				if (Math.abs(p.getX() - at.x) < REACH && Math.abs(p.getZ() - at.z) < REACH && Math.abs(p.getY() - at.y) < 1.2 && blows(w)) {
					flights.put(p.getUUID(), new Flight(p.position(), Vec3.atBottomCenterOf(w.to).add(0, 0.2, 0)));
					level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1, 1);
					break;
				}
			}
		}
	}

	private void fly(ServerLevel level, ServerPlayer p, Flight f) {
		f.at++;
		p.resetFallDistance();
		boolean off = f.at > 6 && (p.isShiftKeyDown() || p.onGround() && f.at > f.length / 2);
		if (off || f.at > f.length + 12 || p.isDeadOrDying()) {
			flights.remove(p.getUUID());
			landed.put(p.getUUID(), level.getGameTime());
			return;
		}
		Vec3 goal = f.at >= f.length ? f.to : f.point((double) f.at / f.length);
		Vec3 v = goal.subtract(p.position());
		if (v.length() > 12) { // téléporté ou emporté ailleurs
			flights.remove(p.getUUID());
			return;
		}
		p.setDeltaMovement(v.length() > 2 ? v.normalize().scale(2) : v);
		p.connection.send(new ClientboundSetEntityMotionPacket(p));
		if (f.at % 2 == 0) {
			ParticleShapes.point(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xD8F4FF, 1.4F), p.position().add(0, 0.4, 0));
		}
	}
}
