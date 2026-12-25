package com.tsukanix.arcanum.ruin;

import java.util.ArrayList;
import java.util.List;

import com.mojang.math.Transformation;

import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Townsfolk;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.spell.Spells;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * L'épreuve du tribunal des Juges. Dix lois s'écrivent en travers de l'allée, de la tour vers le dehors ; une lame pend au-dessus de chacune,
 * et tombe. Chaque loi a son « sauf ici » : la lame y a un trou. Il suffit de lire avant de marcher.
 */
public final class WrittenLaw {
	static final int LINES = 10;
	/** Calme pour marcher ; le temps entre deux lignes ; le temps de lire ; le temps que la lame reste plantée. */
	private static final int QUIET = 60;
	private static final int STEP = 10;
	private static final int READ = 40;
	private static final int STUCK = 14;
	static final int CYCLE = QUIET + STEP * (LINES - 1) + READ + STUCK;
	/** L'allée, de part et d'autre de son milieu. */
	private static final double HALF = 5.5;
	private static final double HUNG = 7;
	private static final float DAMAGE = 6;
	private static final double SEEN = 90;
	private static final String TAG = "arcanum.written_law";
	/** Couché au sol, et lisible par celui qui marche vers la tour. */
	private static final Quaternionf FLAT = new Quaternionf().setFromNormalized(new Matrix3f(0, 0, -1, -1, 0, 0, 0, 1, 0));

	private static int clock;
	private static boolean swept;
	/** Ce qui est affiché pour chaque ligne : ses mots, puis ses lames. */
	private static final List<List<Display>> SHOWN = new ArrayList<>();

	static {
		for (int i = 0; i < LINES; i++) {
			SHOWN.add(new ArrayList<>());
		}
	}

