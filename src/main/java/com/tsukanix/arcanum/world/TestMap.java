package com.tsukanix.arcanum.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.PvpCommands;
import com.tsukanix.arcanum.city.Camp;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.city.Ruin;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * La map de test (demande de Tsukanix, 25 décembre 2026) : un type de monde, « Arcanum : map de test », tout plat, où chaque lieu du mod
 * est posé près du point d'apparition. On arrive sur une place blanche dont les panneaux mènent partout d'un clic.
 *
 * <p>Les places serrées des ruines et des camps sont dans {@link Ruin} et {@link Camp} ; celles des raids sont ici. Aucun autre monde
 * n'est changé : tout passe par {@link Hautaccord#compact()}, vrai seulement avec le générateur {@link TestMapSource}.
 */
public final class TestMap {
	public static final ResourceKey<WorldPreset> PRESET = ResourceKey.create(Registries.WORLD_PRESET, Arcanum.id("test_map"));
	/** Le bloc sur lequel on marche, partout. */
	public static final int GROUND = 68;
	/** Le milieu de la place d'arrivée, juste au sud de la ville. */
	public static final int X = 8;
	public static final int Z = 408;
	/** Rayon de la place. */
	public static final int RADIUS = 20;
	/** Panneaux par rang : un titre en haut, puis deux rangs. */
	private static final int COLUMNS = 6;

	/** Le milieu de chaque lieu de raid, dans l'ordre conseillé des panneaux. */
	private static final Map<String, int[]> RAIDS = Map.ofEntries(
		Map.entry("colosseum", new int[] {8, 352}), Map.entry("citadel", new int[] {40, 448}), Map.entry("forge", new int[] {-40, 384}),
		Map.entry("world_trees", new int[] {-40, 448}), Map.entry("cathedral", new int[] {56, 368}), Map.entry("sky_isles", new int[] {88, 424}),
		Map.entry("necropolis", new int[] {-8, 496}), Map.entry("sand_temple", new int[] {-88, 400}), Map.entry("bridge", new int[] {-40, 320}),
		Map.entry("library", new int[] {32, 496}), Map.entry("battlefield", new int[] {104, 368}));
	private static final List<String> RAID_ORDER = List.of("colosseum", "citadel", "forge", "world_trees", "cathedral", "sky_isles", "necropolis", "sand_temple", "bridge", "library", "battlefield");
	private static final List<String> QUARTERS = List.of("blancveille", "murval", "braseane", "midi", "liesse", "cendreval", "ondelune", "seve", "marge", "colossie", "brises");

	/** Un panneau : sa clé de texte, et la commande que son clic lance. */
	record Panel(String key, String command) {
	}

	private TestMap() {
	}

