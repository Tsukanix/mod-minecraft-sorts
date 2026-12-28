package com.tsukanix.arcanum.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.client.scope.Scope;
import com.tsukanix.arcanum.client.screen.SpellSelectScreen;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.network.CastInputPayload;
import com.tsukanix.arcanum.network.CastInputPayload.Action;
import com.tsukanix.arcanum.network.SelectSpellPayload;
import com.tsukanix.arcanum.network.SpellControlsPayload;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.SpellControls;
import com.tsukanix.arcanum.weapon.Arms;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;

/**
 * Lit les entrées du bâton côté client et les envoie au serveur (docs/DESIGN-SORTS.md §2.2).
 * Utilise les touches vanilla « Utiliser » (clic droit) et « Attaquer » (clic gauche) : configurables dans Contrôles.
 * Lu au DÉBUT du tick client, avant que Minecraft ne traite lui-même ces touches.
 */
public final class StaffInput {
	/** Lance le sort de l'objet infusé tenu en main : une touche à part, le clic droit de l'objet reste libre. */
	private static KeyMapping infused;
	private static boolean useWasDown;
	private static boolean attackWasDown;
	/** Commandes prises par le sort en cours ou un pouvoir (SpellControls), envoyées par le serveur. */
	private static int controls;

	private StaffInput() {
	}

	/** Branche la lecture des clics, de la molette et des touches du bâton, et les contrôles demandés par le serveur. */
	public static void init() {
		ClientTickEvents.START_CLIENT_TICK.register(StaffInput::tick);
		ClientPlayNetworking.registerGlobalReceiver(SpellControlsPayload.TYPE, (payload, context) -> controls = payload.flags());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> controls = 0);
	}

	/** Déclare la touche des objets infusés. */
	public static void register(KeyMapping.Category category) {
		infused = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanum.infused", InputConstants.Type.KEYBOARD, InputConstants.KEY_G, category));
	}

	/** La touche qui lance ce que ce joueur tient, ou null s'il ne tient rien de magique. */
	private static @Nullable KeyMapping trigger(Minecraft mc, LocalPlayer player) {
		if (holdsStaff(player)) {
			return mc.options.keyUse;
		}
		if (player == null || Infusion.of(player.getMainHandItem()) == null) {
			return null;
		}
		return Arms.castsOnUse(player.getMainHandItem()) ? mc.options.keyUse : infused; // la baguette se lance comme un bâton
	}

	/** Ce joueur tient-il un bâton d'Arcanum en main principale ? */
	public static boolean holdsStaff(LocalPlayer player) {
		return player != null && StaffItem.isStaff(player.getMainHandItem());
	}

	/** Vague 11 : bâton à plusieurs sorts en main (maître, souvenirs ou Colisée ; choix : touche R, molette) ; un bâton dédié garde son sort. */
	public static boolean holdsMasterStaff(LocalPlayer player) {
		return player != null && (player.getMainHandItem().is(ModItems.STAFF) || player.getMainHandItem().is(ModItems.MEMORY_STAFF)
			|| player.getMainHandItem().is(Colosseum.PVP_STAFF));
	}

	private static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		KeyMapping cast = trigger(mc, player);
		if (cast == null || mc.gui.screen() != null) {
			if (useWasDown) {
				send(mc.gui.screen() instanceof SpellSelectScreen ? Action.SWITCH : Action.CANCEL);
				useWasDown = false;
			}
			return;
		}

		boolean useDown = cast.isDown();
		if (useDown && !useWasDown) {
			send(Action.PRESS);
		} else if (!useDown && useWasDown) {
			send(Action.RELEASE);
		}
		useWasDown = useDown;

		// Clic droit : on avale les clics pour que Minecraft n'utilise pas le bâton en plus.
		while (cast.consumeClick()) {
			// rien
		}
		// Clic gauche pendant le maintien = action secondaire (au lieu d'attaquer).
		// Relâché pendant le maintien = SECONDARY_RELEASE (Faille : fin du trait tracé en glissant).
		boolean attackDown = mc.options.keyAttack.isDown();
		boolean sustain = (controls & SpellControls.SUSTAIN) != 0;
		if (useDown || sustain) {
			while (mc.options.keyAttack.consumeClick()) {
				send(Action.SECONDARY);
			}
			if (attackWasDown && !attackDown) {
				send(Action.SECONDARY_RELEASE);
			}
		}
		attackWasDown = attackDown;
		if (sustain || Scope.active()) {
			// Le sort a la main sur le clic gauche : pas de frappe ni de minage continus pendant qu'il est maintenu.
			mc.options.keyAttack.setDown(false);
		}
		// Touche Q (jeter) : pouvoir du sort ou de l'effet actif, au lieu de jeter le bâton.
		if ((controls & SpellControls.ABILITY) != 0) {
			while (mc.options.keyDrop.consumeClick()) {
				send(Action.ABILITY);
			}
		}
	}

	/** Appelé par la molette (mixin) quand le joueur est accroupi avec le bâton. Retourne true si consommé. */
	public static boolean onScroll(double delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (delta == 0 || mc.gui.screen() != null || !holdsMasterStaff(player) || !player.isShiftKeyDown()) {
			return false;
		}
		Identifier next = Loadout.held(player).offset(delta > 0 ? -1 : 1);
		if (next != null && mc.getConnection() != null && ClientPlayNetworking.canSend(SelectSpellPayload.TYPE)) {
			ClientPlayNetworking.send(new SelectSpellPayload(next));
		}
		return true;
	}

	private static void send(Action action) {
		// Déconnecté (sortie du monde pendant un maintien) ou serveur sans Arcanum : send() lèverait une exception.
		if (Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(CastInputPayload.TYPE)) {
			ClientPlayNetworking.send(new CastInputPayload(action));
		}
	}
}
