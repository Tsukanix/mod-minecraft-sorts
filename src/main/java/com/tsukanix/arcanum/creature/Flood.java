package com.tsukanix.arcanum.creature;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Adventure;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * La crue s'est enfoncée dans la roche : les monstres qui apparaissent en bas la respirent. Des fissures brillent sur eux ({@code FloodLayer}),
 * leur cri est plus grave, ils sont plus forts, et ils laissent un peu plus. Un joueur caché
 * ne leur échappe pas ({@link BreachGoal}). Certaines nuits, la crue remonte en surface ({@link FloodNight}). Seulement en mode aventure.
 */
public final class Flood {
	/** Pas touché ; violet ; rouge vif, sous la couche {@link #DEEP}. */
	public static final int NONE = 0;
	public static final int VIOLET = 1;
	public static final int RED = 2;

	private static final int SHALLOW = 0;
	private static final int DEEP = -32;
	private static final float SURFACE_CHANCE = 0.03F;
	/** Par force : vie et dégâts en plus, expérience en plus, chance de laisser un morceau de minerai. */
	private static final double[] HEALTH = {0, 0.5, 1};
	private static final float[] DAMAGE = {1, 1.25F, 1.5F};
	private static final int[] EXPERIENCE = {0, 4, 9};
	private static final float[] SHARD = {0, 0.08F, 0.16F};

	private static final AttachmentType<Integer> TOUCHED = AttachmentRegistry.create(Arcanum.id("flood"),
		b -> b.persistent(Codec.INT).syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.all()));

	private Flood() {
	}

	static void init() {
		BreachGoal.init();
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof Mob mob && of(mob) > NONE) {
				BreachGoal.teach(mob);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
			int force = of(dead);
			if (force > NONE && source.getEntity() instanceof ServerPlayer && dead.level() instanceof ServerLevel level) {
				ExperienceOrb.award(level, dead.position(), EXPERIENCE[force]);
				if (dead.getRandom().nextFloat() < SHARD[force]) {
					dead.spawnAtLocation(level, shard(dead));
				}
			}
		});
	}

	/** En surface, l'améthyste ; en bas, un minerai que la crue a durci. */
	private static ItemStack shard(LivingEntity dead) {
		WorldOre[] all = WorldOre.values();
		return new ItemStack(dead.getY() >= SHALLOW ? Items.AMETHYST_SHARD : all[dead.getRandom().nextInt(all.length)].gem());
	}

	/** La force de la crue sur cette créature. */
	public static int of(Entity e) {
		return e.getAttachedOrElse(TOUCHED, NONE);
	}

	/** Un monstre vient d'apparaître : la crue le touche-t-elle ? */
	public static void born(Mob mob, ServerLevelAccessor level, EntitySpawnReason reason) {
		boolean nature = reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION || reason == EntitySpawnReason.SPAWNER;
		if (!nature || !(mob instanceof Enemy) || level.getLevel().dimension() != Level.OVERWORLD || !Adventure.on(level.getLevel().getServer())) {
			return;
		}
		double y = mob.getY();
		int force = y < DEEP ? RED : y < SHALLOW || FloodNight.on(level.getLevel()) || mob.getRandom().nextFloat() < SURFACE_CHANCE ? VIOLET : NONE;
		if (force != NONE) {
			touch(mob, force);
		}
		if (reason == EntitySpawnReason.NATURAL && !(mob instanceof WorldCreature)) {
			CreatureSpawns.beside(mob, level.getLevel());
		}
	}

	/** La crue touche ce monstre, pour toujours. Le Warden, les gardiens et les petits boss sont déjà assez forts. */
	public static void touch(Mob mob, int force) {
		var health = mob.getAttribute(Attributes.MAX_HEALTH);
		if (health == null || mob instanceof Warden || mob instanceof MiniBoss || mob.entityTags().contains(CombatRules.RAID_TAG)) {
			return;
		}
		mob.setAttached(TOUCHED, force);
		health.addOrReplacePermanentModifier(new AttributeModifier(Arcanum.id("flood"), HEALTH[force], AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		mob.setHealth(mob.getMaxHealth());
		BreachGoal.teach(mob);
	}

	/** Ce que ses coups, ses flèches et ses explosions font en plus. */
	public static float damage(@Nullable Entity attacker) {
		return attacker == null ? 1 : DAMAGE[of(attacker)];
	}
}
