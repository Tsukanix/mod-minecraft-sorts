package com.tsukanix.arcanum.client.creature;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.creature.BrumeOubli;
import com.tsukanix.arcanum.creature.CreatureSpawns;
import com.tsukanix.arcanum.creature.GrandBlanc;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

/** Ce que les monstres du monde sans nom font oublier : la vie et la mana dans la Brume, les couleurs et les bruits près du Grand Blanc. */
public final class Oblivion {
	/** Les cœurs reviennent un peu après qu'on est sorti. */
	private static final int LINGERS = 50;
	private static final Identifier[] WHITE = {Arcanum.id("blank_3"), Arcanum.id("blank_2"), Arcanum.id("blank_1")};

	private static int forgotten;
	private static int pale;

	private Oblivion() {
	}

	/** Branche la recherche des monstres proches et cache la barre de vie quand il le faut. */
	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Oblivion::tick);
		HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, vanilla -> new HudElement() {
			@Override
			public void update(DeltaTracker delta) {
				vanilla.update(delta);
			}

			@Override
			public void extractRenderState(GuiGraphicsExtractor g) {
				if (!forgotten()) {
					vanilla.extractRenderState(g);
				}
			}
		});
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			forgotten = 0;
			pale = 0;
			return;
		}
		if (forgotten > 0) {
			forgotten--;
		}
		if (mc.level.getGameTime() % 5 != 0) {
			return;
		}
		var near = mc.player.getBoundingBox();
		if (!mc.level.getEntities(CreatureSpawns.BRUME_OUBLI, near.inflate(BrumeOubli.FORGETS), e -> e.clouds() && e.distanceTo(mc.player) < BrumeOubli.FORGETS).isEmpty()) {
			forgotten = LINGERS;
		}
		pale = 0;
		for (GrandBlanc e : mc.level.getEntities(CreatureSpawns.GRAND_BLANC, near.inflate(GrandBlanc.FADES), GrandBlanc::isAlive)) {
			pale = Math.max(pale, GrandBlanc.SPOTS - e.colours()); // chaque tache rend un peu de couleur au monde
		}
	}

	/** A-t-on oublié combien il reste de vie et de mana ? */
	public static boolean forgotten() {
		return forgotten > 0;
	}

	/** L'effet qui pâlit l'écran, ou null. */
	public static @Nullable Identifier effect() {
		return pale == 0 ? null : WHITE[WHITE.length - pale];
	}

	/** Près du Grand Blanc, les bruits du monde se taisent ; ceux qui préviennent d'un danger restent. */
	public static boolean silences(SoundSource source) {
		return pale > 0 && (source == SoundSource.AMBIENT || source == SoundSource.WEATHER || source == SoundSource.MUSIC || source == SoundSource.NEUTRAL);
	}
}
