package com.tsukanix.arcanum.bar;

import java.util.function.Consumer;
import java.util.function.Predicate;

import com.tsukanix.arcanum.lantern.Lanterns;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Les places que le mod ajoute à la fin de l'inventaire du joueur : la lanterne de la ceinture, puis la deuxième barre. Le client garde
 * une simple copie, remplie par le jeu comme pour toute autre place.
 */
public final class ExtraSlots {
	/** Rang de la première place ajoutée : l'inventaire du jeu finit à 45. */
	public static final int LANTERN = 46;
	public static final int BAR = LANTERN + 1;
	public static final int LAST = BAR + SecondBar.SIZE - 1;

	/** Dans l'inventaire : la lanterne au-dessus de l'autre main, la barre sous l'inventaire. */
	public static final int LANTERN_X = 77;
	public static final int LANTERN_Y = 44;
	public static final int BAR_X = 8;
	public static final int BAR_Y = 175;

	private ExtraSlots() {
	}

	/** Ajoute les places à cet inventaire, dans le même ordre des deux côtés. */
	public static void add(Player owner, boolean server, Consumer<Slot> menu) {
		menu.accept(new Extra(owner, server ? Lanterns.container(owner) : new SimpleContainer(1), 0, LANTERN_X, LANTERN_Y, Slot.Section.EQUIPMENT, Lanterns::is, 1));
		Container bar = server ? SecondBar.container(owner) : new SimpleContainer(SecondBar.SIZE);
		for (int i = 0; i < SecondBar.SIZE; i++) {
			menu.accept(new Extra(owner, bar, i, BAR_X + i * 18, BAR_Y, Slot.Section.HOTBAR, s -> true, bar.getMaxStackSize()));
		}
	}

	/** Une place fermée pendant une partie, pour que rien n'y entre ni n'en sorte. */
	private static final class Extra extends Slot {
		private final Player owner;
		private final Predicate<ItemStack> takes;
		private final int most;

		private Extra(Player owner, Container container, int index, int x, int y, Section section, Predicate<ItemStack> takes, int most) {
			super(container, index, x, y, section);
			this.owner = owner;
			this.takes = takes;
			this.most = most;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return !SecondBar.locked(owner) && takes.test(stack);
		}

		@Override
		public boolean mayPickup(Player player) {
			return !SecondBar.locked(owner);
		}

		@Override
		public int getMaxStackSize() {
			return most;
		}

		/** Le créatif écrit directement dans la place : même porte que pour les autres gestes. */
		@Override
		public void setByPlayer(ItemStack stack, ItemStack previous) {
			if (!SecondBar.locked(owner) && (stack.isEmpty() || takes.test(stack))) {
				super.setByPlayer(stack.getCount() > most ? stack.copyWithCount(most) : stack, previous);
			}
		}
	}
}
