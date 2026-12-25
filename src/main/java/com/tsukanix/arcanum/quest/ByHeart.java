package com.tsukanix.arcanum.quest;

import com.mojang.math.Transformation;

import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.creature.WorldCreature;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Townsfolk;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * La maison d'Odilon, dans le Quartier sans nom. Elle n'a plus ni toit ni meubles, mais ses pieds la connaissent encore. Il la traverse, ses
 * pas s'allument, puis s'éteignent ; il faut refaire son chemin de mémoire. À côté, on se cogne à un meuble qui n'est plus là. Trois
 * traversées, et la maison revient en couleurs, le temps de voir un clou sans tableau. Rien ne blesse, et aucun mur ne change.
 */
public final class ByHeart {
	/** Un carreau fait deux blocs de côté. */
	public static final int SIDE = 7;
	private static final int TILE = 2;
	/** Combien de carreaux on se décale en tout, au plus : le détour de chaque traversée. */
	private static final int[] DETOUR = {2, 5, 8};
	public static final int ROUNDS = DETOUR.length;
	/** Ticks par carreau pendant qu'il marche, et ticks où tout reste allumé. */
	private static final int PACE = 8;
	private static final int GLOW = 22;
	/** Se cogner trois fois : il refait le chemin. */
	private static final int PATIENCE = 3;
	private static final double SLACK = 0.35;
	private static final double SEEN = 48;
	private static final double YARD = 20;
	private static final int LEFT_ALONE = 600;
	private static final String TAG = "arcanum_par_coeur";

	private enum Phase { REST, SHOW, AGAIN, WALK, ROOM, HOME }

	/** Un meuble : son bloc, sa place depuis le premier carreau, et sa taille. */
	private record Piece(int round, String look, double x, double y, double z, double wide, double tall, double deep) {
		Piece(int round, String look, double x, double y, double z) {
			this(round, look, x, y, z, 1, 1, 1);
		}
	}

	private static final List<Piece> HOUSE = List.of(
		// la cuisine, à l'ouest
		new Piece(0, "light_blue_wool", -3, 0, 1, 2, 0.06, 7), new Piece(0, "furnace[facing=east,lit=true]", -3, 0, 3), new Piece(0, "bricks", -3, 1, 3), new Piece(0, "bricks", -2.8, 2, 3.2, 0.6, 2, 0.6),
		new Piece(0, "water_cauldron[level=3]", -3, 0, 4), new Piece(0, "barrel[facing=up]", -3, 0, 5), new Piece(0, "potted_poppy", -3, 1, 5), new Piece(0, "crafting_table", -3, 0, 6), new Piece(0, "cake", -3, 1, 6),
		new Piece(0, "spruce_planks", -3, 2.6, 5, 0.5, 0.12, 3), new Piece(0, "decorated_pot", -3, 2.7, 5, 0.5, 0.6, 0.5), new Piece(0, "red_wool", -2.9, 2.7, 6.2, 0.3, 0.5, 0.3), new Piece(0, "lime_wool", -2.9, 2.7, 7, 0.3, 0.5, 0.3),
		// la chambre, à l'est : un lit trop petit
		new Piece(1, "green_wool", 14, 0, 6, 3, 0.06, 7), new Piece(1, "spruce_planks", 15.2, 0, 8, 1.8, 0.45, 2.6), new Piece(1, "white_wool", 15.3, 0.45, 8, 1.6, 0.25, 0.8), new Piece(1, "orange_wool", 15.2, 0.45, 8.8, 1.8, 0.28, 1.8),
		new Piece(1, "spruce_planks", 15.2, 0, 7.8, 1.8, 1.3, 0.2), new Piece(1, "bookshelf", 16, 0, 5), new Piece(1, "bookshelf", 16, 1, 5), new Piece(1, "lantern", 16, 2, 5), new Piece(1, "chest[facing=west]", 16, 0, 11.4),
		new Piece(1, "yellow_wool", 16.8, 2, 7.6, 0.15, 2, 1), new Piece(1, "yellow_wool", 16.8, 2, 10, 0.15, 2, 1), new Piece(1, "light_blue_stained_glass", 16.9, 2, 8.6, 0.08, 2, 1.4),
		// la pièce du milieu, et le papier peint, plus clair là où il y avait un cadre
		new Piece(2, "red_wool", 3, 0, 4, 8, 0.05, 6), new Piece(2, "orange_wool", 3.5, 0, 4.5, 7, 0.07, 5), new Piece(2, "red_wool", 4, 0, 5, 6, 0.09, 4),
		new Piece(2, "oak_slab[type=top]", 6, 0, 6), new Piece(2, "oak_slab[type=top]", 7, 0, 6), new Piece(2, "oak_stairs[facing=west]", 4.8, 0, 6), new Piece(2, "oak_stairs[facing=east]", 8.2, 0, 6),
		new Piece(2, "blue_wool", 6.2, 1, 6.3, 0.4, 0.22, 0.4), new Piece(2, "blue_wool", 7.4, 1, 6.3, 0.4, 0.22, 0.4), new Piece(2, "candle[candles=3,lit=true]", 6.5, 1, 6),
		new Piece(2, "yellow_terracotta", -3, 0, 16.92, 9, 8, 0.08), new Piece(2, "yellow_terracotta", 9, 0, 16.92, 8, 8, 0.08), new Piece(2, "yellow_terracotta", 6, 3, 16.92, 3, 5, 0.08), new Piece(2, "spruce_planks", -3, 0, 16.88, 9, 0.7, 0.08), new Piece(2, "spruce_planks", 9, 0, 16.88, 8, 0.7, 0.08),
		new Piece(2, "oak_door[facing=south,half=lower,hinge=left,open=true]", 5, 0, -1), new Piece(2, "oak_door[facing=south,half=upper,hinge=left,open=true]", 5, 1, -1),
		new Piece(2, "bookshelf", -1, 0, 16), new Piece(2, "bookshelf", 0, 0, 16), new Piece(2, "bookshelf", -1, 1, 16), new Piece(2, "potted_azalea_bush", 0, 1, 16), new Piece(2, "loom[facing=north]", 13, 0, 16), new Piece(2, "magenta_wool", 14, 0, 16, 1, 0.7, 1));

