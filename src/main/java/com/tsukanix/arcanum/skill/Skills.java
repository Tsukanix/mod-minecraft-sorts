package com.tsukanix.arcanum.skill;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.arena.Training;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.raid.Raids;

import io.netty.buffer.ByteBuf;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * Ce qu'un joueur a appris : l'expérience et les compétences de chaque arbre. Les noms inconnus (arbre d'une version plus récente) sont
 * gardés tels quels. Le client en reçoit une copie, seulement pour l'afficher.
 *
 * @param xp expérience par arbre
 * @param taken compétences prises, par arbre
 * @param kept mana gagnée avec les raids avant que les arbres existent : un ancien joueur ne perd rien
 * @param days dernier jour de jeu où un pouvoir « une fois par jour » a servi
 */
public record Skills(Map<String, Integer> xp, Map<String, Set<String>> taken, float kept, Map<String, Long> days) {
	/** Mana en plus par niveau global, jusqu'à {@link #FULL_LEVELS} ; ensuite, un point tous les {@link #SLOW_LEVELS} niveaux. */
	private static final int FULL_LEVELS = 40;
	private static final int SLOW_LEVELS = 4;
	private static final float MANA_OPTION = 3;
	/** Mana du début, et la plus haute possible. */
	public static final float FIRST_MANA = 60;
	public static final float MAX_MANA = 200;
	/** Avant les arbres, chacun des quatre premiers raids donnait dix de mana. */
	private static final float OLD_RAID_MANA = 10;
	private static final int OLD_RAIDS = 4;
	/** L'expérience gagnée est notée par paquets : un seul envoi au client pour plusieurs coups. */
	private static final int EVERY = 10;
	private static final long DAY = 24000;

	private static final Codec<Set<String>> NAMES = Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf);
	static final Codec<Skills> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("xp", Map.of()).forGetter(Skills::xp),
		Codec.unboundedMap(Codec.STRING, NAMES).optionalFieldOf("taken", Map.of()).forGetter(Skills::taken),
		Codec.FLOAT.optionalFieldOf("kept", 0F).forGetter(Skills::kept),
		Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("days", Map.of()).forGetter(Skills::days)).apply(i, Skills::new));
	private static final StreamCodec<ByteBuf, Set<String>> NAMES_SYNC = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.<ByteBuf, String>list()).map(Set::copyOf, List::copyOf);
	private static final StreamCodec<ByteBuf, Skills> SYNC = StreamCodec.composite(
		ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), s -> new HashMap<>(s.xp),
		ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, NAMES_SYNC), s -> new HashMap<>(s.taken),
		ByteBufCodecs.FLOAT, Skills::kept,
		(xp, taken, kept) -> new Skills(xp, taken, kept, Map.of()));

	private static final Skills NEW = new Skills(Map.of(), Map.of(), 0, Map.of());
	private static final AttachmentType<Skills> DATA = AttachmentRegistry.create(Arcanum.id("skills"),
		b -> b.persistent(CODEC).copyOnDeath().syncWith(SYNC.cast(), AttachmentSyncPredicate.targetOnly()));

	/** Expérience gagnée depuis le dernier envoi. */
	private static final Map<UUID, Map<Tree, Float>> PENDING = new HashMap<>();
	/** La dernière arme qui a servi : une victoire de raid va à son arbre. */
	private static final Map<UUID, Tree> LAST = new HashMap<>();

	/** Branche les paquets, l'envoi de l'expérience, et la mana gardée des anciens joueurs. */
	public static void init() {
		SkillNetwork.init();
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> keepOldMana(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			flush(handler.player);
			PENDING.remove(handler.player.getUUID());
			LAST.remove(handler.player.getUUID());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			PENDING.clear();
			LAST.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % EVERY == 3 && !PENDING.isEmpty()) {
				List.copyOf(server.getPlayerList().getPlayers()).forEach(Skills::flush);
			}
		});
	}

	/** Un joueur d'avant les arbres garde la mana que ses raids lui avaient donnée. */
	static void keepOldMana(ServerPlayer p) {
		if (!p.hasAttached(DATA)) {
			p.setAttached(DATA, new Skills(Map.of(), Map.of(), OLD_RAID_MANA * Math.min(OLD_RAIDS, Progress.of(p).raids().size()), Map.of()));
		}
	}

	/** Ce qu'il a appris ; marche aussi chez le client, pour son propre joueur. */
	public static Skills of(Player p) {
		return p.getAttachedOrElse(DATA, NEW);
	}

	/** Les arbres comptent partout, sauf entre joueurs et à l'entraînement : là, tout le monde est pareil. */
	public static boolean active(ServerPlayer p) {
		return !p.isSpectator() && !Colosseum.fights(p) && !Training.has(p) && (!ArenaMaps.is(p.level()) || Raids.of(p) != null);
	}

	/** Cette compétence agit-elle en ce moment ? */
	public static boolean has(ServerPlayer p, @Nullable Tree tree, Node node) {
		return tree != null && of(p).taken(tree).contains(node) && active(p);
	}

	// ------------------------------------------------------------------ niveaux et points

	/** Expérience dans cet arbre. */
	public int xp(Tree tree) {
		return xp.getOrDefault(tree.id(), 0);
	}

	/** Niveau de cet arbre, de 0 à {@link Tree#MAX_LEVEL}. */
	public int level(Tree tree) {
		return Tree.level(xp(tree));
	}

	/** Les compétences prises dans cet arbre. */
	public Set<Node> taken(Tree tree) {
		Set<Node> out = EnumSet.noneOf(Node.class);
		for (String id : taken.getOrDefault(tree.id(), Set.of())) {
			Node n = Node.byId(id);
			if (n != null) {
				out.add(n);
			}
		}
		return out;
	}

	/** Points à dépenser dans cet arbre. */
	public int points(Tree tree) {
		return Math.max(0, level(tree) - taken(tree).size()); // la commande d'essai en donne plus que de niveaux
	}

	/** Peut-on prendre cette compétence maintenant ? */
	public boolean canTake(Tree tree, Node node) {
		return points(tree) > 0 && node.open(tree, taken(tree));
	}

	/** Le niveau global : la somme de tous les arbres. */
	public int global() {
		int sum = 0;
		for (Tree t : Tree.values()) {
			sum += level(t);
		}
		return sum;
	}

	/** La mana maximale que donnent les arbres. Les options comptent toujours, quelle que soit l'arme en main. */
	public float mana() {
		int level = global();
		int options = 0;
		for (Tree t : Tree.values()) {
			Set<Node> have = taken(t);
			options += (have.contains(Node.LEFT_MANA) ? 1 : 0) + (have.contains(Node.RIGHT_MANA) ? 1 : 0);
		}
		float bonus = Math.min(level, FULL_LEVELS) + Math.max(0, level - FULL_LEVELS) / SLOW_LEVELS + MANA_OPTION * options;
		return Math.min(MAX_MANA, FIRST_MANA + Math.max(kept, bonus));
	}

	// ------------------------------------------------------------------ gagner et choisir

	/** Gagne de l'expérience dans cet arbre. Rien entre joueurs ni à l'entraînement. */
	public static void award(ServerPlayer p, @Nullable Tree tree, float amount) {
		if (tree == null || amount <= 0 || !active(p)) {
			return;
		}
		if (!tree.job()) {
			LAST.put(p.getUUID(), tree);
		}
		PENDING.computeIfAbsent(p.getUUID(), u -> new EnumMap<>(Tree.class)).merge(tree, amount, Float::sum);
	}

	/** L'arbre d'arme à récompenser après un raid : la dernière arme qui a servi, sinon celle qu'il connaît le mieux. */
	public static @Nullable Tree favourite(ServerPlayer p) {
		Tree last = LAST.get(p.getUUID());
		if (last != null) {
			return last;
		}
		Skills s = of(p);
		Tree best = null;
		for (Tree t : Tree.values()) {
			if (!t.job() && s.xp(t) > (best == null ? 0 : s.xp(best))) {
				best = t;
			}
		}
		return best != null ? best : Tree.ofWeapon(p.getMainHandItem());
	}

	/** Note l'expérience en attente et annonce les niveaux gagnés. */
	static void flush(ServerPlayer p) {
		Map<Tree, Float> gains = PENDING.remove(p.getUUID());
		if (gains == null) {
			return;
		}
		Skills now = of(p);
		Map<String, Integer> xp = new HashMap<>(now.xp);
		int most = Tree.total(Tree.MAX_LEVEL);
		Map<Tree, Float> rest = new EnumMap<>(Tree.class);
		gains.forEach((tree, amount) -> {
			int whole = (int) (float) amount;
			if (amount > whole) {
				rest.put(tree, amount - whole); // les petites parts s'ajoutent, elles ne se perdent pas
			}
			if (whole > 0) {
				xp.put(tree.id(), Math.min(most, now.xp(tree) + whole));
			}
		});
		if (!rest.isEmpty()) {
			PENDING.put(p.getUUID(), rest);
		}
		if (xp.equals(now.xp)) {
			return;
		}
		Skills next = new Skills(Map.copyOf(xp), now.taken, now.kept, now.days);
		p.setAttached(DATA, next);
		for (Tree t : gains.keySet()) {
			if (next.level(t) > now.level(t)) {
				p.sendSystemMessage(Component.translatable("message.arcanum.skill.level", t.title().copy().withStyle(ChatFormatting.GOLD), next.level(t), Component.keybind("key.arcanum.skills")).withStyle(ChatFormatting.AQUA));
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 0.8F);
			}
		}
		Mana.refreshMax(p);
	}

	/** Prend une compétence, si le serveur est d'accord. */
	public static boolean take(ServerPlayer p, Tree tree, Node node) {
		Skills now = of(p);
		if (!now.canTake(tree, node)) {
			return false;
		}
		Set<String> mine = new HashSet<>(now.taken.getOrDefault(tree.id(), Set.of()));
		mine.add(node.id());
		Map<String, Set<String>> all = new HashMap<>(now.taken);
		all.put(tree.id(), Set.copyOf(mine));
		p.setAttached(DATA, new Skills(now.xp, Map.copyOf(all), now.kept, now.days));
		Mana.refreshMax(p);
		return true;
	}

	/** Oublie tous les choix ; l'expérience reste, donc les points reviennent. */
	public static void forget(ServerPlayer p) {
		Skills now = of(p);
		p.setAttached(DATA, new Skills(now.xp, Map.of(), now.kept, now.days));
		Mana.refreshMax(p);
	}

	/** Donne l'expérience d'un niveau (commande de test). */
	public static void setLevel(ServerPlayer p, Tree tree, int level) {
		Skills now = of(p);
		Map<String, Integer> xp = new HashMap<>(now.xp);
		xp.put(tree.id(), Tree.total(Math.clamp(level, 0, Tree.MAX_LEVEL)));
		Map<String, Set<String>> taken = new HashMap<>(now.taken);
		taken.remove(tree.id());
		p.setAttached(DATA, new Skills(Map.copyOf(xp), Map.copyOf(taken), now.kept, now.days));
		Mana.refreshMax(p);
	}

	/** Tous les arbres au plus haut, toutes les compétences prises (commande d'essai). */
	public static void all(ServerPlayer p) {
		Map<String, Integer> xp = new HashMap<>();
		Map<String, Set<String>> taken = new HashMap<>();
		for (Tree t : Tree.values()) {
			xp.put(t.id(), Tree.total(Tree.MAX_LEVEL));
			taken.put(t.id(), Arrays.stream(Node.values()).filter(t::offers).map(Node::id).collect(Collectors.toUnmodifiableSet()));
		}
		Skills now = of(p);
		p.setAttached(DATA, new Skills(Map.copyOf(xp), Map.copyOf(taken), now.kept, now.days));
		Mana.refreshMax(p);
	}

	/** Comme s'il n'avait encore rien appris (commande d'essai). */
	public static void clear(ServerPlayer p) {
		PENDING.remove(p.getUUID());
		p.setAttached(DATA, NEW);
		Mana.refreshMax(p);
	}

	/** Un pouvoir « une fois par jour » : vrai s'il peut servir aujourd'hui, et il est alors noté comme servi. */
	public static boolean today(ServerPlayer p, String power) {
		Skills now = of(p);
		long day = p.level().getServer().overworld().getGameTime() / DAY;
		if (now.days.getOrDefault(power, -1L) == day) {
			return false;
		}
		Map<String, Long> days = new HashMap<>(now.days);
		days.put(power, day);
		p.setAttached(DATA, new Skills(now.xp, now.taken, now.kept, Map.copyOf(days)));
		return true;
	}
}
