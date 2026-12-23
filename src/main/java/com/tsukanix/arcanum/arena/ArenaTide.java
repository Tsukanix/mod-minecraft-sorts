package com.tsukanix.arcanum.arena;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.spell.BulkEdits;

import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BubbleColumnUpParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * La lave (ou l'eau) d'une carte qui monte par moments, puis redescend. Une montée est toujours annoncée {@link #WARN_TICKS} ticks avant
 * (cloche, message, étincelles là où la lave arrivera). Les hauteurs sont fixes : {@link ArenaPlan#tide()}, l'étape 0 est le repos.
 *
 * <p>Appelable par une partie PVP comme par un raid : {@link #raise}. Les cases atteintes sont calculées une fois : tout l'air relié
 * au lac, comme des vases communicants. La lave ne coule jamais toute seule ({@code FlowingFluidMixin}) : elle est posée puis
 * retirée case par case par {@link BulkEdits}. Pendant une montée, {@link ArenaRepair} sait que ces cases doivent être en lave.
 */
public final class ArenaTide {
	/** Temps entre l'annonce et la première case de lave. */
	public static final int WARN_TICKS = 20 * 6;
	/** Ticks pour monter d'un bloc : on peut toujours la distancer. */
	public static final int RISE_TICKS = 20;
	/** Ticks pour descendre d'un bloc. */
	public static final int FALL_TICKS = 10;

	/** Rayon d'une colonne de bulles qui rend le souffle. */
	public static final double AIR_REACH = 2.6;

	/** En partie PVP : première annonce, puis une annonce à chaque période. */
	static final int FIRST = 20 * 40;
	static final int EVERY = 20 * 70;
	static final int HOLD = 20 * 15;
	private static final int[] PVP_STEPS = { 1, 2, 1, 3 };

	/** Où en est la lave. */
	public enum Phase {
		REST, WARNING, RISING, HIGH, FALLING
	}

	private static final Map<ArenaPlan, Cells> KNOWN = new ConcurrentHashMap<>();

	private final ArenaMap map;
	/** Lave ou eau ({@link ArenaPlan#tideFluid}). */
	private final BlockState fluid;
	private final boolean water;
	private Phase phase = Phase.REST;
	private int step;
	private int timer;
	private int hold;
	/** Y du plus haut bloc de lave voulu en ce moment. */
	private int surface;
	/** Cases déjà en lave, dans l'ordre de {@link Cells#order}. */
	private int filled;
	private boolean working;
	/** Celui qui a demandé la montée affiche ses propres messages. */
	private boolean silent;

	ArenaTide(ArenaMap map) {
		this.map = map;
		this.fluid = map.plan.tideFluid().defaultBlockState();
		this.water = fluid.is(Blocks.WATER);
		this.surface = rest();
	}

	/** La lave de ce monde, ou null si sa carte n'en a pas qui monte. */
	public static @Nullable ArenaTide of(ServerLevel level) {
		ArenaMap map = ArenaMaps.of(level);
		return map == null ? null : map.tide;
	}

	/**
	 * Annonce une montée, puis fait monter la lave jusqu'à {@code step} (1 à 3 pour la Forge), la garde {@code holdTicks} ticks en
	 * haut et la fait redescendre au repos. Pendant une montée, un nouvel appel remplace l'ancien ; vers le bas, sans annonce.
	 *
	 * @return faux si ce monde n'a pas de lave qui monte
	 */
	public static boolean raise(ServerLevel level, int step, int holdTicks) {
		return raise(level, step, holdTicks, false);
	}

	/** {@code silent} : aucun texte jusqu'au retour au repos ; la cloche, les bruits et les étincelles restent. */
	public static boolean raise(ServerLevel level, int step, int holdTicks, boolean silent) {
		ArenaTide tide = of(level);
		if (tide == null) {
			return false;
		}
		tide.silent = silent;
		tide.start(level, Math.clamp(step, 0, tide.map.plan.tide().size() - 1), holdTicks);
		return true;
	}

	/** Fait redescendre la lave tout de suite, jusqu'au repos. */
	public static void lower(ServerLevel level) {
		ArenaTide tide = of(level);
		if (tide != null && tide.phase != Phase.REST) {
			tide.fall(level);
		}
	}

	public Phase phase() {
		return phase;
	}

	/** Étape visée (0 : repos). */
	public int step() {
		return phase == Phase.REST ? 0 : step;
	}

	/** Y du plus haut bloc de lave en ce moment. */
	public int surface() {
		return surface;
	}

	/** Au repos, et toutes les cases rendues. */
	public boolean calm() {
		return phase == Phase.REST && !working;
	}

	private int rest() {
		return map.plan.tide().getFirst();
	}

	private int target() {
		return map.plan.tide().get(step);
	}

	// ------------------------------------------------------------------ déroulement

	private void start(ServerLevel level, int to, int holdTicks) {
		if (to == 0) {
			lower(level);
			return;
		}
		step = to;
		hold = holdTicks;
		timer = 0;
		if (target() > surface) {
			phase = Phase.WARNING;
			announce(level);
		} else {
			phase = target() == surface ? Phase.HIGH : Phase.FALLING;
		}
	}

	private void fall(ServerLevel level) {
		if (phase != Phase.FALLING || step != 0) {
			tell(level, "fall", ChatFormatting.GRAY);
			sound(level, water ? SoundEvents.CONDUIT_DEACTIVATE : SoundEvents.LAVA_EXTINGUISH, 0.7F, 0.5F);
		}
		phase = Phase.FALLING;
		step = 0;
		timer = 0;
	}

	/** Une partie PVP appelle ceci à chaque tick de combat ({@code ticks} depuis le début du combat). */
	void play(ServerLevel level, int ticks) {
		if (ticks >= FIRST && (ticks - FIRST) % EVERY == 0) {
			raise(level, PVP_STEPS[(ticks - FIRST) / EVERY % PVP_STEPS.length], HOLD);
		}
	}

	void tick(ServerLevel level) {
		if (phase == Phase.REST) {
			return;
		}
		timer++;
		switch (phase) {
			case WARNING -> {
				warn(level);
				if (timer >= WARN_TICKS) {
					phase = Phase.RISING;
					timer = 0;
					tell(level, "rise", ChatFormatting.RED);
				}
			}
			case RISING -> {
				if (timer % 30 == 1) {
					sound(level, water ? SoundEvents.GENERIC_SPLASH : SoundEvents.LAVA_POP, 0.9F, 0.5F);
					sound(level, water ? SoundEvents.WATER_AMBIENT : SoundEvents.LAVA_AMBIENT, 1F, 0.6F);
				}
				if (timer % RISE_TICKS == 1) {
					move(level, surface + 1);
				}
				if (surface >= target() && timer % RISE_TICKS == 0) {
					phase = Phase.HIGH;
					timer = 0;
				}
			}
			case HIGH -> {
				if (timer >= hold) {
					fall(level);
				}
			}
			case FALLING -> {
				if (surface <= target()) {
					timer = 0;
					phase = step == 0 ? Phase.REST : Phase.HIGH;
				} else if (timer % FALL_TICKS == 0) {
					move(level, surface - 1);
				}
			}
			default -> {
			}
		}
		if (water) {
			breathe(level);
		}
	}

	/** Les colonnes de bulles de la carte, dès que l'eau passe la tête : s'y tenir, à n'importe quelle hauteur, rend tout son souffle. */
	private void breathe(ServerLevel level) {
		long now = level.getGameTime();
		for (BlockPos spot : map.plan.airSpots()) {
			double deep = surface + 1 - spot.getY();
			if (deep < 2) {
				continue;
			}
			double x = spot.getX() + 0.5;
			double z = spot.getZ() + 0.5;
			if (now % 3 == 0) {
				level.sendParticles(BubbleColumnUpParticleOptions.HALF_POP, true, true, x, spot.getY() + deep / 2, z, 10, 0.55, deep / 4, 0.55, 0.1);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xE8FCFF, 1.8F), true, true, x, spot.getY() + deep / 2, z, 4, 0.5, deep / 4, 0.5, 0.01);
			}
			if (now % 6 == 0) { // l'anneau du sol, et le bouillon que l'on voit d'en haut
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0x7FE4FF, 1.4F), new Vec3(x, spot.getY() + 0.15, z), new Vec3(0, 1, 0), AIR_REACH, 18, now * 0.03);
				level.sendParticles(ParticleTypes.SPLASH, true, true, x, surface + 1.05, z, 8, 0.7, 0.05, 0.7, 0.05);
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0x7FE4FF, 2.2F), new Vec3(x, surface + 1.1, z), new Vec3(0, 1, 0), AIR_REACH, 14, now * -0.03);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xE8FCFF, 2.6F), true, true, x, surface + 1.2, z, 4, 0.6, 0.1, 0.6, 0.01);
			}
			if (now % 40 == 0) {
				level.playSound(null, x, spot.getY() + 1, z, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 1.2F, 1);
			}
			for (ServerPlayer p : level.players()) {
				if (p.isAlive() && !p.isSpectator() && Math.hypot(p.getX() - x, p.getZ() - z) < AIR_REACH && p.getY() > spot.getY() - 1 && p.getY() < surface + 1) {
					if (p.getAirSupply() < p.getMaxAirSupply() / 2) {
						level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.PLAYERS, 1, 1.2F);
					}
					p.setAirSupply(p.getMaxAirSupply());
				}
			}
		}
	}

	/** Tout oublier : la carte se vide ou va être remise à neuf. */
	void reset() {
		phase = Phase.REST;
		step = 0;
		surface = rest();
		filled = 0;
	}

	// ------------------------------------------------------------------ blocs

	/** Cette case, vide sur le plan, doit-elle être en lave en ce moment ? */
	boolean covers(int x, int y, int z) {
		return surface > rest() && y <= surface && cells().from(x, y, z) <= surface;
	}

	BlockState fluid() {
		return fluid;
	}

	private Cells cells() {
		return KNOWN.computeIfAbsent(map.plan, Cells::new);
	}

	/** À faire hors du fil du serveur, avec le calcul du plan. */
	void ready() {
		cells();
	}

	/** Y de la surface à partir de laquelle cette case est noyée ; {@link Integer#MAX_VALUE} : jamais. */
	int floodedFrom(BlockPos p) {
		return cells().from(p.getX(), p.getY(), p.getZ());
	}

	private void move(ServerLevel level, int to) {
		surface = to;
		if (!working) {
			working = true;
			BulkEdits.submit(deadline -> work(level, deadline));
		}
	}

	private boolean work(ServerLevel level, long deadline) {
		Cells cells = cells();
		int goal = cells.count(surface);
		LevelChunk chunk = null;
		long key = Long.MIN_VALUE;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		map.repair.quiet(true);
		try {
			for (int n = 0; filled != goal; n++) {
				if ((n & 31) == 31 && System.nanoTime() >= deadline) {
					return false;
				}
				boolean up = filled < goal;
				cells.where(cells.order[up ? filled : filled - 1], p);
				filled += up ? 1 : -1;
				long k = ChunkPos.pack(p.getX() >> 4, p.getZ() >> 4);
				if (k != key) {
					key = k;
					chunk = level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
				}
				if (chunk == null) {
					continue; // pas chargé : la réparation s'en chargera
				}
				BlockState now = chunk.getBlockState(p);
				if (up ? now.isAir() : now.is(fluid.getBlock())) {
					level.setBlock(p, up ? fluid : Blocks.AIR.defaultBlockState(), BulkEdits.FLAGS);
				}
			}
		} finally {
			map.repair.quiet(false);
		}
		working = false;
		return true;
	}

	// ------------------------------------------------------------------ annonce

	private void announce(ServerLevel level) {
		if (silent) {
			return;
		}
		Component text = Component.translatable((water ? "message.arcanum.flood." : "message.arcanum.tide.") + "warn." + step).withStyle(ChatFormatting.GOLD);
		Component title = Component.translatable((water ? "message.arcanum.flood." : "message.arcanum.tide.") + "title").withStyle(ChatFormatting.RED);
		for (ServerPlayer p : level.players()) {
			p.connection.send(new ClientboundSetTitlesAnimationPacket(4, 50, 12));
			p.connection.send(new ClientboundSetSubtitleTextPacket(text));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
		}
	}

	private void warn(ServerLevel level) {
		if (timer % 40 == 1) {
			sound(level, SoundEvents.BELL_BLOCK, 1F, 0.5F);
			sound(level, water ? SoundEvents.WATER_AMBIENT : SoundEvents.LAVA_AMBIENT, 1F, 0.5F);
		}
		if (timer % 20 == 1 && !silent) {
			Component left = Component.translatable((water ? "message.arcanum.flood." : "message.arcanum.tide.") + "soon", (WARN_TICKS - timer + 20) / 20).withStyle(ChatFormatting.GOLD);
			level.players().forEach(p -> p.sendSystemMessage(left, true));
		}
		// étincelles sur le bord de la future surface
		Cells cells = cells();
		int from = cells.count(target() - 1);
		int size = cells.count(target()) - from;
		if (size <= 0 || timer % 4 != 0) {
			return;
		}
		var options = ArcanumParticles.of(ArcanumParticles.GLOW, water ? 0x6AD0F0 : 0xFF7A20, 1.6F);
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (ServerPlayer player : level.players()) { // autour de chacun, visibles de loin
			int left = 40;
			for (int i = 0; i < 400 && left > 0; i++) {
				cells.where(cells.order[from + level.getRandom().nextInt(size)], p);
				if (player.distanceToSqr(p.getX(), p.getY(), p.getZ()) < 48 * 48) {
					level.sendParticles(player, options, true, true, p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5, 1, 0.3, 0.05, 0.3, 0.01);
					left--;
				}
			}
		}
	}

	private void tell(ServerLevel level, String key, ChatFormatting color) {
		if (silent) {
			return;
		}
		Component text = Component.translatable((water ? "message.arcanum.flood." : "message.arcanum.tide.") + key).withStyle(color);
		level.players().forEach(p -> p.sendSystemMessage(text, true));
	}

	private static void sound(ServerLevel level, SoundEvent sound, float volume, float pitch) {
		for (ServerPlayer p : level.players()) {
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
				SoundSource.BLOCKS, p.getX(), p.getY() + 4, p.getZ(), volume, pitch, level.getRandom().nextLong()));
		}
	}

	// ------------------------------------------------------------------ vases communicants

	/** Toutes les cases que la lave peut prendre, rangées par hauteur d'arrivée puis par tronçon. */
	private static final class Cells {
		private static final int[][] SIDES = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
		private final int y0;
		private final int tall;
		private int cx0 = Integer.MAX_VALUE;
		private int cz0 = Integer.MAX_VALUE;
		private int across;
		private int deep;
		/** Hauteur de surface qui noie la case, comptée depuis {@link #y0}, plus un ; 0 : jamais. */
		private final byte[] flood;
		final int[] order;
		/** Nombre de cases noyées pour chaque hauteur de surface. */
		private final int[] counts;
		private final int rest;

		Cells(ArenaPlan plan) {
			List<Integer> steps = plan.tide();
			rest = steps.getFirst();
			y0 = plan.minY();
			tall = steps.getLast() - y0 + 1;
			int cx1 = Integer.MIN_VALUE;
			int cz1 = Integer.MIN_VALUE;
			for (ChunkPos p : plan.chunks()) {
				cx0 = Math.min(cx0, p.x());
				cz0 = Math.min(cz0, p.z());
				cx1 = Math.max(cx1, p.x());
				cz1 = Math.max(cz1, p.z());
			}
			across = cx1 - cx0 + 1;
			deep = cz1 - cz0 + 1;
			flood = new byte[across * deep * tall * 256];
			counts = new int[tall];
			IntArrayList[] queue = new IntArrayList[tall];
			Arrays.setAll(queue, i -> new IntArrayList());
			BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
			IntArrayList lake = new IntArrayList();
			for (int x = cx0 << 4; x < cx0 + across << 4; x++) {
				for (int z = cz0 << 4; z < cz0 + deep << 4; z++) {
					if (plan.at(x, rest, z) == plan.tideFluid().defaultBlockState()) {
						lake.add(index(x, rest, z));
					}
				}
			}
			for (int i = 0; i < lake.size(); i++) {
				where(lake.getInt(i), p);
				spread(plan, p, rest - y0, queue);
			}
			IntArrayList all = new IntArrayList();
			for (int f = 0; f < tall; f++) {
				for (int i = 0; i < queue[f].size(); i++) { // la file grandit pendant le parcours
					where(queue[f].getInt(i), p);
					spread(plan, p, f, queue);
				}
				int[] layer = queue[f].toIntArray();
				Arrays.sort(layer);
				all.addElements(all.size(), layer);
				counts[f] = all.size();
			}
			order = all.toIntArray();
		}

		private void spread(ArenaPlan plan, BlockPos p, int f, IntArrayList[] queue) {
			for (int[] s : SIDES) {
				int x = p.getX() + s[0];
				int y = p.getY() + s[1];
				int z = p.getZ() + s[2];
				int i = index(x, y, z);
				if (i < 0 || flood[i] != 0 || !plan.at(x, y, z).isAir()) {
					continue;
				}
				int at = Math.max(f, y - y0);
				flood[i] = (byte) (at + 1);
				queue[at].add(i);
			}
		}

		private int index(int x, int y, int z) {
			int cx = (x >> 4) - cx0;
			int cz = (z >> 4) - cz0;
			int h = y - y0;
			return cx < 0 || cx >= across || cz < 0 || cz >= deep || h < 0 || h >= tall ? -1 : ((cx * deep + cz) * tall + h) << 8 | (z & 15) << 4 | x & 15;
		}

		void where(int i, BlockPos.MutableBlockPos out) {
			int h = i >> 8;
			int c = h / tall;
			out.set((c / deep + cx0 << 4) + (i & 15), y0 + h % tall, (c % deep + cz0 << 4) + (i >> 4 & 15));
		}

		int from(int x, int y, int z) {
			int i = index(x, y, z);
			return i < 0 || flood[i] == 0 ? Integer.MAX_VALUE : flood[i] - 1 + y0;
		}

		int count(int surface) {
			return surface <= rest ? 0 : counts[Math.min(surface - y0, tall - 1)];
		}
	}
}
