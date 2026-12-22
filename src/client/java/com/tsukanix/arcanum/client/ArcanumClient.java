package com.tsukanix.arcanum.client;

import com.tsukanix.arcanum.client.hud.ManaHud;
import com.tsukanix.arcanum.client.input.StaffInput;

import net.fabricmc.api.ClientModInitializer;

public class ArcanumClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		StaffInput.init();
		com.tsukanix.arcanum.client.input.ArchmageInput.init(); // vague 13
		com.tsukanix.arcanum.client.screen.BlankStaffScreen.register(); // vague 13
		ManaHud.init();
		com.tsukanix.arcanum.client.pvp.PvpClient.init(); // Colisée
		com.tsukanix.arcanum.client.scope.Scope.init(); // Perce-soleil
		com.tsukanix.arcanum.client.scope.SunbeamRenderer.init();
		com.tsukanix.arcanum.client.particle.ArcanumParticle.init();
		com.tsukanix.arcanum.client.fx.ScreenFxClient.init();
		com.tsukanix.arcanum.client.fx.blast.BlastRenderer.init(); // champignon du Soleil volé
		com.tsukanix.arcanum.client.screen.SpellSelectScreen.register();
		com.tsukanix.arcanum.client.combat.CombatHud.init(); // grand chantier : combat
		com.tsukanix.arcanum.client.combat.DangerRenderer.init();
		com.tsukanix.arcanum.client.raid.RaidCreatureRenderer.init(); // mode Raid
		com.tsukanix.arcanum.client.summon.SummonRenderer.init(); // créatures des sorts
	}
}
