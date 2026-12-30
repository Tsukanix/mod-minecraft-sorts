package com.tsukanix.arcanum.weapon;

import java.util.function.Consumer;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Un arc réglé par rapport à celui de Minecraft : vitesse pour le bander, vitesse, chute et dégâts de ses flèches. Tout le reste (flèches,
 * enchantements) est le même.
 */
public final class LightBowItem extends BowItem {
	/** Dégâts d'une flèche de Minecraft, avant sa vitesse. */
	private static final double BASE_DAMAGE = 2;

	/** La chute d'une flèche tirée par un de nos arcs. Le client la connaît aussi, sinon elle sauterait à l'écran. */
	private static final AttachmentType<Float> FALL = AttachmentRegistry.create(Arcanum.id("arrow_fall"),
		b -> b.persistent(Codec.FLOAT).syncWith(ByteBufCodecs.FLOAT.cast(), AttachmentSyncPredicate.all()));

	/** Combien de fois plus vite il se bande. */
	private final float draw;
	/** Vitesse de ses flèches, comparée à l'arc. */
	private final float speed;
	/** Leur chute, comparée à l'arc : plus c'est petit, plus elles volent droit. */
	private final float fall;
	/** Leurs dégâts de près, comparés à l'arc. */
	private final float power;

	LightBowItem(Properties properties, float draw, float speed, float fall, float power) {
		super(properties);
		this.draw = draw;
		this.speed = speed;
		this.fall = fall;
		this.power = power;
	}

	/** Combien de fois plus vite que d'habitude cette flèche tombe. */
	public static float fall(AbstractArrow arrow) {
		return arrow.getAttachedOrElse(FALL, 1F);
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
			arrow.setBaseDamage(BASE_DAMAGE * power / speed); // le jeu multiplie par la vitesse de la flèche
			arrow.setAttached(FALL, fall);
		}
		return shot;
	}

	@Override
	protected void shootProjectile(LivingEntity shooter, Projectile shot, int index, float power, float uncertainty, float angle, @Nullable LivingEntity target) {
		super.shootProjectile(shooter, shot, index, power * speed, uncertainty, angle, target);
	}

	/** Ses chiffres, comparés à l'arc de Minecraft. */
	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
		out.accept(Component.translatable("item.arcanum.bow.compared").withStyle(ChatFormatting.GRAY));
		line(out, "draw", draw);
		line(out, "speed", speed);
		line(out, "fall", fall);
		line(out, "power", power);
	}

	private static void line(Consumer<Component> out, String what, float part) {
		out.accept(Component.literal(" ").append(Component.translatable("item.arcanum.bow." + what, Math.round(part * 100))).withStyle(ChatFormatting.DARK_GREEN));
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
