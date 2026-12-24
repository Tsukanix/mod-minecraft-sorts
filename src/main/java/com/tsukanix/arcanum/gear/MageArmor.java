package com.tsukanix.arcanum.gear;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raids;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.phys.Vec3;

/**
 * Les armures de mage avant celle d'archimage ({@link ArchmageArmor}) : une par moment de l'aventure. Chacune a un effet quand
 * ses quatre pièces sont portées. Aucun effet en JcJ, où tout le monde a la même tenue.
 */
public enum MageArmor {
	/** Premier jour : la mana revient 25 % plus vite. */
	APPRENTICE("apprentice", 9, new int[] {1, 3, 2, 1}, 0, 25, SoundEvents.ARMOR_EQUIP_LEATHER, ItemTags.WOOL),
	/** Sanctuaires : toutes les 10 s, une rune arrête la moitié d'un coup. */
	RUNEGUARD("runeguard", 20, new int[] {2, 6, 5, 2}, 0.5F, 18, SoundEvents.ARMOR_EQUIP_IRON, ItemTags.REPAIRS_IRON_ARMOR),
	/** Raids : 15 % de dégâts en moins contre les gardiens et leurs créatures. */
	OATH("oath", 34, new int[] {3, 8, 6, 3}, 2, 16, SoundEvents.ARMOR_EQUIP_DIAMOND, ItemTags.REPAIRS_DIAMOND_ARMOR);

	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final ArmorType[] TYPES = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
	private static final String[] PIECES = {"hood", "robe", "leggings", "boots"};
	private static final float MANA = 1.25F;
	private static final int RUNE_TICKS = 200;
	private static final float RAID = 0.85F;

	private static final Map<UUID, Long> RUNES = new HashMap<>();

	private final String id;
	private final int durability;
	private final int[] defense;
	private final float toughness;
	private final int enchant;
	private final Holder<SoundEvent> sound;
	private final TagKey<Item> repair;
	private final List<Item> items = new ArrayList<>();

	MageArmor(String id, int durability, int[] defense, float toughness, int enchant, Holder<SoundEvent> sound, TagKey<Item> repair) {
		this.id = id;
		this.durability = durability;
		this.defense = defense;
		this.toughness = toughness;
		this.enchant = enchant;
		this.sound = sound;
		this.repair = repair;
	}

	private static final class Piece extends Item {
		private final String set;

		Piece(String set, Properties properties) {
			super(properties);
			this.set = set;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
			out.accept(Component.translatable("item.arcanum.set").withStyle(ChatFormatting.DARK_PURPLE));
			out.accept(Component.translatable("item.arcanum." + set + ".desc").withStyle(ChatFormatting.GRAY));
		}
	}

	/** Enregistre les pièces de chaque panoplie. Appelé par {@code ModItems.init()}. */
	public static void registerItems() {
		for (MageArmor set : values()) {
			Map<ArmorType, Integer> defense = new EnumMap<>(ArmorType.class);
			for (int i = 0; i < TYPES.length; i++) {
				defense.put(TYPES[i], set.defense[i]);
			}
			defense.put(ArmorType.BODY, set.defense[1]);
			ArmorMaterial material = new ArmorMaterial(set.durability, defense, set.enchant, set.sound, set.toughness, 0, set.repair,
				ResourceKey.create(EquipmentAssets.ROOT_ID, Arcanum.id(set.id)));
			for (int i = 0; i < TYPES.length; i++) {
				ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(set.id + "_" + PIECES[i]));
				set.items.add(Registry.register(BuiltInRegistries.ITEM, key, new Piece(set.id, new Item.Properties().setId(key).humanoidArmor(material, TYPES[i]))));
			}
		}
	}

	/** Oublie les runes de protection des joueurs qui partent. */
	public static void init() {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> RUNES.remove(handler.player.getUUID()));
	}

	/** Les pièces de cette panoplie. */
	public List<Item> items() {
		return items;
	}

	/** Les quatre pièces portées, là où elles comptent (partout sauf en JcJ). */
	public boolean worn(ServerPlayer p) {
		for (int i = 0; i < SLOTS.length; i++) {
			if (!p.getItemBySlot(SLOTS[i]).is(items.get(i))) {
				return false;
			}
		}
		return !ArenaMaps.is(p.level()) || Raids.of(p) != null;
	}

	/** Vitesse à laquelle la mana revient. */
	public static float regen(ServerPlayer p) {
		return APPRENTICE.worn(p) ? MANA : 1;
	}

	/** Part des dégâts d'une créature de raid qui passe. */
	public static float raid(ServerPlayer p) {
		return OATH.worn(p) ? RAID : 1;
	}

	/** La rune de garde : la moitié d'un coup, toutes les 10 s. Les petits coups ne la réveillent pas. */
	public static float rune(LivingEntity e, DamageSource source, float damage) {
		if (damage < 3 || source.getEntity() == null || !(e instanceof ServerPlayer p) || !RUNEGUARD.worn(p)) {
			return damage;
		}
		long now = p.level().getServer().getTickCount();
		if (now < RUNES.getOrDefault(p.getUUID(), 0L)) {
			return damage;
		}
		RUNES.put(p.getUUID(), now + RUNE_TICKS);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4F, 0.8F);
		ParticleShapes.circle(p.level(), ArcanumParticles.of(ArcanumParticles.GLOW, 0x6FE0D8, 1.4F), p.position().add(0, 0.4, 0), new Vec3(0, 1, 0), 0.9, 18, 0);
		return damage / 2;
	}
}
