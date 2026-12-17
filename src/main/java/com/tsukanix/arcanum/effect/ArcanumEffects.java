package com.tsukanix.arcanum.effect;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Effets d'Arcanum. */
public final class ArcanumEffects {
	/**
	 * Pas lunaire (Lune volée, vague 8b) : on marche sur la glace sans glisser (voir LivingEntityMixin) et la touche Q
	 * avec le bâton fait tomber un pilier de glace.
	 */
	public static final Holder<MobEffect> MOON_STRIDE = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
		net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.MOB_EFFECT, Arcanum.id("moon_stride")),
		new Effect(MobEffectCategory.BENEFICIAL, 0xBFE6FF));

	private ArcanumEffects() {
	}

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
