package com.tsukanix.arcanum.client;

import static com.tsukanix.arcanum.client.BlastLab.client;
import static com.tsukanix.arcanum.client.BlastLab.player;
import static com.tsukanix.arcanum.client.BlastLab.server;
import static com.tsukanix.arcanum.client.BlastLab.shot;

import java.util.Map;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import com.tsukanix.arcanum.network.SelectSpellPayload;
import com.tsukanix.arcanum.infusion.WorldShelf;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Citizen;
import com.tsukanix.arcanum.city.Citizens;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.city.Vault;
import com.tsukanix.arcanum.spell.Spells;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.creature.CreatureSpawns;
import com.tsukanix.arcanum.creature.WorldCreature;
import com.tsukanix.arcanum.creature.Flood;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.infusion.InfusionMenu;
import com.tsukanix.arcanum.infusion.InfusionTable;
import com.tsukanix.arcanum.infusion.Memories;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.progress.Tomes;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.quest.HighTide;
import com.tsukanix.arcanum.quest.ColdHearth;
import com.tsukanix.arcanum.quest.GardenMortar;
import com.tsukanix.arcanum.quest.ByHeart;
import com.tsukanix.arcanum.quest.GiantSeesaw;
import com.tsukanix.arcanum.quest.LastRound;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.LastVigil;
import com.tsukanix.arcanum.quest.SlowBranch;
import com.tsukanix.arcanum.quest.WindMail;
import com.tsukanix.arcanum.quest.SmallWall;
import com.tsukanix.arcanum.ruin.OldTune;
import com.tsukanix.arcanum.ruin.SlidingCut;
import com.tsukanix.arcanum.ruin.TurningShadows;
import com.tsukanix.arcanum.ruin.StoneMarch;
import com.tsukanix.arcanum.ruin.StoppedHour;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.resources.ResourceKey;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import com.tsukanix.arcanum.raid.RaidPose;

/** Le laboratoire du mode histoire : le journal, puis les lieux. */
final class StoryLab {
	private static final Minecraft MC = Minecraft.getInstance();

	private StoryLab() {
	}

