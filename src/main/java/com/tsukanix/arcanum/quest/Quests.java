package com.tsukanix.arcanum.quest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.city.Camp;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.map.Followed;
import com.tsukanix.arcanum.map.QuestPlaces;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.GuardianCompass;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.progress.Tomes;
import com.tsukanix.arcanum.progress.Townsfolk;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * La quête principale, en mode aventure. Chacun a sa progression, gardée avec lui ; quand quelqu'un franchit une étape, ceux qui en
 * sont à la même étape tout près de lui avancent aussi. Le journal s'ouvre avec le grimoire et ne montre qu'une étape à la fois.
 */
public final class Quests {
	/** On regarde l'état des joueurs une fois par seconde. */
	private static final int EVERY = 20;
	/** Rayon où l'on avance ensemble, en blocs. */
	public static final int TOGETHER = 48;

	private static final AttachmentType<Set<String>> DONE = AttachmentRegistry.create(Arcanum.id("quests"),
		b -> b.persistent(Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf)).copyOnDeath());

	/** Dans la même liste que les étapes : les quartiers où l'on est déjà entré. */
	private static final String VISITED = "visited.";

	private Quests() {
	}

	/** Branche la vérification des étapes que l'état du joueur valide. */
	public static void init() {
		ColdHearth.init();
		LastRound.init();
		SmallWall.init();
		SlowBranch.init();
		LastSeed.init();
		WindMail.init();
		LastVigil.init();
		HighTide.init();
		Horizon.init();
		GiantSeesaw.init();
		FadingPage.init();
		GardenMortar.init();
		ByHeart.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % EVERY == 0 && Adventure.on(server)) {
				List.copyOf(server.getPlayerList().getPlayers()).forEach(Quests::check);
			}
		});
	}

	private static Set<String> done(ServerPlayer p) {
		return p.getAttachedOrElse(DONE, Set.of());
	}

	/** L'étape en cours : la première qui n'est pas franchie. Null quand toute l'histoire est vécue. */
	public static @Nullable QuestStep current(ServerPlayer p) {
		return current(p, QuestStep.Line.MAIN);
	}

	/** L'étape en cours dans cette suite. */
	public static @Nullable QuestStep current(ServerPlayer p, QuestStep.Line line) {
		return current(done(p), line, QuestStep::here);
	}

	/** La première étape à vivre. Une étape ajoutée au jeu derrière un joueur, avant une qu'il a déjà franchie, ne le ramène pas en arrière. */
	static @Nullable QuestStep current(Set<String> done, QuestStep.Line line, Predicate<QuestStep> here) {
		QuestStep first = null;
		for (QuestStep s : QuestStep.values()) {
			if (s.line() == line && done.contains(s.id())) {
				first = null;
			} else if (first == null && s.line() == line && here.test(s)) {
				first = s;
			}
		}
		return first;
	}

	/** Franchit toutes les étapes déjà remplies. Jamais dans une arène : le bâton y est prêté. */
	public static void check(ServerPlayer p) {
		if (ArenaMaps.is(p.level())) {
			return;
		}
		String quarter = Hautaccord.nameless(p) ? QuestStep.Line.NOM.id() : Hautaccord.quarter(p);
		for (QuestStep.Line line : QuestStep.Line.values()) {
			if (line.id().equals(quarter) && !open(p, line)) {
				Set<String> done = new HashSet<>(done(p));
				done.add(VISITED + quarter);
				p.setAttached(DONE, Set.copyOf(done));
			}
			QuestStep now = open(p, line) ? current(p, line) : null;
			while (now != null && now.met(p)) {
				finish(p, now);
				now = current(p, line);
			}
		}
	}

	/** Cette suite a-t-elle commencé pour ce joueur ? */
	public static boolean started(ServerPlayer p, QuestStep.Line line) {
		return open(p, line);
	}

	/** Cette suite a-t-elle commencé ? Celle d'un quartier s'ouvre quand on y entre. */
	private static boolean open(ServerPlayer p, QuestStep.Line line) {
		return line == QuestStep.Line.MAIN || Hautaccord.exists() && done(p).contains(VISITED + line.id());
	}

	/** Ce joueur a-t-il franchi cette étape ? */
	public static boolean passed(ServerPlayer p, QuestStep step) {
		return done(p).contains(step.id());
	}

	/** Ce que dit un habitant d'un quartier en ouvrant la bouche : cela change avec la quête de son quartier. */
	public static String mood(ServerPlayer p, Townsfolk.Who who) {
		return switch (who) {
			case ORSANE -> passed(p, QuestStep.TELL) ? ".end" : passed(p, QuestStep.NEST) ? ".nest" : passed(p, QuestStep.HEARTH) ? ".lit" : passed(p, QuestStep.ORSANE) ? ".cold" : ".hello";
			case BASILE -> passed(p, QuestStep.SCORE) ? ".end" : passed(p, QuestStep.OATH) ? ".oath" : passed(p, QuestStep.LAST_ROUND) ? ".heard" : passed(p, QuestStep.BASILE) ? ".point" : ".hello";
			case GERSENDE -> passed(p, QuestStep.WHISTLE) ? ".end" : passed(p, QuestStep.ORDER) ? ".order" : passed(p, QuestStep.NICHE) ? ".light" : passed(p, QuestStep.GERSENDE) ? ".knock" : ".hello";
			case GARANCE -> passed(p, QuestStep.SEED) ? ".end" : passed(p, QuestStep.WELL) ? ".well" : passed(p, QuestStep.BRANCH) ? ".bloom" : passed(p, QuestStep.GARANCE) ? ".wait" : ".hello";
			case ISAUT -> passed(p, QuestStep.LETTER) ? ".end" : passed(p, QuestStep.RELAY) ? ".relay" : passed(p, QuestStep.MAIL) ? ".mail" : passed(p, QuestStep.ISAUT) ? ".wait" : ".hello";
			case AMBROISE -> passed(p, QuestStep.TOMORROW) ? ".end" : passed(p, QuestStep.SLOW_TOWN) ? ".cup" : passed(p, QuestStep.VIGIL) ? ".seated" : passed(p, QuestStep.AMBROISE) ? ".wait" : ".hello";
			case FIRMIN -> passed(p, QuestStep.TABLE) ? ".end" : passed(p, QuestStep.HARBOUR) ? ".harbour" : passed(p, QuestStep.HIGH_TIDE) ? ".answer" : passed(p, QuestStep.FIRMIN) ? ".wait" : ".hello";
			case ISARDE -> passed(p, QuestStep.WAGON) ? ".end" : passed(p, QuestStep.VIGIES) ? ".vigies" : passed(p, QuestStep.HORIZON) ? ".answer" : passed(p, QuestStep.ISARDE) ? ".wait" : ".hello";
			case FERREOL -> passed(p, QuestStep.HALF_RULER) ? ".end" : passed(p, QuestStep.SLICED_FORT) ? ".ruler" : passed(p, QuestStep.SEESAW) ? ".knocked" : passed(p, QuestStep.FERREOL) ? ".wait" : ".hello";
			case COLOMBE -> passed(p, QuestStep.ERASER) ? ".end" : passed(p, QuestStep.COURT) ? ".court" : passed(p, QuestStep.FORGOTTEN) ? ".answer" : passed(p, QuestStep.COLOMBE) ? ".wait" : ".hello";
			case URSULE -> passed(p, QuestStep.CHILD_SCORE) ? ".end" : passed(p, QuestStep.OPERA) ? ".score" : passed(p, QuestStep.MORTAR) ? ".petals" : passed(p, QuestStep.URSULE) ? ".wait" : ".hello";
			case ODILON -> passed(p, QuestStep.SMOKED_GLASSES) ? ".end" : passed(p, QuestStep.WHITE_TOWN) ? ".glasses" : passed(p, QuestStep.BY_HEART) ? ".bowls" : passed(p, QuestStep.ODILON) ? ".wait" : ".hello";
			default -> passed(p, QuestStep.HEARTH) ? ".again" : ".hello";
		};
	}

	/** Le joueur parle à quelqu'un. */
	public static void talked(ServerPlayer p, Townsfolk.Who who) {
		switch (who) {
			case MAUD -> event(p, QuestStep.MAUD);
			case ANSELME -> event(p, QuestStep.ANSELME);
			case TIBALT -> event(p, QuestStep.TIBALT);
			case ORSANE -> {
				event(p, QuestStep.ORSANE);
				tell(p, QuestStep.TELL, WorldOre.FORGE_HEART);
			}
			case BASILE -> {
				event(p, QuestStep.BASILE);
				tell(p, QuestStep.SCORE, WorldOre.FEAST_AMBER);
			}
			case GERSENDE -> {
				event(p, QuestStep.GERSENDE);
				tell(p, QuestStep.WHISTLE, WorldOre.WATCHSTONE);
			}
			case GARANCE -> {
				event(p, QuestStep.GARANCE);
				tell(p, QuestStep.SEED, WorldOre.SAPSTONE);
			}
			case ISAUT -> {
				event(p, QuestStep.ISAUT);
				tell(p, QuestStep.LETTER, WorldOre.PLUMESTONE);
			}
			case AMBROISE -> {
				event(p, QuestStep.AMBROISE);
				tell(p, QuestStep.TOMORROW, WorldOre.VIGIL_TEAR);
			}
			case FIRMIN -> {
				event(p, QuestStep.FIRMIN);
				tell(p, QuestStep.TABLE, WorldOre.TIDE_PEARL);
			}
			case ISARDE -> {
				event(p, QuestStep.ISARDE);
				tell(p, QuestStep.WAGON, WorldOre.NOON_GLASS);
			}
			case FERREOL -> {
				event(p, QuestStep.FERREOL);
				tell(p, QuestStep.HALF_RULER, WorldOre.GIANT_BONE);
			}
			case COLOMBE -> {
				event(p, QuestStep.COLOMBE);
				tell(p, QuestStep.ERASER, WorldOre.HARD_INK);
			}
			case URSULE -> {
				event(p, QuestStep.URSULE);
				tell(p, QuestStep.CHILD_SCORE, WorldOre.CINDER_IRON);
			}
			case ODILON -> {
				event(p, QuestStep.ODILON);
				tell(p, QuestStep.SMOKED_GLASSES, net.minecraft.world.item.Items.AMETHYST_SHARD);
			}
			case PASSANTE, TAULE -> { }
		}
	}

	/** Il raconte la ruine à celui du quartier, qui lui apprend à bâtir la bibliothèque de son monde. */
	private static void tell(ServerPlayer p, QuestStep step, WorldOre ore) {
		tell(p, step, ore.gem());
	}

	private static void tell(ServerPlayer p, QuestStep step, Item gem) {
		if (Adventure.on(p.level().getServer()) && current(p, step.line()) == step) {
			mark(p, step); // chacun raconte pour soi : la récompense aussi
			p.getInventory().placeItemBackInInventory(new ItemStack(gem, 3), Prediction.SERVER_ONLY);
			p.level().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, Arcanum.id("library_" + step.line().id()))).ifPresent(r -> p.awardRecipes(List.of(r)));
		}
	}

	/** Le joueur est arrivé au lieu que cette étape demande. */
	public static void reached(ServerPlayer p, QuestStep step) {
		event(p, step);
	}

	/** Le joueur ouvre un livre de l'histoire. */
	public static void read(ServerPlayer p, Item book) {
		if (book == Tomes.tome(2)) {
			event(p, QuestStep.ACCORD);
		} else if (book == Tomes.tome(11)) {
			event(p, QuestStep.PAGE);
		}
	}

	/** Le joueur touche un Bassin des souvenirs, ou en pose un. */
	public static void basin(ServerPlayer p) {
		event(p, QuestStep.BASIN);
	}

	/** Le joueur vient de mettre un sort dans un objet. */
	public static void infused(ServerPlayer p) {
		event(p, QuestStep.INFUSE);
	}

	/** Toute l'histoire est vécue, quartiers compris (commande d'essai) : ni message, ni récompense. */
	public static void all(ServerPlayer p) {
		Set<String> done = new HashSet<>(done(p));
		for (QuestStep s : QuestStep.values()) {
			done.add(s.id());
			if (s.line() != QuestStep.Line.MAIN) {
				done.add(VISITED + s.line().id());
			}
		}
		p.setAttached(DONE, Set.copyOf(done));
	}

	/** L'histoire recommence au premier chapitre (commande d'essai). */
	public static void clear(ServerPlayer p) {
		p.removeAttached(DONE);
	}

	/** Un événement ne compte que si c'est l'étape en cours : on ne saute rien. */
	static void event(ServerPlayer p, QuestStep step) {
		if (Adventure.on(p.level().getServer()) && current(p, step.line()) == step) {
			finish(p, step);
			check(p);
		}
	}

	/** L'épreuve est gagnée ici : elle compte pour tous ceux qui sont autour, qui que soit celui qui a fait le dernier geste. */
	static void around(ServerLevel level, Vec3 at, QuestStep step) {
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (p.position().distanceTo(at) <= TOGETHER) {
				event(p, step);
			}
		}
	}

	private static void finish(ServerPlayer p, QuestStep step) {
		List<ServerPlayer> together = new ArrayList<>(List.of(p));
		for (ServerPlayer q : p.level().players()) {
			if (q != p && q.distanceTo(p) <= TOGETHER && current(q, step.line()) == step) {
				together.add(q);
			}
		}
		together.forEach(q -> mark(q, step));
	}

	private static void mark(ServerPlayer p, QuestStep step) {
		Set<String> done = new HashSet<>(done(p));
		done.add(step.id());
		p.setAttached(DONE, Set.copyOf(done));
		QuestStep next = current(p, step.line());
		p.sendSystemMessage(Component.translatable("message.arcanum.quest.done", step.title()).withStyle(ChatFormatting.GREEN));
		if (next != null && !next.met(p)) { // une étape déjà remplie s'annonce avec la suivante
			p.sendSystemMessage(Component.translatable("message.arcanum.quest.next", next.title().copy().withStyle(ChatFormatting.GOLD)));
		}
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.3F);
	}

	// ------------------------------------------------------------------ le journal

	/** Sa place change dans chaque monde : le journal dit où est la ruine de cette étape, vue d'ici. */
	private static void ruin(MutableComponent text, ServerPlayer p, QuestStep step) {
		Ruin r = p.level().dimension() == Level.OVERWORLD ? QuestPlaces.ruinOf(p, step) : null;
		if (r != null && r.exists()) {
			text.append("\n").append(GuardianCompass.toward(p, Component.translatable("ruin.arcanum." + r.id()), r.x(), r.z()));
		}
	}

	/** Le journal de ce joueur : son chapitre, son étape, les quêtes à suivre, et ce qu’il a déjà appris. */
	public static Dialog journal(ServerPlayer p) {
		QuestStep now = current(p);
		MutableComponent text = Component.empty();
		if (now == null) {
			text.append(Component.translatable("quest.arcanum.over"));
		} else {
			text.append(chapter(now.chapter()).withStyle(ChatFormatting.LIGHT_PURPLE)).append("\n\n").append(now.title().copy().withStyle(ChatFormatting.GOLD)).append("\n").append(now.text());
			if (now.guardians() > 0) {
				text.append("\n\n").append(Component.translatable("quest.arcanum.guardians", Progress.of(p).raids().size(), now.guardians()).withStyle(ChatFormatting.AQUA));
			}
			if (now.guardians() > 0 || now == QuestStep.GENERAL || now == QuestStep.PLANT) {
				text.append("\n").append(GuardianCompass.next(p.level(), p));
			}
			if (now == QuestStep.HEADQUARTERS) {
				text.append("\n\n").append(GuardianCompass.toward(p, Component.translatable("entity.arcanum.notaire.siege"), Camp.SIEGE.x(), Camp.SIEGE.z()));
			}
			ruin(text, p, now);
		}
		for (QuestStep.Line line : QuestStep.Line.values()) {
			QuestStep side = line == QuestStep.Line.MAIN || !open(p, line) ? null : current(p, line);
			if (side != null) {
				text.append("\n\n").append(Component.translatable("quest.arcanum.line." + line.id()).withStyle(ChatFormatting.LIGHT_PURPLE)).append("\n").append(side.title().copy().withStyle(ChatFormatting.GOLD)).append("\n").append(side.text());
				ruin(text, p, side);
				QuestStep ore = side.ore();
				if (ore != null && !ore.met(p)) { // perdu, ou trouvé par un autre
					text.append("\n").append(Component.translatable("quest.arcanum.lost", ore.text()).withStyle(ChatFormatting.GRAY));
				}
			}
		}
		List<ActionButton> buttons = new ArrayList<>();
		for (QuestStep.Line line : QuestStep.Line.values()) { // les cases : ce que la barre du haut montre
			if (open(p, line) && current(p, line) != null) {
				Component name = line == QuestStep.Line.MAIN ? Component.translatable("quest.arcanum.main") : Component.translatable("quest.arcanum.line." + line.id());
				buttons.add(Townsfolk.command(Component.literal(Followed.is(p, line) ? "☑ " : "☐ ").append(Component.translatable("quest.arcanum.follow", name)), "arcanum follow " + line.id()));
			}
		}
		int learned = now == null ? QuestStep.CHAPTERS : now.chapter() - 1;
		if (learned > 0) {
			MutableComponent all = Component.empty();
			for (int i = 1; i <= learned; i++) {
				if (hasChapter(i)) {
					all.append(all.getSiblings().isEmpty() ? "" : "\n\n").append(Component.translatable("quest.arcanum.learned." + i));
				}
			}
			buttons.add(Townsfolk.topic(Component.translatable("quest.arcanum.learned"), all));
		}
		List<ActionButton> pages = new ArrayList<>();
		for (int i = 1; i <= Tomes.GUIDE_PAGES; i++) {
			pages.add(Townsfolk.topic(Component.translatable("book.arcanum.guide." + i + ".title"), Tomes.guide(i)));
		}
		Component guide = Component.translatable("quest.arcanum.guide");
		buttons.add(Townsfolk.open(guide, Townsfolk.window(guide, Component.translatable("quest.arcanum.guide.desc"), pages)));
		return Townsfolk.window(Component.translatable("quest.arcanum.journal").withStyle(ChatFormatting.GOLD), text, buttons);
	}

	private static MutableComponent chapter(int n) {
		return Component.translatable("quest.arcanum.chapter." + n); // sans numéro : un chapitre pas encore dans le jeu ne laisse pas de trou
	}

	/** Un chapitre sans étape n'est pas encore dans le jeu : on n'en parle pas. */
	private static boolean hasChapter(int n) {
		for (QuestStep s : QuestStep.values()) {
			if (s.chapter() == n) {
				return true;
			}
		}
		return false;
	}

	/** Ouvre le journal. */
	public static void open(ServerPlayer p) {
		check(p);
		p.openDialog(Holder.direct(journal(p)));
	}
}
