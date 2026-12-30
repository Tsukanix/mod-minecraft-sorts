package com.tsukanix.arcanum.infusion;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.bar.SecondBar;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;
import com.tsukanix.arcanum.weapon.ElementArrowItem;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Mettre un sort dans un objet : les règles de la table, chaque façon de perdre l'objet, et la triche par copie. */
public class InfusionGameTests {
	private static Spell big() {
		return SpellRegistry.all().stream().filter(s -> s.id().getPath().equals("falcon_shell")).findFirst().orElseThrow();
	}

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = Guests.invite(helper);
		p.getInventory().clearContent();
		p.setGameMode(GameType.SURVIVAL);
		p.snapTo(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
		return p;
	}

	/** Un objet qui porte le grand sort de Braséane. */
	private static ItemStack infused(ServerPlayer p, ItemStack stack) {
		Infusion.infuse(p, stack, big(), WorldOre.FORGE_HEART, ItemStack.EMPTY);
		return stack;
	}

	private static boolean out(ServerPlayer p) {
		return Memories.of(p.level().getServer(), p.getUUID()).bound().containsKey(big().id());
	}

	/** Le bâton des souvenirs : les sorts du Bassin de celui qui le tient, aucun autre, et son choix à part de celui du bâton maître. */
	@GameTest
	public void memoryStaffFollowsTheBasin(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		Spell small = SpellRegistry.all().stream().filter(s -> s.id().getPath().equals("ember")).findFirst().orElseThrow();
		Spell unknown = SpellRegistry.all().stream().filter(s -> s.id().getPath().equals("rift")).findFirst().orElseThrow();
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MEMORY_STAFF));
		helper.assertTrue(StaffItem.isStaff(p.getMainHandItem()) && Loadout.held(p).selectedSpell() == null, "Un Bassin vide ne prête rien");
		Memories.learn(p, big());
		helper.assertTrue(Loadout.held(p).selectedSpell() == big(), "Un sort appris arrive tout de suite dans le bâton");
		Memories.learn(p, small);
		helper.assertTrue(Loadout.held(p).slots().equals(Memories.spells(p).stream().map(Spell::id).toList()), "Le bâton a exactement les sorts du Bassin");
		helper.assertTrue(Loadout.held(p).selectedSpell() == big(), "Apprendre un sort ne change pas le sort choisi");
		helper.assertTrue(Loadout.held(p).select(unknown.id()).selectedSpell() == big(), "Un sort jamais appris ne se choisit pas");
		infused(p, new ItemStack(Items.IRON_SWORD));
		helper.assertTrue(Loadout.held(p).slots().contains(big().id()), "Un souvenir placé dans un objet reste dans le bâton");
		ServerPlayer friend = player(helper);
		friend.setItemInHand(InteractionHand.MAIN_HAND, p.getMainHandItem().copy());
		helper.assertTrue(Loadout.held(friend).slots().isEmpty(), "Prêté, le bâton suit la mémoire de l'autre joueur");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STAFF));
		helper.assertTrue(Loadout.held(p).slots().contains(unknown.id()), "Le bâton maître garde tous les sorts");
		helper.succeed();
	}

	private static void back(GameTestHelper helper, ServerPlayer p, String how) {
		helper.assertTrue(!out(p), "Souvenir perdu pour toujours : " + how);
		helper.assertTrue(Memories.spells(p).contains(big()), "Sort oublié : " + how);
	}

	private static ItemEntity drop(GameTestHelper helper, ServerPlayer p) {
		ItemEntity e = new ItemEntity(helper.getLevel(), p.getX(), p.getY(), p.getZ(), infused(p, new ItemStack(Items.IRON_SWORD)));
		helper.getLevel().addFreshEntity(e);
		helper.assertTrue(out(p), "Le souvenir devrait être dans l'objet");
		return e;
	}

	@GameTest
	public void lostByWear(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ItemStack sword = infused(p, new ItemStack(Items.WOODEN_SWORD));
		sword.hurtAndBreak(1, helper.getLevel(), p, i -> { });
		helper.assertTrue(out(p), "Un seul coup ne doit rien rendre");
		sword.hurtAndBreak(9999, helper.getLevel(), p, i -> { });
		helper.assertTrue(sword.isEmpty(), "L'épée devrait être cassée");
		back(helper, p, "usure");
		helper.succeed();
	}

	@GameTest
	public void lostByMeal(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ItemStack apple = infused(p, new ItemStack(Items.GOLDEN_APPLE));
		apple.finishUsingItem(helper.getLevel(), p);
		back(helper, p, "repas");
		helper.succeed();
	}

	@GameTest
	public void lostByPlacing(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ItemStack stone = infused(p, new ItemStack(Items.STONE));
		p.setItemInHand(InteractionHand.MAIN_HAND, stone);
		helper.setBlock(3, 1, 3, Blocks.STONE);
		BlockPos floor = helper.absolutePos(new BlockPos(3, 1, 3));
		((BlockItem) Items.STONE).place(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, stone, new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false)));
		helper.assertTrue(stone.isEmpty(), "Le bloc devrait être posé");
		back(helper, p, "bloc posé");
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void lostByFire(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		for (BlockPos b : BlockPos.betweenClosed(2, 1, 2, 4, 2, 4)) {
			helper.setBlock(b, b.getY() == 1 || b.getX() != 3 || b.getZ() != 3 ? Blocks.STONE : Blocks.LAVA);
		}
		ItemEntity e = drop(helper, p);
		e.snapTo(helper.absoluteVec(new Vec3(3.5, 2.3, 3.5)));
		e.setDeltaMovement(Vec3.ZERO);
		helper.succeedWhen(() -> back(helper, p, "lave"));
	}

	@GameTest(maxTicks = 100)
	public void lostInVoid(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		drop(helper, p).setPos(p.getX(), helper.getLevel().getMinY() - 80, p.getZ());
		helper.succeedWhen(() -> back(helper, p, "vide"));
	}

	@GameTest(maxTicks = 100)
	public void lostByExplosion(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ItemEntity e = drop(helper, p);
		p.snapTo(p.position().add(0, 40, 0));
		helper.getLevel().explode(null, e.getX(), e.getY() + 0.2, e.getZ(), 3, Level.ExplosionInteraction.NONE);
		helper.succeedWhen(() -> back(helper, p, "explosion"));
	}

	@GameTest(maxTicks = 100)
	public void lostByTime(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ItemEntity e = drop(helper, p);
		e.setPickUpDelay(200);
		e.makeFakeItem(); // un tick avant de disparaître
		helper.succeedWhen(() -> back(helper, p, "oubli au sol"));
	}

	/** Ramasser l'objet n'est pas le perdre. */
	@GameTest(maxTicks = 100)
	public void pickedUp(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ItemEntity e = drop(helper, p);
		e.setNoPickUpDelay();
		e.playerTouch(p);
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(e.isRemoved() && out(p), "Un objet ramassé garde son souvenir");
			helper.succeed();
		});
	}

	/** Une copie de l'objet s'éteint dès que l'autre a servi, et rappeler le souvenir éteint les deux. */
	@GameTest
	public void noCopy(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ItemStack real = infused(p, new ItemStack(Items.IRON_SWORD));
		ItemStack copy = real.copy();
		Infusion.launched(p, real, big());
		helper.assertTrue(Infusion.ready(p, real), "L'objet qui vient de servir doit rester vivant");
		helper.assertTrue(!Infusion.ready(p, copy), "La copie aurait dû s'éteindre");
		helper.assertTrue(Infusion.of(copy) == null && !copy.hasFoil(), "Une copie éteinte redevient ordinaire");
		ItemStack second = infused(p, new ItemStack(Items.IRON_AXE));
		helper.assertTrue(!Infusion.ready(p, real) && Infusion.ready(p, second), "Un seul objet à la fois par grand sort");
		// détruire un objet déjà éteint ne rend pas le souvenir de l'objet vivant
		Memories.lost(p.level().getServer(), new Infusion(big().id(), "", p.getUUID(), 42));
		helper.assertTrue(Infusion.ready(p, second), "Une vieille copie détruite ne doit rien changer");
		helper.succeed();
	}

	/** Infuser ailleurs un grand sort éteint tout de suite l'arme que l'on porte, dans la main comme dans la deuxième barre. */
	@GameTest
	public void movingTheSpellShowsAtOnce(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ItemStack bow = infused(p, new ItemStack(Items.BOW));
		p.getInventory().setItem(4, bow);
		ItemStack sword = infused(p, new ItemStack(Items.IRON_SWORD));
		helper.assertTrue(Infusion.of(p.getInventory().getItem(4)) == null, "L'arc porté aurait dû s'éteindre tout de suite");
		p.getInventory().setItem(4, sword);
		helper.assertTrue(SecondBar.swap(p), "Les barres auraient dû s'échanger");
		ItemStack axe = infused(p, new ItemStack(Items.IRON_AXE));
		helper.assertTrue(SecondBar.stacks(p).stream().allMatch(s -> Infusion.of(s) == null), "L'épée de la deuxième barre aurait dû s'éteindre");
		helper.assertTrue(Infusion.ready(p, axe), "Le nouvel objet doit garder le sort");
		helper.succeed();
	}

	/** L'objet garde son usage, son sort se recharge, et retirer le sort le rend ordinaire. */
	@GameTest
	public void keepsItsUse(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ItemStack apple = infused(p, new ItemStack(Items.APPLE));
		helper.assertTrue(apple.has(DataComponents.FOOD) && apple.getMaxStackSize() == 1, "La pomme reste une pomme, mais seule");
		helper.assertTrue(StaffItem.spellOf(apple) == big() && !StaffItem.isStaff(apple), "Le sort se lit sans que l'objet devienne un bâton");
		helper.assertTrue(StaffCharges.left(apple) == 0 && StaffCharges.max(apple) == StaffCharges.maxFor(big()), "Un grand souvenir sort vide du Bassin");
		Infusion.strip(apple);
		helper.assertTrue(ItemStack.isSameItemSameComponents(apple, new ItemStack(Items.APPLE)), "Sans sort, elle est comme neuve : " + apple.getComponentsPatch());
		helper.succeed();
	}

	private static InfusionMenu menu(ServerPlayer p, int shelves) {
		return new InfusionMenu(1, p.getInventory(), new InfusionTable.Opening(Memories.spells(p).stream().map(Spell::id).toList(), shelves, true), ContainerLevelAccess.NULL);
	}

	/** La table : ce qu'elle refuse, ce qu'elle consomme, et l'objet qui sert de source. */
	@GameTest
	public void table(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		p.giveExperienceLevels(60);
		InfusionMenu m = menu(p, 5);
		m.getSlot(InfusionMenu.OBJECT).set(new ItemStack(Items.IRON_SWORD));
		want(helper, m, InfusionMenu.Problem.SPELL);
		m.getSlot(InfusionMenu.SOURCE).set(ModItems.staff(big()));
		m.getSlot(InfusionMenu.ORE).set(new ItemStack(Items.AMETHYST_SHARD, 8));
		want(helper, m, InfusionMenu.Problem.WRONG_ORE);
		m.getSlot(InfusionMenu.ORE).set(new ItemStack(WorldOre.FORGE_HEART.gem(), 5));
		want(helper, m, InfusionMenu.Problem.NONE);
		helper.assertTrue(m.clickMenuButton(p, InfusionMenu.INFUSE), "L'infusion devrait réussir");
		ItemStack sword = m.getSlot(InfusionMenu.OBJECT).getItem();
		helper.assertTrue(Infusion.spellOf(sword) == big() && StaffCharges.left(sword) == StaffCharges.max(sword), "Les lancements du bâton suivent");
		helper.assertTrue(!m.getSlot(InfusionMenu.SOURCE).hasItem() && m.getSlot(InfusionMenu.ORE).getItem().getCount() == 2, "Le bâton et trois minerais sont consommés");
		helper.assertTrue(p.experienceLevel == 60 - InfusionMenu.levels(big()), "Les niveaux sont payés une fois");
		// l'épée devient la source d'une pelle : le sort passe, l'épée reste, sans son sort
		m.getSlot(InfusionMenu.ORE).set(new ItemStack(WorldOre.FORGE_HEART.gem(), 3));
		m.getSlot(InfusionMenu.SOURCE).set(sword.copy());
		m.getSlot(InfusionMenu.OBJECT).set(new ItemStack(Items.IRON_SHOVEL));
		helper.assertTrue(m.clickMenuButton(p, InfusionMenu.INFUSE), "Un objet infusé peut servir de source");
		helper.assertTrue(Infusion.ready(p, m.getSlot(InfusionMenu.OBJECT).getItem()) && Infusion.of(m.getSlot(InfusionMenu.SOURCE).getItem()) == null, "Le sort est passé dans la pelle");
		InfusionMenu few = menu(p, 4);
		few.getSlot(InfusionMenu.OBJECT).set(new ItemStack(Items.IRON_SWORD));
		few.clickMenuButton(p, Memories.spells(p).indexOf(big()));
		want(helper, few, InfusionMenu.Problem.SHELVES);
		helper.assertTrue(!few.clickMenuButton(p, InfusionMenu.INFUSE), "Le serveur refuse sans assez de bibliothèques");
		helper.succeed();
	}

	/** Une flèche et un bâton : le bâton est détruit, la flèche prend son élément, et rien d'autre n'est demandé. */
	@GameTest
	public void arrowTakesTheElement(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		InfusionMenu m = menu(p, 0);
		m.getSlot(InfusionMenu.OBJECT).set(new ItemStack(Items.ARROW));
		want(helper, m, InfusionMenu.Problem.SPELL);
		m.getSlot(InfusionMenu.SOURCE).set(ModItems.staff(big()));
		want(helper, m, InfusionMenu.Problem.NONE);
		helper.assertTrue(m.clickMenuButton(p, InfusionMenu.INFUSE), "La fusion devrait réussir");
		ItemStack arrow = m.getSlot(InfusionMenu.OBJECT).getItem();
		helper.assertTrue(arrow.is(ElementArrowItem.of(Element.of(big()))) && arrow.getCount() == 1 && Infusion.of(arrow) == null, "Mauvaise flèche : " + arrow);
		helper.assertTrue(!m.getSlot(InfusionMenu.SOURCE).hasItem(), "Le bâton doit être détruit");
		helper.assertTrue(Memories.spells(p).contains(big()), "Le sort du bâton reste appris");
		// le même élément gâcherait un bâton ; un autre le remplace
		m.getSlot(InfusionMenu.SOURCE).set(ModItems.staff(big()));
		want(helper, m, InfusionMenu.Problem.SAME);
		helper.assertTrue(!m.clickMenuButton(p, InfusionMenu.INFUSE) && m.getSlot(InfusionMenu.SOURCE).hasItem(), "Un bâton gâché");
		Spell rime = SpellRegistry.all().stream().filter(s -> s.id().getPath().equals("rime")).findFirst().orElseThrow();
		m.getSlot(InfusionMenu.SOURCE).set(ModItems.staff(rime));
		helper.assertTrue(m.clickMenuButton(p, InfusionMenu.INFUSE), "Un autre élément devrait la changer");
		helper.assertTrue(m.getSlot(InfusionMenu.OBJECT).getItem().is(ElementArrowItem.of(Element.FROST)), "Elle devrait être de givre");
		helper.succeed();
	}

	private static void want(GameTestHelper helper, InfusionMenu m, InfusionMenu.Problem want) {
		helper.assertTrue(m.problem() == want, "Attendu " + want + ", trouvé " + m.problem());
	}

	/** Chaque sort de tier 3 ou 4 a son monde ; les petits n'en ont pas. */
	@GameTest
	public void everySpellHasAWorld(GameTestHelper helper) {
		for (Spell s : SpellRegistry.all()) {
			helper.assertTrue(SpellWorlds.of(s).isEmpty() == SpellTiers.of(s) <= 2, "Monde à revoir : " + s.id());
		}
		helper.succeed();
	}

	/** Les bibliothèques ne comptent qu'une fois chacune, et celles posées trop loin ne comptent pas. */
	@GameTest
	public void shelves(GameTestHelper helper) {
		BlockPos table = helper.absolutePos(new BlockPos(3, 1, 3));
		helper.setBlock(1, 1, 3, WorldShelf.BRASEANE.block());
		helper.setBlock(1, 2, 3, WorldShelf.BRASEANE.block());
		helper.assertTrue(WorldShelf.around(helper.getLevel(), table) == 1, "Deux fois la même n'en font qu'une");
		helper.setBlock(5, 1, 3, WorldShelf.NOM.block());
		helper.assertTrue(WorldShelf.around(helper.getLevel(), table) == 2, "Deux bibliothèques différentes");
		helper.succeed();
	}

	/** Le cadeau de chaque minerai, une fois : au lanceur, à la cible, aux voisins. */
	@GameTest
	public void everyOreGivesItsGift(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		Zombie z = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 3);
		Zombie near = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 3);
		z.setNoAi(true);
		near.setNoAi(true);
		WorldOre.FORGE_HEART.gift(p, z);
		helper.assertTrue(z.isOnFire(), "Cœur de forge : rien ne brûle");
		WorldOre.TIDE_PEARL.gift(p, z);
		helper.assertTrue(z.hasEffect(MobEffects.SLOWNESS) && Combat.has(z, Mark.WET), "Perle de marée : ni mouillé ni ralenti");
		WorldOre.VIGIL_TEAR.gift(p, z);
		helper.assertTrue(Combat.has(z, Mark.CHILLED), "Larme de veille : pas refroidi");
		WorldOre.NOON_GLASS.gift(p, z);
		helper.assertTrue(z.hasEffect(MobEffects.GLOWING), "Verre de Midi : invisible à travers les murs");
		p.setHealth(10);
		WorldOre.SAPSTONE.gift(p, z);
		helper.assertTrue(p.getHealth() == 11, "Sève-pierre : pas de vie rendue");
		WorldOre.WATCHSTONE.launched(p);
		helper.assertTrue(p.hasEffect(MobEffects.ABSORPTION), "Veilleuse : pas de bouclier");
		Mana.set(p, 10);
		WorldOre.HARD_INK.launched(p);
		helper.assertTrue(Mana.get(p).current() == 13, "Encre dure : mana " + Mana.get(p).current());
		float before = near.getHealth();
		WorldOre.GIANT_BONE.gift(p, z);
		helper.assertTrue(near.getHealth() < before, "Os de géant : le voisin n'a rien senti");
		before = z.getHealth();
		WorldOre.CINDER_IRON.gift(p, z);
		helper.assertTrue(z.getHealth() == before, "Fer de cendre : un monstre ordinaire ne doit rien sentir de plus");
		z.addTag(CombatRules.RAID_TAG);
		WorldOre.CINDER_IRON.gift(p, z);
		helper.assertTrue(z.getHealth() < before, "Fer de cendre : rien contre un gardien");
		WorldOre.FEAST_AMBER.gift(p, z);
		helper.assertTrue(Mana.get(p).current() == 13, "Ambre de fête : la cible est encore debout");
		z.setHealth(0);
		WorldOre.FEAST_AMBER.gift(p, z);
		helper.assertTrue(Mana.get(p).current() == 19, "Ambre de fête : mana " + Mana.get(p).current());
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		Infusion.infuse(p, sword, big(), WorldOre.PLUMESTONE, ItemStack.EMPTY);
		helper.assertTrue(Infusion.reach(p, big()) == 1, "Pierre-plume : avant le lancement");
		Infusion.casting(p, sword, big());
		helper.assertTrue(Infusion.reach(p, big()) > 1, "Pierre-plume : pas plus loin");
		Infusion.casting(p, ItemStack.EMPTY, big());
		helper.assertTrue(Infusion.reach(p, big()) == 1, "Pierre-plume : un bâton n'en profite pas");
		helper.succeed();
	}

	/** L'écran de la table pose lui-même les ingrédients ; la petite table s'arrête au tier 2. */
	@GameTest
	public void rechargeFills(GameTestHelper helper) {
		BlockPos at = new BlockPos(2, 2, 2);
		helper.setBlock(at, com.tsukanix.arcanum.block.RechargeTable.SMALL);
		var table = helper.getBlockEntity(at, com.tsukanix.arcanum.block.RechargeTable.TableEntity.class);
		ServerPlayer p = com.tsukanix.arcanum.Guests.invite(helper);
		p.getInventory().clearContent();
		var staffs = com.tsukanix.arcanum.item.ModItems.spellStaffs();
		ItemStack low = new ItemStack(staffs.stream().filter(i -> com.tsukanix.arcanum.spell.SpellTiers.of(i.spell()) == 2).findFirst().orElseThrow());
		low.set(com.tsukanix.arcanum.item.StaffCharges.LEFT, 0);
		var menu = (com.tsukanix.arcanum.block.RechargeMenu) table.createMenu(1, p.getInventory(), p);
		table.setItem(0, low);
		var needs = com.tsukanix.arcanum.block.RechargeTable.needs(2);
		p.getInventory().add(new ItemStack(needs.getFirst().item(), needs.getFirst().count()));
		helper.assertTrue(!menu.clickMenuButton(p, 0), "Il manque des ingrédients");
		needs.forEach(n -> p.getInventory().add(new ItemStack(n.item(), n == needs.getFirst() ? 1 : n.count() + 1)));
		helper.assertTrue(menu.clickMenuButton(p, 0), "Tout y est");
		helper.assertTrue(com.tsukanix.arcanum.item.StaffCharges.left(table.getItem(0)) > 0, "Le bâton devrait être plein");
		needs.forEach(n -> helper.assertTrue(menu.have(n.item()) == 1, "Le compte est faux : " + n.item()));
		ItemStack high = new ItemStack(staffs.stream().filter(i -> com.tsukanix.arcanum.spell.SpellTiers.of(i.spell()) == 3).findFirst().orElseThrow());
		high.set(com.tsukanix.arcanum.item.StaffCharges.LEFT, 0);
		table.setItem(0, high);
		helper.assertTrue(menu.asks(0).isEmpty(), "La petite table ne recharge pas un tier 3");
		helper.succeed();
	}
}
