package com.tsukanix.arcanum.city;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.tsukanix.arcanum.progress.Adventure;

import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Les villageois qui se promènent dans Hautaccord ({@link Citizen}). La ville est grande, on n'en peuple que ce qu'un joueur a autour de lui :
 * quelques-uns par joueur, un maximum pour tout le serveur, posés hors de sa vue et retirés dès qu'il s'éloigne. Un serveur qui peine n'en
 * reçoit plus. Rien n'est écrit dans la partie : un monde commencé avant eux les a aussi.
 */
public final class Citizens {
	/** Autour de chaque joueur, le jour puis la nuit. */
	public static final int BY_DAY = 14;
	public static final int BY_NIGHT = 4;
	/** Dans toute la ville, quel que soit le nombre de joueurs. */
	public static final int MOST = 48;
	/** Au-delà de ce temps moyen par tick, en ms, on n'en pose plus. Le jeu ralentit à 50. */
	private static final double TIRED = 38;

	private static final int EVERY = 20;
	/** Au plus tant de nouveaux par seconde et par joueur, et tant d'endroits essayés. */
	private static final int NEW = 2;
	private static final int TRIES = 8;
	/** Ils apparaissent entre ces distances du joueur, et disparaissent au-delà de {@code FAR}. */
	private static final int CLOSE = 14;
	private static final int REACH = 44;
	private static final int FAR = 64;
	/** Plus loin que ceci, on peut en voir un arriver sans s'en étonner. */
	private static final int UNSEEN = 38;
	/** Vu de plus haut ou de plus bas que ceci, le joueur n'est pas dans la rue. */
	private static final int LEVEL = 24;
	/** Ils laissent cette place autour d'un personnage ou d'un objet de quête. */
	private static final int ROOM = 4;

	/** Le centre de la ville, qui n'est le quartier de personne. */
	static final String CENTRE = "centre";
	/** Phrases par quartier : {@code citizen.arcanum.<quartier>.<n>}. */
	public static final int WORDS = 3;

	/** Un quartier : l'habit de son monde, et les métiers qu'on y croise. */
	private record Folk(ResourceKey<VillagerType> dress, List<ResourceKey<VillagerProfession>> jobs) {
	}

	private static final Map<String, Folk> FOLK = Map.ofEntries(
		Map.entry("braseane", new Folk(VillagerType.SAVANNA, List.of(VillagerProfession.ARMORER, VillagerProfession.TOOLSMITH, VillagerProfession.WEAPONSMITH))),
		Map.entry("liesse", new Folk(VillagerType.PLAINS, List.of(VillagerProfession.LEATHERWORKER, VillagerProfession.FLETCHER, VillagerProfession.NONE))),
		Map.entry("murval", new Folk(VillagerType.TAIGA, List.of(VillagerProfession.MASON, VillagerProfession.MASON, VillagerProfession.TOOLSMITH))),
		Map.entry("seve", new Folk(VillagerType.JUNGLE, List.of(VillagerProfession.FARMER, VillagerProfession.CLERIC, VillagerProfession.FARMER))),
		Map.entry("brises", new Folk(VillagerType.PLAINS, List.of(VillagerProfession.CARTOGRAPHER, VillagerProfession.FLETCHER, VillagerProfession.SHEPHERD))),
		Map.entry("blancveille", new Folk(VillagerType.SNOW, List.of(VillagerProfession.SHEPHERD, VillagerProfession.CLERIC, VillagerProfession.NONE))),
		Map.entry("ondelune", new Folk(VillagerType.SWAMP, List.of(VillagerProfession.FISHERMAN, VillagerProfession.FISHERMAN, VillagerProfession.LEATHERWORKER))),
		Map.entry("midi", new Folk(VillagerType.DESERT, List.of(VillagerProfession.CARTOGRAPHER, VillagerProfession.SHEPHERD, VillagerProfession.NONE))),
		Map.entry("colossie", new Folk(VillagerType.TAIGA, List.of(VillagerProfession.TOOLSMITH, VillagerProfession.MASON, VillagerProfession.BUTCHER))),
		Map.entry("marge", new Folk(VillagerType.PLAINS, List.of(VillagerProfession.LIBRARIAN, VillagerProfession.LIBRARIAN, VillagerProfession.CARTOGRAPHER))),
		Map.entry("cendreval", new Folk(VillagerType.SAVANNA, List.of(VillagerProfession.FARMER, VillagerProfession.FARMER, VillagerProfession.ARMORER))),
		Map.entry(CENTRE, new Folk(VillagerType.PLAINS, List.of(VillagerProfession.NONE, VillagerProfession.LIBRARIAN, VillagerProfession.CLERIC))));

	/** Pour le laboratoire : la ville vide, pour comparer. */
	public static boolean paused;
	private static final List<Citizen> HERE = new ArrayList<>();
	/** Colonnes laissées aux personnages et aux quêtes. */
	private static LongSet kept = LongSet.of();

	private Citizens() {
	}

