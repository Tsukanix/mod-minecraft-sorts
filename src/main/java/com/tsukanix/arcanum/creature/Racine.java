package com.tsukanix.arcanum.creature;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Une racine de la Vieille Souche. Elle ne bouge pas, ne frappe pas : elle boit pour elle. Sans sa souche, elle sèche. */
public final class Racine extends WorldCreature {
	private int tended;

	Racine(EntityType<? extends Racine> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	/** La souche s'occupe d'elle. */
	void tend() {
		tended = tickCount;
	}

	@Override
	public String model() {
		return "racine";
	}

	@Override
	protected String weakness() {
		return "ember";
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
		}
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

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.CREAKING_SWAY;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.CREAKING_DEATH;
	}
}
