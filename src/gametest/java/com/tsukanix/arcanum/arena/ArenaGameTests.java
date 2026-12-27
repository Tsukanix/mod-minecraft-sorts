package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;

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
	/** Arrête la partie qu'un essai raté aurait laissée ouverte : son échec ne doit pas gêner les suivants. */
	static boolean fresh(MinecraftServer server) {
		Colosseum.stop(server);
		return true;
	}

	public static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.getAbilities().instabuild = false;
		p.snapTo(helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
		return p;
	}

	/** Un joueur bien reconnaissable : objets partout, expérience, faim, effet, vie entamée, mana. */
	static ServerPlayer rich(GameTestHelper helper) {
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
	static String state(ServerPlayer p) {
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

	static void same(GameTestHelper helper, String before, ServerPlayer p, String when) {
		String now = state(p);
		helper.assertTrue(before.equals(now), when + " : le joueur doit être rendu à l'identique.\nAvant : " + before + "\nAprès : " + now);
	}

	/** Le serveur de test enchaîne les ticks sans attendre : on laisse aux tronçons le temps réel de se construire. */
	public static void built(GameTestHelper helper, java.util.function.BooleanSupplier ready) {
		if (!ready.getAsBoolean()) {
			java.util.concurrent.locks.LockSupport.parkNanos(10_000_000L);
			helper.fail("Construction en cours");
		}
	}

	private static boolean kill(ServerPlayer victim, ServerPlayer killer) {
		return ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(victim, victim.level().damageSources().indirectMagic(killer, killer), 1000F);
	}

	/** Où sont les bâtons du Colisée, et les sorts du joueur. */
	private static String staff(ServerPlayer p) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < 36; i++) {
			if (p.getInventory().getItem(i).getItem() instanceof StaffItem) {
				out.append(i).append(':').append(p.getInventory().getItem(i).getItem()).append(' ');
			}
		}
		return out + "" + p.getAttached(Loadout.DATA).slots();
	}

	static Spell spell(String id) {
		return SpellRegistry.get(Arcanum.id(id));
	}

	/** Choisit ces sorts, le reste au hasard. */
	static void pick(ServerPlayer p, String... ids) {
		Colosseum.chooseSpells(p, ArenaSpells.fill(java.util.Arrays.stream(ids).map(Arcanum::id).toList(), p.getRandom()), true);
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
		for (String name : List.of("join", "leave", "spells", "score")) {
			helper.assertTrue(pvp.getChild(name).canUse(source), name + " est pour tous");
		}
		helper.assertFalse(pvp.getChild("start").canUse(source) || pvp.getChild("stop").canUse(source), "start et stop sont pour l'hôte");
		var raid = root.getChild("raid");
		helper.assertTrue(raid.getChild("join").canUse(source) && raid.getChild("leave").canUse(source), "raid join et leave sont pour tous");
		helper.assertFalse(raid.getChild("start").canUse(source) || raid.getChild("stop").canUse(source), "raid start et stop sont pour l'hôte");
		var skills = root.getChild("skills");
		var follow = root.getChild("follow"); // chacun choisit ses quêtes et oublie ses propres compétences, rien d'autre
		helper.assertTrue(skills.getChild("forget").canUse(source) && !skills.getChild("set").canUse(source), "skills forget est pour tous, set pour l'hôte");
		for (var child : root.getChildren()) {
			helper.assertTrue(child == pvp || child == raid || child == skills || child == follow || child.getName().equals("colisee") || !child.canUse(source), "/arcanum " + child.getName() + " doit rester aux opérateurs");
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
		String[] kit = new String[1];
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, 2), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> built(helper, () -> Colosseum.fights(a) && Colosseum.fights(b)))
			.thenExecute(() -> {
				helper.assertTrue(a.level() == arena && Math.abs(a.getY() - ColosseumPlan.lodge().getY()) < 2, "On attend dans la loge : " + a.position());
				helper.assertTrue(b.getMainHandItem().is(Colosseum.PVP_STAFF) && b.getInventory().countItem(Colosseum.PVP_STAFF) == 1, "Un seul bâton, en main : " + staff(b));
				helper.assertTrue(b.getOffhandItem().isEmpty() && b.getInventory().countItem(Items.GOLDEN_APPLE) == 2, "Main gauche libre et 2 pommes d'or");
				helper.assertTrue(b.hasEffect(net.minecraft.world.effect.MobEffects.SPEED) && b.getEffect(net.minecraft.world.effect.MobEffects.SPEED).getAmplifier() == 4, "Vitesse V");
				b.drop(true);
				helper.assertTrue(b.getInventory().countItem(Colosseum.PVP_STAFF) == 1, "Le bâton jeté doit revenir");
				// Trop de sorts, un inconnu, un doublon : seul ce qui est permis reste.
				Colosseum.chooseSpells(b, List.of(Arcanum.id("stolen_sun"), Arcanum.id("stolen_sun"), Arcanum.id("annihilation"), Arcanum.id("singularity"), Arcanum.id("test"),
					Arcanum.id("nothing"), Arcanum.id("ember")), false);
				helper.assertTrue(Colosseum.spells(b).size() == 3, "Deux ultimes au plus, un tier 1 : " + Colosseum.spells(b));
				helper.assertTrue(Colosseum.openChoice(b), "Le choix est ouvert dans la loge");
				helper.assertTrue(ArchmageArmor.wearsFullSet(b) && b.getMaxHealth() == 60F && b.getHealth() == 60F, "60 de vie : " + b.getHealth() + "/" + b.getMaxHealth());
				helper.assertTrue(Colosseum.isProtected(b) && !SpellCaster.press(a, SpellRegistry.get(Arcanum.id("ember"))), "Ni dégâts ni sorts dans la loge");
				helper.assertTrue(Colosseum.dodge(b, 50) == 20 && ArenaLevel.time(arena) == ArenaLevel.DAY, "Esquive de 20 blocs, et le matin");
			})
			.thenExecuteAfter(ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5, () -> {
				helper.assertTrue(ColosseumPlan.depth(b.getX(), b.getZ()) < 0 && b.getY() < ColosseumPlan.FLOOR + 8, "Le combat est sur la piste : " + b.position());
				helper.assertTrue(a.canHarmPlayer(b) && !Colosseum.isProtected(b), "Les combattants peuvent se toucher");
				List<net.minecraft.resources.Identifier> spells = Colosseum.spells(b);
				for (int tier = 1; tier <= 4; tier++) {
					int t = tier;
					helper.assertTrue(spells.stream().filter(id -> SpellTiers.of(SpellRegistry.get(id)) == t).count() == ArenaRules.STAFFS[t], "Choix complété, tier " + t + " : " + spells);
				}
				helper.assertTrue(spells.contains(Arcanum.id("ember")) && spells.contains(Arcanum.id("stolen_sun")), "Le choix fait est gardé : " + spells);
				Colosseum.chooseSpells(b, List.of(), true);
				helper.assertTrue(!Colosseum.openChoice(b) && Colosseum.spells(b).equals(spells), "Plus de choix pendant le combat");
				ItemStack staff = b.getInventory().getItem(0);
				b.getInventory().setItem(0, ItemStack.EMPTY);
				b.getInventory().setItem(20, staff); // rangé ailleurs : il doit y rester
				for (int i = 0; i < 36; i++) {
					if (b.getInventory().getItem(i).is(Items.GOLDEN_APPLE)) {
						b.getInventory().getItem(i).shrink(50);
					}
				}
				kit[0] = staff(b);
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
				helper.assertTrue(staff(b).equals(kit[0]), "Mêmes sorts, bâton à la même place : " + kit[0] + " puis " + staff(b));
				helper.assertTrue(b.getInventory().countItem(Items.GOLDEN_APPLE) == 2, "Pommes d'or redonnées");
				float mana = b.getAttached(ArenaKit.STASH).body().orElseThrow().mana(); // elle remontait avant l'entrée
				helper.assertTrue(Colosseum.leave(b), "Le joueur peut sortir");
				helper.assertTrue(Mana.get(b).current() == mana, "Mana rendue : " + mana + " puis " + Mana.get(b).current());
				same(helper, beforeB, b, "Sortie");
				helper.assertTrue(Colosseum.active() && b.getAttached(Loadout.DATA).slots().size() == Loadout.defaultLoadout().slots().size(), "La partie continue sans lui, il retrouve sa liste de sorts");
				helper.assertTrue(Colosseum.join(b) && kit[0].equals(staff(b)), "Il revient avec ses sorts : " + staff(b));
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

	/** Équipes : camps équilibrés, pas de tir ami, soin des alliés, score commun, couleurs rendues à la fin. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_15")
	public void pvpTeams(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = List.of(player(helper), player(helper), player(helper), player(helper));
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, PvpOptions.teams(2, false)), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5, () -> {
				ServerPlayer a = all.get(0);
				List<ServerPlayer> mates = all.stream().filter(p -> Colosseum.allies(a, p)).toList();
				helper.assertTrue(mates.size() == 1, "Deux contre deux : " + mates.size() + " allié(s)");
				ServerPlayer mate = mates.getFirst();
				List<ServerPlayer> foes = all.stream().filter(p -> p != a && p != mate).toList();
				ServerPlayer foe = foes.getFirst();
				helper.assertTrue(!a.canHarmPlayer(mate) && a.canHarmPlayer(foe), "On touche un adversaire, pas un allié");
				helper.assertFalse(mate.hurtServer(mate.level(), mate.level().damageSources().indirectMagic(a, a), 5F), "Tir ami refusé");
				helper.assertTrue(mate.getHealth() == 60F, "L'allié n'a rien : " + mate.getHealth());
				// Les faux joueurs portent tous le même nom : on vérifie seulement que la couleur est posée, puis retirée.
				helper.assertTrue(server.getScoreboard().getPlayersTeam(a.getScoreboardName()) != null, "Nom coloré");
				kill(foes.get(0), a);
				kill(foes.get(1), mate);
			})
			.thenExecuteAfter(5, () -> {
				String scores = Colosseum.scores().getFirst().getString();
				helper.assertTrue(scores.contains("2") && scores.contains("0"), "Les éliminations d'un camp s'ajoutent : " + scores);
			})
			.thenExecuteAfter(ArenaRules.VICTORY_TICKS + 10, () -> {
				helper.assertFalse(Colosseum.active(), "Une élimination chacun : le camp a gagné");
				for (ServerPlayer p : all) {
					helper.assertTrue(server.getScoreboard().getPlayersTeam(p.getScoreboardName()) == null, "Couleur retirée");
					server.getPlayerList().remove(p);
				}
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
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, 10), "La partie doit se préparer");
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

	/** Bâton du Colisée : recharge par tier, rafale, mort et départ, attaque qui lève la protection, chute créditée, arrivée tardive. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_7")
	public void pvpStaff(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerPlayer a = player(helper);
		ServerPlayer b = player(helper);
		ServerPlayer[] late = new ServerPlayer[1];
		Spell shot = spell("scarlet_shot");
		Spell wave = spell("tidal_bore");
		Spell ultimate = spell("spectral_colossus");
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, 10), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> built(helper, () -> Colosseum.fights(a) && Colosseum.fights(b)))
			.thenExecute(() -> {
				pick(a, "scarlet_shot", "mana_bulwark", "tidal_bore", "spectral_colossus");
				pick(b);
			})
			.thenExecuteAfter(ArenaRules.PREP_TICKS + 5, () -> {
				Mana.setInfinite(a, true);
				helper.assertTrue(Colosseum.isProtected(a), "Protégé en arrivant");
				helper.assertTrue(SpellCaster.press(a, spell("mana_bulwark")) && Colosseum.isProtected(a), "Se protéger garde la protection");
				SpellCaster.release(a, true);
				helper.assertTrue(Colosseum.cooldownLeft(a, spell("mana_bulwark")) == 40, "Un sort interrompu mais déjà lancé se recharge : " + Colosseum.cooldownLeft(a, spell("mana_bulwark")));
				helper.assertTrue(SpellCaster.press(a, shot) && !Colosseum.isProtected(a), "Attaquer lève la protection");
				helper.assertFalse(SpellCaster.press(a, shot), "Pas deux tirs dans le même tick");
				a.getInventory().setSelectedSlot(4);
				helper.assertFalse(SpellCaster.press(a, wave), "Rien sans le bâton du Colisée");
				a.getInventory().setSelectedSlot(0);
			})
			.thenExecuteAfter(ArenaRules.SHOT_GAP_TICKS, () -> helper.assertTrue(SpellCaster.press(a, shot), "Deuxième tir de la rafale"))
			.thenExecuteAfter(ArenaRules.SHOT_GAP_TICKS, () -> {
				helper.assertTrue(SpellCaster.press(a, shot), "Troisième tir de la rafale");
				helper.assertTrue(Colosseum.cooldownLeft(a, shot) == 40 && !SpellCaster.press(a, shot), "Rafale finie : 2 s, " + Colosseum.cooldownLeft(a, shot));
				helper.assertTrue(SpellCaster.press(a, wave), "Les autres sorts restent prêts");
				SpellCaster.release(a, true);
				helper.assertTrue(Colosseum.cooldownLeft(a, wave) == 0, "Annulé avant de partir : pas de recharge");
				helper.assertTrue(SpellCaster.press(a, ultimate), "Le sort ultime part");
			})
			.thenExecuteAfter(41, () -> {
				helper.assertTrue(Colosseum.cooldownLeft(a, shot) == 0 && Colosseum.cooldownLeft(a, spell("mana_bulwark")) == 0, "Tier 1 prêt après 2 s");
				// Il part en plein sort ultime, puis revient.
				helper.assertTrue(SpellCaster.isActive(a) && Colosseum.leave(a), "Départ pendant le sort ultime");
			})
			.thenExecuteAfter(3, () -> {
				helper.assertTrue(Colosseum.join(a), "Retour");
				int left = Colosseum.cooldownLeft(a, ultimate);
				helper.assertTrue(left > 1190 && !SpellCaster.press(a, ultimate), "Partir ne recharge pas un sort ultime : " + left);
				SpellCaster.release(a, true);
				helper.assertTrue(SpellCaster.press(a, shot), "Un seul tir, puis plus rien");
				late[0] = player(helper);
				helper.assertTrue(Colosseum.join(late[0]) && Colosseum.openChoice(late[0]), "Arrivé en cours de partie : il choisit dans la loge");
				helper.assertTrue(late[0].getY() > ColosseumPlan.FLOOR + 8 && Colosseum.isProtected(late[0]), "Dans la loge, protégé");
				pick(late[0], "ember");
			})
			.thenExecuteAfter(ArenaRules.BURST_TICKS + 2, () -> {
				int left = Colosseum.cooldownLeft(a, shot);
				helper.assertTrue(left > 30 && left <= 40, "Rafale abandonnée : la recharge démarre ensuite, " + left);
				helper.assertTrue(ColosseumPlan.depth(late[0].getX(), late[0].getZ()) < 0 && !Colosseum.openChoice(late[0]), "Prêt : il entre tout de suite");
			})
			.thenExecuteAfter(ArenaRules.SHIELD_TICKS + 5, () -> {
				// Touché par b, puis mort d'une chute : l'élimination est pour b.
				a.setInvulnerableTime(0);
				a.getAbilities().invulnerable = false;
				Colosseum.hurtBy(spell("ember"), () -> a.hurtServer(a.level(), a.level().damageSources().indirectMagic(b, b), 5F));
				helper.assertFalse(ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(a, a.level().damageSources().fall(), 100F), "Mort refusée");
				helper.assertTrue(Colosseum.scores().getFirst().getString().contains(b.getScoreboardName()), "La chute compte pour b : " + Colosseum.scores().getFirst().getString());
			})
			.thenExecuteAfter(ArenaRules.RESPAWN_TICKS + 5, () -> {
				helper.assertTrue(a.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && Colosseum.cooldownLeft(a, shot) == 0, "Réapparu, tier 1 prêt");
				helper.assertTrue(Colosseum.cooldownLeft(a, ultimate) > 900, "Mourir ne recharge pas un sort ultime : " + Colosseum.cooldownLeft(a, ultimate));
				Colosseum.stop(server);
				helper.assertFalse(Colosseum.staffReady(a), "Le bâton ne marche pas hors d'une partie");
				server.getPlayerList().remove(a);
				server.getPlayerList().remove(b);
				server.getPlayerList().remove(late[0]);
			})
			.thenSucceed();
	}

	/** Déclarés dès le démarrage, sinon le premier monde rejoint ne reçoit jamais la liste des sorts, et les affaires gardées ne se relisent pas. */
	@GameTest
	public void attachmentsRegisteredEarly(GameTestHelper helper) {
		helper.assertTrue(EarlyAttachments.synced.contains(Arcanum.id("loadout")) && EarlyAttachments.synced.contains(Arcanum.id("mana")),
			"Déclaré au démarrage : " + EarlyAttachments.synced);
		helper.assertTrue(EarlyAttachments.stash, "Les affaires des joueurs doivent être déclarées au démarrage");
		helper.succeed();
	}

	/** Les sorts choisis doivent arriver chez le joueur, après l'entrée dans l'arène aussi : on lit ce que le serveur lui envoie. */
	@GameTest(maxTicks = 6000, environment = "arcanum:arena_12")
	public void pvpSpellsReachClient(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerPlayer a = player(helper);
		io.netty.channel.embedded.EmbeddedChannel wire;
		try {
			var key = Class.forName("net.fabricmc.fabric.impl.attachment.sync.AttachmentSync").getDeclaredField("SUPPORTED_ATTACHMENTS_KEY");
			key.setAccessible(true);
			@SuppressWarnings("unchecked")
			var supported = (net.fabricmc.fabric.api.networking.v1.context.PacketContext.Key<java.util.Set<net.minecraft.resources.Identifier>>) key.get(null);
			a.connection.getPacketContext().set(supported, java.util.Set.of(Arcanum.id("loadout"), Arcanum.id("mana")));
			var connection = net.minecraft.server.network.ServerCommonPacketListenerImpl.class.getDeclaredField("connection");
			connection.setAccessible(true);
			var channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
			channel.setAccessible(true);
			wire = (io.netty.channel.embedded.EmbeddedChannel) channel.get(connection.get(a.connection));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, 10), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> built(helper, () -> Colosseum.fights(a)))
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(sent(wire).equals(List.of("respawn", "loadout")), "Entrée : la liste doit repartir après le changement de monde");
				pick(a, "sunpiercer");
			})
			.thenExecuteAfter(2, () -> {
				helper.assertTrue(sent(wire).contains("loadout"), "Le choix doit arriver chez le joueur");
				Colosseum.chooseSpells(a, List.of(), true);
			})
			.thenExecuteAfter(ArenaRules.PREP_TICKS, () -> {
				helper.assertTrue(sent(wire).contains("loadout"), "Les sorts tirés au hasard doivent arriver chez le joueur");
				helper.assertTrue(a.getAttached(Loadout.DATA).slots().size() == ArenaRules.staffs(), "11 sorts");
				Colosseum.stop(server);
				server.getPlayerList().remove(a);
			})
			.thenSucceed();
	}

	/** Envoyé depuis la dernière fois : le changement de monde, puis les listes de sorts qui l'ont suivi (sans doublons). */
	private static List<String> sent(io.netty.channel.embedded.EmbeddedChannel wire) {
		wire.flush();
		List<String> out = new ArrayList<>();
		for (Object o = wire.outboundMessages().poll(); o != null; o = wire.outboundMessages().poll()) {
			if (o instanceof net.minecraft.network.protocol.game.ClientboundRespawnPacket) {
				out.clear();
				out.add("respawn");
			} else if (o instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket c && c.payload().toString().contains("identifier=arcanum:loadout")
					&& !out.contains("loadout")) {
				out.add("loadout");
			}
		}
		return out;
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

	@GameTest(maxTicks = 20000, environment = "arcanum:arena_13")
	public void repairCosmicGoal(GameTestHelper helper) {
		repaired(helper, "cosmic_goal", 30, 2000);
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
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, 10), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> built(helper, () -> Colosseum.fights(a)))
			.thenExecute(() -> pick(a, id))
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
				helper.assertTrue(worst[0] >= least && !SpellCaster.isActive(a) && ArenaMaps.COLOSSEUM.repair.idle() && damage(arena) == 0,
					id + " : au plus " + worst[0] + " blocs abîmés, réparation en attente");
			})
			.thenExecuteAfter(100, () -> {
				helper.assertTrue(damage(arena) == 0, id + " : l'arène s'abîme encore après la réparation (" + damage(arena) + " blocs)");
				helper.assertTrue(arena.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.item.ItemEntity.class),
					e -> true).isEmpty(), id + " : objets au sol");
				Arcanum.LOGGER.info("[colisée] {} : {} blocs abîmés, tous réparés", id, worst[0]);
				Colosseum.stop(server);
				worst[0] = (int) ArenaMaps.COLOSSEUM.repair.fixed();
				a.snapTo(helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
			})
			// Tronçons déchargés puis rechargés : la partie suivante s'ouvre sur une arène intacte.
			.thenExecuteAfter(200, () -> helper.assertTrue(Colosseum.start(server, 10), "Deuxième partie"))
			.thenWaitUntil(() -> built(helper, () -> Colosseum.fights(a)))
			.thenExecuteAfter(20, () -> {
				helper.assertTrue(ArenaMaps.COLOSSEUM.repair.fixed() == worst[0] && damage(arena) == 0,
					id + " : le sort abîme encore l'arène à la partie suivante (" + (ArenaMaps.COLOSSEUM.repair.fixed() - worst[0]) + " blocs)");
				Colosseum.stop(server);
				server.getPlayerList().remove(a);
			})
			.thenSucceed();
	}

	/** Regard qu'il faut pendant l'appui : vers le soleil, vers la lune, ou devant soi. */
	static void look(ServerPlayer a, String id) {
		Vec3 to = id.equals("stolen_sun") ? com.tsukanix.arcanum.spell.impl.SkyAim.sun(a.level())
			: id.equals("stolen_moon") ? com.tsukanix.arcanum.spell.impl.SkyAim.moon(a.level()) : new Vec3(0, -0.35, -1).normalize();
		a.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
		a.setXRot((float) -Math.toDegrees(Math.asin(to.y)));
	}

	/** Blocs de l'arène différents du plan. */
	private static int damage(ServerLevel arena) {
		return ColosseumPlan.chunks().stream().mapToInt(p -> {
			var chunk = arena.getChunkSource().getChunkNow(p.x(), p.z());
			return chunk == null ? 0 : ArenaMaps.COLOSSEUM.repair.differences(chunk, Integer.MAX_VALUE).size();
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
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, 10), "La partie doit se préparer");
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
				helper.assertTrue(Colosseum.cooldownLeft(b, SpellRegistry.get(Arcanum.id("stolen_moon"))) == 0, "Refusé par le ciel : le sort n'est pas perdu");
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
