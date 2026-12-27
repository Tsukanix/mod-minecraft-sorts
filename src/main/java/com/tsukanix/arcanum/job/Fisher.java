package com.tsukanix.arcanum.job;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.map.Markers;
import com.tsukanix.arcanum.ore.WorldLands;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Le pêcheur : la canne. À gauche, les eaux ; à droite, ce qu'elles gardent au fond. */
public final class Fisher {
	private static final float XP = 18;
	private static final double DOUBLE = 0.2;
	private static final double WORLD = 0.15;
	private static final double TREASURE = 0.12;
	private static final double RING = 0.05;
	private static final double PEARL = 0.03;
	private static final double BOTTLE = 0.04;
	private static final double BAIT = 0.6;
	private static final double THROW = 1.35;
	/** La touche s'entend ce nombre de ticks avant de mordre. */
	private static final int WARNING = 20;
	private static final int RINGS = 6;
	private static final double SHOAL_NEAR = 4;
	private static final int SHOAL_RANGE = 10;
	private static final int SHOAL_TICKS = 20 * 90;
	private static final int STRANGE_TICKS = 100;
	private static final int CLOUDS = 180;
	private static final double REACH = 24;

	private record Shoal(BlockPos at, long until) {
	}

	private static final Map<UUID, Shoal> SHOALS = new HashMap<>();

	private Fisher() {
	}

