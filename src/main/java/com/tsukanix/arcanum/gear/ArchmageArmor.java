package com.tsukanix.arcanum.gear;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.spell.impl.BladeDomeSpell;
import com.tsukanix.arcanum.spell.impl.SlowHourSpell;
import com.tsukanix.arcanum.spell.impl.CycloneSpell;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.phys.Vec3;

/**
 * Vague 13 (demande de Tsukanix) : armure d'archimage, 4 pièces.
 *
 * <p>Avec les 4 pièces portées :
 * <ul>
 * <li><b>double saut</b> : deux appuis rapides sur Sauter → bond très haut ({@link #JUMP_SPEED}) ;</li>
 * <li><b>esquive</b> : deux appuis rapides sur une touche de déplacement → bond de {@link #DODGE_DISTANCE} blocs
 * dans cette direction ;</li>
 * <li>les deux se combinent (sauter puis esquiver en l'air) : chacun a son propre temps de recharge de
 * {@link #COOLDOWN_TICKS} ticks (5 s) ;</li>
 * <li>ni l'un ni l'autre dans le Dôme des lames d'un ennemi ;</li>
 * <li>pas de dégâts de chute (sinon chaque bond serait mortel).</li>
 * </ul>
 * Le client repère les doubles appuis ({@code client/input/ArchmageInput}) et envoie {@link ArmorMovePayload} ; le
 * serveur vérifie l'armure et le temps de recharge, puis lance le joueur.
 */
public final class ArchmageArmor {
	public static final int COOLDOWN_TICKS = 100;
	public static final double JUMP_SPEED = 2.6;
	public static final double DODGE_DISTANCE = 50;

	public static final ResourceKey<EquipmentAsset> ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, Arcanum.id("archmage"));
	public static Item HOOD;
	public static Item ROBE;
	public static Item LEGGINGS;
	public static Item BOOTS;

	/** Fin du temps de recharge (tick du serveur) par joueur : [0] saut, [1] esquive. */
	private static final Map<UUID, long[]> READY_AT = new HashMap<>();

	private ArchmageArmor() {
	}

	/** Les quatre pièces, de la tête aux pieds. */
	public static List<Item> items() {
		return List.of(HOOD, ROBE, LEGGINGS, BOOTS);
	}

	/** Enregistre les 4 pièces (appelé par ModItems, avant l'onglet créatif). */
	public static void registerItems() {
		Map<ArmorType, Integer> defense = new EnumMap<>(ArmorType.class);
		defense.put(ArmorType.HELMET, 3);
		defense.put(ArmorType.CHESTPLATE, 8);
		defense.put(ArmorType.LEGGINGS, 6);
		defense.put(ArmorType.BOOTS, 3);
		defense.put(ArmorType.BODY, 8);
		ArmorMaterial material = new ArmorMaterial(37, defense, 20, SoundEvents.ARMOR_EQUIP_NETHERITE, 2.5F, 0.05F,
			ItemTags.REPAIRS_DIAMOND_ARMOR, ASSET);
		HOOD = register("archmage_hood", material, ArmorType.HELMET);
		ROBE = register("archmage_robe", material, ArmorType.CHESTPLATE);
		LEGGINGS = register("archmage_leggings", material, ArmorType.LEGGINGS);
		BOOTS = register("archmage_boots", material, ArmorType.BOOTS);
	}

	private static Item register(String name, ArmorMaterial material, ArmorType type) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).humanoidArmor(material, type)));
	}

	/** Branche le saut et l'esquive demandés par le client. */
	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ArmorMovePayload.TYPE, ArmorMovePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ArmorMovePayload.TYPE, (payload, context) -> move(context.player(), payload.move()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> READY_AT.remove(handler.player.getUUID()));
	}

	/** Les 4 pièces portées. */
	public static boolean wearsFullSet(LivingEntity e) {
		return e.getItemBySlot(EquipmentSlot.HEAD).is(HOOD) && e.getItemBySlot(EquipmentSlot.CHEST).is(ROBE)
			&& e.getItemBySlot(EquipmentSlot.LEGS).is(LEGGINGS) && e.getItemBySlot(EquipmentSlot.FEET).is(BOOTS);
	}

	/** 0 = saut ; 1 à 4 = esquive avant, arrière, gauche, droite. */
	public static void move(ServerPlayer player, int move) {
		if (move < 0 || move > 4 || !player.isAlive() || player.isSpectator() || !wearsFullSet(player)) {
			return;
		}
		if (BladeDomeSpell.pinned(player) || SlowHourSpell.drags(player)) {
			player.sendSystemMessage(Component.translatable("message.arcanum.archmage.pinned").withStyle(ChatFormatting.RED), true);
			return;
		}
		ServerLevel level = player.level();
		long now = level.getGameTime();
		long[] ready = READY_AT.computeIfAbsent(player.getUUID(), k -> new long[2]);
		int slot = move == 0 ? 0 : 1;
		if (now < ready[slot]) {
			long left = (ready[slot] - now + 19) / 20;
			player.sendSystemMessage(Component.translatable(move == 0 ? "message.arcanum.archmage.jump_cooldown" : "message.arcanum.archmage.dodge_cooldown",
				left).withStyle(ChatFormatting.GOLD), true);
			return;
		}
		ready[slot] = now + COOLDOWN_TICKS;
		player.getCooldowns().addCooldown(move == 0 ? new ItemStack(BOOTS) : new ItemStack(LEGGINGS), COOLDOWN_TICKS);

		Vec3 motion;
		if (move == 0) {
			Vec3 v = player.getDeltaMovement();
			motion = new Vec3(v.x, JUMP_SPEED, v.z);
		} else {
			double yaw = Math.toRadians(player.getYRot());
			Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
			Vec3 right = new Vec3(-forward.z, 0, forward.x);
			Vec3 dir = switch (move) {
				case 1 -> forward;
				case 2 -> forward.scale(-1);
				case 3 -> right.scale(-1);
				default -> right;
			};
			motion = CycloneSpell.ejectVelocity(dir, 0, Colosseum.dodge(player, DODGE_DISTANCE));
		}
		if (move != 0) {
			Defense.untouchable(player, 6); // esquive : un instant intouchable (docs/COMBAT.md)
		}
		player.setDeltaMovement(motion);
		player.resetFallDistance();
		player.needsSync = true;
		player.connection.send(new ClientboundSetEntityMotionPacket(player));

		Vec3 p = player.position();
		level.sendParticles(SoftParticles.CLOUD, p.x, p.y + 0.2, p.z, 18, 0.5, 0.1, 0.5, 0.15);
		level.sendParticles(SoftParticles.ENCHANT, p.x, p.y + 1, p.z, 24, 0.4, 0.6, 0.4, 0.4);
		SoundEvent sound = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(move == 0 ? "entity.breeze.jump" : "entity.breeze.wind_burst"));
		level.playSound(null, p.x, p.y, p.z, sound, SoundSource.PLAYERS, 1.0F, move == 0 ? 1.2F : 1.4F);
	}

	/** Remet les temps de recharge à zéro (tests). */
	public static void resetCooldowns(ServerPlayer player) {
		READY_AT.remove(player.getUUID());
	}
}
