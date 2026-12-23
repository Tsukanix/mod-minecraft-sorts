package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.world.SoftSave;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.LevelStorageSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sauvegarde automatique : {@code level.dat} s'écrit à côté du fil du serveur ({@link SoftSave}). Toute autre écriture attend d'abord la fin de celle-là. */
@Mixin(LevelStorageSource.LevelStorageAccess.class)
public abstract class LevelStorageAccessMixin {
	@Shadow
	private void saveLevelData(CompoundTag tag) {
	}

	@Inject(method = "saveLevelData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("HEAD"), cancellable = true)
	private void arcanum$aside(CompoundTag tag, CallbackInfo ci) {
		if (SoftSave.writer()) {
			return; // c'est justement l'écriture à côté
		}
		if (SoftSave.auto) {
			CompoundTag frozen = tag.copy(); // le jeu continue pendant l'écriture : rien ne doit pouvoir la changer
			SoftSave.aside("level.dat", () -> saveLevelData(frozen));
			ci.cancel();
		} else {
			SoftSave.finish();
		}
	}

	@Inject(method = { "close", "deleteLevel" }, at = @At("HEAD"))
	private void arcanum$finish(CallbackInfo ci) {
		SoftSave.finish();
	}

	@Inject(method = "makeWorldBackup", at = @At("HEAD"))
	private void arcanum$finishFirst(CallbackInfoReturnable<Long> ci) {
		SoftSave.finish();
	}
}
