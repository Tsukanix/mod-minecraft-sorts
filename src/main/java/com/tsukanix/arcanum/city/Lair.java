package com.tsukanix.arcanum.city;

import net.minecraft.core.BlockPos;

/** Un lieu tenu par les Héritiers : un des huit camps de l'histoire ({@link Camp}), ou un avant-poste trouvé au loin ({@link Outpost}). */
public interface Lair {
	/** Son nom dans la sauvegarde. */
	String id();

	/** Est-ce un quartier général, avec son chef ? */
	boolean headquarters();

	int x();

	int z();

	int radius();

	/** Un lieu nommé de cet endroit, dans ce monde. */
	BlockPos spot(String name);

	/** Combien de lieux nommés commencent ainsi. */
	int count(String prefix);
}
