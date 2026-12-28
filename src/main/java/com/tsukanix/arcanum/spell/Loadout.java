package com.tsukanix.arcanum.spell;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.item.ModItems;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Équipement de sorts du joueur (docs/DESIGN-SORTS.md §4) : les sorts choisissables + le sort choisi.
 * v0.1 : tous les sorts sont connus et équipés (ancienne limite de {@link #SIZE} retirée) (recalculé à chaque connexion,
 * donc pas sauvegardé). Synchronisé vers le client pour la molette et le HUD.
 */
public record Loadout(List<Identifier> slots, int selected) {
	public static final int SIZE = 8;

	public static final StreamCodec<RegistryFriendlyByteBuf, Loadout> STREAM_CODEC = StreamCodec.composite(
		Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Loadout::slots,
		ByteBufCodecs.VAR_INT, Loadout::selected,
		Loadout::new);

	public static final AttachmentType<Loadout> DATA = AttachmentRegistry.create(Arcanum.id("loadout"), builder -> builder
		.initializer(Loadout::defaultLoadout)
		.copyOnDeath() // sinon, après une mort, le client n'a plus la liste des sorts (écran R vide)
		.syncWith(STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	private static final Loadout EMPTY = new Loadout(List.of(), 0);

	/**
	 * Les sorts du bâton des souvenirs : ceux que le Bassin a appris à ce joueur. Recopiés de la mémoire du monde, qui fait foi
	 * ({@code Memories.share}), pour que le client les connaisse aussi.
	 */
	public static final AttachmentType<Loadout> MEMORY = AttachmentRegistry.create(Arcanum.id("memory_loadout"), builder -> builder
		.initializer(() -> EMPTY)
		.copyOnDeath()
		.syncWith(STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/**
	 * Tous les sorts enregistrés, sauf le sort de debug (demande de Tommy-Jean : tous choisissables dans l'écran des sorts).
	 * La molette (accroupi) les parcourt tous.
	 */
	public static Loadout defaultLoadout() {
		return new Loadout(SpellRegistry.all().stream().map(Spell::id)
			.filter(id -> !id.getPath().equals("test")).toList(), 0);
	}

	/** Charge la classe, donc déclare {@link #DATA}. */
	public static void init() {
	}

	/** Sorts équipés de ce joueur, connus aussi de son client. */
	public static Loadout of(Player player) {
		return player.getAttachedOrCreate(DATA);
	}

	/** La liste où puise ce bâton : {@link #MEMORY} pour le bâton des souvenirs, {@link #DATA} pour les autres. */
	public static AttachmentType<Loadout> source(ItemStack staff) {
		return staff.is(ModItems.MEMORY_STAFF) ? MEMORY : DATA;
	}

	/** Les sorts du bâton que ce joueur tient en main principale. */
	public static Loadout held(Player player) {
		return player.getAttachedOrCreate(source(player.getMainHandItem()));
	}

	/** Identifiant du sort choisi, ou null s'il n'y en a aucun. */
	public Identifier selectedId() {
		return slots.isEmpty() ? null : slots.get(Math.floorMod(selected, slots.size()));
	}

	/** Sort choisi, ou null. */
	public Spell selectedSpell() {
		Identifier id = selectedId();
		return id == null ? null : SpellRegistry.get(id);
	}

	/** Sort à {@code delta} crans du sort choisi (molette). */
	public Identifier offset(int delta) {
		return slots.isEmpty() ? null : slots.get(Math.floorMod(selected + delta, slots.size()));
	}

	/** Copie avec ce sort choisi (inchangée s'il n'est pas équipé). */
	public Loadout select(Identifier id) {
		int index = slots.indexOf(id);
		return index < 0 ? this : new Loadout(slots, index);
	}
}
