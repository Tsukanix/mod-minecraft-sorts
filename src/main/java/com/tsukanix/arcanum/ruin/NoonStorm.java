package com.tsukanix.arcanum.ruin;

import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.Lightning;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.SoftParticles;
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
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * L'épreuve du relais des Cavaliers d'orage : la monture repasse toujours au même endroit. Le verre chante, puis elle traverse le bourg et
 * la tour en une seconde et demie, face à celui qui arrive. On quitte la ligne, on attend sur un bout de plancher, on y revient.
 */
final class NoonStorm {
	/** Silence, chant du verre, passage. */
	static final int QUIET = 110;
	static final int WARN = 55;
	static final int PASS = 30;
	static final int CYCLE = QUIET + WARN + PASS;
	/** D'où elle vient et où elle s'éteint, sur l'axe qui pointe vers Hautaccord (tools/hautaccord/cavaliers.js). */
	static final double FROM = -90;
	static final double TO = 66;
	/** Demi-largeur de ce qu'elle emporte : les refuges commencent juste après. */
	static final double HALF = 3.4;
	private static final float DAMAGE = 6;
	private static final double SEEN = 150;
	private static final int GOLD = 0xFFD84A;

	private static int clock;
	private static FxScope fx;
	private static FxModel head;
	private static final Set<UUID> HIT = new HashSet<>();

	private NoonStorm() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Ruin r = Ruin.CAVALIERS;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			ServerLevel level = server.overworld();
			if (level.players().stream().noneMatch(p -> Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < SEEN)) {
				rest();
				return;
			}
			ride(level, r, clock++ % CYCLE);
			if (server.getTickCount() % 20 == 0) {
				BlockPos top = r.spot("sommet");
				for (ServerPlayer p : List.copyOf(level.players())) {
					if (Math.abs(p.getY() - top.getY()) < 3 && Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < 12) {
						Quests.reached(p, QuestStep.RELAY);
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			clock = 0;
			fx = null;
			head = null;
			HIT.clear();
		});
	}

	private static void rest() {
		clock = 0;
		HIT.clear();
		if (fx != null) {
			fx.close();
			fx = null;
			head = null;
		}
	}

	/** Vers Hautaccord. */
	private static Vec3 ahead(Ruin r) {
		return new Vec3(-r.x(), 0, -r.z()).normalize();
	}

	/** Un point au-dessus du verre. */
	private static Vec3 on(Ruin r, double i, double j, double up) {
		Vec3 way = ahead(r);
		return new Vec3(r.x() + 0.5 + way.x * i - way.z * j, r.spot("seuil").getY() + up, r.z() + 0.5 + way.z * i + way.x * j);
	}

	/** Où est sa tête, à ce tick du passage. */
	static double reach(int pass) {
		return FROM + (TO - FROM) * Math.min(1, pass / (double) (PASS - 4));
	}

