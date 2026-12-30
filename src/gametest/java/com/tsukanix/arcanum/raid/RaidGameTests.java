package com.tsukanix.arcanum.raid;

import com.tsukanix.arcanum.Guests;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import com.tsukanix.arcanum.arena.ArenaGameTests;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.arena.PvpOptions;
import com.tsukanix.arcanum.raid.boss.ChampionBrain;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Le mode Raid : étapes, boss, joueurs à terre, défaite, course, et un raid pendant une partie PVP. */
public final class RaidGameTests {
	private static final int BEGIN = Raid.PAUSE_TICKS + 25;

	private static List<ServerPlayer> players(GameTestHelper helper, int n) {
		return IntStream.range(0, n).mapToObj(i -> Guests.survival(Guests.leaving(helper, ArenaGameTests.player(helper)))).toList();
	}

	private static void start(GameTestHelper helper, List<ServerPlayer> all, RaidOptions.Variant variant, RaidOptions.Difficulty difficulty) {
		Raids.stop(helper.getLevel().getServer()); // un essai raté ne doit pas gêner les suivants
		String error = Raids.start(helper.getLevel().getServer(), new RaidOptions("colosseum", variant, difficulty), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
	}

	private static void end(MinecraftServer server, List<ServerPlayer> all) {
		Raids.stop(server);
		all.forEach(server.getPlayerList()::remove);
	}

	private static void kill(ServerPlayer p) {
		ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(p, p.level().damageSources().generic(), 1000F);
	}

	private static void hit(RaidCreature c, ServerPlayer by, float damage) {
		c.hurtServer(by.level(), by.level().damageSources().playerAttack(by), damage);
	}

	private static void to(ServerPlayer p, Vec3 at) {
		p.teleportTo(p.level(), at.x, at.y, at.z, Set.of(), 0F, 0F, true);
	}

	/** Entré en créatif, il y reste, les créatures le visent et l'étape ne se perd pas ; entré en survie, il passe en aventure. Chacun retrouve son mode. */
	@GameTest(maxTicks = 6000, environment = "arcanum:raid_18")
	public void creativeStays(GameTestHelper helper) {
		List<ServerPlayer> all = players(helper, 2);
		ServerPlayer maker = all.getFirst();
		ServerPlayer other = all.get(1);
		maker.setGameMode(GameType.CREATIVE);
		start(helper, all, RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(maker) != null))
			.thenExecute(() -> {
				helper.assertTrue(maker.gameMode.getGameModeForPlayer() == GameType.CREATIVE, "Il reste en créatif");
				helper.assertTrue(other.gameMode.getGameModeForPlayer() == GameType.ADVENTURE, "L'autre passe en aventure");
				Raids.leave(other); // seul en créatif : l'équipe compte quand même quelqu'un debout
				helper.assertTrue(other.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "L'autre retrouve la survie");
			})
			.thenWaitUntil(() -> helper.assertTrue(Raids.of(maker).fighting(), "Le combat commence"))
			.thenExecuteAfter(20, () -> {
				Raid r = Raids.of(maker);
				helper.assertTrue(r.fighting() && r.standing().contains(maker), "Les créatures le visent, l'essai n'est pas perdu");
				Raids.leave(maker);
				helper.assertTrue(maker.gameMode.getGameModeForPlayer() == GameType.CREATIVE, "Rentré chez lui en créatif");
				end(helper.getLevel().getServer(), all);
			})
			.thenSucceed();
	}

