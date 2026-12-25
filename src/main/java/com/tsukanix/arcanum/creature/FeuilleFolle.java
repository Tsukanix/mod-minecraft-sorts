package com.tsukanix.arcanum.creature;

import java.util.HashSet;
import java.util.Set;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Marge : des pages arrachées qui tournent autour de rien. Éparses, un coup n'en touche que quelques-unes. Pour couper, elles se plient
 * ensemble en un oiseau de papier, et restent pliées un moment. Le vent, lui, les emporte toutes à la fois.
 */
public final class FeuilleFolle extends WorldCreature {
	static final int LOOSE = 0;
	static final int FOLDED = 1;

	private static final double HOVER = 0.5;
	private static final double SPEED = 0.17;
	private static final double FAR = 8;
	private static final double LENGTH = 11;
	private static final double WIDTH = 2;
	private static final int FOLDING = 24;
	private static final int GLIDE = 10;
	private static final float CUT = 5;
	/** Ticks où elle reste pliée après sa passe. */
	private static final int CREASED = 50;
	private static final int BLOWN = 80;
	private static final float FEW = 0.45F;

	private int creased;

	FeuilleFolle(EntityType<? extends FeuilleFolle> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 26);
	}

	@Override
	public String model() {
		return "feuille_folle";
	}

	@Override
	protected String weakness() {
		return "wind_crescent";
	}

	/** Le sol sous elle, au plus 8 blocs plus bas. */
	private double under() {
		BlockPos.MutableBlockPos p = blockPosition().mutable();
		for (int i = 0; i < 8; i++, p.move(0, -1, 0)) {
			var state = level().getBlockState(p);
			if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level(), p).isEmpty()) {
				return p.getY() + 1;
			}
		}
		return getY() - HOVER - 1;
	}

	@Override
	protected void always(ServerLevel level) {
		setNoGravity(!stunned());
		if (stunned() || isNoAi()) {
			return;
		}
		if (!attacking() || preparing()) {
			double up = Math.clamp((under() + HOVER + Math.sin(tickCount * 0.09) * 0.25 - getY()) * 0.12, -0.12, 0.16);
			Vec3 v = getDeltaMovement();
			setDeltaMovement(v.x * 0.86, up, v.z * 0.86);
		}
		if (form() == FOLDED && !attacking() && --creased <= 0) {
			form(LOOSE);
			playSound(SoundEvents.BOOK_PAGE_TURN, 1.4F, 0.7F);
			sheets(level, 14);
		} else if (tickCount % 9 == 0) {
			sheets(level, 1);
		}
	}

	private void sheets(ServerLevel level, int n) {
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), getX(), getY() + 0.9, getZ(), n, 0.4, 0.5, 0.4, 0.06);
	}

	@Override
	protected void hunt(LivingEntity target) {
		Vec3 gap = target.position().subtract(position()).multiply(1, 0, 1);
		double d = gap.length();
		face(target.position());
		if (form() == LOOSE && rest >= 34 && d < FAR && Math.abs(target.getY() - getY()) < 3 && hasLineOfSight(target)) {
			cut(target);
		} else if (d > 0.1) { // elle tourne autour, comme une feuille dans une cour
			Vec3 to = gap.scale(1 / d);
			Vec3 v = to.scale(form() == FOLDED ? 0 : d > FAR - 2 ? SPEED : d < 4 ? -SPEED : 0).add(-to.z * 0.09, 0, to.x * 0.09);
			setDeltaMovement(v.x, getDeltaMovement().y + (horizontalCollision ? 0.25 : 0), v.z);
		}
	}

	/** Les pages se plient l'une sur l'autre, puis l'oiseau file tout droit. */
	private void cut(LivingEntity target) {
		ServerLevel level = (ServerLevel) level();
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		form(FOLDED);
		creased = CREASED;
		playSound(SoundEvents.BOOK_PAGE_TURN, 2, 1.4F);
		Danger.lane(level, new Vec3(getX(), under(), getZ()), LENGTH, WIDTH, yaw, FOLDING, this);
		Set<LivingEntity> met = new HashSet<>();
		start(new Move(RaidPose.AIM, FOLDING, RaidPose.SHOOT, GLIDE, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			setDeltaMovement(way.scale(t == GLIDE - 1 ? 0.2 : LENGTH / GLIDE));
			if (t == 0) {
				playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 1.7F);
			}
			sheets(level, 2);
			for (LivingEntity e : caught(position(), WIDTH / 2 + 0.2, 2)) {
				if (met.add(e)) {
					strike(e, CUT, 0);
				}
			}
		}));
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		boolean wind = cast != null && Element.of(cast.spell()) == Element.WIND;
		float worth = super.taken(source, damage, cast) * (form() == LOOSE && !wind ? FEW : 1);
		if (wind && !stunned() && level() instanceof ServerLevel level) {
			stun(BLOWN); // plus une page en l'air
			form(LOOSE);
			playSound(SoundEvents.BOOK_PAGE_TURN, 2, 0.5F);
			sheets(level, 40);
		}
		return worth;
	}

	@Override
	public boolean causeFallDamage(double distance, float factor, DamageSource source) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BOOK_PAGE_TURN.value();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.BOOK_PUT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT;
	}
}
