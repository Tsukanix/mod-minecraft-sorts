package com.tsukanix.arcanum.combat;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Serveur → client : une zone de danger au sol. {@code width} > 0 : couloir de {@code radius} de long vers {@code yaw} ; sinon un disque. */
public record DangerPayload(Vec3 at, float radius, float width, float yaw, int ticks, boolean hostile) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DangerPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("danger"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DangerPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeDouble(p.at.x);
		buf.writeDouble(p.at.y);
		buf.writeDouble(p.at.z);
		buf.writeFloat(p.radius);
		buf.writeFloat(p.width);
		buf.writeFloat(p.yaw);
		buf.writeVarInt(p.ticks);
		buf.writeBoolean(p.hostile);
	}, buf -> new DangerPayload(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat(), buf.readFloat(), buf.readFloat(),
		buf.readVarInt(), buf.readBoolean()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
