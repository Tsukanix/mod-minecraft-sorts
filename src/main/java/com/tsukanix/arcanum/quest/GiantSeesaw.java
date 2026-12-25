package com.tsukanix.arcanum.quest;

import com.mojang.math.Transformation;

import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.creature.WorldCreature;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Adventure;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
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
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * La cour de la Bascule, à Colossie. Un Os de géant remet la règle sur son axe. On saute sur un bout, la bille de l'autre bout s'envole ; en
 * retombant, elle renvoie le sauteur plus haut. Qui saute juste quand elle retombe gagne un cran. Au quatrième, la bille sonne la cloche des
 * géants, et quelqu'un frappe derrière leur porte. On ne se blesse jamais ici.
 */
public final class GiantSeesaw {
	/** Crans avant la cloche : des lampes le long de la potence. */
	public static final int LEVELS = 4;
	/** De chaque côté de l'axe, et la demi-largeur de la règle. */
	public static final int HALF = 7;
	private static final int WIDE = 1;
	/** Jusqu'où la bille monte au-dessus du bout levé, et jusqu'où elle renvoie le sauteur, à chaque cran. */
	private static final double[] RISE = {0, 3, 6.5, 10, 13.2};
	private static final double[] KICK = {0, 0.74, 0.98, 1.2, 1.42};
	private static final double PULL = 0.036;
	/** Le bout levé et le bout posé, au-dessus du pied de l'axe. */
	private static final double HIGH = 3.5;
	private static final double LOW = 0.5;
	/** Une chute plus courte ne fait pas bouger la règle. */
	private static final double DROP = 1.7;
	/** Un saut compte s'il part dans les derniers ticks avant que la bille ne retombe. */
	public static final int TIMING = 9;
	private static final double YARD = 22;
	private static final double SEEN = 48;
	private static final int LEFT_ALONE = 600;
	/** Le silence après la cloche, puis les trois coups. */
	private static final int SILENCE = 80;
	private static final int KNOCK = 26;
	private static final String TAG = "arcanum_bille";

	/** Position de la règle. */
	public enum Board {
		/** Posée par terre : il manque l'axe. */
		FLAT,
		/** Le bout des sauteurs est levé, la bille est en bas. */
		READY,
		/** Le bout des sauteurs est en bas, la bille est en l'air. */
		DOWN
	}

	private static Board board;
	private static int level;
	/** Ticks depuis l'envol de la bille, et durée de ce vol ; 0 : elle est posée. */
	private static int flight;
	private static int air;
	private static boolean rung;
	/** Dernier renvoi : un saut sans élan repart du premier cran. */
	private static int kicked = -99;
	private static int knocks = -1;
	private static int alone;
	/** Le plus haut point du saut en cours, pour chacun. */
	private static final Map<UUID, Double> PEAK = new HashMap<>();
	private static final Map<UUID, Integer> JUMPED = new HashMap<>();
	private static final Set<UUID> HELD = new HashSet<>();
	private static final List<Display.BlockDisplay> MARBLE = new ArrayList<>();
	private static final List<Entity> STRAYS = new ArrayList<>();

