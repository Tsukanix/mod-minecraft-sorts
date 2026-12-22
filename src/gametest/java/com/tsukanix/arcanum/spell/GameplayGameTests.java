package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.block.RechargeTable;
import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.world.Sanctuary;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

/** Vague 13 : table de rechargement, sanctuaire, bâtons vierges du Colisée, armure d'archimage. */
public class GameplayGameTests {
	private static SpellStaffItem staff(String spell) {
		return (SpellStaffItem) BuiltInRegistries.ITEM.getValue(Arcanum.id(spell + "_staff"));
	}

	/** Bâton vide + ingrédients de son tier dans la table : il est rechargé, les ingrédients sont consommés. */
	@GameTest(maxTicks = 20)
	public void rechargeTable(GameTestHelper helper) {
		helper.setBlock(1, 1, 1, RechargeTable.BLOCK);
		var table = (RechargeTable.TableEntity) helper.getBlockEntity(new BlockPos(1, 1, 1), RechargeTable.TableEntity.class);
		ItemStack stack = new ItemStack(staff("starfall")); // tier 2 (le tier 1 est illimité, vague 14)
		while (StaffCharges.consume(stack)) {
			// vider le bâton
		}
		table.setItem(0, stack);
		table.setItem(1, new ItemStack(Items.AMETHYST_SHARD, 1));
		table.setChanged();
		helper.assertTrue(StaffCharges.left(stack) == 0, "Pas assez d'ingrédients : le bâton ne doit pas être rechargé");
		// Tier 2 : 4 améthystes, 4 poudres lumineuses, 1 lingot d'or.
		table.setItem(2, new ItemStack(Items.AMETHYST_SHARD, 5));
		table.setItem(3, new ItemStack(Items.GLOWSTONE_DUST, 4));
		table.setItem(4, new ItemStack(Items.GOLD_INGOT, 1));
		table.setChanged();
		helper.assertTrue(StaffCharges.left(stack) == StaffCharges.max(stack), "Le bâton doit être rechargé à plein");
		int shards = table.getItem(1).getCount() + table.getItem(2).getCount();
		helper.assertTrue(shards == 2 && table.getItem(3).isEmpty() && table.getItem(4).isEmpty(),
			"Ingrédients mal consommés (améthyste restante : " + shards + ")");
		helper.succeed();
	}

	/** Rempart de mana : 60 % des dégâts absorbés, et un coup mortel (Soleil volé : 1000) laisse à un demi-cœur. */
	@GameTest(maxTicks = 40)
	public void manaBulwark(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		com.tsukanix.arcanum.mana.Mana.setInfinite(player, false);
		com.tsukanix.arcanum.mana.Mana.set(player, 100);
		helper.assertTrue(SpellCaster.press(player, Spells.MANA_BULWARK, p -> true), "Le Rempart de mana doit se lancer");
		helper.runAfterDelay(3, () -> {
			var magic = helper.getLevel().damageSources().magic();
			helper.assertTrue(com.tsukanix.arcanum.spell.impl.ManaBulwarkSpell.absorb(player, magic, 10F) == 4F, "Le rempart doit laisser passer 40 %");
			// (Le joueur de test est protégé 3 s après son arrivée : on vérifie le calcul du rempart directement.)
			player.setHealth(20F);
			float taken = com.tsukanix.arcanum.spell.impl.ManaBulwarkSpell.absorb(player, magic, 1000F);
			helper.assertTrue(taken == 19F, "Coup mortel : il doit rester un demi-cœur (dégâts reçus " + taken + ")");
			helper.assertTrue(com.tsukanix.arcanum.mana.Mana.get(player).current() <= 80.5F, "Le sauvetage doit coûter 20 mana");
			SpellCaster.release(player, false);
			GameTestSupport.remove(helper, player);
			helper.succeed();
		});
	}

