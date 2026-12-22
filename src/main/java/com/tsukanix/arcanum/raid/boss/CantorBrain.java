package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.arena.ArenaTide;
import com.tsukanix.arcanum.arena.CathedralPlan;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Sébille Morn, la Chantre des abysses. Elle flotte au-dessus de la nef. Une note tenue jusqu'au bout fait monter l'eau : il faut
 * la couper. À la fin tout est noyé ; briser les vitraux fait redescendre l'eau, et des colonnes de bulles rendent l'air.
 */
public final class CantorBrain extends RaidBrain {
	static final double HOVER = 2.2;
	private static final float SECOND = 0.66F;
	private static final float THIRD = 0.33F;
	private static final int SHALLOW = 1;
	private static final int WAIST = 2;
	private static final int DEEP = 3;
	private static final int NAVE = 21;
	private static final int BLUE = 0x5AC8E8;

	private final Vec3 home;
	private final List<RaidCreature> windows = new ArrayList<>();
	private int phase;
	private int water;
	private int attacks;
	private int dark;
	private float yaw;
	private Vec3 goal;

	CantorBrain(RaidCreature body, Raid raid) {
		super(body, raid);
		home = MagmaRaid.center(raid);
		goal = body.position();
		body.setNoGravity(true);
		body.floor(SECOND);
	}

	@Override
	public int phase() {
		return phase;
	}

	@Override
	protected void gone() {
		if (water > 0) {
			ArenaTide.lower(level);
		}
	}

	/** Un vitrail : il ne fait rien, il attend d'être brisé. */
	private static final class Window extends RaidBrain {
		Window(RaidCreature body, Raid raid) {
			super(body, raid);
			body.setNoGravity(true);
		}

		@Override
		protected void always() {
			body.launch(Vec3.ZERO);
		}

		@Override
		protected void idle() {
		}
	}

	/** Une bulle de noyade : elle emporte un joueur et lui prend son souffle, jusqu'à ce que quelqu'un la crève. */
	private static final class Bubble extends RaidBrain {
		private final ServerPlayer held;

		Bubble(RaidCreature body, Raid raid, ServerPlayer held) {
			super(body, raid);
			this.held = held;
			body.setNoGravity(true);
		}

