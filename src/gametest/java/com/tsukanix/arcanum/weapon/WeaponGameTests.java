package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Les armes : chacune a son arbre, sa suite, son attaque spéciale et son sortilège. */
public class WeaponGameTests {
	private static final int LONG = 200;

	private static ItemStack weapon(Tree tree) {
		return new ItemStack(switch (tree) {
			case SWORD -> Items.IRON_SWORD;
			case AXE -> Items.IRON_AXE;
			case SPEAR -> Items.IRON_SPEAR;
			case MACE -> Items.MACE;
			case TRIDENT -> Items.TRIDENT;
			case BOW -> Items.BOW;
			case CROSSBOW -> Items.CROSSBOW;
			case SHIELD -> Items.SHIELD;
			case WAND -> ModWeapons.WAND;
			case SHORTBOW -> ModWeapons.SHORTBOW;
			case LONGBOW -> ModWeapons.LONGBOW;
			default -> ModWeapons.all().stream().filter(i -> ModWeapons.tree(i) == tree).findFirst().orElseThrow();
		});
	}

	/** Un joueur au bout de cet arbre, l'arme en main, face au sud. */
	private static ServerPlayer master(GameTestHelper helper, Tree tree) {
		ServerPlayer p = Guests.invite(helper);
		p.getInventory().clearContent();
		p.setGameMode(GameType.SURVIVAL);
		p.snapTo(helper.absoluteVec(new Vec3(1.5, 2, 1.5)), 0, 0);
		p.setItemInHand(InteractionHand.MAIN_HAND, weapon(tree));
		Skills.setLevel(p, tree, Tree.MAX_LEVEL);
		for (Node n : new Node[] {Node.TRUNK1, Node.TRUNK2, Node.TRUNK3, Node.LEFT1, Node.LEFT2, Node.LEFT3, Node.LEFT4, Node.SUMMIT}) {
			helper.assertTrue(Skills.take(p, tree, n), tree + " refuse " + n);
		}
		Mana.refund(p, 200);
		helper.onEachTick(p::doTick); // personne ne fait vivre un joueur d'essai
		return p;
	}

	private static Zombie target(GameTestHelper helper, Vec3 at) {
		Zombie z = helper.spawn(EntityTypes.ZOMBIE, at);
		z.setNoAi(true);
		return z;
	}

	@GameTest
	public void everyWeaponHasItsTree(GameTestHelper helper) {
		for (Tree t : Tree.values()) {
			if (!t.job() && t != Tree.SHIELD) {
				helper.assertTrue(Tree.ofWeapon(weapon(t)) == t, "Mauvais arbre pour " + weapon(t) + " : " + Tree.ofWeapon(weapon(t)));
			}
			helper.assertTrue(t.job() || WeaponSpells.of(t) != null, "Sans sortilège : " + t);
		}
		helper.assertTrue(ModWeapons.all().size() == 31, "Armes enregistrées : " + ModWeapons.all().size());
		helper.succeed();
	}

	@GameTest
	public void everyWeaponIsCrafted(GameTestHelper helper) {
		var recipes = helper.getLevel().getServer().getRecipeManager().getRecipes();
		for (Item item : ModWeapons.all()) {
			String id = BuiltInRegistries.ITEM.getKey(item).getPath();
			helper.assertTrue(recipes.stream().anyMatch(r -> r.id().identifier().getPath().equals(id) || r.id().identifier().getPath().equals(id + "_smithing")), "Sans recette : " + id);
		}
		helper.succeed();
	}

	/** Frapper en rythme mène au dernier coup ; un clic trop pressé remet la suite à zéro. */
	@GameTest
	public void chainCounts(GameTestHelper helper) {
		ServerPlayer p = master(helper, Tree.SWORD);
		ArmsState s = ArmsState.of(p);
		int length = Chains.length(p, Tree.SWORD);
		helper.assertTrue(length == 4, "Quatrième coup : " + length);
		for (int i = 1; i < length; i++) {
			helper.assertTrue(!Chains.advance(p, s, Tree.SWORD, true), "La suite finit trop tôt, au coup " + i);
		}
		helper.assertTrue(Chains.advance(p, s, Tree.SWORD, true), "Le dernier coup manque");
		Chains.advance(p, s, Tree.SWORD, true);
		Chains.advance(p, s, Tree.SWORD, true);
		Chains.advance(p, s, Tree.SWORD, false);
		helper.assertTrue(s.step == 1, "Un clic pressé doit casser la suite : " + s.step);
		helper.succeed();
	}

