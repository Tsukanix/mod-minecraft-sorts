package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.BulkEdits;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.Wards;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tranche-horizon (docs/FICHES-SORTS.md, n° 25) — SEQUENCE, tier 4, acier.
 *
 * <p>Le lanceur s'immobilise et dégaine une lame de lumière. Clic gauche : coupe haute (on s'accroupit) ou basse (on saute).
 * Une ligne rouge annonce la hauteur pendant une seconde, puis une seule coupe parcourt tout l'horizon et retire une tranche
 * d'un bloc à ce qui dépasse du sol. Une Égide abrite tout ce qui est derrière elle.
 */
public class HorizonCutSpell extends Spell {
	/** La hauteur est fixée et le sort payé ; la coupe part ; elle est au bout ; son bruit arrive ; le lanceur a rengainé. */
	static final int LOCK = 40;
	static final int CUT = 60;
	static final int FAR = 70;
	static final int THUNDER = 80;
	static final int END = 110;
	static final double RANGE = 96;
	private static final SpellStats STATS = new SpellStats(85, 85, 0, 600, 0, 0, CUT, 0, RANGE);
	/** Moitié du secteur, en degrés. */
	static final double HALF = 70;
	private static final float DAMAGE = 70;
	private static final double FULL = 24;
	private static final double LEAST = 0.3;
	static final double LOW = 0.8;
	static final double HIGH = 1.75;
	private static final int RED = 0xFF2D3F;
	private static final int PETAL = 0xC8D3E6;
	/** Arcs de l'annonce : distance, nombre de segments. */
	private static final int[][] ARCS = { { 6, 5 }, { 16, 7 }, { 32, 9 }, { 60, 11 } };
	private static final int FRONT = 14;
	private static final int DEBRIS = 40;

	public HorizonCutSpell() {
		super(Arcanum.id("horizon_cut"));
		Slice.warm(); // la liste des colonnes se trie au démarrage, pas au premier lancement
	}

	@Override
	public CastMode mode() {
		return CastMode.SEQUENCE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** Relâché avant que la hauteur soit fixée : le bâton récupère son lancement. */
	@Override
	public boolean refundsUnused() {
		return true;
	}

	@Override
	public boolean exposed(SpellContext ctx) {
		return ctx.activeTicks() < CUT;
	}

	private static final class State {
		boolean high = true;
		Vec3 from;
		float yaw;
		FxModel blade;
		FxModel mark;
		final List<FxModel> arcs = new ArrayList<>();
		final List<Double> reach = new ArrayList<>();
		final FxModel[] front = new FxModel[FRONT];
		/** La nappe de lumière que la coupe laisse derrière elle, vue d'en haut et de loin. */
		FxModel sheet;
		/** Le secteur menacé, en rouge, pendant l'annonce. */
		FxModel danger;
		final Set<LivingEntity> met = new HashSet<>();
		Slice slice;
		int thrown;
		boolean planted;
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.HORIZON_RISE, SpellMusic.HORIZON_CUT);

		double height() {
			return high ? HIGH : LOW;
		}
	}

