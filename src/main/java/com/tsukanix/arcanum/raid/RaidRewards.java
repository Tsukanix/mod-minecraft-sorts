package com.tsukanix.arcanum.raid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.infusion.Memories;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.progress.Feats;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.progress.SpellSources;
import com.tsukanix.arcanum.progress.Tomes;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Ce que donne une victoire, à chaque joueur présent : éclats, relique (une fois par difficulté), et l'ultime la première fois. */
final class RaidRewards {
	/** Ces sorts dorment maintenant dans les ruines ; une partie créée avant elles les gagne toujours ici. */
	private static final Map<String, String> FORMER = Map.of("citadel", "stone_cohort", "world_trees", "zenith_column", "cathedral", "tempest_organ", "library", "sealed_court", "battlefield", "annihilation");

	/** Expérience d'une victoire pour l'arbre de l'arme du joueur : la première fois, les suivantes, et par difficulté au-dessus. */
	private static final int FIRST_XP = 600;
	private static final int AGAIN_XP = 200;
	private static final int HARDER_XP = 100;

	/** Récompenses gardées pour un joueur au sac plein, jusqu'à son retour. */
	private static final Map<UUID, List<ItemStack>> LATE = new HashMap<>();

	private RaidRewards() {
	}

	static void give(Raid raid) {
		if (raid.options().variant() != RaidOptions.Variant.FULL && raid.options().variant() != RaidOptions.Variant.RACE) {
			return; // l'entraînement ne rapporte rien
		}
		for (ServerPlayer p : raid.players()) {
			give(raid, p);
		}
	}

	private static void give(Raid raid, ServerPlayer p) {
		RaidDef def = raid.def();
		int difficulty = raid.options().difficulty().ordinal();
		item(p, new ItemStack(Relics.OATH_SHARD, 2 + difficulty));
		Item relic = Relics.of(def.id());
		if (relic != null && Progress.relic(p, def.id(), raid.options().difficulty().id())) {
			item(p, new ItemStack(relic));
		}
		boolean first = Progress.won(p, def.id());
		Tree tree = Skills.favourite(p);
		if (tree != null) {
			int xp = (first ? FIRST_XP : AGAIN_XP) + HARDER_XP * difficulty;
			Skills.award(p, tree, xp);
			p.sendSystemMessage(Component.translatable("message.arcanum.raid.xp", xp, tree.title()).withStyle(ChatFormatting.AQUA));
		}
		Feats.raid(p, def.id(), raid.options().difficulty().id());
		if (first) {
			var book = Tomes.ofRaid(def.id());
			if (book != null) {
				item(p, new ItemStack(book));
			}
			ModItems.spellStaffs().stream().filter(s -> def.gives(s.spell().id().getPath()) || !SpellSources.ruins() && s.spell().id().getPath().equals(FORMER.get(def.id()))).forEach(s -> {
				item(p, new ItemStack(s));
				Memories.learn(p, s.spell()); // le gardien grave aussi son sort dans le Bassin
			});
		}
	}

	private static void item(ServerPlayer p, ItemStack stack) {
		p.sendSystemMessage(Component.translatable("message.arcanum.raid.reward", stack.getCount(), stack.getHoverName()).withStyle(ChatFormatting.GOLD));
		if (ArenaMaps.is(p.level()) && p.getInventory().getFreeSlot() < 0) {
			LATE.computeIfAbsent(p.getUUID(), id -> new ArrayList<>()).add(stack); // sac plein : au sol de l'arène, elle serait perdue
		} else {
			p.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		}
	}

	/** Rend ce qui n'entrait pas dans le sac, une fois le joueur revenu dans son monde : le trop-plein tombe à ses pieds. */
	static void tick(MinecraftServer server) {
		for (UUID id : LATE.isEmpty() ? Set.<UUID>of() : Set.copyOf(LATE.keySet())) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null && p.isAlive() && !ArenaMaps.is(p.level())) {
				LATE.remove(id).forEach(s -> p.getInventory().placeItemBackInInventory(s, Prediction.SERVER_ONLY));
			}
		}
	}
}