	private GiantSeesaw() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer p) || !Hautaccord.guards(level, hit.getBlockPos())) {
				return InteractionResult.PASS;
			}
			return touch(p, (ServerLevel) level, hand, hit.getBlockPos());
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> { // une bille enregistrée par un arrêt brutal
			if (entity instanceof Display && entity.entityTags().contains(TAG) && !MARBLE.contains(entity)) {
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
			if (board != null && Hautaccord.exists()) {
				rest(server.overworld()); // la règle est reposée avant la sauvegarde
			}
			forget();
		});
	}

	private static void forget() {
		MARBLE.forEach(Entity::discard);
		MARBLE.clear();
		board = null;
		level = flight = air = alone = 0;
		rung = false;
		knocks = -1;
		kicked = -99;
		PEAK.clear();
		JUMPED.clear();
		HELD.clear();
	}

	/** Comme au premier jour : la règle par terre, les lampes éteintes. */
	private static void rest(ServerLevel world) {
		lay(world, Board.FLAT);
		lamps(world, 0);
		level = flight = 0;
		rung = false;
	}

	private static BlockPos pivot() {
		return Hautaccord.spot("bascule");
	}

	/** Hauteur du dessus de la règle à cet endroit, en demi-blocs au-dessus du sol. */
	public static int height(Board board, int u) {
		return switch (board) {
			case FLAT -> 1;
			case READY -> (int) Math.round(4 - 3.0 * u / HALF);
			case DOWN -> (int) Math.round(4 + 3.0 * u / HALF);
		};
	}

	private static BlockState plank(int u, int half) {
		return (Math.abs(u) > HALF - 3 ? Blocks.POLISHED_ANDESITE_SLAB : Blocks.SPRUCE_SLAB).defaultBlockState().setValue(SlabBlock.TYPE, half % 2 == 1 ? SlabType.BOTTOM : SlabType.TOP);
	}

	/** Pose la règle : quatre hauteurs de dalles au plus, rien d'autre ne passe par ici. */
	private static void lay(ServerLevel world, Board next) {
		board = next;
		BlockPos at = pivot();
		if (!world.isLoaded(at)) {
			return;
		}
		Hautaccord.work(() -> {
			for (int u = -HALF; u <= HALF; u++) {
				int half = height(next, u);
				for (int v = -WIDE; v <= WIDE; v++) {
					for (int y = 0; y < 4; y++) {
						BlockState wanted = y == (half - 1) / 2 ? plank(u, half) : u == 0 && y == 0 ? Blocks.BONE_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
						BlockPos p = at.offset(u, y, v);
						if (world.getBlockState(p) != wanted) {
							world.setBlock(p, wanted, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
						}
					}
				}
			}
		});
	}

	private static void lamps(ServerLevel world, int lit) {
		Hautaccord.work(() -> {
			for (int i = 0; i < LEVELS; i++) {
				BlockPos p = Hautaccord.spot("bascule_lampe_" + i);
				BlockState s = world.getBlockState(p);
				if (s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT) != i < lit) {
					world.setBlock(p, s.setValue(BlockStateProperties.LIT, i < lit), Block.UPDATE_ALL);
				}
			}
		});
	}

	private static InteractionResult touch(ServerPlayer p, ServerLevel world, InteractionHand hand, BlockPos pos) {
		BlockPos d = pos.subtract(pivot());
		if (Math.abs(d.getX()) > HALF || Math.abs(d.getZ()) > WIDE + 1 || d.getY() < 0 || d.getY() > 3) {
			return InteractionResult.PASS;
		}
		QuestStep now = Quests.current(p, QuestStep.Line.COLOSSIE);
		if (hand != InteractionHand.MAIN_HAND || board != Board.FLAT || now == QuestStep.FERREOL) {
			return InteractionResult.SUCCESS_SERVER;
		}
		if (!p.getMainHandItem().is(WorldOre.GIANT_BONE.gem())) {
			say(p, "needs", ChatFormatting.GOLD);
			return InteractionResult.SUCCESS_SERVER;
		}
		p.getMainHandItem().consume(1, p);
		Vec3 at = Vec3.atBottomCenterOf(pivot());
		for (ServerPlayer near : world.players()) { // personne ne reste pris dans la règle qui se lève
			Vec3 gap = near.position().subtract(at);
			if (Math.abs(gap.x) < HALF + 1 && Math.abs(gap.z) < 2 && gap.y < 3) {
				near.teleportTo(near.getX(), at.y + 4, near.getZ());
			}
		}
		lay(world, Board.READY);
		world.playSound(null, pivot(), WorldCreature.block(SoundEvents.BONE_BLOCK.placeSound()), SoundSource.BLOCKS, 2, 0.5F);
		world.playSound(null, pivot(), SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 2, 0.5F);
		say(p, "set", ChatFormatting.AQUA);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static void tick(ServerLevel world) {
		Vec3 mid = Vec3.atBottomCenterOf(pivot());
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
			if (board != null && alone > LEFT_ALONE) {
				rest(world);
				forget();
			}
			return;
		}
		if (!world.isLoaded(pivot()) || !world.isPositionEntityTicking(pivot())) {
			return;
		}
		if (board == null) {
			rest(world); // un arrêt brutal a pu laisser la règle levée
		}
		if (MARBLE.isEmpty() || MARBLE.getFirst().isRemoved()) {
			marble(world, mid);
		}
		boolean struck = false;
		for (ServerPlayer p : here) {
			struck |= follow(p, mid);
		}
		if (struck && board == Board.READY) {
			launch(world, mid);
		} else if (flight > 0) {
			fly(world, mid, here);
		}
		if (knocks >= 0) {
			knock(world, here);
		}
	}

	private static boolean onEnd(ServerPlayer p, Vec3 mid) {
		Vec3 gap = p.position().subtract(mid);
		return gap.x > -HALF - 1.2 && gap.x < -HALF + 3.2 && Math.abs(gap.z) < 2.1;
	}

	/** Suit les sauts de ce joueur ; vrai s'il vient de tomber de haut sur le bout levé. */
	private static boolean follow(ServerPlayer p, Vec3 mid) {
		UUID id = p.getUUID();
		boolean jump = p.getLastClientInput().jump();
		if (jump && !HELD.contains(id)) {
			JUMPED.put(id, p.level().getServer().getTickCount());
		}
		if (jump) {
			HELD.add(id);
		} else {
			HELD.remove(id);
		}
		if (!p.onGround()) {
			PEAK.merge(id, p.getY(), Math::max);
			p.resetFallDistance(); // le foin rattrape toujours
			return false;
		}
		Double peak = PEAK.remove(id);
		return peak != null && peak - p.getY() > DROP && onEnd(p, mid) && p.getY() - mid.y > HIGH - 1.1;
	}

	/** La règle bascule sous le sauteur, la bille s'envole. */
	private static void launch(ServerLevel world, Vec3 mid) {
		level = world.getServer().getTickCount() - kicked > 80 ? 1 : Math.max(1, level);
		lay(world, Board.DOWN);
		flight = 1;
		air = (int) Math.round(2 * Math.sqrt(2 * RISE[level] / PULL));
		thump(world, mid.add(-HALF + 1, LOW, 0), 0.7F);
		world.playSound(null, pivot().offset(HALF - 1, 3, 0), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 1.5F, 0.5F + level * 0.12F);
	}

	private static void fly(ServerLevel world, Vec3 mid, List<ServerPlayer> here) {
		flight++;
		double t = flight - air / 2.0;
		double y = HIGH + RISE[level] - PULL * t * t / 2;
		if (flight < air) {
			put(mid, y, flight * 0.16F * level);
			if (flight == air / 2) {
				apex(world, mid, here, y);
			} else if (flight == air - TIMING) {
				world.playSound(null, pivot().offset(-HALF + 1, 1, 0), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 2, 0.8F); // « maintenant »
			}
			return;
		}
		flight = 0;
		lay(world, Board.READY);
		put(mid, LOW, 0);
		thump(world, mid.add(HALF - 1, LOW, 0), 0.5F);
		List<ServerPlayer> riders = new ArrayList<>();
		boolean timed = false;
		int now = world.getServer().getTickCount();
		for (ServerPlayer p : here) {
			if (onEnd(p, mid) && p.getY() - mid.y < 2.4) {
				riders.add(p);
				timed |= now - JUMPED.getOrDefault(p.getUUID(), -99) <= TIMING;
			}
		}
		if (rung || riders.isEmpty()) {
			rung = false;
			level = 0;
			lamps(world, 0);
		} else if (timed) {
			level = Math.min(LEVELS, level + 1);
		}
		for (ServerPlayer p : riders) {
			p.teleportTo(p.getX(), mid.y + HIGH + 0.05, p.getZ());
			p.setDeltaMovement(p.getDeltaMovement().x * 0.4, KICK[Math.max(1, level)], p.getDeltaMovement().z * 0.4);
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
			PEAK.put(p.getUUID(), p.getY());
			if (level > 0) {
				say(p, timed ? "up." + level : "late", timed ? ChatFormatting.AQUA : ChatFormatting.GRAY);
			}
		}
		if (!riders.isEmpty()) {
			kicked = now;
			world.playSound(null, pivot().offset(-HALF + 1, 3, 0), WorldCreature.block(SoundEvents.SLIME_BLOCK.placeSound()), SoundSource.PLAYERS, 1.2F, 0.7F + level * 0.15F);
			world.sendParticles(ParticleTypes.CLOUD, mid.x - HALF + 1, mid.y + HIGH, mid.z, 14, 1, 0.1, 1, 0.05);
		}
	}

	/** Au plus haut : une lampe de plus, ou la cloche. */
	private static void apex(ServerLevel world, Vec3 mid, List<ServerPlayer> here, double y) {
		lamps(world, level);
		if (level < LEVELS) {
			world.playSound(null, Hautaccord.spot("bascule_lampe_" + (level - 1)), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 2, 0.6F + level * 0.15F);
			if (level == 1) {
				here.forEach(p -> say(p, "first", ChatFormatting.AQUA));
			}
			return;
		}
		rung = true;
		BlockPos bell = pivot().offset(HALF - 1, 19, 0);
		for (float pitch : new float[] {0.5F, 0.51F, 0.75F}) {
			world.playSound(null, bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 6, pitch);
		}
		world.playSound(null, bell, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 4, 0.6F);
		world.sendParticles(ParticleTypes.WAX_ON, bell.getX() + 0.5, bell.getY() + 2, bell.getZ() + 0.5, 90, 2.2, 1.6, 2.2, 4);
		if (knocks < 0) {
			knocks = 0;
		}
		here.forEach(p -> say(p, "bell", ChatFormatting.GOLD));
	}

	/** Un long silence. Puis trois coups, de l'autre côté de la porte des géants. */
	private static void knock(ServerLevel world, List<ServerPlayer> here) {
		int t = knocks++ - SILENCE;
		if (t < 0 || t % KNOCK != 0) {
			return;
		}
		int n = t / KNOCK;
		if (n < 3) {
			BlockPos gate = Hautaccord.spot("porte_geants");
			world.playSound(null, gate, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.AMBIENT, 9, 0.5F);
			world.playSound(null, gate, SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 9, 0.5F);
			for (ServerPlayer p : here) { // la poussière tombe, chez chacun
				for (int i = 0; i < 14; i++) {
					double a = world.getRandom().nextDouble() * Math.PI * 2;
					double far = 2 + world.getRandom().nextDouble() * 7;
					world.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.ANDESITE.defaultBlockState()), p.getX() + Math.cos(a) * far, p.getY() + 4 + world.getRandom().nextDouble() * 3, p.getZ() + Math.sin(a) * far, 1, 0, 0, 0, 0);
				}
				say(p, "knock." + (n + 1), ChatFormatting.WHITE);
			}
			return;
		}
		if (n < 4) {
			return; // le temps d'y croire
		}
		knocks = -1;
		for (ServerPlayer p : here) {
			if (Quests.current(p, QuestStep.Line.COLOSSIE) == QuestStep.SEESAW) {
				Quests.event(p, QuestStep.SEESAW);
			}
		}
	}

	private static void thump(ServerLevel world, Vec3 at, float pitch) {
		world.playSound(null, BlockPos.containing(at), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.7F, pitch);
		world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HAY_BLOCK.defaultBlockState()), at.x, at.y, at.z, 24, 1.2, 0.1, 1.2, 0.1);
	}

	// ------------------------------------------------------------------ la bille

	/** Trois pavés de verre croisés et un cœur de couleur : une bille d'enfant, deux fois grosse comme nous. */
	private static final float[][] GLASS = {{2.1F, 1.3F, 1.3F}, {1.3F, 2.1F, 1.3F}, {1.3F, 1.3F, 2.1F}, {1.7F, 1.7F, 1.7F}, {0.35F, 1.5F, 0.9F}, {0.9F, 0.35F, 1.5F}};

	private static void marble(ServerLevel world, Vec3 mid) {
		MARBLE.forEach(Entity::discard);
		MARBLE.clear();
		for (int i = 0; i < GLASS.length; i++) {
			Display.BlockDisplay d = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, world);
			d.setBlockState((i < 4 ? Blocks.STAINED_GLASS.lightBlue() : i == 4 ? Blocks.CONCRETE.orange() : Blocks.CONCRETE.yellow()).defaultBlockState());
			d.snapTo(mid.x + HALF - 1, mid.y, mid.z, 0, 0);
			d.setViewRange(2);
			d.addTag(TAG);
			MARBLE.add(d);
		}
		put(mid, LOW, 0);
		MARBLE.forEach(world::addFreshEntity);
	}

	private static void put(Vec3 mid, double y, float turn) {
		Quaternionf spin = new Quaternionf().rotateXYZ(0.3F + turn, 0.5F, turn * 0.6F);
		for (int i = 0; i < MARBLE.size(); i++) {
			Vector3f size = new Vector3f(GLASS[i][0], GLASS[i][1], GLASS[i][2]);
			Vector3f shift = new Vector3f(size).mul(-0.5F).rotate(spin).add(0, (float) y + 1.05F, 0);
			Display.BlockDisplay d = MARBLE.get(i);
			d.setTransformationInterpolationDelay(0);
			d.setTransformationInterpolationDuration(2);
			d.setTransformation(new Transformation(shift, new Quaternionf(spin), size, new Quaternionf()));
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.seesaw." + key).withStyle(color));
	}

	/** Le cran atteint. Pour les essais. */
	public static int level() {
		return level;
	}

	/** Ticks avant que la bille ne retombe, ou -1. Pour les essais. */
	public static int falling() {
		return flight == 0 ? -1 : air - flight;
	}

	/** Où en est la règle. Pour les essais. */
	public static Board board() {
		return board;
	}
}
