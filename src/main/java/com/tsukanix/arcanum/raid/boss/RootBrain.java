package com.tsukanix.arcanum.raid.boss;

import java.util.List;

import com.tsukanix.arcanum.arena.WorldTreesPlan;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Liriane Aube, le Cœur-racine. Elle ne bouge pas. Tant que ses racines vivent, le tronc est fermé et elle se soigne ; quand elles
 * sont toutes coupées, son cœur s'ouvre un moment. À la fin, tout fleurit : ses fleurs soignent tout le monde, elle comprise.
 */
public final class RootBrain extends RaidBrain {
	private static final int CLOSED = 1;
	private static final int OPEN = 2;
	private static final int BLOOM = 3;

	private static final float SECOND = 0.66F;
	private static final float THIRD = 0.33F;
	private static final int OPEN_TICKS = 400;
	/** Soin par seconde et par racine vivante. */
	private static final float ROOT_HEAL = 0.0015F;
	/** Un tronc refermé ne regagne pas plus que cela : chaque cœur ouvert fait avancer le combat. */
	private static final float REGROWN = 0.05F;
	/** De même une fois tout fleuri, où elle se soigne bien plus souvent. */
	private static final float REGROWN_IN_BLOOM = 0.02F;
	private static final double FLOWER_RADIUS = 3.5;

	private final Vec3 home;
	private final List<Vec3> places = MagmaRaid.feet(WorldTreesPlan.ROOTS);
	private final RaidCreature[] roots = new RaidCreature[WorldTreesPlan.ROOTS.size()];
	private final Vec3[] flowers = new Vec3[3];
	private int phase;
	private int closeAt;
	private float most = 1;
	private int attacks;
	private float yaw;
	private Vec3 spot = Vec3.ZERO;

	RootBrain(RaidCreature body, Raid raid) {
		super(body, raid);
		home = body.position();
		body.form(CLOSED);
		body.floor(SECOND);
	}

	@Override
	public int phase() {
		return phase;
	}

	@Override
	public float taken(Vec3 from) {
		return body.form() == CLOSED ? 0.12F : body.form() == OPEN ? 2 : 1;
	}

	@Override
	protected boolean exposed() {
		return body.form() != CLOSED;
	}

	/** Une racine : elle fouette ceux qui l'approchent. */
	private static final class Root extends RaidBrain {
		private float yaw;

		Root(RaidCreature body, Raid raid) {
			super(body, raid);
		}

		@Override
		protected void always() {
			body.launch(Vec3.ZERO);
		}

		@Override
		protected void idle() {
			ServerPlayer p = nearest();
			if (p != null && rest > 40 && p.position().distanceTo(body.position()) < 7) {
				yaw = yawTo(p.position());
				face(yaw);
				start(new Move("lash", 40, this::lash));
			}
		}

