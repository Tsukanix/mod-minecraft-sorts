package com.tsukanix.arcanum.creature;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Le petit boss de Blancveille : elle traîne une chaise vide et cherche qui l'occupera. Loin de toute lumière, elle s'efface dans le blizzard et
 * les coups passent au travers. Elle plante trois cierges : près d'un feu on la voit, et quand les trois brûlent ensemble, elle s'arrête et pleure.
 */
public final class VeuveDeGlace extends MiniBoss {
	static final int HIDDEN = 0;
	static final int SEEN = 1;

	private static final int CANDLES = 3;
	private static final double SPREAD = 7;
	/** Un cierge allumé la montre jusqu'ici. */
	private static final double SHOWS = 9;
	private static final int BRIGHT = 9;
	private static final double LEAVES = 20;
	private static final float THROUGH = 0.15F;
	private static final float WEEPING = 1.5F;
	private static final int WEEP = 140;
	private static final int SHOWN_BY_FIRE = 80;
	private static final int REPLANT = 60;

	private static final double BREATH = 16;
	private static final double BREATH_WIDTH = 4;
	private static final float GALE = 14;
	private static final float CHAIR = 20;
	private static final double CHAIR_RADIUS = 2.5;
	private static final float EMBRACE = 18;
	private static final double EMBRACE_RADIUS = 4.5;
	private static final float SOB = 16;
	private static final double SOB_RADIUS = 8;

