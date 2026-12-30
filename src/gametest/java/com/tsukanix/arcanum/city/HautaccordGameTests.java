package com.tsukanix.arcanum.city;

import com.tsukanix.arcanum.quest.ByHeart;
import com.tsukanix.arcanum.ruin.TurningShadows;
import com.tsukanix.arcanum.quest.GardenMortar;
import com.tsukanix.arcanum.ruin.OldTune;
import com.tsukanix.arcanum.quest.GiantSeesaw;
import com.tsukanix.arcanum.ruin.SlidingCut;
import com.tsukanix.arcanum.quest.LastVigil;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.quest.SlowBranch;
import com.tsukanix.arcanum.quest.WindMail;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.world.TestMap;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;

/** La ville livrée avec le mod se lit en entier, et chaque habitant a une place où tenir debout. Les interdits se testent dans le vrai jeu : ARCANUM_LAB=garde. */
public class HautaccordGameTests {
	private static BlockState at(BlockPos p) {
		return at(CityBlocks.get(), p);
	}

	private static BlockState at(CityBlocks city, BlockPos p) {
		int[] cells = city.chunk(p.getX() >> 4, p.getZ() >> 4);
		return city.states[cells[((p.getX() & 15) * 16 + (p.getZ() & 15)) * city.height + p.getY() + city.ground]];
	}

	private static boolean solid(BlockPos p) {
		return !at(p).getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
	}

	@GameTest
	public void wholeCity(GameTestHelper helper) {
		helper.assertTrue(CityGen.count() > 900, "Il manque un morceau de la ville");
		for (String name : new String[] {"apparition", "maud", "anselme", "tibalt", "passante", "orsane", "taule", "basile", "gersende", "garance", "firmin", "isarde", "colombe", "isaut", "ambroise", "ferreol", "ursule", "odilon", "perchoir_0", "perchoir_1", "perchoir_2", "perchoir_3", "foyer_devant", "dortoir", "accord"}) {
			BlockPos p = CityBlocks.get().spots.get(name).at();
			helper.assertTrue(!solid(p) && !solid(p.above()) && solid(p.below()), "On ne tient pas debout à la place " + name + " : " + at(p) + " sur " + at(p.below()));
		}
		helper.assertTrue(CityBlocks.get().lamps.size() > 40, "Les lampes de Braséane manquent");
		helper.assertFalse(Hautaccord.exists(), "Un monde de test n'a pas la ville"); // sinon tous les essais voisins seraient protégés
		helper.succeed();
	}

	/** On monte à pied, sans rien casser, de l'entrée du nid jusqu'au coffre ; et il reste assez d'abris en chemin. */
	@GameTest
	public void nestCanBeClimbed(GameTestHelper helper) {
		climb(helper, Ruin.FAUCONNIERS);
	}

	/** La même montée au cercle des Lames jurées. */
	@GameTest
	public void bladesCanBeClimbed(GameTestHelper helper) {
		climb(helper, Ruin.LAMES);
	}

	/** Le donjon des Rois-maçons se monte à pied, depuis la porte de la ville. */
	@GameTest(maxTicks = 200)
	public void masonsKeepCanBeClimbed(GameTestHelper helper) {
		climb(helper, Ruin.MACONS);
	}

	/** Du hameau des Puisatiers, on descend la racine jusqu'à la porte de la tour, puis on monte ; et l'on n'est jamais loin d'une prise. */
	@GameTest(maxTicks = 200)
	public void wellCanBeClimbed(GameTestHelper helper) {
		helper.assertTrue(Ruin.PUISATIERS.count("racine_") > 12, "Trop peu de racines où se tenir");
		climb(helper, Ruin.PUISATIERS);
	}

	/** Au relais des Cavaliers d'orage, la ligne de verre mène au mât, et la tourelle à son sommet ; et l'on quitte la ligne à pied sur chaque refuge. */
	@GameTest(maxTicks = 200)
	public void ridersRelayCanBeClimbed(GameTestHelper helper) {
		CityBlocks relay = Ruin.CAVALIERS.blocks();
		helper.assertTrue(Ruin.CAVALIERS.count("refuge_") == 3, "Il manque un refuge");
		for (int i = 0; i < 3; i++) {
			BlockPos p = relay.spots.get("refuge_" + i).at();
			helper.assertTrue(free(relay, p) && free(relay, p.above()) && !free(relay, p.below()), "On ne tient pas au refuge " + i);
			helper.assertTrue(Math.abs(p.getX() * 544.0 - p.getZ() * 352.0) / Math.hypot(352, 544) > 4.5, "Le refuge " + i + " est sur la ligne");
		}
		climb(helper, Ruin.CAVALIERS);
	}

	/** Le Mur des petits a ses sept niches, encore bouchées. */
	@GameTest
	public void smallWallIsReady(GameTestHelper helper) {
		for (int i = 0; i < 7; i++) {
			helper.assertTrue(at(CityBlocks.get().spots.get("niche_" + i).at()).is(Blocks.TUFF_BRICKS), "Il manque la niche " + i);
		}
		helper.succeed();
	}

	/** L'arbre de Haute-Sève tient debout, et rien ne le relie encore aux trois maisons : la place des branches est libre jusqu'à leur porte. */
	@GameTest
	public void slowTreeIsReady(GameTestHelper helper) {
		BlockPos tree = CityBlocks.get().spots.get("arbre").at();
		helper.assertTrue(solid(tree) && solid(tree.above(4)), "Il manque l'arbre");
		for (int i = 0; i < SlowBranch.BRANCHES; i++) {
			BlockPos door = CityBlocks.get().spots.get("branche_" + i).at();
			List<BlockPos> path = SlowBranch.path(tree, door);
			helper.assertTrue(path.size() >= 5, "La branche " + i + " est trop courte : " + path.size());
			for (BlockPos p : path) {
				helper.assertTrue(!solid(p) && !solid(p.above()) && !solid(p.above(2)), "La branche " + i + " bute en " + p + " : " + at(p));
			}
			BlockPos below = SlowBranch.under(tree, door);
			helper.assertTrue(!solid(below) && !solid(below.above()) && solid(below.below()), "On ne tient pas sous la branche " + i);
		}
		helper.succeed();
	}