		private void lash(int t) {
			if (t == 0) {
				body.gesture(RaidPose.SLAM_READY, 22);
				dangerLane(yaw, 7, 2.2, 22);
			} else if (t == 22) {
				body.gesture(RaidPose.SLAM, 14);
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.5F);
				hitLane(yaw, 7, 2.2, 7, 0.9);
			}
		}
	}

	/** Un bourgeon : il gonfle trois secondes, puis éclate. L'éclater de loin suffit ; le feu le fait partir plus tôt. */
	private static final class Pod extends RaidBrain {
		private int fuse = 64;

		Pod(RaidCreature body, Raid raid) {
			super(body, raid);
		}

		@Override
		protected void struck(Element element) {
			if (element == Element.FIRE) {
				fuse = Math.min(fuse, age + 12);
			}
		}

		@Override
		protected void idle() {
			if (age == 1) {
				dangerDisc(body.position(), 3.5, fuse);
			}
			if (age >= fuse) {
				sound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.4F);
				level.sendParticles(ParticleTypes.CRIMSON_SPORE, body.getX(), body.getY() + 0.5, body.getZ(), 40, 1.4, 0.6, 1.4, 0.1);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xB4F07A, 1.4F), true, true, body.getX(), body.getY() + 0.6, body.getZ(), 26, 0.4, 0.3, 0.4, 0.35);
				hitDisc(body.position(), 3.5, 9, 0.9, false);
				body.discard();
			}
		}
	}

	private static boolean gone(@Nullable RaidCreature c) {
		return c == null || c.isDeadOrDying() || c.isRemoved();
	}

	private int alive() {
		int n = 0;
		for (RaidCreature r : roots) {
			n += gone(r) ? 0 : 1;
		}
		return n;
	}

	/** Fait pousser {@code n} racines, les plus loin possible l'une de l'autre. */
	private void grow(int n) {
		int first = body.getRandom().nextInt(roots.length);
		for (int i = 0; i < n; i++) {
			int k = (first + i * roots.length / n) % roots.length;
			if (gone(roots[k])) {
				Vec3 at = places.get(k);
				roots[k] = raid.spawn("root", at, 90, true, 2, Root::new);
				if (roots[k] != null) {
					roots[k].setGlowingTag(true);
				}
				level.playSound(null, at.x, at.y, at.z, SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 2, 0.5F);
				level.sendParticles(ParticleTypes.COMPOSTER, at.x, at.y + 0.5, at.z, 40, 0.9, 0.6, 0.9, 0.1);
			}
		}
	}

	// ------------------------------------------------------------------ à chaque tick

	@Override
	protected void always() {
		body.launch(Vec3.ZERO);
		if (age == 20) {
			grow(roots.length);
			raid.tell(Component.translatable("raid.arcanum.root.roots").withStyle(ChatFormatting.YELLOW));
		}
		if (phase < 2 && age > 25) {
			trunk();
		}
		if (phase == 0 && body.atFloor()) {
			phase = 1;
			body.floor(THIRD);
			close();
		} else if (phase == 1 && body.atFloor() && !"bloom".equals(current())) {
			start(new Move("bloom", 60, this::bloom));
		}
		if (phase == 2) {
			flowers();
		}
	}

	private void trunk() {
		int alive = alive();
		if (body.form() == CLOSED) {
			if (alive == 0) {
				body.form(OPEN);
				closeAt = age + OPEN_TICKS;
				sound(SoundEvents.WARDEN_HEARTBEAT, 3, 0.7F);
				raid.tell(Component.translatable("raid.arcanum.root.open").withStyle(ChatFormatting.GOLD));
				stun(50);
				return;
			}
			if (age % 20 == 0) {
				heal(alive * ROOT_HEAL, most);
			}
			if (age % 4 == 0) { // la sève court des racines vivantes vers le cœur
				for (RaidCreature r : roots) {
					if (!gone(r)) {
						Vec3 p = r.position().lerp(home, (age % 60) / 60.0);
						level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0x8CF07A, 1.8F), true, true, p.x, p.y + 0.5, p.z, 2, 0.2, 0.2, 0.2, 0);
					}
				}
			}
		} else if (age >= closeAt) {
			close();
		}
	}

	private void close() {
		body.form(CLOSED);
		most = Math.min(phase == 0 ? 1 : SECOND, body.left() + REGROWN);
		grow(phase == 0 ? roots.length : Math.max(2, roots.length / 2));
		raid.tell(Component.translatable("raid.arcanum.root.closed").withStyle(ChatFormatting.YELLOW));
	}

	private void heal(float part, float most) {
		body.setHealth(Math.min(body.getMaxHealth() * most, body.getHealth() + body.getMaxHealth() * part));
	}

	private void bloom(int t) {
		if (t == 0) {
			body.untouchable(true);
			body.gesture(RaidPose.CALL, 56);
			raid.tell(Component.translatable("raid.arcanum.root.bloom").withStyle(ChatFormatting.LIGHT_PURPLE));
			sound(SoundEvents.WARDEN_ROAR, 2, 1.4F);
			for (RaidCreature r : roots) {
				if (!gone(r)) {
					r.discard();
				}
			}
		} else if (t == 40) {
			phase = 2;
			body.form(BLOOM);
			body.floor(0);
			body.untouchable(false);
		}
	}

	/** Trois parterres de fleurs noires : un joueur y guérit, elle aussi si une de ses créatures y reste. */
	private void flowers() {
		most = Math.min(most, body.left() + REGROWN_IN_BLOOM); // comme avant la floraison : ce qui est gagné sur elle l'est pour de bon
		if (age % 400 == 0 || flowers[0] == null) {
			double turn = body.getRandom().nextDouble() * Math.PI * 2;
			for (int i = 0; i < flowers.length; i++) {
				double a = turn + i * Math.PI * 2 / flowers.length;
				flowers[i] = home.add(Math.cos(a) * 11, 0, Math.sin(a) * 11);
			}
			RootRaid.wave(raid, 1);
		}
		for (Vec3 f : flowers) {
			if (age % 6 == 0) {
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xC05AF0, 1.7F), f.add(0, 0.2, 0), new Vec3(0, 1, 0), FLOWER_RADIUS, 26, age * 0.02);
				level.sendParticles(ParticleTypes.CHERRY_LEAVES, f.x, f.y + 1.2, f.z, 5, 1.6, 0.5, 1.6, 0);
			}
			if (age % 20 == 0) {
				raid.standing().stream().filter(p -> flat(p.position(), f) < FLOWER_RADIUS && Math.abs(p.getY() - f.y) < 3).forEach(p -> p.heal(1));
				long fed = raid.creatures().stream().filter(c -> c != body && !c.isDeadOrDying() && flat(c.position(), f) < FLOWER_RADIUS).count();
				if (fed > 0) {
					heal(Math.min(4, fed) * 0.0005F, most);
				}
			}
		}
	}

	// ------------------------------------------------------------------ choisir

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null || age < 60) {
			return;
		}
		if (rest < (phase == 2 ? 18 : 30)) {
			return;
		}
		boolean near = flat(target.position(), body.position()) < 16;
		int pick = attacks++ % 6;
		if (pick == 5 && body.left() < 0.95F) {
			start(new Move("sap", 84, true, this::sap));
		} else if (pick == 1 || pick == 4 && phase > 0) {
			start(new Move("pods", 40, this::pods));
		} else if (pick == 2) {
			start(new Move("bark", 50, this::bark));
		} else if (pick == 3 || !near) {
			start(new Move("branches", 50, this::branches));
		} else {
			yaw = yawTo(target.position());
			face(yaw);
			start(new Move("vine", 44, this::vine));
		}
	}

	// ------------------------------------------------------------------ attaques

	/** Trois lianes en éventail, au ras du sol : on saute par-dessus. */
	private void vine(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLASH_READY, 24);
			sound(SoundEvents.AXE_STRIP.value(), 2, 0.5F);
			for (int i = -1; i <= 1; i++) {
				dangerLane(yaw + i * 28, 17, 2, 24);
			}
		} else if (t == 24) {
			body.gesture(RaidPose.SLASH, 14);
			sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.4F);
			for (int i = -1; i <= 1; i++) {
				Vec3 dir = Vec3.directionFromRotation(0, yaw + i * 28);
				for (int r = 2; r <= 17; r++) {
					Vec3 p = home.add(dir.scale(r));
					level.sendParticles(ParticleTypes.COMPOSTER, p.x, p.y + 0.3, p.z, 3, 0.3, 0.1, 0.3, 0);
				}
				for (ServerPlayer p : raid.standing()) {
					Vec3 rel = p.position().subtract(home);
					double along = rel.x * dir.x + rel.z * dir.z;
					if (along > 0 && along < 17.3 && Math.abs(rel.x * dir.z - rel.z * dir.x) < 1.3 && rel.y < 0.6 && rel.y > -2) {
						raid.hit(body, p, 9, dir, 0.9);
					}
				}
			}
		}
	}

	private void pods(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 30);
		} else if (t == 12) {
			for (ServerPlayer p : raid.standing()) {
				for (int i = 0; i < 3; i++) {
					double a = body.getRandom().nextDouble() * Math.PI * 2;
					Vec3 at = p.position().add(Math.cos(a) * 4, 0.2, Math.sin(a) * 4);
					if (flat(at, home) < 19 && flat(at, home) > 4) {
						raid.spawn("seed_pod", at, 12, false, 1.1, Pod::new);
					}
				}
			}
		}
	}

	/** Un anneau d'écorce se referme sur un joueur : dedans à la fin, on reste cloué. */
	private void bark(int t) {
		if (t == 0) {
			ServerPlayer p = random();
			spot = p == null ? home : p.position();
			dangerDisc(spot, 3, 30);
			body.gesture(RaidPose.AIM, 30);
		}
		if (t < 30 && t % 3 == 0) {
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0x7AC85A, 2), spot.add(0, 0.4, 0), new Vec3(0, 1, 0), 3.4 - t * 0.08, 24, t * 0.1);
		} else if (t == 30) {
			body.gesture(RaidPose.SHOOT, 14);
			level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 2, 0.5F);
			for (ServerPlayer p : raid.standing()) {
				if (flat(p.position(), spot) < 3 && Math.abs(p.getY() - spot.y) < 2.5 && raid.hit(body, p, 6, Vec3.ZERO, 0)) {
					Control.root(p, 40);
				}
			}
		}
	}

	private void branches(int t) {
		if (t == 0) {
			sound(SoundEvents.POPLAR_LEAVES_AMBIENT.value(), 2, 0.6F);
			for (ServerPlayer p : raid.standing()) {
				for (int i = 0; i < 3; i++) {
					Vec3 at = i == 0 ? p.position() : p.position().add(body.getRandom().nextInt(15) - 7, 0, body.getRandom().nextInt(15) - 7);
					level.sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, at.y + 7, at.z, 30, 1.6, 1, 1.6, 0);
					drop(at, 3, 10, 40, b -> {
						level.playSound(null, b.x, b.y, b.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 2, 0.6F);
						level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DARK_OAK_WOOD.defaultBlockState()),
							b.x, b.y + 0.5, b.z, 30, 1.2, 0.5, 1.2, 0.2);
					});
				}
			}
		}
	}

	/** La grande sève : elle regagne 6 % si personne ne l'arrête. Couper une racine l'arrête aussi. */
	private void sap(int t) {
		if (t == 0) {
			spot = new Vec3(alive(), 0, 0);
			body.gesture(RaidPose.CALL, 80);
			raid.tell(Component.translatable("raid.arcanum.root.sap").withStyle(ChatFormatting.YELLOW));
		}
		if (alive() < spot.x) {
			stun(40);
		} else if (t < 80 && t % 6 == 0) {
			sound(SoundEvents.WARDEN_HEARTBEAT, 2, 0.8F + t * 0.006F);
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xB8FF8A, 2.2F), home.add(0, 0.3, 0), new Vec3(0, 1, 0), 9 - t * 0.09, 40, t * 0.05);
		} else if (t == 80) {
			heal(phase == 2 ? 0.02F : 0.06F, most);
		}
	}
}
