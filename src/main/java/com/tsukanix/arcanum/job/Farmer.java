package com.tsukanix.arcanum.job;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Le fermier : la houe. À gauche, les champs ; à droite, la table et ses repas. */
public final class Farmer {
	private static final float XP = 2;
	private static final double DOUBLE = 0.15;
	private static final double RARE = 0.01;
	private static final int FIELD = 6;
	private static final int FULL_FIELD = 10;
	private static final int FULL_MAX = 256;
	private static final double GROW = 0.04;
	private static final double SCARECROW = 48;
	private static final float MEAL_MANA = 4;
	private static final double TABLE = 8;
	private static final double FEAST = 16;
	private static final int SHIELD_TICKS = 20 * 45;
	private static final int FEAST_TICKS = 20 * 60 * 5;

	/** Des plantes qui n'ont rien à faire dans ce champ. */
	private static final List<Item> ELSEWHERE = List.of(Items.TORCHFLOWER_SEEDS, Items.PITCHER_POD, Items.GLOW_BERRIES, Items.NETHER_WART, Items.CHORUS_FRUIT);

	private Farmer() {
	}

	private static boolean ripe(BlockState s) {
		return s.getBlock() instanceof CropBlock c && c.isMaxAge(s) || s.getBlock() instanceof NetherWartBlock && s.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
	}

	static void broken(ServerPlayer p, BlockPos pos, BlockState state, boolean first) {
		if (!ripe(state)) {
			return;
		}
		ServerLevel level = p.level();
		Skills.award(p, Tree.FARMER, XP);
		Vec3 at = Vec3.atCenterOf(pos);
		if (Skills.has(p, Tree.FARMER, Node.LEFT3) && Jobs.chance(p, DOUBLE)) {
			Block.dropResources(state, level, pos, null, p, p.getMainHandItem());
		}
		if (Skills.has(p, Tree.FARMER, Node.LEFT4) && Jobs.chance(p, RARE)) {
			Jobs.drop(p, at, new ItemStack(ELSEWHERE.get(p.getRandom().nextInt(ELSEWHERE.size()))));
			Jobs.sound(p, at, "block.amethyst_block.chime", 1, 1.3F);
		}
		if (Skills.has(p, Tree.FARMER, Node.TRUNK3)) {
			BlockState young = state.getBlock().defaultBlockState();
			if (level.getBlockState(pos).isAir() && young.canSurvive(level, pos)) {
				level.setBlock(pos, young, Block.UPDATE_ALL);
			}
		}
		if (first && !p.isShiftKeyDown() && Skills.has(p, Tree.FARMER, Node.TRUNK2)) {
			List<BlockPos> near = new ArrayList<>();
			for (BlockPos b : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
				if (!b.equals(pos) && ripe(level.getBlockState(b))) {
					near.add(b.immutable());
				}
			}
			Jobs.digAll(p, near);
		}
	}

	/** Une fois par seconde, houe en main : la terre reste humide, et les plantes poussent un peu plus vite. */
	static void second(ServerPlayer p) {
		boolean wet = Skills.has(p, Tree.FARMER, Node.TRUNK1);
		boolean grow = Skills.has(p, Tree.FARMER, Node.LEFT1);
		if (!wet && !grow) {
			return;
		}
		ServerLevel level = p.level();
		BlockPos at = p.blockPosition();
		for (BlockPos b : BlockPos.betweenClosed(at.offset(-FIELD, -1, -FIELD), at.offset(FIELD, 1, FIELD))) {
			BlockState s = level.getBlockState(b);
			if (wet && s.getBlock() instanceof FarmlandBlock && s.getValue(FarmlandBlock.MOISTURE) < FarmlandBlock.MAX_MOISTURE) {
				level.setBlock(b, s.setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS);
			} else if (grow && s.getBlock() instanceof CropBlock && !ripe(s) && Jobs.chance(p, GROW)) {
				s.randomTick(level, b.immutable(), level.getRandom());
			}
		}
	}

	/** Ce champ est-il gardé des sabots et des sauts par un fermier du coin ? */
	public static boolean guarded(Level level, BlockPos pos) {
		if (!(level instanceof ServerLevel s)) {
			return false;
		}
		for (ServerPlayer p : s.players()) {
			if (p.distanceToSqr(Vec3.atCenterOf(pos)) < SCARECROW * SCARECROW && Skills.has(p, Tree.FARMER, Node.LEFT2)) {
				return true;
			}
		}
		return false;
	}

