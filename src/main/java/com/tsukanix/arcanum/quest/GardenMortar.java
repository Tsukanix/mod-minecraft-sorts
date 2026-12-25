package com.tsukanix.arcanum.quest;

import java.util.ArrayList;
import java.util.List;

import com.mojang.math.Transformation;

import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.creature.WorldCreature;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Adventure;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * La cour du Mortier, à Cendreval. La vieille pièce d'exercice tire maintenant des sacs de graines, et il faut faire l'inverse de ce que
 * toute la rue a appris : courir sous ce qui tombe. Six carrés fleuris, et la dernière salve part toute seule. Un sac manqué ne coûte rien.
 */
public final class GardenMortar {
	public static final int BEDS = 6;
	/** Le vol du premier sac et ce que chaque carré en fleurs lui enlève. */
	private static final int FLIGHT = 92;
	private static final int FASTER = 5;
	/** Ticks entre deux sacs : le temps de souffler, et de voir où le suivant va. */
	private static final int PAUSE = 34;
	/** On attrape le sac d'aussi loin du milieu du carré. */
	private static final double CATCH = 2.3;
	private static final double TOP = 20;
	/** La dernière salve : le sifflet, le départ, l'éclatement, puis les pétales. */
	private static final int WHISTLE = 30;
	private static final int BURST = 78;
	private static final int PETALS = 200;
	private static final int REST = 500;
	private static final double YARD = 26;
	private static final double SEEN = 60;
	private static final int LEFT_ALONE = 600;
	private static final int GREEN = 0x8FE36B;
	private static final String TAG = "arcanum_sac";

	/** Où en est la pièce. */
	public enum Gun {
		/** Il manque le fer de la culasse. */
		BROKEN,
		/** Elle attend qu'on la touche. */
		READY,
		FIRING,
		/** La salve, les pétales, puis le silence. */
		SALVO
	}

	private static Gun gun;
	private static int clock;
	private static final boolean[] BLOOM = new boolean[BEDS];
	private static int bed = -1;
	private static int flight;
	private static int alone;
	private static FxScope fx;
	private static MagicCircle circle;
	private static final List<Display.BlockDisplay> SACKS = new ArrayList<>();
	private static final List<Entity> STRAYS = new ArrayList<>();

