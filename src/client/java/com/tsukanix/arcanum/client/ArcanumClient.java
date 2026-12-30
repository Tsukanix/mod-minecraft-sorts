package com.tsukanix.arcanum.client;

import com.tsukanix.arcanum.client.combat.CombatHud;
import com.tsukanix.arcanum.client.combat.DangerRenderer;
import com.tsukanix.arcanum.client.fx.ScreenFxClient;
import com.tsukanix.arcanum.client.fx.blast.BlastRenderer;
import com.tsukanix.arcanum.client.hud.ManaHud;
import com.tsukanix.arcanum.client.creature.CreatureRenderer;
import com.tsukanix.arcanum.client.infusion.InfusionScreen;
import com.tsukanix.arcanum.client.input.ArchmageInput;
import com.tsukanix.arcanum.client.input.StaffInput;
import com.tsukanix.arcanum.client.lantern.LanternClient;
import com.tsukanix.arcanum.client.particle.ArcanumParticle;
import com.tsukanix.arcanum.client.pvp.PvpClient;
import com.tsukanix.arcanum.client.raid.RaidCreatureRenderer;
import com.tsukanix.arcanum.client.ruin.KeeperRenderer;
import com.tsukanix.arcanum.client.scope.Scope;
import com.tsukanix.arcanum.client.scope.SunbeamRenderer;
import com.tsukanix.arcanum.client.screen.BlankStaffScreen;
import com.tsukanix.arcanum.client.screen.SpellSelectScreen;
import com.tsukanix.arcanum.client.summon.SummonRenderer;
import com.tsukanix.arcanum.client.weapon.ChainHud;
import com.tsukanix.arcanum.client.weapon.StrokePlayer;
import com.tsukanix.arcanum.client.weapon.ElementArrowRenderer;
import com.tsukanix.arcanum.network.TickPayload;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Entrée du mod côté client : touches, affichage et rendu. Rien ici ne décide d'un effet de jeu : le client envoie ce que fait
 * le joueur et dessine ce que le serveur annonce. Schéma : docs/guide/08-client.md.
 */
public class ArcanumClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		StaffInput.init();
		// Les formes et les particules d'un tick arrivent ensemble : chacune suit ensuite le chemin habituel du jeu.
		ClientPlayNetworking.registerGlobalReceiver(TickPayload.TYPE, (payload, context) -> {
			payload.shapes().forEach(context.player().connection::handleSetEntityData);
			payload.particles().forEach(context.player().connection::handleParticleEvent);
		});
		ArchmageInput.init(); // vague 13
		BlankStaffScreen.register(); // vague 13
		ManaHud.init();
		PvpClient.init(); // Colisée
		Scope.init(); // Perce-soleil
		SunbeamRenderer.init();
		ArcanumParticle.init();
		ScreenFxClient.init();
		BlastRenderer.init(); // champignon du Soleil volé
		SpellSelectScreen.register();
		ChainHud.init(); // 1.0 : la suite de l'arme en main
		StrokePlayer.init(); // le mouvement de chaque coup d'arme
		ElementArrowRenderer.init();
		CombatHud.init(); // grand chantier : combat
		DangerRenderer.init();
		RaidCreatureRenderer.init(); // mode Raid
		SummonRenderer.init(); // créatures des sorts
		CreatureRenderer.init(); // monstres des mondes
		InfusionScreen.register(); // chantier de l'histoire
		LanternClient.init(); // lanternes portées
		com.tsukanix.arcanum.client.bar.BarClient.init(); // deuxième barre d'objets
		KeeperRenderer.init(); // le Garde-sort des ruines
	}
}
