package com.tsukanix.arcanum.progress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellTiers;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Les récompenses des raids : une relique par boss, active quand on la porte dans l'inventaire, et les éclats de serment.
 * Aucune n'a d'effet en JcJ.
 */
public final class Relics {
	/** Relique de chaque raid. */
	private static final Map<String, Item> BY_RAID = new LinkedHashMap<>();
	public static Item OATH_SHARD;
	public static Item RIBBON;
	public static Item KEYSTONE;
	public static Item TONGS;
	public static Item SEED;
	public static Item MOUTH;
	public static Item FEATHER;
	public static Item KEY;
	public static Item LID;
	public static Item LINK;
	public static Item PAGE;
	public static Item HELM;

	/** Le ruban de Garance : la première parade réussie toutes les 20 s rend 15 de mana. */
	private static final int RIBBON_TICKS = 400;
	private static final float RIBBON_MANA = 15;
	private static final float MOUTH_MANA = 10;
	private static final float KEY_MANA = 3;
	private static final int PAGE_TICKS = 20 * 30;
	private static final int LINK_TICKS = 20 * 60;
	private static final int LID_TICKS = 100;
	private static final int FEATHER_TICKS = 20 * 60 * 5;

	private Relics() {
	}

	private static final class RelicItem extends Item {
		private final String id;

		RelicItem(String id, Properties properties) {
			super(properties);
			this.id = id;
		}

		/** Dans une fabrication, il prouve seulement que l'on y est allé : on le garde. */
		@Override
		public ItemStackTemplate getCraftingRemainder(ItemStack stack) {
			return ItemStackTemplate.fromNonEmptyStack(stack, 1);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
			out.accept(Component.translatable("item.arcanum." + id + ".desc").withStyle(ChatFormatting.GRAY));
			if (this != OATH_SHARD) {
				out.accept(Component.translatable("item.arcanum.relic").withStyle(ChatFormatting.DARK_PURPLE));
			} else {
				for (String line : new String[] {"use", "reserve", "haste"}) {
					out.accept(Component.translatable("item.arcanum.oath_shard." + line).withStyle(ChatFormatting.DARK_AQUA));
				}
			}
		}
	}

