package com.tsukanix.arcanum.client;

import static com.tsukanix.arcanum.client.BlastLab.await;
import static com.tsukanix.arcanum.client.BlastLab.client;
import static com.tsukanix.arcanum.client.BlastLab.command;
import static com.tsukanix.arcanum.client.BlastLab.look;
import static com.tsukanix.arcanum.client.BlastLab.player;
import static com.tsukanix.arcanum.client.BlastLab.server;
import static com.tsukanix.arcanum.client.BlastLab.settle;
import static com.tsukanix.arcanum.client.BlastLab.shot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.arena.Training;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Le laboratoire des sorts : tout se passe dans la salle d'entraînement (même décor, mêmes cibles, elle se répare seule).
 * Chaque sort est lancé six fois : vu par le lanceur, par la cible et de loin, de jour et de nuit. Les planches se font avec
 * {@code tools/labo/planche.py}.
 */
final class SpellLab {
	private static final Minecraft MC = Minecraft.getInstance();
	private static final String ROOM = "arcanum:training";
	private static final double X = 0.5;
	/** Le lanceur, et sa cible 10 blocs devant. */
	private static final double CASTER_Z = 36.5;
	/** Sorts de courte portée : le lanceur est plus près. */
	private static final java.util.Map<String, Double> CLOSE = java.util.Map.ofEntries(java.util.Map.entry("zenith_column", 20.0), java.util.Map.entry("sealed_court", 9.0), java.util.Map.entry("clear_rain", 9.0), java.util.Map.entry("silence_chains", 9.0), java.util.Map.entry("copper_swarm", 9.0),
		java.util.Map.entry("oath_bell", 9.0), java.util.Map.entry("falcon_shell", 19.0), java.util.Map.entry("heartwood_grove", 9.0), java.util.Map.entry("slow_hour", 8.0), java.util.Map.entry("ink_doubles", 9.0), java.util.Map.entry("water_lash", 5.0), 
		java.util.Map.entry("steel_fan", 6.0), java.util.Map.entry("mirror_palm", 7.0), java.util.Map.entry("life_thread", 9.0), java.util.Map.entry("stone_cohort", 24.0), java.util.Map.entry("first_dawn", 14.0), java.util.Map.entry("sky_whale", 12.0));
	/** Sorts brefs : leurs propres instants. */
	private static final java.util.Map<String, int[]> MOMENTS = java.util.Map.of("stone_cohort", new int[] {12, 24, 44, 70}, "first_dawn", new int[] {10, 30, 60, 120}, "sky_whale", new int[] {2, 8, 18, 36, 74}, "water_lash", new int[] {4, 6, 9, 11}, "steel_fan", new int[] {1, 3, 5, 12},
		"wind_crescent", new int[] {4, 11, 21, 30}, "snare_rune", new int[] {10, 21, 25, 29, 42},
		"afterimage", new int[] {2, 4, 6, 12, 18}, "mirror_palm", new int[] {2, 4, 5, 6, 8, 14}, "frost_mines", new int[] {5, 11, 18, 24, 27, 29, 40});
	/** La suite (une table ne prend que dix entrées). */
	private static final java.util.Map<String, int[]> MORE = java.util.Map.ofEntries(
		java.util.Map.entry("zenith_column", new int[] {12, 21, 24, 60, 120, 176, 196, 214}),
		java.util.Map.entry("scarlet_shot", new int[] {1, 2, 3, 5, 10}), java.util.Map.entry("ember", new int[] {2, 4, 6, 10, 22}), java.util.Map.entry("gust", new int[] {1, 3, 6, 10, 22}),
		java.util.Map.entry("rift", new int[] {3, 6, 10, 16, 24, 34, 48}), java.util.Map.entry("star_sigils", new int[] {2, 6, 20, 45, 72, 80}),
		java.util.Map.entry("ink_doubles", new int[] {6, 11, 16, 26, 40, 60}),
		java.util.Map.entry("clear_rain", new int[] {5, 20, 60, 120, 164, 185}),
		java.util.Map.entry("twin_gates", new int[] {4, 9, 14, 24, 40, 60}),
		java.util.Map.entry("sealed_court", new int[] {5, 14, 50, 130, 235, 262, 266, 272, 284}),
		java.util.Map.entry("silence_chains", new int[] {12, 22, 28, 34, 50, 88}),
		java.util.Map.entry("falcon_shell", new int[] {4, 8, 12, 16, 20, 24, 28, 34}),
		java.util.Map.entry("copper_swarm", new int[] {10, 24, 40, 44, 50, 60}),
		java.util.Map.entry("slow_hour", new int[] {10, 22, 40, 80, 138, 146}),
		java.util.Map.entry("wind_road", new int[] {10, 30, 60, 100, 160, 300}),
		java.util.Map.entry("oath_bell", new int[] {9, 14, 30, 60, 98, 108}),
		java.util.Map.entry("heartwood_grove", new int[] {15, 34, 44, 60, 130, 294}));
	private static final double TARGET_Z = 26.5;
	/** Instants des captures, en ticks après le départ du sort. */
	private static final int[] AFTER = {3, 10, 22, 45};

	private SpellLab() {
	}

