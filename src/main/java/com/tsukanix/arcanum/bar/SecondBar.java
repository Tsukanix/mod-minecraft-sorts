package com.tsukanix.arcanum.bar;

import java.util.List;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Une deuxième barre de neuf objets, échangée d'un coup avec celle du jeu (ALT). Elle vit sur le joueur, à côté de son inventaire. Le
 * serveur seul déplace les objets ; les places de l'inventaire ({@link ExtraSlots}) les montrent au client.
 */
public final class SecondBar {
	public static final int SIZE = Inventory.SELECTION_SIZE;

	private static final AttachmentType<Row> ROW = AttachmentRegistry.create(Arcanum.id("second_bar"),
		b -> b.persistent(Row.CODEC).initializer(Row::new).copyOnDeath());
	/** Est-ce la deuxième barre qui est en main ? Le client le montre à côté de la barre. */
	private static final AttachmentType<Boolean> FLIPPED = AttachmentRegistry.create(Arcanum.id("second_bar_flipped"),
		b -> b.persistent(Codec.BOOL).copyOnDeath().syncWith(ByteBufCodecs.BOOL.cast(), AttachmentSyncPredicate.targetOnly()));

	/** Les neuf objets rangés. */
	private static final class Row {
		private static final Codec<Row> CODEC = ItemStack.OPTIONAL_CODEC.listOf().xmap(Row::of, r -> List.copyOf(r.items));

		private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

		private static Row of(List<ItemStack> saved) {
			Row row = new Row();
			for (int i = 0; i < Math.min(SIZE, saved.size()); i++) {
				row.items.set(i, saved.get(i));
			}
			return row;
		}
	}

	private SecondBar() {
	}

	/** Déclare la barre, son paquet, et ce qu'elle devient à la mort. */
	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(SwapPayload.TYPE, SwapPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SwapPayload.TYPE, (payload, context) -> swap(context.player()));
		ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
			if (dead instanceof ServerPlayer p && !ArenaMaps.is(p.level()) && !p.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
				drop(p);
			}
		});
	}

	private static NonNullList<ItemStack> items(Player p) {
		return p.getAttachedOrCreate(ROW).items;
	}

	/** Les objets rangés dans la deuxième barre de ce joueur. */
	public static List<ItemStack> stacks(ServerPlayer p) {
		return items(p);
	}

	/** Est-ce la deuxième barre qui est en main ? Marche des deux côtés. */
	public static boolean flipped(Player p) {
		return p.getAttachedOrElse(FLIPPED, false);
	}

	/** L'équipement d'une partie est rendu à la fin : rien ne doit entrer dans la deuxième barre ni en sortir. Les deux restent donc intactes. */
	public static boolean locked(Player p) {
		return p.isSpectator() || ArenaMaps.is(p.level());
	}

	/** Échange les deux barres. Faux si ce n'est pas le moment ; rien ne bouge alors. */
	public static boolean swap(ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator() || p.containerMenu != p.inventoryMenu) {
			return false;
		}
		if (locked(p)) {
			p.sendOverlayMessage(Component.translatable("message.arcanum.bar.arena").withStyle(ChatFormatting.GRAY));
			return false;
		}
		p.stopUsingItem(); // un arc bandé ne passe pas d'une barre à l'autre
		NonNullList<ItemStack> other = items(p);
		Inventory inventory = p.getInventory();
		for (int i = 0; i < SIZE; i++) {
			ItemStack out = inventory.getItem(i);
			inventory.setItem(i, other.get(i));
			other.set(i, out);
		}
		p.setAttached(FLIPPED, !flipped(p));
		p.inventoryMenu.broadcastChanges();
		return true;
	}

	/** Comme le reste de l'inventaire : les objets tombent, sauf ceux que la malédiction efface. */
	private static void drop(ServerPlayer p) {
		NonNullList<ItemStack> lost = items(p);
		for (int i = 0; i < SIZE; i++) {
			ItemStack stack = lost.set(i, ItemStack.EMPTY);
			if (!stack.isEmpty() && !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
				p.spawnAtLocation(p.level(), stack);
			}
		}
	}

	/** Les neuf objets, vus par les places de l'inventaire. On relit le joueur à chaque fois : à la mort, le contenu change de corps. */
	static Container container(Player p) {
		return new Container() {
			@Override
			public int getContainerSize() {
				return SIZE;
			}

			@Override
			public boolean isEmpty() {
				return items(p).stream().allMatch(ItemStack::isEmpty);
			}

			@Override
			public ItemStack getItem(int slot) {
				return items(p).get(slot);
			}

			@Override
			public ItemStack removeItem(int slot, int count) {
				return ContainerHelper.removeItem(items(p), slot, count);
			}

			@Override
			public ItemStack removeItemNoUpdate(int slot) {
				return ContainerHelper.takeItem(items(p), slot);
			}

			@Override
			public void setItem(int slot, ItemStack stack) {
				items(p).set(slot, stack);
			}

			@Override
			public void setChanged() {
			}

			@Override
			public boolean stillValid(Player who) {
				return who == p;
			}

			@Override
			public void clearContent() {
				items(p).clear();
			}
		};
	}
}
