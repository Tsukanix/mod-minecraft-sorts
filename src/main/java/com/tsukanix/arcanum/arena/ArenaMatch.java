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
import net.minecraft.world.item.ItemStack;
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
 *
 * <p>Deux jeux de règles ({@link ArenaRules}) : {@code /arcanum colisee} (vies, n'importe quelle carte) et
 * {@code /arcanum pvp} (réapparitions sans fin dans le grand Colisée, {@link ArenaLevel}).
 */
public final class ArenaMatch {
	public static final int DEFAULT_LIVES = 3;
	/** Temps pour choisir ses 10 sorts : aucun dégât entre combattants ni autre. */
	public static final int PREP_TICKS = 20 * 30;
	public static final int FIGHT_TICKS = 20 * 60 * 10;
	/** Protection après une réapparition. */
	public static final int SHIELD_TICKS = 20 * 3;
	private static final int SPAWN_TRIES = 24;
	/** Grand Colisée : écran de victoire avant que chacun rentre. */
	static final int VICTORY_TICKS = 20 * 10;
	/** Au-delà de cette distance de la piste, le joueur est repoussé, puis ramené. */
	private static final double PUSH_AT = 43;
	private static final double PULL_AT = 47;
	private static final int CEILING = ColosseumPlan.FLOOR + 110;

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
		int deaths;
		/** Grand Colisée : tick où il réapparaît (0 : il se bat). */
		int respawnAt;
		/** Grand Colisée : parti en cours de partie ; son score et son équipement l'attendent. */
		boolean away;
		List<ItemStack> kit = List.of();
		Vec3 inside;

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
	private final ArenaRules rules;
	/** Un seul joueur : entraînement, les vies ne baissent pas. */
	private final boolean training;
	private final Map<UUID, Fighter> fighters = new LinkedHashMap<>();
	private int ticks;
	private boolean over;
	/** Grand Colisée : tick où la partie a été gagnée (0 : en cours). */
	private int wonAt;

	ArenaMatch(ServerLevel level, BlockPos center, double radius, ArenaRules rules, List<ServerPlayer> players) {
		this.level = level;
		this.center = center;
		this.radius = radius;
		this.rules = rules;
		this.training = players.size() < 2 && !rules.endless();
		for (ServerPlayer p : players) {
			enter(p);
		}
		updateBars();
	}

	/** Fait entrer un joueur (ou revenir, avec son score et ses sorts). Faux si ses affaires n'ont pas pu être mises à l'abri. */
	boolean enter(ServerPlayer p) {
		Fighter f = fighters.get(p.getUUID());
		if (over || !p.isAlive() || f != null && !f.away) {
			return false;
		}
		SpellCaster.release(p, true);
		if (rules.colosseum() && !ArenaKit.backup(p)) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.backup_failed").withStyle(ChatFormatting.RED));
			return false;
		}
		ArenaKit.stash(p, rules);
		if (f == null) {
			f = new Fighter(p, rules.lives());
			fighters.put(p.getUUID(), f);
		} else {
			f.away = false;
			f.bar.addPlayer(p);
			ArenaKit.putKit(p, f.kit);
		}
		p.setGameMode(GameType.SURVIVAL);
		place(p);
		f.shieldUntil = ticks + SHIELD_TICKS;
		if (rules.colosseum()) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.rules", rules.killGoal(), rules.fightTicks() / 1200).withStyle(ChatFormatting.GOLD));
			return true;
		}
		p.sendSystemMessage(Component.translatable("message.arcanum.colosseum.start").withStyle(ChatFormatting.GOLD));
		p.sendSystemMessage(Component.translatable(training ? "message.arcanum.colosseum.training" : "message.arcanum.colosseum.rules",
			rules.lives(), rules.fightTicks() / 1200).withStyle(ChatFormatting.YELLOW));
		return true;
	}

	net.minecraft.server.MinecraftServer server() {
		return level.getServer();
	}

	ArenaRules rules() {
		return rules;
	}

	/** Ce joueur se bat-il dans cette partie en ce moment (ni parti, ni éliminé) ? */
	boolean has(Player p) {
		Fighter f = fighters.get(p.getUUID());
		return f != null && !f.away && !over && alive(f);
	}

	/** Connu de la partie, mais parti : il peut revenir. */
	boolean waitsFor(ServerPlayer p) {
		Fighter f = fighters.get(p.getUUID());
		return f != null && f.away && !over;
	}

	/** Attend dans la loge : aucun sort ne part. */
	boolean preparing() {
		return ticks < PREP_TICKS;
	}

	private boolean alive(Fighter f) {
		return rules.endless() || f.lives > 0;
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
		return f != null && !f.away && !over && (ticks < PREP_TICKS || ticks < f.shieldUntil || f.respawnAt > 0 || wonAt > 0);
	}

	/** Coup mortel sur un combattant : retourne vrai si la partie s'en occupe (la vraie mort est alors refusée). */
	boolean die(ServerPlayer p, DamageSource source) {
		Fighter f = fighters.get(p.getUUID());
		if (f == null || f.away || over || !alive(f)) {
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
		if (!training && !rules.endless()) {
			f.lives--;
		}
		f.deaths++;
		f.respawn = true;
		f.shieldUntil = ticks + SHIELD_TICKS;
		if (rules.endless()) {
			tell((k != null ? Component.translatable("message.arcanum.pvp.kill", k.name, f.name, k.kills)
				: Component.translatable("message.arcanum.pvp.fall", f.name)).withStyle(ChatFormatting.RED));
		} else if (k != null) {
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
			if (f.respawnAt > 0 && ticks >= f.respawnAt) {
				f.respawnAt = 0;
				p.setGameMode(GameType.SURVIVAL);
				place(p);
				f.shieldUntil = ticks + SHIELD_TICKS;
				continue;
			}
			if (!f.respawn) {
				ArenaKit.updateHealth(p, rules);
				if (rules.colosseum()) {
					keepInside(f, p);
				}
				continue;
			}
			f.respawn = false;
			SpellCaster.release(p, true);
			if (rules.respawnTicks() > 0 && ticks >= PREP_TICKS) {
				restore(p);
				p.setGameMode(GameType.SPECTATOR);
				f.respawnAt = ticks + rules.respawnTicks();
			} else if (alive(f)) {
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
					if (rules.colosseum()) {
						place(p); // de la loge à la piste
						f.shieldUntil = ticks + SHIELD_TICKS;
					}
					title(p, Component.translatable("message.arcanum.colosseum.fight").withStyle(ChatFormatting.GOLD));
					level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.6F, 1.4F);
				}
			}
		}
		if (ticks % 20 == 0) {
			updateBars();
		}
		if (rules.endless()) {
			boolean won = ticks >= PREP_TICKS + rules.fightTicks()
				|| rules.killGoal() > 0 && fighters.values().stream().anyMatch(f -> f.kills >= rules.killGoal());
			if (won && wonAt == 0) {
				wonAt = ticks;
				rank();
			}
			// Tout le monde est parti : plus personne à attendre.
			if (wonAt > 0 && ticks >= wonAt + VICTORY_TICKS || fighters.values().stream().allMatch(f -> f.away)) {
				finish(false);
			}
			return;
		}
		long alive = fighters.values().stream().filter(f -> f.lives > 0).count();
		if (alive == 0 || !training && alive < 2 || ticks >= PREP_TICKS + rules.fightTicks()) {
			finish(true);
		}
	}

	/** Barrière du grand Colisée : on est repoussé vers la piste, puis ramené à la dernière bonne place. */
	private void keepInside(Fighter f, ServerPlayer p) {
		if (p.level() != level) {
			place(p); // téléporté ailleurs : la partie n'est pas finie
			return;
		}
		if (preparing()) {
			BlockPos lodge = ColosseumPlan.lodge();
			if (p.getY() < lodge.getY() - 2 || p.getY() > lodge.getY() + 9 || Math.abs(p.getX()) > ColosseumPlan.LODGE_HALF
				|| Math.abs(p.getZ() - lodge.getZ()) > 13) {
				place(p);
			}
			return;
		}
		Vec3 at = p.position();
		double s = ColosseumPlan.depth(at.x, at.z);
		if (s < PUSH_AT && at.y < CEILING && at.y > ColosseumPlan.MIN_Y) {
			f.inside = at;
			return;
		}
		if ((s >= PULL_AT || at.y <= ColosseumPlan.MIN_Y || at.y >= CEILING + 10) && f.inside != null) {
			p.teleportTo(level, f.inside.x, Math.min(f.inside.y, CEILING - 1), f.inside.z, Set.of(), p.getYRot(), p.getXRot(), false);
		}
		Vec3 in = new Vec3(-at.x, 0, -at.z).normalize().scale(s >= PUSH_AT ? 0.7 : 0);
		p.setDeltaMovement(in.x, at.y >= CEILING ? -0.6 : 0.25, in.z);
		p.resetFallDistance();
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
		if (ticks % 10 == 0) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.barrier").withStyle(ChatFormatting.GOLD), true);
		}
	}

	/** Un joueur quitte le serveur : il abandonne, et on lui rend son mode de jeu avant la sauvegarde. */
	void leave(ServerPlayer p) {
		if (rules.colosseum()) {
			quit(p, false);
			return;
		}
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

	/**
	 * Grand Colisée : le joueur sort, son score et ses sorts restent. {@code home} : il est toujours connecté, on le ramène
	 * chez lui tout de suite. Sinon il part du serveur : tout est rendu à sa prochaine connexion ({@link ArenaKit#rejoin}),
	 * car ses affaires sont sauvegardées avec lui.
	 */
	boolean quit(ServerPlayer p, boolean home) {
		Fighter f = fighters.get(p.getUUID());
		if (f == null || f.away || over) {
			return false;
		}
		SpellCaster.release(p, true);
		f.kit = ArenaKit.takeKit(p);
		f.away = true;
		f.respawn = false;
		f.respawnAt = 0;
		f.bar.removeAllPlayers();
		if (home) {
			ArenaKit.unstash(p);
			ArenaKit.save(level.getServer());
		}
		tell(Component.translatable("message.arcanum.colosseum.left", f.name).withStyle(ChatFormatting.GRAY));
		return true;
	}

	/** Classement du grand Colisée : éliminations, puis le moins de morts. */
	private void rank() {
		Comparator<Fighter> best = Comparator.<Fighter>comparingInt(f -> f.kills).reversed().thenComparingInt(f -> f.deaths);
		List<Fighter> order = new ArrayList<>(fighters.values());
		order.sort(best);
		boolean draw = order.isEmpty() || order.getFirst().kills == 0 || order.size() > 1 && best.compare(order.get(0), order.get(1)) == 0;
		Component result = (draw ? Component.translatable("message.arcanum.colosseum.draw")
			: Component.translatable("message.arcanum.colosseum.winner", order.get(0).name)).withStyle(ChatFormatting.GOLD);
		tell(result);
		for (int i = 0; i < order.size(); i++) {
			Fighter f = order.get(i);
			tell(Component.translatable("message.arcanum.pvp.rank", i + 1, f.name, f.kills, f.deaths));
		}
		for (Fighter f : order) {
			ServerPlayer p = player(f);
			if (p != null) {
				title(p, result);
			}
		}
	}

	/** Arrêt demandé par l'hôte : le classement d'abord, s'il y a eu combat. */
	void results() {
		if (rules.endless() && wonAt == 0 && !preparing()) {
			rank();
		}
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
			boolean home = ArenaKit.unstash(p);
			if (home) {
				continue; // position, vie, faim, effets : déjà rendus à l'identique
			}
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
		if (rules.colosseum()) {
			ArenaKit.save(level.getServer());
		}
	}

	/** Pose le joueur au hasard dans le rayon, au sol, soigné, mana pleine et équipement complet. */
	private void place(ServerPlayer p) {
		if (rules.colosseum()) {
			placeInColosseum(p);
			return;
		}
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
		ArenaKit.refresh(p, rules); // avant les soins : l'armure double la vie
		restore(p);
		p.teleportTo(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), random.nextFloat() * 360F, 0F, true);
	}

	/** La loge pendant la préparation, sinon le point d'apparition le plus loin des autres, sur un sol intact si possible. */
	private void placeInColosseum(ServerPlayer p) {
		ArenaKit.refresh(p, rules);
		restore(p);
		if (preparing()) {
			BlockPos lodge = ColosseumPlan.lodge();
			int n = new ArrayList<>(fighters.keySet()).indexOf(p.getUUID());
			p.teleportTo(level, lodge.getX() + (n % 7 - 3) * 2 + 0.5, lodge.getY(), lodge.getZ() + n / 7 * 2 + 0.5, Set.of(), 0F, 10F, true);
			return;
		}
		BlockPos best = null;
		double bestScore = Double.NEGATIVE_INFINITY;
		for (BlockPos at : ColosseumPlan.spawnPoints()) {
			double near = 300;
			for (Fighter o : fighters.values()) {
				ServerPlayer other = player(o);
				if (other != null && other != p && !other.isSpectator()) {
					near = Math.min(near, Math.sqrt(other.distanceToSqr(Vec3.atBottomCenterOf(at))));
				}
			}
			double score = near + level.getRandom().nextDouble() * 12 - (intact(at) ? 0 : 1000);
			if (score > bestScore) {
				bestScore = score;
				best = at;
			}
		}
		if (!intact(best)) { // tout est creusé : on répare sous ses pieds tout de suite
			ArenaRepair.repair(level, best.getX() >> 4, best.getZ() >> 4);
		}
		float yaw = (float) Math.toDegrees(Math.atan2(best.getX(), -best.getZ())); // vers le centre
		p.teleportTo(level, best.getX() + 0.5, best.getY(), best.getZ() + 0.5, Set.of(), yaw, 0F, true);
	}

	/** Sol plein, place libre et pas de feu à ce point d'apparition ? */
	private boolean intact(BlockPos at) {
		for (BlockPos b : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 1, 1))) {
			if (!level.getBlockState(b).isAir()) {
				return false;
			}
		}
		return level.getBlockState(at.below()).isSolidRender();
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
		int left = Math.max(0, prep ? PREP_TICKS - ticks : PREP_TICKS + rules.fightTicks() - ticks) / 20;
		String clock = left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60;
		for (Fighter f : fighters.values()) {
			f.bar.setName(prep ? Component.translatable("message.arcanum.colosseum.bar_prep", clock)
				: rules.endless() ? Component.translatable("message.arcanum.pvp.bar", f.kills, rules.killGoal(), f.deaths, clock)
				: Component.translatable("message.arcanum.colosseum.bar", f.lives, f.kills, clock));
			f.bar.setColor(prep ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED);
			f.bar.setProgress(Math.clamp(left * 20F / (prep ? PREP_TICKS : rules.fightTicks()), 0F, 1F));
		}
	}

	private ServerPlayer player(Fighter f) {
		return f.away ? null : level.getServer().getPlayerList().getPlayer(f.id);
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