package com.tsukanix.arcanum.item;

import com.tsukanix.arcanum.spell.Spell;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Livre de test : clic droit = lance son sort. Pas de mana ni de cooldown pour l'instant. */
public class SpellBookItem extends Item {
	private final Spell spell;

	public SpellBookItem(Spell spell, Item.Properties properties) {
		super(properties);
		this.spell = spell;
	}

	public Spell spell() {
		return spell;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			spell.cast(serverLevel, serverPlayer);
		}
		return InteractionResult.SUCCESS;
	}
}
