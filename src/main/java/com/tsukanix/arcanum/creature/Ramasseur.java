package com.tsukanix.arcanum.creature;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Un paysan dont le champ est devenu une ruine. Il tire à l'arbalète, de loin ; si l'on vient trop près, il prend quelque chose dans le
 * sac et s'enfuit avec. Il le garde sur lui : le battre rend tout.
 */
public final class Ramasseur extends Heir {
	static final double REACH = 14;
	private static final float BOLT = 4;
	private static final int AIM = 24;
	private static final int GRAB = 14;
	private static final int TAKEN = 4;
	private static final int RUN = 240;

	private int running;

	Ramasseur(EntityType<? extends Ramasseur> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	public String model() {
		return "ramasseur";
	}

	@Override
	protected String weakness() {
		return "gust";
	}

	/** Porte-t-il quelque chose qui n'est pas à lui ? */
	boolean loaded() {
		return !getItemBySlot(EquipmentSlot.OFFHAND).isEmpty();
	}

	@Override
	protected void hunt(LivingEntity target) {
		if (running > 0) {
			running--;
			if (tickCount % 6 == 0) {
				flee(target.position(), 1.35);
			}
			return;
		}
		double d = distanceTo(target);
		if (d < 2.6 && rest >= 20 && !loaded() && target instanceof ServerPlayer p && !loot(p).isEmpty()) {
			grab(p);
		} else if (rest >= 50 && d < REACH - 1 && hasLineOfSight(target)) {
			aim(target);
		} else {
			keep(target, 6, REACH - 3, 1.05);
		}
	}

	private void aim(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Danger.lane((ServerLevel) level(), position(), REACH, 1.2, yaw, AIM, this);
		playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 1, 0.9F);
		start(new Move(RaidPose.AIM, AIM, RaidPose.SHOOT, 10, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t == 0) {
				shoot(yaw);
			}
		}));
	}

	/** Le carreau s'arrête sur le premier qu'il trouve dans le couloir annoncé. */
	private void shoot(float yaw) {
		ServerLevel level = (ServerLevel) level();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		LivingEntity hit = null;
		double best = REACH;
		for (LivingEntity e : caught(position(), REACH, 3)) {
			Vec3 gap = e.position().subtract(position());
			double ahead = gap.x * way.x + gap.z * way.z;
			if (ahead > 0 && ahead < best && Math.abs(gap.z * way.x - gap.x * way.z) < 0.6 + e.getBbWidth() / 2 && hasLineOfSight(e)) {
				hit = e;
				best = ahead;
			}
		}
		Vec3 from = getEyePosition().add(0, -0.2, 0);
		for (double k = 0.8; k < best; k += 0.8) {
			Vec3 p = from.add(way.scale(k));
			level.sendParticles(SoftParticles.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		playSound(SoundEvents.CROSSBOW_SHOOT, 1.2F, 0.9F);
		if (hit != null) {
			strike(hit, BOLT, 0);
		}
	}

	/** Ce qu'il oserait prendre : un tas ordinaire au fond du sac, jamais la barre du bas, un outil ou un objet du mod. */
	private static List<Integer> loot(ServerPlayer p) {
		List<Integer> out = new ArrayList<>();
		for (int i = 9; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.isStackable() && !BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals(Arcanum.MOD_ID)) {
				out.add(i);
			}
		}
		return out;
	}

	private void grab(ServerPlayer p) {
		face(p.position());
		Danger.disc((ServerLevel) level(), position(), 2.6, GRAB, this);
		playSound(SoundEvents.BUNDLE_INSERT, 1.2F, 0.7F);
		start(new Move(RaidPose.SLASH_READY, GRAB, RaidPose.SLASH, 8, t -> {
			if (t == 0 && caught(position(), 2.6, 2).contains(p)) {
				steal(p);
			}
		}));
	}

	void steal(ServerPlayer p) {
		List<Integer> loot = loot(p);
		if (loaded() || loot.isEmpty()) {
			return;
		}
		ItemStack taken = p.getInventory().removeItem(loot.get(random.nextInt(loot.size())), TAKEN);
		p.sendSystemMessage(Component.translatable("message.arcanum.heirs.stolen", taken.getHoverName(), taken.getCount()));
		setItemSlot(EquipmentSlot.OFFHAND, taken);
		setGuaranteedDrop(EquipmentSlot.OFFHAND);
		setPersistenceRequired(); // on peut toujours le retrouver
		running = RUN;
		playSound(SoundEvents.BUNDLE_REMOVE_ONE, 1.4F, 0.8F);
	}

	@Override
	public void remove(RemovalReason reason) {
		if (reason == RemovalReason.DISCARDED && loaded() && level() instanceof ServerLevel level) {
			spawnAtLocation(level, getItemBySlot(EquipmentSlot.OFFHAND).copy()); // effacé, il laisse quand même ce qu'il a pris
		}
		super.remove(reason);
	}
}
