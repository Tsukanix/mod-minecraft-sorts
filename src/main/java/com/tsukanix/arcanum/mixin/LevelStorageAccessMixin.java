package com.tsukanix.arcanum.mixin;

import java.util.concurrent.CompletableFuture;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.world.SoftSave;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelStorageSource;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sauvegarde automatique : {@code level.dat} s'écrit à côté du fil du serveur ({@link SoftSave}). Toute autre écriture attend d'abord la fin de celle-là. */
@Mixin(LevelStorageSource.LevelStorageAccess.class)
public abstract class LevelStorageAccessMixin {
	/** L'écriture en cours, ou null (fil du serveur). */
	@Unique
	private @Nullable CompletableFuture<Void> arcanum$writing;

	@Shadow
	private void saveLevelData(CompoundTag tag) {
	}

	@Inject(method = "saveLevelData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("HEAD"), cancellable = true)
	private void arcanum$aside(CompoundTag tag, CallbackInfo ci) {
		if (SoftSave.WRITER.get() != null) {
			return; // c'est justement l'écriture à côté
		}
		arcanum$wait();
		if (SoftSave.auto) {
			CompoundTag frozen = tag.copy(); // le jeu continue pendant l'écriture : rien ne doit pouvoir la changer
			arcanum$writing = CompletableFuture.runAsync(() -> {
				SoftSave.WRITER.set(true);
				try {
					saveLevelData(frozen);
				} finally {
					SoftSave.WRITER.remove();
				}
			}, Util.ioPool());
			ci.cancel();
		}
	}

	@Inject(method = { "close", "deleteLevel" }, at = @At("HEAD"))
	private void arcanum$finish(CallbackInfo ci) {
		arcanum$wait();
	}

	@Inject(method = "makeWorldBackup", at = @At("HEAD"))
	private void arcanum$finishFirst(CallbackInfoReturnable<Long> ci) {
		arcanum$wait();
	}

	@Unique
	private void arcanum$wait() {
		CompletableFuture<Void> last = arcanum$writing;
		arcanum$writing = null;
		if (last != null) {
			try {
				last.join();
			} catch (RuntimeException e) {
				Arcanum.LOGGER.error("Sauvegarde automatique de level.dat ratée", e);
			}
		}
	}
}
