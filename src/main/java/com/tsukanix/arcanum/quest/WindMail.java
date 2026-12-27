package com.tsukanix.arcanum.quest;

import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.creature.WorldCreature;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.progress.Adventure;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * La cour des Lettres, aux Hautes-Brises. Une Pierre-plume montrée à la rose des vents réveille le vent entre quatre perchoirs. Il ne
 * souffle pas toujours : la manche à air de chaque perchoir dit quand sauter. Le deuxième vent fait semblant, le troisième change de sens.
 * On ne se blesse jamais ici : le pré rattrape.
 */
public final class WindMail {
	/** Vents entre les perchoirs. */
	public static final int WINDS = 3;
	public static final int BACK = -1;
	public static final int CALM = 0;
	public static final int FEINT = 1;
	public static final int BLOW = 2;
	/** Pour chaque vent, une suite de (ce qu'il fait, combien de ticks). */
	private static final int[][] SCORE = {
		{CALM, 56, BLOW, 54},
		{CALM, 40, FEINT, 16, CALM, 26, BLOW, 50},
		{CALM, 34, BACK, 44, CALM, 34, BLOW, 50}};

	private static final double YARD = 24;
	private static final double SEEN = 48;
	private static final double SPEED = 0.62;
	/** Un perchoir va jusque-là, depuis son milieu. */
	private static final double EDGE = 3.5;
	/** Sans personne pendant ce temps, le vent retombe. */
	private static final int LEFT_ALONE = 600;
	private static final int SOCK = 4;
	/** À la fin, les feuilles s'envolent par vagues : combien à la fois, combien de vagues, et l'écart en ticks. */
	private static final int SHEETS = 36;
	private static final int WAVES = 4;
	private static final int WAVE = 14;

	private static boolean awake;
	private static int clock;
	private static int alone;
	private static int flock;
	/** Ce que montrent les trois manches. */
	private static final int[] SHOWN = new int[WINDS];
	/** Ceux que le vent porte : il ne lâche personne en chemin. */
	private static final Map<UUID, Integer> CARRIED = new HashMap<>();
	/** Le plus haut perchoir où chacun a déjà laissé ses lettres. */
	private static final Map<UUID, Integer> SERVED = new HashMap<>();

