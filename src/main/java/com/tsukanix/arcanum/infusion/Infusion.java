package com.tsukanix.arcanum.infusion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.bar.SecondBar;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.ore.WorldOre;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;

/**
 * Le sort que porte un objet ordinaire. L'objet garde son usage ; le sort part avec une touche à part.
 *
 * @param spell le sort
 * @param ore le minerai qui l'a scellé, ou vide pour l'améthyste
 * @param owner celui à qui revient le souvenir
 * @param serial numéro unique d'un sort de tier 3 ou 4 : seul l'objet dont le numéro est celui de {@link Memories} est vivant.
 *     Il change à chaque lancement, donc une copie de l'objet s'éteint toute seule.
 */
public record Infusion(Identifier spell, String ore, UUID owner, long serial) implements TooltipProvider {
	/** Au-dessus de ce tier, un seul objet à la fois par sort et par joueur. */
	private static final int SHARED_TIER = 2;

	private static final Codec<Infusion> CODEC = RecordCodecBuilder.create(i -> i.group(
		Identifier.CODEC.fieldOf("spell").forGetter(Infusion::spell),
		Codec.STRING.optionalFieldOf("ore", "").forGetter(Infusion::ore),
		UUIDUtil.CODEC.fieldOf("owner").forGetter(Infusion::owner),
		Codec.LONG.optionalFieldOf("serial", 0L).forGetter(Infusion::serial)).apply(i, Infusion::new));
	private static final StreamCodec<RegistryFriendlyByteBuf, Infusion> STREAM = StreamCodec.composite(
		Identifier.STREAM_CODEC, Infusion::spell, ByteBufCodecs.STRING_UTF8, Infusion::ore, UUIDUtil.STREAM_CODEC, Infusion::owner,
		ByteBufCodecs.VAR_LONG, Infusion::serial, Infusion::new);

