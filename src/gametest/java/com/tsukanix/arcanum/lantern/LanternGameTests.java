package com.tsukanix.arcanum.lantern;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Les lanternes portées : leur lumière, leur bienfait, la ceinture et les façons de tricher ou de tout perdre. */
public class LanternGameTests {
	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = Guests.invite(helper);
		p.getInventory().clearContent();
		p.removeAllEffects();
		p.setGameMode(GameType.SURVIVAL);
		p.snapTo(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
		return p;
	}

	private static Spell spell(String id) {
		return SpellRegistry.all().stream().filter(s -> s.id().getPath().equals(id)).findFirst().orElseThrow();
	}

	private static ItemStack infused(ServerPlayer p, String id) {
		ItemStack stack = new ItemStack(Items.LANTERN);
		Infusion.infuse(p, stack, spell(id), null, ItemStack.EMPTY);
		return stack;
	}

	private static void hold(ServerPlayer p, ItemStack stack) {
		p.setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	/** Une lanterne ordinaire éclaire son porteur, sans rien lui donner. */
	@GameTest
	public void plainLanternOnlyLights(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		helper.assertTrue(Lanterns.light(p) == null, "Sans lanterne, pas de lumière");
		hold(p, new ItemStack(Items.TORCH));
		helper.assertTrue(Lanterns.light(p) == null, "Une torche n'est pas une lanterne");
		for (var item : new Item[] {Items.LANTERN, Items.SOUL_LANTERN}) {
			hold(p, new ItemStack(item));
			Lanterns.check(p);
			helper.assertTrue(Lanterns.light(p) != null && p.getActiveEffects().isEmpty(), "Une lanterne ordinaire éclaire, c'est tout : " + item);
		}
		helper.succeed();
	}

	/** N'importe quel sort va dans une lanterne : il lui donne la couleur et le bienfait de son élément. */
	@GameTest
	public void everySpellGivesLightAndGift(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		for (Spell s : SpellRegistry.all()) {
			hold(p, infused(p, s.id().getPath()));
			Lanterns.check(p);
			Glow glow = Glow.of(s);
			Lanterns.Light light = Lanterns.light(p);
			helper.assertTrue(light != null && light.color() == glow.color && light.range() > 0, "Lumière à revoir : " + s.id());
			// un bienfait qui revient par moments peut attendre son tour
			helper.assertTrue(p.hasEffect(glow.effect) || !glow.steady(), "Pas de bienfait : " + s.id());
			helper.assertTrue(p.getActiveEffects().size() <= 1, "Les bienfaits ne s'ajoutent pas : " + s.id());
		}
		hold(p, ItemStack.EMPTY);
		Lanterns.check(p);
		helper.assertTrue(p.getActiveEffects().isEmpty(), "Lanterne rangée : le bienfait s'arrête");
		helper.succeed();
	}

	/** Ranger la lanterne ne retire pas l'effet d'une potion. */
	@GameTest
	public void potionStays(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 3600));
		hold(p, infused(p, "ember"));
		Lanterns.check(p);
		hold(p, ItemStack.EMPTY);
		Lanterns.check(p);
		helper.assertTrue(p.hasEffect(MobEffects.FIRE_RESISTANCE), "La potion a disparu avec la lanterne");
		helper.succeed();
	}

	/** La coquille de givre ne se recharge pas en décrochant la lanterne. */
	@GameTest
	public void shellWaitsItsTurn(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		hold(p, infused(p, "rime"));
		Lanterns.check(p);
		helper.assertTrue(p.getAbsorptionAmount() == 4, "Coquille de givre : " + p.getAbsorptionAmount());
		p.removeEffect(MobEffects.ABSORPTION);
		p.setAbsorptionAmount(0);
		Lanterns.swap(p);
		Lanterns.swap(p);
		helper.assertTrue(p.getAbsorptionAmount() == 0, "La coquille est revenue trop tôt");
		helper.succeed();
	}

	/** Accrocher une seule lanterne de la pile, l'échanger, la reprendre. */
	@GameTest
	public void belt(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		Lanterns.swap(p);
		helper.assertTrue(Lanterns.belt(p).isEmpty(), "Rien à accrocher");
		hold(p, new ItemStack(Items.LANTERN, 3));
		Lanterns.swap(p);
		helper.assertTrue(Lanterns.belt(p).getCount() == 1 && p.getMainHandItem().getCount() == 2, "Une seule quitte la pile");
		hold(p, infused(p, "gust"));
		Lanterns.swap(p);
		helper.assertTrue(Lanterns.carriedOnly(Lanterns.belt(p)) && p.getMainHandItem().is(Items.LANTERN) && !Lanterns.carriedOnly(p.getMainHandItem()), "L'ancienne revient en main");
		helper.assertTrue(p.hasEffect(MobEffects.SPEED), "À la ceinture aussi, elle donne son bienfait");
		helper.assertTrue(Lanterns.light(p).color() == Glow.WIND.color, "La lanterne infusée passe avant l'ordinaire");
		hold(p, ItemStack.EMPTY);
		Lanterns.swap(p);
		helper.assertTrue(Lanterns.belt(p).isEmpty() && Lanterns.carriedOnly(p.getMainHandItem()), "Reprise en main, avec son sort");
		helper.succeed();
	}

	/** Posée, une lanterne infusée perdrait son sort : elle reste en main. Une ordinaire se pose toujours. */
	@GameTest
	public void infusedIsNotPlaced(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		helper.setBlock(3, 1, 3, Blocks.STONE);
		BlockPos floor = helper.absolutePos(new BlockPos(3, 1, 3));
		for (boolean magic : new boolean[] {true, false}) {
			hold(p, magic ? infused(p, "ember") : new ItemStack(Items.LANTERN));
			((BlockItem) Items.LANTERN).place(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, p.getMainHandItem(), new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false)));
			helper.assertTrue(p.getMainHandItem().isEmpty() != magic && helper.getLevel().getBlockState(floor.above()).is(Blocks.LANTERN) != magic, "Pose à revoir, infusée : " + magic);
		}
		helper.succeed();
	}

	/** À la mort, la lanterne de la ceinture tombe avec le reste, et son bienfait s'arrête. */
	@GameTest(maxTicks = 60)
	public void fallsAtDeath(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		hold(p, infused(p, "ember"));
		Lanterns.swap(p);
		Vec3 at = p.position();
		p.setHealth(0); // un faux joueur n'a pas fini de charger : le jeu refuse encore de le blesser
		p.die(helper.getLevel().damageSources().genericKill());
		helper.assertTrue(Lanterns.belt(p).isEmpty(), "La ceinture devrait être vide");
		helper.succeedWhen(() -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(4), e -> Lanterns.carriedOnly(e.getItem())).size() == 1,
			"Une seule lanterne infusée devrait être au sol"));
	}

	/** Un grand souvenir rappelé ailleurs s'éteint aussi à la ceinture. */
	@GameTest
	public void recalledGoesOut(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		hold(p, infused(p, "falcon_shell"));
		Lanterns.swap(p);
		helper.assertTrue(p.hasEffect(MobEffects.FIRE_RESISTANCE), "Le bienfait devrait être là");
		infused(p, "falcon_shell");
		Lanterns.check(p);
		helper.assertTrue(Lanterns.is(Lanterns.belt(p)) && !Lanterns.carriedOnly(Lanterns.belt(p)) && !p.hasEffect(MobEffects.FIRE_RESISTANCE), "Éteinte, elle redevient ordinaire");
		helper.succeed();
	}
}
