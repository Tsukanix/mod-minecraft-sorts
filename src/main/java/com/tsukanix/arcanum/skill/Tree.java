package com.tsukanix.arcanum.skill;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.tsukanix.arcanum.weapon.ModWeapons;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Les vingt et un arbres : quatorze armes, le bouclier et six métiers. Le bâton n'en a pas. On garde en mémoire leur nom, jamais leur rang.
 * Les armes d'un autre mod entrent par les étiquettes d'objets de Minecraft.
 */
public enum Tree {
	SWORD(Kind.MELEE, 0xD8DEE8), AXE(Kind.MELEE, 0xC98B4A), SPEAR(Kind.MELEE, 0x9FC7E8), MACE(Kind.MELEE, 0x8C93B8), TRIDENT(Kind.MELEE, 0x4FC3B0),
	BOW(Kind.RANGED, 0xB98A54), CROSSBOW(Kind.RANGED, 0x8D7B6A),
	GREATSWORD(Kind.TWO_HANDED, 0xE0B45A), KATANA(Kind.MELEE, 0xE05A6E), DAGGER(Kind.MELEE, 0x9C7BD8), GREATAXE(Kind.TWO_HANDED, 0xD0603A),
	SHORTBOW(Kind.RANGED, 0x9FD07A), LONGBOW(Kind.RANGED, 0x6FA0D8), WAND(Kind.WAND, 0xC79BFF), SHIELD(Kind.SHIELD, 0xB8C2CC),
	MINER(Kind.JOB, 0x9AA3AD), LUMBERJACK(Kind.JOB, 0x7DA453), DIGGER(Kind.JOB, 0xB58B5A), FARMER(Kind.JOB, 0xE0C44C), FISHER(Kind.JOB, 0x4FA3D8), SMITH(Kind.JOB, 0xF08A3C);

	/** Comment l'arbre se joue. */
	public enum Kind {
		MELEE, TWO_HANDED, RANGED, WAND, SHIELD, JOB
	}

	/** Niveaux d'un arbre, et donc points à dépenser : moins que de compétences, il faut choisir. */
	public static final int MAX_LEVEL = 10;
	/** Ces compétences parlent des runes et des autres mondes : elles attendent la suite de l'histoire. */
	private static final Set<Node> SMITH_LATER = Set.of(Node.LEFT4, Node.RIGHT3, Node.RIGHT4);
	private static final int FIRST_STEP = 80;
	private static final int MORE_PER_STEP = 90;

	public final Kind kind;
	public final int color;

	Tree(Kind kind, int color) {
		this.kind = kind;
		this.color = color;
	}

	/** Nom gardé dans la sauvegarde et dans les clés de langue. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** L'arbre de ce nom, ou null. */
	public static @Nullable Tree byId(String id) {
		for (Tree t : values()) {
			if (t.id().equals(id)) {
				return t;
			}
		}
		return null;
	}

	/** Un métier ? Sinon une arme ou le bouclier. */
	public boolean job() {
		return kind == Kind.JOB;
	}

	/** Une arme de mêlée à deux mains : l'autre main doit rester vide. */
	public boolean twoHanded() {
		return kind == Kind.TWO_HANDED;
	}

	/** Cette compétence existe-t-elle déjà dans le jeu ? */
	public boolean offers(Node node) {
		return this != SMITH || !SMITH_LATER.contains(node);
	}

	public Component title() {
		return Component.translatable("skill.arcanum." + id());
	}

	/** Le nom d'une compétence de cet arbre. Le tronc des armes et les options de mana ont le même nom partout. */
	public Component name(Node node) {
		return Component.translatable(key(node));
	}

	/** Ce qu'elle fait, en une phrase : le tronc a le même nom partout, mais chaque arme y fait autre chose. */
	public Component describe(Node node) {
		return Component.translatable("skill.arcanum." + (node.mana() ? "mana" : id() + "." + node.id()) + ".desc");
	}

	private boolean shared(Node node) {
		return node.mana() || !job() && (node == Node.TRUNK1 || node == Node.TRUNK2 || node == Node.TRUNK3);
	}

	private String key(Node node) {
		return "skill.arcanum." + (!shared(node) ? id() + "." + node.id() : node.mana() ? "mana" : "weapon." + node.id());
	}

	/** Expérience à gagner pour passer de ce niveau au suivant. */
	public static int step(int level) {
		return FIRST_STEP + MORE_PER_STEP * level;
	}

	/** Le niveau atteint avec cette expérience. */
	public static int level(int xp) {
		int level = 0;
		for (int left = xp; level < MAX_LEVEL && left >= step(level); level++) {
			left -= step(level);
		}
		return level;
	}

	/** Expérience totale d'un niveau tout juste atteint. */
	public static int total(int level) {
		int sum = 0;
		for (int i = 0; i < level; i++) {
			sum += step(i);
		}
		return sum;
	}

	/** L'arbre de l'arme tenue, ou null pour tout ce qui n'est pas une arme. Le bouclier est à part : il a son propre arbre. */
	public static @Nullable Tree ofWeapon(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}
		Tree own = ModWeapons.tree(stack.getItem());
		if (own != null) {
			return own;
		}
		if (stack.is(ItemTags.SWORDS)) {
			return SWORD;
		} else if (stack.is(ItemTags.AXES)) {
			return AXE;
		} else if (stack.is(ItemTags.SPEARS)) {
			return SPEAR;
		} else if (stack.is(Items.MACE)) {
			return MACE;
		} else if (stack.is(Items.TRIDENT)) {
			return TRIDENT;
		} else if (stack.is(Items.BOW)) {
			return BOW;
		}
		return stack.is(Items.CROSSBOW) ? CROSSBOW : null;
	}

	/** Le métier de cet outil, ou null. Le forgeron n'a pas d'outil en main : ses gestes se font aux établis. */
	public static @Nullable Tree ofTool(ItemStack stack) {
		if (stack.is(ItemTags.PICKAXES)) {
			return MINER;
		} else if (stack.is(ItemTags.AXES)) {
			return LUMBERJACK;
		} else if (stack.is(ItemTags.SHOVELS)) {
			return DIGGER;
		} else if (stack.is(ItemTags.HOES)) {
			return FARMER;
		}
		return stack.is(Items.FISHING_ROD) ? FISHER : null;
	}

	/** Les arbres des armes et du bouclier, puis ceux des métiers. */
	public static List<Tree> all() {
		return List.of(values());
	}
}
