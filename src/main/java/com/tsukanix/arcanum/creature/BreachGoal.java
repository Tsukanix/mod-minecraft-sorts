package com.tsukanix.arcanum.creature;

import java.util.EnumSet;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Camp;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.mixin.MobAccessor;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Un monstre touché par la crue n'oublie pas un joueur qui se cache : il ouvre les portes de bois, et casse au plus deux blocs dans toute sa vie
 * pour passer. Une porte de fer entière compte pour un bloc ; elle tient plus longtemps et s'entend de loin.
 */
final class BreachGoal extends Goal {
	/** Blocs qu'un monstre peut casser dans sa vie. */
	private static final int MOST = 2;
	/** Trop dur au-delà : l'obsidienne (50) et tout ce qui lui ressemble. */
	private static final float HARDEST = 30;
	private static final double REACH = 2.2;
	private static final double HUNTS = 12;
	/** La nuit de crue, il sent un joueur à travers les murs. */
	private static final double SENSES = 16;
	/** Combien de temps il se souvient d'un joueur qu'il ne voit plus. */
	private static final int REMEMBERS = 200;
	private static final int CHECK_EVERY = 40;
	/** Recherches de chemin permises par tick, pour tous les monstres ensemble. */
	private static final int SEARCHES = 3;

	private static final int BASE_TICKS = 40;
	private static final int TICKS_PER_HARDNESS = 25;
	private static final int MAX_TICKS = 260;
	private static final int DOOR_TICKS = 240;
	private static final int KNOCK_EVERY = 12;

	private static final AttachmentType<Integer> BROKEN = AttachmentRegistry.create(Arcanum.id("flood_broken"), b -> b.persistent(Codec.INT));

	private static long searchTick;
	private static int searches;

	private final Mob mob;
	private @Nullable Player prey;
	private long seenAt;
	private long next;
	private @Nullable BlockPos at;
	private BlockState state;
	private int time;
	private int need;
	private int shown;

	private BreachGoal(Mob mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	static void init() {
	}

	/** Donne ces gestes à un monstre touché, une seule fois. Ils ne se sauvent pas : on les rend à chaque retour dans le monde. */
	static void teach(Mob mob) {
		var goals = ((MobAccessor) mob).arcanum$goals();
		if (!(mob.getNavigation() instanceof GroundPathNavigation) || goals.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof BreachGoal)) {
			return;
		}
		mob.getNavigation().setCanOpenDoors(true);
		goals.addGoal(1, new OpenDoorGoal(mob, false));
		goals.addGoal(1, new BreachGoal(mob));
	}

	/** Combien de blocs ce monstre a déjà cassés. */
	static int broken(Mob mob) {
		return mob.getAttachedOrElse(BROKEN, 0);
	}

