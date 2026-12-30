package com.tsukanix.arcanum.lantern;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Les lanternes portées, en main ou à la ceinture. Une seule compte à la fois : la première infusée, sinon la première ordinaire, dans
 * l'ordre main, autre main, ceinture. Le serveur donne le bienfait ; chaque client dessine la lumière, donc aucun bloc du monde ne change.
 */
public final class Lanterns {
	private static final TagKey<Item> TAG = TagKey.create(Registries.ITEM, Identifier.withDefaultNamespace("lanterns"));
	private static final SoundEvent HOOK = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.lantern.place"));

	/** Portée de la lumière, en blocs. */
	private static final float RANGE = 13;
	private static final float SOUL_RANGE = 10;
	private static final float[] SPELL_RANGE = {13, 13, 15, 17, 19};

	private static final int WARM = 0xFFC27A;
	private static final int SOUL = 0x5FDDE8;
	private static final int COPPER = 0xA6F0A0;

	/** On regarde ce que porte chaque joueur une fois par seconde, pas à chaque tick. */
	private static final int CHECK_EVERY = 20;

	private static final AttachmentType<ItemStack> BELT = AttachmentRegistry.create(Arcanum.id("lantern_belt"),
		b -> b.persistent(ItemStack.CODEC).copyOnDeath().syncWith(ItemStack.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** Le bienfait en cours de chaque porteur, et l'instant où chacun peut revenir : reprendre et raccrocher la lanterne ne le recharge pas. */
	private static final Map<UUID, Bearer> BEARERS = new HashMap<>();

	private static final class Bearer {
		private @Nullable Glow glow;
		private final Map<Glow, Long> next = new EnumMap<>(Glow.class);
	}

	/**
	 * La lumière d'une lanterne.
	 *
	 * @param color 0xRRVVBB
	 * @param range portée, en blocs
	 */
	public record Light(int color, float range) {
	}

	private Lanterns() {
	}

	/** Déclare la ceinture, son paquet et le passage régulier sur les joueurs. */
	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(BeltPayload.TYPE, BeltPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BeltPayload.TYPE, (payload, context) -> swap(context.player()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if ((p.tickCount + p.getId()) % CHECK_EVERY == 0) {
					check(p);
				}
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
			if (dead instanceof ServerPlayer p && !ArenaMaps.is(p.level()) && !p.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
				ItemStack lost = belt(p);
				hang(p, ItemStack.EMPTY);
				if (!lost.isEmpty()) {
					p.spawnAtLocation(p.level(), lost);
				}
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> BEARERS.remove(handler.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BEARERS.clear());
	}

	/** Est-ce une lanterne ? Celles du jeu et celles qu'un autre mod ajoute à la même étiquette. */
	public static boolean is(ItemStack stack) {
		return stack.is(TAG);
	}

	/** Une lanterne qui garde un sort se porte, elle ne se pose pas : posée, elle perdrait son sort. */
	public static boolean carriedOnly(ItemStack stack) {
		return is(stack) && Infusion.spellOf(stack) != null;
	}

	/** La lanterne à la ceinture, ou une pile vide. Marche des deux côtés. */
	public static ItemStack belt(Player p) {
		return p.getAttachedOrElse(BELT, ItemStack.EMPTY);
	}

	private static void hang(Player p, ItemStack lantern) {
		if (lantern.isEmpty()) {
			p.removeAttached(BELT);
		} else {
			p.setAttached(BELT, lantern);
		}
	}

	/** La ceinture, vue par sa place dans l'inventaire. */
	public static Container container(Player p) {
		return new Container() {
			@Override
			public int getContainerSize() {
				return 1;
			}

			@Override
			public boolean isEmpty() {
				return belt(p).isEmpty();
			}

			@Override
			public ItemStack getItem(int slot) {
				return belt(p);
			}

			@Override
			public ItemStack removeItem(int slot, int count) {
				return count > 0 ? removeItemNoUpdate(slot) : ItemStack.EMPTY;
			}

			@Override
			public ItemStack removeItemNoUpdate(int slot) {
				ItemStack old = belt(p).copy();
				hang(p, ItemStack.EMPTY);
				return old;
			}

			@Override
			public void setItem(int slot, ItemStack stack) {
				hang(p, stack);
			}

			@Override
			public void setChanged() {
				if (belt(p).isEmpty()) {
					hang(p, ItemStack.EMPTY); // prise d'un coup par le jeu : les autres joueurs doivent la voir partir
				}
			}

			@Override
			public boolean stillValid(Player who) {
				return who == p;
			}

			@Override
			public void clearContent() {
				hang(p, ItemStack.EMPTY);
			}
		};
	}

	/** La lanterne qui éclaire ce joueur, ou une pile vide. */
	public static ItemStack lit(Player p) {
		ItemStack plain = ItemStack.EMPTY;
		for (int i = 0; i < 3; i++) {
			ItemStack stack = i == 0 ? p.getMainHandItem() : i == 1 ? p.getOffhandItem() : belt(p);
			if (carriedOnly(stack)) {
				return stack;
			} else if (plain.isEmpty() && is(stack)) {
				plain = stack;
			}
		}
		return plain;
	}

	/** La lumière que porte ce joueur, ou null. */
	public static @Nullable Light light(Player p) {
		ItemStack stack = p.isSpectator() ? ItemStack.EMPTY : lit(p);
		if (stack.isEmpty()) {
			return null;
		}
		Spell spell = Infusion.spellOf(stack);
		if (spell != null) {
			return new Light(Glow.of(spell).color, SPELL_RANGE[SpellTiers.of(spell)]);
		}
		return stack.is(Items.SOUL_LANTERN) ? new Light(SOUL, SOUL_RANGE) : new Light(stack.is(Items.LANTERN) ? WARM : COPPER, RANGE);
	}

	/** Accroche la lanterne tenue ; sans lanterne en main, reprend celle de la ceinture. */
	public static void swap(ServerPlayer p) {
		if (p.isSpectator() || !p.isAlive()) {
			return;
		}
		if (ArenaMaps.is(p.level())) { // l'équipement d'une partie est rendu à la fin : rien ne doit y entrer ni en sortir
			p.sendOverlayMessage(Component.translatable("message.arcanum.lantern.arena").withStyle(ChatFormatting.GRAY));
			return;
		}
		ItemStack old = belt(p).copy();
		InteractionHand hand = is(p.getMainHandItem()) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
		ItemStack held = p.getItemInHand(hand);
		if (!is(held)) {
			if (old.isEmpty()) {
				p.sendOverlayMessage(Component.translatable("message.arcanum.lantern.none").withStyle(ChatFormatting.GRAY));
				return;
			}
			hang(p, ItemStack.EMPTY);
		} else {
			hang(p, held.split(1));
		}
		if (!old.isEmpty()) {
			if (p.getItemInHand(hand).isEmpty() && is(old) && hand == InteractionHand.MAIN_HAND) {
				p.setItemInHand(hand, old);
			} else {
				p.getInventory().placeItemBackInInventory(old, Prediction.SERVER_ONLY);
			}
		}
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), HOOK, SoundSource.PLAYERS, 0.8F, 1.1F);
		check(p);
	}

	/** Donne le bienfait de la lanterne portée, et retire celui d'une lanterne rangée. */
	static void check(ServerPlayer p) {
		Glow glow = glow(p);
		Bearer b = BEARERS.get(p.getUUID());
		if (b == null) {
			if (glow == null) {
				return;
			}
			BEARERS.put(p.getUUID(), b = new Bearer());
		}
		if (b.glow != null && b.glow != glow) {
			take(p, b.glow);
		}
		b.glow = glow;
		if (glow != null) {
			long now = p.level().getServer().getTickCount();
			if (now >= b.next.getOrDefault(glow, Long.MIN_VALUE) || glow.steady() && !p.hasEffect(glow.effect)) {
				b.next.put(glow, now + glow.every);
				p.addEffect(new MobEffectInstance(glow.effect, glow.ticks, 0, true, false, true));
			}
		}
	}

	/** Le bienfait auquel ce joueur a droit : aucun en PVP, où tout le monde est égal, ni avec un souvenir rappelé ailleurs. */
	private static @Nullable Glow glow(ServerPlayer p) {
		ItemStack stack = p.isSpectator() || !p.isAlive() ? ItemStack.EMPTY : lit(p);
		if (stack.isEmpty() || !carriedOnly(stack)) {
			return null;
		}
		boolean onBelt = stack == belt(p);
		ItemStack seen = onBelt ? stack.copy() : stack; // la pile de la ceinture ne se change que par hang, qui prévient les clients
		if (!Infusion.ready(p, seen)) {
			if (onBelt && Infusion.of(seen) == null) {
				hang(p, seen); // éteinte, elle redevient une lanterne ordinaire
			}
			return null;
		}
		Spell spell = Infusion.spellOf(seen);
		return spell == null ? null : Glow.of(spell);
	}

	/** Retire le bienfait, sauf si une potion ou un autre pouvoir en donne un meilleur. */
	private static void take(ServerPlayer p, Glow glow) {
		MobEffectInstance now = p.getEffect(glow.effect);
		if (now != null && now.isAmbient() && now.getAmplifier() == 0 && !now.isInfiniteDuration() && now.getDuration() <= glow.ticks) {
			p.removeEffect(glow.effect);
		}
	}
}
