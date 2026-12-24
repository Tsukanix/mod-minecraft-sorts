package com.tsukanix.arcanum.city;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.math.Transformation;
import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.progress.Relics;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * La chambre forte de la Tour de l'Accord : onze socles, un par gardien. Quand un joueur de ce monde en a vaincu un, sa relique apparaît sur
 * le socle de son univers, et elle y reste. C'est une image : personne ne perd la sienne, et personne ne peut la prendre.
 */
public final class Vault {
	/** Le raid de chaque socle, dans l'ordre des quartiers. */
	private static final List<String> SOCLES = List.of("necropolis", "citadel", "forge", "sand_temple", "colosseum", "battlefield", "cathedral", "world_trees", "library", "bridge", "sky_isles");
	private static final AttachmentType<Set<String>> KEPT = AttachmentRegistry.create(Arcanum.id("vault"),
		b -> b.persistent(Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf)));
	private static final String TAG = "arcanum.vault";
	private static final int EVERY = 40;
	private static final double SEEN = 32 * 32;

	private Vault() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (Hautaccord.exists() && server.getTickCount() % EVERY == 0) {
				look(server);
			}
		});
	}

	/** Quelqu'un est assez près pour voir : ce que les joueurs présents ont rapporté rejoint les socles. */
	private static void look(MinecraftServer server) {
		ServerLevel level = server.overworld();
		BlockPos room = Hautaccord.spot("coffre");
		Set<String> kept = level.getAttachedOrElse(KEPT, Set.of());
		Set<String> now = new HashSet<>(kept);
		boolean near = false;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			now.addAll(Progress.of(p).raids());
			near |= p.level() == level && p.blockPosition().distSqr(room) < SEEN;
		}
		if (now.size() > kept.size()) {
			level.setAttached(KEPT, Set.copyOf(now));
		}
		if (near && level.dimension() == Level.OVERWORLD) {
			for (String raid : now) {
				show(level, raid);
			}
		}
	}

	private static void show(ServerLevel level, String raid) {
		int i = SOCLES.indexOf(raid);
		if (i < 0 || Relics.of(raid) == null) {
			return;
		}
		BlockPos at = Hautaccord.spot("socle_" + i);
		if (!level.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(at), d -> d.entityTags().contains(TAG)).isEmpty()) {
			return;
		}
		Display.ItemDisplay relic = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		relic.setPos(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
		relic.setItemStack(new ItemStack(Relics.of(raid)));
		relic.setBillboardConstraints(Display.BillboardConstraints.VERTICAL);
		relic.setBrightnessOverride(Brightness.FULL_BRIGHT);
		relic.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.8F), new Quaternionf()));
		relic.addTag(TAG);
		level.addFreshEntity(relic);
	}

	/** Reliques posées dans la salle, pour les essais. */
	public static int shown(ServerLevel level) {
		return level.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(Hautaccord.spot("coffre")).inflate(14), d -> d.entityTags().contains(TAG)).size();
	}
}