	/** Branche le générateur et la place d'arrivée. */
	public static void init() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Arcanum.id("test_map"), TestMapSource.CODEC);
		ServerLifecycleEvents.SERVER_STARTED.register(TestMap::arrive);
	}

	/** Le milieu de ce lieu de raid, au sol, ou null. */
	static @Nullable BlockPos raid(String raid) {
		int[] at = RAIDS.get(raid);
		return at == null ? null : new BlockPos(at[0], GROUND, at[1]);
	}

	/** Pose les lieux de raid qui touchent ce tronçon. */
	static void raids(LevelAccessor level, ChunkPos pos) {
		BoundingBox chunk = new BoundingBox(pos.getMinBlockX(), GROUND, pos.getMinBlockZ(), pos.getMaxBlockX(), 319, pos.getMaxBlockZ());
		for (String id : RAID_ORDER) {
			BoundingBox box = box(id);
			if (box.intersects(chunk)) {
				RaidSite.draw(level, RaidSites.of(id), box, chunk);
			}
		}
	}

	static BoundingBox box(String raid) {
		RaidSites.Shape shape = RaidSites.of(raid);
		BlockPos at = raid(raid);
		return new BoundingBox(at.getX() - shape.radius(), GROUND, at.getZ() - shape.radius(), at.getX() + shape.radius(), GROUND + shape.height(), at.getZ() + shape.radius());
	}

	// ------------------------------------------------------------------ la place d'arrivée

	/** Map neuve : la place, midi qui ne passe pas, pas de pluie, et l'on s'éveille au milieu des panneaux. */
	private static void arrive(MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (!Hautaccord.compact() || level.getGameTime() > 20) {
			return;
		}
		for (int x = X - RADIUS >> 4; x <= X + RADIUS >> 4; x++) {
			for (int z = Z - RADIUS >> 4; z <= Z + RADIUS >> 4; z++) {
				level.getChunk(x, z);
			}
		}
		build(level, new BlockPos(X, GROUND, Z));
		level.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, server);
		level.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
		level.getGameRules().set(GameRules.ADVANCE_WEATHER, false, server);
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set noon");
		level.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, new BlockPos(X, GROUND + 1, Z), 180F, 0F));
		Arcanum.LOGGER.info("Map de test : place d'arrivée en {}, {}, {}", X, GROUND + 1, Z);
	}

	/**
	 * La place, dans le style du monde sans nom : blanche, lisse, sans ornement, avec un seul cercle d'améthyste. Six murets portent les
	 * panneaux, tournés vers le milieu ; l'ouverture du nord laisse voir la Tour de l'Accord. {@code mid} est le sol du milieu.
	 */
	static void build(ServerLevel level, BlockPos mid) {
		for (int x = -RADIUS; x <= RADIUS; x++) {
			for (int z = -RADIUS; z <= RADIUS; z++) {
				double d = Math.hypot(x, z);
				if (d <= RADIUS) {
					set(level, mid.offset(x, 0, z), d > RADIUS - 1.5 ? Blocks.AMETHYST_BLOCK : d < 3.5 ? Blocks.SMOOTH_QUARTZ : Blocks.CALCITE);
				}
			}
		}
		board(level, mid.offset(-6, 0, -13), Direction.SOUTH, "raids", raidPanels());
		board(level, mid.offset(7, 0, -13), Direction.SOUTH, "ruins", ruinPanels());
		board(level, mid.offset(13, 0, 0), Direction.WEST, "camps", campPanels());
		board(level, mid.offset(-13, 0, 0), Direction.EAST, "city", cityPanels());
		board(level, mid.offset(-6, 0, 13), Direction.NORTH, "tools", toolPanels());
		board(level, mid.offset(7, 0, 13), Direction.NORTH, "modes", modePanels());
		// un clou au mur, sans tableau
		level.setBlock(mid.offset(-6, 3, 14), block("tripwire_hook").setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
	}

	/** Un muret de huit blocs et ses panneaux : le titre en haut, puis deux rangs de six. {@code mid} : le sol sous le milieu du muret. */
	private static void board(ServerLevel level, BlockPos mid, Direction front, String title, List<Panel> panels) {
		if (panels.size() > 2 * COLUMNS) {
			throw new IllegalArgumentException("Trop de panneaux : " + title);
		}
		Direction right = front.getCounterClockWise(); // vers la droite de celui qui lit
		for (int i = -COLUMNS / 2; i <= COLUMNS / 2 + 1; i++) {
			BlockPos foot = mid.relative(right, i);
			for (int h = 1; h <= 4; h++) {
				set(level, foot.above(h), h == 1 ? Blocks.SMOOTH_QUARTZ : Blocks.CONCRETE.white());
			}
			set(level, foot.above(5), Blocks.SMOOTH_QUARTZ_SLAB);
		}
		for (int i : new int[] {-2, 3}) { // lisible aussi la nuit
			set(level, mid.relative(right, i).relative(front, 2).above(5), Blocks.LIGHT);
		}
		sign(level, mid.relative(front).above(4), front, new Panel(title, null), true);
		for (int i = 0; i < panels.size(); i++) {
			sign(level, mid.relative(front).relative(right, i % COLUMNS - COLUMNS / 2 + 1).above(3 - i / COLUMNS), front, panels.get(i), false);
		}
	}

	private static void sign(ServerLevel level, BlockPos at, Direction front, Panel panel, boolean title) {
		level.setBlock(at, block("birch_wall_sign").setValue(BlockStateProperties.HORIZONTAL_FACING, front), Block.UPDATE_CLIENTS);
		if (level.getBlockEntity(at) instanceof SignBlockEntity sign) {
			List<Component> lines = new ArrayList<>(SignText.EMPTY.getMessages(false));
			for (int line = 1; line <= 2; line++) {
				MutableComponent words = Component.translatable(key(panel.key(), line));
				if (title) {
					words.withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_PURPLE);
				} else if (line == 1) { // une seule ligne porte la commande : elle ne part qu'une fois
					words.withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand(panel.command())));
				}
				lines.set(line, words);
			}
			sign.setText(new SignText(List.copyOf(lines), List.copyOf(lines), DyeColor.BLACK, false), SignTextSlot.FRONT);
			sign.setWaxed(true);
			// sans cette marque, le jeu ignore la commande du panneau ; elle ne se pose que par les données
			CompoundTag data = sign.saveCustomOnly(level.registryAccess());
			data.putBoolean("allow_op_features", true);
			sign.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
		}
	}

	/** La clé de texte d'une ligne de panneau. */
	static String key(String panel, int line) {
		return "testmap.arcanum." + panel + "." + line;
	}

	/** Un bloc du jeu par son nom. */
	private static BlockState block(String name) {
		return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name)).defaultBlockState();
	}

	private static void set(ServerLevel level, BlockPos at, Block block) {
		level.setBlock(at, block.defaultBlockState(), Block.UPDATE_CLIENTS);
	}

	// ------------------------------------------------------------------ les panneaux

	/** Tous les panneaux cliquables, pour les essais. */
	static List<Panel> panels() {
		List<Panel> all = new ArrayList<>();
		List.of(raidPanels(), ruinPanels(), campPanels(), cityPanels(), toolPanels(), modePanels()).forEach(all::addAll);
		return all;
	}

	private static List<Panel> raidPanels() {
		// devant le lieu, assez près pour voir le sceau
		return RAID_ORDER.stream().map(id -> new Panel("raid." + id, tp(raid(id).offset(0, 1, RaidSites.of(id).radius() + 2), 180))).toList();
	}

	private static List<Panel> ruinPanels() {
		List<Panel> out = new ArrayList<>();
		for (Ruin r : Ruin.values()) {
			if (r.exists()) {
				out.add(new Panel("ruin." + r.id(), tp(r.spot("entree"), r.yaw("entree"))));
			}
		}
		return out;
	}

	private static List<Panel> campPanels() {
		List<Panel> out = new ArrayList<>();
		for (Camp c : Camp.values()) {
			if (c.exists()) {
				out.add(new Panel("camp." + c.name().toLowerCase(Locale.ROOT), tp(c.spot("entree"), c.yaw("entree"))));
			}
		}
		return out;
	}

	private static List<Panel> cityPanels() {
		List<Panel> out = new ArrayList<>();
		if (Hautaccord.exists()) {
			out.add(new Panel("city.tour", tp(Hautaccord.spot("apparition"), 180)));
			for (String q : QUARTERS) {
				BlockPos at = Hautaccord.spot("quartier_" + q);
				out.add(new Panel("city." + q, tp(at, (float) Math.toDegrees(Math.atan2(-at.getX(), at.getZ()))))); // vers le quartier, dos à la tour
			}
		}
		return out;
	}

	private static List<Panel> toolPanels() {
		return List.of(new Panel("tool.creative", "gamemode creative"), new Panel("tool.survival", "gamemode survival"), new Panel("tool.staffs", "arcanum staffs"),
			new Panel("tool.mana", "arcanum mana infinite"), new Panel("tool.kit", "arcanum colisee kit"), new Panel("tool.heal", "effect give @s minecraft:instant_health 1 10"),
			new Panel("tool.day", "time set noon"), new Panel("tool.night", "time set midnight"));
	}

	private static List<Panel> modePanels() {
		return List.of(new Panel("mode.training", "arcanum training"), new Panel("mode.colosseum", "arcanum pvp start"),
			new Panel("mode.stop_raid", "arcanum raid stop"), new Panel("mode.back", "arcanum essai"));
	}

	private static String tp(BlockPos at, float yaw) {
		return String.format(Locale.ROOT, "tp @s %.1f %d %.1f %.0f 0", at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw);
	}

	/** Commande {@code /arcanum <name>} : retour à la place d'arrivée. Pour l'hôte ou un opérateur, dans une map de test. */
	public static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
		return Commands.literal(name).requires(PvpCommands.HOST).executes(c -> {
			ServerPlayer p = c.getSource().getPlayerOrException();
			if (!Hautaccord.compact() || p.level().dimension() != Level.OVERWORLD) {
				c.getSource().sendFailure(Component.translatable("command.arcanum.testmap.none"));
				return 0;
			}
			p.connection.teleport(X + 0.5, GROUND + 1, Z + 0.5, 180, 0);
			return 1;
		});
	}
}
