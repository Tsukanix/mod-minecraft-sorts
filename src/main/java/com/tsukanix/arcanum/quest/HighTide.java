package com.tsukanix.arcanum.quest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.mojang.math.Transformation;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.ore.WorldOre;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * La cour de Firmin, rue d'Ondelune. Une Perle de marée dans le bénitier, et la mer revient : il faut monter six meubles au balcon avant
 * qu'elle ne les prenne. Par l'escalier, on n'en sauve que deux. Posés dans la barque, ils montent tout seuls, avec l'eau.
 */
public final class HighTide {
	public static final int GOODS = 6;
	/** Étages d'eau, du fond au balcon. */
	static final int LEVELS = 6;
	/** Le premier étage laisse les pieds au sec un moment ; au deuxième, ce qui traîne est emporté. */
	private static final int FIRST = 160;
	private static final int SECOND = 520;
	private static final int THEN = 90;
	/** Temps laissé en haut pour poser ce qu'on porte encore. */
	private static final int GRACE = 160;
	/** La mer reste un moment, puis s'en va. */
	private static final int STAY = 1200;
	private static final int EBB = 12;
	private static final double NEAR = 26;
	private static final String TAG = "arcanum.high_tide";

	private enum Phase { LOW, RISING, FULL, SONG, EBBING }

	private enum At { FLOOR, HELD, BOAT, HOME, LOST }

	private static Phase phase = Phase.LOW;
	private static int clock;
	private static int level;
	/** Perles à rendre si l'on échoue. */
	private static @Nullable UUID giver;
	private static final At[] GOOD = new At[GOODS];
	private static final UUID[] HOLDER = new UUID[GOODS];
	private static final Display.BlockDisplay[] SHOWN = new Display.BlockDisplay[GOODS];
	private static final BlockState[] LOOK = new BlockState[GOODS];
	private static @Nullable Boat boat;
	private static boolean ready;

