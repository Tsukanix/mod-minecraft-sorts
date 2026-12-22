package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;

/**
 * Équipement d'une partie de Colisée (demande de Tsukanix, 21 décembre 2026) : 11 bâtons vierges dont 2 de tier 4, l'armure
 * d'archimage portée d'office (elle double la vie), 64 pommes d'or. Rendu au complet à chaque réapparition.
 *
 * <p>Les affaires du joueur sont mises de côté pendant la partie dans un attachement <b>sauvegardé avec le joueur</b>
 * ({@link #STASH}) : même si le jeu plante, elles reviennent à la prochaine connexion.
 */
final class ArenaKit {
	/** Bâtons vierges donnés à chaque joueur, par tier (index 1 à 4). */
	static final int[] STAFFS = { 0, 4, 3, 2, 2 };
	static final int APPLES = 64;
	private static final EquipmentSlot[] ARMOR_SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final Identifier DOUBLE_HEALTH = Arcanum.id("colosseum_health");

	/** Marque les objets donnés par une partie : ils sont repris à la fin. */
	static final DataComponentType<Boolean> MATCH_ITEM = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Arcanum.id("match_item"),
		DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

	/** Ce qu'il faut rendre au joueur : tout son inventaire (armure et main gauche comprises) et son mode de jeu. */
	record Stash(List<ItemStack> items, GameType mode) {
		static final Codec<Stash> CODEC = RecordCodecBuilder.create(i -> i.group(
			ItemStack.OPTIONAL_CODEC.listOf().fieldOf("items").forGetter(Stash::items),
			GameType.CODEC.fieldOf("mode").forGetter(Stash::mode)).apply(i, Stash::new));
	}

	static final AttachmentType<Stash> STASH = AttachmentRegistry.create(Arcanum.id("colosseum_stash"),
		builder -> builder.persistent(Stash.CODEC).copyOnDeath());

	private ArenaKit() {
	}

	/** Charge la classe (enregistrements). */
	static void init() {
	}

	/** Met les affaires du joueur de côté et vide son inventaire. */
	static void stash(ServerPlayer p) {
		Inventory inventory = p.getInventory();
		List<ItemStack> items = new ArrayList<>();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			items.add(inventory.getItem(i).copy());
		}
		p.setAttached(STASH, new Stash(List.copyOf(items), p.gameMode.getGameModeForPlayer()));
		inventory.clearContent();
	}

	/** Reprend l'équipement de partie et rend au joueur ses affaires et son mode de jeu. Sans effet hors partie. */
	static void unstash(ServerPlayer p) {
		Stash stash = p.getAttached(STASH);
		if (stash == null) {
			return;
		}
		p.closeContainer(); // un objet tenu par la souris retourne dans l'inventaire
		p.removeAttached(STASH);
		Inventory inventory = p.getInventory();
		List<ItemStack> found = new ArrayList<>(); // ramassé pendant la partie : le joueur le garde
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty() && !stack.has(MATCH_ITEM)) {
				found.add(stack.copy());
			}
		}
		inventory.clearContent();
		for (int i = 0; i < stash.items().size(); i++) {
			inventory.setItem(i, stash.items().get(i).copy());
		}
		p.setGameMode(stash.mode());
		updateHealth(p, false);
		found.forEach(stack -> addOrDrop(p, stack));
	}

	/**
	 * Donne ou complète l'équipement : bâtons déjà choisis gardés et remis à plein, bâtons manquants redonnés vierges,
	 * armure neuve et portée, 64 pommes d'or.
	 */
	static void refresh(ServerPlayer p) {
		Inventory inventory = p.getInventory();
		int[] owned = new int[SpellTiers.MAX + 1];
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.has(MATCH_ITEM)) {
				continue;
			}
			if (stack.getItem() instanceof SpellStaffItem s) {
				StaffCharges.refill(stack);
				owned[SpellTiers.of(s.spell())]++;
			} else if (stack.getItem() instanceof BlankStaffItem b) {
				owned[b.tier()]++;
			} else {
				inventory.setItem(i, ItemStack.EMPTY); // armure et pommes : redonnées neuves ci-dessous
			}
		}
		for (int i = 0; i < ARMOR_SLOTS.length; i++) {
			ItemStack worn = p.getItemBySlot(ARMOR_SLOTS[i]);
			p.setItemSlot(ARMOR_SLOTS[i], marked(new ItemStack(ArchmageArmor.items().get(i))));
			if (!worn.isEmpty()) {
				addOrDrop(p, worn);
			}
		}
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			for (int n = owned[tier]; n < STAFFS[tier]; n++) {
				addOrDrop(p, marked(new ItemStack(Colosseum.blank(tier))));
			}
		}
		addOrDrop(p, marked(new ItemStack(Items.GOLDEN_APPLE, APPLES)));
		updateHealth(p, true);
	}

	/** Le même équipement, hors partie et à garder ({@code /arcanum colisee kit}). */
	static void give(ServerPlayer p) {
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			for (int n = 0; n < STAFFS[tier]; n++) {
				addOrDrop(p, new ItemStack(Colosseum.blank(tier)));
			}
		}
		ArchmageArmor.items().forEach(item -> addOrDrop(p, new ItemStack(item)));
		addOrDrop(p, new ItemStack(Items.GOLDEN_APPLE, APPLES));
	}

	/** Vie doublée tant que l'armure complète est portée pendant la partie. */
	static void updateHealth(ServerPlayer p, boolean fighting) {
		AttributeInstance health = p.getAttribute(Attributes.MAX_HEALTH);
		boolean wanted = fighting && ArchmageArmor.wearsFullSet(p);
		if (health == null || health.hasModifier(DOUBLE_HEALTH) == wanted) {
			return;
		}
		if (wanted) {
			health.addTransientModifier(new AttributeModifier(DOUBLE_HEALTH, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else {
			health.removeModifier(DOUBLE_HEALTH);
			p.setHealth(Math.min(p.getHealth(), p.getMaxHealth()));
		}
	}

	/** Fin de partie : l'équipement jeté au sol disparaît. */
	static void sweep(ServerLevel level, AABB area) {
		level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().has(MATCH_ITEM)).forEach(ItemEntity::discard);
	}

	private static ItemStack marked(ItemStack stack) {
		stack.set(MATCH_ITEM, true);
		return stack;
	}

	private static void addOrDrop(ServerPlayer p, ItemStack stack) {
		if (!p.getInventory().add(stack) && !stack.isEmpty()) {
			p.level().addFreshEntity(new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), stack));
		}
	}
}