package com.tsukanix.arcanum.infusion;

import java.util.List;

import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.job.Smith;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;
import com.tsukanix.arcanum.weapon.ElementArrowItem;
import com.tsukanix.arcanum.weapon.WandItem;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Les trois places de la table (objet, source, minerai) et le sort choisi dans le Bassin. Le serveur décide de tout. */
public final class InfusionMenu extends AbstractContainerMenu {
	public static final int OBJECT = 0;
	public static final int SOURCE = 1;
	public static final int ORE = 2;
	private static final int INPUTS = 3;
	/** Boutons : un par sort de la liste, et celui-ci pour infuser. */
	public static final int INFUSE = -1;

	public static final int SLOT_X = 15;
	public static final int[] SLOT_Y = {22, 44, 66};
	public static final int INVENTORY_X = 20;
	public static final int INVENTORY_Y = 130;

	/** Minerais et niveaux d'expérience demandés, par tier (1 à 4). */
	private static final int[] ORES = {0, 1, 2, 3, 4};
	private static final int[] LEVELS = {0, 2, 5, 12, 25};

	/** Ce qui manque pour infuser, dans l'ordre où on le demande. */
	public enum Problem {
		NONE, OBJECT, SPELL, SAME, WAND, SHELVES, ORE, WRONG_ORE, LEVELS
	}

	private final Container inputs = new SimpleContainer(INPUTS) {
		@Override
		public void setChanged() {
			super.setChanged();
			slotsChanged(this);
		}
	};
	private final InfusionTable.Opening opening;
	private final ContainerLevelAccess access;
	private final Player player;
	private final DataSlot chosen = addDataSlot(DataSlot.standalone());