	// ---------- Dégainé ----------

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ctx.useControls();
		ServerPlayer p = ctx.caster();
		s.from = p.position();
		s.yaw = p.getYRot();
		s.blade = model(ctx, "horizon_blade", SpellFx.hand(p, 0.8, 0.3, 0.45), blade(p, 0), 2);
		s.mark = model(ctx, "horizon_line", s.from, new Matrix4f().scale(0.05F), 2);
		SpellFx.plant(p, true);
		s.planted = true;
		s.music.start(ctx.level(), p, 96);
		tell(p, s);
	}

	private static FxModel model(SpellContext ctx, String name, Vec3 at, Matrix4f pose, int blend) {
		FxModel m = ctx.fx().model(name, at, pose, 0xFFFFFF, 10F);
		return m == null ? null : m.everyTick().interpolation(blend);
	}

	private static void tell(ServerPlayer p, State s) {
		p.sendSystemMessage(Component.translatable("message.arcanum.horizon_cut." + (s.high ? "high" : "low")), true);
	}

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (ctx.activeTicks() < LOCK) {
			s.high = !s.high;
			tell(ctx.caster(), s);
			SpellFx.sound(ctx.level(), ctx.caster().position(), "block.amethyst_block.hit", 1F, s.high ? 1.5F : 0.8F);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		if (ctx.activeTicks() < LOCK) {
			ctx.cancel();
		} else {
			ctx.keepAlive();
		}
	}

	/** La lame sort du bâton vers la gauche ({@code k} de 0 à 1), à plat devant le lanceur. */
	private static Matrix4f blade(ServerPlayer p, float k) {
		return new Matrix4f().rotateY(-(float) Math.toRadians(p.getYRot())).rotateY(0.5F).translate(1.1F * k, 0, 0).scale(Math.max(0.02F, 0.75F * k), 0.75F, 0.75F);
	}

	private static Vec3 dir(double yaw) {
		return Vec3.directionFromRotation(0, (float) yaw);
	}

	/** Une ligne mince, large de {@code w} blocs, face au centre ; sa bande à plat, {@code deep} blocs, se voit d'en haut. */
	private static Matrix4f line(double yaw, double w, float tall, float deep) {
		return new Matrix4f().rotateY(-(float) Math.toRadians(yaw)).scale((float) (w / 3), tall, deep);
	}

	/** Profondeur de la bande à plat à {@code r} blocs du lanceur : fine tout près, large au loin. */
	private static float deep(double r) {
		return 0.5F + 0.045F * (float) r;
	}

	private static Vec3 onGround(ServerLevel level, State s, double yaw, double r) {
		return SpellFx.ground(level, s.from.add(dir(yaw).scale(r)), 6, 12).add(0, s.height(), 0);
	}

	private static void draw(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		ServerPlayer p = ctx.caster();
		s.yaw = p.getYRot();
		if (s.blade != null) {
			s.blade.moveTo(SpellFx.hand(p, 0.8, 0.3, 0.45)).pose(blade(p, Math.min(1, t / (float) LOCK)));
		}
		if (s.mark != null) { // le lanceur, et ceux qui le voient, savent quelle hauteur il prépare
			s.mark.moveTo(onGround(level, s, s.yaw, 3.5)).pose(line(s.yaw, 0.5 + 3.5 * t / LOCK, 0.35F, 0.3F));
		}
		if (t == 8 || t == 22 || t == 34) {
			SpellFx.sound(level, s.from, "entity.warden.heartbeat", 2F, 0.8F);
		}
		if (t % 4 == 0) {
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, PETAL, 0.8F), s.from.x + Math.cos(a) * 2.2, s.from.y + 0.2, s.from.z + Math.sin(a) * 2.2, 0, 0, 1, 0, 0.06);
		}
	}

	// ---------- Annonce ----------

	private static void lock(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ctx.fx().allowUpTo(64); // 32 segments d'annonce, 14 de lame, les nappes : au plafond normal, la dernière manquerait
		s.from = ctx.caster().position();
		if (s.mark != null) {
			s.mark.close(3);
		}
		for (int[] arc : ARCS) {
			double step = 2 * HALF / arc[1];
			double w = 2 * arc[0] * Math.tan(Math.toRadians(step / 2)) * 1.02;
			for (int i = 0; i < arc[1]; i++) {
				double yaw = s.yaw - HALF + (i + 0.5) * step;
				Vec3 at = onGround(level, s, yaw, arc[0]);
				if (!level.isLoaded(BlockPos.containing(at))) {
					continue;
				}
				float tall = 0.6F + arc[0] * 0.03F;
				float deep = deep(arc[0]);
				FxModel m = ctx.fx().model("horizon_line", at, line(yaw, 0.1, tall, deep), RED, 10F);
				if (m != null) {
					m.interpolation(5).pose(line(yaw, w, tall, deep));
					s.arcs.add(m);
					s.reach.add((double) arc[0]);
				}
			}
		}
		s.danger = ctx.fx().model("horizon_danger", s.from.add(0, s.height() - 0.12, 0), sheet(s.yaw, 1), 0xFFFFFF, 10F);
		if (s.danger != null) {
			s.danger.everyTick().interpolation(8).pose(sheet(s.yaw, RANGE));
		}
		s.slice = new Slice(ctx.caster(), s.from, s.yaw, s.high);
		SpellFx.sound(level, s.from, "block.note_block.bell", 3F, 0.6F);
		SpellFx.sound(level, s.from, "block.beacon.power_select", 2F, 2F);
	}

	/** Chaque adversaire menacé voit la ligne passer sur lui. */
	private static void warn(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		int shown = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.from, s.from).inflate(RANGE, 30, RANGE), ctx::canAffect)) {
			double r = distance(s, e);
			if (r < 0 || shown++ >= 12) {
				continue;
			}
			double y = SpellFx.ground(level, e.position(), 1, 10).y + s.height();
			Vec3 side = dir(yawTo(s, e) + 90);
			for (int i = -2; i <= 2; i++) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, RED, 0.9F), true, true, e.getX() + side.x * i * 0.35, y, e.getZ() + side.z * i * 0.35, 1, 0, 0, 0, 0);
			}
		}
	}

	private static double yawTo(State s, LivingEntity e) {
		return Math.toDegrees(Math.atan2(-(e.getX() - s.from.x), e.getZ() - s.from.z));
	}

	/** Distance au lanceur, ou −1 hors du secteur ou à l'abri derrière une Égide. */
	private static double distance(State s, LivingEntity e) {
		double r = Math.hypot(e.getX() - s.from.x, e.getZ() - s.from.z);
		if (r > RANGE || r > 1 && Math.abs(Mth.wrapDegrees(yawTo(s, e) - s.yaw)) > HALF) {
			return -1;
		}
		return r > Wards.shadow(e.level(), s.from, dir(yawTo(s, e)), RANGE) ? -1 : r;
	}

	// ---------- Coupe ----------

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		int t = ctx.activeTicks();
		if (t < LOCK) {
			draw(ctx, s, t);
			return;
		}
		if (t == LOCK) {
			if (!ctx.spendMana(STATS.manaMin())) {
				ctx.cancel();
				return;
			}
			Combat.launched(ctx);
			ctx.letGo();
			lock(ctx, s);
		}
		if (t < CUT) {
			if (t % 3 == 0) {
				warn(ctx, s);
			}
			if (t == CUT - 4) {
				ScreenFx.veil(level, s.from, RANGE, 0.45F, 0x8C9096, 12);
				SpellFx.sound(level, s.from, "block.amethyst_block.chime", 4F, 2F);
			}
			return;
		}
		if (t == CUT) {
			s.music.finish(level);
			begin(ctx, s);
		}
		if (t <= FAR) {
			sweep(ctx, s, t);
		}
		if (s.sheet != null && t == FAR + 3) {
			s.sheet.swap("horizon_sheet_b");
		}
		if (s.sheet != null && t == FAR + 7) {
			s.sheet.swap("horizon_sheet_c");
		}
		if (s.sheet != null && t == FAR + 11) {
			s.sheet.close(1);
		}
		if (t == FAR + 8) {
			// Ils pâlissent d'un seul tenant : en rétrécissant, chaque segment devenait un petit tiret isolé.
			for (FxModel m : s.front) {
				if (m != null) {
					m.swap("horizon_fade_b").fade(4, "horizon_fade_c");
				}
			}
			for (FxModel m : s.arcs) {
				m.swap("horizon_fade_b").fade(5, "horizon_fade_c");
			}
		}
		if (t >= FAR && s.slice != null) {
			crumble(ctx, s);
		}
		if (t == THUNDER) {
			ScreenFx.shake(level, s.from, RANGE + 20, 1.2F, 16);
			for (ServerPlayer p : level.players()) {
				if (p.distanceToSqr(s.from) < 130 * 130) {
					SpellFx.sound(level, p.position(), "entity.lightning_bolt.thunder", 0.8F, 0.5F);
					SpellFx.sound(level, p.position(), "block.deepslate.break", 1.5F, 0.5F);
				}
			}
			if (s.blade != null) {
				s.blade.close(12);
			}
		}
		if (t >= END) {
			ctx.end();
		}
	}

	private static void begin(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		if (s.blade != null) { // un seul geste, de gauche à droite
			s.blade.interpolation(4).pose(new Matrix4f().rotateY(-(float) Math.toRadians(s.yaw)).rotateY(-2.2F).translate(1.1F, 0, 0).scale(0.9F, 0.75F, 0.75F));
		}
		for (int i = 0; i < FRONT; i++) {
			s.front[i] = model(ctx, "horizon_front", s.from.add(0, s.height(), 0), line(s.yaw, 0.1, 0.3F, 0.3F), 1);
		}
		if (s.danger != null) {
			s.danger.fade(4); // le rouge laisse la place à la lame
		}
		s.sheet = model(ctx, "horizon_sheet_a", s.from.add(0, s.height() - 0.08, 0), sheet(s.yaw, 1), 1);
		p.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		BulkEdits.submit(s.slice);
		ScreenFx.flash(ctx.level(), s.from, RANGE, 0.35F, 0xFFFFFF);
		SpellFx.sound(ctx.level(), s.from, "entity.player.attack.sweep", 3F, 0.5F);
	}

	/** Le bas de l'image est l'avant ; le jeu retourne les objets affichés, d'où le demi-tour (sinon elle s'ouvre dans le dos). */
	private static Matrix4f sheet(float yaw, double r) {
		return new Matrix4f().rotateY((float) Math.PI - (float) Math.toRadians(yaw)).scale((float) (r * 2 / 3));
	}

	private static double front(int t) {
		return RANGE * (t - CUT) / (FAR - CUT);
	}

	private static void sweep(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		RandomSource random = level.getRandom();
		double r = front(t);
		s.slice.front = r;
		if (s.sheet != null) {
			s.sheet.pose(sheet(s.yaw, Math.max(1, r)));
		}
		double step = 2 * HALF / FRONT;
		for (int i = 0; i < FRONT; i++) {
			double yaw = s.yaw - HALF + (i + 0.5) * step;
			double stop = Math.min(Math.max(1.5, r), Wards.shadow(level, s.from, dir(yaw), RANGE));
			Vec3 at = onGround(level, s, yaw, stop);
			if (s.front[i] != null) {
				s.front[i].moveTo(at).pose(line(yaw, 2 * stop * Math.tan(Math.toRadians(step / 2)) * 1.03, 0.9F + 0.05F * (float) stop, 1.3F * deep(stop)));
			}
			if (stop > 5) { // jamais devant les yeux du lanceur
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.ICE_SHARD, PETAL, 1F), true, true, at.x, at.y, at.z, 6, 0.12 * stop / 2, 0.1, 0.12 * stop / 2, 0.12);
			}
			if (random.nextInt(3) == 0) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFFFFF, 1.2F), true, true, at.x, at.y, at.z, 2, 0.5, 0.05, 0.5, 0.2);
			}
		}
		for (int i = 0; i < s.arcs.size(); i++) {
			if (s.reach.get(i) <= r) {
				s.arcs.get(i).color(0xFFFFFF);
				s.reach.set(i, Double.MAX_VALUE);
			}
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.from, s.from).inflate(RANGE, 40, RANGE), ctx::canAffect)) {
			double d = distance(s, e);
			if (d >= 0 && d <= r + 0.3 && s.met.add(e)) {
				strike(ctx, s, e, d);
			}
		}
	}

	/** Basse : on saute. Haute : on s'accroupit. La coupe suit le sol sous chaque cible. */
	private static void strike(SpellContext ctx, State s, LivingEntity e, double d) {
		double feet = e.getY() - SpellFx.ground(ctx.level(), e.position(), 1, 10).y;
		if (feet > s.height() || feet + e.getBbHeight() < s.height() - 0.2) {
			SpellFx.sound(ctx.level(), e.position(), "entity.player.attack.nodamage", 1F, 1.8F);
			return;
		}
		double k = d <= FULL ? 1 : 1 - (1 - LEAST) * (d - FULL) / (RANGE - FULL);
		ctx.damage(e, (float) (DAMAGE * k));
		Vec3 at = e.position().add(0, Math.min(s.height(), e.getBbHeight() * 0.8), 0);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, 0xFFFFFF, 2F), true, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, RED, 1.2F), true, true, at.x, at.y, at.z, 10, 0.2, 0.05, 0.2, 0.3);
	}

	/** Le bois et les feuilles coupés glissent et tombent ; rien ne reste au sol. */
	private static void crumble(SpellContext ctx, State s) {
		for (int i = 0; i < 6 && s.thrown < DEBRIS && !s.slice.fallen.isEmpty(); i++) {
			Object[] f = s.slice.fallen.poll();
			Vec3 at = Vec3.atCenterOf((BlockPos) f[0]);
			Vec3 out = at.subtract(s.from).multiply(1, 0, 1).normalize();
			ctx.fx().debrisThrown((BlockState) f[1], at, new Vec3(out.z * 0.12 + out.x * 0.08, 0.05, -out.x * 0.12 + out.z * 0.08), 24, 0.95F);
			s.thrown++;
			if (i == 0) {
				SpellFx.sound(ctx.level(), at, "block.wood.break", 1.5F, 0.6F);
			}
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		if (s.planted) {
			SpellFx.plant(ctx.caster(), false);
		}
		if (ctx.activeTicks() < CUT) {
			s.music.stop(ctx.level());
		}
	}

	// ---------- Une tranche d'un bloc ----------

	/** Colonne par colonne, du lanceur vers l'horizon, sans dépasser {@link #front}. Chaque colonne part du sol de sa voisine. */
	static final class Slice implements BulkEdits.Job {
		private static final int R = (int) RANGE;
		private static final int SIDE = 2 * R + 1;
		private static final int[][] COLUMNS = columns();
		private static final int UNKNOWN = Integer.MIN_VALUE;
		private final BulkEdits.Writer writer;
		private final ServerLevel level;
		private final Vec3 from;
		private final Vec3 ahead;
		private final float yaw;
		private final int up;
		private final int[] ground = new int[SIDE * SIDE];
		/** Début de l'ombre d'une Égide, par degré du secteur. */
		private final double[] shadow = new double[(int) (2 * HALF) + 1];
		private final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		private int next;
		double front;
		/** Quelques blocs coupés, à faire tomber en effet : (position, état). */
		final ArrayDeque<Object[]> fallen = new ArrayDeque<>();
		private int wood;

		Slice(ServerPlayer caster, Vec3 from, float yaw, boolean high) {
			this.writer = new BulkEdits.Writer(caster);
			this.level = caster.level();
			this.from = from;
			this.yaw = yaw;
			this.ahead = dir(yaw);
			this.up = high ? 2 : 1;
			Arrays.fill(ground, UNKNOWN);
		}

		static int warm() {
			return COLUMNS.length;
		}

		int changed() {
			return writer.changed();
		}

		private static int[][] columns() {
			List<int[]> list = new ArrayList<>();
			for (int x = -R; x <= R; x++) {
				for (int z = -R; z <= R; z++) {
					if (x * x + z * z <= R * R && x * x + z * z > 2) {
						list.add(new int[] { x, z, x * x + z * z });
					}
				}
			}
			list.sort((a, b) -> Integer.compare(a[2], b[2]));
			return list.toArray(new int[0][]);
		}

		@Override
		public boolean step(long deadline) {
			if (next == 0) {
				for (int i = 0; i < shadow.length; i++) {
					shadow[i] = Wards.shadow(level, from, dir(yaw - HALF + i), RANGE);
				}
			}
			int n = 0;
			while (next < COLUMNS.length && COLUMNS[next][2] <= front * front) {
				column(COLUMNS[next++]);
				if ((++n & 31) == 0 && System.nanoTime() >= deadline) {
					return false;
				}
			}
			return next >= COLUMNS.length;
		}

		private void column(int[] c) {
			double r = Math.sqrt(c[2]);
			double dot = (c[0] * ahead.x + c[1] * ahead.z) / r;
			if (dot < Math.cos(Math.toRadians(HALF + 5))) {
				return;
			}
			int x = (int) Math.floor(from.x) + c[0];
			int z = (int) Math.floor(from.z) + c[1];
			if (!writer.allowed(x, z)) {
				return;
			}
			int px = c[0] - (int) Math.round(c[0] / r);
			int pz = c[1] - (int) Math.round(c[1] / r);
			int near = ground[(px + R) * SIDE + pz + R];
			int y = floor(x, z, near == UNKNOWN ? (int) Math.floor(from.y + 0.01) - 1 : near);
			ground[(c[0] + R) * SIDE + c[1] + R] = y;
			double off = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-c[0], c[1])) - yaw);
			if (Math.abs(off) > HALF || r > shadow[(int) Math.round(off + HALF)]) {
				return;
			}
			cut(x, y + up, z);
		}

		/** Bloc de sol le plus proche de {@code y} : il monte une pente naturelle, une seule marche contre un mur. */
		private int floor(int x, int z, int y) {
			if (solid(x, y, z)) {
				int climb = 0;
				while (climb < 8 && solid(x, y + 1, z) && (climb == 0 || natural(writer.get(m)))) {
					y++;
					climb++;
				}
				return y;
			}
			for (int down = 1; down <= 14; down++) {
				if (solid(x, y - down, z)) {
					return y - down;
				}
			}
			return y;
		}

		private boolean solid(int x, int y, int z) {
			BlockState b = writer.get(m.set(x, y, z));
			return !b.getCollisionShape(level, m).isEmpty() && !b.is(BlockTags.LEAVES) && !b.is(BlockTags.LOGS);
		}

		private static boolean natural(BlockState b) {
			return b.is(BlockTags.DIRT) || b.is(BlockTags.GRASS_BLOCKS) || b.is(BlockTags.SAND) || b.is(BlockTags.BASE_STONE_OVERWORLD) || b.is(BlockTags.BASE_STONE_NETHER)
				|| b.is(BlockTags.TERRACOTTA) || b.is(Blocks.GRAVEL) || b.is(Blocks.SANDSTONE) || b.is(Blocks.SNOW_BLOCK) || b.is(Blocks.END_STONE);
		}

		private void cut(int x, int y, int z) {
			BlockState b = writer.get(m.set(x, y, z));
			if (b.isAir() || !b.getFluidState().isEmpty() || !BulkEdits.Writer.editable(b) || b.is(BlockTags.DOORS) || b.is(BlockTags.BEDS)) {
				return;
			}
			if (!writer.set(m, Blocks.AIR.defaultBlockState())) {
				return;
			}
			if ((b.is(BlockTags.LOGS) || b.is(BlockTags.LEAVES) || b.is(BlockTags.PLANKS)) && wood++ % 5 == 0 && fallen.size() < DEBRIS) {
				fallen.add(new Object[] { new BlockPos(x, y, z), b });
			}
			BlockState over = writer.get(m.set(x, y + 1, z)); // une plante ne flotte pas au-dessus de la coupe
			if (!over.isAir() && over.getCollisionShape(level, m).isEmpty() && over.getFluidState().isEmpty() && over.getBlock().defaultDestroyTime() == 0 && BulkEdits.Writer.editable(over)) {
				writer.set(m, Blocks.AIR.defaultBlockState());
			}
		}
	}
}