	/** Une vraie attaque donne de l'expérience à l'arme, et à elle seule. */
	@GameTest(maxTicks = LONG)
	public void hitsTeach(GameTestHelper helper) {
		ServerPlayer p = master(helper, Tree.KATANA);
		int before = Skills.of(p).xp(Tree.KATANA);
		Skills.setLevel(p, Tree.KATANA, 2);
		int low = Skills.of(p).xp(Tree.KATANA);
		helper.assertTrue(low < before, "Le niveau devrait avoir baissé");
		Zombie z = target(helper, new Vec3(1.5, 2, 3));
		helper.runAfterDelay(30, () -> p.attack(z));
		helper.succeedWhen(() -> {
			helper.assertTrue(Skills.of(p).xp(Tree.KATANA) > low, "Le katana n'a rien appris");
			helper.assertTrue(Skills.of(p).xp(Tree.SWORD) == 0, "L'épée n'a rien fait");
		});
	}

	/** Toutes les attaques spéciales et tous les sortilèges partent, coûtent de la mana et n'abîment rien. */
	private static void uses(GameTestHelper helper, Tree tree) {
		ServerPlayer p = master(helper, tree);
		if (tree == Tree.SHIELD) {
			p.startUsingItem(InteractionHand.MAIN_HAND);
		}
		target(helper, new Vec3(1.5, 2, 4));
		target(helper, new Vec3(2.5, 2, 5));
		helper.runAfterDelay(12, () -> {
			float before = Mana.get(p).current();
			Specials.down(p);
			helper.assertTrue(Mana.get(p).current() < before, "L'attaque spéciale n'est pas partie : " + tree);
		});
		helper.runAfterDelay(70, () -> {
			Specials.up(p);
			Mana.refund(p, 200);
			p.setShiftKeyDown(true);
			float before = Mana.get(p).current();
			Specials.down(p);
			helper.assertTrue(Mana.get(p).current() <= before - WeaponSpells.MANA + 5, "Le sortilège n'est pas parti : " + tree);
		});
		helper.runAfterDelay(170, () -> {
			helper.assertTrue(p.isAlive(), "Son propre sortilège l'a vaincu : " + tree);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = LONG)
	public void sword(GameTestHelper helper) {
		uses(helper, Tree.SWORD);
	}

	@GameTest(maxTicks = LONG)
	public void axe(GameTestHelper helper) {
		uses(helper, Tree.AXE);
	}

	@GameTest(maxTicks = LONG)
	public void spear(GameTestHelper helper) {
		uses(helper, Tree.SPEAR);
	}

	@GameTest(maxTicks = LONG)
	public void mace(GameTestHelper helper) {
		uses(helper, Tree.MACE);
	}

	@GameTest(maxTicks = LONG)
	public void trident(GameTestHelper helper) {
		uses(helper, Tree.TRIDENT);
	}

	@GameTest(maxTicks = LONG)
	public void bow(GameTestHelper helper) {
		uses(helper, Tree.BOW);
	}

	@GameTest(maxTicks = LONG)
	public void crossbow(GameTestHelper helper) {
		uses(helper, Tree.CROSSBOW);
	}

	@GameTest(maxTicks = LONG)
	public void greatsword(GameTestHelper helper) {
		uses(helper, Tree.GREATSWORD);
	}

	@GameTest(maxTicks = LONG)
	public void katana(GameTestHelper helper) {
		uses(helper, Tree.KATANA);
	}

	@GameTest(maxTicks = LONG)
	public void dagger(GameTestHelper helper) {
		uses(helper, Tree.DAGGER);
	}

	@GameTest(maxTicks = LONG)
	public void greataxe(GameTestHelper helper) {
		uses(helper, Tree.GREATAXE);
	}

	@GameTest(maxTicks = LONG)
	public void shortbow(GameTestHelper helper) {
		uses(helper, Tree.SHORTBOW);
	}

	@GameTest(maxTicks = LONG)
	public void longbow(GameTestHelper helper) {
		uses(helper, Tree.LONGBOW);
	}

	@GameTest(maxTicks = LONG)
	public void wand(GameTestHelper helper) {
		uses(helper, Tree.WAND);
	}

	@GameTest(maxTicks = LONG)
	public void shield(GameTestHelper helper) {
		uses(helper, Tree.SHIELD);
	}

	/** Chaque type de coup a son mouvement, et deux armes n'en partagent aucun. La suite la plus longue a un mouvement par coup. */
	@GameTest
	public void everyBlowHasItsOwnMove(GameTestHelper helper) {
		var seen = new java.util.HashSet<Stroke>();
		for (Tree t : Tree.values()) {
			Strokes.Kit kit = Strokes.of(t);
			helper.assertTrue((kit == null) == t.job(), "Coups de " + t + " : " + kit);
			if (kit == null) {
				continue;
			}
			helper.assertTrue(seen.add(kit.special()), "Attaque spéciale déjà vue : " + kit.special());
			if (t.kind == Tree.Kind.RANGED) {
				helper.assertTrue(Strokes.next(t, 0, 3) == null && Strokes.free(t, 0) == null, t + " ne frappe pas de près");
				continue;
			}
			for (Stroke s : kit.steps()) {
				helper.assertTrue(seen.add(s), "Coup déjà vu : " + s);
			}
			helper.assertTrue(seen.add(kit.last()), "Dernier coup déjà vu : " + kit.last());
			if (t != Tree.WAND) {
				int length = Chains.length(master(helper, t), t);
				helper.assertTrue(kit.steps().size() == length - 1, t + " : " + kit.steps().size() + " mouvements pour une suite de " + length);
				for (int i = 0; i < length; i++) {
					Stroke wanted = i == length - 1 ? kit.last() : kit.steps().get(i);
					helper.assertTrue(Strokes.next(t, i, length) == wanted, t + ", coup " + i + " : " + Strokes.next(t, i, length));
				}
			}
			for (int i = 0; i < 12; i++) {
				Stroke free = Strokes.free(t, i);
				helper.assertTrue(free != kit.last() && free != Stroke.GREATSWORD_TURN && free != Strokes.free(t, i + 1), t + ", coup libre " + i + " : " + free);
			}
		}
		helper.succeed();
	}

	/** Un client ne peut montrer aux autres que les coups simples de l'arme qu'il tient. */
	@GameTest
	public void clientsOnlyShowTheirOwnBlows(GameTestHelper helper) {
		helper.assertTrue(Strokes.clicked(Tree.SWORD, Stroke.SWORD_LEFT) && Strokes.clicked(Tree.SWORD, Stroke.SWORD_THRUST), "Coups d'épée refusés");
		for (Stroke s : new Stroke[] {Stroke.SWORD_LUNGE, Stroke.INVOKE, Stroke.REST, Stroke.KATANA_LEFT}) {
			helper.assertTrue(!Strokes.clicked(Tree.SWORD, s), "Accepté avec une épée : " + s);
		}
		helper.assertTrue(!Strokes.clicked(null, Stroke.SWORD_LEFT) && !Strokes.clicked(Tree.WAND, Stroke.WAND_FLICK) && !Strokes.clicked(Tree.BOW, Stroke.REST), "Accepté sans arme de mêlée");
		ServerPlayer p = master(helper, Tree.SWORD);
		Strokes.click(p, Stroke.KATANA_LEFT);
		helper.assertTrue(ArmsState.of(p).strokeAt < 0, "Un coup de katana montré avec une épée");
		Strokes.click(p, Stroke.SWORD_LEFT);
		helper.assertTrue(ArmsState.of(p).strokeAt == ArmsState.now(), "Un coup d'épée refusé");
		helper.succeed();
	}

	/** Nos arcs se bandent à leur rythme, et l'écran le sait. */
	@GameTest
	public void bowsDrawAtTheirPace(GameTestHelper helper) {
		float quick = LightBowItem.drawTicks(new ItemStack(ModWeapons.SHORTBOW), 20);
		float slow = LightBowItem.drawTicks(new ItemStack(ModWeapons.LONGBOW), 20);
		helper.assertTrue(quick < 13 && slow > 30 && LightBowItem.drawTicks(new ItemStack(Items.BOW), 20) == 20, "Temps de tir : " + quick + ", " + slow);
		helper.assertTrue(LightBowItem.is(new ItemStack(ModWeapons.LONGBOW)) && !LightBowItem.is(new ItemStack(Items.BOW)), "Mauvais arc");
		helper.succeed();
	}

	/** La baguette ne porte que les petits sorts ; une épée les porte tous. */
	@GameTest
	public void wandBearsSmallSpells(GameTestHelper helper) {
		for (var spell : SpellRegistry.all()) {
			helper.assertTrue(WandItem.bears(new ItemStack(ModWeapons.WAND), spell) == SpellTiers.of(spell) <= WandItem.MAX_TIER, "Baguette : " + spell.id());
			helper.assertTrue(WandItem.bears(new ItemStack(Items.IRON_SWORD), spell), "Épée : " + spell.id());
		}
		helper.succeed();
	}

	/** Avec un sort dans l'arme, la fusion et le dernier coup prennent son élément. */
	@GameTest
	public void infusedWeaponTakesTheElement(GameTestHelper helper) {
		ServerPlayer p = master(helper, Tree.SWORD);
		var ember = SpellRegistry.all().stream().filter(s -> s.id().getPath().equals("ember")).findFirst().orElseThrow();
		helper.assertTrue(Gesture.infused(p, Tree.SWORD).spell == null, "Une épée ordinaire n'a pas d'élément");
		Infusion.infuse(p, p.getMainHandItem(), ember, WorldOre.FORGE_HEART, ItemStack.EMPTY);
		helper.assertTrue(Gesture.infused(p, Tree.SWORD).spell == ember, "L'épée devrait porter Ember");
		helper.succeed();
	}
}
