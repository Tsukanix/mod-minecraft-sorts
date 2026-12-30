package com.tsukanix.arcanum.combat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;

/** Quelles bêtes les armes et les sorts touchent comme des monstres, et lesquelles restent à l'abri. */
public final class Beasts {
	private Beasts() {
	}

	/** Une bête sauvage ou d'élevage : on la chasse avec les mêmes gestes que les monstres. */
	public static boolean game(Entity e) {
		return e instanceof Mob mob && !(e instanceof Enemy) && !(e instanceof AbstractVillager) && !(e instanceof Allay)
			&& mob.getType().getCategory() != MobCategory.MISC && !kept(e) && !mob.hasCustomName() && !mob.isLeashed();
	}

	/** Une bête qui a un maître, ou qui en porte un : apprivoisée, sellée ou montée. */
	public static boolean kept(Entity e) {
		return !(e instanceof Enemy) && e instanceof Mob mob && (e instanceof TamableAnimal pet && pet.isTame() || e instanceof AbstractHorse horse && horse.isTamed()
			|| e instanceof OwnableEntity owned && owned.getOwnerReference() != null || mob.isSaddled() || mob.hasControllingPassenger());
	}
}
