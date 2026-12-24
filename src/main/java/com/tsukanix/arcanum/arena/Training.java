package com.tsukanix.arcanum.arena;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.math.Transformation;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * La salle d'entraînement ({@code /arcanum training}) : des mannequins, les dégâts affichés à chaque coup, les dégâts par
 * seconde, et le journal des combos sur le panneau. Les affaires du joueur sont mises de côté et rendues en sortant, comme au
 * Colisée ({@link ArenaKit}). Mana et recharges ne s'épuisent pas ; on n'y meurt pas.
 */
public final class Training {
	/** Dégâts par seconde : mesurés sur ce temps. */
	private static final int WINDOW = 100;
	private static final int LINES = 11;
	/** Nombres flottants visibles à la fois, pour toute la salle. */
	private static final int MAX_NUMBERS = 32;
	private static final int NUMBER_TICKS = 24;
	private static final String DISPLAY_TAG = "arcanum.training_text";

	private static final Map<UUID, Trainee> TRAINEES = new LinkedHashMap<>();
	private static final List<TrainingDummy> DUMMIES = new ArrayList<>();
	private static final Deque<FloatingNumber> NUMBERS = new ArrayDeque<>();
	private static final List<Line> LOG = new ArrayList<>();
	private static Display.@Nullable TextDisplay board;
	private static boolean boardDirty;
	private static boolean attacks;

	private record FloatingNumber(Display.TextDisplay text, long until) {
	}

	private record Sample(long at, float amount) {
	}

	/** Une ligne du journal : les coups d'un même lancement s'ajoutent. */
	private static final class Line {
		final String player;
		final Component spell;
		final int cast;
		final long at;
		float amount;
		int hits;
		float scale;
		@Nullable Component note;
		/** Ligne de total, en fin de combo. */
		boolean total;

		Line(String player, Component spell, int cast, long at) {
			this.player = player;
			this.spell = spell;
			this.cast = cast;
			this.at = at;
		}
	}

	private static final class Trainee {
		final ServerPlayer player;
		final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
		final Deque<Sample> samples = new ArrayDeque<>();
		final Map<Spell, ArenaDamage.Cast> casts = new HashMap<>();
		long comboStart;
		long comboLast = Long.MIN_VALUE / 2;
		float combo;
		int comboSpells;
		float best;

		Trainee(ServerPlayer player) {
			this.player = player;
		}

		float perSecond(long now) {
			while (!samples.isEmpty() && now - samples.peekFirst().at > WINDOW) {
				samples.removeFirst();
			}
			if (samples.isEmpty()) {
				return 0;
			}
			float sum = 0;
			for (Sample s : samples) {
				sum += s.amount;
			}
			return sum * 20 / Math.max(20, now - samples.peekFirst().at);
		}
	}

	private Training() {
	}

	// ------------------------------------------------------------------ branchement

