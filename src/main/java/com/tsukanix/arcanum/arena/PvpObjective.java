package com.tsukanix.arcanum.arena;

import java.util.List;
import java.util.UUID;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Ce qu'il y a à tenir ou à prendre sur la carte : la colline, ou les deux drapeaux. Les points vont à {@link ArenaMatch}. */
final class PvpObjective {
	static final String TAG = "arcanum.pvp_flag";
	static final double HILL_RADIUS = 9;
	private static final double TAKE_RADIUS = 2.2;
	private static final double BASE_RADIUS = 3.5;
	/** Un drapeau tombé rentre tout seul après ce temps. */
	private static final int DROPPED_TICKS = 20 * 20;
	static final int[] COLORS = { 0xE8E8F0, 0xFF5548, 0x4C8DFF };

	private final ArenaMatch match;
	private final ServerLevel level;
	private final PvpMode mode;
	private final Vec3 hill;
	/** Camp qui tient la colline (0 : personne, ou disputée). */
	private int owner;
	private final Flag[] flags = new Flag[3];

	private static final class Flag {
		final Vec3 base;
		Vec3 at;
		@Nullable UUID carrier;
		int droppedAt;
		Display.@Nullable ItemDisplay banner;

		Flag(Vec3 base) {
			this.base = base;
			this.at = base;
		}
	}

	PvpObjective(ArenaMatch match, ServerLevel level, ArenaPlan plan, PvpMode mode) {
		this.match = match;
		this.level = level;
		this.mode = mode;
		this.hill = Vec3.atBottomCenterOf(plan.center());
		if (mode == PvpMode.FLAG) {
			flags[1] = new Flag(Vec3.atBottomCenterOf(plan.base(1)));
			flags[2] = new Flag(Vec3.atBottomCenterOf(plan.base(2)));
		}
	}

	/** {@code active} : les joueurs qui se battent en ce moment. */
	void tick(int ticks, List<ServerPlayer> active) {
		if (mode == PvpMode.HILL) {
			hill(ticks, active);
		} else if (mode == PvpMode.FLAG) {
			flag(1, ticks, active);
			flag(2, ticks, active);
		}
	}

	private void hill(int ticks, List<ServerPlayer> active) {
		int[] here = new int[3];
		for (ServerPlayer p : active) {
			Vec3 d = p.position().subtract(hill);
			if (d.x * d.x + d.z * d.z <= HILL_RADIUS * HILL_RADIUS && Math.abs(d.y) < 8) {
				here[match.team(p)]++;
			}
		}
		int now = here[1] > 0 && here[2] == 0 ? 1 : here[2] > 0 && here[1] == 0 ? 2 : 0;
		if (now != owner) {
			owner = now;
			if (now != 0) {
				match.tell(Component.translatable("message.arcanum.pvp.hill", ArenaTeams.name(now)));
				sound(hill, SoundEvents.BEACON_ACTIVATE, 1.4F);
			}
		}
		if (owner != 0 && ticks % 20 == 0) {
			match.point(owner, 1);
		}
		if (ticks % 6 == 0) {
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, COLORS[owner], 1.4F), hill.add(0, 0.25, 0), new Vec3(0, 1, 0), HILL_RADIUS, 48,
				ticks * 0.02);
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, COLORS[owner], 1.8F), hill.add(0, 1 + ticks % 60 * 0.12, 0), new Vec3(0, 1, 0), 1.4,
				10, ticks * 0.05);
		}
	}

	private void flag(int team, int ticks, List<ServerPlayer> active) {
		Flag f = flags[team];
		if (f.carrier != null) {
			ServerPlayer carrier = active.stream().filter(p -> p.getUUID().equals(f.carrier)).findFirst().orElse(null);
			if (carrier == null) { // tombé au combat, ou parti
				f.carrier = null;
				f.droppedAt = ticks;
				say("flag_dropped", team, null);
			} else {
				f.at = carrier.position();
				if (carrier.position().distanceTo(flags[3 - team].base) <= BASE_RADIUS) {
					f.carrier = null;
					f.at = f.base;
					match.point(3 - team, 1);
					say("flag_captured", team, carrier);
					sound(flags[3 - team].base, SoundEvents.PLAYER_LEVELUP, 0.8F);
				}
			}
		} else {
			boolean home = f.at == f.base;
			if (!home && ticks - f.droppedAt >= DROPPED_TICKS) {
				f.at = f.base;
				say("flag_returned", team, null);
				home = true;
			}
			for (ServerPlayer p : active) {
				if (p.position().distanceTo(f.at) > TAKE_RADIUS) {
					continue;
				}
				if (match.team(p) != team) {
					f.carrier = p.getUUID();
					say("flag_taken", team, p);
					sound(f.at, SoundEvents.BELL_BLOCK, 1.5F);
					break;
				} else if (!home) {
					f.at = f.base;
					say("flag_returned", team, p);
					break;
				}
			}
		}
		show(f, team, ticks);
	}

	private void show(Flag f, int team, int ticks) {
		if (f.banner == null || f.banner.isRemoved()) {
			f.banner = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
			f.banner.setItemStack(new ItemStack(team == 1 ? Items.BANNER.red() : Items.BANNER.blue()));
			f.banner.setGlowingTag(true);
			f.banner.setGlowColorOverride(COLORS[team]);
			f.banner.setPosRotInterpolationDuration(2);
			f.banner.addTag(TAG);
			f.banner.snapTo(f.at.x, f.at.y + 1, f.at.z);
			level.addFreshEntity(f.banner);
		}
		f.banner.snapTo(f.at.x, f.at.y + (f.carrier == null ? 1 : 2.7), f.at.z, ticks * 3 % 360, 0);
		if (ticks % 6 == 0) {
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, COLORS[team], 1.3F), f.base.add(0, 0.2, 0), new Vec3(0, 1, 0), BASE_RADIUS, 24, ticks * 0.03);
		}
	}

	private void say(String key, int team, @Nullable ServerPlayer by) {
		String suffix = by == null ? "" : "_by";
		if (key.equals("flag_taken") || key.equals("flag_captured")) {
			suffix = "";
		}
		match.tell(Component.translatable("message.arcanum.pvp." + key + suffix, ArenaTeams.name(team), by == null ? "" : ArenaTeams.paint(by.getScoreboardName(), match.team(by)))
			.withStyle(ChatFormatting.GOLD));
	}

	private void sound(Vec3 at, net.minecraft.sounds.SoundEvent sound, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, 2F, pitch);
	}

	/** Ce qui est posé sur la carte par une partie en cours. */
	boolean owns(Entity e) {
		return flags[1] != null && (flags[1].banner == e || flags[2].banner == e);
	}

	/** Position du drapeau de ce camp, et qui le porte (tests). */
	@Nullable Vec3 flagAt(int team) {
		return flags[team] == null ? null : flags[team].at;
	}

	void clear() {
		for (Flag f : flags) {
			if (f != null && f.banner != null) {
				f.banner.discard();
			}
		}
	}
}
