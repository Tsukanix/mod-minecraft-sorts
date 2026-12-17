package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.Spell;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Sort de test : des particules autour du lanceur et un message. Sert à vérifier que le système marche. */
public class TestSpell extends Spell {
	public TestSpell() {
		super(Arcanum.id("test"));
	}

	@Override
	public void cast(ServerLevel level, ServerPlayer caster) {
		level.sendParticles(SoftParticles.ENCHANT, caster.getX(), caster.getY() + 1.0, caster.getZ(), 60, 0.6, 0.8, 0.6, 0.5);
		caster.sendSystemMessage(Component.translatable("message.arcanum.cast", Component.translatable(translationKey())), true);
	}
}
