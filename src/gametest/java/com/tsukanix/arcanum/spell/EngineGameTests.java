package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.BlockDebris;
import com.tsukanix.arcanum.fx.Fx;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.mana.Mana;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/** Tests du moteur : mana, cooldowns, robustesse, SpellWorldEdits, SpellBudget, EntityHold, canAffect, commandes. */
public class EngineGameTests {
	// ---------- Mana ----------

	@GameTest(maxTicks = 100)
	public void manaSpendAndRegen(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		Mana.setInfinite(player, false);
		Mana.set(player, 50);
		helper.assertTrue(Mana.trySpend(player, 30), "30 sur 50 doit passer");
		helper.assertValueEqual(Mana.get(player).current(), 20f, "mana après dépense");
		helper.assertFalse(Mana.trySpend(player, 30), "30 sur 20 doit être refusé");
		helper.assertValueEqual(Mana.get(player).current(), 20f, "mana après refus (rien dépensé)");
		Mana.set(player, 500);
		helper.assertValueEqual(Mana.get(player).current(), 100f, "mana plafonnée au max");
		Mana.set(player, 20);
		Mana.trySpend(player, 1);
		helper.runAfterDelay(60, () -> {
			float now = Mana.get(player).current();
			GameTestSupport.remove(helper, player);
			helper.assertTrue(now > 19 && now <= 100, "la mana doit remonter après 1 s sans dépense (valeur : " + now + ")");
			helper.succeed();
		});
	}

	// ---------- Moteur de lancement ----------

	@GameTest
	public void cooldownBlocksRecast(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		Spell spell = new Spell(Arcanum.id("gametest_cooldown")) {
			@Override
			public SpellStats stats() {
				return SpellStats.tap(5, 100, 8);
			}
		};
		// Recharges coupées par défaut (vague 6) : on les active le temps de ce test (même tick, sans effet sur les autres).
		boolean before = SpellCaster.cooldownsEnabled();
		SpellCaster.setCooldownsEnabled(true);
		try {
			helper.assertTrue(SpellCaster.castInstant(player, spell), "premier lancement");
			helper.assertTrue(SpellCaster.cooldownLeft(player, spell) > 0, "cooldown après lancement");
			helper.assertFalse(SpellCaster.press(player, spell), "relance refusée pendant le cooldown");
		} finally {
			SpellCaster.setCooldownsEnabled(before);
			SpellCaster.clearCooldowns(player);
			GameTestSupport.remove(helper, player);
		}
		helper.succeed();
	}

	/** Vague 6 : sans recharge, un sort se relance tout de suite. */
	@GameTest
	public void noCooldownByDefault(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		Spell spell = new Spell(Arcanum.id("gametest_nocooldown")) {
			@Override
			public SpellStats stats() {
				return SpellStats.tap(5, 100, 8);
			}
		};
		helper.assertTrue(SpellCaster.castInstant(player, spell), "premier lancement");
		helper.assertValueEqual(SpellCaster.cooldownLeft(player, spell), 0L, "aucune recharge");
		helper.assertTrue(SpellCaster.castInstant(player, spell), "relance immédiate");
		GameTestSupport.remove(helper, player);
		helper.succeed();
	}

	/** Vague 6 : en créatif, les sorts ne coûtent rien et la mana remonte à 100 %. */
	@GameTest
	public void creativeKeepsFullMana(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		Mana.setInfinite(player, false);
		// Le joueur de test annonce toujours « créatif » mais a les pouvoirs de la survie : on lui donne ceux du créatif.
		player.getAbilities().instabuild = true;
		Mana.set(player, 10);
		helper.assertTrue(Mana.has(player, 50), "créatif : assez de mana");
		helper.assertTrue(Mana.trySpend(player, 50), "créatif : dépense acceptée");
		helper.runAfterDelay(6, () -> {
			helper.assertValueEqual(Mana.get(player).current(), Mana.get(player).max(), "créatif : mana à 100 %");
			GameTestSupport.remove(helper, player);
			helper.succeed();
		});
	}

