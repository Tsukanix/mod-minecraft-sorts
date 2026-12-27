package com.tsukanix.arcanum.creature;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Un cierge de la Veuve de glace. On l'allume en le touchant, ou d'un coup, ou d'un sort. Il ne casse pas ; sans sa veuve, il disparaît. */
public final class Cierge extends WorldCreature {
	static final int OUT = 0;
	static final int LIT = 1;

	private int tended;

	Cierge(EntityType<? extends Cierge> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	/** La Veuve est encore là. */
	void tend() {
		tended = tickCount;
	}

	boolean lit() {
		return form() == LIT;
	}

	void light() {
		if (!lit()) {
			form(LIT);
			playSound(SoundEvents.FLINTANDSTEEL_USE, 1.6F, 0.8F);
			playSound(SoundEvents.CANDLE_AMBIENT, 2, 0.8F);
		}
	}

	void blowOut() {
		if (lit()) {
			form(OUT);
			playSound(SoundEvents.CANDLE_EXTINGUISH, 2, 0.6F);
		}
	}

	@Override
	public String model() {
		return "cierge";
	}

	@Override
	protected String weakness() {
		return "";
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	protected void hunt(LivingEntity target) {
	}

	@Override
	protected void always(ServerLevel level) {
		if (tickCount - tended > 40) {
			discard();
		} else if (tickCount % 6 == 0) {
			level.sendParticles(lit() ? ParticleTypes.FLAME : ParticleTypes.SMOKE, getX(), getY() + (lit() ? 2 : 1.6), getZ(), lit() ? 2 : 1, 0.08, 0.1, 0.08, 0.005);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.getEntity() instanceof Player) {
			light();
		}
		return false;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!level().isClientSide()) {
			light();
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected boolean shouldDropLoot(ServerLevel level) {
		return false;
	}
}
