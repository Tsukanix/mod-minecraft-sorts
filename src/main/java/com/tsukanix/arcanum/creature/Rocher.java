package com.tsukanix.arcanum.creature;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Le rocher que l'Orphelin lance comme une balle. Il suit sa courbe jusqu'à la case annoncée, frappe et disparaît. */
public final class Rocher extends WorldCreature {
	private static final double ARC = 5;

	private @Nullable Orphelin from;
	private Vec3 start = Vec3.ZERO;
	private Vec3 end = Vec3.ZERO;
	private int flight = 1;
	private int age;

	Rocher(EntityType<? extends Rocher> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0);
	}

	void launch(Orphelin by, Vec3 at, Vec3 to, int ticks) {
		from = by;
		start = at;
		end = to;
		flight = ticks;
		snapTo(at);
	}

	@Override
	public String model() {
		return "rocher";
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
		if (from == null || !from.isAlive()) {
			discard();
			return;
		}
		double k = Math.min(1, ++age / (double) flight);
		setDeltaMovement(Vec3.ZERO);
		setPos(start.lerp(end, k).add(0, Math.sin(k * Math.PI) * ARC, 0));
		if (k >= 1) {
			from.landed(end);
			discard();
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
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
