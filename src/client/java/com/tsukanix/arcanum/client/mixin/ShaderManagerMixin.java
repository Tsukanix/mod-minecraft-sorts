package com.tsukanix.arcanum.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.tsukanix.arcanum.client.lantern.LanternLights;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;

/** Complète les nuanceurs du terrain au chargement ({@link LanternLights#patch}). */
@Mixin(ShaderManager.class)
public abstract class ShaderManagerMixin {
	@ModifyExpressionValue(method = {"loadShader", "loadInclude"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;"))
	private static String arcanum$lanterns(String source, @Local(argsOnly = true) Identifier location) {
		return Identifier.DEFAULT_NAMESPACE.equals(location.getNamespace()) ? LanternLights.patch(location.getPath(), source) : source;
	}
}
