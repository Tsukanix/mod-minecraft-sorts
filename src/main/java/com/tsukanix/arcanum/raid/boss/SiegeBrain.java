package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Odon Brack, le Maître des engins. Dans sa tour roulante, il est intouchable tant que ses trois roues tiennent ; à pied, son
 * armure n'a qu'une faiblesse, le dos ; enfin la tour s'effondre et coupe la cour en deux.
 */
public final class SiegeBrain extends RaidBrain {
	private static final int TOWER = 0;
	private static final int FOOT = 1;
	private static final int RUBBLE = 2;
	/** Part de vie perdue par roue, et seuil de la dernière phase. */
	private static final float WHEEL = 0.08F;
	private static final float LAST = 0.35F;
	private static final float[][] WHEELS = {{2.6F, 1.6F}, {-2.6F, 1.6F}, {0, -3}};
	/** Débris : demi-longueur du mur, passages, et temps avant de le reposer (la carte se répare toute seule). */
	private static final int RUBBLE_HALF = 22;
	private static final int RUBBLE_EVERY = 280;

	private record Falling(Vec3 at, double radius, float damage, int when) {
	}

	private final RaidCreature[] wheels = new RaidCreature[WHEELS.length];
	private final List<Falling> falling = new ArrayList<>();
	private final Vec3 home;
	private int phase = TOWER;
	private int attacks;
	private float yaw;
	private Vec3 spot = Vec3.ZERO;
	private int rubbleAt;
	/** Roues de rechange : il ne répare pas sans fin. */
	private int spares = 2;

	SiegeBrain(RaidCreature body, Raid raid) {
		super(body, raid);
		home = Vec3.atBottomCenterOf(raid.map().plan.stage());
		body.untouchable(true);
		body.floor(LAST);
	}

	@Override
	public int phase() {
		return phase;
	}

	/** Son armure ne laisse passer un vrai coup que dans le dos. */
	@Override
	public float taken(Vec3 from) {
		if (phase != FOOT) {
			return 1;
		}
		Vec3 facing = Vec3.directionFromRotation(0, body.yBodyRot);
		Vec3 to = from.subtract(body.position()).multiply(1, 0, 1).normalize();
		return facing.dot(to) < -0.25 ? 1.3F : raid.players().size() == 1 ? 0.65F : 0.35F; // seul, personne n'attire son regard
	}

	// ------------------------------------------------------------------ à chaque tick

	@Override
	protected void always() {
		for (int i = falling.size() - 1; i >= 0; i--) {
			Falling f = falling.get(i);
			if (age == f.when - 8) {
				ParticleShapes.sphere(level, new DustParticleOptions(0x5A5048, 2F), f.at.add(0, 7, 0), 0.8, 14);
			} else if (age >= f.when) {
				falling.remove(i);
				land(f);
			}
		}
		if (raid.choice != 0 && age % 170 == 0) { // les engins laissés debout
			ServerPlayer p = random();
			if (p != null) {
				drop(p.position(), 4, 10, 44);
				raid.tell(Component.translatable("raid.arcanum.siege.engine_fires").withStyle(ChatFormatting.GRAY));
			}
		}
		if (phase == TOWER) {
			wheels();
		} else if (phase == FOOT && body.atFloor() && !"collapse".equals(current())) {
			start(new Move("collapse", 70, this::collapse));
		} else if (phase == RUBBLE && age >= rubbleAt) {
			rubble();
		}
	}

	private void wheels() {
		int broken = 0;
		for (int i = 0; i < wheels.length; i++) {
			if (wheels[i] == null && age == 1) {
				wheels[i] = wheel();
			}
			RaidCreature w = wheels[i];
			if (w == null || w.isDeadOrDying() || w.isRemoved()) {
				broken++;
				continue;
			}
			Vec3 at = place(i);
			w.snapTo(at.x, at.y, at.z, body.getYRot() + (i == 2 ? 90 : 0), 0);
		}
		if (age > 5) {
			float left = 1 - WHEEL * broken;
			body.setHealth(body.getMaxHealth() * left);
			if (broken == wheels.length && !"fall".equals(current())) {
				start(new Move("fall", 60, this::leaveTower));
			}
		}
	}

