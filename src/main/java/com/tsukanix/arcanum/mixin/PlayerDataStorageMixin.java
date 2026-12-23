package com.tsukanix.arcanum.mixin;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.world.SoftSave;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.TagValueOutput;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sauvegarde automatique : le fichier d'un joueur est préparé dans le fil du serveur, puis écrit à côté, comme le jeu l'écrit ({@link SoftSave}). */
@Mixin(PlayerDataStorage.class)
public abstract class PlayerDataStorageMixin {
	@Shadow
	@Final
	private File playerDir;

	@Inject(method = "save", at = @At("HEAD"), cancellable = true)
	private void arcanum$aside(Player player, CallbackInfo ci) {
		if (!SoftSave.auto) {
			SoftSave.finish(); // une vieille écriture ne doit jamais passer après une neuve
			return;
		}
		CompoundTag tag;
		try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(player.problemPath(), Arcanum.LOGGER)) {
			TagValueOutput out = TagValueOutput.createWithContext(problems, player.registryAccess());
			player.saveWithoutId(out);
			tag = out.buildResult().copy(); // le jeu continue pendant l'écriture : rien ne doit pouvoir la changer
		} catch (Exception e) {
			return; // le jeu essaie lui-même, et dit ce qui ne va pas
		}
		Path dir = playerDir.toPath();
		String id = player.getStringUUID();
		SoftSave.aside("joueur " + id, () -> {
			Path fresh = Files.createTempFile(dir, id + "-", ".dat");
			NbtIo.writeCompressed(tag, fresh);
			Util.safeReplaceFile(dir.resolve(id + ".dat"), fresh, dir.resolve(id + ".dat_old"));
		});
		ci.cancel();
	}

	@Inject(method = "load(Lnet/minecraft/server/players/NameAndId;)Ljava/util/Optional;", at = @At("HEAD"))
	private void arcanum$finish(NameAndId who, CallbackInfoReturnable<Optional<CompoundTag>> ci) {
		SoftSave.finish();
	}
}
