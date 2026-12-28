package com.tsukanix.arcanum.weapon;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Element;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Une flèche élémentaire : une flèche et un bâton, réunis à la table d'infusion. Une seule suffit pour toujours, car l'arc ne la dépense
 * pas ({@code ProjectileWeaponItemMixin}). Textures et modèles : {@code tools/textures/fleches.py}.
 */
public final class ElementArrowItem extends ArrowItem {
	private static final Map<Element, Item> ITEMS = new EnumMap<>(Element.class);

	final Element element;

	private ElementArrowItem(Element element, Properties properties) {
		super(properties);
		this.element = element;
	}

	/** Enregistre une flèche par élément, et ce qui vole quand on la tire. */
	public static void registerItems() {
		ElementArrow.init();
		for (Element e : Element.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(id(e)));
			ITEMS.put(e, Registry.register(BuiltInRegistries.ITEM, key,
				new ElementArrowItem(e, new Item.Properties().setId(key).stacksTo(1).rarity(Rarity.RARE).fireResistant())));
		}
	}

	/** Son nom dans les fichiers : {@code fire_arrow}. */
	public static String id(Element element) {
		return element.name().toLowerCase(Locale.ROOT) + "_arrow";
	}

	/** La flèche de cet élément. */
	public static Item of(Element element) {
		return ITEMS.get(element);
	}

	/** Toutes les flèches, une par élément. */
	public static Collection<Item> all() {
		return Collections.unmodifiableCollection(ITEMS.values());
	}

	@Override
	public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity owner, @Nullable ItemStack weapon) {
		return new ElementArrow(level, owner, stack.copyWithCount(1), weapon);
	}

	/** Lancée sans tireur : personne ne la ramasse, sinon une seule flèche en ferait d'autres. */
	@Override
	public Projectile asProjectile(Level level, Position at, ItemStack stack, Direction direction) {
		return new ElementArrow(level, at, stack.copyWithCount(1));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
		out.accept(Component.translatable("item.arcanum." + id(element) + ".desc").withStyle(ChatFormatting.GRAY));
		out.accept(Component.translatable("item.arcanum.element_arrow.endless").withStyle(ChatFormatting.AQUA));
	}
}