	private HighTide() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, l, hand, hit) -> {
			if (l.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer p) || !Hautaccord.guards(l, hit.getBlockPos())) {
				return InteractionResult.PASS;
			}
			return touch(p, (ServerLevel) l, hand, hit.getBlockPos());
		});
		UseEntityCallback.EVENT.register((player, l, hand, entity, hit) -> {
			if (!entity.entityTags().contains(TAG)) {
				return InteractionResult.PASS;
			}
			if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer p) {
				load(p);
			}
			return InteractionResult.SUCCESS;
		});
		AttackEntityCallback.EVENT.register((player, l, hand, entity, hit) -> entity.entityTags().contains(TAG) ? InteractionResult.FAIL : InteractionResult.PASS);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (Hautaccord.exists() && (phase != Phase.LOW || server.getTickCount() % 20 == 0)) {
				tick(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> { // on ne laisse ni eau, ni meuble en l'air dans la partie enregistrée
			if (ready && Hautaccord.exists() && phase != Phase.LOW) {
				low(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			phase = Phase.LOW;
			ready = false;
			boat = null;
			clock = level = 0;
			giver = null;
			Arrays.fill(SHOWN, null);
		});
	}

	// ------------------------------------------------------------------ les lieux

	private static BlockPos spot(String name) {
		return Hautaccord.spot(name);
	}

	/** Toute la cour, du fond au ras du balcon. */
	private static AABB court() {
		return AABB.encapsulatingFullBlocks(spot("cour_a"), spot("cour_b"));
	}

	private static BlockPos floor(int i) {
		return spot("meuble_" + i);
	}

	private static Vec3 mooring() {
		double up = level == 0 ? 0 : level - 0.45;
		if (phase == Phase.RISING && level > 0) { // elle monte sans à-coups, entre deux étages
			up += Math.clamp(clock / 30.0, 0, 1) - 1;
			up = Math.max(up, 0);
		} else if (phase == Phase.EBBING) {
			up = Math.max(0, up - clock / (double) EBB);
		}
		return Vec3.atBottomCenterOf(spot("barque")).add(0, up, 0);
	}

	private static boolean near(Entity e) {
		return e.position().distanceToSqr(Vec3.atCenterOf(spot("barque"))) < NEAR * NEAR;
	}

	// ------------------------------------------------------------------ marée basse

	/** La cour comme Firmin la laisse chaque matin : sèche, la barque au fond, les meubles en bas. */
	private static void low(ServerLevel l) {
		Hautaccord.work(() -> {
			for (int y = LEVELS; y > 0; y--) {
				water(l, y, false);
			}
			for (int i = 0; i < GOODS; i++) {
				BlockState look = LOOK[i];
				if (look != null) {
					l.setBlock(floor(i), look, Block.UPDATE_ALL);
					clear(l, spot("etage_" + i), look);
				}
			}
		});
		l.getEntities((Entity) null, court().inflate(3, 4, 3), e -> e.entityTags().contains(TAG)).forEach(Entity::discard);
		Arrays.fill(SHOWN, null);
		Arrays.fill(GOOD, At.FLOOR);
		Arrays.fill(HOLDER, null);
		phase = Phase.LOW;
		clock = level = 0;
		giver = null;
		boat = new Boat(EntityTypes.SPRUCE_BOAT, l, () -> Items.SPRUCE_BOAT);
		boat.addTag(TAG);
		boat.setPermanentlyInvulnerable(true);
		boat.setNoGravity(true);
		boat.setPos(mooring());
		BlockPos inland = spot("balcon").subtract(spot("barque"));
		boat.setYRot(Math.abs(inland.getX()) > Math.abs(inland.getZ()) ? 0 : 90); // en travers de la cour
		l.addFreshEntity(boat);
	}

	private static void clear(ServerLevel l, BlockPos at, BlockState look) {
		if (l.getBlockState(at).is(look.getBlock())) {
			l.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	/** Un étage d'eau vient ou s'en va. Les murs, l'escalier et les arcades restent ce qu'ils sont. */
	private static void water(ServerLevel l, int n, boolean come) {
		BlockPos a = spot("cour_a");
		BlockPos b = spot("cour_b");
		int y = a.getY() + n - 1;
		BlockState sea = Blocks.WATER.defaultBlockState();
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(a.getX(), y, a.getZ()), new BlockPos(b.getX(), y, b.getZ()))) {
			BlockState is = l.getBlockState(p);
			if (come ? is.isAir() : is.is(Blocks.WATER)) {
				l.setBlock(p, come ? sea : Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			} else if (is.getValueOrElse(BlockStateProperties.WATERLOGGED, come) != come) { // une marche, une lanterne : elles gardaient l'eau
				l.setBlock(p, is.setValue(BlockStateProperties.WATERLOGGED, come), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
	}

	// ------------------------------------------------------------------ jouer

	private static InteractionResult touch(ServerPlayer p, ServerLevel l, InteractionHand hand, BlockPos pos) {
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (pos.equals(spot("perle"))) {
			if (main) {
				pearl(p, l);
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		for (int i = 0; i < GOODS; i++) {
			if (pos.equals(floor(i))) {
				if (main) {
					take(p, l, i);
				}
				return InteractionResult.SUCCESS_SERVER;
			}
			if (pos.equals(spot("etage_" + i))) {
				return InteractionResult.SUCCESS_SERVER;
			}
		}
		return InteractionResult.PASS;
	}

	private static void pearl(ServerPlayer p, ServerLevel l) {
		if (Quests.current(p, QuestStep.Line.ONDELUNE) != QuestStep.HIGH_TIDE) {
			say(p, Quests.passed(p, QuestStep.HIGH_TIDE) ? "over" : "wait", ChatFormatting.GRAY);
			return;
		}
		if (phase != Phase.LOW) {
			say(p, "coming", ChatFormatting.AQUA);
			return;
		}
		ItemStack held = p.getMainHandItem();
		if (!held.is(WorldOre.TIDE_PEARL.gem())) {
			say(p, "needs", ChatFormatting.GOLD);
			return;
		}
		held.consume(1, p);
		start(l);
		giver = p.getUUID();
	}

	/** La mer a entendu. */
	static void start(ServerLevel l) {
		if (!ready) {
			prepare(l);
		}
		phase = Phase.RISING;
		clock = level = 0;
		l.playSound(null, spot("perle"), SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 2, 0.8F);
		l.playSound(null, spot("balcon"), SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 2, 0.7F);
		all(l, "coming", ChatFormatting.AQUA);
	}

	private static int holding(ServerPlayer p) {
		for (int i = 0; i < GOODS; i++) {
			if (GOOD[i] == At.HELD && p.getUUID().equals(HOLDER[i])) {
				return i;
			}
		}
		return -1;
	}

	private static Component name(int i) {
		return Component.translatable("message.arcanum.tide.good." + i);
	}

	private static void take(ServerPlayer p, ServerLevel l, int i) {
		if (phase != Phase.RISING || GOOD[i] != At.FLOOR) {
			say(p, "dry", ChatFormatting.GRAY);
			return;
		}
		if (holding(p) >= 0) {
			say(p, "one", ChatFormatting.GOLD);
			return;
		}
		GOOD[i] = At.HELD;
		HOLDER[i] = p.getUUID();
		Hautaccord.work(() -> clear(l, floor(i), LOOK[i]));
		show(l, i, p.position().add(0, 2.1, 0));
		p.sendOverlayMessage(Component.translatable("message.arcanum.tide.take", name(i)).withStyle(ChatFormatting.GREEN));
		l.playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 0.7F);
	}

	private static void load(ServerPlayer p) {
		int i = holding(p);
		if (i < 0) {
			say(p, phase == Phase.RISING ? "boat" : "boat_dry", ChatFormatting.GRAY);
			return;
		}
		GOOD[i] = At.BOAT;
		p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_FRAME_PLACE, SoundSource.BLOCKS, 1, 0.8F);
		p.sendOverlayMessage(Component.translatable("message.arcanum.tide.load", name(i), count(At.BOAT), GOODS).withStyle(ChatFormatting.GREEN));
	}

	private static int count(At where) {
		return (int) Arrays.stream(GOOD).filter(g -> g == where).count();
	}

	private static void show(ServerLevel l, int i, Vec3 at) {
		Display.BlockDisplay d = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, l);
		d.setBlockState(LOOK[i]);
		d.setTransformation(new Transformation(new Vector3f(-0.25F, 0, -0.25F), new Quaternionf(), new Vector3f(0.5F), new Quaternionf()));
		d.setPosRotInterpolationDuration(2);
		d.addTag(TAG);
		d.setPos(at);
		l.addFreshEntity(d);
		SHOWN[i] = d;
	}

	// ------------------------------------------------------------------ le temps

	private static void prepare(ServerLevel l) {
		for (int i = 0; i < GOODS; i++) {
			BlockState is = l.getBlockState(floor(i));
			if (LOOK[i] == null && !is.isAir() && !is.is(Blocks.WATER)) {
				LOOK[i] = is;
			}
			if (LOOK[i] == null) { // un arrêt brutal pendant la marée : il est resté en haut, ou la mer l'a pris
				BlockState up = l.getBlockState(spot("etage_" + i));
				LOOK[i] = up.isAir() || up.is(Blocks.WATER) ? Blocks.BARREL.defaultBlockState() : up;
			}
		}
		low(l);
		ready = true;
	}

	private static void tick(ServerLevel l) {
		if (phase == Phase.LOW) {
			if ((!ready || boat == null || boat.isRemoved()) && l.isLoaded(spot("cour_a")) && l.isLoaded(spot("cour_b")) && l.players().stream().anyMatch(HighTide::near)) {
				prepare(l);
			}
			return;
		}
		clock++;
		switch (phase) {
			case RISING -> rise(l);
			case FULL -> {
				if (count(At.HELD) == 0 || clock > GRACE) {
					settle(l);
				}
			}
			case SONG -> sing(l);
			case EBBING -> {
				if (clock >= EBB) {
					clock = 0;
					int n = level--;
					Hautaccord.work(() -> water(l, n, false));
					if (level == 0) {
						low(l);
						return;
					}
				}
			}
			default -> { }
		}
		carry(l);
	}

	private static void rise(ServerLevel l) {
		if (clock == FIRST - 60 && level == 0) {
			l.playSound(null, spot("barque"), SoundEvents.AMBIENT_UNDERWATER_ENTER, SoundSource.BLOCKS, 2, 0.6F);
		}
		if (clock % 5 == 0) {
			Vec3 c = court().getCenter();
			l.sendParticles(ParticleTypes.SPLASH, c.x, spot("cour_a").getY() + level + 0.1, c.z, 30, 6, 0, 6, 0);
		}
		if (clock < (level == 0 ? FIRST : level == 1 ? SECOND - FIRST : THEN)) {
			return;
		}
		clock = 0;
		level++;
		if (level == 2) {
			sweep(l);
		}
		Hautaccord.work(() -> water(l, level, true));
		l.playSound(null, spot("barque").above(level), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.BLOCKS, 1.6F, 0.5F + level * 0.05F);
		if (level == 1) {
			all(l, "feet", ChatFormatting.AQUA);
		} else if (level == LEVELS) {
			phase = Phase.FULL;
		}
	}

	/** Ce qui traîne en bas part avec la mer. */
	private static void sweep(ServerLevel l) {
		for (int i = 0; i < GOODS; i++) {
			if (GOOD[i] == At.FLOOR) {
				int good = i;
				GOOD[i] = At.LOST;
				Hautaccord.work(() -> clear(l, floor(good), LOOK[good]));
				Vec3 at = Vec3.atCenterOf(floor(i));
				l.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 20, 0.4, 0.4, 0.4, 0.05);
				for (ServerPlayer p : l.players()) {
					if (near(p)) {
						p.sendSystemMessage(Component.translatable("message.arcanum.tide.lost", name(i)).withStyle(ChatFormatting.GRAY));
					}
				}
			}
		}
	}

	/** Les meubles suivent qui les porte, et la barque suit l'eau. */
	private static void carry(ServerLevel l) {
		Vec3 at = mooring();
		if (boat != null && !boat.isRemoved()) {
			boat.setPos(at);
			boat.setDeltaMovement(Vec3.ZERO);
		}
		float yaw = boat == null ? 0 : (float) Math.toRadians(boat.getYRot());
		BlockPos balcony = spot("balcon");
		for (int i = 0; i < GOODS; i++) {
			if (GOOD[i] == At.HELD) {
				ServerPlayer p = l.getServer().getPlayerList().getPlayer(HOLDER[i]);
				if (p == null || p.level() != l || p.isDeadOrDying() || !near(p)) { // parti avec le buffet : il le repose dans la barque
					GOOD[i] = At.BOAT;
				} else if (p.getY() > balcony.getY() - 0.6 && Math.hypot(p.getX() - balcony.getX() - 0.5, p.getZ() - balcony.getZ() - 0.5) < 4.5) {
					GOOD[i] = At.HOME;
					home(l, i);
					p.sendOverlayMessage(Component.translatable("message.arcanum.tide.home", name(i)).withStyle(ChatFormatting.GREEN));
				} else if (SHOWN[i] != null) {
					SHOWN[i].setPos(p.position().add(0, 2.1, 0));
				}
			}
			if (GOOD[i] == At.BOAT && SHOWN[i] != null) {
				double along = (i % 3 - 1) * 0.5;
				double side = (i / 3 - 0.5) * 0.5;
				SHOWN[i].setPos(at.add(-Math.sin(yaw) * along + Math.cos(yaw) * side, 0.25, Math.cos(yaw) * along + Math.sin(yaw) * side));
			}
		}
	}

	/** Un meuble retrouve sa place, au sec. */
	private static void home(ServerLevel l, int i) {
		if (SHOWN[i] != null) {
			SHOWN[i].discard();
			SHOWN[i] = null;
		}
		BlockPos at = spot("etage_" + i);
		Hautaccord.work(() -> l.setBlock(at, LOOK[i], Block.UPDATE_ALL));
		l.playSound(null, at, SoundEvents.ITEM_FRAME_PLACE, SoundSource.BLOCKS, 1, 0.9F);
	}

	/** L'eau est en haut : on compte. */
	private static void settle(ServerLevel l) {
		clock = 0;
		for (int i = 0; i < GOODS; i++) {
			if (GOOD[i] == At.HELD || GOOD[i] == At.BOAT) {
				GOOD[i] = At.HOME;
				home(l, i);
			}
		}
		int saved = count(At.HOME);
		if (saved == GOODS) {
			phase = Phase.SONG;
			all(l, "done", ChatFormatting.AQUA);
			for (ServerPlayer p : List.copyOf(l.players())) {
				if (near(p)) {
					Quests.event(p, QuestStep.HIGH_TIDE);
				}
			}
			return;
		}
		for (ServerPlayer p : l.players()) {
			if (near(p)) {
				p.sendSystemMessage(Component.translatable("message.arcanum.tide.again", saved, GOODS).withStyle(ChatFormatting.GOLD));
			}
		}
		ServerPlayer owner = giver == null ? null : l.getServer().getPlayerList().getPlayer(giver);
		if (owner != null && owner.isAlive()) { // même parti plus loin : la perle est à lui
			owner.getInventory().placeItemBackInInventory(new ItemStack(WorldOre.TIDE_PEARL.gem()), Prediction.SERVER_ONLY);
		}
		phase = Phase.EBBING;
	}

	/** Cinq notes jouées au balcon, et les mêmes qui reviennent de l'autre clocher. */
	private static final int[] TUNE = {4, 9, 11, 16, 13};

	private static void sing(ServerLevel l) {
		int k = clock - 30;
		if (k >= 0 && k % 12 == 0 && k / 12 < TUNE.length * 2 + 3) {
			int n = k / 12;
			boolean echo = n >= TUNE.length + 3;
			if (n < TUNE.length || echo) {
				float pitch = (float) Math.pow(2, (TUNE[echo ? n - TUNE.length - 3 : n] - 12) / 12.0);
				Vec3 at = Vec3.atCenterOf(spot("balcon")).add(0, 2, 0);
				Vec3 from = echo ? at.add(Vec3.atCenterOf(spot("barque")).subtract(at).multiply(1, 0, 1).normalize().scale(30)).add(0, 12, 0) : at;
				l.playSound(null, from.x, from.y, from.z, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, echo ? 2.6F : 1.6F, pitch);
				l.sendParticles(ParticleTypes.NOTE, at.x + (n % TUNE.length - 2) * 1.2, at.y + (echo ? 2 : 0.6), at.z, 0, TUNE[n % TUNE.length] / 24.0, 0, 0, 1);
				if (echo && n == TUNE.length + 3) {
					all(l, "answer", ChatFormatting.LIGHT_PURPLE);
				}
			}
		}
		if (clock % 10 == 0) {
			Vec3 c = court().getCenter();
			l.sendParticles(ParticleTypes.GLOW, c.x, spot("cour_b").getY() + 1.1, c.z - 0.5, 8, 6, 0.1, 6, 0.01);
		}
		if (clock > STAY) {
			phase = Phase.EBBING;
			clock = 0;
		}
	}

	private static void all(ServerLevel l, String key, ChatFormatting color) {
		for (ServerPlayer p : new ArrayList<>(l.players())) {
			if (near(p)) {
				say(p, key, color);
			}
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.tide." + key).withStyle(color));
	}

	/** Étages d'eau et meubles au balcon, pour les essais. */
	public static int[] state() {
		return new int[] {level, count(At.HOME), count(At.BOAT), count(At.LOST)};
	}
}
