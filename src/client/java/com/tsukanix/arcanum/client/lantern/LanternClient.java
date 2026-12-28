package com.tsukanix.arcanum.client.lantern;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.lantern.BeltPayload;
import com.tsukanix.arcanum.lantern.Glow;
import com.tsukanix.arcanum.lantern.Lanterns;
import com.tsukanix.arcanum.spell.Spell;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

/** La touche B : accrocher la lanterne à la ceinture, ou la reprendre. */
public final class LanternClient {
	private LanternClient() {
	}

	/** Prépare la lumière, la lanterne à la ceinture et les lignes ajoutées à la description d'une lanterne. */
	public static void init() {
		LanternLights.init();
		BeltLayer.init();
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			if (Lanterns.is(stack)) {
				Spell spell = Infusion.spellOf(stack);
				if (spell != null) {
					Glow glow = Glow.of(spell);
					lines.add(Component.translatable("item.arcanum.lantern.gift", glow.effect.value().getDisplayName()).withColor(glow.color));
				}
				lines.add(Component.translatable("item.arcanum.lantern.key", Component.keybind("key.arcanum.lantern")).withStyle(ChatFormatting.DARK_AQUA));
			}
		});
	}

	/** Déclare la touche B dans la catégorie d'Arcanum. */
	public static void register(KeyMapping.Category category) {
		KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanum.lantern", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, category));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (key.consumeClick()) {
				if (mc.player != null && ClientPlayNetworking.canSend(BeltPayload.TYPE)) {
					ClientPlayNetworking.send(new BeltPayload());
				}
			}
		});
	}
}
