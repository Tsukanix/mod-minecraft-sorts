package com.tsukanix.arcanum.ruin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spells;

import org.joml.Matrix4f;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * La rue du port des Éclusiers. La cloche sonne trois coups, puis la mer sort de la porte d'eau et prend la rue d'un bout à l'autre. Elle
 * remporte les gens vers la sortie. Sur les galeries, à la hauteur où elle montait autrefois, on est au sec.
 */
public final class HarbourWave {
	/** Silence, trois coups, la vague. */
	private static final int QUIET = 130;
	private static final int STROKE = 28;
	static final int BELL = 3 * STROKE;
	private static final double SPEED = 1.1;
	/** De la porte d'eau (spot {@code vague}, à 12 blocs du centre) jusqu'à l'entrée. */
	private static final double LENGTH = 74;
	static final int CYCLE = QUIET + BELL + (int) (LENGTH / SPEED) + 12;
	private static final int PANELS = 7;
	private static final double WIDTH = 17;
	private static final double HEIGHT = 4.6;
	private static final float DAMAGE = 6;
	private static final int CARRY = 34;
	private static final double SEEN = 120;

	private static int clock;
	private static FxScope scope;
	private static final List<FxModel> SEA = new ArrayList<>();
	/** Ceux que la vague emporte, et depuis quand. */
	private static final Map<UUID, Integer> CARRIED = new HashMap<>();

	private HarbourWave() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Ruin r = Ruin.ECLUSIERS;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			ServerLevel level = server.overworld();
			if (level.players().stream().noneMatch(p -> Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < SEEN)) {
				calm();
				clock = 0;
				return;
			}
			turn(level, r, clock++ % CYCLE);
			if (server.getTickCount() % 20 == 0) {
				BlockPos top = r.spot("sommet");
				for (ServerPlayer p : List.copyOf(level.players())) {
					if (Math.abs(p.getY() - top.getY()) < 3 && Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < 12) {
						Quests.reached(p, QuestStep.HARBOUR);
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SEA.clear();
			CARRIED.clear();
			scope = null;
			clock = 0;
		});
	}

	private static void calm() {
		if (scope != null) {
			scope.close();
			scope = null;
		}
		SEA.clear();
		CARRIED.clear();
	}

	private static Vec3 way(Ruin r) {
		return new Vec3(-r.x(), 0, -r.z()).normalize();
	}

	/** Où en est la crête, ou -1 si la mer dort. */
	static double front(int t) {
		return t < QUIET + BELL ? -1 : (t - QUIET - BELL) * SPEED;
	}

	private static Vec3 at(Ruin r, Vec3 way, double along, double side) {
		Vec3 from = Vec3.atBottomCenterOf(r.spot("vague"));
		return from.add(way.x * along - way.z * side, 0, way.z * along + way.x * side);
	}

	private static Matrix4f pose(Vec3 way, float tall) {
		float sy = (float) (HEIGHT / 2.5);
		return new Matrix4f().rotateY((float) Math.atan2(way.x, way.z)).scale((float) (WIDTH / PANELS) * 1.01F, sy * tall, sy * 0.95F).translate(0, 19 / 16F, 0);
	}

	private static void turn(ServerLevel level, Ruin r, int t) {
		Vec3 way = way(r);
		if (t >= QUIET && t < QUIET + BELL && (t - QUIET) % STROKE == 0) {
			toll(level, r, way, (t - QUIET) / STROKE);
		}
		double front = front(t);
		if (front < 0) {
			return;
		}
		if (front == 0) {
			rise(level, r, way);
		}
		if (front <= LENGTH) {
			roll(level, r, way, front, t);
		} else if (!SEA.isEmpty()) {
			for (FxModel m : SEA) {
				m.interpolation(10).pose(pose(way, 0.05F));
				m.lifetime(11);
			}
			SEA.clear();
			CARRIED.clear();
		}
	}