	/** Un sort TAP sans keepAlive se termine dans le même appel ; un seul sort actif à la fois. */
	@GameTest
	public void tapEndsAtOnceAndOneSpellAtATime(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		Spell tap = new Spell(Arcanum.id("gametest_tap")) {
		};
		helper.assertTrue(SpellCaster.press(player, tap), "lancement TAP");
		helper.assertFalse(SpellCaster.isActive(player), "TAP terminé tout de suite");

		Spell lasting = new Spell(Arcanum.id("gametest_lasting")) {
			@Override
			public void onPress(SpellContext ctx) {
				ctx.keepAlive();
			}
		};
		helper.assertTrue(SpellCaster.press(player, lasting), "lancement d'un sort qui dure");
		helper.assertFalse(SpellCaster.press(player, tap), "deuxième sort refusé pendant le premier");
		SpellCaster.release(player, true);
		helper.assertFalse(SpellCaster.isActive(player), "annulé");
		GameTestSupport.remove(helper, player);
		helper.succeed();
	}

	/** Une exception dans un sort arrête le sort, appelle onEnd, et le serveur continue. */
	@GameTest(maxTicks = 40)
	public void crashingSpellIsIsolated(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		boolean[] ended = {false};
		Spell spell = new Spell(Arcanum.id("gametest_crash")) {
			@Override
			public void onPress(SpellContext ctx) {
				ctx.keepAlive();
			}

			@Override
			public void onTick(SpellContext ctx) {
				if (ctx.activeTicks() == 3) {
					throw new IllegalStateException("exception volontaire (test automatique)");
				}
			}

			@Override
			public void onEnd(SpellContext ctx, EndReason reason) {
				ended[0] = true;
			}
		};
		int before = SpellCaster.errorCount(spell.id());
		helper.assertTrue(SpellCaster.press(player, spell), "lancement");
		helper.runAfterDelay(10, () -> {
			helper.assertFalse(SpellCaster.isActive(player), "le sort doit être arrêté");
			helper.assertValueEqual(SpellCaster.errorCount(spell.id()), before + 1, "exceptions comptées");
			helper.assertTrue(ended[0], "onEnd doit être appelé après l'exception");
			GameTestSupport.remove(helper, player);
			helper.succeed();
		});
	}

	// ---------- SpellWorldEdits ----------

	@GameTest
	public void worldEditsRespectRules(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		SpellWorldEdits edits = new SpellWorldEdits(player);
		BlockPos stone = helper.absolutePos(new BlockPos(1, 1, 1));
		BlockPos bedrock = helper.absolutePos(new BlockPos(2, 1, 1));
		BlockPos obsidian = helper.absolutePos(new BlockPos(3, 1, 1));
		BlockPos chest = helper.absolutePos(new BlockPos(4, 1, 1));
		BlockPos ironBlock = helper.absolutePos(new BlockPos(5, 1, 1));
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
		helper.setBlock(new BlockPos(2, 1, 1), Blocks.BEDROCK);
		helper.setBlock(new BlockPos(3, 1, 1), Blocks.OBSIDIAN);
		helper.setBlock(new BlockPos(4, 1, 1), Blocks.CHEST);
		helper.setBlock(new BlockPos(5, 1, 1), Blocks.IRON_BLOCK);

		helper.assertTrue(edits.destroy(stone), "la pierre peut être détruite");
		helper.assertFalse(edits.destroy(bedrock), "liste noire : bedrock");
		helper.assertFalse(edits.destroy(obsidian), "liste noire : obsidienne");
		helper.assertFalse(edits.destroy(chest), "bloc avec contenu (coffre) protégé");
		helper.assertFalse(edits.canEdit(ironBlock, 3), "dureté 5 > max 3");
		helper.assertTrue(edits.canEdit(ironBlock), "dureté 5 <= max par défaut");
		helper.assertTrue(helper.getLevel().getBlockState(stone).isAir(), "pierre détruite");
		helper.assertTrue(helper.getLevel().getBlockState(bedrock).is(Blocks.BEDROCK), "bedrock intacte");

		helper.assertFalse(edits.canEdit(new BlockPos(stone.getX(), helper.getLevel().getMaxY() + 10, stone.getZ())), "hors du monde");
		GameTestSupport.remove(helper, player);
		helper.succeed();
	}

