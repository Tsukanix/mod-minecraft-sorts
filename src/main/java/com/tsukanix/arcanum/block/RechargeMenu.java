package com.tsukanix.arcanum.block;

import java.util.List;

import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Les 9 cases de la table de rechargement, et trois boutons qui y posent ce qu'il faut depuis l'inventaire. La table fait le reste. */
public final class RechargeMenu extends AbstractContainerMenu {
	/** Boutons : remplir pour recharger, pour un lancement de plus, pour une recharge plus courte. */
	public static final int RECHARGE = 0;
	public static final int CAST = 1;
	public static final int HASTE = 2;

	public static final int SLOTS_X = 11;
	public static final int SLOTS_Y = 21;
	public static final int INVENTORY_X = 35;
	public static final int INVENTORY_Y = 145;
	private static final int SIDE = 3;
	private static final int CASES = SIDE * SIDE;

	private final Container table;
	/** La petite table s'arrête au tier 2. */
	public final boolean small;

	/** Côté client. */
	RechargeMenu(int id, Inventory inventory, boolean small) {
		this(id, inventory, new SimpleContainer(CASES), small);
	}

	RechargeMenu(int id, Inventory inventory, Container table, boolean small) {
		super(RechargeTable.MENU, id);
		this.table = table;
		this.small = small;
		table.startOpen(inventory.player);
		for (int i = 0; i < CASES; i++) {
			addSlot(new Slot(table, i, SLOTS_X + i % SIDE * 18, SLOTS_Y + i / SIDE * 18, Slot.Section.INPUT));
		}
		addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
	}

	/** Le bâton posé, ou une pile vide s'il n'y en a pas, ou plusieurs. */
	public ItemStack staff() {
		ItemStack found = ItemStack.EMPTY;
		for (int i = 0; i < CASES; i++) {
			if (StaffItem.spellOf(table.getItem(i)) != null) {
				if (!found.isEmpty()) {
					return ItemStack.EMPTY;
				}
				found = table.getItem(i);
			}
		}
		return found;
	}

	/** Le plus haut tier que cette table recharge. */
	public int highest() {
		return small ? RechargeTable.SMALL_TIER : SpellTiers.MAX;
	}

	/** Ce que ce bouton demande ; vide s'il ne sert à rien pour le bâton posé. */
	public List<RechargeTable.Need> asks(int button) {
		ItemStack staff = staff();
		if (staff.isEmpty() || button != HASTE && StaffCharges.unlimited(staff) || button == HASTE && StaffCharges.cooldownFor(StaffItem.spellOf(staff)) <= 0) {
			return List.of();
		} else if (button == RECHARGE) {
			int tier = SpellTiers.of(StaffItem.spellOf(staff));
			return tier > highest() || StaffCharges.left(staff) >= StaffCharges.max(staff) ? List.of() : RechargeTable.needs(tier);
		}
		return StaffCharges.upgrades(staff) >= StaffCharges.UPGRADES ? List.of() : upgrade(button);
	}

	/** Le prix de cette amélioration. */
	public static List<RechargeTable.Need> upgrade(int button) {
		return List.of(new RechargeTable.Need(Relics.OATH_SHARD, StaffCharges.SHARDS), new RechargeTable.Need(button == HASTE ? Items.CLOCK : Items.LAPIS_BLOCK, 1));
	}

	/** Combien le joueur en a, dans la table et sur lui. */
	public int have(Item item) {
		return slots.stream().map(Slot::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	/** Peut-on appuyer sur ce bouton ? */
	public boolean ready(int button) {
		List<RechargeTable.Need> asks = asks(button);
		return !asks.isEmpty() && asks.stream().allMatch(n -> have(n.item()) >= n.count());
	}

	@Override
	public boolean clickMenuButton(Player who, int button) {
		if (button < RECHARGE || button > HASTE || !ready(button)) {
			return false;
		}
		if (!who.level().isClientSide()) {
			asks(button).forEach(this::fill);
			broadcastChanges();
		}
		return true;
	}

	/** Déplace ce qui manque dans la table. Sans place, le reste ne bouge pas. */
	private void fill(RechargeTable.Need need) {
		int missing = need.count() - slots.subList(0, CASES).stream().map(Slot::getItem).filter(s -> s.is(need.item())).mapToInt(ItemStack::getCount).sum();
		for (int i = CASES; i < slots.size() && missing > 0; i++) {
			ItemStack stack = slots.get(i).getItem();
			if (stack.is(need.item())) {
				ItemStack part = stack.split(Math.min(missing, stack.getCount()));
				int moved = part.getCount();
				moveItemStackTo(part, 0, CASES, false);
				stack.grow(part.getCount()); // ce qui n'a pas trouvé de place revient
				slots.get(i).setChanged();
				missing -= moved - part.getCount();
			}
		}
	}

	@Override
	public ItemStack quickMoveStack(Player who, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		if (index < CASES ? !moveItemStackTo(stack, CASES, slots.size(), true) : !moveItemStackTo(stack, 0, CASES, false)) {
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
	public boolean stillValid(Player who) {
		return table.stillValid(who);
	}

	@Override
	public void removed(Player who) {
		super.removed(who);
		table.stopOpen(who);
	}
}
