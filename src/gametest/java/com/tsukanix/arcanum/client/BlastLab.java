package com.tsukanix.arcanum.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.client.fx.blast.BlastRenderer;
import com.tsukanix.arcanum.fx.BlastCloud;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.network.BlastPayload;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Laboratoire du Soleil volé : pilote un vrai client (pas de cadence de test : les images par seconde sont réelles) dans
 * un monde neuf de graine fixe, sous build/run/labo. Jamais les mondes du joueur, jamais livré.
 *
 * <p>{@code gradlew runLabo}, inactif sans la variable ARCANUM_LAB. Travaux séparés par des virgules :
 * <ul>
 * <li>{@code cloud:distance:secondes:heure} : le nuage seul, à l'âge voulu ;</li>
 * <li>{@code fps:distance} : images par seconde sans nuage, puis avec, aux trois réglages ;</li>
 * <li>{@code bench:forest} ou {@code bench:village} : le vrai sort, durée des ticks, images par seconde, entités ;</li>
 * <li>{@code calm:forest} : la même mesure, sans lancer le sort (ce qui arrive tout seul dans ce monde) ;</li>
 * <li>{@code goal:lieu} : le But cosmique, du bâton à la fin du concert (captures et durée des ticks) ;</li>
 * <li>{@code wave:lieu:vue:heure} : le vrai sort, captures de l'onde (vue : sol ou ciel ; heure : jour ou nuit).</li>
 * <li>{@code room} : la salle d'entraînement et le combat (coups, réaction, zone de danger, parade, esquive) ;</li>
 * <li>{@code city} ou {@code city:graine} : un monde « Royaume médiéval », et les gens de Hautaccord autour de son apparition (mettre
 * {@code city.pregenerate=false} dans build/run/labo/config/arcanum.properties, sinon toute la métropole se génère) ;</li>
 * <li>{@code air:cathedral} : l'eau au plus haut, et les colonnes de bulles vues de dessous et de dessus ;</li>
 * <li>{@code crowd:carte} : huit faux joueurs se battent sans arrêt, images par seconde et durée des ticks ({@link CrowdLab}) ;</li>
 * <li>{@code armor} : les armures de mage, portées, de face et de dos ;</li>
 * <li>{@code faiblesses} : chaque gardien avec son point faible, puis sa boîte de coups ;</li>
 * <li>{@code creature:jailer} : une créature de raid seule, de côté, de près et pendant un coup ;</li>
 * <li>{@code essai} : la map de test, sa place d'arrivée, ses panneaux et ses lieux vus du ciel ;</li>
 * <li>{@code crue} ou {@code crue:graine:ciel} (ecrans, avant-poste, ruine, ciel) : la nuit de crue et ce qui vient avec elle ({@link FloodLab}) ;</li>
 * <li>{@code fleches} : fusion à la table, puis les flèches élémentaires en inventaire et en vol ;</li>
 * <li>{@code armes} : arbres, carte, barre du haut et chaque arme en main ({@link ArmsLab}) ;</li>
 * <li>{@code coups:twin} : la suite à deux dagues, puis de vrais clics ;</li>
 * <li>{@code coups} ou {@code coups:katana+wand} : le mouvement de chaque coup, arrêté à quatre instants, dans la vue puis sur le corps ;</li>
 * <li>{@code arcs} : nos arcs et celui de Minecraft, au repos puis de plus en plus bandés ;</li>
 * <li>{@code arbres} : l'écran des compétences, arbre par arbre, puis dans une petite fenêtre ;</li>
 * <li>{@code passants} : les villageois de Hautaccord, quartier par quartier, puis images par seconde et durée des ticks avec et sans eux ;</li>
 * <li>{@code lanternes} : une galerie noire, la lumière de chaque élément, la lanterne à la ceinture ({@link LanternLab}) ;</li>
 * <li>{@code souvenirs} : le bâton des souvenirs, Bassin vide puis plein, écran de choix et vrai clic droit ;</li>
 * <li>{@code journal} : le journal de quêtes au départ, au milieu et à la fin ({@link StoryLab}).</li>
 * <li>{@code spell:id+id} ou {@code spell:tier1} : ces sorts, vus par le lanceur, la cible et de loin, jour et nuit ({@link SpellLab}).</li>
 * </ul>
 * ARCANUM_LAB_OUT : dossier des captures. ARCANUM_LAB_TIMES : instants des captures de l'onde, séparés par « ; ».
 */
public final class BlastLab implements ClientModInitializer {
	private static final Minecraft MC = Minecraft.getInstance();
	private static final long HOME_SEED = 424242L;
	private static long SEED = HOME_SEED;
	/** Le prochain monde a le pack « Royaume médiéval ». */
	private static boolean medieval;
	/** Le prochain monde est la map de test. */
	private static boolean flat;
	private static int id = 1_000_000;

