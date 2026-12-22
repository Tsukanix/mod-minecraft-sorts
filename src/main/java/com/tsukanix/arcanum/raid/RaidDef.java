package com.tsukanix.arcanum.raid;

import java.util.List;
import java.util.function.Function;

/**
 * Un raid : sa carte, ses étapes et son boss.
 *
 * @param id nom du raid, et de sa carte ({@code <id>_raid} et {@code <id>_raid_2} en sont les copies)
 * @param stages les étapes avant le boss
 * @param boss l'étape du boss
 * @param wave une vague de créatures de ce raid, pour les variantes « vagues » et « défense » (numéro à partir de 1)
 * @param ultimate le sort de tier 4 gagné
 */
public record RaidDef(String id, Function<Raid, List<RaidStage>> stages, Function<Raid, RaidStage> boss, WaveMaker wave, String ultimate, RaidScore.Tracks music) {
	@FunctionalInterface
	public interface WaveMaker {
		void spawn(Raid raid, int wave);
	}
}