	private static Phase phase = Phase.REST;
	private static int round;
	private static int timer;
	/** Dernier carreau refait ; -1 : personne n'est entré. */
	private static int step;
	private static int bumps;
	private static int alone;
	private static List<int[]> path = List.of();
	private static @Nullable Entity odilon;
	private static final Map<Integer, Entity> LIT = new HashMap<>();
	private static final List<Entity> SHOWN = new ArrayList<>();
	private static final Map<Entity, Integer> BUMPED = new HashMap<>();
	/** Ceux qui suivent le chemin : les autres traversent sans rien heurter. */
	private static final Set<UUID> IN = new HashSet<>();
	private static final Map<UUID, Integer> SORE = new HashMap<>();
	private static final Set<Entity> MINE = new HashSet<>();
	private static final List<Entity> STRAYS = new ArrayList<>();

	private ByHeart() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || player.isSpectator() || !(player instanceof ServerPlayer p) || !Hautaccord.guards(level, hit.getBlockPos())) {
				return InteractionResult.PASS;
			}
			return touch(p, (ServerLevel) level, hand, hit.getBlockPos());
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> { // un meuble enregistré par un arrêt brutal
			if (entity.entityTags().contains(TAG) && !MINE.contains(entity)) {
				STRAYS.add(entity);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			STRAYS.removeIf(e -> {
				if (!MINE.contains(e)) {
					e.discard();
				}
				return true;
			});
			if (phase != Phase.REST && Hautaccord.exists()) {
				tick(server.overworld());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (phase != Phase.REST) {
				rest(server.overworld());
			}
		});
	}

	/** La maison redevient blanche et vide, et Odilon retourne devant sa porte. */
	private static void rest(ServerLevel world) {
		dark();
		SHOWN.forEach(Entity::discard);
		SHOWN.clear();
		BUMPED.keySet().forEach(Entity::discard);
		BUMPED.clear();
		if (odilon != null) {
			odilon.discard();
			odilon = null;
		}
		Townsfolk.away(world, Townsfolk.Who.ODILON, false); // même si son double n'a pas pu entrer
		MINE.clear();
		IN.clear();
		SORE.clear();
		phase = Phase.REST;
		round = timer = bumps = alone = 0;
		step = -1;
		path = List.of();
	}

	private static BlockPos origin() {
		return Hautaccord.spot("carreaux");
	}

	/** Le milieu d'un carreau, au sol. */
	private static Vec3 middle(int[] tile) {
		return Vec3.atLowerCornerOf(origin()).add(tile[0] * TILE + 1, 0, tile[1] * TILE + 1);
	}

	/** Où il attend : la rue, ou le fond de la maison. */
	private static Vec3 wait(boolean back, int column) {
		return Vec3.atLowerCornerOf(origin()).add(column * TILE + 1, 0, back ? SIDE * TILE + 1.2 : -2);
	}

	// ------------------------------------------------------------------ le chemin

	/** Un chemin d'un bout à l'autre, sans jamais revenir sur ses pas. Il part de cette colonne ; le dernier finit devant le clou. */
	public static List<int[]> route(int round, int from, RandomSource random) {
		boolean back = round % 2 == 1;
		for (int tries = 0; ; tries++) {
			List<int[]> way = new ArrayList<>();
			int x = from;
			int moved = 0;
			for (int i = 0; i < SIDE; i++) {
				int z = back ? SIDE - 1 - i : i;
				way.add(new int[] {x, z});
				if (i == 0 || i % 2 == 0 && i < SIDE - 1) { // une ligne sur deux file droit : le chemin reste lisible
					continue;
				}
				int to = i == SIDE - 1 ? (round == ROUNDS - 1 ? SIDE / 2 : x) : random.nextInt(SIDE);
				while (x != to) {
					x += Integer.signum(to - x);
					way.add(new int[] {x, z});
					moved++;
				}
			}
			if (Math.abs(moved - DETOUR[round]) <= (tries > 200 ? 9 : 1)) {
				return way;
			}
		}
	}

	private static void begin(ServerLevel world, int next, int from) {
		round = next;
		path = route(round, from, world.getRandom());
		step = -1;
		bumps = 0;
		timer = 0;
		IN.clear();
		dark();
		phase = Phase.SHOW;
	}

	private static InteractionResult touch(ServerPlayer p, ServerLevel world, InteractionHand hand, BlockPos pos) {
		if (!pos.equals(Hautaccord.spot("borne_blanche")) && !pos.equals(Hautaccord.spot("borne_blanche").above())) {
			return InteractionResult.PASS;
		}
		if (hand != InteractionHand.MAIN_HAND || !Adventure.on(world.getServer()) || Quests.current(p, QuestStep.Line.NOM) == QuestStep.ODILON) {
			return InteractionResult.SUCCESS_SERVER;
		}
		if (phase == Phase.WALK) { // on peut toujours lui demander de recommencer
			again(world);
		} else if (phase == Phase.REST) {
			if (!p.getMainHandItem().is(Items.AMETHYST_SHARD)) {
				say(p, "needs", ChatFormatting.GOLD);
				return InteractionResult.SUCCESS_SERVER;
			}
			p.getMainHandItem().consume(1, p);
			Townsfolk.away(world, Townsfolk.Who.ODILON, true);
			odilon = Townsfolk.visitor(world, Townsfolk.Who.ODILON, Vec3.atBottomCenterOf(Hautaccord.spot("odilon")), TAG);
			if (odilon != null) {
				MINE.add(odilon);
			}
			show(world, Blocks.AMETHYST_CLUSTER.defaultBlockState(), Vec3.atLowerCornerOf(Hautaccord.spot("borne_blanche")).add(0, 1.5, 0), 1, 1);
			play(world, Vec3.atCenterOf(pos), SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.7F);
			begin(world, 0, SIDE / 2);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	private static void again(ServerLevel world) {
		dark();
		timer = 0;
		phase = Phase.AGAIN;
		tell(world, "again", ChatFormatting.LIGHT_PURPLE);
	}

	// ------------------------------------------------------------------ le jeu

	private static List<ServerPlayer> here(ServerLevel world) {
		Vec3 mid = Vec3.atLowerCornerOf(origin()).add(SIDE, 0, SIDE);
		return world.players().stream().filter(p -> !p.isSpectator() && p.position().distanceTo(mid) < YARD).toList();
	}

	private static void tick(ServerLevel world) {
		Vec3 mid = Vec3.atLowerCornerOf(origin()).add(SIDE, 0, SIDE);
		alone = world.players().stream().anyMatch(p -> p.position().distanceTo(mid) < SEEN) ? 0 : alone + 1;
		if (alone > LEFT_ALONE || odilon == null || odilon.isRemoved() || !Adventure.on(world.getServer())) {
			rest(world);
			return;
		}
		if (alone > 0) {
			return;
		}
		BUMPED.entrySet().removeIf(e -> {
			if (e.setValue(e.getValue() - 1) > 0) {
				return false;
			}
			MINE.remove(e.getKey());
			e.getKey().discard();
			return true;
		});
		SORE.replaceAll((id, t) -> t - 1);
		SORE.values().removeIf(t -> t <= 0);
		timer++;
		switch (phase) {
			case SHOW -> lead(world);
			case AGAIN -> {
				if (timer > 20 && (timer - 20) % 4 == 0 && (timer - 20) / 4 <= path.size()) {
					light(world, (timer - 20) / 4 - 1, false);
				}
				if (timer > 20 + path.size() * 4 + GLOW) {
					dark();
					for (int i = 0; i <= step; i++) {
						light(world, i, true);
					}
					turn(world);
				}
			}
			case WALK -> here(world).forEach(p -> follow(world, p));
			case ROOM -> {
				if (timer == 80) {
					begin(world, round + 1, path.getLast()[0]);
				}
			}
			case HOME -> home(world);
			case REST -> { }
		}
	}

	/** Il traverse sans y penser ; chaque carreau s'allume sous son pied. */
	private static void lead(ServerLevel world) {
		boolean back = round % 2 == 0;
		Vec3 start = round == 0 ? Vec3.atBottomCenterOf(Hautaccord.spot("odilon")) : wait(!back, path.getFirst()[0]);
		Vec3 door = wait(!back, path.getFirst()[0]);
		int before = round == 0 ? 36 : 24;
		if (timer == 2) {
			tell(world, "look." + (round + 1), ChatFormatting.LIGHT_PURPLE);
		}
		if (timer <= before) {
			walk(start.lerp(door, Math.min(1, timer / (before - 8.0))));
			return;
		}
		int t = timer - before;
		int i = t / PACE;
		if (i < path.size()) {
			Vec3 from = i == 0 ? door : middle(path.get(i - 1));
			walk(from.lerp(middle(path.get(i)), t % PACE / (double) PACE));
			if (t % PACE == PACE - 1) {
				light(world, i, false);
			}
			return;
		}
		t -= path.size() * PACE;
		if (t <= 12) {
			walk(middle(path.getLast()).lerp(wait(back, path.getLast()[0]), t / 12.0));
		} else if (t > GLOW + 12) {
			dark();
			turn(world);
		}
	}

	private static void turn(ServerLevel world) {
		phase = Phase.WALK;
		timer = 0;
		IN.clear();
		tell(world, "walk", ChatFormatting.AQUA);
		play(world, middle(path.getFirst()), SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.5F);
	}

	private static boolean on(ServerPlayer p, int[] tile, double slack) {
		Vec3 d = p.position().subtract(middle(tile));
		return Math.abs(d.x) <= 1 + slack && Math.abs(d.z) <= 1 + slack;
	}

	private static void follow(ServerLevel world, ServerPlayer p) {
		BlockPos o = origin();
		double x = p.getX() - o.getX();
		double z = p.getZ() - o.getZ();
		double y = p.getY() - o.getY();
		if (x < 0 || z < 0 || x >= SIDE * TILE || z >= SIDE * TILE) {
			IN.add(p.getUUID()); // dehors : il entrera par le bon carreau, ou se cognera
			return;
		}
		if (y < -0.5 || y > 0.6 || SORE.containsKey(p.getUUID())) {
			return; // en l'air, ou encore étourdi
		}
		if (on(p, path.get(step + 1), 0)) {
			IN.add(p.getUUID());
			step++;
			light(world, step, true);
			if (step == path.size() - 1) {
				room(world);
			}
			return;
		}
		if (!IN.contains(p.getUUID()) || on(p, path.get(step + 1), SLACK)) {
			return;
		}
		for (int i = 0; i <= step; i++) {
			if (on(p, path.get(i), SLACK)) {
				return;
			}
		}
		bump(world, p, (int) x / TILE, (int) z / TILE);
	}

	private static final String[] CORNERS = {"spruce_planks", "oak_stairs[facing=south]", "oak_slab[type=top]", "barrel[facing=up]"};

	private static void bump(ServerLevel world, ServerPlayer p, int column, int row) {
		int kind = Math.floorMod(column * 3 + row * 5, CORNERS.length);
		Vec3 at = middle(new int[] {column, row});
		Entity piece = show(world, look(CORNERS[kind]), at.add(-0.5, 0, -0.5), 1, 1);
		SHOWN.remove(piece);
		BUMPED.put(piece, 50);
		SORE.put(p.getUUID(), 14);
		Vec3 safe = step < 0 ? wait(round % 2 == 1, path.getFirst()[0]) : middle(path.get(step));
		Vec3 push = safe.subtract(p.position()).multiply(1, 0, 1);
		double far = push.length();
		push = far < 0.01 ? Vec3.ZERO : push.scale(Math.clamp(far * 0.22, 0.25, 0.9) / far);
		p.setDeltaMovement(push.x, 0.28, push.z);
		p.connection.send(new ClientboundSetEntityMotionPacket(p));
		play(world, at, WorldCreature.block(SoundEvents.WOOD.hitSound()), 2, 0.6F);
		play(world, at, WorldCreature.block(SoundEvents.WOOD.breakSound()), 0.8F, 0.7F);
		world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, look(CORNERS[kind])), at.x, at.y + 0.6, at.z, 12, 0.3, 0.3, 0.3, 0);
		say(p, "bump." + kind, ChatFormatting.GOLD);
		if (++bumps % PATIENCE == 0) {
			again(world);
		}
	}

	/** Une traversée réussie : une pièce se remeuble. */
	private static void room(ServerLevel world) {
		timer = 0;
		furnish(world, round);
		play(world, middle(path.getLast()), SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.8F + round * 0.2F);
		phase = round == ROUNDS - 1 ? Phase.HOME : Phase.ROOM;
		if (phase == Phase.ROOM) {
			tell(world, "room." + (round + 1), ChatFormatting.LIGHT_PURPLE);
		} else {
			dark();
		}
	}

	private static void furnish(ServerLevel world, int which) {
		Vec3 o = Vec3.atLowerCornerOf(origin());
		for (Piece f : HOUSE) {
			if (f.round == which) {
				Vec3 at = o.add(f.x, f.y, f.z);
				show(world, look(f.look), at, (float) f.wide, (float) f.tall, (float) f.deep);
				world.sendParticles(ParticleTypes.END_ROD, at.x + 0.5, at.y + 0.5, at.z + 0.5, 3, 0.4, 0.4, 0.4, 0.02);
			}
		}
	}

	/** Toute la maison, en couleurs. Il la regarde, puis il se tourne vers le clou. Et tout s'en va, sauf le clou. */
	private static void home(ServerLevel world) {
		Vec3 nail = Vec3.atBottomCenterOf(Hautaccord.spot("clou"));
		Vec3 table = middle(new int[] {3, 3});
		if (timer < 70) {
			gaze(table);
		} else {
			gaze(nail);
		}
		switch (timer) {
			case 20 -> tell(world, "home.1", ChatFormatting.LIGHT_PURPLE);
			case 90 -> {
				tell(world, "home.2", ChatFormatting.LIGHT_PURPLE);
				play(world, nail, SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.5F);
			}
			case 160 -> tell(world, "home.3", ChatFormatting.LIGHT_PURPLE);
			case 230 -> {
				tell(world, "home.4", ChatFormatting.LIGHT_PURPLE);
				here(world).forEach(p -> Quests.event(p, QuestStep.BY_HEART));
			}
			default -> { }
		}
		if (timer > 300 && timer % 2 == 0 && !SHOWN.isEmpty()) { // les couleurs s'en vont une par une
			Entity e = SHOWN.removeLast();
			world.sendParticles(ParticleTypes.WHITE_ASH, e.getX() + 0.5, e.getY() + 0.5, e.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
			MINE.remove(e);
			e.discard();
		}
		if (timer > 320 && SHOWN.isEmpty()) {
			rest(world);
		}
	}

	// ------------------------------------------------------------------ ce qu'on voit

	private static void walk(Vec3 to) {
		if (odilon == null) {
			return;
		}
		Vec3 way = to.subtract(odilon.position());
		if (way.horizontalDistanceSqr() > 1e-4) {
			face((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
		}
		odilon.setPos(to);
	}

	private static void gaze(Vec3 at) {
		if (odilon != null) {
			Vec3 way = at.subtract(odilon.position());
			face((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
		}
	}

	private static void face(float yaw) {
		odilon.setYRot(yaw);
		odilon.setYHeadRot(yaw);
		odilon.setYBodyRot(yaw);
	}

	private static void light(ServerLevel world, int i, boolean mine) {
		int[] tile = path.get(i);
		Vec3 at = middle(tile);
		Entity old = LIT.put(i, show(world, (mine ? Blocks.AMETHYST_BLOCK : Blocks.STAINED_GLASS.magenta()).defaultBlockState(), at.add(-0.92, 0.012, -0.92), 1.84F, 0.05F));
		SHOWN.remove(LIT.get(i));
		if (old != null) {
			MINE.remove(old);
			old.discard();
		}
		play(world, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.7F + 1.1F * i / path.size());
		world.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.2, at.z, 4, 0.5, 0.1, 0.5, 0.01);
	}

	private static void dark() {
		LIT.values().forEach(e -> {
			MINE.remove(e);
			e.discard();
		});
		LIT.clear();
	}

	private static Entity show(ServerLevel world, BlockState look, Vec3 at, float wide, float tall) {
		return show(world, look, at, wide, tall, wide);
	}

	private static Entity show(ServerLevel world, BlockState look, Vec3 at, float wide, float tall, float deep) {
		Display.BlockDisplay d = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, world);
		d.setBlockState(look);
		d.snapTo(at.x, at.y, at.z, 0, 0);
		d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(wide, tall, deep), new Quaternionf()));
		d.addTag(TAG);
		MINE.add(d);
		SHOWN.add(d);
		world.addFreshEntity(d);
		return d;
	}

	private static BlockState look(String s) {
		try {
			return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, "minecraft:" + s, false).blockState();
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalStateException(s, e);
		}
	}

	private static void play(ServerLevel world, Vec3 at, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
	}

	private static void tell(ServerLevel world, String key, ChatFormatting color) {
		here(world).forEach(p -> say(p, key, color));
	}

	private static void say(ServerPlayer p, String key, ChatFormatting color) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.byheart." + key).withStyle(color));
	}

	/** Le prochain carreau du chemin, ou null si ce n'est pas au joueur. Pour les essais. */
	public static @Nullable Vec3 next() {
		return phase == Phase.WALK ? middle(path.get(step + 1)) : null;
	}

	/** Pour les essais : combien de fois on s'est cogné, et combien de meubles heurtés se voient encore. */
	public static int bumps() {
		return bumps * 10 + BUMPED.size();
	}

	/** Pour les essais : la traversée en cours, de 0 à 2 ; -1 : la maison est vide. */
	public static int crossing() {
		return phase == Phase.REST ? -1 : round;
	}

	/** Pour les essais : tous les meubles du jeu se lisent-ils ? */
	public static int pieces() {
		HOUSE.forEach(f -> look(f.look));
		for (String s : CORNERS) {
			look(s);
		}
		return HOUSE.size();
	}
}
