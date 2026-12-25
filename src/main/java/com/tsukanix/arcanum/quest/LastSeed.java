package com.tsukanix.arcanum.quest;

import java.util.List;

import com.tsukanix.arcanum.infusion.Memories;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.spell.WorldTree;
import com.tsukanix.arcanum.world.RaidSite;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Le dernier geste : la Graine patiente posée dans la cendre, près de la pierre du Général. L'Arbre du monde pousse et reste.
 * La graine garde sa coque : le joueur ne perd pas sa relique.
 */
public final class LastSeed {
	/** Entre la pierre du Général et le pied de l'arbre : assez loin pour ne pas l'engloutir, assez près pour être chez lui. */
	private static final double NEAR = 24;
	private static final double FAR = 110;
	private static final int LINES = 4;
	private static final int LINE = 70;

	private static @Nullable ServerLevel level;
	private static Vec3 foot = Vec3.ZERO;
	private static int age;

	private LastSeed() {
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (!(player instanceof ServerPlayer p) || !p.getItemInHand(hand).is(Relics.SEED) || Quests.current(p) != QuestStep.PLANT || !Adventure.on(p.level().getServer())) {
				return InteractionResult.PASS;
			}
			return plant(p, hit.getDirection() == Direction.UP ? hit.getBlockPos().above() : hit.getBlockPos().relative(hit.getDirection()));
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> tick());
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> level = null);
	}

	/** Pose la graine ici, si l'endroit convient. */
	public static InteractionResult plant(ServerPlayer p, BlockPos at) {
		ServerLevel here = p.level();
		if (here.dimension() != Level.OVERWORLD) {
			return refuse(p, "elsewhere");
		}
		BlockPos stone = RaidSite.nearest(here, "battlefield", at);
		double gap = stone == null ? NEAR : Math.hypot(stone.getX() - at.getX(), stone.getZ() - at.getZ());
		if (gap > FAR) {
			return refuse(p, "elsewhere");
		}
		if (gap < NEAR) {
			return refuse(p, "close");
		}
		if (!here.canSeeSky(at) || WorldTree.room(here, at.getY()) < WorldTree.LEAST) {
			return refuse(p, "sky");
		}
		WorldTree.Tree tree = WorldTree.near(here, at.getX(), at.getZ(), WorldTree.APART);
		WorldTree.grow(p, tree != null ? tree : WorldTree.plant(here, at), 0);
		level = here;
		foot = Vec3.atBottomCenterOf(at);
		age = 0;
		List<ServerPlayer> together = here.players().stream().filter(q -> q == p || q.distanceTo(p) < 48 && Quests.current(q) == QuestStep.PLANT).toList();
		Quests.event(p, QuestStep.PLANT);
		for (ServerPlayer q : together) {
			ModItems.spellStaffs().stream().filter(s -> s.spell().id().getPath().equals("world_tree")).forEach(s -> {
				ItemStack staff = new ItemStack(s);
				q.sendSystemMessage(Component.translatable("message.arcanum.raid.reward", 1, staff.getHoverName()).withStyle(ChatFormatting.GOLD));
				q.getInventory().placeItemBackInInventory(staff, Prediction.SERVER_ONLY);
				Memories.learn(q, s.spell());
			});
		}
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult refuse(ServerPlayer p, String why) {
		p.sendOverlayMessage(Component.translatable("message.arcanum.seed." + why).withStyle(ChatFormatting.GRAY));
		return InteractionResult.FAIL;
	}

	/** Pendant qu'il pousse : la terre gronde, puis Ysaure parle. */
	private static void tick() {
		if (level == null) {
			return;
		}
		int t = age++;
		if (t < WorldTree.GROW && t % 12 == 0) {
			level.playSound(null, foot.x, foot.y, foot.z, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 3, 0.5F + 0.4F * t / WorldTree.GROW);
			level.sendParticles(SoftParticles.GLOW, foot.x, foot.y + 1, foot.z, 40, 5, 0.4, 5, 0.1);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, foot.x, foot.y + 1, foot.z, 30, 9, 0.6, 9, 0);
		}
		int line = t / LINE - 1;
		if (t % LINE == 0 && line >= 0) {
			if (line >= LINES) {
				level = null;
				return;
			}
			for (ServerPlayer p : level.players()) {
				if (p.distanceToSqr(foot) < 160 * 160) {
					p.sendSystemMessage(Component.translatable("message.arcanum.seed.line." + line).withStyle(line == 0 ? ChatFormatting.GRAY : ChatFormatting.LIGHT_PURPLE));
				}
			}
			level.playSound(null, foot.x, foot.y, foot.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 4, 0.8F + line * 0.1F);
		}
	}
}
