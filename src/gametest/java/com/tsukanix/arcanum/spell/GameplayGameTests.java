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
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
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

	/** Sorts fondus dans un autre : leur ancien nom, et le bâton d'un ancien monde, donnent le sort gardé. */
	@GameTest(maxTicks = 20)
	public void mergedSpells(GameTestHelper helper) {
		String[][] pairs = {{"horizon_cut", "rift"}, {"storm_regalia", "thunder_dragon"}};
		for (String[] pair : pairs) {
			helper.assertTrue(SpellRegistry.get(Arcanum.id(pair[0])) == SpellRegistry.get(Arcanum.id(pair[1])), pair[0] + " doit donner " + pair[1]);
			helper.assertTrue(BuiltInRegistries.ITEM.getValue(Arcanum.id(pair[0] + "_staff")) == staff(pair[1]), "Le bâton " + pair[0] + " doit devenir celui de " + pair[1]);
		}
		helper.succeed();
	}

	/** Le terme « bêta » suit la liste {@link SpellTiers#BETA}, sur le nom du sort et sur celui du bâton, et nulle part ailleurs. */
	@GameTest(maxTicks = 20)
	public void betaNames(GameTestHelper helper) {
		for (String name : SpellTiers.BETA) {
			helper.assertTrue(SpellRegistry.get(Arcanum.id(name)) != null, "Sort bêta inconnu : " + name);
		}
		for (Spell spell : SpellRegistry.all()) {
			boolean beta = SpellTiers.BETA.contains(spell.id().getPath());
			helper.assertTrue(isBeta(spell.displayName()) == beta, "Nom du sort : " + spell.id());
			if (BuiltInRegistries.ITEM.getValue(Arcanum.id(spell.id().getPath() + "_staff")) instanceof SpellStaffItem item) {
				helper.assertTrue(isBeta(new ItemStack(item).getHoverName()) == beta, "Nom du bâton : " + spell.id());
			}
		}
		helper.succeed();
	}

	private static boolean isBeta(Component name) {
		return name.getContents() instanceof TranslatableContents text && text.getKey().equals(Spell.BETA_KEY);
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

	/** Un bâton d'avant un changement de tier suit le tier d'aujourd'hui et garde ses améliorations. */
	@GameTest(maxTicks = 20)
	public void staffFollowsTier(GameTestHelper helper) {
		ItemStack whale = new ItemStack(staff("sky_whale")); // enregistré au tier 4 : 3 lancements
		whale.set(StaffCharges.MAX, 3);
		whale.set(StaffCharges.LEFT, 1);
		helper.assertTrue(StaffCharges.left(whale) == 1 && StaffCharges.max(whale) == 8, "Tier 4 devenu 3 : " + StaffCharges.left(whale) + " / " + StaffCharges.max(whale));
		StaffCharges.refill(whale);
		helper.assertTrue(StaffCharges.left(whale) == 8, "Rechargé : " + StaffCharges.left(whale));
		ItemStack stars = new ItemStack(staff("star_sigils")); // enregistré au tier 3, avec une réserve : 9 lancements
		stars.set(StaffCharges.MAX, 9);
		stars.set(StaffCharges.LEFT, 9);
		stars.set(StaffCharges.RESERVE, 1);
		helper.assertTrue(StaffCharges.left(stars) == 4 && StaffCharges.max(stars) == 4, "Tier 3 devenu 4, réserve gardée : " + StaffCharges.left(stars) + " / " + StaffCharges.max(stars));
		helper.succeed();
	}

	/** La petite table recharge un tier 2, jamais un tier 3. */
	@GameTest(maxTicks = 20)
	public void smallRechargeTable(GameTestHelper helper) {
		for (String spell : new String[] {"starfall", "cyclone"}) {
			helper.setBlock(1, 1, 1, net.minecraft.world.level.block.Blocks.AIR);
			helper.setBlock(1, 1, 1, RechargeTable.SMALL);
			var table = (RechargeTable.TableEntity) helper.getBlockEntity(new BlockPos(1, 1, 1), RechargeTable.TableEntity.class);
			ItemStack stack = new ItemStack(staff(spell));
			while (StaffCharges.consume(stack)) {
				// vider le bâton
			}
			int tier = com.tsukanix.arcanum.spell.SpellTiers.of(staff(spell).spell());
			int slot = 1;
			for (var need : RechargeTable.needs(tier)) {
				table.setItem(slot++, new ItemStack(need.item(), need.count()));
			}
			table.setItem(0, stack);
			table.setChanged();
			helper.assertTrue(StaffCharges.left(stack) == (tier == 2 ? StaffCharges.max(stack) : 0), "Petite table, tier " + tier + " : " + StaffCharges.left(stack));
		}
		helper.succeed();
	}

	/** Rempart de mana : 80 % des dégâts absorbés, et un coup mortel (Soleil volé : 1000) laisse à un demi-cœur. */
	@GameTest(maxTicks = 40)
	public void manaBulwark(GameTestHelper helper) {
		ServerPlayer player = GameTestSupport.player(helper);
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		com.tsukanix.arcanum.mana.Mana.setInfinite(player, false);
		com.tsukanix.arcanum.mana.Mana.set(player, 100);
		helper.assertTrue(SpellCaster.press(player, Spells.MANA_BULWARK, p -> true), "Le Rempart de mana doit se lancer");
		helper.runAfterDelay(3, () -> {
			var magic = helper.getLevel().damageSources().magic();
			helper.assertTrue(com.tsukanix.arcanum.spell.impl.ManaBulwarkSpell.absorb(player, magic, 10F) == 2F, "Le rempart doit laisser passer 20 %");
			helper.assertFalse(player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 100)), "Poison bloqué");
			// Combo : on lance un autre sort sans relâcher, le rempart tient toujours.
			helper.assertTrue(SpellCaster.switchAway(player) && SpellCaster.press(player, Spells.EMBER) && SpellCaster.background(player).size() == 1, "Combo refusé");
			SpellCaster.release(player, true);
			// (Le joueur de test est protégé 3 s après son arrivée : on vérifie le calcul du rempart directement.)
			player.setHealth(20F);
			float taken = com.tsukanix.arcanum.spell.impl.ManaBulwarkSpell.absorb(player, magic, 1000F);
			helper.assertTrue(taken == 19F, "Coup mortel : il doit rester un demi-cœur (dégâts reçus " + taken + ")");
			helper.assertTrue(com.tsukanix.arcanum.mana.Mana.get(player).current() <= 80.5F, "Le sauvetage doit coûter 20 mana");
			SpellCaster.cancelAll(player);
			helper.assertTrue(SpellCaster.background(player).isEmpty(), "Rempart toujours là");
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
