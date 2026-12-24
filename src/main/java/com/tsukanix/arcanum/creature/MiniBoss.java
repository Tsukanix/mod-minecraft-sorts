package com.tsukanix.arcanum.creature;

import java.lang.ref.WeakReference;

import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Le grand monstre d'un monde. Le premier sort qui le touche peut enlever au plus 80 % de sa vie totale, tous ses coups ensemble ; les
 * suivants n'ont plus de limite. S'il retrouve toute sa vie, la limite revient.
 */
public abstract class MiniBoss extends WorldCreature {
	private static final float FIRST_SPELL = 0.8F;
	private static final double FORGETS = 128 * 128;

	private final ServerBossEvent bar;
	private @Nullable WeakReference<SpellContext> first;
	private float done;

	protected MiniBoss(EntityType<? extends MiniBoss> type, Level level, BossEvent.BossBarColor color) {
		super(type, level);
		bar = new ServerBossEvent(getUUID(), getDisplayName(), color, BossEvent.BossBarOverlay.PROGRESS);
		xpReward = 60;
	}

	/** Ce qui est écrit au-dessus de sa vie. */
	protected final void title(net.minecraft.network.chat.Component name) {
		bar.setName(name);
	}

	@Override
	protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
		if (getHealth() >= getMaxHealth()) {
			first = null;
		}
		SpellContext cast = Combat.casting();
		if (cast != null && first == null) {
			first = new WeakReference<>(cast);
			done = 0;
		}
		if (cast != null && first.get() == cast) {
			amount = Math.min(amount, getMaxHealth() * FIRST_SPELL - done);
			done += amount;
		}
		if (amount > 0) {
			super.actuallyHurt(level, source, amount);
		}
	}

	@Override
	protected void always(ServerLevel level) {
		bar.setProgress(getHealth() / getMaxHealth());
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		bar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return distance > FORGETS;
	}

	@Override
	public boolean isPushable() {
		return false;
	}
}
