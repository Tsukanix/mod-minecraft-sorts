package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Un copiste renvoyé. Il lance un petit sort de feu, très lentement, en le lisant à voix haute. Le moindre coup lui fait perdre sa ligne.
 */
public final class Recitant extends Heir {
	private static final double REACH = 13;
	private static final double RADIUS = 2.4;
	private static final float DAMAGE = 6;
	/** Il lit, puis vise ; le feu tombe à la fin. */
	private static final int READ = 40;
	private static final int AIM = 26;
	private static final int WORDS = 4;

	Recitant(EntityType<? extends Recitant> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	public String model() {
		return "recitant";
	}

	@Override
	protected String weakness() {
		return "scarlet_shot";
	}

	@Override
	protected void hunt(LivingEntity target) {
		if (rest >= 40 && distanceTo(target) < REACH && hasLineOfSight(target)) {
			read(target);
		} else {
			keep(target, 6, REACH - 2, 1);
		}
	}

	@Override
	protected void always(ServerLevel level) {
		if (preparing() && tickCount % 10 == 0) { // un mot, une syllabe : on l'entend de loin
			playSound(SoundEvents.VILLAGER_WORK_LIBRARIAN, 1, 1);
			playSound(SoundEvents.VILLAGER_AMBIENT, 0.8F, 1.1F + random.nextFloat() * 0.3F);
			level.sendParticles(SoftParticles.ENCHANT, getX(), getEyeY() + 0.5, getZ(), 10, 0.3, 0.3, 0.3, 0.3);
		}
	}

	private void read(LivingEntity target) {
		say(Component.translatable("message.arcanum.recitant." + random.nextInt(WORDS)), 16);
		Vec3[] at = new Vec3[1];
		start(new Move(RaidPose.CALL, READ, RaidPose.AIM, AIM + 12, t -> {
			ServerLevel level = (ServerLevel) level();
			if (t == 0) {
				at[0] = target.position();
				Danger.disc(level, at[0], RADIUS, AIM, this);
			}
			face(at[0]);
			if (t < AIM) {
				Vec3 p = getEyePosition().add(0, 0.9, 0).lerp(at[0], Math.max(0, t - AIM + 10) / 10.0);
				level.sendParticles(SoftParticles.FLAME, p.x, p.y, p.z, 4, 0.12, 0.12, 0.12, 0.01);
			} else if (t == AIM) {
				gesture(RaidPose.SHOOT, 12);
				level.sendParticles(SoftParticles.FLAME, at[0].x, at[0].y + 0.3, at[0].z, 50, RADIUS / 2, 0.3, RADIUS / 2, 0.06);
				playSound(SoundEvents.FIRECHARGE_USE, 1.2F, 0.8F);
				caught(at[0], RADIUS, 2.5).forEach(e -> strike(e, DAMAGE, 3));
			}
		}));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean reading = preparing() || gesture() == RaidPose.AIM;
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && reading && isAlive()) {
			stun(30);
			playSound(SoundEvents.VILLAGER_NO, 1, 1.1F);
		}
		return hurt;
	}
}
