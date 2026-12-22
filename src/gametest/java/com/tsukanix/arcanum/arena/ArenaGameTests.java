package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** Le grand Colisée ({@code /arcanum pvp}) : plan, partie, réparation, barrière, ciel, et surtout : tout est rendu. */
public class ArenaGameTests {
	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.getAbilities().instabuild = false;
		p.snapTo(helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
		return p;
	}

	/** Un joueur bien reconnaissable : objets partout, expérience, faim, effet, vie entamée, mana. */
	private static ServerPlayer rich(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		p.setGameMode(GameType.ADVENTURE);
		p.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 17));
		p.getInventory().setItem(30, new ItemStack(Items.ELYTRA));
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		p.getInventory().setSelectedSlot(5);
		p.setExperienceLevels(12);
		p.setExperiencePoints(7);
		p.totalExperience = 345;
		p.getFoodData().setFoodLevel(11);
		p.getFoodData().setSaturation(2.5F);
		p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 1));
		p.setHealth(13);
		Mana.set(p, 42);
		return p;
	}

	/** Tout ce qui doit être rendu à l'identique, en texte pour comparer d'un coup. */
	private static String state(ServerPlayer p) {
		StringBuilder s = new StringBuilder();
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack stack = p.getInventory().getItem(i);
			if (!stack.isEmpty()) {
				s.append(i).append('=').append(stack).append(stack.getComponentsPatch()).append(' ');
			}
		}
		MobEffectInstance night = p.getEffect(MobEffects.NIGHT_VISION);
		return s + "| niveau " + p.experienceLevel + " " + p.experienceProgress + " " + p.totalExperience + " | faim " + p.getFoodData().getFoodLevel()
			+ " | effets " + p.getActiveEffects().size() + " " + (night == null ? "-" : night.getAmplifier()) + " | vie " + p.getHealth() + "/" + p.getMaxHealth()
			+ " | mode " + p.gameMode.getGameModeForPlayer() + " | main " + p.getInventory().getSelectedSlot()
			+ " | monde " + p.level().dimension().identifier() + " " + Math.round(p.getX() * 10) + " " + Math.round(p.getZ() * 10);
	}

	private static void same(GameTestHelper helper, String before, ServerPlayer p, String when) {
		String now = state(p);
		helper.assertTrue(before.equals(now), when + " : le joueur doit être rendu à l'identique.\nAvant : " + before + "\nAprès : " + now);
	}

	/** Le serveur de test enchaîne les ticks sans attendre : on laisse aux tronçons le temps réel de se construire. */
	private static void built(GameTestHelper helper, java.util.function.BooleanSupplier ready) {
		if (!ready.getAsBoolean()) {
			java.util.concurrent.locks.LockSupport.parkNanos(10_000_000L);
			helper.fail("Construction en cours");
		}
	}

	private static boolean kill(ServerPlayer victim, ServerPlayer killer) {
		return ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(victim, victim.level().damageSources().indirectMagic(killer, killer), 1000F);
	}

	private static List<String> staffs(ServerPlayer p) {
		List<String> out = new ArrayList<>();
		for (int i = 0; i < 36; i++) {
			ItemStack stack = p.getInventory().getItem(i);
			if (stack.getItem() instanceof SpellStaffItem || stack.getItem() instanceof BlankStaffItem) {
				out.add(i + ":" + stack.getItem());
			}
		}
		return out;
	}

	/** Le plan : taille, socle incassable sous toute la piste, points d'apparition et loge praticables. */
	@GameTest
	public void colosseumPlan(GameTestHelper helper) {
		for (int x = -ColosseumPlan.A; x <= ColosseumPlan.A; x += 3) {
			for (int z = -ColosseumPlan.B; z <= ColosseumPlan.B; z += 3) {
				if (ColosseumPlan.depth(x, z) < 0) {
					helper.assertTrue(ColosseumPlan.at(x, ColosseumPlan.MIN_Y, z).is(Blocks.BEDROCK), "Pas de socle en " + x + " " + z);
				}
			}
		}
		List<BlockPos> spots = new ArrayList<>(ColosseumPlan.spawnPoints());
		helper.assertTrue(spots.size() >= 12, "Trop peu de points d'apparition : " + spots.size());
		spots.add(ColosseumPlan.lodge());
		for (BlockPos p : spots) {
			helper.assertTrue(ColosseumPlan.at(p.getX(), p.getY() - 1, p.getZ()).isSolidRender() && ColosseumPlan.at(p.getX(), p.getY(), p.getZ()).isAir()
				&& ColosseumPlan.at(p.getX(), p.getY() + 1, p.getZ()).isAir(), "Point impraticable : " + p);
		}
		helper.succeed();
	}

	/** Un joueur normal voit join et leave, pas start ni stop ; les autres commandes restent aux opérateurs. */
	@GameTest
	public void pvpCommandRights(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		MinecraftServer server = helper.getLevel().getServer();
		var source = p.createCommandSourceStack();
		var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.invoker().register(dispatcher,
			net.minecraft.commands.CommandBuildContext.simple(net.minecraft.world.flag.FeatureFlags.VANILLA_SET),
			net.minecraft.commands.Commands.CommandSelection.INTEGRATED);
		var root = dispatcher.getRoot().getChild("arcanum");
		var pvp = root.getChild("pvp");
		helper.assertTrue(root.canUse(source) && pvp.canUse(source), "/arcanum pvp doit être visible pour tous");
		helper.assertTrue(pvp.getChild("join").canUse(source) && pvp.getChild("leave").canUse(source), "join et leave sont pour tous");
		helper.assertFalse(pvp.getChild("start").canUse(source) || pvp.getChild("stop").canUse(source), "start et stop sont pour l'hôte");
		for (var child : root.getChildren()) {
			helper.assertTrue(child == pvp || child.getName().equals("colisee") || !child.canUse(source), "/arcanum " + child.getName() + " doit rester aux opérateurs");
		}
		helper.assertFalse(root.getChild("colisee").getChild("start").canUse(source) || root.getChild("colisee").getChild("kit").canUse(source), "colisee start et kit");
		server.getPlayerList().remove(p);
		helper.succeed();
	}

	/** Une partie entière : entrée, équipement, mort, réapparition, retour en cours de partie, barrière, réparation, fin. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_1")
	public void pvpMatch(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel arena = server.getLevel(ArenaLevel.KEY);
		helper.assertTrue(arena != null, "La dimension du Colisée doit exister");
		ServerPlayer a = rich(helper);
		ServerPlayer b = rich(helper);
		String beforeA = state(a);
		String beforeB = state(b);
		BlockPos hole = new BlockPos(30, ColosseumPlan.FLOOR - 1, 20);
		List<String> kit = new ArrayList<>();
		ArenaMatch[] match = new ArenaMatch[1];
		helper.assertTrue(Colosseum.start(server, 2), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> built(helper, () -> Colosseum.fights(a) && Colosseum.fights(b)))
			.thenExecute(() -> {
				helper.assertTrue(a.level() == arena && Math.abs(a.getY() - ColosseumPlan.lodge().getY()) < 2, "On attend dans la loge : " + a.position());
				helper.assertTrue(staffs(b).size() == 11 && staffs(b).getLast().startsWith("10:"), "11 bâtons, les deux derniers dans le sac : " + staffs(b));
				helper.assertTrue(b.getInventory().getItem(9).is(Colosseum.blank(4)) && b.getInventory().countItem(Colosseum.blank(4)) == 2, "Deux bâtons de tier 4");
				helper.assertTrue(b.getOffhandItem().isEmpty() && b.getInventory().countItem(Items.GOLDEN_APPLE) == 64, "Main gauche libre et 64 pommes d'or");
				b.getInventory().setSelectedSlot(0);
				b.getInventory().setItem(0, b.getInventory().getItem(9));
				b.getInventory().setItem(9, ItemStack.EMPTY);
				helper.assertTrue(Colosseum.choose(b, Arcanum.id("stolen_sun")) && b.getMainHandItem().has(ArenaKit.MATCH_ITEM), "Le bâton choisi reste un bâton de partie");
				helper.assertTrue(ArchmageArmor.wearsFullSet(b) && b.getMaxHealth() == 60F && b.getHealth() == 60F, "60 de vie : " + b.getHealth() + "/" + b.getMaxHealth());
				helper.assertTrue(Colosseum.isProtected(b) && !SpellCaster.press(a, SpellRegistry.get(Arcanum.id("ember"))), "Ni dégâts ni sorts dans la loge");
				helper.assertTrue(Colosseum.dodge(b, 50) == 20 && ArenaLevel.time(arena) == ArenaLevel.DAY, "Esquive de 20 blocs, et le matin");
				a.getInventory().setItem(0, ItemStack.EMPTY);
			})
			.thenExecuteAfter(ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5, () -> {
				helper.assertTrue(ColosseumPlan.depth(b.getX(), b.getZ()) < 0 && b.getY() < ColosseumPlan.FLOOR + 8, "Le combat est sur la piste : " + b.position());
				helper.assertTrue(a.canHarmPlayer(b) && !Colosseum.isProtected(b), "Les combattants peuvent se toucher");
				ItemStack staff = b.getInventory().getItem(0);
				b.getInventory().setItem(0, ItemStack.EMPTY);
				b.getInventory().setItem(20, staff); // rangé ailleurs : il doit y rester
				for (int i = 0; i < 40; i++) {
					com.tsukanix.arcanum.item.StaffCharges.consume(staff);
				}
				for (int i = 0; i < 36; i++) {
					if (b.getInventory().getItem(i).is(Items.GOLDEN_APPLE)) {
						b.getInventory().getItem(i).shrink(50);
					}
				}
				kit.addAll(staffs(b)); // un bâton de tier 1 manque : son contenu a été remplacé plus haut
				helper.assertFalse(kill(b, a), "La vraie mort doit être refusée");
				arena.setBlock(hole, Blocks.AIR.defaultBlockState(), 3);
				for (BlockPos p : BlockPos.betweenClosed(hole.offset(20, -4, -6), hole.offset(32, 6, 6))) {
					arena.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				a.teleportTo(arena, 175, ColosseumPlan.FLOOR + 90, 0, java.util.Set.of(), 0F, 0F, true);
			})
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(b.gameMode.getGameModeForPlayer() == GameType.SPECTATOR, "Mort : trois secondes d'attente");
				helper.assertTrue(ColosseumPlan.depth(a.getX(), a.getZ()) < 47, "La barrière doit ramener le joueur : " + a.position());
			})
			.thenExecuteAfter(65, () -> {
				helper.assertTrue(b.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && Colosseum.isProtected(b) && b.getHealth() == 60F, "Réapparu, protégé, en pleine vie");
				helper.assertTrue(staffs(b).containsAll(kit) && staffs(b).size() == 11, "Mêmes sorts aux mêmes places, bâton perdu redonné : " + kit + " puis " + staffs(b));
				ItemStack sun = b.getInventory().getItem(20);
				helper.assertTrue(com.tsukanix.arcanum.item.StaffCharges.left(sun) == com.tsukanix.arcanum.item.StaffCharges.max(sun), "Bâton rechargé");
				helper.assertTrue(b.getInventory().countItem(Items.GOLDEN_APPLE) == 64, "Pommes d'or redonnées");
				kit.clear();
				kit.addAll(staffs(b));
				float mana = b.getAttached(ArenaKit.STASH).body().orElseThrow().mana(); // elle remontait avant l'entrée
				helper.assertTrue(Colosseum.leave(b), "Le joueur peut sortir");
				helper.assertTrue(Mana.get(b).current() == mana, "Mana rendue : " + mana + " puis " + Mana.get(b).current());
				same(helper, beforeB, b, "Sortie");
				helper.assertTrue(Colosseum.active(), "La partie continue sans lui");
				helper.assertTrue(Colosseum.join(b) && kit.equals(staffs(b)), "Il revient avec ses sorts : " + staffs(b));
			})
			.thenExecuteAfter(ArenaRepair.DELAY + 60, () -> {
				for (BlockPos p : BlockPos.betweenClosed(hole.offset(0, -4, -6), hole.offset(32, 6, 6))) {
					helper.assertTrue(arena.getBlockState(p) == ColosseumPlan.at(p.getX(), p.getY(), p.getZ()), "Pas réparé en " + p);
				}
				helper.assertFalse(kill(b, a), "La vraie mort doit être refusée");
			})
			.thenExecuteAfter(ArenaRules.VICTORY_TICKS + 10, () -> {
				helper.assertFalse(Colosseum.active(), "Deux éliminations : la partie doit être finie");
				same(helper, beforeA, a, "Fin de partie");
				same(helper, beforeB, b, "Fin de partie");
				server.getPlayerList().remove(a);
				server.getPlayerList().remove(b);
			})
			.thenSucceed();
	}

	/** Départ du serveur, puis plantage : le joueur sauvegardé en pleine partie retrouve tout en revenant. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_2")
	public void pvpCrash(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerPlayer a = rich(helper);
		ServerPlayer b = rich(helper);
		String before = state(b);
		CompoundTag[] saved = new CompoundTag[1];
		ServerPlayer[] back = new ServerPlayer[1];
		helper.assertTrue(Colosseum.start(server, 10), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> built(helper, () -> Colosseum.fights(b)))
			.thenExecuteAfter(10, () -> {
				// Ce que le jeu écrit sur le disque à cet instant ; ensuite, plus rien n'existe que ce fichier.
				TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, b.registryAccess());
				b.saveWithoutId(out);
				saved[0] = out.buildResult();
				ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(b.connection, server);
				helper.assertTrue(Colosseum.active() && !Colosseum.fights(b), "La partie continue sans le joueur parti");
				Colosseum.stop(server);
				server.getPlayerList().remove(b);
				back[0] = player(helper);
				back[0].load(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), saved[0]));
				back[0].setGameMode(GameType.SURVIVAL);
				ServerPlayConnectionEvents.JOIN.invoker().onPlayReady(back[0].connection, null, server);
			})
			.thenExecuteAfter(3, () -> {
				same(helper, before, back[0], "Retour après un plantage");
				server.getPlayerList().remove(a);
				server.getPlayerList().remove(back[0]);
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_4")
	public void repairStolenSun(GameTestHelper helper) {
		repaired(helper, "stolen_sun", 60, 2000);
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_5")
	public void repairStolenMoon(GameTestHelper helper) {
		repaired(helper, "stolen_moon", 80, 2000);
	}

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_6")
	public void repairTitanDrill(GameTestHelper helper) {
		repaired(helper, "titan_drill", 70, 500);
	}

	/**
	 * Le vrai sort, dans une vraie partie : il abîme l'arène, puis tout redevient exactement comme sur le plan, partout, sans
	 * objet au sol. Ces sorts écrivent les blocs chacun à leur façon, sans le journal des sorts.
	 */
	private static void repaired(GameTestHelper helper, String id, int hold, int least) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel arena = server.getLevel(ArenaLevel.KEY);
		ServerPlayer a = player(helper);
		int[] worst = new int[1];
		helper.assertTrue(Colosseum.start(server, 10), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> built(helper, () -> Colosseum.fights(a)))
			.thenExecuteAfter(ArenaRules.PREP_TICKS + 5, () -> {
				// Objets qui ne tiennent pas tout seuls : retirés par NoDrops, ou par la réparation.
				for (int i = -3; i <= 3; i++) {
					arena.setBlock(new BlockPos(i * 3, ColosseumPlan.FLOOR, 30), Blocks.TORCH.defaultBlockState(), 2);
					arena.setBlock(new BlockPos(i * 3, ColosseumPlan.FLOOR + 6, 32), Blocks.SAND.defaultBlockState(), 2);
				}
				a.teleportTo(arena, 0.5, ColosseumPlan.FLOOR, 60.5, java.util.Set.of(), 180F, 0F, true);
				Mana.setInfinite(a, true);
				SpellCaster.clearCooldowns(a);
				look(a, id);
				helper.assertTrue(SpellCaster.press(a, SpellRegistry.get(Arcanum.id(id))), "Le sort doit partir");
			})
			.thenExecuteFor(hold, () -> look(a, id))
			.thenExecute(() -> {
				a.setYRot(180F);
				a.setXRot(20F);
				SpellCaster.release(a, false);
			})
			.thenWaitUntil(() -> {
				// Laisse le temps réel au creusement et au serveur de lumière, puis attend la fin des dégâts et de la réparation.
				java.util.concurrent.locks.LockSupport.parkNanos(1_000_000L);
				if (arena.getGameTime() % 20 == 0) {
					worst[0] = Math.max(worst[0], damage(arena));
				}
				helper.assertTrue(worst[0] >= least && !SpellCaster.isActive(a) && ArenaRepair.idle() && damage(arena) == 0,
					id + " : au plus " + worst[0] + " blocs abîmés, encore " + damage(arena));
			})
			.thenExecuteAfter(100, () -> {
				helper.assertTrue(damage(arena) == 0, id + " : l'arène s'abîme encore après la réparation (" + damage(arena) + " blocs)");
				helper.assertTrue(arena.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.item.ItemEntity.class),
					e -> true).isEmpty(), id + " : objets au sol");
				Arcanum.LOGGER.info("[colisée] {} : {} blocs abîmés, tous réparés", id, worst[0]);
				Colosseum.stop(server);
				worst[0] = (int) ArenaRepair.fixed();
				a.snapTo(helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
			})
			// Tronçons déchargés puis rechargés : la partie suivante s'ouvre sur une arène intacte.
			.thenExecuteAfter(200, () -> helper.assertTrue(Colosseum.start(server, 10), "Deuxième partie"))
			.thenWaitUntil(() -> built(helper, () -> Colosseum.fights(a)))
			.thenExecuteAfter(20, () -> {
				helper.assertTrue(ArenaRepair.fixed() == worst[0] && damage(arena) == 0,
					id + " : le sort abîme encore l'arène à la partie suivante (" + (ArenaRepair.fixed() - worst[0]) + " blocs)");
				Colosseum.stop(server);
				server.getPlayerList().remove(a);
			})
			.thenSucceed();
	}

	/** Regard qu'il faut pendant l'appui : vers le soleil, vers la lune, ou devant soi. */
	private static void look(ServerPlayer a, String id) {
		Vec3 to = id.equals("stolen_sun") ? com.tsukanix.arcanum.spell.impl.SkyAim.sun(a.level())
			: id.equals("stolen_moon") ? com.tsukanix.arcanum.spell.impl.SkyAim.moon(a.level()) : new Vec3(0, -0.35, -1).normalize();
		a.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
		a.setXRot((float) -Math.toDegrees(Math.asin(to.y)));
	}

	/** Blocs de l'arène différents du plan. */
	private static int damage(ServerLevel arena) {
		return ColosseumPlan.chunks().stream().mapToInt(p -> {
			var chunk = arena.getChunkSource().getChunkNow(p.x(), p.z());
			return chunk == null ? 0 : ArenaRepair.differences(chunk, Integer.MAX_VALUE).size();
		}).sum();
	}

	/** Soleil volé : la nuit tombe dans l'arène seulement, un autre joueur doit attendre, puis le soleil revient. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_3")
	public void pvpSky(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel arena = server.getLevel(ArenaLevel.KEY);
		ServerPlayer a = player(helper);
		ServerPlayer b = player(helper);
		long[] overworld = new long[2];
		helper.assertTrue(Colosseum.start(server, 10), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> built(helper, () -> Colosseum.fights(a)))
			.thenExecuteAfter(ArenaRules.PREP_TICKS + 5, () -> {
				overworld[0] = server.overworld().getOverworldClockTime();
				overworld[1] = server.overworld().getGameTime();
				helper.assertTrue(ArenaLevel.hasSky(arena) && !ArenaLevel.skyBusy(b, SpellRegistry.get(Arcanum.id("stolen_moon"))), "Le ciel est libre");
				var clock = ArenaLevel.clock(arena);
				server.clockManager().setTotalTicks(clock, 18000L);
				ArenaLevel.sunFell(arena);
			})
			.thenExecuteAfter(100, () -> {
				helper.assertTrue(Math.floorMod(ArenaLevel.time(arena), 24000L) == 18000L, "Il fait nuit dans l'arène : " + ArenaLevel.time(arena));
				helper.assertFalse(SpellCaster.press(b, SpellRegistry.get(Arcanum.id("stolen_moon"))), "Le ciel est pris");
			})
			.thenExecuteAfter(ArenaLevel.SUN_RETURN_TICKS, () -> {
				helper.assertTrue(ArenaLevel.time(arena) == ArenaLevel.DAY, "Le soleil est revenu : " + ArenaLevel.time(arena));
				long moved = server.overworld().getOverworldClockTime() - overworld[0];
				helper.assertTrue(moved >= 0 && moved <= server.overworld().getGameTime() - overworld[1], "L'heure du monde normal ne doit pas changer : " + moved);
				Colosseum.stop(server);
				server.getPlayerList().remove(a);
				server.getPlayerList().remove(b);
			})
			.thenSucceed();
	}
}
