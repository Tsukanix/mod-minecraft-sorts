package com.tsukanix.arcanum.raid;

import java.util.List;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Une énigme : des lieux s'allument l'un après l'autre, chacun avec sa couleur et sa note ; il faut ensuite y passer dans le même
 * ordre. Une erreur rejoue la suite. Trois suites, de plus en plus longues.
 */
public final class SequenceStage extends RaidStage {
	private static final int[] COLORS = {0xFF6A5A, 0x6AB8FF, 0x8CF07A, 0xFFD84A, 0xD08CFF, 0xFFFFFF};
	private static final double RADIUS = 2.6;
	private static final int SHOW = 22;
	private static final int[] LENGTHS = {3, 4, 5};

	private final Component title;
	private final List<Vec3> places;
	private final SoundEvent note;
	private int round;
	private int[] order = {};
	private int step;
	/** Ticks de la démonstration, négatifs avant qu'elle commence ; après la fin, aux joueurs. */
	private int show;
	private int lit = -1;
	private int litUntil;
	/** Le dernier lieu touché : il faut en sortir avant d'y revenir. */
	private int inside = -1;

	public SequenceStage(Raid raid, Component title, List<Vec3> places, SoundEvent note) {
		super(raid);
		this.title = title;
		this.places = places;
		this.note = note;
	}

	/** Le lieu attendu, ou null pendant la démonstration. */
	public @Nullable Vec3 next() {
		return show < order.length * SHOW || step >= order.length ? null : places.get(order[step]);
	}

	@Override
	public Component title() {
		return title;
	}

	@Override
	public void start() {
		round = 0;
		deal();
	}

	private void deal() {
		order = new int[LENGTHS[round]];
		for (int i = 0; i < order.length; i++) {
			do {
				order[i] = raid.level().getRandom().nextInt(places.size());
			} while (i > 0 && order[i] == order[i - 1]);
		}
		replay();
	}

	private void replay() {
		show = -30;
		step = 0;
		inside = -1;
		raid.tell(Component.translatable("raid.arcanum.sequence.watch").withStyle(ChatFormatting.YELLOW));
	}

	private void light(int i) {
		lit = i;
		litUntil = ticks + 16;
		Vec3 at = places.get(i);
		raid.level().playSound(null, at.x, at.y, at.z, note, SoundSource.BLOCKS, 4, (float) Math.pow(2, (i * 2 - 5) / 12.0));
		raid.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, COLORS[i % COLORS.length], 3), true, true, at.x, at.y + 3, at.z, 40, 0.3, 2.4, 0.3, 0.02);
	}

	@Override
	public boolean tick() {
		int demo = order.length * SHOW;
		if (show < demo) {
			if (show >= 0 && show % SHOW == 0) {
				light(order[show / SHOW]);
			}
			if (++show == demo) {
				raid.tell(Component.translatable("raid.arcanum.sequence.play").withStyle(ChatFormatting.GREEN));
			}
		} else {
			play();
		}
		if (ticks % 5 == 0) {
			for (int i = 0; i < places.size(); i++) {
				boolean on = i == lit && ticks < litUntil;
				ParticleShapes.circle(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, COLORS[i % COLORS.length], on ? 3 : 1.3F), places.get(i).add(0, 0.25, 0), new Vec3(0, 1, 0),
					RADIUS, on ? 26 : 16, ticks * 0.02);
			}
		}
		return round >= LENGTHS.length;
	}

	private void play() {
		int at = -1;
		for (int i = 0; i < places.size(); i++) {
			Vec3 c = places.get(i);
			if (raid.standing().stream().anyMatch(p -> Math.hypot(p.getX() - c.x, p.getZ() - c.z) < RADIUS && Math.abs(p.getY() - c.y) < 3)) {
				if (i == inside) {
					return; // déjà compté
				}
				at = i;
			}
		}
		inside = at;
		if (at < 0) {
			return;
		}
		light(at);
		if (at != order[step]) {
			raid.tell(Component.translatable("raid.arcanum.sequence.wrong").withStyle(ChatFormatting.RED));
			replay();
		} else if (++step == order.length && ++round < LENGTHS.length) {
			deal();
		}
	}

	@Override
	public float progress() {
		return Math.min(1, (round + (order.length == 0 ? 0 : (float) step / order.length)) / LENGTHS.length);
	}
}