	@GameTest
	public void journalRewindRestoresBlocks(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		SpellWorldEdits edits = new SpellWorldEdits(player);
		BlockPos rel = new BlockPos(3, 1, 3);
		BlockPos pos = helper.absolutePos(rel);
		helper.setBlock(rel, Blocks.COBBLESTONE);
		helper.assertTrue(edits.destroy(pos), "destruction");
		int restored = SpellWorldEdits.rewind(helper.getLevel(), Vec3.atCenterOf(pos), 1.5, 10);
		helper.assertValueEqual(restored, 1, "blocs restaurés");
		helper.assertBlockPresent(Blocks.COBBLESTONE, rel);

		// take() n'est pas rembobiné : le bloc « pris » existe déjà ailleurs (sinon duplication).
		helper.assertTrue(edits.take(pos, 5) != null, "take");
		helper.assertValueEqual(SpellWorldEdits.rewind(helper.getLevel(), Vec3.atCenterOf(pos), 1.5, 10), 0, "take() pas rembobiné");
		GameTestSupport.remove(helper, player);
		helper.succeed();
	}

	// ---------- SpellBudget ----------

	/** Au-delà de 256 blocs dans le même tick, le reste passe par la file et est appliqué ensuite. */
	@GameTest(maxTicks = 40)
	public void budgetQueuesOverflow(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		SpellWorldEdits edits = new SpellWorldEdits(player);
		int total = 0;
		for (int x = 0; x < 10; x++) {
			for (int y = 1; y <= 3; y++) {
				for (int z = 0; z < 10; z++) {
					helper.setBlock(new BlockPos(x, y, z), Blocks.DIRT);
					total++;
				}
			}
		}
		int immediate = 0;
		BlockPos queued = null;
		for (int x = 0; x < 10; x++) {
			for (int y = 1; y <= 3; y++) {
				for (int z = 0; z < 10; z++) {
					BlockPos p = helper.absolutePos(new BlockPos(x, y, z));
					helper.assertTrue(edits.destroy(p), "destroy accepté (immédiat ou en file)");
					if (helper.getLevel().getBlockState(p).isAir()) {
						immediate++;
					} else {
						queued = p;
					}
				}
			}
		}
		helper.assertValueEqual(total, 300, "blocs posés");
		helper.assertValueEqual(immediate, SpellBudget.PLAYER_BLOCKS_PER_TICK, "blocs appliqués tout de suite");
		helper.assertTrue(queued != null, "il reste des blocs en file");
		// Un bloc en file ne peut pas être « pris » une deuxième fois (duplication).
		helper.assertTrue(edits.take(queued, 5) == null, "bloc en file : take() refusé");
		helper.runAfterDelay(3, () -> {
			for (int x = 0; x < 10; x++) {
				for (int y = 1; y <= 3; y++) {
					for (int z = 0; z < 10; z++) {
						helper.assertBlockNotPresent(Blocks.DIRT, new BlockPos(x, y, z));
					}
				}
			}
			GameTestSupport.remove(helper, player);
			helper.succeed();
		});
	}

	// ---------- EntityHold ----------

	@GameTest
	public void entityHoldRestoresOnlyWhatItChanged(GameTestHelper helper) {
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(2, 1, 2));
		Pig mapPig = helper.spawn(EntityTypes.PIG, new BlockPos(5, 1, 5));
		mapPig.setNoAi(true); // cochon d'une carte d'aventure : déjà sans IA

