package com.tsukanix.arcanum.item;

import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * Livre de test (en attendant le bâton, #4) : maintenir clic droit = appui, lâcher = relâchement.
 * Permet de tester tous les modes (TAP, CHARGE, CHANNEL…). Changer d'objet en main annule le sort.
 */
public class SpellBookItem extends Item {
	private static final int MAX_USE_TICKS = 72000;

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
		if (player instanceof ServerPlayer serverPlayer && !SpellCaster.press(serverPlayer, spell, true)) {
			return InteractionResult.FAIL;
		}
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
		// Si le sort s'est terminé tout seul (TAP, mana vide, fin de préparation), on arrête de « tenir » le livre.
		if (entity instanceof ServerPlayer player && !SpellCaster.isActive(player)) {
			player.stopUsingItem();
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
		if (entity instanceof ServerPlayer player) {
			SpellCaster.release(player, false);
		}
		return true;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return MAX_USE_TICKS;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BOW;
	}
}