	private static void enter() throws Exception {
		if (server(s -> Training.has(player(s)))) {
			return;
		}
		server(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			return Training.enter(player(s));
		});
		await(() -> server(s -> Training.has(player(s))), 120);
		BlastLab.dimension = ROOM;
		Thread.sleep(1000);
	}

	private static void hud(boolean shown) {
		client(() -> {
			if (MC.gui.hud.isHidden() == shown) {
				MC.gui.hud.toggle();
			}
			return null;
		});
	}

	private static void hour(long hour) throws Exception {
		server(s -> ArenaMaps.TRAINING.hour = hour);
		Thread.sleep(400);
	}

	private static Mannequin target(ServerLevel level, double x, double z) {
		return level.getEntitiesOfClass(Mannequin.class, new net.minecraft.world.phys.AABB(x - 3, 60, z - 3, x + 3, 70, z + 3)).stream()
			.min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(x, 64, z))).orElseThrow();
	}

	private static void ticks(int n) throws Exception {
		long end = server(s -> s.overworld().getGameTime()) + n;
		await(() -> MC.getSingleplayerServer().overworld().getGameTime() >= end, 60);
	}

	// ------------------------------------------------------------------ menus, partie, cartes

	/** Les pages du menu, puis une vraie partie de drapeau lancée depuis le menu. */
	static void armor() throws Exception {
		hud(false);
		command("time set noon");
		command("fill -8 199 -8 8 199 8 minecraft:smooth_stone");
		String[] sets = {"apprentice", "runeguard", "oath", "archmage"};
		for (int i = 0; i < sets.length; i++) {
			for (int back = 0; back < 2; back++) {
				String id = "arcanum:" + sets[i] + "_";
				command(String.format(java.util.Locale.ROOT, "summon minecraft:armor_stand %.1f 200 %d {Rotation:[%sf,0f],ShowArms:1b,NoBasePlate:1b,equipment:{"
					+ "head:{id:\"%shood\"},chest:{id:\"%srobe\"},legs:{id:\"%sleggings\"},feet:{id:\"%sboots\"}}}",
					i * 1.6 - 2.4, back * 3, back == 0 ? "180" : "0", id, id, id, id));
			}
		}
		look(0, -4.5, 200, 0, 0, 201);
		settle();
		shot("armures_face");
		look(0, 7.5, 200, 0, 3, 201);
		Thread.sleep(800);
		shot("armures_dos");
	}

	static void menu() throws Exception {
		hud(true);
		server(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			return null;
		});
		client(() -> {
			net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(com.tsukanix.arcanum.arena.MenuActionPayload.of("open"));
			return null;
		});
		await(() -> client(() -> MC.gui.screen() instanceof com.tsukanix.arcanum.client.pvp.ArcanumMenuScreen), 10);
		for (int page = 0; page < 3; page++) {
			int n = page;
			client(() -> {
				((com.tsukanix.arcanum.client.pvp.ArcanumMenuScreen) MC.gui.screen()).show(n);
				return null;
			});
			Thread.sleep(300);
			shot("menu_" + page);
		}
		ServerPlayer mage = server(s -> joined(s, "Mage"));
		client(() -> {
			MC.gui.setScreen(null);
			net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
				.send(new com.tsukanix.arcanum.arena.MenuActionPayload("pvp_start", "flag", "colosseum", 3, 0, false));
			return null;
		});
		await(() -> server(s -> com.tsukanix.arcanum.arena.Colosseum.fights(player(s))), 120);
		Thread.sleep(2500);
		shot("partie_0_choix");
		client(() -> {
			MC.gui.setScreen(null);
			return null;
		});
		BlastLab.dimension = "arcanum:colosseum";
		await(() -> server(s -> !com.tsukanix.arcanum.arena.Colosseum.isProtected(player(s))), 60);
		Thread.sleep(1500);
		shot("partie_1_combat");
		var plan = com.tsukanix.arcanum.arena.ArenaMaps.COLOSSEUM.plan;
		for (int team = 1; team <= 2; team++) {
			var base = plan.base(team);
			command("execute in arcanum:colosseum run tp " + server(s -> player(s).getScoreboardName()) + " " + (base.getX() + 0.5) + " " + base.getY() + " " + (base.getZ() + 9.5) + " 180 5");
			Thread.sleep(1200);
			shot("partie_2_drapeau_" + team);
		}
		server(s -> com.tsukanix.arcanum.arena.Colosseum.stop(s));
		server(s -> {
			s.getPlayerList().remove(mage);
			return null;
		});
		BlastLab.dimension = "minecraft:overworld";
	}

	/** Points de vue propres à une carte : nom, puis x, y, z de l'œil et x, y, z regardés. */
	private static final java.util.Map<String, Object[][]> VIEWS = java.util.Map.of("battlefield", new Object[][] {
		{"a_camp_ouest", -66, 70, 14, -84, 66, -6}, {"b_camp_est", 66, 70, 14, 84, 66, -6}, {"c_tente_ouest", -70, 66, -12, -78, 68, -26}, {"d_porte_est", 55, 66, 2, 66, 69, 0}, {"e_porte_ouest",
		-55, 66, 2, -66, 69, 0}, {"f_place", -16, 67, 16, 6, 72, -40}, {"g_place_sud", 4, 68, -18, 0, 71, 40}, {"h_place_haut", 0, 100, 34, 0, 64, -6}, {"i_menhirs", 24, 66, 6, 34, 66, -24},
		{"j_front_ouest", -42, 67, 5, -56, 66, -3}, {"k_front_est", 42, 68, -4, 56, 66, 3}, {"l_banniere", 38, 68, -24, 40, 70, -46}, {"m_sous_vague", 30, 66, -47, 48, 68, -48}, {"n_crete", 55, 79,
		-52, 24, 78, -52}, {"o_tour_siege", 56, 72, -20, 44, 70, -38}, {"p_tour_dedans", 45, 66, -24, 45, 74, -42}, {"q_cuirasse", 0, 67, -27, 0, 71, -50}, {"r_cuirasse_dedans", 0, 66, -36, 3, 70,
		-54}, {"s_cotes", 12, 66, -46, -8, 69, -46}, {"t_colosse", 26, 84, -22, -2, 74, -54}, {"u_main", 28, 69, -25, 19, 66, -31}, {"v_glace", 50, 68, -20, 58, 71, -31}, {"w_arbre", -38, 69, -8,
		-31, 72, -19}, {"x_entaille", 27, 65, -10, 50, 60, -19}, {"y_cratere", 30, 68, 6, 37, 62, 11}, {"z_trebuchet", 30, 68, -6, 43, 68, -14}, {"za_tranchee_ouest", -41, 62, 24, -30, 61, 26},
		{"zb_tranchee_est", 47, 62, 23, 57, 61, 21}, {"zc_boyau", 41, 61.5, 22, 37, 62, 13}, {"zd_carrefour", 9, 64, 32, -6, 65, 33}, {"ze_ruisseau", 64, 63, 34, 40, 64, 37}, {"zf_pont", 52, 67,
		33, 42, 64, 40}, {"zg_village_ouest", -24, 70, 44, -48, 67, 54}, {"zh_village_est", 62, 72, 40, 40, 66, 54}, {"zi_moulin", -46, 71, 34, -57, 76, 50}, {"zj_maison", 34, 66, 46, 33, 67, 54},
		{"zk_chapelle", 0, 66, 30, 0, 71, 44}, {"zl_nef", 5, 66, 39, -3, 69, 55}, {"zm_crypte", 4, 57.7, 40, -3, 57, 48}, {"zn_epee", 8, 80, 40, 0, 86, 84}, {"zo_casque", 0, 84, -34, 0, 90, -86},
		{"zp_ensemble", -58, 96, 44, 4, 68, -20}, {"zq_ensemble_est", 60, 94, 46, -4, 68, -20}, {"zr_loge", 9, 92, -90, -4, 91, -72}, {"zs_loge_fond", -6, 92, -75, 5, 91, -95}, {"zt_depuis_loge", 0, 91.6, -72, 0, 64, 6}, {"zu_tours_est", 44, 74, 14, 62, 74, 0}, {"zu_loin_ouest", -70, 86, 0, -104, 80, -6}, {"zv_dessus", 0, 200, 1, 0, 64, 0}, {"zw_berge", 30, 67, 34, 20, 66, 48}, {"zy_affiche", 44, 88, 26, -12, 66, -38}, {"zz_affiche_ouest", -50, 84, 20, 6, 68, -40}, {"zx_rempart", 63, 71, 28, 63, 70, 0}}, "bridge", new Object[][] {
		{"a_camp_ouest", -62, 68, 9, -84, 71, -4}, {"b_camp_est", 62, 68, 9, 84, 71, -4}, {"c_porte_ouest", -34, 67, -4, -50, 72, 2}, {"d_porte_est", 34, 67, -4, 50, 72, 2},
		{"e_tablier", 27, 66, -3, -30, 68, 2}, {"f_breche", 37, 66, -1, 26, 63, 3}, {"g_place", -13, 67, 14, 8, 76, -40}, {"h_place_sud", 8, 67, -14, -8, 69, 26},
		{"i_place_haut", 0, 96, 30, 0, 66, -12}, {"j_arcade", 16, 65.7, 20, -4, 67, 25.5}, {"k_echoppes", 30, 65.7, 5, 36, 66, 13}, {"l_corniche", 28, 75, 12, 4, 74, 28},
		{"m_corniche_abri", -16, 75, 20, -30, 75, 12}, {"n_hune", 29, 83, -15, 2, 84, -48}, {"o_chaine", 38, 83, -15, 24, 86, -19}, {"p_epaule", 27, 84, -44, 0, 90, -46},
		{"q_visage", 0, 78, -14, 0, 90, -48}, {"r_coursive", 20, 65.7, -36, -10, 66, -37}, {"s_passerelle", 32, 65.7, -12, 20, 72, -46}, {"t_genoux", 1, 50, -8, 4, 60, -40},
		{"ta_genoux_nord", -12, 51, -22, 8, 58, -40}, {"u_cale", -12, 55, 9, 8, 54, -6}, {"v_galerie", 16, 60, -16, -12, 59, -20}, {"w_galerie_sud", 42, 60, 16, 24, 60, 16},
		{"x_suspendue", 32, 55, 0, 8, 54, 1}, {"y_contrepoids", 53, 56, 7, 46, 54, -6}, {"z_reserve", 58, 55, 9, 69, 54, 4}, {"za_escalier", 59, 55, 0, 70, 62, 0},
		{"zb_tour_salle", 46, 66, 15, 53, 68, 11}, {"zc_hourd", 49, 82.7, -19, 30, 76, -10}, {"zd_ronde", 49, 75, 0, 49, 76, 14}, {"ze_chemin_cour", 80, 71, -15, 58, 70, -12},
		{"zf_maison", 36, 66, -8, 40, 67, -16}, {"zg_maison_dedans", 40, 66, -12, 37, 65, -18}, {"zh_grue", 70, 76, -26, 60, 72, -16}, {"zi_dessous", 48, 34, 44, 0, 52, 0},
		{"zj_dessous_nord", -46, 40, -36, 0, 54, -8}, {"zk_jambes", 0, 30, 52, 0, 44, 8}, {"zl_dessus", 0, 190, 1, 0, 64, 0}, {"zm_ouest", -110, 104, 52, 0, 66, -6},
		{"zn_sud", 14, 96, 82, 0, 66, -10}, {"zo_large", -44, 88, 26, 14, 70, -24}, {"zp_large_est", 46, 84, 30, -10, 72, -26}, {"zq_bas", -34, 58, 40, 6, 64, -10},
		{"zr_loge", 11, 92, 66, -5, 91, 46}, {"zs_loge_fond", -8, 92, 48, 4, 92, 70}, {"zt_depuis_loge", 0, 91.7, 47, 0, 72, -20}, {"zu_loge_dehors", 22, 94, 22, 0, 90, 56},
		{"zv_loin", 76, 86, -30, -60, 60, -84}, {"zw_porteur", 30, 52, 22, 38, 50, 13}}, "library", new Object[][] {
		{"a_camp_ouest", -61, 70, 32, -74, 68, -4}, {"b_camp_est", 61, 70, 32, 74, 68, -4}, {"c_salle", -17, 67, 12, 12, 73, -14}, {"d_salle_haut", 0, 89, 20, 0, 64, -4},
		{"e_coupole", 0, 66, 14, 0, 100, -8}, {"f_galerie", 24, 74, 3, 13, 73, -21}, {"g_cascade", 0, 74, -23, 0, 74, -50}, {"h_cascade_bas", 12, 66, -30, 0, 72, -48},
		{"i_allee", 34, 66, 0, 66, 70, 1}, {"j_allee_ouest", -34, 66, 0, -66, 70, 1}, {"k_rangs", 34, 67, 13, 52, 67, 13}, {"l_livre_perdu", 37, 67, 20, 50, 66, 29},
		{"m_livre_perdu_ouest", -37, 67, -20, -50, 66, -29}, {"n_passerelle", 36, 74, 9, 58, 73, 9}, {"o_haut_pont", 28, 82, 34, 46, 80, 36}, {"p_tour", 30, 78, 38, 42, 74, 43},
		{"q_jardin", 18, 67, 30, 0, 71, 42}, {"r_arbre_haut", 10, 82, 28, 0, 82, 40}, {"s_reserve", -7, 60, 6, 3, 57, -4}, {"t_couloir", 17, 58, 1, 44, 57, 0},
		{"ta_cage", 46, 58, -7, 36, 57, 6}, {"tb_racines", 8, 59, 40, 0, 58, 47}, {"u_dessus", 0, 170, 1, 0, 64, 0}, {"v_ouest", -140, 115, 50, 0, 72, 0},
		{"w_sud", 20, 125, 120, 0, 75, 0}, {"x_biais", -16, 84, 14, 8, 70, -14}, {"xa_ensemble", 2, 85, 21, 0, 74, -20}, {"y_arcade", 70, 67, -13, 95, 70, -12}, {"ya_arcade_sud", 24, 67, 44, 25, 70, 70},
		{"z_loge", 12, 90, -76, -5, 89, -54}, {"za_loge_fond", -10, 91, -56, 4, 89, -80}, {"zb_depuis_loge", 0, 90, -54, 0, 66, 2}, {"zc_balcon", 62, 74, 34, 70, 67, -4},
		{"zd_fond", 32, 67, 44, 34, 68, 24}, {"zi_globe", 21, 67, 30, 32, 68, 22}, {"zj_globe_nord", 22, 67, -31, 32, 68, -20}, {"zk_colimacon", 42, 66, 37, 40, 69, 45}, {"zl_ouest_haut", -60, 86, 2, -30, 72, -20}, {"ze_large", 54, 84, 14, 24, 72, -22}, {"zf_large_ouest", -54, 84, 14, -24, 72, -22}, {"zg_facade", 0, 82, 10, 0, 90, -50}, {"zh_vers_salle", 45, 68, 3, 0, 72, 0}}, "necropolis", new Object[][] {
		{"a_camp_ouest", -68, 68, 10, -84, 70, -3}, {"b_camp_est", 68, 68, 10, 84, 70, -3}, {"c_place", -19, 67, 13, 14, 71, -18}, {"d_place_haut", 0, 90, 36, 0, 64, -6},
		{"e_chapelle", 0, 67, -20, 0, 76, -56}, {"f_nef", -4, 66, -38, 3, 71, -62}, {"g_avenue", 24, 67, 1, 48, 70, 0}, {"h_avenue_ouest", -24, 67, 1, -48, 70, 0},
		{"i_cour_est", 34, 67, -35, 46, 71, -46}, {"j_cour_ouest", -34, 67, -35, -46, 71, -46}, {"k_butte", 36, 74, 26, 52, 79, 56}, {"l_butte_ouest", -36, 74, 26, -52, 79, 56},
		{"m_lac", -13, 73, 27, 5, 63, 48}, {"n_fente", 9, 67, 31, 8, 58, 42}, {"o_grotte", -11, 57, 45, 6, 57, 45}, {"p_anneau", 11, 57, 4, 4, 57, -12},
		{"q_salle_est", 23, 57, 5, 33, 57, -5}, {"r_salle_ouest", -23, 57, 5, -33, 57, -5}, {"s_cimetiere", 35, 57, -9, 45, 57, -19}, {"t_couloir", 9, 57, -31, 30, 57, -31},
		{"u_dessus", 0, 185, 1, 0, 64, 0}, {"v_ouest", -140, 115, 60, 0, 72, 0}, {"w_sud", 20, 115, 125, 0, 72, 0}, {"x_biais", -50, 96, 44, 8, 66, -14},
		{"y_loge", 9, 97, -94, -3, 96, -71}, {"ya_loge_fond", -8, 97, -74, 3, 96, -97}, {"yb_depuis_loge", 0, 96, -72, 0, 68, 10}, {"z_beffroi", 13, 82, -35, 0, 66, 10},
		{"za_tour", 13, 66, -33, 12, 71, -37}, {"zb_pont", 52, 72, -9, 52, 70, -40}, {"zc_terrasse", 40, 72, -52, 58, 71, -42}, {"zd_tombes", 30, 67, 25, 45, 65, 10},
		{"ze_tombes_ouest", -30, 67, 25, -45, 65, 10}, {"zf_rempart", 63, 72, 30, 63, 70, -10}, {"zg_mausolee", 44, 66, 1, 52, 63, -2}, {"zh_rue", 21, 67, -23, 21, 70, -60},
		{"zi_aurore", 0, 70, 24, -10, 104, -90}, {"zj_salle_vide", 51, 57, 38, 54, 57, 45}, {"zk_loge_dehors", 0, 84, -40, 0, 94, -84}, {"zl_tombeau_vide", 50, 78, 47, 50, 80, 60}, {"zm_large", 24, 80, 26, -12, 76, -48}, {"zn_large_ouest", -60, 76, 22, -8, 76, -40}, {"zo_pleureuse", 41, 73, -35, 47, 76, -47}}, "world_trees", new Object[][] {
		{"a_camp_ouest", -87, 70, 9, -60, 68, 0}, {"b_camp_est", 87, 70, 9, 60, 68, 0}, {"c_porte", 74, 66, 0, 40, 67, 0}, {"d_scene", -23, 66, 9, 20, 70, -8},
		{"e_scene_haut", 0, 98, 34, 0, 64, -4}, {"f_nord", 5, 68, -14, 0, 80, -48}, {"g_passerelle", 43, 79, -14, 0, 77, -48}, {"h_pont", 47, 79, 14, 56, 78, 0},
		{"i_source_sol", -36, 67, 26, -44, 64, 34}, {"j_source_milieu", 38, 80, 17, 46, 77, 22}, {"k_source_haut", 9, 95, -40, 0, 90, -48}, {"l_spirale", 38, 66, -28, 31, 73, -24},
		{"m_terrier", 57, 58, -17, 42, 58, -11}, {"n_terrier_sud", 49, 59, 5, 49, 58, -10}, {"o_cabane", 66, 81, -30, 72, 79, -36}, {"p_cabane_ouest", -28, 82, 47, -35, 78, 40},
		{"q_branche", 38, 93, -16, 56, 91, 0}, {"r_branche_sud", -20, 93, 38, 0, 90, 56}, {"s_racine", 78, 68, 36, 50, 76, 23}, {"t_loge", 0, 105, -82, 0, 104, -100},
		{"u_dessus", 0, 190, 1, 0, 64, 0}, {"v_ouest", -150, 115, 50, 0, 80, 0}, {"w_sud", 20, 130, 135, 0, 75, 0}, {"x_biais", -40, 100, 46, 14, 66, -20},
		{"y_arbre_mere", 0, 92, -20, 0, 104, -90}, {"z_dessous", 130, 55, -70, 40, 70, 0}, {"za_sous_bois", 30, 67, 20, 60, 72, 30}, {"zb_sous_bois_ouest", -48, 67, -37, -20, 72, -50},
		{"zc_champignons", 40, 66, -40, 50, 71, -30}, {"zd_cachette", 46, 66, 20, 41, 66, 18}, {"ze_sud", 4, 67, 24, 0, 80, 56}, {"zg_clairiere", -19, 80, 25, 14, 74, -22}, {"zh_large", 25, 90, 15, -24, 78, -20}, {"zi_dehors", -128, 84, -70, 0, 84, 0}, {"zf_tronc_couche", 12, 66, -24, 20, 65, -37}}, "cathedral", new Object[][] {
		{"a_camp_ouest", -72, 78, 10, -84, 88, -2}, {"b_camp_est", 72, 78, 10, 84, 88, -2}, {"c_nef_nord", 0, 67, 22, 0, 82, -58}, {"d_coeur", -20, 67, 15, 14, 74, -14},
		{"e_nef_sud", 0, 70, -20, 0, 88, 64}, {"f_transept_est", 13, 67, -3, 70, 80, 4}, {"g_transept_ouest", -13, 67, -3, -70, 80, 4}, {"h_pont", 42, 78, 10, -10, 72, -4},
		{"i_vanne", 37, 78, -29, 42, 77, -44}, {"j_vanne_sud", 0, 78, 43, 0, 90, 64}, {"k_crypte", -13, 55, -16, 12, 53, 14}, {"l_crypte_nef", 0, 54, 14, 0, 54, 46},
		{"m_crypte_tombes", 58, 55, 34, 38, 53, 42}, {"n_citerne", 38, 55, -58, 54, 54, -40}, {"o_tribune", 28, 78, 58, 32, 77, 26}, {"p_tribune_livres", 60, 78, 36, 52, 77, 28},
		{"q_bas_cote", 27, 67, 58, 38, 66, 26}, {"r_bas_cote_ouest", -27, 67, -58, -30, 66, -28}, {"s_cloitre", 60, 78, -38, 44, 66, -52}, {"t_cloitre_bas", 38, 67, -37, 52, 68, -52},
		{"u_dessus", 0, 190, 1, 0, 64, 0}, {"v_ouest", -150, 115, 50, 0, 80, 0}, {"w_sud", 20, 120, 135, 0, 85, 0}, {"x_biais", -20, 100, 9, 12, 66, -10},
		{"y_loge_dedans", 6, 102, -94, 0, 101, -73}, {"ya_loge_fond", 6, 102, -75, -2, 102, -99}, {"yb_depuis_loge", 0, 101, -76, 0, 76, 40}, {"z_descente", 7, 67, 23, 0, 58, 38},
		{"za_sacristie", 70, 67, -20, 79, 67, 22}, {"zb_terrasse", 30, 90, 40, 54, 104, 54}, {"zc_puits_sud", 36, 78, 36, 43, 66, 43}, {"zd_colimacon", 40, 69, 20, 30, 72, 30},
		{"ze_nord_ouest", -120, 100, -90, 0, 85, 0}, {"zf_tour", 100, 84, 96, 54, 100, 54}, {"zg_grand_escalier", 50, 67, 4, 70, 82, 0}, {"zh_camp_lateral", 78, 78, 40, 70, 78, 26},
		{"zi_voile", 34, 67, -54, 30, 67, -64}, {"zj_nef_large", -15, 82, 38, 6, 74, -30}, {"zk_sortie_camp", 66, 78, 0, 20, 74, 0}, {"zm_orgue", 0, 72, -24, 0, 86, -60}, {"zn_haut_nef", -7, 88, 27, 6, 72, -16}, {"zo_haut_transept", 13, 95, 8, -40, 74, -4}, {"zp_haut_croisee", 0, 93, 9, 0, 74, -40}, {"zq_haut_est", -13, 95, 8, 40, 74, -4}, {"zl_vitraux_bas", 4, 67, 50, 0, 69, 64}}, "forge", new Object[][] {
		{"a_camp_ouest", -90, 74, 14, -60, 68, 0}, {"b_camp_est", 90, 74, 14, 60, 68, 0}, {"c_chaussee", -58, 70, 0, 0, 68, 0}, {"d_scene", -22, 67, 6, 20, 68, -8},
		{"e_scene_haut", 0, 90, 34, 0, 64, 0}, {"f_fourneau", 6, 70, -36, 0, 74, -60}, {"g_viaduc", 30, 74, -40, 64, 70, -47}, {"h_reserve", 57, 70, -47, 70, 69, -47},
		{"i_moules_est", 32, 64, -22, 44, 60, -36}, {"j_moules_ouest", -32, 64, -22, -44, 60, -36}, {"k_anneau", -30, 55, 8, -16, 54, 22}, {"l_chambre", -13, 54, 3, 6, 53, -4},
		{"m_marteau", 10, 72, 34, 0, 80, 54}, {"n_forge_sud", 30, 71, 34, 44, 71, 46}, {"o_bas_sud", 50, 62, 22, 26, 56, 24}, {"p_chute", 14, 76, -42, 26, 72, -72},
		{"q_atelier_ouest", -72, 70, 21, -86, 69, 21}, {"r_atelier_est", 72, 70, 21, 86, 69, 21}, {"s_epees", 40, 70, -12, 62, 78, 0}, {"t_loge", 0, 91, -88, 0, 90, -104},
		{"u_dessus", 0, 170, 1, 0, 64, 0}, {"v_ouest", -140, 120, 50, 0, 70, 0}, {"w_sud", 20, 125, 130, 0, 70, 0}, {"x_cratere", -60, 100, 50, 20, 60, -20},
		{"y_loge_dehors", 0, 84, -40, 0, 92, -84}, {"z_bassin", 4, 68, 4, 11, 63, 11}}, "citadel", new Object[][] {
		{"a_camp", -92, 76, -14, -30, 74, 4}, {"b_porte", -62, 68, 3, -40, 74, 0}, {"c_breche", -58, 72, 40, -30, 70, 30}, {"d_tour_siege", -60, 74, -42, -40, 76, -28},
		{"e_ronde", -33, 80, -64, -33, 80, 0}, {"f_cour", -24, 72, -24, 34, 74, 8}, {"g_escalier", 6, 66, 4, 40, 76, 0}, {"h_donjon", 40, 84, 30, 66, 88, 0},
		{"i_haute_cour", 90, 82, -34, 50, 74, 10}, {"j_grande_salle", 57, 83, 9, 74, 86, -6}, {"k_salle_basse", 57, 74, -6, 75, 73, 6}, {"l_cave", 58, 66, -7, 74, 65, 7},
		{"m_egout", -34, 60, 58, 0, 60, 58}, {"n_sape", -38, 60, -58, -14, 62, -58}, {"o_chapelle", -8, 70, -40, 14, 70, -54}, {"p_chantier", -26, 74, 34, 0, 68, 56},
		{"q_tranchee", -61, 63, 43, -58, 62, 30}, {"r_loge_dehors", 0, 82, -30, 0, 94, -90}, {"s_loge_fond", 0, 93, -87, 0, 93, -105}, {"t_loge_cote", -11, 93, -102, 6, 93, -86},
		{"u_dessus", -20, 150, 0, 10, 64, 0}, {"v_ouest", -150, 120, 40, 0, 76, 0}, {"w_sud", 30, 130, 120, 20, 70, 0}, {"x_est", 140, 130, -60, 40, 76, 0},
		{"y_salle_porte", -30, 80, 14, -34, 79, -14}, {"z_trebuchet", -84, 74, 56, -66, 76, 44}}, "sand_temple", new Object[][] {
		{"a_camp_ouest", -67, 70, 26, -82, 66, -4}, {"b_camp_est", 67, 70, 26, 82, 66, -4}, {"c_porte_est", 40, 67, 1, 66, 74, 0}, {"d_cour", -20, 67, 3, 14, 72, -14},
		{"e_cour_haut", 0, 78, 24, 0, 66, -20}, {"f_coupole", 4, 66, 14, -4, 92, -6}, {"g_galerie", 29, 74, 11, 16, 73, 27}, {"h_galerie_bas", 31, 66, 4, 22, 66, 24},
		{"i_facade", 0, 76, -30, 0, 88, -66}, {"j_facade_bas", 2, 66, -38, 6, 78, -66}, {"k_fouilles", 41, 76, -60, 52, 60, -46}, {"l_fouilles_bas", 45, 64, -44, 55, 62, -52},
		{"m_maison", 36, 76, -34, 50, 76, -18}, {"n_toit", 54, 82, -27, 30, 72, -8}, {"o_rempart", 63, 74, 44, 62, 78, 0}, {"p_avenue", 38, 67, -3, 56, 70, 5},
		{"q_marche", 28, 72, 58, 44, 67, 42}, {"r_marche_ouest", -54, 73, 34, -38, 66, 50}, {"s_oasis", 25, 69, 34, 0, 68, 50}, {"t_colosse", 5, 76, 33, 0, 76, 66},
		{"u_dessus", 0, 190, 1, 0, 64, 0}, {"v_ouest", -140, 115, 50, 0, 72, 0}, {"w_sud", 20, 125, 130, 0, 75, 0}, {"x_biais", -44, 100, 44, 14, 66, -20},
		{"y_nord_est", 78, 96, -60, 20, 70, -10}, {"za_loge_dedans", 12, 98, -94, -4, 96, -70}, {"zb_loge_fond", 0, 97, -71, 0, 97, -97}, {"zc_loge_vue", 0, 96, -70, 0, 66, 0},
		{"zd_reservoir", -13, 57, -10, 8, 54, 6}, {"ze_jarres", 43, 57, -20, 54, 54, -24}, {"zf_tombeau", 0, 58, 26, 0, 55, 41}, {"zg_puits", 30, 56, -38, 24, 56, -44},
		{"zh_puits_haut", 31, 68, -36, 25, 65, -42}, {"zi_couloir", 78, 55, -34, 66, 55, -24}, {"zj_descente_marche", 48, 67, 35, 36, 58, 35}, {"zk_descente_camp", 80, 67, -51, 80, 58, -38},
		{"zl_parvis", 21, 68, -40, 4, 69, -58}, {"zm_terrasse", 30, 74, -60, 0, 76, -64}, {"zn_salle_basse", 44, 66, -26, 54, 65, -14}, {"zo_breche", 52, 76, 50, 76, 67, 56}, {"zp_sud_ouest", -80, 100, 60, -20, 70, 10}}, "sky_isles", new Object[][] {
		{"a_camp_ouest", -50, 71, 14, -80, 70, -2}, {"b_camp_est", 50, 71, 14, 80, 70, -2}, {"c_place_est", 62, 66, 5, 80, 71, -4}, {"d_navire", 104, 74, 24, 84, 72, 0},
		{"e_pont_navire", 86, 71, 14, 87, 70, -8}, {"f_scene", -15, 69, 9, 10, 68, -22}, {"g_anneau", -9, 67, -6, 3, 74, -24}, {"h_grand_escalier", 9, 67, 7, -2, 69, 26},
		{"i_galerie", 8, 66, 4, 22, 68, 12}, {"j_nord_ouest", -26, 88, -36, -46, 76, -62}, {"k_nord_est", 26, 88, -36, 46, 76, -62}, {"l_tour_haut", 48, 89, -63, 0, 66, 0},
		{"m_tour_dedans", 47, 72, -62, 52, 75, -67}, {"n_sud_ouest", -20, 74, 36, -46, 70, 62}, {"o_sud_est", 24, 72, 38, 48, 70, 64}, {"p_moulin", 34, 62, 56, 50, 70, 65},
		{"q_dessous", -30, 40, 30, 10, 58, -10}, {"r_dessous_est", 40, 36, 34, 66, 56, 0}, {"s_dessous_milieu", 34, 44, -22, 0, 52, 0}, {"t_loge_dehors", 14, 88, -62, 0, 98, -100},
		{"ta_loge_dedans", 11, 92, -94, -6, 91, -101}, {"tb_loge_fond", -9, 92, -106, 6, 92, -90}, {"u_dessus", 0, 185, 1, 0, 64, 0}, {"v_ouest", -140, 110, 50, 0, 70, 0},
		{"w_sud", 20, 110, 140, 0, 70, 0}, {"x_biais", -34, 92, 40, 12, 66, -16}, {"y_maison", 72, 67, 1, 78, 67, 9}, {"za_escalier_haut", 0, 74, 28, 0, 70, -20}, {"zb_bord", 26, 66, -3, 66, 66, 0}});

	/** Le dos du Léviathan, une fois monté. */
	private static final Object[][] BACK_VIEWS = {
		{"a_large", -46, 118, 34, 0, 100, -4}, {"b_flanc", 52, 98, -10, 0, 98, -8}, {"c_tete", -24, 108, -74, 0, 100, -40}, {"d_queue", 26, 116, 84, 0, 100, 30}, {"e_arrivee", 0, 106, 30, 0, 104, 0},
		{"f_marche", 3, 106, 2, 0, 104, -28}, {"g_corvin", 4, 106, -20, 0, 104, -34}, {"h_dessous", 30, 78, -30, 0, 96, 0}, {"i_dessus", 0, 175, 1, 0, 100, 0}, {"j_oeil", 34, 100, -58, 12, 99, -48}};

	/** Le bras de la géante, posé contre la place. */
	private static final Object[][] ARM_VIEWS = {{"a_place", 6, 66, -4, -20, 72, -26}, {"b_coude", -8, 72, -18, -26, 73, -30}, {"c_epaule", -26, 74, -27, -12, 80, -43}, {"d_nuque", -10, 81, -42, 11, 82, -46},
		{"e_large", -44, 92, 8, -8, 76, -38}, {"f_dessus", -8, 110, -34, -8, 64, -36}};

	/** Va au point de vue dont le nom commence ainsi. */
	private static void view(String id, String start) throws Exception {
		for (Object[] v : VIEWS.get(id)) {
			if (v[0].toString().startsWith(start)) {
				double[] n = java.util.Arrays.stream(v).skip(1).mapToDouble(o -> ((Number) o).doubleValue()).toArray();
				look(n[0] + 0.5, n[2] + 0.5, n[1] - 1.62, n[3] + 0.5, n[5] + 0.5, n[4]);
				settle();
			}
		}
	}

	/** Une carte vue d'en haut, des bords, du sol et de chaque point d'apparition. */
	/** Le lieu d'un raid tel que le monde l'a vraiment généré, le plus proche de l'apparition. */
	static void site(String raid) throws Exception {
		hud(false);
		int[] at = server(s -> {
			player(s).setGameMode(GameType.SPECTATOR);
			var p = com.tsukanix.arcanum.world.RaidSite.nearest(s.overworld(), raid, new net.minecraft.core.BlockPos(0, 70, 0));
			if (p == null) {
				return null;
			}
			s.overworld().getChunk(p.getX() >> 4, p.getZ() >> 4);
			return new int[] {p.getX(), p.getZ()};
		});
		if (at == null) {
			throw new IllegalStateException("Aucun lieu pour " + raid);
		}
		com.tsukanix.arcanum.Arcanum.LOGGER.info("[labo] lieu {} : {} {}", raid, at[0], at[1]);
		double x = (at[0] >> 4 << 4) + 8.5;
		double z = (at[1] >> 4 << 4) + 8.5;
		look(x, z - 40, 200, x, z, 100);
		settle();
		int y = server(s -> {
			for (int h = 318; h > 50; h--) {
				for (int dz = -14; dz <= 14; dz++) { // le sceau n'est pas toujours au milieu
					if (com.tsukanix.arcanum.world.RaidSeal.at(s.overworld().getBlockState(net.minecraft.core.BlockPos.containing(x, h, z + dz))) != null) {
						return h;
					}
				}
			}
			throw new IllegalStateException("Pas de sceau : " + s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, (int) x, (int) z));
		});
		int n = 0;
		for (double[] v : new double[][] {{0, 30, -38}, {34, 16, 20}, {-30, 8, -26}, {0, 2.5, -24}, {5, 1.7, 5}, {0, 1.7, 17}}) {
			look(x + v[0], z + v[2], y + v[1], x, z, y + (n < 3 ? 3 : 1));
			settle();
			shot("lieu_" + raid + "_" + n++);
		}
	}

	static void map(String id) throws Exception {
		var map = com.tsukanix.arcanum.arena.ArenaMaps.byId(id);
		hud(false);
		boolean[] ready = {false};
		server(s -> {
			map.prepare(map.level(s), l -> ready[0] = true);
			return null;
		});
		await(() -> ready[0], 180);
		BlastLab.dimension = "arcanum:" + id;
		server(s -> {
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		var c = map.plan.center();
		double half = 0;
		for (var p : map.plan.spawns()) {
			half = Math.max(half, Math.sqrt(p.distSqr(c)));
		}
		half = Math.max(30, half);
		int n = 0;
		for (double[] v : new double[][] {{0, 1.5, 0.01}, {0.9, 0.7, 0.9}, {-0.9, 0.7, -0.9}, {1.0, 0.25, 0}, {0, 0.25, 1.0}, {-0.5, 0.12, 0.5}}) {
			look(c.getX() + v[0] * half, c.getZ() + v[2] * half, c.getY() + v[1] * half, c.getX() + 0.5, c.getZ() + 0.5, c.getY() + 1);
			settle();
			shot("carte_" + id + "_vue_" + n++);
		}
		var spawns = map.plan.spawns();
		for (int i = 0; i < spawns.size(); i += Math.max(1, spawns.size() / 6)) {
			var p = spawns.get(i);
			look(p.getX() + 0.5, p.getZ() + 0.5, p.getY() + 1.62, c.getX() + 0.5, c.getZ() + 0.5, c.getY() + 2);
			settle();
			shot("carte_" + id + "_sol_" + i);
		}
		String only = java.util.Objects.requireNonNullElse(System.getenv("ARCANUM_LAB_ONLY"), ""); // quelques vues : « g_,q_,zk_ »
		for (Object[] v : VIEWS.getOrDefault(id, new Object[0][])) {
			if (!only.isEmpty() && java.util.Arrays.stream(only.split(",")).noneMatch(v[0].toString()::startsWith)) {
				continue;
			}
			double[] n6 = java.util.Arrays.stream(v).skip(1).mapToDouble(o -> ((Number) o).doubleValue()).toArray();
			look(n6[0] + 0.5, n6[2] + 0.5, n6[1] - 1.62, n6[3] + 0.5, n6[5] + 0.5, n6[4]);
			settle();
			shot("carte_" + id + "_lieu_" + v[0]);
		}
		if (map.falls != null && map.plan.hiddenPiece() >= 0) { // le morceau caché
			server(s -> {
				map.falls.raise(map.level(s), map.plan.hiddenPiece(), false);
				return null;
			});
			Thread.sleep(25_000); // le morceau arrive par vagues
			await(() -> map.repair.idle(), 60);
			for (Object[] v : id.startsWith("bridge") ? ARM_VIEWS : BACK_VIEWS) {
				double[] at = java.util.Arrays.stream(v).skip(1).mapToDouble(o -> ((Number) o).doubleValue()).toArray();
				look(at[0] + 0.5, at[2] + 0.5, at[1] - 1.62, at[3] + 0.5, at[5] + 0.5, at[4]);
				settle();
				shot("carte_" + id + "_dos_" + v[0]);
			}
		}
		if (map.tide != null) { // l'alerte, la lave au plus haut, puis la nuit
			String[] some = {"c_", "d_", "f_", "k_", "o_", "u_", "x_", "z_"};
			view(id, "c_");
			server(s -> com.tsukanix.arcanum.arena.ArenaTide.raise(map.level(s), 3, 20 * 600));
			Thread.sleep(600);
			hud(true);
			shot("carte_" + id + "_alerte");
			hud(false);
			view(id, "g_");
			shot("carte_" + id + "_alerte_haut");
			await(() -> map.tide.phase() == com.tsukanix.arcanum.arena.ArenaTide.Phase.HIGH, 60);
			for (String v : some) {
				view(id, v);
				shot("carte_" + id + "_lave_" + v);
			}
			server(s -> {
				com.tsukanix.arcanum.arena.ArenaTide.lower(map.level(s));
				return null;
			});
			await(() -> map.tide.calm(), 60);
			long day = map.hour;
			map.hour = 18000;
			for (String v : some) {
				view(id, v);
				shot("carte_" + id + "_nuit_" + v);
			}
			map.hour = day;
		}
		if (!map.plan.lodge().equals(map.plan.center())) {
			var p = map.plan.lodge();
			look(p.getX() + 0.5, p.getZ() + 0.5, p.getY() + 1.62, c.getX() + 0.5, c.getZ() + 0.5, c.getY());
			settle();
			shot("carte_" + id + "_loge");
		}
		server(s -> {
			player(s).teleportTo(s.overworld(), 0.5, 100, 0.5, Set.of(), 0F, 0F, true);
			map.release(s);
			return null;
		});
		BlastLab.dimension = "minecraft:overworld";
	}

	/** Un raid : la première vague, puis le boss seul, chaque attaque prise à l'annonce, au coup et après, et sa chute. */
	static void raid(String id) throws Exception {
		hud(true);
		server(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			return null;
		});
		BlastLab.say("arcanum raid start " + id + " waves");
		await(() -> server(s -> com.tsukanix.arcanum.raid.Raids.of(player(s)) != null), 180);
		BlastLab.dimension = "arcanum:" + id + "_raid";
		await(() -> server(s -> com.tsukanix.arcanum.raid.Raids.of(player(s)).alive() > 0), 60);
		for (int i = 0; i < 4; i++) {
			ticks(i > 0 ? 35 : id.equals("bridge") ? 220 : 10); // le pont est long
			watch("");
			shot("raid_" + id + "_vague_" + i);
		}
		server(s -> com.tsukanix.arcanum.raid.Raids.stop(s));
		Thread.sleep(1500);
		BlastLab.say("arcanum raid start " + id + " boss");
		BlastLab.say("effect give @s minecraft:resistance infinite 3 true"); // le mage du laboratoire ne sort pas des zones
		await(() -> server(s -> com.tsukanix.arcanum.raid.Raids.of(player(s)) != null), 180);
		await(() -> server(s -> com.tsukanix.arcanum.raid.Raids.of(player(s)).alive() > 0), 60);
		ticks(5);
		watch("boss");
		ticks(4);
		shot("raid_" + id + "_boss_arrive");
		moves(id, true);
		shot("raid_" + id + "_fin");
		server(s -> com.tsukanix.arcanum.raid.Raids.stop(s));
		BlastLab.dimension = "minecraft:overworld";
	}

	/** Toutes les étapes d'un raid avant son boss, l'une après l'autre : quatre vues chacune, et les gestes d'un gardien s'il y en a un. */
	static void stages(String id) throws Exception {
		hud(true);
		server(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			return null;
		});
		BlastLab.say("arcanum raid start " + id);
		BlastLab.say("effect give @s minecraft:resistance infinite 3 true");
		await(() -> server(s -> com.tsukanix.arcanum.raid.Raids.of(player(s)) != null), 180);
		BlastLab.dimension = "arcanum:" + id + "_raid";
		for (int stage = 0; stage < 8; stage++) {
			await(() -> server(s -> com.tsukanix.arcanum.raid.Raids.of(player(s)).fighting()), 60);
			for (int i = 0; i < 4; i++) {
				ticks(i == 0 ? 12 : 45);
				watch(server(s -> com.tsukanix.arcanum.raid.Raids.of(player(s)).creatures().stream().anyMatch(c -> c.boss() && !c.isInvisible())) ? "boss" : "");
				ticks(2);
				shot("raid_" + id + "_etape" + stage + "_" + i);
			}
			moves(id + "_etape" + stage, false);
			if (!server(s -> com.tsukanix.arcanum.raid.Raids.of(player(s)).skip())) {
				break; // le boss
			}
			ticks(10);
		}
		server(s -> com.tsukanix.arcanum.raid.Raids.stop(s));
		BlastLab.dimension = "minecraft:overworld";
	}

	/** Les gestes d'un boss, chacun filmé une fois. {@code finish} : on termine ses phases ; sinon on s'arrête quand il n'a plus rien de neuf. */
	private static void moves(String id, boolean finish) throws Exception {
		java.util.Set<String> seen = new java.util.HashSet<>();
		int[] calm = {0};
		String[] spells = {"ember", "rime", "gust", "thunder_lance"}; // l'Archiviste copie ce qu'on lui lance
		for (int turn = 0; turn < 900 && seen.size() < 40; turn++) {
			int now = turn;
			String move = server(s -> {
				var raid = com.tsukanix.arcanum.raid.Raids.of(player(s));
				if (raid == null || raid.result() != null) {
					return "fin";
				}
				ServerPlayer p = player(s);
				p.setHealth(p.getMaxHealth());
				var boss = raid.creatures().stream().filter(c -> c.boss() && !c.isDeadOrDying() && !c.isInvisible() && !c.model().equals("war_banner")).findFirst().orElse(null);
				if (now % 25 == 5) {
					SpellCaster.press(p, SpellRegistry.get(Arcanum.id(spells[now / 25 % spells.length])));
				} else if (now % 25 == 8) {
					SpellCaster.release(p, false);
				}
				return boss == null ? finish ? "chute" : "fin" : boss.brain().current();
			});
			if ("fin".equals(move)) {
				break;
			}
			if (move != null && seen.add(move)) {
				calm[0] = 0;
				for (int i = 0; i < 6; i++) {
					watch("boss");
					ticks(i < 2 ? 9 : 5);
					shot("raid_" + id + "_" + move + "_" + i);
				}
			} else if (++calm[0] > 60) { // plus rien de nouveau dans cette phase : on la termine
				if (!finish) {
					break;
				}
				calm[0] = 0;
				boolean glow = server(s -> { // le Général : marcher sur une lueur lui rend un souvenir
					ServerPlayer p = player(s);
					var general = com.tsukanix.arcanum.raid.Raids.of(p).creatures().stream().map(c -> c.brain()).filter(com.tsukanix.arcanum.raid.boss.GeneralBrain.class::isInstance).map(com.tsukanix.arcanum.raid.boss.GeneralBrain.class::cast).findFirst().orElse(null);
					if (general == null || general.glows().isEmpty()) {
						return false;
					}
					Vec3 at = general.glows().getFirst();
					p.teleportTo(p.level(), at.x, at.y, at.z, Set.of(), 0, 0, true);
					return true;
				});
				if (glow) {
					for (int i = 0; i < 4; i++) {
						ticks(4);
						watch("boss");
						shot("raid_" + id + "_souvenir" + turn + "_" + i);
					}
				}
				server(s -> {
					ServerPlayer p = player(s);
					for (var c : java.util.List.copyOf(com.tsukanix.arcanum.raid.Raids.of(p).creatures())) {
						for (int i = 0; i < 30; i++) {
							c.hurtServer(p.level(), p.level().damageSources().playerAttack(p), 5000);
						}
					}
					return null;
				});
			}
			ticks(4);
		}
	}

	/** Les gens de Hautaccord, l'un après l'autre, puis leurs fenêtres de dialogue. */
	static void folk() throws Exception {
		hud(true);
		BlastLab.say("time set noon");
		net.minecraft.core.BlockPos home = server(s -> {
			ServerPlayer p = player(s);
			p.setGameMode(GameType.CREATIVE);
			var at = p.level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.blockPosition());
			com.tsukanix.arcanum.progress.Townsfolk.settle(p.level(), at);
			return at;
		});
		var who = com.tsukanix.arcanum.progress.Townsfolk.Who.values();
		for (int i = 0; i < who.length; i++) {
			int n = i;
			for (int side = 0; side < 2; side++) {
				double turn = side == 0 ? 0 : 150;
				server(s -> {
					ServerPlayer p = player(s);
					var m = com.tsukanix.arcanum.progress.Townsfolk.all(p.level(), home).stream().filter(x -> x.entityTags().contains("arcanum.townsfolk." + who[n].id())).findFirst().orElseThrow();
					Vec3 at = m.position().add(Vec3.directionFromRotation(0, m.getYRot() + (float) turn).scale(2.6));
					Vec3 to = m.position().subtract(at);
					p.teleportTo(p.level(), at.x, at.y, at.z, Set.of(), (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 12, true);
					return null;
				});
				ticks(12);
				shot("folk_" + who[i].id() + "_" + side);
			}
			server(s -> {
				player(s).openDialog(net.minecraft.core.Holder.direct(com.tsukanix.arcanum.progress.Townsfolk.dialog(player(s), who[n])));
				return null;
			});
			ticks(12);
			shot("folk_" + who[i].id() + "_dialogue");
			client(() -> { MC.gui.setScreen(null); return null; });
			ticks(6);
		}
	}

	/** Les gens de Hautaccord là où le vrai jeu les pose, au milieu de la métropole ; la passante de plus loin, elle s'efface sinon. */
	static void city(String seed) throws Exception {
		hud(false);
		BlastLab.say("time set noon");
		net.minecraft.core.BlockPos home = server(s -> {
			player(s).setGameMode(GameType.SPECTATOR);
			com.tsukanix.arcanum.progress.Adventure.set(s, true);
			return s.overworld().getRespawnData().pos();
		});
		look(home.getX() + 0.5, home.getZ() + 0.5, home.getY() + 14, home.getX() + 0.5, home.getZ() + 6, home.getY());
		settle();
		Arcanum.LOGGER.info("[labo] apparition {}", home.toShortString());
		for (double[] v : new double[][] {{0, 60, 0.1}, {26, 16, 26}, {-26, 16, -26}, {0, 26, -34}}) {
			look(home.getX() + v[0], home.getZ() + v[2], home.getY() + v[1], home.getX() + 0.5, home.getZ() + 0.5, home.getY());
			settle();
			shot("cite_" + seed + "_vue_" + (int) v[0] + "_" + (int) v[2]);
		}
		for (var who : com.tsukanix.arcanum.progress.Townsfolk.Who.values()) {
			double[] at = server(s -> com.tsukanix.arcanum.progress.Townsfolk.all(s.overworld(), home).stream().filter(x -> x.entityTags().contains("arcanum.townsfolk." + who.id())).findFirst()
				.map(m -> new double[] {m.getX(), m.getY(), m.getZ()}).orElse(null));
			Arcanum.LOGGER.info("[labo] {} : {}", who.id(), at == null ? "absent" : String.format(Locale.ROOT, "%.1f %.1f %.1f", at[0], at[1], at[2]));
			if (at == null) {
				continue;
			}
			double far = who == com.tsukanix.arcanum.progress.Townsfolk.Who.PASSANTE ? 9 : 4;
			for (int side = 0; side < 3; side++) {
				double a = side * Math.PI * 2 / 3 + 0.4;
				look(at[0] + Math.cos(a) * far, at[2] + Math.sin(a) * far, at[1] + (side == 2 ? 5 : 0.6), at[0], at[2], at[1] + 0.9);
				Thread.sleep(1200);
				shot("cite_" + seed + "_" + who.id() + "_" + side);
			}
		}
	}

	/** L'eau au plus haut : une colonne de bulles vue de près, de loin, d'en haut, puis le souffle d'un joueur à côté et dedans. */
	static void air(String id) throws Exception {
		var map = com.tsukanix.arcanum.arena.ArenaMaps.byId(id);
		hud(false);
		boolean[] ready = {false};
		server(s -> {
			map.prepare(map.level(s), l -> ready[0] = true);
			player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		await(() -> ready[0], 180);
		BlastLab.dimension = "arcanum:" + id;
		var spot = map.plan.airSpots().getFirst();
		double x = spot.getX() + 0.5;
		double z = spot.getZ() + 0.5;
		look(x + 6, z + 6, spot.getY() + 1, x, z, spot.getY() + 3);
		server(s -> com.tsukanix.arcanum.arena.ArenaTide.raise(map.level(s), map.plan.tide().size() - 1, 20 * 600));
		await(() -> map.tide.phase() == com.tsukanix.arcanum.arena.ArenaTide.Phase.HIGH, 90);
		int n = 0;
		for (double[] v : new double[][] {{3.5, 0.3, 3}, {0, 1, 9}, {12, 2, 13}, {13, 5, 24}, {6, 14, 12}, {14, 22, 24}}) {
			look(x + v[0], z + v[2], spot.getY() + v[1], x, z, spot.getY() + (v[1] > 10 ? 9 : 3));
			settle();
			shot("air_" + id + "_" + n++);
		}
		hud(true);
		server(s -> {
			player(s).setGameMode(GameType.SURVIVAL);
			return null;
		});
		for (int in = 0; in < 2; in++) {
			look(x + (in == 0 ? 4.5 : 0), z, spot.getY(), x + (in == 0 ? 0 : 4), z, spot.getY() + 1.6);
			if (in == 0) {
				server(s -> {
					player(s).setAirSupply(120);
					return null;
				});
			}
			ticks(20);
			shot("air_" + id + (in == 0 ? "_souffle_dehors" : "_souffle_dedans"));
			Arcanum.LOGGER.info("[labo] souffle {} : {}", in == 0 ? "à côté" : "dedans", server(s -> player(s).getAirSupply()));
		}
		server(s -> {
			player(s).teleportTo(s.overworld(), 0.5, 100, 0.5, Set.of(), 0F, 0F, true);
			map.release(s);
			return null;
		});
		BlastLab.dimension = "minecraft:overworld";
	}

	/** Regarde la créature la plus proche, à une dizaine de blocs. */
	private static void watch(String what) throws Exception {
		server(s -> {
			ServerPlayer p = player(s);
			var raid = com.tsukanix.arcanum.raid.Raids.of(p);
			if (raid == null) {
				return null;
			}
			// Le boss est toujours posé avant ses miroirs, ses braseros ou ses piliers.
			var c = what.equals("boss") ? raid.creatures().stream().filter(e -> e.boss() && !e.isDeadOrDying()).findFirst().orElse(null) : raid.creatures().stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
			if (c == null) {
				return null;
			}
			Vec3 at = p.position();
			double d = c.distanceTo(p);
			if (what.equals("boss") && c.model().equals("leviathan")) { // trop grand pour être vu de près
				at = c.position().add(Vec3.directionFromRotation(0, c.getYRot() + 50).scale(19)).add(0, 4, 0);
			} else if (what.equals("boss") && c.model().equals("chained_titan")) { // elle se regarde depuis le pont
				at = new Vec3(7.5, com.tsukanix.arcanum.arena.BridgePlan.FLOOR, c.getZ() < -25 ? -6 : 3);
			} else if (what.equals("boss") && c.model().equals("thousand_eyed")) { // ses yeux tournent à 9 blocs de lui
				at = c.position().add(Vec3.directionFromRotation(0, c.getYRot() + 25).scale(16));
			} else if (what.equals("boss") && (d > 9 || d < 5)) {
				at = c.position().add(Vec3.directionFromRotation(0, c.getYRot() + 35).scale(6.5));
			}
			double dx = c.getX() - at.x;
			double dz = c.getZ() - at.z;
			float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
			float pitch = (float) -Math.toDegrees(Math.atan2(c.getY() + c.getBbHeight() * 0.55 - at.y - 1.62, Math.hypot(dx, dz)));
			p.teleportTo(p.level(), at.x, at.y, at.z, Set.of(), yaw, pitch, true);
			return null;
		});
	}

	// ------------------------------------------------------------------ la salle et le combat

	static void room() throws Exception {
		enter();
		settle();
		hud(false);
		shot("salle_01_depart");
		look(-34, 34, 84, 4, 0, 62);
		Thread.sleep(500);
		shot("salle_02_dessus");
		look(-12.5, 33, 65, -12.5, 27, 68);
		Thread.sleep(500);
		shot("salle_03_panneau_vide");

		hud(true);
		look(X, CASTER_Z - 3, 64, X, TARGET_Z, 65.2);
		ticks(10);
		fire("ember", 0);
		for (int i = 0; i < 6; i++) {
			ticks(2);
			shot("combat_01_coup_" + i);
		}
		ticks(70);
		server(s -> {
			for (Mark m : Mark.values()) {
				if (com.tsukanix.arcanum.combat.Reaction.of(m, com.tsukanix.arcanum.combat.Element.of(SpellRegistry.get(Arcanum.id("scarlet_shot")))) != null) {
					Combat.mark((LivingEntity) target(player(s).level(), X, TARGET_Z), m);
				}
			}
			return null;
		});
		fire("scarlet_shot", 0);
		for (int i = 0; i < 4; i++) {
			ticks(1);
			shot("combat_02_reaction_" + i);
		}
		for (String id : new String[] {"scarlet_shot", "gust", "ember", "scarlet_shot"}) {
			fire(id, 0);
			ticks(id.equals("scarlet_shot") ? 4 : 12);
		}
		ticks(1);
		shot("combat_03_combo");
		ticks(80);
		hud(false);
		look(-12.5, 33, 65, -12.5, 27, 68);
		ticks(8);
		shot("combat_04_journal");

		// L'attaquant : annonce au sol, coup reçu, parade, garde, esquive.
		hud(true);
		BlastLab.say("arcanum training attack");
		look(14.5, 29, 64, 14.5, 20.5, 65);
		String[] moves = {"recu", "parade", "garde", "esquive"};
		for (String move : moves) {
			await(() -> client(() -> com.tsukanix.arcanum.client.combat.DangerRenderer.active()), 20);
			ticks(6);
			shot("combat_05_" + move + "_annonce");
			int before = move.equals("garde") ? 11 : 4; // la garde remplace la parade une fois ses 8 ticks passés
			await(() -> server(s -> Training.strikesIn()) <= before, 10);
			switch (move) {
				case "parade", "garde" -> key(InputConstants.KEY_V, true);
				case "esquive" -> key(InputConstants.KEY_C, true);
				default -> {
				}
			}
			for (int i = 0; i < 3; i++) {
				if (i == 0) {
					await(() -> server(s -> Training.strikesIn()) > 40, 10); // le coup est tombé
				} else {
					ticks(2);
				}
				shot("combat_05_" + move + "_" + i);
			}
			key(InputConstants.KEY_V, false);
			key(InputConstants.KEY_C, false);
			ticks(20);
			look(14.5, 29, 64, 14.5, 20.5, 65);
		}
		BlastLab.say("arcanum training leave");
		BlastLab.dimension = "minecraft:overworld";
	}

	private static void key(int code, boolean down) {
		client(() -> {
			InputConstants.Key key = InputConstants.Type.KEYBOARD.getOrCreate(code);
			if (down) {
				KeyMapping.click(key);
			}
			KeyMapping.set(key, down);
			return null;
		});
	}

	/** Le joueur lance ce sort (chargé juste assez), puis relâche. */
	private static void fire(String id, int extra) throws Exception {
		Spell spell = SpellRegistry.get(Arcanum.id(id));
		await(() -> server(s -> SpellCaster.press(player(s), spell)), 5);
		if (spell.mode() != CastMode.TAP) {
			ticks(hold(spell) + extra);
			server(s -> {
				SpellCaster.release(player(s), false);
				return null;
			});
		}
	}

	private static int hold(Spell spell) {
		return spell.mode() == CastMode.CHARGE ? spell.stats().chargeTicks() + 2 : spell.mode() == CastMode.PRIMED ? spell.stats().castTicks() + 1 : spell.id().getPath().equals("rune_mill") ? 60 : List.of("ink_doubles", "twin_gates", "copper_swarm", "falcon_shell").contains(spell.id().getPath()) ? 2 : spell.id().getPath().equals("sky_whale") ? 66 : spell.id().getPath().equals("wind_road") ? 82 : 40;
	}

	// ------------------------------------------------------------------ les sorts

	/** Chaque gardien et ses points faibles : cristal rose, cristal doré, puis sa boîte de coups tracée en vert. Tous ramenés à 5 blocs environ. */
	static void weakPoints() throws Exception {
		enter();
		hour(3000);
		hud(false);
		for (String model : new java.util.TreeSet<>(com.tsukanix.arcanum.raid.WeakPoint.models())) {
			var body = server(s -> {
				player(s).setGameMode(GameType.SPECTATOR);
				ServerLevel level = player(s).level();
				var c = new com.tsukanix.arcanum.raid.RaidCreature(com.tsukanix.arcanum.raid.RaidCreature.TYPE, level);
				c.shape(model, 1);
				c.shape(model, model.equals("leviathan") ? 1 : 5 / Math.max(c.getBbHeight(), c.getBbWidth()));
				c.setNoAi(true); // sans raid, elle disparaîtrait au premier tick de pensée
				// le trébucheur et sa faille sont dans le dos
				float yaw = com.tsukanix.arcanum.raid.WeakPoint.of(model).getFirst().z() > 0 && !model.equals("titan_hand") ? 180 : 0;
				c.snapTo(X, 64, 33, yaw, 0);
				c.setYBodyRot(yaw);
				c.setYHeadRot(yaw);
				c.weak(com.tsukanix.arcanum.raid.WeakPoint.SHOWN);
				level.addFreshEntity(c);
				return c;
			});
			look(X + 3.5, 41, 67.5, X, 33, 66.3);
			ticks(30);
			shot("faible_" + model + "_rose");
			server(s -> {
				body.weak(com.tsukanix.arcanum.raid.WeakPoint.CUT);
				edges(body);
				return null;
			});
			ticks(12);
			shot("faible_" + model + "_dore_boite");
			server(s -> {
				body.discard();
				return null;
			});
			ticks(20);
		}
	}

	private static void edges(com.tsukanix.arcanum.raid.RaidCreature c) {
		var box = c.getBoundingBox();
		double[] x = {box.minX, box.maxX};
		double[] y = {box.minY, box.maxY};
		double[] z = {box.minZ, box.maxZ};
		var dust = new net.minecraft.core.particles.DustParticleOptions(0x30FF60, 0.6F);
		for (int i = 0; i < 4; i++) {
			int a = i & 1;
			int b = i >> 1;
			for (double t = 0; t <= 1; t += 0.03) {
				double[][] at = {{net.minecraft.util.Mth.lerp(t, x[0], x[1]), y[a], z[b]}, {x[a], net.minecraft.util.Mth.lerp(t, y[0], y[1]), z[b]}, {x[a], y[b], net.minecraft.util.Mth.lerp(t, z[0], z[1])}};
				for (double[] q : at) {
					((ServerLevel) c.level()).sendParticles(dust, true, true, q[0], q[1], q[2], 1, 0, 0, 0, 0);
				}
			}
		}
	}

	/** Une créature de raid seule dans la salle, sans son cerveau : de côté, de près, et pendant ses coups. */
	static void creature(String model) throws Exception {
		enter();
		hour(3000);
		hud(false);
		var body = server(s -> {
			player(s).setGameMode(GameType.SPECTATOR);
			ServerLevel level = player(s).level();
			var c = new com.tsukanix.arcanum.raid.RaidCreature(com.tsukanix.arcanum.raid.RaidCreature.TYPE, level);
			c.shape(model, 1.8);
			c.setNoAi(true); // sans raid, elle disparaîtrait au premier tick de pensée
			c.snapTo(X, 64, 33, 0, 0);
			c.addTag("arcanum_labo");
			level.addFreshEntity(c);
			return c;
		});
		look(X + 7, 30, 65, X, 32, 65.5);
		settle();
		shot("creature_" + model + "_cote");
		look(X + 3.2, 27.5, 64.2, X, 29.8, 64.4);
		ticks(10);
		shot("creature_" + model + "_pres");
		look(X + 8, 38, 65, X, 32, 66);
		for (var g : new com.tsukanix.arcanum.raid.RaidPose[] {com.tsukanix.arcanum.raid.RaidPose.SLASH_READY, com.tsukanix.arcanum.raid.RaidPose.SLASH}) {
			server(s -> {
				body.gesture(g, 24);
				return null;
			});
			ticks(g == com.tsukanix.arcanum.raid.RaidPose.SLASH ? 4 : 18);
			shot("creature_" + model + "_" + g.name().toLowerCase(Locale.ROOT));
		}
		server(s -> {
			body.discard();
			return Training.leave(player(s));
		});
		BlastLab.dimension = "minecraft:overworld";
	}

	/** {@code which} : identifiants séparés par « + », ou tier1 à tier4 ; {@code hours} : jour, nuit ou tout. */
	static void spells(String which, String hours) throws Exception {
		List<Spell> spells = new ArrayList<>();
		for (String part : which.split("\\+")) {
			if (part.startsWith("tier")) {
				spells.addAll(SpellTiers.spells(Integer.parseInt(part.substring(4))));
			} else {
				spells.add(SpellRegistry.get(Arcanum.id(part)));
			}
		}
		enter();
		ServerPlayer mage = server(SpellLab::mage);
		inRhythm();
		settle();
		for (Spell spell : spells) {
			for (String hour : new String[] {"jour", "nuit"}) {
				if (!hours.equals("tout") && !hours.equals(hour)) {
					continue;
				}
				String only = java.util.Objects.requireNonNullElse(System.getenv("ARCANUM_LAB_ONLY"), ""); // quelques vues : « pieds », « loin+soixante » (à 60 blocs)
				for (String view : new String[] {"lanceur", "cible", "loin", "pieds", "soixante"}) {
					if (view.equals("pieds") && !spell.id().getPath().equals("stone_cohort") || view.equals("soixante") && only.isEmpty() || !only.isEmpty() && !List.of(only.split("\\+")).contains(view)) {
						continue;
					}
					try {
						hour(hour.equals("jour") ? 3000 : 18000);
						play(spell, view, hour, mage);
					} catch (IllegalStateException e) {
						Arcanum.LOGGER.error("[labo] {} {} {} : {}", spell.id().getPath(), view, hour, e.getMessage());
					}
					rest(mage);
				}
			}
		}
		server(s -> {
			ArenaMaps.TRAINING.hour = 3000;
			Training.leave(mage);
			s.getPlayerList().remove(mage);
			return Training.leave(player(s));
		});
		BlastLab.dimension = "minecraft:overworld";
	}

	/** Orgue des tempêtes : un clic gauche sur chaque note, pour voir les notes justes et l'accord final. */
	private static void inRhythm() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				if (p.getGameProfile().name().equals("Mage") && java.util.stream.Stream.concat(SpellCaster.background(p).stream(), java.util.stream.Stream.ofNullable(SpellCaster.active(p)))
						.anyMatch(c -> c.spell().id().getPath().equals("afterimage") && c.activeTicks() <= 4)) {
					p.setPos(p.position().add(p.getDeltaMovement().multiply(1, 0, 1))); // il n'a pas de client pour bouger
				}
				var ctx = SpellCaster.active(p);
				if (ctx != null && ctx.spell().id().getPath().equals("twin_gates") && ctx.activeTicks() == 8) {
					SpellCaster.secondary(p); // la seconde porte, là où il regarde
				}
				third(p);
				if (ctx != null && ctx.spell().id().getPath().equals("sealed_court") && ctx.activeTicks() >= 80 && ctx.activeTicks() <= 170 && ctx.activeTicks() % 30 == 20) {
					p.hurtServer(p.level(), p.level().damageSources().mobAttack(target(p.level(), X, TARGET_Z)), 0.5F); // la cible porte un coup : une lame
				}
				if (ctx != null && ctx.spell().id().getPath().equals("tempest_organ") && ctx.activeTicks() >= 40 && ctx.activeTicks() <= 136
						&& (ctx.activeTicks() - 40) % 12 == 0) {
					SpellCaster.secondary(p);
				}
			}
		});
	}

	/** Les gestes des sorts de tier 3 : essaim envoyé, bonds, coups contre la cloche. */
	private static void third(ServerPlayer p) {
		java.util.stream.Stream.concat(SpellCaster.background(p).stream(), java.util.stream.Stream.ofNullable(SpellCaster.active(p))).toList().forEach(c -> {
			int t = c.activeTicks();
			switch (c.spell().id().getPath()) {
				case "copper_swarm" -> {
					if (t == 36) {
						SpellCaster.ability(p);
					}
				}
				case "wind_road" -> {
					if (t > 90 && p.getGameProfile().name().equals("Mage")) {
						p.setPos(p.position().add(p.getDeltaMovement()));
					}
				}
				case "oath_bell" -> {
					if (t >= 20 && t <= 80 && t % 8 == 0) {
						p.damageCooldownTime = 0;
						p.hurtServer(p.level(), p.level().damageSources().mobAttack(target(p.level(), X, TARGET_Z)), 6);
					}
				}
				default -> {
				}
			}
		});
	}

	/** Un joueur sans client : il lance pendant que la caméra est ailleurs. */
	private static ServerPlayer mage(net.minecraft.server.MinecraftServer server) {
		ServerPlayer p = joined(server, "Mage");
		Training.enter(p);
		away(p);
		return p;
	}

	private static ServerPlayer joined(net.minecraft.server.MinecraftServer server, String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer p = new ServerPlayer(server, server.overworld(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, p, cookie);
		return p;
	}

	private static void away(ServerPlayer mage) {
		place(mage, 30.5, 36.5, 180, 0);
	}

	private static void place(ServerPlayer p, double x, double z, float yaw, float pitch) {
		p.teleportTo(p.level(), x, 64, z, Set.of(), yaw, pitch, true);
		p.setYHeadRot(yaw);
		p.hasChangedDimension();
		p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
	}

	private static void play(Spell spell, String view, String hour, ServerPlayer mage) throws Exception {
		String id = spell.id().getPath();
		boolean own = view.equals("lanceur");
		double from = TARGET_Z + CLOSE.getOrDefault(id, CASTER_Z - TARGET_Z);
		hud(false);
		float[] aim = server(s -> aim(spell, player(s).level(), own ? player(s).getEyeHeight() : mage.getEyeHeight()));
		server(s -> {
			player(s).setGameMode(own ? GameType.SURVIVAL : GameType.SPECTATOR);
			if (!own) {
				place(mage, X, from, aim[0], aim[1]);
			}
			return null;
		});
		if (own) {
			command("execute in " + ROOM + " run tp " + server(s -> player(s).getScoreboardName()) + " " + X + " 64 " + from + " " + aim[0] + " " + aim[1]);
		} else if (view.equals("cible")) {
			look(X + 2.2, TARGET_Z - 2.5, 64.2, X, from, id.equals("sky_whale") ? 72 : 65.2);
		} else if (view.equals("soixante")) {
			look(X + 48, 46, 96, X, 29, 66);
		} else {
			look(X + 27, 26, 75, X, 29, id.equals("sky_whale") ? 76 : 66); // à l'intérieur de la colonnade
		}
		Thread.sleep(700);
		BlastLab.TICKS.clear();
		BlastLab.ticking = true;
		int[] particles = {0};
		server(s -> {
			props(id, player(s).level(), from);
			return null;
		});
		if (!server(s -> SpellCaster.press(own ? player(s) : mage, spell))) {
			BlastLab.ticking = false;
			throw new IllegalStateException("refusé");
		}
		String name = String.format(Locale.ROOT, "sort_%s_%s_%s_", id, hour, view);
		if (spell.mode() != CastMode.TAP) {
			int hold = hold(spell);
			int first = id.equals("runic_grapple") ? 5 : hold / 2; // la chaîne en plein vol
			if (id.equals("sunpiercer")) { // sans clic gauche, la lunette ne tire pas
				ticks(first - 2);
				server(s -> {
					SpellCaster.secondary(own ? player(s) : mage);
					return null;
				});
				first = 2;
			}
			if (id.equals("rift")) { // trois traits : l'horizon, une diagonale vers le ciel, une vers le sol
				for (float[] a : new float[][] {{142, 4}, {218, -4}, {155, 12}, {205, -40}, {205, 20}, {160, -25}}) {
					if (own) {
						command("execute in " + ROOM + " run tp " + server(s -> player(s).getScoreboardName()) + " " + X + " 64 " + from + " " + a[0] + " " + a[1]);
					} else {
						server(s -> {
							mage.setYRot(a[0]);
							mage.setXRot(a[1]);
							return null;
						});
					}
					ticks(3);
					server(s -> {
						SpellCaster.secondary(own ? player(s) : mage);
						return null;
					});
				}
				first = 2;
			}
			ticks(first);
			capture(name + "0", particles);
			ticks(id.equals("sunpiercer") ? hold / 2 : id.equals("rift") ? 2 : hold - first);
			server(s -> {
				// le ciel est visé pendant la prise ; la cible, au moment du lancer
				ServerPlayer p = own ? player(s) : mage;
				float[] at = straight(p.getEyeHeight(), from);
				p.setYRot(at[0]);
				p.setXRot(id.equals("frost_mines") ? aim[1] : at[1]);
				SpellCaster.release(p, false);
				return null;
			});
			if (own && (aim[1] < 0 || id.equals("rift"))) {
				command("execute in " + ROOM + " run tp " + server(s -> player(s).getScoreboardName()) + " " + X + " 64 " + from + " 180 5");
			}
		} else {
			capture(name + "0", particles);
		}
		int last = 0;
		int n = 1;
		for (int at : MOMENTS.getOrDefault(id, MORE.getOrDefault(id, AFTER))) {
			ticks(at - last);
			last = at;
			capture(name + n++, particles);
		}
		if (id.equals("raised_rampart")) {
			server(s -> {
				SpellCaster.secondary(own ? player(s) : mage); // le mur part
				return null;
			});
			for (int at : new int[] {4, 6, 5}) {
				ticks(at);
				capture(name + n++, particles);
			}
		}
		if (id.equals("sky_whale")) {
			server(s -> {
				SpellCaster.secondary(own ? player(s) : mage); // le plongeon
				return null;
			});
			for (int at : new int[] {8, 8, 8, 5, 3, 4, 6, 4, 6, 14}) {
				ticks(at);
				capture(name + n++, particles);
			}
		}
		if (id.equals("stone_cohort")) {
			server(s -> {
				SpellCaster.ability(own ? player(s) : mage); // la charge
				return null;
			});
			for (int at : new int[] {8, 10, 4, 3, 4, 6, 14}) {
				ticks(at);
				capture(name + n++, particles);
			}
		}
		for (int extra = 0; extra < 6 && server(s -> SpellCaster.isActive(own ? player(s) : mage)); extra++) {
			ticks(30);
			capture(name + n++, particles);
		}
		BlastLab.ticking = false;
		if (own) {
			Arcanum.LOGGER.info("[labo] {} {} : {} ; particules au plus {} ; {} images/s", id, hour, BlastLab.ticks(0, BlastLab.TICKS.size()), particles[0],
				client(MC::getFps));
		}
	}

	/** Ce qu'il faut à certains sorts pour montrer leur effet : un allié à soigner, une flèche à renvoyer, un client pour le mage. */
	private static void props(String id, ServerLevel level, double from) {
		if (id.equals("life_thread")) {
			var v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
			v.snapTo(X - 1.4, 64, TARGET_Z + 1.5, 0, 0);
			v.setNoAi(true);
			v.addTag("arcanum_labo");
			level.addFreshEntity(v);
		}
		if (id.equals("star_sigils")) { // les étoiles ne cherchent que les monstres et les joueurs
			var v = net.minecraft.world.entity.EntityTypes.HUSK.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
			v.snapTo(X - 2, 64, TARGET_Z - 4, 0, 0);
			v.setNoAi(true);
			v.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1024);
			v.setHealth(1024);
			v.addTag("arcanum_labo");
			level.addFreshEntity(v);
		}
		if (id.equals("mirror_palm")) {
			for (int i = 0; i < 2; i++) {
				var a = new net.minecraft.world.entity.projectile.arrow.Arrow(net.minecraft.world.entity.EntityTypes.ARROW, level);
				a.setPos(X + 0.3 * i, 65.3, TARGET_Z + 1.2 - 2.5 * i);
				a.setOwner(target(level, X, TARGET_Z));
				a.shoot(0, 0.06, 1, 1.2F, 0);
				a.addTag("arcanum_labo");
				level.addFreshEntity(a);
			}
		}
	}

	/** La caméra au ras du sol, à côté du soldat de pierre le plus à droite : on voit ses pieds. */
	private static void feet() throws Exception {
		server(s -> {
			ServerPlayer p = player(s);
			var men = p.level().getEntitiesOfClass(com.tsukanix.arcanum.summon.Summon.class, p.getBoundingBox().inflate(90), e -> !e.isRemoved());
			men.stream().max(java.util.Comparator.comparingDouble(e -> e.getX() - 0.01 * e.getZ())).ifPresent(e -> {
				Vec3 ahead = e.position().add(0, 0, e.gesture() == com.tsukanix.arcanum.summon.SummonPose.CHARGE ? -1.6 : -0.5); // le temps que l'image arrive
				p.teleportTo(p.level(), ahead.x + 3.4, ahead.y + 0.75 - p.getEyeHeight(), ahead.z - 1.2, Set.of(), 70, 1, true);
			});
			return null;
		});
	}

	private static void capture(String name, int[] particles) throws Exception {
		if (name.contains("_pieds_")) {
			feet();
			ticks(1);
		}
		particles[0] = Math.max(particles[0], client(() -> java.util.regex.Pattern.compile("\\d+").matcher(MC.particleEngine.countParticles()).results().mapToInt(m -> Integer.parseInt(m.group())).max().orElse(0)));
		shot(name);
	}

	private static float[] straight(float eye) {
		return straight(eye, CASTER_Z);
	}

	private static float[] straight(float eye, double from) {
		return new float[] {180, (float) Math.toDegrees(Math.atan2(eye - 1.0, from - TARGET_Z))};
	}

	/** Vers la cible ; vers l'astre pour les sorts du ciel ; vers le haut pour l'Amas. */
	private static float[] aim(Spell spell, ServerLevel level, float eye) {
		String id = spell.id().getPath();
		if (id.equals("amass")) {
			return new float[] {180, -45};
		}
		if (id.equals("stolen_moon")) {
			return new float[] {180, -90};
		}
		if (id.equals("stolen_sun")) {
			Vec3 sun = com.tsukanix.arcanum.spell.impl.SkyAim.sun(level);
			return new float[] {(float) Math.toDegrees(Math.atan2(-sun.x, sun.z)), (float) -Math.toDegrees(Math.asin(sun.y))};
		}
		if (id.equals("life_thread")) {
			return new float[] {180 - (float) Math.toDegrees(Math.atan2(1.9, 7.5)), 5}; // vers le villageois
		}
		if (id.equals("snare_rune") || id.equals("frost_mines") || id.equals("bloom")) {
			return new float[] {180, (float) Math.toDegrees(Math.atan2(eye, CASTER_Z - TARGET_Z - 0.3))}; // à ses pieds
		}
		return straight(eye, TARGET_Z + CLOSE.getOrDefault(id, CASTER_Z - TARGET_Z));
	}

	/** Tout s'arrête, la salle est remise à neuf avant le lancement suivant. */
	private static void rest(ServerPlayer mage) throws Exception {
		server(s -> {
			SpellCaster.cancelAll(player(s));
			SpellCaster.cancelAll(mage);
			player(s).level().getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(-60, 40, -60, 60, 120, 90), e -> e.entityTags().contains("arcanum_labo"))
				.forEach(net.minecraft.world.entity.Entity::discard);
			player(s).setGameMode(GameType.SURVIVAL);
			away(mage);
			s.getCommands().performPrefixedCommand(player(s).createCommandSourceStack().withSuppressedOutput(), "arcanum training reset");
			return null;
		});
		await(() -> server(s -> ArenaMaps.TRAINING.repair.idle()), 30);
		Thread.sleep(1200);
	}
}