	static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof FishingHook hook && hook.tickCount == 0 && hook.getPlayerOwner() instanceof ServerPlayer p && Skills.has(p, Tree.FISHER, Node.TRUNK2)) {
				hook.setDeltaMovement(hook.getDeltaMovement().scale(THROW));
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SHOALS.remove(handler.player.getUUID()));
	}

	/** À chaque tick, bouchon à l'eau. {@code waiting} : ticks avant que le poisson approche ; {@code biting} : avant qu'il morde. Rend les ticks à gagner. */
	public static int floating(FishingHook hook, int waiting, int biting) {
		if (!(hook.getPlayerOwner() instanceof ServerPlayer p)) {
			return 0;
		}
		if (biting == WARNING && Skills.has(p, Tree.FISHER, Node.TRUNK1)) {
			Jobs.sound(p, p.position(), "block.note_block.bell", 0.6F, 1.6F);
			p.level().sendParticles(ParticleTypes.NOTE, hook.getX(), hook.getY() + 0.8, hook.getZ(), 1, 0, 0, 0, 0);
		}
		Shoal shoal = SHOALS.get(p.getUUID());
		return waiting > 1 && shoal != null && hook.position().distanceTo(Vec3.atCenterOf(shoal.at)) < SHOAL_NEAR ? 1 : 0;
	}

	/** Le bouchon revient avec une prise, posée dans {@code caught}. */
	public static void caught(FishingHook hook, ServerPlayer p) {
		ServerLevel level = p.level();
		List<ItemEntity> fresh = level.getEntitiesOfClass(ItemEntity.class, hook.getBoundingBox().inflate(1), e -> e.tickCount == 0);
		Skills.award(p, Tree.FISHER, XP);
		if (fresh.isEmpty() || !Skills.active(p)) {
			return;
		}
		ItemEntity first = fresh.getFirst();
		ItemStack bait = p.getOffhandItem();
		if (bait.is(ItemTags.FISHES) && first.getItem().is(ItemTags.FISHES) && Skills.has(p, Tree.FISHER, Node.LEFT1) && Jobs.chance(p, BAIT)) {
			first.setItem(new ItemStack(bait.getItem())); // le poisson dans l'autre main attire les siens
		}
		Vec3 at = first.position();
		Vec3 pull = first.getDeltaMovement();
		if (Skills.has(p, Tree.FISHER, Node.TRUNK3) && Jobs.chance(p, DOUBLE)) {
			reel(p, at, pull, first.getItem().copy());
		}
		if (Skills.has(p, Tree.FISHER, Node.LEFT3) && Jobs.chance(p, WORLD)) {
			reel(p, at, pull, worldFish(level.getBiome(hook.blockPosition())));
		}
		if (Skills.has(p, Tree.FISHER, Node.RIGHT1) && Jobs.chance(p, TREASURE)) {
			treasure(p, at).forEach(s -> reel(p, at, pull, s));
		}
		if (Skills.has(p, Tree.FISHER, Node.RIGHT2) && Jobs.chance(p, RING)) {
			reel(p, at, pull, ring(p));
		}
		if (Skills.has(p, Tree.FISHER, Node.RIGHT3) && Jobs.chance(p, PEARL)) {
			reel(p, at, pull, new ItemStack(WorldOre.TIDE_PEARL.gem()));
		}
		if (Skills.has(p, Tree.FISHER, Node.RIGHT4) && Jobs.chance(p, BOTTLE)) {
			reel(p, at, pull, new ItemStack(Items.GLASS_BOTTLE));
			Markers.hint(p, "message.arcanum.job.bottle");
		}
	}

	private static void reel(ServerPlayer p, Vec3 at, Vec3 motion, ItemStack stack) {
		ItemEntity e = new ItemEntity(p.level(), at.x, at.y, at.z, stack);
		e.setDeltaMovement(motion);
		p.level().addFreshEntity(e);
	}

	private static List<ItemStack> treasure(ServerPlayer p, Vec3 at) {
		LootParams params = new LootParams.Builder(p.level()).withParameter(LootContextParams.ORIGIN, at).withParameter(LootContextParams.TOOL, p.getMainHandItem())
			.withLuck(p.getLuck()).create(LootContextParamSets.FISHING);
		return p.level().getServer().reloadableRegistries().getLootTable(BuiltInLootTables.FISHING_TREASURE).getRandomItems(params);
	}

	/** Un poisson qui porte la couleur du monde dont cette eau garde la trace. */
	private static ItemStack worldFish(Holder<Biome> b) {
		String world = WorldLands.tide(b) || WorldLands.shore(b) ? "ondelune" : WorldLands.vigil(b) ? "blancveille" : WorldLands.noon(b) ? "midi" : WorldLands.ink(b) ? "marge"
			: WorldLands.sap(b) ? "seve" : WorldLands.wall(b) ? "murval" : WorldLands.giant(b) ? "colossie" : WorldLands.feast(b) ? "liesse" : "ondelune";
		return named(Items.COOKED_COD, Component.translatable("item.arcanum.world_fish", Component.translatable("world.arcanum." + world)), ChatFormatting.AQUA,
			List.of(Component.translatable("item.arcanum.world_fish." + world)));
	}

	private static ItemStack ring(ServerPlayer p) {
		return named(Items.GOLD_NUGGET, Component.translatable("item.arcanum.old_ring"), ChatFormatting.GOLD, List.of(Component.translatable("item.arcanum.old_ring." + p.getRandom().nextInt(RINGS))));
	}

	private static ItemStack named(Item item, Component name, ChatFormatting color, List<Component> lines) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.ITEM_NAME, name.copy().withStyle(color));
		stack.set(DataComponents.LORE, new ItemLore(lines.stream().<Component>map(l -> l.copy().withStyle(s -> s.withItalic(true).withColor(ChatFormatting.GRAY))).toList()));
		return stack;
	}

	/** Une fois par seconde, canne en main : le banc du moment se voit à ses bulles. */
	static void second(ServerPlayer p) {
		if (!Skills.has(p, Tree.FISHER, Node.LEFT2)) {
			return;
		}
		ServerLevel level = p.level();
		long now = level.getGameTime();
		Shoal s = SHOALS.get(p.getUUID());
		if (s == null || s.until < now || !s.at.closerToCenterThan(p.position(), SHOAL_RANGE * 2.5)) {
			s = look(p, now);
			if (s == null) {
				SHOALS.remove(p.getUUID());
				return;
			}
			SHOALS.put(p.getUUID(), s);
		}
		level.sendParticles(p, ParticleTypes.BUBBLE_POP, true, true, s.at.getX() + 0.5, s.at.getY() + 1.05, s.at.getZ() + 0.5, 12, 1, 0.05, 1, 0.01);
		level.sendParticles(p, ParticleTypes.FISHING, true, true, s.at.getX() + 0.5, s.at.getY() + 1, s.at.getZ() + 0.5, 8, 0.9, 0, 0.9, 0.02);
	}

	private static @Nullable Shoal look(ServerPlayer p, long now) {
		for (int i = 0; i < 24; i++) {
			BlockPos.MutableBlockPos b = p.blockPosition().offset(p.getRandom().nextInt(2 * SHOAL_RANGE + 1) - SHOAL_RANGE, 2, p.getRandom().nextInt(2 * SHOAL_RANGE + 1) - SHOAL_RANGE).mutable();
			for (int dy = 0; dy < 10; dy++, b.move(0, -1, 0)) {
				if (p.level().getFluidState(b).is(FluidTags.WATER) && p.level().getBlockState(b.above()).isAir() && p.level().getFluidState(b.below()).is(FluidTags.WATER)) {
					return new Shoal(b.immutable(), now + SHOAL_TICKS);
				}
			}
		}
		return null;
	}

	/** Vers la lave, ou du haut des nuages : la pêche étrange. Accroupi : la grosse prise. */
	static boolean power(ServerPlayer p) {
		if (p.isShiftKeyDown() && Skills.has(p, Tree.FISHER, Node.SUMMIT)) {
			big(p);
			return true;
		}
		if (!Skills.has(p, Tree.FISHER, Node.LEFT4) || p.getCooldowns().isOnCooldown(p.getMainHandItem())) {
			return false;
		}
		Vec3 from = p.getEyePosition();
		Vec3 to = from.add(p.getLookAngle().scale(REACH));
		HitResult hit = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		boolean lava = hit.getType() != HitResult.Type.MISS && p.level().getFluidState(BlockPos.containing(hit.getLocation().add(0, -0.1, 0))).is(FluidTags.LAVA);
		if (!lava && (hit.getType() != HitResult.Type.MISS || p.getY() < CLOUDS)) {
			return false;
		}
		Vec3 at = hit.getLocation();
		p.getCooldowns().addCooldown(p.getMainHandItem(), STRANGE_TICKS + 20);
		p.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		Jobs.sound(p, p.position(), "entity.fishing_bobber.throw", 0.8F, 0.6F);
		p.level().sendParticles(lava ? ParticleTypes.LAVA : ParticleTypes.CLOUD, at.x, at.y, at.z, 12, 0.3, 0.2, 0.3, 0.02);
		ItemStack rod = p.getMainHandItem();
		Jobs.later(STRANGE_TICKS, () -> {
			if (!p.isAlive() || p.getMainHandItem() != rod) {
				return;
			}
			List<Item> catches = lava ? List.of(Items.MAGMA_CREAM, Items.BLAZE_POWDER, Items.GOLD_NUGGET, Items.OBSIDIAN, Items.QUARTZ, Items.NETHERITE_SCRAP)
				: List.of(Items.FEATHER, Items.WIND_CHARGE, Items.STRING, Items.PHANTOM_MEMBRANE, Items.GLOWSTONE_DUST, WorldOre.PLUMESTONE.gem());
			int i = Math.min(p.getRandom().nextInt(catches.size()), p.getRandom().nextInt(catches.size()));
			Jobs.give(p, new ItemStack(catches.get(i)));
			Skills.award(p, Tree.FISHER, XP);
			rod.hurtAndBreak(1, p, InteractionHand.MAIN_HAND);
			Jobs.sound(p, p.position(), "entity.fishing_bobber.retrieve", 1, 0.7F);
		});
		return true;
	}

	private static void big(ServerPlayer p) {
		if (p.fishing == null || !p.fishing.isInWater()) {
			Jobs.say(p, Component.translatable("message.arcanum.job.big.no").withStyle(ChatFormatting.GRAY));
			return;
		}
		if (!Jobs.today(p, "fisher")) {
			return;
		}
		Vec3 at = p.fishing.position();
		Vec3 pull = p.position().subtract(at).scale(0.1).add(0, 0.5, 0);
		reel(p, at, pull, named(Items.COOKED_SALMON, Component.translatable("item.arcanum.big_catch"), ChatFormatting.LIGHT_PURPLE,
			List.of(Component.translatable("item.arcanum.big_catch.desc"))));
		for (int i = 0; i < 3; i++) {
			treasure(p, at).forEach(s -> reel(p, at, pull, s));
		}
		Skills.award(p, Tree.FISHER, XP * 3);
		p.level().sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.3, at.z, 200, 1.2, 0.4, 1.2, 0.3);
		Jobs.sound(p, at, "entity.dolphin.splash", 1.5F, 0.5F);
		p.fishing.discard();
	}
}
