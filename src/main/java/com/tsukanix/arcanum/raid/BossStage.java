package com.tsukanix.arcanum.raid;

import com.tsukanix.arcanum.arena.ColosseumPlan;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Un boss ou un mini-boss : l'étape est gagnée quand il tombe. {@code spawn} le pose et le rend. */
public final class BossStage extends RaidStage {
	/** Distance du milieu où un boss qui marche est ramené. */
	private static final double LEASH = 40;

	private int lost;
	/** La consigne du point faible, une seule fois. */
	private boolean told;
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
		if (boss != null && !told && !WeakPoint.of(boss.model()).isEmpty()) {
			told = true;
			raid.tell(Component.translatable("message.arcanum.raid.weak").withStyle(ChatFormatting.LIGHT_PURPLE));
		}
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
		leash();
		return false;
	}

	/** Sorti de l'arène ou tombé dans un trou trois secondes de suite : il revient au milieu. Le Colisée est grand, plat et fermé : rien à faire là. */
	private void leash() {
		if (raid.map().plan == ColosseumPlan.PLAN || boss.isDeadOrDying() || boss.brain() == null || !boss.brain().walks()) {
			return;
		}
		Vec3 middle = Vec3.atBottomCenterOf(raid.map().plan.stage());
		boolean out = Math.hypot(boss.getX() - middle.x, boss.getZ() - middle.z) > LEASH || boss.getY() < middle.y - 10 && raid.standing().stream().allMatch(p -> p.getY() > boss.getY() + 8);
		lost = out ? lost + 1 : 0;
		if (lost > 60) {
			lost = 0;
			boss.getNavigation().stop();
			boss.snapTo(middle.x, middle.y, middle.z, boss.getYRot(), 0);
			boss.level().playSound(null, middle.x, middle.y, middle.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 2, 0.5F);
		}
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
		lost = 0;
		boss = null;
	}
}
