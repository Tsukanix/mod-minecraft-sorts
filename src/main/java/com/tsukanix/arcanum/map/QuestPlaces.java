package com.tsukanix.arcanum.map;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.city.Camp;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.progress.GuardianCompass;
import com.tsukanix.arcanum.progress.Townsfolk.Who;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.world.RaidSite;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Où se vit chaque étape des quêtes, pour la carte et la barre du haut. Une étape sans lieu précis (chercher un minerai) n'en a pas. */
public final class QuestPlaces {
	/** Rayon de la zone d'une épreuve, autour de celui qui la donne : l'endroit exact reste à trouver. */
	private static final int TRIAL = 40;
	private static final int RAID = 24;
	/** Chercher un lieu de raid coûte cher : la réponse sert un moment, tant qu'on ne va pas loin. */
	private static final int KEEP_TICKS = 20 * 120;
	private static final double KEEP_RANGE = 200;

	/** Un lieu : exact si {@code radius} vaut 0, sinon une zone. */
	public record Place(BlockPos pos, int radius) {
	}

	private record Found(@Nullable BlockPos at, String raid, BlockPos from, long when) {
	}

	private static final Map<UUID, Found> RAIDS = new HashMap<>();

	private QuestPlaces() {
	}

	static void forget(ServerPlayer p) {
		RAIDS.remove(p.getUUID());
	}

	/** Le lieu de cette étape pour ce joueur, ou null. Toutes les étapes sont dans le monde de départ. */
	public static @Nullable Place of(ServerPlayer p, QuestStep step) {
		if (p.level().dimension() != Level.OVERWORLD) {
			return null;
		}
		return switch (step) {
			case MAUD, STAFF -> who(p, Who.MAUD);
			case ANSELME, ACCORD -> who(p, Who.ANSELME);
			case INFUSE -> near(p, Who.MAUD, 8);
			case BASIN -> Hautaccord.exists() ? new Place(new BlockPos(0, Hautaccord.ground() + 1, 0), 12) : null;
			case TIBALT, PAGE -> who(p, Who.TIBALT);
			case FIRST_GUARDIAN, THREE_MORE, VOICE, LAST_THREE, GENERAL, PLANT -> raid(p);
			case DEAD_TOWER -> ruinOf(p, step) == null ? null : ruin(ruinOf(p, step));
			case HEADQUARTERS -> Camp.SIEGE.exists() ? new Place(new BlockPos(Camp.SIEGE.x(), Hautaccord.ground(), Camp.SIEGE.z()), Camp.SIEGE.radius()) : null;

			case ORSANE, TELL -> who(p, Who.ORSANE);
			case BASILE, SCORE -> who(p, Who.BASILE);
			case GERSENDE, WHISTLE -> who(p, Who.GERSENDE);
			case GARANCE, SEED -> who(p, Who.GARANCE);
			case ISAUT, LETTER -> who(p, Who.ISAUT);
			case AMBROISE, TOMORROW -> who(p, Who.AMBROISE);
			case FIRMIN, TABLE -> who(p, Who.FIRMIN);
			case ISARDE, WAGON -> who(p, Who.ISARDE);
			case FERREOL, HALF_RULER -> who(p, Who.FERREOL);
			case COLOMBE, ERASER -> who(p, Who.COLOMBE);
			case URSULE, CHILD_SCORE -> who(p, Who.URSULE);
			case ODILON, SMOKED_GLASSES -> who(p, Who.ODILON);

			case HEARTH -> new Place(Hautaccord.spot("foyer"), 8);
			case LAST_ROUND -> near(p, Who.BASILE, TRIAL);
			case NICHE -> near(p, Who.GERSENDE, TRIAL);
			case BRANCH -> near(p, Who.GARANCE, TRIAL);
			case MAIL -> near(p, Who.ISAUT, TRIAL);
			case VIGIL -> near(p, Who.AMBROISE, TRIAL);
			case HIGH_TIDE -> near(p, Who.FIRMIN, TRIAL);
			case HORIZON -> near(p, Who.ISARDE, TRIAL);
			case SEESAW -> near(p, Who.FERREOL, TRIAL);
			case FORGOTTEN -> near(p, Who.COLOMBE, TRIAL);
			case MORTAR -> near(p, Who.URSULE, TRIAL);
			case BY_HEART -> near(p, Who.ODILON, TRIAL);

			case NEST, OATH, ORDER, WELL, RELAY, SLOW_TOWN, HARBOUR, VIGIES, SLICED_FORT, COURT, OPERA, WHITE_TOWN -> ruin(ruinOf(p, step));

			// Choisir un quartier, ou chercher un minerai : le texte de l'étape dit où regarder.
			case DISTRICT, HEART, AMBER, WATCHSTONE, SAPSTONE, PLUMESTONE, VIGIL_TEAR, TIDE_PEARL, NOON_GLASS, GIANT_BONE, HARD_INK, CINDER_IRON, AMETHYST -> null;
		};
	}

	/** La ruine de cette étape, ou null. Pour la première tour, la plus proche de ce joueur. */
	public static @Nullable Ruin ruinOf(ServerPlayer p, QuestStep step) {
		return switch (step) {
			case DEAD_TOWER -> Arrays.stream(Ruin.values()).filter(Ruin::exists).min(Comparator.comparingDouble(r -> p.distanceToSqr(r.x(), p.getY(), r.z()))).orElse(null);
			case NEST -> Ruin.FAUCONNIERS;
			case OATH -> Ruin.LAMES;
			case ORDER -> Ruin.MACONS;
			case WELL -> Ruin.PUISATIERS;
			case RELAY -> Ruin.CAVALIERS;
			case SLOW_TOWN -> Ruin.HORLOGERS;
			case HARBOUR -> Ruin.ECLUSIERS;
			case VIGIES -> Ruin.VIGIES;
			case SLICED_FORT -> Ruin.GEOMETRES;
			case COURT -> Ruin.JUGES;
			case OPERA -> Ruin.CHORISTES;
			case WHITE_TOWN -> Ruin.PORTEURS;
			default -> null;
		};
	}

	private static Place ruin(Ruin r) {
		return new Place(new BlockPos(r.x(), Hautaccord.ground(), r.z()), r.radius());
	}

	private static @Nullable Place who(ServerPlayer p, Who who) {
		if (Hautaccord.exists()) {
			return new Place(Hautaccord.spot(who.id()), 0);
		}
		// Sans ville, ils se posent dans la rue la plus proche du point d'apparition.
		return who.cityOnly() ? null : new Place(p.level().getServer().overworld().getRespawnData().pos(), 32);
	}

	private static @Nullable Place near(ServerPlayer p, Who who, int radius) {
		Place at = who(p, who);
		return at == null ? null : new Place(at.pos, Math.max(at.radius, radius));
	}

	private static @Nullable Place raid(ServerPlayer p) {
		String goal = GuardianCompass.goal(p);
		if (goal == null) {
			return null;
		}
		long now = p.level().getGameTime();
		Found known = RAIDS.get(p.getUUID());
		if (known == null || !known.raid.equals(goal) || now - known.when > KEEP_TICKS && !known.from.closerToCenterThan(p.position(), KEEP_RANGE)) {
			known = new Found(RaidSite.nearest(p.level(), goal, p.blockPosition()), goal, p.blockPosition(), now);
			RAIDS.put(p.getUUID(), known);
		}
		return known.at == null ? null : new Place(new BlockPos(known.at.getX(), p.blockPosition().getY(), known.at.getZ()), RAID);
	}
}