		EntityHold.freezeAi(pig);
		EntityHold.noGravity(pig);
		EntityHold.hide(pig);
		EntityHold.freezeAi(mapPig);
		helper.assertTrue(pig.isNoAi() && pig.isNoGravity() && pig.isInvisible(), "effets posés");

		EntityHold.release(pig);
		EntityHold.release(mapPig);
		helper.assertFalse(pig.isNoAi() || pig.isNoGravity() || pig.isInvisible(), "effets retirés");
		helper.assertTrue(pig.entityTags().stream().noneMatch(t -> t.startsWith("arcanum.hold")), "tags retirés");
		helper.assertTrue(mapPig.isNoAi(), "un mob déjà sans IA le reste");

		ServerPlayer player = GameTestSupport.player(helper);
		EntityHold.noGravity(player);
		helper.assertFalse(player.isNoGravity(), "jamais de « sans gravité » sur un joueur (sauvegardé à la déconnexion)");
		GameTestSupport.remove(helper, player);
		helper.succeed();
	}

	// ---------- canAffect (JcJ) ----------

	@GameTest
	public void canAffectRespectsPvpRule(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		ServerPlayer caster = GameTestSupport.player(helper);
		ServerPlayer other = GameTestSupport.player(helper, new Vec3(1.5, 1, 1.5), 0);
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(6, 1, 6));
		Spell spell = new Spell(Arcanum.id("gametest_affect")) {
			@Override
			public void onPress(SpellContext ctx) {
				ctx.keepAlive();
			}
		};
		helper.assertTrue(SpellCaster.press(caster, spell), "lancement");
		SpellContext ctx = SpellCaster.active(caster);
		boolean pvpBefore = level.getGameRules().get(GameRules.PVP);
		try {
			helper.assertFalse(ctx.canAffect(caster), "jamais le lanceur lui-même");
			helper.assertTrue(ctx.canAffect(pig), "un cochon");
			level.getGameRules().set(GameRules.PVP, false, server);
			helper.assertFalse(ctx.canAffect(other), "JcJ désactivé : pas d'effet sur un autre joueur");
			level.getGameRules().set(GameRules.PVP, true, server);
			helper.assertTrue(ctx.canAffect(other), "JcJ activé : effet sur un autre joueur");
			pig.discard();
			helper.assertFalse(ctx.canAffect(pig), "entité retirée");
		} finally {
			level.getGameRules().set(GameRules.PVP, pvpBefore, server);
			SpellCaster.release(caster, true);
			GameTestSupport.remove(helper, caster);
			GameTestSupport.remove(helper, other);
		}
		helper.succeed();
	}

	/** ctx.damage applique le multiplicateur unique (×2,5, vague 5) : 2 de base → 5 PV. */
	@GameTest
	public void damageUsesMultiplier(GameTestHelper helper) {
		ServerPlayer caster = GameTestSupport.player(helper);
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(5, 1, 5));
		Spell spell = new Spell(Arcanum.id("gametest_damage")) {
			@Override
			public void onPress(SpellContext ctx) {
				ctx.keepAlive();
			}
		};
		helper.assertTrue(SpellCaster.press(caster, spell), "lancement");
		SpellContext ctx = SpellCaster.active(caster);
		try {
			float before = pig.getHealth();
			helper.assertTrue(ctx.damage(pig, 2F), "dégâts appliqués");
			helper.assertValueEqual(before - pig.getHealth(), 2F * SpellDamage.multiplier(), "PV perdus");
			helper.assertValueEqual(SpellDamage.multiplier(), 2.5F, "multiplicateur par défaut");
		} finally {
			SpellCaster.release(caster, true);
			GameTestSupport.remove(helper, caster);
			pig.discard();
		}
		helper.succeed();
	}

	// ---------- Commandes ----------

	/** Les commandes sont enregistrées, s'exécutent, et l'arbre envoyé aux clients se construit (#33, #34). */
	@GameTest
	public void commandsWork(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerPlayer player = GameTestSupport.player(helper);
		Mana.setInfinite(player, false);
		var source = server.createCommandSourceStack(helper.getLevel()).withEntity(player).withSuppressedOutput();
		server.getCommands().performPrefixedCommand(source, "arcanum mana set 42");
		helper.assertValueEqual(Mana.get(player).current(), 42f, "mana après /arcanum mana set 42 (sinon /arcanum n'est pas enregistrée : voir le log)");
		server.getCommands().performPrefixedCommand(source, "arcanum mana empty");
		helper.assertValueEqual(Mana.get(player).current(), 0f, "mana après /arcanum mana empty");
		// Construit et envoie l'arbre des commandes au client (types d'arguments et suggestions 26.4).
		server.getCommands().sendCommands(player);
		GameTestSupport.remove(helper, player);
		helper.succeed();
	}

	// ---------- Effets (cercles magiques, débris) : #37 ----------

	/** Les effets se créent, respectent le plafond par sort, se referment et disparaissent tous à la fermeture. */
	@GameTest(maxTicks = 100)
	public void fxScopeCleansUp(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		FxScope scope = new FxScope(level, null);
		Vec3 center = helper.absoluteVec(new Vec3(4, 3, 4));
		MagicCircle circle = scope.groundCircle(center, 2F, 0xA040FF);
		BlockDebris orbit = scope.debrisOrbit(Blocks.STONE.defaultBlockState(), center, 2, 1, 12F, 0.5F);
		BlockDebris thrown = scope.debrisThrown(Blocks.DIRT.defaultBlockState(), center, new Vec3(0.1, 0.4, 0), 40, 0.6F);
		BlockDebris fly = scope.debrisTo(Blocks.SAND.defaultBlockState(), center, center.add(0, 3, 0), 20, 0.5F).shrink();
		helper.assertTrue(circle != null && orbit != null && thrown != null && fly != null, "création des effets");
		helper.assertValueEqual(scope.entityCount(), 6, "entités (3 couches + 3 débris)");
		// Plafond par sort : on ne peut pas dépasser Fx.MAX_PER_SCOPE.
		while (scope.groundCircle(center, 1F, 0xFFFFFF) != null) {
			helper.assertTrue(scope.entityCount() <= Fx.MAX_PER_SCOPE, "plafond par sort dépassé");
		}
		helper.assertTrue(scope.entityCount() <= Fx.MAX_PER_SCOPE, "plafond par sort");
		helper.runAfterDelay(10, () -> {
			helper.assertFalse(circle.isRemoved(), "le cercle vit tant que le sort vit");
			scope.close();
			helper.assertTrue(scope.groundCircle(center, 1F, 0xFFFFFF) == null, "plus de création après la fermeture");
		});
		helper.runAfterDelay(70, () -> {
			helper.assertValueEqual(scope.entityCount(), 0, "entités d'effet après fermeture");
			helper.assertTrue(circle.isRemoved() && orbit.isRemoved() && thrown.isRemoved() && fly.isRemoved(), "effets supprimés");
			helper.succeed();
		});
	}

	/** Une entité d'effet qui n'appartient à aucun effet vivant (reste d'un arrêt brutal) est supprimée. */
	@GameTest(maxTicks = 20)
	public void orphanFxEntityIsRemoved(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Display.ItemDisplay stray = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		Vec3 at = helper.absoluteVec(new Vec3(2, 2, 2));
		stray.setPos(at.x, at.y, at.z);
		stray.addTag(Fx.TAG);
		level.addFreshEntity(stray);
		Display.ItemDisplay normal = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		normal.setPos(at.x, at.y, at.z);
		level.addFreshEntity(normal);
		helper.runAfterDelay(3, () -> {
			helper.assertTrue(stray.isRemoved(), "entité d'effet orpheline supprimée");
			helper.assertFalse(normal.isRemoved(), "une entité d'affichage d'un autre mod n'est pas touchée");
			normal.discard();
			helper.succeed();
		});
	}
}
