package com.tsukanix.arcanum.progress;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.block.RechargeTable;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.raid.Raids;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Les gens de Hautaccord (docs/HISTOIRE.md) : Maud, Tibalt, Anselme et la passante. En mode aventure, ils se tiennent autour du point
 * d'apparition du monde : la place de la métropole si le Royaume médiéval est actif. Un clic droit ouvre leur fenêtre de dialogue.
 *
 * <p>Ce sont des mannequins du jeu, avec nos textures : rien à dessiner en plus. Ils sont reposés s'il en manque un, et jamais en double.
 */
public final class Townsfolk {
	public enum Who {
		MAUD(4, 5), TIBALT(-6, 4), ANSELME(6, -5), PASSANTE(-3, -17), ORSANE, TAULE, BASILE, GERSENDE, GARANCE, ISAUT, AMBROISE, FIRMIN, ISARDE, FERREOL, COLOMBE, URSULE, ODILON;

		final int x;
		final int z;
		/** N'existe qu'à Hautaccord, à la place qui porte son nom. Les autres se posent aussi autour du point d'apparition d'un monde sans ville. */
		final boolean cityOnly;

		Who() {
			x = z = 0;
			cityOnly = true;
		}

		Who(int x, int z) {
			this.x = x;
			this.z = z;
			cityOnly = false;
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		/** N'existe-t-il qu'à Hautaccord ? */
		public boolean cityOnly() {
			return cityOnly;
		}
	}

	private static final String TAG = "arcanum.townsfolk";
	/** On les pose, et on les cherche, dans ce rayon autour du point d'apparition. */
	private static final int NEAR = 48;
	/** Rayon où l'on cherche la rue. */
	private static final int STREET = 24;
	private static final int WIDTH = 300;
	/** Ceux qui ont quitté leur place un moment : un visiteur joue leur rôle. */
	private static final Set<Who> AWAY = java.util.EnumSet.noneOf(Who.class);

	private Townsfolk() {
	}

