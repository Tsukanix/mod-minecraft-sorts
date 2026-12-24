package com.tsukanix.arcanum.arena;

import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** La salle d'entraînement, d'une entrée à la sortie. */
public class TrainingGameTests {
	private static TrainingDummy dummy(TrainingDummy.Kind kind) {
		return Training.dummies().stream().filter(d -> d.kind == kind).findFirst().orElseThrow();
	}

	@GameTest(maxTicks = 6000, environment = "arcanum:training")
	public void trainingRoom(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel room = ArenaMaps.TRAINING.level(server);
		helper.assertTrue(room != null, "La dimension de la salle doit exister");
		ServerPlayer p = ArenaGameTests.rich(helper);
		String before = ArenaGameTests.state(p);
		BlockPos home = ArenaMaps.TRAINING.plan.home();
		BlockPos hole = new BlockPos(3, TrainingPlan.FLOOR - 1, 3);
		helper.assertTrue(Training.enter(p), "La salle doit s'ouvrir");
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Training.has(p)))
			.thenExecute(() -> {
				helper.assertTrue(p.level() == room && p.position().distanceTo(Vec3.atBottomCenterOf(home)) < 1, "Au départ : " + p.position());
				helper.assertTrue(p.getMainHandItem().is(ModItems.STAFF) && ArchmageArmor.wearsFullSet(p), "Bâton et armure d'archimage");
				helper.assertFalse(Training.enter(p), "On n'entre pas deux fois");
				helper.assertTrue(room.getBlockState(home.below()) == ArenaMaps.TRAINING.plan.at(home.getX(), home.getY() - 1, home.getZ())
					&& !room.getBlockState(home.below()).isAir(), "Le sol suit le plan");
				room.setBlock(hole, Blocks.AIR.defaultBlockState(), 3);
				var body = dummy(TrainingDummy.Kind.PVP).body;
				p.teleportTo(room, body.getX(), body.getY(), body.getZ() + 5, Set.of(), 180F, 5F, true);
				p.hasChangedDimension();
				p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
			})
			.thenExecuteAfter(2, () -> helper.assertTrue(SpellCaster.press(p, SpellRegistry.get(Arcanum.id("ember"))), "Le sort part"))
			.thenExecuteAfter(26, () -> SpellCaster.release(p, false))
			.thenWaitUntil(() -> helper.assertTrue(Training.best(p) > 0 && Training.lines() > 0, "Le coup est compté : joueur " + p.position() + " " + p.getXRot() + " " + p.getYRot() + " mode " + p.gameMode.getGameModeForPlayer() + ", cible " + dummy(TrainingDummy.Kind.PVP).body.position() + " vie " + dummy(TrainingDummy.Kind.PVP).body.getHealth() + " retirée " + dummy(TrainingDummy.Kind.PVP).body.isRemoved() + " actif " + SpellCaster.isActive(p) + " lignes " + Training.lines() + " best " + Training.best(p)))
			.thenExecute(() -> {
				float cap = ArenaRules.HEALTH * ArenaDamage.TABLE.get("ember").percent() / 100;
				helper.assertTrue(Training.best(p) <= cap + 0.1F, "Mannequin PVP : plafond du Colisée " + cap + ", reçu " + Training.best(p));
				AABB around = dummy(TrainingDummy.Kind.PVP).body.getBoundingBox().inflate(4);
				helper.assertFalse(room.getEntitiesOfClass(Display.TextDisplay.class, around).isEmpty(), "Les dégâts s'affichent");
				var world = dummy(TrainingDummy.Kind.WORLD).body;
				world.hurtServer(room, room.damageSources().indirectMagic(p, p), 5000);
				helper.assertTrue(world.isAlive(), "Un mannequin ne meurt pas");
				p.hurtServer(room, room.damageSources().genericKill(), 5000);
				helper.assertTrue(p.isAlive() && p.position().distanceTo(Vec3.atBottomCenterOf(home)) < 1, "On n'y meurt pas : " + p.position());
			})
			.thenExecuteAfter(3, () -> {
				var world = dummy(TrainingDummy.Kind.WORLD).body;
				helper.assertTrue(world.getHealth() == world.getMaxHealth(), "Le mannequin se relève");
				var attacker = dummy(TrainingDummy.Kind.ATTACKER).body;
				p.teleportTo(room, attacker.getX(), attacker.getY(), attacker.getZ() + 8, Set.of(), 180F, 0F, true);
				p.hasChangedDimension();
				p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
				p.setHealth(p.getMaxHealth());
				Training.attacks(true);
			})
			.thenWaitUntil(() -> helper.assertTrue(p.getHealth() < p.getMaxHealth(), "L'attaquant touche"))
			.thenExecute(() -> p.setHealth(p.getMaxHealth()))
			.thenWaitUntil(() -> helper.assertTrue(Training.strikesIn() == 4, "Avant le coup suivant"))
			.thenExecute(() -> com.tsukanix.arcanum.combat.Defense.raise(p))
			.thenWaitUntil(() -> helper.assertTrue(Training.strikesIn() > 40, "Le coup tombe"))
			.thenExecute(() -> {
				var attacker = dummy(TrainingDummy.Kind.ATTACKER).body;
				helper.assertTrue(p.getHealth() == p.getMaxHealth() && attacker.getHealth() < attacker.getMaxHealth(),
					"Parade : rien reçu, et le coup est renvoyé (" + p.getHealth() + ", " + attacker.getHealth() + ")");
				com.tsukanix.arcanum.combat.Defense.lower(p);
			})
			.thenWaitUntil(() -> helper.assertTrue(Training.strikesIn() == 4, "Avant le coup suivant"))
			.thenExecute(() -> {
				var attacker = dummy(TrainingDummy.Kind.ATTACKER).body;
				p.teleportTo(room, attacker.getX(), attacker.getY(), attacker.getZ() + 8, Set.of(), 180F, 0F, true);
				helper.assertTrue(com.tsukanix.arcanum.combat.Defense.dodge(p), "L'esquive part");
			})
			.thenWaitUntil(() -> helper.assertTrue(Training.strikesIn() > 40, "Le coup tombe"))
			.thenExecute(() -> helper.assertTrue(p.getHealth() == p.getMaxHealth(), "Esquive : rien reçu " + p.getHealth()))
			.thenWaitUntil(() -> helper.assertTrue(room.getBlockState(hole) == ArenaMaps.TRAINING.plan.at(hole.getX(), hole.getY(), hole.getZ()), "Le sol se répare"))
			.thenExecute(() -> {
				helper.assertTrue(Training.leave(p), "On peut sortir");
				ArenaGameTests.same(helper, before, p, "Sortie de la salle");
				helper.assertTrue(Training.dummies().isEmpty() && !Training.has(p), "La salle est rangée");
				server.getPlayerList().remove(p);
			})
			.thenSucceed();
	}
}