		@Override
		protected void idle() {
			if (age > 100 || !raid.standing().contains(held)) {
				body.discard();
				return;
			}
			body.launch(new Vec3(0, age < 30 ? 0.05 : 0, 0));
			Vec3 pull = body.position().add(0, 0.3, 0).subtract(held.position());
			held.setDeltaMovement(pull.scale(pull.length() > 6 ? 0 : 0.35));
			held.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(held));
			held.resetFallDistance();
			if (age % 20 == 0) {
				raid.hit(body, held, 3, Vec3.ZERO, 0);
			}
			if (age % 4 == 0) {
				level.sendParticles(ParticleTypes.BUBBLE_POP, body.getX(), body.getY() + 1, body.getZ(), 5, 0.7, 0.7, 0.7, 0.02);
			}
		}
	}

	private void tide(int step) {
		if (step == water) {
			return;
		}
		boolean up = step > water;
		water = step;
		if (step == 0) {
			ArenaTide.lower(level);
		} else {
			ArenaTide.raise(level, step, CantorRaid.STAY, true);
		}
		raid.tell(Component.translatable(up ? "raid.arcanum.cantor.rise" : "raid.arcanum.cantor.fall").withStyle(up ? ChatFormatting.RED : ChatFormatting.AQUA));
	}

	// ------------------------------------------------------------------ à chaque tick

	@Override
	protected void always() {
		// Elle dérive lentement vers son prochain pilier.
		Vec3 way = goal.add(0, Math.sin(age * 0.05) * 0.4, 0).subtract(body.position());
		body.launch(way.length() < 0.05 ? Vec3.ZERO : way.normalize().scale(Math.min(0.16, way.length() * 0.1)));
		if (phase == 0 && body.atFloor()) {
			phase = 1;
			body.floor(THIRD);
			tide(SHALLOW);
			raid.tell(Component.translatable("raid.arcanum.cantor.second").withStyle(ChatFormatting.YELLOW));
		} else if (phase == 1 && body.atFloor() && !"drown".equals(current())) {
			start(new Move("drown", 70, this::drown));
		}
		if (phase == 2) {
			glass();
		}
		if (water >= WAIST) {
			air();
		}
	}

	private void drown(int t) {
		if (t == 0) {
			body.untouchable(true);
			body.gesture(RaidPose.CALL, 66);
			raid.tell(Component.translatable("raid.arcanum.cantor.third").withStyle(ChatFormatting.LIGHT_PURPLE));
			sound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.4F, 0.7F);
			tide(DEEP);
		} else if (t == 60) {
			phase = 2;
			body.floor(0);
			body.untouchable(false);
			for (var w : CathedralPlan.WINDOWS) {
				RaidCreature c = raid.spawn("stained_glass", Vec3.atBottomCenterOf(w), 110, true, 1.6, Window::new);
				if (c != null) {
					c.setGlowingTag(true);
					windows.add(c);
				}
			}
		}
	}

	/** Chaque paire de vitraux brisée fait baisser l'eau d'un cran. */
	private void glass() {
		windows.removeIf(c -> {
			if (!c.isDeadOrDying() && !c.isRemoved()) {
				return false;
			}
			level.playSound(null, c.getX(), c.getY(), c.getZ(), SoundEvents.DECORATED_POT_SHATTER.value(), SoundSource.HOSTILE, 3, 0.6F);
			return true;
		});
		tide(windows.isEmpty() ? SHALLOW : windows.size() <= CathedralPlan.WINDOWS.size() / 2 ? WAIST : DEEP);
	}

	/** Les colonnes de bulles, au pied des piliers : y passer rend tout son souffle. */
	private void air() {
		for (var a : CathedralPlan.AIR_SPOTS) {
			Vec3 at = Vec3.atBottomCenterOf(a);
			if (age % 3 == 0) {
				level.sendParticles(ParticleTypes.BUBBLE, true, true, at.x, at.y + 0.3, at.z, 8, 0.7, 0.2, 0.7, 0.1);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xE8FCFF, 1.6F), true, true, at.x, at.y + 3, at.z, 3, 0.5, 2.4, 0.5, 0.01);
			}
			for (ServerPlayer p : raid.standing()) {
				if (flat(p.position(), at) < 2.6) {
					p.setAirSupply(p.getMaxAirSupply());
				}
			}
		}
	}

	// ------------------------------------------------------------------ choisir

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null || age < 40) {
			return;
		}
		face(yawTo(target.position()));
		if (rest == 1) {
			double a = body.getRandom().nextDouble() * Math.PI * 2;
			goal = home.add(Math.cos(a) * 6, HOVER + (water == DEEP ? 2 : 0), Math.sin(a) * 6);
		}
		if (rest < (phase == 2 ? 20 : 30)) {
			return;
		}
		switch (attacks++ % 5) {
			case 0 -> start(new Move("columns", 60, this::columns));
			case 1 -> start(new Move("note", 74, true, this::note));
			case 2 -> start(new Move("echo", 66, this::echo));
			case 3 -> start(water >= WAIST ? new Move("columns", 60, this::columns) : new Move("surge", 80, this::surge));
			default -> start(new Move("bubble", 50, this::bubble));
		}
	}

	// ------------------------------------------------------------------ attaques

	/** La note tenue : si personne ne la coupe, l'eau monte (et elle se soigne un peu quand tout est déjà noyé). */
	private void note(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 70);
			raid.tell(Component.translatable("raid.arcanum.cantor.note").withStyle(ChatFormatting.YELLOW));
		}
		if (t < 70 && t % 5 == 0) {
			sound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 2.4F, 0.6F + t * 0.008F);
			sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.5F + t * 0.008F);
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xC8F4FF, 2.2F), body.position().add(0, 1.5, 0), new Vec3(0, 1, 0), 1.5 + t % 20 * 0.35, 30, t * 0.04);
		} else if (t == 70) {
			for (ServerPlayer p : raid.standing()) {
				raid.hit(body, p, 6, Vec3.ZERO, 0);
			}
			if (phase == 2) {
				body.setHealth(Math.min(body.getMaxHealth() * THIRD, body.getHealth() + body.getMaxHealth() * 0.03F));
			} else {
				tide(Math.min(phase == 0 ? SHALLOW : WAIST, water + 1));
			}
		}
	}

	@Override
	protected void interrupted() {
		sound(SoundEvents.DECORATED_POT_SHATTER.value(), 2, 0.5F);
		if (phase < 2 && water > phase) {
			tide(phase);
		}
	}

	/** Une vague traverse la nef : un pilier entre elle et toi suffit, ou un banc sous tes pieds. */
	private void surge(int t) {
		if (t == 0) {
			yaw = body.getRandom().nextInt(4) * 90;
			body.gesture(RaidPose.SLASH_READY, 40);
			Vec3 from = home.subtract(Vec3.directionFromRotation(0, yaw).scale(NAVE));
			Danger.lane(level, from, NAVE * 2, NAVE * 2, yaw, 40, body);
			raid.tell(Component.translatable("raid.arcanum.cantor.surge").withStyle(ChatFormatting.YELLOW));
			sound(SoundEvents.CONDUIT_DEACTIVATE, 3, 0.6F);
		}
		if (t < 40) {
			return;
		}
		if (t == 40) {
			body.gesture(RaidPose.SLASH, 16);
			sound(SoundEvents.GENERIC_SPLASH, 3, 0.5F);
		}
		Vec3 dir = Vec3.directionFromRotation(0, yaw);
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		double at = -NAVE + (t - 40) * 1.4;
		if (at > NAVE) {
			return;
		}
		for (int i = -NAVE; i <= NAVE; i += 2) {
			Vec3 p = home.add(dir.scale(at)).add(side.scale(i));
			level.sendParticles(ParticleTypes.SPLASH, true, true, p.x, p.y + 1, p.z, 5, 0.8, 0.8, 0.4, 0.2);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, BLUE, 2.6F), true, true, p.x, p.y + 1.2, p.z, 2, 0.8, 0.6, 0.3, 0);
		}
		for (ServerPlayer p : raid.standing()) {
			double along = p.position().subtract(home).dot(dir);
			if (Math.abs(along - at) > 0.75 || p.getY() - home.y > 0.8 || p.getY() - home.y < -2) {
				continue;
			}
			Vec3 chest = p.position().add(0, 1, 0);
			boolean hidden = level.clip(new ClipContext(chest, chest.subtract(dir.scale(4)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS;
			if (!hidden) {
				raid.hit(body, p, 11, dir, 1.4);
			}
		}
	}

	/** Des colonnes d'eau sous les pieds : trois salves. */
	private void columns(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLAM_READY, 24);
		}
		if (t % 14 == 0 && t < 42) {
			for (ServerPlayer p : raid.standing()) {
				Vec3 at = new Vec3(p.getX(), Mth.floor(p.getY()), p.getZ());
				drop(at, 2.2, 8, 24, b -> {
					level.playSound(null, b.x, b.y, b.z, SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 1.6F, 0.7F);
					for (int y = 0; y < 5; y++) {
						level.sendParticles(ParticleTypes.SPLASH, b.x, b.y + y, b.z, 12, 0.7, 0.4, 0.7, 0.3);
					}
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, BLUE, 2.4F), true, true, b.x, b.y + 2.5, b.z, 24, 0.5, 1.6, 0.5, 0.02);
				});
			}
		}
	}

	/** L'écho : deux nefs sur trois brillent, puis éclatent. La sombre est sûre. */
	private void echo(int t) {
		Vec3 start = home.add(0, 0, -NAVE);
		if (t == 0) {
			dark = body.getRandom().nextInt(3) - 1;
			body.gesture(RaidPose.AIM, 50);
			for (int i = -1; i <= 1; i++) {
				if (i != dark) {
					Danger.lane(level, start.add(i * NAVE * 2 / 3.0, 0, 0), NAVE * 2, NAVE * 2 / 3.0, 0, 50, body);
				}
			}
			raid.tell(Component.translatable("raid.arcanum.cantor.echo").withStyle(ChatFormatting.YELLOW));
		}
		if (t < 50 && t % 10 == 0) {
			sound(SoundEvents.BELL_BLOCK, 2, 0.7F + t * 0.01F);
		} else if (t == 50) {
			body.gesture(RaidPose.SHOOT, 14);
			sound(SoundEvents.BELL_RESONATE, 3, 0.8F);
			for (int i = -1; i <= 1; i++) {
				if (i != dark) {
					for (int z = -NAVE; z <= NAVE; z += 3) {
						Vec3 p = home.add(i * NAVE * 2 / 3.0, 1, z);
						level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xC8F4FF, 1.6F), true, true, p.x, p.y, p.z, 9, 4, 1, 1, 0.1);
					}
				}
			}
			for (ServerPlayer p : raid.standing()) {
				double x = p.getX() - home.x;
				int nave = x < -NAVE / 3.0 ? -1 : x > NAVE / 3.0 ? 1 : 0;
				if (nave != dark && Math.abs(x) < NAVE + 1 && Math.abs(p.getZ() - home.z) < NAVE + 1) {
					raid.hit(body, p, 10, new Vec3(0, 0.2, 0), 0.4);
				}
			}
		}
	}

	private void bubble(int t) {
		if (t == 0) {
			body.gesture(RaidPose.AIM, 30);
			ServerPlayer p = random();
			goal = body.position();
			if (p == null) {
				end();
				return;
			}
			later(30, () -> {
				if (raid.standing().contains(p)) {
					raid.spawn("drown_bubble", p.position(), 24, false, 1.5, (b, r) -> new Bubble(b, r, p));
					raid.tell(Component.translatable("raid.arcanum.cantor.bubble", p.getDisplayName()).withStyle(ChatFormatting.YELLOW));
				}
			});
			for (int i = 0; i < 28; i += 4) {
				later(i + 1, () -> ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.GLOW, BLUE, 1.6F), p.position().add(0, 1, 0), 1.6, 26));
			}
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.HOSTILE, 2, 1);
		} else if (t == 30) {
			body.gesture(RaidPose.SHOOT, 12);
		}
	}
}
