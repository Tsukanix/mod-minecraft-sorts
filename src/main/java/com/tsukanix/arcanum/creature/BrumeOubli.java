package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Le monde sans nom : une nappe de brume où tournent les choses qu'on a oubliées quelque part. Dedans, on ne sait plus combien il reste de
 * vie ni de mana (le client les cache). Étalée, les coups la traversent ; elle doit se serrer pour faire mal. L'Aube première la lève.
 */
public final class BrumeOubli extends WorldCreature {
	/** Jusqu'où elle fait oublier. */
	public static final double FORGETS = 5.5;
	static final int SPREAD = 0;
	static final int TIGHT = 1;

	private static final float THROUGH = 0.45F;
	private static final float LIFTED = 2;
	private static final double RADIUS = 2.8;
	private static final int WARN = 30;
	private static final float CHILL = 4;
	private static final int TIRED = 50;
	private static final int DAWN = 100;
	private static final int DAWN_RISEN = 80;

	private boolean lifted;

	BrumeOubli(EntityType<? extends BrumeOubli> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	public String model() {
		return "brume_oubli";
	}

	@Override
	protected String weakness() {
		return "first_dawn";
	}

	/** Fait-elle oublier en ce moment ? Levée par l'aube, plus du tout. */
	public boolean clouds() {
		return isAlive() && gesture() != RaidPose.STUNNED;
	}

	/** Le soleil de l'Aube première est-il levé près d'ici ? */
	static boolean dawnNear(ServerLevel level, Vec3 at) {
		for (ServerPlayer p : level.players()) {
			if (p.position().closerThan(at, 24)) {
				if (dawn(SpellCaster.active(p))) {
					return true;
				}
				for (SpellContext c : SpellCaster.background(p)) {
					if (dawn(c)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static boolean dawn(@Nullable SpellContext c) {
		return c != null && c.spell().id().getPath().equals("first_dawn") && c.activeTicks() >= DAWN_RISEN;
	}

	/** La lumière la lève : tout ce qu'elle portait tombe par terre. */
	void lift() {
		if (lifted) {
			return;
		}
		lifted = true;
		form(TIGHT);
		stun(DAWN);
		playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 2, 1.2F);
		playSound(block(SoundEvents.CHAIN.breakSound()), 1.4F, 1.4F);
		((ServerLevel) level()).sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFE8B8, 1.4F), getX(), getY() + 1, getZ(), 24, 1, 0.5, 1, 0.05);
	}

	@Override
	protected void always(ServerLevel level) {
		if (tickCount % 10 == 0 && !lifted && dawnNear(level, position())) {
			lift();
		}
		if (stunned()) {
			return;
		}
		lifted = false;
		if (!attacking() && form() != SPREAD) {
			form(SPREAD);
		}
		if (tickCount % 6 == 0) {
			level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.6, getZ(), form() == SPREAD ? 5 : 2, form() == SPREAD ? 1.8 : 0.5, 0.3, form() == SPREAD ? 1.8 : 0.5, 0.01);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		if (rest >= 34 && d < RADIUS && Math.abs(target.getY() - getY()) < 2) {
			squeeze(target.position());
		} else if (d > 0.8 && tickCount % 5 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	/** Elle se serre autour de quelqu'un. */
	private void squeeze(Vec3 at) {
		ServerLevel level = (ServerLevel) level();
		face(at);
		Danger.disc(level, at, RADIUS, WARN, this);
		playSound(SoundEvents.PLAYER_BREATH, 2, 0.4F);
		start(new Move(RaidPose.CALL, WARN, RaidPose.SLAM, TIRED, t -> {
			if (t < 4) {
				Vec3 gap = at.subtract(position()).scale(0.35);
				setDeltaMovement(gap.x, getDeltaMovement().y, gap.z);
			} else if (t == 4) {
				setDeltaMovement(0, getDeltaMovement().y, 0);
			}
			if (t != 1) {
				return;
			}
			form(TIGHT);
			playSound(SoundEvents.BREEZE_SHOOT, 1.2F, 0.5F);
			level.sendParticles(SoftParticles.CLOUD, at.x, at.y + 0.8, at.z, 24, 1, 0.5, 1, 0.05);
			for (LivingEntity e : caught(at, RADIUS, 2)) {
				if (strike(e, CHILL, 0)) {
					e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
				}
			}
		}));
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		return super.taken(source, damage, cast) * (stunned() ? LIFTED : form() == TIGHT ? 1 : THROUGH);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.AMETHYST_BLOCK_CHIME;
	}

	@Override
	public float getVoicePitch() {
		return 0.5F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(form() == TIGHT ? SoundEvents.CHAIN.hitSound() : SoundEvents.WOOL.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_BREATH;
	}
}