	private static Item item(String id, boolean relic) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(id));
		Item.Properties p = new Item.Properties().setId(key).fireResistant().rarity(relic ? Rarity.EPIC : Rarity.UNCOMMON);
		return Registry.register(BuiltInRegistries.ITEM, key, new RelicItem(id, relic ? p.stacksTo(1) : p));
	}

	private static Item relic(String raid, String id) {
		Item item = item(id, true);
		BY_RAID.put(raid, item);
		return item;
	}

	/** Enregistre l'éclat de serment, la boussole, les livres et les onze reliques. */
	public static void registerItems() {
		OATH_SHARD = item("oath_shard", false);
		GuardianCompass.register();
		Tomes.register();
		RIBBON = relic("colosseum", "garance_ribbon");
		KEYSTONE = relic("citadel", "vault_nail");
		TONGS = relic("forge", "ildric_tongs");
		SEED = relic("world_trees", "patient_seed");
		MOUTH = relic("cathedral", "silver_mouth");
		FEATHER = relic("sky_isles", "anchor_feather");
		KEY = relic("necropolis", "pit_key");
		LID = relic("sand_temple", "golden_lid");
		LINK = relic("bridge", "broken_link");
		PAGE = relic("library", "torn_page");
		HELM = relic("battlefield", "cracked_helm");
	}

	public static @Nullable Item of(String raid) {
		return BY_RAID.get(raid);
	}

	/** Tous les objets de la progression, pour l'onglet créatif. */
	public static List<Item> items() {
		List<Item> out = new ArrayList<>(BY_RAID.values());
		out.addFirst(OATH_SHARD);
		out.addFirst(GuardianCompass.ITEM);
		out.addAll(0, Tomes.items());
		return out;
	}

	/** Porte-t-il cette relique, là où elle compte (partout sauf en JcJ) ? */
	public static boolean has(ServerPlayer p, Item relic) {
		return (!ArenaMaps.is(p.level()) || Raids.of(p) != null) && p.getInventory().hasAnyMatching(s -> s.is(relic));
	}

	/** Clou de voûte : les murs invoqués tiennent mieux. */
	public static float wall(ServerPlayer p) {
		return has(p, KEYSTONE) ? 1.25F : 1;
	}

	/** Pince d'Ildric : le premier coup d'un sort sur une cible gelée ou mouillée. */
	public static float quenched(ServerPlayer p, boolean first, boolean cold) {
		return first && cold && has(p, TONGS) ? 1.15F : 1;
	}

	/** Porte-t-il cette relique, hors JcJ, et est-elle prête ? L'utilise si oui. */
	private static boolean use(ServerPlayer p, Item relic, int cooldown) {
		if (!has(p, relic)) {
			return false;
		}
		ItemStack stack = new ItemStack(relic);
		if (p.getCooldowns().isOnCooldown(stack)) {
			return false;
		}
		p.getCooldowns().addCooldown(stack, cooldown);
		return true;
	}

	/** Bouche d'argent : couper une attaque rend un peu de mana. */
	public static void interrupted(ServerPlayer p) {
		if (has(p, MOUTH)) {
			Mana.refund(p, MOUTH_MANA);
		}
	}

	/** Bouche d'argent : on respire sous l'eau. */
	public static void breathe(ServerPlayer p) {
		if (p.isUnderWater() && has(p, MOUTH)) {
			p.setAirSupply(p.getMaxAirSupply());
		}
	}

	/** Plume d'ancre : la première chute dans le vide de chaque raid ne blesse pas. */
	public static boolean anchored(ServerPlayer p, Raid raid) {
		return has(p, FEATHER) && raid.firstFall(p);
	}

	/** Plume d'ancre : hors d'un raid, une chute mortelle est annulée, toutes les 5 minutes. */
	public static boolean caught(ServerPlayer p) {
		return use(p, FEATHER, FEATHER_TICKS);
	}

	/** Clé de fosse : celui qu'il achève ne se relève pas, et rend un peu de mana. */
	public static boolean sealed(ServerPlayer p) {
		if (!has(p, KEY)) {
			return false;
		}
		Mana.refund(p, KEY_MANA);
		return true;
	}

	/** Paupière d'or : prévient quand une créature invisible ou lointaine vise le joueur, et montre d'où. */
	public static void watched(ServerPlayer p) {
		if (!has(p, LID) || p.getCooldowns().isOnCooldown(new ItemStack(LID))) {
			return;
		}
		for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48), m -> aims(m, p))) {
			if (use(p, LID, LID_TICKS)) {
				double turn = Math.toDegrees(Math.atan2(-(m.getX() - p.getX()), m.getZ() - p.getZ())) - p.getYRot();
				String arrow = "\u2191\u2197\u2192\u2198\u2193\u2199\u2190\u2196".substring(Math.floorMod(Math.round((float) turn / 45), 8)).substring(0, 1);
				p.sendOverlayMessage(Component.translatable("item.arcanum.golden_lid.warn", arrow).withStyle(ChatFormatting.GOLD));
				p.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_BELL, SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 1, 0.7F, 0));
			}
			return;
		}
	}

	private static boolean aims(Mob m, ServerPlayer p) {
		double d = m.distanceTo(p);
		if (m instanceof RaidCreature c) {
			return c.gesture() == RaidPose.AIM && d > 14;
		}
		return m.getTarget() == p && (m.isInvisible() || d > 20);
	}

	/** Maillon rompu : une fois par minute, une entrave dure moitié moins. */
	public static int loosen(ServerPlayer p, int ticks) {
		return ticks > 10 && use(p, LINK, LINK_TICKS) ? ticks / 2 : ticks;
	}

	/** Maillon rompu, pour les entraves qui sont des effets : gros ralentissement, lévitation. */
	public static void unchain(ServerPlayer p) {
		if (!has(p, LINK)) {
			return;
		}
		for (var kind : List.of(MobEffects.SLOWNESS, MobEffects.LEVITATION)) {
			var e = p.getEffect(kind);
			if (e == null || e.isInfiniteDuration() || e.getDuration() < 20 || kind == MobEffects.SLOWNESS && e.getAmplifier() < 2) {
				continue;
			}
			int left = loosen(p, e.getDuration());
			if (left < e.getDuration()) {
				p.removeEffect(kind);
				p.addEffect(new MobEffectInstance(kind, left, e.getAmplifier(), e.isAmbient(), e.isVisible(), e.showIcon()));
			}
			return;
		}
	}

	private static final Map<UUID, Integer> RESTING = new HashMap<>();

	/** Casque fendu : accroupi, mains vides, trois secondes. Une fois par raid, tout le groupe retrouve sa mana. */
	public static void layDown(ServerPlayer p) {
		if (!p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) {
			RESTING.remove(p.getUUID());
			return;
		}
		var raid = Raids.of(p);
		if (raid == null || !has(p, HELM) || raid.rested.contains(p.getUUID()) || RESTING.merge(p.getUUID(), 1, Integer::sum) < 60) {
			return;
		}
		RESTING.remove(p.getUUID());
		raid.rested.add(p.getUUID());
		raid.players().forEach(q -> Mana.set(q, 100_000)); // plafonné au maximum de chacun
		raid.tell(Component.translatable("item.arcanum.cracked_helm.used", p.getDisplayName()).withStyle(ChatFormatting.AQUA));
	}

	private record Noted(Spell spell, int at) {
	}

	private static final Map<UUID, Noted> NOTED = new HashMap<>();

	/** Page arrachée : ce sort de tier 1 repartira tout seul, sans mana. */
	public static void noted(ServerPlayer p, Spell spell) {
		if (SpellTiers.of(spell) == 1 && !NOTED.containsKey(p.getUUID()) && use(p, PAGE, PAGE_TICKS)) {
			NOTED.put(p.getUUID(), new Noted(spell, p.tickCount + 15));
		}
	}

	/** À chaque tick : relance le sort noté dès que le joueur a les mains libres. */
	public static void reread(ServerPlayer p) {
		Noted n = NOTED.get(p.getUUID());
		if (n == null || p.tickCount >= n.at && p.tickCount < n.at + 100 && (SpellCaster.isActive(p) || !p.isAlive()) || p.tickCount < n.at && p.tickCount > n.at - 16) {
			return;
		}
		if (p.tickCount <= n.at + 100 && p.tickCount >= n.at && has(p, PAGE)) {
			float mana = Mana.get(p).current();
			Mana.set(p, 100_000); // plafonné au maximum du joueur
			SpellCaster.castInstant(p, n.spell);
			Mana.set(p, mana);
		}
		NOTED.remove(p.getUUID()); // après le lancer : il ne se note pas lui-même
	}

	/** Une parade réussie. */
	public static void parried(ServerPlayer p) {
		if (use(p, RIBBON, RIBBON_TICKS)) {
			Mana.refund(p, RIBBON_MANA);
		}
	}
}
