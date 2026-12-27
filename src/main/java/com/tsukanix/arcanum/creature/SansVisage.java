package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Le monde sans nom : un long manteau, et un cadre ovale à la place de la tête. Il ne se rappelle qu'une chose à la fois : le dernier sort
 * reçu. Le cadre en prend la couleur, et ce sort-là ne lui fait presque plus rien. Un autre sort le surprend.
 */
public final class SansVisage extends WorldCreature {
	/** Couleur de chaque élément, dans l'ordre de {@link Element} : la même sur son cadre et sur la toile du Grand Blanc. */
	static final int[] INK = {0xFF7A2E, 0x8FDCFF, 0xBFF2D8, 0xFFE14D, 0x2F7BE0, 0xFF7FB0, 0xB79CFF, 0x5A2A86, 0xD23B3B, 0xC08A4A};

	private static final float AGAIN = 0.2F;
	private static final float OTHER = 1.6F;
	private static final double REACH = 5.5;
	private static final double WIDTH = 1.8;
	private static final int WARN = 24;
	private static final int RUSH = 6;
	private static final float TOUCH = 5;
	private static final BlockParticleOption CHALK = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CALCITE.defaultBlockState());

	private @Nullable Identifier known;
	private @Nullable SpellContext last;
	private float worth = 1;

	SansVisage(EntityType<? extends SansVisage> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	public String model() {
		return "sans_visage";
	}

	@Override
	protected String weakness() {
		return ""; // n'importe quel sort, pourvu que ce ne soit pas le même
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null && cast != last) { // tous les coups d'un même lancement comptent pareil
			Identifier spell = cast.spell().id();
			worth = known == null ? 1 : spell.equals(known) ? AGAIN : OTHER;
			last = cast;
			int e = Element.of(cast.spell()).ordinal();
			if (worth > AGAIN) {
				form(e + 1);
				known = spell;
				((ServerLevel) level()).sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, INK[e], 1.2F), getX(), getY() + 2.1, getZ(), 12, 0.25, 0.3, 0.25, 0.04);
				playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.7F + e * 0.08F);
				if (worth == OTHER) {
					cancel(); // il avait la tête ailleurs
				}
			} else {
				playSound(block(SoundEvents.AMETHYST_BLOCK.hitSound()), 1.4F, 0.5F);
			}
		}
		return super.taken(source, damage, cast) * (cast == null ? 1 : worth);
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		if (rest >= 26 && d < REACH - 1 && onGround() && Math.abs(target.getY() - getY()) < 2 && hasLineOfSight(target)) {
			reach(target);
		} else if (d > 1.5 && tickCount % 5 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	/** Il tend les deux mains vers un visage, et glisse droit dessus. */
	private void reach(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Danger.lane((ServerLevel) level(), position(), REACH, WIDTH, yaw, WARN, this);
		playSound(SoundEvents.PLAYER_BREATH, 1.6F, 0.6F);
		boolean[] done = new boolean[1];
		start(new Move(RaidPose.THRUST_READY, WARN, RaidPose.THRUST, RUSH + 14, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t >= RUSH) {
				setDeltaMovement(0, getDeltaMovement().y, 0);
				return;
			}
			setDeltaMovement(way.x * 0.75, getDeltaMovement().y, way.z * 0.75);
			if (done[0]) {
				return;
			}
			for (LivingEntity e : caught(position().add(way.scale(0.8)), 1.2, 2)) {
				done[0] = true;
				if (strike(e, TOUCH, 0)) {
					e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30), this);
					((ServerLevel) level()).sendParticles(CHALK, e.getX(), e.getEyeY(), e.getZ(), 14, 0.2, 0.2, 0.2, 0.05);
				}
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.PLAYER_BREATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.6F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.CALCITE.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return block(SoundEvents.GLASS.breakSound());
	}
}
