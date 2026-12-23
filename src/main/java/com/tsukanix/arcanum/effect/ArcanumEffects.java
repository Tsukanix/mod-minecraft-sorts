package com.tsukanix.arcanum.effect;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Effets d'Arcanum. */
public final class ArcanumEffects {
	/**
	 * Pas lunaire (Lune volée, vague 8b) : on marche sur la glace sans glisser (voir LivingEntityMixin) et la touche Q
	 * avec le bâton fait tomber un pilier de glace. Vague 9 : on court plus vite (+40 %, comme Vitesse II) et on saute
	 * plus haut (≈ Saut amélioré II, sans dégâts de chute en plus).
	 */
	public static final Holder<MobEffect> MOON_STRIDE = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
		ResourceKey.create(Registries.MOB_EFFECT, Arcanum.id("moon_stride")),
		new Effect(MobEffectCategory.BENEFICIAL, 0xBFE6FF)
			.addAttributeModifier(Attributes.MOVEMENT_SPEED, Arcanum.id("effect.moon_stride.speed"), 0.4,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
			.addAttributeModifier(Attributes.JUMP_STRENGTH, Arcanum.id("effect.moon_stride.jump"), 0.2,
				AttributeModifier.Operation.ADD_VALUE)
			.addAttributeModifier(Attributes.SAFE_FALL_DISTANCE, Arcanum.id("effect.moon_stride.fall"), 3.0,
				AttributeModifier.Operation.ADD_VALUE));

	private ArcanumEffects() {
	}

	/** Enregistre les effets de potion du mod. */
	public static void init() {
		// charge la classe : les effets sont enregistrés par les champs statiques
	}

	/** MobEffect a un constructeur protégé. */
	private static final class Effect extends MobEffect {
		Effect(MobEffectCategory category, int color) {
			super(category, color);
		}
	}
}
