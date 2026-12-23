package com.tsukanix.arcanum.client;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.Deflater;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import net.minecraft.network.Connection;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ce que le serveur enverrait à un joueur par le réseau : chaque paquet est encodé et comprimé comme pour un vrai ami (seuil de 256 octets).
 * En solo le jeu ne comprime rien : on refait donc les deux ici, à côté.
 */
final class NetMeter extends ChannelOutboundHandlerAdapter {
	private static final int THRESHOLD = 256;
	private static NetMeter meter;

	private final ProtocolInfo<ClientGamePacketListener> protocol;
	private final Deflater deflater = new Deflater();
	private final byte[] out = new byte[1 << 16];
	private final Map<String, long[]> kinds = new HashMap<>();
	private final List<Long> seconds = new ArrayList<>();
	private long began;
	private int failed;

	private NetMeter(ProtocolInfo<ClientGamePacketListener> protocol) {
		this.protocol = protocol;
	}

	/** Branche le compteur sur la ligne de ce joueur (une fois), puis repart de zéro. */
	static void start(ServerPlayer player) {
		if (meter == null) {
			meter = new NetMeter(GameProtocols.CLIENTBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(player.registryAccess())));
			try {
				Field line = net.minecraft.server.network.ServerCommonPacketListenerImpl.class.getDeclaredField("connection");
				line.setAccessible(true);
				Field channel = Connection.class.getDeclaredField("channel");
				channel.setAccessible(true);
				((Channel) channel.get(line.get(player.connection))).pipeline().addAfter("encoder", "labo-reseau", meter); // juste avant l'emballage
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
		synchronized (meter) {
			meter.kinds.clear();
			meter.seconds.clear();
			meter.failed = 0;
			meter.began = System.nanoTime();
		}
	}

	@Override
	public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
		if (msg instanceof Packet<?> packet) {
			count(packet);
		}
		super.write(ctx, msg, promise);
	}

	@SuppressWarnings("unchecked")
	private synchronized void count(Packet<?> packet) {
		ByteBuf buf = Unpooled.buffer();
		try {
			protocol.codec().encode(buf, (Packet<? super ClientGamePacketListener>) packet);
			int raw = buf.readableBytes();
			int sent = raw + 2;
			if (raw >= THRESHOLD) {
				deflater.reset();
				deflater.setInput(buf.array(), buf.arrayOffset() + buf.readerIndex(), raw);
				deflater.finish();
				sent = 5;
				while (!deflater.finished()) {
					sent += deflater.deflate(out);
				}
			}
			String kind = packet instanceof ClientboundCustomPayloadPacket p ? p.payload().type().id().toString() : packet.type().id().getPath();
			long[] sum = kinds.computeIfAbsent(kind, k -> new long[3]);
			sum[0] += sent;
			sum[1]++;
			sum[2] += raw;
			int s = (int) ((System.nanoTime() - began) / 1_000_000_000L);
			while (seconds.size() <= s) {
				seconds.add(0L);
			}
			seconds.set(s, seconds.get(s) + sent);
		} catch (RuntimeException e) {
			failed++;
		} finally {
			buf.release();
		}
	}

	static String tell(int lines) {
		synchronized (meter) {
			double time = (System.nanoTime() - meter.began) / 1e9;
			long all = meter.kinds.values().stream().mapToLong(v -> v[0]).sum();
			long peak = meter.seconds.stream().mapToLong(v -> v).max().orElse(0);
			StringBuilder s = new StringBuilder(String.format(Locale.ROOT, "%.0f Ko/s par joueur (pire seconde : %.0f Ko ; %d paquets non comptés)", all / time / 1000, peak / 1000.0, meter.failed));
			meter.kinds.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0])).limit(lines)
				.forEach(e -> s.append(String.format(Locale.ROOT, " | %s %.1f Ko/s, %.0f/s, %d o brut", e.getKey(), e.getValue()[0] / time / 1000, e.getValue()[1] / time, e.getValue()[2] / e.getValue()[1])));
			return s.toString();
		}
	}
}
