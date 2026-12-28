package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.skill.Tree;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Position;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;

/** Une flèche élémentaire en vol. Elle fait les dégâts d'une flèche, puis l'effet de son élément, le même que pour toutes les armes. */
public final class ElementArrow extends AbstractArrow {
	private static final EntityDataAccessor<Integer> ELEMENT = SynchedEntityData.defineId(ElementArrow.class, EntityDataSerializers.INT);
	private static final float TRAIL = 0.7F;
	private static final int BURST = 10;

	/** Même taille et même suivi que la flèche de Minecraft. */
	public static final EntityType<ElementArrow> TYPE = register();

	ElementArrow(EntityType<ElementArrow> type, Level level) {
		super(type, level);
	}

	ElementArrow(Level level, LivingEntity owner, ItemStack stack, @Nullable ItemStack weapon) {
		super(TYPE, owner, level, stack, weapon);
		take(stack);
	}

	ElementArrow(Level level, Position at, ItemStack stack) {
		super(TYPE, at.x(), at.y(), at.z(), level, stack, null);
		take(stack);
	}

	private static EntityType<ElementArrow> register() {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Arcanum.id("element_arrow"));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<ElementArrow>of(ElementArrow::new, MobCategory.MISC)
			.noLootTable().sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20).build(key));
	}

	/** Charge la classe, donc le type, avant le gel des registres. */
	static void init() {
	}

	private void take(ItemStack stack) {
		if (stack.getItem() instanceof ElementArrowItem item) {
			entityData.set(ELEMENT, item.element.ordinal());
		}
	}

	/** Son élément, connu des deux côtés. */
	public Element element() {
		return Element.values()[Math.floorMod(entityData.get(ELEMENT), Element.values().length)];
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(ELEMENT, 0);
	}

	/** L'élément n'est pas sauvé à part : il se relit sur l'objet que la flèche garde. */
	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		take(getPickupItemStackOrigin());
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && !isInGround()) {
			level().addParticle(ArcanumParticles.of(ArcanumParticles.GLOW, element().color, TRAIL), getX(), getY(), getZ(), 0, 0, 0);
		}
	}

	/** Le coup du jeu n'est pas encore réglé : l'élément attend la fin du tick, comme les suites d'armes. */
	@Override
	protected void doPostHurtEffects(LivingEntity target) {
		super.doPostHurtEffects(target);
		if (!(getOwner() instanceof ServerPlayer p)) {
			return;
		}
		Element element = element();
		Tree held = getWeaponItem() == null ? null : Tree.ofWeapon(getWeaponItem());
		Tree tree = held == null ? Tree.BOW : held;
		Arms.later(p, 0, () -> {
			Gesture g = Gesture.elemental(p, tree, element);
			Look.burst(g.level, target.getBoundingBox().getCenter(), element.color, BURST);
			Elements.touch(g, target);
			if (target.isAlive() && element.mark() != null) {
				Combat.mark(target, element.mark());
			}
		});
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		return new ItemStack(Items.ARROW);
	}
}
