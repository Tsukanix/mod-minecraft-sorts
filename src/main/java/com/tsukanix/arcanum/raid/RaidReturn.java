package com.tsukanix.arcanum.raid;

import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

/**
 * D'où vient un joueur entré dans un raid, et son mode de jeu. Sauvegardé avec lui : après un plantage, il rentre chez lui à sa
 * prochaine connexion. Son équipement est le sien : il n'est pas touché.
 */
record RaidReturn(ResourceKey<Level> level, double x, double y, double z, float yaw, float pitch, int mode) {
	private static final Codec<RaidReturn> CODEC = RecordCodecBuilder.create(i -> i.group(
		ResourceKey.codec(Registries.DIMENSION).fieldOf("level").forGetter(RaidReturn::level),
		Codec.DOUBLE.fieldOf("x").forGetter(RaidReturn::x),
		Codec.DOUBLE.fieldOf("y").forGetter(RaidReturn::y),
		Codec.DOUBLE.fieldOf("z").forGetter(RaidReturn::z),
		Codec.FLOAT.fieldOf("yaw").forGetter(RaidReturn::yaw),
		Codec.FLOAT.fieldOf("pitch").forGetter(RaidReturn::pitch),
		Codec.INT.fieldOf("mode").forGetter(RaidReturn::mode)).apply(i, RaidReturn::new));

	static final AttachmentType<RaidReturn> DATA = AttachmentRegistry.create(Arcanum.id("raid_return"), b -> b.persistent(CODEC).copyOnDeath());

	static void init() {
	}

	static void remember(ServerPlayer p) {
		if (!p.hasAttached(DATA)) {
			p.setAttached(DATA, new RaidReturn(p.level().dimension(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot(), p.gameMode.getGameModeForPlayer().getId()));
		}
	}

	/** Ramène le joueur, s'il venait d'un raid. */
	static void home(ServerPlayer p) {
		RaidReturn r = p.removeAttached(DATA);
		if (r == null) {
			return;
		}
		ServerLevel to = p.level().getServer().getLevel(r.level);
		p.setGameMode(GameType.byId(r.mode));
		if (to != null) {
			p.teleportTo(to, r.x, r.y, r.z, Set.of(), r.yaw, r.pitch, true);
		} else {
			ServerLevel world = p.level().getServer().overworld();
			var at = world.getRespawnData().pos();
			p.teleportTo(world, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, Set.of(), 0, 0, true);
		}
		p.resetFallDistance();
	}
}
