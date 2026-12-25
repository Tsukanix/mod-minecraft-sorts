package com.tsukanix.arcanum.ruin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.Lightning;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spells;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * L'opéra des Maîtres de chœur. L'air joue encore, tout seul, sur les neuf tuyaux : une première fois doucement, place après place ; puis il
 * le rejoue, et chaque note est un éclair. Même ordre, même rythme : qui a écouté sait où ne pas être. Plus la note est haute, plus la place
 * l'est aussi. Qui tombe se retrouve à sa dernière place.
 */
public final class OldTune {
	public static final int PLACES = 9;
	/** L'ordre des places dans l'air : toujours le même, depuis cette nuit-là. */
	static final int[] TUNE = {2, 0, 3, 1, 5, 4, 7, 6, 8};
	/** Les mêmes notes que le sort (TempestOrganSpell), rangées de la plus basse à la plus haute. */
	private static final int[] PITCH = {62, 65, 67, 69, 70, 73, 74, 76, 78};
	static final int BEAT = 22;
	/** Le silence entre les deux fois, et celui d'après. */
	private static final int BREATH = 34;
	private static final int AFTER = 50;
	/** Un éclair se voit venir : le cercle rouge se pose avant la note. */
	private static final int WARN = 20;
	private static final int VERSE = BEAT * PLACES;
	static final int CYCLE = VERSE + BREATH + VERSE + AFTER;
	private static final double RADIUS = 4;
	private static final double INSIDE = 3.9;
	private static final double HALL = 40;
	private static final double SEEN = 100;
	private static final double CLOUD = 80;
	private static final float SHOCK = 9;
	private static final float FALL = 4;
	private static final int BLUE = 0x7FD6FF;
	private static final int VIOLET = 0xA66BFF;

	private static int clock;
	private static int chord = -1;
	private static FxScope fx;
	private static final MagicCircle[] CIRCLES = new MagicCircle[PLACES];
	private static final Map<UUID, Integer> REACHED = new HashMap<>();

