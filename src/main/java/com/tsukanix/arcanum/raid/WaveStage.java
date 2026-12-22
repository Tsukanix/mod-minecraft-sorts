package com.tsukanix.arcanum.raid;

import net.minecraft.network.chat.Component;

/** Des vagues : la suivante arrive quand il ne reste presque personne. */
public final class WaveStage extends RaidStage {
	private final int waves;
	private final RaidDef.WaveMaker maker;
	private int wave;
	private long size;
	private int next;

	public WaveStage(Raid raid, int waves, RaidDef.WaveMaker maker) {
		super(raid);
		this.waves = waves;
		this.maker = maker;
	}

	@Override
	public Component title() {
		return Component.translatable("raid.arcanum.wave", Math.max(1, wave), waves);
	}

	@Override
	public void start() {
		wave = 0;
		next = 20;
	}

	@Override
	public boolean tick() {
		long alive = raid.alive();
		if (next > 0) {
			if (--next == 0) {
				wave++;
				maker.spawn(raid, wave);
				size = raid.alive();
				if (wave > 1) {
					raid.tell(title());
				}
			}
			return false;
		}
		if (wave >= waves) {
			return alive == 0;
		}
		if (alive <= size / 5) {
			next = 40;
		}
		return false;
	}

	@Override
	public float progress() {
		return size == 0 ? 1 : (float) raid.alive() / size;
	}
}
