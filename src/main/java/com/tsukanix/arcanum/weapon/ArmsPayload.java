package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.Arcanum;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Serveur → client : où en est la suite de l'arme tenue, pour les points sous le viseur.
 *
 * @param step coups déjà donnés
 * @param length coups de la suite ; 0 : rien à montrer
 * @param flow suites relancées
 * @param runic lancer le sort maintenant en ferait le dernier coup
 * @param special ticks avant la prochaine attaque spéciale
 * @param spell ticks avant le prochain sortilège de l'arme
 */
public record ArmsPayload(int step, int length, int flow, boolean runic, int special, int spell) implements CustomPacketPayload {
	public static final ArmsPayload NOTHING = new ArmsPayload(0, 0, 0, false, 0, 0);
	public static final CustomPacketPayload.Type<ArmsPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("arms"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ArmsPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, ArmsPayload::step, ByteBufCodecs.VAR_INT, ArmsPayload::length, ByteBufCodecs.VAR_INT, ArmsPayload::flow, ByteBufCodecs.BOOL, ArmsPayload::runic,
		ByteBufCodecs.VAR_INT, ArmsPayload::special, ByteBufCodecs.VAR_INT, ArmsPayload::spell, ArmsPayload::new);

	/** Le client compte lui-même les recharges : elles ne sont envoyées que quand elles recommencent. */
	boolean like(@Nullable ArmsPayload old) {
		return old != null && step == old.step && length == old.length && flow == old.flow && runic == old.runic && special <= old.special && spell <= old.spell
			&& (special == 0) == (old.special == 0) && (spell == 0) == (old.spell == 0);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
