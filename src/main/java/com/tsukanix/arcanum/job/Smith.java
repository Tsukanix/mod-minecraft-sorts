package com.tsukanix.arcanum.job;

import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.skill.Node;
import com.tsukanix.arcanum.skill.Skills;
import com.tsukanix.arcanum.skill.Tree;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;

/** Le forgeron : la table et le fourneau. Ses gestes comptent aux établis, pas avec un outil en main. */
public final class Smith {
	private static final float GEAR_XP = 14;
	private static final float SMELT_XP = 0.8F;
	private static final float INFUSE_XP = 12;
	private static final double COAL_BACK = 1 / 24.0;
	private static final double MATTER_BACK = 0.25;
	private static final double MORE_INGOT = 0.15;
	private static final double PLANK_BACK = 0.5;
	private static final float TEMPER = 1.2F;
	private static final float MASTER = 1.5F;
	private static final float CHEAPER = 0.75F;
	private static final double ORE_SPARED = 0.25;
	private static final int WORKSHOP = 4;
	private static final String MAKER = "arcanum_smith";
	private static final String BEST = "arcanum_masterpiece";

	private Smith() {
	}

	/** Un joueur prend ce qu'il vient de fabriquer ou de fondre. L'objet peut encore changer. */
	public static void crafted(ServerPlayer p, ItemStack stack, int count) {
		if (stack.isEmpty() || !Skills.active(p) || Mana.creative(p)) {
			return;
		}
		if (p.containerMenu instanceof AbstractFurnaceMenu) {
			smelted(p, stack, count);
			return;
		}
		if (stack.is(ItemTags.PLANKS) && Skills.has(p, Tree.LUMBERJACK, Node.LEFT4) && Jobs.chance(p, PLANK_BACK)) {
			Jobs.give(p, new ItemStack(stack.getItem())); // bois sec : moins de perte à la scie
		}
		if (!stack.isDamageableItem()) {
			return;
		}
		Skills.award(p, Tree.SMITH, GEAR_XP);
		if (Skills.has(p, Tree.SMITH, Node.TRUNK2) && Jobs.chance(p, MATTER_BACK)) {
			var matter = stack.get(DataComponents.REPAIRABLE);
			if (matter != null) {
				matter.items().stream().findFirst().ifPresent(i -> Jobs.give(p, new ItemStack(i)));
			}
		}
		if (Skills.has(p, Tree.SMITH, Node.LEFT2)) {
			stack.set(DataComponents.MAX_DAMAGE, Math.round(stack.getMaxDamage() * TEMPER));
		}
		if (Skills.has(p, Tree.SMITH, Node.LEFT3)) {
			CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(MAKER, p.getUUID().toString()));
			sign(stack, Component.translatable("item.arcanum.signed", p.getName()).withStyle(ChatFormatting.DARK_AQUA));
		}
	}

	private static void smelted(ServerPlayer p, ItemStack stack, int count) {
		Skills.award(p, Tree.SMITH, SMELT_XP * count);
		int coal = 0;
		int more = 0;
		boolean saves = Skills.has(p, Tree.SMITH, Node.TRUNK1);
		boolean doubles = Skills.has(p, Tree.SMITH, Node.LEFT1) && metal(stack);
		for (int i = 0; i < count; i++) {
			coal += saves && Jobs.chance(p, COAL_BACK) ? 1 : 0;
			more += doubles && Jobs.chance(p, MORE_INGOT) ? 1 : 0;
		}
		if (coal > 0) {
			Jobs.give(p, new ItemStack(Items.COAL, coal));
		}
		if (more > 0) {
			Jobs.give(p, new ItemStack(stack.getItem(), more));
		}
	}

	private static boolean metal(ItemStack s) {
		return s.is(Items.IRON_INGOT) || s.is(Items.GOLD_INGOT) || s.is(Items.COPPER_INGOT);
	}

	private static void sign(ItemStack stack, Component line) {
		stack.set(DataComponents.LORE, stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).withLineAdded(line.copy().withStyle(s -> s.withItalic(false))));
	}

	/** Ce que coûte vraiment une réparation à l'enclume. */
	public static int repair(Player p, int levels) {
		return levels > 1 && p instanceof ServerPlayer s && Skills.has(s, Tree.SMITH, Node.TRUNK3) ? Math.max(1, Math.round(levels * CHEAPER)) : levels;
	}

	/** Niveaux que ce joueur paie pour infuser. Se calcule pareil des deux côtés. */
	public static int infusion(Player p, int levels) {
		return Skills.of(p).taken(Tree.SMITH).contains(Node.RIGHT1) ? Math.max(1, Math.round(levels * CHEAPER)) : levels;
	}

	/** Une infusion est faite. Rend vrai si le minerai reste. */
	public static boolean infused(ServerPlayer p, int tier) {
		Skills.award(p, Tree.SMITH, INFUSE_XP * tier);
		return Skills.has(p, Tree.SMITH, Node.RIGHT2) && Jobs.chance(p, ORE_SPARED);
	}

	/** Accroupi près d'une enclume ou d'une table de forge, un objet signé de sa main : le chef-d'œuvre. Vrai si le geste était pour lui. */
	static boolean masterpiece(ServerPlayer p) {
		ItemStack stack = p.getMainHandItem();
		CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		if (!p.isShiftKeyDown() || !stack.isDamageableItem() || tag.getBooleanOr(BEST, false) || !tag.getStringOr(MAKER, "").equals(p.getUUID().toString())
				|| !Skills.has(p, Tree.SMITH, Node.SUMMIT) || !workshop(p)) {
			return false;
		}
		if (!Jobs.today(p, "smith")) {
			return true;
		}
		CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putBoolean(BEST, true));
		stack.set(DataComponents.MAX_DAMAGE, Math.round(stack.getMaxDamage() * MASTER));
		stack.setDamageValue(0);
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		sign(stack, Component.translatable("item.arcanum.masterpiece").withStyle(ChatFormatting.GOLD));
		Jobs.sound(p, p.position(), "block.anvil.use", 1, 0.7F);
		Jobs.sound(p, p.position(), "block.amethyst_block.resonate", 1.3F, 0.8F);
		return true;
	}

	private static boolean workshop(ServerPlayer p) {
		BlockPos at = p.blockPosition();
		for (BlockPos b : BlockPos.betweenClosed(at.offset(-WORKSHOP, -2, -WORKSHOP), at.offset(WORKSHOP, 2, WORKSHOP))) {
			var s = p.level().getBlockState(b);
			if (s.is(BlockTags.ANVIL) || s.is(Blocks.SMITHING_TABLE)) {
				return true;
			}
		}
		return false;
	}
}
