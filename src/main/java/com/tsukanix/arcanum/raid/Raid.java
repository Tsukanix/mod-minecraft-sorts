package com.tsukanix.arcanum.raid;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMap;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.gear.MageArmor;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.progress.Feats;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Un raid en cours : les joueurs contre les créatures, étape par étape. Aucun dégât entre joueurs, et chacun garde son propre
 * équipement. Un joueur ne meurt pas : il tombe à terre ({@link Member#down}), un allié resté près de lui le relève. Si tout
 * le monde est à terre, l'étape recommence ; après trop d'essais, le raid est perdu.
 */
public final class Raid {
	public enum Result {
		WON, LOST, STOPPED
	}

	/** Temps près d'un allié à terre pour le relever, distance, et vie rendue. */
	static final int REVIVE_TICKS = 60;
	static final double REVIVE_RADIUS = 2.5;
	static final float REVIVE_HEALTH = 0.4F;
	/** Pause entre deux étapes, après une défaite, et avant de rentrer. */
	static final int PAUSE_TICKS = 60;
	static final int HOME_TICKS = 20 * 12;
	/** Créatures vivantes au plus. */
	static final int MAX_CREATURES = 60;
	/** Coup d'une créature de raid : ne dépend pas de la difficulté du monde, le raid a la sienne. */
	private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Arcanum.id("raid"));
	/** Vie d'un boss : la moitié de sa vie de base par joueur. Chacun a donc la même part à faire, seul ou à huit. */
	private static final float HEALTH_ALONE = 0.5F;
	private static final float HEALTH_PER_PLAYER = 0.5F;
	/** Seconds souffles d'un joueur seul, par essai. */
	private static final int BREATHS = 2;
	/** Part des dégâts reçus à 1, 2 et 3 joueurs, puis à 4 et plus : personne pour détourner le boss, soigner ou relever. */
	private static final float[] SMALL_CREW = { 0.5F, 0.65F, 0.75F };
	private static final float FULL_CREW = 0.8F;
	/** En Normal, ce que le gardien perd de vie et de force à chaque essai perdu : qui insiste finit par passer. */
	private static final float WORN = 0.1F;
	/** On cherche les créatures prises dans le sol tous les tant de ticks. */
	private static final int UNBURY_TICKS = 5;
	/** Le cœur d'un corps, en blocs : demi-largeur, bas et haut. Des pieds dans une dalle ou une épaule contre un mur ne comptent pas. */
	private static final double CORE_HALF = 0.3;
	private static final double CORE_LOW = 0.6;
	private static final double CORE_HIGH = 1.4;
	/** La mana revient plus vite en raid : un boss dure des minutes. */
	public static final float MANA = 2;

	private @Nullable Vec3 refuge;

	/** Le boss qui écoute les sorts lancés, ou null. */
	public java.util.function.@Nullable BiConsumer<ServerPlayer, Spell> listener;
	private boolean skip;

	/** Qui a déjà posé son bâton avec le Casque fendu pendant ce raid. */
	public final Set<UUID> rested = new HashSet<>();

	private record Loan(net.minecraft.resources.Identifier spell, int until) {
	}

	private final Map<UUID, Loan> loans = new HashMap<>();
	/** Les sorts lancés par chacun pendant ce raid, le plus récent en dernier. */
	private final Map<UUID, LinkedHashSet<net.minecraft.resources.Identifier>> cast = new HashMap<>();

	void launched(ServerPlayer p, Spell spell) {
		var mine = cast.computeIfAbsent(p.getUUID(), k -> new LinkedHashSet<>());
		mine.remove(spell.id());
		mine.add(spell.id());
		if (listener != null) {
			listener.accept(p, spell);
		}
	}

	/** Emprunte le dernier sort de ce joueur, jamais son seul sort. Rend le sort pris, ou null. */
	public net.minecraft.resources.@Nullable Identifier borrow(ServerPlayer p, int length) {
		var mine = cast.get(p.getUUID());
		if (mine == null || mine.size() < 2) {
			return null;
		}
		loans.put(p.getUUID(), new Loan(mine.getLast(), ticks + length));
		return mine.getLast();
	}

	boolean borrowed(ServerPlayer p, Spell spell) {
		Loan loan = loans.get(p.getUUID());
		return loan != null && ticks < loan.until && loan.spell.equals(spell.id());
	}

	/** Un sort de ce joueur est-il encore emprunté ? */
	public boolean owes(ServerPlayer p) {
		Loan loan = loans.get(p.getUUID());
		return loan != null && ticks < loan.until;
	}

	/** Rend son sort à ce joueur, ou à tous. */
	public void giveBack(@Nullable ServerPlayer p) {
		if (p == null) {
			loans.clear();
		} else {
			loans.remove(p.getUUID());
		}
	}

	static final class Member {
		final UUID id;
		final String name;
		boolean down;
		boolean away;
		int revive;
		int shieldUntil;
		/** Déjà rattrapé une fois par la Plume d'ancre. */
		boolean caught;
		/** Seconds souffles déjà pris dans cet essai. */
		int breath;
		@Nullable Vec3 inside;
		/** Combien de fois il est tombé, et combien d'alliés il a relevés. */
		int falls;
		int saves;

		Member(ServerPlayer p) {
			id = p.getUUID();
			name = p.getScoreboardName();
		}
	}

	private final RaidDef def;
	private final RaidOptions options;
	private final ArenaMap map;
	private final ServerLevel level;
	private final Map<UUID, Member> members = new LinkedHashMap<>();
	private final List<RaidStage> stages;
	private final List<RaidCreature> creatures = new ArrayList<>();
	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
	private final RaidScore score;
	private int index;
	private int ticks;
	private int fought;
	/** L'étape (re)commence quand ce compte tombe à zéro ; -1 : elle est en cours. */
	private int pause = PAUSE_TICKS;
	private int tries;
	/** Dernière partie du combat atteinte à cette étape : en Normal, l'essai suivant peut y reprendre. */
	private int reached;
	private int endAt;
	private boolean over;
	private @Nullable Result result;
	/** Choix du groupe pendant le raid (l'arme du Champion, par exemple). */
	public int choice;

	Raid(RaidDef def, RaidOptions options, ArenaMap map, ServerLevel level, List<ServerPlayer> players) {
		this.def = def;
		this.options = options;
		this.map = map;
		this.level = level;
		this.score = new RaidScore(def.music());
		this.stages = switch (options.variant()) {
			case FULL, RACE -> {
				List<RaidStage> all = new ArrayList<>(def.stages().apply(this));
				all.add(def.boss().apply(this));
				yield all;
			}
			case BOSS -> List.of(def.boss().apply(this));
			case WAVES -> List.of(new WaveStage(this, 10, def.wave()));
			case DEFENSE -> List.of(new DefenseStage(this, 5, def.wave()));
		};
		map.simulate(level, true);
		players.forEach(this::enter);
	}

	// ------------------------------------------------------------------ ce que voient les étapes et les créatures

	/** Dimension du raid. */
	public ServerLevel level() {
		return level;
	}

	/** Carte du raid. */
	public ArenaMap map() {
		return map;
	}

	/** Fiche du raid (nom, carte, étapes). */
	public RaidDef def() {
		return def;
	}

	/** Compte des exploits de chacun. */
	public RaidScore score() {
		return score;
	}

	/** Variante et difficulté choisies. */
	public RaidOptions options() {
		return options;
	}

	/** Le raid est-il fini (gagné, perdu ou arrêté) ? */
	public boolean over() {
		return over;
	}

	public @Nullable Result result() {
		return result;
	}

	/** Numéro de l'étape en cours, à partir de 0. */
	public int stageIndex() {
		return index;
	}

	/** Étape en cours (la dernière, une fois le raid fini). */
	public RaidStage stage() {
		return stages.get(Math.min(index, stages.size() - 1));
	}

	/** Passe l'étape en cours, pour l'essayer ou aider une équipe bloquée ; le boss, lui, se bat toujours. */
	public boolean skip() {
		return skip = fighting() && index < stages.size() - 1;
	}

	/** Une étape est en cours (pas une pause). */
	public boolean fighting() {
		return pause < 0 && endAt == 0;
	}

	/** Une partie du combat est atteinte : l'essai suivant pourra y reprendre. */
	public void reach(int part) {
		reached = Math.max(reached, part);
	}

	/** Où reprendre ; toujours 0 en Héroïque et en Mythique. */
	public int reached() {
		return options.difficulty() == RaidOptions.Difficulty.NORMAL ? reached : 0;
	}

	/** Essais restants. */
	public int triesLeft() {
		return options.difficulty().tries - tries;
	}

	/** Joueurs présents, debout ou à terre. */
	public List<ServerPlayer> players() {
		List<ServerPlayer> out = new ArrayList<>();
		for (Member m : members.values()) {
			ServerPlayer p = player(m);
			if (p != null) {
				out.add(p);
			}
		}
		return out;
	}

	/** Joueurs debout : les seuls qu'une créature vise. */
	public List<ServerPlayer> standing() {
		List<ServerPlayer> out = new ArrayList<>();
		for (Member m : members.values()) {
			ServerPlayer p = m.down ? null : player(m);
			if (p != null && p.level() == level && p.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
				out.add(p);
			}
		}
		return out;
	}

	/** Créatures du raid, mortes comprises tant qu'elles ne sont pas retirées. */
	public List<RaidCreature> creatures() {
		return creatures;
	}

	/** Nombre de créatures encore en vie. */
	public long alive() {
		return creatures.stream().filter(c -> !c.isDeadOrDying() && !c.isRemoved()).count();
	}

	/** Une vie donnée pour un joueur en normal, ramenée au groupe et à la difficulté. */
	public float health(float solo) {
		return solo * options.difficulty().health * worn() * (HEALTH_ALONE + HEALTH_PER_PLAYER * (Math.max(1, players().size()) - 1));
	}

	/** Pose une créature. {@code boss} : plafonds de dégâts, impossible à immobiliser. Null si le raid est plein. */
	public @Nullable RaidCreature spawn(String model, Vec3 at, float soloHealth, boolean boss, double scale, BiFunction<RaidCreature, Raid, RaidBrain> brain) {
		if (!boss && alive() >= MAX_CREATURES) {
			return null;
		}
		RaidCreature c = new RaidCreature(RaidCreature.TYPE, level);
		// Un sbire ne gagne pas la vie du groupe : c'est leur nombre qui augmente.
		c.setup(this, model, boss ? health(soloHealth) : soloHealth * options.difficulty().health, boss, scale);
		c.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0);
		c.brain(brain.apply(c, this));
		creatures.add(c);
		level.addFreshEntity(c);
		return c;
	}

	/** Où ramener ceux qui tombent quand il ne reste plus de sol au départ ; null : là où ils étaient. */
	public void refuge(@Nullable Vec3 at) {
		refuge = at;
	}

	/** Vrai une seule fois par raid et par joueur. */
	public boolean firstFall(ServerPlayer p) {
		Member m = members.get(p.getUUID());
		boolean first = m != null && !m.caught;
		if (first) {
			m.caught = true;
		}
		return first;
	}

	/** Points d'apparition dont l'île n'est pas tombée. */
	private List<BlockPos> grounds() {
		List<BlockPos> all = map.plan.spawns();
		if (map.falls == null) {
			return all;
		}
		List<BlockPos> left = all.stream().filter(b -> map.falls.solid(Vec3.atBottomCenterOf(b))).toList();
		return !left.isEmpty() ? left : refuge != null ? List.of(BlockPos.containing(refuge)) : all;
	}

	/** Un point d'apparition sûr, loin des joueurs. */
	public Vec3 spawnPoint() {
		List<BlockPos> all = grounds();
		BlockPos best = all.getFirst();
		double bestScore = -1;
		for (int i = 0; i < 6; i++) {
			BlockPos p = all.get(level.getRandom().nextInt(all.size()));
			double near = 60;
			for (ServerPlayer o : standing()) {
				near = Math.min(near, Math.sqrt(o.distanceToSqr(Vec3.atBottomCenterOf(p))));
			}
			double score = near > 40 ? 40 - (near - 40) : near;
			if (score > bestScore) {
				bestScore = score;
				best = p;
			}
		}
		return Vec3.atBottomCenterOf(best);
	}

	/** Une créature frappe un joueur : difficulté, parade et esquive comprises. Vrai si le coup a porté. */
	public boolean hit(RaidCreature by, ServerPlayer p, float damage, Vec3 dir, double push) {
		Member m = members.get(p.getUUID());
		if (m == null || m.down || ticks < m.shieldUntil) {
			return false;
		}
		if (!p.hurtServer(level, new DamageSource(level.registryAccess().getOrThrow(DAMAGE), by), damage * options.difficulty().damage * crew() * MageArmor.raid(p))) {
			return false;
		}
		if (push > 0 && !m.down) {
			Vec3 v = new Vec3(dir.x, 0, dir.z).normalize().scale(push);
			p.setDeltaMovement(v.x, 0.25 + push * 0.15, v.z);
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
		}
		return true;
	}

	private float crew() {
		int n = players().size();
		return (n >= 1 && n <= SMALL_CREW.length ? SMALL_CREW[n - 1] : FULL_CREW) * worn();
	}

	private float worn() {
		return options.difficulty() == RaidOptions.Difficulty.NORMAL ? 1 - WORN * tries : 1;
	}

	/** Une créature vient de tomber. */
	void fallen(RaidCreature c) {
		if (c.getLastHurtByPlayer() instanceof ServerPlayer p) {
			c.sealed = Relics.sealed(p);
		}
		ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xE9D9A8, 1.2F), c.getBoundingBox().getCenter(), 0.8, 24);
	}

	/** Écrit ce message à tous les joueurs du raid. */
	public void tell(Component message) {
		players().forEach(p -> p.sendSystemMessage(message));
	}

	/** Affiche ce titre à tous les joueurs du raid. */
	public void title(Component title, Component sub) {
		for (ServerPlayer p : players()) {
			p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 45, 12));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
		}
	}

	// ------------------------------------------------------------------ joueurs

	boolean has(@Nullable ServerPlayer p) {
		Member m = p == null ? null : members.get(p.getUUID());
		return m != null && !m.away;
	}

	boolean knows(ServerPlayer p) {
		return members.containsKey(p.getUUID());
	}

	boolean isDown(ServerPlayer p) {
		Member m = members.get(p.getUUID());
		return m != null && m.down && !m.away;
	}

	boolean isShielded(ServerPlayer p) {
		Member m = members.get(p.getUUID());
		return m != null && (m.down || ticks < m.shieldUntil || pause >= 0 || endAt > 0);
	}

	Member member(ServerPlayer p) {
		return members.get(p.getUUID());
	}

	/** Entre dans le raid, ou y revient. */
	boolean enter(ServerPlayer p) {
		Member m = members.get(p.getUUID());
		if (over || endAt > 0 || !p.isAlive() || m != null && !m.away || m == null && members.size() >= Raids.MAX_PLAYERS) {
			return false;
		}
		SpellCaster.cancelAll(p);
		RaidReturn.remember(p);
		if (m == null) {
			m = new Member(p);
			members.put(p.getUUID(), m);
		}
		m.away = false;
		m.down = false;
		if (p.gameMode.getGameModeForPlayer() != GameType.CREATIVE) { // en créatif, il le reste : c'est ainsi qu'on essaie un raid vite
			p.setGameMode(GameType.ADVENTURE); // le décor se répare : casser ou poser des blocs n'y sert à rien
		}
		place(p, m);
		bar.addPlayer(p);
		return true;
	}

	private void place(ServerPlayer p, Member m) {
		BlockPos at = start();
		int n = new ArrayList<>(members.keySet()).indexOf(p.getUUID());
		double a = n * Math.PI / 4;
		double x = at.getX() + 0.5 + (n == 0 ? 0 : Math.cos(a) * 2);
		double z = at.getZ() + 0.5 + (n == 0 ? 0 : Math.sin(a) * 2);
		BlockPos c = map.plan.stage();
		p.teleportTo(level, x, at.getY(), z, Set.of(), (float) Math.toDegrees(Math.atan2(-(c.getX() - x), c.getZ() - z)), 0, true);
		p.resetFallDistance();
		m.inside = null;
		m.shieldUntil = ticks + 60;
	}

	/** Où l'équipe commence : le point d'apparition le plus proche de la base du camp 1. */
	private BlockPos start() {
		BlockPos base = map.plan.base(1);
		return grounds().stream().min(Comparator.comparingDouble(b -> b.distSqr(base))).orElse(base);
	}

	/** Sort du raid. {@code home} : il est connecté, on le ramène tout de suite. */
	boolean leave(ServerPlayer p, boolean home) {
		if (!has(p)) {
			return false;
		}
		Member m = members.get(p.getUUID());
		m.away = true;
		stand(p, m);
		score.stop(p);
		bar.removePlayer(p);
		SpellCaster.cancelAll(p);
		if (home) {
			RaidReturn.home(p);
		}
		return true;
	}

	/** Coup mortel : il tombe à terre au lieu de mourir. */
	void fall(ServerPlayer p) {
		Member m = members.get(p.getUUID());
		p.setHealth(1);
		if (m.down || endAt > 0) {
			return;
		}
		if (m.breath < BREATHS && players().size() == 1) { // seul, personne ne peut le relever
			m.breath++;
			m.shieldUntil = ticks + 60;
			p.setHealth(p.getMaxHealth() * REVIVE_HEALTH);
			p.clearFire();
			p.sendSystemMessage(Component.translatable("message.arcanum.raid.breath", BREATHS - m.breath).withStyle(ChatFormatting.GOLD));
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.7F, 1.2F);
			return;
		}
		m.down = true;
		m.revive = 0;
		m.falls++;
		SpellCaster.cancelAll(p);
		p.removeAllEffects();
		p.clearFire();
		tell(Component.translatable("message.arcanum.raid.down", m.name).withStyle(ChatFormatting.RED));
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.2F, 0.7F);
	}

	private void stand(ServerPlayer p, Member m) {
		m.down = false;
		m.revive = 0;
		p.setGlowingTag(false);
	}

	/** Un sort relève ce joueur ({@link Raids#raise}) ; faux s'il n'est pas à terre. */
	boolean raise(ServerPlayer fallen, ServerPlayer by) {
		if (!isDown(fallen)) {
			return false;
		}
		raise(fallen, members.get(fallen.getUUID()), by);
		return true;
	}

	/** Une étape du combat rend des forces à tous : ceux à terre se relèvent, chacun reprend cette part de sa vie. */
	public void breath(float part) {
		for (ServerPlayer p : players()) {
			if (isDown(p)) {
				raise(p, members.get(p.getUUID()), null);
			}
			p.heal(p.getMaxHealth() * part);
		}
	}

	private void raise(ServerPlayer p, Member m, @Nullable ServerPlayer by) {
		stand(p, m);
		p.setHealth(p.getMaxHealth() * (REVIVE_HEALTH + (Relics.has(p, Relics.SEED) ? 0.1F : 0))); // la Graine patiente
		m.shieldUntil = ticks + 40;
		if (by != null) {
			members.get(by.getUUID()).saves++;
			Feats.grant(by, "rescue");
			tell(Component.translatable("message.arcanum.raid.raised", by.getScoreboardName(), m.name).withStyle(ChatFormatting.GREEN));
		}
		ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0x9CF09C, 1.3F), p.position().add(0, 0.3, 0), new Vec3(0, 1, 0), 1.2, 24, 0);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.3F);
	}

	/** Tout le monde debout, en pleine forme. */
	private void restore() {
		for (Member m : members.values()) {
			ServerPlayer p = player(m);
			if (p != null) {
				stand(p, m);
				p.setHealth(p.getMaxHealth());
				p.clearFire();
				p.getFoodData().setFoodLevel(Math.max(18, p.getFoodData().getFoodLevel()));
				Mana.refund(p, 1000);
				Combat.reset(p);
				m.breath = 0;
			}
		}
	}

	private @Nullable ServerPlayer player(Member m) {
		return m.away ? null : level.getServer().getPlayerList().getPlayer(m.id);
	}

	// ------------------------------------------------------------------ déroulement

	void tick() {
		if (over) {
			return;
		}
		ticks++;
		creatures.removeIf(RaidCreature::isRemoved);
		if (ticks % UNBURY_TICKS == 0) {
			creatures.forEach(this::unbury);
		}
		if (players().isEmpty()) {
			end(Result.STOPPED);
			finish();
			return;
		}
		for (Member m : members.values()) {
			ServerPlayer p = player(m);
			if (p != null) {
				tickMember(p, m);
			}
		}
		if (endAt > 0) {
			if (ticks >= endAt) {
				finish();
			}
			return;
		}
		RaidStage stage = stage();
		score.tick(players(), stage.phase());
		if (pause >= 0) {
			if (pause-- == 0) {
				restore();
				stage.ticks = 0;
				boolean brief = stage.title().getString().length() <= 34; // au-delà, le jeu coupe les deux bouts : la consigne passe alors dans le journal
				title(Component.translatable("message.arcanum.raid.stage", index + 1, stages.size()), brief ? stage.title() : Component.empty());
				if (!brief) {
					tell(stage.title().copy().withStyle(ChatFormatting.YELLOW));
				}
				stage.start();
			}
		} else {
			fought++;
			stage.ticks++;
			if (standing().isEmpty()) {
				wipe(stage);
			} else if (stage.tick() || skip) {
				skip = false;
				clear(stage);
				tries = 0;
				reached = 0;
				index++;
				pause = PAUSE_TICKS;
				if (index >= stages.size()) {
					end(Result.WON);
				} else {
					restore();
					tell(Component.translatable("message.arcanum.raid.stage_won").withStyle(ChatFormatting.GREEN));
				}
			}
		}
		if (ticks % 5 == 0) {
			bar.setName(stage.title());
			bar.setProgress(pause >= 0 ? 1 : Math.clamp(stage.progress(), 0F, 1F));
		}
	}

	/**
	 * Le décor s'est réparé sur une créature descendue dans un cratère : elle revient là où elle se tenait avant d'y entrer. Celles qui
	 * volent, traversent les murs ou s'enterrent exprès (intouchables) ne bougent pas, ni celles posées dès le départ dans le décor.
	 */
	private void unbury(RaidCreature c) {
		if (c.noPhysics || c.isNoGravity() || c.untouchable() || c.isDeadOrDying()) {
			return;
		}
		Vec3 at = c.position();
		AABB core = new AABB(at.x - CORE_HALF, at.y + CORE_LOW, at.z - CORE_HALF, at.x + CORE_HALF, at.y + CORE_HIGH, at.z + CORE_HALF);
		if (map.plan.free(core)) {
			if (c.onGround()) {
				c.ground = at;
			}
		} else if (c.ground != null && !level.noCollision(c, core)) {
			Vec3 from = c.ground;
			Vec3 to = map.falls == null || map.falls.solid(from) ? from
				: grounds().stream().map(Vec3::atBottomCenterOf).min(Comparator.comparingDouble(v -> v.distanceToSqr(from))).orElse(from);
			c.getNavigation().stop();
			c.teleportTo(to.x, to.y, to.z);
			c.launch(Vec3.ZERO);
			c.resetFallDistance();
		}
	}

	/** Toute l'équipe est à terre. */
	private void wipe(RaidStage stage) {
		clear(stage);
		tries++;
		if (triesLeft() <= 0) {
			end(Result.LOST);
			return;
		}
		pause = PAUSE_TICKS;
		for (Member m : members.values()) {
			ServerPlayer p = player(m);
			if (p != null) {
				stand(p, m);
				m.breath = 0;
				p.setHealth(p.getMaxHealth());
				place(p, m);
			}
		}
		title(Component.translatable("message.arcanum.raid.wiped").withStyle(ChatFormatting.RED), Component.translatable("message.arcanum.raid.tries", triesLeft()));
		if (options.difficulty() == RaidOptions.Difficulty.NORMAL) {
			tell(Component.translatable("message.arcanum.raid.worn", Math.round(WORN * tries * 100)).withStyle(ChatFormatting.AQUA));
		}
	}

	private void clear(RaidStage stage) {
		creatures.forEach(c -> {
			if (!c.isDeadOrDying()) {
				c.discard();
			}
		});
		creatures.removeIf(RaidCreature::isRemoved);
		stage.clear();
	}

	private void tickMember(ServerPlayer p, Member m) {
		if (p.level() != level) {
			place(p, m); // téléporté ailleurs : le raid n'est pas fini
			return;
		}
		if (m.down) {
			down(p, m);
		}
		Vec3 at = p.position();
		double outside = map.plan.outside(at.x, at.z);
		if (at.y <= map.plan.minY() - 2) { // tombé dans le vide : une blessure, pas une mort
			Vec3 back = m.inside;
			if (back != null && map.falls != null && !map.falls.solid(back)) { // son île est tombée : la plus proche qui reste
				Vec3 from = back;
				back = grounds().stream().map(Vec3::atBottomCenterOf).min(Comparator.comparingDouble(v -> v.distanceToSqr(from))).orElse(null);
			}
			if (back == null) {
				place(p, m);
			} else {
				p.teleportTo(level, back.x, back.y, back.z, Set.of(), p.getYRot(), p.getXRot(), false);
			}
			p.resetFallDistance();
			if (!m.down && !isShielded(p) && !Relics.anchored(p, this)) {
				p.hurtServer(level, level.damageSources().fellOutOfWorld(), p.getMaxHealth() * 0.15F);
				m.shieldUntil = Math.max(m.shieldUntil, ticks + 60); // le temps de s'éloigner du bord, sans retomber aussitôt
			}
		} else if (outside < 0 && at.y < map.plan.ceiling()) {
			if (p.onGround()) {
				m.inside = at;
			}
		} else {
			Vec3 in = new Vec3(-at.x, 0, -at.z).normalize().scale(outside >= 0 ? 0.7 : 0);
			if (outside >= 4 && m.inside != null) {
				p.teleportTo(level, m.inside.x, m.inside.y, m.inside.z, Set.of(), p.getYRot(), p.getXRot(), false);
			}
			p.setDeltaMovement(in.x, at.y >= map.plan.ceiling() ? -0.6 : 0.25, in.z);
			p.resetFallDistance();
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
		}
	}

	private void down(ServerPlayer p, Member m) {
		p.setHealth(1);
		p.setGlowingTag(true);
		Combat.stagger(p, 5); // ni sort ni parade
		p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 4, false, false, false)); // il ne peut que ramper
		ServerPlayer helper = null;
		for (ServerPlayer o : standing()) {
			if (o != p && o.distanceToSqr(p) <= REVIVE_RADIUS * REVIVE_RADIUS) {
				helper = o;
				break;
			}
		}
		m.revive = helper == null ? Math.max(0, m.revive - 2) : m.revive + 1;
		if (m.revive >= (Relics.has(p, Relics.SEED) ? REVIVE_TICKS / 2 : REVIVE_TICKS)) {
			raise(p, m, helper);
			return;
		}
		if (ticks % 10 == 0) {
			MutableComponent text = helper == null ? Component.translatable("message.arcanum.raid.wait_help")
				: Component.translatable("message.arcanum.raid.helping", m.revive * 100 / REVIVE_TICKS);
			p.sendSystemMessage(text.withStyle(ChatFormatting.GOLD), true);
			if (helper != null) {
				helper.sendSystemMessage(text.copy(), true);
			}
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, helper == null ? 0xFF6A5A : 0x9CF09C, 1F), p.position().add(0, 0.2, 0),
				new Vec3(0, 1, 0), REVIVE_RADIUS, 24, 0);
		}
	}

	/** Fin du combat ; les joueurs restent un moment, puis rentrent. */
	void end(Result result) {
		if (this.result != null) {
			return;
		}
		this.result = result;
		clear(stage());
		endAt = ticks + HOME_TICKS;
		for (Member m : members.values()) {
			ServerPlayer p = player(m);
			if (p != null) {
				stand(p, m);
				p.setHealth(p.getMaxHealth());
			}
		}
		if (result == Result.WON) {
			score.finish(players());
		} else {
			players().forEach(score::stop);
		}
		if (result == Result.STOPPED) {
			return;
		}
		boolean won = result == Result.WON;
		int seconds = fought / 20;
		title(Component.translatable(won ? "message.arcanum.raid.won" : "message.arcanum.raid.lost").withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED),
			Component.translatable("message.arcanum.raid.time", seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60));
		for (Member m : members.values()) {
			tell(Component.translatable("message.arcanum.raid.line", m.name, m.falls, m.saves).withStyle(ChatFormatting.GRAY));
		}
		if (won) {
			Raids.won(this);
		}
	}

	/** Chacun rentre chez lui, et la carte est nettoyée. */
	void finish() {
		if (over) {
			return;
		}
		over = true;
		map.simulate(level, false);
		for (RaidCreature c : creatures) {
			c.discard();
		}
		creatures.clear();
		stage().clear();
		for (ServerPlayer p : players()) {
			leave(p, true);
		}
		bar.removeAllPlayers();
	}

	/** Temps passé à combattre, pour la course. */
	int fought() {
		return fought;
	}
}