	/** L'arène de Liesse a ses quatre cloches, son socle et assez de lampes dans ses gradins. */
	@GameTest
	public void arenaIsReady(GameTestHelper helper) {
		for (int i = 0; i < 4; i++) {
			helper.assertTrue(at(CityBlocks.get().spots.get("cloche_" + i).at()).is(Blocks.BELL), "Il manque la cloche " + i);
		}
		helper.assertTrue(at(CityBlocks.get().spots.get("centre").at()).is(Blocks.CHISELED_SANDSTONE), "Il manque le socle");
		long lamps = CityBlocks.get().spots.entrySet().stream().filter(e -> e.getKey().startsWith("gradin_") && at(e.getValue().at()).hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)).count();
		helper.assertTrue(lamps >= 40, "Trop peu de lampes dans les gradins : " + lamps);
		helper.succeed();
	}

	/** La cour des Lettres : l'échelle se prend en sautant, chaque couloir de vent est libre, et chaque manche a la place de se lever. */
	@GameTest
	public void windMailIsReady(GameTestHelper helper) {
		BlockPos first = CityBlocks.get().spots.get("perchoir_0").at();
		int rung = 0;
		while (rung < 20 && !at(first.offset(-4, -1 - rung, 0)).isAir()) {
			rung++;
		}
		BlockPos foot = first.offset(-4, -1 - rung, 0);
		helper.assertTrue(!solid(foot) && solid(foot.below()), "Le dernier barreau doit manquer, un seul : " + at(foot) + " sur " + at(foot.below()));
		helper.assertTrue(solid(CityBlocks.get().spots.get("rose").at()), "Il manque la rose des vents");
		for (int i = 0; i < WindMail.WINDS; i++) {
			BlockPos a = CityBlocks.get().spots.get("perchoir_" + i).at();
			BlockPos b = CityBlocks.get().spots.get("perchoir_" + (i + 1)).at();
			int far = Math.max(Math.abs(b.getX() - a.getX()), Math.abs(b.getZ() - a.getZ()));
			int dx = Integer.signum(b.getX() - a.getX());
			int dz = Integer.signum(b.getZ() - a.getZ());
			for (int k = 0; k <= far; k++) {
				for (int side = -1; side <= 1; side++) {
					for (int y = 0; y < 3; y++) {
						BlockPos p = new BlockPos(a.getX() + dx * k + dz * side, a.getY() + Math.round((float) (b.getY() - a.getY()) * k / far) + y, a.getZ() + dz * k + dx * side);
						helper.assertTrue(!solid(p) || k <= 3 || k >= far - 3, "Le vent " + i + " bute en " + p + " : " + at(p));
					}
				}
			}
			BlockPos top = CityBlocks.get().spots.get("manche_" + i).at();
			for (int state : new int[] {WindMail.CALM, WindMail.BLOW, WindMail.FEINT, WindMail.BACK}) {
				for (int n = 0; n < 4; n++) {
					BlockPos p = WindMail.cloth(top, new Vec3(dx, 0, dz), state, n);
					boolean wool = at(p).is(Blocks.WOOL.red()) || at(p).is(Blocks.WOOL.white());
					helper.assertTrue(at(p).isAir() || state == WindMail.CALM && wool || wool, "La manche " + i + " bute en " + p + " : " + at(p));
				}
			}
			int longest = 0;
			for (int t = 0, run = 0; t < 400; t++) {
				run = WindMail.state(i, t) == WindMail.BLOW ? run + 1 : 0;
				longest = Math.max(longest, run);
			}
			helper.assertTrue(longest >= 50, "Le vent " + i + " ne laisse pas le temps de sauter : " + longest);
		}
		helper.succeed();
	}

	private static void climb(GameTestHelper helper, Ruin ruin) {
		CityBlocks nest = ruin.blocks();
		BlockPos start = nest.spots.get("entree").at();
		BlockPos goal = nest.spots.get("sommet").at();
		Set<BlockPos> seen = new HashSet<>(Set.of(start));
		Deque<BlockPos> todo = new ArrayDeque<>(seen);
		BlockPos highest = start;
		while (!todo.isEmpty() && !seen.contains(goal)) {
			BlockPos p = todo.poll();
			highest = p.getY() > highest.getY() ? p : highest;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				for (int dy = 1; dy >= -3; dy--) {
					BlockPos q = p.relative(d).above(dy);
					if (Math.hypot(q.getX(), q.getZ()) < ruin.radius() - 2 && free(nest, q) && free(nest, q.above()) && (dy < 1 || free(nest, p.above(2))) && !free(nest, q.below())) {
						if (seen.add(q)) {
							todo.add(q);
						}
						break;
					}
				}
			}
		}
		helper.assertTrue(seen.contains(goal), "On n'atteint pas le sommet : on s'arrête en " + highest + ", but " + goal);
		for (String name : new String[] {"coffre", "carnet", "perchoir"}) {
			helper.assertTrue(!at(nest, nest.spots.get(name).at()).isAir(), "Il manque " + name);
		}
		helper.succeed();
	}

	private static boolean free(CityBlocks city, BlockPos p) {
		return at(city, p).getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y) <= 0.5; // une dalle se monte sans sauter
	}

	/** Personne ne marche dans la lave sans l'avoir vue : au ras de la rue, elle a une margelle ou une grille. */
	@GameTest
	public void noHiddenLava(GameTestHelper helper) {
		int bad = 0;
		BlockPos last = BlockPos.ZERO;
		for (int x = 40; x < 260; x++) {
			for (int z = -200; z < 40; z++) {
				BlockPos p = new BlockPos(x, 0, z);
				if (Math.hypot(x, z) > 255 || !at(p).is(Blocks.LAVA) || solid(p.above())) {
					continue;
				}
				for (BlockPos q : new BlockPos[] {p.north(), p.south(), p.east(), p.west()}) {
					if (solid(q) && !solid(q.above()) && !at(q).getBlock().getDescriptionId().contains("grate")) {
						bad++;
						last = p;
					}
				}
			}
		}
		helper.assertTrue(bad == 0, bad + " bords de lave sans margelle, dont " + last);
		helper.succeed();
	}

	/** La ruelle des Chaises : devant chaque chaise vide, on tient debout, le dos tourné ; et les lanternes attendent, éteintes. */
	@GameTest
	public void emptyChairsAreReady(GameTestHelper helper) {
		for (int i = 0; i < LastVigil.CHAIRS; i++) {
			CityBlocks.Spot chair = CityBlocks.get().spots.get("veille_chaise_" + i);
			helper.assertTrue(at(chair.at()).getBlock() instanceof net.minecraft.world.level.block.StairBlock, "Il manque la chaise " + i);
			helper.assertTrue(!solid(chair.at().above()) && !solid(chair.at().above(2)), "On ne peut pas s'asseoir sur la chaise " + i);
			BlockPos front = chair.at().relative(Direction.fromYRot(chair.yaw()), i == 5 ? -2 : 2);
			helper.assertTrue(!solid(front) && !solid(front.above()) && solid(front.below()), "On ne tient pas devant la chaise " + i + " : " + at(front));
			if (i < LastVigil.CHAIRS - 1) {
				String house = "veille_lampe_" + i + "_";
				var lamps = CityBlocks.get().spots.entrySet().stream().filter(e -> e.getKey().startsWith(house)).toList();
				helper.assertTrue(lamps.size() >= 3 && lamps.stream().allMatch(e -> at(e.getValue().at()).isAir()), "Les lanternes de la maison " + i + " ne sont pas éteintes");
			}
		}
		net.minecraft.world.phys.Vec3 south = new net.minecraft.world.phys.Vec3(0, -0.4, 1);
		helper.assertTrue(LastVigil.facing(net.minecraft.world.phys.Vec3.ZERO, south, new net.minecraft.world.phys.Vec3(0, 0, 3)) > 0.9, "Il la regarde");
		helper.assertTrue(LastVigil.facing(net.minecraft.world.phys.Vec3.ZERO, south, new net.minecraft.world.phys.Vec3(0, 0, -3)) < -0.9, "Il lui tourne le dos");
		helper.succeed();
	}

	/** De l'avenue du bourg des Horlogers, on monte de pierre en pierre jusqu'à la chambre, sans jamais être loin d'un palier. */
	@GameTest
	public void stoppedStairsCanBeClimbed(GameTestHelper helper) {
		helper.assertTrue(Ruin.HORLOGERS.count("palier_") >= 6, "Trop peu de paliers");
		helper.assertTrue(Ruin.HORLOGERS.count("pierre_") >= 25, "Trop peu de pierres en l'air");
		CityBlocks town = Ruin.HORLOGERS.blocks();
		for (int i = 0; i < Ruin.HORLOGERS.count("palier_"); i++) {
			BlockPos p = town.spots.get("palier_" + i).at();
			helper.assertTrue(free(town, p) && free(town, p.above()) && !free(town, p.below()), "On ne tient pas sur le palier " + i + " : " + at(town, p) + " sur " + at(town, p.below()));
		}
		climb(helper, Ruin.HORLOGERS);
	}

	/** Le guet d'Isarde se monte à pied, et rien n'arrête ceux qui viennent du bout de la rue. */
	@GameTest
	public void watchCanBeKept(GameTestHelper helper) {
		CityBlocks city = CityBlocks.get();
		Set<BlockPos> seen = new HashSet<>(Set.of(city.spots.get("seuil_guet").at()));
		Deque<BlockPos> todo = new ArrayDeque<>(seen);
		while (!todo.isEmpty() && seen.size() < 6000) {
			BlockPos p = todo.poll();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				for (int dy = 1; dy >= -1; dy--) {
					BlockPos q = p.relative(d).above(dy);
					if (!solid(q) && !solid(q.above()) && solid(q.below())) {
						if (seen.add(q)) {
							todo.add(q);
						}
						break;
					}
				}
			}
		}
		helper.assertTrue(seen.contains(city.spots.get("isarde").at()), "On ne monte pas jusqu'à Isarde");
		for (int i = 0; i < com.tsukanix.arcanum.quest.Horizon.GUESTS; i++) {
			helper.assertTrue(seen.contains(city.spots.get("hote_" + i).at()), "Personne ne peut s'asseoir en " + i);
		}
		for (String name : new String[] {"lunette", "gong"}) {
			helper.assertTrue(!at(city.spots.get(name).at()).isAir(), "Il manque " + name);
		}
		BlockPos a = city.spots.get("horizon").at();
		BlockPos b = city.spots.get("pas").at();
		for (int i = 0; i <= 100; i++) {
			BlockPos p = BlockPos.containing(a.getX() + 0.5 + (b.getX() - a.getX()) * i / 100.0, a.getY(), a.getZ() + 0.5 + (b.getZ() - a.getZ()) * i / 100.0);
			helper.assertTrue(!solid(p.above()) && !solid(p.above(2)), "La rue de Midi est barrée en " + p + " : " + at(p));
		}
		helper.succeed();
	}

	/** Le mur des Vigies se passe trou par trou, puis la tour se monte. */
	@GameTest(maxTicks = 200)
	public void watchWallCanBeClimbed(GameTestHelper helper) {
		climb(helper, Ruin.VIGIES);
	}

	/** Le port des Éclusiers se passe trou par trou, puis la tour se monte. */
	@GameTest(maxTicks = 200)
	public void harbourCanBeClimbed(GameTestHelper helper) {
		climb(helper, Ruin.ECLUSIERS);
	}

	/** Le fond de la mer, au port et dans la cathédrale occupée : aucune cuvette ne fuit, aucun corail vivant n'est au sec, aucune éponge sèche ne boit une cuvette. */
	@GameTest(maxTicks = 200)
	public void seaBedHolds(GameTestHelper helper) {
		for (CityBlocks city : List.of(Ruin.ECLUSIERS.blocks(), Camp.SIEGE.blocks())) {
			java.util.Map<Long, int[]> chunks = new java.util.HashMap<>();
			java.util.function.Function<BlockPos, BlockState> look = p -> {
				int[] cells = chunks.computeIfAbsent(net.minecraft.world.level.ChunkPos.pack(p.getX() >> 4, p.getZ() >> 4), k -> {
					int[] c = city.chunk(p.getX() >> 4, p.getZ() >> 4);
					return c == null ? new int[256 * city.height] : c;
				});
				int cell = cells[((p.getX() & 15) * 16 + (p.getZ() & 15)) * city.height + p.getY() + city.ground];
				return cell == CityBlocks.OUTSIDE ? Blocks.AIR.defaultBlockState() : city.states[cell];
			};
			int water = 0;
			int alive = 0;
			for (BlockPos p : BlockPos.betweenClosed(-96, -4, -96, 95, 30, 95)) {
				BlockState state = look.apply(p);
				if (state.isAir()) {
					continue;
				}
				boolean wet = !state.getFluidState().isEmpty();
				boolean coral = state.is(Blocks.TUBE_CORAL_BLOCK) || state.is(Blocks.BRAIN_CORAL_BLOCK);
				if (!wet && !coral && !state.is(Blocks.SPONGE)) {
					continue;
				}
				boolean touches = false;
				for (Direction d : Direction.values()) {
					BlockState beside = look.apply(p.relative(d));
					boolean fluid = !beside.getFluidState().isEmpty();
					touches |= fluid;
					helper.assertTrue(!wet || d == Direction.UP || fluid || beside.isSolidRender(), "L'eau fuit en " + p + " vers " + d + " : " + beside);
				}
				helper.assertTrue(!coral || touches, "Un corail vivant est au sec en " + p);
				helper.assertTrue(!state.is(Blocks.SPONGE) || !touches, "Une éponge boit la cuvette en " + p);
				water += wet ? 1 : 0;
				alive += coral ? 1 : 0;
			}
			helper.assertTrue(water > 100 && alive > 50, "Il ne reste rien de la mer : " + water + " eaux, " + alive + " coraux");
		}
		helper.succeed();
	}

	/** La cour de Firmin tient l'eau : aucun trou dans ses murs, ses six meubles sont en bas, et l'on descend à pied jusqu'à eux. */
	@GameTest
	public void courtHoldsWater(GameTestHelper helper) {
		CityBlocks city = CityBlocks.get();
		BlockPos a = city.spots.get("cour_a").at();
		BlockPos b = city.spots.get("cour_b").at();
		int x0 = Math.min(a.getX(), b.getX());
		int x1 = Math.max(a.getX(), b.getX());
		int z0 = Math.min(a.getZ(), b.getZ());
		int z1 = Math.max(a.getZ(), b.getZ());
		for (int y = a.getY(); y <= b.getY(); y++) {
			for (int x = x0 - 1; x <= x1 + 1; x++) {
				for (int z = z0 - 1; z <= z1 + 1; z++) {
					if (x < x0 || x > x1 || z < z0 || z > z1) {
						BlockPos p = new BlockPos(x, y, z);
						helper.assertTrue(solid(p), "La cour fuit en " + p + " : " + at(p));
					}
				}
			}
		}
		Set<BlockPos> seen = new HashSet<>(Set.of(city.spots.get("firmin").at()));
		Deque<BlockPos> todo = new ArrayDeque<>(seen);
		while (!todo.isEmpty() && seen.size() < 4000) {
			BlockPos p = todo.poll();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				for (int dy = 1; dy >= -1; dy--) {
					BlockPos q = p.relative(d).above(dy);
					if (!solid(q) && !solid(q.above()) && solid(q.below())) {
						if (seen.add(q)) {
							todo.add(q);
						}
						break;
					}
				}
			}
		}
		for (int i = 0; i < com.tsukanix.arcanum.quest.HighTide.GOODS; i++) {
			BlockPos good = city.spots.get("meuble_" + i).at();
			helper.assertTrue(!at(good).isAir(), "Il manque le meuble " + i);
			helper.assertTrue(Direction.Plane.HORIZONTAL.stream().anyMatch(d -> seen.contains(good.relative(d))), "On n'atteint pas le meuble " + i);
			BlockPos up = city.spots.get("etage_" + i).at();
			helper.assertTrue(at(up).isAir() && solid(up.below()), "Pas de place au balcon pour le meuble " + i);
		}
		helper.assertTrue(seen.contains(city.spots.get("balcon").at()), "On n'atteint pas le balcon par la galerie");
		helper.succeed();
	}

	/** Du chemin au sommet du fort des Géomètres, en comptant sur les pierres qui glissent ; et sans elles, on n'y arrive pas. */
	@GameTest
	public void slicedFortCanBeClimbed(GameTestHelper helper) {
		CityBlocks fort = Ruin.GEOMETRES.blocks();
		for (int i = 0; i < 5; i++) {
			BlockPos p = fort.spots.get("palier_" + i).at();
			helper.assertTrue(free(fort, p) && free(fort, p.above()) && !free(fort, p.below()), "On ne tient pas sur le palier " + i + " : " + at(fort, p) + " sur " + at(fort, p.below()));
		}
		for (BlockPos p : BlockPos.betweenClosed(-6, 12, -10, 4, 31, 10)) {
			if (SlidingCut.sweeps(p)) {
				helper.assertTrue(at(fort, p).isAir() && free(fort, p.above()) && free(fort, p.above(2)), "Quelque chose gêne la pierre qui glisse en " + p.toShortString());
			}
		}
		helper.assertTrue(!reach(fort, Ruin.GEOMETRES.radius(), p -> false).contains(fort.spots.get("sommet").at()), "On atteint le sommet sans passer la coupe");
		helper.assertTrue(reach(fort, Ruin.GEOMETRES.radius(), SlidingCut::sweeps).contains(fort.spots.get("sommet").at()), "On n'atteint pas le sommet");
		for (String name : new String[] {"coffre", "carnet", "perchoir"}) {
			helper.assertTrue(!at(fort, fort.spots.get(name).at()).isAir(), "Il manque " + name);
		}
		helper.succeed();
	}

	/** Partout où l'on peut aller à pied depuis l'entrée ; « stone » : un bloc que le jeu pose là par moments. */
	private static Set<BlockPos> reach(CityBlocks place, int radius, java.util.function.Predicate<BlockPos> stone) {
		BlockPos start = place.spots.get("entree").at();
		Set<BlockPos> seen = new HashSet<>(Set.of(start));
		Deque<BlockPos> todo = new ArrayDeque<>(seen);
		while (!todo.isEmpty()) {
			BlockPos p = todo.poll();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				for (int dy = 1; dy >= -3; dy--) {
					BlockPos q = p.relative(d).above(dy);
					if (Math.hypot(q.getX(), q.getZ()) < radius - 2 && free(place, q) && free(place, q.above()) && (dy < 1 || free(place, p.above(2))) && (!free(place, q.below()) || stone.test(q.below()))) {
						if (seen.add(q)) {
							todo.add(q);
						}
						break;
					}
				}
			}
		}
		return seen;
	}

	/** La cour de la Bascule : le plongeoir donne sur le bout de la règle, rien ne gêne la bille jusqu'à la cloche, et les lampes attendent. */
	@GameTest
	public void seesawIsReady(GameTestHelper helper) {
		BlockPos pivot = CityBlocks.get().spots.get("bascule").at();
		for (GiantSeesaw.Board b : GiantSeesaw.Board.values()) {
			for (int u = -GiantSeesaw.HALF; u < GiantSeesaw.HALF; u++) {
				helper.assertTrue(Math.abs(GiantSeesaw.height(b, u) - GiantSeesaw.height(b, u + 1)) <= 1, "La règle a une marche trop haute : " + b + " en " + u);
			}
		}
		for (int u = -GiantSeesaw.HALF; u <= GiantSeesaw.HALF; u++) {
			for (int v = -1; v <= 1; v++) {
				for (int y = 0; y < 5; y++) {
					helper.assertTrue(at(pivot.offset(u, y, v)).isAir(), "Quelque chose gêne la règle en " + u + ", " + y + ", " + v);
				}
				helper.assertTrue(solid(pivot.offset(u, -1, v)), "Il n'y a pas de sol sous la règle");
			}
		}
		for (int y = 0; y < 18; y++) {
			helper.assertTrue(!solid(pivot.offset(6, y, 0)) && !solid(pivot.offset(-6, y, 0)), "La bille ou le sauteur se cogne à la hauteur " + y);
		}
		helper.assertTrue(solid(pivot.offset(-6, 7, -2)) && !solid(pivot.offset(-6, 8, -2)), "Il manque le plongeoir");
		for (int i = 0; i < GiantSeesaw.LEVELS; i++) {
			helper.assertTrue(at(CityBlocks.get().spots.get("bascule_lampe_" + i).at()).getBlock() instanceof net.minecraft.world.level.block.CopperBulbBlock, "Il manque la lampe " + i);
		}
		helper.succeed();
	}

	/** La cour de la Grande Presse : on marche jusqu'au registre, à chaque pupitre et à chaque caractère, et tout est à sa place. */
	@GameTest
	public void pageCanBeRead(GameTestHelper helper) {
		CityBlocks city = CityBlocks.get();
		Set<BlockPos> seen = new HashSet<>(Set.of(city.spots.get("marge").at()));
		Deque<BlockPos> todo = new ArrayDeque<>(seen);
		while (!todo.isEmpty() && seen.size() < 6000) {
			BlockPos p = todo.poll();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				for (int dy = 1; dy >= -1; dy--) {
					BlockPos q = p.relative(d).above(dy);
					if (!solid(q) && !solid(q.above()) && solid(q.below())) {
						if (seen.add(q)) {
							todo.add(q);
						}
						break;
					}
				}
			}
		}
		helper.assertTrue(seen.contains(city.spots.get("eleve").at()), "On n'atteint pas le registre");
		for (int i = 0; i <= com.tsukanix.arcanum.quest.FadingPage.THINGS; i++) {
			BlockPos letter = city.spots.get("lettre_" + i).at();
			helper.assertTrue(at(letter).is(com.tsukanix.arcanum.quest.FadingPage.thing(i).getBlock()), "Le caractère " + i + " n'est pas le bon : " + at(letter));
			helper.assertTrue(Direction.Plane.HORIZONTAL.stream().anyMatch(d -> seen.contains(letter.below().relative(d))), "On n'atteint pas le caractère " + i);
		}
		for (int i = 0; i < com.tsukanix.arcanum.quest.FadingPage.DESKS; i++) {
			BlockPos desk = city.spots.get("oubli_" + i).at();
			helper.assertTrue(at(desk).is(com.tsukanix.arcanum.quest.FadingPage.thing(i).getBlock()), "Le pupitre " + i + " n'a pas sa chose : " + at(desk));
		}
		BlockPos press = city.spots.get("presse").at();
		helper.assertTrue(at(press.offset(1, 0, 1)).is(net.minecraft.world.level.block.Blocks.IRON_BLOCK) && at(press.offset(1, -1, 1)).isAir() && at(press.offset(1, -2, 1)).isAir(), "Le plateau de la presse ne peut pas tomber");
		helper.succeed();
	}

	/** Le tribunal des Juges : l'allée, puis l'escalier jusqu'à la salle d'audience. */
	@GameTest(maxTicks = 200)
	public void courtCanBeClimbed(GameTestHelper helper) {
		climb(helper, Ruin.JUGES);
	}

	/** De la route au sommet de l'opéra, par les neuf places, sans jamais sauter plus d'une demi-marche entre elles. */
	@GameTest
	public void operaCanBeClimbed(GameTestHelper helper) {
		climb(helper, Ruin.CHORISTES);
		CityBlocks hall = Ruin.CHORISTES.blocks();
		Set<BlockPos> seen = reach(hall, Ruin.CHORISTES.radius(), p -> false);
		for (int i = 0; i < OldTune.PLACES; i++) {
			BlockPos p = hall.spots.get("place_" + i).at();
			helper.assertTrue(seen.contains(p), "On n'arrive pas à la place " + i);
			helper.assertTrue(i == 0 || p.getY() == hall.spots.get("place_" + (i - 1)).at().getY() + 4, "Les places montent avec la mélodie");
			for (int y = 1; y < 4; y++) {
				helper.assertTrue(free(hall, p.above(y)), "On se cogne à la place " + i);
			}
		}
		for (String name : new String[] {"coffre", "carnet", "perchoir"}) {
			helper.assertTrue(!at(hall, hall.spots.get(name).at()).isAir(), "Il manque " + name);
		}
		helper.succeed();
	}

	/** La cour du Mortier : la culasse a son trou, les six carrés sont vides, et on court de l'un à l'autre sans sauter. */
	@GameTest
	public void mortarYardIsReady(GameTestHelper helper) {
		var spots = CityBlocks.get().spots;
		helper.assertTrue(at(spots.get("mortier").at()).isAir() && solid(spots.get("mortier").at().below()), "Il manque le trou de la culasse");
		BlockPos mouth = spots.get("mortier_bouche").at();
		for (int y = 0; y < 26; y++) {
			helper.assertTrue(!solid(mouth.above(y)), "Quelque chose bouche le mortier");
		}
		Set<BlockPos> seen = new HashSet<>(Set.of(spots.get("carre_0").at()));
		Deque<BlockPos> todo = new ArrayDeque<>(seen);
		while (!todo.isEmpty()) {
			BlockPos p = todo.poll();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos q = p.relative(d);
				if (q.closerThan(spots.get("carre_1").at(), 20) && !solid(q) && !solid(q.above()) && solid(q.below()) && seen.add(q)) {
					todo.add(q);
				}
			}
		}
		for (int i = 0; i < GardenMortar.BEDS; i++) {
			BlockPos bed = spots.get("carre_" + i).at();
			helper.assertTrue(seen.contains(bed), "On ne court pas jusqu'au carré " + i);
			for (BlockPos p : BlockPos.betweenClosed(bed.offset(-1, 0, -1), bed.offset(1, 0, 1))) {
				helper.assertTrue(at(p).isAir() && at(p.below()).is(net.minecraft.world.level.block.Blocks.MUD), "Le carré " + i + " n'est pas prêt en " + p.toShortString());
			}
		}
		helper.assertTrue(seen.contains(spots.get("ursule").at()), "On ne va pas jusqu'à Ursule");
		helper.succeed();
	}

	/** La tour des Porte-lumière se monte à pied, du chemin au sommet. */
	@GameTest
	public void whiteTowerCanBeClimbed(GameTestHelper helper) {
		climb(helper, Ruin.PORTEURS);
	}

	/** La place de verre se traverse d'ombre en ombre, au pas, sans jamais voir la lumière ; mais pas en courant tout droit. */
	@GameTest
	public void shadowsLeadToTheTower(GameTestHelper helper) {
		CityBlocks town = Ruin.PORTEURS.blocks();
		List<BlockPos> stones = new java.util.ArrayList<>();
		for (int i = 0; i < TurningShadows.STONES; i++) {
			stones.add(town.spots.get("pierre_" + i).at());
		}
		for (int file = 0; file < 6; file++) { // chaque file mène au but à elle seule
			List<BlockPos> three = stones.subList(file * 3, file * 3 + 3);
			Set<BlockPos> here = new HashSet<>();
			int done = -1;
			for (int t = 0; t < 1400 && done < 0; t += 5) { // un bloc tous les 5 ticks : 4 blocs par seconde, le pas de marche
				Set<BlockPos> next = new HashSet<>();
				BlockPos first = three.getFirst();
				for (int x = -3; x <= 3; x++) {
					for (int z = -3; z <= 3; z++) {
						here.add(first.offset(x, 0, z)); // il a rejoint la première pierre
					}
				}
				for (BlockPos p : here) {
					for (int k = 0; k < 5; k++) {
						BlockPos q = k == 4 ? p : p.relative(Direction.from2DDataValue(k));
						double angle = TurningShadows.angle(t);
						if (!free(town, q) || !free(town, q.above())) {
							continue;
						}
						if (TurningShadows.lit(t) && three.stream().noneMatch(s -> TurningShadows.shades(q.getX() - s.getX(), q.getZ() - s.getZ(), angle))) {
							continue;
						}
						if (Math.hypot(q.getX(), q.getZ()) < TurningShadows.INNER) {
							done = t;
						}
						next.add(q);
					}
				}
				here = next;
			}
			helper.assertTrue(done > 0, "La file " + file + " ne mène pas à la tour");
		}
		double run = (TurningShadows.OUTER - TurningShadows.INNER) / 5.6 * 20;
		helper.assertTrue(run > TurningShadows.DARK + TurningShadows.LIMIT + 8, "On traverse la place en courant");
		helper.succeed();
	}

	/** La maison d'Odilon : un sol plat, rien dessus, une borne, un clou ; et ses chemins se marchent, de plus en plus longs. */
	@GameTest
	public void houseByHeartIsReady(GameTestHelper helper) {
		BlockPos o = CityBlocks.get().spots.get("carreaux").at();
		for (int x = 0; x < 2 * ByHeart.SIDE; x++) {
			for (int z = -2; z < 2 * ByHeart.SIDE + 2; z++) {
				helper.assertTrue(!solid(o.offset(x, 0, z)) && !solid(o.offset(x, 1, z)) || z == -1 || z < 0 && x > 9, "Quelque chose gêne en " + x + ", " + z);
				helper.assertTrue(solid(o.offset(x, -1, z)), "Il n'y a pas de sol en " + x + ", " + z);
			}
		}
		helper.assertTrue(!solid(o.offset(6, 0, -1)) && !solid(o.offset(7, 0, -1)), "Le seuil est bouché");
		helper.assertTrue(solid(CityBlocks.get().spots.get("borne_blanche").at()), "Il manque la borne");
		helper.assertTrue(!at(CityBlocks.get().spots.get("clou").at()).isAir(), "Il manque le clou");
		helper.assertTrue(ByHeart.pieces() > 20, "La maison est vide");
		net.minecraft.util.RandomSource r = net.minecraft.util.RandomSource.create(5);
		int[] total = new int[ByHeart.ROUNDS];
		for (int n = 0; n < 200; n++) {
			int from = ByHeart.SIDE / 2;
			for (int i = 0; i < ByHeart.ROUNDS; i++) {
				List<int[]> way = ByHeart.route(i, from, r);
				Set<Integer> seen = new HashSet<>();
				for (int k = 0; k < way.size(); k++) {
					int[] t = way.get(k);
					helper.assertTrue(seen.add(t[0] * 100 + t[1]) && t[0] >= 0 && t[0] < ByHeart.SIDE && t[1] >= 0 && t[1] < ByHeart.SIDE, "Le chemin se croise ou sort");
					helper.assertTrue(k == 0 || Math.abs(t[0] - way.get(k - 1)[0]) + Math.abs(t[1] - way.get(k - 1)[1]) == 1, "Le chemin saute un carreau");
				}
				helper.assertTrue(way.getFirst()[0] == from, "Il ne part pas de là où il s'est arrêté");
				from = way.getLast()[0];
				total[i] += way.size();
			}
			helper.assertTrue(from == ByHeart.SIDE / 2, "Le dernier chemin ne finit pas devant le clou");
		}
		helper.assertTrue(total[0] < total[1] && total[1] < total[2], "Les chemins ne s'allongent pas");
		helper.succeed();
	}

	/** Les camps des Héritiers sont loin de la ville ou à l'écart de chaque ruine, et jamais l'un près de l'autre. */
	@GameTest
	public void campsStandApart(GameTestHelper helper) {
		for (Camp c : Camp.values()) {
			for (Ruin r : Ruin.values()) {
				helper.assertTrue(Math.hypot(c.x() - r.x(), c.z() - r.z()) > 300, c + " est trop près de " + r);
			}
			for (Camp o : Camp.values()) {
				helper.assertTrue(c == o || Math.hypot(c.x() - o.x(), c.z() - o.z()) > 300, c + " est trop près de " + o);
			}
			helper.assertTrue(Math.hypot(c.x(), c.z()) > 950 && c.x() % 16 == 0 && c.z() % 16 == 0, c + " est mal placé");
		}
		helper.succeed();
	}

	/** Loin de la ville, la secte s'installe sans fin : des places sûres, jamais près de la ville, les mêmes pour la même graine, et qui survivent à la sauvegarde. */
	@GameTest(maxTicks = 400)
	public void outpostsNeverEnd(GameTestHelper helper) {
		var level = helper.getLevel();
		var access = level.registryAccess();
		var generator = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(access.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)),
			access.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD));
		var id = com.tsukanix.arcanum.Arcanum.id("sect_outpost");
		var structure = access.lookupOrThrow(Registries.STRUCTURE).getOrThrow(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE, id));
		var spread = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) access.lookupOrThrow(Registries.STRUCTURE_SET)
			.getOrThrow(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE_SET, id)).value().placement();
		long seed = 7;
		var state = RandomState.createForGenerator(access.lookupOrThrow(Registries.NOISE), seed, generator, level);
		int asked = 0;
		int built = 0;
		java.util.Set<String> drawings = new java.util.HashSet<>();
		for (int gx = -12; gx < 12; gx++) {
			for (int gz = -12; gz < 12; gz++) {
				var chunk = spread.getPotentialStructureChunk(seed, gx * spread.spacing(), gz * spread.spacing());
				var start = structure.value().generate(structure, level.dimension(), access, generator, generator.getBiomeSource(), state.createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.EMPTY_UNCACHED), state, level.getStructureTemplateManager(), seed, chunk, level,
					structure.value().biomes()::contains);
				asked++;
				if (start == null || start.getPieces().isEmpty()) {
					continue;
				}
				built++;
				Outpost.Found found = ((Outpost.Piece) start.getPieces().getFirst()).found;
				drawings.add(found.drawing() + " " + found.turn());
				helper.assertTrue(Math.hypot(found.x(), found.z()) > 2600, "Trop près de la ville : " + found);
				var tag = start.getPieces().getFirst().createTag(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(level));
				helper.assertTrue(new Outpost.Piece(tag).found.equals(found), "La sauvegarde a changé " + found);
				helper.assertTrue(found.count("ramasseur_") == 3 && found.spot("coffre").getY() > found.ground(), "Dessin incomplet : " + found);
			}
		}
		com.tsukanix.arcanum.Arcanum.LOGGER.info("Avant-postes : {} places bonnes sur {}, dessins {}", built, asked, drawings);
		helper.assertTrue(built > 20 && drawings.size() > 6, "Trop peu d'avant-postes : " + built + " sur " + asked);
		helper.succeed();
	}

	/** Dans un monde neuf, chaque lieu a sa place au hasard : la même pour la même graine, à l'écart des autres, et presque toujours dans son biome. */
	@GameTest(maxTicks = 400)
	public void placesAreDrawn(GameTestHelper helper) {
		var access = helper.getLevel().registryAccess();
		var settings = access.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
		var generator = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(access.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)), settings);
		int liked = 0;
		int all = 0;
		java.util.Map<String, Places.Place> before = java.util.Map.of();
		for (long seed = 1; seed <= 6; seed++) {
			var land = Places.land(generator, RandomState.createForGenerator(access.lookupOrThrow(Registries.NOISE), seed, generator, helper.getLevel()), helper.getLevel());
			long start = System.nanoTime();
			var places = Places.draw(seed, land);
			long ms = (System.nanoTime() - start) / 1_000_000;
			helper.assertTrue(places.size() == Ruin.values().length + Camp.values().length && !places.equals(before), "Mêmes places pour deux graines");
			before = places;
			List<String> lost = new ArrayList<>();
			for (var e : places.entrySet()) {
				var p = e.getValue();
				helper.assertTrue((p.x() & 15) == 0 && (p.z() & 15) == 0 && Math.hypot(p.x(), p.z()) > Places.NEAREST - 16, e.getKey() + " est mal placé");
				for (var o : places.entrySet()) {
					helper.assertTrue(o == e || o.getKey().equals(e.getKey()) || Math.hypot(p.x() - o.getValue().x(), p.z() - o.getValue().z()) >= Places.GAP, e.getKey() + " est trop près de " + o.getKey());
				}
				all++;
				if (land.likes(e.getKey(), p.x(), p.z())) {
					liked++;
				} else {
					lost.add(e.getKey());
				}
			}
			com.tsukanix.arcanum.Arcanum.LOGGER.info("Places, graine {} : {} ms, hors de leur biome : {}, {}", seed, ms, lost, places);
			if (seed == 1) {
				helper.assertTrue(places.equals(Places.draw(seed, land)), "La même graine doit donner les mêmes places");
			}
		}
		helper.assertTrue(liked > all * 0.7, "Trop de lieux hors de leur biome : " + (all - liked) + " sur " + all);
		helper.succeed();
	}

	/** La Forge trouve assez souvent un sol dans le Nether. */
	@GameTest(maxTicks = 400)
	public void forgeStandsInTheNether(GameTestHelper helper) {
		var level = helper.getLevel();
		var access = level.registryAccess();
		var settings = access.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.NETHER);
		var source = MultiNoiseBiomeSource.createFromPreset(access.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER));
		var generator = new NoiseBasedChunkGenerator(source, settings);
		var forge = access.lookupOrThrow(Registries.STRUCTURE).getValue(com.tsukanix.arcanum.Arcanum.id("raid_forge_nether"));
		var state = RandomState.createForGenerator(access.lookupOrThrow(Registries.NOISE), 1, generator, LevelHeightAccessor.create(0, 128));
		int found = 0;
		for (int i = 0; i < 100; i++) {
			var at = forge.findValidGenerationPoint(new Structure.GenerationContext(access, generator, source, state.createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.EMPTY_UNCACHED), state, level.getServer().getStructureTemplateManager(), 1,
				new net.minecraft.world.level.ChunkPos(i % 10 * 18, i / 10 * 18), LevelHeightAccessor.create(0, 128), b -> forge.biomes().contains(b)));
			if (at.isPresent()) {
				found++;
				int y = at.get().position().getY();
				helper.assertTrue(y > 32 && y < 116, "La Forge est à la hauteur " + y);
			}
		}
		com.tsukanix.arcanum.Arcanum.LOGGER.info("Forge du Nether : {} places sur 100", found);
		helper.assertTrue(found >= 5, "Presque aucune place pour la Forge : " + found);
		helper.succeed();
	}

	/** Dans la map de test, la ville, les ruines et les camps sont serrés, mais aucun tronçon n'appartient à deux lieux, et tout est à moins de 520 blocs. */
	@GameTest(environment = "arcanum:test_map")
	public void testMapStandsApart(GameTestHelper helper) {
		Hautaccord.compact(true);
		try {
			java.util.Map<Long, String> owner = new java.util.HashMap<>();
			claim(helper, owner, "ville", 0, 0, Hautaccord.RADIUS);
			claim(helper, owner, "place", TestMap.X, TestMap.Z, TestMap.RADIUS);
			for (Ruin r : Ruin.values()) {
				claim(helper, owner, r.id(), r.x(), r.z(), r.radius());
				helper.assertTrue(r.ahead().dot(new Vec3(-r.x(), 0, -r.z())) != 0, "Sens perdu pour " + r);
			}
			for (Camp c : Camp.values()) {
				claim(helper, owner, c.id(), c.x(), c.z(), c.radius());
				helper.assertTrue(Math.hypot(c.x() - TestMap.X, c.z() - TestMap.Z) > c.radius() + 60, c + " : ses gardes voient la place");
			}
			for (String raid : Raids.ids()) {
				BlockPos at = com.tsukanix.arcanum.world.RaidSite.nearest(helper.getLevel(), raid, BlockPos.ZERO);
				helper.assertTrue(at != null, "Pas de lieu pour le raid " + raid);
				claim(helper, owner, raid, at.getX(), at.getZ(), com.tsukanix.arcanum.world.RaidSites.of(raid).radius());
				helper.assertTrue(Math.hypot(at.getX() - TestMap.X, at.getZ() - TestMap.Z) < 120, raid + " est trop loin de la place");
			}
		} finally {
			Hautaccord.compact(false);
		}
		helper.assertTrue(Ruin.LAMES.x() == 496 && Ruin.LAMES.z() == 432 && Camp.EST.x() == 976, "Un monde d'avant le tirage garde ses places");
		helper.succeed();
	}

	private static void claim(GameTestHelper helper, java.util.Map<Long, String> owner, String name, int x, int z, int radius) {
		helper.assertTrue(name.equals("place") || Raids.ids().contains(name) || (x & 15) == 0 && (z & 15) == 0, name + " : centre pas au coin d'un tronçon"); // sinon le décor et ses lieux nommés se décalent
		helper.assertTrue(Math.hypot(x - TestMap.X, z - TestMap.Z) < 520, name + " est trop loin de la place");
		for (int cx = x - radius >> 4; cx <= x + radius >> 4; cx++) {
			for (int cz = z - radius >> 4; cz <= z + radius >> 4; cz++) {
				double dx = Math.clamp(0, cx * 16 - x, cx * 16 + 15 - x);
				double dz = Math.clamp(0, cz * 16 - z, cz * 16 + 15 - z);
				if (dx * dx + dz * dz <= radius * radius) {
					String other = owner.put(net.minecraft.world.level.ChunkPos.pack(cx, cz), name);
					helper.assertTrue(other == null || other.equals(name), name + " touche " + other);
				}
			}
		}
	}

	/** Chaque ruine a son propre Garde-sort, au bon endroit, et plus de coffre qu'on croirait vide. */
	@GameTest
	public void everyRuinHasItsKeeper(GameTestHelper helper) {
		for (Ruin r : Ruin.values()) {
			var state = at(r.blocks(), r.blocks().spots.get("coffre").at());
			helper.assertTrue(state.is(com.tsukanix.arcanum.ruin.SpellKeeper.BLOCK) && state.getValue(com.tsukanix.arcanum.ruin.SpellKeeper.RUIN) == r, r + " : au lieu du Garde-sort, " + state);
		}
		helper.succeed();
	}

	/** Chaque camp, tourné comme dans le monde : on marche de l'entrée au coffre et au sommet, et chaque garde a sa place. */
	@GameTest(maxTicks = 400)
	public void campsCanBeClimbed(GameTestHelper helper) {
		for (Camp c : Camp.values()) {
			CityBlocks city = c.blocks();
			BlockPos start = city.spots.get("entree").at();
			Set<BlockPos> seen = new HashSet<>(Set.of(start));
			Deque<BlockPos> todo = new ArrayDeque<>(seen);
			while (!todo.isEmpty()) {
				BlockPos p = todo.poll();
				for (Direction d : Direction.Plane.HORIZONTAL) {
					for (int dy = 1; dy >= -3; dy--) {
						BlockPos q = p.relative(d).above(dy);
						if (Math.hypot(q.getX(), q.getZ()) < c.radius() - 2 && free(city, q) && free(city, q.above()) && (dy < 1 || free(city, p.above(2))) && !free(city, q.below())) {
							if (seen.add(q)) {
								todo.add(q);
							}
							break;
						}
					}
				}
			}
			BlockPos highest = seen.stream().max(java.util.Comparator.comparingInt(BlockPos::getY)).orElseThrow();
			helper.assertTrue(seen.contains(city.spots.get("sommet").at()), c + " : on n'atteint pas le sommet, on s'arrête en " + highest + ", but " + city.spots.get("sommet").at());
			BlockPos chest = city.spots.get("coffre").at();
			helper.assertTrue(at(city, chest).is(net.minecraft.world.level.block.Blocks.CHEST) && Direction.Plane.HORIZONTAL.stream().anyMatch(d -> seen.contains(chest.relative(d))), c + " : coffre absent ou hors d'atteinte");
			for (String rank : new String[] {"ramasseur_", "recitant_", "porte_cage_"}) {
				helper.assertTrue(c.count(rank) > 0, c + " n'a pas de " + rank);
				for (int i = 0; i < c.count(rank); i++) {
					BlockPos post = city.spots.get(rank + i).at();
					helper.assertTrue(free(city, post) && free(city, post.above()) && !free(city, post.below()), c + " : " + rank + i + " n'a pas sa place en " + post + " : " + at(city, post.below()) + " / " + at(city, post));
				}
			}
			helper.assertTrue(city.states.length < 127, c + " a trop d'états : " + city.states.length);
		}
		helper.succeed();
	}
}
