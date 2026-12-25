package com.tsukanix.arcanum.ruin;

import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.creature.WorldCreature;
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
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Le puits des Puisatiers respire. Il souffle : on avance sur la racine. Le sol tremble, puis il aspire : on se tient contre une racine
 * pendante, ou l'on glisse vers le trou. Qui tombe est recraché à la dernière racine qu'il a tenue. Une graine qu'on y lâche remonte, germée.
 */
public final class BreathingWell {
	/** Il souffle, il se tait et l'on voit venir, il aspire. */
	static final int OUT = 90;
	static final int WARN = 30;
	static final int IN = 50;
	static final int CYCLE = OUT + WARN + IN;
	/** Rayon du trou (tools/hautaccord/puisatiers.js). */
	private static final double HOLE = 22;
	/** On est tenu à cette distance d'une racine pendante. */
	private static final double HOLD = 2.4;
	private static final double PULL = 0.075;
	private static final float DAMAGE = 5;
	private static final double SEEN = 60;

	private static int clock;
	/** La dernière racine tenue par chacun. */
	private static final Map<UUID, Integer> HELD = new HashMap<>();
	private static int roots = -1;

	private BreathingWell() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Ruin r = Ruin.PUISATIERS;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			ServerLevel level = server.overworld();
			BlockPos mouth = r.spot("gueule");
			if (level.players().stream().noneMatch(p -> Math.hypot(p.getX() - mouth.getX(), p.getZ() - mouth.getZ()) < SEEN)) {
				clock = 0;
				HELD.clear();
				return;
			}
			breathe(level, r, mouth, clock++ % CYCLE);
			if (server.getTickCount() % 20 == 0) {
				BlockPos top = r.spot("sommet");
				for (ServerPlayer p : List.copyOf(level.players())) {
					if (Math.abs(p.getY() - top.getY()) < 3 && Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < 12) {
						Quests.reached(p, QuestStep.WELL);
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			clock = 0;
			HELD.clear();
			roots = -1;
		});
	}

	private static int roots(Ruin r) {
		if (roots < 0) {
			roots = r.count("racine_");
		}
		return roots;
	}

	/** Cet instant est-il une aspiration ? */
	static boolean draws(int t) {
		return t >= OUT + WARN;
	}