	private GardenMortar() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer p) || !Hautaccord.guards(level, hit.getBlockPos())) {
				return InteractionResult.PASS;
			}
			return touch(p, (ServerLevel) level, hand, hit.getBlockPos());
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> { // un sac enregistré par un arrêt brutal
			if (entity instanceof Display && entity.entityTags().contains(TAG) && !SACKS.contains(entity)) {
				STRAYS.add(entity);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!STRAYS.isEmpty()) {
				STRAYS.forEach(Entity::discard);
				STRAYS.clear();
			}
			if (Hautaccord.exists() && Adventure.on(server)) {
				tick(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (gun != null && Hautaccord.exists()) {
				rest(server.overworld()); // les carrés sont vidés avant la sauvegarde
			}
			forget();
		});
	}

	private static void forget() {
		drop();
		gun = null;
		clock = alone = 0;
		bed = -1;
		java.util.Arrays.fill(BLOOM, false);
	}

	/** Plus rien en l'air. */
	private static void drop() {
		SACKS.forEach(Entity::discard);
		SACKS.clear();
		circle = null;
		if (fx != null) {
			fx.close();
			fx = null;
		}
	}

	private static void rest(ServerLevel world) {
		breech(world, false);
		for (int i = 0; i < BEDS; i++) {
			plant(world, i, false);
		}
		gun = Gun.BROKEN;
	}

	private static BlockPos breech() {
		return Hautaccord.spot("mortier");
	}

	private static Vec3 bed(int i) {
		return Vec3.atBottomCenterOf(Hautaccord.spot("carre_" + i));
	}

	private static void breech(ServerLevel world, boolean whole) {
		set(world, breech(), whole ? WorldOre.CINDER_IRON.block().defaultBlockState() : Blocks.AIR.defaultBlockState());
	}

	private static void plant(ServerLevel world, int i, boolean bloom) {
		BLOOM[i] = bloom;
		BlockPos mid = Hautaccord.spot("carre_" + i);
		for (BlockPos p : BlockPos.betweenClosed(mid.offset(-1, 0, -1), mid.offset(1, 0, 1))) {
			set(world, p, bloom ? Blocks.POPPY.defaultBlockState() : Blocks.AIR.defaultBlockState());
		}
	}

	private static void set(ServerLevel world, BlockPos p, BlockState state) {
		if (world.isLoaded(p) && world.getBlockState(p) != state) {
			Hautaccord.work(() -> world.setBlock(p.immutable(), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
		}
	}

	private static InteractionResult touch(ServerPlayer p, ServerLevel world, InteractionHand hand, BlockPos pos) {
		BlockPos d = pos.subtract(breech());
		if (Math.abs(d.getX()) > 2 || d.getZ() < -1 || d.getZ() > 7 || d.getY() < -1 || d.getY() > 7) {
			return InteractionResult.PASS;
		}
		if (hand != InteractionHand.MAIN_HAND || gun == null || gun == Gun.FIRING || gun == Gun.SALVO || Quests.current(p, QuestStep.Line.CENDREVAL) == QuestStep.URSULE) {
			return InteractionResult.SUCCESS_SERVER;
		}
		if (gun == Gun.BROKEN) {
			if (!p.getMainHandItem().is(WorldOre.CINDER_IRON.gem())) {
				say(p, "needs", ChatFormatting.GOLD);
				return InteractionResult.SUCCESS_SERVER;
			}
			p.getMainHandItem().consume(1, p);
			breech(world, true);
			world.playSound(null, breech(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.BLOCKS, 2, 0.6F);
		}
		gun = Gun.FIRING;
		clock = -PAUSE - 20; // le temps d'aller voir les carrés
		say(p, "set", ChatFormatting.AQUA);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static void tick(ServerLevel world) {
		Vec3 mid = bed(1);
		boolean near = false;
		List<ServerPlayer> here = new ArrayList<>();
		for (ServerPlayer p : world.players()) {
			double far = p.position().subtract(mid).horizontalDistance();
			near |= far < SEEN;
			if (far < YARD && !p.isSpectator()) {
				here.add(p);
			}
		}
		alone = near ? 0 : alone + 1;
		if (!near) {
			if (gun != null && alone > LEFT_ALONE) {
				rest(world);
				forget();
			}
			return;
		}
		if (!world.isLoaded(breech()) || !world.isPositionEntityTicking(breech())) {
			return;
		}
		if (gun == null) {
			rest(world); // un arrêt brutal a pu laisser des fleurs
		}
		if (gun == Gun.FIRING) {
			fire(world, here);
		} else if (gun == Gun.SALVO) {
			salvo(world, here);
		}
	}

	private static int blooming() {
		int n = 0;
		for (boolean b : BLOOM) {
			n += b ? 1 : 0;
		}
		return n;
	}

	// ------------------------------------------------------------------ un sac après l'autre

	private static void fire(ServerLevel world, List<ServerPlayer> here) {
		if (here.isEmpty() && bed < 0) {
			return; // elle ne tire pas pour personne
		}
		clock++;
		if (clock < 0) {
			if (clock == -14) {
				world.playSound(null, breech(), SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.5F, 0.8F);
			}
			return;
		}
		Vec3 from = Vec3.atCenterOf(Hautaccord.spot("mortier_bouche"));
		if (clock == 0) {
			int pick = world.getRandom().nextInt(BEDS - blooming());
			for (int i = 0; i < BEDS; i++) {
				if (!BLOOM[i] && pick-- == 0) {
					bed = i;
				}
			}
			flight = FLIGHT - FASTER * blooming();
			boom(world, from, 0.8F);
			sack(world, from, 1.15F);
			fx = new FxScope(world, null);
			circle = fx.groundCircle(bed(bed).add(0, 0.12, 0), 2.6F, GREEN);
			if (circle != null) {
				circle.setSpin(3);
			}
		}
		Vec3 to = bed(bed);
		double k = clock / (double) flight;
		if (clock < flight) {
			put(0, from, arc(from, to, k), clock * 0.14F, 1.15F);
			if (clock % 3 == 0) {
				double size = 0.6 + 2 * (1 - k); // l'anneau se referme : c'est l'horloge
				for (int i = 0; i < 18; i++) {
					double a = i * Math.PI / 9;
					world.sendParticles(new DustParticleOptions(GREEN, 1.1F), to.x + Math.cos(a) * size, to.y + 0.25, to.z + Math.sin(a) * size, 1, 0, 0, 0, 0);
				}
			}
			if (clock > flight - 30 && clock % 5 == 0) {
				world.playSound(null, BlockPos.containing(to), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, 1.4F, (float) (1.9 - (clock - flight + 30) * 0.035));
			}
			return;
		}
		boolean caught = false;
		for (ServerPlayer p : here) {
			Vec3 gap = p.position().subtract(to);
			if (Math.abs(gap.x) < CATCH && Math.abs(gap.z) < CATCH && Math.abs(gap.y) < 2.5) {
				caught = true;
				world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HAY_BLOCK.defaultBlockState()), p.getX(), p.getY() + 1.9, p.getZ(), 40, 0.4, 0.2, 0.4, 0.2);
			}
		}
		world.playSound(null, BlockPos.containing(to), WorldCreature.block(SoundEvents.WOOL.breakSound()), SoundSource.BLOCKS, 2, 0.7F);
		if (caught) {
			plant(world, bed, true);
			world.playSound(null, BlockPos.containing(to), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.6F, 0.7F + blooming() * 0.13F);
			world.sendParticles(ParticleTypes.HAPPY_VILLAGER, to.x, to.y + 0.8, to.z, 26, 1.3, 0.4, 1.3, 0);
		} else {
			world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MUD.defaultBlockState()), to.x, to.y + 0.3, to.z, 50, 1, 0.2, 1, 0.2);
		}
		for (ServerPlayer p : here) {
			say(p, caught ? "caught." + blooming() : "missed", caught ? ChatFormatting.AQUA : ChatFormatting.GRAY);
		}
		drop();
		bed = -1;
		clock = -PAUSE;
		if (blooming() == BEDS) {
			gun = Gun.SALVO;
			clock = -60;
		}
	}

	private static Vec3 arc(Vec3 from, Vec3 to, double k) {
		return from.lerp(to, k).add(0, 4 * TOP * k * (1 - k), 0);
	}

	private static void boom(ServerLevel world, Vec3 at, float pitch) {
		world.playSound(null, BlockPos.containing(at), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 3, pitch * 0.7F);
		world.playSound(null, BlockPos.containing(at), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 1, pitch * 0.6F);
		world.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.6, at.z, 12, 0.4, 0.3, 0.4, 0.04);
		world.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.4, at.z, 18, 0.4, 0.2, 0.4, 0.12);
	}

	// ------------------------------------------------------------------ la dernière salve

	/** Le bruit que toute la rue connaît. Tout le monde baisse la tête ; et ce sont des fleurs. */
	private static void salvo(ServerLevel world, List<ServerPlayer> here) {
		clock++;
		Vec3 from = Vec3.atCenterOf(Hautaccord.spot("mortier_bouche"));
		if (clock == 0) {
			world.playSound(null, breech(), SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 3, 0.5F);
			here.forEach(p -> say(p, "alone", ChatFormatting.WHITE));
		} else if (clock >= WHISTLE && clock < WHISTLE + 27 && (clock - WHISTLE) % 3 == 0) {
			boom(world, from, 0.5F + (clock - WHISTLE) * 0.01F);
			sack(world, from, 0.9F);
			if (clock == WHISTLE) {
				here.forEach(p -> say(p, "cover", ChatFormatting.RED));
			}
		}
		if (clock > WHISTLE && clock < WHISTLE + BURST) {
			if (clock % 4 == 0) {
				world.playSound(null, BlockPos.containing(bed(1).add(0, 12, 0)), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, 4, Math.max(0.5F, 2 - (clock - WHISTLE) * 0.02F));
			}
			for (int i = 0; i < SACKS.size(); i++) {
				double k = Math.clamp((clock - WHISTLE - i * 3) / 52.0, 0, 1);
				put(i, from, from.lerp(high(i), k).add(0, 26 * k * (1 - k), 0), clock * 0.1F, 0.9F);
			}
			return;
		}
		if (clock == WHISTLE + BURST) {
			for (int i = 0; i < SACKS.size(); i++) {
				Vec3 at = high(i);
				world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WOOL.red().defaultBlockState()), true, true, at.x, at.y, at.z, 60, 1.6, 1, 1.6, 0.3);
				world.sendParticles(ParticleTypes.CLOUD, true, true, at.x, at.y, at.z, 10, 0.8, 0.5, 0.8, 0.05);
			}
			world.playSound(null, BlockPos.containing(high(0)), WorldCreature.block(SoundEvents.WOOL.breakSound()), SoundSource.BLOCKS, 5, 0.5F);
			drop();
			return;
		}
		int t = clock - WHISTLE - BURST;
		if (t > 0 && t < PETALS && t % 2 == 0) { // des pétales rouges, sur toute la cour et jusque dans la rue
			Vec3 mid = bed(1);
			for (int i = 0; i < 3; i++) {
				world.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, (i == 0 ? Blocks.CONCRETE.orange() : Blocks.CONCRETE.red()).defaultBlockState()), true, false, mid.x, mid.y + 10, mid.z + 4, 14, 11, 3.5, 11, 0);
			}
		}
		if (t == 24) {
			here.forEach(p -> say(p, "petals", ChatFormatting.GOLD));
		} else if (t == 110) {
			world.playSound(null, Hautaccord.spot("ursule"), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.4F, 0.8F);
			here.forEach(p -> say(p, "laugh", ChatFormatting.WHITE));
		} else if (t == 170) {
			for (ServerPlayer p : here) {
				if (Quests.current(p, QuestStep.Line.CENDREVAL) == QuestStep.MORTAR) {
					Quests.event(p, QuestStep.MORTAR);
				}
			}
		} else if (t >= REST) { // la récolte : la pièce resservira
			for (int i = 0; i < BEDS; i++) {
				plant(world, i, false);
			}
			gun = Gun.READY;
			clock = 0;
		}
	}

	/** Où éclate le sac numéro i : en cercle, très haut au-dessus des carrés. */
	private static Vec3 high(int i) {
		double a = i * Math.PI * 2 / 8;
		return bed(1).add(i == 8 ? 0 : Math.cos(a) * 11, 19 + i % 3, 5 + (i == 8 ? 0 : Math.sin(a) * 11));
	}

	// ------------------------------------------------------------------ les sacs

	private static void sack(ServerLevel world, Vec3 from, float size) {
		for (int part = 0; part < (gun == Gun.SALVO ? 1 : 2); part++) {
			Display.BlockDisplay d = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, world);
			d.setBlockState((part == 0 ? Blocks.WOOL.white() : Blocks.WOOL.red()).defaultBlockState());
			d.snapTo(from.x, from.y, from.z, 0, 0);
			d.setViewRange(3);
			d.addTag(TAG);
			SACKS.add(d);
			put(SACKS.size() - 1, from, from, 0, size);
			world.addFreshEntity(d);
		}
	}

	/** Place un sac ; le second morceau du premier est sa ficelle rouge. */
	private static void put(int i, Vec3 from, Vec3 at, float turn, float size) {
		for (int part = 0; part < (gun == Gun.SALVO ? 1 : 2) && i + part < SACKS.size(); part++) {
			Vector3f box = part == 0 ? new Vector3f(size, size * 1.25F, size) : new Vector3f(size * 1.12F, size * 0.22F, size * 1.12F);
			Quaternionf spin = new Quaternionf().rotateXYZ(turn, 0.4F, turn * 0.3F);
			Vector3f shift = new Vector3f(box).mul(-0.5F).rotate(spin).add((float) (at.x - from.x), (float) (at.y - from.y), (float) (at.z - from.z));
			Display.BlockDisplay d = SACKS.get(i + part);
			d.setTransformationInterpolationDelay(0);
			d.setTransformationInterpolationDuration(2);
			d.setTransformation(new Transformation(shift, spin, box, new Quaternionf()));
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.mortar." + key).withStyle(color));
	}

	/** Où en est la pièce. Pour les essais. */
	public static Gun gun() {
		return gun;
	}

	/** Le carré visé, ou -1. Pour les essais. */
	public static int aimed() {
		return bed;
	}

	/** Les carrés en fleurs. Pour les essais. */
	public static int flowers() {
		return blooming();
	}
}
