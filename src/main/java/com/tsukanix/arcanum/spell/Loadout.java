package com.tsukanix.arcanum.spell;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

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
