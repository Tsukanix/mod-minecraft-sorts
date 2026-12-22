package com.tsukanix.arcanum.arena;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : un bouton du menu. Les droits sont vérifiés par le serveur ({@link ArcanumMenu}). */
public record MenuActionPayload(String action, String variant, String map, int goal, int lives, boolean friendlyFire) implements CustomPacketPayload {
	public static final String OPEN = "open";
	public static final String PVP_START = "pvp_start";
	public static final String PVP_STOP = "pvp_stop";
	public static final String PVP_JOIN = "pvp_join";
	public static final String PVP_LEAVE = "pvp_leave";
	public static final String TRAINING = "training";

	public static final CustomPacketPayload.Type<MenuActionPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("menu_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MenuActionPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.stringUtf8(32).cast(), MenuActionPayload::action,
		ByteBufCodecs.stringUtf8(32).cast(), MenuActionPayload::variant,
		ByteBufCodecs.stringUtf8(64).cast(), MenuActionPayload::map,
		ByteBufCodecs.VAR_INT.cast(), MenuActionPayload::goal,
		ByteBufCodecs.VAR_INT.cast(), MenuActionPayload::lives,
		ByteBufCodecs.BOOL.cast(), MenuActionPayload::friendlyFire,
		MenuActionPayload::new);

	public static MenuActionPayload of(String action) {
		return new MenuActionPayload(action, "", "", 0, 0, false);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
