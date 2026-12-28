package com.tsukanix.arcanum.creature;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** La crue et les monstres de Braséane : leur force, leur faiblesse, leurs annonces, et les limites du petit boss. */
public class CreatureGameTests {
	private static void floor(GameTestHelper helper) {
		for (BlockPos p : BlockPos.betweenClosed(0, 0, 0, 7, 0, 7)) {
			helper.setBlock(p, Blocks.STONE);
		}
	}

	private static ServerPlayer player(GameTestHelper helper, double x, double z) {
		ServerPlayer p = Guests.invite(helper);
		p.setGameMode(GameType.SURVIVAL);
		p.getAbilities().invulnerable = false;
		p.snapTo(helper.absoluteVec(new Vec3(x, 1, z)));
		return p;
	}

	/** Une proie qui ne bouge pas : le faux joueur des essais est en créatif, les monstres l'ignorent. */
	private static LivingEntity prey(GameTestHelper helper, int x, int z) {
		Mob pig = helper.spawn(EntityTypes.PIG, x, 1, z);
		pig.setNoAi(true);
		return pig;
	}

	private static <T extends Mob> T born(GameTestHelper helper, EntityType<T> type, double y) {
		T mob = type.create(helper.getLevel(), EntitySpawnReason.NATURAL);
		Vec3 at = helper.absoluteVec(new Vec3(3, 1, 3));
		mob.snapTo(at.x, y, at.z);
		mob.finalizeSpawn(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.NATURAL, null);
		return mob;
	}

	/** Tout se passe dans un seul tick : le mode aventure est remis comme avant. */
	@GameTest
	public void floodByDepth(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		boolean before = Adventure.on(server);
		try {
			Adventure.set(server, false);
			helper.assertTrue(Flood.of(born(helper, EntityTypes.ZOMBIE, -40)) == Flood.NONE, "Sans aventure, pas de crue");
			Adventure.set(server, true);
			Mob violet = born(helper, EntityTypes.ZOMBIE, -10);
			Mob red = born(helper, EntityTypes.ZOMBIE, -40);
			helper.assertTrue(Flood.of(violet) == Flood.VIOLET && Flood.of(red) == Flood.RED, "Violet puis rouge, selon la profondeur");
			helper.assertTrue(red.getMaxHealth() > violet.getMaxHealth() * 1.2F && red.getHealth() == red.getMaxHealth(), "Le rouge est plus solide : " + violet.getMaxHealth() + ", " + red.getMaxHealth());
			helper.assertTrue(Flood.damage(violet) == 1.25F && Flood.damage(red) == 1.5F && Flood.damage(null) == 1, "Les dégâts suivent la force");
			helper.assertTrue(Flood.of(born(helper, EntityTypes.WARDEN, -40)) == Flood.NONE, "Le Warden n'est pas touché");
			helper.assertTrue(Flood.of(born(helper, EntityTypes.COW, -40)) == Flood.NONE, "Une vache n'est pas un monstre");
			int touched = 0;
			for (int i = 0; i < 2000; i++) {
				touched += Flood.of(born(helper, EntityTypes.ZOMBIE, 80)) == Flood.VIOLET ? 1 : 0;
			}
			helper.assertTrue(touched > 25 && touched < 110, "En surface, 3 % : " + touched + " sur 2000");
		} finally {
			Adventure.set(server, before);
		}
		helper.succeed();
	}

	/** Un sort frappe juste, une arme fait moitié moins, et le sort qui aide fait le double. */
	@GameTest
	public void spellsBeatWeapons(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = player(helper, 1, 1);
		Scorion s = helper.spawn(CreatureSpawns.SCORION, 4, 1, 4);
		s.setNoAi(true);
		s.hurtServer(helper.getLevel(), p.damageSources().playerAttack(p), 6);
		helper.assertTrue(Math.abs(s.getHealth() - (s.getMaxHealth() - 3)) < 0.01F, "Une arme fait moitié moins : " + s.getHealth());
		var source = s.damageSources().mobAttack(s);
		helper.assertTrue(s.taken(source, 4, cast("water_lash", p)) == 8 && s.taken(source, 4, cast("ember", p)) == 4, "Le Fouet d'eau fait le double");
		helper.succeed();
	}

	private static SpellContext cast(String spell, ServerPlayer p) {
		Spell s = SpellRegistry.get(Arcanum.id(spell));
		return new SpellContext(s, p);
	}

	/** Le Scorion brûle ce qu'il pince ; mouillé, il ne brûle plus personne. */
	@GameTest(maxTicks = 160)
	public void scorionBurns(GameTestHelper helper) {
		floor(helper);
		LivingEntity p = prey(helper, 5, 4);
		Scorion s = helper.spawn(CreatureSpawns.SCORION, 3, 1, 4);
		s.setTarget(p);
		helper.succeedWhen(() -> helper.assertTrue(p.isOnFire(), "La proie devrait brûler"));
	}

	/** Le Souffleur prévient avant de cracher ; la pluie lui coupe le souffle. */
	@GameTest(maxTicks = 200)
	public void souffleurChokes(GameTestHelper helper) {
		floor(helper);
		LivingEntity p = prey(helper, 6, 3);
		Souffleur s = helper.spawn(CreatureSpawns.SOUFFLEUR, 2, 1, 3);
		s.setTarget(p);
		boolean[] warned = {false};
		helper.onEachTick(() -> {
			if (s.gesture() == RaidPose.AIM && !warned[0]) {
				warned[0] = true;
				helper.assertTrue(!p.isOnFire(), "L'annonce vient avant le feu");
				helper.runAfterDelay(3, () -> Combat.mark(s, Mark.WET, 60));
			}
		});
		helper.succeedWhen(() -> helper.assertTrue(warned[0] && s.stunned() && !s.attacking() && !p.isOnFire(), "Mouillé, il devrait tousser"));
	}

	/** Le premier sort enlève au plus 80 % de la vie, tous ses coups ensemble ; le second achève. */
	@GameTest
	public void firstSpellIsCapped(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = player(helper, 1, 1);
		HautFourneau boss = helper.spawn(CreatureSpawns.HAUT_FOURNEAU, 4, 1, 4);
		boss.setNoAi(true);
		SpellContext one = cast("stolen_sun", p);
		hit(one, boss, 600);
		hit(one, boss, 600);
		helper.assertTrue(Math.abs(boss.getHealth() - boss.getMaxHealth() * 0.2F) < 0.5F, "Il doit rester 20 % : " + boss.getHealth());
		boss.setHealth(boss.getMaxHealth());
		hit(cast("stolen_sun", p), boss, 2000);
		helper.assertTrue(boss.isAlive(), "Soigné, la limite revient");
		hit(cast("stolen_sun", p), boss, 2000);
		helper.assertTrue(!boss.isAlive(), "Le second sort peut l'achever");
		helper.succeed();
	}

	private static void hit(SpellContext ctx, LivingEntity target, float damage) {
		target.damageCooldownTime = 0;
		Combat.strike(ctx, target, scale -> target.hurtServer((ServerLevel) target.level(), target.damageSources().indirectMagic(ctx.caster(), ctx.caster()), damage));
		target.damageCooldownTime = 0;
	}

