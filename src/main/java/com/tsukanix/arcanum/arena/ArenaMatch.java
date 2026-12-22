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

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Une partie de Colisée (JcJ) dans la grande arène ({@link ArenaLevel}) : préparation dans la loge, score, réapparitions
 * sans fin, barrière, fin. Les nombres sont dans {@link ArenaRules}, l'équipement dans {@link ArenaKit}.
 *
 * <p>Un combattant ne meurt jamais vraiment : le coup mortel est refusé ({@link #die}), il attend un peu en spectateur puis
 * réapparaît avec tout son équipement. Donc ni écran de mort, ni objets perdus. Il peut partir et revenir : son score et ses
 * sorts l'attendent. Tout ce qu'il avait avant d'entrer lui est rendu à l'identique dès qu'il sort.
 */
public final class ArenaMatch {
	/** Au-delà de cette distance de la piste, le joueur est repoussé, puis ramené. */
	private static final double PUSH_AT = 43;
	private static final double PULL_AT = 47;
	private static final int CEILING = ColosseumPlan.FLOOR + 110;

	private static final class Fighter {
		final UUID id;
		final String name;
		final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.YELLOW,
			BossEvent.BossBarOverlay.PROGRESS);
		int kills;
		int deaths;
		int shieldUntil;
		/** Vient de recevoir le coup mortel : traité au tick suivant. */
		boolean down;
		/** Tick où il réapparaît (0 : il se bat). */
		int respawnAt;
		/** Parti en cours de partie ; son score et son équipement l'attendent. */
		boolean away;
		List<ItemStack> kit = List.of();
		/** Dernière bonne place, pour la barrière. */
		@Nullable Vec3 inside;

		Fighter(ServerPlayer p) {
			id = p.getUUID();
			name = p.getScoreboardName();
		}
	}

	private final ServerLevel level;
	private final int goal;
	private final Map<UUID, Fighter> fighters = new LinkedHashMap<>();
	private int ticks;
	/** Tick où la partie a été gagnée (0 : en cours). */
	private int wonAt;
	private boolean over;

	ArenaMatch(ServerLevel level, int goal, List<ServerPlayer> players) {
		this.level = level;
		this.goal = goal;
		players.forEach(this::enter);
		updateBars();
	}

	/** Fait entrer un joueur (ou revenir, avec son score et ses sorts). Faux si ses affaires n'ont pas pu être mises à l'abri. */
	boolean enter(ServerPlayer p) {
		Fighter f = fighters.get(p.getUUID());
		if (over || !p.isAlive() || f != null && !f.away) {
			return false;
		}
		SpellCaster.release(p, true);
		if (!ArenaKit.backup(p)) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.backup_failed").withStyle(ChatFormatting.RED));
			return false;
		}
		ArenaKit.stash(p);
		if (f == null) {
			f = new Fighter(p);
			fighters.put(p.getUUID(), f);
		} else {
			f.away = false;
			ArenaKit.putKit(p, f.kit);
		}
		f.bar.addPlayer(p);
		f.shieldUntil = ticks + ArenaRules.SHIELD_TICKS;
		f.inside = null;
		p.setGameMode(GameType.SURVIVAL);
		place(p);
		p.sendSystemMessage(Component.translatable("message.arcanum.colosseum.start", ArenaRules.staffs()).withStyle(ChatFormatting.GOLD));
		p.sendSystemMessage(Component.translatable("message.arcanum.pvp.rules", goal, ArenaRules.FIGHT_TICKS / 1200).withStyle(ChatFormatting.YELLOW));
		return true;
	}

	MinecraftServer server() {
		return level.getServer();
	}

	public boolean over() {
		return over;
	}

	/** Ce joueur est-il dans la partie en ce moment (pas parti) ? */
	boolean has(Player p) {
		Fighter f = fighters.get(p.getUUID());
		return f != null && !f.away && !over;
	}

	/** Connu de la partie, mais parti : il peut revenir. */
	boolean waitsFor(ServerPlayer p) {
		Fighter f = fighters.get(p.getUUID());
		return f != null && f.away && !over;
	}

	/** Tout le monde attend dans la loge. */
	boolean preparing() {
		return ticks < ArenaRules.PREP_TICKS;
	}

	public int kills(ServerPlayer p) {
		Fighter f = fighters.get(p.getUUID());
		return f == null ? 0 : f.kills;
	}

	public int deaths(ServerPlayer p) {
		Fighter f = fighters.get(p.getUUID());
		return f == null ? 0 : f.deaths;
	}

	/** Combattant intouchable : préparation, mort, réapparu il y a moins de 3 s, ou partie gagnée. */
	public boolean isProtected(Player p) {
		return has(p) && isProtected(fighters.get(p.getUUID()));
	}

	private boolean isProtected(Fighter f) {
		return preparing() || f.down || f.respawnAt > 0 || ticks < f.shieldUntil || wonAt > 0;
	}

	/** Coup mortel sur un combattant : retourne vrai si la partie s'en occupe (la vraie mort est alors refusée). */
	boolean die(ServerPlayer p, DamageSource source) {
		if (!has(p)) {
			return false;
		}
		Fighter f = fighters.get(p.getUUID());
		p.setHealth(p.getMaxHealth());
		if (isProtected(f)) {
			f.down = f.respawnAt == 0; // p. ex. /kill dans la loge : replacé, sans compter de mort
			return true;
		}
		Player killer = source.getEntity() instanceof Player s ? s : p.getLastHurtByPlayer();
		Fighter k = killer == null || killer == p ? null : fighters.get(killer.getUUID());
		f.deaths++;
		f.down = true;
		if (k != null) {
			k.kills++;
		}
		tell((k != null ? Component.translatable("message.arcanum.pvp.kill", k.name, f.name, k.kills)
			: Component.translatable("message.arcanum.pvp.fall", f.name)).withStyle(ChatFormatting.RED));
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
			if (f.down) {
				f.down = false;
				SpellCaster.release(p, true);
				restore(p);
				if (preparing() || wonAt > 0) {
					place(p);
				} else {
					p.setGameMode(GameType.SPECTATOR);
					f.respawnAt = ticks + ArenaRules.RESPAWN_TICKS;
				}
			} else if (f.respawnAt > 0 && ticks >= f.respawnAt) {
				f.respawnAt = 0;
				f.shieldUntil = ticks + ArenaRules.SHIELD_TICKS;
				p.setGameMode(GameType.SURVIVAL);
				place(p);
			} else {
				keepInside(f, p);
			}
		}
		if (ticks == ArenaRules.PREP_TICKS) {
			fight();
		}
		if (ticks % 20 == 0) {
			updateBars();
		}
		if (wonAt == 0 && (ticks >= ArenaRules.PREP_TICKS + ArenaRules.FIGHT_TICKS || fighters.values().stream().anyMatch(f -> f.kills >= goal))) {
			wonAt = ticks;
			rank();
		}
		// Fin de l'écran de victoire, ou plus personne.
		if (wonAt > 0 && ticks >= wonAt + ArenaRules.VICTORY_TICKS || fighters.values().stream().allMatch(f -> f.away)) {
			finish();
		}
	}

	/** De la loge à la piste. */
	private void fight() {
		for (Fighter f : fighters.values()) {
			ServerPlayer p = player(f);
			if (p != null) {
				f.shieldUntil = ticks + ArenaRules.SHIELD_TICKS;
				place(p);
				title(p, Component.translatable("message.arcanum.colosseum.fight").withStyle(ChatFormatting.GOLD));
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.6F, 1.4F);
			}
		}
	}

	/** Barrière : on est repoussé vers la piste, puis ramené à la dernière bonne place. */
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
		if (s >= PULL_AT || at.y <= ColosseumPlan.MIN_Y || at.y >= CEILING + 10) {
			if (f.inside == null) {
				place(p);
				return;
			}
			p.teleportTo(level, f.inside.x, f.inside.y, f.inside.z, Set.of(), p.getYRot(), p.getXRot(), false);
		}
		Vec3 in = new Vec3(-at.x, 0, -at.z).normalize().scale(s >= PUSH_AT ? 0.7 : 0);
		p.setDeltaMovement(in.x, at.y >= CEILING ? -0.6 : 0.25, in.z);
		p.resetFallDistance();
		p.connection.send(new ClientboundSetEntityMotionPacket(p));
		if (ticks % 10 == 0) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.barrier").withStyle(ChatFormatting.GOLD), true);
		}
	}

	/**
	 * Le joueur sort, son score et ses sorts restent. {@code home} : il est toujours connecté, on le ramène chez lui tout de
	 * suite. Sinon il part du serveur : tout lui est rendu à sa prochaine connexion ({@link ArenaKit#rejoin}), car ses affaires
	 * sont sauvegardées avec lui.
	 */
	boolean leave(ServerPlayer p, boolean home) {
		if (!has(p)) {
			return false;
		}
		Fighter f = fighters.get(p.getUUID());
		SpellCaster.release(p, true);
		f.kit = ArenaKit.takeKit(p);
		f.away = true;
		f.down = false;
		f.respawnAt = 0;
		f.bar.removeAllPlayers();
		if (home) {
			ArenaKit.unstash(p);
			ArenaKit.save(server());
		}
		tell(Component.translatable("message.arcanum.colosseum.left", f.name).withStyle(ChatFormatting.GRAY));
		return true;
	}

	/** Classement : éliminations, puis le moins de morts. */
	private void rank() {
		Comparator<Fighter> best = Comparator.<Fighter>comparingInt(f -> f.kills).reversed().thenComparingInt(f -> f.deaths);
		List<Fighter> order = new ArrayList<>(fighters.values());
		order.sort(best);
		boolean draw = order.isEmpty() || order.getFirst().kills == 0 || order.size() > 1 && best.compare(order.get(0), order.get(1)) == 0;
		Component result = (draw ? Component.translatable("message.arcanum.colosseum.draw")
			: Component.translatable("message.arcanum.colosseum.winner", order.getFirst().name)).withStyle(ChatFormatting.GOLD);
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
	void stop() {
		if (!over && wonAt == 0 && !preparing()) {
			rank();
		}
		finish();
	}

	/** Fin : chacun retrouve sa place et ses affaires. */
	private void finish() {
		if (over) {
			return;
		}
		over = true;
		for (Fighter f : fighters.values()) {
			f.bar.removeAllPlayers();
			ServerPlayer p = player(f);
			if (p != null) {
				SpellCaster.release(p, true);
				ArenaKit.unstash(p);
			}
		}
		ArenaKit.save(server());
	}

	/** Équipement complet et soins, puis la loge pendant la préparation, ou le point d'apparition le plus loin des autres. */
	private void place(ServerPlayer p) {
		ArenaKit.refresh(p);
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

	/** Sol plein et place libre à ce point d'apparition ? */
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
		boolean prep = preparing();
		int total = prep ? ArenaRules.PREP_TICKS : ArenaRules.FIGHT_TICKS;
		int left = Math.max(0, prep ? total - ticks : ArenaRules.PREP_TICKS + total - ticks) / 20;
		String clock = left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60;
		for (Fighter f : fighters.values()) {
			f.bar.setName(prep ? Component.translatable("message.arcanum.colosseum.bar_prep", clock)
				: Component.translatable("message.arcanum.pvp.bar", f.kills, goal, f.deaths, clock));
			f.bar.setColor(prep ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED);
			f.bar.setProgress(Math.clamp(left * 20F / total, 0F, 1F));
		}
	}

	private @Nullable ServerPlayer player(Fighter f) {
		return f.away ? null : server().getPlayerList().getPlayer(f.id);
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
