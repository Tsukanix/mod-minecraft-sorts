package com.tsukanix.arcanum.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tsukanix.arcanum.spell.Wasteland;

import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.world.level.chunk.LevelChunk;

/** Soleil volé : un tronçon encore vert, chargé après l'onde, n'est envoyé au joueur qu'une fois brûlé. */
@Mixin(PlayerChunkSender.class)
public abstract class PlayerChunkSenderMixin {
	@Shadow
	public abstract void markChunkPendingToSend(LevelChunk chunk);

	@ModifyExpressionValue(method = "sendNextChunks", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/network/PlayerChunkSender;collectChunksToSend(Lnet/minecraft/server/level/ChunkMap;Lnet/minecraft/world/level/ChunkPos;)Ljava/util/List;"))
	private List<LevelChunk> arcanum$scorchFirst(List<LevelChunk> chunks) {
		if (!Wasteland.waiting()) {
			return chunks;
		}
		List<LevelChunk> ready = new ArrayList<>(chunks.size());
		for (LevelChunk chunk : chunks) {
			if (Wasteland.waiting(chunk)) {
				markChunkPendingToSend(chunk);
			} else {
				ready.add(chunk);
			}
		}
		return ready;
	}
}
