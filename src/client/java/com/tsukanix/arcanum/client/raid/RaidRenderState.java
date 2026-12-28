package com.tsukanix.arcanum.client.raid;

import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Ce que {@link RaidCreatureRenderer} retient d'une créature de raid pour dessiner une image : modèle, variante, geste. */
public final class RaidRenderState extends LivingEntityRenderState {
	public String model = "statue";
	public int form;
	public RaidPose gesture = RaidPose.NONE;
	/** Ticks depuis le début du geste, et sa durée. */
	public float gestureTime;
	public float gestureLength = 1;
	public float death;
	/** Ce que montre son point faible (voir {@code WeakPoint}). */
	public int weak;
}