	static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> AWAY.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 == 0 && Adventure.on(server)) {
				tick(server);
			}
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!(entity instanceof Mannequin m) || !m.entityTags().contains(TAG)) {
				return InteractionResult.PASS;
			}
			if (hand == InteractionHand.MAIN_HAND && !m.isInvisible() && player instanceof ServerPlayer p) {
				Who who = who(m);
				if (who != null) {
					talk(p, who, m);
				}
			}
			return InteractionResult.SUCCESS;
		});
	}

	private static @Nullable Who who(Entity e) {
		for (Who w : Who.values()) {
			if (e.entityTags().contains(TAG + "." + w.id())) {
				return w;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ les poser, les tourner vers les gens

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (Hautaccord.exists()) {
			city(level, server.getTickCount() % 100 == 0);
			return;
		}
		BlockPos home = level.getRespawnData().pos();
		Vec3 center = Vec3.atBottomCenterOf(home);
		List<ServerPlayer> near = level.players().stream().filter(p -> p.position().distanceTo(center) < NEAR + 16).toList();
		if (near.isEmpty()) {
			return;
		}
		if (server.getTickCount() % 100 == 0) {
			settle(level, home);
		}
		for (Mannequin m : all(level, home)) {
			face(level, m, near);
		}
	}

	/** À Hautaccord, chacun a sa place : on ne s'occupe que de ceux qui ont un joueur près d'eux. */
	private static void city(ServerLevel level, boolean settle) {
		for (Who w : Who.values()) {
			if (AWAY.contains(w)) {
				continue;
			}
			BlockPos at = Hautaccord.spot(w.id());
			List<ServerPlayer> near = level.players().stream().filter(p -> p.distanceToSqr(Vec3.atBottomCenterOf(at)) < NEAR * NEAR).toList();
			if (near.isEmpty() || !level.isLoaded(at) || !level.areEntitiesLoaded(ChunkPos.pack(at))) { // le tronçon peut être là avant ses habitants
				continue;
			}
			List<Mannequin> here = level.getEntitiesOfClass(Mannequin.class, new AABB(at).inflate(4), m -> who(m) == w);
			here.stream().skip(1).forEach(Entity::discard);
			if (!here.isEmpty()) {
				face(level, here.getFirst(), near);
			} else if (settle && (w != Who.PASSANTE || near.stream().allMatch(p -> freed(p) || p.distanceToSqr(Vec3.atBottomCenterOf(at)) > 12 * 12))) {
				place(level, w, at); // la passante ne réapparaît pas sous le nez de celui qui l'a fait fuir
			}
		}
	}

	/** Tous ceux qui sont là. */
	public static List<Mannequin> all(ServerLevel level, BlockPos home) {
		return level.getEntitiesOfClass(Mannequin.class, new AABB(home).inflate(NEAR), m -> m.entityTags().contains(TAG));
	}

	/** Pose ceux qui manquent, retire les doubles. Rend le nombre de personnages présents. */
	public static int settle(ServerLevel level, BlockPos home) {
		List<Mannequin> here = new ArrayList<>(all(level, home));
		int n = 0;
		List<BlockPos> street = null; // cherchée seulement s'il manque quelqu'un
		for (Who w : Who.values()) {
			if (w.cityOnly) {
				continue;
			}
			List<Mannequin> same = here.stream().filter(m -> who(m) == w).toList();
			same.stream().skip(1).forEach(Entity::discard);
			if (!same.isEmpty()) {
				n++;
				continue;
			}
			if (street == null) {
				street = street(level, home);
			}
			BlockPos want = home.offset(w.x, 0, w.z);
			BlockPos at = street.stream().filter(p -> all(level, home).stream().noneMatch(m -> m.distanceToSqr(Vec3.atBottomCenterOf(p)) < 9))
				.min(Comparator.comparingDouble(p -> p.distSqr(want))).orElseGet(() -> spot(level, want));
			if (at != null && place(level, w, at)) {
				n++;
			}
		}
		return n;
	}

	/**
	 * La rue : parmi tout ce qui touche le ciel autour du point d'apparition, la plus grande étendue d'un seul tenant à pied. Un toit, le
	 * haut d'une fontaine ou une cour fermée sont plus petits ; l'intérieur des maisons ne touche pas le ciel. Vide si rien ne s'y prête.
	 */
	public static List<BlockPos> street(ServerLevel level, BlockPos home) {
		Set<BlockPos> seen = new HashSet<>();
		List<BlockPos> best = List.of();
		for (BlockPos c : BlockPos.betweenClosed(home.offset(-STREET, 0, -STREET), home.offset(STREET, 0, STREET))) {
			BlockPos top = level.isLoaded(c) ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, c) : null;
			if (top == null || Math.abs(top.getY() - home.getY()) > STREET || !stand(level, top) || !seen.add(top)) {
				continue;
			}
			List<BlockPos> open = new ArrayList<>();
			ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(top));
			while (!next.isEmpty()) {
				BlockPos p = next.poll();
				if (level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, p).getY() <= p.getY() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
					open.add(p);
				}
				for (Direction d : Direction.Plane.HORIZONTAL) {
					for (int y = 1; y >= -1; y--) {
						BlockPos q = p.relative(d).above(y);
						if (Math.abs(q.getX() - home.getX()) <= STREET && Math.abs(q.getZ() - home.getZ()) <= STREET && level.isLoaded(q) && stand(level, q)
							&& (y == 0 || free(level, (y > 0 ? p : q).above(2))) && seen.add(q)) {
							next.add(q);
						}
					}
				}
			}
			if (open.size() > best.size()) {
				best = open;
			}
		}
		return best;
	}

	private static boolean stand(ServerLevel level, BlockPos p) {
		return free(level, p) && free(level, p.above()) && !free(level, p.below()) && level.getFluidState(p.below()).isEmpty();
	}

	/** Faute de rue, la place libre la plus proche : un sol plein, deux blocs d'air, pas de liquide. Ne charge jamais de tronçon. */
	private static @Nullable BlockPos spot(ServerLevel level, BlockPos around) {
		for (int r = 0; r <= 9; r++) {
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					if (Math.max(Math.abs(x), Math.abs(z)) != r || !level.isLoaded(around.offset(x, 0, z))) {
						continue;
					}
					for (int y = 0; y <= 8; y = y > 0 ? -y : 1 - y) {
						BlockPos p = around.offset(x, y, z);
						if (free(level, p) && free(level, p.above()) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
							return p;
						}
					}
				}
			}
		}
		return null;
	}

	private static boolean free(ServerLevel level, BlockPos p) {
		return level.getFluidState(p).isEmpty() && level.getBlockState(p).getCollisionShape(level, p).isEmpty();
	}

	/** Cet habitant s'en va de sa place, ou y revient. */
	public static void away(ServerLevel level, Who who, boolean gone) {
		if (gone) {
			AWAY.add(who);
			level.getEntitiesOfClass(Mannequin.class, new AABB(Hautaccord.spot(who.id())).inflate(4), m -> who(m) == who).forEach(Entity::discard);
		} else if (AWAY.remove(who)) {
			place(level, who, Hautaccord.spot(who.id()));
		}
	}

	/** Un habitant en visite ailleurs dans la ville : il ne parle pas, il marche où on le mène. */
	public static @org.jspecify.annotations.Nullable Entity visitor(ServerLevel level, Who who, Vec3 at, String mark) {
		if (!place(level, who, BlockPos.containing(at), mark)) {
			return null;
		}
		return level.getEntitiesOfClass(Mannequin.class, new AABB(at, at).inflate(2), m -> m.entityTags().contains(mark)).stream().findFirst().orElse(null);
	}

	/** Efface un habitant de la vue, son nom avec, ou le rend. Il reste à sa place. */
	public static void hide(ServerLevel level, Who who, Vec3 at, boolean hidden) {
		for (Mannequin m : level.getEntitiesOfClass(Mannequin.class, new AABB(at, at).inflate(4), m -> who(m) == who)) {
			m.setInvisible(hidden);
			m.setCustomNameVisible(!hidden);
		}
	}

	private static boolean place(ServerLevel level, Who who, BlockPos at) {
		return place(level, who, at, TAG);
	}

	private static boolean place(ServerLevel level, Who who, BlockPos at, String mark) {
		CompoundTag tag = new CompoundTag();
		CompoundTag profile = new CompoundTag();
		profile.putString("texture", Arcanum.id("entity/npc/" + who.id()).toString());
		profile.putString("model", who == Who.MAUD || who == Who.PASSANTE || who == Who.ORSANE || who == Who.ISAUT || who == Who.ISARDE || who == Who.COLOMBE ? "slim" : "wide");
		tag.put("profile", profile);
		tag.putBoolean("immovable", true);
		tag.putBoolean("hide_description", true);
		tag.putBoolean("Invulnerable", true);
		tag.putBoolean("Silent", true);
		ListTag tags = new ListTag();
		tags.add(StringTag.valueOf(mark));
		if (mark.equals(TAG)) {
			tags.add(StringTag.valueOf(TAG + "." + who.id()));
		}
		tag.put("Tags", tags);
		Entity e = EntityType.loadEntityRecursive(EntityTypes.MANNEQUIN, tag, level, EntitySpawnReason.EVENT, x -> {
			x.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
			return x;
		});
		if (e == null) {
			return false;
		}
		if (who != Who.PASSANTE && mark.equals(TAG)) {
			e.setCustomName(Component.translatable("npc.arcanum." + who.id() + ".tag").withStyle(ChatFormatting.GOLD));
			e.setCustomNameVisible(true);
		}
		return level.addFreshEntity(e);
	}

	/** Chacun regarde le joueur le plus proche ; la passante, elle, tourne le dos et s'efface quand on approche, jusqu'à la fin de l'histoire. */
	private static void face(ServerLevel level, Mannequin m, List<ServerPlayer> near) {
		ServerPlayer p = near.stream().min(Comparator.comparingDouble(q -> q.distanceToSqr(m))).orElseThrow();
		double d = p.distanceTo(m);
		boolean stranger = who(m) == Who.PASSANTE && !freed(p);
		if (stranger && d < 7) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, 0xBFE4FF, 1.2F), m.getX(), m.getY() + 1, m.getZ(), 30, 0.3, 0.7, 0.3, 0.03);
			level.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1, 0.6F);
			m.discard();
			return;
		}
		if (d > 14 && !stranger) {
			return;
		}
		Vec3 to = p.getEyePosition().subtract(m.getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)) + (stranger ? 180 : 0);
		m.setYRot(yaw);
		m.setYHeadRot(yaw);
		m.setYBodyRot(yaw);
		m.setXRot(stranger ? 0 : (float) Math.clamp(-Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))), -30, 30));
	}

	/** Le Général a posé son casque : Ysaure est libre. */
	private static boolean freed(ServerPlayer p) {
		return Progress.of(p).raids().contains("battlefield");
	}

	// ------------------------------------------------------------------ parler

	private static Component name(Who who, boolean freed) {
		return Component.translatable("npc.arcanum." + (freed ? "ysaure" : who.id())).withStyle(ChatFormatting.GOLD);
	}

	private static void talk(ServerPlayer p, Who who, Mannequin m) {
		if (who == Who.PASSANTE && !freed(p)) {
			return;
		}
		p.level().playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 0.7F, 1.1F);
		p.openDialog(Holder.direct(dialog(p, who)));
		Quests.talked(p, who);
	}

	/** La fenêtre de ce personnage, pour ce joueur : ce qu'il dit dépend des gardiens déjà vaincus. */
	public static Dialog dialog(ServerPlayer p, Who who) {
		List<ActionButton> topics = new ArrayList<>();
		String key = "npc.arcanum." + (who == Who.PASSANTE ? "ysaure" : who.id());
		switch (who) {
			case MAUD -> {
				for (String t : List.of("tiers", "defense", "table", "armour")) {
					topics.add(topic(key, t, Component.translatable(key + "." + t)));
				}
				gift(p, "maud", new ItemStack(RechargeTable.SMALL), new ItemStack(Tomes.tome(1)));
			}
			case TIBALT -> {
				topics.add(topic(key, "next", GuardianCompass.next(p.level(), p)));
				again(p, "tibalt", QuestStep.PAGE, Tomes.tome(11));
				again(p, "tibalt", QuestStep.PLANT, Relics.SEED);
				topics.add(topic(key, "seal", Component.translatable(key + ".seal")));
				topics.add(topic(key, "arena", Component.translatable(key + ".arena")));
			}
			case ANSELME -> {
				String next = GuardianCompass.nextRaid(p);
				topics.add(topic(key, "hint", next == null ? Component.translatable(key + ".hint.done")
					: Component.translatable("raid.arcanum.name." + next).withStyle(ChatFormatting.GOLD).append("\n\n").append(Component.translatable(key + ".hint." + next).withStyle(ChatFormatting.WHITE))));
				topics.add(topic(key, "page", Component.translatable(key + ".page")));
				if (Quests.current(p) == QuestStep.DEAD_TOWER) {
					topics.add(topic(key, "tower", Component.translatable(key + ".tower")));
				} else if (Quests.current(p) == QuestStep.HEADQUARTERS) {
					topics.add(topic(key, "heirs", Component.translatable(key + ".heirs")));
				}
				if (!Hautaccord.exists()) {
					topics.add(untangle()); // un monde sans ville n'a pas d'Odilon
				}
				gift(p, "anselme", new ItemStack(Tomes.tome(2)), new ItemStack(Tomes.tome(3)));
				again(p, "anselme", QuestStep.ACCORD, Tomes.tome(2));
			}
			case ORSANE -> {
				if (!Quests.passed(p, QuestStep.HEARTH)) {
					topics.add(topic(key, "hearth", Component.translatable(key + ".hearth")));
				} else if (Ruin.FAUCONNIERS.exists()) {
					topics.add(topic(key, "falcons", Component.translatable(key + ".falcons")));
				}
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "fire", Component.translatable(key + ".fire")));
			}
			case TAULE -> {
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "falcon", Component.translatable(key + ".falcon")));
			}
			case BASILE -> {
				if (!Quests.passed(p, QuestStep.LAST_ROUND)) {
					topics.add(topic(key, "round", Component.translatable(key + ".round")));
				} else if (Ruin.LAMES.exists()) {
					topics.add(topic(key, "blades", Component.translatable(key + ".blades")));
				}
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "score", Component.translatable(key + ".score")));
			}
			case GERSENDE -> {
				if (!Quests.passed(p, QuestStep.NICHE)) {
					topics.add(topic(key, "niche", Component.translatable(key + ".niche")));
				} else if (Ruin.MACONS.exists()) {
					topics.add(topic(key, "kings", Component.translatable(key + ".kings")));
				}
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "rod", Component.translatable(key + ".rod")));
			}
			case GARANCE -> {
				if (!Quests.passed(p, QuestStep.BRANCH)) {
					topics.add(topic(key, "tree", Component.translatable(key + ".tree")));
				} else if (Ruin.PUISATIERS.exists()) {
					topics.add(topic(key, "diggers", Component.translatable(key + ".diggers")));
				}
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "basket", Component.translatable(key + ".basket")));
			}
			case ISAUT -> {
				if (!Quests.passed(p, QuestStep.MAIL)) {
					topics.add(topic(key, "mail", Component.translatable(key + ".mail_round")));
				} else if (Ruin.CAVALIERS.exists()) {
					topics.add(topic(key, "riders", Component.translatable(key + ".riders")));
				}
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "ground", Component.translatable(key + ".ground")));
			}
			case AMBROISE -> {
				if (!Quests.passed(p, QuestStep.VIGIL)) {
					topics.add(topic(key, "chairs", Component.translatable(key + ".chairs")));
				} else if (Ruin.HORLOGERS.exists()) {
					topics.add(topic(key, "clocks", Component.translatable(key + ".clocks")));
				}
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "sleep", Component.translatable(key + ".sleep")));
			}
			case ISARDE -> {
				topics.add(topic(key, "seen", Component.translatable(key + ".seen")));
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "night", Component.translatable(key + ".night")));
				if (Quests.passed(p, QuestStep.HORIZON) && Ruin.VIGIES.exists()) {
					topics.add(topic(key, "wall", Component.translatable(key + ".wall")));
				}
			}
			case FIRMIN -> {
				if (!Quests.passed(p, QuestStep.HIGH_TIDE)) {
					topics.add(topic(key, "goods", Component.translatable(key + ".goods")));
				} else if (Ruin.ECLUSIERS.exists()) {
					topics.add(topic(key, "locks", Component.translatable(key + ".locks")));
				}
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "late", Component.translatable(key + ".late")));
			}
			case FERREOL -> {
				if (!Quests.passed(p, QuestStep.SEESAW)) {
					topics.add(topic(key, "toy", Component.translatable(key + ".toy")));
				} else if (Ruin.GEOMETRES.exists()) {
					topics.add(topic(key, "cut", Component.translatable(key + ".cut")));
				}
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "size", Component.translatable(key + ".size")));
			}
			case COLOMBE -> {
				topics.add(topic(key, "note", Component.translatable(key + ".note")));
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				if (!Quests.passed(p, QuestStep.FORGOTTEN)) {
					topics.add(topic(key, "you", Component.translatable(key + ".you")));
				} else if (Ruin.JUGES.exists()) {
					topics.add(topic(key, "judges", Component.translatable(key + ".judges")));
				}
			}
			case URSULE -> {
				if (!Quests.passed(p, QuestStep.MORTAR)) {
					topics.add(topic(key, "gun", Component.translatable(key + ".gun")));
				} else if (Ruin.CHORISTES.exists()) {
					topics.add(topic(key, "choir", Component.translatable(key + ".choir")));
				}
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "sleep", Component.translatable(key + ".sleep")));
			}
			case ODILON -> {
				if (!Quests.passed(p, QuestStep.BY_HEART)) {
					topics.add(topic(key, "house", Component.translatable(key + ".house")));
				} else if (Ruin.PORTEURS.exists()) {
					topics.add(topic(key, "light", Component.translatable(key + ".light")));
				}
				topics.add(topic(key, "world", Component.translatable(key + ".world")));
				topics.add(topic(key, "knot", Component.translatable(key + ".knot")));
				topics.add(untangle());
			}
			case PASSANTE -> topics.add(topic(key, "after", Component.translatable(key + ".after")));
		}
		int won = Progress.of(p).raids().size();
		String mood = who == Who.PASSANTE ? "" : who.cityOnly ? Quests.mood(p, who) : won == 0 ? ".hello" : won < Raids.ids().size() ? ".again" : ".end";
		return window(name(who, who == Who.PASSANTE), Component.translatable(who == Who.PASSANTE ? key + ".hello" : key + mood), topics);
	}

	/** Oublier ses compétences pour choisir autrement, après avoir demandé si l'on est sûr. */
	private static ActionButton untangle() {
		Component ask = Component.translatable("npc.arcanum.untangle.ask");
		return open(ask, window(ask, Component.translatable("npc.arcanum.untangle"), List.of(
			button(Component.translatable("npc.arcanum.untangle.yes"), new ClickEvent.RunCommand("arcanum skills forget")))));
	}

	/** Celui qui fait oublier : Odilon à Hautaccord, Anselme dans un monde sans ville. */
	public static boolean untangler(ServerPlayer p, double range) {
		Who keeper = Hautaccord.exists() ? Who.ODILON : Who.ANSELME;
		return !p.level().getEntitiesOfClass(Mannequin.class, p.getBoundingBox().inflate(range), m -> who(m) == keeper).isEmpty();
	}

	private static ActionButton topic(String key, String topic, Component answer) {
		return topic(Component.translatable(key + "." + topic + ".ask"), answer);
	}

	/** Un bouton qui ouvre une fenêtre avec ce texte. */
	public static ActionButton topic(Component ask, Component answer) {
		return open(ask, window(ask, answer, List.of()));
	}

	/** Un bouton qui ouvre cette fenêtre. */
	public static ActionButton open(Component label, Dialog next) {
		return button(label, new ClickEvent.ShowDialog(Holder.direct(next)));
	}

	/** Un bouton qui lance cette commande du mod. */
	public static ActionButton command(Component label, String command) {
		return button(label, new ClickEvent.RunCommand(command));
	}

	private static ActionButton button(Component label, @Nullable ClickEvent click) {
		return new ActionButton(new CommonButtonData(label, 220), Optional.ofNullable(click).map(StaticAction::new));
	}

	/** Une fenêtre : un titre, un texte, des boutons, et « Au revoir ». */
	public static Dialog window(Component title, Component text, List<ActionButton> topics) {
		var common = new CommonDialogData(title, Optional.empty(), true, false, DialogAction.CLOSE, List.of(new PlainMessage(text, WIDTH)), List.of());
		ActionButton bye = button(Component.translatable("npc.arcanum.bye"), null);
		return topics.isEmpty() ? new NoticeDialog(common, bye) : new MultiActionDialog(common, topics, Optional.of(bye), 1);
	}

	/** Cet objet est la clé de l'étape en cours, et le joueur ne l'a pas : on le lui redonne. Perdu, il fermerait l'histoire. */
	private static void again(ServerPlayer p, String from, QuestStep step, Item key) {
		if (Quests.current(p) == step && !p.getInventory().contains(s -> s.is(key))) {
			give(p, from, new ItemStack(key));
		}
	}

	/** Un cadeau, une seule fois par joueur. */
	private static void gift(ServerPlayer p, String from, ItemStack... items) {
		if (p.addTag(TAG + ".gift." + from)) {
			give(p, from, items);
		}
	}

	private static void give(ServerPlayer p, String from, ItemStack... items) {
		for (ItemStack item : items) {
			p.sendSystemMessage(Component.translatable("npc.arcanum.gift", Component.translatable("npc.arcanum." + from + ".tag"), Component.translatable(item.getItem().getDescriptionId())).withStyle(ChatFormatting.GREEN));
			if (!p.getInventory().add(item)) {
				p.spawnAtLocation(p.level(), item);
			}
		}
	}
}