	/** Trois coups, de plus en plus graves ; au premier, la rue se teinte. */
	private static void toll(ServerLevel level, Ruin r, Vec3 way, int n) {
		BlockPos bell = r.spot("cloche");
		level.playSound(null, bell, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 6, 0.75F - n * 0.12F);
		level.playSound(null, bell, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 4, 0.7F);
		if (n == 0) {
			Danger.lane(level, at(r, way, 0, 0), LENGTH, WIDTH, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), BELL, null);
		}
		for (ServerPlayer p : level.players()) {
			Vec3 to = p.position().subtract(at(r, way, 0, 0));
			if (Math.hypot(to.x, to.z) < LENGTH + 10) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.harbour." + (n + 1)).withStyle(n == 2 ? ChatFormatting.RED : ChatFormatting.GOLD));
			}
		}
		Vec3 gate = at(r, way, -4, 0);
		level.sendParticles(ParticleTypes.SPLASH, gate.x, gate.y + 0.5, gate.z, 40 + n * 40, 2, 0.6, 2, 0.1);
	}

	private static void rise(ServerLevel level, Ruin r, Vec3 way) {
		calm();
		scope = new FxScope(level, null);
		for (int i = 0; i < PANELS; i++) {
			FxModel m = scope.model("tidal_wave", at(r, way, 0, ((i + 0.5) / PANELS - 0.5) * WIDTH), pose(way, 0.2F), 0xFFFFFF, 5F);
			if (m != null) {
				m.everyTick().interpolation(6).pose(pose(way, 1));
				SEA.add(m);
			}
		}
		own(level, at(r, way, 0, 0), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 4, 0.5F);
	}

	private static void own(ServerLevel level, Vec3 at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
	}

	private static void roll(ServerLevel level, Ruin r, Vec3 way, double front, int t) {
		for (int i = 0; i < SEA.size(); i++) {
			SEA.get(i).moveTo(at(r, way, front, ((i + 0.5) / PANELS - 0.5) * WIDTH));
		}
		Vec3 mid = at(r, way, front, 0);
		if (t % 6 == 0) {
			own(level, mid, SoundEvents.GENERIC_SPLASH, 3, 0.5F);
		}
		for (int i = -2; i <= 2; i++) {
			Vec3 foam = at(r, way, front + 0.8, i * WIDTH / 5);
			level.sendParticles(ParticleTypes.SPLASH, foam.x, foam.y + 0.3, foam.z, 6, 0.9, 0.3, 0.9, 0.2);
			level.sendParticles(ParticleTypes.CLOUD, foam.x, foam.y + HEIGHT * 0.9, foam.z, 1, 0.8, 0.2, 0.8, 0.02);
		}
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (p.isCreative() || p.isSpectator()) {
				continue;
			}
			Vec3 to = p.position().subtract(at(r, way, 0, 0));
			double along = to.x * way.x + to.z * way.z;
			double side = to.z * way.x - to.x * way.z;
			boolean inside = Math.abs(side) < WIDTH / 2 + 0.3 && to.y > -1 && to.y < HEIGHT * 0.8 && along < LENGTH;
			Integer since = CARRIED.get(p.getUUID());
			if (since == null && inside && Math.abs(along - front) < 1.6) {
				CARRIED.put(p.getUUID(), t);
				since = t;
				if (p.getHealth() > DAMAGE + 1) { // elle remmène les gens chez eux, elle ne les noie pas
					p.hurtServer(level, level.damageSources().generic(), DAMAGE);
				}
				p.sendOverlayMessage(Component.translatable("message.arcanum.harbour.caught").withStyle(ChatFormatting.AQUA));
			}
			if (since != null && t - since < CARRY && inside) {
				double behind = Math.clamp((front - along) * 0.3, -0.3, 0.5);
				p.setDeltaMovement(way.x * (SPEED + behind), 0.12, way.z * (SPEED + behind));
				p.fallDistance = 0;
				p.connection.send(new ClientboundSetEntityMotionPacket(p));
			}
		}
	}

	/** Le coffre et le registre des portes. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.ECLUSIERS;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (pos.equals(r.spot("coffre"))) {
			if (main) {
				Ruins.open(p, r, Spells.TIDAL_BORE, new ItemStack(WorldOre.TIDE_PEARL.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (main) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.eclusiers"), Component.translatable("book.arcanum.eclusiers.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