	/** Le sanctuaire se construit et son coffre contient de 1 à 4 bâtons de sort ; les tiers 3 et 4 sont rares. */
	@GameTest(maxTicks = 20)
	public void sanctuary(GameTestHelper helper) {
		BlockPos chest = Sanctuary.build(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 4)), RandomSource.create(42));
		helper.assertTrue(helper.getLevel().getBlockEntity(chest) instanceof ChestBlockEntity, "Pas de coffre dans le sanctuaire");
		ChestBlockEntity box = (ChestBlockEntity) helper.getLevel().getBlockEntity(chest);
		int staffs = 0;
		for (int i = 0; i < box.getContainerSize(); i++) {
			if (box.getItem(i).getItem() instanceof SpellStaffItem s) {
				staffs++;
				helper.assertTrue(StaffCharges.left(box.getItem(i)) == StaffCharges.max(box.getItem(i)), "Bâton de sanctuaire pas plein");
				helper.assertTrue(SpellTiers.of(s.spell()) > 0, "Bâton sans tier");
			}
		}
		helper.assertTrue(staffs >= 1 && staffs <= 4, staffs + " bâtons dans le coffre (attendu : 1 à 4)");
		helper.succeed();
	}

	/** Un bâton vierge ne prend qu'un sort de son tier, puis devient le bâton dédié, plein. */
	@GameTest(maxTicks = 20)
	public void blankStaff(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Colosseum.blank(4)));
		helper.assertFalse(Colosseum.choose(player, Arcanum.id("ember")), "Un bâton de tier 4 ne doit pas prendre un sort de tier 1");
		helper.assertTrue(Colosseum.choose(player, Arcanum.id("stolen_sun")), "Choix d'un sort de tier 4 refusé");
		ItemStack held = player.getMainHandItem();
		helper.assertTrue(held.is(staff("stolen_sun")), "Le bâton vierge doit devenir le bâton du Soleil volé");
		helper.assertTrue(StaffCharges.left(held) == SpellTiers.charges(4), "Le bâton choisi doit avoir les lancements du tier 4");
		helper.assertFalse(Colosseum.choose(player, Arcanum.id("singularity")), "Le choix doit être définitif");
		GameTestSupport.remove(helper, player);
		helper.succeed();
	}

	/** Cherché à l'usage : Fabric mélange l'ordre des mods en développement, cette classe peut être chargée avant Arcanum. */
	@SuppressWarnings("unchecked")
	private static net.minecraft.core.component.DataComponentType<Boolean> matchItem() {
		return (net.minecraft.core.component.DataComponentType<Boolean>) java.util.Objects.requireNonNull(
			BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(Arcanum.id("match_item")));
	}

	/** Emplacements occupés par l'équipement de partie : 11 bâtons + 4 pièces d'armure + 1 pile de pommes d'or = 16. */
	private static int matchItems(ServerPlayer player) {
		int n = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			n += player.getInventory().getItem(i).has(matchItem()) ? 1 : 0;
		}
		return n;
	}

	/** Coup mortel porté par {@code killer} ; vrai si le jeu laisse la vraie mort arriver. */
	private static boolean kill(ServerPlayer victim, ServerPlayer killer) {
		return net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.invoker()
			.allowDeath(victim, victim.level().damageSources().indirectMagic(killer, killer), 1000F);
	}

	/** Partie de Colisée à deux : préparation protégée, vies, score, élimination, fin, et tout est rendu. */
	@GameTest(maxTicks = 900, environment = "arcanum:colosseum")
	public void colosseumMatch(GameTestHelper helper) {
		GameTestSupport.floor(helper);
		ServerPlayer a = GameTestSupport.player(helper);
		ServerPlayer b = GameTestSupport.player(helper);
		var mode = b.gameMode.getGameModeForPlayer();
		Vec3 home = b.position();
		b.getInventory().add(new ItemStack(Items.DIAMOND));
		var match = Colosseum.start(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 4)), 5, 2, java.util.List.of(a, b));
		helper.assertTrue(matchItems(a) == 16 && matchItems(b) == 16, "Équipement incomplet : " + matchItems(a) + " et " + matchItems(b));
		helper.assertTrue(b.getInventory().countItem(Colosseum.blank(4)) == 2, "Il faut 2 bâtons de tier 4");
		helper.assertTrue(b.getInventory().countItem(Items.GOLDEN_APPLE) == 64, "Il faut 64 pommes d'or");
		helper.assertTrue(ArchmageArmor.wearsFullSet(b) && b.getMaxHealth() == 40F && b.getHealth() == 40F, "Armure portée et vie doublée (vie " + b.getHealth() + ")");
		helper.assertTrue(b.getInventory().countItem(Items.DIAMOND) == 0, "Les affaires du joueur doivent être mises de côté");
		helper.assertTrue(b.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.SURVIVAL, "Les combattants doivent être en survie");
		SpellContext ctx = new SpellContext(Spells.EMBER, a);
		helper.assertFalse(ctx.canAffect(b), "Un sort ne doit rien faire pendant la préparation");
		helper.assertFalse(kill(b, a), "Pas de vraie mort pendant la préparation");
		helper.assertTrue(match.lives(b) == 2, "Aucune vie perdue pendant la préparation");
		int fight = com.tsukanix.arcanum.arena.ArenaMatch.PREP_TICKS + 5;
		int shield = com.tsukanix.arcanum.arena.ArenaMatch.SHIELD_TICKS + 5;
		helper.runAfterDelay(fight, () -> {
			// Équipement entamé avant la mort : un bâton choisi et vidé, un bâton perdu, pommes mangées, casque retiré.
			ItemStack used = new ItemStack(staff("starfall"));
			used.set(matchItem(), true);
			while (StaffCharges.consume(used)) {
				// vider le bâton
			}
			b.getInventory().clearContent();
			b.getInventory().setItem(0, used);
			helper.assertTrue(ctx.canAffect(b), "Les sorts doivent toucher l'adversaire après la préparation");
			helper.assertFalse(kill(b, a), "La vraie mort doit être refusée");
			helper.assertTrue(match.lives(b) == 1 && match.kills(a) == 1, "Une vie en moins, une élimination en plus");
			helper.assertFalse(kill(b, a), "La vraie mort doit être refusée");
			helper.assertTrue(match.lives(b) == 1, "Protégé : pas de deuxième vie perdue tout de suite");
			helper.assertFalse(ctx.canAffect(b), "Protégé après la réapparition");
		});
		helper.runAfterDelay(fight + shield, () -> {
			helper.assertFalse(match.over(), "La partie doit continuer");
			helper.assertTrue(matchItems(b) == 16 && b.getInventory().countItem(Items.GOLDEN_APPLE) == 64 && b.getMaxHealth() == 40F,
				"Après la réapparition, tout l'équipement doit être rendu");
			ItemStack staff = b.getInventory().getItem(0);
			helper.assertTrue(staff.is(staff("starfall")) && StaffCharges.left(staff) == StaffCharges.max(staff), "Le bâton choisi doit rester choisi et être rechargé");
			helper.assertFalse(kill(b, a), "La vraie mort doit être refusée");
			helper.assertTrue(match.lives(b) == 0 && match.kills(a) == 2, "Dernière vie perdue");
		});
		helper.runAfterDelay(fight + shield + 3, () -> {
			helper.assertTrue(match.over() && !Colosseum.active(), "La partie doit finir quand il reste un seul combattant");
			helper.assertTrue(b.gameMode.getGameModeForPlayer() == mode, "Le mode de jeu doit être rendu");
			helper.assertTrue(Math.hypot(b.getX() - home.x, b.getZ() - home.z) < 1, "Le joueur doit revenir à sa place");
			helper.assertTrue(matchItems(a) == 0 && matchItems(b) == 0, "L'équipement de partie doit être repris");
			helper.assertTrue(b.getMaxHealth() == 20F, "La vie doublée doit s'arrêter avec la partie");
			helper.assertTrue(b.getInventory().countItem(Items.DIAMOND) == 1, "Le joueur doit retrouver ses affaires");
			helper.assertTrue(kill(b, a), "Hors partie, la mort redevient normale");
			GameTestSupport.remove(helper, a);
			GameTestSupport.remove(helper, b);
			helper.succeed();
		});
	}

	/** Le bâton choisi pendant une partie reste un bâton de partie ; un départ rend tout et fait gagner l'autre. */
	@GameTest(maxTicks = 40, environment = "arcanum:colosseum_2")
	public void colosseumLeave(GameTestHelper helper) {
		GameTestSupport.floor(helper);
		ServerPlayer a = GameTestSupport.player(helper);
		ServerPlayer b = GameTestSupport.player(helper);
		var match = Colosseum.start(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 4)), 5, 3, java.util.List.of(a, b));
		ItemStack blank = new ItemStack(Colosseum.blank(4));
		blank.set(matchItem(), true);
		a.setItemInHand(InteractionHand.MAIN_HAND, blank);
		helper.assertTrue(Colosseum.choose(a, Arcanum.id("stolen_sun")) && a.getMainHandItem().has(matchItem()),
			"Le bâton choisi doit rester un bâton de partie");
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(b.connection, helper.getLevel().getServer());
		helper.assertTrue(matchItems(b) == 0, "Le joueur qui part doit rendre ses bâtons");
		helper.runAfterDelay(3, () -> {
			helper.assertTrue(match.over(), "Il ne reste qu'un combattant : la partie doit finir");
			helper.assertTrue(matchItems(a) == 0, "Équipement repris à la fin");
			GameTestSupport.remove(helper, a);
			GameTestSupport.remove(helper, b);
			helper.succeed();
		});
	}

	/** Armure complète : double saut, esquive, temps de recharge séparés, pas de dégâts de chute. */
	@GameTest(maxTicks = 20)
	public void archmageArmor(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 4.5), 0);
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); // en créatif, aucun dégât de chute de toute façon
		ArchmageArmor.move(player, 0);
		helper.assertTrue(player.getDeltaMovement().y < 1, "Sans l'armure, pas de saut");
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ArchmageArmor.HOOD));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ArchmageArmor.ROBE));
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ArchmageArmor.LEGGINGS));
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ArchmageArmor.BOOTS));
		ArchmageArmor.resetCooldowns(player);
		ArchmageArmor.move(player, 0);
		helper.assertTrue(Math.abs(player.getDeltaMovement().y - ArchmageArmor.JUMP_SPEED) < 1.0E-6, "Le double saut doit lancer vers le haut");
		ArchmageArmor.move(player, 1); // esquive en l'air : son propre temps de recharge
		Vec3 v = player.getDeltaMovement();
		helper.assertTrue(Math.hypot(v.x, v.z) > 3, "L'esquive doit lancer loin vers l'avant");
		player.setDeltaMovement(Vec3.ZERO);
		ArchmageArmor.move(player, 0);
		helper.assertTrue(player.getDeltaMovement().y == 0, "Pendant le temps de recharge, pas de second saut");
		helper.assertFalse(player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().fall(), 10), "Pas de dégâts de chute avec l'armure");
		GameTestSupport.remove(helper, player);
		helper.succeed();
	}

	/** Métropole du Royaume médiéval : une case contient une grappe d'environ 40 quartiers (≈ 50 cités en surface). */
	@GameTest(maxTicks = 20)
	public void cityCluster(GameTestHelper helper) {
		var p = new com.tsukanix.arcanum.world.CityClusterPlacement(200, 52, 5, 41813371, true);
		int n = 0;
		for (int x = -300; x < 300; x++) {
			for (int z = -300; z < 300; z++) {
				if (p.isCityChunk(1234L, x, z)) {
					n++;
				}
			}
		}
		helper.assertTrue(n >= 300 && n <= 400, n + " petits quartiers dans la métropole (attendu : 300 à 400, une seule métropole)");
		helper.assertTrue(p.isCityChunk(1234L, 0, 0) && !p.isCityChunk(98765L, 300, 300), "La métropole unique doit être centrée sur l'origine");
		helper.succeed();
	}
}