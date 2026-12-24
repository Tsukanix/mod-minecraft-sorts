package com.tsukanix.arcanum.raid;

import com.tsukanix.arcanum.infusion.Memories;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Feats;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.progress.Tomes;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Ce que donne une victoire, à chaque joueur présent : éclats, relique (une fois par difficulté), et l'ultime la première fois. */
final class RaidRewards {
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
		float mana = Adventure.maxMana(p);
		boolean first = Progress.won(p, def.id());
		Feats.raid(p, def.id(), raid.options().difficulty().id());
		if (first) {
			var book = Tomes.ofRaid(def.id());
			if (book != null) {
				item(p, new ItemStack(book));
			}
			ModItems.spellStaffs().stream().filter(s -> def.gives(s.spell().id().getPath())).forEach(s -> {
				item(p, new ItemStack(s));
				Memories.learn(p, s.spell()); // le gardien grave aussi son sort dans le Bassin
			});
			if (Adventure.maxMana(p) > mana) {
				p.sendSystemMessage(Component.translatable("message.arcanum.raid.mana", Math.round(Adventure.maxMana(p))).withStyle(ChatFormatting.AQUA));
			}
		}
	}

	private static void item(ServerPlayer p, ItemStack stack) {
		p.sendSystemMessage(Component.translatable("message.arcanum.raid.reward", stack.getCount(), stack.getHoverName()).withStyle(ChatFormatting.GOLD));
		p.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
	}
}
