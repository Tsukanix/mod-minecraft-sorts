package com.tsukanix.arcanum.quest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Townsfolk;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * La page qui s'efface, rue de la Marge. Six pupitres, six choses. La page tourne, et ce que personne n'a retenu n'a pas eu lieu : il faut
 * retrouver dans la casse le caractère de ce qui manque. À la fin, c'est Colombe qui manque : elle a tout écrit, sauf elle.
 */
public final class FadingPage {
	public static final int DESKS = 6;
	/** Les choses qui ont un caractère dans la casse ; juste après, le caractère vierge. */
	public static final int THINGS = 10;
	/** Combien de choses s'oublient à chaque page. */
	private static final int[] FORGET = {1, 2, 3};
	private static final double NEAR = 26;
	private static final int FIRST_LOOK = 160;
	private static final int LOOK = 110;
	private static final int TURN = 50;
	/** Au bout de ce temps, on remontre la page : personne ne reste coincé. */
	private static final int PATIENCE = 900;
	private static final int REST = 300;
	private static final int LEFT = 6000;
	private static final int STAMP = 10;

	private enum Phase { QUIET, LOOKING, TURNING, ASKING, READING, GONE, BACK }

	private static Phase phase = Phase.QUIET;
	private static int clock;
	private static int look;
	private static int page;
	private static int alone;
	private static int stamp;
	/** Ce qu'il y a sur chaque pupitre, et ce qui en a disparu. */
	private static final int[] DESK = {0, 1, 2, 3, 4, 5};
	private static final Set<Integer> LOST = new HashSet<>();
	/** L'encre ne se paie qu'une fois. */
	private static final Set<UUID> PAID = new HashSet<>();
	private static boolean swept;