	private WindMail() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer p) || !Hautaccord.guards(level, hit.getBlockPos())) {
				return InteractionResult.PASS;
			}
			return touch(p, (ServerLevel) level, hand, hit.getBlockPos());
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (Hautaccord.exists() && Adventure.on(server)) {
				tick(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (awake) {
				sleep(server.overworld()); // les manches retombent avant la sauvegarde
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> forget());
	}

	private static void forget() {
		awake = false;
		clock = alone = flock = 0;
		CARRIED.clear();
		SERVED.clear();
		java.util.Arrays.fill(SHOWN, CALM);
	}

	private static BlockPos perch(int i) {
		return Hautaccord.spot("perchoir_" + i);
	}

	/** Le sens de ce vent, d'un perchoir au suivant. */
	private static Vec3 way(int wind) {
		BlockPos a = perch(wind);
		BlockPos b = perch(wind + 1);
		return new Vec3(Integer.signum(b.getX() - a.getX()), 0, Integer.signum(b.getZ() - a.getZ()));
	}

	/** Ce que fait ce vent à cet instant. */
	public static int state(int wind, int time) {
		int[] score = SCORE[wind];
		int all = 0;
		for (int i = 1; i < score.length; i += 2) {
			all += score[i];
		}
		int t = time % all;
		for (int i = 0; i < score.length; i += 2) {
			t -= score[i + 1];
			if (t < 0) {
				return score[i];
			}
		}
		return CALM;
	}

	private static InteractionResult touch(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		BlockPos rose = Hautaccord.spot("rose");
		if (!pos.equals(rose) && !pos.equals(rose.above())) {
			return InteractionResult.PASS;
		}
		QuestStep now = Quests.current(p, QuestStep.Line.BRISES);
		if (hand != InteractionHand.MAIN_HAND || awake || now == QuestStep.ISAUT || now == QuestStep.PLUMESTONE) {
			return InteractionResult.SUCCESS_SERVER;
		}
		if (!p.getMainHandItem().is(WorldOre.PLUMESTONE.gem())) {
			say(p, "needs", ChatFormatting.GOLD);
			return InteractionResult.SUCCESS_SERVER;
		}
		wake(level, rose); // la pierre n'est pas prise : elle ne fait que montrer le chemin
		say(p, "wakes", ChatFormatting.AQUA);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static void wake(ServerLevel level, BlockPos rose) {
		forget();
		awake = true;
		level.playSound(null, rose, SoundEvents.BREEZE_INHALE, SoundSource.BLOCKS, 2, 0.6F);
		level.playSound(null, rose, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2, 1.2F);
		level.sendParticles(SoftParticles.CLOUD, rose.getX() + 0.5, rose.getY() + 1.5, rose.getZ() + 0.5, 40, 1, 0.6, 1, 0.12);
	}

	private static void sleep(ServerLevel level) {
		for (int i = 0; i < WINDS; i++) {
			show(level, i, CALM);
		}
		forget();
	}

	private static void tick(ServerLevel level) {
		Vec3 mid = Vec3.atBottomCenterOf(perch(0)).add(Vec3.atBottomCenterOf(perch(2))).scale(0.5);
		boolean near = false;
		for (ServerPlayer p : level.players()) {
			double far = p.position().subtract(mid).horizontalDistance();
			near |= far < SEEN;
			if (far < YARD && !p.onGround() && p.getY() > Hautaccord.ground()) {
				p.resetFallDistance(); // le pré rattrape toujours
			}
		}
		if (!awake) {
			return;
		}
		alone = near ? 0 : alone + 1;
		if (alone > LEFT_ALONE) {
			sleep(level);
			return;
		}
		if (!near) {
			return;
		}
		clock++;
		if (flock > 0 && flock-- % WAVE == 0) {
			sheets(level);
		}
		for (int i = 0; i < WINDS; i++) {
			int state = state(i, clock);
			if (state != SHOWN[i]) {
				show(level, i, state);
				gust(level, i, state);
			}
			if (state != CALM && clock % 3 == 0) {
				streaks(level, i, state);
			}
		}
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (!p.isSpectator() && !p.getAbilities().flying && p.position().subtract(mid).horizontalDistance() < YARD) {
				blow(level, p);
			}
		}
	}

	/** Pousse ce joueur s'il a sauté dans un vent, et note où il se pose. */
	private static void blow(ServerLevel level, ServerPlayer p) {
		if (p.onGround()) {
			CARRIED.remove(p.getUUID());
			for (int i = 1; i <= WINDS; i++) {
				if (p.position().subtract(Vec3.atBottomCenterOf(perch(i))).horizontalDistance() < EDGE && Math.abs(p.getY() - perch(i).getY()) < 1.2) {
					deliver(level, p, i);
				}
			}
			return;
		}
		for (int i = 0; i < WINDS; i++) {
			Vec3 way = way(i);
			Vec3 from = Vec3.atBottomCenterOf(perch(i));
			Vec3 gap = p.position().subtract(from);
			double all = Vec3.atBottomCenterOf(perch(i + 1)).subtract(from).horizontalDistance();
			double far = gap.x * way.x + gap.z * way.z;
			double side = Math.abs(gap.x * way.z - gap.z * way.x);
			double rise = perch(i + 1).getY() - perch(i).getY();
			boolean held = CARRIED.getOrDefault(p.getUUID(), -1) == i;
			int state = held ? BLOW : state(i, clock);
			if (state == CALM || side > 2.6 || far < EDGE - 0.4 || far > all - (held ? 1.5 : EDGE) || gap.y < -1.5 || gap.y > rise + 4) {
				if (held) {
					CARRIED.remove(p.getUUID());
					if (far > all - 3) { // arrivé : le vent le pose au lieu de le jeter plus loin
						p.setDeltaMovement(way.x * 0.08, -0.1, way.z * 0.08);
						p.connection.send(new ClientboundSetEntityMotionPacket(p));
					}
				}
				continue;
			}
			double high = rise * Math.min(1, far / (all - EDGE)) + 1.1;
			if (state == BLOW) {
				CARRIED.put(p.getUUID(), i);
			}
			Vec3 in = from.add(way.scale(far)).subtract(p.position()).multiply(0.15, 0, 0.15); // vers le milieu du courant
			double speed = state == BLOW ? SPEED : state == FEINT ? 0.2 : -SPEED * 0.8;
			double up = state == FEINT ? p.getDeltaMovement().y : Math.clamp((high - gap.y) * 0.25, -0.2, 0.4);
			p.setDeltaMovement(way.x * speed + in.x, up, way.z * speed + in.z);
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
			return;
		}
	}

	/** Les lettres de ce perchoir sont arrivées. Au dernier, toutes celles de la ville s'envolent. */
	private static void deliver(ServerLevel level, ServerPlayer p, int perch) {
		if (Quests.current(p, QuestStep.Line.BRISES) != QuestStep.MAIL || SERVED.getOrDefault(p.getUUID(), 0) >= perch) {
			return;
		}
		SERVED.put(p.getUUID(), perch);
		BlockPos at = perch(perch);
		level.playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.5F, 0.8F);
		level.playSound(null, at, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.2F, 0.8F + perch * 0.2F);
		paper(level, Vec3.atCenterOf(at).add(0, 1, 0), 16, 0.6);
		say(p, "perch." + perch, ChatFormatting.AQUA);
		if (perch < WINDS) {
			return;
		}
		for (int i = 0; i <= WINDS; i++) {
			paper(level, Vec3.atCenterOf(perch(i)).add(0, 2, 0), 60, 3);
		}
		flock = WAVES * WAVE;
		level.playSound(null, at, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.BLOCKS, 2, 0.6F);
		level.playSound(null, at, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6F, 0.7F);
		Quests.event(p, QuestStep.MAIL);
	}

	/** De grandes feuilles, par vagues : elles montent de partout et passent au-dessus des toits. */
	private static void sheets(ServerLevel level) {
		FxScope sky = new FxScope(level, null).allowUpTo(SHEETS);
		for (int i = 0; i < SHEETS; i++) {
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			double far = 5 + level.getRandom().nextDouble() * 9;
			Vec3 from = Vec3.atCenterOf(perch(i % (WINDS + 1))).add(Math.cos(a) * far, level.getRandom().nextDouble() * 5 - 3, Math.sin(a) * far);
			sky.debrisThrown(Blocks.CARPET.white().defaultBlockState(), from, new Vec3(Math.cos(a) * 0.1, 0.35 + level.getRandom().nextDouble() * 0.45, Math.sin(a) * 0.1), 50, 0.5F);
		}
	}

	private static void paper(ServerLevel level, Vec3 at, int count, double wide) {
		for (int i = 0; i < count; i++) {
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), at.x + Math.cos(a) * wide * level.getRandom().nextDouble(), at.y, at.z + Math.sin(a) * wide * level.getRandom().nextDouble(), 0,
				Math.cos(a) * 0.25, 0.5 + level.getRandom().nextDouble() * 0.5, Math.sin(a) * 0.25, 1);
		}
	}

	// ------------------------------------------------------------------ ce qu'on voit du vent

	/** Le n-ième morceau de la manche : pendante, levée dans le vent, à peine soulevée, ou levée à l'envers. */
	public static BlockPos cloth(BlockPos top, Vec3 way, int state, int n) {
		int along = state == BLOW ? 1 + n : state == BACK ? -1 - n : state == FEINT ? 1 + Math.min(n, 1) : 1;
		int down = state == CALM ? n : state == FEINT ? Math.max(0, n - 1) : 0;
		return top.offset((int) way.x * along, -down, (int) way.z * along);
	}

	private static void show(ServerLevel level, int wind, int state) {
		BlockPos top = Hautaccord.spot("manche_" + wind);
		Vec3 way = way(wind);
		int was = SHOWN[wind];
		SHOWN[wind] = state;
		if (!level.isLoaded(top)) {
			return;
		}
		Hautaccord.work(() -> {
			for (int s : new int[] {was, state}) {
				for (int n = 0; n < SOCK; n++) {
					BlockPos at = cloth(top, way, s, n);
					BlockState is = level.getBlockState(at);
					BlockState cloth = (n % 2 == 0 ? Blocks.WOOL.red() : Blocks.WOOL.white()).defaultBlockState();
					boolean wool = is.is(Blocks.WOOL.red()) || is.is(Blocks.WOOL.white());
					if (s == state ? is.isAir() || wool : wool) {
						level.setBlock(at, s == state ? cloth : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
		});
	}

	private static void gust(ServerLevel level, int wind, int state) {
		BlockPos top = Hautaccord.spot("manche_" + wind);
		level.playSound(null, top, WorldCreature.block(SoundEvents.WOOL.placeSound()), SoundSource.BLOCKS, 1.4F, state == CALM ? 0.6F : 1.1F);
		if (state != CALM) {
			level.playSound(null, top, SoundEvents.PHANTOM_FLAP, SoundSource.BLOCKS, state == FEINT ? 0.8F : 1.8F, state == BACK ? 0.5F : 0.8F);
		}
	}

	/** Des filets de vent dans le couloir, dans le sens où il pousse. */
	private static void streaks(ServerLevel level, int wind, int state) {
		Vec3 way = way(wind);
		Vec3 from = Vec3.atBottomCenterOf(perch(wind));
		Vec3 gap = Vec3.atBottomCenterOf(perch(wind + 1)).subtract(from);
		double all = gap.horizontalDistance();
		for (int i = 0; i < (state == FEINT ? 1 : 3); i++) {
			double far = EDGE + level.getRandom().nextDouble() * (all - EDGE * 2);
			double side = level.getRandom().nextDouble() * 4 - 2;
			double push = state == BLOW ? 0.7 : state == FEINT ? 0.15 : -0.6;
			level.sendParticles(ParticleTypes.CLOUD, from.x + way.x * far + way.z * side, from.y + gap.y * far / all + level.getRandom().nextDouble() * 2.5, from.z + way.z * far + way.x * side, 0, way.x * push, 0.02, way.z * push, 1);
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.mail." + key).withStyle(color));
	}

	/** Le vent est-il levé ? Pour les essais. */
	public static boolean awake() {
		return awake;
	}

	/** Ce que montre cette manche en ce moment. Pour les essais. */
	public static int shown(int wind) {
		return SHOWN[wind];
	}
}
