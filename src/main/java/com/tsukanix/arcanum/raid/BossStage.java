package com.tsukanix.arcanum.raid;

import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Un boss ou un mini-boss : l'étape est gagnée quand il tombe. {@code spawn} le pose et le rend. */
public final class BossStage extends RaidStage {
	private final Function<Raid, RaidCreature> spawn;
	private final Component name;
	private final @Nullable Component lastWords;
	private @Nullable RaidCreature boss;

	public BossStage(Raid raid, Component name, @Nullable Component lastWords, Function<Raid, RaidCreature> spawn) {
		super(raid);
		this.name = name;
		this.lastWords = lastWords;
		this.spawn = spawn;
	}

	public @Nullable RaidCreature boss() {
		return boss;
	}

	@Override
	public Component title() {
		return name;
	}

	@Override
	public void start() {
		boss = spawn.apply(raid);
	}

	@Override
	public boolean tick() {
		if (boss == null || boss.isRemoved()) {
			return true;
		}
		if (boss.deathTime == 1 && lastWords != null) {
			raid.tell(Component.translatable("raid.arcanum.says", name.copy().withStyle(ChatFormatting.GOLD), lastWords));
			raid.creatures().stream().filter(c -> c != boss).forEach(RaidCreature::discard);
		}
		return false;
	}

	@Override
	public float progress() {
		return boss == null ? 1 : boss.left();
	}

	@Override
	public int phase() {
		return boss == null || boss.brain() == null ? 0 : boss.brain().phase();
	}

	@Override
	public void clear() {
		boss = null;
	}
}
