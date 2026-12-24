package com.tsukanix.arcanum.ruin;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spells;

import org.joml.Matrix4f;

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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Le nid des Fauconniers. Les faucons de cuivre rentrent toujours chez eux, et ne savent pas se poser : une ombre ronde au sol, un
 * sifflement, puis l'oiseau s'écrase. Sous un toit de cuivre, il ne peut rien. Ils ne cassent plus aucun bloc : tout l'est déjà.
 */
public final class FalconNest {
	/** Entre deux faucons sur le même joueur : assez pour courir d'un abri au suivant. */
	private static final int PAUSE = 70;
	/** L'ombre prévient pendant ce temps. */
	private static final int FALL = 36;
	private static final double RADIUS = 3.2;
	private static final float DAMAGE = 9;
	/** Hauteur d'où il arrive, et recul vers l'ouest : il vole toujours vers la fenêtre. */
	private static final double HEIGHT = 34;
	private static final double BACK = 22;

	private static final class Dive {
		final ServerLevel level;
		final Vec3 at;
		final FxScope fx;
		final FxModel bird;
		int age;

		Dive(ServerLevel level, Vec3 at) {
			this.level = level;
			this.at = at;
			fx = new FxScope(level, null);
			bird = fx.model("falcon_folded", from(0), pose(), 0xFFFFFF, 6);
			if (bird != null) {
				bird.everyTick().interpolation(1);
			}
		}

		private Vec3 from(double t) {
			double far = 1 - t * t; // il accélère
			return at.add(-BACK * far, HEIGHT * far + 0.4, 0);
		}

		private static Matrix4f pose() {
			return new Matrix4f().rotateY((float) (Math.PI / 2)).rotateX((float) Math.atan2(HEIGHT, BACK)).scale(1.3F);
		}

		boolean tick() {
			if (++age < FALL) {
				if (bird != null) {
					bird.moveTo(from((double) age / FALL));
				}
				return false;
			}
			fx.close();
			level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2F, 1.2F);
			level.sendParticles(SoftParticles.EXPLOSION, at.x, at.y + 0.6, at.z, 3, 0.8, 0.3, 0.8, 0);
			level.sendParticles(SoftParticles.LARGE_SMOKE, at.x, at.y + 0.4, at.z, 24, 1.4, 0.3, 1.4, 0.06);
			level.sendParticles(SoftParticles.FLAME, at.x, at.y + 0.3, at.z, 18, 1.2, 0.2, 1.2, 0.05);
			for (ServerPlayer p : List.copyOf(level.players())) {
				if (p.distanceToSqr(at) < RADIUS * RADIUS && exposed(p)) {
					p.hurtServer(level, level.damageSources().explosion(null, null), DAMAGE);
				}
			}
			return true;
		}
	}

	private static final List<Dive> DIVES = new ArrayList<>();

	private FalconNest() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			DIVES.removeIf(Dive::tick);
			if (!Ruin.FAUCONNIERS.exists() || !Adventure.on(server)) {
				return;
			}
			for (ServerPlayer p : server.overworld().players()) {
				if ((server.getTickCount() + p.getId() * 13) % PAUSE == 0 && !p.isCreative() && !p.isSpectator() && Ruin.FAUCONNIERS.holds(p.blockPosition()) && exposed(p)) {
					dive(p.level(), p.position());
				}
			}
			if (server.getTickCount() % 20 == 0) {
				BlockPos top = Ruin.FAUCONNIERS.spot("sommet");
				for (ServerPlayer p : server.overworld().players()) {
					if (Math.abs(p.getY() - top.getY()) < 3 && p.blockPosition().distSqr(top) < 14 * 14) {
						Quests.reached(p, QuestStep.NEST);
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> DIVES.clear());
	}

	/** Rien au-dessus de sa tête. En haut de la tour, plus aucun faucon ne tombe : le dernier est déjà passé. */
	private static boolean exposed(ServerPlayer p) {
		BlockPos at = p.blockPosition();
		return p.level().getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) <= at.getY() + 1 && at.getY() < Ruin.FAUCONNIERS.spot("sommet").getY() - 4;
	}

	/** Un faucon fond sur ce point : l'ombre d'abord. */
	static void dive(ServerLevel level, Vec3 at) {
		Danger.disc(level, at, RADIUS, FALL, null);
		level.playSound(null, at.x, at.y + 8, at.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 1.6F, 0.6F);
		DIVES.add(new Dive(level, at));
	}

	/** Faucons en vol, pour les tests. */
	static int flying() {
		return DIVES.size();
	}

	/** Le coffre, le carnet : ce que le joueur touche en haut de la tour. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.FAUCONNIERS;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		if (pos.equals(r.spot("coffre"))) {
			if (hand == InteractionHand.MAIN_HAND) {
				Ruins.open(p, r, Spells.FALCON_SHELL, new ItemStack(WorldOre.FORGE_HEART.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (hand == InteractionHand.MAIN_HAND) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.fauconniers"), Component.translatable("book.arcanum.fauconniers.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