	private FadingPage() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, l, hand, hit) -> {
			if (l.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer p) || !Hautaccord.guards(l, hit.getBlockPos())) {
				return InteractionResult.PASS;
			}
			BlockPos pos = hit.getBlockPos();
			if (pos.distSqr(spot("registre")) > 400) {
				return InteractionResult.PASS;
			}
			boolean main = hand == InteractionHand.MAIN_HAND;
			if (pos.equals(spot("registre"))) {
				if (main) {
					open(p, (ServerLevel) l);
				}
				return InteractionResult.SUCCESS_SERVER;
			}
			for (int i = 0; i <= THINGS; i++) {
				if (pos.equals(spot("lettre_" + i))) {
					if (main) {
						write(p, (ServerLevel) l, i);
					}
					return InteractionResult.SUCCESS_SERVER;
				}
			}
			for (int i = 0; i < DESKS; i++) { // le gâteau ne se mange pas : il est à l'inventaire
				if (pos.equals(spot("oubli_" + i))) {
					if (main) {
						hint(p, "touch", ChatFormatting.GRAY);
					}
					return InteractionResult.SUCCESS_SERVER;
				}
			}
			return InteractionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (stamp > 0 && --stamp == 0) {
				press(server.overworld(), false);
			}
			if (phase != Phase.QUIET && Hautaccord.exists()) {
				tick(server.overworld());
			} else if (!swept && server.getTickCount() % 40 == 0 && Hautaccord.exists() && !watchers(server.overworld()).isEmpty()) {
				sweep(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (phase != Phase.QUIET && Hautaccord.exists()) {
				sweep(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			phase = Phase.QUIET;
			LOST.clear();
			PAID.clear();
			stamp = 0;
			swept = false;
		});
	}

	/** {page, étape (0 calme, 1 on regarde, 2 la page tourne, 3 on cherche, 4 elle relit, 5 elle a disparu, 6 elle revient)}, pour les essais. */
	public static int[] state() {
		return new int[] {page, phase.ordinal()};
	}

	/** Les caractères de ce qui manque, pour les essais. */
	public static List<Integer> lost() {
		return LOST.stream().map(i -> DESK[i]).toList();
	}

	private static BlockPos spot(String name) {
		return Hautaccord.spot(name);
	}

	/** Ce qui correspond à chaque caractère, dans l'ordre de la casse (tools/hautaccord/marge.js). */
	public static BlockState thing(int i) {
		return (switch (i) {
			case 0 -> Blocks.CAKE;
			case 1 -> Blocks.PUMPKIN;
			case 2 -> Blocks.BELL;
			case 3 -> Blocks.POTTED_POPPY;
			case 4 -> Blocks.LANTERN;
			case 5 -> Blocks.MELON;
			case 6 -> Blocks.DECORATED_POT;
			case 7 -> Blocks.HAY_BLOCK;
			case 8 -> Blocks.WOOL.red();
			case 9 -> Blocks.POTTED_CACTUS;
			default -> Blocks.CONCRETE.white();
		}).defaultBlockState();
	}

	private static List<ServerPlayer> watchers(ServerLevel l) {
		Vec3 at = Vec3.atCenterOf(spot("registre"));
		return l.players().stream().filter(p -> p.position().distanceToSqr(at) < NEAR * NEAR).toList();
	}

	private static void all(ServerLevel l, String key, ChatFormatting color) {
		watchers(l).forEach(p -> p.sendSystemMessage(Component.translatable("message.arcanum.page." + key).withStyle(color)));
	}

	private static void hint(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.page." + key).withStyle(color));
	}

	/** Tout revient à sa place : les pupitres, la presse, et Colombe. */
	private static void sweep(ServerLevel l) {
		swept = true;
		phase = Phase.QUIET;
		LOST.clear();
		for (int i = 0; i < DESKS; i++) {
			DESK[i] = i;
			lay(l, i, true);
		}
		stamp = 0;
		press(l, false);
		Townsfolk.hide(l, Townsfolk.Who.COLOMBE, Vec3.atBottomCenterOf(spot("colombe")), false);
	}

	private static void lay(ServerLevel l, int desk, boolean there) {
		BlockPos at = spot("oubli_" + desk);
		BlockState want = there ? thing(DESK[desk]) : Blocks.AIR.defaultBlockState();
		if (l.getBlockState(at) != want) {
			Hautaccord.work(() -> l.setBlock(at, want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
		}
	}

	private static void leaves(ServerLevel l, Vec3 at, int count, double spread) {
		l.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), at.x, at.y, at.z, count, spread, spread * 0.6, spread, 0.12);
	}

	/** Le plateau de la presse tombe de deux blocs, ou remonte. */
	private static void press(ServerLevel l, boolean down) {
		Hautaccord.work(() -> plate(l, down));
	}

	private static void plate(ServerLevel l, boolean down) {
		BlockPos up = spot("presse");
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				BlockState screw = x == 0 && z == 0 ? Blocks.CUT_COPPER.waxed().exposed().defaultBlockState() : Blocks.AIR.defaultBlockState();
				BlockState plate = Blocks.IRON_BLOCK.defaultBlockState();
				l.setBlock(up.offset(x, 0, z), down ? screw : plate, Block.UPDATE_CLIENTS);
				l.setBlock(up.offset(x, -1, z), down ? screw : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				l.setBlock(up.offset(x, -2, z), down ? plate : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		}
	}

	private static void stamp(ServerLevel l) {
		press(l, true);
		stamp = STAMP;
		BlockPos at = spot("presse");
		l.playSound(null, at, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.7F, 0.6F);
		l.playSound(null, at, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.5F, 0.7F);
		leaves(l, Vec3.atCenterOf(at).subtract(0, 2, 0), 24, 1.2);
	}

	// ------------------------------------------------------------------ jouer

	private static void open(ServerPlayer p, ServerLevel l) {
		if (phase != Phase.QUIET) {
			hint(p, "busy", ChatFormatting.GRAY);
			return;
		}
		if (Quests.current(p, QuestStep.Line.MARGE) != QuestStep.FORGOTTEN) {
			hint(p, "dull", ChatFormatting.GRAY);
			return;
		}
		if (!PAID.contains(p.getUUID())) {
			if (!p.getMainHandItem().is(WorldOre.HARD_INK.gem())) {
				hint(p, "needs", ChatFormatting.YELLOW);
				return;
			}
			p.getMainHandItem().consume(1, p);
			PAID.add(p.getUUID());
		}
		sweep(l);
		page = 0;
		l.playSound(null, spot("registre"), SoundEvents.INK_SAC_USE, SoundSource.BLOCKS, 1.5F, 0.8F);
		all(l, "start", ChatFormatting.GOLD);
		fresh(l);
		show(l, FIRST_LOOK);
	}

	/** Une page neuve : six choses tirées au hasard. */
	private static void fresh(ServerLevel l) {
		List<Integer> all = new ArrayList<>();
		for (int i = 0; i < THINGS; i++) {
			all.add(i);
		}
		Collections.shuffle(all, new java.util.Random(l.getRandom().nextLong()));
		for (int i = 0; i < DESKS; i++) {
			DESK[i] = all.get(i);
		}
		LOST.clear();
		while (LOST.size() < FORGET[page]) {
			LOST.add(l.getRandom().nextInt(DESKS));
		}
	}

	/** On montre la page entière pendant ce temps. */
	private static void show(ServerLevel l, int ticks) {
		phase = Phase.LOOKING;
		clock = 0;
		look = ticks;
		for (int i = 0; i < DESKS; i++) {
			lay(l, i, true);
		}
		l.playSound(null, spot("registre"), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 2, 1.1F);
		watchers(l).forEach(p -> hint(p, "look", ChatFormatting.AQUA));
	}

	private static void write(ServerPlayer p, ServerLevel l, int letter) {
		if (phase == Phase.GONE) {
			if (letter == THINGS) {
				back(l);
			} else {
				hint(p, "still", ChatFormatting.GRAY);
			}
			return;
		}
		if (letter == THINGS) {
			hint(p, "blank", ChatFormatting.GRAY);
			return;
		}
		if (phase != Phase.ASKING) {
			hint(p, phase == Phase.LOOKING ? "look" : "letter", ChatFormatting.GRAY);
			return;
		}
		int desk = 0;
		while (desk < DESKS && DESK[desk] != letter) {
			desk++;
		}
		if (desk == DESKS) { // cette chose n'a jamais été là : on relit
			all(l, "never", ChatFormatting.RED);
			l.playSound(null, p.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1, 1.3F);
			show(l, LOOK);
			return;
		}
		if (!LOST.remove(desk)) {
			hint(p, "there", ChatFormatting.YELLOW);
			return;
		}
		clock = 0;
		stamp(l);
		lay(l, desk, true);
		Vec3 at = Vec3.atCenterOf(spot("oubli_" + desk));
		leaves(l, at, 14, 0.4);
		l.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.03);
		all(l, "thing." + letter, ChatFormatting.GREEN);
		if (!LOST.isEmpty()) {
			return;
		}
		if (++page < FORGET.length) {
			all(l, "next." + page, ChatFormatting.GOLD);
			fresh(l);
			phase = Phase.LOOKING; // la page suivante arrive un peu plus tard, le temps de voir la chose revenir
			clock = -40;
			look = LOOK;
		} else {
			phase = Phase.READING;
		}
	}

	private static void back(ServerLevel l) {
		stamp(l);
		phase = Phase.BACK;
		clock = 0;
		Vec3 at = Vec3.atBottomCenterOf(spot("colombe"));
		Townsfolk.hide(l, Townsfolk.Who.COLOMBE, at, false);
		leaves(l, at.add(0, 1, 0), 60, 0.6);
		l.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 40, 0.5, 0.9, 0.5, 0.05);
		l.playSound(null, spot("colombe"), SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 1.5F, 1.4F);
	}

	private static void tick(ServerLevel l) {
		List<ServerPlayer> here = watchers(l);
		if (here.isEmpty()) { // plus personne dans la cour : la page attend, puis se referme
			if (++alone > LEFT) {
				sweep(l);
			}
			return;
		}
		alone = 0;
		clock++;
		switch (phase) {
			case LOOKING -> {
				if (clock == 0) {
					show(l, look);
				} else if (clock >= look) {
					phase = Phase.TURNING;
					clock = 0;
					here.forEach(p -> p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, TURN + 10, 0, false, false, false)));
					l.playSound(null, spot("registre"), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 3, 0.5F);
				}
			}
			case TURNING -> {
				if (clock % 6 == 0) {
					leaves(l, Vec3.atCenterOf(spot("registre")).add(0, 1.5, 0), 30, 3);
				}
				if (clock == TURN / 2) {
					LOST.forEach(i -> lay(l, i, false));
				}
				if (clock >= TURN) {
					phase = Phase.ASKING;
					clock = 0;
					all(l, "ask." + LOST.size(), ChatFormatting.AQUA);
				}
			}
			case ASKING -> {
				if (clock >= PATIENCE) {
					all(l, "again", ChatFormatting.GOLD);
					show(l, LOOK);
				}
			}
			case READING -> {
				if (clock == 40 || clock == 100) {
					all(l, "read." + clock / 60, ChatFormatting.GOLD);
				}
				if (clock >= 150) { // au milieu d'une phrase
					Vec3 at = Vec3.atBottomCenterOf(spot("colombe"));
					Townsfolk.hide(l, Townsfolk.Who.COLOMBE, at, true);
					leaves(l, at.add(0, 1, 0), 80, 0.4);
					l.playSound(null, spot("colombe"), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 3, 0.5F);
					phase = Phase.GONE;
					clock = 0;
				}
			}
			case GONE -> {
				if (clock == 50) {
					all(l, "gone", ChatFormatting.GRAY);
				}
				if (clock % 400 == 160) {
					all(l, "hint", ChatFormatting.DARK_AQUA);
				}
				if (clock % 20 == 0) { // le mannequin a pu être reposé entre-temps
					Townsfolk.hide(l, Townsfolk.Who.COLOMBE, Vec3.atBottomCenterOf(spot("colombe")), true);
				}
			}
			case BACK -> {
				if (clock == 20 || clock == 80 || clock == 140) {
					all(l, "back." + clock / 60, ChatFormatting.GOLD);
				}
				if (clock == 20) {
					here.forEach(p -> Quests.event(p, QuestStep.FORGOTTEN));
				}
				if (clock % 5 == 0 && clock < 160) { // les pages du séchoir tombent sur la cour
					leaves(l, Vec3.atCenterOf(spot("registre")).add(0, 7, -4), 24, 6);
				}
				if (clock > REST) {
					sweep(l);
				}
			}
			default -> { }
		}
	}
}
