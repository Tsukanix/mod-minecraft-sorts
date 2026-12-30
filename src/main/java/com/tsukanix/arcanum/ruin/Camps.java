package com.tsukanix.arcanum.ruin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Camp;
import com.tsukanix.arcanum.city.Lair;
import com.tsukanix.arcanum.city.Outpost;
import com.tsukanix.arcanum.creature.Heir;
import com.tsukanix.arcanum.creature.Heirs;
import com.tsukanix.arcanum.creature.Notaire;
import com.tsukanix.arcanum.infusion.Memories;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;

/**
 * La vie des camps des Héritiers : une garnison postée une seule fois, qui ne revient pas quand elle est vaincue, et un coffre qui donne à
 * chaque joueur un sort au hasard, une seule fois.
 */
public final class Camps {
	/** Les sorts des grands rêves : on ne les gagne qu'auprès de leur sage (docs/histoire/monde-actuel.md). Jamais dans un coffre d'ici. */
	public static final Set<String> STORY = Set.of("cosmic_goal", "stasis", "titan_drill", "world_tree", "cyclone", "star_sigils", "sky_whale", "stolen_moon", "stolen_sun", "spectral_colossus",
		"annihilation", "singularity");
	/** Chances de chaque tier, du plus petit au plus grand. */
	private static final int[] ODDS = {50, 35, 15};
	/** On poste la garnison un peu avant que le joueur arrive. */
	private static final int NEAR = 28;
	private static final int EVERY = 20;

