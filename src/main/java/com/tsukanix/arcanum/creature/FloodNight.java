package com.tsukanix.arcanum.creature;

import java.util.Optional;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.PvpCommands;
import com.tsukanix.arcanum.progress.Adventure;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;

/**
 * La nuit de crue : certains soirs, la crue remonte jusqu'en surface. Le ciel, la lune et la lumière virent au rouge et au mauve, personne ne
 * dort, et tout monstre qui apparaît est touché ({@link Flood}). Le serveur décide ; les couleurs passent par les attributs d'environnement du
 * jeu, donc aucun tronçon n'est redessiné.
 */
public final class FloodNight {
	/** Jours entre deux nuits de crue, au moins ; le premier soir possible est donc le cinquième du monde. */
	private static final int DAYS_APART = 5;
	/** Ensuite, une chance sur trois chaque soir. */
	private static final float CHANCE = 1 / 3F;

	private static final int DAY = 24000;
	/** On tire au sort au coucher du soleil, avant que les lits ne servent. */
	private static final int DUSK = 12000;
	private static final int ROLL_UNTIL = DUSK + 600;
	private static final int DAWN = 23000;
	/** L'heure que choisit la commande d'essai quand il fait jour. */
	private static final int TRIAL_HOUR = 13500;
	private static final int CHECK_EVERY = 20;
	/** Temps que mettent les couleurs à venir et à partir. */
	private static final float FADE = 300;

	private static final Vector3fc SKY = ARGB.vector3fFromRGB24(0x5A0A2C);
	private static final Vector3fc FOG = ARGB.vector3fFromRGB24(0x4A0C30);
	private static final Vector3fc LIGHT = ARGB.vector3fFromRGB24(0xFF5A96);
	private static final float COLOR = 0.9F;
	/** Un peu plus clair qu'une nuit ordinaire (0,24) : sinon le rouge ne se verrait pas au sol. */
	private static final float LIGHT_FACTOR = 0.42F;
	private static final float STARS = 0.3F;

