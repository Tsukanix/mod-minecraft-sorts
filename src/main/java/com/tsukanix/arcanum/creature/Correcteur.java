package com.tsukanix.arcanum.creature;

import java.util.Map;
import java.util.WeakHashMap;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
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
 * Marge : un encrier à binocle qui relit tout le monde. Son trait rouge raye le dernier sort lancé, qui ne revient que plus tard. Il rature
 * aussi le premier coup qu'il reçoit, puis doit retremper sa plume : beaucoup de petites fautes à la fois, et il ne sait plus où donner du trait.
 */
public final class Correcteur extends WorldCreature {
	private static final DustParticleOptions RED = new DustParticleOptions(0xD8263A, 1.1F);
	private static final double LENGTH = 9;
	private static final double WIDTH = 1.8;
	private static final int AIMING = 28;
	private static final float STROKE = 4;
	/** Le sort rayé ne revient qu'après huit secondes. */
	static final int STRUCK_OUT = 160;
	private static final float ERASES = 8;
	private static final int DIPS = 40;

	private static final Map<ServerPlayer, Spell> LAST = new WeakHashMap<>();

	private int dry;

	Correcteur(EntityType<? extends Correcteur> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.STEP_HEIGHT, 1.1);
	}

	/** Un joueur vient de lancer ce sort : c'est celui-là qu'on lui rayerait. */
	public static void noted(ServerPlayer p, Spell spell) {
		LAST.put(p, spell);
	}

	/** Raye le dernier sort de ce joueur. */
	static void strikeOut(ServerPlayer p) {
		Spell spell = LAST.remove(p);
		if (spell != null) {
			SpellCaster.delay(p, spell, STRUCK_OUT);
			p.sendSystemMessage(Component.translatable("message.arcanum.correcteur", spell.displayName().withStyle(ChatFormatting.STRIKETHROUGH)).withStyle(ChatFormatting.RED), true);
		}
	}

	@Override
	public String model() {
		return "correcteur";
	}

	@Override
	protected String weakness() {
		return "copper_swarm";
	}

	@Override
	protected void always(ServerLevel level) {
		dry--;
		if (tickCount % 14 == 0) { // il goutte
			level.sendParticles(RED, getX(), getY() + 0.2, getZ(), 1, 0.2, 0.05, 0.2, 0);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		if (rest >= 40 && d < LENGTH - 1.5 && Math.abs(target.getY() - getY()) < 2.5 && hasLineOfSight(target)) {
			stroke(target);
		} else if (tickCount % 8 == 0) {
			if (d > LENGTH - 3) {
				getNavigation().moveTo(target, 1);
			} else if (d < 3.5) {
				Vec3 away = position().add(position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(5));
				getNavigation().moveTo(away.x, away.y, away.z, 1);
			}
		}
	}

	/** Il lève sa plume, ajuste son binocle, et tire un trait bien droit. */
	private void stroke(LivingEntity target) {
		ServerLevel level = (ServerLevel) level();
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Vec3 from = position();
		Danger.lane(level, from, LENGTH, WIDTH, yaw, AIMING, this);
		playSound(SoundEvents.VILLAGER_WORK_CARTOGRAPHER, 1.6F, 0.7F);
		start(new Move(RaidPose.SLASH_READY, AIMING, RaidPose.SLASH, 16, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t != 1) {
				return;
			}
			playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 1.5F);
			playSound(SoundEvents.INK_SAC_USE, 1.6F, 0.7F);
			for (double k = 0.6; k < LENGTH; k += 0.15) { // le trait reste un instant à hauteur de poitrine
				Vec3 p = from.add(way.scale(k));
				level.sendParticles(RED, p.x, p.y + 0.9, p.z, 1, 0.02, 0.02, 0.02, 0);
			}
			for (LivingEntity e : caught(from.add(way.scale(LENGTH / 2)), LENGTH / 2, 2)) {
				Vec3 gap = e.position().subtract(from);
				if (Math.abs(gap.x * way.z - gap.z * way.x) < WIDTH / 2 + 0.3 && strike(e, STROKE, 0) && e instanceof ServerPlayer p) {
					strikeOut(p);
				}
			}
		}));
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		float worth = super.taken(source, damage, cast);
		if (dry > 0 || stunned()) {
			return worth;
		}
		dry = DIPS;
		playSound(SoundEvents.INK_SAC_USE, 1.4F, 1.3F);
		if (level() instanceof ServerLevel level) {
			for (int i = -6; i <= 6; i++) { // la rature, en travers de lui
				level.sendParticles(RED, getX() + i * 0.09, getY() + 1 + i * 0.09, getZ(), 1, 0.02, 0.02, 0.02, 0);
			}
		}
		return Math.max(0, worth - ERASES);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.VILLAGER_WORK_CARTOGRAPHER;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.GLASS.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return block(SoundEvents.GLASS.breakSound());
	}
}
