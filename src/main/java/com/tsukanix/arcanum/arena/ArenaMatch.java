package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.mana.ManaData;
import com.tsukanix.arcanum.spell.SpellCaster;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Une partie de Colisée (JcJ) : préparation, vies, score, réapparition, fin. Ne dépend pas de la carte (Thom) : il suffit
 * d'un centre et d'un rayon.
 *
 * <p>Un combattant ne meurt jamais vraiment : le coup mortel est refusé ({@link #die}), il perd une vie et réapparaît au
 * tick suivant avec tout son équipement. Donc ni écran de mort, ni objets perdus. Inventaire, mode de jeu et position d'origine sont rendus à la fin, au départ
 * d'un joueur et à l'arrêt du serveur.
 */
public final class ArenaMatch {
	public static final int DEFAULT_LIVES = 3;
	/** Temps pour choisir ses 10 sorts : aucun dégât entre combattants ni autre. */
	public static final int PREP_TICKS = 20 * 30;
	public static final int FIGHT_TICKS = 20 * 60 * 10;
	/** Protection après une réapparition. */
	public static final int SHIELD_TICKS = 20 * 3;
	private static final int SPAWN_TRIES = 24;

	/** Un combattant : ses points, et ce qu'il faut lui rendre à la fin. */
	private static final class Fighter {
		final UUID id;
		final String name;
		final ServerLevel fromLevel;
		final Vec3 from;
		final ServerBossEvent bar;
		int lives;
		int kills;
		int shieldUntil;
		boolean respawn;

		Fighter(ServerPlayer p, int lives) {
			id = p.getUUID();
			name = p.getScoreboardName();
			fromLevel = p.level();
			from = p.position();
			this.lives = lives;
			bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
			bar.addPlayer(p);
		}
	}

	private final ServerLevel level;
	private final BlockPos center;
	private final double radius;
	/** Un seul joueur : entraînement, les vies ne baissent pas. */
	private final boolean training;
	private final Map<UUID, Fighter> fighters = new LinkedHashMap<>();
	private int ticks;
	private boolean over;

	ArenaMatch(ServerLevel level, BlockPos center, double radius, int lives, List<ServerPlayer> players) {
		this.level = level;
		this.center = center;
		this.radius = radius;
		this.training = players.size() < 2;
		for (ServerPlayer p : players) {
			SpellCaster.release(p, true);
			fighters.put(p.getUUID(), new Fighter(p, lives));
			ArenaKit.stash(p);
			p.setGameMode(GameType.SURVIVAL);
			place(p);
			p.sendSystemMessage(Component.translatable("message.arcanum.colosseum.start").withStyle(ChatFormatting.GOLD));
			p.sendSystemMessage(Component.translatable(training ? "message.arcanum.colosseum.training" : "message.arcanum.colosseum.rules",
				lives, FIGHT_TICKS / 1200).withStyle(ChatFormatting.YELLOW));
		}
		updateBars();
	}

	public boolean over() {
		return over;
	}

	double radius() {
		return radius;
	}

	/** Vies restantes (0 : éliminé ou hors partie). */
	public int lives(ServerPlayer p) {
		Fighter f = fighters.get(p.getUUID());
		return f == null ? 0 : f.lives;
	}

	public int kills(ServerPlayer p) {
		Fighter f = fighters.get(p.getUUID());
		return f == null ? 0 : f.kills;
	}

	/** Combattant intouchable : préparation, ou réapparu il y a moins de 3 s. */
	public boolean isProtected(Player p) {
		Fighter f = fighters.get(p.getUUID());
		return f != null && !over && (ticks < PREP_TICKS || ticks < f.shieldUntil);
	}

	/** Coup mortel sur un combattant : retourne vrai si la partie s'en occupe (la vraie mort est alors refusée). */
	boolean die(ServerPlayer p, DamageSource source) {
		Fighter f = fighters.get(p.getUUID());
		if (f == null || over || f.lives <= 0) {
			return false;
		}
		p.setHealth(p.getMaxHealth());
		if (isProtected(p) || f.respawn) {
			f.respawn = true; // p. ex. /kill pendant la préparation : replacé, sans perdre de vie
			return true;
		}
		Player killer = source.getEntity() instanceof Player s ? s : p.getLastHurtByPlayer();
		Fighter k = killer == null || killer == p ? null : fighters.get(killer.getUUID());
		if (k != null) {
			k.kills++;
		}
		if (!training) {
			f.lives--;
		}
		f.respawn = true;
		f.shieldUntil = ticks + SHIELD_TICKS;
		if (k != null) {
			tell(Component.translatable("message.arcanum.colosseum.kill", k.name, f.name, f.lives).withStyle(ChatFormatting.RED));
		} else {
			tell(Component.translatable("message.arcanum.colosseum.fall", f.name, f.lives).withStyle(ChatFormatting.RED));
		}
		return true;
	}

	void tick() {
		if (over) {
			return;
		}
		ticks++;
		for (Fighter f : fighters.values()) {
			ServerPlayer p = player(f);
			if (p == null) {
				continue;
			}
			if (!f.respawn) {
				ArenaKit.updateHealth(p, true);
				continue;
			}
			f.respawn = false;
			SpellCaster.release(p, true);
			if (f.lives > 0) {
				place(p);
			} else {
				p.setGameMode(GameType.SPECTATOR);
				title(p, Component.translatable("message.arcanum.colosseum.eliminated").withStyle(ChatFormatting.RED));
			}
		}
		if (ticks == PREP_TICKS) {
			for (Fighter f : fighters.values()) {
				ServerPlayer p = player(f);
				if (p != null) {
					title(p, Component.translatable("message.arcanum.colosseum.fight").withStyle(ChatFormatting.GOLD));
					level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.6F, 1.4F);
				}
			}
		}
		if (ticks % 20 == 0) {
			updateBars();
		}
		long alive = fighters.values().stream().filter(f -> f.lives > 0).count();
		if (alive == 0 || !training && alive < 2 || ticks >= PREP_TICKS + FIGHT_TICKS) {
			finish(true);
		}
	}

	/** Un joueur quitte le serveur : il abandonne, et on lui rend son mode de jeu avant la sauvegarde. */
	void leave(ServerPlayer p) {
		Fighter f = fighters.remove(p.getUUID());
		if (f == null) {
			return;
		}
		f.bar.removeAllPlayers();
		ArenaKit.unstash(p);
		if (p.level() == f.fromLevel) {
			p.snapTo(f.from);
		}
		tell(Component.translatable("message.arcanum.colosseum.left", f.name).withStyle(ChatFormatting.GRAY));
	}

	/** Fin de la partie : classement (si demandé), puis chacun retrouve son mode de jeu et sa place. */
	void finish(boolean ranking) {
		if (over) {
			return;
		}
		over = true;
		if (ranking && !training) {
			Comparator<Fighter> best = Comparator.<Fighter>comparingInt(f -> f.lives).thenComparingInt(f -> f.kills).reversed();
			List<Fighter> order = new ArrayList<>(fighters.values());
			order.sort(best);
			boolean draw = order.isEmpty() || order.size() > 1 && best.compare(order.get(0), order.get(1)) == 0;
			Component result = (draw ? Component.translatable("message.arcanum.colosseum.draw")
				: Component.translatable("message.arcanum.colosseum.winner", order.get(0).name)).withStyle(ChatFormatting.GOLD);
			tell(result);
			for (int i = 0; i < order.size(); i++) {
				Fighter f = order.get(i);
				tell(Component.translatable("message.arcanum.colosseum.rank", i + 1, f.name, f.kills, f.lives));
			}
			for (Fighter f : order) {
				ServerPlayer p = player(f);
				if (p != null) {
					title(p, result);
				}
			}
		}
		ArenaKit.sweep(level, new AABB(center).inflate(radius + 200));
		for (Fighter f : fighters.values()) {
			f.bar.removeAllPlayers();
			ServerPlayer p = player(f);
			if (p == null) {
				continue;
			}
			SpellCaster.release(p, true);
			ArenaKit.unstash(p);
			restore(p);
			// Le terrain a pu être creusé ou rebouché pendant la partie.
			Vec3 to = f.from;
			f.fromLevel.getChunk(BlockPos.containing(to));
			if (!f.fromLevel.noCollision(p, p.getDimensions(p.getPose()).makeBoundingBox(to))) {
				to = new Vec3(to.x, f.fromLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(to.x), (int) Math.floor(to.z)), to.z);
			}
			p.teleportTo(f.fromLevel, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
		}
	}

	/** Pose le joueur au hasard dans le rayon, au sol, soigné, mana pleine et équipement complet. */
	private void place(ServerPlayer p) {
		RandomSource random = level.getRandom();
		BlockPos spot = null;
		for (int i = 0; i < SPAWN_TRIES; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = Math.sqrt(random.nextDouble()) * radius * 0.9;
			int x = center.getX() + (int) Math.round(Math.cos(a) * r);
			int z = center.getZ() + (int) Math.round(Math.sin(a) * r);
			level.getChunk(x >> 4, z >> 4); // sinon la hauteur d'un tronçon non chargé est le fond du monde
			BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
			spot = at;
			// Ni vide (cratère jusqu'au fond), ni eau, ni lave.
			if (at.getY() > level.getMinY() && level.getFluidState(at.below()).isEmpty()) {
				break;
			}
		}
		ArenaKit.refresh(p); // avant les soins : l'armure double la vie
		restore(p);
		p.teleportTo(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), random.nextFloat() * 360F, 0F, true);
	}

	private static void restore(ServerPlayer p) {
		p.removeAllEffects();
		p.clearFire();
		p.setHealth(p.getMaxHealth());
		p.getFoodData().setFoodLevel(20);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		Mana.set(p, ManaData.DEFAULT_MAX);
	}

	private void updateBars() {
		boolean prep = ticks < PREP_TICKS;
		int left = (prep ? PREP_TICKS - ticks : PREP_TICKS + FIGHT_TICKS - ticks) / 20;
		String clock = left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60;
		for (Fighter f : fighters.values()) {
			f.bar.setName(prep ? Component.translatable("message.arcanum.colosseum.bar_prep", clock)
				: Component.translatable("message.arcanum.colosseum.bar", f.lives, f.kills, clock));
			f.bar.setColor(prep ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED);
			f.bar.setProgress(Math.clamp(left * 20F / (prep ? PREP_TICKS : FIGHT_TICKS), 0F, 1F));
		}
	}

	private ServerPlayer player(Fighter f) {
		return level.getServer().getPlayerList().getPlayer(f.id);
	}

	private void tell(Component message) {
		for (Fighter f : fighters.values()) {
			ServerPlayer p = player(f);
			if (p != null) {
				p.sendSystemMessage(message);
			}
		}
	}

	private static void title(ServerPlayer p, Component text) {
		p.connection.send(new ClientboundSetTitleTextPacket(text));
	}
}