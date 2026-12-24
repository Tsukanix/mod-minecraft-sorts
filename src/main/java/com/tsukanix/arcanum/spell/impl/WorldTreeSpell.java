package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.FxGlow;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.spell.BulkEdits;
import com.tsukanix.arcanum.spell.BulkJournal;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.SpellWorldEdits;
import com.tsukanix.arcanum.spell.Wards;
import com.tsukanix.arcanum.spell.WorldTree;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Arbre du monde (demande de Tsukanix) — PRIMED, tier 4. Le seul soutien de ce tier.
 *
 * <p>Un arbre de {@link WorldTree#HEIGHT} blocs pousse au point visé et <b>reste pour toujours</b> ({@link WorldTree}). Une onde part de
 * son pied jusqu'à {@link #RADIUS} blocs, et pendant {@link #BLESSING} ticks, derrière elle :
 * <ul>
 * <li>les monstres brûlent : {@link #BEATS} coups, de quoi tuer un Warden ;</li>
 * <li>chaque joueur retrouve une fois toute sa vie, sa mana et sa faim, perd ses effets négatifs, et rien ne le blesse tant qu'il reste là ;</li>
 * <li>les blocs changés par des sorts depuis cinq minutes reviennent (journaux de {@link SpellWorldEdits} et {@link BulkJournal}), les
 * feux s'éteignent, le givre fond ;</li>
 * <li>les cultures et les pousses d'arbre déjà plantées poussent comme sous la poudre d'os.</li>
 * </ul>
 * Relancé à moins de {@link WorldTree#APART} blocs d'un arbre, il le complète et tout le reste a lieu au point visé.
 *
 * <p>Sur une carte de combat, l'arbre est petit et disparaît à la fin ; le soin et la protection sont réduits.
 */
public class WorldTreeSpell extends Spell {
	private static final SpellStats STATS = SpellStats.primed(100, 60, 1200, 48);
	public static final double RADIUS = 100;
	/** Entre combattants. */
	private static final double RADIUS_ARENA = 40;
	/** 15 s ; 5 s en raid, 3 s entre combattants. */
	public static final int BLESSING = 300;
	private static final int BLESSING_RAID = 100;
	private static final int BLESSING_ARENA = 60;
	private static final float HEAL_ARENA = 20;
	private static final float MANA_ARENA = 50;
	/** Vitesse de l'onde, en blocs par tick : le bord est atteint en deux secondes. */
	private static final double WAVE = 2.5;
	private static final int BEAT = 20;
	static final int BEATS = 10;
	private static final float BURN = 20;
	private static final int REPAIR = 200;
	/** Une culture reçoit de la poudre d'os une fois par {@code ROUND} ticks. */
	private static final int ROUND = 40;
	private static final int MOST_CROPS = 8000;
	private static final int END = BLESSING + 20;
	private static final int SAP = 0x9FFFC0;
	private static final int GOLD = 0xFFE08A;
	private static final int GREEN = 0x5FD07A;

	public WorldTreeSpell() {
		super(Arcanum.id("world_tree"));
	}

	@Override
	public CastMode mode() {
		return CastMode.PRIMED;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** Une fois l'arbre planté, la suite se joue seule. */
	@Override
	public boolean combo() {
		return true;
	}

	private static final class State {
		Vec3 at;
		MagicCircle ring;
		FxGlow light;
		/** Tick où l'arbre part, -1 pendant l'incantation. */
		int start = -1;
		boolean arena;
		double radius = RADIUS;
		int blessing = BLESSING;
		WorldTree.Growth growth;
		Cleansing cleansing;
		int crop;
		final Set<UUID> restored = new HashSet<>();
		final Set<LivingEntity> struck = new HashSet<>();
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.TREE_RISE, SpellMusic.TREE_BLOOM);
	}

	/** L'arbre que ce lancement fait pousser, ou null (tests). */
	public static WorldTree.Growth growth(SpellContext ctx) {
		return ctx.state() instanceof State s ? s.growth : null;
	}

	// ---------- Graine ----------

	private static Vec3 aim(SpellContext ctx) {
		return SpellFx.ground(ctx.level(), SpellFx.aimPoint(ctx, STATS.range()).add(0, 0.2, 0), 2, 40);
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		s.at = aim(ctx);
		s.ring = ctx.fx().circle("world_tree", s.at.add(0, 0.1, 0), new Vec3(0, 1, 0), 2F, ctx.color());
		s.light = ctx.fx().glow(s.at, 0.1F, 60, 0, 0x90FFE9B0, 10F);
		s.music.start(ctx.level(), ctx.caster(), RADIUS);
	}

	private static void seek(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		float k = ctx.charge();
		s.at = aim(ctx);
		if (s.ring != null) {
			s.ring.moveTo(s.at.add(0, 0.1, 0)).setRadius(2 + 10 * k).setCharge(k);
		}
		if (s.light != null) {
			s.light.shape(s.at, 0.1F + 0.5F * k, 60, 0, 2);
		}
		RandomSource r = level.getRandom();
		for (int i = 0; i < 6; i++) { // la terre rend sa lumière à la graine
			double a = r.nextDouble() * Math.PI * 2;
			double d = 4 + 9 * k * r.nextDouble();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, i % 2 == 0 ? SAP : GOLD, 1.2F), true, true, s.at.x + Math.cos(a) * d, s.at.y + 0.3, s.at.z + Math.sin(a) * d, 0,
				-Math.cos(a), 0.25, -Math.sin(a), 0.25);
		}
		if (ctx.activeTicks() % 15 == 0) {
			SpellFx.sound(level, s.at, "block.beacon.ambient", 1.5F, 0.7F + 0.8F * k);
		}
	}

	/** Rien au-dessus que des feuilles : l'arbre a besoin du ciel. */
	private static boolean open(ServerLevel level, BlockPos foot) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(foot.getX() >> 4, foot.getZ() >> 4);
		return chunk != null && !level.getBlockState(foot.below()).getCollisionShape(level, foot.below()).isEmpty()
			&& chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, foot.getX() & 15, foot.getZ() & 15) <= foot.getY();
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		s.at = aim(ctx);
		BlockPos foot = BlockPos.containing(s.at.x, s.at.y + 0.5, s.at.z);
		boolean map = ArenaMaps.is(level);
		WorldTree.Tree tree;
		if (map) {
			tree = new WorldTree.Tree(level.getRandom().nextLong(), foot.getX(), foot.getY(), foot.getZ(), WorldTree.SMALL);
		} else {
			tree = WorldTree.near(level, s.at.x, s.at.z, WorldTree.APART);
			if (tree == null) {
				if (!open(level, foot) || WorldTree.room(level, foot.getY()) < WorldTree.LEAST) {
					Mana.refund(caster, STATS.manaMin());
					caster.sendSystemMessage(Component.translatable("message.arcanum.need_open_sky"), true);
					ctx.cancel();
					return;
				}
				tree = WorldTree.plant(level, foot);
			}
		}
		ctx.keepAlive();
		s.start = ctx.activeTicks();
		s.arena = Colosseum.fights(caster);
		s.radius = s.arena ? RADIUS_ARENA : RADIUS;
		s.blessing = s.arena ? BLESSING_ARENA : map ? BLESSING_RAID : BLESSING;
		s.growth = WorldTree.grow(caster, tree, map ? END : 0);
		if (!map) {
			s.cleansing = new Cleansing(caster, s.at);
			BulkEdits.submit(s.cleansing);
			BulkEdits.submit(BulkJournal.repair(level, s.at, RADIUS));
		}
		s.music.finish(level);
		if (s.ring != null) {
			s.ring.flash().setRadius(24).setSpin(1.5F);
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, SAP, 1F), true, true, s.at.x, s.at.y + 0.3, s.at.z, 0, s.radius, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, GOLD, 1F), true, true, s.at.x, s.at.y + 0.6, s.at.z, 0, s.radius * 0.6, 0, 0, 1);
		ScreenFx.flash(level, s.at, s.radius, 0.45F, GOLD);
		ScreenFx.shake(level, s.at, s.radius, 0.9F, 60);
		SpellFx.sound(level, s.at, "block.bell.resonate", 6F, 0.6F);
		SpellFx.sound(level, s.at, "block.azalea_leaves.break", 6F, 0.5F);
	}

	// ---------- L'arbre pousse ----------

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s.start < 0) {
			seek(ctx, s);
			return;
		}
		int u = ctx.activeTicks() - s.start;
		double front = Math.min(s.radius, u * WAVE);
		if (u <= s.blessing) {
			if (u % 5 == 0) {
				bless(ctx, s, front, s.blessing - u);
			}
			if (u > 0 && u % BEAT == 0 && u / BEAT <= BEATS) {
				burn(ctx, s, front);
			}
			if (s.cleansing != null) {
				SpellWorldEdits.rewind(ctx.level(), s.at, front, REPAIR, BulkJournal.KEEP, null);
				fertilize(ctx, s);
			}
		}
		if (u <= WorldTree.GROW + 20 && u % 4 == 0) {
			free(ctx, s);
		}
		draw(ctx, s, u);
		if (u >= END) {
			ctx.end();
		}
	}

	private static AABB zone(State s, double front) {
		return new AABB(s.at, s.at).inflate(front, RADIUS, front).expandTowards(0, WorldTree.HEIGHT - RADIUS, 0);
	}

	private static boolean inside(State s, LivingEntity e, double front) {
		return e.position().subtract(s.at).horizontalDistance() <= front;
	}

	/** Tous les joueurs, amis ou non ; entre combattants, seulement le camp du lanceur. */
	private static void bless(SpellContext ctx, State s, double front, int left) {
		ServerLevel level = ctx.level();
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, zone(s, front), p -> p.isAlive() && !p.isSpectator() && inside(s, p, front))) {
			if (s.arena && p != ctx.caster() && !Colosseum.allies(ctx.caster(), p)) {
				continue;
			}
			Wards.bless(p, Math.min(8, left + 1));
			for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) {
				if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
					p.removeEffect(e.getEffect());
				}
			}
			for (Mark m : Mark.values()) {
				Combat.unmark(p, m);
			}
			p.clearFire();
			p.setTicksFrozen(0);
			if (!s.restored.add(p.getUUID())) {
				continue;
			}
			if (s.arena) {
				p.heal(HEAL_ARENA);
				Mana.refund(p, MANA_ARENA);
			} else {
				p.setHealth(p.getMaxHealth());
				p.setAirSupply(p.getMaxAirSupply());
				Mana.refund(p, Mana.get(p).max());
				p.getFoodData().setFoodLevel(20);
				p.getFoodData().setSaturation(20);
			}
			Vec3 c = p.getBoundingBox().getCenter();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.MOTE_OUT, SAP, 1.2F), true, true, c.x, c.y, c.z, 16, 0.5, 0.8, 0.5, 0.05);
			SpellFx.sound(level, c, "block.amethyst_block.chime", 1.2F, 1.2F);
		}
	}

	/** Les monstres seulement : ni les bêtes, ni les joueurs. */
	private static void burn(SpellContext ctx, State s, double front) {
		ServerLevel level = ctx.level();
		int shown = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone(s, front), e -> ctx.canAffect(e) && inside(s, e, front)
				&& (e instanceof Enemy || e.entityTags().contains(CombatRules.RAID_TAG)) && !Colosseum.decides(e))) {
			SpellFx.again(e, s.struck);
			Vec3 still = e.getDeltaMovement();
			ctx.damage(e, BURN);
			e.setDeltaMovement(still); // une lumière ne pousse personne
			e.igniteForSeconds(2);
			if (shown++ < 24) {
				Vec3 c = e.getBoundingBox().getCenter();
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, GOLD, 1.6F), true, true, c.x, c.y, c.z, 5, 0.3, 0.5, 0.3, 0.08);
			}
		}
	}

	/** Personne ne reste pris dans le bois qui pousse. */
	private static void free(SpellContext ctx, State s) {
		WorldTree.Tree tree = s.growth.tree();
		AABB box = new AABB(tree.foot(), tree.foot()).inflate(72, 12, 72).expandTowards(0, tree.height(), 0);
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator())) {
			WorldTree.free(ctx.level(), tree, e);
		}
	}

	private static void draw(SpellContext ctx, State s, int u) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		WorldTree.Tree tree = s.growth.tree();
		Vec3 foot = tree.foot();
		if (s.light != null) {
			float k = Math.min(1, u / 20F) * (float) Math.clamp((WorldTree.GROW - u) / 60.0, 0, 1);
			s.light.shape(s.at, 0.6F + 3.5F * k, 60, 0, 2);
			if (u == WorldTree.GROW) {
				s.light.close();
			}
		}
		if (u < 200 && u % 2 == 0) { // le tronc monte dans un manteau d'étincelles
			double h = tree.height() * 0.92 * Math.min(1, u / 145.0);
			double wide = 3 + 6 * tree.height() / 200.0;
			for (int i = 0; i < 5; i++) {
				double a = u * 0.25 + i * Math.PI * 2 / 5;
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, i % 2 == 0 ? SAP : GOLD, 2.2F), true, true, foot.x + Math.cos(a) * wide, foot.y + h, foot.z + Math.sin(a) * wide, 1, 0.4, 1, 0.4, 0.05);
			}
			if (u % 20 == 0) {
				SpellFx.sound(level, foot.add(0, Math.min(h, 24), 0), "block.wood.break", 5F, 0.4F + 0.002F * u);
			}
		}
		if (u > 60 && u % 2 == 0 && u <= s.blessing) { // pétales qui tombent de la couronne, et lumière qui sort du sol
			for (int i = 0; i < 4; i++) {
				double a = r.nextDouble() * Math.PI * 2;
				double d = 6 + 50 * Math.sqrt(r.nextDouble()) * tree.height() / 200.0;
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, i % 2 == 0 ? GREEN : GOLD, 1.6F), true, true, foot.x + Math.cos(a) * d, foot.y + 8 + 24 * r.nextDouble(), foot.z + Math.sin(a) * d, 1, 0.5, 0.5, 0.5, 0.02);
			}
		}
		if (u % 40 == 0 && u > 0 && u < s.blessing) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, SAP, 1F), true, true, s.at.x, s.at.y + 0.3, s.at.z, 0, s.radius, 0, 0, 1);
		}
		if (u == s.blessing && s.ring != null) {
			s.ring.close(20);
		}
	}

	// ---------- Le sol ----------

	/** Une part des cultures trouvées par tick : chacune y passe tous les {@link #ROUND} ticks. */
	private static void fertilize(SpellContext ctx, State s) {
		LongArrayList crops = s.cleansing.crops;
		if (crops.isEmpty()) {
			return;
		}
		ServerLevel level = ctx.level();
		RandomSource random = level.getRandom();
		long deadline = System.nanoTime() + 3_000_000L;
		for (int n = 0; n <= crops.size() / ROUND && System.nanoTime() < deadline; n++) {
			BlockPos p = BlockPos.of(crops.getLong(s.crop++ % crops.size()));
			if (!level.isLoaded(p)) {
				continue;
			}
			BlockState state = level.getBlockState(p);
			if (planted(state) && !Wards.protects(level, p) && state.getBlock() instanceof BonemealableBlock plant && plant.isValidBonemealTarget(level, p, state, BonemealSource.INTERACTION)) {
				if (plant.isBonemealSuccess(level, random, p, state, BonemealSource.INTERACTION)) {
					plant.performBonemeal(level, random, p, state, BonemealSource.INTERACTION);
				}
				if (n < 8) {
					level.sendParticles(SoftParticles.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0);
				}
			}
		}
	}

	/** Ce que quelqu'un a planté : cultures et pousses d'arbre. Ni l'herbe, ni la mousse, ni les fleurs. */
	private static boolean planted(BlockState state) {
		return state.is(BlockTags.CROPS) || state.is(BlockTags.SAPLINGS) || state.is(Blocks.COCOA) || state.is(Blocks.SWEET_BERRY_BUSH);
	}

	private static boolean wanted(BlockState state) {
		return state.is(BlockTags.FIRE) || state.is(Blocks.FROSTED_ICE) || planted(state);
	}

	/**
	 * Parcourt la zone derrière l'onde, un tronçon après l'autre, du pied de l'arbre vers le bord : éteint les feux, fait fondre le givre et
	 * note les cultures. Une section qui n'a rien de tout cela est sautée d'un coup.
	 */
	private static final class Cleansing implements BulkEdits.Job {
		final LongArrayList crops = new LongArrayList();
		private final BulkEdits.Writer writer;
		private final ServerLevel level;
		private final Vec3 at;
		private final long start;
		/** Distance au centre, x, z. */
		private final List<double[]> chunks = new ArrayList<>();
		private int next;

		Cleansing(ServerPlayer caster, Vec3 at) {
			this.writer = new BulkEdits.Writer(caster);
			this.level = caster.level();
			this.at = at;
			this.start = level.getGameTime();
			for (int cx = (int) Math.floor(at.x - RADIUS) >> 4; cx <= (int) Math.floor(at.x + RADIUS) >> 4; cx++) {
				for (int cz = (int) Math.floor(at.z - RADIUS) >> 4; cz <= (int) Math.floor(at.z + RADIUS) >> 4; cz++) {
					double d = Math.hypot((cx << 4) + 8 - at.x, (cz << 4) + 8 - at.z);
					if (d <= RADIUS + 12) {
						chunks.add(new double[] { d, cx, cz });
					}
				}
			}
			chunks.sort((a, b) -> Double.compare(a[0], b[0]));
		}

		@Override
		public boolean step(long deadline) {
			double front = (level.getGameTime() - start) * WAVE;
			while (next < chunks.size() && chunks.get(next)[0] <= front) {
				double[] c = chunks.get(next++);
				clean((int) c[1], (int) c[2]);
				if (System.nanoTime() >= deadline) {
					return false;
				}
			}
			return next >= chunks.size();
		}

		private void clean(int cx, int cz) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
			if (chunk == null || !writer.allowed((cx << 4) + 8, (cz << 4) + 8)) {
				return;
			}
			LevelChunkSection[] sections = chunk.getSections();
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			for (int i = 0; i < sections.length; i++) {
				int by = level.getSectionYFromSectionIndex(i) << 4;
				if (sections[i].hasOnlyAir() || Math.abs(by + 8 - at.y) > RADIUS + 8 || !sections[i].maybeHas(WorldTreeSpell::wanted)) {
					continue;
				}
				for (int k = 0; k < 4096; k++) {
					BlockState state = sections[i].getBlockState(k & 15, k >> 8, k >> 4 & 15);
					if (state.isAir() || !wanted(state)) {
						continue;
					}
					m.set((cx << 4) + (k & 15), by + (k >> 8), (cz << 4) + (k >> 4 & 15));
					if (at.distanceToSqr(m.getX() + 0.5, m.getY() + 0.5, m.getZ() + 0.5) > RADIUS * RADIUS) {
						continue;
					}
					if (!planted(state)) {
						writer.set(m, (state.is(Blocks.FROSTED_ICE) ? Blocks.WATER : Blocks.AIR).defaultBlockState());
					} else if (crops.size() < MOST_CROPS) {
						crops.add(m.asLong());
					}
				}
			}
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		if (ctx.state() instanceof State s && reason != EndReason.RELEASED) {
			s.music.stop(ctx.level());
		}
	}
}
