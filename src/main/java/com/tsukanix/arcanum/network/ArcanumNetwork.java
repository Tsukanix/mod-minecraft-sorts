package com.tsukanix.arcanum.network;

import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.fx.BlastCloud;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.infusion.Memories;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.item.StaffItem;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.weapon.Chains;
import com.tsukanix.arcanum.weapon.Fusions;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Enregistre les paquets et traite côté serveur les entrées du bâton. */
public final class ArcanumNetwork {
	private ArcanumNetwork() {
	}

	/** Ce joueur tient-il en main principale un bâton d'Arcanum, ou un objet infusé prêt à servir ? */
	public static boolean holdsStaff(ServerPlayer player) {
		return StaffItem.isStaff(player.getMainHandItem()) || Infusion.ready(player, player.getMainHandItem());
	}

	/** Le sort que lancerait le bâton en main ; null sans bâton. */
	private static Spell chosen(ServerPlayer player) {
		if (!holdsStaff(player)) {
			return null;
		}
		Spell dedicated = StaffItem.spellOf(player.getMainHandItem());
		return dedicated != null ? dedicated : Loadout.held(player).selectedSpell();
	}

	/** Déclare tous les paquets du mod et ce que le serveur fait de ceux du client. */
	public static void init() {
		VersionPayload.init();
		TickPayload.init();
		PayloadTypeRegistry.serverboundPlay().register(CastInputPayload.TYPE, CastInputPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SelectSpellPayload.TYPE, SelectSpellPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CooldownPayload.TYPE, CooldownPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ScreenFxPayload.TYPE, ScreenFxPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BlastPayload.TYPE, BlastPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ScopePayload.TYPE, ScopePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SunbeamPayload.TYPE, SunbeamPayload.CODEC);
		BlastCloud.init(); // champignon du Soleil volé (dessiné par le client)
		PayloadTypeRegistry.clientboundPlay().register(SpellControlsPayload.TYPE, SpellControlsPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(CastInputPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			switch (payload.action()) {
				case PRESS -> {
					// Un sort déjà lancé garde la main (sort à contrôles : clic droit = garde, etc.).
					if (!SpellCaster.canCombo(player, chosen(player))) {
						SpellCaster.use(player);
						return;
					}
					if (!holdsStaff(player)) {
						return;
					}
					// Vague 11 : un bâton dédié lance toujours son sort et use un de ses lancements ; le bâton maître et
					// celui des souvenirs lancent le sort choisi (touche R), sans limite.
					ItemStack stack = player.getMainHandItem();
					if (stack.is(Colosseum.PVP_STAFF) && !Colosseum.staffReady(player)) {
						return;
					}
					Spell dedicated = StaffItem.spellOf(stack);
					Spell spell = dedicated != null ? dedicated : Loadout.held(player).selectedSpell();
					if (spell == null) {
						if (stack.is(ModItems.MEMORY_STAFF)) {
							player.sendOverlayMessage(Component.translatable("item.arcanum.memory_staff.empty").withStyle(ChatFormatting.GRAY));
						}
						return;
					}
					if (dedicated != null && !StaffCharges.unlimited(stack) && StaffCharges.left(stack) <= 0) {
						player.sendSystemMessage(Component.translatable("item.arcanum.staff.empty").withStyle(ChatFormatting.RED), true);
						return;
					}
					// Vague 12 : un bâton dédié a un temps de recharge (pas le bâton maître ni celui des souvenirs). C'est celui de Minecraft
					// (ItemCooldowns) : il s'affiche sur l'objet dans la barre d'inventaire, comme pour une perle de l'End. Un objet
					// infusé partage la recharge du bâton de son sort : son usage normal, lui, n'est jamais bloqué.
					if (dedicated != null && player.getCooldowns().isOnCooldown(ModItems.staff(dedicated))) {
						player.sendSystemMessage(Component.translatable("item.arcanum.staff.cooldown").withStyle(ChatFormatting.GOLD), true);
						return;
					}
					if (dedicated != null && Infusion.of(stack) != null) {
						if (Fusions.press(player, stack, dedicated)) {
							return; // juste après l'attaque spéciale : le sort prend la forme de l'arme
						}
						Chains.runicPress(player);
					}
					Item held = stack.getItem();
					if (dedicated != null) {
						Infusion.casting(player, stack, dedicated);
					}
					if (SpellCaster.press(player, spell, p -> p.getMainHandItem().is(held)) && dedicated != null) {
						StaffCharges.consume(stack);
						Infusion.launched(player, stack, dedicated);
						// Les améliorations ne comptent pas en JcJ.
						boolean pvp = ArenaMaps.is(player.level()) && Raids.of(player) == null;
						int cooldown = pvp ? StaffCharges.cooldownFor(dedicated) : StaffCharges.cooldownFor(stack, dedicated);
						if (cooldown > 0) {
							player.getCooldowns().addCooldown(ModItems.staff(dedicated), cooldown);
						}
						if (dedicated.refundsUnused()) {
							// Rien tiré : le lancement et la recharge sont rendus.
							SpellCaster.ifUnused(player, () -> {
								if (!StaffCharges.unlimited(stack)) {
									stack.set(StaffCharges.LEFT, Math.min(StaffCharges.max(stack), StaffCharges.left(stack) + 1));
								}
								player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(ModItems.staff(dedicated)));
							});
						}
					}
				}
				case RELEASE -> SpellCaster.release(player, false);
				case CANCEL -> SpellCaster.release(player, true);
				case SWITCH -> {
					if (!SpellCaster.switchAway(player)) {
						SpellCaster.release(player, true);
					}
				}
				case SECONDARY -> SpellCaster.secondary(player);
				case SECONDARY_RELEASE -> SpellCaster.secondaryRelease(player);
				case ABILITY -> {
					if (holdsStaff(player)) {
						SpellCaster.ability(player);
					}
				}
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(SelectSpellPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (SpellCaster.canCombo(player, SpellRegistry.get(payload.spellId()))) {
				SpellCaster.switchAway(player);
				// Un sort absent de la liste est ignoré : un client modifié ne choisit donc jamais un sort qu'il n'a pas appris.
				player.setAttached(Loadout.source(player.getMainHandItem()), Loadout.held(player).select(payload.spellId()));
			}
		});

		// v0.1 : l'équipement est recalculé à chaque connexion (tous les sorts connus).
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			handler.player.setAttached(Loadout.DATA, Loadout.defaultLoadout());
			Memories.share(handler.player);
		});
		// Après une réapparition (mort, retour de l'End), le joueur est un nouvel objet : on renvoie l'équipement
		// au client, sinon l'écran des sorts (R) reste vide jusqu'à la reconnexion.
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			Loadout old = oldPlayer.getAttached(Loadout.DATA);
			newPlayer.setAttached(Loadout.DATA, old != null && !old.slots().isEmpty() ? old : Loadout.defaultLoadout());
			Memories.share(newPlayer);
		});
		// Changement de dimension : le client recrée son joueur, on renvoie aussi l'équipement.
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			Loadout current = Loadout.of(player);
			player.removeAttached(Loadout.DATA); // retirer puis remettre : force l'envoi au client
			player.setAttached(Loadout.DATA, current);
			Memories.share(player);
		});
	}
}
