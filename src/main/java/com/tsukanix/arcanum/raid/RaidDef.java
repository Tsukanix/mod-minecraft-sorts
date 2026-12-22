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
 * @param ultimate le ou les sorts de tier 4 gagnés, séparés par une virgule
 */
public record RaidDef(String id, Function<Raid, List<RaidStage>> stages, Function<Raid, RaidStage> boss, WaveMaker wave, String ultimate, RaidScore.Tracks music) {
	/** Ce sort se gagne-t-il ici ? */
	public boolean gives(String spell) {
		return List.of(ultimate.split(",")).contains(spell);
	}

	@FunctionalInterface
	public interface WaveMaker {
		void spawn(Raid raid, int wave);
	}
}
