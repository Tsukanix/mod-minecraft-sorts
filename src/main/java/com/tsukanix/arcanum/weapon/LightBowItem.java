package com.tsukanix.arcanum.weapon;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Un arc qui se bande plus vite ou plus lentement que celui de Minecraft. Le reste (flèches, enchantements) est le même. */
public final class LightBowItem extends BowItem {
	/** Dégâts d'une flèche de Minecraft, avant sa vitesse. */
	private static final double BASE_DAMAGE = 2;

	/** Combien de fois plus vite il se bande. */
	private final float draw;
	/** Part des dégâts de ses flèches, comparée à l'arc. */
	private final float power;

	LightBowItem(Properties properties, float draw, float power) {
		super(properties);
		this.draw = draw;
		this.power = power;
	}

	/** Est-ce un de nos arcs ? */
	public static boolean is(ItemStack stack) {
		return stack.getItem() instanceof LightBowItem;
	}

	/** En combien de ticks cet arc est bandé ; {@code usual} pour tout autre objet. */
	public static float drawTicks(ItemStack stack, float usual) {
		return stack.getItem() instanceof LightBowItem bow ? usual / bow.draw : usual;
	}

	@Override
	protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean critical) {
		Projectile shot = super.createProjectile(level, shooter, weapon, ammo, critical);
		if (shot instanceof AbstractArrow arrow) {
			arrow.setBaseDamage(BASE_DAMAGE * power);
		}
		return shot;
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity shooter, int left) {
		int full = getUseDuration(stack, shooter);
		boolean shot = super.releaseUsing(stack, level, shooter, full - Math.round((full - left) * draw));
		if (shot && shooter instanceof ServerPlayer p) {
			Chains.freeArrow(p);
		}
		return shot;
	}
}