	static void init() {
		Citizen.init();
		ServerLifecycleEvents.SERVER_STARTED.register(server -> kept = Hautaccord.exists() ? keep() : LongSet.of());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			HERE.clear();
			kept = LongSet.of();
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % EVERY == 0) {
				tick(server);
			}
		});
	}

	/** Tous les noms de quartiers qui ont des villageois, le centre compris. */
	public static Set<String> quarters() {
		return FOLK.keySet();
	}

	/** Ceux qui sont là en ce moment. */
	public static List<Citizen> here() {
		return List.copyOf(HERE);
	}

	private static LongSet keep() {
		LongSet out = new LongOpenHashSet();
		CityBlocks.get().spots.forEach((name, spot) -> {
			if (!name.startsWith("quartier_") && !name.startsWith("gradin_")) {
				for (int x = -ROOM; x <= ROOM; x++) {
					for (int z = -ROOM; z <= ROOM; z++) {
						out.add(ChunkPos.pack(spot.at().getX() + x, spot.at().getZ() + z));
					}
				}
			}
		});
		return out;
	}

	/** Cette colonne est-elle laissée à un personnage, à une quête, ou au bord de la ville ? */
	static boolean kept(int x, int z) {
		return Hautaccord.exists() && (!Hautaccord.inside(x, z, -6) || kept.contains(ChunkPos.pack(x, z)));
	}

	private static void tick(MinecraftServer server) {
		HERE.removeIf(Citizen::isRemoved);
		if (paused || !Hautaccord.exists() || !Adventure.on(server)) {
			clear();
			return;
		}
		ServerLevel level = server.overworld();
		List<ServerPlayer> players = level.players().stream().filter(p -> Hautaccord.inside(p.getX(), p.getZ(), 0) && Math.abs(p.getY() - Hautaccord.ground()) < LEVEL).toList();
		int want = level.isBrightOutside() ? BY_DAY : BY_NIGHT;
		boolean tired = server.getAverageTickTimeNanos() / 1e6 > TIRED;
		leave(players, want);
		if (tired) {
			return;
		}
		for (ServerPlayer p : players) {
			int near = (int) HERE.stream().filter(c -> c.distanceToSqr(p) < FAR * FAR).count();
			for (int i = 0, added = 0; i < TRIES && added < NEW && near + added < want && HERE.size() < MOST; i++) {
				if (arrive(level, p, players)) {
					added++;
				}
			}
		}
	}

	/** Retire ceux que plus personne n'a près de soi et, la nuit venue, ceux qui sont de trop et loin des yeux. */
	private static void leave(List<ServerPlayer> players, int want) {
		int spare = HERE.size() - want * players.size();
		for (Citizen c : List.copyOf(HERE)) {
			double d = players.stream().mapToDouble(c::distanceTo).min().orElse(Double.MAX_VALUE);
			if (d > FAR || spare > 0 && d > UNSEEN) {
				c.discard();
				spare--;
			}
		}
		HERE.removeIf(Citizen::isRemoved);
	}

	private static void clear() {
		HERE.forEach(Citizen::discard);
		HERE.clear();
	}

	/** En pose un dans une rue autour de ce joueur, là où personne ne le voit surgir. */
	private static boolean arrive(ServerLevel level, ServerPlayer p, List<ServerPlayer> players) {
		RandomSource random = level.getRandom();
		double a = random.nextDouble() * Math.PI * 2;
		double d = CLOSE + random.nextDouble() * (REACH - CLOSE);
		int x = Mth.floor(p.getX() + Math.cos(a) * d);
		int z = Mth.floor(p.getZ() + Math.sin(a) * d);
		if (kept(x, z) || !level.isLoaded(new BlockPos(x, p.getBlockY(), z))) {
			return false;
		}
		BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
		if (Math.abs(at.getY() - Hautaccord.ground() - 1) > 1 || !Citizen.stands(level, at)) {
			return false; // un toit, un jardin, un canal
		}
		Vec3 head = Vec3.atBottomCenterOf(at).add(0, 1.6, 0);
		if (players.stream().anyMatch(q -> sees(level, q, head))) {
			return false;
		}
		return spawn(level, at) != null;
	}

	private static boolean sees(ServerLevel level, ServerPlayer p, Vec3 at) {
		Vec3 to = at.subtract(p.getEyePosition());
		double d = to.length();
		return d < CLOSE || d < UNSEEN && to.dot(p.getLookAngle()) > 0.3 * d
			&& level.clip(new ClipContext(p.getEyePosition(), at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	/** Pose ici un villageois du quartier où l'on est. */
	public static @Nullable Citizen spawn(ServerLevel level, BlockPos at) {
		Citizen c = Citizen.TYPE.create(level, EntitySpawnReason.EVENT);
		if (c == null) {
			return null;
		}
		String quarter = Hautaccord.quarter(level, at);
		if (quarter == null) {
			quarter = CENTRE;
		}
		Folk folk = FOLK.get(quarter);
		RandomSource random = level.getRandom();
		c.setVillagerData(c.getVillagerData().withType(level.registryAccess(), folk.dress).withProfession(level.registryAccess(), folk.jobs.get(random.nextInt(folk.jobs.size()))));
		if (random.nextInt(7) == 0) {
			c.setBaby(true);
		}
		c.settle(at, quarter);
		if (!level.addFreshEntity(c)) {
			return null;
		}
		if (Hautaccord.exists()) {
			HERE.add(c); // sans la ville, dans un essai, c'est l'essai qui s'en occupe
		}
		return c;
	}
}