	/** Est-ce une nuit de crue, et depuis quel tick (ou depuis quand est-elle finie) ? */
	private record State(boolean on, long since) {
		private static final State NEVER = new State(false, -DAY);
		private static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.BOOL.fieldOf("on").forGetter(State::on),
			Codec.LONG.fieldOf("since").forGetter(State::since)).apply(i, State::new));
		private static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.BOOL.cast(), State::on,
			ByteBufCodecs.VAR_LONG.cast(), State::since, State::new);
	}

	/** Le jour de la dernière nuit de crue, et le dernier jour où l'on a tiré au sort. */
	private record Calendar(long last, long rolled) {
		private static final Codec<Calendar> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.LONG.fieldOf("last").forGetter(Calendar::last),
			Codec.LONG.fieldOf("rolled").forGetter(Calendar::rolled)).apply(i, Calendar::new));
	}

	private static final AttachmentType<State> STATE = AttachmentRegistry.create(Arcanum.id("flood_night"),
		b -> b.persistent(State.CODEC).syncWith(State.STREAM_CODEC, AttachmentSyncPredicate.all()));
	private static final AttachmentType<Calendar> CALENDAR = AttachmentRegistry.create(Arcanum.id("flood_calendar"), b -> b.persistent(Calendar.CODEC));

	private FloodNight() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % CHECK_EVERY == 0) {
				watch(server.overworld());
			}
		});
	}

	/** La crue est-elle là, dans ce monde ? Marche des deux côtés. */
	public static boolean on(Level level) {
		return level.dimension() == Level.OVERWORLD && level.getAttachedOrElse(STATE, State.NEVER).on;
	}

	/** Force des couleurs, de 0 (nuit ordinaire) à 1. */
	public static float strength(Level level) {
		State s = level.getAttachedOrElse(STATE, State.NEVER);
		float moved = Math.clamp((level.getGameTime() - s.since) / FADE, 0, 1);
		return s.on ? moved : 1 - moved;
	}

	private static void watch(ServerLevel level) {
		long clock = level.getOverworldClockTime();
		long time = Math.floorMod(clock, (long) DAY);
		boolean on = on(level);
		if (on && (time < DUSK || time >= DAWN || !Adventure.on(level.getServer()))) {
			end(level);
		} else if (!on && time >= DUSK && time < ROLL_UNTIL && Adventure.on(level.getServer()) && roll(level, Math.floorDiv(clock, (long) DAY), level.getRandom().nextFloat())) {
			begin(level);
		}
	}

	/** Le tirage du soir, une fois par jour. {@code luck} : de 0 à 1. */
	static boolean roll(ServerLevel level, long day, float luck) {
		Calendar c = level.getAttachedOrElse(CALENDAR, new Calendar(0, -1));
		if (c.rolled == day) {
			return false;
		}
		long last = Math.min(c.last, day); // l'heure du monde a pu être reculée
		boolean comes = day - last >= DAYS_APART && luck < CHANCE;
		level.setAttached(CALENDAR, new Calendar(comes ? day : last, day));
		return comes;
	}

	static void begin(ServerLevel level) {
		level.setAttached(STATE, new State(true, level.getGameTime()));
		long day = Math.floorDiv(level.getOverworldClockTime(), (long) DAY);
		level.setAttached(CALENDAR, new Calendar(day, day));
		for (ServerPlayer p : level.players()) {
			if (p.isSleeping()) {
				p.stopSleepInBed(true, true);
			}
			p.sendSystemMessage(Component.translatable("message.arcanum.flood_night.begin").withColor(0xE0508C));
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 1.5F, 0.5F);
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 2, 0.6F);
		}
	}

	static void end(ServerLevel level) {
		level.setAttached(STATE, new State(false, level.getGameTime()));
		level.players().forEach(p -> p.sendSystemMessage(Component.translatable("message.arcanum.flood_night.end").withStyle(ChatFormatting.GRAY)));
	}

	// ------------------------------------------------------------------ la commande d'essai

	/** Commande {@code /arcanum <name> [stop]} : la crue tout de suite, pour l'hôte. */
	public static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
		return Commands.literal(name).requires(PvpCommands.HOST)
			.executes(c -> now(c.getSource()))
			.then(Commands.literal("stop").executes(c -> stop(c.getSource())));
	}

	private static int now(CommandSourceStack source) {
		MinecraftServer server = source.getServer();
		ServerLevel level = server.overworld();
		if (!Adventure.on(server)) {
			source.sendFailure(Component.translatable("command.arcanum.flood_night.adventure"));
			return 0;
		}
		long clock = level.getOverworldClockTime();
		long time = Math.floorMod(clock, (long) DAY);
		if (time < DUSK || time >= DAWN) {
			long tonight = clock - time + TRIAL_HOUR + (time >= DAWN ? DAY : 0);
			server.registryAccess().get(WorldClocks.OVERWORLD).ifPresent(c -> server.clockManager().setTotalTicks(c, tonight));
		}
		if (!on(level)) {
			begin(level);
		}
		return 1;
	}

	private static int stop(CommandSourceStack source) {
		ServerLevel level = source.getServer().overworld();
		if (!on(level)) {
			source.sendFailure(Component.translatable("command.arcanum.flood_night.none"));
			return 0;
		}
		end(level);
		return 1;
	}

	// ------------------------------------------------------------------ le ciel et les lits

	/** Ajoute la crue par-dessus l'heure et la météo de ce monde. Chaque couche ne coûte rien les autres nuits. */
	public static void addLayers(EnvironmentAttributeSystem.Builder builder, Level level) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		tint(builder, level, EnvironmentAttributes.SKY_COLOR, SKY);
		tint(builder, level, EnvironmentAttributes.FOG_COLOR, FOG);
		tint(builder, level, EnvironmentAttributes.SKY_LIGHT_COLOR, LIGHT);
		builder.addTimeBasedLayer(EnvironmentAttributes.SKY_LIGHT_FACTOR, (now, tick) -> Mth.lerp(strength(level), now, Math.max(now, LIGHT_FACTOR)));
		builder.addTimeBasedLayer(EnvironmentAttributes.STAR_BRIGHTNESS, (now, tick) -> now * Mth.lerp(strength(level), 1, STARS));
		builder.addTimeBasedLayer(EnvironmentAttributes.MOON_PHASE, (now, tick) -> on(level) ? MoonPhase.FULL_MOON : now);
		noSleep(builder, level, EnvironmentAttributes.BED_RULE);
		noSleep(builder, level, EnvironmentAttributes.STRAW_BED_RULE);
	}

	private static void tint(EnvironmentAttributeSystem.Builder builder, Level level, EnvironmentAttribute<Vector3fc> what, Vector3fc color) {
		builder.addTimeBasedLayer(what, (now, tick) -> {
			float strength = strength(level) * COLOR;
			return strength <= 0 ? now : new Vector3f(now).lerp(color, strength);
		});
	}

	/** On ne dort pas, mais le lit garde le point de retour. */
	private static void noSleep(EnvironmentAttributeSystem.Builder builder, Level level, EnvironmentAttribute<BedRule> bed) {
		builder.addTimeBasedLayer(bed, (now, tick) -> !on(level) ? now
			: new BedRule(BedRule.Rule.NEVER, now.canSetSpawn(), now.destroyOnUse(), now.destroyOnLeave(), Optional.of(Component.translatable("message.arcanum.flood_night.bed"))));
	}
}