	private static void breathe(ServerLevel level, Ruin r, BlockPos mouth, int t) {
		Vec3 mid = Vec3.atBottomCenterOf(mouth);
		int bottom = r.spot("fond").getY();
		if (t == 0) {
			level.playSound(null, mouth, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 3, 0.5F);
		} else if (t == OUT || t == OUT + 15) {
			level.playSound(null, mouth, WorldCreature.block(SoundEvents.ROOTED_DIRT.breakSound()), SoundSource.HOSTILE, 3, 0.5F);
		} else if (t == OUT + WARN) {
			level.playSound(null, mouth, SoundEvents.WARDEN_SNIFF, SoundSource.HOSTILE, 3, 0.5F);
		}
		if (t % 3 == 0) {
			dust(level, mid, bottom, t);
		}
		for (ServerPlayer p : List.copyOf(level.players())) {
			double dx = mid.x - p.getX();
			double dz = mid.z - p.getZ();
			double far = Math.sqrt(dx * dx + dz * dz);
			if (p.isCreative() || p.isSpectator() || far > HOLE + 1.5 || p.getY() > mouth.getY() + 3 || p.getY() < bottom - 2) {
				continue;
			}
			int near = near(r, p);
			if (near >= 0) {
				HELD.put(p.getUUID(), near);
			}
			if (p.getY() < bottom + 2) {
				spit(level, r, p);
			} else if (t == OUT) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.well.warn").withStyle(ChatFormatting.GOLD));
			} else if (draws(t) && near < 0 && far > 1) {
				Vec3 walk = p.getKnownMovement(); // ses pas comptent encore : on peut lutter, pas gagner
				p.setDeltaMovement(walk.x * 0.55 + dx / far * PULL, Math.min(walk.y, 0.1), walk.z * 0.55 + dz / far * PULL);
				p.connection.send(new ClientboundSetEntityMotionPacket(p));
			}
		}
		for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(mouth).inflate(HOLE, 0, HOLE).setMinY(bottom - 1).setMaxY(mouth.getY() - 5), e -> e.getItem().is(ItemTags.VILLAGER_PLANTABLE_SEEDS))) {
			sprout(level, e, mid);
		}
	}

	/** L'indice de la racine pendante que ce joueur touche, ou -1. */
	private static int near(Ruin r, ServerPlayer p) {
		for (int i = 0; i < roots(r); i++) {
			if (Vec3.atBottomCenterOf(r.spot("racine_" + i)).distanceTo(p.position()) < HOLD) {
				return i;
			}
		}
		return -1;
	}

	/** Le trou n'en veut pas : il le rend, un peu abîmé, à la dernière racine tenue. */
	private static void spit(ServerLevel level, Ruin r, ServerPlayer p) {
		Integer held = HELD.get(p.getUUID());
		Vec3 back = Vec3.atBottomCenterOf(held == null ? r.spot("seuil") : r.spot("racine_" + held));
		p.fallDistance = 0;
		p.teleportTo(back.x, back.y + 0.2, back.z);
		p.setDeltaMovement(Vec3.ZERO);
		p.needsSync = true;
		if (p.getHealth() > DAMAGE + 1) { // il recrache, il ne tue pas
			p.hurtServer(level, level.damageSources().generic(), DAMAGE);
		}
		p.sendOverlayMessage(Component.translatable("message.arcanum.well.spit").withStyle(ChatFormatting.GRAY));
		level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.HOSTILE, 1.4F, 0.5F);
		level.sendParticles(ParticleTypes.POOF, back.x, back.y + 1, back.z, 25, 0.4, 0.6, 0.4, 0.05);
	}

	/** Une graine tombée dans le noir remonte vers le bord. Elle a germé. */
	private static void sprout(ServerLevel level, ItemEntity e, Vec3 mid) {
		int n = e.getItem().getCount();
		e.setItem(new ItemStack(Items.FLOWERING_AZALEA, Math.min(n, 1)));
		ServerPlayer near = level.getServer().getPlayerList().getPlayers().stream().filter(p -> p.level() == level).min((a, b) -> Double.compare(a.distanceToSqr(e), b.distanceToSqr(e))).orElse(null);
		Vec3 to = near == null ? mid.add(HOLE, 0, 0) : near.position();
		e.setDeltaMovement((to.x - e.getX()) * 0.022, 1.05, (to.z - e.getZ()) * 0.022);
		e.needsSync = true;
		level.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2, 0.8F);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + 0.5, e.getZ(), 20, 0.4, 0.8, 0.4, 0);
	}

	/** La poussière dit ce que fait le puits : elle monte quand il souffle, elle tremble, puis elle file vers le noir. */
	private static void dust(ServerLevel level, Vec3 mid, int bottom, int t) {
		boolean in = draws(t);
		boolean warn = !in && t >= OUT;
		for (int i = 0; i < 9; i++) {
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			double d = (in ? 0.8 + level.getRandom().nextDouble() * 0.2 : level.getRandom().nextDouble() * 0.85) * (HOLE - 2);
			double y = in ? mid.y - level.getRandom().nextDouble() * (mid.y - bottom - 3) : bottom + 2 + level.getRandom().nextDouble() * 6;
			double x = mid.x + Math.cos(a) * d;
			double z = mid.z + Math.sin(a) * d;
			if (warn) {
				level.sendParticles(ParticleTypes.WHITE_ASH, mid.x + Math.cos(a) * (HOLE - 3), mid.y - i * 1.6, mid.z + Math.sin(a) * (HOLE - 3), 3, 0.4, 0.4, 0.4, 0.02);
			} else if (in) {
				level.sendParticles(ParticleTypes.CLOUD, x, y, z, 0, -Math.cos(a), -0.35, -Math.sin(a), 0.55);
			} else {
				level.sendParticles(ParticleTypes.CLOUD, x, y, z, 0, 0, 1, 0, 0.3);
			}
		}
	}

	/** Le coffre et le carnet de fouille. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.PUISATIERS;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (pos.equals(r.spot("coffre"))) {
			if (main) {
				Ruins.open(p, r, Spells.VOID_MAW, new ItemStack(WorldOre.SAPSTONE.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (main) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.puisatiers"), Component.translatable("book.arcanum.puisatiers.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
