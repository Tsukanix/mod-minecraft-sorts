package com.tsukanix.arcanum.raid;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Un cristal au milieu de la carte, et des vagues qui viennent le briser : une créature restée contre lui l'use. S'il casse,
 * toute l'équipe tombe et l'étape recommence.
 */
public final class DefenseStage extends RaidStage {
	private static final double REACH = 4;
	private static final float HEALTH = 600;

	private final int waves;
	private final WaveStage enemies;
	private float health;
	private @Nullable Vec3 at;
	private Display.@Nullable ItemDisplay crystal;

	public DefenseStage(Raid raid, int waves, RaidDef.WaveMaker maker) {
		super(raid);
		this.waves = waves;
		this.enemies = new WaveStage(raid, waves, maker);
	}

	@Override
	public Component title() {
		return Component.translatable("raid.arcanum.defense", enemies.title());
	}

	/** Ce que les sbires doivent viser. */
	public @Nullable Vec3 target() {
		return at;
	}

	float health() {
		return health;
	}

	@Override
	public void start() {
		health = HEALTH;
		at = Vec3.atBottomCenterOf(raid.map().plan.stage());
		crystal = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, raid.level());
		crystal.setItemStack(new ItemStack(Items.AMETHYST_CLUSTER));
		crystal.setGlowingTag(true);
		crystal.setGlowColorOverride(0xC79BFF);
		crystal.addTag(Raids.PROP_TAG);
		crystal.snapTo(at.x, at.y + 1.4, at.z);
		raid.level().addFreshEntity(crystal);
		enemies.start();
	}

	@Override
	public boolean tick() {
		int near = 0;
		for (RaidCreature c : raid.creatures()) {
			if (!c.isDeadOrDying() && Math.hypot(c.getX() - at.x, c.getZ() - at.z) <= REACH) {
				near++;
			}
		}
		if (near > 0 && ticks % 20 == 0) {
			health -= near * 5 * raid.options().difficulty().damage;
			raid.level().playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5F, 0.7F);
			if (health <= 0) {
				raid.level().playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 3F, 0.5F);
				raid.players().forEach(raid::fall);
				return false;
			}
		}
		if (ticks % 5 == 0) {
			crystal.snapTo(at.x, at.y + 1.4 + Math.sin(ticks * 0.05) * 0.15, at.z, ticks * 2 % 360, 0);
			ParticleShapes.circle(raid.level(), ArcanumParticles.of(ArcanumParticles.GLOW, near > 0 ? 0xFF6A5A : 0xC79BFF, 1.2F), at.add(0, 0.2, 0), new Vec3(0, 1, 0), REACH, 28,
				ticks * 0.03);
		}
		return enemies.tick();
	}

	@Override
	public float progress() {
		return health / HEALTH;
	}

	@Override
	public void clear() {
		if (crystal != null) {
			crystal.discard();
			crystal = null;
		}
		at = null;
	}
}
