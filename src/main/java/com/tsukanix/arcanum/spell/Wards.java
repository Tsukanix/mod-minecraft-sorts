package com.tsukanix.arcanum.spell;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ArcanumParticles;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Égide (vague 10, demande de Tsukanix) : les bulles de protection posées par le sort {@code ward}.
 *
 * <p>Une bulle est une sphère de {@link #RADIUS} blocs centrée sur son lanceur, qu'elle suit pendant {@link #DURATION}
 * ticks. Dedans :
 * <ul>
 * <li>aucune créature ne subit de dégâts, quelle qu'en soit la source (LivingEntityMixin), sauf {@code /kill} et le vide ;</li>
 * <li>aucun sort ne casse ni ne change de bloc ({@link SpellWorldEdits#canEdit}, file d'attente comprise, et
 * {@link BulkEdits}).</li>
 * </ul>
 * La bulle n'est pas un sort actif : son lanceur peut lancer d'autres sorts depuis l'intérieur. Relancer l'Égide
 * remplace sa bulle par une neuve.
 */
public final class Wards {
	public static final double RADIUS = 5.0;
	public static final int DURATION = 20 * 60;
	/** Centre de la bulle au-dessus des pieds du lanceur. */
	static final double CENTER_HEIGHT = 1.0;
	/** La bulle s'ouvre en RAISE_TICKS ; elle clignote pendant ses FADE_TICKS derniers ticks. */
	static final int RAISE_TICKS = 16;
	static final int FADE_TICKS = 60;
	/** Une alvéole s'allume sur une créature protégée au plus une fois par FEEDBACK_TICKS. */
	static final int FEEDBACK_TICKS = 10;

	private static final Map<UUID, Ward> WARDS = new LinkedHashMap<>();
	/** Joueurs que rien ne blesse, sans bulle (arbre du monde), et le tick du serveur où cela finit. */
	private static final Map<UUID, Integer> BLESSED = new HashMap<>();

	private static final class Ward {
		final UUID owner;
		final ServerLevel level;
		final int color;
		final FxScope fx;
		Vec3 center;
		int left = DURATION;
		int age;
		MagicCircle ground;
		MagicCircle crown;
		final Map<Integer, Integer> lastFeedback = new HashMap<>();

		Ward(ServerPlayer owner, int color) {
			this.owner = owner.getUUID();
			this.level = owner.level();
			this.color = color;
			this.fx = new FxScope(level, null).setDefaultStyle("ward");
			this.center = owner.position().add(0, CENTER_HEIGHT, 0);
			this.left = Colosseum.wardTicks(owner, DURATION);
		}

		boolean contains(Level at, Vec3 p) {
			return at == level && center.distanceToSqr(p) <= RADIUS * RADIUS;
		}
	}

	private Wards() {
	}

	/** Branche le suivi des bulles et leur fermeture à l'arrêt du serveur. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			tick();
			BLESSED.values().removeIf(until -> until <= server.getTickCount());
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			WARDS.values().forEach(w -> w.fx.close());
			WARDS.clear();
			BLESSED.clear();
		});
	}

	/** Pose (ou remplace) la bulle de ce joueur. */
	public static void raise(ServerPlayer owner, int color) {
		Ward old = WARDS.remove(owner.getUUID());
		if (old != null) {
			old.fx.close();
		}
		WARDS.put(owner.getUUID(), new Ward(owner, color));
	}

	/** Rien ne blesse ce joueur pendant {@code ticks}, sauf {@code /kill} et le vide. */
	public static void bless(ServerPlayer player, int ticks) {
		BLESSED.merge(player.getUUID(), player.level().getServer().getTickCount() + ticks, Math::max);
	}

	public static boolean blessed(LivingEntity entity) {
		Integer until = BLESSED.isEmpty() ? null : BLESSED.get(entity.getUUID());
		return until != null && entity.level() instanceof ServerLevel level && level.getServer().getTickCount() < until;
	}

	/** Le joueur a-t-il une bulle ? (tests) */
	public static boolean has(ServerPlayer owner) {
		return WARDS.containsKey(owner.getUUID());
	}

	/** Retire la bulle du joueur (tests, commandes). */
	public static void drop(ServerPlayer owner) {
		Ward w = WARDS.remove(owner.getUUID());
		if (w != null) {
			w.fx.close();
		}
	}

	/** Ce bloc est-il dans une bulle ? Les sorts n'y touchent pas. */
	public static boolean protects(Level level, BlockPos pos) {
		if (WARDS.isEmpty()) {
			return false;
		}
		Vec3 p = Vec3.atCenterOf(pos);
		for (Ward w : WARDS.values()) {
			if (w.contains(level, p)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Vu d'en haut : à quelle distance de {@code from}, vers {@code dir} (horizontal, longueur 1), commence l'ombre de la première
	 * bulle ? {@code range} s'il n'y en a pas. La bulle où se tient déjà le lanceur ne compte pas.
	 */
	public static double shadow(Level level, Vec3 from, Vec3 dir, double range) {
		double first = range;
		for (Ward w : WARDS.values()) {
			if (w.level != level) {
				continue;
			}
			double x = w.center.x - from.x;
			double z = w.center.z - from.z;
			double along = x * dir.x + z * dir.z;
			double side = x * x + z * z - along * along;
			if (x * x + z * z > RADIUS * RADIUS && along > 0 && side < RADIUS * RADIUS) {
				first = Math.min(first, along - Math.sqrt(RADIUS * RADIUS - side));
			}
		}
		return first;
	}

	/** Cette créature est-elle à l'abri dans une bulle ? (sauf /kill et le vide, qui passent toujours) */
	public static boolean shields(LivingEntity entity, DamageSource source) {
		if (blessed(entity)) {
			return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		}
		if (WARDS.isEmpty() || !(entity.level() instanceof ServerLevel level) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		Vec3 p = entity.getBoundingBox().getCenter();
		for (Ward w : WARDS.values()) {
			if (w.contains(level, p)) {
				feedback(w, entity, p);
				return true;
			}
		}
		return false;
	}

	/** Un coup arrêté : quelques alvéoles s'allument sur la créature, avec un bruit de bouclier. */
	private static void feedback(Ward w, LivingEntity entity, Vec3 p) {
		Integer last = w.lastFeedback.get(entity.getId());
		if (last != null && w.age - last < FEEDBACK_TICKS) {
			return;
		}
		w.lastFeedback.put(entity.getId(), w.age);
		w.level.sendParticles(ArcanumParticles.of(ArcanumParticles.WARD_CELL, w.color, 1.6F), p.x, p.y, p.z, 8, 0.4, 0.5, 0.4, 0);
		sound(w.level, p, "item.shield.block", 0.7F, 1.3F);
	}

	private static void tick() {
		for (Iterator<Ward> it = WARDS.values().iterator(); it.hasNext();) {
			Ward w = it.next();
			ServerPlayer owner = w.level.getServer().getPlayerList().getPlayer(w.owner);
			if (owner == null || !owner.isAlive() || owner.level() != w.level || --w.left <= 0) {
				close(w);
				it.remove();
				continue;
			}
			w.age++;
			w.center = owner.position().add(0, CENTER_HEIGHT, 0);
			draw(w, owner);
			if (w.age % 200 == 0) {
				w.lastFeedback.clear();
			}
		}
	}

	/** Cercle au sol qui suit le lanceur, couronne au sommet, et la bulle d'alvéoles (fabriquée par le client). */
	private static void draw(Ward w, ServerPlayer owner) {
		Vec3 feet = owner.position();
		float open = Math.min(1F, w.age / (float) RAISE_TICKS);
		float eased = 1F - (1F - open) * (1F - open);
		if (w.ground == null || w.ground.isRemoved()) {
			w.ground = w.fx.circle("ward", feet.add(0, 0.06, 0), new Vec3(0, 1, 0), (float) RADIUS + 0.2F, w.color);
			if (w.ground != null) {
				w.ground.setSpin(3F).setCharge(0.4F);
			}
		} else {
			w.ground.moveTo(feet.add(0, 0.06, 0));
		}
		Vec3 top = w.center.add(0, RADIUS * 0.8 * eased, 0);
		if (w.crown == null || w.crown.isRemoved()) {
			w.crown = w.fx.circle("ward", top, new Vec3(0, 1, 0), 2.6F, w.color);
			if (w.crown != null) {
				w.crown.setSpin(-5F).setCharge(0.2F);
			}
		} else {
			w.crown.moveTo(top);
		}
		boolean fading = w.left < FADE_TICKS;
		if (w.age % 4 == 1 && !(fading && (w.age / 4) % 2 == 1)) {
			double phase = w.age * 0.02;
			w.level.sendParticles(ArcanumParticles.of(ArcanumParticles.WARD, w.color, 1F), true, true, w.center.x, w.center.y, w.center.z, 0,
				RADIUS * eased, phase, 0, 1.0);
		}
		if (fading && w.left % 20 == 0) {
			sound(w.level, feet, "block.beacon.ambient", 0.6F, 1.6F);
		}
	}

	private static void sound(ServerLevel level, Vec3 at, String vanillaId, float volume, float pitch) {
		SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft", vanillaId));
		level.playSound(null, at.x, at.y, at.z, event, SoundSource.PLAYERS, volume, pitch);
	}

	private static void close(Ward w) {
		w.fx.close();
		w.level.sendParticles(ArcanumParticles.of(ArcanumParticles.WARD_CELL, w.color, 1.4F), true, true, w.center.x, w.center.y, w.center.z,
			40, RADIUS * 0.5, RADIUS * 0.5, RADIUS * 0.5, 0.05);
		sound(w.level, w.center, "block.beacon.deactivate", 1.2F, 1.2F);
	}
}
