package com.tsukanix.arcanum.raid;

import java.util.Set;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.arena.ArenaGameTests;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Les points faibles des gardiens : où ils sont, ce qu'ils rapportent, et comment une arme y coupe une attaque. */
public final class RaidWeakPointGameTests {
	private static final int BEGIN = Raid.PAUSE_TICKS + 25;
	private static final float LIFE = 5000;
	private static final float BLOW = 20;

	/** Un gardien immobile, qui peut préparer une attaque sans fin. */
	private static final class Still extends RaidBrain {
		boolean armoured;
		boolean pushed;

		Still(RaidCreature body, Raid raid) {
			super(body, raid);
		}

		@Override
		protected void idle() {
		}

		@Override
		protected boolean exposed() {
			return !armoured;
		}

		@Override
		protected boolean usefulAtFloor() {
			return pushed;
		}

		void prepare() {
			start(new Move("attente", 100000, true, t -> {
			}));
		}
	}

	private static void raid(GameTestHelper helper, ServerPlayer p, String id) {
		MinecraftServer server = helper.getLevel().getServer();
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions(id, RaidOptions.Variant.BOSS, RaidOptions.Difficulty.NORMAL), java.util.List.of(p));
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
	}

	private static void look(ServerPlayer p, Vec3 from, Vec3 at) {
		p.teleportTo(p.level(), from.x, from.y - p.getEyeHeight(), from.z, Set.of(), 0F, 0F, true);
		Vec3 way = at.subtract(p.getEyePosition()).normalize();
		p.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
		p.setYHeadRot(p.getYRot());
		p.setXRot((float) -Math.toDegrees(Math.asin(way.y)));
	}

	/** Vrais dégâts reçus d'un coup de cette force. */
	private static float hit(RaidCreature c, ServerPlayer by) {
		float before = c.getHealth();
		c.hurtServer(by.level(), by.level().damageSources().playerAttack(by), BLOW);
		return (before - c.getHealth()) * c.whole() / c.getMaxHealth();
	}

	private static void near(GameTestHelper helper, float wanted, float got, String what) {
		helper.assertTrue(Math.abs(wanted - got) < 0.2F, what + " : " + got + " au lieu de " + wanted);
	}

	/** Le cristal rapporte plus à une arme qu'à la magie, seulement s'il est visé, par son bon côté, et quand il se montre. */
	@GameTest(maxTicks = 6000, environment = "arcanum:raid_weak_1")
	public void crystalPaysAndCuts(GameTestHelper helper) {
		ServerPlayer p = Guests.survival(Guests.leaving(helper, ArenaGameTests.player(helper)));
		raid(helper, p, "colosseum");
		RaidCreature[] c = new RaidCreature[1];
		Still[] brain = new Still[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(p) != null))
			.thenExecuteAfter(BEGIN, () -> {
				Raid raid = Raids.of(p);
				c[0] = raid.spawn("champion", Vec3.atBottomCenterOf(raid.map().plan.stage()).add(6, 0, 6), LIFE, true, 1.8, (b, r) -> brain[0] = new Still(b, r));
				c[0].setNoGravity(true);
			})
			.thenExecuteAfter(3, () -> {
				WeakPoint w = WeakPoint.of("champion").getFirst();
				Vec3 at = w.at(c[0].position(), c[0].yBodyRot, c[0].getScale());
				Vec3 ahead = Vec3.directionFromRotation(0, c[0].yBodyRot);
				helper.assertTrue(c[0].weak() == WeakPoint.SHOWN, "Le cristal se montre : " + c[0].weak());
				look(p, at.add(ahead.scale(2)), at);
				near(helper, BLOW * WeakPoint.WEAPON, hit(c[0], p), "Une arme sur le cristal");
				look(p, at.add(ahead.scale(2)), c[0].position().add(0, 0.2, 0));
				near(helper, BLOW, hit(c[0], p), "Une arme sur les jambes");
				look(p, at.subtract(ahead.scale(2.5)), at);
				near(helper, BLOW, hit(c[0], p), "Dans le dos, le corps cache le cristal");
				brain[0].armoured = true;
			})
			.thenExecuteAfter(2, () -> {
				WeakPoint w = WeakPoint.of("champion").getFirst();
				Vec3 at = w.at(c[0].position(), c[0].yBodyRot, c[0].getScale());
				look(p, at.add(Vec3.directionFromRotation(0, c[0].yBodyRot).scale(2)), at);
				helper.assertTrue(c[0].weak() == WeakPoint.HIDDEN, "Sous l'armure, pas de cristal");
				near(helper, BLOW, hit(c[0], p), "Cristal caché");
				brain[0].armoured = false;
				c[0].floor(1); // à son palier : la frapper ne sert plus à rien
			})
			.thenExecuteAfter(2, () -> {
				helper.assertTrue(c[0].weak() == WeakPoint.HIDDEN, "À son palier, le cristal se cache");
				brain[0].pushed = true;
			})
			.thenExecuteAfter(2, () -> {
				helper.assertTrue(c[0].weak() == WeakPoint.SHOWN, "Sauf s'il faut encore la pousser, comme le Roi vers sa fosse");
				c[0].floor(0);
				brain[0].armoured = true;
				brain[0].prepare();
			})
			.thenExecuteAfter(2, () -> {
				helper.assertTrue(c[0].weak() == WeakPoint.CUT, "Une attaque qui se coupe montre toujours le cristal doré");
				Vec3 at = WeakPoint.of("champion").getFirst().at(c[0].position(), c[0].yBodyRot, c[0].getScale());
				Vec3 ahead = Vec3.directionFromRotation(0, c[0].yBodyRot);
				look(p, at.add(ahead.scale(2)), c[0].position().add(0, 0.2, 0));
				for (int i = 0; i < 5; i++) {
					hit(c[0], p);
				}
				helper.assertTrue(brain[0].interruptible(), "Des coups d'arme à côté du cristal ne coupent rien");
				look(p, at.add(ahead.scale(2)), at);
				hit(c[0], p);
				hit(c[0], p);
				helper.assertTrue(brain[0].interruptible(), "Deux coups ne suffisent pas");
				hit(c[0], p);
				helper.assertFalse(brain[0].interruptible(), "Le troisième coup sur le cristal coupe l'attaque");
				helper.assertTrue(brain[0].busy(), "Et la laisse sonnée");
				Raids.stop(helper.getLevel().getServer());
				helper.getLevel().getServer().getPlayerList().remove(p);
			})
			.thenSucceed();
	}

	/** La boîte de coups suit le corps dessiné : chaque cristal est dessus, et un regard de face touche la boîte avant ou au cristal. */
	@GameTest(maxTicks = 100)
	public void boxesHoldTheirCrystals(GameTestHelper helper) {
		for (String model : WeakPoint.models()) {
			for (float yaw : new float[] { 0, 90, 215 }) {
				RaidCreature c = new RaidCreature(RaidCreature.TYPE, helper.getLevel());
				c.shape(model, 2);
				c.snapTo(0, 100, 0, model.equals("chained_titan") ? 0 : yaw, 0); // le Titan est un mur : il ne tourne pas
				c.setYBodyRot(c.getYRot());
				c.refreshDimensions();
				for (WeakPoint w : WeakPoint.of(model)) {
					Vec3 at = w.at(c.position(), c.yBodyRot, 2);
					AABB box = c.getBoundingBox();
					helper.assertTrue(box.distanceToSqr(at) < 0.8 * 0.8, model + " à " + yaw + "° : cristal à " + Math.sqrt(box.distanceToSqr(at)) + " blocs de sa boîte " + box + ", en " + at);
				}
			}
		}
		helper.succeed();
	}

	/** L'armure froide du Forgeron cède à l'arme seule, et sa boîte ne dépasse plus de son corps. */
	@GameTest(maxTicks = 6000, environment = "arcanum:raid_weak_2")
	public void coldArmourBreaksToWeapons(GameTestHelper helper) {
		ServerPlayer p = Guests.survival(Guests.leaving(helper, ArenaGameTests.player(helper)));
		raid(helper, p, "forge");
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(p) != null))
			.thenExecuteAfter(BEGIN, () -> {
			})
			.thenWaitUntil(() -> { // on le tient dans un bassin de trempe
				RaidCreature c = smith(helper, p);
				p.setHealth(p.getMaxHealth());
				Vec3 basin = Vec3.atBottomCenterOf(com.tsukanix.arcanum.arena.ForgePlan.BASINS.getFirst());
				c.snapTo(basin.x, basin.y, basin.z);
				helper.assertTrue(c.form() == 2, "Pas encore froid");
			})
			.thenExecute(() -> {
				RaidCreature c = smith(helper, p);
				look(p, c.position().add(3, 0.5, 0), c.position().add(0, 0.1, 0));
				for (int i = 0; i < 6; i++) {
					hit(c, p);
				}
				helper.assertTrue(c.form() == 3, "Six coups d'arme brisent l'armure froide : forme " + c.form());
				Raids.stop(helper.getLevel().getServer());
				helper.getLevel().getServer().getPlayerList().remove(p);
			})
			.thenSucceed();
	}

	private static RaidCreature smith(GameTestHelper helper, ServerPlayer p) {
		return Raids.of(p).creatures().stream().filter(c -> c.model().equals("magma_smith")).findFirst().orElseThrow(() -> helper.assertionException("Le Forgeron n'est pas là"));
	}
}
