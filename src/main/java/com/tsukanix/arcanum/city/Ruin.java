package com.tsukanix.arcanum.city;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

/**
 * Les ruines des factions (docs/histoire/ruines.md). Leur place est tirée au sort dans chaque monde neuf ({@link Places}). Les deux premiers
 * nombres sont leur place d'avant le tirage : les mondes plus anciens la gardent, et elle donne le sens du dessin. Pour en ajouter une : son
 * dessin dans tools/hautaccord, une ligne ici, ses biomes dans tools/hautaccord/lieux.py, et son épreuve dans le paquet {@code ruin}.
 */
public enum Ruin implements StringRepresentable {
	/** Le nid des Fauconniers, au bout de la rue de Braséane. */
	FAUCONNIERS(592, -272, 88, 40, 144, 544),
	/** Le cercle des Lames jurées, au bout de la rue de Liesse. */
	LAMES(496, 432, 80, 40, -128, 528),
	/** Les fossés des Rois-maçons, une ville entière au bout de la rue de Murval. */
	MACONS(352, -544, 104, 40, 480, 352),
	/** Le puits des Puisatiers, au bout de la rue de Haute-Sève : le seul dessin qui descend sous terre. */
	PUISATIERS(-496, 432, 96, 40, 336, 528),
	/** Le relais des Cavaliers d’orage, au bout de la rue des Hautes-Brises. */
	CAVALIERS(-352, -544, 92, 40, 0, 688),
	/** Le bourg des Horlogers, au bout de la rue de Blancveille. */
	HORLOGERS(0, -656, 92, 40, -304, 528),
	/** Le port des Éclusiers, au bout de la rue d'Ondelune, très loin de la mer. */
	ECLUSIERS(-192, 656, 96, 40, -208, 720),
	/** Le mur des Vigies, au bout de la rue de Midi : quatre murs percés du même trou. */
	VIGIES(640, 96, 96, 40, 208, 736),
	/** Le fort des Géomètres, au bout de la rue de Colossie. */
	GEOMETRES(-592, -272, 90, 40, -208, 352),
	/** Le tribunal des Juges, au bout de la rue de la Marge : un cercle de ville haché en lignes. */
	JUGES(-640, 96, 96, 40, 352, 160),
	/** L'opéra des Maîtres de chœur, au bout de la rue de Cendreval. */
	CHORISTES(192, 624, 90, 40, 224, 352),
	/** La ville des Porte-lumière, tout droit au sud, derrière le mur d'Odilon : entre deux rues, au bout d'aucune. */
	PORTEURS(0, 880, 96, 40, -336, 192);

	private static final int NONE = Integer.MIN_VALUE;

	private final int x;
	private final int z;
	private final int radius;
	private final int slope;
	private final int nearX;
	private final int nearZ;
	private volatile int ground = NONE;
	/** Sa place tirée au sort, ou null dans un monde d'avant le tirage. */
	private volatile Places.@Nullable Place place;
	private @Nullable CityBlocks blocks;

	/** Le centre tombe au coin d'un tronçon : des multiples de 16. {@code nearX}, {@code nearZ} : sa place dans la map de test. */
	Ruin(int x, int z, int radius, int slope, int nearX, int nearZ) {
		this.x = x;
		this.z = z;
		this.radius = radius;
		this.slope = slope;
		this.nearX = nearX;
		this.nearZ = nearZ;
	}

	/** Nom du dossier de son dessin et de ses clés de langue. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Son nom dans l'état du Garde-sort, donc dans les mondes enregistrés. */
	@Override
	public String getSerializedName() {
		return id();
	}

	public int x() {
		Places.Place at = place;
		return Hautaccord.compact() ? nearX : at == null ? x : at.x();
	}

	public int z() {
		Places.Place at = place;
		return Hautaccord.compact() ? nearZ : at == null ? z : at.z();
	}

	/** Le sens de son dessin, à plat. Il ne dépend pas de sa place : le dessin n'est jamais tourné. */
	public Vec3 ahead() {
		return new Vec3(-x, 0, -z).normalize();
	}

	public int radius() {
		return radius;
	}

	void place(Places.@Nullable Place at) {
		place = at;
	}

	void ground(@Nullable Integer height) {
		ground = height == null ? NONE : height;
	}

	/** Ce monde a-t-il cette ruine ? Un monde commencé avant elle ne la reçoit jamais. */
	public boolean exists() {
		return Hautaccord.exists() && ground != NONE;
	}

	synchronized CityBlocks blocks() {
		if (blocks == null) {
			blocks = new CityBlocks(id());
		}
		return blocks;
	}

	CityGen.Site site() {
		return new CityGen.Site(blocks(), x(), z(), radius, Hautaccord.compact() ? 0 : slope, ground, false);
	}

	/** Un lieu nommé de cette ruine, dans ce monde. */
	public BlockPos spot(String name) {
		return blocks().spots.get(name).at().offset(x(), ground, z());
	}

	/** Vers où l'on regarde à cet endroit, en degrés. */
	public float yaw(String name) {
		return blocks().spots.get(name).yaw();
	}

	/** Combien de lieux de cette ruine commencent ainsi. */
	public int count(String prefix) {
		return (int) blocks().spots.keySet().stream().filter(n -> n.startsWith(prefix)).count();
	}

	/** Ce point est-il dans la ruine ? */
	public boolean holds(BlockPos p) {
		int dx = p.getX() - x();
		int dz = p.getZ() - z();
		return exists() && dx * dx + dz * dz <= radius * radius && p.getY() > ground - 14;
	}
}
