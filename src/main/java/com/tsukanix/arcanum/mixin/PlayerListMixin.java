package com.tsukanix.arcanum.mixin;

import java.util.ArrayDeque;
import java.util.List;

import com.tsukanix.arcanum.world.SoftSave;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sauvegarde automatique : un joueur par tick au lieu de tous d'un coup ({@link SoftSave}). */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin implements SoftSave.Turn {
	@Shadow
	@Final
	private List<ServerPlayer> players;
	@Unique
	private final ArrayDeque<ServerPlayer> arcanum$waiting = new ArrayDeque<>();

	@Shadow
	protected abstract void save(ServerPlayer player);

	@Inject(method = "saveAll", at = @At("HEAD"), cancellable = true)
	private void arcanum$spread(CallbackInfo ci) {
		arcanum$waiting.clear();
		if (SoftSave.auto) {
			arcanum$waiting.addAll(players);
			ci.cancel();
		}
	}

	@Override
	public void arcanum$saveOne() {
		ServerPlayer p = arcanum$waiting.poll();
		if (p != null && players.contains(p)) { // parti entre-temps : le jeu l'a déjà sauvé à son départ
			SoftSave.auto = true;
			try {
				save(p);
			} finally {
				SoftSave.auto = false;
			}
		}
	}
}
