package com.tsukanix.arcanum.progress;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.quest.Quests;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;

/**
 * Les livres : le grimoire, qui guide le joueur, et les douze livres de l'histoire (docs/HISTOIRE.md §6, textes copiés dans les
 * langues par tools/raid/livres.py). Leurs pages sont des textes traduits : chacun lit dans sa langue.
 */
public final class Tomes {
	public static final int COUNT = 12;
	/** Livre donné par chaque gardien à la première victoire. */
	private static final Map<String, Integer> BY_RAID = Map.of("colosseum", 4, "citadel", 5, "cathedral", 6, "sky_isles", 7, "necropolis", 8,
		"sand_temple", 9, "bridge", 10, "library", 11, "battlefield", 12);
	/** Pages du guide, dans le grimoire. */
	public static final int GUIDE_PAGES = 7;
	private static final List<Item> TOMES = new ArrayList<>();
	public static Item GRIMOIRE;

	private Tomes() {
	}

	private static final class Tome extends WrittenBookItem {
		Tome(Properties properties) {
			super(properties);
		}

		/** En aventure, le grimoire ouvre le journal ; accroupi, on lit le livre. Lire un livre peut faire avancer l'histoire. */
		/** Dans une fabrication, il prouve seulement que l'on y est allé : on le garde. */
		@Override
		public ItemStackTemplate getCraftingRemainder(ItemStack stack) {
			return ItemStackTemplate.fromNonEmptyStack(stack, 1);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (this == GRIMOIRE && !player.isSecondaryUseActive() && player instanceof ServerPlayer p && Adventure.on(p.level().getServer())) {
				Quests.open(p);
				return InteractionResult.SUCCESS;
			}
			if (player instanceof ServerPlayer p) {
				Quests.read(p, this);
			}
			return super.use(level, player, hand);
		}

		@Override
		public Component getName(ItemStack stack) {
			return Component.translatable(getDescriptionId()); // pas le titre brut du livre
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
			out.accept(Component.translatable("item.arcanum.tome.desc").withStyle(ChatFormatting.GRAY));
		}
	}

	private static Item book(String id, Rarity rarity, List<Component> pages) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(id));
		return Registry.register(BuiltInRegistries.ITEM, key, new Tome(new Item.Properties().setId(key).stacksTo(1).rarity(rarity)
			.component(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Arcanum"), "Arcanum", 0, pages.stream().map(Filterable::passThrough).toList(), true))));
	}

	static void register() {
		List<Component> guide = new ArrayList<>();
		for (int i = 1; i <= GUIDE_PAGES; i++) {
			MutableComponent title = Component.translatable("book.arcanum.guide." + i + ".title").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
			guide.add(Component.empty().append(title).append("\n\n").append(guide(i)));
		}
		GRIMOIRE = book("grimoire", Rarity.UNCOMMON, guide);
		for (int i = 1; i <= COUNT; i++) {
			MutableComponent title = Component.translatable("item.arcanum.tome_" + i).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
			TOMES.add(book("tome_" + i, Rarity.RARE, List.of(Component.empty().append(title).append("\n\n").append(Component.translatable("book.arcanum.tome_" + i + ".1")),
				Component.translatable("book.arcanum.tome_" + i + ".2"))));
		}
	}

	/** Le texte de cette page du guide, de 1 à {@link #GUIDE_PAGES}. */
	public static Component guide(int page) {
		return Component.translatable("book.arcanum.guide." + page, keys(page));
	}

	/** Les touches citées par une page : celles que le joueur a choisies. */
	private static Object[] keys(int page) {
		return switch (page) {
			case 2 -> new Object[] {Component.keybind("key.arcanum.cast"), Component.keybind("key.arcanum.secondary")};
			case 3 -> new Object[] {Component.keybind("key.arcanum.guard"), Component.keybind("key.arcanum.dodge")};
			case 6 -> new Object[] {Component.keybind("key.arcanum.menu")};
			default -> new Object[0];
		};
	}

	/** Le grimoire puis les livres, pour l'onglet créatif. */
	public static List<Item> items() {
		List<Item> out = new ArrayList<>(TOMES);
		out.addFirst(GRIMOIRE);
		return out;
	}

	/** Le livre numéro {@code n}, de 1 à 12. */
	public static Item tome(int n) {
		return TOMES.get(n - 1);
	}

	static @Nullable Item of(String raid) {
		Integer n = BY_RAID.get(raid);
		return n == null ? null : tome(n);
	}

	/** Le livre que donne ce raid, ou null. */
	public static Item ofRaid(String raid) {
		return of(raid);
	}
}
