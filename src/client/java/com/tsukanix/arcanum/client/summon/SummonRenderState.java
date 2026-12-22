package com.tsukanix.arcanum.client.summon;

import com.tsukanix.arcanum.summon.SummonPose;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public final class SummonRenderState extends LivingEntityRenderState {
	public SummonPose gesture = SummonPose.STAND;
	/** Ticks depuis le début du geste, et sa durée. */
	public float gestureTime;
	public float gestureLength = 1;
	public int form;
	public int color = -1;
	/** Tangage, en degrés (baleine). */
	public float pitch;
	/** Penchée dans son virage, de -1 à 1 (baleine). */
	public float roll;
}
