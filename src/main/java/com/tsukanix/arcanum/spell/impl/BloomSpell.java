package com.tsukanix.arcanum.spell.impl;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Floraison (docs/DESIGN-SORTS.md §7.1, n° 4) — CHANNEL. Inspiré de « Growth ».
 * Une zone au point visé (rayon 2 → 6 en 3 s) répare ce que les autres sorts abîment et fait pousser la vie.
 */
public class BloomSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(2, 0.25F, 200, 20, 20);
	/** Soin par seconde (1 cœur et demi), en plus de Régénération II. */
	static final float HEAL = 3F;
	static final int GROW_TICKS = 60;
	static final float PLANT_CHANCE = 0.05F;
	static final int GROWTH_PER_PULSE = 1;

	private static final BlockState[] PLANTS = {
		Blocks.SHORT_GRASS.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(),
		Blocks.DANDELION.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(),
		Blocks.OXEYE_DAISY.defaultBlockState(),
	};

	public BloomSpell() {
		super(Arcanum.id("bloom"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHANNEL;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** Comme au tier 1, d'où il vient : il continue pendant qu'on lance un autre sort. */
	@Override
	public boolean combo() {
		return true;
	}

	/** Pétales de lumière de la grande fleur. */
	static final int PETALS = 9;

	/** Grand cercle végétal posé là où l'on vise, et la fleur qui s'ouvre tout autour : ils grandissent avec la zone. */
	private static final class Garden {
		MagicCircle circle;
		final FxModel[] petals = new FxModel[PETALS];
	}

	@Override
	public void onTick(SpellContext ctx) {
		if (!ctx.isHeld()) {
			return;
		}
		boolean particles = ctx.heldTicks() % 4 == 0;
		boolean pulse = ctx.heldTicks() % 20 == 1; // les effets agissent une fois par seconde
		if (!particles && !pulse) {
			return; // rien à faire ce tick : pas de lancer de rayon
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		HitResult aim = ctx.aimHit(STATS.range());
		if (aim.getType() == HitResult.Type.MISS) {
			return;
		}
		Vec3 center = aim.getLocation();
		double radius = SpellFx.lerp(Math.min(1F, ctx.heldTicks() / (float) GROW_TICKS), 2.0, 6.0);

		if (particles) {
			level.sendParticles(SoftParticles.HAPPY_VILLAGER, center.x, center.y + 0.3, center.z, (int) (radius * 3), radius * 0.5, 0.3,
				radius * 0.5, 0.0);
			level.sendParticles(SoftParticles.SPORE_BLOSSOM_AIR, center.x, center.y + 2.5, center.z, (int) (radius * 2), radius * 0.5, 0.8,
				radius * 0.5, 0.0);
			// Des pétales montent de la fleur et retombent autour.
			for (int i = 0; i < 6; i++) {
				double a = level.getRandom().nextDouble() * Math.PI * 2;
				double r = radius * (0.3 + 0.6 * level.getRandom().nextDouble());
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, i % 3 == 0 ? 0xC8F5B0 : 0xFFB0D8, 1.7F), true, true,
					center.x + Math.cos(a) * r, center.y + 0.4, center.z + Math.sin(a) * r, 0, Math.cos(a) * 0.3, 1, Math.sin(a) * 0.3, 0.16);
			}
			stageGarden(ctx, center, (float) radius);
		}
		if (!pulse) {
			return;
		}
		SpellFx.sound(level, center, "item.bone_meal.use", 1.0F, 1.0F);
		SpellFx.sound(level, center, "block.azalea_leaves.place", 0.8F, 0.8F);
		// Vague de croissance : un anneau vert part du centre vers le bord de la zone.
		ParticleShapes.shockwave(level, SoftParticles.HAPPY_VILLAGER, center.add(0, 0.3, 0), 0.4, (int) (radius * 8), radius * 0.09);
		ParticleShapes.shockwave(level, SoftParticles.COMPOSTER, center.add(0, 0.5, 0), 0.4, (int) (radius * 6), radius * 0.08);
		ParticleShapes.shockwave(level, SpellColors.dust(ctx.color(), 1.5F), center.add(0, 0.25, 0), 0.4, (int) (radius * 6), radius * 0.1);

		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
				e -> e.isAlive() && !e.isSpectator() && e.distanceToSqr(center) <= radius * radius)) {
			// Les soins touchent aussi les alliés (même sans PvP) ; les dégâts aux morts-vivants passent par canAffect.
			if (e.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD)) {
				if (!ctx.canAffect(e)) {
					continue;
				}
				ctx.damage(e, 1.5F);
			} else if (!(e instanceof Enemy) && !(e instanceof Player p
					&& Colosseum.rivals(caster, p)
					&& !Colosseum.allies(caster, p))) { // en partie, on ne soigne que soi et son équipe
				// Régénération I ne rend un point que toutes les 50 ticks : relancée chaque seconde, elle ne soignait rien.
				e.heal(HEAL);
				e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1), caster);
			}
		}

		BlockPos c = BlockPos.containing(center);
		int r = (int) Math.ceil(radius);
		int grown = 0;
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -3, -r), c.offset(r, 3, r))) {
			if (pos.distSqr(c) > radius * radius) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			BlockState above = level.getBlockState(p.above());
			if ((state.is(Blocks.COARSE_DIRT) || state.is(Blocks.DIRT) || state.is(Blocks.DIRT_PATH))
					&& (above.isAir() || above.is(Blocks.SNOW))) {
				ctx.edits().set(p, Blocks.GRASS_BLOCK.defaultBlockState());
			} else if (state.is(Blocks.SNOW) || state.is(BlockTags.FIRE)) {
				ctx.edits().destroy(p);
			} else if ((state.is(Blocks.COBBLESTONE) || state.is(Blocks.STONE_BRICKS)) && above.isAir()
					&& level.getRandom().nextFloat() < PLANT_CHANCE) {
				// La mousse gagne la pierre.
				ctx.edits().set(p, (state.is(Blocks.COBBLESTONE) ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSSY_STONE_BRICKS).defaultBlockState());
			} else if (state.is(Blocks.FROSTED_ICE)) {
				ctx.edits().set(p, Blocks.WATER.defaultBlockState());
			} else if (state.is(Blocks.GRASS_BLOCK) && above.isAir() && level.getRandom().nextFloat() < PLANT_CHANCE) {
				ctx.edits().set(p.above(), PLANTS[level.getRandom().nextInt(PLANTS.length)]);
			} else if (grown < GROWTH_PER_PULSE && !state.is(Blocks.GRASS_BLOCK) && state.getBlock() instanceof BonemealableBlock
					&& state.isRandomlyTicking() && ctx.edits().canEdit(p)) {
				// Effet « poudre d'os » : quelques ticks aléatoires accélèrent la pousse.
				for (int i = 0; i < 4; i++) {
					level.getBlockState(p).randomTick(level, p, level.getRandom());
				}
				level.sendParticles(SoftParticles.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.0);
				grown++;
			}
		}
	}

	private static void stageGarden(SpellContext ctx, Vec3 center, float radius) {
		Garden g = ctx.state();
		if (g == null) {
			g = new Garden();
			ctx.setState(g);
		}
		Vec3 at = center.add(0, 0.08, 0);
		if (g.circle == null || g.circle.isRemoved()) {
			g.circle = ctx.fx().circle("bloom", at, new Vec3(0, 1, 0), radius, ctx.color());
		} else {
			g.circle.moveTo(at).setRadius(radius).setSpin(2F);
		}
		// La fleur : en bouton au début, grande ouverte quand la zone a fini de grandir. Penchée vers l'extérieur, elle reste sous le regard.
		float open = Math.min(1F, ctx.heldTicks() / (float) GROW_TICKS);
		float lean = (float) Math.toRadians(SpellFx.lerp(open, 22F, 62F));
		for (int i = 0; i < PETALS; i++) {
			float a = (float) (i * Math.PI * 2 / PETALS) + ctx.heldTicks() * 0.012F;
			Matrix4f pose = new Matrix4f().rotateY(a).translate(0, 0, radius * 0.8F).rotateX(lean).scale(radius * 0.48F);
			if (g.petals[i] == null || g.petals[i].isRemoved()) {
				g.petals[i] = ctx.fx().model("bloom_petal", at, new Matrix4f(pose).scale(0.05F), 0xFFFFFF, 3F);
			}
			if (g.petals[i] != null) {
				g.petals[i].interpolation(4).moveTo(at).pose(pose);
			}
		}
	}
}
