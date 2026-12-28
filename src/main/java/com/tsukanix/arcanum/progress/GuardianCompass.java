package com.tsukanix.arcanum.progress;

import java.util.function.Consumer;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.world.RaidSite;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Boussole des gardiens : montre le lieu du prochain raid jamais gagné, dans l'ordre conseillé. */
public final class GuardianCompass extends Item {
	private static final int COOLDOWN = 200;
	private static final String[] WINDS = {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};
	public static Item ITEM;

	private GuardianCompass(Properties properties) {
		super(properties);
	}

	static void register() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id("guardian_compass"));
		ITEM = Registry.register(BuiltInRegistries.ITEM, key, new GuardianCompass(new Properties().setId(key).stacksTo(1)));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
		out.accept(Component.translatable("item.arcanum.guardian_compass.desc").withStyle(ChatFormatting.GRAY));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer p) {
			p.getCooldowns().addCooldown(p.getItemInHand(hand), COOLDOWN);
			point(server, p);
		}
		return InteractionResult.SUCCESS;
	}

	/** Le premier raid jamais gagné par ce joueur, dans l'ordre conseillé, ou null. */
	public static @Nullable String nextRaid(ServerPlayer p) {
		var won = Progress.of(p).raids();
		return Raids.ids().stream().filter(id -> !won.contains(id)).findFirst().orElse(null);
	}

	/** Le lieu qu'elle montre : le prochain gardien ; après le dernier, la plaine noire tant que la graine n'y est pas. */
	public static @Nullable String goal(ServerPlayer p) {
		String next = nextRaid(p);
		return next == null && Quests.current(p) == QuestStep.PLANT ? "battlefield" : next;
	}

	/** Le chemin à plat jusqu'à son lieu, ou null. */
	private static @Nullable Vec3 way(ServerLevel level, ServerPlayer p) {
		String next = goal(p);
		BlockPos at = next == null ? null : RaidSite.nearest(level, next, p.blockPosition());
		return at == null ? null : new Vec3(at.getX() + 0.5 - p.getX(), 0, at.getZ() + 0.5 - p.getZ());
	}

	/** Où est le prochain gardien, en une phrase (boussole, et Tibalt). */
	public static Component next(ServerLevel level, ServerPlayer p) {
		String next = goal(p);
		if (next == null) {
			return Component.translatable("message.arcanum.compass.done").withStyle(ChatFormatting.GOLD);
		}
		Vec3 way = way(level, p);
		if (way == null) {
			return Component.translatable("message.arcanum.compass.none", Component.translatable("raid.arcanum.name." + next)).withStyle(ChatFormatting.GRAY);
		}
		int wind = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-way.x, way.z)) / 45), 8);
		return Component.translatable("message.arcanum.compass.found", Component.translatable("raid.arcanum.name." + next).withStyle(ChatFormatting.GOLD),
			Component.translatable("raid.arcanum.place." + next), (int) (Math.round(way.length() / 10) * 10), Component.translatable("message.arcanum.wind." + WINDS[wind]));
	}

	/** Où est ce lieu, vu d'ici, en une phrase. */
	public static Component toward(ServerPlayer p, Component name, int x, int z) {
		double dx = x - p.getX();
		double dz = z - p.getZ();
		int wind = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45), 8);
		return Component.translatable("message.arcanum.compass.place", name.copy().withStyle(ChatFormatting.GOLD), (int) (Math.round(Math.hypot(dx, dz) / 10) * 10), Component.translatable("message.arcanum.wind." + WINDS[wind]));
	}

	private static void point(ServerLevel level, ServerPlayer p) {
		Vec3 way = way(level, p);
		if (level.dimension() != Level.OVERWORLD && way == null) { // dans le Nether, elle ne connaît que la Forge
			p.sendSystemMessage(Component.translatable("message.arcanum.compass.lost").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		p.sendSystemMessage(next(level, p));
		if (way == null) {
			return;
		}
		Vec3 dir = way.normalize();
		for (int i = 2; i < 26; i++) {
			Vec3 q = p.getEyePosition().add(dir.scale(i * 0.7));
			level.sendParticles(p, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xC79BFF, 1.2F), true, true, q.x, q.y - 0.3, q.z, 2, 0.05, 0.05, 0.05, 0);
		}
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 1.2F);
	}
}