	/** Durée de chaque image (ns), pendant une mesure. */
	private static final List<Long> FRAMES = new ArrayList<>();
	private static volatile boolean framing;
	private static long lastFrame;
	private static long cpu;
	/** Durée de chaque tick du serveur (ns), avec tout ce que le mod fait en fin de tick. */
	static final List<Long> TICKS = new ArrayList<>();
	static volatile boolean ticking;
	private static long tickStart;
	private static final Map<String, Integer> SPAWNED = new HashMap<>();
	private static final Map<String, Integer> PEAK = new HashMap<>();
	private static volatile long impactTick = -1;
	private static long lastClock = -1;
	private static BlockPos target;
	static String dimension = "minecraft:overworld";

	@Override
	public void onInitializeClient() {
		String plan = System.getenv("ARCANUM_LAB");
		if (plan == null || plan.isBlank()) {
			return;
		}
		LevelRenderEvents.END_MAIN.register(c -> {
			long now = System.nanoTime();
			if (framing && lastFrame != 0) {
				cpu += BlastRenderer.cpuNanos();
				synchronized (FRAMES) {
					FRAMES.add(now - lastFrame);
				}
			}
			lastFrame = now;
		});
		ServerTickEvents.START_SERVER_TICK.register(server -> {
			com.tsukanix.arcanum.arena.TickSpy.start();
			tickStart = System.nanoTime();
		});
		Thread thread = new Thread(() -> {
			try {
				run(plan);
			} catch (Throwable e) {
				Arcanum.LOGGER.error("[labo] arrêté", e);
			}
			Arcanum.LOGGER.info("[labo] terminé");
			MC.execute(MC::stop);
		}, "labo");
		thread.setDaemon(true);
		thread.start();
	}