	/** Un cratère s'ouvre sous une créature, puis le décor se répare : elle ne reste pas enfermée dessous. */
	@GameTest(maxTicks = 6000, environment = "arcanum:raid_19")
	public void craterFreesCreatures(GameTestHelper helper) {
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer p = all.getFirst();
		start(helper, all, RaidOptions.Variant.BOSS, RaidOptions.Difficulty.NORMAL);
		RaidCreature[] c = new RaidCreature[1];
		Vec3[] at = new Vec3[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(p) != null))
			.thenExecuteAfter(BEGIN, () -> {
				Raid r = Raids.of(p);
				at[0] = Vec3.atBottomCenterOf(r.map().plan.stage()).add(12, 0, 0);
				c[0] = r.spawn("statue", at[0], 100, false, 1, (b, raid) -> new RaidBrain(b, raid) {
					@Override
					protected void idle() {
					}
				});
			})
			.thenExecuteAfter(20, () -> {
				at[0] = c[0].position();
				BlockPos feet = BlockPos.containing(at[0]);
				BlockPos.betweenClosed(feet.offset(-2, -4, -2), feet.offset(2, -1, 2)).forEach(b -> Raids.of(p).level().setBlockAndUpdate(b, Blocks.AIR.defaultBlockState()));
			})
			.thenExecuteAfter(40, () -> helper.assertTrue(c[0].getY() < at[0].y - 2, "Elle est au fond du cratère : " + c[0].position()))
			.thenWaitUntil(() -> helper.assertFalse(Raids.of(p).level().getBlockState(BlockPos.containing(at[0]).below(2)).isAir(), "Le sol se répare"))
			.thenExecuteAfter(20, () -> {
				helper.assertTrue(c[0].isAlive() && c[0].getY() > at[0].y - 0.5, "Elle est de nouveau sur le sol : " + c[0].position() + " au lieu de " + at[0]);
				helper.assertTrue(c[0].level().noCollision(c[0]), "Et rien ne l'enferme");
				end(helper.getLevel().getServer(), all);
			})
			.thenSucceed();
	}

	/** Du premier sbire à la victoire : toutes les étapes, les quatre phases, les plafonds, et chacun rentre avec ses affaires. */
	@GameTest(maxTicks = 12000, environment = "arcanum:raid_1")
	public void champion(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 2);
		ServerPlayer a = all.getFirst();
		a.getInventory().setItem(4, new ItemStack(Items.DIAMOND, 7));
		Vec3 home = a.position();
		Set<Integer> phases = new HashSet<>();
		Set<String> music = new java.util.TreeSet<>();
		Raid[] raid = new Raid[1];
		start(helper, all, RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> {
				raid[0] = Raids.of(a);
				helper.assertTrue(raid[0].players().size() == 2 && a.getInventory().getItem(4).getCount() == 7, "Il garde son propre équipement");
				helper.assertFalse(a.canHarmPlayer(all.get(1)), "Aucun dégât entre joueurs");
			})
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				if (r.score().heardBy(a) != null) {
					music.add(r.score().heardBy(a).value().location().getPath());
				}
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying()) {
						continue;
					}
					if (!(c.brain() instanceof ChampionBrain brain)) {
						hit(c, a, 40);
						continue;
					}
					phases.add(brain.phase());
					float before = c.left();
					hit(c, a, 5000);
					helper.assertTrue(before - c.left() <= 0.0401F, "Un coup prend 4 % au plus : " + (before - c.left()));
					if (before == 1) {
						hit(c, all.get(1), 5000);
						helper.assertTrue(c.left() < 0.93F, "Deux coups au même instant comptent tous les deux : " + c.left());
					}
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + ", phases " + phases + ", créatures " + r.alive() + ", résultat " + r.result() + r.creatures().stream().map(c -> c.position() + " " + c.getHealth() + " " + c.deathTime + " " + c.tickCount).toList());
				}
			})
			.thenExecute(() -> helper.assertTrue(phases.size() == 4, "Les quatre phases sont passées : " + phases))
			.thenExecute(() -> helper.assertTrue(music.contains("music.raid.colosseum.stages") && music.contains("music.raid.colosseum.end") && music.size() >= 5,
				"La musique suit le combat : " + music))
			.thenExecuteAfter(Raid.HOME_TICKS + 5, () -> {
				helper.assertTrue(Raids.of(a) == null && !Raids.busy(), "Le raid est fini");
				helper.assertTrue(a.level() == helper.getLevel() && a.position().distanceTo(home) < 1, "Rentré chez lui");
				helper.assertTrue(a.getInventory().getItem(4).getCount() == 7, "Avec ses affaires");
				for (ServerPlayer p : all) {
					helper.assertTrue(p.getInventory().countItem(com.tsukanix.arcanum.progress.Relics.OATH_SHARD) == 2
						&& p.getInventory().countItem(com.tsukanix.arcanum.progress.Relics.RIBBON) == 1
						&& p.getInventory().hasAnyMatching(s -> s.getItem() instanceof com.tsukanix.arcanum.item.SpellStaffItem staff && staff.spell().id().getPath().equals("cosmic_goal")),
						"Éclats, relique et ultime");
				}
				com.tsukanix.arcanum.progress.Adventure.set(server, true);
				float mana = com.tsukanix.arcanum.progress.Adventure.maxMana(a);
				com.tsukanix.arcanum.progress.Adventure.set(server, false);
				helper.assertTrue(mana == 60, "Un raid ne donne plus de mana, elle vient des arbres : " + mana);
				helper.assertTrue(raid[0].level().getEntities(RaidCreature.TYPE, c -> true).isEmpty(), "Plus aucune créature");
				end(server, all);
			})
			.thenSucceed();
	}

	/** La Citadelle : porte, cour, deux trébuchets, la tour et ses roues, le dos d'Odon, puis les débris. */
	@GameTest(maxTicks = 12000, environment = "arcanum:raid_7")
	public void siege(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<Integer> phases = new HashSet<>();
		Raid[] raid = new Raid[1];
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("citadel", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> raid[0] = Raids.of(a))
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				a.setHealth(a.getMaxHealth());
				if (r.fighting() && r.stage() instanceof PointStage point) {
					to(a, point.at());
				}
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying()) {
						continue;
					}
					if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.SiegeBrain brain) {
						phases.add(brain.phase());
						to(a, c.position().subtract(Vec3.directionFromRotation(0, c.yBodyRot).scale(3))); // derrière lui
					}
					hit(c, a, 5000);
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + " " + r.stage().progress() + ", phases " + phases + ", créatures " + r.alive() + ", résultat " + r.result()
						+ r.creatures().stream().map(c -> c.position() + " " + c.getHealth() + "/" + c.getMaxHealth()).toList());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(phases.size() == 3, "Les trois phases sont passées : " + phases);
				helper.assertTrue(com.tsukanix.arcanum.progress.Feats.has(a, "raid_citadel"), "Le succès du gardien");
				end(server, all);
			})
			.thenSucceed();
	}

	/** La Forge : soufflets, wagonnet, enclume, puis Ildric : un bassin refroidit son armure, la lave monte et repart, il jette son armure. */
	@GameTest(maxTicks = 14000, environment = "arcanum:raid_8")
	public void magma(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<Integer> phases = new HashSet<>();
		Set<Integer> forms = new HashSet<>();
		boolean[] lava = new boolean[2];
		Raid[] raid = new Raid[1];
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("forge", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> raid[0] = Raids.of(a))
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				a.setHealth(a.getMaxHealth());
				if (r.fighting() && r.stage() instanceof PointsStage points && points.next() != null) {
					to(a, points.next());
				} else if (r.fighting() && r.stage() instanceof EscortStage escort) {
					to(a, escort.at().add(1.5, 0.2, 0));
				}
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying()) {
						continue;
					}
					if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.MagmaBrain brain) {
						phases.add(brain.phase());
						forms.add(c.form());
						to(a, c.position().add(3, 0.2, 0));
						if (!forms.contains(2)) { // attiré dans un bassin, sans un seul coup
							Vec3 basin = Vec3.atBottomCenterOf(com.tsukanix.arcanum.arena.ForgePlan.BASINS.getFirst());
							c.snapTo(basin.x, basin.y, basin.z);
							continue;
						}
						net.minecraft.core.BlockPos near = r.map().plan.stage().offset(5, 0, 5);
						boolean now = r.level().getBlockState(near).is(net.minecraft.world.level.block.Blocks.LAVA);
						lava[0] |= now;
						lava[1] |= lava[0] && !now;
						if (brain.phase() == 1 && !lava[1]) {
							continue; // on attend une montée complète de la lave
						}
					}
					hit(c, a, 5000);
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + " " + r.stage().progress() + ", phases " + phases + ", formes " + forms + ", lave " + lava[0] + lava[1] + ", créatures " + r.alive()
						+ ", résultat " + r.result() + r.creatures().stream().map(c -> c.model() + " " + c.position() + " " + c.getHealth()).toList());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(phases.size() == 3 && forms.contains(1) && forms.contains(2) && forms.contains(3), "Phases " + phases + ", formes " + forms);
				helper.assertTrue(com.tsukanix.arcanum.progress.Feats.has(a, "raid_forge"), "Le succès du gardien");
				end(server, all);
			})
			.thenSucceed();
	}

	/** La Forêt : les trois sources, le jeune arbre, l'énigme des lanternes, puis les racines et les trois formes. */
	@GameTest(maxTicks = 12000, environment = "arcanum:raid_9")
	public void root(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<Integer> phases = new HashSet<>();
		Set<Integer> forms = new HashSet<>();
		Raid[] raid = new Raid[1];
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("world_trees", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> raid[0] = Raids.of(a))
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				a.setHealth(a.getMaxHealth());
				if (r.fighting() && r.stage() instanceof PointsStage points && points.next() != null) {
					to(a, points.next());
				} else if (r.fighting() && r.stage() instanceof SequenceStage lanterns) {
					Vec3 next = lanterns.next();
					to(a, next != null ? next : Vec3.atBottomCenterOf(r.map().plan.stage()));
				}
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying()) {
						continue;
					}
					if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.RootBrain brain) {
						phases.add(brain.phase());
						forms.add(c.form());
						to(a, c.position().add(5, 0.2, 0));
						if (c.form() == 1) {
							float before = c.left();
							hit(c, a, 5);
							helper.assertTrue(before - c.left() < 0.001F, "Fermée, elle ne sent presque rien : " + (before - c.left()));
							continue;
						}
					}
					hit(c, a, 5000);
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + " " + r.stage().progress() + ", phases " + phases + ", formes " + forms + ", créatures " + r.alive()
						+ ", résultat " + r.result() + r.creatures().stream().map(c -> c.model() + " " + c.position() + " " + c.getHealth()).toList());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(phases.size() == 3 && forms.size() == 3, "Phases " + phases + ", formes " + forms);
				helper.assertTrue(com.tsukanix.arcanum.progress.Feats.has(a, "raid_world_trees"), "Le succès du gardien");
				end(server, all);
			})
			.thenSucceed();
	}

	/** La Cathédrale : les vannes vident la nef, les cloches, puis l'eau qui monte jusqu'en haut et les vitraux qui la font redescendre. */
	@GameTest(maxTicks = 14000, environment = "arcanum:raid_10")
	public void cantor(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<Integer> phases = new HashSet<>();
		boolean[] water = new boolean[3];
		Raid[] raid = new Raid[1];
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("cathedral", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> raid[0] = Raids.of(a))
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				a.setHealth(a.getMaxHealth());
				var stage = r.map().plan.stage();
				if (r.fighting() && r.stage() instanceof PointsStage points && points.next() != null) {
					water[0] |= r.level().getBlockState(stage).is(net.minecraft.world.level.block.Blocks.WATER);
					if (water[0]) {
						to(a, points.next());
					}
				} else if (r.fighting() && r.stage() instanceof SequenceStage bells) {
					Vec3 next = bells.next();
					to(a, next != null ? next : Vec3.atBottomCenterOf(stage));
				}
				boolean deep = r.level().getBlockState(stage.above(8)).is(net.minecraft.world.level.block.Blocks.WATER);
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying()) {
						continue;
					}
					if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.CantorBrain brain) {
						phases.add(brain.phase());
						to(a, c.position().add(3, 0.2, 0));
						water[1] |= deep;
						water[2] |= water[1] && brain.phase() == 2 && !deep;
						if (brain.phase() == 2 && !water[2]) {
							continue; // tout noyé d'abord, puis redescendu grâce aux vitraux
						}
					} else if (c.model().equals("stained_glass") && !water[1]) {
						continue;
					}
					hit(c, a, 5000);
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + " " + r.stage().progress() + ", phases " + phases + ", eau " + water[0] + water[1] + water[2] + ", créatures " + r.alive()
						+ ", résultat " + r.result() + r.creatures().stream().map(c -> c.model() + " " + c.position() + " " + c.getHealth()).toList());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(phases.size() == 3, "Phases " + phases);
				helper.assertTrue(com.tsukanix.arcanum.progress.Feats.has(a, "raid_cathedral"), "Le succès du gardien");
				end(server, all);
			})
			.thenSucceed();
	}

	/** Les Îles célestes : un courant d'air porte, les îles tombent, on monte sur le dos, les chaînes, puis tout est remis à neuf. */
	@GameTest(maxTicks = 14000, environment = "arcanum:raid_11")
	public void leviathan(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<Integer> phases = new HashSet<>();
		boolean[] seen = new boolean[8];
		Raid[] raid = new Raid[1];
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("sky_isles", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> raid[0] = Raids.of(a))
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				var map = r.map();
				var wind = map.plan.winds().getFirst();
				seen[4] |= seen[5] && a.getHealth() > 12; // le tourbillon lui a rendu la moitié de sa vie
				a.setHealth(a.getMaxHealth());
				if (!seen[0]) { // le vent emporte celui qui marche dessus
					to(a, Vec3.atBottomCenterOf(wind.from()));
					a.setOnGround(true);
					seen[0] = map.winds.carries(a);
					helper.assertTrue(seen[0], "Le courant d'air doit porter le joueur");
				}
				if (r.fighting() && r.stage() instanceof PointsStage points && points.next() != null) {
					to(a, points.next());
				}
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying()) {
						continue;
					}
					if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.LeviathanBrain brain) {
						phases.add(brain.phase());
						seen[6] |= r.triesLeft() < RaidOptions.Difficulty.NORMAL.tries;
						seen[7] |= seen[6] && brain.phase() == 0; // l'essai suivant doit reprendre sur son dos
						if ("board".equals(brain.current()) && !seen[4]) {
							seen[5] = true;
							a.setHealth(6);
						}
						if (brain.phase() < 2) {
							to(a, Vec3.atBottomCenterOf(map.plan.stage()));
						}
						if (brain.phase() == 1) {
							seen[1] |= map.falls.gone(3) && r.level().getBlockState(com.tsukanix.arcanum.arena.SkyIslesPlan.ISLES.get(3).at().below()).isAir();
							if (!seen[1]) {
								continue; // la première île d'abord
							}
						}
						if (brain.phase() == 2) {
							seen[2] |= a.getY() > com.tsukanix.arcanum.arena.SkyIslesPlan.BACK_Y - 1
								&& !r.level().getBlockState(com.tsukanix.arcanum.arena.SkyIslesPlan.TAIL.below()).isAir()
								&& r.level().getBlockState(map.plan.stage().below()).isAir();
							seen[3] |= !brain.chains().isEmpty() && c.left() < 0.25F;
							if (seen[2] && seen[4] && !seen[6]) { // un essai perdu sur son dos
								kill(a);
								seen[6] = r.triesLeft() < RaidOptions.Difficulty.NORMAL.tries;
								continue;
							}
						}
					}
					hit(c, a, 5000);
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + " " + r.stage().progress() + ", phases " + phases + ", vu " + java.util.Arrays.toString(seen) + ", créatures " + r.alive()
						+ ", résultat " + r.result() + " " + a.position() + r.creatures().stream().map(c -> c.model() + " " + c.position() + " " + c.getHealth()).toList());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(phases.size() == 3 && seen[1] && seen[2] && seen[3] && seen[4] && seen[6] && !seen[7], "Phases " + phases + " " + java.util.Arrays.toString(seen));
				helper.assertTrue(com.tsukanix.arcanum.progress.Feats.has(a, "raid_sky_isles"), "Le succès du gardien");
				end(server, all);
			})
			.thenSucceed();
	}

	/** La Nécropole : les feux, un tombeau choisi, le fossoyeur, puis le roi : ses morts se relèvent, il souffle les braseros, trois chutes dans la fosse. */
	@GameTest(maxTicks = 16000, environment = "arcanum:raid_12")
	public void king(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<Integer> phases = new HashSet<>();
		boolean[] seen = new boolean[4];
		Raid[] raid = new Raid[1];
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("necropolis", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> raid[0] = Raids.of(a))
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				a.setHealth(a.getMaxHealth());
				Vec3 middle = Vec3.atBottomCenterOf(r.map().plan.stage());
				if (r.fighting() && r.stage() instanceof PointsStage points && points.next() != null) {
					to(a, points.next());
				}
				String pits = "";
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying() || c.model().equals("brazier")) {
						continue;
					}
					if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.KingBrain brain) {
						if (phases.isEmpty()) { // enfermé sous la dalle de la fosse : il doit en ressortir
							if (!seen[3]) {
								seen[3] = true;
								c.snapTo(middle.x, middle.y - 4, middle.z, 0, 0);
							}
							if (c.getY() < middle.y - 1) {
								continue;
							}
						}
						phases.add(brain.phase());
						pits = brain.pits() + " fosses, " + brain.burning() + " braseros";
						Vec3 away = c.position().subtract(middle).multiply(1, 0, 1);
						to(a, brain.phase() == 2 && away.length() > 1 ? c.position().add(away.normalize().scale(2)) : c.position().add(2, 0, 0));
						if (brain.phase() == 0) { // un mort loin des flammes doit se relever
							seen[0] |= r.creatures().stream().anyMatch(o -> o.model().equals("frozen_dead"));
							if (!seen[0]) {
								continue;
							}
						}
						seen[1] |= brain.phase() == 1 && brain.burning() < 6;
						seen[2] |= brain.pits() == 3;
					}
					hit(c, a, 5000);
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + " " + r.stage().progress() + ", phases " + phases + ", vu " + java.util.Arrays.toString(seen) + ", " + pits + ", créatures " + r.alive()
						+ ", résultat " + r.result() + r.creatures().stream().filter(c -> !c.model().equals("brazier")).map(c -> c.model() + " " + c.position() + " " + c.getHealth()).toList());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(phases.size() == 3 && seen[0] && seen[1] && seen[2], "Phases " + phases + " " + java.util.Arrays.toString(seen));
				helper.assertTrue(com.tsukanix.arcanum.progress.Feats.has(a, "raid_necropolis"), "Le succès du gardien");
				end(server, all);
			})
			.thenSucceed();
	}

	/** Le Temple : les dalles, les miroirs, la bête, puis le Gardien : un pilier tombe, trois regards lui reviennent. */
	@GameTest(maxTicks = 20000, environment = "arcanum:raid_13")
	public void warden(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<Integer> phases = new HashSet<>();
		boolean[] seen = new boolean[3];
		Raid[] raid = new Raid[1];
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("sand_temple", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> raid[0] = Raids.of(a))
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				a.setHealth(a.getMaxHealth());
				Vec3 middle = Vec3.atBottomCenterOf(r.map().plan.stage());
				String more = "";
				if (r.fighting() && r.stage() instanceof PointsStage points && points.next() != null) {
					to(a, points.next());
				}
				if (r.fighting() && r.stage() instanceof com.tsukanix.arcanum.raid.boss.WardenRaid.MirrorStage mirrors) {
					seen[0] = true;
					if (mirrors.wrong() != null) {
						to(a, mirrors.wrong().position().add(2, 0, 0));
						hit(mirrors.wrong(), a, 5);
					}
				}
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying() || c.model().equals("sun_mirror") || c.model().equals("stone_lid") || c.model().equals("trap_idol")) {
						continue;
					}
					if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.WardenBrain brain) {
						phases.add(brain.phase());
						seen[1] |= brain.fallen() > 0;
						seen[2] |= brain.returned() == 3;
						more = brain.fallen() + " piliers tombés, " + brain.returned() + " regards, " + brain.current();
						// Toujours derrière le même pilier : c'est lui qui doit s'user.
						to(a, brain.phase() == 2 ? brain.safe() : middle.add(15, 0, 0));
						if (brain.phase() == 1 && !seen[1]) {
							continue;
						}
					}
					hit(c, a, 5000);
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + " " + r.stage().progress() + ", phases " + phases + ", vu " + java.util.Arrays.toString(seen) + ", " + more + ", créatures " + r.alive()
						+ ", résultat " + r.result());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(phases.size() == 3 && seen[0] && seen[1] && seen[2], "Phases " + phases + " " + java.util.Arrays.toString(seen));
				helper.assertTrue(com.tsukanix.arcanum.progress.Feats.has(a, "raid_sand_temple"), "Le succès du gardien");
				helper.assertTrue(a.getInventory().hasAnyMatching(s -> s.is(com.tsukanix.arcanum.progress.Relics.LID)), "La relique");
				helper.assertTrue(a.getInventory().hasAnyMatching(s -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("stolen_sun")), "Le Soleil volé");
				end(server, all);
			})
			.thenSucceed();
	}

	/** Le Pont : la traversée, les treuils, le geôlier, puis le Titan : une main clouée, trois sceaux là-haut, les deux chaînes ensemble. */
	@GameTest(maxTicks = 20000, environment = "arcanum:raid_14")
	public void titan(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<Integer> phases = new HashSet<>();
		int[] seals = new int[1];
		Raid[] raid = new Raid[1];
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("bridge", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> raid[0] = Raids.of(a))
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				a.setHealth(a.getMaxHealth());
				if (r.fighting() && r.stage() instanceof PointsStage points && points.next() != null) {
					to(a, points.next());
				}
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying() || c.isInvisible()) {
						continue;
					}
					if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.TitanBrain brain) {
						phases.add(brain.phase());
						seals[0] = Math.max(seals[0], brain.broken());
						if (brain.phase() == 1 && brain.broken() < 3) { // le chemin du bras est bien là
							Vec3 stop = Vec3.atBottomCenterOf(com.tsukanix.arcanum.arena.BridgePlan.CLIMB.get(brain.broken() + 1));
							to(a, stop.add(2, 0, 0));
						} else {
							to(a, Vec3.atBottomCenterOf(r.map().plan.stage()));
						}
					}
					hit(c, a, 5000);
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + " " + r.stage().progress() + ", phases " + phases + ", sceaux " + seals[0] + ", créatures " + r.alive() + ", résultat " + r.result()
						+ r.creatures().stream().limit(8).map(c -> c.model() + " " + c.position() + " " + c.getHealth()).toList());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(phases.size() == 4 && seals[0] == 3, "Phases " + phases + ", sceaux " + seals[0]);
				helper.assertTrue(com.tsukanix.arcanum.progress.Feats.has(a, "raid_bridge"), "Le succès du gardien");
				helper.assertTrue(a.getInventory().hasAnyMatching(s -> s.is(com.tsukanix.arcanum.progress.Relics.LINK)), "La relique");
				end(server, all);
			})
			.thenSucceed();
	}

	/** La Bibliothèque : quatre livres, trois énigmes, l'index, puis l'Archiviste, qui copie, emprunte (jamais le seul sort) et relit les ultimes. */
	@GameTest(maxTicks = 20000, environment = "arcanum:raid_15")
	public void archivist(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<Integer> phases = new HashSet<>();
		Set<String> moves = new HashSet<>();
		boolean[] seen = new boolean[3];
		Raid[] raid = new Raid[1];
		var ember = com.tsukanix.arcanum.spell.SpellRegistry.get(com.tsukanix.arcanum.Arcanum.id("ember"));
		var rime = com.tsukanix.arcanum.spell.SpellRegistry.get(com.tsukanix.arcanum.Arcanum.id("rime"));
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("library", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> {
				raid[0] = Raids.of(a);
				Raids.launched(a, ember);
				helper.assertTrue(raid[0].borrow(a, 100) == null, "Jamais le seul sort d'un joueur");
				Raids.launched(a, rime);
			})
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				a.setHealth(a.getMaxHealth());
				if (r.fighting() && r.stage() instanceof PointsStage points && points.next() != null) {
					to(a, points.next());
				}
				if (r.fighting() && r.stage() instanceof com.tsukanix.arcanum.raid.boss.ArchivistRaid.TitlesStage titles && titles.next() != null) {
					to(a, titles.next());
				}
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying()) {
						continue;
					}
					if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.ArchivistBrain brain) {
						phases.add(brain.phase());
						String move = brain.current();
						if (move != null) {
							moves.add(move.startsWith("ultimate") ? "ultimate" : move);
						}
						if (brain.phase() == 0 && !moves.contains("copy")) {
							if (!seen[0]) {
								seen[0] = true;
								Raids.launched(a, ember);
								Raids.launched(a, rime);
							}
							continue; // attendre la copie
						}
						if (brain.phase() == 1 && !seen[2]) {
							if (!seen[1]) {
								seen[1] = r.owes(a) && Raids.borrowed(a, rime) && !Raids.borrowed(a, ember);
							} else {
								to(a, Vec3.atBottomCenterOf(com.tsukanix.arcanum.arena.LibraryPlan.BOOKS.getFirst()));
								seen[2] = !r.owes(a);
							}
							continue;
						}
						if (brain.phase() == 2 && !moves.contains("ultimate")) {
							continue;
						}
					}
					hit(c, a, 5000);
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + " " + r.stage().progress() + ", phases " + phases + ", attaques " + moves + ", emprunt " + seen[1] + seen[2] + ", résultat " + r.result());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(phases.size() == 3, "Phases " + phases);
				helper.assertTrue(com.tsukanix.arcanum.progress.Feats.has(a, "raid_library"), "Le succès du gardien");
				helper.assertTrue(a.getInventory().hasAnyMatching(s -> s.is(com.tsukanix.arcanum.progress.Relics.PAGE)), "La relique");
				end(server, all);
			})
			.thenSucceed();
	}

	/** Le Champ de bataille : trois fronts, deux bannières, deux lieutenants, puis le Général : quatre souvenirs, et rester près de lui sans frapper. */
	@GameTest(maxTicks = 20000, environment = "arcanum:raid_16")
	public void general(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<Integer> phases = new HashSet<>();
		int[] memories = new int[1];
		Raid[] raid = new Raid[1];
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("battlefield", RaidOptions.Variant.FULL, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> raid[0] = Raids.of(a))
			.thenWaitUntil(() -> {
				Raid r = raid[0];
				a.setHealth(a.getMaxHealth());
				if (r.fighting() && r.stage() instanceof PointsStage points && points.next() != null) {
					to(a, points.next());
				}
				for (RaidCreature c : List.copyOf(r.creatures())) {
					if (!r.fighting() || c.isDeadOrDying()) {
						continue;
					}
					if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.GeneralBrain brain) {
						phases.add(brain.phase());
						memories[0] = Math.max(memories[0], brain.memories());
						if (brain.phase() == 3) {
							to(a, c.position().add(3, 0, 0));
							continue; // ne plus le frapper
						}
						to(a, brain.glows().isEmpty() ? c.position().add(4, 0, 0) : brain.glows().getFirst());
					}
					hit(c, a, 5000);
				}
				if (r.result() != Raid.Result.WON) {
					helper.fail("Étape " + r.stageIndex() + " " + r.stage().progress() + ", phases " + phases + ", souvenirs " + memories[0] + ", créatures " + r.alive() + ", résultat " + r.result());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(phases.size() == 4 && memories[0] == 4, "Phases " + phases + ", souvenirs " + memories[0]);
				helper.assertTrue(com.tsukanix.arcanum.progress.Feats.has(a, "raid_battlefield"), "Le succès du gardien");
				helper.assertTrue(a.getInventory().hasAnyMatching(s -> s.is(com.tsukanix.arcanum.progress.Relics.HELM)), "La relique");
				end(server, all);
			})
			.thenSucceed();
	}

	/** Chaque raid a son lieu en survie, et le sceau ouvre le raid sans commande. */
	@GameTest(maxTicks = 3000, environment = "arcanum:raid_6")
	public void seal(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Raids.stop(server);
		var structures = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
		for (String id : Raids.ids()) {
			helper.assertTrue(structures.containsKey(com.tsukanix.arcanum.Arcanum.id("raid_" + id)), "Pas de lieu en survie pour " + id);
			var shape = com.tsukanix.arcanum.world.RaidSites.of(id);
			int seals = 0;
			for (int x = -shape.radius(); x <= shape.radius(); x++) {
				for (int z = -shape.radius(); z <= shape.radius(); z++) {
					for (int h = 0; h <= shape.height(); h++) {
						var s = shape.at(x, h, z);
						seals += s != null && id.equals(com.tsukanix.arcanum.world.RaidSeal.at(s)) ? 1 : 0;
					}
				}
			}
			helper.assertTrue(seals == 1, "Un seul sceau, le sien, dans le lieu de " + id + " : " + seals);
		}
		var pos = a.blockPosition().offset(2, 0, 0);
		helper.getLevel().setBlockAndUpdate(pos, com.tsukanix.arcanum.world.RaidSites.of("colosseum").at(0, 1, 0));
		for (var side : List.of(net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.UP)) {
			helper.getLevel().getBlockState(pos).useWithoutItem(helper.getLevel(), a, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), side, pos, false));
		}
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecute(() -> {
				helper.assertTrue(Raids.of(a).options().difficulty() == RaidOptions.Difficulty.HEROIC, "La difficulté choisie sur le côté du sceau");
				helper.getLevel().removeBlock(pos, false);
				end(server, all);
			})
			.thenSucceed();
	}

	/**
	 * Une partie entière sans commande : un joueur neuf, sans rien, fabrique ses premiers bâtons, suit la boussole, ouvre chaque sceau à la main,
	 * et arrive au dernier gardien. Les combats eux-mêmes sont joués dans les autres essais ; ici, on les gagne d'office.
	 */
	@GameTest(maxTicks = 20000, environment = "arcanum:raid_17")
	public void wholeAdventure(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		Raids.stop(server);
		com.tsukanix.arcanum.progress.Adventure.set(server, true);
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		helper.assertFalse(a.getInventory().hasAnyMatching(s -> s.getItem() instanceof com.tsukanix.arcanum.item.SpellStaffItem || s.is(com.tsukanix.arcanum.item.ModItems.STAFF)), "Il commence sans bâton");
		helper.assertTrue(com.tsukanix.arcanum.progress.Adventure.maxMana(a) == 60, "Il commence avec 60 de mana");
		int shards = 0;
		for (var recipe : server.getRecipeManager().getRecipes()) {
			String name = recipe.id().identifier().getPath();
			if (!recipe.id().identifier().getNamespace().equals("arcanum") || !name.endsWith("_staff") || name.equals("memory_staff")) { // seulement les bâtons d'un sort
				continue;
			}
			var spell = com.tsukanix.arcanum.item.ModItems.spellStaffs().stream().filter(s -> (s.spell().id().getPath() + "_staff").equals(name)).findFirst().orElseThrow().spell();
			long needs = recipe.value().placementInfo().ingredients().stream().filter(i -> i.items().anyMatch(h -> h.value() == com.tsukanix.arcanum.progress.Relics.OATH_SHARD)).count();
			shards += (int) needs;
			helper.assertTrue(needs == 0 || com.tsukanix.arcanum.spell.SpellTiers.of(spell) == 3, "Avant tout raid, " + name + " doit se fabriquer");
		}
		int need = shards;
		var pos = a.blockPosition().offset(2, 0, 0);
		List<String> done = new java.util.ArrayList<>();
		Raid[] raid = new Raid[1];
		boolean[] tried = new boolean[1];
		helper.startSequence().thenWaitUntil(() -> {
			Raid now = Raids.of(a);
			if (now != null && now.fighting() && now.result() == null) {
				helper.assertTrue(now.def().id().equals(com.tsukanix.arcanum.progress.GuardianCompass.nextRaid(a)), "Le sceau ouvre le raid de la boussole");
				done.add(now.def().id());
				raid[0] = now;
				now.end(Raid.Result.WON);
			}
			String next = com.tsukanix.arcanum.progress.GuardianCompass.nextRaid(a);
			if (now == null && !Raids.busy() && next != null && (raid[0] == null || a.level() == helper.getLevel())) {
				var seal = com.tsukanix.arcanum.world.RaidSites.of(next);
				if (!tried[0]) { // le dernier sceau reste fermé avant les dix autres
					tried[0] = true;
					helper.getLevel().setBlockAndUpdate(pos, sealOf("battlefield"));
					top(helper, a, pos);
					helper.assertFalse(helper.getLevel().getBlockState(pos).toString().contains("opening=true"), "Le dernier sceau s'est ouvert trop tôt");
				}
				helper.assertTrue(seal != null, "Pas de lieu pour " + next);
				if (!next.equals(com.tsukanix.arcanum.world.RaidSeal.at(helper.getLevel().getBlockState(pos)))) {
					helper.getLevel().setBlockAndUpdate(pos, sealOf(next));
					top(helper, a, pos);
				}
			}
			ArenaGameTests.built(helper, () -> next == null && now == null && !Raids.busy());
		}).thenExecute(() -> {
			helper.getLevel().removeBlock(pos, false);
			helper.assertTrue(done.equals(Raids.ids()) && done.size() == 11, "Les onze raids dans l'ordre : " + done);
			helper.assertTrue(com.tsukanix.arcanum.progress.Adventure.maxMana(a) == 60, "Les raids seuls ne donnent plus de mana");
			Set<String> ultimates = new HashSet<>();
			for (int i = 0; i < a.getInventory().getContainerSize(); i++) {
				if (a.getInventory().getItem(i).getItem() instanceof com.tsukanix.arcanum.item.SpellStaffItem s) {
					ultimates.add(s.spell().id().getPath());
				}
			}
			helper.assertTrue(com.tsukanix.arcanum.infusion.Memories.spells(a).stream().map(s -> s.id().getPath()).toList().containsAll(ultimates), "Un sort reçu n'est pas dans le Bassin");
			var late = dropped(a); // le sac déborde après onze raids : le reste tombe à ses pieds, chez lui
			late.stream().filter(s -> s.getItem() instanceof com.tsukanix.arcanum.item.SpellStaffItem).forEach(s -> ultimates.add(((com.tsukanix.arcanum.item.SpellStaffItem) s.getItem()).spell().id().getPath()));
			List<String> lost = com.tsukanix.arcanum.item.ModItems.spellStaffs().stream().filter(s -> com.tsukanix.arcanum.spell.SpellTiers.of(s.spell()) == 4).map(s -> s.spell().id().getPath())
				.filter(s -> !ultimates.contains(s)).toList();
			int got = a.getInventory().countItem(com.tsukanix.arcanum.progress.Relics.OATH_SHARD);
			com.tsukanix.arcanum.Arcanum.LOGGER.info("[aventure] {} éclats gagnés, {} pour tous les bâtons de tier 3", got, need);
			// L'Arbre du monde vient de la graine plantée ; les ruines gardent les quatre autres (ici, sans la ville, les gardiens les donnent encore).
			helper.assertTrue(com.tsukanix.arcanum.progress.SpellSources.ruins() ? Set.copyOf(lost).equals(Set.of("world_tree", "stone_cohort", "zenith_column", "tempest_organ", "sealed_court")) : lost.equals(List.of("world_tree")), "Ultimes jamais reçus : " + lost);
			var given = List.of(1, 2, 3).stream().map(com.tsukanix.arcanum.progress.Tomes::tome).toList(); // par Maud et Anselme : essai des gens de Hautaccord
			for (var relic : com.tsukanix.arcanum.progress.Relics.items()) {
				if (given.contains(relic) || relic == com.tsukanix.arcanum.progress.GuardianCompass.ITEM) { // la boussole se fabrique
					continue;
				}
				helper.assertTrue(a.getInventory().countItem(relic) > 0 || late.stream().anyMatch(s -> s.is(relic)), "Pas reçu : " + relic);
			}
			com.tsukanix.arcanum.progress.Adventure.set(server, false);
			end(server, all);
		}).thenSucceed();
	}

	private static List<net.minecraft.world.item.ItemStack> dropped(ServerPlayer p) {
		return p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(8)).stream().map(e -> e.getItem()).toList();
	}

	private static net.minecraft.world.level.block.state.BlockState sealOf(String raid) {
		var shape = com.tsukanix.arcanum.world.RaidSites.of(raid);
		for (int x = -shape.radius(); x <= shape.radius(); x++) {
			for (int z = -shape.radius(); z <= shape.radius(); z++) {
				for (int h = 0; h <= shape.height(); h++) {
					var s = shape.at(x, h, z);
					if (s != null && raid.equals(com.tsukanix.arcanum.world.RaidSeal.at(s))) {
						return s;
					}
				}
			}
		}
		throw new IllegalStateException(raid);
	}

	private static void top(GameTestHelper helper, ServerPlayer p, net.minecraft.core.BlockPos pos) {
		helper.getLevel().getBlockState(pos).useWithoutItem(helper.getLevel(), p, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
	}

	/** À terre au lieu de mourir, relevé par un allié ; tous à terre : l'étape recommence, puis le raid est perdu. */
	@GameTest(maxTicks = 8000, environment = "arcanum:raid_2")
	public void downAndLost(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 2);
		ServerPlayer a = all.get(0);
		ServerPlayer b = all.get(1);
		Raid[] raid = new Raid[1];
		start(helper, all, RaidOptions.Variant.WAVES, RaidOptions.Difficulty.MYTHIC);
		var steps = helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecuteAfter(BEGIN, () -> {
				raid[0] = Raids.of(a);
				helper.assertTrue(raid[0].fighting() && raid[0].alive() > 5, "La vague est là : " + raid[0].alive());
				raid[0].creatures().forEach(c -> c.snapTo(c.getX(), c.getY() + 0, c.getZ()));
				kill(a);
				helper.assertTrue(Raids.isDown(a) && a.isAlive(), "À terre, pas mort");
				to(b, a.position().add(1, 0, 0));
			})
			.thenExecuteAfter(Raid.REVIVE_TICKS + 5, () -> helper.assertFalse(Raids.isDown(a), "Son allié l'a relevé"));
		for (int i = 0; i < RaidOptions.Difficulty.MYTHIC.tries; i++) {
			steps = steps.thenExecute(() -> {
				kill(a);
				kill(b);
			}).thenExecuteAfter(BEGIN + 5, () -> {
			});
		}
		steps.thenExecute(() -> {
				helper.assertTrue(raid[0].result() == Raid.Result.LOST, "Trop d'essais : perdu (" + raid[0].result() + ")");
				end(server, all);
			})
			.thenSucceed();
	}

	/** Le Champion attaque vraiment, ne se laisse ni figer ni pousser, et ne sort pas de la carte. */
	@GameTest(maxTicks = 8000, environment = "arcanum:raid_3")
	public void championFights(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Set<String> moves = new HashSet<>();
		int[] hurt = new int[1];
		start(helper, all, RaidOptions.Variant.BOSS, RaidOptions.Difficulty.NORMAL);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecuteAfter(BEGIN, () -> {
			})
			.thenExecuteFor(2400, () -> {
				Raid raid = Raids.of(a);
				RaidCreature c = raid.creatures().getFirst();
				ChampionBrain brain = (ChampionBrain) c.brain();
				if (brain.current() != null) {
					moves.add(brain.current());
				}
				a.hasChangedDimension(); // un vrai client l'aurait confirmé : sans cela il est invulnérable
				c.setNoAi(true);
				c.push(3, 1, 3);
				a.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
				helper.assertTrue(raid.map().plan.outside(c.getX(), c.getZ()) < 1, "Elle reste dans l'arène : " + c.position());
				if (a.getHealth() < a.getMaxHealth()) {
					hurt[0]++;
					a.setHealth(a.getMaxHealth());
				}
				// chaque attaque va au bout avant de passer à la phase suivante
				if (brain.current() == null && (moves.contains("lance_charge") && brain.phase() == 0 || moves.contains("triple") && brain.phase() == 1 || moves.contains("sand") && brain.phase() == 2)) {
					hit(c, a, 5000);
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(moves.containsAll(Set.of("lance_charge", "triple", "sand", "fists", "shift")), "Toutes ses attaques : " + moves + " ticks " + Raids.of(a).creatures().getFirst().tickCount + " pos " + Raids.of(a).creatures().getFirst().position() + a.position());
				helper.assertTrue(hurt[0] >= 3, "Un joueur immobile est touché : " + hurt[0]);
				Raid raid = Raids.of(a);
				RaidCreature small = raid.spawn("sleep_chain", a.position().add(4, 0, 0), 80, true, 1, (b, r) -> null);
				int blows = 0;
				while (!small.isDeadOrDying() && blows < 20) {
					hit(small, a, 50);
					blows++;
				}
				helper.assertTrue(blows == 3, "Une petite cible de 40 cède en trois gros coups : " + blows);
				RaidCreature big = raid.spawn("sleep_chain", a.position().add(-4, 0, 0), 2000, true, 1, (b, r) -> null);
				float before = big.getHealth();
				hit(big, a, 5000);
				float lost = (before - big.getHealth()) / before;
				helper.assertTrue(lost > 0.035F && lost < 0.045F, "Un vrai boss perd au plus 4 % par coup : " + lost);
				end(server, all);
			})
			.thenSucceed();
	}

	/** Course : chaque équipe a sa copie de la carte ; la première qui finit fait perdre l'autre. Pendant ce temps, une partie PVP. */
	@GameTest(maxTicks = 12000, environment = "arcanum:raid_4")
	public void raceAndPvp(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 4);
		ServerPlayer a = all.get(0);
		ServerPlayer b = all.get(1);
		Raid[] raid = new Raid[2];
		start(helper, all.subList(0, 2), RaidOptions.Variant.RACE, RaidOptions.Difficulty.NORMAL);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null && Raids.of(b) != null))
			.thenExecute(() -> {
				raid[0] = Raids.of(a);
				raid[1] = Raids.of(b);
				helper.assertTrue(a.level() != b.level(), "Chacun sa copie");
				helper.assertTrue(Colosseum.start(server, PvpOptions.solo(5)), "Une partie PVP en même temps");
			})
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Colosseum.fights(all.get(2)) && Colosseum.fights(all.get(3))))
			.thenExecute(() -> helper.assertTrue(Raids.of(a) == raid[0] && !Colosseum.fights(a) && !Colosseum.fights(b), "Les raiders restent dans leur raid"))
			.thenWaitUntil(() -> {
				for (RaidCreature c : List.copyOf(raid[0].creatures())) {
					if (raid[0].fighting()) {
						hit(c, a, 5000);
					}
				}
				if (raid[0].result() != Raid.Result.WON) {
					helper.fail("Étape " + raid[0].stageIndex());
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(raid[1].result() == Raid.Result.LOST, "L'autre équipe a perdu la course");
				Colosseum.stop(server);
				end(server, all);
			})
			.thenSucceed();
	}

	/** Défense : les créatures vont au cristal et l'usent ; détruit, l'étape recommence, sans objet oublié. */
	@GameTest(maxTicks = 12000, environment = "arcanum:raid_5")
	public void defense(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = players(helper, 1);
		ServerPlayer a = all.getFirst();
		Raid[] raid = new Raid[1];
		start(helper, all, RaidOptions.Variant.DEFENSE, RaidOptions.Difficulty.MYTHIC);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(a) != null))
			.thenExecuteAfter(BEGIN, () -> raid[0] = Raids.of(a))
			.thenWaitUntil(() -> {
				a.setHealth(a.getMaxHealth());
				helper.assertTrue(raid[0].triesLeft() < RaidOptions.Difficulty.MYTHIC.tries, "Le cristal tient encore");
			})
			.thenExecute(() -> {
				var level = raid[0].level();
				end(server, all);
				helper.assertTrue(level.getEntities(net.minecraft.world.entity.EntityTypes.ITEM_DISPLAY, e -> e.entityTags().contains(Raids.PROP_TAG)).isEmpty(), "Le cristal est retiré");
			})
			.thenSucceed();
	}
}