	/** Mouiller, casser, frapper : la coque durcit sous l'eau, casse sous les coups, et refond. */
	@GameTest(maxTicks = 600)
	public void furnaceShell(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = player(helper, 1, 1);
		p.setGameMode(GameType.SPECTATOR);
		HautFourneau boss = helper.spawn(CreatureSpawns.HAUT_FOURNEAU, 4, 1, 4);
		Combat.mark(boss, Mark.WET, 120);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(boss.form() == HautFourneau.HARD, "L'eau devrait durcir la coque"))
			.thenExecute(() -> {
				hit(cast("ember", p), boss, 40);
				helper.assertTrue(boss.form() == HautFourneau.BROKEN && boss.stunned(), "Le coup devrait casser la coque");
			})
			.thenWaitUntil(() -> helper.assertTrue(boss.form() == HautFourneau.MOLTEN, "La coque devrait refondre"))
			.thenSucceed();
	}

	/** Un monstre du jeu apparu près de la lave amène parfois un monstre de Braséane ; loin d'elle, jamais. */
	@GameTest
	public void besideLava(GameTestHelper helper) {
		floor(helper);
		BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
		helper.assertTrue(!CreatureSpawns.lavaNear(helper.getLevel(), at) || Hautaccord.exists(), "Pas de lave ici");
		for (BlockPos b : BlockPos.betweenClosed(6, 0, 6, 7, 0, 7)) {
			helper.setBlock(b, Blocks.LAVA);
		}
		helper.assertTrue(CreatureSpawns.lavaNear(helper.getLevel(), at), "La lave est toute proche");
		Zombie z = EntityTypes.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.NATURAL);
		z.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		CreatureSpawns.beside(z, helper.getLevel()); // au-dessus de la couche 0 : personne ne vient
		helper.assertTrue(at.getY() < 0 || helper.getLevel().getEntitiesOfClass(WorldCreature.class, z.getBoundingBox().inflate(6)).isEmpty(), "Trop haut pour Braséane");
		helper.succeed();
	}

	/** Le masque qui rit ment, le masque qui pleure frappe. */
	@GameTest(maxTicks = 400)
	public void cabotinMaskTells(GameTestHelper helper) {
		floor(helper);
		LivingEntity p = prey(helper, 5, 5);
		Cabotin c = helper.spawn(CreatureSpawns.CABOTIN, 2, 1, 2);
		c.setTarget(p);
		helper.onEachTick(() -> helper.assertTrue(p.getHealth() == p.getMaxHealth() || c.form() == Cabotin.WEEPS || c.rest > 0, "Touché par une feinte"));
		helper.succeedWhen(() -> helper.assertTrue(p.getHealth() < p.getMaxHealth(), "Il finit par frapper"));
	}

	/** Le tambour rend ses voisins plus rapides ; un sort pendant le roulement le fait taire. */
	@GameTest(maxTicks = 600)
	public void drumRolls(GameTestHelper helper) {
		floor(helper);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		LivingEntity p = prey(helper, 6, 6);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		PorteFanfare d = helper.spawn(CreatureSpawns.PORTE_FANFARE, 2, 1, 2);
		Zombie z = helper.spawn(EntityTypes.ZOMBIE, 1, 1, 5);
		z.setNoAi(true);
		d.setTarget(p);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(d.gesture() == RaidPose.CALL, "Le roulement devrait commencer"))
			.thenExecute(() -> {
				hit(cast("ember", caster), d, 1);
				helper.assertTrue(d.stunned() && !z.hasEffect(MobEffects.SPEED), "Un sort devrait le faire taire");
			})
			.thenWaitUntil(() -> helper.assertTrue(z.hasEffect(MobEffects.SPEED), "Le roulement suivant devrait porter"))
			.thenSucceed();
	}

	/** Attiré dans un mur, le Taureau y reste planté, et chaque coup compte plus. */
	@GameTest(maxTicks = 300)
	public void bullHitsTheWall(GameTestHelper helper) {
		floor(helper);
		for (BlockPos b : BlockPos.betweenClosed(7, 1, 0, 7, 5, 7)) {
			helper.setBlock(b, Blocks.STONE);
		}
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		TaureauFinale bull = helper.spawn(CreatureSpawns.TAUREAU_FINALE, 1, 1, 4);
		LivingEntity p = prey(helper, 6, 4);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		bull.setTarget(p);
		var source = bull.damageSources().mobAttack(bull);
		helper.assertTrue(bull.taken(source, 10, cast("ember", caster)) == 7, "Le cuir amortit");
		helper.succeedWhen(() -> helper.assertTrue(bull.stunned() && bull.taken(source, 10, cast("ember", caster)) == 16, "Il devrait rester planté"));
	}

	/** Au-dessus de sa cible, il lâche prise ; après sa chute, il reste sonné. */
	@GameTest(maxTicks = 200)
	public void wallwalkerDrops(GameTestHelper helper) {
		floor(helper);
		for (BlockPos b : BlockPos.betweenClosed(5, 5, 5, 6, 5, 6)) {
			helper.setBlock(b, Blocks.STONE);
		}
		LivingEntity p = prey(helper, 4, 5);
		MarcheMur m = helper.spawn(CreatureSpawns.MARCHE_MUR, 5, 6, 5);
		m.setTarget(p);
		helper.succeedWhen(() -> helper.assertTrue(p.getHealth() < p.getMaxHealth() && m.stunned() && !m.isNoGravity(), "Il devrait tomber sur sa cible et rester sonné"));
	}

	/** De face, presque rien ne passe ; de dos, tout ; Amass passe partout. */
	@GameTest
	public void ramHasABack(GameTestHelper helper) {
		floor(helper);
		BelierDeTuf ram = helper.spawn(CreatureSpawns.BELIER_DE_TUF, 4, 1, 4);
		ram.setNoAi(true);
		ram.setYRot(0);
		ram.setYBodyRot(0);
		helper.assertTrue(ram.shielded(ram.position().add(0, 0, 3)) && !ram.shielded(ram.position().add(0, 0, -3)) && !ram.shielded(ram.position().add(3, 0, 0)), "Son mur n'est que devant");
		Zombie z = helper.spawn(EntityTypes.ZOMBIE, 4, 1, 7);
		z.setNoAi(true);
		var front = ram.damageSources().mobAttack(z);
		ServerPlayer caster = player(helper, 1, 1);
		helper.assertTrue(Math.abs(ram.taken(front, 10, cast("ember", caster)) - 2) < 0.01 && ram.taken(front, 10, cast("amass", caster)) == 20, "Le front amortit, sauf Amass");
		z.snapTo(ram.position().add(0, 0, -3));
		helper.assertTrue(ram.taken(front, 10, cast("ember", caster)) == 10, "Son dos ne protège rien");
		helper.succeed();
	}

	/** Fermée, elle encaisse ; ouverte, chaque coup compte. Elle finit toujours par s'ouvrir, et par se refermer. */
	@GameTest(maxTicks = 700)
	public void gateOpens(GameTestHelper helper) {
		floor(helper);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		PorteQuiMarche gate = helper.spawn(CreatureSpawns.PORTE_QUI_MARCHE, 2, 1, 4);
		LivingEntity p = prey(helper, 6, 4);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		gate.setTarget(p);
		Zombie drawn = helper.spawn(EntityTypes.ZOMBIE, 7, 1, 4); // seule la cible est tirée, pas le reste du monde
		drawn.setNoAi(true);
		var source = gate.damageSources().mobAttack(gate);
		helper.assertTrue(gate.taken(source, 100, cast("ember", caster)) < 13, "Fermée, le bois tient");
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(gate.form() == PorteQuiMarche.OPEN && gate.taken(source, 10, cast("ember", caster)) == 18, "Elle devrait s'ouvrir"))
			.thenWaitUntil(() -> helper.assertTrue(gate.form() == PorteQuiMarche.SHUT, "Elle devrait se refermer"))
			.thenExecute(() -> helper.assertTrue(p.getDeltaMovement().horizontalDistance() > 0.2 && p.getDeltaMovement().horizontalDistance() < 1.6 && drawn.getDeltaMovement().horizontalDistance() < 0.01, "Le souffle tire sa proie, sans s'emballer"))
			.thenSucceed();
	}

	/** Une proie qui ne lutte pas glisse jusqu'au seuil, ne traverse pas la Porte, et se fait claquer dessus. */
	@GameTest(maxTicks = 700)
	public void gateSwallows(GameTestHelper helper) {
		floor(helper);
		PorteQuiMarche gate = helper.spawn(CreatureSpawns.PORTE_QUI_MARCHE, 1, 1, 4);
		Mob pig = helper.spawn(EntityTypes.PIG, 7, 1, 4);
		pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		pig.setHealth(900);
		gate.setTarget(pig);
		boolean[] open = {false};
		helper.onEachTick(() -> {
			if (gate.form() == PorteQuiMarche.OPEN) {
				open[0] = true;
				pig.setHealth(900); // on ne compte que le claquement
			}
		});
		helper.succeedWhen(() -> helper.assertTrue(open[0] && gate.form() == PorteQuiMarche.SHUT && pig.getHealth() < 890, "Elle devrait claquer sur sa proie"));
	}

	/** Sa liane passe au ras du sol : qui reste là est amené jusqu'à lui et serré ; qui saute n'a rien. */
	@GameTest(maxTicks = 200)
	public void ivyDraws(GameTestHelper helper) {
		floor(helper);
		GrimpeLierre ivy = helper.spawn(CreatureSpawns.GRIMPE_LIERRE, 1, 1, 4);
		Mob pig = helper.spawn(EntityTypes.PIG, 6, 1, 4);
		pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
		ivy.setTarget(pig);
		helper.succeedWhen(() -> helper.assertTrue(pig.getHealth() < pig.getMaxHealth() && pig.distanceTo(ivy) < 3, "Elle devrait tirer sa proie : " + pig.distanceTo(ivy)));
	}

	/** En l'air au passage de la liane, on ne risque rien. */
	@GameTest(maxTicks = 120)
	public void ivyIsJumped(GameTestHelper helper) {
		floor(helper);
		GrimpeLierre ivy = helper.spawn(CreatureSpawns.GRIMPE_LIERRE, 1, 1, 4);
		LivingEntity p = prey(helper, 5, 4);
		p.setPos(p.position().add(0, 1, 0));
		p.setNoGravity(true);
		ivy.setTarget(p);
		helper.runAfterDelay(100, () -> {
			helper.assertTrue(p.getHealth() == p.getMaxHealth(), "La liane ne devrait pas toucher celui qui saute");
			helper.succeed();
		});
	}

	/** Il soigne le monstre blessé d'à côté, pas les autres bêtes ; un sort l'arrête net. */
	@GameTest(maxTicks = 300)
	public void stagHeals(GameTestHelper helper) {
		floor(helper);
		CerfRacine stag = helper.spawn(CreatureSpawns.CERF_RACINE, 2, 1, 2);
		LivingEntity p = prey(helper, 6, 6);
		p.setHealth(4);
		Zombie z = helper.spawn(EntityTypes.ZOMBIE, 2, 1, 6);
		z.setNoAi(true);
		z.setHealth(5);
		stag.setTarget(p);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(z.getHealth() > 6 && stag.gesture() == RaidPose.CALL, "Il devrait soigner le zombie"))
			.thenExecute(() -> {
				helper.assertTrue(p.getHealth() == 4, "Il ne soigne pas sa proie");
				stag.taken(stag.damageSources().mobAttack(z), 1, cast("ember", caster));
				helper.assertTrue(stag.stunned(), "Un sort devrait l'interrompre");
			}).thenSucceed();
	}

	/** Elle plante quatre racines ; tant qu'il en reste, l'écorce tient et elle se soigne ; coupées, elle s'affaisse. */
	@GameTest(maxTicks = 400)
	public void stumpDrinks(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(-3, 0, -3, 10, 0, 10)) {
			helper.setBlock(b, Blocks.STONE);
		}
		VieilleSouche stump = helper.spawn(CreatureSpawns.VIEILLE_SOUCHE, 4, 1, 4);
		LivingEntity p = prey(helper, 7, 7);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		stump.setTarget(p);
		stump.setHealth(100);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = stump.damageSources().mobAttack(p);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(stump.rooted() == 4 && stump.getHealth() > 103, "Elle devrait planter ses racines et boire : " + stump.rooted()))
			.thenExecute(() -> {
				helper.assertTrue(Math.abs(stump.taken(source, 10, cast("ember", caster)) - 3) < 0.01, "L'écorce tient tant qu'elle boit");
				java.util.List.copyOf(stump.roots()).forEach(r -> r.kill(helper.getLevel()));
			})
			.thenWaitUntil(() -> helper.assertTrue(stump.stunned(), "Sans racine, elle s'affaisse"))
			.thenExecute(() -> helper.assertTrue(stump.taken(source, 10, cast("ember", caster)) == 15, "Affaissée, chaque coup compte"))
			.thenExecute(stump::discard).thenSucceed();
	}

	/** Elle flotte, sonne sur sa proie et l'étourdit ; un sort pendant son élan la fait tomber. */
	@GameTest(maxTicks = 400)
	public void bellDazes(GameTestHelper helper) {
		floor(helper);
		MeduseDeClocher bell = helper.spawn(CreatureSpawns.MEDUSE_DE_CLOCHER, 2, 2, 2);
		LivingEntity p = prey(helper, 5, 5);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		bell.setTarget(p);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(p.hasEffect(MobEffects.SLOWNESS) && p.getHealth() < 900, "Sa cloche devrait étourdir"))
			.thenExecute(() -> helper.assertTrue(bell.getY() > helper.absolutePos(BlockPos.ZERO).getY() + 1.8, "Elle devrait flotter"))
			.thenWaitUntil(() -> helper.assertTrue(bell.preparing(), "Elle devrait reprendre son élan"))
			.thenExecute(() -> {
				bell.taken(bell.damageSources().mobAttack(p), 1, cast("ember", caster));
				helper.assertTrue(bell.stunned(), "Un sort devrait la faire taire");
			})
			.thenWaitUntil(() -> helper.assertTrue(bell.onGround(), "Sonnée, elle tombe"))
			.thenSucceed();
	}

	/** Sa ligne prend une voix ; un coup la casse. */
	@GameTest(maxTicks = 400)
	public void fisherTakesVoices(GameTestHelper helper) {
		floor(helper);
		PecheurDeVoix f = helper.spawn(CreatureSpawns.PECHEUR_DE_VOIX, 1, 1, 4);
		LivingEntity p = prey(helper, 6, 4);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		f.setTarget(p);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(PecheurDeVoix.holds(p), "Sa ligne devrait prendre la voix"))
			.thenExecute(() -> {
				f.hurtServer(helper.getLevel(), f.damageSources().mobAttack(p), 1);
				helper.assertFalse(PecheurDeVoix.holds(p), "Un coup devrait casser la ligne");
			})
			.thenWaitUntil(() -> helper.assertTrue(PecheurDeVoix.holds(p), "Il devrait recommencer"))
			.thenWaitUntil(() -> helper.assertFalse(PecheurDeVoix.holds(p), "La voix finit toujours par revenir"))
			.thenSucceed();
	}

	/** Les coups passent au travers ; gelée pendant qu'elle se dresse, elle reste prise et casse ; sinon elle retombe et s'étale. */
	@GameTest(maxTicks = 900)
	public void tideFreezes(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(-3, 0, -3, 10, 0, 10)) {
			helper.setBlock(b, Blocks.STONE);
		}
		MareeDebout sea = helper.spawn(CreatureSpawns.MAREE_DEBOUT, 2, 1, 4);
		LivingEntity p = prey(helper, 7, 4);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		sea.setTarget(p);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = sea.damageSources().mobAttack(p);
		helper.assertTrue(Math.abs(sea.taken(source, 100, cast("frost_mines", caster)) - 45) < 0.01 && !sea.stunned(), "Au repos, le froid passe au travers comme le reste");
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(sea.form() == MareeDebout.LOW && p.getHealth() < 885, "Elle devrait retomber sur sa proie"))
			.thenExecute(() -> helper.assertTrue(Math.abs(sea.taken(source, 100, cast("ember", caster)) - 100) < 0.01, "Étalée, les coups portent"))
			.thenWaitUntil(() -> helper.assertTrue(sea.risen(), "Elle devrait se redresser"))
			.thenExecute(() -> {
				sea.taken(source, 1, cast("ember", caster));
				helper.assertFalse(sea.stunned(), "Le feu ne la gèle pas");
				sea.taken(source, 1, cast("frost_mines", caster));
				helper.assertTrue(sea.stunned() && sea.form() == MareeDebout.ICE && Math.abs(sea.taken(source, 10, cast("ember", caster)) - 17) < 0.01, "Gelée, chaque coup la casse");
			})
			.thenWaitUntil(() -> helper.assertTrue(sea.form() == MareeDebout.SEA, "Elle finit par fondre"))
			.thenExecute(sea::discard).thenSucceed();
	}

	private static void wide(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(-3, 0, -3, 10, 0, 10)) {
			helper.setBlock(b, Blocks.STONE);
		}
	}

	/** Garde cette bête à son essai : hors des tronçons actifs elle se figerait, et un joueur de l'essai voisin lui ferait oublier sa proie. */
	private static void hold(GameTestHelper helper, Mob m, LivingEntity prey) {
		if (!helper.getLevel().isPositionEntityTicking(m.blockPosition())) {
			m.snapTo(helper.absoluteVec(new Vec3(4, 9, 4)));
		}
		m.setTarget(prey);
	}

	private static LivingEntity heavy(GameTestHelper helper, int x, int z) {
		Mob pig = helper.spawn(EntityTypes.PIG, x, 1, z);
		pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
		pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		pig.setHealth(900);
		return pig;
	}

	/** Le Volevent tourne en l'air, pique, touche ; le tir rouge le déchire, et il ne monte plus. */
	@GameTest(maxTicks = 400)
	public void windsnatcherDives(GameTestHelper helper) {
		wide(helper);
		Volevent v = helper.spawn(CreatureSpawns.VOLEVENT, 1, 3, 4);
		LivingEntity p = heavy(helper, 5, 4);
		v.setTarget(p);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(p.getHealth() < 900, "Il devrait toucher en piquant"))
			.thenExecute(() -> {
				float hit = v.taken(v.damageSources().mobAttack(p), 8, cast("scarlet_shot", caster));
				helper.assertTrue(hit == 16, "Le tir rouge fait le double : " + hit);
				v.setHealth(v.getMaxHealth() - 12);
			})
			.thenWaitUntil(() -> helper.assertTrue(v.form() == Volevent.TORN, "À moitié de sa vie, il est déchiré"))
			.thenExecute(v::discard).thenSucceed();
	}

	/** Le Coupe-corde soulève sa proie, la lâche, et se pose. Presque morte, elle survit quand même à la chute. */
	@GameTest(maxTicks = 500)
	public void ropecutterNeverKills(GameTestHelper helper) {
		wide(helper);
		CoupeCorde c = helper.spawn(CreatureSpawns.COUPE_CORDE, 2, 4, 4);
		LivingEntity p = heavy(helper, 4, 4);
		p.setHealth(9); // le pincement en prend 3 : il en reste 6
		c.setTarget(p);
		double ground = helper.absolutePos(new BlockPos(0, 1, 0)).getY();
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(c.preparing(), "Il devrait viser"))
			.thenExecuteAfter(40, () -> helper.assertTrue(c.preparing() && c.getDeltaMovement().horizontalDistance() < 0.1, "Il vise assez longtemps, immobile, pour qu'une étoile tombe"))
			.thenWaitUntil(() -> helper.assertTrue(p.getVehicle() == c && p.getY() > ground + 4, "Il devrait la soulever"))
			.thenWaitUntil(() -> helper.assertTrue(!p.isPassenger() && p.onGround(), "Il devrait la lâcher"))
			.thenExecute(() -> {
				helper.assertTrue(p.isAlive() && p.getHealth() >= 1 && p.getHealth() < 6, "La chute blesse sans tuer : " + p.getHealth());
				helper.assertTrue(c.stunned(), "Il se pose ensuite, essoufflé");
				p.setHealth(2);
				helper.assertTrue(CoupeCorde.safe(p) <= 3, "Une proie presque morte n'est presque pas soulevée");
				c.discard();
			}).thenSucceed();
	}

	/** Le Roc manque sa proie : il reste pris. On frappe une aile, puis l'autre ; ensuite il ne vole plus. */
	@GameTest(maxTicks = 1800)
	public void rocLosesItsWings(GameTestHelper helper) {
		wide(helper);
		RocDesIles r = helper.spawn(CreatureSpawns.ROC_DES_ILES, 4, 8, 4);
		LivingEntity p = heavy(helper, 4, 4);
		r.setTarget(p);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = r.damageSources().mobAttack(p);
		helper.assertTrue(Math.abs(r.taken(source, 100, cast("ember", caster)) - 45) < 0.01, "En l'air, presque rien ne l'atteint");
		helper.startSequence()
			.thenWaitUntil(() -> {
				hold(helper, r, p);
				helper.assertTrue(r.gesture() == RaidPose.THRUST_READY, "Il devrait viser pour tomber");
			})
			.thenExecute(() -> p.snapTo(helper.absoluteVec(new Vec3(-2, 1, -2)))) // la proie s'écarte
			.thenWaitUntil(() -> helper.assertTrue(r.stunned(), "Manqué, il reste pris"))
			.thenExecuteAfter(5, () -> {
				Vec3 way = Vec3.directionFromRotation(0, r.yBodyRot);
				Vec3 left = new Vec3(way.z, 0, -way.x);
				caster.snapTo(r.position().add(way.scale(4)));
				helper.assertTrue(Math.abs(r.taken(source, 10, cast("ember", caster)) - 6) < 0.01 && r.form() == 0, "Par devant, il se protège");
				caster.snapTo(r.position().add(left.scale(4)));
				helper.assertTrue(Math.abs(r.taken(source, 40, cast("ember", caster)) - 64) < 0.01 && r.form() == RocDesIles.LEFT, "L'aile gauche perd ses plumes : " + r.form());
				caster.snapTo(r.position().add(left.scale(-4)));
				r.taken(source, 40, cast("ember", caster));
				helper.assertTrue(r.bare(), "Puis la droite");
			})
			.thenWaitUntil(() -> {
				hold(helper, r, p);
				helper.assertTrue(!r.stunned() && r.attacking(), "Il se bat encore");
			})
			.thenExecute(() -> helper.assertTrue(r.onGround() || r.gesture() == RaidPose.SLAM, "Mais il ne vole plus"))
			.thenExecute(r::discard).thenSucceed();
	}

	/** Dans le noir, les coups le traversent ; il s'allume pour aveugler ; le feu le montre et le surprend. */
	@GameTest(maxTicks = 500)
	public void lampHidesUntilLit(GameTestHelper helper) {
		floor(helper);
		Lanternier lamp = helper.spawn(CreatureSpawns.LANTERNIER, 2, 1, 2);
		LivingEntity p = prey(helper, 5, 5);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = lamp.damageSources().mobAttack(p);
		helper.assertTrue(lamp.faint() && Math.abs(lamp.taken(source, 10, cast("rime", caster)) - 4) < 0.01, "Dans le noir, un sort le traverse");
		lamp.setTarget(p);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(p.hasEffect(MobEffects.BLINDNESS) && p.getHealth() < 900, "Sa lumière devrait aveugler"))
			.thenExecute(() -> helper.assertTrue(!lamp.faint() && lamp.taken(source, 10, cast("rime", caster)) == 10, "Allumé, on le touche"))
			.thenWaitUntil(() -> helper.assertTrue(lamp.faint(), "Il devrait refermer sa lanterne"))
			.thenExecute(() -> helper.assertTrue(lamp.taken(source, 10, cast("ember", caster)) == 20 && lamp.stunned() && !lamp.faint(), "Le feu le montre et le surprend"))
			.thenSucceed();
	}

	/** Enfoui, la neige le protège ; il se dresse sous sa proie et la lance en l'air ; la cloche le tire de là. */
	@GameTest(maxTicks = 700)
	public void sleeperRises(GameTestHelper helper) {
		floor(helper);
		DortSousNeige bed = helper.spawn(CreatureSpawns.DORT_SOUS_NEIGE, 1, 1, 1);
		LivingEntity p = prey(helper, 5, 5);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = bed.damageSources().mobAttack(p);
		helper.assertTrue(bed.getBbHeight() < 1 && bed.taken(source, 8, cast("rime", caster)) == 2, "Enfoui, il est bas et la neige le protège");
		bed.setTarget(p);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(bed.form() == DortSousNeige.UP && p.getHealth() < 900, "Il devrait se dresser sous sa proie"))
			.thenExecute(() -> helper.assertTrue(bed.getBbHeight() > 2 && bed.taken(source, 8, cast("rime", caster)) == 8, "Debout, tout porte"))
			.thenWaitUntil(() -> helper.assertTrue(bed.form() == DortSousNeige.BURIED, "Il devrait se rendormir"))
			.thenExecute(() -> helper.assertTrue(bed.taken(source, 8, cast("oath_bell", caster)) == 16 && bed.stunned() && bed.form() == DortSousNeige.UP, "La cloche devrait le réveiller"))
			.thenSucceed();
	}

	/** Loin du feu elle s'efface ; un cierge la montre ; les trois la font pleurer, puis elle les souffle. */
	@GameTest(maxTicks = 1200)
	public void widowNeedsFire(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(-5, 0, -5, 12, 0, 12)) {
			helper.setBlock(b, Blocks.STONE);
		}
		VeuveDeGlace widow = helper.spawn(CreatureSpawns.VEUVE_DE_GLACE, 3, 1, 3);
		LivingEntity p = prey(helper, 7, 3);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(9000);
		p.setHealth(9000);
		widow.setTarget(p);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = widow.damageSources().mobAttack(p);
		var touch = widow.damageSources().playerAttack(caster);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(widow.candles().size() == 3, "Elle devrait planter trois cierges"))
			.thenExecute(() -> helper.assertTrue(widow.faint() && Math.abs(widow.taken(source, 100, cast("rime", caster)) - 15) < 0.01, "Sans feu, les coups la traversent"))
			.thenExecute(() -> widow.candles().get(0).hurtServer(helper.getLevel(), touch, 1))
			.thenWaitUntil(() -> helper.assertTrue(!widow.faint() && widow.taken(source, 100, cast("rime", caster)) == 100, "Un cierge allumé la montre"))
			.thenWaitUntil(() -> helper.assertTrue(widow.candles().stream().noneMatch(Cierge::lit), "Elle devrait le souffler"))
			.thenExecute(() -> widow.candles().forEach(c -> c.hurtServer(helper.getLevel(), touch, 1)))
			.thenWaitUntil(() -> helper.assertTrue(widow.stunned() && widow.taken(source, 100, cast("rime", caster)) == 150, "Les trois la font pleurer"))
			.thenWaitUntil(() -> helper.assertTrue(!widow.stunned() && widow.candles().stream().noneMatch(Cierge::lit), "Puis elle les souffle tous"))
			.thenExecute(widow::discard).thenSucceed();
	}

	/** De face, son disque renvoie le coup là d'où il vient ; de dos, ou le disque planté, il prend tout. */
	@GameTest(maxTicks = 400)
	public void scarabReflects(GameTestHelper helper) {
		floor(helper);
		ScarabeeMiroir b = helper.spawn(CreatureSpawns.SCARABEE_MIROIR, 1, 1, 4);
		LivingEntity p = prey(helper, 6, 4);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		b.setNoAi(true);
		b.setTarget(p);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = b.damageSources().mobAttack(p);
		b.setYBodyRot(-90); // vers sa proie
		helper.assertTrue(Math.abs(b.taken(source, 10, cast("ember", caster)) - 1) < 0.01, "De face, son disque arrête presque tout");
		helper.assertTrue(b.taken(source, 10, cast("snare_rune", caster)) == 20, "Le piège passe sous le disque");
		b.setYBodyRot(90);
		helper.assertTrue(b.taken(source, 10, cast("ember", caster)) == 10, "De dos, il n'est pas gardé");
		b.setNoAi(false);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(p.getHealth() < 900, "L'éclat ou la charge devrait toucher sa proie"))
			.thenWaitUntil(() -> helper.assertFalse(b.guarded(), "Après sa charge, son disque devrait rester planté"))
			.thenSucceed();
	}

	/** Il fixe puis brûle ; perdue de vue, sa proie est sauve et il tombe. */
	@GameTest(maxTicks = 500)
	public void eyeBurnsAndBlinks(GameTestHelper helper) {
		floor(helper);
		OeilErrant o = helper.spawn(CreatureSpawns.OEIL_ERRANT, 1, 2, 4);
		LivingEntity p = prey(helper, 7, 4);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		o.setTarget(p);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(p.getHealth() < 900 && p.isOnFire(), "Son regard devrait brûler"))
			.thenWaitUntil(() -> helper.assertTrue(o.preparing(), "Il devrait fixer à nouveau"))
			.thenExecute(() -> {
				for (BlockPos b : BlockPos.betweenClosed(5, 1, 0, 5, 6, 8)) {
					helper.setBlock(b, Blocks.STONE);
				}
			})
			.thenWaitUntil(() -> helper.assertTrue(o.stunned(), "Sa proie cachée, il devrait être perdu"))
			.thenWaitUntil(() -> helper.assertTrue(o.onGround(), "Perdu, il descend à portée de main"))
			.thenSucceed();
	}

	/** Il bondit sur le bruit ; s'il n'y trouve personne, il s'enfonce et prend bien plus. */
	@GameTest(maxTicks = 500)
	public void sphinxIsFooledByNoise(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(-6, 0, -6, 14, 0, 14)) {
			helper.setBlock(b, Blocks.STONE);
		}
		SphinxAveugle x = helper.spawn(CreatureSpawns.SPHINX_AVEUGLE, 1, 1, 4);
		LivingEntity p = prey(helper, 8, 4);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		x.setTarget(p);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = x.damageSources().mobAttack(p);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(p.getHealth() < 885, "Il devrait bondir sur sa proie, qui fait du bruit"))
			.thenExecute(() -> helper.assertTrue(!x.stunned() && Math.abs(x.taken(source, 100, cast("ember", caster)) - 50) < 0.01, "Bien campé, sa pierre tient"))
			.thenWaitUntil(() -> {
				x.hear(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 1, 12))), true); // un sort est tombé là-bas
				helper.assertTrue(x.stunned(), "Trompé par un bruit, il devrait s'enfoncer ; cible " + x.getTarget() + ", geste " + x.gesture() + ", en " + helper.relativePos(x.blockPosition()));
			})
			.thenExecute(() -> helper.assertTrue(Math.abs(x.taken(source, 100, cast("ember", caster)) - 150) < 0.01, "Enfoncé, chaque coup compte"))
			.thenExecute(x::discard).thenSucceed();
	}

	/** Son dos est de pierre ; à plat on la touche ; une paume-miroir levée au bon moment la retourne, et le joueur n'a rien. */
	@GameTest(maxTicks = 500)
	public void handMeetsPalm(GameTestHelper helper) {
		floor(helper);
		MainPerdue hand = helper.spawn(CreatureSpawns.MAIN_PERDUE, 1, 1, 1);
		LivingEntity pig = prey(helper, 5, 5);
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		pig.setHealth(900);
		ServerPlayer p = player(helper, 2, 5);
		p.setGameMode(GameType.SPECTATOR);
		var source = hand.damageSources().mobAttack(pig);
		helper.assertTrue(Math.abs(hand.taken(source, 10, cast("rime", p)) - 6) < 0.01, "Son dos est de pierre");
		hand.setTarget(pig);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(hand.form() == MainPerdue.FLAT && pig.getHealth() < 900, "Elle devrait s'abattre"))
			.thenExecute(() -> helper.assertTrue(hand.taken(source, 10, cast("rime", p)) == 10, "À plat, on la touche"))
			.thenExecute(() -> { // le faux joueur reste en créatif et les monstres l'ignorent : on vérifie la paume, puis la claque
				p.setGameMode(GameType.SURVIVAL);
				Mana.set(p, 100);
				helper.assertTrue(!MainPerdue.palmUp(p) && SpellCaster.press(p, SpellRegistry.get(Arcanum.id("mirror_palm"))) && MainPerdue.palmUp(p), "La paume devrait se lever");
			})
			.thenExecuteAfter(24, () -> helper.assertTrue(!MainPerdue.palmUp(p), "Elle ne reste pas levée"))
			.thenExecute(() -> hand.clap(helper.getLevel()))
			.thenExecute(() -> helper.assertTrue(hand.turned() && hand.taken(source, 10, cast("rime", p)) == 20, "Retournée, sa paume n'est pas de pierre"))
			.thenWaitUntil(() -> helper.assertTrue(!hand.turned() && hand.form() == MainPerdue.WALKS, "Elle finit par se remettre"))
			.thenSucceed();
	}

	/** Il ramène sa prise ; un sort pendant qu'il tire casse la chaîne et le renverse ; une autre chaîne l'emmêle. */
	@GameTest(maxTicks = 500)
	public void haulerFallsBack(GameTestHelper helper) {
		floor(helper);
		PorteChaines hauler = helper.spawn(CreatureSpawns.PORTE_CHAINES, 1, 1, 3);
		Mob p = helper.spawn(EntityTypes.PIG, 7, 1, 3);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
		p.setHealth(900);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		hauler.setTarget(p);
		var source = hauler.damageSources().mobAttack(p);
		float[] from = {0};
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(hauler.pulling(), "Sa chaîne devrait prendre"))
			.thenExecute(() -> from[0] = hauler.distanceTo(p))
			.thenExecuteAfter(6, () -> helper.assertTrue(hauler.form() > 0 && hauler.distanceTo(p) < from[0] - 0.8, "Il devrait ramener sa prise : " + from[0] + ", " + hauler.distanceTo(p)))
			.thenExecute(() -> helper.assertTrue(hauler.taken(source, 10, cast("rime", caster)) == 10 && hauler.stunned() && !hauler.pulling(), "Un sort casse la chaîne"))
			.thenWaitUntil(() -> helper.assertTrue(!hauler.stunned(), "Il devrait se relever"))
			.thenExecute(() -> helper.assertTrue(hauler.taken(source, 10, cast("silence_chains", caster)) == 20 && hauler.stunned(), "Les Chaînes du silence l'emmêlent"))
			.thenExecute(hauler::discard).thenSucceed();
	}

	/** Le même sort deux fois ne lui fait presque rien ; un autre le surprend. Son cadre montre lequel il connaît. */
	@GameTest(maxTicks = 400)
	public void facelessForgets(GameTestHelper helper) {
		floor(helper);
		SansVisage it = helper.spawn(CreatureSpawns.SANS_VISAGE, 1, 1, 3);
		LivingEntity p = heavy(helper, 5, 3);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = it.damageSources().mobAttack(p);
		SpellContext first = cast("ember", caster);
		helper.assertTrue(it.taken(source, 10, first) == 10 && it.taken(source, 10, first) == 10, "Tous les coups d'un même lancement comptent pareil");
		int ember = it.form();
		helper.assertTrue(ember > 0 && Math.abs(it.taken(source, 10, cast("ember", caster)) - 2) < 0.01, "Il se rappelle ce sort-là");
		helper.assertTrue(it.taken(source, 10, cast("rime", caster)) == 16 && it.form() != ember, "Un autre sort le surprend, et son cadre change");
		helper.assertTrue(it.taken(source, 10, cast("ember", caster)) == 16, "En alternant, chaque sort porte");
		it.setTarget(p);
		helper.succeedWhen(() -> {
			hold(helper, it, p);
			helper.assertTrue(p.getHealth() < 900, "Ses mains devraient trouver un visage");
		});
	}

	/** Étalée, on la traverse ; serrée, on la touche ; l'aube la lève, et on se rappelle tout. */
	@GameTest(maxTicks = 500)
	public void mistLifts(GameTestHelper helper) {
		floor(helper);
		BrumeOubli mist = helper.spawn(CreatureSpawns.BRUME_OUBLI, 2, 1, 3);
		LivingEntity p = heavy(helper, 4, 3);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = mist.damageSources().mobAttack(p);
		helper.assertTrue(mist.clouds() && Math.abs(mist.taken(source, 10, cast("rime", caster)) - 4.5) < 0.01, "Étalée, les coups la traversent");
		mist.setTarget(p);
		helper.startSequence()
			.thenWaitUntil(() -> {
				hold(helper, mist, p);
				helper.assertTrue(p.getHealth() < 900 && mist.form() == BrumeOubli.TIGHT, "Elle devrait se serrer sur sa proie");
			})
			.thenExecute(() -> helper.assertTrue(mist.taken(source, 10, cast("rime", caster)) == 10, "Serrée, on la touche"))
			.thenExecute(mist::lift)
			.thenExecute(() -> helper.assertTrue(!mist.clouds() && mist.taken(source, 10, cast("rime", caster)) == 20, "Levée par l'aube, elle ne cache plus rien"))
			.thenWaitUntil(() -> helper.assertTrue(mist.clouds() && !mist.stunned(), "Elle finit par retomber"))
			.thenExecute(mist::discard).thenSucceed();
	}

	/** Une couleur ne prend qu'une fois ; à la troisième, il s'écroule ; puis il repasse une couche de blanc. */
	@GameTest(maxTicks = 900)
	public void blankTakesColours(GameTestHelper helper) {
		wide(helper);
		GrandBlanc it = helper.spawn(CreatureSpawns.GRAND_BLANC, 2, 1, 3);
		LivingEntity p = heavy(helper, 6, 3);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = it.damageSources().mobAttack(p);
		it.setTarget(p);
		helper.startSequence()
			.thenWaitUntil(() -> {
				hold(helper, it, p);
				helper.assertTrue(p.getHealth() < 900, "Il devrait frapper sa proie");
			})
			.thenExecute(() -> {
				helper.assertTrue(it.taken(source, 10, cast("ember", caster)) == 10 && it.colours() == 1, "Première tache");
				helper.assertTrue(Math.abs(it.taken(source, 10, cast("rune_mill", caster)) - 2) < 0.01 && it.colours() == 1, "Le feu y est déjà");
				helper.assertTrue(it.taken(source, 10, cast("rime", caster)) == 10 && it.colours() == 2 && !it.stunned(), "Deuxième tache");
				it.taken(source, 10, cast("wind_crescent", caster));
				helper.assertTrue(it.colours() == 3 && it.stunned() && it.taken(source, 10, cast("ember", caster)) == 15, "Trois couleurs : il s'écroule, et tout porte");
			})
			.thenWaitUntil(() -> helper.assertTrue(!it.stunned() && it.colours() == 0, "Puis il repasse une couche"))
			.thenExecute(it::discard).thenSucceed();
	}

	/** Une géode se sent de loin ; sans elle, le monde sans nom n'a personne ici. */
	@GameTest
	public void geodeIsFound(GameTestHelper helper) {
		BlockPos at = helper.absolutePos(new BlockPos(3, 3, 3));
		for (BlockPos b : BlockPos.betweenClosed(1, 1, 1, 6, 6, 6)) {
			helper.setBlock(b, Blocks.SMOOTH_BASALT);
		}
		helper.assertTrue(CreatureSpawns.geodeNear(helper.getLevel(), at.offset(9, -4, 7)), "La géode est à portée");
		helper.succeed();
	}

	/** En haut, les coups glissent ; dans les genoux, il finit par tomber assis, et pleure ; puis il se relève. */
	@GameTest(maxTicks = 900)
	public void orphanFalls(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(-5, 0, -5, 12, 0, 12)) {
			helper.setBlock(b, Blocks.STONE);
		}
		Orphelin child = helper.spawn(CreatureSpawns.ORPHELIN, 3, 1, 3);
		LivingEntity p = prey(helper, 11, 3);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(9000);
		p.setHealth(9000);
		ServerPlayer caster = player(helper, 3, 11);
		caster.setGameMode(GameType.SPECTATOR);
		var source = child.damageSources().indirectMagic(caster, caster);
		helper.assertTrue(child.getBbHeight() > 9, "Il fait dix blocs");
		caster.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, child.position().add(0, 8, 0));
		helper.assertTrue(Math.abs(child.taken(source, 100, cast("rime", caster)) - 35) < 0.01 && child.gesture() != RaidPose.FALL, "En haut, les coups glissent");
		child.setTarget(p);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(p.getHealth() < 9000, "Son rocher devrait tomber sur sa proie"))
			.thenExecute(() -> caster.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, child.position().add(0, 1.5, 0)))
			.thenExecute(() -> helper.assertTrue(child.taken(source, 50, cast("rime", caster)) == 50 && child.gesture() == RaidPose.FALL, "Ses genoux devraient lâcher"))
			.thenWaitUntil(() -> helper.assertTrue(child.stunned() && child.form() == Orphelin.SITS, "Il devrait tomber assis"))
			.thenExecute(() -> helper.assertTrue(child.getBbHeight() < 7 && child.taken(source, 100, cast("rime", caster)) == 150, "Assis, tout porte"))
			.thenWaitUntil(() -> helper.assertTrue(!child.stunned() && child.form() == Orphelin.STANDS && child.getBbHeight() > 9, "Il devrait se relever"))
			.thenExecute(child::discard).thenSucceed();
	}

	/** Éparses, un coup en touche peu ; pliées, elles coupent et tout porte ; le vent les couche toutes. */
	@GameTest(maxTicks = 500)
	public void pagesFoldAndScatter(GameTestHelper helper) {
		floor(helper);
		FeuilleFolle pages = helper.spawn(CreatureSpawns.FEUILLE_FOLLE, 1, 1, 1);
		LivingEntity p = prey(helper, 5, 5);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = pages.damageSources().mobAttack(p);
		helper.assertTrue(Math.abs(pages.taken(source, 10, cast("rime", caster)) - 4.5) < 0.01, "Éparses, un sort en touche peu");
		pages.setTarget(p);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(pages.form() == FeuilleFolle.FOLDED && p.getHealth() < 900, "Pliées, elles devraient couper"))
			.thenExecute(() -> helper.assertTrue(pages.taken(source, 10, cast("rime", caster)) == 10, "Pliées, tout porte"))
			.thenWaitUntil(() -> helper.assertTrue(pages.form() == FeuilleFolle.LOOSE, "Elles devraient se déplier"))
			.thenExecute(() -> helper.assertTrue(pages.taken(source, 10, cast("wind_crescent", caster)) == 20 && pages.stunned(), "Le vent les emporte toutes"))
			.thenSucceed();
	}

	/** Il rature le premier coup, pas les suivants ; son trait raye le dernier sort du joueur. */
	@GameTest(maxTicks = 300)
	public void correctorStrikesOut(GameTestHelper helper) {
		floor(helper);
		Correcteur c = helper.spawn(CreatureSpawns.CORRECTEUR, 1, 1, 1);
		LivingEntity p = prey(helper, 5, 5);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		p.setHealth(900);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = c.damageSources().mobAttack(p);
		var swarm = cast("copper_swarm", caster);
		helper.assertTrue(c.taken(source, 10, swarm) == 12 && c.taken(source, 10, swarm) == 20, "Il ne rature que la première piqûre");
		Spell ember = SpellRegistry.get(Arcanum.id("ember"));
		Correcteur.noted(caster, ember);
		Correcteur.strikeOut(caster);
		helper.assertTrue(com.tsukanix.arcanum.spell.SpellCaster.cooldownLeft(caster, ember) > 100, "Le dernier sort devrait être rayé");
		com.tsukanix.arcanum.spell.SpellCaster.clearCooldowns(caster);
		c.setTarget(p);
		helper.succeedWhen(() -> helper.assertTrue(p.getHealth() < 900, "Son trait devrait toucher"));
	}

	/** Le même sort deux fois ne lui fait presque rien et il le rend ; trois sorts différents le font déborder. */
	@GameTest(maxTicks = 400)
	public void chapterCopies(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(-5, 0, -5, 12, 0, 12)) {
			helper.setBlock(b, Blocks.STONE);
		}
		ChapitreManquant book = helper.spawn(CreatureSpawns.CHAPITRE_MANQUANT, 2, 1, 2);
		LivingEntity p = prey(helper, 9, 9);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(9000);
		p.setHealth(9000);
		ServerPlayer caster = player(helper, 1, 1);
		caster.setGameMode(GameType.SPECTATOR);
		var source = book.damageSources().mobAttack(p);
		var first = cast("ember", caster);
		helper.assertTrue(book.taken(source, 100, first) == 100 && book.taken(source, 100, first) == 100 && book.form() == 1, "Un sort nouveau porte, tous ses coups avec");
		helper.assertTrue(Math.abs(book.taken(source, 100, cast("ember", caster)) - 15) < 0.01, "Le même, relancé, ne fait presque rien");
		book.setTarget(p);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(p.isOnFire() && p.getHealth() < 9000, "Il devrait rendre le feu"))
			.thenExecute(() -> {
				book.taken(source, 1, cast("rime", caster));
				book.taken(source, 1, cast("gust", caster));
				helper.assertTrue(book.form() == 3 && !book.stunned(), "Deux sorts ne suffisent pas");
				book.taken(source, 1, cast("rime", caster));
				helper.assertTrue(book.stunned() && book.form() == 0 && book.taken(source, 100, cast("rime", caster)) == 150, "Au troisième, il déborde");
			})
			.thenExecute(book::discard).thenSucceed();
	}

	/** Fermée, tout sonne sur elle ; la visière levée, tout entre ; givrée, elle casse pour un moment. */
	@GameTest(maxTicks = 400)
	public void emptyHelmOpens(GameTestHelper helper) {
		floor(helper);
		CasqueVide helm = helper.spawn(CreatureSpawns.CASQUE_VIDE, 1, 1, 3);
		LivingEntity pig = prey(helper, 6, 3);
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		pig.setHealth(900);
		ServerPlayer p = player(helper, 1, 7);
		p.setGameMode(GameType.SPECTATOR);
		var source = helm.damageSources().mobAttack(pig);
		helper.assertTrue(Math.abs(helm.taken(source, 10, cast("ember", p)) - 4) < 0.01, "Fermée, tout sonne dessus");
		helm.setTarget(pig);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(helm.form() == CasqueVide.OPEN, "La visière devrait se lever"))
			.thenExecute(() -> helper.assertTrue(helm.taken(source, 10, cast("ember", p)) == 10 && pig.getHealth() == 900, "Ouverte, tout entre, avant même le coup"))
			.thenWaitUntil(() -> helper.assertTrue(pig.getHealth() < 900, "Sa cendre devrait toucher"))
			.thenWaitUntil(() -> helper.assertTrue(helm.form() == CasqueVide.SHUT, "Elle se referme"))
			.thenExecute(() -> helper.assertTrue(helm.taken(source, 4, cast("rime", p)) == 8 && helm.brittle() && helm.taken(source, 10, cast("ember", p)) == 10, "Le givre la rend cassante"))
			.thenWaitUntil(() -> helper.assertTrue(!helm.brittle(), "Puis le fer dégèle"))
			.thenExecute(helm::discard).thenSucceed();
	}

	/** Enfouie, la terre la protège ; elle s'ouvre avant de mordre ; Plunge lui reste en travers de la gorge. */
	@GameTest(maxTicks = 500)
	public void trenchChokes(GameTestHelper helper) {
		floor(helper);
		GueuleDeTranchee maw = helper.spawn(CreatureSpawns.GUEULE_DE_TRANCHEE, 1, 1, 3);
		LivingEntity pig = prey(helper, 5, 3);
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		pig.setHealth(900);
		ServerPlayer p = player(helper, 1, 7);
		p.setGameMode(GameType.SPECTATOR);
		var source = maw.damageSources().mobAttack(pig);
		helper.assertTrue(Math.abs(maw.taken(source, 10, cast("ember", p)) - 3) < 0.01 && maw.getBbHeight() < 1, "Enfouie, la terre la protège");
		maw.setTarget(pig);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(maw.form() == GueuleDeTranchee.OPEN, "Elle devrait s'ouvrir"))
			.thenExecute(() -> helper.assertTrue(pig.getHealth() == 900 && maw.taken(source, 10, cast("ember", p)) == 15, "Ouverte, on frappe au fond de la gorge"))
			.thenWaitUntil(() -> helper.assertTrue(maw.form() == GueuleDeTranchee.CLENCHED && pig.getHealth() < 900, "Puis elle mord"))
			.thenExecute(() -> helper.assertTrue(maw.getBbHeight() > 1, "Refermée, elle dépasse"))
			.thenWaitUntil(() -> helper.assertTrue(maw.form() == GueuleDeTranchee.BURIED, "Puis elle s'enfouit"))
			.thenExecute(() -> { // sa proie s'envole : elle bâille et attend
				pig.setNoGravity(true);
				pig.snapTo(pig.position().add(0, 6, 0));
				pig.setOnGround(false);
			})
			.thenWaitUntil(() -> helper.assertTrue(maw.gesture() == RaidPose.SHIFT && maw.form() == GueuleDeTranchee.OPEN, "Elle devrait bâiller vers le ciel"))
			.thenExecute(() -> helper.assertTrue(maw.taken(source, 10, cast("plunge", p)) == 20 && maw.stunned(), "Plunge l'étouffe"))
			.thenExecute(maw::discard).thenSucceed();
	}

	/** Le fer du Canon ne craint rien ; son propre boulet, frappé en vol, lui revient, le blesse et l'assomme. */
	@GameTest(maxTicks = 700)
	public void cannonHearsItsShot(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(-3, 0, -3, 14, 0, 9)) {
			helper.setBlock(b, Blocks.STONE);
		}
		CanonSourd cannon = helper.spawn(CreatureSpawns.CANON_SOURD, 1, 1, 1);
		LivingEntity pig = prey(helper, 7, 7);
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		pig.setHealth(900);
		ServerPlayer p = player(helper, 1, 7);
		p.setGameMode(GameType.SPECTATOR);
		var source = cannon.damageSources().indirectMagic(p, p);
		helper.assertTrue(Math.abs(cannon.taken(source, 100, cast("rime", p)) - 40) < 0.01, "Le fer ne craint rien");
		cannon.setTarget(pig);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(pig.getHealth() < 900, "Le premier boulet devrait toucher"))
			.thenWaitUntil(() -> helper.assertTrue(shot(cannon) != null, "Il devrait tirer encore"))
			.thenExecuteAfter(2, () -> {
				Boulet b = shot(cannon);
				b.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(p), 1);
				helper.assertTrue(b.goesBack(), "Frappé, le boulet repart");
			})
			.thenWaitUntil(() -> helper.assertTrue(cannon.stunned() && cannon.getHealth() <= 206, "Il lui revient : " + cannon.getHealth()))
			.thenExecute(() -> helper.assertTrue(cannon.taken(source, 100, cast("rime", p)) == 150, "Assommé, tout porte"))
			.thenExecute(cannon::discard).thenSucceed();
	}

	private static Boulet shot(CanonSourd by) {
		return by.level().getEntitiesOfClass(Boulet.class, by.getBoundingBox().inflate(30), Mob::isAlive).stream().findFirst().orElse(null);
	}

	/** Les quatre rangs de la secte ont leur liste : ils ne décalent pas les monstres des mondes, et n'ont guère de vie. */
	@GameTest
	public void heirsStandApart(GameTestHelper helper) {
		floor(helper);
		helper.assertTrue(Heirs.all().size() == 4 && Heirs.all().stream().noneMatch(CreatureSpawns.all()::contains), "La secte est mêlée aux monstres des mondes");
		for (EntityType<? extends Heir> type : Heirs.all()) {
			Heir e = helper.spawn(type, 3, 1, 3);
			helper.assertTrue(e.getMaxHealth() <= (type == Heirs.NOTAIRE ? 140 : 24), "Trop solide : " + e.model());
			e.discard();
		}
		helper.succeed();
	}

	/** Chaque rang prévient, puis blesse une proie qui ne bouge pas. */
	@GameTest(maxTicks = 300)
	public void heirsWarnThenStrike(GameTestHelper helper) {
		floor(helper);
		LivingEntity p = prey(helper, 6, 3);
		p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
		p.setHealth(400);
		int[] rank = {0};
		Heir[] now = {null};
		boolean[] warned = {false};
		helper.onEachTick(() -> {
			if (rank[0] >= Heirs.all().size()) {
				return;
			}
			if (now[0] == null) {
				now[0] = helper.spawn(Heirs.all().get(rank[0]), Heirs.all().get(rank[0]) == Heirs.PORTE_CAGE ? 4 : 1, 1, 3);
				now[0].rest = 100;
				warned[0] = false;
				p.setHealth(400);
			}
			now[0].setTarget(p);
			warned[0] |= now[0].preparing();
			if (p.getHealth() < 400) {
				helper.assertTrue(warned[0], "Aucune annonce : " + now[0].model());
				now[0].discard();
				now[0] = null;
				p.clearFire();
				rank[0]++;
			}
		});
		helper.succeedWhen(() -> helper.assertTrue(rank[0] == 4, "N'a pas frappé : " + (now[0] == null ? "" : now[0].model())));
	}

	/** Le Ramasseur prend au fond du sac, et rend tout quand on le bat. */
	@GameTest(maxTicks = 60)
	public void heirGathererGivesBack(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = player(helper, 2, 2);
		p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 5));
		p.getInventory().setItem(20, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
		Ramasseur r = helper.spawn(Heirs.RAMASSEUR, 4, 1, 4);
		r.setNoAi(true);
		r.steal(p);
		helper.assertTrue(r.loaded() && p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 0 && p.getInventory().countItem(net.minecraft.world.item.Items.BREAD) == 5, "Il prend au fond du sac, jamais dans la main");
		r.hurtServer(helper.getLevel(), p.damageSources().indirectMagic(p, p), 100);
		helper.succeedWhen(() -> helper.assertItemEntityCountIs(net.minecraft.world.item.Items.DIAMOND, new BlockPos(4, 1, 4), 4, 3));
	}

	/** Un coup coupe la lecture du Récitant. */
	@GameTest(maxTicks = 100)
	public void heirReciterLosesHisLine(GameTestHelper helper) {
		floor(helper);
		LivingEntity p = prey(helper, 6, 3);
		Recitant r = helper.spawn(Heirs.RECITANT, 1, 1, 3);
		r.rest = 100;
		r.setTarget(p);
		helper.succeedWhen(() -> {
			if (r.preparing()) {
				r.hurtServer(helper.getLevel(), r.damageSources().generic(), 1);
			}
			helper.assertTrue(r.stunned(), "Il devrait perdre sa ligne");
		});
	}

	/** La cage protège les autres et son porteur ; cassée, elle ne protège plus personne et il reste sonné. */
	@GameTest
	public void heirCageShelters(GameTestHelper helper) {
		floor(helper);
		PorteCage cage = helper.spawn(Heirs.PORTE_CAGE, 2, 1, 2);
		Ramasseur one = helper.spawn(Heirs.RAMASSEUR, 4, 1, 4);
		Ramasseur two = helper.spawn(Heirs.RAMASSEUR, 5, 1, 2);
		var hit = one.damageSources().generic();
		one.hurtServer(helper.getLevel(), hit, 10);
		helper.assertTrue(Math.abs(one.getMaxHealth() - one.getHealth() - 10 * PorteCage.LEFT) < 0.01F, "À l'abri de la cage : " + one.getHealth());
		cage.hurtServer(helper.getLevel(), hit, PorteCage.CAGE + 1);
		helper.assertTrue(!cage.lit() && cage.stunned() && cage.getHealth() > cage.getMaxHealth() - 1, "La cage prend le coup, casse et le sonne : " + cage.getHealth());
		two.hurtServer(helper.getLevel(), hit, 10);
		helper.assertTrue(two.getHealth() == two.getMaxHealth() - 10, "Plus de cage, plus d'abri : " + two.getHealth());
		helper.succeed();
	}

	/** On ne tue pas le Notaire : il parle, puis il n'est plus là. */
	@GameTest(maxTicks = 120)
	public void heirNotaryLeaves(GameTestHelper helper) {
		floor(helper);
		Notaire n = helper.spawn(Heirs.NOTAIRE, 3, 1, 3);
		n.hurtServer(helper.getLevel(), n.damageSources().generic(), 1000);
		helper.assertTrue(n.isAlive() && n.beaten(), "Il devrait se rendre, pas mourir");
		n.hurtServer(helper.getLevel(), n.damageSources().generic(), 1000);
		helper.succeedWhen(() -> helper.assertTrue(n.isRemoved() && n.getHealth() > 0, "Il s'en va"));
	}

	/** Chaque monstre et chaque Héritier a son œuf, et l'œuf posé au sol fait vraiment naître celui qu'il annonce. */
	@GameTest
	public void eggsHatch(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = player(helper, 1, 1);
		ServerLevel level = helper.getLevel();
		BlockPos ground = helper.absolutePos(new BlockPos(4, 0, 4));
		List<EntityType<?>> types = Stream.<EntityType<?>>concat(CreatureSpawns.all().stream(), Heirs.all().stream()).toList();
		helper.assertTrue(List.copyOf(SpawnEggs.all().keySet()).equals(types), "Un œuf par créature, dans l'ordre");
		for (EntityType<?> type : types) {
			ItemStack egg = new ItemStack(SpawnEggs.all().get(type), 2);
			helper.assertTrue(SpawnEggItem.byId(type).orElseThrow().value() == egg.getItem(), "Le clic du milieu rend l'œuf de " + type);
			p.setItemInHand(InteractionHand.MAIN_HAND, egg);
			egg.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false)));
			var born = level.getEntities(type, new AABB(ground).inflate(6), e -> true);
			helper.assertTrue(born.size() == 1 && egg.getCount() == 1, type + " : " + born.size() + " né, il reste " + egg.getCount() + " œuf");
			born.getFirst().discard();
		}
		for (EntityType<?> part : List.of(CreatureSpawns.RACINE, CreatureSpawns.CIERGE, CreatureSpawns.ROCHER, CreatureSpawns.BOULET)) {
			helper.assertTrue(SpawnEggItem.byId(part).isEmpty(), part + " disparaît sans son maître : pas d'œuf");
		}
		helper.succeed();
	}

	/** Né d'un œuf, il reste là : aucun n'a besoin d'un camp, d'un pays ou du mode aventure pour vivre. */
	@GameTest(maxTicks = 120)
	public void hatchedStay(GameTestHelper helper) {
		floor(helper);
		List<Entity> born = new ArrayList<>();
		for (EntityType<?> type : SpawnEggs.all().keySet()) {
			Entity e = type.spawn(helper.getLevel(), new ItemStack(SpawnEggs.all().get(type)), null, helper.absolutePos(new BlockPos(4, 1, 4)), EntitySpawnReason.SPAWN_ITEM_USE, false, false);
			e.setPermanentlyInvulnerable(true); // serrés, ils se gênent : on ne regarde que ceux qui partiraient d'eux-mêmes
			born.add(e);
		}
		helper.runAfterDelay(80, () -> {
			for (Entity e : born) {
				helper.assertTrue(!e.isRemoved(), e.getType() + " a disparu tout seul");
			}
			born.forEach(Entity::discard);
			helper.succeed();
		});
	}
}