	/** Le journal au départ, au milieu et à la fin de l'histoire. */
	static void journal() throws Exception {
		server(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			Adventure.set(s, true);
			return null;
		});
		page("journal_1_depart");
		server(s -> {
			ServerPlayer p = player(s);
			Quests.talked(p, Townsfolk.Who.MAUD);
			p.getInventory().add(ModItems.spellStaffs().getFirst().getDefaultInstance());
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.ANSELME);
			Quests.read(p, Tomes.tome(2));
			Quests.talked(p, Townsfolk.Who.TIBALT);
			Raids.ids().stream().filter(r -> !r.equals("battlefield")).limit(5).forEach(r -> Progress.won(p, r));
			return null;
		});
		page("journal_2_gardiens");
		client(() -> { MC.gui.setScreen(null); return null; });
		Thread.sleep(400);
		shot("journal_3_messages");
		server(s -> {
			ServerPlayer p = player(s);
			Raids.ids().forEach(r -> Progress.won(p, r));
			Quests.check(p);
			Quests.read(p, Tomes.tome(11));
			if (Quests.current(p) != null) {
				throw new IllegalStateException("Étape restante : " + Quests.current(p));
			}
			return null;
		});
		page("journal_4_fin");
	}

	/** Une vue de la ville : d'où, vers quoi, par rapport au pied de la tour. */
	private record View(String name, double x, double z, double y, double tx, double tz, double ty) {
	}

	/**
	 * Hautaccord vue du ciel, de la rue et de l'intérieur. {@code ARCANUM_LAB_VUES} garde celles dont le nom commence par un des
	 * mots donnés, séparés par des virgules ; {@code nom=x/z/y/x/z/y} en ajoute une.
	 */
	static void city() throws Exception {
		int ground = server(s -> Hautaccord.ground());
		List<View> views = new ArrayList<>(List.of(
			new View("ciel_ouest", -250, -170, 170, 0, 0, 30), new View("ciel_braseane", 215, -170, 90, 120, -50, 15), new View("ciel_porte", 330, -170, 50, 240, -109, 10), new View("ciel_canal", 60, -90, 60, 0, 0, 10),
			new View("porte", 292, -133, 6, 200, -91, 22), new View("talus", 345, -150, 40, 300, -137, 0), new View("couronne", 60, 45, 165, 0, 0, 160), new View("passante", 4, -70, 4, 0, 0, 60),
			new View("tour_hall", -10, 9, 9, 6, -4, 9), new View("tour_bassin", 4, 4, 9, -12, 0, 7),
			new View("tour_accord", -9, 8, 30, 4, -4, 29), new View("tour_archives", 1, 9, 54, -4, -4, 53),
			new View("tour_coffre", 4, 5, 79, -5, -4, 77), new View("tour_dortoir", -6, 5, 104, 5, 2, 101),
			new View("tour_horloge", -6, 7, 130, 4, -5, 130), new View("tour_cloche", 0, 9, 153, 0, -8, 153),
			new View("maud", 7, 0, 5.2, 11, 0, 5.8), new View("orsane", 134, -58, 1.5, 138, -60, 2), new View("taule", 131, -69, 1.5, 131, -74, 2), new View("vue_haut", 7, -7, 152, 160, -80, 10),
			new View("rue_braseane", 88, -40, 4, 150, -68, 12), new View("foyer_dehors", 96, -45, 4, 99, -65, 5), new View("foyer_dedans", 99, -57, 3, 99, -66, 3)));
		for (String quarter : List.of("blancveille", "murval", "braseane", "midi", "liesse", "cendreval", "ondelune", "seve", "marge", "colossie", "brises")) {
			BlockPos p = Hautaccord.spot("quartier_" + quarter);
			views.add(new View("quartier_" + quarter, p.getX() * 0.86, p.getZ() * 0.86, 6, p.getX() * 1.25, p.getZ() * 1.25, 18));
		}
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		if (!only.isBlank()) {
			List<String> words = List.of(only.split(","));
			views.removeIf(v -> words.stream().noneMatch(v.name()::startsWith));
			for (String w : words) {
				if (w.contains("=")) {
					double[] n = Arrays.stream(w.substring(w.indexOf('=') + 1).split("/")).mapToDouble(Double::parseDouble).toArray();
					views.add(new View(w.substring(0, w.indexOf('=')), n[0], n[1], n[2], n[3], n[4], n[5]));
				}
			}
		}
		String born = server(s -> player(s).position().toString());
		Arcanum.LOGGER.info("[labo] apparu en {}, sol {}", born, ground);
		server(s -> {
			Adventure.set(s, true);
			return null;
		});
		BlastLab.command("time set noon");
		BlastLab.command("gamemode spectator " + server(s -> player(s).getScoreboardName()));
		for (View v : views) {
			BlastLab.look(v.x() + 0.5, v.z() + 0.5, ground + v.y(), v.tx() + 0.5, v.tz() + 0.5, ground + v.ty());
			BlastLab.settle();
			shot("ville_" + v.name());
			Arcanum.LOGGER.info("[labo] {} : {}", v.name(), BlastLab.fps(1));
		}
	}

	/** Les villageois : une vue par quartier, avec le plus proche ; puis la même rue vide, peuplée, et pleine. {@code ARCANUM_LAB_VUES} : quartiers, ou {@code mesure}. */
	static void citizens() throws Exception {
		int ground = server(s -> Hautaccord.ground());
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		for (String quarter : List.of("murval", "blancveille", "braseane", "midi", "liesse", "cendreval", "ondelune", "seve", "marge", "colossie", "brises", "centre")) {
			if (!only.isBlank() && !List.of(only.split(",")).contains(quarter)) {
				continue;
			}
			BlockPos p = quarter.equals("centre") ? Hautaccord.spot("passante").offset(6, 0, -6) : Hautaccord.spot("quartier_" + quarter);
			BlastLab.look(p.getX() + 0.5, p.getZ() + 0.5, ground + 5, 0.5, 0.5, ground + 5);
			BlastLab.settle();
			Thread.sleep(8000); // le temps qu'ils arrivent, deux par seconde
			String tell = server(s -> {
				ServerPlayer me = player(s);
				List<Citizen> all = Citizens.here().stream().filter(c -> c.distanceTo(me) < 64).sorted(Comparator.comparingDouble(c -> c.distanceToSqr(me))).toList();
				return all.size() + " villageois, dont " + all.stream().filter(Citizen::walking).count() + " en marche ; le plus proche à " + (all.isEmpty() ? "-" : (int) all.getFirst().distanceTo(me));
			});
			Arcanum.LOGGER.info("[labo] passants, {} : {}", quarter, tell);
			double[] near = server(s -> Citizens.here().stream().min(Comparator.comparingDouble(c -> c.distanceToSqr(player(s)))).map(c -> new double[] {c.getX(), c.getY(), c.getZ()}).orElse(null));
			if (near == null) {
				continue;
			}
			double dx = p.getX() - near[0];
			double dz = p.getZ() - near[2];
			double far = Math.max(1, Math.hypot(dx, dz));
			BlastLab.look(near[0] + dx / far * 5, near[2] + dz / far * 5, near[1] + 0.8, near[0], near[2], near[1] + 1);
			Thread.sleep(1200);
			long steps = client(() -> java.util.stream.StreamSupport.stream(MC.level.entitiesForRendering().spliterator(), false).filter(e -> e instanceof Citizen c && c.walkAnimation.speed() > 0.1F).count());
			Arcanum.LOGGER.info("[labo] passants, {} : {} bougent les jambes à l'écran", quarter, steps);
			shot("passants_" + quarter);
		}
		if (!only.isBlank() && !only.contains("mesure")) {
			return;
		}
		BlockPos p = Hautaccord.spot("quartier_midi");
		BlastLab.look(p.getX() + 0.5, p.getZ() + 0.5, ground + 5, 0.5, 0.5, ground + 5);
		BlastLab.settle();
		for (int round = 0; round < 2; round++) {
			for (int n : new int[] {0, Citizens.BY_DAY, Citizens.MOST}) {
				Citizens.paused = n == 0;
				Thread.sleep(n == 0 ? 3000 : 14_000);
				server(s -> {
					for (int i = 0; i < 4000 && n == Citizens.MOST && Citizens.here().size() < n; i++) {
						int x = p.getX() - (int) (Math.random() * 50); // devant la caméra
						int z = p.getZ() - 20 + (int) (Math.random() * 40);
						BlockPos at = new BlockPos(x, ground + 1, z);
						if (Citizen.stands(s.overworld(), at)) {
							Citizens.spawn(s.overworld(), at);
						}
					}
					return null;
				});
				Thread.sleep(1500);
				BlastLab.TICKS.clear();
				BlastLab.ticking = true;
				String fps = BlastLab.fps(8);
				BlastLab.ticking = false;
				int here = server(s -> Citizens.here().size());
				Arcanum.LOGGER.info("[labo] passants, {} dans la rue de Midi : {} ; ticks {}", here, fps, BlastLab.ticks(0, BlastLab.TICKS.size()));
				if (n == Citizens.MOST) {
					shot("passants_maximum_" + round);
				}
			}
		}
	}

	/** La map de test : la place, un vrai clic sur chaque panneau qui mène quelque part, puis tout vu du ciel. */
	static void keepers() throws Exception {
		BlastLab.command("time set noon");
		for (Ruin r : Ruin.values()) {
			BlockPos at = server(s -> r.spot("coffre"));
			BlockPos top = server(s -> r.spot("sommet"));
			server(s -> {
				player(s).setGameMode(GameType.CREATIVE);
				return null;
			});
			double dx = top.getX() - at.getX();
			double dz = top.getZ() - at.getZ();
			double far = Math.max(1, Math.hypot(dx, dz));
			double x = at.getX() + 0.5 + dx / far * 2.4;
			double z = at.getZ() + 0.5 + dz / far * 2.4;
			BlastLab.look(x, z, at.getY(), at.getX() + 0.5, at.getZ() + 0.5, at.getY() + 0.9);
			BlastLab.settle();
			shot("garde_" + r.id() + "_plein");
			server(s -> {
				ServerPlayer p = player(s);
				press(p, at);
				var gift = com.tsukanix.arcanum.ruin.Ruins.gift(r);
				Arcanum.LOGGER.info("[labo] {} : {} ; {} bâton(s), {} minerais", r, s.overworld().getBlockState(at), p.getInventory().countItem(ModItems.staff(gift.spell()).getItem()), p.getInventory().countItem(gift.gem()));
				p.getInventory().clearContent();
				return null;
			});
			Thread.sleep(1500);
			shot("garde_" + r.id() + "_vide");
		}
	}

	/** Un monde neuf : chaque ruine et chaque camp est bien bâti à sa place tirée au sort, puis la Forge du Nether. */
	static void places() throws Exception {
		BlastLab.command("time set noon");
		BlastLab.command("gamemode spectator " + server(s -> player(s).getScoreboardName()));
		Map<String, BlockPos> chests = new LinkedHashMap<>();
		Map<String, BlockPos> middles = new LinkedHashMap<>();
		for (Ruin r : Ruin.values()) {
			chests.put(r.id(), r.spot("coffre"));
			middles.put(r.id(), new BlockPos(r.x(), r.spot("entree").getY(), r.z()));
		}
		for (com.tsukanix.arcanum.city.Camp c : com.tsukanix.arcanum.city.Camp.values()) {
			chests.put(c.id(), c.spot("coffre"));
			middles.put(c.id(), new BlockPos(c.x(), c.spot("entree").getY(), c.z()));
		}
		int good = 0;
		for (String id : chests.keySet()) {
			BlockPos at = chests.get(id);
			String found = server(s -> s.overworld().getBlockState(at) + " ; " + s.overworld().getBiome(middles.get(id)).getRegisteredName());
			boolean ok = found.contains("chest") || found.contains("barrel") || found.contains("spell_keeper");
			good += ok ? 1 : 0;
			Arcanum.LOGGER.info("[labo] {} {} en {} : {}", ok ? "bon" : "ERROR", id, at.toShortString(), found);
		}
		Arcanum.LOGGER.info("[labo] {} lieux à leur place sur {}", good, chests.size());
		for (String id : List.of("fauconniers", "macons", "eclusiers", "camp_est", "camp_siege")) {
			BlockPos c = middles.get(id);
			BlastLab.look(c.getX() * 1.0 - Math.signum(c.getX()) * 110, c.getZ() * 1.0 - Math.signum(c.getZ()) * 110, c.getY() + 60, c.getX(), c.getZ(), c.getY() + 10); // vu du côté de la ville
			BlastLab.settle();
			shot("places_" + id);
		}
		netherForge();
	}

	/** Le lieu de la Forge dans le Nether : son sceau est là, et on peut l'approcher. */
	static void netherForge() throws Exception {
		BlastLab.command("gamemode spectator " + server(s -> player(s).getScoreboardName()));
		BlockPos forge = server(s -> com.tsukanix.arcanum.world.RaidSite.nearest(s.getLevel(Level.NETHER), "forge", BlockPos.ZERO));
		if (forge == null) {
			Arcanum.LOGGER.error("[labo] ERROR pas de Forge dans le Nether");
			return;
		}
		BlockPos seal = server(s -> {
			var nether = s.getLevel(Level.NETHER);
			for (BlockPos p : BlockPos.betweenClosed(forge.getX() - 4, 30, forge.getZ() - 4, forge.getX() + 20, 126, forge.getZ() + 20)) {
				if ("forge".equals(com.tsukanix.arcanum.world.RaidSeal.at(nether.getBlockState(p)))) {
					return p.immutable();
				}
			}
			return null;
		});
		Arcanum.LOGGER.info("[labo] Forge du Nether près de {} : sceau en {}", forge.toShortString(), seal);
		if (seal != null) {
			BlastLab.dimension = "minecraft:the_nether";
			BlastLab.look(seal.getX() + 3, seal.getZ() + 26, seal.getY() + 9, seal.getX(), seal.getZ(), seal.getY() + 3);
			BlastLab.settle();
			shot("places_forge_nether");
			BlastLab.dimension = "minecraft:overworld";
		}
	}

	static void testMap() throws Exception {
		int g = com.tsukanix.arcanum.world.TestMap.GROUND;
		int x = com.tsukanix.arcanum.world.TestMap.X;
		int z = com.tsukanix.arcanum.world.TestMap.Z;
		Arcanum.LOGGER.info("[labo] apparu en {}", (Object) server(s -> player(s).position().toString()));
		BlastLab.settle();
		shot("essai_1_arrivee");
		BlastLab.look(x + 0.5, z + 2, g + 1, x - 6, z - 13, g + 2);
		Thread.sleep(500);
		shot("essai_2_panneaux");
		BlastLab.look(x + 0.5, z + 5, g + 1, x + 0.5, z + 13, g + 2);
		Thread.sleep(500);
		shot("essai_2b_outils_modes");
		BlastLab.look(x + 30, z + 40, g + 34, x, z, g);
		BlastLab.settle();
		shot("essai_3_place");
		List<BlockPos> signs = server(s -> {
			List<BlockPos> out = new ArrayList<>();
			for (BlockPos p : BlockPos.betweenClosed(x - 20, g, z - 20, x + 20, g + 6, z + 20)) {
				if (s.overworld().getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.SignBlockEntity) {
					out.add(p.immutable());
				}
			}
			return out;
		});
		int moved = 0;
		for (BlockPos sign : signs) {
			double far = server(s -> {
				ServerPlayer p = player(s);
				p.connection.teleport(x + 0.5, g + 1, z + 0.5, 180, 0);
				var text = ((net.minecraft.world.level.block.entity.SignBlockEntity) s.overworld().getBlockEntity(sign)).getText(net.minecraft.world.level.block.entity.SignTextSlot.FRONT).getMessages(false).get(1);
				if (!(text.getStyle().getClickEvent() instanceof net.minecraft.network.chat.ClickEvent.RunCommand run) || !run.command().startsWith("tp ")) {
					return -1.0;
				}
				Direction front = s.overworld().getBlockState(sign).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
				s.overworld().getBlockState(sign).useWithoutItem(s.overworld(), p, new BlockHitResult(Vec3.atCenterOf(sign), front, sign, false));
				return p.position().distanceTo(new Vec3(x + 0.5, g + 1, z + 0.5));
			});
			if (far == 0) {
				Arcanum.LOGGER.error("[labo] ERROR le panneau {} ne mène nulle part", sign);
			}
			moved += far > 0 ? 1 : 0;
		}
		Arcanum.LOGGER.info("[labo] {} panneaux, dont {} mènent quelque part", signs.size(), moved);
		for (String raid : List.of("colosseum", "citadel", "forge", "world_trees", "cathedral", "sky_isles", "necropolis", "sand_temple", "bridge", "library", "battlefield")) {
			boolean seal = server(s -> {
				BlockPos at = com.tsukanix.arcanum.world.RaidSite.nearest(s.overworld(), raid, BlockPos.ZERO);
				for (BlockPos p : BlockPos.betweenClosed(at.offset(-22, 0, -22), at.offset(22, 45, 22))) {
					if (raid.equals(com.tsukanix.arcanum.world.RaidSeal.at(s.overworld().getBlockState(p)))) {
						return true;
					}
				}
				return false;
			});
			if (!seal) {
				Arcanum.LOGGER.error("[labo] ERROR pas de sceau pour {}", raid);
			}
		}
		int chests = 0;
		List<BlockPos> spots = new ArrayList<>();
		for (Ruin r : Ruin.values()) {
			spots.add(r.spot("coffre"));
		}
		for (com.tsukanix.arcanum.city.Camp c : com.tsukanix.arcanum.city.Camp.values()) {
			spots.add(c.spot("coffre"));
		}
		for (BlockPos at : spots) {
			String found = server(s -> s.overworld().getBlockState(at).toString());
			if (found.contains("chest") || found.contains("barrel") || found.contains("spell_keeper")) {
				chests++;
			} else {
				Arcanum.LOGGER.error("[labo] ERROR pas de coffre en {} : {}", at, found);
			}
		}
		Arcanum.LOGGER.info("[labo] {} coffres à leur place sur {}", chests, spots.size());
		BlastLab.command("gamemode spectator " + server(s -> player(s).getScoreboardName()));
		BlastLab.look(x, z + 150, g + 110, x, z - 20, g);
		BlastLab.settle();
		shot("essai_4_raids");
		BlastLab.look(x, z + 60, g + 300, x, z - 60, g);
		BlastLab.settle();
		shot("essai_5_ciel");
		for (Ruin r : Ruin.values()) {
			BlastLab.look(r.x() + 0.5, r.z() + r.radius() + 40, g + 60, r.x() + 0.5, r.z() + 0.5, g + 15);
			BlastLab.settle();
			shot("essai_ruine_" + r.id());
		}
		for (com.tsukanix.arcanum.city.Camp c : com.tsukanix.arcanum.city.Camp.values()) {
			BlastLab.look(c.x() + 0.5, c.z() + c.radius() + 25, g + 35, c.x() + 0.5, c.z() + 0.5, g + 12);
			BlastLab.settle();
			shot("essai_" + c.id());
		}
	}

	/** Tous les blocs autour de la place de Braséane, sans leurs réglages : une porte ouverte est la même porte. */
	private static Block[] picture() throws Exception {
		return server(s -> {
			BlockPos c = Hautaccord.spot("orsane");
			List<Block> all = new ArrayList<>();
			for (BlockPos p : BlockPos.betweenClosed(c.offset(-48, -18, -48), c.offset(48, 60, 48))) {
				all.add(s.overworld().getBlockState(p).getBlock());
			}
			return all.toArray(Block[]::new);
		});
	}

	private static void same(Block[] before, String what) throws Exception {
		Block[] now = picture();
		int n = 0;
		String first = "";
		for (int i = 0; i < now.length; i++) {
			if (now[i] != before[i]) {
				first = n++ == 0 ? before[i] + " devenu " + now[i] : first;
			}
		}
		if (n > 0) {
			Arcanum.LOGGER.error("[labo] ABÎMÉ par {} : {} blocs ({})", what, n, first);
		} else {
			Arcanum.LOGGER.info("[labo] intact après {}", what);
		}
	}

	/** Un vrai clic avec un bloc ou un seau dans la ville : rien n'est posé, et le joueur voit toujours l'objet dans sa main. */
	static void placing() throws Exception {
		BlockPos floor = server(s -> Hautaccord.spot("orsane")).below();
		BlastLab.look(floor.getX() + 2.5, floor.getZ() + 0.5, floor.getY() + 1, floor.getX() + 0.5, floor.getZ() + 0.5, floor.getY() + 1);
		BlastLab.settle();
		server(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			return null;
		});
		for (InteractionHand hand : InteractionHand.values()) {
			for (ItemStack given : List.of(new ItemStack(Items.DIRT, 9), new ItemStack(Items.DIRT), new ItemStack(Items.OAK_DOOR), new ItemStack(Items.WATER_BUCKET))) {
				server(s -> {
					player(s).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
					player(s).setItemInHand(hand, given.copy());
					return null;
				});
				BlastLab.await(() -> client(() -> ItemStack.matches(MC.player.getItemInHand(hand), given)), 5);
				boolean guessed = client(() -> {
					MC.gameMode.useItemOn(MC.player, hand, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
					if (given.is(Items.WATER_BUCKET)) {
						MC.gameMode.useItem(MC.player, hand);
					}
					return !ItemStack.matches(MC.player.getItemInHand(hand), given);
				});
				Thread.sleep(1000);
				ItemStack seen = client(() -> MC.player.getItemInHand(hand).copy());
				ItemStack kept = server(s -> player(s).getItemInHand(hand).copy());
				boolean placed = server(s -> !s.overworld().getBlockState(floor.above()).isAir());
				Arcanum.LOGGER.info("[labo] pose {} {} : retiré à l'écran au clic {}, puis vu {}, serveur {}", hand, given, guessed, seen, kept);
				if (placed || !ItemStack.matches(seen, given) || !ItemStack.matches(kept, given)) {
					Arcanum.LOGGER.error("[labo] ERROR pose {} {} : posé {}, vu {}, serveur {}", hand, given, placed, seen, kept);
				}
			}
		}
		server(s -> {
			player(s).setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			return null;
		});
	}

	/** On essaie de tout casser dans Hautaccord : la main, le seau, la poudre, le feu, le piston, puis chaque sort du mod. */
	static void guard() throws Exception {
		BlockPos c = server(s -> Hautaccord.spot("orsane"));
		BlastLab.look(c.getX() - 6, c.getZ(), c.getY(), c.getX() + 8, c.getZ() - 6, c.getY() + 3);
		BlastLab.settle();
		Block[] before = picture();
		server(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = s.overworld();
			p.setGameMode(GameType.SURVIVAL);
			p.getAbilities().invulnerable = true;
			boolean broke = p.gameMode.destroyBlock(c.below());
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 9));
			p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(c.below()), Direction.UP, c.below(), false));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
			p.getMainHandItem().use(level, p, InteractionHand.MAIN_HAND);
			boolean fire = level.setBlock(c, Blocks.FIRE.defaultBlockState(), 3);
			for (int i = 0; i < 6; i++) {
				level.explode(null, c.getX() + i * 3, c.getY() + 1, c.getZ() - i * 3, 9, true, Level.ExplosionInteraction.TNT);
			}
			boolean monster = SpawnPlacements.checkSpawnRules(EntityTypes.ZOMBIE, level, EntitySpawnReason.NATURAL, c, level.getRandom());
			boolean pushed = PistonBaseBlock.isPushable(level.getBlockState(c.below()), level, c.below(), Direction.UP, true, Direction.UP);
			if (broke || fire || monster || pushed) {
				Arcanum.LOGGER.error("[labo] PERMIS : casser {}, feu {}, monstre {}, piston {}", broke, fire, monster, pushed);
			}
			return null;
		});
		Thread.sleep(3000);
		same(before, "la main, le seau, le feu et la poudre");
		int[] spells = {0};
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			for (Spell spell : SpellTiers.spells(tier)) {
				BlastLab.look(c.getX() - 6, c.getZ(), c.getY(), c.getX() + 8, c.getZ() - 6, c.getY() + 1);
				server(s -> {
					ServerPlayer p = player(s);
					p.setHealth(p.getMaxHealth());
					SpellCaster.clearCooldowns(p);
					spells[0] += SpellCaster.press(p, spell) ? 1 : 0;
					return null;
				});
				Thread.sleep(tier >= SpellTiers.MAX - 1 ? 2200 : 450);
				server(s -> {
					SpellCaster.release(player(s), false);
					return null;
				});
				Thread.sleep(tier >= SpellTiers.MAX - 1 ? 1500 : 100);
			}
			same(before, "les sorts de tier " + tier + " (" + spells[0] + " lancés en tout)");
		}
		Thread.sleep(8000);
		same(before, "tous les sorts, après l'attente");
		shot("garde_fin");
		server(s -> { // le créateur du monde, lui, peut bâtir
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			if (!p.gameMode.destroyBlock(c.below()) || !s.overworld().getBlockState(c.below()).isAir()) {
				Arcanum.LOGGER.error("[labo] le créateur ne peut pas modifier la ville");
			}
			return null;
		});
	}

	/** La quête de Braséane jusqu'au foyer, comme un joueur la vit ; puis combien de Cœurs de forge dorment sous terre, et l'un d'eux. */
	static void hearth() throws Exception {
		BlockPos c = server(s -> Hautaccord.spot("foyer"));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SURVIVAL);
			return null;
		});
		BlastLab.command("time set midnight");
		int ground = c.getY() - 1;
		double[] street = {88, -62, 9};
		BlastLab.look(99, -50, ground + 5, 118, -58, ground + 3);
		BlastLab.settle();
		server(s -> {
			Quests.check(player(s));
			Quests.talked(player(s), Townsfolk.Who.ORSANE);
			player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WorldOre.FORGE_HEART.gem(), 2));
			Quests.check(player(s));
			return null;
		});
		shot("foyer_1_froid");
		page("foyer_2_journal");
		client(() -> { MC.gui.setScreen(null); return null; });
		BlastLab.look(c.getX() + 0.5, c.getZ() + 5.5, c.getY(), c.getX() + 0.5, c.getZ() + 0.5, c.getY());
		Thread.sleep(800);
		shot("foyer_3_atre");
		server(s -> {
			ServerPlayer p = player(s);
			var r = net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(p, s.overworld(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(c), Direction.UP, c, false));
			if (!Quests.passed(p, QuestStep.HEARTH) || p.getMainHandItem().getCount() != 1) {
				Arcanum.LOGGER.error("[labo] ERROR le foyer ne s'est pas rallumé : {}", r);
			}
			return null;
		});
		Thread.sleep(500);
		shot("foyer_4_feu");
		BlastLab.look(99, -50, ground + 5, 118, -58, ground + 3);
		Thread.sleep(4500);
		shot("foyer_5_rue");
		BlastLab.await(() -> !ColdHearth.busy(), 60);
		BlastLab.command("gamemode spectator " + server(s -> player(s).getScoreboardName()));
		BlastLab.look(street[0], street[1] + 20, ground + 26, 150, -68, ground + 6);
		BlastLab.settle();
		shot("foyer_6_quartier");
		BlockPos ore = server(s -> {
			int n = 0;
			BlockPos best = null;
			for (int x = -160; x < 160; x++) {
				for (int z = -160; z < 160; z++) {
					for (int y = -64; y < 0; y++) {
						BlockPos p = new BlockPos(x, y, z);
						if (s.overworld().isLoaded(p) && s.overworld().getBlockState(p).is(WorldOre.FORGE_HEART.ore())) {
							n++;
							for (Direction d : Direction.Plane.HORIZONTAL) {
								best = s.overworld().getBlockState(p.relative(d)).isAir() && s.overworld().getBlockState(p.relative(d, 3)).isAir() ? p.relative(d, 3) : best;
							}
						}
					}
				}
			}
			long chunks = java.util.stream.IntStream.range(0, 400).filter(i -> s.overworld().isLoaded(new BlockPos((i % 20 - 10) * 16, 0, (i / 20 - 10) * 16))).count();
			Arcanum.LOGGER.info("[labo] {} blocs de minerai dans {} tronçons", n, chunks);
			return best == null ? null : best;
		});
		if (ore != null) {
			BlockPos target = server(s -> BlockPos.betweenClosedStream(ore.offset(-3, -1, -3), ore.offset(3, 1, 3)).filter(p -> s.overworld().getBlockState(p).is(WorldOre.FORGE_HEART.ore())).map(BlockPos::immutable).findFirst().orElse(ore));
			BlastLab.look(ore.getX() + 0.5, ore.getZ() + 0.5, ore.getY() - 1, target.getX() + 0.5, target.getZ() + 0.5, target.getY() + 0.5);
			BlastLab.settle();
			shot("foyer_7_minerai");
		}
	}

	/** Le Bassin et la table d'infusion de la tour, leurs écrans, puis un sort lancé avec une épée. */
	static void infusion() throws Exception {
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SURVIVAL);
			return null;
		});
		BlockPos basin = server(s -> Hautaccord.spot("bassin"));
		BlockPos table = server(s -> BlockPos.betweenClosedStream(Hautaccord.spot("infusion").offset(-3, -2, -3), Hautaccord.spot("infusion").offset(3, 2, 3)).filter(p -> s.overworld().getBlockState(p).is(InfusionTable.BLOCK)).map(BlockPos::immutable).findFirst().orElseThrow());
		BlastLab.look(basin.getX() + 3.5, basin.getZ() + 1.5, basin.getY(), basin.getX() + 0.5, basin.getZ() + 0.5, basin.getY() + 0.3);
		BlastLab.settle();
		shot("infusion_1_bassin");
		server(s -> {
			ServerPlayer p = player(s);
			for (Spell spell : SpellRegistry.all()) {
				if (SpellTiers.of(spell) % 2 == 1) {
					Memories.learn(p, spell);
				}
			}
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			s.overworld().getBlockState(basin).useWithoutItem(s.overworld(), p, new BlockHitResult(Vec3.atCenterOf(basin), Direction.UP, basin, false));
			return null;
		});
		Thread.sleep(900);
		shot("infusion_2_memoire");
		client(() -> { MC.gui.setScreen(null); return null; });
		BlastLab.look(table.getX() - 2.5, table.getZ() - 1.5, table.getY(), table.getX() + 0.5, table.getZ() + 0.5, table.getY() + 0.8);
		Thread.sleep(1200);
		shot("infusion_3_table");
		server(s -> {
			ServerPlayer p = player(s);
			p.giveExperienceLevels(30);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			p.getInventory().add(new ItemStack(WorldOre.FORGE_HEART.gem(), 12));
			p.getInventory().add(ModItems.staff(SpellRegistry.get(Arcanum.id("ember"))));
			s.overworld().getBlockState(table).useWithoutItem(s.overworld(), p, new BlockHitResult(Vec3.atCenterOf(table), Direction.UP, table, false));
			return null;
		});
		Thread.sleep(900);
		shot("infusion_4_ecran");
		// comme un joueur : maj+clic sur l'épée, le minerai et le bâton, puis le bouton
		client(() -> {
			var menu = MC.player.containerMenu;
			for (int i = menu.slots.size() - 1; i > InfusionMenu.ORE; i--) {
				if (menu.getSlot(i).hasItem()) {
					MC.gameMode.handleContainerInput(menu.containerId, i, 0, ContainerInput.QUICK_MOVE, MC.player);
				}
			}
			return null;
		});
		Thread.sleep(700);
		shot("infusion_5_pret");
		client(() -> { MC.gameMode.handleInventoryButtonClick(MC.player.containerMenu.containerId, InfusionMenu.INFUSE); return null; });
		Thread.sleep(700);
		shot("infusion_6_fait");
		client(() -> { MC.player.closeContainer(); return null; });
		Thread.sleep(500);
		server(s -> {
			ServerPlayer p = player(s);
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				if (Infusion.spellOf(p.getInventory().getItem(i)) != null) {
					ItemStack sword = p.getInventory().removeItemNoUpdate(i);
					p.setItemInHand(InteractionHand.MAIN_HAND, sword);
					Arcanum.LOGGER.info("[labo] épée infusée : {} ; niveaux {}", Infusion.of(sword), p.experienceLevel);
					return null;
				}
			}
			Arcanum.LOGGER.error("[labo] ERROR aucune épée infusée");
			return null;
		});
		BlastLab.look(table.getX() - 2.5, table.getZ() - 1.5, table.getY(), basin.getX() + 0.5, basin.getZ() + 0.5, basin.getY() + 1);
		Thread.sleep(500);
		KeyMapping key = Arrays.stream(MC.options.keyMappings).filter(k -> k.getName().equals("key.arcanum.infused")).findFirst().orElseThrow();
		client(() -> { KeyMapping.click(InputConstants.getKey(key.saveString())); key.setDown(true); return null; });
		Thread.sleep(600);
		boolean cast = server(s -> SpellCaster.active(player(s)) != null || SpellCaster.cooldownLeft(player(s), Infusion.spellOf(player(s).getMainHandItem())) > 0);
		shot("infusion_7_sort");
		client(() -> { key.setDown(false); return null; });
		Thread.sleep(600);
		if (!cast) {
			Arcanum.LOGGER.error("[labo] ERROR le sort n'est pas parti");
		}
	}

	/** Le bâton des souvenirs : Bassin vide, puis cinq sorts appris, l'écran de choix, et un sort lancé avec les vraies touches. */
	static void memoryStaff() throws Exception {
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MEMORY_STAFF));
			return null;
		});
		BlastLab.settle(); // sinon l'écran de chargement cache tout
		KeyMapping wheel = Arrays.stream(MC.options.keyMappings).filter(k -> k.getName().equals("key.arcanum.spell_wheel")).findFirst().orElseThrow();
		press(wheel);
		shot("souvenirs_1_vide");
		client(() -> { MC.gui.setScreen(null); return null; });
		client(() -> { MC.options.keyUse.setDown(true); return null; });
		Thread.sleep(400);
		boolean nothing = server(s -> SpellCaster.active(player(s)) == null);
		client(() -> { MC.options.keyUse.setDown(false); return null; });
		server(s -> {
			for (String id : List.of("ember", "gust", "thunder_lance", "rift", "stolen_moon")) {
				Memories.learn(player(s), SpellRegistry.get(Arcanum.id(id)));
			}
			return null;
		});
		Thread.sleep(600);
		press(wheel);
		shot("souvenirs_2_choix");
		client(() -> {
			MC.gui.setScreen(null);
			ClientPlayNetworking.send(new SelectSpellPayload(Arcanum.id("void_maw"))); // jamais appris : le serveur doit l'ignorer
			ClientPlayNetworking.send(new SelectSpellPayload(Arcanum.id("thunder_lance")));
			return null;
		});
		Thread.sleep(500);
		client(() -> { MC.options.keyUse.setDown(true); return null; });
		Thread.sleep(500);
		String cast = server(s -> SpellCaster.active(player(s)) == null ? "rien" : SpellCaster.active(player(s)).spell().id().getPath());
		shot("souvenirs_3_sort");
		client(() -> { MC.options.keyUse.setDown(false); return null; });
		Thread.sleep(500);
		client(() -> { MC.gui.setScreen(new InventoryScreen(MC.player)); return null; });
		Thread.sleep(500);
		shot("souvenirs_4_inventaire");
		client(() -> { MC.gui.setScreen(null); return null; });
		Arcanum.LOGGER.info("[labo] bâton des souvenirs : Bassin vide sans effet {}, sort lancé {}", nothing, cast);
		if (!nothing || !cast.equals("thunder_lance")) {
			Arcanum.LOGGER.error("[labo] ERROR le bâton des souvenirs ne suit pas le Bassin");
		}
	}

	private static void press(KeyMapping key) throws Exception {
		client(() -> { KeyMapping.click(InputConstants.getKey(key.saveString())); return null; });
		Thread.sleep(900);
	}

	/** Les trois monstres d'un monde, dans une salle claire : côte à côte, puis chacun attaque un mouton. Le premier de la liste : son numéro. */
	static void beasts(String first) throws Exception {
		int from = Integer.parseInt(first);
		int floor = -44;
		server(s -> {
			for (BlockPos p : BlockPos.betweenClosed(-18, floor - 1, -18, 18, floor + 13, 18)) {
				boolean wall = p.getY() < floor || Math.abs(p.getX()) == 18 || Math.abs(p.getZ()) == 18;
				boolean lamp = p.getY() == floor + 13 && p.getX() % 4 == 0 && p.getZ() % 4 == 0;
				boolean glow = !wall && p.getY() == floor + 4 && p.getX() % 5 == 0 && p.getZ() % 5 == 0;
				s.overworld().setBlock(p, (glow ? Blocks.LIGHT : p.getY() < floor ? Blocks.SMOOTH_SANDSTONE : lamp ? Blocks.SEA_LANTERN : wall || p.getY() == floor + 13 ? Blocks.QUARTZ_BLOCK : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
			}
			s.getGameRules().set(GameRules.SPAWN_MOBS, false, s);
			player(s).setGameMode(GameType.CREATIVE);
			return null;
		});
		BlastLab.look(0.5, 5, floor + 0.5, 0.5, -6, floor + 1.4);
		BlastLab.settle();
		Mob[] shown = new Mob[4];
		server(s -> {
			for (int i = 0; i < 3; i++) {
				shown[i] = pose(s.overworld(), CreatureSpawns.all().get(from + i), new int[] {-3, 0, 5}[i], floor + (from == 15 && i < 2 ? 2 : 0), i == 2 ? -4 : 0);
				if (from == 15 && i == 1) { // de trois quarts : on voit ses ciseaux
					shown[i].setYRot(-60);
					shown[i].setYHeadRot(-60);
					shown[i].setYBodyRot(-60);
				}
			}
			return null;
		});
		if (from == 24) { // l'Orphelin fait dix blocs : on recule
			BlastLab.look(1.5, 13, floor + 2.5, 1.5, -6, floor + 3.6);
		}
		if (from == 33) { // les couleurs s'effacent près du Grand Blanc : on voit bien lesquelles
			server(s -> {
				com.tsukanix.arcanum.creature.CreatureLab.stain(shown[0], s.overworld(), player(s), "ember");
				return null;
			});
		}
		Thread.sleep(1500);
		shot("betes_0_ensemble");
		for (int i = 0; i < 3; i++) {
			int which = i;
			BlastLab.look(which == 2 ? 2 : 0.5, which == 2 ? from == 24 ? 15 : from == 27 ? 11 : 9 : from == 15 ? 3 : 5, floor + (which == 2 ? 4 : 1), which == 2 ? 2 : 0.5, -3, floor + (which == 2 && from == 24 ? 4.5 : 1.4));
			server(s -> {
				for (Mob m : shown) {
					if (m != null) {
						m.discard();
					}
				}
				Mob prey = pose(s.overworld(), EntityTypes.SHEEP, from == 24 && which == 1 ? 5 : 3, floor, -3);
				prey.setNoAi(false); // certains tirent leur proie : elle doit pouvoir glisser
				prey.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
				prey.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
				prey.setHealth(900);
				shown[1] = prey;
				shown[2] = pose(s.overworld(), EntityTypes.HUSK, -5, floor, -5);
				shown[0] = CreatureSpawns.all().get(from + which).spawn(s.overworld(), new BlockPos(which == 2 ? -7 : -3, floor, -3), EntitySpawnReason.COMMAND);
				shown[0].setTarget(prey);
				return null;
			});
			for (int k = 0; k < (which == 2 ? from == 18 || from == 24 || from >= 30 ? 30 : from == 27 ? 28 : from >= 12 ? 22 : 10 : from == 15 || from == 24 || from >= 30 ? 14 : from == 18 ? 9 : 6); k++) {
				Thread.sleep(450);
				if (from == 12 && which == 2 && k == 0) { // sa proie juste devant : elle retombe dessus d'abord
					server(s -> {
						shown[1].snapTo(shown[0].position().add(5, 0, 1));
						return null;
					});
				}
				if (from == 21 && which == 2 && k >= 10) { // le Sphinx : un sort tombe loin de tout le monde
					server(s -> {
						((com.tsukanix.arcanum.creature.WorldCreature) shown[0]).setTarget(shown[1]);
						com.tsukanix.arcanum.creature.CreatureLab.noise(shown[0], new net.minecraft.world.phys.Vec3(4, floor, 6));
						return null;
					});
				}
				if (from == 12 && which == 2 && k >= 14) { // la Marée : quatre boules de neige pendant qu'elle est dressée la gèlent
					server(s -> {
						var ball = new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(EntityTypes.SNOWBALL, s.overworld());
						for (int n = 0; n < 4; n++) {
							shown[0].hurtServer(s.overworld(), s.overworld().damageSources().thrown(ball, null), 0);
						}
						return null;
					});
				}
				if (from == 15 && which == 2) { // le Roc : sa proie s'écarte, il reste pris ; puis on lui frappe les deux ailes
					int step = k;
					server(s -> {
						RaidPose pose = ((WorldCreature) shown[0]).gesture();
						if (pose == RaidPose.THRUST_READY) {
							shown[1].snapTo(8, floor, 5);
						} else if (pose == RaidPose.STUNNED && step > 12) {
							for (int side = -1; side <= 1; side += 2) {
								Vec3 way = Vec3.directionFromRotation(0, shown[0].yBodyRot);
								shown[2].snapTo(shown[0].position().add(way.z * side * 5, 0, -way.x * side * 5));
								shown[0].hurtServer(s.overworld(), s.overworld().damageSources().mobAttack(shown[2]), 40);
							}
						}
						return null;
					});
				}
				if (from == 24 && which == 0 && k == 9) { // la Main perdue : la claque d'une paume-miroir la retourne
					server(s -> {
						var palm = new com.tsukanix.arcanum.spell.SpellContext(SpellRegistry.get(Arcanum.id("mirror_palm")), player(s));
						com.tsukanix.arcanum.combat.Combat.strike(palm, (net.minecraft.world.entity.LivingEntity) shown[0], scale -> shown[0].hurtServer(s.overworld(), s.overworld().damageSources().indirectMagic(player(s), player(s)), 1));
						return null;
					});
				}
				if (from == 24 && which == 2 && k == 18) { // l'Orphelin : des coups dans les genoux, et il tombe assis
					server(s -> {
						shown[2].snapTo(shown[0].position().add(0, 0, 3));
						shown[2].setXRot(20);
						shown[2].setYHeadRot(180);
						shown[2].setYRot(180);
						shown[0].hurtServer(s.overworld(), s.overworld().damageSources().mobAttack(shown[2]), 60);
						return null;
					});
				}
				if (from == 27 && which == 2 && (k == 5 || k == 9 || k == 18 || k == 20 || k == 22)) { // le Chapitre : un sort, le même encore, puis trois différents
					String spell = k < 10 ? "ember" : k == 18 ? "rime" : k == 20 ? "gust" : "starfall";
					server(s -> {
						com.tsukanix.arcanum.creature.CreatureLab.read(shown[0], player(s), spell);
						return null;
					});
				}
				if (from == 30 && which == 0 && k == 5) { // le Casque vide : le givre le rend cassant
					server(s -> {
						var rime = new com.tsukanix.arcanum.spell.SpellContext(SpellRegistry.get(Arcanum.id("rime")), player(s));
						com.tsukanix.arcanum.combat.Combat.strike(rime, (net.minecraft.world.entity.LivingEntity) shown[0], scale -> shown[0].hurtServer(s.overworld(), s.overworld().damageSources().indirectMagic(player(s), player(s)), 1));
						return null;
					});
				}
				if (from == 30 && which == 2 && k >= 12) { // le Canon : ses boulets lui reviennent
					server(s -> {
						s.overworld().getEntitiesOfClass(com.tsukanix.arcanum.creature.Boulet.class, shown[0].getBoundingBox().inflate(30))
							.forEach(b -> b.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 1));
						return null;
					});
				}
				if (from == 18 && which == 2 && (k == 9 || k == 15)) { // la Veuve : un cierge allumé la montre, les trois la font pleurer
					int lit = k == 9 ? 1 : 3;
					server(s -> {
						s.overworld().getEntities(CreatureSpawns.CIERGE, c -> true).stream().limit(lit).forEach(c -> c.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 1));
						return null;
					});
				}
				if (from == 33) { // le Sans-visage change de couleur ; la Brume est levée par l'aube ; la toile prend trois couleurs
					String spell = which == 0 && k == 2 ? "ember" : which == 0 && k == 4 ? "rime" : which == 2 && k == 9 ? "ember" : which == 2 && k == 12 ? "bloom" : which == 2 && k == 15 ? "golden_stream" : which == 1 && k == 9 ? "first_dawn" : "";
					if (!spell.isEmpty()) {
						server(s -> {
							com.tsukanix.arcanum.creature.CreatureLab.stain(shown[0], s.overworld(), player(s), spell);
							return null;
						});
					}
				}
				shot("betes_" + (1 + which) + "_" + k);
			}
			Arcanum.LOGGER.info("[labo] {} : proie à {}", server(s -> ((WorldCreature) shown[0]).model()), server(s -> shown[1].getHealth()));
		}
	}

	/** Chaque minerai dans son pays : combien de blocs dans 25 tronçons neufs, puis tous les blocs côte à côte. */
	static void ores() throws Exception {
		Map<WorldOre, ResourceKey<Biome>> lands = new LinkedHashMap<>();
		lands.put(WorldOre.FEAST_AMBER, Biomes.SAVANNA);
		lands.put(WorldOre.CINDER_IRON, Biomes.PLAINS);
		lands.put(WorldOre.WATCHSTONE, Biomes.STONY_PEAKS);
		lands.put(WorldOre.PLUMESTONE, Biomes.STONY_PEAKS);
		lands.put(WorldOre.SAPSTONE, Biomes.FOREST);
		lands.put(WorldOre.TIDE_PEARL, Biomes.OCEAN);
		lands.put(WorldOre.VIGIL_TEAR, Biomes.SNOWY_PLAINS);
		lands.put(WorldOre.NOON_GLASS, Biomes.DESERT);
		lands.put(WorldOre.GIANT_BONE, Biomes.WINDSWEPT_HILLS);
		lands.put(WorldOre.HARD_INK, Biomes.DARK_FOREST);
		for (Map.Entry<WorldOre, ResourceKey<Biome>> land : lands.entrySet()) {
			server(s -> {
				ServerLevel level = s.overworld();
				var found = level.findClosestBiome3d(b -> b.is(land.getValue()), new BlockPos(0, 80, 0), 6400, 64, 64);
				if (found == null) {
					Arcanum.LOGGER.info("[labo] {} : pays introuvable", land.getKey().id());
					return null;
				}
				BlockPos at = found.getFirst();
				int n = 0;
				int chunks = 0;
				int wrong = 0;
				int lowest = 999;
				int highest = -999;
				long start = System.nanoTime();
				for (int cx = -2; cx <= 2; cx++) {
					for (int cz = -2; cz <= 2; cz++) {
						var chunk = level.getChunk((at.getX() >> 4) + cx, (at.getZ() >> 4) + cz);
						int here = 0;
						for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), -10, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 230, chunk.getPos().getMaxBlockZ())) {
							if (chunk.getBlockState(p).is(land.getKey().ore())) {
								here++;
								lowest = Math.min(lowest, p.getY());
								highest = Math.max(highest, p.getY());
							}
						}
						n += here;
						chunks += here > 0 ? 1 : 0;
					}
				}
				Arcanum.LOGGER.info("[labo] {} en {} : {} blocs, {} tronçons sur 25, hauteurs {} à {}, {} ms", land.getKey().id(), at.toShortString(), n, chunks, lowest, highest, (System.nanoTime() - start) / 1_000_000);
				return null;
			});
		}
		server(s -> {
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.look(6, 100, 281, 6, 90.5, 282.5);
		BlastLab.settle();
		server(s -> {
			player(s).setGameMode(GameType.SPECTATOR);
			int i = 0;
			for (WorldOre o : WorldOre.values()) {
				BlockPos at280 = new BlockPos(i, 280, 90);
				Hautaccord.work(() -> s.overworld().setBlockAndUpdate(at280, o.ore().defaultBlockState()));
				BlockPos at282 = new BlockPos(i, 282, 90);
				Hautaccord.work(() -> s.overworld().setBlockAndUpdate(at282, o.block().defaultBlockState()));
				i++;
			}
			i = 0;
			for (WorldShelf shelf : WorldShelf.values()) {
				BlockPos at284 = new BlockPos(i++, 284, 90);
				Hautaccord.work(() -> s.overworld().setBlockAndUpdate(at284, shelf.block().defaultBlockState()));
			}
			return null;
		});
		Thread.sleep(1500);
		shot("minerais");
	}

	/** La chambre forte : vide, puis avec quatre reliques, puis toutes ; repasser n'en pose pas deux fois. */
	static void vault() throws Exception {
		BlockPos c = server(s -> Hautaccord.spot("coffre"));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.look(c.getX() + 4.5, c.getZ() + 0.5, c.getY() + 2.5, c.getX() - 7, c.getZ() - 9, c.getY() + 1);
		BlastLab.settle();
		shot("coffre_1_vide");
		List<String> raids = List.of("forge", "citadel", "necropolis", "sky_isles", "colosseum", "battlefield", "cathedral", "world_trees", "library", "bridge", "sand_temple");
		for (int n : new int[] {4, 11, 11}) {
			server(s -> {
				raids.subList(0, n).forEach(r -> Progress.won(player(s), r));
				return null;
			});
			Thread.sleep(5000);
			Arcanum.LOGGER.info("[labo] reliques en vue : {}, attendu {}", server(s -> Vault.shown(s.overworld())), n);
			shot("coffre_2_" + n);
		}
	}

	/** Le nid des Fauconniers : de loin, dans la rue, dans la tour, au sommet ; un faucon, puis le coffre, une seule fois. */
	static void nest() throws Exception {
		Ruin r = Ruin.FAUCONNIERS;
		int g = server(s -> r.spot("entree").getY() - 1);
		double x = r.x() + 0.5;
		double z = r.z() + 0.5;
		List<View> views = new ArrayList<>(List.of(
			new View("nid_1_loin", x - 135, z + 60, 62, x, z, 22), new View("nid_2_haut", x - 70, z + 62, 74, x - 8, z, 8), new View("nid_3_entree", x - 92, z + 1, 3, x - 20, z, 16),
			new View("nid_4_rue", x - 56, z + 3, 9, x - 13, z, 20), new View("nid_5_pied", x - 30, z + 14, 22, x - 6, z, 34), new View("nid_6_dedans", x - 8, z, 11, x + 4, z + 2, 20),
			new View("nid_7_montee", x - 5, z - 5, 32, x + 5, z + 5, 26), new View("nid_8_sommet", x - 8, z + 6, 50, x + 6, z - 1, 46), new View("nid_9_fenetre", x - 9, z, 47.7, x - 50, z, 6),
			new View("nid_perchoir", x + 2, z - 3, 47, x + 5, z - 3, 46)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			shot(v.name());
		}
		if (!only.isBlank()) {
			return;
		}
		// l'épreuve : à découvert dans la rue, puis sous un toit
		server(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			return null;
		});
		BlockPos open = server(s -> s.overworld().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(r.x() - 66, 0, r.z() + 1)));
		BlastLab.look(open.getX() + 0.5, open.getZ() + 0.5, open.getY(), open.getX() + 6, open.getZ() + 0.5, open.getY() - 1);
		float before = server(s -> player(s).getHealth());
		for (int i = 0; i < 6; i++) {
			Thread.sleep(700);
			shot("nid_epreuve_" + i);
		}
		float after = server(s -> player(s).getHealth());
		Arcanum.LOGGER.info("[labo] épreuve : vie {} puis {}", before, after);
		int roof = server(s -> {
			ServerPlayer p = player(s);
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setSaturation(0);
			p.getFoodData().setFoodLevel(10); // il ne se soigne pas tout seul pendant l'essai
			BlockPos c = new BlockPos(r.x() - 54, r.spot("entree").getY() + 12, r.z() - 4);
			while (s.overworld().getBlockState(c).isAir()) {
				c = c.below(); // le toit de l'abri
			}
			p.teleportTo(c.getX() + 0.5, c.getY() - 5, c.getZ() + 0.5);
			return c.getY();
		});
		Thread.sleep(8000); // deux faucons au moins
		Arcanum.LOGGER.info("[labo] abri (toit en {}) : vie {}, attendu 20", roof, server(s -> player(s).getHealth()));
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			BlockPos top = r.spot("sommet");
			p.getInventory().add(new ItemStack(WorldOre.FORGE_HEART.gem()));
			p.teleportTo(Hautaccord.spot("orsane").getX() + 0.5, Hautaccord.spot("orsane").getY(), Hautaccord.spot("orsane").getZ() + 2.5);
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.ORSANE);
			Quests.check(p);
			Quests.reached(p, QuestStep.HEARTH);
			Arcanum.LOGGER.info("[labo] quête : {}", Quests.current(p, QuestStep.Line.BRASEANE));
			p.teleportTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
			for (int i = 0; i < 2; i++) {
				BlockPos c = r.spot("coffre");
				var done = net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(p, s.overworld(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(c), Direction.UP, c, false));
				int staffs = p.getInventory().countItem(ModItems.staff(Spells.FALCON_SHELL).getItem());
				Arcanum.LOGGER.info("[labo] coffre {} : {}, {} bâton(s) ; {}", i, done, staffs, s.overworld().getBlockState(c));
			}
			return null;
		});
		Thread.sleep(2500);
		server(s -> {
			ServerPlayer p = player(s);
			Arcanum.LOGGER.info("[labo] au sommet : {}, Orsane dirait {}", Quests.current(p, QuestStep.Line.BRASEANE), Quests.mood(p, Townsfolk.Who.ORSANE));
			int hearts = p.getInventory().countItem(WorldOre.FORGE_HEART.gem());
			Quests.talked(p, Townsfolk.Who.ORSANE);
			Quests.talked(p, Townsfolk.Who.ORSANE);
			Arcanum.LOGGER.info("[labo] raconté : {}, cœurs reçus {}, attendu null et 3", Quests.current(p, QuestStep.Line.BRASEANE), p.getInventory().countItem(WorldOre.FORGE_HEART.gem()) - hearts);
			return null;
		});
	}

	/** Le cercle des Lames jurées : les vues, puis l'épreuve les mains pleines et les mains vides, puis la fin de la quête. */
	static void blades() throws Exception {
		Ruin r = Ruin.LAMES;
		int g = server(s -> r.spot("entree").getY() - 1);
		double x = r.x() + 0.5;
		double z = r.z() + 0.5;
		double c = -0.754; // vers Hautaccord
		double d = -0.657;
		List<View> views = new ArrayList<>(List.of(
			new View("lames_1_loin", x + c * 135 - d * 50, z + d * 135 + c * 50, 60, x, z, 14), new View("lames_2_haut", x + c * 20 - d * 62, z + d * 20 + c * 62, 58, x, z, 6), new View("lames_3_entree", x + c * 78, z + d * 78, 3, x, z, 16),
			new View("lames_4_seuil", x + c * 56, z + d * 56, 3, x, z, 16), new View("lames_5_dedans", x + c * 24, z + d * 24 + 6, 4, x, z, 14), new View("lames_6_bord", x + 20, z - 20, 8, x + 50, z - 14, 8),
			new View("lames_7_montee", x + 5, z + 4, 12, x - 5, z - 4, 9), new View("lames_8_sommet", x + c * 7, z + d * 7, 31, x - c * 6, z - d * 6, 28), new View("lames_9_vue", x - c * 6, z - d * 6, 31, x + c * 60, z + d * 60, 4)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			shot(v.name());
		}
		if (!only.isBlank() && !only.equals("epreuve")) {
			return;
		}
		BlastLab.look(x + c * 28, z + d * 28, g + 1, x + c * 45, z + d * 45, g + 5);
		BlastLab.settle();
		for (boolean full : new boolean[] {false, true}) {
			float before = server(s -> {
				ServerPlayer p = player(s);
				p.getInventory().clearContent();
				p.getFoodData().setSaturation(0);
				p.getFoodData().setFoodLevel(10);
				if (full) {
					p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(net.minecraft.world.item.Items.POPPY));
				}
				p.setGameMode(GameType.SURVIVAL);
				return p.getHealth();
			});
			for (int i = 0; i < 8; i++) {
				Thread.sleep(700);
				shot("lames_epreuve_" + (full ? "pleine_" : "vide_") + i);
			}
			Arcanum.LOGGER.info("[labo] mains {} : vie {} puis {}", full ? "pleines" : "vides", before, server(s -> player(s).getHealth()));
		}
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			p.setHealth(p.getMaxHealth());
			BlockPos b = Hautaccord.spot("basile");
			BlockPos top = r.spot("sommet");
			p.getInventory().add(new ItemStack(WorldOre.FEAST_AMBER.gem()));
			p.teleportTo(b.getX() + 0.5, b.getY(), b.getZ() + 2.5);
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.BASILE);
			Quests.check(p);
			Quests.reached(p, QuestStep.LAST_ROUND);
			Arcanum.LOGGER.info("[labo] quête : {}", Quests.current(p, QuestStep.Line.LIESSE));
			p.teleportTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
			for (int i = 0; i < 2; i++) {
				BlockPos at = r.spot("coffre");
				var done = net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(p, s.overworld(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
				Arcanum.LOGGER.info("[labo] coffre {} : {}, {} bâton(s) ; {}", i, done, p.getInventory().countItem(ModItems.staff(Spells.BLADE_DOME).getItem()), s.overworld().getBlockState(at));
			}
			return null;
		});
		Thread.sleep(2500);
		server(s -> {
			ServerPlayer p = player(s);
			Arcanum.LOGGER.info("[labo] au sommet : {}, Basile dirait {}", Quests.current(p, QuestStep.Line.LIESSE), Quests.mood(p, Townsfolk.Who.BASILE));
			int ambers = p.getInventory().countItem(WorldOre.FEAST_AMBER.gem());
			Quests.talked(p, Townsfolk.Who.BASILE);
			Quests.talked(p, Townsfolk.Who.BASILE);
			Arcanum.LOGGER.info("[labo] raconté : {}, ambres reçus {}, attendu null et 3", Quests.current(p, QuestStep.Line.LIESSE), p.getInventory().countItem(WorldOre.FEAST_AMBER.gem()) - ambers);
			return null;
		});
	}

	/** La dernière manche : Basile, l'arène, une erreur, puis l'air juste jusqu'au bout et les gradins qui s'éclairent. */
	static void round() throws Exception {
		BlockPos c = server(s -> Hautaccord.spot("centre"));
		BlockPos b = server(s -> Hautaccord.spot("basile"));
		double n = Math.hypot(c.getX(), c.getZ());
		double ux = c.getX() / n;
		double uz = c.getZ() / n;
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set 13500");
		BlastLab.look(b.getX() + 0.5 - ux * 4, b.getZ() + 0.5 - uz * 4, b.getY() + 0.3, b.getX() + 0.5, b.getZ() + 0.5, b.getY() + 1.2);
		BlastLab.settle();
		Thread.sleep(1500);
		shot("manche_1_basile");
		BlastLab.look(c.getX() + 0.5 - ux * 8.5, c.getZ() + 0.5 - uz * 8.5, c.getY() + 4, c.getX() + ux * 6, c.getZ() + uz * 6, c.getY() + 2);
		BlastLab.settle();
		shot("manche_2_arene");
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(WorldOre.FEAST_AMBER.gem(), 2));
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.BASILE);
			Quests.check(p);
			Arcanum.LOGGER.info("[labo] quête : {}", Quests.current(p, QuestStep.Line.LIESSE));
			press(p, c);
			return null;
		});
		int touched = 0;
		boolean missed = false;
		for (int i = 0; i < 300 && server(s -> LastRound.on()); i++) {
			boolean miss = !missed && touched == 1;
			int hit = server(s -> {
				int e = LastRound.expected();
				if (e >= 0) {
					press(player(s), Hautaccord.spot("cloche_" + (miss ? (e + 1) % 4 : e)));
				}
				return e;
			});
			if (hit >= 0) {
				missed |= miss;
				touched++;
			} else if (i == 6) {
				shot("manche_3_air");
			}
			Thread.sleep(150);
		}
		Arcanum.LOGGER.info("[labo] manche : {} cloches touchées (attendu 14 : 3 + 4 + 5, et 2 avant l'erreur), étape {}", touched, server(s -> Quests.current(player(s), QuestStep.Line.LIESSE)));
		for (int i = 0; i < 4; i++) {
			Thread.sleep(1700);
			shot("manche_4_gradins_" + i);
		}
		Arcanum.LOGGER.info("[labo] gradins allumés : {} sur {}", server(s -> Hautaccord.spots("gradin_").stream().filter(l -> s.overworld().getBlockState(l).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)).count()), server(s -> Hautaccord.spots("gradin_").size()));
	}

	/** La ville des Rois-maçons : ses vues, puis l'armée, vue d'en haut et subie. */
	static void masons() throws Exception {
		Ruin r = Ruin.MACONS;
		int g = server(s -> r.spot("entree").getY() - 1);
		double x = r.x() + 0.5;
		double z = r.z() + 0.5;
		double n = Math.hypot(r.x(), r.z());
		double c = -r.x() / n; // vers Hautaccord
		double d = -r.z() / n;
		List<View> views = new ArrayList<>(List.of(
			new View("macons_1_loin", x + c * 165 - d * 60, z + d * 165 + c * 60, 75, x, z, 12), new View("macons_2_haut", x + c * 100, z + d * 100, 70, x + c * 30, z + d * 30, 0), new View("macons_3_entree", x + c * 96, z + d * 96, 3, x, z, 12),
			new View("macons_4_rangs", x + c * 60 - d * 9, z + d * 60 + c * 9, 5, x + c * 35, z + d * 35, 2), new View("macons_5_derriere", x - c * 50, z - d * 50, 4, x - c * 20, z - d * 20, 4), new View("macons_6_murs", x - c * 20 - d * 5, z - d * 20 + c * 5, 5, x - c * 60, z - d * 60, 5),
			new View("macons_7_marches", x + 5, z + 4, 14, x - 5, z - 4, 11), new View("macons_8_sommet", x + c * 9, z + d * 9, 40, x - c * 9, z - d * 9, 37), new View("macons_9_fleche", x + c * 9, z + d * 9, 44, x + c * 70, z + d * 70, 0)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(600);
			shot(v.name());
		}
		Arcanum.LOGGER.info("[labo] soldats debout : {}, attendu 29", (Object) server(s -> StoneMarch.standing()));
		if (!only.isBlank() && !only.equals("epreuve")) {
			return;
		}
		double[] spots = {73, 80 - 13 + 1.5}; // entre deux rangs, puis juste devant le deuxième
		for (int k = 0; k < 2; k++) {
			double i = spots[k];
			BlastLab.look(x + c * i, z + d * i, g + 1, x, z, g + 3);
			server(s -> {
				ServerPlayer p = player(s);
				p.getFoodData().setSaturation(0);
				p.getFoodData().setFoodLevel(10);
				p.setHealth(20);
				p.setGameMode(GameType.SURVIVAL);
				return null;
			});
			for (int j = 0; j < 9; j++) {
				Thread.sleep(850);
				shot("macons_epreuve_" + k + "_" + j);
			}
			Arcanum.LOGGER.info("[labo] {} : vie {}", k == 0 ? "entre les rangs (attendu 20)" : "devant un rang (attendu moins)", server(s -> player(s).getHealth()));
			server(s -> {
				player(s).setGameMode(GameType.SPECTATOR);
				return null;
			});
		}
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			p.getInventory().clearContent();
			press(p, r.spot("coffre"));
			press(p, r.spot("coffre"));
			Arcanum.LOGGER.info("[labo] coffre : {} bâton (attendu 1), {} Veilleuses (attendu 4)", p.getInventory().countItem(ModItems.staff(Spells.STONE_COHORT).getItem()), p.getInventory().countItem(WorldOre.WATCHSTONE.gem()));
			return null;
		});
	}

	/** Le Mur des petits : on frappe de gauche à droite jusqu'au creux, puis tout s'allume. Et la fin de la quête. */
	static void niches() throws Exception {
		BlockPos m = server(s -> Hautaccord.spot("niche_3"));
		BlockPos b = server(s -> Hautaccord.spot("gersende"));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set 13000");
		BlastLab.look(b.getX() - 3, b.getZ() - 1.5, b.getY() + 0.4, b.getX() + 0.5, b.getZ() + 0.5, b.getY() + 1.1);
		BlastLab.settle();
		Thread.sleep(1500);
		shot("niches_1_gersende");
		BlastLab.look(m.getX() - 10, m.getZ() - 6, m.getY() + 3, m.getX() + 1, m.getZ(), m.getY() + 2);
		BlastLab.settle();
		shot("niches_2_mur");
		int knocks = server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			p.getInventory().clearContent();
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(WorldOre.WATCHSTONE.gem(), 2));
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.GERSENDE);
			Quests.check(p);
			Arcanum.LOGGER.info("[labo] quête : {} (attendu NICHE)", Quests.current(p, QuestStep.Line.MURVAL));
			int k = 0;
			while (k < 7 && Quests.current(p, QuestStep.Line.MURVAL) == QuestStep.NICHE) {
				press(p, Hautaccord.spot("niche_" + k++));
			}
			return k;
		});
		Arcanum.LOGGER.info("[labo] creux à la frappe {}, niche {}, étape {}", knocks, (Object) server(s -> SmallWall.hollow()), server(s -> Quests.current(player(s), QuestStep.Line.MURVAL)));
		for (int i = 0; i < 6; i++) {
			Thread.sleep(900);
			shot("niches_3_lumieres_" + i);
		}
		BlastLab.look(m.getX() - 4, m.getZ() + 0.5, m.getY() - 0.4, m.getX() + 0.5, m.getZ() + 0.5, m.getY() + 0.4);
		BlastLab.settle();
		shot("niches_4_pres");
		server(s -> {
			ServerPlayer p = player(s);
			long lit = java.util.stream.IntStream.range(0, 7).filter(i -> s.overworld().getBlockState(Hautaccord.spot("niche_" + i)).is(Blocks.CANDLE)).count();
			Quests.reached(p, QuestStep.ORDER);
			String mood = Quests.mood(p, Townsfolk.Who.GERSENDE);
			p.getInventory().clearContent();
			Quests.talked(p, Townsfolk.Who.GERSENDE);
			Quests.talked(p, Townsfolk.Who.GERSENDE);
			Arcanum.LOGGER.info("[labo] bougies {} sur 7 ; elle dirait {} ; fin {}, Veilleuses {} (attendu null et 3)", lit, mood, Quests.current(p, QuestStep.Line.MURVAL), p.getInventory().countItem(WorldOre.WATCHSTONE.gem()));
			return null;
		});
	}

	/** Le puits des Puisatiers : ses vues, l'aspiration sans racine puis contre une racine, la graine, le coffre et la fin de la quête. */
	static void well() throws Exception {
		Ruin r = Ruin.PUISATIERS;
		int g = server(s -> r.spot("entree").getY() - 1);
		double x = r.x() + 0.5;
		double z = r.z() + 0.5;
		double n = Math.hypot(r.x(), r.z());
		double c = -r.x() / n;
		double d = -r.z() / n;
		BlockPos can = server(s -> r.spot("perchoir"));
		BlockPos root = server(s -> r.spot("racine_6"));
		List<View> views = new ArrayList<>(List.of(
			new View("puits_1_loin", x + c * 150 - d * 70, z + d * 150 + c * 70, 60, x + c * 15, z + d * 15, 12), new View("puits_2_haut", x + c * 85, z + d * 85, 60, x + c * 25, z + d * 25, 0), new View("puits_3_entree", x + c * 92, z + d * 92, 3, x, z, 20),
			new View("puits_4_bord", x + c * 56 - d * 3, z + d * 56 + c * 3, 13, x + c * 10, z + d * 10, 6), new View("puits_5_arrosoir", can.getX() + 0.5 + c * 3 - d * 1.5, can.getZ() + 0.5 + d * 3 + c * 1.5, can.getY() - g, can.getX() + 0.5, can.getZ() + 0.5, can.getY() - g + 0.4),
			new View("puits_6_racine", root.getX() + 0.5, root.getZ() + 0.5, root.getY() - g, x + c * 27, z + d * 27, 0), new View("puits_7_porte", x + c * 14, z + d * 14, -6, x, z, -5),
			new View("puits_8_marches", x + 3.5, z, 16, x - 4, z + 3, 13), new View("puits_9_sommet", x + c * 6, z + d * 6, 35, x - c * 6, z - d * 6, 34)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(500);
			shot(v.name());
		}
		if (!only.isBlank() && !only.contains("epreuve")) {
			return;
		}
		for (int k = 0; k < 2; k++) { // contre une racine, puis à mi-chemin entre deux
			BlockPos a = server(s -> r.spot("racine_6"));
			BlockPos b = server(s -> r.spot("racine_7"));
			double px = k == 0 ? a.getX() + 0.5 : (a.getX() + b.getX()) / 2.0 + 0.5;
			double pz = k == 0 ? a.getZ() + 0.5 : (a.getZ() + b.getZ()) / 2.0 + 0.5;
			server(s -> {
				ServerPlayer p = player(s);
				p.getFoodData().setSaturation(0);
				p.getFoodData().setFoodLevel(10);
				p.setHealth(20);
				p.setGameMode(GameType.SURVIVAL);
				return null;
			});
			BlastLab.look(px, pz, a.getY() + 0.3, x + c * 27, z + d * 27, g);
			server(s -> {
				player(s).getAbilities().flying = false;
				player(s).onUpdateAbilities();
				return null;
			});
			for (int j = 0; j < 10; j++) {
				Thread.sleep(900);
				if (j % 2 == 0) {
					shot("puits_epreuve_" + k + "_" + j);
				}
			}
			Arcanum.LOGGER.info("[labo] {} : vie {}", k == 0 ? "contre une racine (attendu 20)" : "sans racine (attendu 15)", server(s -> player(s).getHealth()));
		}
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			p.getInventory().clearContent();
			BlockPos m = r.spot("gueule");
			s.overworld().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(s.overworld(), m.getX() + 0.5, m.getY() - 2, m.getZ() + 0.5, new ItemStack(net.minecraft.world.item.Items.WHEAT_SEEDS)));
			return null;
		});
		Thread.sleep(2500);
		Arcanum.LOGGER.info("[labo] graine : {}", (Object) server(s -> s.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(r.spot("gueule")).inflate(40)).stream().map(e -> e.getItem() + " à " + (e.getY() - r.spot("gueule").getY()) + " du bord").toList().toString()));
		server(s -> {
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			press(p, r.spot("coffre"));
			press(p, r.spot("coffre"));
			Arcanum.LOGGER.info("[labo] coffre : {} bâton (attendu 1), {} Sève-pierres (attendu 4)", p.getInventory().countItem(ModItems.staff(Spells.VOID_MAW).getItem()), p.getInventory().countItem(WorldOre.SAPSTONE.gem()));
			return null;
		});
	}

	/** La branche qui hésite : une course la fait reculer, trois attentes la font aboutir, et tout fleurit. */
	static void branches() throws Exception {
		BlockPos g = server(s -> Hautaccord.spot("garance"));
		BlockPos tree = server(s -> Hautaccord.spot("arbre"));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		BlastLab.look(g.getX() + 0.5, g.getZ() + 3.3, g.getY() + 0.4, g.getX() + 0.5, g.getZ() + 0.5, g.getY() + 1.1);
		BlastLab.settle();
		Thread.sleep(1500);
		shot("branches_1_garance");
		double vx = (g.getX() - tree.getX()) * 2.9;
		double vz = (g.getZ() - tree.getZ()) * 2.9;
		BlastLab.look(tree.getX() + vx, tree.getZ() + vz, tree.getY() + 7, tree.getX(), tree.getZ(), tree.getY() + 5);
		BlastLab.settle();
		shot("branches_2_cour");
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().clearContent();
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(WorldOre.SAPSTONE.gem(), 2));
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.GARANCE);
			Quests.check(p);
			Arcanum.LOGGER.info("[labo] quête : {} (attendu BRANCH)", Quests.current(p, QuestStep.Line.SEVE));
			press(p, tree.above());
			return null;
		});
		for (int i = 0; i < SlowBranch.BRANCHES; i++) {
			int branch = i;
			BlockPos u = server(s -> SlowBranch.under(tree, Hautaccord.spot("branche_" + branch)));
			BlockPos door = server(s -> Hautaccord.spot("branche_" + branch));
			BlastLab.look(u.getX() + 0.5, u.getZ() + 0.5, u.getY(), door.getX(), door.getZ(), u.getY() + 2);
			if (i == 0) {
				Thread.sleep(3500);
				int before = server(s -> SlowBranch.grown(branch));
				server(s -> {
					player(s).setSprinting(true);
					return null;
				});
				Thread.sleep(700);
				Arcanum.LOGGER.info("[labo] avant la course {}, après {} (attendu moins)", before, (Object) server(s -> SlowBranch.grown(branch)));
				server(s -> {
					player(s).setSprinting(false);
					return null;
				});
			}
			long end = System.currentTimeMillis() + 15000;
			while (System.currentTimeMillis() < end && server(s -> Quests.current(player(s), QuestStep.Line.SEVE) == QuestStep.BRANCH && SlowBranch.grown(branch) < SlowBranch.path(tree, door).size())) {
				Thread.sleep(200);
			}
			shot("branches_3_dessous_" + i);
		}
		Thread.sleep(400);
		server(s -> {
			player(s).setGameMode(GameType.SPECTATOR);
			Arcanum.LOGGER.info("[labo] étape {} (attendu null)", (Object) Quests.current(player(s), QuestStep.Line.SEVE));
			return null;
		});
		BlastLab.look(tree.getX() + vx, tree.getZ() + vz, tree.getY() + 9, tree.getX(), tree.getZ(), tree.getY() + 5);
		BlastLab.settle();
		shot("branches_4_fleurs");
		BlockPos door = server(s -> Hautaccord.spot("branche_0"));
		BlastLab.look(tree.getX() * 0.2 + door.getX() * 0.8, tree.getZ() * 0.2 + door.getZ() * 0.8, door.getY() + 1, door.getX() * 2 - tree.getX(), door.getZ() * 2 - tree.getZ(), door.getY() + 1);
		BlastLab.settle();
		shot("branches_5_dessus");
	}

	/** Le relais des Cavaliers d'orage : ses vues, le passage reçu sur la ligne puis attendu au refuge, le coffre et la fin de la quête. */
	static void relay() throws Exception {
		Ruin r = Ruin.CAVALIERS;
		int g = server(s -> r.spot("entree").getY() - 1);
		double x = r.x() + 0.5;
		double z = r.z() + 0.5;
		double n = Math.hypot(r.x(), r.z());
		double c = -r.x() / n;
		double d = -r.z() / n;
		BlockPos bag = server(s -> r.spot("perchoir"));
		BlockPos safe = server(s -> r.spot("refuge_1"));
		List<View> views = new ArrayList<>(List.of(
			new View("relais_1_loin", x + c * 150 - d * 60, z + d * 150 + c * 60, 50, x, z, 18), new View("relais_2_cote", x - d * 120, z + c * 120, 45, x, z, 15), new View("relais_3_entree", x + c * 90, z + d * 90, 2, x, z, 20),
			new View("relais_4_ligne", x + c * 66, z + d * 66, 10, x, z, 15), new View("relais_5_refuge", x + c * 53, z + d * 53, 10, safe.getX() + 0.5, safe.getZ() + 0.5, 11), new View("relais_6_porte", x + c * 17, z + d * 17, 10, x - c * 4, z - d * 4, 13),
			new View("relais_7_tourelle", x - d * 7, z + c * 7, 10, x - d * 20, z + c * 20, 12), new View("relais_8_marches", x - d * 20 + 3.5, z + c * 20, 17, x - d * 20 - 4, z + c * 20 + 3, 14), new View("relais_9_sommet", x + c * 6, z + d * 6, 39, x - c * 7, z - d * 7, 39.5),
			new View("relais_a_sac", bag.getX() + 0.5 + c * 2.2, bag.getZ() + 0.5 + d * 2.2, 39.4, bag.getX() + 0.5, bag.getZ() + 0.5, 40.5), new View("relais_b_dessous", x + c * 50 - d * 9, z + d * 50 + c * 9, 1, x + c * 20, z + d * 20, 8), new View("relais_c_retour", x + c * 9, z + d * 9, 39, x + c * 80, z + d * 80, 9),
			new View("relais_d_haut", x + c * 60 - d * 20, z + d * 60 + c * 20, 75, x, z, 5)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, false); // d'abord le lieu seul, sans l'orage
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(500);
			shot(v.name());
		}
		if (!only.isBlank() && !only.contains("epreuve")) {
			return;
		}
		server(s -> {
			Adventure.set(s, true);
			return null;
		});
		for (int k = 0; k < 2; k++) { // au milieu de la ligne, puis au refuge juste à côté
			double px = k == 0 ? x + c * 46 : safe.getX() + 0.5;
			double pz = k == 0 ? z + d * 46 : safe.getZ() + 0.5;
			BlastLab.look(px, pz, g + 10, x, z, g + 14);
			server(s -> {
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				p.getAbilities().flying = false;
				p.onUpdateAbilities();
				p.getFoodData().setSaturation(0);
				p.getFoodData().setFoodLevel(10);
				p.setHealth(20);
				return null;
			});
			for (int j = 0; j < 48; j++) {
				Thread.sleep(220);
				if (j % 2 == 0) {
					shot("relais_epreuve_" + k + "_" + (j < 10 ? "0" : "") + j);
				}
			}
			Arcanum.LOGGER.info("[labo] {} : vie {}, à {} du verre, {} ms par tick", k == 0 ? "sur la ligne (attendu 14)" : "au refuge (attendu 20)", server(s -> player(s).getHealth()), server(s -> player(s).getY() - g - 10), server(s -> s.getAverageTickTimeNanos() / 1.0E6));
		}
		server(s -> {
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			press(p, r.spot("coffre"));
			press(p, r.spot("coffre"));
			Arcanum.LOGGER.info("[labo] coffre : {} bâton (attendu 1), {} Pierres-plume (attendu 4)", p.getInventory().countItem(ModItems.staff(Spells.THUNDER_DRAGON).getItem()), p.getInventory().countItem(WorldOre.PLUMESTONE.gem()));
			return null;
		});
	}

	/** « look » fait voler : ici, le joueur retombe sur ses pieds. */
	private static void land() {
		server(s -> {
			player(s).getAbilities().flying = false;
			player(s).onUpdateAbilities();
			return null;
		});
	}

	private static void keys(boolean up, boolean jump) {
		BlastLab.client(() -> {
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			mc.options.keyUp.setDown(up);
			mc.options.keyJump.setDown(jump);
			return null;
		});
	}

	/** Le courrier d'Isaut, joué pour de vrai : l'échelle, un saut trop tôt, puis les trois vents, avec les touches du joueur. */
	static void letters() throws Exception {
		BlockPos i = server(s -> Hautaccord.spot("isaut"));
		BlockPos[] perch = new BlockPos[4];
		for (int k = 0; k < 4; k++) {
			int n = k;
			perch[k] = server(s -> Hautaccord.spot("perchoir_" + n));
		}
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		BlastLab.look(i.getX() - 1.7, i.getZ() + 0.9, i.getY() + 0.1, i.getX() + 0.5, i.getZ() + 0.5, i.getY() + 1.2);
		BlastLab.settle();
		Thread.sleep(1500);
		shot("lettres_1_isaut");
		int foot = server(s -> (int) Hautaccord.ground()) + 1;
		BlastLab.look(perch[0].getX() - 11, perch[0].getZ() + 5, foot, perch[0].getX() + 3, perch[0].getZ() - 5, foot + 9);
		BlastLab.settle();
		shot("lettres_2_dessous");
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
			p.getInventory().clearContent();
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(WorldOre.PLUMESTONE.gem()));
			return null;
		});
		BlastLab.look(perch[0].getX() - 4.2, perch[0].getZ() + 0.5, foot, perch[0].getX(), perch[0].getZ() + 0.5, foot + 1.62);
		land();
		Thread.sleep(500);
		keys(true, true);
		BlastLab.await(() -> server(s -> player(s).getY() >= perch[0].getY() && player(s).getX() > perch[0].getX() - 3), 12);
		keys(false, false);
		Thread.sleep(500);
		Arcanum.LOGGER.info("[labo] échelle : à {} du plancher (attendu 0)", (Object) server(s -> player(s).getY() - perch[0].getY()));
		server(s -> {
			ServerPlayer p = player(s);
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.ISAUT);
			Quests.check(p);
			Arcanum.LOGGER.info("[labo] quête : {} (attendu MAIL)", Quests.current(p, QuestStep.Line.BRISES));
			press(p, Hautaccord.spot("rose"));
			return null;
		});
		for (int k = -1; k < 3; k++) {
			int wind = Math.max(k, 0);
			int wanted = k < 0 ? WindMail.CALM : WindMail.BLOW;
			BlockPos a = perch[wind];
			BlockPos b = perch[wind + 1];
			int dx = Integer.signum(b.getX() - a.getX());
			int dz = Integer.signum(b.getZ() - a.getZ());
			BlastLab.look(a.getX() + 0.5 + dx, a.getZ() + 0.5 + dz, a.getY(), b.getX() + 0.5, b.getZ() + 0.5, b.getY() + 1);
			land();
			Thread.sleep(700);
			shot("lettres_3_attente_" + (k + 1));
			BlastLab.await(() -> server(s -> WindMail.shown(wind)) != wanted, 12);
			BlastLab.await(() -> server(s -> WindMail.shown(wind)) == wanted, 12);
			Thread.sleep(250); // le temps que la manche se voie
			shot("lettres_4_manche_" + (k + 1));
			keys(true, true);
			Thread.sleep(700);
			keys(false, false);
			shot("lettres_5_vol_" + (k + 1));
			Thread.sleep(700);
			if (k == 2) {
				BlastLab.await(() -> server(s -> Quests.current(player(s), QuestStep.Line.BRISES)) != QuestStep.MAIL, 10);
				for (int j = 0; j < 4; j++) {
					Thread.sleep(250);
					shot("lettres_6_envol_" + j);
				}
				Arcanum.LOGGER.info("[labo] {} ms par tick dans la cour", (Object) server(s -> s.getAverageTickTimeNanos() / 1.0E6));
			} else {
				Thread.sleep(1100);
			}
			Arcanum.LOGGER.info("[labo] vent {} : à {} du perchoir suivant (attendu {}), vie {}, étape {}", k, server(s -> Math.round(player(s).position().distanceTo(Vec3.atBottomCenterOf(b)))), k < 0 ? "loin, sur le pré" : "moins de 4", server(s -> player(s).getHealth()), server(s -> Quests.current(player(s), QuestStep.Line.BRISES)));
		}
		BlockPos top = server(s -> Ruin.CAVALIERS.spot("sommet"));
		BlastLab.look(top.getX() + 0.5, top.getZ() + 0.5, top.getY(), Ruin.CAVALIERS.x(), Ruin.CAVALIERS.z(), top.getY());
		Thread.sleep(5000);
		server(s -> {
			ServerPlayer p = player(s);
			QuestStep now = Quests.current(p, QuestStep.Line.BRISES);
			p.getInventory().clearContent();
			Quests.talked(p, Townsfolk.Who.ISAUT);
			Arcanum.LOGGER.info("[labo] en haut du relais : {} (attendu LETTER) ; après Isaut : {} (attendu null), {} Pierres-plume (attendu 3)", now, Quests.current(p, QuestStep.Line.BRISES), p.getInventory().countItem(WorldOre.PLUMESTONE.gem()));
			return null;
		});
	}

	/** Images et ticks par seconde là où la ville pèse le plus, dix secondes à chaque endroit. */
	static void measure() throws Exception {
		Ruin r = Ruin.MACONS;
		double n = Math.hypot(r.x(), r.z());
		double c = -r.x() / n;
		double d = -r.z() / n;
		int g = server(s -> r.spot("entree").getY() - 1);
		List<View> views = List.of(new View("toits de la ville et la tour", 118, -80, 130, 0, 0, 100), new View("rue de Braséane", 88, -40, 86, 150, -68, 94),
			new View("devant les 29 soldats", r.x() + c * 90, r.z() + d * 90, g + 3, r.x(), r.z(), g + 8));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), v.y(), v.tx(), v.tz(), v.ty());
			BlastLab.settle();
			Thread.sleep(3000);
			int sum = 0;
			int low = Integer.MAX_VALUE;
			for (int i = 0; i < 10; i++) {
				Thread.sleep(1000);
				int fps = net.minecraft.client.Minecraft.getInstance().getFps();
				sum += fps;
				low = Math.min(low, fps);
			}
			double tick = server(s -> s.getAverageTickTimeNanos() / 1e6);
			shot("mesure_" + views.indexOf(v));
			Arcanum.LOGGER.info("[labo] mesure, {} : {} images/s en moyenne, {} au pire, tick {} ms", v.name(), sum / 10, low, String.format("%.1f", tick));
		}
	}

	private static void press(ServerPlayer p, BlockPos at) {
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(p, p.level(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
	}

	/** Une galerie de pierre sombre, loin sous terre : les monstres du jeu touchés par la crue, puis ceux de Braséane et leurs gestes. */
	static void creatures() throws Exception {
		int floor = -44;
		server(s -> {
			for (BlockPos p : BlockPos.betweenClosed(-14, floor - 1, -14, 14, floor + 11, 14)) {
				boolean wall = p.getY() < floor || p.getY() > floor + 10 || Math.abs(p.getX()) == 14 || Math.abs(p.getZ()) == 14;
				boolean lava = p.getY() == floor - 1 && p.getZ() == -11 && Math.abs(p.getX()) < 12;
				s.overworld().setBlock(p, (lava ? Blocks.LAVA : wall ? Blocks.DEEPSLATE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
			}
			s.getGameRules().set(GameRules.SPAWN_MOBS, false, s);
			player(s).setGameMode(GameType.CREATIVE);
			return null;
		});
		BlastLab.look(0.5, 4, floor, 0.5, -6, floor + 1);
		BlastLab.settle();
		Mob[] shown = new Mob[6];
		server(s -> {
			EntityType<?>[] types = {EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.CREEPER, EntityTypes.SPIDER, EntityTypes.ZOMBIE, EntityTypes.ENDERMAN};
			for (int i = 0; i < types.length; i++) {
				shown[i] = pose(s.overworld(), (EntityType<? extends Mob>) types[i], i * 2 - 5, floor, -3);
				Flood.touch(shown[i], i < 3 ? Flood.VIOLET : Flood.RED);
			}
			return null;
		});
		Thread.sleep(1500);
		shot("monstres_1_crue");
		server(s -> {
			for (Mob m : shown) {
				m.discard();
			}
			shown[0] = pose(s.overworld(), CreatureSpawns.SCORION, -3, floor, 0);
			shown[1] = pose(s.overworld(), CreatureSpawns.SOUFFLEUR, 0, floor, 0);
			shown[2] = pose(s.overworld(), CreatureSpawns.HAUT_FOURNEAU, 4, floor, -5);
			return null;
		});
		Thread.sleep(1500);
		shot("monstres_2_braseane");
		// chacun attaque un mouton posé devant la caméra
		for (int i = 0; i < 3; i++) {
			int which = i;
			server(s -> {
				for (Mob m : shown) {
					if (m != null) {
						m.discard();
					}
				}
				Mob prey = pose(s.overworld(), EntityTypes.SHEEP, 2, floor, -2);
				prey.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
				prey.setHealth(900);
				shown[1] = prey;
				shown[0] = CreatureSpawns.all().get(which).spawn(s.overworld(), new BlockPos(which == 0 ? 0 : -3, floor, which == 2 ? -4 : -2), EntitySpawnReason.COMMAND);
				shown[0].setTarget(prey);
				return null;
			});
			for (int k = 0; k < (which == 2 ? 8 : 5); k++) {
				Thread.sleep(which == 2 ? 900 : 700);
				shot("monstres_" + (3 + which) + "_attaque_" + k);
			}
		}
		server(s -> {
			Combat.mark(shown[0], Mark.WET, 100);
			return null;
		});
		Thread.sleep(3600);
		shot("monstres_6_coque_durcie");
		server(s -> {
			shown[0].hurtServer(s.overworld(), shown[0].damageSources().indirectMagic(player(s), player(s)), 40);
			return null;
		});
		Thread.sleep(900);
		shot("monstres_7_coque_cassee");
	}

	private static Mob pose(ServerLevel level, EntityType<? extends Mob> type, int x, int y, int z) {
		Mob m = type.spawn(level, new BlockPos(x, y, z), EntitySpawnReason.COMMAND);
		m.setNoAi(true);
		m.setSilent(true);
		m.snapTo(x + 0.5, y, z + 0.5, 0, 0);
		m.setYHeadRot(0);
		m.setYBodyRot(0);
		return m;
	}

	private static void page(String name) throws Exception {
		server(s -> {
			Quests.open(player(s));
			return null;
		});
		Thread.sleep(900);
		shot(name);
	}

	/** La cour de la Grande Presse : ses vues, puis la page jouée en entier, une erreur comprise. */
	static void page() throws Exception {
		BlockPos o = server(s -> Hautaccord.spot("registre"));
		BlockPos who = server(s -> Hautaccord.spot("colombe"));
		double x = o.getX() + 0.5;
		double z = o.getZ() + 0.5;
		int y = o.getY();
		int d = Integer.signum(who.getZ() - o.getZ()); // la cour s'éloigne de la rue de ce côté
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		BlockPos press = server(s -> Hautaccord.spot("presse"));
		int e = Integer.signum(o.getX() - press.getX()); // vers la casse
		List<View> views = List.of(new View("page_1_rue", x + e * 4, z - d * 22, y + 7, x, z, y + 4), new View("page_2_cour", x, z - d * 12, y + 2, x, z + d * 4, y + 3), new View("page_3_casse", x + e * 3, z - d * 4, y + 1.7, x + e * 10, z - d * 3, y + 1),
			new View("page_4_presse", x - e * 1, z - d * 7, y + 2, x - e * 10, z - d * 4, y + 6), new View("page_5_haut", x + e * 14, z - d * 20, y + 20, x, z, y + 2));
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), v.y(), v.tx(), v.tz(), v.ty());
			BlastLab.settle();
			Thread.sleep(1200);
			shot(v.name());
		}
		BlastLab.look(x + e * 0.5, z - d * 11, y + 2.2, x + e * 0.5, z, y);
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			p.getInventory().clearContent();
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(WorldOre.HARD_INK.gem()));
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.COLOMBE);
			Quests.check(p);
			Arcanum.LOGGER.info("[labo] quête : {} (attendu FORGOTTEN)", Quests.current(p, QuestStep.Line.MARGE));
			press(p, o);
			return null;
		});
		boolean wrong = false;
		for (int k = 0; k < 90; k++) {
			Thread.sleep(700);
			int[] st = server(s -> com.tsukanix.arcanum.quest.FadingPage.state());
			if (k == 3) {
				shot("page_6_regarde");
			}
			if (st[1] == 3) {
				List<Integer> lost = server(s -> com.tsukanix.arcanum.quest.FadingPage.lost());
				Arcanum.LOGGER.info("[labo] page {} : {} pupitre(s) vide(s), attendu {}", st[0], server(s -> {
					int empty = 0;
					for (int j = 0; j < com.tsukanix.arcanum.quest.FadingPage.DESKS; j++) {
						empty += s.overworld().getBlockState(Hautaccord.spot("oubli_" + j)).isAir() ? 1 : 0;
					}
					return empty;
				}), lost.size());
				Thread.sleep(900);
				shot("page_7_oubli_" + st[0] + "_" + lost.size());
				if (!wrong) { // un caractère qui n'a jamais été là
					wrong = true;
					server(s -> {
						ServerPlayer p = player(s);
						for (int i = 0; i < com.tsukanix.arcanum.quest.FadingPage.THINGS && com.tsukanix.arcanum.quest.FadingPage.state()[1] == 3; i++) {
							boolean there = false;
							for (int j = 0; j < com.tsukanix.arcanum.quest.FadingPage.DESKS; j++) {
								there |= p.level().getBlockState(Hautaccord.spot("oubli_" + j)).is(com.tsukanix.arcanum.quest.FadingPage.thing(i).getBlock());
							}
							if (!there && !lost.contains(i)) {
								press(p, Hautaccord.spot("lettre_" + i));
							}
						}
						Arcanum.LOGGER.info("[labo] après une erreur : étape {} (attendu 1)", com.tsukanix.arcanum.quest.FadingPage.state()[1]);
						return null;
					});
					continue;
				}
				server(s -> {
					press(player(s), Hautaccord.spot("lettre_" + lost.getFirst()));
					return null;
				});
				Thread.sleep(200);
				shot("page_8_presse_" + st[0] + "_" + lost.size());
			}
			if (st[1] == 5) {
				break;
			}
		}
		Thread.sleep(3500);
		shot("page_9_disparue");
		server(s -> {
			press(player(s), Hautaccord.spot("lettre_" + com.tsukanix.arcanum.quest.FadingPage.THINGS));
			return null;
		});
		Thread.sleep(1500);
		shot("page_a_revenue");
		Thread.sleep(4500);
		shot("page_b_fin");
		BlastLab.look(x + e * 1, z - d * 1.2, y + 0.4, who.getX() + 0.5, who.getZ() + 0.5, y + 1);
		Thread.sleep(1500);
		shot("page_c_colombe");
		server(s -> {
			Arcanum.LOGGER.info("[labo] fin : étape {} (attendu COURT)", Quests.current(player(s), QuestStep.Line.MARGE));
			return null;
		});
	}

	/** Le bourg des Horlogers : ses vues, la seconde passée immobile puis en marchant, le coffre, et la fin de la quête. */
	static void stopped() throws Exception {
		Ruin r = Ruin.HORLOGERS;
		int g = server(s -> r.spot("entree").getY() - 1);
		double x = r.x() + 0.5;
		double z = r.z() + 0.5;
		BlockPos rest = server(s -> r.spot("palier_3"));
		List<View> views = new ArrayList<>(List.of(
			new View("bourg_1_loin", x + 60, z + 140, 66, x, z + 10, 20), new View("bourg_2_haut", x + 6, z + 74, 96, x, z + 4, 0), new View("bourg_3_entree", x, z + 88, 2, x, z, 22),
			new View("bourg_4_place", x - 12, z + 34, 1, x, z, 17), new View("bourg_5_onze", x - 6, z + 22, 1, x + 26, z + 38, 9), new View("bourg_6_une", x + 6, z + 22, 1, x - 26, z + 38, 9),
			new View("bourg_7_escalier", rest.getX() + 0.5, rest.getZ() + 0.5, rest.getY() - g, x - (rest.getZ() - z) * 0.6, z + (rest.getX() - x) * 0.6, rest.getY() - g + 5), new View("bourg_8_cote", x - 40, z + 14, 30, x, z, 22),
			new View("bourg_9_chambre", x + 4.5, z - 5, 35, x - 4, z + 0.5, 35.6), new View("bourg_a_tasse", x - 1.6, z - 0.4, 34.4, x - 3.4, z - 2, 35.2), new View("bourg_b_atelier", x, z + 5, 1, x, z - 5, 2),
			new View("bourg_c_neuf", x + 2, z - 18, 1, x + 44, z + 6, 9)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(500);
			shot(v.name());
		}
		if (!only.isBlank() && !only.contains("epreuve")) {
			return;
		}
		Arcanum.LOGGER.info("[labo] pierres en l'air : {}", (Object) server(s -> StoppedHour.hanging()));
		for (int k = 0; k < 2; k++) { // immobile, puis en marchant
			int walk = k;
			server(s -> {
				ServerPlayer p = player(s);
				p.getFoodData().setSaturation(0);
				p.getFoodData().setFoodLevel(10);
				p.setHealth(20);
				p.setGameMode(GameType.SURVIVAL);
				return null;
			});
			BlastLab.look(rest.getX() + 0.5, rest.getZ() + 0.5, rest.getY() + 0.1, x, z, rest.getY() + 2);
			server(s -> {
				player(s).getAbilities().flying = false;
				player(s).onUpdateAbilities();
				return null;
			});
			while (server(s -> StoppedHour.clock()) != 140) {
				Thread.sleep(5);
			}
			shot("bourg_epreuve_" + k + "_avant");
			for (int j = 0; j < 24; j++) {
				int step = j;
				server(s -> {
					if (walk == 1) {
						ServerPlayer p = player(s);
						p.teleportTo(p.getX(), p.getY() + (step == 0 ? 0.01 : 0), p.getZ() + 0.09);
					}
					return null;
				});
				Thread.sleep(50);
			}
			shot("bourg_epreuve_" + k + "_apres");
			Thread.sleep(1500);
			Arcanum.LOGGER.info("[labo] {} : vie {}, à {} du palier", k == 0 ? "immobile (attendu 20)" : "en marchant (attendu 16)", server(s -> player(s).getHealth()), server(s -> Math.round(player(s).position().distanceTo(Vec3.atBottomCenterOf(rest)) * 10) / 10.0));
		}
		Arcanum.LOGGER.info("[labo] bourg : {} ms par tick", (Object) server(s -> Math.round(s.getAverageTickTimeNanos() / 1e4) / 100.0));
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			for (QuestStep q : new QuestStep[] {QuestStep.AMBROISE, QuestStep.VIGIL_TEAR, QuestStep.VIGIL, QuestStep.SLOW_TOWN}) {
				Quests.reached(p, q);
			}
			String mood = Quests.mood(p, Townsfolk.Who.AMBROISE);
			p.getInventory().clearContent();
			press(p, r.spot("coffre"));
			press(p, r.spot("coffre"));
			Arcanum.LOGGER.info("[labo] coffre : {} bâton (attendu 1), {} Larmes (attendu 4)", p.getInventory().countItem(ModItems.staff(Spells.SLOW_HOUR).getItem()), p.getInventory().countItem(WorldOre.VIGIL_TEAR.gem()));
			p.getInventory().clearContent();
			Quests.talked(p, Townsfolk.Who.AMBROISE);
			Quests.talked(p, Townsfolk.Who.AMBROISE);
			Arcanum.LOGGER.info("[labo] il dirait {}, puis {} ; fin {}, Larmes {} (attendu null et 3)", mood, Quests.mood(p, Townsfolk.Who.AMBROISE), Quests.current(p, QuestStep.Line.BLANCVEILLE), p.getInventory().countItem(WorldOre.VIGIL_TEAR.gem()));
			return null;
		});
	}

	/** La dernière veillée : la ruelle éteinte, un regard trop tôt, les six chaises, et ceux qu'on voit enfin. */
	static void vigil() throws Exception {
		BlockPos a = server(s -> Hautaccord.spot("ambroise"));
		BlockPos table = server(s -> Hautaccord.spot("veille_table"));
		int g = a.getY();
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set 18000");
		BlastLab.look(a.getX() - 2.6, a.getZ() + 0.9, g + 0.3, a.getX() + 0.5, a.getZ() + 0.3, g + 1.2);
		BlastLab.settle();
		Thread.sleep(1500);
		shot("veillee_1_ambroise");
		BlastLab.look(a.getX() - 5, table.getZ() + 0.5, g + 2, table.getX() + 14, table.getZ() + 0.5, g + 3);
		BlastLab.settle();
		shot("veillee_2_ruelle");
		BlastLab.look(table.getX() + 5, table.getZ() + 2.5, g, table.getX() + 14, table.getZ() - 5, g + 1);
		Thread.sleep(800);
		shot("veillee_3_chaise");
		BlastLab.command("time set noon");
		BlastLab.look(a.getX() - 16, table.getZ() + 22, g + 18, table.getX() + 10, table.getZ() + 0.5, g + 4);
		BlastLab.settle();
		shot("veillee_4_jour");
		BlastLab.command("time set 18000");
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().clearContent();
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(WorldOre.VIGIL_TEAR.gem(), 2));
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.AMBROISE);
			Quests.check(p);
			Arcanum.LOGGER.info("[labo] quête : {} (attendu VIGIL)", Quests.current(p, QuestStep.Line.BLANCVEILLE));
			press(p, table);
			return null;
		});
		for (int i = 0; i < LastVigil.CHAIRS; i++) {
			int n = i;
			BlockPos chair = server(s -> Hautaccord.spot("veille_chaise_" + n));
			double yaw = Math.toRadians(server(s -> Hautaccord.yaw("veille_chaise_" + n)));
			double x = chair.getX() + 0.5 - Math.sin(yaw) * (i == 5 ? -2.3 : 2.3);
			double z = chair.getZ() + 0.5 + Math.cos(yaw) * (i == 5 ? -2.3 : 2.3);
			if (i == 0) { // il regarde trop tôt
				BlastLab.look(x, z, g, 2 * x - chair.getX() - 0.5, 2 * z - chair.getZ() - 0.5, g + 1.6);
				Thread.sleep(2000);
				BlastLab.look(x, z, g, chair.getX() + 0.5, chair.getZ() + 0.5, g + 0.6);
				Thread.sleep(600);
				shot("veillee_5_trop_tot");
				Arcanum.LOGGER.info("[labo] regard trop tôt : {} assis (attendu 0)", (Object) server(s -> LastVigil.seated()));
			}
			BlastLab.look(x, z, g, 2 * x - chair.getX() - 0.5, 2 * z - chair.getZ() - 0.5, g + 1.6);
			Thread.sleep(2600);
			if (i == 3) {
				shot("veillee_6_attente");
			}
			Thread.sleep(2400);
			Arcanum.LOGGER.info("[labo] chaise {} : {} assis (attendu {})", i, server(s -> LastVigil.seated()), i + 1);
		}
		server(s -> {
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.look(table.getX() - 3.5, table.getZ() + 0.9, g + 0.6, table.getX() + 14, table.getZ() + 0.5, g + 1.5);
		Thread.sleep(1500);
		shot("veillee_7_tous");
		BlastLab.look(table.getX() + 5.5, table.getZ() + 0.5, g + 0.4, table.getX() + 16, table.getZ() - 2.5, g + 1);
		Thread.sleep(700);
		shot("veillee_8_assis");
		Arcanum.LOGGER.info("[labo] veillée : {} ms par tick", (Object) server(s -> Math.round(s.getAverageTickTimeNanos() / 1e4) / 100.0));
		Arcanum.LOGGER.info("[labo] silhouettes {}, étape {} (attendu 6 et null)", server(s -> LastVigil.shown()), server(s -> Quests.current(player(s), QuestStep.Line.BLANCVEILLE)));
		Thread.sleep(16000);
		BlastLab.look(a.getX() - 5, table.getZ() + 0.5, g + 2, table.getX() + 14, table.getZ() + 0.5, g + 3);
		Thread.sleep(800);
		shot("veillee_9_apres");
		Arcanum.LOGGER.info("[labo] silhouettes {} (attendu 0)", (Object) server(s -> LastVigil.shown()));
	}

	/** Le guet d'Isarde : ses vues, une fausse alerte, puis les trois visiteurs jusqu'à la table. */
	static void watch() throws Exception {
		BlockPos w = server(s -> Hautaccord.spot("lunette"));
		BlockPos i = server(s -> Hautaccord.spot("isarde"));
		BlockPos far = server(s -> Hautaccord.spot("horizon"));
		BlockPos step = server(s -> Hautaccord.spot("pas"));
		BlockPos door = server(s -> Hautaccord.spot("seuil_guet"));
		double n = Math.hypot(far.getX() - step.getX(), far.getZ() - step.getZ());
		double c = (far.getX() - step.getX()) / n;
		double d = (far.getZ() - step.getZ()) / n;
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		double x0 = step.getX() - c * 8 + 0.5;
		double z0 = step.getZ() - d * 8 + 0.5;
		int y0 = door.getY();
		List<View> views = List.of(new View("guet_1_rue", x0 + c * 34, z0 + d * 34, y0 + 4, x0, z0, y0 + 13), new View("guet_2_dedans", x0 - c * 30 - d * 6, z0 - d * 30 + c * 6, y0 + 5, x0, z0, y0 + 11),
			new View("guet_3_chambre", x0 - c * 3.5 + d * 5, z0 - d * 3.5 - c * 5, y0 + 10, x0 + c * 5, z0 + d * 5, y0 + 9.6), new View("guet_4_porte", x0 - c * 5, z0 - d * 5, y0 + 1, x0 + d * 6 + c, z0 - c * 6 + d, y0 + 1),
			new View("guet_5_lit", x0 - c * 3 + d * 5, z0 - d * 3 - c * 5, y0 + 10, x0 - d * 12, z0 + c * 12, y0 + 10), new View("guet_5_eau", x0 + c * 2 + d * 3, z0 + d * 2 - c * 3, y0 + 1, x0 - d * 9, z0 + c * 9, y0 + 1), new View("guet_5_tour", x0 + c * 3, z0 + d * 3, y0 + 10, x0 - c * 50, z0 - d * 50, y0 + 22));
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), v.y(), v.tx(), v.tz(), v.ty());
			BlastLab.settle();
			Thread.sleep(1500);
			shot(v.name());
		}
		BlastLab.look(x0 + c * 3.6 + d * 0.5, z0 + d * 3.6 - c * 0.5, y0 + 9.4, x0 + c * 24, z0 + d * 24, y0 + 1);
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			p.getInventory().clearContent();
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(WorldOre.NOON_GLASS.gem()));
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.ISARDE);
			Quests.check(p);
			Arcanum.LOGGER.info("[labo] quête : {} (attendu HORIZON)", Quests.current(p, QuestStep.Line.MIDI));
			press(p, Hautaccord.spot("lunette"));
			return null;
		});
		boolean rung = false;
		int last = -1;
		for (int k = 0; k < 70; k++) {
			Thread.sleep(1500);
			int[] st = server(s -> com.tsukanix.arcanum.quest.Horizon.state());
			if (!rung && k == 6) {
				rung = true;
				server(s -> {
					press(player(s), Hautaccord.spot("gong"));
					return null;
				});
				Thread.sleep(700);
				shot("guet_5_fuite");
				server(s -> {
					Arcanum.LOGGER.info("[labo] après la cloche : " + com.tsukanix.arcanum.quest.Horizon.state()[1] + " (attendu 2)");
					return null;
				});
			}
			net.minecraft.world.phys.Vec3 at = server(s -> com.tsukanix.arcanum.quest.Horizon.walker());
			if (rung && at != null && st[1] == 1 && k % 6 == 0) {
				server(s -> {
					press(player(s), Hautaccord.spot("lunette"));
					return null;
				});
				Thread.sleep(500);
				shot("guet_8_lunette_" + st[0] + "_" + k);
			}
			if (rung && at != null && st[1] == 1) {
				double left = Math.hypot(at.x - step.getX(), at.z - step.getZ());
				if (left > 12 && left < 34 && k % 3 == 0) {
					shot("guet_6_" + st[0] + "_" + (int) left);
				}
			}
			if (st[0] != last) {
				last = st[0];
			}
			if (st[1] == 3) {
				break;
			}
		}
		BlastLab.look(x0 + c * 3 + d * 5, z0 + d * 3 - c * 5, y0 + 10, x0 - c * 3 - d * 2, z0 - d * 3 + c * 2, y0 + 9.6);
		Thread.sleep(1500);
		shot("guet_7_table");
		server(s -> {
			Arcanum.LOGGER.info("[labo] fin : état " + com.tsukanix.arcanum.quest.Horizon.state()[1] + " (attendu 3), étape " + Quests.current(player(s), QuestStep.Line.MIDI));
			return null;
		});
	}

	/** La cour de Firmin : un essai par l'escalier, qui échoue, puis un essai par la barque. */
	static void tide() throws Exception {
		BlockPos f = server(s -> Hautaccord.spot("firmin"));
		BlockPos b = server(s -> Hautaccord.spot("barque"));
		BlockPos up = server(s -> Hautaccord.spot("balcon"));
		double dx = Integer.signum(Integer.compare(up.getX(), b.getX())) * (Math.abs(up.getX() - b.getX()) > 1 ? 1 : 0);
		double dz = Integer.signum(Integer.compare(up.getZ(), b.getZ())) * (Math.abs(up.getZ() - b.getZ()) > 1 ? 1 : 0);
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		List<View> views = List.of(new View("maree_1_firmin", f.getX() + 0.5 - dx * 3, f.getZ() + 0.5 - dz * 3, f.getY() + 0.4, f.getX() + 0.5, f.getZ() + 0.5, f.getY() + 1),
			new View("maree_2_rue", b.getX() + 0.5 - dx * 20 + dz * 6, b.getZ() + 0.5 - dz * 20 + dx * 6, up.getY() + 6, up.getX(), up.getZ(), up.getY() + 1),
			new View("maree_3_fond", b.getX() + 0.5 - dx * 5 + dz * 5, b.getZ() + 0.5 - dz * 5 + dx * 5, b.getY() + 1, up.getX() + dx * 4, up.getZ() + dz * 4, b.getY() + 2),
			new View("maree_4_dessus", b.getX() + 0.5 - dx * 7, b.getZ() + 0.5 - dz * 7, up.getY() + 9, b.getX() + dx * 3, b.getZ() + dz * 3, b.getY() + 2));
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), v.y(), v.tx(), v.tz(), v.ty());
			BlastLab.settle();
			Thread.sleep(1500);
			shot(v.name());
		}
		for (int round = 0; round < 2; round++) {
			int kept = round == 0 ? 2 : HighTide.GOODS;
			BlastLab.look(b.getX() + 0.5 - dx * 3, b.getZ() + 0.5 - dz * 3, b.getY(), b.getX() + dx * 5, b.getZ() + dz * 5, b.getY() + 1);
			server(s -> {
				ServerPlayer p = player(s);
				p.setGameMode(GameType.CREATIVE);
				p.getInventory().clearContent();
				p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(WorldOre.TIDE_PEARL.gem()));
				Quests.check(p);
				Quests.talked(p, Townsfolk.Who.FIRMIN);
				Quests.check(p);
				Arcanum.LOGGER.info("[labo] quête : {} (attendu HIGH_TIDE)", Quests.current(p, QuestStep.Line.ONDELUNE));
				press(p, Hautaccord.spot("perle"));
				return null;
			});
			for (int i = 0; i < kept; i++) {
				int good = i;
				server(s -> {
					press(player(s), Hautaccord.spot("meuble_" + good));
					return null;
				});
				Thread.sleep(400);
				if (i == 1) {
					shot("maree_5_porte_" + round);
				}
				server(s -> {
					ServerPlayer p = player(s);
					var boat = s.overworld().getEntities(p, p.getBoundingBox().inflate(12), e -> e instanceof net.minecraft.world.entity.vehicle.boat.Boat).getFirst();
					net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker().interact(p, s.overworld(), net.minecraft.world.InteractionHand.MAIN_HAND, boat, null);
					return null;
				});
			}
			server(s -> {
				player(s).setGameMode(GameType.SPECTATOR);
				return null;
			});
			BlastLab.look(b.getX() + 0.5 - dx * 7 + dz * 3, b.getZ() + 0.5 - dz * 7 + dx * 3, up.getY() + 2.5, b.getX() + dx * 2, b.getZ() + dz * 2, b.getY() + 3);
			for (int k = 0; k < 12; k++) {
				Thread.sleep(4500);
				int[] st = server(s -> HighTide.state());
				if (k % 2 == 0 || st[0] == 6) {
					shot("maree_6_" + round + "_" + (k < 10 ? "0" : "") + k);
				}
				if (st[1] == HighTide.GOODS || st[3] > 0 && st[0] == 0) {
					break;
				}
			}
			if (round == 0) {
				BlastLab.look(views.get(2).x(), views.get(2).z(), views.get(2).y(), views.get(2).tx(), views.get(2).tz(), views.get(2).ty());
				Thread.sleep(4000);
				shot("maree_6_seche");
			}
			int[] st = server(s -> HighTide.state());
			Arcanum.LOGGER.info("[labo] tour {} : eau {}, au balcon {}, perdus {}, étape {}", round, st[0], st[1], st[3], server(s -> String.valueOf(Quests.current(player(s), QuestStep.Line.ONDELUNE))));
			if (round == 0) {
				Thread.sleep(8000);
			}
		}
		Thread.sleep(11000);
		shot("maree_7_chant");
		BlastLab.look(views.get(1).x(), views.get(1).z(), views.get(1).y(), views.get(1).tx(), views.get(1).tz(), views.get(1).ty());
		Thread.sleep(600);
		shot("maree_8_pleine");
	}

	/** Le dernier geste : la graine posée loin de tout, l'arbre qui monte, le bâton reçu. */
	static void seed() throws Exception {
		BlockPos stone = server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return com.tsukanix.arcanum.world.RaidSite.nearest(s.overworld(), "battlefield", BlockPos.ZERO);
		});
		Arcanum.LOGGER.info("[labo] pierre du Général (attendu : une place) : {}", stone);
		server(s -> {
			for (String name : List.of("cyclone_staff", "starfall_staff")) {
				var recipe = (net.minecraft.world.item.crafting.ShapedRecipe) s.getRecipeManager().getRecipes().stream().filter(r -> r.id().identifier().equals(Arcanum.id(name))).findFirst().orElseThrow().value();
				List<ItemStack> grid = new ArrayList<>();
				recipe.getIngredients().forEach(i -> grid.add(i.map(n -> new ItemStack(n.items().findFirst().orElseThrow())).orElse(ItemStack.EMPTY)));
				var input = net.minecraft.world.item.crafting.CraftingInput.of(recipe.getWidth(), recipe.getHeight(), grid);
				Arcanum.LOGGER.info("[labo] {} se fabrique : {} (attendu : faux au tier 3, vrai au tier 2) ; douze ruines : {}", name, recipe.matches(input, s.overworld()), com.tsukanix.arcanum.progress.SpellSources.ruins());
			}
			return null;
		});
		int x = stone.getX() + 45;
		int z = stone.getZ();
		BlastLab.command("time set noon");
		BlastLab.look(x + 90, z + 40, 130, x, z, 110);
		BlastLab.settle();
		Thread.sleep(3000);
		server(s -> {
			ServerPlayer p = player(s);
			BlockPos foot = s.overworld().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
			p.setGameMode(GameType.CREATIVE); // un spectateur ne pose rien
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			var was = com.tsukanix.arcanum.quest.LastSeed.plant(p, foot);
			Arcanum.LOGGER.info("[labo] graine posée en {} : {} ; bâton : {} (attendu 1)", foot, was, p.getInventory().countItem(ModItems.spellStaffs().stream().filter(i -> i.spell().id().getPath().equals("world_tree")).findFirst().orElseThrow()));
			return null;
		});
		for (int i = 0; i < 14; i++) {
			Thread.sleep(1500);
			shot("graine_" + (char) ('a' + i));
		}
	}

	/** Le mur des Vigies : ses vues, un tour de rayon dans l'axe puis à l'ombre, le coffre. */
	static void watchers() throws Exception {
		Ruin r = Ruin.VIGIES;
		int g = server(s -> r.spot("entree").getY() - 1);
		double x = r.x() + 0.5;
		double z = r.z() + 0.5;
		double n = Math.hypot(r.x(), r.z());
		double c = -r.x() / n;
		double d = -r.z() / n;
		List<View> views = new ArrayList<>(List.of(
			new View("vigies_1_loin", x + c * 125 - d * 80, z + d * 125 + c * 80, 52, x, z, 14), new View("vigies_2_entree", x + c * 95, z + d * 95, 4, x, z, 10), new View("vigies_3_cote", x + c * 91 - d * 14, z + d * 91 + c * 14, 3, x + c * 40, z + d * 40, 10),
			new View("vigies_4_mur", x + c * 63, z + d * 63, 2, x, z, 9), new View("vigies_5_ombre", x + c * 48 - d * 3, z + d * 48 + c * 3, 2.5, x + c * 44 - d * 12, z + d * 44 + c * 12, 2), new View("vigies_6_pied", x + c * 17 - d * 5, z + d * 17 + c * 5, 3, x, z, 14),
			new View("vigies_7_chambre", x + c * 5, z + d * 5, 2.5, x - c * 5, z - d * 5, 5), new View("vigies_8_derriere", x - c * 95 + d * 30, z - d * 95 - c * 30, 34, x, z, 12), new View("vigies_9_sommet", x - c * 3 + d * 3, z - d * 3 - c * 3, 47, x + c * 9, z + d * 9, 46),
			new View("vigies_a_point", x + c * 5.5, z + d * 5.5, 46.7, x + c * 78, z + d * 78, 8), new View("vigies_b_coffre", x + c * 4, z + d * 4, 47, x - c * 8, z - d * 8, 45), new View("vigies_c_escalier", x + 3, z - 2, 24, x - 4, z + 3, 20)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(500);
			shot(v.name());
		}
		if (!only.isBlank() && !only.contains("epreuve")) {
			return;
		}
		for (int k = 0; k < 2; k++) { // dans un trou, puis à l'ombre du mur
			boolean lane = k == 1;
			server(s -> {
				ServerPlayer p = player(s);
				p.getFoodData().setSaturation(0);
				p.getFoodData().setFoodLevel(10);
				p.setHealth(20);
				p.setGameMode(GameType.SURVIVAL);
				return null;
			});
			BlastLab.look(x + c * 45 - (lane ? 0 : d * 7), z + d * 45 + (lane ? 0 : c * 7), g + 1, x + c * (lane ? 0 : 60) + (lane ? 0 : d * 6), z + d * (lane ? 0 : 60) - (lane ? 0 : c * 6), g + 7);
			server(s -> {
				player(s).getAbilities().flying = false;
				player(s).onUpdateAbilities();
				return null;
			});
			for (int j = 0; j < 40; j++) {
				Thread.sleep(300);
				shot("vigies_epreuve_" + k + "_" + (j < 10 ? "0" : "") + j);
			}
			Arcanum.LOGGER.info("[labo] {} : vie {}", lane ? "dans l'axe (attendu 4 à 7)" : "à l'ombre (attendu 20)", server(s -> player(s).getHealth()));
		}
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			p.getInventory().clearContent();
			press(p, r.spot("coffre"));
			press(p, r.spot("coffre"));
			Arcanum.LOGGER.info("[labo] coffre : {} bâton (attendu 1), {} verres (attendu 4)", p.getInventory().countItem(ModItems.staff(Spells.SUNPIERCER).getItem()), p.getInventory().countItem(WorldOre.NOON_GLASS.gem()));
			return null;
		});
	}

	/** Le port des Éclusiers : ses vues, la vague dans la rue puis sur la galerie, le coffre et la fin de la quête. */
	static void harbour() throws Exception {
		Ruin r = Ruin.ECLUSIERS;
		int g = server(s -> r.spot("entree").getY() - 1);
		double x = r.x() + 0.5;
		double z = r.z() + 0.5;
		double n = Math.hypot(r.x(), r.z());
		double c = -r.x() / n;
		double d = -r.z() / n;
		BlockPos table = server(s -> r.spot("perchoir"));
		List<View> views = new ArrayList<>(List.of(
			new View("ecluses_1_loin", x + c * 130 - d * 80, z + d * 130 + c * 80, 55, x, z, 14), new View("ecluses_2_entree", x + c * 94, z + d * 94, 3, x, z, 18),
			new View("ecluses_3_rue", x + c * 52, z + d * 52, 8, x, z, 14), new View("ecluses_4_galerie", x + c * 82 - d * 11, z + d * 82 + c * 11, 7.4, x + c * 40 - d * 10, z + d * 40 + c * 10, 6),
			new View("ecluses_5_table", table.getX() + 0.5 + d * -2 + c * 2, table.getZ() + 0.5 + c * 2 + d * 2, table.getY() - g + 1.2, table.getX() + 0.5, table.getZ() + 0.5, table.getY() - g + 0.5),
			new View("ecluses_6_barque", x + c * 30 + d * 11, z + d * 30 - c * 11, 8, x, z - 6, 8), new View("ecluses_7_derriere", x - c * 95 + d * 30, z - d * 95 - c * 30, 34, x, z, 10),
			new View("ecluses_8_canal", x - c * 84, z - d * 84, 12, x, z, 14), new View("ecluses_9_sommet", x + c * 5, z + d * 5, 41, x - c * 60, z - d * 60, 18), new View("ecluses_a_marches", x + 3, z, 20, x - 4, z + 3, 17)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(500);
			shot(v.name());
		}
		if (!only.isBlank() && !only.contains("epreuve")) {
			return;
		}
		for (int k = 0; k < 2; k++) { // sur la galerie, puis dans la rue
			boolean street = k == 1;
			server(s -> {
				ServerPlayer p = player(s);
				p.getFoodData().setSaturation(0);
				p.getFoodData().setFoodLevel(10);
				p.setHealth(20);
				p.setGameMode(GameType.SURVIVAL);
				return null;
			});
			double side = street ? 0 : 11;
			BlastLab.look(x + c * 45 + d * side, z + d * 45 - c * side, g + (street ? 1 : 6), x, z, g + 8);
			server(s -> {
				player(s).getAbilities().flying = false;
				player(s).onUpdateAbilities();
				return null;
			});
			for (int j = 0; j < 22; j++) {
				Thread.sleep(700);
				shot("ecluses_epreuve_" + k + "_" + (j < 10 ? "0" : "") + j);
			}
			Arcanum.LOGGER.info("[labo] {} : vie {}, à {} blocs du centre", street ? "dans la rue (attendu 14)" : "sur la galerie (attendu 20)", server(s -> player(s).getHealth()), (Object) server(s -> Math.hypot(player(s).getX() - x, player(s).getZ() - z)));
		}
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			p.getInventory().clearContent();
			press(p, r.spot("coffre"));
			press(p, r.spot("coffre"));
			Arcanum.LOGGER.info("[labo] coffre : {} bâton (attendu 1), {} perles (attendu 4)", p.getInventory().countItem(ModItems.staff(Spells.TIDAL_BORE).getItem()), p.getInventory().countItem(WorldOre.TIDE_PEARL.gem()));
			return null;
		});
	}

	/** Le fort des Géomètres : ses vues, puis la montée avec les touches, une chute, le trait qui repasse, le coffre et la fin de la quête. */
	static void sliced() throws Exception {
		Ruin r = Ruin.GEOMETRES;
		BlockPos o = server(s -> r.spot("glisse"));
		int g = o.getY();
		double x = o.getX() + 0.5;
		double z = o.getZ() + 0.5;
		List<View> views = new ArrayList<>(List.of(
			new View("fort_1_loin", x + 130, z + 62, 40, x, z, 30), new View("fort_2_haut", x + 30, z + 105, 90, x, z, 10), new View("fort_3_entree", x + 76, z + 35, 2, x, z, 26),
			new View("fort_4_avenue", x + 9, z + 62, 1, x + 3, z, 24), new View("fort_5_cour", x + 11, z + 30, 1, x - 1, z, 20), new View("fort_6_cote", x - 10, z + 31, 3, x + 2, z, 24),
			new View("fort_7_nord", x + 20, z - 30, 6, x, z, 24), new View("fort_8_bas", x + 5, z + 9, 1, x + 8, z - 8, 5), new View("fort_9_treize", x + 7, z - 9, 14, x - 4, z + 5, 15),
			new View("fort_a_vingtsept", x + 2.5, z - 4, 28, x - 8, z + 5, 29), new View("fort_b_table", x - 4, z - 8.5, 42, x - 4.6, z - 13, 42.6), new View("fort_c_nuage", x - 3, z + 3, 42, x + 15, z - 14, 70),
			new View("fort_d_tranchee", x - 1, z + 46, -2, x - 1, z, 12), new View("fort_e_maisons", x - 22, z + 66, 4, x - 3, z + 46, 8)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(500);
			shot(v.name());
		}
		if (!only.isBlank() && !only.contains("epreuve")) {
			return;
		}
		BlastLab.look(x + 8, z + 74, g + 14, x + 6, z, g + 34);
		BlastLab.settle();
		BlastLab.await(() -> server(s -> SlidingCut.cutting()), 40);
		Thread.sleep(420);
		shot("fort_f_trait");
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.getFoodData().setFoodLevel(10);
			p.getFoodData().setSaturation(0);
			p.setHealth(20);
			return null;
		});
		// une chute : du bord de l'est, dans la coupe
		BlastLab.look(x + 5.5, z - 7.5, g + 14, x, z - 7.5, g + 15);
		land();
		Thread.sleep(500);
		BlastLab.await(() -> server(s -> SlidingCut.stone(0)[0] > 0), 20);
		keys(true, false);
		BlastLab.await(() -> server(s -> player(s).getY() < g + 12), 5);
		keys(false, false);
		Thread.sleep(1500);
		Arcanum.LOGGER.info("[labo] chute : vie {} (attendu 16), hauteur {} (attendu 14)", server(s -> player(s).getHealth()), server(s -> Math.round(player(s).getY() - g)));
		// la première pierre : on monte, elle emmène, on descend
		BlastLab.await(() -> server(s -> SlidingCut.stone(0)[0] == -9 && SlidingCut.stone(0)[1] > 40), 20);
		BlastLab.look(x + 5, z - 7, g + 14, x, z - 7, g + 15);
		land();
		keys(true, false);
		BlastLab.await(() -> server(s -> player(s).getX() < x + 2.4), 5);
		keys(false, false);
		shot("fort_g_pierre");
		BlastLab.await(() -> server(s -> SlidingCut.stone(0)[0] == 5), 15);
		Thread.sleep(300);
		Arcanum.LOGGER.info("[labo] pierre 1 : z {} (attendu 5 à 9), hauteur {} (attendu 14)", server(s -> Math.round(player(s).getZ() - o.getZ())), server(s -> Math.round(player(s).getY() - g)));
		keys(true, false);
		BlastLab.await(() -> server(s -> player(s).getX() < x - 0.6), 5);
		keys(false, false);
		Arcanum.LOGGER.info("[labo] morceau du milieu : x {} (attendu moins de 0), hauteur {}", server(s -> player(s).getX() - x), server(s -> Math.round(player(s).getY() - g)));
		// les deux pierres qui se croisent
		BlastLab.await(() -> server(s -> SlidingCut.stone(1)[0] == -4 && SlidingCut.stone(1)[1] > 40), 20);
		BlastLab.look(x + 0.5, z - 2, g + 28, x - 5, z - 2, g + 29);
		land();
		keys(true, false);
		BlastLab.await(() -> server(s -> player(s).getX() < o.getX() - 1.1), 5);
		keys(false, false);
		BlastLab.await(() -> server(s -> SlidingCut.stone(1)[0] == -1), 10);
		shot("fort_h_croisement");
		keys(true, false);
		BlastLab.await(() -> server(s -> player(s).getX() < o.getX() - 3.2), 5);
		keys(false, false);
		Arcanum.LOGGER.info("[labo] deuxième pierre : x {}, hauteur {} (attendu 28)", server(s -> player(s).getX() - o.getX()), server(s -> Math.round(player(s).getY() - g)));
		Thread.sleep(3000);
		BlastLab.await(() -> server(s -> SlidingCut.stone(2)[0] == 3), 20);
		Arcanum.LOGGER.info("[labo] deuxième pierre, en face : z {} (attendu 3 à 7), hauteur {}", server(s -> player(s).getZ() - o.getZ()), server(s -> Math.round(player(s).getY() - g)));
		Thread.sleep(300);
		keys(true, false);
		BlastLab.await(() -> server(s -> player(s).getX() < o.getX() - 5.6), 5);
		keys(false, false);
		Arcanum.LOGGER.info("[labo] morceau de l'ouest : x {} (attendu moins de -5), hauteur {} (attendu 28), vie {}", server(s -> player(s).getX() - o.getX()), server(s -> Math.round(player(s).getY() - g)), server(s -> player(s).getHealth()));
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			for (QuestStep q : new QuestStep[] {QuestStep.FERREOL, QuestStep.GIANT_BONE, QuestStep.SEESAW}) {
				Quests.reached(p, q);
			}
			return null;
		});
		BlastLab.look(x - 4, z - 9, g + 42, x + 14, z - 14, g + 70);
		BlastLab.await(() -> server(s -> SlidingCut.cutting()), 40);
		Thread.sleep(550);
		shot("fort_i_ciel");
		Arcanum.LOGGER.info("[labo] fort : {} ms par tick, étape {} (attendu HALF_RULER)", server(s -> Math.round(s.getAverageTickTimeNanos() / 1e4) / 100.0), server(s -> Quests.current(player(s), QuestStep.Line.COLOSSIE)));
		server(s -> {
			ServerPlayer p = player(s);
			String mood = Quests.mood(p, Townsfolk.Who.FERREOL);
			p.getInventory().clearContent();
			press(p, r.spot("coffre"));
			press(p, r.spot("coffre"));
			Arcanum.LOGGER.info("[labo] coffre : {} bâton (attendu 1), {} Os (attendu 4)", p.getInventory().countItem(ModItems.staff(Spells.RIFT).getItem()), p.getInventory().countItem(WorldOre.GIANT_BONE.gem()));
			p.getInventory().clearContent();
			Quests.talked(p, Townsfolk.Who.FERREOL);
			Quests.talked(p, Townsfolk.Who.FERREOL);
			Arcanum.LOGGER.info("[labo] il dirait {}, puis {} ; fin {}, Os {} (attendu null et 3)", mood, Quests.mood(p, Townsfolk.Who.FERREOL), Quests.current(p, QuestStep.Line.COLOSSIE), p.getInventory().countItem(WorldOre.GIANT_BONE.gem()));
			return null;
		});
	}

	/** La bascule, jouée pour de vrai avec les touches : l'escalier des livres, le plongeon, un saut manqué, puis les quatre crans. */
	static void seesaw() throws Exception {
		BlockPos b = server(s -> Hautaccord.spot("bascule"));
		BlockPos f = server(s -> Hautaccord.spot("ferreol"));
		int g = b.getY();
		double x = b.getX() + 0.5;
		double z = b.getZ() + 0.5;
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		BlastLab.look(f.getX() - 0.8, f.getZ() + 2.8, g + 0.1, f.getX() + 0.5, f.getZ() + 0.5, g + 1.2);
		BlastLab.settle();
		Thread.sleep(1500);
		shot("bascule_1_ferreol");
		BlastLab.look(x + 1, z + 17, g + 1, x, z, g + 9);
		BlastLab.settle();
		shot("bascule_2_rue");
		BlastLab.look(x - 16, z + 15, g + 14, x, z, g + 5);
		BlastLab.settle();
		shot("bascule_3_cour");
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().clearContent();
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(WorldOre.GIANT_BONE.gem(), 2));
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.FERREOL);
			Quests.check(p);
			Arcanum.LOGGER.info("[labo] quête : {} (attendu SEESAW), règle {} (attendu FLAT)", Quests.current(p, QuestStep.Line.COLOSSIE), GiantSeesaw.board());
			press(p, b);
			Arcanum.LOGGER.info("[labo] règle {} (attendu READY)", GiantSeesaw.board());
			return null;
		});
		BlastLab.look(x - 11, z + 5, g, x - 11, z - 4, g + 1.6); // au pied de l'escalier des livres
		land();
		Thread.sleep(600);
		keys(true, true);
		BlastLab.await(() -> server(s -> player(s).getY() > g + 7.5), 15);
		keys(false, false);
		Arcanum.LOGGER.info("[labo] livres : à {} (attendu 8)", (Object) server(s -> player(s).getY() - g));
		BlastLab.look(x - 6, z - 3.5, g + 8, x - 6, z, g + 5);
		land();
		Thread.sleep(700);
		shot("bascule_4_plongeoir");
		BlastLab.look(x - 6, z - 1.6, g + 8, x - 6, z + 3, g + 9.6);
		land();
		keys(true, false);
		BlastLab.await(() -> server(s -> player(s).getZ() > z - 0.9), 5);
		keys(false, false);
		BlastLab.await(() -> server(s -> GiantSeesaw.falling() > 0), 5);
		Arcanum.LOGGER.info("[labo] règle {}, cran {} (attendu DOWN, 1)", server(s -> GiantSeesaw.board()), server(s -> GiantSeesaw.level()));
		for (int k = 0; k < 6; k++) {
			boolean jump = k != 0; // le premier renvoi est manqué exprès
			BlastLab.await(() -> server(s -> GiantSeesaw.falling() > 0 && GiantSeesaw.falling() <= 6), 8);
			keys(false, jump);
			Thread.sleep(150);
			keys(false, false);
			BlastLab.await(() -> server(s -> GiantSeesaw.falling() < 0), 4);
			double top = 0;
			for (int i = 0; i < 9; i++) {
				Thread.sleep(80);
				top = Math.max(top, server(s -> player(s).getY() - g));
			}
			if (k == 4) {
				shot("bascule_5_en_lair");
			}
			BlastLab.await(() -> server(s -> GiantSeesaw.falling() > 0), 5);
			Arcanum.LOGGER.info("[labo] renvoi {} : jusqu'à {}, cran {} (attendu {}), vie {}", k, Math.round(top), server(s -> GiantSeesaw.level()), Math.min(4, k + 1), server(s -> player(s).getHealth()));
			if (k == 3) {
				break;
			}
		}
		server(s -> {
			player(s).setGameMode(GameType.CREATIVE); // un spectateur ne compte pas parmi ceux qui sont là
			return null;
		});
		BlastLab.look(x - 5, z + 14, g + 9, x + 5, z, g + 13);
		Thread.sleep(500);
		shot("bascule_6_cloche");
		Arcanum.LOGGER.info("[labo] bascule : {} ms par tick", (Object) server(s -> Math.round(s.getAverageTickTimeNanos() / 1e4) / 100.0));
		Thread.sleep(11500);
		Arcanum.LOGGER.info("[labo] étape {} (attendu null)", (Object) server(s -> Quests.current(player(s), QuestStep.Line.COLOSSIE)));
		// un autre essai, vu de la rue
		BlastLab.look(x, z + 13, g + 4, x, z, g + 5);
		server(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			return null;
		});
		BlastLab.look(x - 6, z, g + 7.5, x + 6, z, g + 9);
		land();
		Thread.sleep(1150);
		shot("bascule_7_bille");
	}

	/** Le tribunal des Juges : ses vues, une vague de lois hors du « sauf » puis dessus, le coffre. */
	static void court() throws Exception {
		Ruin r = Ruin.JUGES;
		int g = server(s -> r.spot("entree").getY() - 1);
		double x = r.x() + 0.5;
		double z = r.z() + 0.5;
		List<View> views = new ArrayList<>(List.of(new View("juges_1_loin", x + 125, z + 62, 58, x, z, 12), new View("juges_2_entree", x + 92, z, 3, x, z, 18), new View("juges_3_cercle", x + 72, z + 26, 14, x + 40, z + 34, 4),
			new View("juges_4_allee", x + 60, z + 1, 2, x, z, 14), new View("juges_5_bancs", x + 44, z - 5, 4, x + 34, z + 16, 2), new View("juges_6_rayures", x + 20, z + 72, 40, x + 5, z + 30, 2), new View("juges_7_pied", x + 20, z - 6, 2, x, z, 20),
			new View("juges_8_derriere", x - 90, z - 40, 36, x, z, 14), new View("juges_9_salle", x + 7, z - 3, 43.6, x - 7, z + 1, 42), new View("juges_a_gomme", x + 2, z + 1.5, 43.2, x - 1, z, 41.6), new View("juges_b_vue", x + 4, z, 43.6, x + 50, z, 2), new View("juges_c_bas", x + 5, z + 3, 3, x - 5, z - 3, 4),
			new View("juges_d_dessus", x + 40, z + 1, 110, x, z, 0)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(500);
			shot(v.name());
		}
		if (!only.isBlank() && !only.contains("epreuve")) {
			return;
		}
		for (int k = 0; k < 2; k++) { // sur le mot « sauf », puis à côté
			boolean safe = k == 0;
			BlockPos pad = server(s -> r.spot("sauf_4"));
			server(s -> {
				ServerPlayer p = player(s);
				p.getFoodData().setSaturation(0);
				p.getFoodData().setFoodLevel(10);
				p.setHealth(20);
				p.setGameMode(GameType.SURVIVAL);
				return null;
			});
			double at = pad.getZ() + 0.5 + (safe ? 0 : -4);
			BlastLab.look(pad.getX() + 0.5, at, g + 1, pad.getX() - 14, z, g - 2);
			server(s -> {
				player(s).getAbilities().flying = false;
				player(s).onUpdateAbilities();
				return null;
			});
			for (int j = 0; j < 36; j++) {
				Thread.sleep(300);
				shot("juges_epreuve_" + k + "_" + (j < 10 ? "0" : "") + j);
			}
			Arcanum.LOGGER.info("[labo] {} : vie {}", safe ? "sur « sauf » (attendu 20)" : "à côté (attendu 8 ou 14)", server(s -> player(s).getHealth()));
		}
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			p.getInventory().clearContent();
			press(p, r.spot("coffre"));
			press(p, r.spot("coffre"));
			Arcanum.LOGGER.info("[labo] coffre : {} bâton (attendu 1), {} encres (attendu 4)", p.getInventory().countItem(ModItems.staff(Spells.SEALED_COURT).getItem()), p.getInventory().countItem(WorldOre.HARD_INK.gem()));
			return null;
		});
	}

	/** L'opéra des Maîtres de chœur : ses vues, puis la montée avec les touches de place en place, un éclair reçu exprès, une chute, le coffre et la fin de la quête. */
	static void opera() throws Exception {
		Ruin r = Ruin.CHORISTES;
		BlockPos o = server(s -> r.spot("orgue"));
		int g = o.getY();
		double x = o.getX() + 0.5;
		double z = o.getZ() + 0.5;
		List<View> views = new ArrayList<>(List.of(
			new View("opera_1_route", x + 3, z - 82, 1.2, x, z, 34), new View("opera_2_haut", x + 70, z - 88, 78, x, z, 22), new View("opera_3_sudest", x + 62, z + 60, 26, x, z, 24),
			new View("opera_4_porche", x + 1, z - 56, 1.5, x, z - 40, 13), new View("opera_5_salle", x + 1, z - 28, 4, x, z, 17), new View("opera_6_gradins", x - 29, z + 14, 7, x + 8, z - 6, 12),
			new View("opera_7_vestiaire", x + 3, z - 4.5, 1.2, x - 3, z + 4, 1.8), new View("opera_8_places", x + 27, z + 3, 34, x + 2, z, 26), new View("opera_9_sommet", x + 5, z + 7.5, 45, x - 1, z - 6, 43.2),
			new View("opera_a_pupitre", x + 0.4, z - 8.2, 43.4, x, z - 4.5, 44.1), new View("opera_b_cercle", x + 34, z - 66, 9, x + 20, z - 55, 1), new View("opera_c_cloche", x - 1, z - 73, 1.2, x - 9, z - 77, 3.5), new View("opera_d_dessous", x + 14, z + 22, 1.5, x - 2, z + 2, 22)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(500);
			shot(v.name());
		}
		if (!only.isBlank() && !only.contains("epreuve")) {
			return;
		}
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.setHealth(20);
			p.getFoodData().setFoodLevel(10);
			p.getFoodData().setSaturation(0);
			return null;
		});
		BlockPos[] at = new BlockPos[OldTune.PLACES];
		for (int i = 0; i < at.length; i++) {
			int n = i;
			at[i] = server(s -> r.spot("place_" + n));
		}
		// un éclair reçu exprès, sur la place 2
		BlastLab.look(at[2].getX() + 0.5, at[2].getZ() + 0.5, at[2].getY(), at[3].getX(), at[3].getZ(), at[3].getY());
		land();
		BlastLab.await(() -> server(s -> OldTune.before(2) == 6), 60);
		shot("opera_e_annonce");
		BlastLab.await(() -> server(s -> player(s).getHealth() < 20), 3);
		shot("opera_f_eclair");
		Arcanum.LOGGER.info("[labo] éclair : vie {} (attendu 11)", (Object) server(s -> player(s).getHealth()));
		server(s -> {
			player(s).setHealth(20);
			return null;
		});
		// une chute, du bord de la place 3 : elle ramène à cette place
		BlastLab.look(at[3].getX() + 0.5, at[3].getZ() + 0.5, at[3].getY(), at[3].getX() - 6, at[3].getZ() - 16, at[3].getY());
		land();
		Thread.sleep(400);
		keys(true, true);
		Thread.sleep(1500);
		keys(false, false);
		Thread.sleep(1500);
		Arcanum.LOGGER.info("[labo] chute : vie {}, hauteur {} (attendu 19), si près de sa place : {}", server(s -> player(s).getHealth()), server(s -> Math.round(player(s).getY() - g)), server(s -> Math.round(player(s).position().distanceTo(Vec3.atBottomCenterOf(at[3])))));
		server(s -> {
			for (QuestStep q : new QuestStep[] {QuestStep.URSULE, QuestStep.CINDER_IRON, QuestStep.MORTAR}) {
				Quests.reached(player(s), q);
			}
			player(s).setHealth(20);
			return null;
		});
		// la montée entière, du pied de la rampe au sommet, sans sauter : on attend sur la passerelle quand la place suivante va être frappée
		double a = 0.5;
		BlastLab.look(x + Math.cos(a) * 11, z + Math.sin(a) * 11, g + 1, x, z + 11, g + 3);
		land();
		Thread.sleep(300);
		long from = System.currentTimeMillis();
		for (double t = 0.66; t <= 2.2; t += 0.16) {
			walk(x + Math.cos(t) * 11.2, z + Math.sin(t) * 11.2, 0.9);
		}
		for (int i = 0; i < at.length; i++) {
			int n = i;
			double px = i == 0 ? x + Math.cos(2.2) * 11.2 : at[i - 1].getX() + 0.5;
			double pz = i == 0 ? z + Math.sin(2.2) * 11.2 : at[i - 1].getZ() + 0.5;
			double far = Math.hypot(at[i].getX() + 0.5 - px, at[i].getZ() + 0.5 - pz);
			if (i > 0) { // au milieu de la passerelle, hors des deux cercles
				walk(px + (at[i].getX() + 0.5 - px) * 5.6 / far, pz + (at[i].getZ() + 0.5 - pz) * 5.6 / far, 0.6);
			}
			BlastLab.await(() -> server(s -> OldTune.before(n) > 70 || OldTune.before(n) < 0), 30);
			walk(at[i].getX() + 0.5, at[i].getZ() + 0.5, 0.8);
			Arcanum.LOGGER.info("[labo] place {} : hauteur {} (attendu {}), vie {}, {} s", i, server(s -> Math.round(player(s).getY() - g)), at[n].getY() - g, server(s -> player(s).getHealth()), (System.currentTimeMillis() - from) / 1000);
		}
		shot("opera_g_montee");
		walk(x, z + 7, 0.9);
		walk(x, z + 1, 0.9);
		Thread.sleep(1300);
		BlastLab.client(() -> {
			net.minecraft.client.Minecraft.getInstance().player.setXRot(-30);
			return null;
		});
		Thread.sleep(400);
		shot("opera_h_accord");
		Arcanum.LOGGER.info("[labo] sommet : hauteur {} (attendu 43), étape {} (attendu CHILD_SCORE), {} ms par tick", server(s -> Math.round(player(s).getY() - g)), server(s -> Quests.current(player(s), QuestStep.Line.CENDREVAL)), server(s -> Math.round(s.getAverageTickTimeNanos() / 1e4) / 100.0));
		server(s -> {
			ServerPlayer p = player(s);
			String mood = Quests.mood(p, Townsfolk.Who.URSULE);
			p.getInventory().clearContent();
			press(p, r.spot("coffre"));
			press(p, r.spot("coffre"));
			Arcanum.LOGGER.info("[labo] coffre : {} bâton (attendu 1), {} Fer (attendu 4)", p.getInventory().countItem(ModItems.staff(Spells.TEMPEST_ORGAN).getItem()), p.getInventory().countItem(WorldOre.CINDER_IRON.gem()));
			p.getInventory().clearContent();
			Quests.talked(p, Townsfolk.Who.URSULE);
			Quests.talked(p, Townsfolk.Who.URSULE);
			Arcanum.LOGGER.info("[labo] elle dirait {}, puis {} ; fin {}, Fer {} (attendu null et 3)", mood, Quests.mood(p, Townsfolk.Who.URSULE), Quests.current(p, QuestStep.Line.CENDREVAL), p.getInventory().countItem(WorldOre.CINDER_IRON.gem()));
			return null;
		});
	}

	/** Marche jusque-là avec les touches, sans sauter. */
	private static void walk(double x, double z, double near) throws Exception {
		long from = System.currentTimeMillis();
		while (System.currentTimeMillis() - from < 6000) {
			double gap = BlastLab.client(() -> {
				net.minecraft.client.player.LocalPlayer me = net.minecraft.client.Minecraft.getInstance().player;
				double dx = x - me.getX();
				double dz = z - me.getZ();
				me.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
				me.setXRot(5);
				return Math.hypot(dx, dz);
			});
			if (gap < near) {
				break;
			}
			keys(true, false);
			Thread.sleep(40);
		}
		keys(false, false);
	}

	/** Le mortier du potager : la cour, la culasse réparée, un sac manqué exprès, six sacs reçus en courant avec les touches, puis la salve. */
	static void mortar() throws Exception {
		BlockPos b = server(s -> Hautaccord.spot("carre_1"));
		BlockPos u = server(s -> Hautaccord.spot("ursule"));
		int g = b.getY();
		double x = b.getX() + 0.5;
		double z = b.getZ() + 0.5;
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : List.of(new View("mortier_1_ursule", u.getX() + 1.6, u.getZ() + 3, 0.1, u.getX() + 0.5, u.getZ() + 0.5, 1.2), new View("mortier_2_rue", x + 15, z + 10, 2, x - 4, z - 6, 3),
			new View("mortier_3_haut", x + 14, z + 24, 17, x - 2, z, 0), new View("mortier_4_cagna", x - 1, z + 3, 1, x - 14, z - 8, 3), new View("mortier_5_epouvantail", x + 7, z + 2, 0.5, x + 11.5, z - 6, 2))) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(400);
			shot(v.name());
		}
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().clearContent();
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.URSULE);
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(WorldOre.CINDER_IRON.gem(), 2));
			Quests.check(p);
			press(p, Hautaccord.spot("mortier").below());
			Arcanum.LOGGER.info("[labo] quête {} (attendu MORTAR), pièce {} (attendu FIRING), Fer {} (attendu 1)", Quests.current(p, QuestStep.Line.CENDREVAL), GardenMortar.gun(), p.getInventory().countItem(WorldOre.CINDER_IRON.gem()));
			return null;
		});
		BlastLab.look(x + 4, z + 9, g, x, z, g + 1);
		land();
		BlastLab.await(() -> server(s -> GardenMortar.aimed() >= 0), 15);
		BlastLab.await(() -> server(s -> GardenMortar.aimed() < 0), 15); // le premier est manqué exprès
		Arcanum.LOGGER.info("[labo] manqué : {} carré (attendu 0)", (Object) server(s -> GardenMortar.flowers()));
		for (int n = 1, tries = 0; n <= 6 && tries < 10; n++, tries++) {
			BlastLab.await(() -> server(s -> GardenMortar.aimed() >= 0), 15);
			BlockPos to = server(s -> Hautaccord.spot("carre_" + GardenMortar.aimed()));
			long from = System.currentTimeMillis();
			long there = 0;
			while (System.currentTimeMillis() - from < 7000 && server(s -> GardenMortar.aimed()) >= 0) {
				double gap = BlastLab.client(() -> {
					net.minecraft.client.player.LocalPlayer me = net.minecraft.client.Minecraft.getInstance().player;
					double dx = to.getX() + 0.5 - me.getX();
					double dz = to.getZ() + 0.5 - me.getZ();
					me.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
					me.setXRot(12);
					return me.horizontalCollision ? 99 + Math.hypot(dx, dz) : Math.hypot(dx, dz);
				});
				keys(gap > 1, gap > 99); // il saute quand il bute : la tranchée
				if (gap <= 1 && there == 0) {
					there = System.currentTimeMillis() - from;
				}
				if (gap % 99 > 4 && n % 2 == 0 && System.currentTimeMillis() - from > 500) {
					shot("mortier_6_sac_" + n);
				}
				Thread.sleep(50);
			}
			keys(false, false);
			Thread.sleep(150);
			Arcanum.LOGGER.info("[labo] sac {} : arrivé en {} ms sans courir, {} carrés, vie {}", n, there, server(s -> GardenMortar.flowers()), server(s -> player(s).getHealth()));
			if (server(s -> GardenMortar.flowers()) < n) {
				n--;
			}
		}
		server(s -> {
			player(s).setGameMode(GameType.CREATIVE);
			return null;
		});
		BlastLab.look(x + 12, z + 18, g + 5, x - 2, z - 2, g + 8);
		Thread.sleep(6200);
		shot("mortier_7_salve");
		Thread.sleep(2100);
		shot("mortier_7_salve_b");
		Thread.sleep(2600);
		shot("mortier_8_petales");
		Thread.sleep(2500);
		shot("mortier_8_petales_b");
		Arcanum.LOGGER.info("[labo] mortier : {} ms par tick", (Object) server(s -> Math.round(s.getAverageTickTimeNanos() / 1e4) / 100.0));
		Thread.sleep(6000);
		Arcanum.LOGGER.info("[labo] mortier franchi {} (attendu true)", (Object) server(s -> Quests.passed(player(s), QuestStep.MORTAR)));
	}

	/** La ville des Porte-lumière : ses vues, une brûlure, la traversée, le sommet et la fin de la quête. */
	static void shadows() throws Exception {
		Ruin r = Ruin.PORTEURS;
		BlockPos o = server(s -> r.spot("centre"));
		int g = o.getY();
		double x = o.getX() + 0.5;
		double z = o.getZ() + 0.5;
		List<View> views = new ArrayList<>(List.of(
			new View("ombres_1_loin", x + 30, z - 150, 45, x, z, 22), new View("ombres_2_haut", x + 60, z - 95, 95, x, z, 5), new View("ombres_3_entree", x + 1, z - 94, 2, x, z, 26),
			new View("ombres_4_rue", x + 3, z - 74, 3, x - 1, z - 40, 4), new View("ombres_5_place", x + 6, z - 47, 4, x, z, 14), new View("ombres_6_dessus", x + 1, z - 44, 44, x, z - 12, 0),
			new View("ombres_7_mains", x - 0.5, z - 17, 5, x - 0.5, z - 12.4, 0), new View("ombres_8_escalier", x + 6.5, z - 1, 12, x + 3, z + 6, 12), new View("ombres_9_sommet", x + 1, z - 7, 53, x, z + 6, 51),
			new View("ombres_a_vue", x + 7, z - 6, 57, x + 30, z - 60, 5), new View("ombres_b_maisons", x + 50, z - 48, 6, x + 66, z - 32, 9)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name()::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			if (Math.hypot(v.x() - x, v.z() - z) < 80) {
				BlastLab.await(() -> server(s -> TurningShadows.clock() % 200 > 60 && TurningShadows.clock() % 200 < 150), 12);
			}
			shot(v.name());
		}
		if (!only.isBlank() && !only.contains("epreuve")) {
			return;
		}
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.setHealth(20);
			return null;
		});
		BlastLab.look(x, z - 47, g, x, z, g + 5);
		land();
		Thread.sleep(500);
		BlastLab.await(() -> server(s -> TurningShadows.clock() % 200 == 20), 12);
		server(s -> {
			player(s).teleportTo(x + 22, g, z - 24);
			return null;
		});
		Thread.sleep(2300);
		Arcanum.LOGGER.info("[labo] au soleil : vie {} (attendu 16), distance {} (attendu 47)", server(s -> player(s).getHealth()), server(s -> Math.round(Math.hypot(player(s).getX() - x, player(s).getZ() - z))));
		// tout près de sa pierre, du côté de l'ombre, pendant une vague entière
		for (int i = 0; i < 60; i++) {
			server(s -> {
				BlockPos q = r.spot("pierre_0");
				double a = TurningShadows.angle(TurningShadows.clock());
				player(s).teleportTo(q.getX() + 0.5 + Math.cos(a) * 5, g, q.getZ() + 0.5 + Math.sin(a) * 5);
				return null;
			});
			Thread.sleep(100);
		}
		Arcanum.LOGGER.info("[labo] à l'ombre : vie {} (attendu 16 ou plus), distance {}", server(s -> player(s).getHealth()), server(s -> Math.round(Math.hypot(player(s).getX() - x, player(s).getZ() - z))));
		shot("ombres_c_dedans");
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			for (QuestStep q : new QuestStep[] {QuestStep.ODILON, QuestStep.AMETHYST, QuestStep.BY_HEART}) {
				Quests.reached(p, q);
			}
			BlockPos top = r.spot("sommet");
			p.teleportTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
			return null;
		});
		Thread.sleep(1800);
		Arcanum.LOGGER.info("[labo] ombres : {} ms par tick, étape {} (attendu SMOKED_GLASSES)", server(s -> Math.round(s.getAverageTickTimeNanos() / 1e4) / 100.0), server(s -> Quests.current(player(s), QuestStep.Line.NOM)));
		server(s -> {
			ServerPlayer p = player(s);
			String mood = Quests.mood(p, Townsfolk.Who.ODILON);
			p.getInventory().clearContent();
			press(p, r.spot("coffre"));
			press(p, r.spot("coffre"));
			Arcanum.LOGGER.info("[labo] coffre : {} bâton (attendu 1), {} éclats (attendu 4)", p.getInventory().countItem(ModItems.staff(Spells.ZENITH_COLUMN).getItem()), p.getInventory().countItem(net.minecraft.world.item.Items.AMETHYST_SHARD));
			p.getInventory().clearContent();
			Quests.talked(p, Townsfolk.Who.ODILON);
			Quests.talked(p, Townsfolk.Who.ODILON);
			Arcanum.LOGGER.info("[labo] il dirait {}, puis {} ; fin {}, éclats {} (attendu null et 3)", mood, Quests.mood(p, Townsfolk.Who.ODILON), Quests.current(p, QuestStep.Line.NOM), p.getInventory().countItem(net.minecraft.world.item.Items.AMETHYST_SHARD));
			return null;
		});
	}

	/** La maison par cœur, jouée pour de vrai : trois traversées, une fois à côté, puis le clou. */
	static void byHeart() throws Exception {
		BlockPos b = server(s -> Hautaccord.spot("carreaux"));
		BlockPos f = server(s -> Hautaccord.spot("odilon"));
		int g = b.getY();
		double x = b.getX() + 7;
		double z = b.getZ() + 7;
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		BlastLab.look(f.getX() + 0.2, f.getZ() - 2.6, g + 0.2, f.getX() + 0.5, f.getZ() + 0.5, g + 1.3);
		BlastLab.settle();
		Thread.sleep(1500);
		shot("coeur_1_odilon");
		BlastLab.look(x, z - 30, g + 1, x, z, g + 7);
		BlastLab.settle();
		shot("coeur_2_rue");
		BlastLab.look(x - 20, z - 20, g + 16, x, z, g + 3);
		BlastLab.settle();
		shot("coeur_3_haut");
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().clearContent();
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD, 1));
			p.teleportTo(x - 4, g, z - 11);
			Quests.check(p);
			Quests.talked(p, Townsfolk.Who.ODILON);
			Quests.check(p);
			Arcanum.LOGGER.info("[labo] quête : {} (attendu BY_HEART)", Quests.current(p, QuestStep.Line.NOM));
			press(p, Hautaccord.spot("borne_blanche"));
			return null;
		});
		for (int k = 0; k < 3; k++) {
			boolean back = k == 1;
			BlastLab.look(x + 1, back ? z + 8.5 : z - 9.5, g + (k == 0 ? 0 : 0.1), x, z, g + 0.5);
			land();
			Thread.sleep(k == 0 ? 4300 : 5500);
			shot("coeur_4_pas_" + k);
			BlastLab.await(() -> server(s -> ByHeart.next() != null), 20);
			if (k == 0) { // d'abord à côté
				Thread.sleep(300);
				server(s -> {
					player(s).teleportTo(x + 5, g, z - 6);
					return null;
				});
				Thread.sleep(350);
				BlastLab.look(x + 1, z - 11, g + 2, x + 5, z - 6, g);
				shot("coeur_5_commode");
				Arcanum.LOGGER.info("[labo] cogné : {} (attendu 11), vie {} (attendu 20)", server(s -> ByHeart.bumps()), server(s -> player(s).getHealth()));
				Thread.sleep(900);
			}
			int[] steps = {0};
			while (server(s -> ByHeart.next() != null)) {
				server(s -> {
					Vec3 at = ByHeart.next();
					player(s).teleportTo(at.x, at.y, at.z);
					return null;
				});
				Thread.sleep(120);
				if (++steps[0] > 60) {
					break;
				}
			}
			Arcanum.LOGGER.info("[labo] traversée {} : {} carreaux", k, steps[0]);
		}
		server(s -> {
			player(s).setGameMode(GameType.CREATIVE);
			return null;
		});
		BlastLab.look(x, z - 6.6, g + 4.5, x, z + 3, g + 1);
		Thread.sleep(1200);
		shot("coeur_6_maison");
		BlastLab.look(x - 1.5, z + 3, g + 0.4, x + 0.5, z + 9, g + 2);
		Thread.sleep(3200);
		shot("coeur_7_clou");
		Arcanum.LOGGER.info("[labo] par cœur : {} ms par tick", (Object) server(s -> Math.round(s.getAverageTickTimeNanos() / 1e4) / 100.0));
		BlastLab.await(() -> server(s -> ByHeart.crossing() < 0), 30);
		Thread.sleep(800);
		BlastLab.look(x - 5, z - 14, g + 4, x, z + 3, g + 3);
		Thread.sleep(500);
		shot("coeur_8_apres");
		Arcanum.LOGGER.info("[labo] étape {} (attendu null)", (Object) server(s -> Quests.current(player(s), QuestStep.Line.NOM)));
	}

	/** Les gens de la secte : tous ensemble, puis chacun devant une proie. */
	static void heirs() throws Exception {
		int floor = -44;
		server(s -> {
			for (BlockPos p : BlockPos.betweenClosed(-18, floor - 1, -18, 18, floor + 9, 18)) {
				boolean wall = p.getY() < floor || Math.abs(p.getX()) == 18 || Math.abs(p.getZ()) == 18;
				boolean glow = !wall && p.getY() == floor + 4 && p.getX() % 5 == 0 && p.getZ() % 5 == 0;
				s.overworld().setBlock(p, (glow ? Blocks.LIGHT : p.getY() < floor ? Blocks.STONE_BRICKS : wall || p.getY() == floor + 9 ? Blocks.SMOOTH_SANDSTONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
			}
			s.getGameRules().set(GameRules.SPAWN_MOBS, false, s);
			player(s).setGameMode(GameType.CREATIVE);
			return null;
		});
		List<Mob> shown = new ArrayList<>();
		var all = com.tsukanix.arcanum.creature.Heirs.all();
		for (int turn = 0; turn < 2; turn++) {
			int side = turn;
			BlastLab.look(0.5, 3.4, floor + 0.6, 0.5, -6, floor + 1.2);
			BlastLab.settle();
			server(s -> {
				shown.forEach(Mob::discard);
				shown.clear();
				for (int i = 0; i < all.size(); i++) {
					Mob m = pose(s.overworld(), all.get(i), -4 + i * 3, floor, -2);
					float yaw = side == 0 ? 0 : 145;
					m.setYRot(yaw);
					m.setYHeadRot(yaw);
					m.setYBodyRot(yaw);
					shown.add(m);
				}
				return null;
			});
			Thread.sleep(1500);
			shot("secte_0_ensemble_" + turn);
		}
		for (int i = 0; i < all.size(); i++) {
			int which = i;
			server(s -> {
				shown.forEach(Mob::discard);
				shown.clear();
				Mob prey = pose(s.overworld(), EntityTypes.SHEEP, 4, floor, -3);
				prey.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
				prey.setHealth(900);
				Mob m = all.get(which).spawn(s.overworld(), new BlockPos(which == 2 ? 1 : -3, floor, -3), EntitySpawnReason.COMMAND);
				m.setTarget(prey);
				shown.add(prey);
				shown.add(m);
				return null;
			});
			for (int k = 0; k < (which == 3 ? 14 : 8); k++) {
				Thread.sleep(600);
				shot("secte_" + (1 + which) + "_" + (k < 10 ? "0" : "") + k);
			}
		}
	}

	/** Les camps des Héritiers : de loin, de près, de l'intérieur, puis la garnison face au joueur. {@code job[2]} : le camp. */
	static void camps(String which) throws Exception {
		com.tsukanix.arcanum.city.Camp c = com.tsukanix.arcanum.city.Camp.valueOf(which.toUpperCase(java.util.Locale.ROOT));
		int g = server(s -> c.spot("entree").getY() - 1);
		double x = c.x();
		double z = c.z();
		double r = c.radius();
		BlockPos door = server(s -> c.spot("entree"));
		BlockPos top = server(s -> c.spot("sommet"));
		BlockPos chest = server(s -> c.spot("coffre"));
		BlockPos cage = server(s -> c.spot("cage"));
		double ux = (door.getX() - x) / Math.hypot(door.getX() - x, door.getZ() - z); // du centre vers la porte
		double uz = (door.getZ() - z) / Math.hypot(door.getX() - x, door.getZ() - z);
		String n = which + "_";
		List<View> views = new ArrayList<>(List.of(new View(n + "1_loin", x + (ux * 2.1 - uz * 0.8) * r, z + (uz * 2.1 + ux * 0.8) * r, r * 0.6, x, z, r * 0.35), new View(n + "2_entree", x + ux * r * 1.35, z + uz * r * 1.35, 4, x, z, r * 0.45),
			new View(n + "3_cour", x + ux * r * 0.72 - uz * 5, z + uz * r * 0.72 + ux * 5, 2, x, z, r * 0.3), new View(n + "4_derriere", x - (ux * 1.3 - uz * 0.7) * r, z - (uz * 1.3 + ux * 0.7) * r, r * 0.5, x, z, r * 0.3),
			new View(n + "5_sommet", top.getX() + 0.5 + (top.getX() - chest.getX()) * 1.5, top.getZ() + 0.5 + (top.getZ() - chest.getZ()) * 1.5, top.getY() - g + 1, chest.getX() + 0.5, chest.getZ() + 0.5, chest.getY() - g + 1), new View(n + "6_cage", cage.getX() + ux * 16 - uz * 10, cage.getZ() + uz * 16 + ux * 10, cage.getY() - g + 5, cage.getX(), cage.getZ(), cage.getY() - g),
			new View(n + "7_cote", x - uz * r * 1.1, z + ux * r * 1.1, 8, x, z, r * 0.35), new View(n + "8_dedans", x + ux * 5, z + uz * 5, 2, x - ux * 6, z - uz * 6, 7), new View(n + "9_dessus", x + ux * r * 0.6, z + uz * r * 0.6, r * 2.2, x, z, 0)));
		String only = System.getenv().getOrDefault("ARCANUM_LAB_VUES", "");
		views.removeIf(v -> !only.isBlank() && Arrays.stream(only.split(",")).noneMatch(v.name().substring(n.length())::startsWith));
		server(s -> {
			Adventure.set(s, true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		BlastLab.command("time set noon");
		for (View v : views) {
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(500);
			shot(v.name());
		}
		if (only.isBlank() || only.contains("nuit")) {
			BlastLab.command("time set midnight");
			View v = new View(n + "nuit", x + (ux * 1.7 - uz * 0.6) * r, z + (uz * 1.7 + ux * 0.6) * r, r * 0.4, x, z, r * 0.4);
			BlastLab.look(v.x(), v.z(), g + v.y(), v.tx(), v.tz(), g + v.ty());
			BlastLab.settle();
			Thread.sleep(500);
			shot(v.name());
			BlastLab.command("time set noon");
		}
		if (only.isBlank() || only.contains("combat")) {
			server(s -> {
				ServerPlayer p = player(s);
				p.setGameMode(GameType.SURVIVAL);
				p.setHealth(20);
				p.getAbilities().flying = false;
				p.onUpdateAbilities();
				return null;
			});
			BlastLab.look(x + ux * (r - 9) + 0.5, z + uz * (r - 9) + 0.5, g + 1, x, z, g + 5);
			for (int j = 0; j < 12; j++) {
				Thread.sleep(500);
				shot(n + "combat_" + (j < 10 ? "0" : "") + j);
			}
			Arcanum.LOGGER.info("[labo] {} : vie {}, {} Héritiers autour", which, server(s -> player(s).getHealth()), server(s -> s.overworld().getEntitiesOfClass(com.tsukanix.arcanum.creature.Heir.class, player(s).getBoundingBox().inflate(120)).size()));
			server(s -> {
				ServerPlayer p = player(s);
				p.setGameMode(GameType.CREATIVE);
				p.getInventory().clearContent();
				press(p, chest);
				press(p, chest);
				Arcanum.LOGGER.info("[labo] coffre de {} : {} (attendu : un livre et un bâton)", which, p.getInventory().getNonEquipmentItems().stream().filter(i -> !i.isEmpty()).map(i -> i.getHoverName().getString()).toList());
				return null;
			});
		}
	}
}