	/** La marque, dans les composants de l'objet. */
	public static final DataComponentType<Infusion> TYPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Arcanum.id("infusion"),
		DataComponentType.<Infusion>builder().persistent(CODEC).networkSynchronized(STREAM).build());

	/** Le minerai du dernier lancement de chaque sort, par joueur : son cadeau vient quand le sort touche. */
	private static final Map<UUID, Map<Identifier, WorldOre>> GIFTS = new HashMap<>();

	/** Charge les composants, les deux blocs et l'écoute des objets perdus. */
	public static void init() {
		ItemComponentTooltipProviderRegistry.addFirst(TYPE);
		Memories.init();
		MemoryBasin.init();
		InfusionTable.init();
		WorldShelf.init();
		Losses.init();
		Combat.listen(hit -> {
			WorldOre ore = hit.attacker() == null || hit.spell() == null ? null : GIFTS.getOrDefault(hit.attacker().getUUID(), Map.of()).get(hit.spell().id());
			if (ore != null) {
				ore.gift(hit.attacker(), hit.target());
			}
		});
	}

	/** Oublie les minerais en mémoire vive (fin de la partie). */
	static void clear() {
		GIFTS.clear();
	}

	/** La marque de cet objet, ou null. */
	public static @Nullable Infusion of(ItemStack stack) {
		return stack.get(TYPE);
	}

	/** Le sort que porte cet objet ordinaire, ou null. */
	public static @Nullable Spell spellOf(ItemStack stack) {
		Infusion i = of(stack);
		return i == null ? null : SpellRegistry.get(i.spell);
	}

	/** Ce sort n'a-t-il qu'un seul objet à la fois ? */
	static boolean unique(Spell spell) {
		return SpellTiers.of(spell) > SHARED_TIER;
	}

	/** Peut-on mettre un sort dans cet objet ? Tout, sauf ce qui en lance déjà. */
	public static boolean accepts(ItemStack stack) {
		return !stack.isEmpty() && !(stack.getItem() instanceof StaffItem) && SpellRegistry.get(BuiltInRegistries.ITEM.getKey(stack.getItem())) == null;
	}

	/**
	 * Met un sort dans un objet. Un sort que l'objet portait déjà retourne au Bassin ; tout autre objet qui portait ce même souvenir de
	 * tier 3 ou 4 s'éteint.
	 *
	 * @param source d'où vient le sort (bâton ou objet infusé) : ses lancements et ses améliorations suivent. Vide depuis le Bassin.
	 */
	public static void infuse(ServerPlayer p, ItemStack object, Spell spell, @Nullable WorldOre ore, ItemStack source) {
		Infusion old = of(object);
		if (old != null) {
			Memories.lost(p.level().getServer(), old);
			strip(object);
		}
		Memories.learn(p, spell);
		if (unique(spell)) {
			leave(p, spell, object, source);
		}
		object.set(TYPE, new Infusion(spell.id(), ore == null ? "" : ore.id(), p.getUUID(), unique(spell) ? Memories.bind(p.level().getServer(), p.getUUID(), spell.id()) : 0));
		object.set(DataComponents.MAX_STACK_SIZE, 1);
		object.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		for (var kind : List.of(StaffCharges.RESERVE, StaffCharges.HASTE)) {
			if (source.has(kind)) {
				object.set(kind, source.get(kind));
			}
		}
		// un grand souvenir sorti du Bassin est vide : il faut le recharger
		object.set(StaffCharges.LEFT, !source.isEmpty() ? StaffCharges.left(source) : unique(spell) ? 0 : StaffCharges.max(object));
	}

	/**
	 * Ce grand sort change d'objet : celui que le joueur porte encore s'éteint tout de suite, et on le lui dit. Sinon il ne le verrait
	 * qu'en plein combat. Un objet rangé ailleurs s'éteint quand on s'en sert ({@link #ready}).
	 */
	private static void leave(ServerPlayer p, Spell spell, ItemStack object, ItemStack source) {
		List<ItemStack> carried = new ArrayList<>(SecondBar.stacks(p));
		p.getInventory().forEach(carried::add);
		for (ItemStack stack : carried) {
			Infusion i = of(stack);
			if (stack != object && stack != source && i != null && i.serial != 0 && i.spell.equals(spell.id()) && i.owner.equals(p.getUUID())) {
				strip(stack);
				p.sendSystemMessage(Component.translatable("message.arcanum.infusion.moved", spell.displayName(), stack.getHoverName()).withStyle(ChatFormatting.GOLD));
			}
		}
	}

	/** Retire le sort : l'objet redevient ordinaire. */
	public static void strip(ItemStack stack) {
		for (var kind : List.of(TYPE, StaffCharges.LEFT, StaffCharges.RESERVE, StaffCharges.HASTE)) {
			stack.remove(kind);
		}
		reset(stack, DataComponents.MAX_STACK_SIZE);
		reset(stack, DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
	}

	private static <T> void reset(ItemStack stack, DataComponentType<T> kind) {
		T usual = stack.getPrototype().get(kind);
		if (usual == null) {
			stack.remove(kind);
		} else {
			stack.set(kind, usual);
		}
	}

	/** Peut-il lancer le sort de l'objet qu'il tient ? Jamais en JcJ ; un souvenir rappelé ailleurs s'éteint ici. */
	public static boolean ready(ServerPlayer p, ItemStack stack) {
		Infusion i = of(stack);
		if (i == null || ArenaMaps.is(p.level()) && Raids.of(p) == null) {
			return false;
		}
		if (i.serial != 0 && !Memories.alive(p.level().getServer(), i)) {
			strip(stack);
			boolean elsewhere = Memories.of(p.level().getServer(), i.owner).bound().containsKey(i.spell);
			p.sendOverlayMessage(Component.translatable("message.arcanum.infusion." + (elsewhere ? "elsewhere" : "faded")).withStyle(ChatFormatting.GRAY));
			return false;
		}
		return true;
	}

	/** De combien le minerai de ce sort allonge sa portée ; 1 sans infusion. */
	public static double reach(ServerPlayer p, Spell spell) {
		WorldOre ore = GIFTS.getOrDefault(p.getUUID(), Map.of()).get(spell.id());
		return ore == null ? 1 : ore.reach();
	}

	/** Le sort va partir de cet objet ou d'un bâton : note son minerai, avant que le premier coup touche. */
	public static void casting(ServerPlayer p, ItemStack stack, Spell spell) {
		Infusion i = of(stack);
		WorldOre ore = i == null ? null : WorldOre.byId(i.ore);
		Map<Identifier, WorldOre> gifts = GIFTS.computeIfAbsent(p.getUUID(), u -> new HashMap<>());
		if (ore == null) {
			gifts.remove(spell.id());
		} else {
			gifts.put(spell.id(), ore);
		}
	}

	/** Le sort est parti : le cadeau du minerai au lanceur, et un nouveau numéro pour un grand souvenir. */
	public static void launched(ServerPlayer p, ItemStack stack, Spell spell) {
		Infusion i = of(stack);
		WorldOre ore = i == null ? null : WorldOre.byId(i.ore);
		if (ore != null) {
			ore.launched(p);
		}
		if (i != null && i.serial != 0) {
			stack.set(TYPE, new Infusion(i.spell, i.ore, i.owner, Memories.bind(p.level().getServer(), i.owner, i.spell)));
		}
	}

	@Override
	public void addToTooltip(Item.TooltipContext context, Consumer<Component> out, TooltipFlag flag, DataComponentGetter components) {
		Spell s = SpellRegistry.get(spell);
		if (s == null) {
			return;
		}
		int tier = SpellTiers.of(s);
		out.accept(Component.translatable("item.arcanum.infused", s.displayName()).withStyle(SpellStaffItem.TIER_COLORS[tier]));
		out.accept(Component.translatable(s.translationKey() + ".desc").withStyle(ChatFormatting.GRAY));
		WorldOre o = WorldOre.byId(ore);
		if (o != null) {
			out.accept(Component.translatable("ore.arcanum." + o.id() + ".gift").withStyle(ChatFormatting.GOLD));
		}
		if (!SpellTiers.unlimited(tier)) {
			int left = components.getOrDefault(StaffCharges.LEFT, 0);
			out.accept(Component.translatable("item.arcanum.staff.charges", left, StaffCharges.maxFor(s) + components.getOrDefault(StaffCharges.RESERVE, 0)).withStyle(left > 0 ? ChatFormatting.AQUA : ChatFormatting.RED));
		}
		out.accept(Component.translatable("item.arcanum.infused.key", Component.keybind("key.arcanum.infused")).withStyle(ChatFormatting.DARK_AQUA));
	}
}