	private static void ride(ServerLevel level, Ruin r, int t) {
		Vec3 way = ahead(r);
		int warn = t - QUIET;
		int pass = warn - WARN;
		if (warn == 0) {
			HIT.clear();
			Danger.lane(level, on(r, FROM, 0, 0.05), TO - FROM, HALF * 2, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), WARN, null);
		}
		if (warn >= 0 && pass < 0) {
			sing(level, r, warn);
		}
		if (pass == 0) {
			fx = new FxScope(level, null);
			Quaternionf turn = new Quaternionf().rotationY((float) Math.atan2(way.x, way.z));
			head = fx.model("dragon_head", on(r, FROM, 0, 3.6), new Matrix4f().rotate(turn).scale(3.4F), 0xFFFFFF, 6F);
			if (head != null) {
				head.glow(GOLD).snap();
			}
		}
		if (pass >= 0) {
			gallop(level, r, way, pass);
		}
		if (pass == PASS - 1 && fx != null) {
			if (head != null) {
				Vec3 at = head.position();
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.LIGHTNING_SPARK, 0xFFFFFF, 1.6F), true, true, at.x, at.y, at.z, 40, 2, 2, 2, 0.4);
			}
			fx.close();
			fx = null;
			head = null;
		}
		double low = r.spot("seuil").getY() + 2;
		for (ServerPlayer p : level.players()) {
			if (p.getY() < low && Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < r.radius()) {
				p.resetFallDistance(); // sous le bourg, il reste un peu de vent : on retombe toujours bien
			}
		}
	}

	/** Le verre chante, de plus en plus haut, et des étincelles courent dessus. */
	private static void sing(ServerLevel level, Ruin r, int warn) {
		if (warn % 5 == 0) {
			for (double i = -60; i <= 60; i += 30) {
				Vec3 at = on(r, i, 0, 0);
				level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2.2F, 0.6F + warn / (float) WARN * 1.3F);
			}
		}
		if (warn == 0) {
			for (ServerPlayer p : level.players()) {
				if (near(r, p, HALF + 1)) {
					p.sendOverlayMessage(Component.translatable("message.arcanum.storm.sings").withStyle(ChatFormatting.GOLD));
				}
			}
		}
		if (warn % 2 == 0) {
			for (int k = 0; k < 8; k++) {
				Vec3 at = on(r, FROM + level.getRandom().nextDouble() * (TO - FROM), (level.getRandom().nextDouble() - 0.5) * HALF * 2, 0.15);
				level.sendParticles(SoftParticles.ELECTRIC_SPARK, true, true, at.x, at.y, at.z, 2, 0.2, 0.1, 0.2, 0.05 + warn * 0.002);
			}
		}
	}

	private static void gallop(ServerLevel level, Ruin r, Vec3 way, int pass) {
		double now = reach(pass);
		double before = reach(pass - 1);
		if (head != null) {
			head.moveTo(on(r, now, 0, 3.6));
		}
		if (pass % 9 == 0 && now < TO - 10) { // le corps suit, par grands morceaux
			double end = Math.min(TO, now + 54);
			Vec3 from = on(r, now, 0, 3.4);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRAGON, GOLD, 2.4F), true, true, from.x, from.y, from.z, 0, way.x * (end - now), 0, way.z * (end - now), 1);
		}
		if (pass % 2 == 0) {
			double side = (level.getRandom().nextBoolean() ? 1 : -1) * (HALF - 0.6);
			Lightning.arc(level, on(r, now, 0, 3.4), on(r, now - 7, side, 0.1), pass % 4 == 0 ? GOLD : 0xFFFFFF, 1.4F);
		}
		if (pass == 0 || pass == 9 || pass == 18) {
			Vec3 at = on(r, now, 0, 3);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 4, 1.3F + pass * 0.02F);
		}
		for (ServerPlayer p : List.copyOf(level.players())) {
			double i = (p.getX() - r.x() - 0.5) * way.x + (p.getZ() - r.z() - 0.5) * way.z;
			if (p.isCreative() || p.isSpectator() || i > now + 2 || i < before - 2 || !near(r, p, HALF) || !HIT.add(p.getUUID())) {
				continue;
			}
			if (p.getHealth() > DAMAGE + 1) { // elle bouscule, elle ne tue pas
				p.hurtServer(level, level.damageSources().generic(), DAMAGE);
			}
			double j = (p.getZ() - r.z() - 0.5) * way.x - (p.getX() - r.x() - 0.5) * way.z;
			double side = j < 0 ? -1 : 1;
			p.setDeltaMovement(way.x * 0.6 - way.z * side * 0.8, 0.5, way.z * 0.6 + way.x * side * 0.8);
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
			p.sendOverlayMessage(Component.translatable("message.arcanum.storm.hit").withStyle(ChatFormatting.GRAY));
			level.playSound(null, p.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1.4F, 0.9F);
		}
	}

	/** Ce joueur est-il sur la ligne, à moins de tant de blocs de son milieu ? */
	static boolean near(Ruin r, ServerPlayer p, double half) {
		Vec3 way = ahead(r);
		double x = p.getX() - r.x() - 0.5;
		double z = p.getZ() - r.z() - 0.5;
		double i = x * way.x + z * way.z;
		double up = p.getY() - r.spot("seuil").getY();
		return i > FROM && i < TO + 2 && Math.abs(z * way.x - x * way.z) < half && up > -1.5 && up < 8;
	}

	/** Le coffre, le carnet de route et le sac de lettres. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.CAVALIERS;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (pos.equals(r.spot("coffre"))) {
			if (main) {
				Ruins.open(p, r, Spells.THUNDER_DRAGON, new ItemStack(WorldOre.PLUMESTONE.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		boolean bag = pos.equals(r.spot("perchoir"));
		if (bag || pos.equals(r.spot("carnet"))) {
			if (main) {
				String key = bag ? "book.arcanum.cavaliers.letter" : "book.arcanum.cavaliers";
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable(key), Component.translatable(key + ".1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
