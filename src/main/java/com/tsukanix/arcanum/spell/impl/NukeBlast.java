package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import com.tsukanix.arcanum.fx.BlastCloud;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.spell.Wasteland;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Explosion « nucléaire » du Soleil volé (demande de Tommy-Jean, décembre 2026), côté serveur : le flash, le bruit, et
 * l'annonce de l'explosion aux clients ({@link BlastCloud}, un seul paquet). Tout ce qui se voit ensuite (boule de feu,
 * champignon, mur de poussière, anneau de pression, secousse au passage de l'onde) est dessiné par le client à partir de
 * ce paquet : ni entité, ni particule envoyée par le serveur. Indépendant du sort : le lanceur peut en relancer un autre.
 *
 * <p>Le bruit arrive en retard chez les joueurs lointains (≈ {@link #SOUND_SPEED} blocs par tick).
 */
public final class NukeBlast {
	/** Front de l'onde de choc : 2,5 blocs par tick (50 blocs par seconde), la même vitesse pour tout ({@link Wasteland}). */
	public static final double FRONT_SPEED = Wasteland.FRONT_SPEED;
	/** Flash de l'explosion : force (le client l'efface en ~5 ticks : il ne cache pas l'onde). */
	static final float FLASH = 0.5F;
	static final double SOUND_SPEED = 8.5;
	static final double HEARD_RADIUS = 2000.0;

	private static final List<NukeBlast> BLASTS = new ArrayList<>();

	private final ServerLevel level;
	private final Vec3 at;
	private final long start;
	private final List<Boom> booms = new ArrayList<>();
	private final RandomSource random;

	private record Boom(UUID player, int tick, double distance) {
	}

	private NukeBlast(ServerLevel level, Vec3 at) {
		this.level = level;
		this.at = at;
		this.start = level.getGameTime();
		this.random = RandomSource.create(start ^ (long) at.x * 31L ^ (long) at.z);
		// Le bruit : en retard selon la distance (vitesse du son « de jeu »).
		for (ServerPlayer p : level.players()) {
			double d = p.position().distanceTo(at);
			if (d <= HEARD_RADIUS) {
				booms.add(new Boom(p.getUUID(), (int) (d / SOUND_SPEED), d));
			}
		}
		ScreenFx.flash(level, at, HEARD_RADIUS * 0.75, FLASH, 0xFFFFFF);
		BlastCloud.start(level, at);
	}

	/** Rayon du front de l'onde {@code t} ticks après l'explosion. */
	public static double frontRadius(long t) {
		return Math.max(0, t) * FRONT_SPEED;
	}

	/** Rayon du front de cette explosion maintenant. */
	public double front() {
		return frontRadius(level.getGameTime() - start);
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(NukeBlast::tickAll);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> BLASTS.clear());
	}

	/** Démarre l'explosion à l'impact. */
	public static NukeBlast start(ServerLevel level, Vec3 at) {
		NukeBlast blast = new NukeBlast(level, at);
		BLASTS.add(blast);
		return blast;
	}

	private static void tickAll(MinecraftServer server) {
		BLASTS.removeIf(b -> !b.tickBooms());
	}

	/** Le bruit arrive : grondement, onde sonore, tonnerre. Retourne false quand tout le monde a entendu. */
	private boolean tickBooms() {
		long t = level.getGameTime() - start;
		Iterator<Boom> it = booms.iterator();
		while (it.hasNext()) {
			Boom b = it.next();
			if (t < b.tick()) {
				continue;
			}
			it.remove();
			if (!(level.getServer().getPlayerList().getPlayer(b.player()) instanceof ServerPlayer p) || p.level() != level) {
				continue;
			}
			double k = Math.max(0.0, 1.0 - b.distance() / HEARD_RADIUS);
			float vol = (float) (1.5 + 4.0 * k);
			play(p, "entity.generic.explode", vol, 0.3F);
			play(p, "entity.warden.sonic_boom", vol, 0.45F);
			play(p, "entity.lightning_bolt.thunder", vol, 0.5F);
			if (b.distance() < 400) {
				play(p, "entity.generic.explode", vol, 0.5F);
			}
		}
		return !booms.isEmpty();
	}

	/** Son joué pour un seul joueur, venant de la direction de l'explosion (12 blocs devant lui). */
	private void play(ServerPlayer p, String vanillaId, float volume, float pitch) {
		Vec3 eye = p.getEyePosition();
		Vec3 dir = at.subtract(eye);
		Vec3 src = dir.lengthSqr() < 1.0E-4 ? eye : eye.add(dir.normalize().scale(Math.min(12.0, dir.length())));
		Holder<SoundEvent> sound = Holder.direct(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft", vanillaId)));
		p.connection.send(new ClientboundSoundPacket(sound, SoundSource.PLAYERS, src.x, src.y, src.z, volume, pitch, random.nextLong()));
	}
}
