package com.tsukanix.arcanum.ruin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.fx.Beam;
import com.tsukanix.arcanum.fx.FxScope;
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
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Le fort des Géomètres. Deux coupes l'ont séparé en trois morceaux qui glissent encore. Entre eux, des pierres vont et viennent dans la
 * coupe : on monte dessus quand elles s'arrêtent en face, et elles emportent leur passager. Qui tombe se retrouve au dernier palier. De
 * temps en temps, le trait repasse, tout droit, à travers le fort et jusque dans le nuage.
 */
public final class SlidingCut {
	/**
	 * Une pierre qui glisse le long de z, dans le repère du dessin (tools/hautaccord/geometres.js).
	 *
	 * @param from où elle attend d'abord
	 * @param to où elle va
	 */
	record Stone(int x0, int x1, int y, int from, int to, int step) {
		int way() {
			return Integer.signum(to - from);
		}

		int trip() {
			return Math.abs(to - from) * step;
		}

		int cycle() {
			return 2 * (REST + trip());
		}

		/** Son bord nord à cet instant. */
		int at(int time) {
			int t = time % cycle();
			if (t < REST) {
				return from;
			}
			t -= REST;
			if (t < trip()) {
				return from + way() * (t / step + 1);
			}
			t -= trip();
			return t < REST ? to : to - way() * ((t - REST) / step + 1);
		}

		/** Ticks avant qu'elle ne reparte ; 0 quand elle glisse. */
		int waits(int time) {
			int t = time % (REST + trip());
			return t < REST ? REST - t : 0;
		}
	}

	private static final int REST = 60;
	/** Les bruits et la lumière avant qu'elle ne parte. */
	private static final int WARN = 24;
	static final int LENGTH = 4;
	/** La première passe seule. Les deux autres se croisent : il faut changer de pierre quand elles sont côte à côte. */
	static final Stone[] STONES = {new Stone(1, 3, 13, -9, 5, 7), new Stone(-3, -2, 27, -4, 3, 10), new Stone(-5, -4, 27, 3, -4, 10)};
	private static final int LANDINGS = 5;
	private static final double LANDING = 3.2;
	private static final double TOWER = 24;
	private static final double SEEN = 100;
	private static final float DAMAGE = 4;
	private static final int RED = 0xE0322E;
	/** Pente des coupes, et leur place au sol. */
	private static final double LEAN = 0.3;
	private static final double[] CUTS = {-1.6, -11.6};
	private static final int SKY = 74;
	private static final int BLADE_EVERY = 520;
	private static final int BLADE = 26;

	private static int clock;
	private static final int[] SHOWN = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
	private static final Map<UUID, Integer> REACHED = new HashMap<>();
	private static FxScope fx;
	private static final Beam[] LINES = new Beam[2];