	private @Nullable RaidCreature wheel() {
		return raid.spawn("wheel", body.position(), 230, true, 1.5, Loose::new);
	}

	/** Une roue ne fait rien d'elle-même. */
	private static final class Loose extends RaidBrain {
		Loose(RaidCreature body, Raid raid) {
			super(body, raid);
		}

		@Override
		protected void idle() {
		}
	}

	private Vec3 place(int i) {
		double a = Math.toRadians(body.getYRot());
		double x = WHEELS[i][0];
		double z = WHEELS[i][1];
		return body.position().add(x * Math.cos(a) - z * Math.sin(a), 0, x * Math.sin(a) + z * Math.cos(a));
	}

	private void leaveTower(int t) {
		if (t == 0) {
			sound(SoundEvents.WITHER_BREAK_BLOCK, 2, 0.6F);
			raid.tell(Component.translatable("raid.arcanum.siege.foot").withStyle(ChatFormatting.GOLD));
			body.gesture(RaidPose.STUNNED, 30);
		} else if (t == 30) {
			splinters(body.position(), 60);
			phase = FOOT;
			body.shape("siegewright", 1.45);
			body.form(1);
			body.gesture(RaidPose.SHIFT, 28);
		} else if (t == 60) {
			body.untouchable(false);
		}
	}

	private void collapse(int t) {
		if (t == 0) {
			body.untouchable(true);
			body.gesture(RaidPose.CALL, 60);
			raid.tell(Component.translatable("raid.arcanum.siege.rubble").withStyle(ChatFormatting.RED));
			for (int z = -RUBBLE_HALF; z <= RUBBLE_HALF; z += 5) {
				drop(home.add(0, 0, z), 3, 12, 50);
			}
		} else if (t == 50) {
			phase = RUBBLE;
			rubble();
			body.floor(0);
			body.untouchable(false);
		}
	}