	InfusionMenu(int id, Inventory inventory, InfusionTable.Opening opening, ContainerLevelAccess access) {
		super(InfusionTable.MENU, id);
		this.opening = opening;
		this.access = access;
		player = inventory.player;
		chosen.set(-1);
		addSlot(new Slot(inputs, OBJECT, SLOT_X, SLOT_Y[OBJECT], Slot.Section.INPUT) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return Infusion.accepts(stack);
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		addSlot(new Slot(inputs, SOURCE, SLOT_X, SLOT_Y[SOURCE], Slot.Section.SECOND_INPUT) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return StaffItem.spellOf(stack) != null;
			}
		});
		addSlot(new Slot(inputs, ORE, SLOT_X, SLOT_Y[ORE], Slot.Section.FUEL) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return isOre(stack);
			}
		});
		addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
	}

	private static boolean isOre(ItemStack stack) {
		return stack.is(Items.AMETHYST_SHARD) || WorldOre.of(stack) != null;
	}

	/** Les sorts que prête le Bassin. */
	public List<Spell> lent() {
		return opening.spells().stream().map(SpellRegistry::get).toList();
	}

	/** Y a-t-il un Bassin à côté ? */
	public boolean basin() {
		return opening.basin();
	}

	/** Bibliothèques différentes autour de la table. */
	public int shelves() {
		return opening.shelves();
	}

	/** Le sort qui sera infusé : celui de la source, sinon celui choisi dans la liste. */
	public @Nullable Spell spell() {
		Spell source = StaffItem.spellOf(inputs.getItem(SOURCE));
		int i = chosen.get();
		return source != null ? source : i >= 0 && i < opening.spells().size() ? SpellRegistry.get(opening.spells().get(i)) : null;
	}

	/** Minerais demandés pour ce sort. */
	public static int ores(Spell spell) {
		return ORES[SpellTiers.of(spell)];
	}

	/** Niveaux d'expérience demandés pour ce sort. */
	public static int levels(Spell spell) {
		return LEVELS[SpellTiers.of(spell)];
	}

	/** Ce que ce joueur paie vraiment : un forgeron habile paie moins. */
	public int cost(Spell spell) {
		return Smith.infusion(player, levels(spell));
	}

	/**
	 * Une flèche et un bâton : l'élément que prendra la flèche, ou null si la table fait une infusion ordinaire. Le bâton est tout le
	 * prix : ni minerai, ni niveaux, ni bibliothèques.
	 */
	public @Nullable Element arrow() {
		ItemStack object = inputs.getItem(OBJECT);
		boolean plain = object.is(Items.ARROW) || object.getItem() instanceof ElementArrowItem;
		return plain && Infusion.of(object) == null && inputs.getItem(SOURCE).getItem() instanceof SpellStaffItem staff ? Element.of(staff.spell()) : null;
	}

	/** Un minerai que ce sort accepte, pour le montrer. */
	public static ItemStack oreFor(Spell spell) {
		String world = Infusion.unique(spell) ? SpellWorlds.of(spell) : SpellWorlds.NAMELESS;
		for (WorldOre o : WorldOre.values()) {
			if (o.world.equals(world)) {
				return new ItemStack(o.gem());
			}
		}
		return new ItemStack(Items.AMETHYST_SHARD);
	}

	/** Les minerais posés, plus ceux que le joueur a sur lui. */
	public int oresHeld(Spell spell) {
		String world = Infusion.unique(spell) ? SpellWorlds.of(spell) : null;
		return slots.stream().map(Slot::getItem).filter(s -> isOre(s) && (world == null || worldOf(s).equals(world))).mapToInt(ItemStack::getCount).sum();
	}

	/** Les niveaux du joueur ; en créatif, toujours assez. */
	public int levelsHeld(Spell spell) {
		return player.hasInfiniteMaterials() ? Math.max(player.experienceLevel, cost(spell)) : player.experienceLevel;
	}

	/** Ce qui manque encore ; calculé pareil des deux côtés. */
	public Problem problem() {
		Element arrow = arrow();
		if (arrow != null) {
			return inputs.getItem(OBJECT).is(ElementArrowItem.of(arrow)) ? Problem.SAME : Problem.NONE;
		}
		Spell spell = spell();
		ItemStack ore = inputs.getItem(ORE);
		if (inputs.getItem(OBJECT).isEmpty()) {
			return Problem.OBJECT;
		} else if (spell == null) {
			return Problem.SPELL;
		} else if (!WandItem.bears(inputs.getItem(OBJECT), spell)) {
			return Problem.WAND;
		} else if (opening.shelves() < WorldShelf.needed(SpellTiers.of(spell))) {
			return Problem.SHELVES;
		} else if (Infusion.unique(spell) && !ore.isEmpty() && !worldOf(ore).equals(SpellWorlds.of(spell))) {
			return Problem.WRONG_ORE;
		} else if (ore.getCount() < ores(spell)) {
			return Problem.ORE;
		}
		return player.hasInfiniteMaterials() || player.experienceLevel >= cost(spell) ? Problem.NONE : Problem.LEVELS;
	}

	private static String worldOf(ItemStack ore) {
		WorldOre o = WorldOre.of(ore);
		return o == null ? SpellWorlds.NAMELESS : o.world;
	}

	@Override
	public boolean clickMenuButton(Player who, int button) {
		if (button != INFUSE) {
			if (button < 0 || button >= opening.spells().size()) {
				return false;
			}
			chosen.set(button);
			return true;
		}
		if (problem() != Problem.NONE) {
			return false;
		}
		if (who instanceof ServerPlayer p) {
			if (arrow() != null) {
				fletch(p, arrow());
			} else {
				infuse(p);
			}
		}
		return true;
	}

	/** Le bâton est détruit, et la flèche prend son élément. Le sort, lui, reste appris, comme après toute infusion. */
	private void fletch(ServerPlayer p, Element element) {
		Memories.learn(p, spell());
		inputs.setItem(SOURCE, ItemStack.EMPTY);
		inputs.setItem(OBJECT, new ItemStack(ElementArrowItem.of(element)));
		flourish();
		broadcastChanges();
	}

	private void infuse(ServerPlayer p) {
		Spell spell = spell();
		ItemStack object = inputs.getItem(OBJECT).copy();
		ItemStack source = inputs.getItem(SOURCE);
		Infusion.infuse(p, object, spell, WorldOre.of(inputs.getItem(ORE)), source);
		if (source.getItem() instanceof SpellStaffItem) {
			inputs.setItem(SOURCE, ItemStack.EMPTY); // le bâton est consommé
		} else if (!source.isEmpty()) {
			ItemStack plain = source.copy();
			Infusion.strip(plain); // l'ancien objet redevient ordinaire
			inputs.setItem(SOURCE, plain);
		}
		if (!p.hasInfiniteMaterials()) {
			p.giveExperienceLevels(-cost(spell));
		}
		if (!Smith.infused(p, SpellTiers.of(spell))) {
			inputs.removeItem(ORE, ores(spell));
		}
		inputs.setItem(OBJECT, object);
		flourish();
		Quests.infused(p);
		broadcastChanges();
	}

	/** Les lueurs et le son de la table quand elle a réussi. */
	private void flourish() {
		access.execute((level, pos) -> {
			((ServerLevel) level).sendParticles(SoftParticles.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 80, 0.4, 0.5, 0.4, 0.8);
			((ServerLevel) level).sendParticles(SoftParticles.END_ROD, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 14, 0.2, 0.2, 0.2, 0.06);
			level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1, 0.8F);
			level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2F, 1.1F);
		});
	}

	@Override
	public ItemStack quickMoveStack(Player who, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		// un bâton va à la source, un minerai à sa place, le reste est un objet à infuser
		int to = StaffItem.spellOf(stack) != null && !slots.get(SOURCE).hasItem() ? SOURCE : isOre(stack) ? ORE : OBJECT;
		if (index < INPUTS ? !moveItemStackTo(stack, INPUTS, slots.size(), true) : !moveItemStackTo(stack, to, to + 1, false)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		slot.onTake(who, stack);
		return before;
	}

	@Override
	public void removed(Player who) {
		super.removed(who);
		access.execute((level, pos) -> clearContainer(who, inputs));
	}

	@Override
	public boolean stillValid(Player who) {
		return stillValid(access, who, InfusionTable.BLOCK);
	}
}
