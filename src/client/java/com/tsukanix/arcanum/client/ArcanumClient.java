package com.tsukanix.arcanum.client;

import com.tsukanix.arcanum.client.input.StaffInput;

import net.fabricmc.api.ClientModInitializer;

public class ArcanumClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		StaffInput.init();
	}
}
