package com.tsukanix.arcanum.ruin;

import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.SpectralBlade;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spells;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Le cercle des Lames jurées. Une lame se lève et se tourne vers chaque passant ; elle ne part que s'il tient quelque chose dans la main.
 * Les mains vides, on traverse sans une égratignure. Ouvrir la main pendant que la lame vise suffit à l'arrêter.
 */
public final class SwornBlades {
	/** Rayon du cercle de lames (tools/hautaccord/lames.js). */
	static final double CIRCLE = 43;
	private static final int PAUSE = 60;
	/** La lame vise pendant ce temps, puis part. */
	static final int AIM = 30;
	private static final double SPEED = 2.4;
	private static final double WIDTH = 2.2;
	private static final float DAMAGE = 6;
	private static final int COLOR = 0xFFD27A;

	private static final class Blade {
		final ServerLevel level;
		final ServerPlayer target;
		final Vec3 from;
		final Vec3 way;
		final double reach;
		final FxScope fx;
		final SpectralBlade blade;
		int age;
		boolean gone;

		Blade(ServerLevel level, ServerPlayer target, Vec3 from) {
			this.level = level;
			this.target = target;
			this.from = from;
			Vec3 to = target.getBoundingBox().getCenter().subtract(from);
			way = to.normalize();
			reach = to.length() + 6;
			fx = new FxScope(level, null);
			blade = fx.blade(from, new Vec3(0, 1, 0), 4, COLOR).face(way);
		}

		boolean tick() {
			age++;
			if (age < AIM) {
				Vec3 look = armed(target) ? way : target.getBoundingBox().getCenter().subtract(from).normalize(); // sans arme, elle le suit des yeux
				double lean = armed(target) ? Math.clamp((age - AIM * 0.6) / (AIM * 0.4), 0, 1) : 0; // à plat pour qu’on la voie, puis elle pointe vers lui
				blade.face(look).aim(from, new Vec3(0, 1 - lean, 0).add(look.scale(lean)));
				return false;
			}
			if (age == AIM && !armed(target) || target.isRemoved()) {
				fx.close();
				return true;
			}
			double before = (age - AIM) * SPEED;
			Vec3 at = from.add(way.scale(before));
			Vec3 next = from.add(way.scale(before + SPEED));
			blade.aim(next, way);
			if (age == AIM) {
				level.playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 1.4F, 0.7F);
			}
			if (!gone) {
				for (ServerPlayer p : List.copyOf(level.players())) {
					AABB box = p.getBoundingBox().inflate(WIDTH / 2 - 0.3, 0.4, WIDTH / 2 - 0.3);
					if (armed(p) && !p.isCreative() && !p.isSpectator() && (box.contains(at) || box.clip(at, next).isPresent())) {
						p.hurtServer(level, level.damageSources().generic(), DAMAGE);
						level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1, 0.8F);
						gone = true;
					}
				}
			}
			if (before + SPEED >= reach) {
				fx.close();
				return true;
			}
			return false;
		}
	}

	private static final List<Blade> BLADES = new ArrayList<>();

	private SwornBlades() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			BLADES.removeIf(Blade::tick);
			Ruin r = Ruin.LAMES;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			BlockPos top = r.spot("sommet");
			for (ServerPlayer p : server.overworld().players()) {
				double x = p.getX() - r.x() - 0.5;
				double z = p.getZ() - r.z() - 0.5;
				boolean inside = x * x + z * z < CIRCLE * CIRCLE && r.holds(p.blockPosition()) && p.getY() < top.getY() - 4;
				if (inside && !p.isCreative() && !p.isSpectator() && (server.getTickCount() + p.getId() * 13) % PAUSE == 0 && open(p)) {
					double a = Math.atan2(z, x) + (p.getRandom().nextDouble() - 0.5) * 0.6; // du côté le plus proche, jamais tout à fait le même
					rise(p.level(), p, new Vec3(r.x() + 0.5 + Math.cos(a) * (CIRCLE - 4), p.getY() + 5, r.z() + 0.5 + Math.sin(a) * (CIRCLE - 4)));
				}
				if (server.getTickCount() % 20 == 0 && Math.abs(p.getY() - top.getY()) < 3 && p.blockPosition().distSqr(top) < 14 * 14) {
					Quests.reached(p, QuestStep.OATH);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BLADES.clear());
	}

	/** Tient-il quelque chose ? Une fleur compte : les lames n'ont jamais su faire la différence. */
	static boolean armed(ServerPlayer p) {
		return !p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty();
	}

	/** Dans la tour, les murs le protègent. */
	private static boolean open(ServerPlayer p) {
		return p.level().canSeeSky(p.blockPosition().above());
	}

	/** Une lame se lève à cet endroit et vise ce joueur. */
	static void rise(ServerLevel level, ServerPlayer p, Vec3 from) {
		Blade b = new Blade(level, p, from);
		BLADES.add(b);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_RETURN, SoundSource.HOSTILE, 1.6F, armed(p) ? 0.6F : 1.3F);
		if (armed(p)) {
			Vec3 flat = new Vec3(b.way.x, 0, b.way.z).normalize();
			Vec3 start = p.position().subtract(flat.scale(9));
			Danger.lane(level, start, 14, WIDTH, (float) Math.toDegrees(Math.atan2(-flat.x, flat.z)), AIM, null);
		}
	}

	/** Lames levées, pour les tests. */
	static int risen() {
		return BLADES.size();
	}

	/** Le coffre et le serment. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.LAMES;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		if (pos.equals(r.spot("coffre"))) {
			if (hand == InteractionHand.MAIN_HAND) {
				Ruins.open(p, r, Spells.BLADE_DOME, new ItemStack(WorldOre.FEAST_AMBER.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (hand == InteractionHand.MAIN_HAND) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.lames"), Component.translatable("book.arcanum.lames.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