	private static void run(String plan) throws Exception {
		client(() -> {
			MC.options.onboardAccessibility = false; // premier démarrage : pas d’écran d’accueil
			return null;
		});
		await(() -> MC.gui != null && client(() -> MC.gui.screen() instanceof TitleScreen), 120);
		Thread.sleep(1500);
		// Après l'initialisation du mod : ces mesures passent en dernier, donc comptent tout le travail du tick.
		ServerTickEvents.END_SERVER_TICK.register(BlastLab::endTick);
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (ticking) {
				SPAWNED.merge(kind(entity), 1, Integer::sum);
				if (impactTick >= 0 && target != null && (entity instanceof ItemEntity || entity instanceof FallingBlockEntity)) {
					double dx = entity.getX() - target.getX();
					double dz = entity.getZ() - target.getZ();
					Arcanum.LOGGER.info("[labo] {} {} à {} blocs, y {}, tick {} (âge {})", kind(entity),
						entity instanceof ItemEntity i ? i.getItem() : ((FallingBlockEntity) entity).getBlockState(), (int) Math.sqrt(dx * dx + dz * dz),
						(int) entity.getY(), TICKS.size() - impactTick, entity.tickCount);
				}
			}
		});
		int distance = Integer.parseInt(System.getenv().getOrDefault("ARCANUM_LAB_VIEW", "12"));
		client(() -> {
			var o = MC.options;
			o.renderDistance().set(distance);
			o.simulationDistance().set(distance);
			o.enableVsync().set(false);
			if ("non".equals(System.getenv("ARCANUM_LAB_CLOUDS"))) {
				o.cloudStatus().set(net.minecraft.client.CloudStatus.OFF); // pour bien voir le chapeau
			}
			o.framerateLimit().set(260);
			o.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
			o.pauseOnLostFocus = false;
			return null;
		});
		String open = null;
		for (String job : plan.split(",")) {
			String[] p = job.trim().split(":");
			boolean blast = p[0].equals("bench") || p[0].equals("calm") || p[0].equals("wave") || p[0].equals("goal");
			boolean city = p[0].equals("city");
			boolean story = p[0].equals("ville") || p[0].equals("passants") || p[0].equals("garde") || p[0].equals("pose") || p[0].equals("foyer") || p[0].equals("infusion") || p[0].equals("ruine") || p[0].equals("lames") || p[0].equals("manche") || p[0].equals("macons") || p[0].equals("mesure") || p[0].equals("niches") || p[0].equals("branches") || p[0].equals("lettres") || p[0].equals("relais") || p[0].equals("puits") || p[0].equals("maree") || p[0].equals("guet") || p[0].equals("page") || p[0].equals("juges") || p[0].equals("vigies") || p[0].equals("graine") || p[0].equals("ecluses") || p[0].equals("coffre") || p[0].equals("minerais") || p[0].equals("betes") || p[0].equals("veillee") || p[0].equals("bourg") || p[0].equals("bascule") || p[0].equals("fort") || p[0].equals("mortier") || p[0].equals("opera") || p[0].equals("parcoeur") || p[0].equals("ombres") || p[0].equals("secte") || p[0].equals("camps") || p[0].equals("essai") || p[0].equals("gardesort") || p[0].equals("places") || p[0].equals("crue") || p[0].equals("nether"); // Hautaccord n'existe que dans un monde neuf qui la demande
			if (open == null || blast || city || story || open.equals("blast")) {
				com.tsukanix.arcanum.city.Hautaccord.wanted = story;
				SEED = (city || story) && p.length > 1 ? Long.parseLong(p[1]) : HOME_SEED;
				medieval = city;
				flat = p[0].equals("essai") || p[0].equals("gardesort");
				world(); // une explosion abîme le monde : on repart à neuf
				open = blast || city || story ? "blast" : "calm";
			}
			Arcanum.LOGGER.info("[labo] {}", job);
			switch (p[0]) {
				case "cloud" -> cloudShot(Integer.parseInt(p[1]), Double.parseDouble(p[2]), Integer.parseInt(p[3]));
				case "fps" -> cloudFps(Integer.parseInt(p[1]));
				case "bench" -> bench(p[1], true);
				case "calm" -> bench(p[1], false);
				case "wave" -> wave(p[1], p[2], p[3]);
				case "arena" -> arena();
				case "match" -> match();
				case "crowd" -> CrowdLab.run(p[1]);
				case "goal" -> goal(p[1]);
				case "room" -> SpellLab.room();
				case "menu" -> SpellLab.menu();
				case "armor" -> SpellLab.armor();
				case "folk" -> SpellLab.folk();
				case "ville" -> StoryLab.city();
				case "passants" -> StoryLab.citizens();
				case "essai" -> StoryLab.testMap();
				case "gardesort" -> StoryLab.keepers();
				case "places" -> StoryLab.places();
				case "nether" -> StoryLab.netherForge();
				case "foyer" -> StoryLab.hearth();
				case "garde" -> StoryLab.guard();
				case "pose" -> StoryLab.placing();
				case "infusion" -> StoryLab.infusion();
				case "souvenirs" -> StoryLab.memoryStaff();
				case "ruine" -> StoryLab.nest();
				case "lames" -> StoryLab.blades();
				case "manche" -> StoryLab.round();
				case "macons" -> StoryLab.masons();
				case "puits" -> StoryLab.well();
				case "graine" -> StoryLab.seed();
				case "vigies" -> StoryLab.watchers();
				case "guet" -> StoryLab.watch();
				case "page" -> StoryLab.page();
				case "juges" -> StoryLab.court();
				case "maree" -> StoryLab.tide();
				case "ecluses" -> StoryLab.harbour();
				case "branches" -> StoryLab.branches();
				case "lettres" -> StoryLab.letters();
				case "relais" -> StoryLab.relay();
				case "niches" -> StoryLab.niches();
				case "mesure" -> StoryLab.measure();
				case "coffre" -> StoryLab.vault();
				case "minerais" -> StoryLab.ores();
				case "camps" -> StoryLab.camps(p[2]);
				case "secte" -> StoryLab.heirs();
				case "betes" -> StoryLab.beasts(p[1]);
				case "bourg" -> StoryLab.stopped();
				case "veillee" -> StoryLab.vigil();
				case "bascule" -> StoryLab.seesaw();
				case "fort" -> StoryLab.sliced();
				case "mortier" -> StoryLab.mortar();
				case "opera" -> StoryLab.opera();
				case "parcoeur" -> StoryLab.byHeart();
				case "ombres" -> StoryLab.shadows();
				case "monstres" -> StoryLab.creatures();
				case "journal" -> StoryLab.journal();
				case "armes" -> ArmsLab.run();
				case "fleches" -> ArmsLab.arrows();
				case "arbres" -> ArmsLab.trees();
				case "coups" -> ArmsLab.strokes(p.length > 1 ? p[1] : "");
				case "arcs" -> ArmsLab.bows();
				case "lanternes" -> LanternLab.run();
				case "crue" -> FloodLab.run(p.length > 2 ? p[2] : "");
				case "oeufs" -> EggLab.run();
				case "city" -> SpellLab.city(String.valueOf(SEED));
				case "air" -> SpellLab.air(p[1]);
				case "raid" -> SpellLab.raid(p[1]);
				case "stages" -> SpellLab.stages(p[1]);
				case "map" -> SpellLab.map(p[1]);
				case "site" -> SpellLab.site(p[1]);
				case "creature" -> SpellLab.creature(p[1]);
				case "faiblesses" -> SpellLab.weakPoints();
				case "spell" -> SpellLab.spells(p[1], p.length > 2 ? p[2] : "tout");
				default -> throw new IllegalArgumentException(job);
			}
		}
	}

	// ------------------------------------------------------------------ travaux

	/** Grand Colisée : construction, vues, Soleil volé, réparation, et le joueur rendu à sa place. */
	private static void arena() throws Exception {
		double[] home = server(s -> new double[] {player(s).getX(), player(s).getY(), player(s).getZ()});
		for (String round : new String[] {"construction", "arène déjà construite"}) {
			TICKS.clear();
			ticking = true;
			long start = System.nanoTime();
			command("execute as " + server(s -> player(s).getScoreboardName()) + " run arcanum pvp start");
			await(com.tsukanix.arcanum.arena.Colosseum::active, 300);
			long took = System.nanoTime() - start;
			Thread.sleep(3000);
			ticking = false;
			Arcanum.LOGGER.info("[labo] {} : {} ms ; {}", round, took / 1_000_000, ticks(0, TICKS.size()));
			if (round.equals("construction")) {
				settle();
				shot("colisee-loge");
				command("arcanum pvp stop");
				Thread.sleep(1500);
				double away = server(s -> player(s).level() == s.overworld() ? player(s).position().distanceTo(new net.minecraft.world.phys.Vec3(home[0], home[1], home[2])) : -1);
				Arcanum.LOGGER.info("[labo] retour à {} blocs de la place d'origine", away);
			}
		}
		// Le combat, puis un Soleil volé au centre et la réparation.
		Thread.sleep(29_000);
		dimension = "arcanum:colosseum";
		look(0, 85, 74, 0, 0, 64);
		settle();
		shot("colisee-combat");
		TICKS.clear();
		ticking = true;
		server(s -> {
			Mana.setInfinite(player(s), true);
			return null;
		});
		cast();
		Thread.sleep(6000);
		shot("colisee-soleil-vole");
		Thread.sleep(9000);
		look(0, 85, 74, 0, 0, 64);
		Thread.sleep(500);
		shot("colisee-cratere");
		int sun = TICKS.size();
		Thread.sleep(40_000);
		ticking = false;
		look(0, 85, 74, 0, 0, 64);
		settle();
		shot("colisee-repare");
		Arcanum.LOGGER.info("[labo] Soleil volé : {}", ticks(0, sun));
		Arcanum.LOGGER.info("[labo] réparation : {}", ticks(sun, TICKS.size()));
		command("arcanum pvp stop");
		Thread.sleep(1000);
		// Les vues : hors partie, sans barrière.
		command("gamemode spectator " + server(s -> player(s).getScoreboardName()));
		String[] names = {"dessus", "exterieur", "piste", "gradins", "porte"};
		double[][] views = {{0, -190, 220, 0, 0, 60}, {215, 150, 110, 0, 0, 85}, {-60, 45, 66, 20, -20, 74}, {-150, 0, 100, 40, 0, 66}, {0, -40, 68, 0, -112, 82}};
		for (int i = 0; i < names.length; i++) {
			double[] v = views[i];
			look(v[0], v[1], v[2], v[3], v[4], v[5]);
			settle();
			shot("colisee-" + names[i]);
		}
		dimension = "minecraft:overworld";
	}

	/** Une partie de Colisée comme un joueur la fait : commande, écran de choix, vraies touches, puis l'inventaire rendu. */
	private static void match() throws Exception {
		client(() -> {
			if (MC.gui.hud.isHidden()) {
				MC.gui.hud.toggle();
			}
			return null;
		});
		server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 17));
			p.getInventory().setItem(30, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD));
			p.setExperienceLevels(12);
			return null;
		});
		Thread.sleep(1500);
		String before = belongings();
		say("arcanum pvp start");
		await(() -> MC.gui.screen() instanceof com.tsukanix.arcanum.client.pvp.SpellChoiceScreen, 120);
		Thread.sleep(4000);
		List<String> wanted = List.of("scarlet_shot", "ember", "apogee", "plunge", "starfall", "thunder_lance", "ward", "sunpiercer", "rift", "annihilation", "stolen_sun");
		// Les vrais boutons, dans l'ordre de l'écran : les sorts par tier, puis Au hasard, puis Prêt.
		client(() -> {
			List<net.minecraft.client.gui.components.Button> buttons = MC.gui.screen().children().stream()
				.filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast).toList();
			int i = 0;
			for (int pass = 0; pass < 2; pass++) {
				i = 0;
				for (int tier = com.tsukanix.arcanum.spell.SpellTiers.MIN; tier <= com.tsukanix.arcanum.spell.SpellTiers.MAX; tier++) {
					for (var spell : com.tsukanix.arcanum.spell.SpellTiers.spells(tier)) {
						boolean on = MC.player.getAttachedOrElse(com.tsukanix.arcanum.spell.Loadout.DATA, new com.tsukanix.arcanum.spell.Loadout(List.of(), 0)).slots().contains(spell.id());
						if (pass == 0 && on || pass == 1 && wanted.contains(spell.id().getPath())) {
							buttons.get(i).onPress(null); // d'abord tout enlever, puis choisir
						}
						i++;
					}
				}
			}
			return null;
		});
		Thread.sleep(800);
		shot("partie-choix");
		client(() -> {
			var all = MC.gui.screen().children();
			((net.minecraft.client.gui.components.Button) all.get(all.size() - 1)).onPress(null);
			return null;
		});
		Thread.sleep(1000);
		String picked = server(s -> com.tsukanix.arcanum.arena.Colosseum.spells(player(s)).toString());
		Arcanum.LOGGER.info("[labo] sorts choisis : {}", picked);
		await(() -> server(s -> !com.tsukanix.arcanum.arena.Colosseum.isProtected(player(s))), 60);
		command("execute in arcanum:colosseum run tp " + server(s -> player(s).getScoreboardName()) + " 0.5 64 60.5 180 2");
		settle();
		for (String id : new String[] {"ember", "sunpiercer"}) {
			client(() -> {
				net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.tsukanix.arcanum.network.SelectSpellPayload(Arcanum.id(id)));
				return null;
			});
			Thread.sleep(500);
			client(() -> {
				MC.options.keyUse.setDown(true);
				return null;
			});
			Thread.sleep(1500);
			if (id.equals("sunpiercer")) {
				shot("partie-lunette");
				for (int i = 0; i < 3; i++) {
					client(() -> {
						net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(0));
						return null;
					});
					Thread.sleep(120);
					if (i < 2) {
						shot("partie-rayon-" + (i + 1));
					}
					Thread.sleep(500);
				}
			}
			client(() -> {
				MC.options.keyUse.setDown(false);
				return null;
			});
			Thread.sleep(700);
			shot("partie-" + id);
			Arcanum.LOGGER.info("[labo] {} : recharge {} ticks, lunette ouverte {}", id,
				server(s -> com.tsukanix.arcanum.arena.Colosseum.cooldownLeft(player(s), SpellRegistry.get(Arcanum.id(id)))),
				com.tsukanix.arcanum.client.scope.Scope.active());
		}
		say("arcanum pvp stop");
		await(() -> server(s -> player(s).level() == s.overworld()), 30);
		Thread.sleep(1500);
		String after = belongings();
		Arcanum.LOGGER.info("[labo] joueur rendu à l'identique : {}\n{}\n{}", before.equals(after), before, after);
	}

	/** La commande est tapée par le joueur, avec ses propres droits. */
	static void say(String command) {
		client(() -> {
			MC.player.connection.sendCommand(command);
			return null;
		});
	}

	private static String belongings() {
		return server(s -> {
			ServerPlayer p = player(s);
			StringBuilder out = new StringBuilder();
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				if (!p.getInventory().getItem(i).isEmpty()) {
					out.append(i).append('=').append(p.getInventory().getItem(i)).append(' ');
				}
			}
			return out + "| niveau " + p.experienceLevel + " | vie " + p.getHealth() + "/" + p.getMaxHealth() + " | " + p.gameMode.getGameModeForPlayer()
				+ " | " + p.level().dimension().identifier() + " " + Math.round(p.getX()) + " " + Math.round(p.getZ());
		});
	}

	private static void cloudShot(int distance, double seconds, int time) throws Exception {
		int ground = ground(0, 0);
		command("time set " + time);
		look(distance + 0.5, 0.5, overlook(distance), 0.5, 0.5, ground + BlastCloud.HEIGHT * 0.45);
		settle();
		cloud(ground, seconds);
		Thread.sleep(500); // l'âge envoyé en tient compte
		shot(String.format(Locale.ROOT, "nuage_%04d_blocs_%02ds_%s", distance, (int) seconds, time > 13000 && time < 23000 ? "nuit" : "jour"));
		client(() -> {
			BlastRenderer.clear();
			return null;
		});
	}

	private static void cloudFps(int distance) throws Exception {
		int ground = ground(0, 0);
		command("time set 8300");
		look(distance + 0.5, 0.5, overlook(distance), 0.5, 0.5, ground + BlastCloud.HEIGHT * 0.45);
		settle();
		Arcanum.LOGGER.info("[labo] FPS {} blocs, sans nuage : {}", distance, fps(6));
		for (BlastRenderer.Quality q : BlastRenderer.Quality.values()) {
			client(() -> {
				BlastRenderer.setQuality(q);
				return null;
			});
			cloud(ground, 18);
			Thread.sleep(1000);
			Arcanum.LOGGER.info("[labo] FPS {} blocs, {} : {} ({} sprites)", distance, q, fps(6), BlastRenderer.sprites());
			client(() -> {
				BlastRenderer.clear();
				return null;
			});
		}
		client(() -> {
			BlastRenderer.setQuality(BlastRenderer.Quality.MEDIUM);
			return null;
		});
		Arcanum.LOGGER.info("[labo] FPS {} blocs, sans nuage (contrôle) : {}", distance, fps(6));
	}

	private static void bench(String place, boolean blast) throws Exception {
		locate(place);
		stand(100, 35);
		settle();
		Arcanum.LOGGER.info("[labo] {} : avant, FPS {}", place, fps(8));
		TICKS.clear();
		ticking = true;
		Thread.sleep(5000);
		Arcanum.LOGGER.info("[labo] {} : avant, ticks {}", place, ticks(0, TICKS.size()));
		ticking = false;
		if (blast) {
			cast();
		} else {
			command("time set 18000");
		}
		TICKS.clear();
		SPAWNED.clear();
		PEAK.clear();
		impactTick = blast ? -1 : 0;
		ticking = true;
		await(() -> impactTick >= 0, 30);
		String early = fps(5);
		String wave = fps(15);
		String late = fps(10);
		ticking = false;
		int from = (int) impactTick;
		int end = TICKS.size();
		Arcanum.LOGGER.info("[labo] {} : FPS 0-5 s {} | 5-20 s {} | 20-30 s {} ({} sprites)", place, early, wave, late, BlastRenderer.sprites());
		Arcanum.LOGGER.info("[labo] {} : tick de l'impact {} ms", place, TICKS.get(from) / 100_000 / 10.0);
		Arcanum.LOGGER.info("[labo] {} : ticks 0-2 s {}", place, ticks(from, Math.min(end, from + 40)));
		Arcanum.LOGGER.info("[labo] {} : ticks 0-30 s {}", place, ticks(from, end));
		Arcanum.LOGGER.info("[labo] {} : entités créées {} ; au plus en même temps {}", place, SPAWNED, PEAK);
		Path out = out();
		if (out != null) {
			StringBuilder csv = new StringBuilder("tick,ms\n");
			for (int i = 0; i < end; i++) {
				csv.append(i - from).append(',').append(TICKS.get(i) / 1e6).append('\n');
			}
			Files.writeString(out.resolve((blast ? "ticks_" : "calme_") + place + ".csv"), csv);
		}
	}

	/** But cosmique : bâton (main, inventaire, vu de dehors), visée, flip, vol, but et concert. */
	private static void goal(String place) throws Exception {
		locate(place);
		command("time set 9500");
		stand(46, 9);
		settle();
		server(s -> {
			var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Arcanum.id("cosmic_goal_staff"));
			player(s).getInventory().setItem(player(s).getInventory().getSelectedSlot(), new net.minecraft.world.item.ItemStack(item));
			return null;
		});
		double[] eye = server(s -> new double[] {player(s).getX(), player(s).getY(), player(s).getZ(), player(s).getYRot(), player(s).getXRot()});
		client(() -> {
			MC.gui.hud.toggle();
			return null;
		});
		Thread.sleep(1200);
		shot("but_01_baton_main");
		client(() -> {
			MC.gui.hud.toggle();
			MC.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
			return null;
		});
		Thread.sleep(600);
		shot("but_02_baton_dehors");
		client(() -> {
			MC.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
			return null;
		});
		TICKS.clear();
		ticking = true;
		if (!server(s -> SpellCaster.press(player(s), SpellRegistry.get(Arcanum.id("cosmic_goal"))))) {
			throw new IllegalStateException("sort refusé");
		}
		Thread.sleep(1500);
		shot("but_03_visee");
		turn(eye[0], eye[1], eye[2], eye[3] + 38, 12); // regarder la voiture : on a déjà visé, on revient avant de tirer
		Thread.sleep(400);
		shot("but_04_voiture");
		turn(eye[0], eye[1], eye[2], eye[3], eye[4]);
		Thread.sleep(300);
		long start = server(s -> {
			SpellCaster.release(player(s), false);
			return s.overworld().getGameTime();
		});
		turn(eye[0], eye[1], eye[2], eye[3] + 24, 4);
		for (int at : new int[] {12, 15, 18}) {
			until(start + at);
			shot(String.format(Locale.ROOT, "but_05_flip_%03d", at));
		}
		turn(eye[0], eye[1], eye[2], eye[3], eye[4] - 14);
		for (int at : new int[] {28, 40, 46, 60, 76, 110, 134, 170, 230, 290, 322, 350}) {
			until(start + at);
			shot(String.format(Locale.ROOT, "but_06_concert_%03d", at));
		}
		until(start + 420);
		ticking = false;
		Arcanum.LOGGER.info("[labo] but cosmique : ticks {}", ticks(0, TICKS.size()));
		turn(eye[0], eye[1] + 25, eye[2], eye[3], 38);
		Thread.sleep(1500);
		shot("but_07_apres");
	}

	private static void until(long tick) throws Exception {
		await(() -> MC.level.getGameTime() >= tick, 60);
	}

	private static void wave(String place, String view, String hour) throws Exception {
		locate(place);
		boolean sky = view.equals("ciel");
		int far = Integer.parseInt(System.getenv().getOrDefault("ARCANUM_LAB_FROM", "230"));
		stand(far, sky ? 85 : 14);
		settle();
		double[] eye = server(s -> new double[] {player(s).getX(), player(s).getY(), player(s).getZ(), player(s).getYRot(), player(s).getXRot()});
		stand(70, 75); // on lance de haut, sans arbre sur le chemin
		cast();
		turn(eye[0], eye[1], eye[2], eye[3], sky ? eye[4] - 4 : -8);
		impactTick = -1;
		TICKS.clear();
		ticking = true;
		await(() -> impactTick >= 0, 30);
		long start = server(s -> s.overworld().getGameTime());
		if (hour.equals("jour")) {
			command("time set 8300");
		}
		for (String t : System.getenv().getOrDefault("ARCANUM_LAB_TIMES", "0.2;1;2;4;10").split(";")) {
			double seconds = Double.parseDouble(t);
			long at = start + Math.round(seconds * 20);
			await(() -> MC.level.getGameTime() >= at, 60);
			shot(String.format(Locale.ROOT, "onde_%s_%s_%s_%04.1fs", place, view, hour, seconds));
		}
		ticking = false;
	}

	// ------------------------------------------------------------------ monde, joueur, sort

	private static void world() throws Exception {
		if (client(() -> MC.level != null)) {
			client(() -> {
				MC.disconnectFromWorld(Component.empty());
				return null;
			});
			await(() -> MC.level == null && MC.getSingleplayerServer() == null, 120);
			Thread.sleep(1000);
		}
		String name = "labo" + System.currentTimeMillis();
		client(() -> {
			MC.createWorldOpenFlows().createFreshLevel(name,
				new LevelSettings(name, GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true,
					medieval ? new WorldDataConfiguration(new net.minecraft.world.level.DataPackConfig(List.of("vanilla", com.tsukanix.arcanum.world.MedievalRealm.PACK_ID.toString()), List.of()),
						WorldDataConfiguration.DEFAULT.enabledFeatures()) : WorldDataConfiguration.DEFAULT),
				new WorldOptions(SEED, true, false).withSeed(OptionalLong.of(SEED)), r -> flat ? r.lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(com.tsukanix.arcanum.world.TestMap.PRESET).value().createWorldDimensions()
					: WorldPresets.createNormalWorldDimensions(r), new TitleScreen());
			return null;
		});
		await(() -> MC.level != null && MC.player != null && MC.getSingleplayerServer() != null
			&& !MC.getSingleplayerServer().getPlayerList().getPlayers().isEmpty(), 180);
		Thread.sleep(2000);
		// Mêmes conditions à chaque fois : ni météo, ni apparitions, ni temps qui passe.
		for (String rule : new String[] {"advance_time", "advance_weather", "spawn_mobs", "send_command_feedback"}) {
			command("gamerule " + rule + " false");
		}
		client(() -> {
			if (!MC.gui.hud.isHidden()) {
				MC.gui.hud.toggle();
			}
			return null;
		});
		server(s -> {
			ServerPlayer p = player(s);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			Mana.setInfinite(p, true);
			return null;
		});
	}

	private static void locate(String place) throws Exception {
		target = server(s -> {
			ServerLevel level = s.overworld();
			BlockPos p = place.equals("village") ? level.findNearestMapStructure(StructureTags.VILLAGE, BlockPos.ZERO, 100, false)
				: level.findClosestBiome3d(b -> b.is(Biomes.FOREST), new BlockPos(0, 80, 0), 6400, 64, 64).getFirst();
			level.getChunk(p.getX() >> 4, p.getZ() >> 4);
			return new BlockPos(p.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), p.getZ());
		});
		Arcanum.LOGGER.info("[labo] {} : cible {}", place, target.toShortString());
	}

	private static void stand(int distance, int above) throws Exception {
		look(target.getX() + distance, target.getZ(), Math.max(target.getY(), ground(target.getX() + distance, target.getZ())) + above,
			target.getX(), target.getZ(), target.getY());
	}

	/** Place le joueur, les yeux près de la hauteur {@code y}, tourné vers un point. */
	static void look(double x, double z, double y, double tx, double tz, double ty) throws Exception {
		double dx = tx - x;
		double dz = tz - z;
		double yaw = Math.toDegrees(Math.atan2(-dx, dz));
		double pitch = -Math.toDegrees(Math.atan2(ty - y - 1.62, Math.sqrt(dx * dx + dz * dz)));
		turn(x, y, z, yaw, pitch);
	}

	static void turn(double x, double y, double z, double yaw, double pitch) throws Exception {
		server(s -> {
			s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), String.format(Locale.ROOT, "execute in %s run tp %s %.2f %.2f %.2f %.2f %.2f",
				dimension, player(s).getScoreboardName(), x, y, z, yaw, pitch));
			player(s).getAbilities().flying = true; // toucher le sol coupe le vol
			player(s).onUpdateAbilities();
			return null;
		});
	}

	/** Le vrai sort : on fait face au soleil le temps de la charge, puis on vise la cible et on relâche. */
	private static void cast() throws Exception {
		command("time set 3000");
		double[] pos = server(s -> new double[] {player(s).getX(), player(s).getY(), player(s).getZ(), player(s).getYRot(), player(s).getXRot()});
		// Même calcul que StolenSunSpell.sunDirection, pour 3000 ticks.
		double t = 3000 / 24000.0 - 0.25;
		t -= Math.floor(t);
		double angle = (t * 2 + 0.5 - Math.cos(t * Math.PI) / 2) / 3 * Math.PI * 2;
		double sx = -Math.sin(angle);
		turn(pos[0], pos[1], pos[2], sx > 0 ? -90 : 90, -Math.toDegrees(Math.asin(Math.cos(angle))));
		Thread.sleep(500);
		boolean ok = server(s -> {
			SpellCaster.clearCooldowns(player(s));
			return SpellCaster.press(player(s), SpellRegistry.get(Arcanum.id("stolen_sun")));
		});
		if (!ok) {
			throw new IllegalStateException("sort refusé");
		}
		Thread.sleep(2500);
		turn(pos[0], pos[1], pos[2], pos[3], pos[4]);
		Thread.sleep(300);
		lastClock = server(s -> s.overworld().getOverworldClockTime());
		server(s -> {
			SpellCaster.release(player(s), false);
			return null;
		});
	}

	private static void cloud(int ground, double seconds) throws Exception {
		server(s -> {
			ServerLevel level = s.overworld();
			var payload = new BlastPayload(++id, 0.5, ground, 0.5, 20261221L, level.getGameTime() - (long) (seconds * 20) + 10, BlastCloud.HEIGHT);
			for (ServerPlayer p : level.players()) {
				ServerPlayNetworking.send(p, payload);
			}
			return null;
		});
	}

	// ------------------------------------------------------------------ mesures

	private static void endTick(MinecraftServer server) {
		long took = System.nanoTime() - tickStart;
		if (!ticking) {
			return;
		}
		TICKS.add(took);
		if (took > 35_000_000L) {
			Arcanum.LOGGER.info("[labo] tick lent : {} ms, {}", took / 1_000_000, CrowdLab.doing());
			com.tsukanix.arcanum.arena.TickSpy.tell(14);
		}
		long clock = server.overworld().getOverworldClockTime();
		if (impactTick < 0 && Math.floorMod(clock, 24000L) == 18000L && clock != lastClock) {
			impactTick = TICKS.size() - 1; // le soleil a touché : le sort vient de faire tomber la nuit
		}
		Map<String, Integer> now = new HashMap<>();
		for (Entity e : server.overworld().getAllEntities()) {
			now.merge(kind(e), 1, Integer::sum);
		}
		now.forEach((k, v) -> PEAK.merge(k, v, Math::max));
	}

	private static String kind(Entity e) {
		return e instanceof ItemEntity ? "objets" : e instanceof ExperienceOrb ? "orbes" : e instanceof FallingBlockEntity ? "blocs qui tombent"
			: e instanceof Display ? "effets" : "autres";
	}

	static String ticks(int from, int to) {
		long[] t = TICKS.subList(from, to).stream().mapToLong(Long::longValue).sorted().toArray();
		double mean = Arrays.stream(t).average().orElse(0) / 1e6;
		return String.format(Locale.ROOT, "moyenne %.1f ms, 95 %% %.1f ms, pire %.1f ms, %d ticks sur %d au-dessus de 50 ms", mean,
			t[(int) (t.length * 0.95)] / 1e6, t[t.length - 1] / 1e6, Arrays.stream(t).filter(v -> v > 50_000_000L).count(), t.length);
	}

	static String fps(int seconds) throws Exception {
		synchronized (FRAMES) {
			FRAMES.clear();
			cpu = 0;
		}
		framing = true;
		Thread.sleep(seconds * 1000L);
		framing = false;
		long[] f;
		synchronized (FRAMES) {
			f = FRAMES.stream().mapToLong(Long::longValue).sorted().toArray();
		}
		double total = Arrays.stream(f).sum() / 1e9;
		return String.format(Locale.ROOT, "%.0f images/s (1 %% les plus lentes : %.1f ms, pire : %.0f ms ; fumée %.2f ms au rendu, %.2f ms à côté)", f.length / total,
			f[(int) (f.length * 0.99)] / 1e6, f[f.length - 1] / 1e6, cpu / 1e6 / f.length, BlastRenderer.workNanos() / 1e6);
	}

	// ------------------------------------------------------------------ outils

	static Path out() throws Exception {
		String out = System.getenv("ARCANUM_LAB_OUT");
		return out == null ? null : Files.createDirectories(Path.of(out));
	}

	static void shot(String name) throws Exception {
		Path dir = out() == null ? Files.createDirectories(Path.of("captures")) : out();
		CompletableFuture<Void> done = new CompletableFuture<>();
		MC.execute(() -> Screenshot.takeScreenshot(MC.gameRenderer.mainRenderTarget(), image -> {
			try (image) {
				image.writeToFile(dir.resolve(name + ".png"));
				done.complete(null);
			} catch (Exception e) {
				done.completeExceptionally(e);
			}
		}));
		done.get();
		Arcanum.LOGGER.info("[labo] capture {} ({} sprites, dont {} pour l'onde)", name, BlastRenderer.sprites(), BlastRenderer.ringSprites());
	}

	/** Attend que tous les tronçons visibles soient reçus et affichés. */
	static void settle() throws Exception {
		Thread.sleep(3000);
		int[] quiet = {0};
		int[] chunks = {-1};
		await(() -> {
			int n = MC.level.getChunkSource().getLoadedChunksCount();
			boolean calm = n == chunks[0] && client(() -> MC.levelRenderer.hasRenderedAllSections());
			chunks[0] = n;
			quiet[0] = calm ? quiet[0] + 1 : 0;
			return quiet[0] >= 60;
		}, 300);
		Arcanum.LOGGER.info("[labo] {} tronçons affichés", chunks[0]);
	}

	private static int ground(int x, int z) throws Exception {
		return server(s -> {
			s.overworld().getChunk(x >> 4, z >> 4);
			return s.overworld().getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
		});
	}

	/** Hauteur d'œil au-dessus de tout le relief entre l'impact et le joueur : on voit le pied du nuage. */
	private static int overlook(int distance) throws Exception {
		int top = 0;
		for (int x = 48; x <= distance + 16; x += 16) {
			for (int z = -16; z <= 16; z += 16) {
				top = Math.max(top, ground(x, z));
			}
		}
		return top + 14;
	}

	static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	static void command(String command) throws Exception {
		server(s -> {
			s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), command);
			return null;
		});
	}

	static <T> T server(Function<MinecraftServer, T> work) {
		MinecraftServer s = MC.getSingleplayerServer();
		return s.submit(() -> work.apply(s)).join();
	}

	static <T> T client(Supplier<T> work) {
		return MC.submit(work::get).join();
	}

	static void await(BooleanSupplier ready, int seconds) throws Exception {
		long end = System.nanoTime() + seconds * 1_000_000_000L;
		while (!ready.getAsBoolean()) {
			if (System.nanoTime() > end) {
				throw new IllegalStateException("attente trop longue");
			}
			Thread.sleep(25);
		}
	}
}
