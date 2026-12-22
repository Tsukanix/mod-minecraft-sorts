package com.tsukanix.arcanum.combat;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Serveur → client : un coup donné ou reçu ({@code mine} = c'est moi la cible). {@code chain} : sorts différents de la suite,
 * {@code total} : ses dégâts, {@code scale} : multiplicateur de ce coup.
 */
public record CombatHitPayload(int kind, int target, float amount, int tier, int reaction, int chain, float total, float scale, Identifier spell,
		String from, boolean mine) implements CustomPacketPayload {
	public static final int HIT = 0;
	public static final int INTERRUPT = 1;
	public static final int PARRY = 2;
	public static final int GUARD = 3;
	public static final int BREAK = 4;
	public static final int DODGE = 5;
	/** Coup à la main, flèche… */
	public static final Identifier NO_SPELL = Arcanum.id("none");

	public static final CustomPacketPayload.Type<CombatHitPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("combat_hit"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CombatHitPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeByte(p.kind);
		buf.writeVarInt(p.target);
		buf.writeFloat(p.amount);
		buf.writeByte(p.tier);
		buf.writeByte(p.reaction);
		buf.writeVarInt(p.chain);
		buf.writeFloat(p.total);
		buf.writeFloat(p.scale);
		buf.writeIdentifier(p.spell);
		buf.writeUtf(p.from);
		buf.writeBoolean(p.mine);
	}, buf -> new CombatHitPayload(buf.readByte(), buf.readVarInt(), buf.readFloat(), buf.readByte(), buf.readByte(), buf.readVarInt(), buf.readFloat(),
		buf.readFloat(), buf.readIdentifier(), buf.readUtf(), buf.readBoolean()));

	/** Le même coup, vu par sa victime. */
	CombatHitPayload received() {
		return new CombatHitPayload(kind, target, amount, tier, reaction, chain, total, scale, spell, from, true);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
