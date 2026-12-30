package com.tsukanix.arcanum.ruin;

import java.util.List;

import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.creature.CreatureSpawns;
import com.tsukanix.arcanum.creature.Flood;
import com.tsukanix.arcanum.infusion.SpellWorlds;
import com.tsukanix.arcanum.progress.Adventure;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Les ruines sont habitées, de jour comme de nuit : surtout des monstres du monde dont vient le sort gardé là, et des monstres du jeu touchés par
 * la crue. Ils apparaissent hors de vue quand un joueur approche, et reviennent peu à peu. Aucun petit boss.
 */
public final class Infestation {
	private static final String TAG = "arcanum.ruin";

	/** Vivants à la fois dans une ruine, et combien de plus pour chaque joueur après le premier. */
	private static final int CROWD = 14;
	private static final int PER_PLAYER = 4;
	/** Part des monstres qui viennent du monde du sort. */
	private static final float FROM_WORLD = 0.6F;

	private static final int CHECK_EVERY = 40;
	/** À l'approche la ruine se remplit vite ; une fois pleine, une place vidée se reprend une fois sur tant. */
	private static final int FIRST_WAVE = 3;
	private static final int RETURN_ODDS = 6;
	private static final double APPROACH = 40;
	/** Jamais plus près que cela d'un joueur, et jamais sous ses yeux avant cette distance. */
	private static final double CLOSEST = 14;
	private static final double IN_SIGHT = 48;
	/** On laisse de la place autour du Garde-sort. */
	private static final double KEEPER = 7;
	private static final int TRIES = 12;
	private static final int DEPTH = 10;
	private static final int HEIGHT = 24;

	private static final List<EntityType<? extends Mob>> FLOODED = List.of(EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.HUSK, EntityTypes.STRAY, EntityTypes.BOGGED);

	/** Les ruines déjà remplies depuis que quelqu'un est là : ensuite, on ne fait que remplacer. */
	private static final boolean[] FULL = new boolean[Ruin.values().length];

	private Infestation() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			int turn = server.getTickCount() % CHECK_EVERY;
			Ruin[] all = Ruin.values();
			if (turn < all.length) { // une ruine par tick
				visit(server.overworld(), all[turn]);
			}
		});
	}

	/** Ce monstre habite-t-il une ruine ? */
	public static boolean lives(Entity e) {
		return e.entityTags().contains(TAG);
	}

	/** Combien de monstres pour ce nombre de joueurs. */
	static int crowd(int players) {
		return players <= 0 ? 0 : CROWD + PER_PLAYER * (players - 1);
	}

	private static void visit(ServerLevel level, Ruin ruin) {
		if (!ruin.exists() || !Adventure.on(level.getServer()) || level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().get(GameRules.SPAWN_MOBS)) {
			return;
		}
		double far = ruin.radius() + APPROACH;
		List<ServerPlayer> near = level.players().stream().filter(p -> !p.isSpectator() && !p.isCreative() && p.isAlive()
			&& p.position().subtract(ruin.x(), p.getY(), ruin.z()).horizontalDistanceSqr() < far * far).toList();
		if (near.isEmpty()) {
			FULL[ruin.ordinal()] = false;
			return;
		}
		int alive = level.getEntitiesOfClass(Mob.class, new AABB(ruin.x(), 0, ruin.z(), ruin.x(), 0, ruin.z()).inflate(far, level.getHeight(), far), e -> e.isAlive() && lives(e)).size();
		int missing = crowd(near.size()) - alive;
		if (missing <= 0) {
			FULL[ruin.ordinal()] = true;
			return;
		}
		if (FULL[ruin.ordinal()] && level.getRandom().nextInt(RETURN_ODDS) != 0) {
			return;
		}
		int wave = FULL[ruin.ordinal()] ? 1 : Math.min(missing, FIRST_WAVE);
		for (int i = 0; i < wave; i++) {
			BlockPos at = hidden(level, ruin, near);
			if (at != null) {
				settle(level, ruin, at);
			}
		}
	}

	/** Une place libre de la ruine, que personne ne regarde. */
	private static @Nullable BlockPos hidden(ServerLevel level, Ruin ruin, List<ServerPlayer> near) {
		RandomSource random = level.getRandom();
		BlockPos keeper = ruin.spot("coffre");
		for (int i = 0; i < TRIES; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double r = Math.sqrt(random.nextDouble()) * ruin.radius() * 0.8;
			int x = ruin.x() + (int) (Math.cos(angle) * r);
			int z = ruin.z() + (int) (Math.sin(angle) * r);
			if (!level.isLoaded(new BlockPos(x, keeper.getY(), z))) {
				continue;
			}
			int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos at = floor(level, new BlockPos(x, random.nextBoolean() ? top : top - random.nextInt(HEIGHT), z));
			if (at != null && at.distSqr(keeper) > KEEPER * KEEPER && ruin.holds(at) && near.stream().noneMatch(p -> sees(level, p, at))) {
				return at;
			}
		}
		return null;
	}

	/** Le premier sol sous ce point où un monstre tient debout. */
	private static @Nullable BlockPos floor(ServerLevel level, BlockPos from) {
		for (int i = 0; i < DEPTH; i++) {
			BlockPos p = from.below(i);
			AABB room = new AABB(p).expandTowards(0, 1.4, 0);
			if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.noCollision(room) && !level.containsAnyLiquid(room)) {
				return p;
			}
		}
		return null;
	}

	private static boolean sees(ServerLevel level, ServerPlayer p, BlockPos at) {
		Vec3 to = Vec3.atBottomCenterOf(at).add(0, 1.2, 0);
		double far = p.getEyePosition().distanceTo(to);
		return far < CLOSEST || far < IN_SIGHT && level.clip(new ClipContext(p.getEyePosition(), to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	/** Fait venir un habitant ici : du monde du sort, ou touché par la crue. */
	static @Nullable Mob settle(ServerLevel level, Ruin ruin, BlockPos at) {
		RandomSource random = level.getRandom();
		List<? extends EntityType<? extends Mob>> own = CreatureSpawns.commons(SpellWorlds.of(Ruins.gift(ruin).spell()));
		boolean fromWorld = !own.isEmpty() && random.nextFloat() < FROM_WORLD;
		List<? extends EntityType<? extends Mob>> from = fromWorld ? own : FLOODED;
		Mob mob = from.get(random.nextInt(from.size())).spawn(level, at, EntitySpawnReason.EVENT);
		if (mob != null) {
			mob.addTag(TAG);
			if (!fromWorld) {
				Flood.touch(mob, Flood.VIOLET);
			}
		}
		return mob;
	}
}
