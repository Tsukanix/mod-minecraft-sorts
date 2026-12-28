package com.tsukanix.arcanum.raid.boss;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.arena.ArenaTide;
import com.tsukanix.arcanum.arena.ForgePlan;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Ildric Vane, le Forgeron de magma. Son armure brûlante arrête presque tout : l'eau, la glace ou un bassin de trempe la
 * refroidit, un coup d'acier ou de force la brise. Ensuite la lave envahit la forge, puis il jette son armure et boit la lave.
 */
public final class MagmaBrain extends RaidBrain {
	/** Formes du modèle. */
	private static final int HOT = 1;
	private static final int COLD = 2;
	private static final int BARE = 3;

	private static final int MARKS = 5;
	/** Ce qu'il faut pour briser l'armure froide. */
	private static final int CRACKS = 6;
	private static final int COLD_TICKS = 200;
	private static final int BARE_TICKS = 240;
	private static final float LAVA_PHASE = 0.65F;
	private static final float LAST_PHASE = 0.3F;
	/** La lave : rayon couvert, temps d'annonce, temps en haut, temps entre deux montées. */
	private static final int FLOOD_RADIUS = 19;
	private static final int FLOOD_WARN = 120;
	private static final int FLOOD_STAY = 120;
	private static final int FLOOD_EVERY = 900;
	private static final int ISLAND = 3;
	/** Pose un bloc sans réveiller ses voisins : la lave ne coule pas. */
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;
	/** Un bassin se referme si un joueur s'y tient ce temps-là. */
	private static final int CLOSE_TICKS = 60;

	private final Vec3 home;
	private final List<Vec3> basins = MagmaRaid.feet(ForgePlan.BASINS);
	private final int[] closing = new int[ForgePlan.BASINS.size()];
	private final Set<BlockPos> flood = new HashSet<>();
	private int phase;
	private int marks;
	private int markedAt = -100;
	private int cracks;
	/** Fin de l'état froid ou nu. */
	private int until;
	private int attacks;
	private int floodAt;
	private float yaw;
	private Vec3 spot = Vec3.ZERO;
	private int drinking = -1;

	MagmaBrain(RaidCreature body, Raid raid) {
		super(body, raid);
		home = MagmaRaid.center(raid);
		marks = raid.choice == 1 ? 3 : 0; // la glace du wagonnet
		body.form(HOT);
		body.floor(LAVA_PHASE);
	}

	@Override
	public int phase() {
		return phase;
	}

	@Override
	public float taken(Vec3 from) {
		return switch (body.form()) {
			case HOT -> 0.2F;
			case COLD -> 0.6F;
			default -> phase == 2 ? 1 : 1.2F;
		};
	}

	// ------------------------------------------------------------------ l'armure

	@Override
	protected void struck(Element element) {
		if (body.form() == HOT && (element == Element.WATER || element == Element.FROST) && age - markedAt >= 8) {
			chill();
		} else if (body.form() == COLD) {
			cracks += element == Element.FORCE || element == Element.STEEL ? CRACKS : 1; // sans ces éléments, il faut insister
			if (cracks >= CRACKS) {
				shatter();
			}
		}
	}

	/** Une arme est de l'acier : sur sa fêlure, elle brise l'armure froide presque aussi bien qu'un sort. */
	@Override
	protected void blow(Entity by, boolean weak) {
		if (body.form() == COLD && (cracks += weak ? 3 : 1) >= CRACKS) {
			shatter();
		}
	}

	@Override
	protected boolean exposed() {
		return body.form() != HOT;
	}

	private void chill() {
		markedAt = age;
		marks++;
		sound(SoundEvents.FIRE_EXTINGUISH, 1.6F, 0.7F + marks * 0.08F);
		level.sendParticles(ParticleTypes.CLOUD, body.getX(), body.getY() + 2, body.getZ(), 24, 0.7, 1, 0.7, 0.06);
		if (marks >= MARKS) {
			body.form(COLD);
			until = age + COLD_TICKS;
			cracks = 0;
			raid.tell(Component.translatable("raid.arcanum.magma.cold").withStyle(ChatFormatting.AQUA));
		}
	}

