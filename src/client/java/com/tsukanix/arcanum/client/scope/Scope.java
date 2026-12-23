package com.tsukanix.arcanum.client.scope;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.network.ScopePayload;
import com.tsukanix.arcanum.spell.impl.SunpiercerSpell;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Lunette de Perce-soleil : zoom ×3 en douceur, souris ralentie d'autant, main et viseur cachés, recul.
 * Le serveur l'ouvre et la ferme ({@link ScopePayload}) ; ici on la ferme aussi dès que le joueur relâche, meurt, change
 * d'objet, ouvre un écran ou quitte la vue à la première personne. Le zoom ne peut donc pas rester coincé.
 */
public final class Scope {
	private static final Identifier LENS = Arcanum.id("textures/fx/sunpiercer_scope.png");
	private static final Identifier BULLET = Arcanum.id("textures/fx/sunpiercer_bullet.png");
	private static final Identifier SPENT = Arcanum.id("textures/fx/sunpiercer_spent.png");
	/** La Faille n'a pas de zoom ; celui-ci est franc, comme une vraie lunette. */
	private static final float ZOOM = 3.2F;
	private static final float OPEN_SECONDS = 0.16F;
	private static final float CLOSE_SECONDS = 0.11F;
	/** Recul en degrés, tick par tick : monte d'un coup, redescend presque à sa place. */
	private static final float[] KICK = { -1.7F, -1.1F, 0.2F, 0.45F, 0.5F, 0.4F, 0.3F, 0.2F, 0.1F };

	private static boolean open;
	private static int bullets;
	private static int slot;
	private static float progress;
	private static long last;
	private static int kick = KICK.length;
	private static float sway;
	private static long shotAt;

	private Scope() {
	}

	/** Branche la lunette de Perce-soleil : ouverture, fermeture, dessin. */
	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(ScopePayload.TYPE, (payload, context) -> receive(payload, context.player()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
		ClientTickEvents.END_CLIENT_TICK.register(Scope::tick);
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Arcanum.id("scope"), Scope::extract);
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> new HudElement() {
			@Override
			public void update(DeltaTracker delta) {
				vanilla.update(delta);
			}

			@Override
			public void extractRenderState(GuiGraphicsExtractor g) {
				if (!active()) {
					vanilla.extractRenderState(g);
				}
			}
		});
	}

	private static void receive(ScopePayload payload, LocalPlayer player) {
		if (payload.bullets() < 0) {
			open = false;
			return;
		}
		if (!payload.shot()) {
			open = true;
			slot = player.getInventory().getSelectedSlot();
		}
		bullets = payload.bullets();
		if (payload.shot()) {
			kick = 0;
			sway = (player.getRandom().nextFloat() - 0.5F) * 0.5F;
			shotAt = System.nanoTime();
		}
	}

	private static void reset() {
		open = false;
		progress = 0;
		kick = KICK.length;
	}

	/** En train de viser, à l'instant même. */
	public static boolean active() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		return open && p != null && p.isAlive() && !p.isSpectator() && mc.gui.screen() == null && mc.options.keyUse.isDown()
			&& mc.options.getCameraType().isFirstPerson() && p.getInventory().getSelectedSlot() == slot;
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null) {
			reset();
			return;
		}
		if (open && (p.getInventory().getSelectedSlot() != slot || !p.isAlive())) {
			open = false; // revenir sur le bâton ne rouvre pas la lunette
		}
		if (kick < KICK.length) {
			p.setXRot(Math.clamp(p.getXRot() + KICK[kick], -90F, 90F));
			p.setYRot(p.getYRot() + (kick < 2 ? sway : -sway * 0.2F));
			kick++;
		}
	}

	/** Avance l'ouverture selon le temps réel ; 0 fermée, 1 ouverte. */
	private static float eased() {
		long now = System.nanoTime();
		float dt = Math.min(0.1F, (now - last) / 1.0E9F);
		last = now;
		progress = active() ? Math.min(1, progress + dt / OPEN_SECONDS) : Math.max(0, progress - dt / CLOSE_SECONDS);
		return progress * progress * (3 - 2 * progress);
	}

	/** Grossissement en ce moment (1 : aucun). */
	private static float zoom() {
		return (float) Math.pow(ZOOM, progress * progress * (3 - 2 * progress));
	}

	/** Champ de vision, appelé à chaque image. */
	public static float fov(float fov) {
		if (eased() <= 0) {
			return fov;
		}
		return (float) Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(fov) / 2) / zoom()));
	}

	/** Mouvement de souris, ralenti comme l'image est grossie. */
	public static double turn(double amount) {
		return progress <= 0 ? amount : amount / zoom();
	}

	private static void extract(GuiGraphicsExtractor g) {
		if (progress < 0.35F || !active()) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		float since = (System.nanoTime() - shotAt) / 1.0E9F;
		float jolt = since < 0.3F ? 1 + 0.07F * (1 - since / 0.3F) : 1;
		// Le rond tient dans le plus petit côté, quelle que soit la forme de l'écran ; le reste est noir.
		float side = Math.min(w, h) * jolt;
		float x = (w - side) / 2;
		float y = (h - side) / 2;
		int black = 0xFF000000;
		if (x > 0) {
			g.fill(0, 0, Mth.ceil(x) + 1, h, black);
			g.fill(Mth.floor(x + side) - 1, 0, w, h, black);
		}
		if (y > 0) {
			g.fill(0, 0, w, Mth.ceil(y) + 1, black);
			g.fill(0, Mth.floor(y + side) - 1, w, h, black);
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(side / 256F, side / 256F);
		g.blit(GuiPipeline.TEXTURED, LENS, 0, 0, 0F, 0F, 256, 256, 256, 256);
		// Les trois balles, en bas à droite dans le rond.
		for (int i = 0; i < SunpiercerSpell.BULLETS; i++) {
			g.blit(GuiPipeline.TEXTURED, i < bullets ? BULLET : SPENT, 164 + i * 11, 176, 0F, 0F, 9, 22, 9, 22);
		}
		// Prochaine balle : une petite barre qui se remplit.
		if (bullets > 0 && since < 0.4F) {
			g.fill(164, 201, 195, 203, 0x80401808);
			g.fill(164, 201, 164 + Math.round(31 * since / 0.4F), 203, 0xFFFF9A3C);
		}
		g.pose().popMatrix();
	}
}
