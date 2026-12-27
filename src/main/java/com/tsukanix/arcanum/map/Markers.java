package com.tsukanix.arcanum.map;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.city.Ruin;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Les repères de chaque joueur : gardés avec lui, connus de lui seul tant qu'il ne les partage pas. */
public final class Markers {
	/** Ce qu'est un repère. */
	public enum Kind {
		/** Un point pour s'y rendre : il s'efface quand on y arrive. Il se montre dans la barre du haut. */
		POINT(0xFFE27A),
		/** Un repère posé à la main, qui reste. */
		LASTING(0x9BE8FF),
		/** Un lieu qu'une trouvaille a révélé. Il se montre dans la barre jusqu'à ce qu'on y passe. */
		HINT(0xC79BFF),
		/** Le vieux chêne d'un bûcheron. */
		OAK(0x7BD36A),
		/** Hautaccord. */
		CITY(0xF5F0E0),
		/** Une ruine déjà visitée. */
		RUIN(0xC98A5A);

		public final int color;

		Kind(int color) {
			this.color = color;
		}

		String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		/** Se montre-t-il dans la barre du haut ? */
		public boolean guides() {
			return this == POINT || this == HINT;
		}
	}

	private static final int MAX = 64;
	private static final int NAME = 32;
	private static final double ARRIVED = 6;
	/** Sans équipe, on partage avec ceux qui sont à cette distance. */
	private static final double SHARE = 48;

	private static final AttachmentType<List<Marker>> DATA = AttachmentRegistry.create(Arcanum.id("markers"),
		b -> b.persistent(Marker.CODEC.listOf()).copyOnDeath().syncWith(Marker.STREAM.apply(ByteBufCodecs.list()), AttachmentSyncPredicate.targetOnly()));

	private Markers() {
	}

	static void init() {
		// La classe chargée, l'attachement est déclaré avant le premier joueur.
	}

	/** Ses repères ; marche aussi chez le client, pour son propre joueur. */
	public static List<Marker> of(Player p) {
		return p.getAttachedOrElse(DATA, List.of());
	}

	private static boolean allowed(ServerPlayer p) {
		return !ArenaMaps.is(p.level()); // une arène n'est pas un lieu où l'on revient
	}

	/** Ajoute un repère dans le monde où il se trouve. Un nouveau point remplace l'ancien ; au-delà du maximum, le plus vieux repère posé s'en va. */
	public static void add(ServerPlayer p, Kind kind, Component name, BlockPos pos) {
		if (allowed(p)) {
			add(p, kind, name, p.level().dimension().identifier(), pos);
		}
	}

	private static void add(ServerPlayer p, Kind kind, Component name, Identifier world, BlockPos pos) {
		List<Marker> now = new ArrayList<>(of(p));
		if (kind == Kind.POINT) {
			now.removeIf(m -> m.type() == Kind.POINT);
		}
		if (now.size() >= MAX) {
			now.stream().filter(m -> m.type() == Kind.LASTING).findFirst().ifPresent(now::remove);
		}
		if (now.size() >= MAX) {
			return;
		}
		int id = now.stream().mapToInt(Marker::id).max().orElse(0) + 1;
		now.add(new Marker(id, kind.id(), name, world, pos.immutable()));
		p.setAttached(DATA, List.copyOf(now));
	}

	/** Le nom qu'un joueur a écrit, sans rien de caché et jamais trop long. */
	static Component named(String text) {
		String clean = text.strip().replaceAll("[\\p{Cntrl}§]", "");
		return clean.isEmpty() ? Component.translatable("marker.arcanum.lasting") : Component.literal(clean.substring(0, Math.min(NAME, clean.length())));
	}

	static void remove(ServerPlayer p, int id) {
		List<Marker> now = new ArrayList<>(of(p));
		if (now.removeIf(m -> m.id() == id)) {
			p.setAttached(DATA, List.copyOf(now));
		}
	}

	/** Donne ce repère à son équipe, ou à ceux d'à côté. */
	static void share(ServerPlayer p, int id) {
		Marker m = of(p).stream().filter(x -> x.id() == id).findFirst().orElse(null);
		if (m == null || !allowed(p)) {
			return;
		}
		int n = 0;
		for (ServerPlayer o : p.level().getServer().getPlayerList().getPlayers()) {
			boolean near = p.getTeam() != null ? o.isAlliedTo(p) : o.level() == p.level() && o.distanceTo(p) <= SHARE;
			boolean has = of(o).stream().anyMatch(x -> x.pos().equals(m.pos()) && x.world().equals(m.world()));
			if (o != p && near && !has && allowed(o)) {
				add(o, m.type() == Kind.POINT ? Kind.HINT : m.type(), m.name(), m.world(), m.pos());
				o.sendSystemMessage(Component.translatable("message.arcanum.map.shared", p.getDisplayName(), m.name()).withStyle(ChatFormatting.AQUA));
				n++;
			}
		}
		p.sendOverlayMessage(Component.translatable("message.arcanum.map.share", n));
	}

	/** Une trouvaille révèle un lieu pas encore visité : la ruine la plus proche. {@code text} : la phrase qui l'annonce. */
	public static void hint(ServerPlayer p, String text) {
		if (p.level().dimension() != Level.OVERWORLD) {
			return;
		}
		List<Marker> known = of(p);
		java.util.Arrays.stream(Ruin.values()).filter(r -> r.exists() && known.stream().noneMatch(m -> r.holds(m.pos())))
			.min(Comparator.comparingDouble(r -> p.distanceToSqr(r.x(), p.getY(), r.z()))).ifPresent(r -> {
				add(p, Kind.HINT, Component.translatable("marker.arcanum.hint"), middle(r));
				p.sendSystemMessage(Component.translatable(text).withStyle(ChatFormatting.LIGHT_PURPLE));
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 0.8F);
			});
	}

	private static BlockPos middle(Ruin r) {
		return new BlockPos(r.x(), Hautaccord.ground(), r.z());
	}

	/** Une fois par seconde : efface les points atteints, et note les lieux où l'on passe. */
	static void second(ServerPlayer p) {
		if (!allowed(p)) {
			return;
		}
		Identifier world = p.level().dimension().identifier();
		for (Marker m : of(p)) {
			double dx = m.pos().getX() + 0.5 - p.getX();
			double dz = m.pos().getZ() + 0.5 - p.getZ();
			if (m.type().guides() && m.world().equals(world) && dx * dx + dz * dz < ARRIVED * ARRIVED) {
				remove(p, m.id());
				p.sendOverlayMessage(Component.translatable("message.arcanum.map.arrived", m.name()).withStyle(ChatFormatting.GOLD));
			}
		}
		if (p.level().dimension() != Level.OVERWORLD || !Hautaccord.exists()) {
			return;
		}
		if (Math.hypot(p.getX(), p.getZ()) < Hautaccord.RADIUS) {
			once(p, Kind.CITY, Component.translatable("marker.arcanum.city"), new BlockPos(0, Hautaccord.ground(), 0));
		}
		for (Ruin r : Ruin.values()) {
			if (r.holds(p.blockPosition())) {
				of(p).stream().filter(m -> m.type() == Kind.HINT && r.holds(m.pos())).forEach(m -> remove(p, m.id()));
				once(p, Kind.RUIN, Component.translatable("ruin.arcanum." + r.id()), middle(r));
			}
		}
	}

	private static void once(ServerPlayer p, Kind kind, Component name, BlockPos pos) {
		if (of(p).stream().noneMatch(m -> m.type() == kind && m.pos().closerThan(pos, 8))) {
			add(p, kind, name, pos);
		}
	}
}
