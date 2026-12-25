package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.particle.SoftParticles;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Le boulet du Canon sourd. Il suit sa route jusqu'au cercle annoncé ; un coup, un sort ou une parade, et il repart d'où il vient. */
public final class Boulet extends WorldCreature {
	private static final int BACK = 12;

	private @Nullable CanonSourd from;
	private @Nullable LivingEntity sender;
	private Vec3 start = Vec3.ZERO;
	private Vec3 end = Vec3.ZERO;
	private double arc;
	private int flight = 1;
	private int age;
	private boolean back;

	Boulet(EntityType<? extends Boulet> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0);
	}

	void launch(CanonSourd by, Vec3 at, Vec3 to, int ticks, double high) {
		from = by;
		start = at;
		end = to;
		flight = ticks;
		arc = high;
		snapTo(at);
	}

	/** Est-il en train de revenir vers son canon ? */
	boolean goesBack() {
		return back;
	}

	/** Retour à l'envoyeur. */
	void sendBack(@Nullable LivingEntity by) {
		if (back || from == null || !(level() instanceof ServerLevel level)) {
			return;
		}
		back = true;
		sender = by;
		start = position();
		arc = 1.5;
		age = 0;
		flight = Math.max(4, Math.min(BACK, (int) (position().distanceTo(from.position()) / 1.4)));
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, getSoundSource(), 1.6F, 0.6F);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.MACE_SMASH_AIR, getSoundSource(), 2, 0.8F);
		level.sendParticles(SoftParticles.GLOW, getX(), getY() + 0.6, getZ(), 20, 0.4, 0.4, 0.4, 0.1);
	}

	@Override
	public String model() {
		return "boulet";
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
		if (back) {
			end = from.position().add(0, 1.8, 0);
		}
		double k = Math.min(1, ++age / (double) flight);
		setDeltaMovement(Vec3.ZERO);
		setPos(start.lerp(end, k).add(0, Math.sin(k * Math.PI) * arc, 0));
		level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.6, getZ(), 3, 0.25, 0.25, 0.25, 0.01);
		if (k < 1 && (back || arc > 2 || !from.meets(position()))) {
			return;
		}
		if (back) {
			from.rung(sender);
			discard();
		} else if (from.landed(position(), arc < 2)) {
			sendBack(from.getTarget());
		} else {
			discard();
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.getEntity() instanceof Player p) {
			sendBack(p);
		}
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
