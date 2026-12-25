package com.tsukanix.arcanum.ruin;

import com.mojang.math.Transformation;

import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spells;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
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
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * La place de verre des Porte-lumière. La lumière revient par vagues, et tourne autour de la ville : les ombres des pierres debout tournent
 * avec elle. On n'avance que dans une ombre. Chacune finit par toucher la pierre suivante : on attend, puis on passe. Qui reste au soleil est
 * brûlé un peu, puis ramené au dernier abri. Entre deux vagues, une seconde et demie sans lumière, et sans ombre.
 */
public final class TurningShadows {
	public static final int STONES = 18;
	/** La vague, puis le noir. */
	public static final int LIT = 170;
	public static final int DARK = 30;
	/** Ce que la lumière tourne à chaque tick de vague : un tour en 22 secondes. */
	public static final double TURN = 0.014;
	/** Longueur et demi-largeur d'une ombre ; le joueur y a droit à un demi-pas de plus. */
	private static final double LONG = 12.5;
	private static final double HALF = 1.6;
	private static final double SLACK = 0.35;
	/** La place, entre la galerie de la tour et le bord des maisons. */
	public static final double INNER = 16.4;
	public static final double OUTER = 45;
	/** Ticks au soleil avant d'être ramené à l'abri. */
	public static final int LIMIT = 30;
	private static final int GRACE = 8;
	private static final float BURN = 2;
	private static final double SEEN = 110;
	private static final double SUN_FAR = 58;
	private static final double SUN_HIGH = 54;
	private static final String TAG = "arcanum_ombre";

	private static int clock;
	private static final List<Display.BlockDisplay> SHADES = new ArrayList<>();
	private static final List<Display.BlockDisplay> SUN = new ArrayList<>();
	private static final List<Entity> STRAYS = new ArrayList<>();
	private static final Map<UUID, Integer> BURNT = new HashMap<>();
	private static final Map<UUID, Vec3> SAFE = new HashMap<>();

	private TurningShadows() {
	}

	static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> { // une ombre enregistrée par un arrêt brutal
			if (entity instanceof Display.BlockDisplay d && d.entityTags().contains(TAG) && !SHADES.contains(d) && !SUN.contains(d)) {
				STRAYS.add(d);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			STRAYS.forEach(Entity::discard);
			STRAYS.clear();
			Ruin r = Ruin.PORTEURS;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			ServerLevel level = server.overworld();
			if (level.players().stream().noneMatch(p -> far(r, p.position()) < SEEN)) {
				forget();
				return;
			}
			if (level.isPositionEntityTicking(r.spot("centre"))) {
				turn(level, r);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> forget());
	}

	private static void forget() {
		if (clock == 0 && SHADES.isEmpty()) {
			return;
		}
		SHADES.forEach(Entity::discard);
		SHADES.clear();
		SUN.forEach(Entity::discard);
		SUN.clear();
		BURNT.clear();
		SAFE.clear();
		clock = 0;
	}

	private static double far(Ruin r, Vec3 p) {
		return Math.hypot(p.x - r.x() - 0.5, p.z - r.z() - 0.5);
	}

	/** Vers où vont les ombres à cet instant : 0 à l'est, un quart de tour au sud. */
	public static double angle(int time) {
		int turns = time / (LIT + DARK);
		return (turns * LIT + Math.min(LIT, time % (LIT + DARK))) * TURN + Math.PI / 2 - 1;
	}

	/** La lumière est-elle là ? */
	public static boolean lit(int time) {
		return time % (LIT + DARK) < LIT;
	}

	/** Ce point est-il dans l'ombre de cette pierre ? */
	public static boolean shades(double dx, double dz, double angle) {
		double along = dx * Math.cos(angle) + dz * Math.sin(angle);
		double aside = Math.abs(dz * Math.cos(angle) - dx * Math.sin(angle));
		return Math.hypot(dx, dz) < HALF + SLACK || along > 0 && along < LONG + SLACK && aside < HALF + SLACK;
	}

	private static void turn(ServerLevel level, Ruin r) {
		if (SHADES.isEmpty() || SHADES.getFirst().isRemoved()) {
			raise(level, r);
		}
		boolean lit = lit(clock);
		double angle = angle(clock);
		int t = clock % (LIT + DARK);
		if (t % 2 == 0) {
			draw(angle, lit ? 1 : 0, t == 0 || t == LIT ? 8 : 2);
		}
		Vec3 mid = Vec3.atBottomCenterOf(r.spot("centre"));
		if (t == 0) {
			play(level, mid.add(0, 10, 0), SoundEvents.BEACON_ACTIVATE, 5, 0.6F);
		} else if (t == LIT) {
			play(level, mid.add(0, 10, 0), SoundEvents.BEACON_DEACTIVATE, 5, 0.6F);
		}
		for (ServerPlayer p : List.copyOf(level.players())) {
			follow(level, r, p, lit && t > GRACE, angle);
		}
		if (clock % 20 == 0) {
			BlockPos top = r.spot("sommet");
			for (ServerPlayer p : List.copyOf(level.players())) {
				if (Math.abs(p.getY() - top.getY()) < 3 && far(r, p.position()) < 12) {
					Quests.reached(p, QuestStep.WHITE_TOWN);
				}
			}
		}
		clock++;
	}

	private static void follow(ServerLevel level, Ruin r, ServerPlayer p, boolean lit, double angle) {
		double d = far(r, p.position());
		double up = p.getY() - r.spot("centre").getY();
		if (d > SEEN || p.isSpectator() || p.isCreative()) {
			return;
		}
		if (d >= OUTER || d <= INNER || up > 30 || up < -3) {
			if (d < OUTER + 12 && up > -1 && up < 3 && p.onGround()) {
				if (d > OUTER + 0.5 && !SAFE.containsKey(p.getUUID())) {
					say(p, "edge", ChatFormatting.GOLD);
				}
				SAFE.put(p.getUUID(), p.position());
			}
			BURNT.remove(p.getUUID());
			return;
		}
		int burnt = BURNT.getOrDefault(p.getUUID(), 0);
		if (!lit || shaded(r, p)) {
			if (burnt > 0) {
				BURNT.put(p.getUUID(), burnt - 1);
			}
			return;
		}
		BURNT.put(p.getUUID(), ++burnt);
		if (burnt % 3 == 0) {
			level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 5, 0.3, 0.6, 0.3, 0.03);
		}
		if (burnt % 10 == 1) {
			say(p, "light", ChatFormatting.GOLD);
			play(level, p.position(), SoundEvents.FIRE_EXTINGUISH, 0.6F, 1.5F);
			if (burnt > 1 && p.getHealth() > BURN + 2) { // elle brûle, elle ne tue pas
				p.hurtServer(level, level.damageSources().onFire(), BURN);
			}
		}
		if (burnt >= LIMIT) {
			Vec3 back = SAFE.getOrDefault(p.getUUID(), Vec3.atBottomCenterOf(r.spot("bord")));
			BURNT.remove(p.getUUID());
			p.teleportTo(back.x, back.y, back.z);
			play(level, back, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.5F);
			say(p, "back", ChatFormatting.GRAY);
		}
	}

