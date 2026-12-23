package com.tsukanix.arcanum.network;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.particle.ArcanumParticles;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket.RandomizationType;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.world.level.block.Blocks;

/** Les particules et les formes envoyées ensemble arrivent comme parties : même aspect, mêmes vitesses, place au 1/256 de bloc près. */
public class TickPayloadGameTests {
	@GameTest
	public void arriveAsSent(GameTestHelper helper) {
		List<ParticleOptions> looks = List.of(ParticleTypes.FLAME, new DustParticleOptions(0xFF8040, 1.7F), new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
			ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0x40C0FF, 0.6F));
		List<ClientboundLevelParticlesPacket> sent = new ArrayList<>();
		var random = helper.getLevel().getRandom();
		for (int i = 0; i < 400; i++) {
			float s = i % 3 == 0 ? 0 : random.nextFloat();
			boolean three = i % 5 == 0;
			sent.add(new ClientboundLevelParticlesPacket(looks.get(i % looks.size()), i % 2 == 0, i % 7 == 0, random.nextGaussian() * 90_000, random.nextInt(300) - 60 + random.nextDouble(),
				random.nextGaussian() * 90_000, i % 4 == 0 ? 0 : random.nextFloat() - 0.5F, i % 4 == 0 ? 0 : 0.25F, 0, s, three ? 0.5F : s, three ? 0.125F : s, i % 6 * 50,
				RandomizationType.values()[i % RandomizationType.values().length]));
		}
		List<ClientboundSetEntityDataPacket> shapes = new ArrayList<>();
		for (int i = 0; i < 50; i++) {
			var model = new net.minecraft.world.entity.Display.ItemDisplay(net.minecraft.world.entity.EntityTypes.ITEM_DISPLAY, helper.getLevel());
			model.setCustomName(net.minecraft.network.chat.Component.literal("forme " + i));
			model.setGlowingTag(i % 2 == 0);
			shapes.add(new ClientboundSetEntityDataPacket(model.getId(), model.getEntityData().getNonDefaultValues()));
		}
		var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
		TickPayload.CODEC.encode(buf, new TickPayload(shapes, sent));
		int bytes = buf.readableBytes();
		TickPayload all = TickPayload.CODEC.decode(buf);
		List<ClientboundLevelParticlesPacket> got = all.particles();
		helper.assertTrue(all.shapes().size() == shapes.size(), "Toutes les formes");
		for (int i = 0; i < shapes.size(); i++) {
			var a = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
			var b = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
			ClientboundSetEntityDataPacket.STREAM_CODEC.encode(a, shapes.get(i));
			ClientboundSetEntityDataPacket.STREAM_CODEC.encode(b, all.shapes().get(i));
			helper.assertTrue(a.equals(b), "Forme différente : " + i);
		}
		helper.assertTrue(!buf.isReadable() && got.size() == sent.size(), "Tout doit être lu");
		for (int i = 0; i < sent.size(); i++) {
			var a = sent.get(i);
			var b = got.get(i);
			helper.assertTrue(Math.abs(a.x() - b.x()) <= 0.002 && Math.abs(a.y() - b.y()) <= 0.002 && Math.abs(a.z() - b.z()) <= 0.002, "Place : " + a + " / " + b);
			var moved = new ClientboundLevelParticlesPacket(b.particle(), b.overrideLimiter(), b.alwaysShow(), a.x(), a.y(), a.z(), b.xDist(), b.yDist(), b.zDist(), b.xMaxSpeed(), b.yMaxSpeed(),
				b.zMaxSpeed(), b.count(), b.randomizationType());
			helper.assertTrue(bytes(helper, a).equals(bytes(helper, moved)), "Différente : " + a + " / " + moved);
		}
		Arcanum.LOGGER.info("[particules] {} envoyées ensemble : {} octets chacune avant compression", sent.size(), bytes / sent.size());
		helper.succeed();
	}

	/** Le paquet du jeu, tel qu'il partirait : la seule comparaison qui voit tout. */
	private static RegistryFriendlyByteBuf bytes(GameTestHelper helper, ClientboundLevelParticlesPacket p) {
		var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
		ClientboundLevelParticlesPacket.STREAM_CODEC.encode(buf, p);
		return buf;
	}
}