	/** Un joueur finit un repas : {@code food} est ce qu'il vient de manger. */
	public static void ate(ServerPlayer p, ItemStack food) {
		FoodProperties meal = food.get(DataComponents.FOOD);
		if (meal == null || !Skills.active(p)) {
			return;
		}
		if (Skills.has(p, Tree.FARMER, Node.RIGHT1)) {
			Mana.refund(p, MEAL_MANA + meal.nutrition());
		}
		boolean shares = Skills.has(p, Tree.FARMER, Node.RIGHT2);
		List<ServerPlayer> table = new ArrayList<>(List.of(p));
		if (shares) {
			for (ServerPlayer o : p.level().players()) {
				if (o != p && o.isAlive() && !o.isSpectator() && o.distanceTo(p) < TABLE) {
					table.add(o);
					o.getFoodData().eat(Math.max(1, meal.nutrition() / 2), meal.saturation() / 2);
				}
			}
		}
		if (Skills.has(p, Tree.FARMER, Node.RIGHT3)) {
			table.forEach(o -> o.addEffect(shield(food)));
		}
	}

	/** Un repas chaud garde du feu, un poisson garde de l'eau, le reste garde des coups. */
	private static MobEffectInstance shield(ItemStack food) {
		var effect = food.is(ItemTags.FISHES) ? MobEffects.WATER_BREATHING
			: food.is(ItemTags.MEAT) || food.is(Items.BAKED_POTATO) || food.is(Items.MUSHROOM_STEW) || food.is(Items.RABBIT_STEW) || food.is(Items.BEETROOT_SOUP) ? MobEffects.FIRE_RESISTANCE
			: MobEffects.RESISTANCE;
		return new MobEffectInstance(effect, SHIELD_TICKS, 0, false, false, true);
	}

	/** Le festin (houe en main, un repas dans l'autre) ; accroupi, la moisson pleine. */
	static boolean power(ServerPlayer p) {
		if (p.isShiftKeyDown() && Skills.has(p, Tree.FARMER, Node.SUMMIT)) {
			harvest(p);
			return true;
		}
		ItemStack food = p.getOffhandItem();
		if (!food.has(DataComponents.FOOD) || !Skills.has(p, Tree.FARMER, Node.RIGHT4)) {
			return false;
		}
		if (!Jobs.today(p, "farmer_feast")) {
			return true;
		}
		food.consume(1, p);
		for (ServerPlayer o : p.level().players()) {
			if (o.isAlive() && !o.isSpectator() && o.distanceTo(p) < FEAST) {
				o.getFoodData().eat(20, 1);
				o.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, FEAST_TICKS, 1, false, false, true));
				o.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0, false, false, true));
				Jobs.say(o, Component.translatable("message.arcanum.job.feast", p.getDisplayName()).withStyle(ChatFormatting.GOLD));
			}
		}
		Jobs.sound(p, p.position(), "entity.player.burp", 1, 0.8F);
		return true;
	}

	private static void harvest(ServerPlayer p) {
		ServerLevel level = p.level();
		BlockPos at = p.blockPosition();
		List<BlockPos> crops = new ArrayList<>();
		for (BlockPos b : BlockPos.betweenClosed(at.offset(-FULL_FIELD, -2, -FULL_FIELD), at.offset(FULL_FIELD, 2, FULL_FIELD))) {
			if (crops.size() < FULL_MAX && level.getBlockState(b).getBlock() instanceof CropBlock && level.mayInteract(p, b)) {
				crops.add(b.immutable());
			}
		}
		if (crops.isEmpty()) {
			Jobs.say(p, Component.translatable("message.arcanum.job.field.none").withStyle(ChatFormatting.GRAY));
			return;
		}
		if (!Jobs.today(p, "farmer")) {
			return;
		}
		for (BlockPos b : crops) {
			CropBlock c = (CropBlock) level.getBlockState(b).getBlock();
			level.setBlock(b, c.getStateForAge(c.getMaxAge()), Block.UPDATE_CLIENTS);
		}
		Jobs.later(8, () -> {
			if (p.isAlive() && p.level() == level && Tree.ofTool(p.getMainHandItem()) == Tree.FARMER) {
				Jobs.digAll(p, crops);
				Jobs.sound(p, p.position(), "block.crop.break", 1.5F, 0.7F);
			}
		});
	}
}