	@Override
	public boolean canUse() {
		long now = mob.level().getGameTime();
		if (mob.getTarget() instanceof Player p) {
			prey = p;
			seenAt = now;
		}
		if (now < next) {
			return false;
		}
		next = now + CHECK_EVERY + mob.getRandom().nextInt(10);
		if (prey == null && FloodNight.on(mob.level())) {
			prey = mob.level().getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), SENSES, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
			seenAt = now;
		}
		if (prey == null || now - seenAt > REMEMBERS || !hunted(prey)) {
			prey = null;
			return false;
		}
		if (mob.getTarget() == null) {
			mob.setTarget(prey);
		}
		if (broken(mob) >= MOST || !((ServerLevel) mob.level()).getGameRules().get(GameRules.MOB_GRIEFING)) {
			return false;
		}
		if (!mayAsk(now)) {
			next = now + 1 + mob.getRandom().nextInt(10); // trop de monde ce tick : il redemandera
			return false;
		}
		Path path = mob.getNavigation().createPath(prey, 1);
		if (path != null && (path.canReach() || path.getEndNode() != null && mob.distanceToSqr(Vec3.atBottomCenterOf(path.getEndNode().asBlockPos())) > REACH * REACH)) {
			return false; // il peut encore approcher à pied
		}
		at = wall();
		return at != null;
	}

	private static boolean mayAsk(long now) {
		if (searchTick != now) {
			searchTick = now;
			searches = 0;
		}
		return searches++ < SEARCHES;
	}

	private boolean hunted(Player p) {
		return p.isAlive() && p.level() == mob.level() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(p) && mob.canAttack(p) && mob.distanceToSqr(p) < (SENSES + 2) * (SENSES + 2);
	}

	/** Le premier bloc entre lui et le joueur, à hauteur des yeux puis des pieds. */
	private @Nullable BlockPos wall() {
		if (mob.distanceToSqr(prey) > HUNTS * HUNTS) {
			return null;
		}
		BlockPos high = first(mob.getEyePosition(), prey.getEyePosition());
		return high != null ? high : first(mob.position().add(0, 0.5, 0), prey.position().add(0, 0.5, 0));
	}

	private @Nullable BlockPos first(Vec3 from, Vec3 to) {
		Vec3 step = to.subtract(from).normalize().scale(0.2);
		double far = Math.min(REACH + mob.getBbWidth() / 2, from.distanceTo(to));
		Vec3 p = from;
		BlockPos last = null;
		for (double d = 0; d < far; d += 0.2, p = p.add(step)) {
			BlockPos b = BlockPos.containing(p);
			if (b.equals(last)) {
				continue;
			}
			last = b;
			BlockState s = mob.level().getBlockState(b);
			if (!s.getCollisionShape(mob.level(), b).isEmpty() && !DoorBlock.isWoodenDoor(s)) {
				if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
					b = b.below(); // une porte se casse par le bas, d'un seul coup
				}
				return may((ServerLevel) mob.level(), b) ? b : null;
			}
		}
		return null;
	}

	/** Ce qu'il ne casse jamais : les coffres et tout ce qui garde quelque chose, le trop dur, la ville, les ruines, la secte et les lieux de raid. */
	static boolean may(ServerLevel level, BlockPos b) {
		BlockState s = level.getBlockState(b);
		float hard = s.getDestroySpeed(level, b);
		return !s.isAir() && !s.hasBlockEntity() && hard >= 0 && hard <= HARDEST && !sheltered(level, b);
	}

	private static boolean sheltered(ServerLevel level, BlockPos b) {
		if (level.dimension() != Level.OVERWORLD || Hautaccord.guards(level, b)) {
			return true;
		}
		for (Ruin r : Ruin.values()) {
			if (r.holds(b)) {
				return true;
			}
		}
		for (Camp c : Camp.values()) {
			if (c.holds(b)) {
				return true;
			}
		}
		return level.structureManager().getStructureWithPieceAt(b, s -> s.unwrapKey().filter(k -> k.identifier().getNamespace().equals(Arcanum.MOD_ID)).isPresent()) != null;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return at != null && prey != null && hunted(prey) && mob.level().getBlockState(at).is(state.getBlock()) && mob.getEyePosition().distanceToSqr(Vec3.atCenterOf(at)) < 16;
	}

	@Override
	public void start() {
		state = mob.level().getBlockState(at);
		time = 0;
		shown = -1;
		need = state.getBlock() instanceof DoorBlock ? DOOR_TICKS : (int) Math.min(MAX_TICKS, BASE_TICKS + state.getDestroySpeed(mob.level(), at) * TICKS_PER_HARDNESS);
		mob.getNavigation().stop();
	}

	@Override
	public void stop() {
		if (at != null) {
			mob.level().destroyBlockProgress(mob.getId(), at, -1);
		}
		at = null;
		next = 0;
	}

	@Override
	public void tick() {
		if (at == null) {
			return; // déjà cassé : le jeu ne vérifie la fin d'un geste qu'un tick sur deux
		}
		ServerLevel level = (ServerLevel) mob.level();
		mob.getLookControl().setLookAt(Vec3.atCenterOf(at));
		seenAt = level.getGameTime();
		if (time % KNOCK_EVERY == 0) {
			mob.swingForAttack(mob.getUsedItemHand());
			if (state.getBlock() instanceof DoorBlock) {
				level.playSound(null, at, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.HOSTILE, 1.2F, 0.8F + mob.getRandom().nextFloat() * 0.2F);
			} else {
				state.getSounds(level).hitSound().ifPresent(s -> level.playSound(null, at, s.value(), SoundSource.HOSTILE, 1, 0.6F));
			}
		}
		time++;
		int stage = time * 10 / need;
		if (stage != shown) {
			shown = stage;
			level.destroyBlockProgress(mob.getId(), at, stage);
		}
		if (time >= need) {
			mob.setAttached(BROKEN, broken(mob) + 1);
			level.destroyBlockProgress(mob.getId(), at, -1);
			level.destroyBlock(at, true, mob);
			at = null;
		}
	}
}