	/** Pour chaque camp, combien d'Héritiers restent ; 0 : le camp est vaincu, pour toujours. */
	private static final AttachmentType<Map<String, Integer>> LEFT = AttachmentRegistry.create(Arcanum.id("camps"), b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)));
	private static final AttachmentType<Set<String>> OPENED = AttachmentRegistry.create(Arcanum.id("camps_opened"),
		b -> b.persistent(Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf)).copyOnDeath());

	/** Ajouté au nom d'un camp dans {@link #LEFT} : son chef est parti. */
	private static final String CHIEF = ".chief";
	/** Dans {@link #OPENED} : ce joueur a vu partir un Notaire. */
	private static final String RAIDED = "raided";
	/** Rayon où l'on reçoit la liste du chef battu. */
	private static final int TOGETHER = 48;

	private Camps() {
	}

	/** Branche les garnisons et les coffres. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % EVERY == 7 && Adventure.on(server)) {
				ServerLevel level = server.overworld();
				for (ServerPlayer p : level.players()) {
					if (!p.isSpectator()) {
						near(level, p);
					}
				}
			}
		});
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> player.isCreative() || level.isClientSide() || level.dimension() != Level.OVERWORLD || chest((ServerLevel) level, pos) == null);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || player.isSpectator() || level.dimension() != Level.OVERWORLD || !(player instanceof ServerPlayer p)) {
				return InteractionResult.PASS;
			}
			Lair camp = chest(p.level(), hit.getBlockPos());
			if (camp == null) {
				return InteractionResult.PASS;
			}
			if (hand == InteractionHand.MAIN_HAND) {
				open(p, camp);
			}
			return InteractionResult.SUCCESS_SERVER;
		});
	}

	private static @org.jspecify.annotations.Nullable Lair chest(ServerLevel level, BlockPos pos) {
		for (Camp c : Camp.values()) {
			if (c.holds(pos) && pos.equals(c.spot("coffre"))) {
				return c;
			}
		}
		Outpost.Found far = Outpost.at(level, pos);
		return far != null && pos.equals(far.spot("coffre")) ? far : null;
	}

	// ------------------------------------------------------------------ la garnison

	private static void near(ServerLevel level, ServerPlayer p) {
		for (Camp c : Camp.values()) {
			if (c.exists()) {
				near(level, p, c);
			}
		}
		Outpost.Found far = Outpost.at(level, p.blockPosition());
		if (far != null) {
			near(level, p, far);
		}
	}

	private static void near(ServerLevel level, ServerPlayer p, Lair c) {
		if (Math.hypot(p.getX() - c.x(), p.getZ() - c.z()) >= c.radius() + NEAR || posted(level, c.id())) {
			return;
		}
		Map<BlockPos, EntityType<? extends Heir>> posts = new HashMap<>();
		for (EntityType<? extends Heir> type : Heirs.all()) {
			String rank = EntityType.getKey(type).getPath() + "_";
			for (int i = 0; i < c.count(rank); i++) {
				posts.put(c.spot(rank + i), type);
			}
		}
		if (posts.keySet().stream().allMatch(level::isPositionEntityTicking)) {
			post(level, c.id(), new BlockPos(c.x(), c.spot("entree").getY(), c.z()), c.radius(), posts);
		}
	}

	/** Ce camp a-t-il déjà reçu sa garnison, vaincue ou non ? */
	static boolean posted(ServerLevel level, String camp) {
		return level.getServer().overworld().getAttachedOrElse(LEFT, Map.of()).containsKey(camp);
	}

	/** Combien d'Héritiers tiennent encore ce camp. */
	static int left(ServerLevel level, String camp) {
		return level.getServer().overworld().getAttachedOrElse(LEFT, Map.of()).getOrDefault(camp, 0);
	}

	private static void left(ServerLevel level, String camp, int n) {
		ServerLevel world = level.getServer().overworld();
		Map<String, Integer> all = new HashMap<>(world.getAttachedOrElse(LEFT, Map.of()));
		all.put(camp, n);
		world.setAttached(LEFT, Map.copyOf(all));
	}

	/** Pose chacun à son poste, une fois pour toutes. */
	static void post(ServerLevel level, String camp, BlockPos home, int radius, Map<BlockPos, EntityType<? extends Heir>> posts) {
		int n = 0;
		for (var e : posts.entrySet()) {
			Heir heir = e.getValue().spawn(level, e.getKey(), EntitySpawnReason.EVENT);
			if (heir != null) {
				heir.guard(camp, home, radius);
				if (heir instanceof Notaire) {
					heir.setCustomName(Component.translatable("entity.arcanum.notaire.siege"));
				}
				n++;
			}
		}
		left(level, camp, n);
	}

	/** Un des gardes de ce camp n'est plus là. Le dernier emporte la garnison avec lui. */
	public static void fell(ServerLevel level, String camp, Heir heir) {
		int n = Math.max(0, left(level, camp) - 1);
		left(level, camp, n);
		if (heir instanceof Notaire) {
			left(level, camp + CHIEF, 0);
			for (ServerPlayer p : level.players()) {
				if (p.distanceTo(heir) < TOGETHER && !raided(p)) {
					raid(p);
					p.getInventory().placeItemBackInInventory(list(), Prediction.SERVER_ONLY);
				}
			}
		}
		if (n > 0) {
			return;
		}
		for (ServerPlayer p : level.players()) {
			if (p.distanceTo(heir) < 64) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.heirs.empty").withStyle(ChatFormatting.GOLD));
			}
		}
	}

	/** Ce joueur a-t-il fouillé un quartier général ? */
	public static boolean raided(ServerPlayer p) {
		return p.getAttachedOrElse(OPENED, Set.of()).contains(RAIDED);
	}

	/** Les coffres de la secte lui redonnent un sort (commande d'essai). Les garnisons, elles, sont au monde. */
	public static void clear(ServerPlayer p) {
		p.removeAttached(OPENED);
	}

	private static void raid(ServerPlayer p) {
		Set<String> now = new HashSet<>(p.getAttachedOrElse(OPENED, Set.of()));
		now.add(RAIDED);
		p.setAttached(OPENED, Set.copyOf(now));
	}

	// ------------------------------------------------------------------ le coffre

	/** Les sorts qu'un coffre de la secte peut donner dans ce tier. */
	public static List<Spell> pool(int tier) {
		return SpellTiers.spells(tier).stream().filter(s -> !STORY.contains(s.id().getPath())).toList();
	}

	/** Un sort au hasard, de {@code least} à {@code least} + 2 ; de préférence un que le joueur ne connaît pas encore dans ce tier. */
	static Spell draw(RandomSource random, int least, List<Spell> known) {
		int roll = random.nextInt(100);
		int step = 0;
		while (roll >= ODDS[step]) {
			roll -= ODDS[step++];
		}
		List<Spell> all = pool(least + step);
		List<Spell> fresh = all.stream().filter(s -> !known.contains(s)).toList();
		List<Spell> from = fresh.isEmpty() ? all : fresh;
		return from.get(random.nextInt(from.size()));
	}

	/** Le plus petit tier que ce camp garde. */
	static int least(Lair camp) {
		return camp.headquarters() ? 2 : 1;
	}

	private static void open(ServerPlayer p, Lair camp) {
		Set<String> done = p.getAttachedOrElse(OPENED, Set.of());
		if (done.contains(camp.id())) {
			p.sendOverlayMessage(Component.translatable("message.arcanum.heirs.taken").withStyle(ChatFormatting.GRAY));
			return;
		}
		if (camp.headquarters()) {
			if (!posted(p.level(), camp.id() + CHIEF)) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.heirs.guarded").withStyle(ChatFormatting.RED));
				return;
			}
			raid(p); // arrivé après le départ du chef, on a quand même fouillé la maison
		}
		Set<String> now = new HashSet<>(p.getAttachedOrElse(OPENED, Set.of()));
		now.add(camp.id());
		if (now.add("rules")) { // le livre, dans le premier coffre qu'on ouvre
			p.getInventory().placeItemBackInInventory(rules(), Prediction.SERVER_ONLY);
		}
		p.setAttached(OPENED, Set.copyOf(now));
		Spell spell = draw(p.getRandom(), least(camp), Memories.spells(p));
		Memories.learn(p, spell);
		p.getInventory().placeItemBackInInventory(ModItems.staff(spell), Prediction.SERVER_ONLY);
		p.level().playSound(null, camp.spot("coffre"), SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1, 0.7F);
		p.sendSystemMessage(Component.translatable("message.arcanum.heirs.chest", ModItems.staff(spell).getHoverName()).withStyle(ChatFormatting.GOLD));
	}

	/** Le livre des trois règles. */
	static ItemStack rules() {
		return book("rules", List.of(Component.translatable("book.arcanum.heirs.rules.1")));
	}

	/** La liste du chef : les onze reliques, cochées, sauf la dernière. */
	static ItemStack list() {
		MutableComponent page = Component.empty();
		for (Item relic : new Item[] {Relics.RIBBON, Relics.KEYSTONE, Relics.TONGS, Relics.SEED, Relics.MOUTH, Relics.FEATHER, Relics.KEY, Relics.LID, Relics.LINK, Relics.PAGE}) {
			page.append(Component.translatable("book.arcanum.heirs.list.done", Component.translatable(relic.getDescriptionId()))).append("\n");
		}
		return book("list", List.of(page.append("\n").append(Component.translatable("book.arcanum.heirs.list.last"))));
	}

	/** Un livre écrit, dont les mots viennent des fichiers de langue. */
	private static ItemStack book(String key, List<MutableComponent> pages) {
		ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
		List<Filterable<Component>> text = new ArrayList<>();
		pages.forEach(page -> text.add(Filterable.passThrough(page)));
		stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(""), "?", 0, text, true));
		stack.set(DataComponents.CUSTOM_NAME, Component.translatable("book.arcanum.heirs." + key).withStyle(s -> s.withItalic(false)));
		return stack;
	}
}