	private SlidingCut() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Ruin r = Ruin.GEOMETRES;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			ServerLevel level = server.overworld();
			BlockPos zero = r.spot("glisse");
			if (level.players().stream().noneMatch(p -> far(zero, p) < SEEN)) {
				if (clock > 0) {
					forget();
				}
				return;
			}
			blade(level, zero, clock % BLADE_EVERY - 100);
			if (level.isPositionEntityTicking(zero)) {
				for (int i = 0; i < STONES.length; i++) {
					slide(level, zero, i);
				}
				for (ServerPlayer p : List.copyOf(level.players())) {
					if (!p.isSpectator() && far(zero, p) < TOWER) {
						follow(level, r, p);
					}
				}
			}
			clock++;
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> forget());
	}

	private static void forget() {
		clock = 0;
		java.util.Arrays.fill(SHOWN, Integer.MIN_VALUE); // au retour, toute la coupe est reposée
		REACHED.clear();
		if (fx != null) {
			fx.close();
			fx = null;
		}
	}

	private static double far(BlockPos zero, ServerPlayer p) {
		return Math.hypot(p.getX() - zero.getX() - 0.5, p.getZ() - zero.getZ() - 0.5);
	}

	/** Une de ces pierres passe-t-elle ici ? Repère du dessin. */
	public static boolean sweeps(BlockPos p) {
		for (Stone s : STONES) {
			if (p.getY() == s.y && p.getX() >= s.x0 && p.getX() <= s.x1 && p.getZ() >= Math.min(s.from, s.to) && p.getZ() < Math.max(s.from, s.to) + LENGTH) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ les pierres

	private static void slide(ServerLevel level, BlockPos zero, int i) {
		Stone s = STONES[i];
		int now = s.at(clock);
		int wait = s.waits(clock);
		Vec3 mid = new Vec3(zero.getX() + (s.x0 + s.x1 + 1) / 2.0, zero.getY() + s.y + 1, zero.getZ() + now + LENGTH / 2.0);
		if (wait > 0 && wait <= WARN && wait % 6 == 0) {
			level.playSound(null, BlockPos.containing(mid), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.5F, 0.5F);
			for (int z = 0; z <= LENGTH * 2; z++) {
				for (int x : new int[] {s.x0, s.x1 + 1}) {
					level.sendParticles(new DustParticleOptions(RED, 1), zero.getX() + x, mid.y + 0.06, zero.getZ() + now + z / 2.0, 1, 0, 0, 0, 0);
				}
			}
			if (wait == WARN) {
				tell(level, zero, s, now);
			}
		}
		int was = SHOWN[i];
		if (now == was) {
			return;
		}
		SHOWN[i] = now;
		if (was != Integer.MIN_VALUE) {
			carry(level, zero, s, was, now - was);
			if (Math.floorMod(now, 2) == 0) {
				level.playSound(null, BlockPos.containing(mid), SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.5F, 0.5F);
			}
		}
		int low = Math.min(s.from, s.to);
		int high = Math.max(s.from, s.to) + LENGTH;
		Hautaccord.work(() -> {
			for (int z = low; z < high; z++) {
				boolean on = z >= now && z < now + LENGTH;
				BlockState state = !on ? Blocks.AIR.defaultBlockState() : z == now || z == now + LENGTH - 1 ? Blocks.BONE_BLOCK.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState();
				for (int x = s.x0; x <= s.x1; x++) {
					BlockPos p = zero.offset(x, s.y, z);
					if (level.getBlockState(p) != state) {
						level.setBlock(p, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
					}
				}
			}
		});
	}

	private static boolean rides(ServerPlayer p, BlockPos zero, Stone s, int now) {
		double x = p.getX() - zero.getX();
		double y = p.getY() - zero.getY() - s.y - 1;
		double z = p.getZ() - zero.getZ();
		return y > -0.1 && y < 0.3 && x > s.x0 - 0.3 && x < s.x1 + 1.3 && z > now - 0.3 && z < now + LENGTH + 0.3;
	}

	/** La pierre avance d'un bloc : elle emmène ceux qui sont dessus. */
	private static void carry(ServerLevel level, BlockPos zero, Stone s, int was, int way) {
		for (ServerPlayer p : level.players()) {
			double x = p.getX() - zero.getX();
			if (!p.isSpectator() && !p.getAbilities().flying && rides(p, zero, s, was) && x > s.x0 && x < s.x1 + 1) {
				double middle = zero.getZ() + was + LENGTH / 2.0;
				p.setDeltaMovement(0, 0, way * 0.4 + Math.clamp((middle - p.getZ()) * 0.1, -0.15, 0.15)); // un bloc à peu près, et un peu vers le milieu
				p.connection.send(new ClientboundSetEntityMotionPacket(p));
			}
		}
	}

	private static void tell(ServerLevel level, BlockPos zero, Stone s, int now) {
		for (ServerPlayer p : level.players()) {
			if (rides(p, zero, s, now)) {
				say(p, "moves", ChatFormatting.GOLD);
			}
		}
	}

	// ------------------------------------------------------------------ ceux qui montent

	private static void follow(ServerLevel level, Ruin r, ServerPlayer p) {
		BlockPos top = r.spot("sommet");
		if (clock % 20 == 0 && Math.abs(p.getY() - top.getY()) < 3 && Vec3.atBottomCenterOf(top).distanceTo(p.position()) < 10) {
			if (Quests.current(p, QuestStep.Line.COLOSSIE) == QuestStep.SLICED_FORT && fx == null) {
				clock += BLADE_EVERY - Math.floorMod(clock - 60, BLADE_EVERY); // il lève la tête, et le trait repasse
			}
			Quests.reached(p, QuestStep.SLICED_FORT);
		}
		if (p.onGround()) {
			for (int i = 0; i < LANDINGS; i++) {
				if (Vec3.atBottomCenterOf(r.spot("palier_" + i)).distanceTo(p.position()) < LANDING) {
					REACHED.put(p.getUUID(), i);
				}
			}
			return;
		}
		int last = REACHED.getOrDefault(p.getUUID(), 0);
		if (last == 0 || p.isCreative() || p.fallDistance < 3.5 || p.getY() > r.spot("palier_" + last).getY() - 2) {
			return;
		}
		Vec3 back = Vec3.atBottomCenterOf(r.spot("palier_" + last));
		level.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 0.8, p.getZ(), 20, 0.3, 0.6, 0.3, 0.03);
		p.resetFallDistance();
		p.teleportTo(back.x, back.y + 0.1, back.z);
		p.setDeltaMovement(Vec3.ZERO);
		p.needsSync = true;
		if (p.getHealth() > DAMAGE + 1) { // la coupe ne tue plus personne
			p.hurtServer(level, level.damageSources().generic(), DAMAGE);
		}
		say(p, "fall", ChatFormatting.GRAY);
	}

	// ------------------------------------------------------------------ le trait

	/** Le trait repasse : deux lignes rouges parallèles, du sol au nuage, qui traversent tout le fort du sud au nord. */
	private static void blade(ServerLevel level, BlockPos zero, int t) {
		if (t < 0 || t > BLADE) {
			if (fx != null) {
				fx.close();
				fx = null;
			}
			return;
		}
		double z = zero.getZ() + 62 - 124.0 * t / BLADE;
		if (t == 0) {
			fx = new FxScope(level, null);
			level.playSound(null, zero.above(20), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.AMBIENT, 2, 1.8F);
		}
		if (fx == null) {
			return;
		}
		for (int i = 0; i < CUTS.length; i++) {
			Vec3 foot = new Vec3(zero.getX() + 0.5 + CUTS[i], zero.getY() + 1, z);
			Vec3 sky = foot.add(SKY * LEAN, SKY, 0);
			if (t == 0) {
				LINES[i] = fx.beam(Blocks.CONCRETE.red().defaultBlockState(), foot, sky, 0.6F, RED);
			} else if (LINES[i] != null) {
				LINES[i].set(foot, sky);
				if (t == BLADE - 5) {
					LINES[i].fadeOut(5);
				}
			}
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.cut." + key).withStyle(color));
	}

	/** Où est cette pierre, et dans combien de ticks elle repart. Pour les essais. */
	public static int[] stone(int i) {
		return new int[] {SHOWN[i], STONES[i].waits(clock)};
	}

	/** Le trait est-il en train de passer ? Pour les essais. */
	public static boolean cutting() {
		return fx != null;
	}

	/** Le coffre et le dernier carnet. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.GEOMETRES;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (pos.equals(r.spot("coffre"))) {
			if (main) {
				Ruins.open(p, r, Spells.RIFT, new ItemStack(WorldOre.GIANT_BONE.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (main) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.geometres"), Component.translatable("book.arcanum.geometres.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