	public static void init() {
		Combat.listen(Training::logged);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			TrainingDummy dummy = dummy(entity);
			if (dummy != null) {
				dummy.hurt(entity.level().getGameTime());
				count(entity, source.getEntity() instanceof ServerPlayer p ? TRAINEES.get(p.getUUID()) : null, taken);
			}
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			TrainingDummy dummy = dummy(entity);
			if (dummy != null) {
				fell(dummy, source.getEntity());
				return false;
			}
			if (entity instanceof ServerPlayer p && has(p)) {
				p.setHealth(p.getMaxHealth());
				home(p);
				p.sendSystemMessage(Component.translatable("message.arcanum.training.fallen").withStyle(ChatFormatting.GOLD), true);
				return false;
			}
			return true;
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			// Restes d'une séance interrompue par un plantage.
			if (ArenaMaps.TRAINING.is(level) && (entity.entityTags().contains(TrainingDummy.TAG) || entity.entityTags().contains(DISPLAY_TAG)) && entity.tickCount == 0) {
				level.getServer().schedule(level.getServer().wrapRunnable(() -> {
					if (dummy(entity) == null && entity != board && NUMBERS.stream().noneMatch(n -> n.text == entity)) {
						entity.discard();
					}
				}));
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(Training::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> leave(handler.player));
		// STOPPING : les affaires doivent être rendues avant la sauvegarde.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Trainee t : List.copyOf(TRAINEES.values())) {
				leave(t.player);
			}
		});
	}

	private static @Nullable TrainingDummy dummy(net.minecraft.world.entity.Entity e) {
		for (TrainingDummy d : DUMMIES) {
			if (d.body == e) {
				return d;
			}
		}
		return null;
	}

	public static boolean has(net.minecraft.world.entity.player.Player p) {
		return TRAINEES.containsKey(p.getUUID());
	}

	/** Un lancement à compter avec les dégâts du Colisée, pour les mannequins PVP ; null hors de la salle. */
	static ArenaDamage.@Nullable Cast cast(ServerPlayer p, Spell spell) {
		Trainee t = TRAINEES.get(p.getUUID());
		if (t == null) {
			return null;
		}
		ArenaDamage.Cast cast = new ArenaDamage.Cast(spell);
		t.casts.put(spell, cast);
		return cast;
	}

	static ArenaDamage.@Nullable Cast lastCast(ServerPlayer p, Spell spell) {
		Trainee t = TRAINEES.get(p.getUUID());
		return t == null ? null : t.casts.get(spell);
	}

	// ------------------------------------------------------------------ entrée et sortie

	/** Fait entrer ce joueur dès que la salle est prête. Faux s'il ne peut pas (partie en cours, monde sans la salle). */
	public static boolean enter(ServerPlayer p) {
		MinecraftServer server = p.level().getServer();
		ServerLevel level = ArenaMaps.TRAINING.level(server);
		if (level == null || has(p) || Colosseum.fights(p) || !p.isAlive() || p.isSpectator() || ArenaMaps.TRAINING.preparing()) {
			return false;
		}
		if (!TRAINEES.isEmpty()) {
			return admit(p, level);
		}
		ArenaMaps.TRAINING.prepare(level, ready -> {
			ServerPlayer now = server.getPlayerList().getPlayer(p.getUUID());
			if (now == null || !admit(now, ready)) {
				if (TRAINEES.isEmpty()) {
					close(server);
				}
			}
		});
		return true;
	}

	private static boolean admit(ServerPlayer p, ServerLevel level) {
		if (has(p) || Colosseum.fights(p) || !p.isAlive()) {
			return false;
		}
		SpellCaster.cancelAll(p);
		if (!ArenaKit.backup(p)) {
			p.sendSystemMessage(Component.translatable("message.arcanum.pvp.backup_failed").withStyle(ChatFormatting.RED));
			return false;
		}
		ArenaKit.stash(p);
		ArenaKit.equip(p, ModItems.STAFF);
		p.setGameMode(GameType.SURVIVAL);
		p.removeAllEffects();
		p.setHealth(p.getMaxHealth());
		Trainee t = new Trainee(p);
		TRAINEES.put(p.getUUID(), t);
		t.bar.addPlayer(p);
		if (DUMMIES.isEmpty()) {
			furnish(level);
		}
		home(p);
		p.sendSystemMessage(Component.translatable("message.arcanum.training.welcome").withStyle(ChatFormatting.GOLD));
		return true;
	}

	private static void home(ServerPlayer p) {
		ServerLevel level = ArenaMaps.TRAINING.level(p.level().getServer());
		BlockPos at = ArenaMaps.TRAINING.plan.home();
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		p.clearFire();
		p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), 180F, 0F, true);
	}

	/** Le joueur retrouve ses affaires, sa place et son état d'avant. Faux s'il n'était pas là. */
	public static boolean leave(ServerPlayer p) {
		Trainee t = TRAINEES.remove(p.getUUID());
		if (t == null) {
			return false;
		}
		MinecraftServer server = p.level().getServer();
		SpellCaster.cancelAll(p);
		Combat.reset(p);
		t.bar.removeAllPlayers();
		ArenaKit.unstash(p);
		ArenaKit.save(server);
		if (TRAINEES.isEmpty()) {
			close(server);
		}
		return true;
	}

	private static void close(MinecraftServer server) {
		clearRoom();
		attacks = false;
		LOG.clear();
		ArenaMaps.TRAINING.release(server);
	}

	private static void clearRoom() {
		DUMMIES.forEach(d -> {
			Combat.reset(d.body);
			d.body.discard();
		});
		DUMMIES.clear();
		NUMBERS.forEach(n -> n.text.discard());
		NUMBERS.clear();
		if (board != null) {
			board.discard();
			board = null;
		}
	}

	private static void furnish(ServerLevel level) {
		add(level, TrainingDummy.Kind.PVP, 0, 10);
		add(level, TrainingDummy.Kind.WORLD, 6, 10);
		for (int i = 0; i < 3; i++) {
			add(level, TrainingDummy.Kind.RAID, -9 + i * 2.5, 20 + (i & 1) * 2);
		}
		add(level, TrainingDummy.Kind.MOVING, 6, 30);
		add(level, TrainingDummy.Kind.ATTACKER, 14, 16);

		board = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
		board.setLineWidth(190);
		board.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(2.2F), new Quaternionf()));
		board.setViewRange(2F);
		board.addTag(DISPLAY_TAG);
		board.snapTo(TrainingPlan.BOARD_X + 0.5, TrainingPlan.FLOOR + 0.6, TrainingPlan.BOARD_Z + 1.05, 0, 0);
		level.addFreshEntity(board);
		boardDirty = true;
	}

	private static void add(ServerLevel level, TrainingDummy.Kind kind, double x, double ahead) {
		DUMMIES.add(new TrainingDummy(level, kind, new Vec3(x + 0.5, TrainingPlan.FLOOR, TrainingPlan.START - ahead + 0.5)));
	}

	// ------------------------------------------------------------------ mesures

	private static void count(LivingEntity target, @Nullable Trainee t, float amount) {
		if (!(target.level() instanceof ServerLevel level) || amount <= 0) {
			return;
		}
		long now = level.getGameTime();
		number(level, target, amount, now);
		if (t == null) {
			return;
		}
		t.samples.addLast(new Sample(now, amount));
		if (now - t.comboLast > CombatRules.CHAIN_TICKS) {
			t.combo = 0;
			t.comboSpells = 0;
			t.comboStart = now;
		}
		t.combo += amount;
		t.comboLast = now;
		t.best = Math.max(t.best, t.combo);
	}

	/** Le nombre de points enlevés s'envole au-dessus de la cible. */
	private static void number(ServerLevel level, LivingEntity target, float amount, long now) {
		if (NUMBERS.size() >= MAX_NUMBERS) {
			NUMBERS.removeFirst().text.discard();
		}
		Display.TextDisplay text = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
		float share = amount / target.getMaxHealth();
		ChatFormatting color = share >= 0.3F ? ChatFormatting.RED : share >= 0.12F ? ChatFormatting.GOLD : ChatFormatting.WHITE;
		text.setText(Component.literal(format(amount)).withStyle(color, ChatFormatting.BOLD));
		text.setBillboardConstraints(Display.BillboardConstraints.CENTER);
		text.setBackgroundColor(0); // pas de cadre
		text.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.2F + Math.min(1.8F, share * 4)), new Quaternionf()));
		text.addTag(DISPLAY_TAG);
		var random = level.getRandom();
		text.snapTo(target.getX() + (random.nextDouble() - 0.5) * 1.4, target.getY() + target.getBbHeight() + 0.3 + random.nextDouble() * 0.6,
			target.getZ() + (random.nextDouble() - 0.5) * 0.6, 0, 0);
		text.setPosRotInterpolationDuration(3);
		level.addFreshEntity(text);
		NUMBERS.addLast(new FloatingNumber(text, now + NUMBER_TICKS));
	}

	/** Un coup de sort, avec sa place dans le combo. */
	private static void logged(Combat.Hit hit) {
		if (hit.attacker() == null || hit.spell() == null || dummy(hit.target()) == null) {
			return;
		}
		Trainee t = TRAINEES.get(hit.attacker().getUUID());
		if (t == null) {
			return;
		}
		String name = hit.attacker().getScoreboardName();
		Component spell = Component.translatable(hit.spell().translationKey());
		Line last = null;
		for (int i = LOG.size() - 1; i >= 0 && last == null; i--) {
			Line l = LOG.get(i);
			if (l.player.equals(name)) {
				if (l.total) {
					break;
				}
				last = l.spell.equals(spell) && l.cast == hit.cast() ? l : null;
				if (last == null) {
					break;
				}
			}
		}
		if (last == null) {
			t.comboSpells++;
			last = new Line(name, spell, hit.cast(), hit.target().level().getGameTime() - t.comboStart);
			append(last);
		}
		last.amount += hit.amount();
		last.hits++;
		last.scale = hit.scale();
		if (hit.reaction() != null) {
			last.note = Component.translatable("combat.arcanum.reaction." + hit.reaction().name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.AQUA);
		}
		boardDirty = true;
	}

	private static void append(Line line) {
		LOG.add(line);
		if (LOG.size() > LINES) {
			LOG.removeFirst();
		}
		boardDirty = true;
	}

	private static void fell(TrainingDummy dummy, net.minecraft.world.entity.@Nullable Entity by) {
		long took = dummy.fall(dummy.body.level().getGameTime());
		if (by instanceof ServerPlayer p && has(p)) {
			p.sendSystemMessage(Component.translatable("message.arcanum.training.down", dummy.body.getCustomName(), format(took / 20F)).withStyle(ChatFormatting.GREEN));
		}
	}

	private static String format(float value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	private static Component text(Line l) {
		if (l.total) {
			return Component.translatable("training.arcanum.total", format(l.amount), l.hits, format(l.at / 20F)).withStyle(ChatFormatting.GOLD);
		}
		MutableComponent out = Component.literal("+" + format(l.at / 20F) + " s  ").withStyle(ChatFormatting.GRAY)
			.append(l.spell.copy().withStyle(ChatFormatting.WHITE))
			.append(Component.literal("  " + format(l.amount) + (l.hits > 1 ? " (" + l.hits + ")" : "")).withStyle(ChatFormatting.YELLOW));
		if (Math.abs(l.scale - 1) > 0.005F) {
			out.append(Component.literal("  x" + String.format(Locale.ROOT, "%.2f", l.scale)).withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		if (l.note != null) {
			out.append("  ").append(l.note);
		}
		return TRAINEES.size() > 1 ? Component.literal(l.player + "  ").withStyle(ChatFormatting.DARK_AQUA).append(out) : out;
	}

	private static Component journal() {
		MutableComponent out = Component.translatable("training.arcanum.journal").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		if (LOG.isEmpty()) {
			return out.append("\n").append(Component.translatable("training.arcanum.empty").withStyle(style -> style.withColor(ChatFormatting.GRAY).withBold(false)));
		}
		MutableComponent all = Component.empty().append(out);
		LOG.forEach(l -> all.append("\n").append(text(l)));
		return all;
	}

	// ------------------------------------------------------------------ à chaque tick

	private static void tick(MinecraftServer server) {
		if (TRAINEES.isEmpty()) {
			return;
		}
		ServerLevel level = ArenaMaps.TRAINING.level(server);
		if (level == null) {
			return;
		}
		long now = level.getGameTime();
		for (Trainee t : List.copyOf(TRAINEES.values())) {
			ServerPlayer p = t.player;
			if (p.level() != level) {
				if (p.isAlive()) {
					leave(p); // parti par un autre moyen (commande, sort)
				}
				continue;
			}
			Mana.refreshMax(p);
			Mana.set(p, Mana.get(p).max());
			SpellCaster.clearCooldowns(p);
			if (p.getY() < ArenaMaps.TRAINING.plan.minY() - 4) {
				home(p);
			}
			if (t.combo > 0 && t.comboLast + CombatRules.CHAIN_TICKS + 1 == now && t.comboSpells > 0) {
				Line total = new Line(p.getScoreboardName(), Component.empty(), 0, t.comboLast - t.comboStart);
				total.total = true;
				total.amount = t.combo;
				total.hits = t.comboSpells;
				append(total);
			}
			if (now % 5 == 0) {
				float dps = t.perSecond(now);
				boolean running = now - t.comboLast <= CombatRules.CHAIN_TICKS;
				t.bar.setName(Component.translatable("training.arcanum.bar", format(dps), format(running ? t.combo : 0), format(t.best)));
				t.bar.setProgress(running ? 1 - (now - t.comboLast) / (float) (CombatRules.CHAIN_TICKS + 1) : 0);
			}
		}
		if (TRAINEES.isEmpty()) {
			return;
		}
		List<ServerPlayer> players = TRAINEES.values().stream().map(t -> t.player).toList();
		for (TrainingDummy d : DUMMIES) {
			d.tick(level);
			if (attacks && d.kind == TrainingDummy.Kind.ATTACKER) {
				d.attack(level, players);
			}
		}
		while (!NUMBERS.isEmpty() && NUMBERS.peekFirst().until <= now) {
			NUMBERS.removeFirst().text.discard();
		}
		if (now % 2 == 0) {
			NUMBERS.forEach(n -> n.text.setPos(n.text.position().add(0, 0.09, 0)));
		}
		if (boardDirty && now % 4 == 0 && board != null) {
			boardDirty = false;
			board.setText(journal());
		}
	}

	// ------------------------------------------------------------------ commande, pour l'hôte (même sans triche)

	public static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
		return Commands.literal(name).requires(PvpCommands.HOST)
			.executes(c -> enter(c.getSource().getPlayerOrException()) ? 1 : fail(c.getSource(), "command.arcanum.training.cannot"))
			.then(Commands.literal("leave")
				.executes(c -> leave(c.getSource().getPlayerOrException()) ? 1 : fail(c.getSource(), "command.arcanum.training.outside")))
			.then(Commands.literal("attack")
				.executes(c -> toggleAttacks(c.getSource())))
			.then(Commands.literal("reset")
				.executes(c -> reset(c.getSource())));
	}

	private static int toggleAttacks(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		if (!has(source.getPlayerOrException())) {
			return fail(source, "command.arcanum.training.outside");
		}
		attacks = !attacks;
		source.sendSuccess(() -> Component.translatable(attacks ? "command.arcanum.training.attack_on" : "command.arcanum.training.attack_off"), false);
		return 1;
	}

	/** Mannequins neufs, journal vide, décor réparé tout de suite. */
	private static int reset(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer p = source.getPlayerOrException();
		if (!has(p)) {
			return fail(source, "command.arcanum.training.outside");
		}
		clearRoom();
		LOG.clear();
		TRAINEES.values().forEach(t -> t.best = 0);
		ArenaMaps.TRAINING.plan.chunks().forEach(c -> ArenaMaps.TRAINING.repair.now(c.x(), c.z()));
		furnish(p.level());
		source.sendSuccess(() -> Component.translatable("command.arcanum.training.reset"), false);
		return 1;
	}

	private static int fail(CommandSourceStack source, String key) {
		source.sendFailure(Component.translatable(key));
		return 0;
	}

	// ------------------------------------------------------------------ pour les tests

	static List<TrainingDummy> dummies() {
		return DUMMIES;
	}

	static float best(ServerPlayer p) {
		return TRAINEES.get(p.getUUID()).best;
	}

	static int lines() {
		return LOG.size();
	}

	/** Ticks avant le prochain coup de l'attaquant (laboratoire). */
	public static int strikesIn() {
		return DUMMIES.stream().filter(d -> d.kind == TrainingDummy.Kind.ATTACKER).mapToInt(TrainingDummy::strikesIn).findFirst().orElse(-1);
	}

	static void attacks(boolean on) {
		attacks = on;
	}
}
