package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Le petit boss du monde sans nom : un chevalet qui marche, et sa toile vierge. Près de lui, les couleurs et les bruits s'en vont. Chaque
 * sort laisse une tache de sa couleur ; une couleur déjà posée ne prend plus. Trois couleurs, et la toile n'est plus blanche : il s'écroule.
 */
public final class GrandBlanc extends MiniBoss {
	/** Jusqu'où il efface les couleurs. */
	public static final double FADES = 28;
	public static final int SPOTS = 3;

	private static final float SAME = 0.2F;
	private static final float PAINTED = 1.5F;
	private static final int DOWN = 150;

	private static final float FLAT = 20;
	private static final double FLAT_LENGTH = 6;
	private static final double FLAT_WIDTH = 3.4;
	private static final float SPLASH = 14;
	private static final double SPLASH_RADIUS = 2.4;
	private static final int SPLASH_WARN = 24;
	private static final int SPLASHES = 3;
	private static final int SPLASH_STEP = 12;
	private static final float WHITE = 16;
	private static final double WHITE_RADIUS = 7;
	private static final BlockParticleOption PAINT = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CONCRETE.white().defaultBlockState());

	private @Nullable SpellContext last;
	private float worth = 1;
	private int turn;
	private boolean ruined;

	GrandBlanc(EntityType<? extends GrandBlanc> type, Level level) {
		super(type, level, BossEvent.BossBarColor.WHITE);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.21).add(Attributes.STEP_HEIGHT, 1.6)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	public String model() {
		return "grand_blanc";
	}

	@Override
	protected String weakness() {
		return "";
	}

	/** Tache à cette place : 0 si la toile y est blanche, sinon le rang de l'élément plus un. La forme garde quatre bits par tache. */
	public static int spot(int form, int place) {
		return form >> place * 4 & 0xF;
	}

	/** Combien de couleurs sur sa toile ? */
	public int colours() {
		int n = 0;
		while (n < SPOTS && spot(form(), n) > 0) {
			n++;
		}
		return n;
	}

	private boolean has(Element e) {
		for (int i = 0; i < SPOTS; i++) {
			if (spot(form(), i) == e.ordinal() + 1) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		float base = super.taken(source, damage, cast);
		if (ruined || stunned()) {
			return base * PAINTED;
		}
		if (cast == null) {
			return base;
		}
		if (cast != last) {
			last = cast;
			Element e = Element.of(cast.spell());
			worth = has(e) ? SAME : 1;
			if (worth == 1) {
				stain(e);
			} else {
				playSound(block(SoundEvents.WOOL.hitSound()), 2, 0.5F);
			}
		}
		return base * worth;
	}

	private void stain(Element e) {
		int n = colours();
		form(form() | e.ordinal() + 1 << n * 4);
		playSound(SoundEvents.SLIME_SQUISH, 2.4F, 0.6F);
		playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 2.4F, 0.6F + n * 0.2F);
		Vec3 front = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.8));
		((ServerLevel) level()).sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, SansVisage.INK[e.ordinal()], 1.6F), front.x, getY() + 2.4, front.z, 30, 0.9, 0.8, 0.9, 0.08);
		if (n + 1 == SPOTS) {
			ruined = true;
			stun(DOWN);
			playSound(block(SoundEvents.WOOD.breakSound()), 2.4F, 0.5F);
			playSound(SoundEvents.PLAYER_LEVELUP, 2, 0.6F); // les couleurs et les bruits reviennent d'un coup
		}
	}

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		if (ruined && !stunned()) { // il repasse une couche
			ruined = false;
			form(0);
			last = null;
			playSound(SoundEvents.BREEZE_SHOOT, 2, 0.4F);
			level.sendParticles(PAINT, getX(), getY() + 2.4, getZ(), 60, 1, 1, 1, 0.1);
		} else if (ruined && tickCount % 4 == 0) {
			int c = SansVisage.INK[spot(form(), random.nextInt(SPOTS)) - 1];
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, c, 1.3F), getX(), getY() + 1, getZ(), 3, 1.4, 0.4, 1.4, 0.04);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		boolean near = Math.abs(target.getY() - getY()) < 3;
		if (rest >= 36 && d < 18 && hasLineOfSight(target)) {
			if (turn % 4 == 3 && d < WHITE_RADIUS + 1) {
				turn++;
				erase();
			} else if (near && d < FLAT_LENGTH - 1 && turn % 2 == 0) {
				turn++;
				flop(target);
			} else {
				turn++;
				splash(target);
			}
		} else if (d > 4 && tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	/** La toile bascule en avant, de toute sa hauteur. */
	private void flop(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		ServerLevel level = (ServerLevel) level();
		Danger.lane(level, position(), FLAT_LENGTH, FLAT_WIDTH, yaw, 32, this);
		playSound(block(SoundEvents.WOOD.stepSound()), 2.4F, 0.4F);
		start(new Move(RaidPose.SLAM_READY, 32, RaidPose.SLAM, 34, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t != 3) {
				return;
			}
			playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.4F, 0.8F);
			for (int i = 1; i <= 5; i++) {
				Vec3 p = position().add(way.scale(i * 1.1));
				level.sendParticles(SoftParticles.CLOUD, p.x, p.y + 0.2, p.z, 7, 0.9, 0.1, 0.9, 0.06);
				level.sendParticles(PAINT, p.x, p.y + 0.2, p.z, 14, 0.9, 0.1, 0.9, 0.1);
			}
			for (LivingEntity e : caught(position().add(way.scale(FLAT_LENGTH / 2)), FLAT_LENGTH / 2 + 1, 3)) {
				Vec3 gap = e.position().subtract(position());
				double far = gap.x * way.x + gap.z * way.z;
				if (far > -0.5 && far < FLAT_LENGTH + 0.3 && Math.abs(gap.z * way.x - gap.x * way.z) < FLAT_WIDTH / 2 + 0.3) {
					strike(e, FLAT, 0);
				}
			}
		}));
	}

	/** Trois seaux de blanc, l'un après l'autre, là où était sa proie. */
	private void splash(LivingEntity target) {
		face(target.position());
		ServerLevel level = (ServerLevel) level();
		Vec3[] at = new Vec3[SPLASHES];
		start(new Move(RaidPose.AIM, 16, RaidPose.SHOOT, SPLASH_WARN + SPLASH_STEP * SPLASHES, t -> {
			int k = t / SPLASH_STEP;
			if (t % SPLASH_STEP == 0 && k < SPLASHES) {
				at[k] = target.position();
				face(at[k]);
				Danger.disc(level, at[k], SPLASH_RADIUS, SPLASH_WARN, this);
				playSound(SoundEvents.SNOWBALL_THROW, 2, 0.5F);
			}
			int fell = (t - SPLASH_WARN) / SPLASH_STEP;
			if (t >= SPLASH_WARN && (t - SPLASH_WARN) % SPLASH_STEP == 0 && fell < SPLASHES) {
				Vec3 p = at[fell];
				level.sendParticles(PAINT, p.x, p.y + 0.3, p.z, 50, 1.1, 0.2, 1.1, 0.15);
				level.sendParticles(SoftParticles.CLOUD, p.x, p.y + 0.5, p.z, 10, 1, 0.3, 1, 0.04);
				level.playSound(null, p.x, p.y, p.z, SoundEvents.SLIME_SQUISH, getSoundSource(), 2, 0.5F);
				caught(p, SPLASH_RADIUS, 2.2).forEach(e -> strike(e, SPLASH, 0));
			}
		}));
	}

	/** Il passe tout au blanc autour de lui, et la dernière tache avec. */
	private void erase() {
		ServerLevel level = (ServerLevel) level();
		Danger.disc(level, position(), WHITE_RADIUS, 40, this);
		playSound(SoundEvents.PLAYER_BREATH, 3, 0.3F);
		start(new Move(RaidPose.CALL, 40, RaidPose.SHIFT, 18, t -> {
			if (t != 1) {
				return;
			}
			playSound(SoundEvents.BREEZE_SHOOT, 2.4F, 0.4F);
			for (int i = 0; i < 40; i++) {
				double a = i * Math.PI / 20;
				level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.6, getZ(), 0, Math.cos(a) * 0.6, 0.03, Math.sin(a) * 0.6, 1);
				level.sendParticles(PAINT, getX() + Math.cos(a) * WHITE_RADIUS * 0.8, getY() + 0.4, getZ() + Math.sin(a) * WHITE_RADIUS * 0.8, 5, 0.5, 0.3, 0.5, 0.1);
			}
			caught(position(), WHITE_RADIUS, 3).forEach(e -> strike(e, WHITE, 0));
			int n = colours();
			if (n > 0) {
				form(form() & ~(0xF << (n - 1) * 4));
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return block(SoundEvents.WOOD.stepSound());
	}

	@Override
	public float getVoicePitch() {
		return 0.5F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(Combat.casting() == null ? SoundEvents.WOOD.hitSound() : SoundEvents.WOOL.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return block(SoundEvents.WOOD.breakSound());
	}
}
