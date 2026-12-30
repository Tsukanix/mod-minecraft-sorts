package com.tsukanix.arcanum.ore;

import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import com.tsukanix.arcanum.combat.Beasts;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.creature.MiniBoss;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.Arcanum;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Le minerai d'un monde : la pierre qui le contient, le morceau qu'on en tire, et le bloc de neuf morceaux. Ajouter un minerai :
 * une ligne ici, sa place dans {@link OreVeins}, puis {@code tools/textures/minerais.py} écrit ses textures et ses fichiers.
 */
public enum WorldOre {
	/** Braséane : noir, fendu de rouge, encore chaud. */
	FORGE_HEART("braseane", MapColor.COLOR_BLACK, 7, (p, t) -> t.igniteForSeconds(5)),
	/** Liesse : doré, avec des étincelles rouges. Vaincre rend un peu de mana. */
	FEAST_AMBER("liesse", MapColor.GOLD, 4, (p, t) -> {
		if (!t.isAlive()) {
			Mana.refund(p, 6);
		}
	}),
	/** Murval : gris et dur, une ligne claire au milieu. Un petit bouclier après le lancement. */
	WATCHSTONE("murval", MapColor.STONE, 2, null, p -> p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 0, false, false, true))),
	/** Haute-Sève : vert, une feuille prise dedans. Rend un peu de vie au lanceur. */
	SAPSTONE("seve", MapColor.PLANT, 4, (p, t) -> p.heal(1)),
	/** Ondelune : bleu-vert, elle luit la nuit. La cible est mouillée et ralentie. */
	TIDE_PEARL("ondelune", MapColor.DIAMOND, 9, (p, t) -> {
		Combat.mark(t, Mark.WET, Mark.WET.ticks);
		t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0), p);
	}),
	/** Hautes-Brises : si léger qu'il flotte. Le sort porte plus loin ({@link #reach}). */
	PLUMESTONE("brises", MapColor.SNOW, 3, null),
	/** Blancveille : bleu pâle, une lueur au centre. La cible est refroidie. */
	VIGIL_TEAR("blancveille", MapColor.ICE, 8, (p, t) -> Combat.mark(t, Mark.CHILLED, Mark.CHILLED.ticks)),
	/** Midi : jaune clair, il garde la lumière. La cible reste visible à travers les murs. */
	NOON_GLASS("midi", MapColor.SAND, 11, (p, t) -> t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0), p)),
	/** Colossie : ivoire, en très gros blocs rares. Le coup déborde sur les monstres collés à la cible. */
	GIANT_BONE("colossie", MapColor.QUARTZ, 0, WorldOre::spill),
	/** Marge : noir brillant, des lettres au fond. Le sort coûte moins de mana : une part revient au lancement. */
	HARD_INK("marge", MapColor.COLOR_BLACK, 2, null, p -> Mana.refund(p, 3)),
	/** Cendreval : gris sombre, taché de rouille. Plus de dégâts contre les gardiens, les petits boss et la secte. */
	CINDER_IRON("cendreval", MapColor.METAL, 0, (p, t) -> {
		if (t.isAlive() && t.level() instanceof ServerLevel level && (t instanceof MiniBoss || t.entityTags().contains(CombatRules.RAID_TAG))) {
			extra(level, p, t, 2);
		}
	});

	/** Portée en plus avec la Pierre-plume. */
	private static final double REACH = 1.25;
	private static final double SPILL = 2.5;

	/** Le monde d'où il vient, comme les quartiers de Hautaccord. */
	public final String world;
	private final MapColor color;
	private final int glow;
	private final @Nullable BiConsumer<ServerPlayer, LivingEntity> gift;
	private final @Nullable Consumer<ServerPlayer> launch;
	private Block ore;
	private Block block;
	private Item gem;

	WorldOre(String world, MapColor color, int glow, @Nullable BiConsumer<ServerPlayer, LivingEntity> gift) {
		this(world, color, glow, gift, null);
	}

	WorldOre(String world, MapColor color, int glow, @Nullable BiConsumer<ServerPlayer, LivingEntity> gift, @Nullable Consumer<ServerPlayer> launch) {
		this.world = world;
		this.color = color;
		this.glow = glow;
		this.gift = gift;
		this.launch = launch;
	}

	/** Ce qu'il ajoute à un sort infusé, quand le sort touche. La cible peut être déjà vaincue. */
	public void gift(ServerPlayer caster, LivingEntity target) {
		if (gift != null) {
			gift.accept(caster, target);
		}
	}

	/** Ce qu'il ajoute quand le sort part. */
	public void launched(ServerPlayer caster) {
		if (launch != null) {
			launch.accept(caster);
		}
	}

	/** De combien il allonge la portée. */
	public double reach() {
		return this == PLUMESTONE ? REACH : 1;
	}

	/** Des dégâts de plus, hors de la suite de sorts : ils ne déclenchent rien d'autre. */
	private static void extra(ServerLevel level, ServerPlayer p, LivingEntity t, float damage) {
		int cooldown = t.damageCooldownTime;
		t.damageCooldownTime = 0;
		t.hurtServer(level, level.damageSources().indirectMagic(p, p), damage);
		t.damageCooldownTime = cooldown;
	}

	/** Jamais sur un joueur ni sur une bête apprivoisée. */
	private static void spill(ServerPlayer p, LivingEntity t) {
		if (t.level() instanceof ServerLevel level) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(SPILL), e -> e != t && (e instanceof Enemy || Beasts.game(e)) && e.isAlive())) {
				extra(level, p, e, 2);
			}
		}
	}

	/** Le minerai de ce nom, ou null. */
	public static @Nullable WorldOre byId(String id) {
		for (WorldOre o : values()) {
			if (o.id().equals(id)) {
				return o;
			}
		}
		return null;
	}

	/** Le minerai dont c'est un morceau, ou null. */
	public static @Nullable WorldOre of(ItemStack stack) {
		for (WorldOre o : values()) {
			if (stack.is(o.gem)) {
				return o;
			}
		}
		return null;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** La pierre à miner. */
	public Block ore() {
		return ore;
	}

	/** Neuf morceaux serrés ensemble. */
	public Block block() {
		return block;
	}

	/** Le morceau, qui sert aux fabrications. */
	public Item gem() {
		return gem;
	}

	/** Enregistre tous les minerais. */
	public static void init() {
		for (WorldOre o : values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arcanum.id(o.id()));
			o.gem = Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
			o.ore = block(o.id() + "_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p.strength(o == FORGE_HEART ? 4.5F : 3, 3).sound(o == FORGE_HEART ? BlockSoundSets.DEEPSLATE : BlockSoundSets.STONE).lightLevel(s -> o.glow)), o.color);
			o.block = block(o.id() + "_block", p -> new Block(p.strength(5, 6).sound(BlockSoundSets.NETHERITE_BLOCK).lightLevel(s -> o.glow == 0 ? 0 : o.glow + 3)), o.color);
		}
	}

	private static Block block(String id, Function<BlockBehaviour.Properties, Block> make, MapColor color) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Arcanum.id(id));
		Block b = Registry.register(BuiltInRegistries.BLOCK, key, make.apply(BlockBehaviour.Properties.of().setId(key).mapColor(color).requiresCorrectToolForDrops()));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, Arcanum.id(id));
		Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(b, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
		return b;
	}

	/** Pour l'onglet créatif. */
	public List<ItemLike> all() {
		return List.of(gem, ore, block);
	}
}
