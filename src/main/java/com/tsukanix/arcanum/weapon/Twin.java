package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.skill.Tree;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Une dague dans chaque main. Le même clic frappe avec l'une, puis avec l'autre : plus vite, mais la deuxième main est plus faible et la
 * garde laisse passer plus. Avec une seule dague, rien ne change.
 */
public final class Twin {
	/** La deuxième main frappe à cette part de la force de sa dague. */
	static final float OFF_PART = 0.5F;
	/** Les deux mains se relaient : les coups se suivent plus vite. */
	private static final double SPEED = 0.35;
	/** Part des dégâts qui traverse la garde. */
	static final float GUARD = 0.85F;
	/** Après cette pause, le premier coup revient à la main principale. */
	public static final int PAUSE = 30;

	private static final Identifier FASTER = Arcanum.id("arms_twin");
	private static final Identifier OFF_BLADE = Arcanum.id("arms_twin_blade");

	private Twin() {
	}

	/** Tient-il une dague dans chaque main ? Marche des deux côtés. */
	public static boolean daggers(Player p) {
		return Arms.held(p) == Tree.DAGGER && Tree.ofWeapon(p.getOffhandItem()) == Tree.DAGGER;
	}

	/** Un vrai clic : c'est ici, et seulement ici, que les deux mains alternent. {@code blow} est l'attaque de Minecraft. */
	public static void attack(ServerPlayer p, Entity target, Runnable blow) {
		ArmsState s = ArmsState.of(p);
		if (!daggers(p)) {
			s.offNext = false;
			blow.run();
			return;
		}
		boolean off = s.offNext && ArmsState.now() - s.twinAt <= PAUSE;
		s.offNext = !off;
		s.twinAt = ArmsState.now();
		if (target instanceof LivingEntity living && p.getAttackStrengthScale(0.5F) >= Chains.READY) {
			living.damageCooldownTime = 0; // sinon l'immunité laissée par une main efface le coup de l'autre
		}
		if (off) {
			offHand(p, s, blow);
		} else {
			blow.run();
		}
	}

	/** Le temps d'un coup, la deuxième dague passe dans la main qui frappe : ses enchantements, son infusion et son usure sont les siens. */
	private static void offHand(ServerPlayer p, ArmsState s, Runnable blow) {
		AttributeInstance damage = p.getAttribute(Attributes.ATTACK_DAMAGE);
		double other = blade(p.getOffhandItem()) - blade(p.getMainHandItem());
		swap(p);
		if (damage != null) {
			damage.addOrUpdateTransientModifier(new AttributeModifier(OFF_BLADE, other, AttributeModifier.Operation.ADD_VALUE));
		}
		s.offBlow = true;
		try {
			blow.run();
		} finally {
			s.offBlow = false;
			if (damage != null) {
				damage.removeModifier(OFF_BLADE);
			}
			swap(p);
			if (p.getOffhandItem().isEmpty()) {
				rearm(p); // en cassant, elle a emporté la force et la vitesse de la main qui frappe
			}
		}
	}

	/** Rend à la main principale la force et la vitesse de sa dague. */
	private static void rearm(ServerPlayer p) {
		p.getMainHandItem().forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
			AttributeInstance mine = p.getAttribute(attribute);
			if (mine != null) {
				mine.addOrUpdateTransientModifier(modifier);
			}
		});
	}

	/** Échange ce que les mains tiennent à cet instant : une dague cassée ou lâchée pendant le coup ne revient donc jamais. */
	private static void swap(ServerPlayer p) {
		Inventory bag = p.getInventory();
		ItemStack off = bag.getItem(Inventory.SLOT_OFFHAND);
		bag.setItem(Inventory.SLOT_OFFHAND, bag.setSelectedItem(off));
	}

	private static double blade(ItemStack stack) {
		double[] sum = {0};
		stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).forEach(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
			if (attribute.is(Attributes.ATTACK_DAMAGE) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
				sum[0] += modifier.amount();
			}
		});
		return sum[0];
	}

	/** La part de sa force que porte le coup en cours : moins d'un seulement pendant un coup de la deuxième main. */
	public static float part(ServerPlayer p) {
		return ArmsState.of(p).offBlow ? OFF_PART : 1;
	}

	/** Deux dagues en main accélèrent les coups ; en ranger une rend la vitesse d'avant. */
	static void tick(ServerPlayer p) {
		AttributeInstance speed = p.getAttribute(Attributes.ATTACK_SPEED);
		if (speed == null) {
			return;
		}
		if (!daggers(p)) {
			speed.removeModifier(FASTER);
		} else if (!speed.hasModifier(FASTER)) {
			speed.addTransientModifier(new AttributeModifier(FASTER, SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}
}
