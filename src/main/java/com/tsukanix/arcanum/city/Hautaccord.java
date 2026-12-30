package com.tsukanix.arcanum.city;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.world.TestMap;
import com.tsukanix.arcanum.world.TestMapSource;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.storage.LevelData;

/**
 * La ville : où elle est, et ce qu'on a le droit d'y faire. Le pied de la Tour de l'Accord est en x = 0, z = 0 ; seule la hauteur du
 * sol dépend du terrain. Elle n'existe que dans un monde neuf en mode aventure : un monde déjà commencé ne reçoit jamais la marque.
 *
 * <p>Rien ne s'y casse, ne s'y pose ni ne s'y ramasse, et aucun monstre n'y apparaît. Toute modification passe par
 * {@code Level.setBlock}, gardé par {@link #refuses} ; les sorts qui écrivent en masse demandent {@link #near} avant.
 */
public final class Hautaccord {
	/** Rayon de l'enceinte, tours comprises. */
	public static final int RADIUS = 270;
	/** Autour, le terrain rejoint doucement le sauvage. */
	static final int SLOPE = 78;
	/** Protégé jusqu'à cette profondeur sous les rues. Plus bas, les mineurs sont chez eux. */
	private static final int DEPTH = 24;
	/** Aucune structure du jeu ne commence à moins de cette distance : un village déborde d'environ 80 blocs. */
	private static final int CLEAR = RADIUS + SLOPE + 20;
	/** On ne descend jamais la ville près de l'eau, ni ne la perche dans la neige. */
	private static final int LOWEST = 68;
	private static final int HIGHEST = 100;
	private static final int NONE = Integer.MIN_VALUE;

	private static final AttachmentType<Integer> GROUND = AttachmentRegistry.create(Arcanum.id("hautaccord"), b -> b.persistent(Codec.INT));

