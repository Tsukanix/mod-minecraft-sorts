package com.tsukanix.arcanum.city;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;

/**
 * Les camps des Héritiers (docs/histoire/secte.md) : sept avant-postes, trois dessins, et un quartier général. Leur place est tirée au sort
 * dans chaque monde neuf, comme celle des {@link Ruin}, et leur entrée regarde vers la ville. Les noms disent leur place d'avant le tirage,
 * que les mondes plus anciens gardent.
 */
public enum Camp {
	EST(976, -176, "avant_poste_0", Rotation.CLOCKWISE_90, -368, 368),
	SUD_EST(800, 640, "avant_poste_1", Rotation.CLOCKWISE_90, -80, 832),
	SUD(400, 1040, "avant_poste_2", Rotation.CLOCKWISE_180, -432, 432),
	SUD_OUEST(-720, 752, "avant_poste_0", Rotation.CLOCKWISE_180, 16, 848),
	OUEST(-1008, 208, "avant_poste_1", Rotation.COUNTERCLOCKWISE_90, 368, 688),
	NORD_OUEST(-832, -592, "avant_poste_2", Rotation.COUNTERCLOCKWISE_90, -448, 320),
	NORD(-96, -1040, "avant_poste_0", Rotation.NONE, -368, 688),
	/** La cathédrale occupée, derrière les fossés des Rois-maçons. */
	SIEGE(704, -832, "siege", Rotation.CLOCKWISE_180, -480, 528);

	private static final int NONE = Integer.MIN_VALUE;
	private static final int SLOPE = 30;

	private final int x;
	private final int z;
	private final String drawing;
	private final Rotation turn;
	private final int nearX;
	private final int nearZ;
	private volatile int ground = NONE;
	/** Sa place tirée au sort, ou null dans un monde d'avant le tirage. */
	private volatile Places.@Nullable Place place;
	private @Nullable CityBlocks blocks;
	/** Le sens de {@link #blocks}. */
	private @Nullable Rotation turned;

	/** Le centre tombe au coin d'un tronçon : des multiples de 16. {@code nearX}, {@code nearZ} : sa place dans la map de test. */
	Camp(int x, int z, String drawing, Rotation turn, int nearX, int nearZ) {
		this.x = x;
		this.z = z;
		this.drawing = drawing;
		this.turn = turn;
		this.nearX = nearX;
		this.nearZ = nearZ;
	}

	/** Son nom dans la sauvegarde. */
	public String id() {
		return "camp_" + name().toLowerCase(Locale.ROOT);
	}

	/** Est-ce un quartier général, avec son chef ? */
	public boolean headquarters() {
		return this == SIEGE;
	}

	public int x() {
		Places.Place at = place;
		return Hautaccord.compact() ? nearX : at == null ? x : at.x();
	}

	public int z() {
		Places.Place at = place;
		return Hautaccord.compact() ? nearZ : at == null ? z : at.z();
	}

	public int radius() {
		return headquarters() ? 54 : 36;
	}

	void place(Places.@Nullable Place at) {
		place = at;
	}

	void ground(@Nullable Integer height) {
		ground = height == null ? NONE : height;
	}

	/** Ce monde a-t-il ce camp ? Un monde commencé avant lui ne le reçoit jamais. */
	public boolean exists() {
		return Hautaccord.exists() && ground != NONE;
	}

	synchronized CityBlocks blocks() {
		Rotation now = turn();
		if (blocks == null || turned != now) {
			blocks = new CityBlocks(drawing, now);
			turned = now;
		}
		return blocks;
	}

	/** L'entrée regarde vers la ville, au quart de tour près. */
	private Rotation turn() {
		Places.Place at = place;
		if (at == null || Hautaccord.compact()) {
			return turn;
		}
		Rotation in = Math.abs(at.x()) > Math.abs(at.z()) ? at.x() > 0 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90 : at.z() > 0 ? Rotation.CLOCKWISE_180 : Rotation.NONE;
		return headquarters() ? in.getRotated(Rotation.CLOCKWISE_180) : in; // la cathédrale est dessinée dans l'autre sens
	}

	CityGen.Site site() {
		return new CityGen.Site(blocks(), x(), z(), radius(), Hautaccord.compact() ? 0 : SLOPE, ground, false);
	}

	/** Un lieu nommé de ce camp, dans ce monde. */
	public BlockPos spot(String name) {
		return blocks().spots.get(name).at().offset(x(), ground, z());
	}

	/** Vers où l'on regarde à cet endroit, en degrés. */
	public float yaw(String name) {
		return blocks().spots.get(name).yaw();
	}

	/** Combien de lieux de ce camp commencent ainsi. */
	public int count(String prefix) {
		return (int) blocks().spots.keySet().stream().filter(n -> n.startsWith(prefix)).count();
	}

	/** Ce point est-il dans le camp ? */
	public boolean holds(BlockPos p) {
		int dx = p.getX() - x();
		int dz = p.getZ() - z();
		return exists() && dx * dx + dz * dz <= radius() * radius() && p.getY() > ground - 14;
	}
}