	private WrittenLaw() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Ruin r = Ruin.JUGES;
			if (!r.exists() || !Adventure.on(server)) {
				return;
			}
			ServerLevel level = server.overworld();
			if (level.players().stream().noneMatch(p -> Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < SEEN)) {
				if (clock > 0) {
					calm();
					clock = 0;
				}
				return;
			}
			if (!swept) {
				swept = true;
				level.getEntities((Entity) null, new AABB(r.spot("seuil")).inflate(70, 20, 20), e -> e.entityTags().contains(TAG)).forEach(Entity::discard);
			}
			turn(level, r, clock++ % CYCLE);
			if (server.getTickCount() % 20 == 0) {
				BlockPos top = r.spot("sommet");
				for (ServerPlayer p : List.copyOf(level.players())) {
					if (Math.abs(p.getY() - top.getY()) < 3 && Math.hypot(p.getX() - r.x(), p.getZ() - r.z()) < 12) {
						Quests.reached(p, QuestStep.COURT);
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> calm());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			clock = 0;
			swept = false;
		});
	}

	private static void calm() {
		SHOWN.forEach(l -> {
			l.forEach(Entity::discard);
			l.clear();
		});
	}

	/** Le milieu du mot « sauf » de cette ligne, au ras du sol. */
	private static Vec3 pad(Ruin r, int line) {
		return Vec3.atBottomCenterOf(r.spot("sauf_" + line));
	}

	private static double middle(Ruin r) {
		return r.spot("entree").getZ() + 0.5;
	}

	private static void turn(ServerLevel level, Ruin r, int t) {
		if (t < QUIET) {
			return;
		}
		if (t == QUIET) {
			say(level, r, "written", ChatFormatting.LIGHT_PURPLE);
		}
		for (int i = 0; i < LINES; i++) {
			int own = t - QUIET - i * STEP;
			if (own == 0) {
				write(level, r, i);
			} else if (own == READ - 3) {
				double floor = pad(r, i).y;
				for (Display d : SHOWN.get(i)) {
					if (d instanceof Display.BlockDisplay) {
						d.setPos(d.getX(), floor, d.getZ());
					}
				}
			} else if (own == READ) {
				fall(level, r, i);
			} else if (own == READ + STUCK) {
				SHOWN.get(i).forEach(Entity::discard);
				SHOWN.get(i).clear();
			}
		}
	}

	/** La loi, son exception, et la lame qui pend au-dessus, trouée à l'endroit de l'exception. */
	private static void write(ServerLevel level, Ruin r, int line) {
		Vec3 pad = pad(r, line);
		double mid = middle(r);
		words(level, line, new Vec3(pad.x - 0.9, pad.y + 0.03, mid), Component.translatable("law.arcanum.juges." + line).withStyle(ChatFormatting.WHITE), 1.7F);
		words(level, line, pad.add(0.35, 0.03, 0), Component.translatable("law.arcanum.juges.except").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), 1.9F);
		blade(level, line, pad, mid - HALF, pad.z - 1.5);
		blade(level, line, pad, pad.z + 1.5, mid + HALF);
		own(level, new Vec3(pad.x, pad.y, mid), SoundEvents.BOOK_PAGE_TURN.value(), 2, 0.7F + line * 0.06F);
		level.sendParticles(ParticleTypes.ENCHANT, pad.x, pad.y + 1.4, mid, 30, 0.8, 0.4, 3, 0.2);
	}

	private static void words(ServerLevel level, int line, Vec3 at, MutableComponent text, float size) {
		Display.TextDisplay d = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
		d.setText(text);
		d.setLineWidth(400);
		d.setBackgroundColor(0);
		d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(FLAT), new Vector3f(size), new Quaternionf()));
		add(level, line, d, at);
	}

	private static void blade(ServerLevel level, int line, Vec3 pad, double from, double to) {
		if (to - from < 0.6) {
			return;
		}
		Danger.lane(level, new Vec3(pad.x - 0.5, pad.y, from), to - from, 4, 0, READ, null); // le rouge aussi laisse le « sauf » libre
		Display.BlockDisplay d = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
		d.setBlockState(Blocks.SMOOTH_QUARTZ.defaultBlockState());
		d.setTransformation(new Transformation(new Vector3f(-0.1F, 0, 0), new Quaternionf(), new Vector3f(0.2F, 3.2F, (float) (to - from)), new Quaternionf()));
		d.setPosRotInterpolationDuration(3);
		add(level, line, d, new Vec3(pad.x - 0.5, pad.y + HUNG, from));
	}

	private static void add(ServerLevel level, int line, Display d, Vec3 at) {
		d.setViewRange(2);
		d.addTag(TAG);
		d.setPos(at);
		level.addFreshEntity(d);
		SHOWN.get(line).add(d);
	}

	private static void fall(ServerLevel level, Ruin r, int line) {
		Vec3 pad = pad(r, line);
		double mid = middle(r);
		own(level, new Vec3(pad.x, pad.y, mid), SoundEvents.ANVIL_LAND, 0.9F, 1.5F);
		level.sendParticles(ParticleTypes.CRIT, pad.x - 0.5, pad.y + 0.3, mid, 60, 0.6, 0.2, 3, 0.4);
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (p.isCreative() || p.isSpectator() || Math.abs(p.getX() - pad.x + 0.5) > 2 || Math.abs(p.getZ() - mid) > HALF || p.getY() > pad.y + 3.2 || p.getY() < pad.y - 1) {
				continue;
			}
			if (Math.abs(p.getZ() - pad.z) <= 1.8) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.juges.exempt").withStyle(ChatFormatting.GOLD));
				own(level, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.5F);
				continue;
			}
			p.sendOverlayMessage(Component.translatable("message.arcanum.juges.guilty").withStyle(ChatFormatting.RED));
			if (p.getHealth() > DAMAGE + 3) { // elle coupe, elle ne tue pas
				p.hurtServer(level, level.damageSources().magic(), DAMAGE);
			}
		}
	}

	private static void say(ServerLevel level, Ruin r, String key, ChatFormatting color) {
		double mid = middle(r);
		double x = r.spot("seuil").getX();
		for (ServerPlayer p : level.players()) {
			if (Math.abs(p.getZ() - mid) < 14 && p.getX() > x - 4 && p.getX() < x + 66) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.juges." + key).withStyle(color));
			}
		}
	}

	private static void own(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
	}

	/** Le coffre, le livre des articles, et la gomme sur le banc de l'accusé. */
	static InteractionResult use(ServerPlayer p, ServerLevel level, InteractionHand hand, BlockPos pos) {
		Ruin r = Ruin.JUGES;
		if (!r.holds(pos)) {
			return InteractionResult.PASS;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (pos.equals(r.spot("coffre"))) {
			if (main) {
				Ruins.open(p, r, Spells.SEALED_COURT, new ItemStack(WorldOre.HARD_INK.gem(), 4));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("carnet"))) {
			if (main) {
				p.openDialog(Holder.direct(Townsfolk.window(Component.translatable("book.arcanum.juges"), Component.translatable("book.arcanum.juges.1"), List.of())));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		if (pos.equals(r.spot("perchoir"))) {
			if (main) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.juges.eraser").withStyle(ChatFormatting.GRAY));
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}
}