	private static final AttachmentType<Map<String, Integer>> RUINS = AttachmentRegistry.create(Arcanum.id("ruins"), b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)));
	/** La place tirée au sort de chaque ruine et de chaque camp ({@link Places}). Vide dans un monde d'avant le tirage : ils restent où ils sont. */
	private static final AttachmentType<Map<String, Places.Place>> PLACES = AttachmentRegistry.create(Arcanum.id("places"), b -> b.persistent(Codec.unboundedMap(Codec.STRING, Places.Place.CODEC)));
	private static volatile List<CityGen.Site> sites = List.of();

	/** Pour le laboratoire et les tests : force la ville (vrai) dans les mondes neufs même en mode test. */
	public static boolean wanted;
	/** Sol des rues dans la partie en cours. Lu par les fils qui créent le terrain. */
	private static volatile int ground = NONE;
	/** La map de test ({@link TestMap}) : les mêmes lieux, serrés près de l'arrivée. */
	private static volatile boolean compact;
	/** Le mod lui-même travaille sur la ville : il a le droit. Seulement sur le fil du serveur. */
	private static int working;

	private Hautaccord() {
	}

	/** Branche la création, le point d'apparition et les interdits. */
	public static void init() {
		Vault.init();
		Outpost.init();
		Citizens.init();
		ServerLevelEvents.LOAD.register((server, level) -> {
			if (level.dimension() == Level.OVERWORLD) {
				load(server, level);
			}
		});
		ServerLifecycleEvents.SERVER_STARTED.register(Hautaccord::spawn);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ground = NONE;
			sites = List.of();
			compact = false;
		});
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> player.isCreative() || !guards(level, pos));
		UseItemCallback.EVENT.register((player, level, hand) -> player.getItemInHand(hand).getItem() instanceof BucketItem && !player.isCreative() && guards(level, player.blockPosition())
			? InteractionResult.FAIL : InteractionResult.PASS); // sinon la lave et l'eau du décor se ramasseraient sans fin
	}

	/** Avant le premier tronçon : ce monde a-t-il la ville, et à quelle hauteur ? */
	private static void load(MinecraftServer server, ServerLevel level) {
		compact = level.getChunkSource().getGenerator() instanceof TestMapSource;
		Integer known = level.getAttached(GROUND);
		if (known == null && compact) {
			known = TestMap.GROUND;
			level.setAttached(GROUND, known);
		}
		if (known == null && (Adventure.byDefault || wanted) && !server.getWorldData().overworldData().isInitialized() && level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator) {
			known = measure(level, generator, level.getChunkSource().randomState());
			level.setAttached(GROUND, known);
			Arcanum.LOGGER.info("Hautaccord : la ville est posée en 0, {}, 0", known);
		}
		ground = known == null ? NONE : known;
		sites = known == null ? List.of() : sites(level, known);
	}

	/** La ville, puis chaque ruine et chaque camp que ce monde a reçus le jour de sa création. */
	private static List<CityGen.Site> sites(ServerLevel level, int city) {
		List<CityGen.Site> out = new ArrayList<>(List.of(new CityGen.Site(CityBlocks.get(), 0, 0, RADIUS, compact ? 0 : SLOPE, city, true)));
		Map<String, Integer> known = level.getAttachedOrElse(RUINS, Map.of());
		boolean fresh = known.isEmpty() && !level.getServer().getWorldData().overworldData().isInitialized();
		if (fresh && !compact) {
			long start = System.nanoTime();
			level.setAttached(PLACES, Places.draw(level.getSeed(), Places.land(level.getChunkSource().getGenerator(), level.getChunkSource().randomState(), level)));
			Arcanum.LOGGER.info("Hautaccord : places des ruines et des camps tirées en {} ms", (System.nanoTime() - start) / 1_000_000);
		}
		Map<String, Places.Place> places = level.getAttachedOrElse(PLACES, Map.of());
		for (Ruin r : Ruin.values()) {
			r.place(places.get(r.id()));
		}
		for (Camp c : Camp.values()) {
			c.place(places.get(c.id()));
		}
		if (fresh) {
			known = new HashMap<>();
			for (Ruin r : Ruin.values()) {
				known.put(r.id(), compact ? city : measure(level, r.x(), r.z(), r.radius()));
			}
			for (Camp c : Camp.values()) {
				known.put(c.id(), compact ? city : measure(level, c.x(), c.z(), c.radius()));
			}
			level.setAttached(RUINS, Map.copyOf(known));
		}
		for (Ruin r : Ruin.values()) {
			r.ground(known.get(r.id()));
			if (r.exists()) {
				out.add(r.site());
			}
		}
		for (Camp c : Camp.values()) {
			c.ground(known.get(c.id()));
			if (c.exists()) {
				out.add(c.site());
			}
		}
		return List.copyOf(out);
	}

	/** Le sol d'une ruine ou d'un camp : la hauteur moyenne autour d'elle, jamais dans l'eau. */
	private static int measure(ServerLevel level, int x, int z, int radius) {
		ChunkGenerator generator = level.getChunkSource().getGenerator();
		int sum = 0;
		for (int i = 0; i < 12; i++) {
			double a = i * Math.PI / 6;
			sum += generator.getFirstOccupiedHeight(x + (int) (Math.cos(a) * radius), z + (int) (Math.sin(a) * radius), Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState());
		}
		return Math.clamp(sum / 12, 65, 120);
	}

	/** Les lieux dessinés de ce monde. Lu par les fils qui créent le terrain. */
	static List<CityGen.Site> sites() {
		return sites;
	}

	/** La hauteur moyenne du terrain sous la ville, bornée. */
	private static int measure(ServerLevel level, ChunkGenerator generator, RandomState random) {
		long sum = 0;
		int n = 0;
		for (int x = -240; x <= 240; x += 60) {
			for (int z = -240; z <= 240; z += 60) {
				if (Mth.length(x, z) <= RADIUS) {
					sum += generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
					n++;
				}
			}
		}
		return Math.clamp((int) (sum / n), LOWEST, HIGHEST);
	}

	/** Monde neuf : on s'éveille au milieu du cercle, dans le hall de la tour. */
	private static void spawn(MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (!exists() || compact || level.getGameTime() > 20) {
			return;
		}
		if (level.getGameRules().get(GameRules.RESPAWN_RADIUS) == 10) {
			level.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, server); // sinon le jeu tire une place à 10 blocs près
		}
		level.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, spot("apparition"), 180F, 0F));
	}

	// ------------------------------------------------------------------ où est la ville

	/** Ce monde a-t-il la ville ? */
	public static boolean exists() {
		return ground != NONE;
	}

	/** Ce monde est-il la map de test, où tout est serré près de l'arrivée ? */
	public static boolean compact() {
		return compact;
	}

	/** Pour les tests : lit les places de la map de test sans créer de monde. Toujours remis à faux ensuite. */
	static void compact(boolean on) {
		compact = on;
	}

	/** La hauteur du sol des rues (le bloc sur lequel on marche). */
	public static int ground() {
		return ground;
	}

	/** Un lieu nommé de la ville (tools/hautaccord), dans ce monde. */
	public static BlockPos spot(String name) {
		CityBlocks.Spot s = CityBlocks.get().spots.get(name);
		if (s == null) {
			throw new IllegalArgumentException("Hautaccord : pas de lieu " + name);
		}
		return s.at().above(ground);
	}

	/** Tous les lieux dont le nom commence ainsi, dans ce monde. */
	public static List<BlockPos> spots(String prefix) {
		return CityBlocks.get().spots.keySet().stream().filter(n -> n.startsWith(prefix)).map(Hautaccord::spot).toList();
	}

	/** Les lampes de cuivre de Braséane, dans ce monde. */
	public static List<BlockPos> lamps() {
		return CityBlocks.get().lamps.stream().map(p -> p.above(ground)).toList();
	}

	/** Vers où l'on se tient à cet endroit, en degrés. */
	public static float yaw(String name) {
		return CityBlocks.get().spots.get(name).yaw();
	}

	/** Cette colonne est-elle dans l'enceinte, à {@code margin} blocs près ? */
	static boolean inside(double x, double z, double margin) {
		return exists() && x * x + z * z <= (RADIUS + margin) * (RADIUS + margin);
	}

	/** Les quartiers, dans l'ordre des rayons : le premier au nord, puis vers l'est. */
	private static final List<String> QUARTERS = List.of("blancveille", "murval", "braseane", "midi", "liesse", "cendreval", "ondelune", "seve", "marge", "colossie", "brises");
	/** La place blanche, autour de la tour : ce n'est le quartier de personne. */
	private static final int CENTRE = 74;

	/** Le quartier où se trouve ce joueur, ou null : hors de la ville, au centre, sous terre. */
	public static @Nullable String quarter(Player p) {
		return quarter(p.level(), p.getX(), p.getZ(), p.blockPosition());
	}

	/** Le quartier de cet endroit, ou null. */
	static @Nullable String quarter(Level level, BlockPos at) {
		return quarter(level, at.getX() + 0.5, at.getZ() + 0.5, at);
	}

	private static @Nullable String quarter(Level level, double atX, double atZ, BlockPos at) {
		if (!guards(level, at)) {
			return null;
		}
		double x = atX - 0.5;
		double z = atZ - 0.5;
		return x * x + z * z < CENTRE * CENTRE ? null : QUARTERS.get(Math.floorMod((int) Math.round(Math.atan2(x, -z) / (Math.PI * 2) * QUARTERS.size()), QUARTERS.size()));
	}

	/** Ce joueur est-il dans les rues blanches du Quartier sans nom, hors de la tour ? */
	public static boolean nameless(Player p) {
		double far = Math.hypot(p.getX() - 0.5, p.getZ() - 0.5);
		return far > 36 && far < CENTRE && guards(p.level(), p.blockPosition());
	}

	private static boolean overworld(LevelAccessor level) {
		return level instanceof Level l && l.dimension() == Level.OVERWORLD;
	}

	/** Une structure du jeu a-t-elle le droit de commencer dans ce tronçon ? */
	public static boolean reserved(int chunkX, int chunkZ) {
		if (compact) {
			return true; // la map de test ne reçoit que les lieux du mod
		}
		int x = chunkX * 16 + 8;
		int z = chunkZ * 16 + 8;
		return inside(x, z, CLEAR - RADIUS) || sites.stream().anyMatch(s -> Mth.length(x - s.x(), z - s.z()) < s.radius() + s.slope() + 60);
	}

	// ------------------------------------------------------------------ ce qu'on ne peut pas y faire

	/** Ce bloc fait-il partie de la ville protégée ? Côté serveur seulement : un client ne connaît pas la ville. */
	public static boolean guards(Level level, BlockPos pos) {
		return exists() && !level.isClientSide() && inside(pos.getX() + 0.5, pos.getZ() + 0.5, 0) && pos.getY() >= ground - DEPTH && overworld(level);
	}

	/** Un sort qui écrit par tronçons entiers toucherait-il la ville ? */
	public static boolean near(Level level, int x, int z) {
		if (!exists() || !overworld(level)) {
			return false;
		}
		int cx = Math.clamp(0, x >> 4 << 4, (x >> 4 << 4) + 15);
		int cz = Math.clamp(0, z >> 4 << 4, (z >> 4 << 4) + 15);
		return inside(cx, cz, 0);
	}

	/** Refuse ce changement ? Une porte s'ouvre, une lampe s'allume : c'est encore le même bloc. */
	public static boolean refuses(Level level, BlockPos pos, BlockState next) {
		return exists() && working == 0 && guards(level, pos) && level.getBlockState(pos).getBlock() != next.getBlock();
	}

	/** Le mod change la ville exprès (une quête, un créateur du monde). */
	public static void work(Runnable change) {
		begin();
		try {
			change.run();
		} finally {
			end();
		}
	}

	/** Le créateur du monde bâtit en mode créatif : autorisé entre {@code begin} et {@link #end}. */
	public static void begin() {
		working++;
	}

	public static void end() {
		working--;
	}

	/** Un joueur en créatif peut modifier la ville. */
	public static boolean mayBuild(@Nullable Player player) {
		return player != null && player.isCreative();
	}

	/** Rien n'apparaît tout seul entre les murs. Un œuf, une commande ou une quête restent permis. */
	public static boolean forbidsSpawn(LevelAccessor level, EntitySpawnReason reason, BlockPos pos) {
		return exists() && switch (reason) {
			case SPAWN_ITEM_USE, COMMAND, EVENT, MOB_SUMMONED, BUCKET, DISPENSER, BREEDING, CONVERSION, LOAD, DIMENSION_TRAVEL -> false;
			default -> inside(pos.getX(), pos.getZ(), 6) && level.dimensionType().hasSkyLight() && pos.getY() >= ground - DEPTH;
		};
	}

	/** Le temps ne passe pas sur la pierre : pas de neige qui fond ni d'herbe qui pousse au milieu de la ville. */
	public static boolean still(ServerLevel level, int chunkX, int chunkZ) {
		return exists() && inside(chunkX * 16 + 8, chunkZ * 16 + 8, -8) && level.dimension() == Level.OVERWORLD;
	}
}
