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
 * Équipement de sorts du joueur (docs/DESIGN-SORTS.md §4) : 8 emplacements + le sort choisi.
 * v0.1 : tous les sorts sont connus, les 8 premiers enregistrés sont équipés (recalculé à chaque connexion,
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
		.syncWith(STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	public static Loadout defaultLoadout() {
		return new Loadout(SpellRegistry.all().stream().limit(SIZE).map(Spell::id).toList(), 0);
	}

	public static Loadout of(Player player) {
		return player.getAttachedOrCreate(DATA);
	}

	public Identifier selectedId() {
		return slots.isEmpty() ? null : slots.get(Math.floorMod(selected, slots.size()));
	}

	public Spell selectedSpell() {
		Identifier id = selectedId();
		return id == null ? null : SpellRegistry.get(id);
	}

	/** Sort à {@code delta} crans du sort choisi (molette). */
	public Identifier offset(int delta) {
		return slots.isEmpty() ? null : slots.get(Math.floorMod(selected + delta, slots.size()));
	}

	public Loadout select(Identifier id) {
		int index = slots.indexOf(id);
		return index < 0 ? this : new Loadout(slots, index);
	}
}