	private static final BlockParticleOption ICE = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());

	private final List<Cierge> candles = new ArrayList<>();
	private int since = REPLANT;
	private int fire;
	private int turn;
	private boolean weeping;

	VeuveDeGlace(EntityType<? extends VeuveDeGlace> type, Level level) {
		super(type, level, BossEvent.BossBarColor.WHITE);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.17).add(Attributes.STEP_HEIGHT, 1.6)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	public String model() {
		return "veuve_de_glace";
	}

	@Override
	protected String weakness() {
		return "";
	}

	@Override
	public boolean faint() {
		return form() == HIDDEN;
	}

	List<Cierge> candles() {
		candles.removeIf(c -> !c.isAlive() || c.isRemoved());
		return candles;
	}

	/** Un feu la montre-t-il ? Un cierge proche, une lumière posée là, ou des flammes sur elle. */
	private boolean lighted() {
		if (stunned() || fire > 0 || Combat.has(this, Mark.BURNING) || level().getBrightness(LightLayer.BLOCK, blockPosition().above()) >= BRIGHT) {
			return true;
		}
		for (Cierge c : candles) {
			if (c.lit() && c.distanceToSqr(this) < SHOWS * SHOWS) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null && Element.of(cast.spell()) == Element.FIRE) {
			fire = SHOWN_BY_FIRE;
			form(SEEN);
		}
		return super.taken(source, damage, cast) * (form() == HIDDEN ? THROUGH : weeping ? WEEPING : 1);
	}

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		candles().forEach(Cierge::tend);
		since++;
		fire--;
		if (tickCount % 4 == 0) {
			int now = lighted() ? SEEN : HIDDEN;
			if (now != form()) {
				form(now);
				playSound(now == SEEN ? block(SoundEvents.GLASS.placeSound()) : SoundEvents.PLAYER_BREATH, 2, 0.5F);
			}
			boolean hidden = now == HIDDEN; // le blizzard la suit : sans feu, on ne voit que lui
			level.sendParticles(SoftParticles.SNOWFLAKE, getX(), getY() + 2.5, getZ(), hidden ? 26 : 6, 3.5, 1.6, 3.5, 0.06);
			if (hidden) {
				level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 1, getZ(), 4, 2.4, 0.8, 2.4, 0.03);
			}
		}
		if (weeping && !stunned()) {
			weeping = false;
			sob();
		} else if (!weeping && gesture() != RaidPose.SLAM_READY && gesture() != RaidPose.SLAM && candles.size() == CANDLES && candles.stream().allMatch(Cierge::lit)) {
			weeping = true;
			form(SEEN);
			stun(WEEP);
			playSound(SoundEvents.ALLAY_ITEM_TAKEN, 2.4F, 0.5F);
			playSound(block(SoundEvents.GLASS.breakSound()), 2, 0.6F);
		} else if (weeping && tickCount % 3 == 0) {
			level.sendParticles(ParticleTypes.FALLING_WATER, getX(), getY() + 3.9, getZ(), 3, 0.3, 0.1, 0.3, 0);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		boolean gone = candles.isEmpty() || candles.stream().allMatch(c -> c.distanceToSqr(this) > LEAVES * LEAVES);
		if (gone && since >= REPLANT && onGround()) {
			plant();
		} else if (rest >= 30 && d < BREATH) {
			boolean burns = candles.stream().anyMatch(Cierge::lit);
			if (turn++ % 2 == 0 && (burns || d > EMBRACE_RADIUS)) {
				breath(target);
			} else if (d < EMBRACE_RADIUS - 0.5) {
				embrace();
			} else {
				chairs(target);
			}
		} else if (d > 3 && tickCount % 6 == 0) {
			getNavigation().moveTo(target, form() == HIDDEN ? 1.5 : 1);
		}
	}

	private void plant() {
		playSound(SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, 2.4F, 0.5F);
		start(new Move(RaidPose.CALL, 24, RaidPose.SHIFT, 10, t -> {
			if (t != 0) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			since = 0;
			candles.forEach(Cierge::discard);
			candles.clear();
			double from = random.nextDouble() * Math.PI;
			for (int i = 0; i < CANDLES; i++) {
				double a = from + i * Math.PI * 2 / CANDLES;
				BlockPos at = null;
				for (double r = SPREAD; at == null && r > 2; r -= 1.5) { // contre un mur : plus près d'elle
					at = ground(level, getX() + Math.cos(a) * r, getZ() + Math.sin(a) * r);
				}
				if (at == null) {
					continue;
				}
				Cierge c = new Cierge(CreatureSpawns.CIERGE, level);
				c.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360, 0);
				c.tend();
				level.addFreshEntity(c);
				candles.add(c);
				level.sendParticles(ICE, c.getX(), c.getY() + 0.3, c.getZ(), 24, 0.4, 0.3, 0.4, 0.1);
			}
		}));
	}

	private @Nullable BlockPos ground(ServerLevel level, double x, double z) {
		for (int y = 3; y >= -4; y--) {
			BlockPos p = BlockPos.containing(x, getY() + y, z);
			if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
					&& level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
				return p;
			}
		}
		return null;
	}

	/** Elle souffle le cierge allumé le plus proche ; sinon, elle souffle sur sa proie. Les deux se trouvent souvent sur la même ligne. */
	private void breath(LivingEntity target) {
		Cierge aim = candles.stream().filter(Cierge::lit).min(java.util.Comparator.comparingDouble(c -> c.distanceToSqr(this))).orElse(null);
		face(aim == null ? target.position() : aim.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Danger.lane((ServerLevel) level(), position(), BREATH, BREATH_WIDTH, yaw, 32, this);
		playSound(SoundEvents.PLAYER_BREATH, 2.4F, 0.4F);
		start(new Move(RaidPose.AIM, 32, RaidPose.SHOOT, 18, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			ServerLevel level = (ServerLevel) level();
			if (t < 10) {
				Vec3 p = position().add(way.scale(BREATH * (t + 1) / 10));
				level.sendParticles(SoftParticles.SNOWFLAKE, p.x, p.y + 1, p.z, 22, BREATH_WIDTH / 4, 0.6, BREATH_WIDTH / 4, 0.05);
				level.sendParticles(SoftParticles.CLOUD, p.x, p.y + 0.8, p.z, 7, BREATH_WIDTH / 4, 0.4, BREATH_WIDTH / 4, 0.04);
			}
			if (t == 0) {
				playSound(SoundEvents.BREEZE_SHOOT, 2.2F, 0.5F);
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BREATH), e -> along(e, way))) {
					if (e instanceof Cierge c) {
						c.blowOut();
					} else if (prey(e) && strike(e, GALE, 0)) {
						freeze(e, 60);
					}
				}
			}
		}));
	}

	private boolean along(LivingEntity e, Vec3 way) {
		Vec3 gap = e.position().subtract(position());
		double far = gap.x * way.x + gap.z * way.z;
		return far > 0 && far < BREATH + 0.3 && Math.abs(gap.z * way.x - gap.x * way.z) < BREATH_WIDTH / 2 + 0.3 && Math.abs(gap.y) < 3;
	}

	/** Trois fois, une chaise de glace sort de terre là où était sa proie : il ne faut pas s'asseoir. */
	private void chairs(LivingEntity target) {
		face(target.position());
		Vec3[] at = new Vec3[3];
		start(new Move(RaidPose.THRUST_READY, 14, RaidPose.THRUST, 62, t -> {
			ServerLevel level = (ServerLevel) level();
			if (t % 15 == 0 && t / 15 < at.length) {
				at[t / 15] = target.position();
				Danger.disc(level, target.position(), CHAIR_RADIUS, 22, this);
			}
			if (t >= 22 && (t - 22) % 15 == 0 && (t - 22) / 15 < at.length) {
				Vec3 p = at[(t - 22) / 15];
				for (int i = 0; i < 4; i++) { // quatre pieds et un dossier, le temps d'un éclat
					level.sendParticles(ICE, p.x + (i % 2 * 2 - 1) * 0.7, p.y + 0.7, p.z + (i / 2 * 2 - 1) * 0.7, 12, 0.1, 0.5, 0.1, 0.05);
				}
				level.sendParticles(ICE, p.x, p.y + 1.6, p.z + 0.7, 26, 0.5, 0.6, 0.1, 0.05);
				level.playSound(null, p.x, p.y, p.z, block(SoundEvents.GLASS.breakSound()), getSoundSource(), 2, 0.6F);
				for (LivingEntity e : caught(p, CHAIR_RADIUS, 2.2)) {
					if (strike(e, CHAIR, 0)) {
						freeze(e, 40);
					}
				}
			}
		}));
	}

	private void embrace() {
		Danger.disc((ServerLevel) level(), position(), EMBRACE_RADIUS, 28, this);
		playSound(SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, 2, 0.4F);
		start(new Move(RaidPose.SLASH_READY, 28, RaidPose.SLASH, 16, t -> {
			if (t == 2) {
				ring(EMBRACE_RADIUS);
				hit(EMBRACE_RADIUS, EMBRACE);
			}
		}));
	}

	/** Fini de pleurer : un seul sanglot souffle les trois cierges. */
	private void sob() {
		Danger.disc((ServerLevel) level(), position(), SOB_RADIUS, 40, this);
		playSound(SoundEvents.ALLAY_HURT, 2.4F, 0.4F);
		start(new Move(RaidPose.SLAM_READY, 40, RaidPose.SLAM, 20, t -> {
			if (t == 1) {
				ring(SOB_RADIUS);
				candles.forEach(Cierge::blowOut);
				hit(SOB_RADIUS, SOB);
			}
		}));
	}

	private void ring(double radius) {
		ServerLevel level = (ServerLevel) level();
		playSound(block(SoundEvents.GLASS.breakSound()), 2.4F, 0.4F);
		for (int i = 0; i < 32; i++) {
			double a = i * Math.PI / 16;
			level.sendParticles(ICE, getX() + Math.cos(a) * radius * 0.7, getY() + 0.5, getZ() + Math.sin(a) * radius * 0.7, 5, 0.4, 0.4, 0.4, 0.1);
			level.sendParticles(SoftParticles.SNOWFLAKE, getX(), getY() + 1, getZ(), 0, Math.cos(a) * 0.5, 0.05, Math.sin(a) * 0.5, 1);
		}
	}

	private void hit(double radius, float damage) {
		for (LivingEntity e : caught(position(), radius, 3)) {
			if (strike(e, damage, 0)) {
				freeze(e, 50);
			}
		}
	}

	private void freeze(LivingEntity e, int ticks) {
		e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 3), this);
		e.setTicksFrozen(Math.max(e.getTicksFrozen(), e.getTicksRequiredToFreeze() + ticks / 2));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
	}

	@Override
	public float getVoicePitch() {
		return 0.45F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.GLASS.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ALLAY_DEATH;
	}
}