	private OldTune() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Ruin r = Ruin.CHORISTES;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			ServerLevel level = server.overworld();
			BlockPos zero = r.spot("orgue");
			if (level.players().stream().noneMatch(p -> far(zero, p) < SEEN)) {
				if (clock > 0) {
					forget();
				}
				return;
			}
			if (!level.isPositionEntityTicking(zero)) {
				return;
			}
			play(level, r, clock % CYCLE);
			if (chord >= 0) {
				finale(level, r);
			}
			for (ServerPlayer p : List.copyOf(level.players())) {
				if (!p.isSpectator() && far(zero, p) < HALL) {
					follow(level, r, p);
				}
			}
			clock++;
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> forget());
	}

	private static void forget() {
		clock = 0;
		chord = -1;
		REACHED.clear();
		still();
	}

	private static void still() {
		java.util.Arrays.fill(CIRCLES, null);
		if (fx != null) {
			fx.close();
			fx = null;
		}
	}

	private static double far(BlockPos zero, ServerPlayer p) {
		return Math.hypot(p.getX() - zero.getX() - 0.5, p.getZ() - zero.getZ() - 0.5);
	}

	private static Vec3 place(Ruin r, int i) {
		return Vec3.atBottomCenterOf(r.spot("place_" + i));
	}

	private static float pitch(int i) {
		return (float) Math.pow(2, (PITCH[i] - 69) / 12.0);
	}

	/** Le tick de la note qui frappe cette place, la deuxième fois. */
	static int strikeAt(int place) {
		for (int n = 0; n < PLACES; n++) {
			if (TUNE[n] == place) {
				return VERSE + BREATH + n * BEAT;
			}
		}
		return -1;
	}

	// ------------------------------------------------------------------ l'air, deux fois

	private static void play(ServerLevel level, Ruin r, int t) {
		if (t == 0) {
			still();
			fx = new FxScope(level, null);
			tell(level, r, "listen", ChatFormatting.AQUA);
		}
		if (fx == null) {
			return; // on arrive au milieu : la prochaine fois sera la première
		}
		if (t < VERSE) {
			if (t % BEAT == 0) {
				int i = TUNE[t / BEAT];
				Vec3 at = place(r, i);
				note(level, at, i, 2.5F);
				CIRCLES[i] = fx.groundCircle(at.add(0, 0.12, 0), (float) RADIUS, BLUE);
				level.sendParticles(ParticleTypes.NOTE, at.x, at.y + 1.6, at.z, 6, 1.4, 0.6, 1.4, 1);
				level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.3, at.z, 16, 1.8, 0.1, 1.8, 0.03);
			} else if (t % BEAT == BEAT - 4) {
				dim(TUNE[t / BEAT]);
			}
			return;
		}
		int s = t - VERSE - BREATH;
		if (s == -BREATH + 4) {
			tell(level, r, "again", ChatFormatting.GOLD);
			BlockPos sky = r.spot("orgue").above((int) CLOUD - 20);
			level.playSound(null, sky, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 3, 0.5F);
		}
		for (int n = 0; n < PLACES; n++) {
			int i = TUNE[n];
			if (s == n * BEAT - WARN) {
				Vec3 at = place(r, i);
				Danger.disc(level, at, RADIUS, WARN, null);
				CIRCLES[i] = fx.groundCircle(at.add(0, 0.12, 0), (float) RADIUS, VIOLET);
			} else if (s == n * BEAT) {
				strike(level, r, i);
				dim(i);
			}
		}
	}

	private static void dim(int i) {
		if (CIRCLES[i] != null) {
			CIRCLES[i].close(4);
			CIRCLES[i] = null;
		}
	}

	private static void note(ServerLevel level, Vec3 at, int i, float volume) {
		level.playSound(null, at.x, at.y + 1, at.z, SoundEvent.createVariableRangeEvent(Arcanum.id("tempest_organ.note")), SoundSource.AMBIENT, volume, pitch(i));
	}

	private static void strike(ServerLevel level, Ruin r, int i) {
		Vec3 at = place(r, i);
		Vec3 sky = Vec3.atBottomCenterOf(r.spot("orgue")).add((at.x - r.x()) * 0.7, CLOUD, (at.z - r.z()) * 0.7);
		Lightning.arc(level, sky, at, BLUE, 2.4F);
		Lightning.arc(level, sky, at, VIOLET, 1.4F);
		note(level, at, i, 4);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.AMBIENT, 1.4F, 0.9F + i * 0.05F);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.3, at.z, 50, 1.8, 0.2, 1.8, 0.4);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.3, at.z, 12, 1.6, 0.1, 1.6, 0.02);
		for (ServerPlayer p : List.copyOf(level.players())) {
			Vec3 gap = p.position().subtract(at);
			if (p.isSpectator() || p.isCreative() || gap.horizontalDistance() > INSIDE || Math.abs(gap.y) > 3) {
				continue;
			}
			if (p.getHealth() > SHOCK + 1) { // l'air ne tue plus personne
				p.hurtServer(level, level.damageSources().generic(), SHOCK);
			}
			say(p, "struck", ChatFormatting.LIGHT_PURPLE);
		}
	}

	// ------------------------------------------------------------------ ceux qui montent

	private static void follow(ServerLevel level, Ruin r, ServerPlayer p) {
		BlockPos top = r.spot("sommet");
		if (clock % 20 == 0 && Math.abs(p.getY() - top.getY()) < 3 && Vec3.atBottomCenterOf(top).distanceTo(p.position()) < 9) {
			if (Quests.current(p, QuestStep.Line.CENDREVAL) == QuestStep.OPERA && chord < 0) {
				chord = 0; // quelqu'un est venu écouter : l'accord que personne n'avait entendu
			}
			Quests.reached(p, QuestStep.OPERA);
		}
		if (p.onGround()) {
			for (int i = 0; i < PLACES; i++) {
				Vec3 gap = place(r, i).subtract(p.position());
				if (gap.horizontalDistance() < INSIDE && Math.abs(gap.y) < 1.5) {
					REACHED.put(p.getUUID(), i);
				}
			}
			if (p.getY() < r.spot("orgue").getY() + 2) {
				REACHED.remove(p.getUUID()); // redescendu à pied : il repart d'en bas
			}
			return;
		}
		Integer last = REACHED.get(p.getUUID());
		if (last == null || p.isCreative() || p.getAbilities().flying || p.fallDistance < 3.5 || p.getY() > place(r, last).y - 2) {
			return;
		}
		Vec3 back = place(r, last);
		level.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 0.8, p.getZ(), 20, 0.3, 0.6, 0.3, 0.03);
		p.resetFallDistance();
		p.teleportTo(back.x, back.y + 0.1, back.z);
		p.setDeltaMovement(Vec3.ZERO);
		p.needsSync = true;
		if (p.getHealth() > FALL + 1) {
			p.hurtServer(level, level.damageSources().generic(), FALL);
		}
		say(p, "fall", ChatFormatting.GRAY);
	}

	/** Au sommet, les neuf tuyaux sonnent ensemble. Puis plus rien, pour la première fois. */
	private static void finale(ServerLevel level, Ruin r) {
		int t = chord++;
		Vec3 sky = Vec3.atBottomCenterOf(r.spot("orgue")).add(0, CLOUD, 0);
		if (t == 0) {
			clock += CYCLE - Math.floorMod(clock, CYCLE) - AFTER; // l'air attend son tour
			still();
		}
		if (t < 27 && t % 3 == 0) {
			int i = t / 3;
			note(level, place(r, i), i, 5);
			Lightning.arc(level, place(r, i), sky, i % 2 == 0 ? BLUE : VIOLET, 1.8F);
		} else if (t == 34) {
			for (int i = 0; i < PLACES; i += 2) {
				note(level, place(r, i), i, 5);
			}
			for (int i = 0; i < PLACES; i++) {
				Lightning.arc(level, place(r, i), sky, BLUE, 2.6F);
				Lightning.arc(level, place(r, i), place(r, (i + 1) % PLACES), VIOLET, 1.6F);
			}
			level.playSound(null, BlockPos.containing(sky), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 6, 0.6F);
		} else if (t == 46) {
			tell(level, r, "chord", ChatFormatting.WHITE);
			chord = -1;
		}
	}

	private static void tell(ServerLevel level, Ruin r, String key, ChatFormatting color) {
		BlockPos zero = r.spot("orgue");
		for (ServerPlayer p : level.players()) {
			if (far(zero, p) < HALL) {
				say(p, key, color);
			}
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.tune." + key).withStyle(color));
	}

	/** Ticks avant l'éclair de cette place, ou -1 tant que l'air n'a pas commencé. Pour les essais. */
	public static int before(int place) {
		return fx == null ? -1 : Math.floorMod(strikeAt(place) - clock, CYCLE);
	}

	/** Où en est l'air, de 0 à la fin. Pour les essais. */
	public static int time() {
		return clock % CYCLE;
	}

	/** Le coffre et le dernier livret. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.CHORISTES;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (pos.equals(r.spot("coffre"))) {
			if (main) {
				Ruins.open(p, r, Spells.TEMPEST_ORGAN, new ItemStack(WorldOre.CINDER_IRON.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (main) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.choristes"), Component.translatable("book.arcanum.choristes.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