	private static boolean shaded(Ruin r, ServerPlayer p) {
		double angle = angle(clock);
		for (int i = 0; i < STONES; i++) {
			BlockPos s = r.spot("pierre_" + i);
			if (shades(p.getX() - s.getX() - 0.5, p.getZ() - s.getZ() - 0.5, angle)) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ ce qu'on voit

	private static void raise(ServerLevel level, Ruin r) {
		SHADES.forEach(Entity::discard);
		SHADES.clear();
		SUN.forEach(Entity::discard);
		SUN.clear();
		for (int i = 0; i < STONES; i++) {
			SHADES.add(display(level, Blocks.CONCRETE.black(), Vec3.atBottomCenterOf(r.spot("pierre_" + i)).add(0, 0.015 + i * 0.0015, 0))); // jamais deux ombres dans le même plan
		}
		for (int i = 0; i < 3; i++) {
			SUN.add(display(level, i == 0 ? Blocks.CONCRETE.white() : Blocks.OCHRE_FROGLIGHT, Vec3.atBottomCenterOf(r.spot("centre")).add(0, SUN_HIGH, 0)));
		}
		draw(angle(clock), 0, 0);
		SHADES.forEach(level::addFreshEntity);
		SUN.forEach(d -> d.setBrightnessOverride(net.minecraft.util.Brightness.FULL_BRIGHT));
		SUN.forEach(level::addFreshEntity);
	}

	private static Display.BlockDisplay display(ServerLevel level, Block look, Vec3 at) {
		Display.BlockDisplay d = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
		d.setBlockState(look.defaultBlockState());
		d.snapTo(at.x, at.y, at.z, 0, 0);
		d.setViewRange(4);
		d.addTag(TAG);
		return d;
	}

	/** Les ombres, et le point de lumière en face d'elles. Dans le noir, elles rentrent sous leur pierre. */
	private static void draw(double angle, float grown, int ticks) {
		Quaternionf spin = new Quaternionf().rotateY((float) -angle);
		for (Display.BlockDisplay d : SHADES) {
			put(d, spin.transform(new Vector3f(0, 0, (float) -HALF)), new Quaternionf(spin), new Vector3f((float) LONG * grown + 0.01F, 0.01F, (float) HALF * 2), ticks);
		}
		for (int i = 0; i < SUN.size(); i++) {
			float size = (i == 0 ? 5 : 4.4F) * (0.15F + 0.85F * grown);
			Quaternionf tilt = new Quaternionf().rotateXYZ(i * 0.8F, (float) angle + i, i * 0.5F);
			Vector3f at = tilt.transform(new Vector3f(-size / 2, -size / 2, -size / 2)).add((float) (-Math.cos(angle) * SUN_FAR), 0, (float) (-Math.sin(angle) * SUN_FAR));
			put(SUN.get(i), at, tilt, new Vector3f(size, size, size), ticks);
		}
	}

	private static void put(Display.BlockDisplay d, Vector3f shift, Quaternionf spin, Vector3f size, int ticks) {
		d.setTransformationInterpolationDelay(0);
		d.setTransformationInterpolationDuration(ticks);
		d.setTransformation(new Transformation(shift, spin, size, new Quaternionf()));
	}

	private static void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.porteurs." + key).withStyle(color));
	}

	/** Pour les essais : l'heure de la place. */
	public static int clock() {
		return clock;
	}

	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.PORTEURS;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (pos.equals(r.spot("coffre"))) {
			if (main) {
				Ruins.open(p, r, Spells.ZENITH_COLUMN, new ItemStack(Items.AMETHYST_SHARD, 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (main) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.porteurs"), Component.translatable("book.arcanum.porteurs.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("perchoir"))) {
			if (main) {
				say(p, "glasses", ChatFormatting.GRAY);
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