	/** Le mur de débris au milieu de la cour, avec deux passages. Seul le vide est rempli. */
	private void rubble() {
		rubbleAt = age + RUBBLE_EVERY;
		int x = (int) Math.floor(home.x);
		int cz = (int) Math.floor(home.z);
		for (int z = -RUBBLE_HALF; z <= RUBBLE_HALF; z++) {
			if (Math.abs(Math.abs(z) - 11) <= 2) {
				continue;
			}
			int high = 2 + Math.floorMod(z * 31 + 7, 3);
			for (int dx = 0; dx < 2; dx++) {
				for (int y = 0; y < high - dx; y++) {
					BlockPos p = new BlockPos(x + dx, (int) home.y + y, cz + z);
					if (level.getBlockState(p).isAir() && raid.players().stream().noneMatch(o -> o.getBoundingBox().inflate(0.3).intersects(new AABB(p)))) {
						level.setBlock(p, (Math.floorMod(z + y * 3, 4) == 0 ? Blocks.STRIPPED_SPRUCE_WOOD : Math.floorMod(z + y, 3) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.COBBLESTONE)
							.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ choisir

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null) {
			return;
		}
		if (age < 40) {
			return;
		}
		double d = flat(target.position(), body.position());
		int wait = phase == TOWER ? 34 : 24;
		if (phase == TOWER) {
			walk(target.position(), 0.45);
			if (rest < wait) {
				return;
			}
			int pick = attacks++ % 5;
			if (pick == 4 && spares > 0 && Arrays.stream(wheels).anyMatch(w -> w == null || w.isDeadOrDying() || w.isRemoved())) {
				start(new Move("repair", 84, true, this::repair));
			} else if (pick % 2 == 0) {
				start(new Move("boulders", 60, this::boulders));
			} else if (pick == 1) {
				start(new Move("bolts", 46, this::bolts));
			} else {
				aim(target);
				start(new Move("ram", 80, this::ram));
			}
			return;
		}
		if (phase == RUBBLE && rest >= wait && attacks % 4 == 3) {
			attacks++;
			start(new Move("leap", 60, this::leap));
		} else if (rest >= wait && attacks % 4 == 2) {
			attacks++;
			spot = target.position();
			start(new Move("oil", 60, this::oil));
		} else if (d > 5) {
			walk(target.position(), 0.95);
		} else if (rest >= wait) {
			attacks++;
			aim(target);
			start(attacks % 2 == 0 ? new Move("hammer", 54, this::hammer) : new Move("sweep", 40, this::sweep));
		}
	}

	private void aim(ServerPlayer target) {
		yaw = yawTo(target.position());
		face(yaw);
	}

	// ------------------------------------------------------------------ attaques

	/** Quelque chose tombe ici dans {@code ticks} : zone annoncée, puis choc. */
	private void drop(Vec3 at, double radius, float damage, int ticks) {
		dangerDisc(at, radius, ticks);
		falling.add(new Falling(at, radius, damage, age + ticks));
	}

	private void land(Falling f) {
		level.playSound(null, f.at.x, f.at.y, f.at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6F, 0.7F);
		splinters(f.at, 30);
		ParticleShapes.circle(level, new DustParticleOptions(0x8A7F70, 2.2F), f.at.add(0, 0.4, 0), new Vec3(0, 1, 0), f.radius * 0.8, 20, 0);
		hitDisc(f.at, f.radius, f.damage, 0.9, false);
	}

	private void splinters(Vec3 at, int n) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()), at.x, at.y + 0.5, at.z, n, 1.2, 0.5, 1.2, 0.2);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), at.x, at.y + 1, at.z, n / 2, 1, 0.7, 1, 0.2);
	}

	private void boulders(int t) {
		if (t == 0) {
			sound(SoundEvents.CROSSBOW_LOADING_END.value(), 2, 0.5F);
			raid.standing().forEach(p -> drop(p.position(), 5, 11, 40));
		} else if (t == 20) {
			ServerPlayer p = random();
			if (p != null) {
				drop(p.position().add(p.getDeltaMovement().multiply(14, 0, 14)), 5, 8, 40); // les deux ensemble ne tuent pas un joueur en pleine forme
			}
		}
	}

	/** Des carreaux partout où la tour voit : un mur, un débris, et l'on est à l'abri. */
	private void bolts(int t) {
		Vec3 slit = body.position().add(0, 5, 0);
		if (t == 0) {
			sound(SoundEvents.CROSSBOW_LOADING_START.value(), 2, 0.7F);
			dangerDisc(body.position(), 16, 30);
		} else if (t < 30 && t % 5 == 0) {
			ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xFF7A3A, 1.8F), slit, 0.5, 10);
		} else if (t >= 30 && t % 5 == 0) {
			sound(SoundEvents.CROSSBOW_SHOOT, 1.6F, 0.8F);
			for (ServerPlayer p : raid.standing()) {
				if (flat(p.position(), body.position()) <= 16 && sees(slit, p)) {
					raid.hit(body, p, 5, p.position().subtract(slit), 0.1);
					streak(slit, p.getEyePosition());
				}
			}
		}
	}

	private boolean sees(Vec3 from, ServerPlayer p) {
		return level.clip(new ClipContext(from, p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body)).getType() == HitResult.Type.MISS;
	}

	private void streak(Vec3 a, Vec3 b) {
		for (int i = 0; i < 10; i++) {
			Vec3 p = a.lerp(b, i / 10.0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFE3A0, 0.9F), true, true, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
	}

	private void ram(int t) {
		if (t == 0) {
			dangerLane(yaw, 20, 5, 36);
			sound(SoundEvents.RAVAGER_ROAR, 1.6F, 0.6F);
		} else if (t > 36 && t <= 56) {
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			body.launch(new Vec3(dir.x * 0.9, 0, dir.z * 0.9));
			if (t % 4 == 0) {
				hitLane(yaw, 4, 5, 14, 1.3);
				splinters(body.position(), 6);
			}
			if (body.horizontalCollision || raid.map().plan.outside(body.getX() + dir.x * 5, body.getZ() + dir.z * 5) > -2) {
				body.launch(Vec3.ZERO);
				sound(SoundEvents.ANVIL_LAND, 2, 0.5F);
				end();
			}
		} else if (t == 57) {
			body.launch(Vec3.ZERO);
		}
	}

	private void repair(int t) {
		if (t == 0) {
			raid.tell(Component.translatable("raid.arcanum.siege.repair").withStyle(ChatFormatting.YELLOW));
		}
		if (t < 80 && t % 10 == 0) {
			sound(SoundEvents.ANVIL_USE, 1.4F, 0.9F + t * 0.005F);
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFC84A, 1.6F), body.position().add(0, 0.3, 0), new Vec3(0, 1, 0), 5, 32, t * 0.05);
		} else if (t == 80) {
			for (int i = 0; i < wheels.length; i++) {
				if (wheels[i] == null || wheels[i].isDeadOrDying() || wheels[i].isRemoved()) {
					wheels[i] = wheel();
					if (wheels[i] != null) {
						wheels[i].setHealth(wheels[i].getMaxHealth() / 2);
					}
					spares--;
					break;
				}
			}
		}
	}

	private void hammer(int t) {
		if (t == 0) {
			spot = body.position().add(Vec3.directionFromRotation(0, yaw).scale(2.5));
			body.gesture(RaidPose.SLAM_READY, 28);
			dangerDisc(spot, 5, 28);
		} else if (t == 28) {
			body.gesture(RaidPose.SLAM, 16);
			sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.7F);
			splinters(spot, 24);
			hitDisc(spot, 5, 15, 1.1, false);
		}
	}

	private void sweep(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLASH_READY, 20);
			dangerLane(yaw, 5.5, 5, 20);
		} else if (t == 20) {
			body.gesture(RaidPose.SLASH, 12);
			sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.6F);
			hitLane(yaw, 5.5, 5, 10, 0.8);
		}
	}

	/** L'huile s'étale (3 s), la torche suit, et le sol brûle un moment. */
	private void oil(int t) {
		if (t == 0) {
			body.gesture(RaidPose.AIM, 24);
			dangerDisc(spot, 5, 60);
		} else if (t == 24) {
			body.gesture(RaidPose.SHOOT, 14);
			sound(SoundEvents.SPLASH_POTION_BREAK, 1.6F, 0.6F);
		}
		if (t < 56 && t % 6 == 0) {
			for (double r = 1; r < 5; r += 1.2) {
				ParticleShapes.circle(level, new DustParticleOptions(0x1C1510, 1.8F), spot.add(0, 0.15, 0), new Vec3(0, 1, 0), r, (int) (r * 6), t * 0.1);
			}
		} else if (t == 60) {
			sound(SoundEvents.FIRECHARGE_USE, 2, 0.8F);
			level.sendParticles(ParticleTypes.FLAME, spot.x, spot.y + 0.5, spot.z, 90, 2.4, 0.5, 2.4, 0.04);
			hitDisc(spot, 5, 14, 0.3, false);
		}
	}

	/** Il saute par-dessus les débris et retombe sur l'autre moitié de la cour. */
	private void leap(int t) {
		if (t == 0) {
			ServerPlayer p = random();
			double side = body.getX() < home.x ? 1 : -1;
			double z = p == null ? home.z : Math.clamp(p.getZ(), home.z - 18, home.z + 18);
			spot = new Vec3(home.x + side * 9, home.y, z);
			face(yawTo(spot));
			body.gesture(RaidPose.SLAM_READY, 30);
			dangerDisc(spot, 5.5, 44);
		} else if (t == 30) {
			Vec3 d = spot.subtract(body.position());
			body.launch(new Vec3(d.x / 14, 0.62, d.z / 14));
		} else if (t > 30 && t < 44) {
			Vec3 d = spot.subtract(body.position());
			int left = 45 - t;
			body.launch(new Vec3(d.x / left, body.getDeltaMovement().y, d.z / left));
		} else if (t == 44) {
			body.launch(Vec3.ZERO);
			body.gesture(RaidPose.SLAM, 14);
			sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.6F);
			splinters(body.position(), 30);
			hitDisc(spot, 5.5, 15, 1.2, false);
		}
	}
}