	private void shatter() {
		body.form(BARE);
		until = age + BARE_TICKS;
		sound(SoundEvents.WITHER_BREAK_BLOCK, 1.4F, 1.3F);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xBFD8FF, 1.8F), true, true, body.getX(), body.getY() + 2, body.getZ(), 60, 0.8, 1.2, 0.8, 0.4);
		raid.tell(Component.translatable("raid.arcanum.magma.broken").withStyle(ChatFormatting.GOLD));
		if (!"flood".equals(current())) {
			stun(50);
		}
	}

	private void armour() {
		if (phase == 2) {
			return;
		}
		if (body.form() == HOT) {
			if (age % 10 == 0 && basins.stream().anyMatch(b -> flat(b, body.position()) < 3.4)) {
				chill(); // attiré dans un bassin de trempe
			}
			if (age % 8 == 0) {
				level.sendParticles(ParticleTypes.LAVA, body.getX(), body.getY() + 2, body.getZ(), 1, 0.6, 0.8, 0.6, 0);
			}
		} else if (age >= until && !busy()) {
			if (body.form() == COLD) {
				heat();
			} else {
				start(new Move("quench", 74, true, this::quench));
			}
		}
	}

	private void heat() {
		marks = 0;
		body.form(HOT);
		sound(SoundEvents.FIRECHARGE_USE, 1.6F, 0.5F);
	}

	/** Il plonge les bras dans le feu pour refaire son armure. */
	private void quench(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 70);
			raid.tell(Component.translatable("raid.arcanum.magma.quench").withStyle(ChatFormatting.YELLOW));
		}
		if (t < 70 && t % 5 == 0) {
			sound(SoundEvents.ANVIL_USE, 1, 0.6F + t * 0.008F);
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xFF7A2A, 1.8F), body.position().add(0, 0.3, 0), new Vec3(0, 1, 0), 4 - t * 0.04, 28, t * 0.1);
		} else if (t == 70) {
			heat();
		}
	}

	@Override
	protected void interrupted() {
		until = age + BARE_TICKS / 2 + 60; // l'armure attendra
		drinking = -1;
	}

	// ------------------------------------------------------------------ à chaque tick

	@Override
	protected void always() {
		armour();
		if (phase == 0 && body.atFloor()) {
			phase = 1;
			body.floor(LAST_PHASE);
			floodAt = age;
		} else if (phase == 1 && body.atFloor() && !"flood".equals(current()) && !"strip".equals(current())) {
			start(new Move("strip", 60, this::strip));
		}
		if (phase == 1 && age >= floodAt && !busy()) {
			floodAt = age + FLOOD_EVERY;
			start(new Move("flood", FLOOD_WARN + FLOOD_STAY + 30, this::flood));
		}
		if (phase == 2) {
			basins();
		}
	}

	/** Il jette son armure, et les bassins s'emplissent de lave. */
	private void strip(int t) {
		if (t == 0) {
			body.untouchable(true);
			body.gesture(RaidPose.SHIFT, 50);
			raid.tell(Component.translatable("raid.arcanum.magma.strip").withStyle(ChatFormatting.RED));
			sound(SoundEvents.RAVAGER_ROAR, 2, 0.5F);
		} else if (t == 40) {
			phase = 2;
			body.form(BARE);
			body.floor(0);
			body.untouchable(false);
			for (int i = 0; i < basins.size(); i++) {
				fill(i, Blocks.MAGMA_BLOCK.defaultBlockState());
			}
		}
	}

	/** Remplace l'eau d'un bassin (ou ce qu'on y a mis). */
	private void fill(int i, BlockState with) {
		BlockPos c = ForgePlan.BASINS.get(i);
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-3, -2, -3), c.offset(3, 0, 3))) {
			BlockState s = level.getBlockState(p);
			if (s.is(Blocks.WATER) || s.is(Blocks.MAGMA_BLOCK)) {
				level.setBlock(p, with, QUIET);
			}
		}
	}

	private void basins() {
		for (int i = 0; i < closing.length; i++) {
			if (closing[i] >= CLOSE_TICKS) {
				continue;
			}
			Vec3 b = basins.get(i);
			boolean here = drinking != i && raid.standing().stream().anyMatch(p -> flat(p.position(), b) < 3.2 && Math.abs(p.getY() - b.y) < 3);
			closing[i] = here ? closing[i] + 1 : Math.max(0, closing[i] - 1);
			if (closing[i] == CLOSE_TICKS) {
				fill(i, Blocks.PACKED_ICE.defaultBlockState());
				level.playSound(null, b.x, b.y, b.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 2, 0.6F);
				level.sendParticles(ParticleTypes.CLOUD, b.x, b.y + 0.5, b.z, 50, 1.4, 0.4, 1.4, 0.08);
			} else if (age % 6 == 0) {
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, here ? 0x9CE0FF : 0xFF5A1A, 1.6F), b.add(0, 0.4, 0), new Vec3(0, 1, 0), 3, 24, age * 0.03);
			}
		}
	}

	private int openBasin() {
		int best = -1;
		for (int i = 0; i < closing.length; i++) {
			if (closing[i] < CLOSE_TICKS && (best < 0 || flat(basins.get(i), body.position()) < flat(basins.get(best), body.position()))) {
				best = i;
			}
		}
		return best;
	}

	// ------------------------------------------------------------------ la lave

	private static Vec3[] islands(Vec3 home) {
		return new Vec3[] {home.add(10, 0, 0), home.add(-10, 0, 0), home.add(0, 0, 10), home.add(0, 0, -10)};
	}

	private boolean island(BlockPos p) {
		for (Vec3 i : islands(home)) {
			if (Math.hypot(p.getX() + 0.5 - i.x, p.getZ() + 0.5 - i.z) <= ISLAND) {
				return true;
			}
		}
		return false;
	}

	/** La lave couvre la scène, sauf quatre îlots blancs. Pendant ce temps il ne bouge pas : on peut le frapper de loin. */
	private void flood(int t) {
		int stay = FLOOD_WARN + FLOOD_STAY;
		if (t == 0) {
			sound(SoundEvents.BELL_RESONATE, 3, 0.5F);
			body.gesture(RaidPose.CALL, FLOOD_WARN);
			raid.tell(Component.translatable("raid.arcanum.magma.flood").withStyle(ChatFormatting.RED));
			raid.title(Component.translatable("raid.arcanum.magma.flood.title").withStyle(ChatFormatting.RED), Component.translatable("raid.arcanum.magma.flood.sub"));
			ArenaTide.raise(level, 3, FLOOD_STAY, true); // toute la forge monte autour
			cells(0, FLOOD_RADIUS + 1, true, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
		}
		if (t < FLOOD_WARN) {
			if (t % 20 == 0) {
				sound(SoundEvents.BELL_RESONATE, 2, 0.6F + t * 0.003F);
			}
			if (t % 5 == 0) {
				double r = FLOOD_RADIUS * (1 - (t % 40) / 40.0);
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xFF4A12, 2.2F), home.add(0, 0.3, 0), new Vec3(0, 1, 0), r, 60, 0);
				for (Vec3 i : islands(home)) {
					ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFFFFF, 1.6F), i.add(0, 0.8, 0), new Vec3(0, 1, 0), ISLAND, 18, t * 0.03);
				}
			}
		} else if (t < FLOOD_WARN + FLOOD_RADIUS + 1) { // du bord vers le milieu, un anneau par tick
			int r = FLOOD_RADIUS - (t - FLOOD_WARN);
			cells(r, r + 1, false, Blocks.LAVA.defaultBlockState());
			if (t % 5 == 0) {
				sound(SoundEvents.LAVA_EXTINGUISH, 1.5F, 0.5F);
			}
		} else if (t >= stay && t < stay + FLOOD_RADIUS + 1) {
			int r = t - stay;
			flood.removeIf(p -> {
				boolean now = Math.hypot(p.getX() + 0.5 - home.x, p.getZ() + 0.5 - home.z) < r + 1;
				if (now) {
					level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
				}
				return now;
			});
		}
		if (t == stay + FLOOD_RADIUS + 1) {
			drain();
		}
	}

	/** Pose {@code state} au ras du sol dans l'anneau [from, to[, sur les îlots ou partout ailleurs ; seul l'air est remplacé. */
	private void cells(int from, int to, boolean islands, BlockState state) {
		int x0 = (int) Math.floor(home.x);
		int z0 = (int) Math.floor(home.z);
		for (int x = -to; x <= to; x++) {
			for (int z = -to; z <= to; z++) {
				double r = Math.hypot(x, z);
				BlockPos p = new BlockPos(x0 + x, (int) home.y, z0 + z);
				if (r < from || r >= to || island(p) != islands || !level.getBlockState(p).isAir()) {
					continue;
				}
				if (islands && raid.players().stream().anyMatch(o -> o.getBoundingBox().intersects(new AABB(p)))) {
					continue;
				}
				level.setBlock(p, state, QUIET);
				flood.add(p);
			}
		}
	}

	private void drain() {
		flood.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET));
		flood.clear();
	}

	@Override
	protected void gone() {
		drain();
	}

	// ------------------------------------------------------------------ choisir

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null || age < 40) {
			return;
		}
		double d = flat(target.position(), body.position());
		int wait = phase == 2 ? 14 : 24;
		if (d > 3.4) {
			walk(target.position(), phase == 2 ? 1.15 : 0.9);
		} else {
			face(yawTo(target.position()));
		}
		if (rest < wait) {
			return;
		}
		int pick = attacks % 5;
		if (phase == 2 && pick == 4 && body.left() < 0.28F && openBasin() >= 0) {
			attacks++;
			drinking = openBasin();
			start(new Move("drink", 170, true, this::drink));
		} else if (pick == 1) {
			attacks++;
			start(new Move("slag", 44, this::slag));
		} else if (pick == 3) {
			attacks++;
			aim(target);
			start(new Move("flow", 64, this::flow));
		} else if (d <= 5) {
			attacks++;
			aim(target);
			start(attacks % 2 == 0 ? new Move("swing", 40, this::swing) : new Move("anvil", 52, this::anvil));
		} else if (rest > 90) {
			attacks++; // la cible reste loin : il passe à une attaque à distance
		}
	}

	private void aim(ServerPlayer target) {
		yaw = yawTo(target.position());
		face(yaw);
	}

	// ------------------------------------------------------------------ attaques

	private void embers(Vec3 at, double radius, int n) {
		level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.4, at.z, n, radius * 0.4, 0.2, radius * 0.4, 0.06);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFB04A, 1.5F), true, true, at.x, at.y + 0.5, at.z, n, radius * 0.3, 0.3, radius * 0.3, 0.25);
	}

	/** Le grand coup : le cœur du cercle écrase, l'onde autour se saute. */
	private void anvil(int t) {
		if (t == 0) {
			spot = body.position().add(Vec3.directionFromRotation(0, yaw).scale(2.5));
			body.gesture(RaidPose.SLAM_READY, 28);
			dangerDisc(spot, 6, 28);
		} else if (t == 28) {
			body.gesture(RaidPose.SLAM, 16);
			sound(SoundEvents.ANVIL_LAND, 2, 0.5F);
			embers(spot, 5, 40);
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xFF8A3A, 2), spot.add(0, 0.3, 0), new Vec3(0, 1, 0), 6, 40, 0);
			hitDisc(spot, 3, 14, 1, false);
			for (ServerPlayer p : raid.standing()) {
				double d = flat(p.position(), spot);
				if (d > 3.3 && d <= 6.3 && p.getY() - spot.y < 0.6 && p.getY() - spot.y > -3) {
					raid.hit(body, p, 9, p.position().subtract(spot), 1);
				}
			}
		}
	}

	private void swing(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLASH_READY, 20);
			dangerLane(yaw, 6, 5.5, 20);
		} else if (t == 20) {
			body.gesture(RaidPose.SLASH, 12);
			sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.5F);
			hitLane(yaw, 6, 5.5, 10, 0.9);
		}
	}

	/** Cinq gouttes de métal, sur les joueurs puis au hasard autour d'eux. */
	private void slag(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLAM_READY, 14);
			sound(SoundEvents.BLAZE_SHOOT.value(), 1.6F, 0.6F);
		} else if (t == 14) {
			body.gesture(RaidPose.SLAM, 12);
			List<ServerPlayer> all = raid.standing();
			for (int i = 0; i < Math.max(5, all.size() + 2) && !all.isEmpty(); i++) {
				Vec3 at = all.get(i % all.size()).position();
				if (i >= all.size()) {
					at = at.add(body.getRandom().nextInt(13) - 6, 0, body.getRandom().nextInt(13) - 6);
				}
				drop(at, 2.6, 8, 24, p -> {
					embers(p, 2.6, 22);
					level.playSound(null, p.x, p.y, p.z, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 1.6F, 0.6F);
				});
			}
		}
	}

	/** Une coulée droite : monter d'un bloc suffit. */
	private void flow(int t) {
		Vec3 dir = Vec3.directionFromRotation(0, yaw);
		if (t == 0) {
			body.gesture(RaidPose.THRUST_READY, 40);
			dangerLane(yaw, 18, 3, 40);
		} else if (t == 40) {
			body.gesture(RaidPose.THRUST, 14);
			sound(SoundEvents.LAVA_EXTINGUISH, 2, 0.5F);
		}
		if (t >= 40 && t < 58) {
			Vec3 p = body.position().add(dir.scale(t - 39));
			level.sendParticles(ParticleTypes.LAVA, p.x, p.y + 0.2, p.z, 6, 0.8, 0.1, 0.8, 0);
			level.sendParticles(ParticleTypes.FLAME, p.x, p.y + 0.2, p.z, 12, 0.8, 0.1, 0.8, 0.02);
			for (ServerPlayer o : raid.standing()) {
				if (flat(o.position(), p) <= 1.9 && Math.abs(o.getY() - body.getY()) < 0.9 && raid.hit(body, o, 11, dir, 0.5)) {
					o.igniteForSeconds(2);
				}
			}
		}
	}

	/** Il marche au bassin le plus proche et boit la lave : un peu de vie tous les quarts de seconde. */
	private void drink(int t) {
		if (drinking < 0 || closing[drinking] >= CLOSE_TICKS) {
			drinking = -1;
			end();
			return;
		}
		Vec3 b = basins.get(drinking);
		if (t == 0) {
			raid.tell(Component.translatable("raid.arcanum.magma.drink").withStyle(ChatFormatting.YELLOW));
		}
		if (flat(b, body.position()) > 3.2) {
			if (t < 100) {
				walk(b, 1.2);
			} else {
				drinking = -1;
				end();
			}
			return;
		}
		body.getNavigation().stop();
		if (body.gesture() != RaidPose.STUNNED) {
			body.gesture(RaidPose.STUNNED, 170 - t); // penché sur la lave
		}
		if (t % 5 == 0) {
			body.setHealth(Math.min(body.getMaxHealth() * LAST_PHASE, body.getHealth() + body.getMaxHealth() * 0.003F));
			sound(SoundEvents.HONEY_DRINK.value(), 1.4F, 0.5F);
			level.sendParticles(ParticleTypes.LAVA, body.getX(), body.getY() + 1, body.getZ(), 3, 0.6, 0.4, 0.6, 0);
		}
		if (t >= 168) {
			drinking = -1;
		}
	}
}
