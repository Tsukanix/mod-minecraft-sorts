package com.tsukanix.arcanum.raid;

import net.minecraft.network.chat.Component;

/** Une étape d'un raid. Si toute l'équipe tombe, elle est vidée ({@link #clear}) puis recommencée ({@link #start}). */
public abstract class RaidStage {
	protected final Raid raid;
	/** Ticks depuis le début de l'étape. */
	protected int ticks;

	protected RaidStage(Raid raid) {
		this.raid = raid;
	}

	public abstract Component title();

	public abstract void start();

	/** Vrai quand l'étape est réussie. */
	public abstract boolean tick();

	/** Avancement, de 0 à 1, pour la barre. */
	public abstract float progress();

	/** Retire ce que l'étape a posé (les créatures sont déjà retirées par le raid). */
	public void clear() {
	}
}
