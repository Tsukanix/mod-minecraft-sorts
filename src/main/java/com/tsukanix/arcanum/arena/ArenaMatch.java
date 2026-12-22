package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.mana.ManaData;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
	/** Durée de l'annonce d'un sort ultime. */
	private static final int WARNING_TICKS = 60;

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
		/** Il choisit ses sorts dans la loge jusqu'à ce tick. */
		int choosingUntil;
		final ArenaSpells spells = new ArenaSpells();
		/** Dernier joueur qui l'a touché, quand, et avec quel sort (null : à la main). */
		@Nullable UUID hitBy;
		int hitAt;
		@Nullable Spell hitWith;
		/** Derniers dégâts reçus, pour le soin lent. */
		int hurtAt;
		/** Dernier lancement qui l'a touché : son feu compte dedans. */
		ArenaDamage.@Nullable Cast struckBy;
		int struckAt;
		/** Le Rempart de mana l'a déjà sauvé dans cette vie. */
		boolean saved;
		/** Dernier lancement de chacun de ses sorts. */
		final Map<Identifier, ArenaDamage.Cast> casts = new HashMap<>();

		Fighter(ServerPlayer p) {
			id = p.getUUID();
			name = p.getScoreboardName();
		}
	}

	/** Dernier choix de chacun, proposé à la partie suivante. */
	private static final Map<UUID, List<Identifier>> LAST = new HashMap<>();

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
		Training.leave(p);
		SpellCaster.cancelAll(p);
		if (!ArenaKit.backup(p)) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.backup_failed").withStyle(ChatFormatting.RED));
			return false;
		}
		ArenaKit.stash(p);
		if (f == null) {
			f = new Fighter(p);
			f.choosingUntil = ticks < ArenaRules.PREP_TICKS ? ArenaRules.PREP_TICKS : ticks + ArenaRules.PREP_TICKS;
			f.spells.choose(LAST.getOrDefault(p.getUUID(), List.of()));
			fighters.put(p.getUUID(), f);
		} else {
			f.away = false;
			ArenaKit.putKit(p, f.kit);
		}
		if (!choosing(f)) {
			f.spells.complete(level.getRandom()); // parti pendant le choix
		}
		p.setAttached(Loadout.DATA, f.spells.loadout(0));
		sendCooldowns(p, f);
		f.bar.addPlayer(p);
		f.shieldUntil = ticks + ArenaRules.SHIELD_TICKS;
		f.inside = null;
		p.setGameMode(GameType.SURVIVAL);
		place(p);
		p.sendSystemMessage(Component.translatable("message.arcanum.colosseum.start", ArenaRules.staffs()).withStyle(ChatFormatting.GOLD));
		p.sendSystemMessage(Component.translatable("message.arcanum.pvp.rules", goal, ArenaRules.FIGHT_TICKS / 1200).withStyle(ChatFormatting.YELLOW));
		updateBars();
		openChoice(p);
		return true;
	}

	// ---------- Sorts ----------

	private boolean choosing(Fighter f) {
		return ticks < f.choosingUntil;
	}

	boolean choosing(Player p) {
		return has(p) && choosing(fighters.get(p.getUUID()));
	}

	/** Ouvre l'écran de choix ; seulement dans la loge. */
	boolean openChoice(ServerPlayer p) {
		if (!choosing(p)) {
			return false;
		}
		if (ServerPlayNetworking.canSend(p, OpenSpellChoicePayload.TYPE)) {
			ServerPlayNetworking.send(p, new OpenSpellChoicePayload(fighters.get(p.getUUID()).spells.chosen()));
		}
		return true;
	}

	/** Le choix d'un joueur, tant qu'il est dans la loge. */
	void choose(ServerPlayer p, List<Identifier> wanted, boolean ready) {
		if (!choosing(p)) {
			return;
		}
		Fighter f = fighters.get(p.getUUID());
		f.spells.choose(wanted);
		p.setAttached(Loadout.DATA, f.spells.loadout(0));
		if (ready && !preparing()) {
			f.choosingUntil = ticks + 1; // arrivé en cours de partie : rien à attendre
		}
	}

	List<Identifier> spells(ServerPlayer p) {
		return has(p) ? fighters.get(p.getUUID()).spells.chosen() : List.of();
	}

	int cooldown(ServerPlayer p, Spell spell) {
		return has(p) ? fighters.get(p.getUUID()).spells.left(spell.id(), ticks) : 0;
	}

	/** Un sort lancé dans l'arène est fini, même si son lanceur vient de partir. */
	void castEnded(ServerPlayer p, Spell spell, boolean more) {
		Fighter f = fighters.get(p.getUUID());
		if (f == null || over) {
			return;
		}
		int wait = f.spells.ended(spell, more, ticks);
		if (wait > 0 && !f.away) {
			SpellCaster.sendCooldown(p, spell.id(), wait);
		}
	}

	private void sendCooldowns(ServerPlayer p, Fighter f) {
		f.spells.chosen().forEach(id -> SpellCaster.sendCooldown(p, id, f.spells.left(id, ticks)));
	}

	/** Attaquer lève la protection de réapparition. */
	void attacks(Player p) {
		if (has(p) && !choosing(p)) {
			Fighter f = fighters.get(p.getUUID());
			f.shieldUntil = Math.min(f.shieldUntil, ticks);
		}
	}

	/** Compte de dégâts d'un lancement ; les tirs d'une rafale partagent le même. Un sort ultime est annoncé à tous. */
	ArenaDamage.Cast cast(ServerPlayer p, Spell spell) {
		Fighter f = fighters.get(p.getUUID());
		if (SpellTiers.of(spell) == SpellTiers.MAX) {
			warn(p, spell);
		}
		return f.casts.compute(spell.id(), (id, last) -> last != null && f.spells.bursting(spell) ? last : new ArenaDamage.Cast(spell));
	}

	ArenaDamage.@Nullable Cast lastCast(ServerPlayer p, Spell spell) {
		return fighters.get(p.getUUID()).casts.get(spell.id());
	}

	/** Sort ultime en préparation : grand message, cloche, et son lanceur brille à travers les murs. */
	private void warn(ServerPlayer p, Spell spell) {
		Component text = Component.translatable("message.arcanum.pvp.ultimate", p.getScoreboardName(), Component.translatable(spell.translationKey()))
			.withStyle(ChatFormatting.RED);
		p.addEffect(new MobEffectInstance(MobEffects.GLOWING, WARNING_TICKS, 0, false, false, false));
		for (Fighter o : fighters.values()) {
			ServerPlayer other = player(o);
			if (other == null || other == p) {
				continue;
			}
			other.connection.send(new ClientboundSetTitlesAnimationPacket(2, WARNING_TICKS - 12, 10));
			other.connection.send(new ClientboundSetSubtitleTextPacket(text));
			title(other, Component.empty());
			level.playSound(null, other.getX(), other.getY(), other.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.2F, 0.6F);
		}
	}

	/** Touché par ce lancement. */
	void struck(Player victim, ArenaDamage.Cast cast) {
		if (has(victim)) {
			Fighter f = fighters.get(victim.getUUID());
			f.struckBy = cast;
			f.struckAt = ticks;
		}
	}

	/** Le feu compte dans le plafond du dernier lancement qui a touché ce joueur ; faux s'il ne doit plus brûler. */
	boolean burn(Player victim, float amount) {
		if (!has(victim) || victim.damageCooldownTime > 10) {
			return true; // Minecraft refuse déjà ce coup
		}
		Fighter f = fighters.get(victim.getUUID());
		if (f.struckBy == null || ticks - f.struckAt > ArenaRules.CREDIT_TICKS) {
			return true;
		}
		if (f.struckBy.room(f.id, 1) < amount) {
			return false;
		}
		f.struckBy.charge(f.id, amount);
		return true;
	}

	void hurt(Player victim) {
		if (has(victim)) {
			fighters.get(victim.getUUID()).hurtAt = ticks;
		}
	}

	boolean canBeSaved(Player p) {
		return !fighters.get(p.getUUID()).saved;
	}

	void saved(Player p) {
		fighters.get(p.getUUID()).saved = true;
	}

	/** Pas de soin par la faim (elle reste juste en dessous), mais un soin lent après un moment sans dégâts. */
	private void heal(Fighter f, ServerPlayer p) {
		p.getFoodData().setFoodLevel(17);
		p.getFoodData().setSaturation(0);
		int calm = ticks - f.hurtAt - ArenaRules.HEAL_AFTER_TICKS;
		if (calm >= 0 && calm % ArenaRules.HEAL_EVERY_TICKS == 0 && !p.isSpectator()) {
			p.heal(1);
		}
	}

	/** Un combattant en blesse un autre ({@code spell} null : à la main). */
	void hit(Player victim, Player attacker, @Nullable Spell spell) {
		if (victim == attacker || !has(victim) || !fighters.containsKey(attacker.getUUID())) {
			return;
		}
		Fighter f = fighters.get(victim.getUUID());
		f.hitBy = attacker.getUUID();
		f.hitAt = ticks;
		f.hitWith = spell;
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
		return choosing(f) || f.down || f.respawnAt > 0 || ticks < f.shieldUntil || wonAt > 0;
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
		if (source.getEntity() instanceof Player killer) {
			hit(p, killer, Colosseum.hurting());
		}
		// Chute, feu, noyade : pour le dernier joueur qui l'a touché il y a peu.
		Fighter k = f.hitBy != null && ticks - f.hitAt <= ArenaRules.CREDIT_TICKS ? fighters.get(f.hitBy) : null;
		f.deaths++;
		f.down = true;
		if (k != null) {
			k.kills++;
		}
		Component message;
		if (k == null) {
			message = Component.translatable("message.arcanum.pvp.fall", f.name);
		} else if (f.hitWith == null) {
			message = Component.translatable("message.arcanum.pvp.kill", k.name, f.name, k.kills);
		} else {
			boolean direct = source.getEntity() instanceof Player s && s != p;
			message = Component.translatable(direct ? "message.arcanum.pvp.kill_spell" : "message.arcanum.pvp.kill_late", k.name, f.name,
				Component.translatable(f.hitWith.translationKey()).withStyle(ChatFormatting.GOLD), k.kills);
		}
		f.hitBy = null;
		tell(message.copy().withStyle(ChatFormatting.RED));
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
			Spell burst = f.spells.expiredBurst(ticks);
			if (burst != null) {
				SpellCaster.sendCooldown(p, burst.id(), ArenaRules.cooldown(burst));
			}
			if (ticks == f.choosingUntil) {
				fight(f, p);
			} else if (f.down) {
				f.down = false;
				SpellCaster.cancelAll(p);
				restore(p);
				if (choosing(f) || wonAt > 0) {
					place(p);
				} else {
					p.setGameMode(GameType.SPECTATOR);
					f.respawnAt = ticks + ArenaRules.RESPAWN_TICKS;
				}
			} else if (f.respawnAt > 0 && ticks >= f.respawnAt) {
				f.respawnAt = 0;
				f.saved = false;
				f.shieldUntil = ticks + ArenaRules.SHIELD_TICKS;
				p.setGameMode(GameType.SURVIVAL);
				f.spells.respawned();
				com.tsukanix.arcanum.combat.Combat.reset(p);
				sendCooldowns(p, f);
				place(p);
			} else {
				keepInside(f, p);
				heal(f, p);
				if (ticks % 10 == 0) {
					ArenaKit.ensureStaff(p);
				}
			}
			speed(p);
		}

		if (ticks % 20 == 0) {
			updateBars();
		}
		if (wonAt == 0 && (ticks >= ArenaRules.PREP_TICKS + ArenaRules.FIGHT_TICKS || fighters.values().stream().anyMatch(f -> f.kills >= goal))) {
			wonAt = ticks;
			rank();
			updateBars();
		}
		// Fin de l'écran de victoire, ou plus personne.
		if (wonAt > 0 && ticks >= wonAt + ArenaRules.VICTORY_TICKS || fighters.values().stream().allMatch(f -> f.away)) {
			finish();
		}
	}

	/** Vitesse V tant qu'on est dans la partie : courte et renouvelée, elle s'arrête d'elle-même en sortant. */
	private static void speed(ServerPlayer p) {
		MobEffectInstance now = p.getEffect(MobEffects.SPEED);
		if (!p.isSpectator() && p.isAlive() && (now == null || now.getAmplifier() < ArenaRules.SPEED || now.getDuration() < 20)) {
			p.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, ArenaRules.SPEED, false, false, true));
		}
	}

	/** De la loge à la piste. */
	private void fight(Fighter f, ServerPlayer p) {
		f.down = false;
		f.spells.complete(level.getRandom());
		LAST.put(f.id, f.spells.chosen());
		p.setAttached(Loadout.DATA, f.spells.loadout(0));
		f.shieldUntil = ticks + ArenaRules.SHIELD_TICKS;
		place(p);
		title(p, Component.translatable("message.arcanum.colosseum.fight").withStyle(ChatFormatting.GOLD));
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.6F, 1.4F);
		updateBars(); // ferme l'écran de choix
	}

	/** Barrière : on est repoussé vers la piste, puis ramené à la dernière bonne place. */
	private void keepInside(Fighter f, ServerPlayer p) {
		if (p.level() != level) {
			place(p); // téléporté ailleurs : la partie n'est pas finie
			return;
		}
		if (choosing(f)) {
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
		SpellCaster.cancelAll(p);
		f.kit = ArenaKit.takeKit(p);
		f.away = true;
		f.down = false;
		f.respawnAt = 0;
		f.bar.removeAllPlayers();
		if (home) {
			goHome(p);
			ArenaKit.save(server());
		}
		tell(Component.translatable("message.arcanum.colosseum.left", f.name).withStyle(ChatFormatting.GRAY));
		return true;
	}

	/** Ses affaires, sa place, sa liste de sorts d'avant ; plus de tableau ni de recharges à l'écran. */
	private void goHome(ServerPlayer p) {
		Fighter f = fighters.get(p.getUUID());
		f.spells.chosen().forEach(id -> SpellCaster.sendCooldown(p, id, 0));
		if (ServerPlayNetworking.canSend(p, PvpStatePayload.TYPE)) {
			ServerPlayNetworking.send(p, new PvpStatePayload(PvpStatePayload.NONE, 0, 0, List.of()));
		}
		p.setAttached(Loadout.DATA, Loadout.defaultLoadout());
		ArenaKit.unstash(p);
	}

	/** Éliminations, puis le moins de morts. */
	private static final Comparator<Fighter> BEST = Comparator.<Fighter>comparingInt(f -> f.kills).reversed().thenComparingInt(f -> f.deaths);

	private List<Fighter> order() {
		return fighters.values().stream().sorted(BEST).toList();
	}

	/** Le classement en texte ({@code /arcanum pvp score}). */
	List<Component> scores() {
		List<Component> lines = new ArrayList<>();
		for (Fighter f : order()) {
			lines.add(Component.translatable("message.arcanum.pvp.rank", lines.size() + 1, f.name, f.kills, f.deaths));
		}
		return lines;
	}

	private void rank() {
		List<Fighter> order = order();
		boolean draw = order.isEmpty() || order.getFirst().kills == 0 || order.size() > 1 && BEST.compare(order.get(0), order.get(1)) == 0;
		Component result = (draw ? Component.translatable("message.arcanum.colosseum.draw")
			: Component.translatable("message.arcanum.colosseum.winner", order.getFirst().name)).withStyle(ChatFormatting.GOLD);
		tell(result);
		scores().forEach(this::tell);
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
				SpellCaster.cancelAll(p);
				goHome(p);
			}
		}
		ArenaKit.save(server());
	}

	/** Équipement complet et soins, puis la loge pendant la préparation, ou le point d'apparition le plus loin des autres. */
	private void place(ServerPlayer p) {
		ArenaKit.refresh(p);
		restore(p);
		if (choosing(fighters.get(p.getUUID()))) {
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
			ArenaMaps.COLOSSEUM.repair.repair(level, best.getX() >> 4, best.getZ() >> 4);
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
		List<PvpStatePayload.Row> rows = order().stream().map(f -> new PvpStatePayload.Row(f.name, f.kills, f.deaths)).toList();
		for (Fighter f : fighters.values()) {
			boolean prep = choosing(f);
			int total = prep ? ArenaRules.PREP_TICKS : ArenaRules.FIGHT_TICKS;
			int leftTicks = Math.max(0, prep ? f.choosingUntil - ticks : ArenaRules.PREP_TICKS + total - ticks);
			ServerPlayer p = player(f);
			if (p != null && ServerPlayNetworking.canSend(p, PvpStatePayload.TYPE)) {
				ServerPlayNetworking.send(p, new PvpStatePayload(prep ? PvpStatePayload.CHOOSING : wonAt > 0 ? PvpStatePayload.VICTORY
					: PvpStatePayload.FIGHT, leftTicks, goal, rows));
			}
			int left = leftTicks / 20;
			String clock = left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60;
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
