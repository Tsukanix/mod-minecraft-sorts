package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxGlow;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.SpellTiers;
import com.tsukanix.arcanum.summon.Summon;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Domaine du verdict (docs/FICHES-SORTS.md, n° 26) — PRIMED, tier 4, contrôle.
 *
 * <p>Un cercle de {@link #RADIUS} blocs se referme. Dedans, une règle affichée à tous : chaque sort lancé par un adversaire
 * suspend une lame au-dessus de lui, quatre au plus (une créature sans sort : chaque coup qu'elle porte). Au bout de douze
 * secondes, les lames tombent. Trois sceaux tiennent les murs : tous brisés, le domaine s'ouvre sans verdict. Le lanceur n'a
 * plus droit qu'aux sorts de tier 1 et 2.
 */
public class SealedCourtSpell extends Spell {
	static final int CAST = 50;
	static final int AIM = 290;
	static final int VERDICT = 310;
	static final int END = 350;
	private static final SpellStats STATS = SpellStats.primed(90, CAST, 600, 0);
	static final double RADIUS = 20;
	private static final double CEILING = 17;
	private static final float DAMAGE = 20;
	static final int BLADES = 4;
	private static final int BLADES_ALL = 60;
	/** Ticks entre deux lames d'une même victime. */
	private static final int GAP = 3;
	/** Une créature sans sort : au plus une lame par seconde. */
	private static final int BLOW = 20;
	static final int SEALS = 3;
	static final float SEAL_HEALTH = 20;
	private static final int WALLS = 12;
	private static final int PILLARS = 24;
	private static final float WALL = 10;
	private static final double TOP = 11;
	private static final int SILVER = 0xB9A8FF;
	private static final int PALE = 0xECE8FF;
	private static final int NIGHT = 0x120A24;
	private static final int SEAL = 0xE2466B;
	private static final String[] ROMAN = { "0", "I", "II", "III", "IV" };
	/** Domaines fermés en ce moment. */
	private static final List<SpellContext> OPEN = new ArrayList<>();

	public SealedCourtSpell() {
		super(Arcanum.id("sealed_court"));
	}

	/** Branche la règle du domaine pour les coups portés par des créatures. */
	public static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (!OPEN.isEmpty() && source.getEntity() instanceof LivingEntity by && !(by instanceof Player) && !(by instanceof Summon)) {
				for (SpellContext ctx : List.copyOf(OPEN)) {
					State s = ctx.state();
					Accused a = s.accused.get(by);
					if (a != null && ctx.activeTicks() - a.blow >= BLOW) {
						a.blow = ctx.activeTicks();
						hang(ctx, s, by, a);
					}
				}
			}
		});
	}

	@Override
	public CastMode mode() {
		return CastMode.PRIMED;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** Le domaine tient seul : le lanceur s'y bat avec ses petits sorts. */
	@Override
	public boolean combo() {
		return true;
	}

	private static final class Accused {
		int count;
		int blow = -BLOW;
		final FxModel[] blades = new FxModel[BLADES];
		FxModel number;
	}

	private static final class State {
		Vec3 center;
		float yaw;
		boolean closed;
		/** Tick où le domaine s'ouvre sans verdict, ou −1. */
		int brokenAt = -1;
		final Set<LivingEntity> inside = new HashSet<>();
		final Map<LivingEntity, Accused> accused = new LinkedHashMap<>();
		final Set<LivingEntity> struck = new HashSet<>();
		final Summon[] seals = new Summon[SEALS];
		final FxModel[] marks = new FxModel[SEALS];
		/** Une colonne de lumière par sceau : on les voit de tout le domaine. */
		final FxGlow[] beams = new FxGlow[SEALS];
		final List<FxModel> hall = new ArrayList<>();
		final List<Matrix4f> poses = new ArrayList<>();
		int blades;
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.COURT_RISE, CAST, SpellMusic.COURT_MARCH, 4000, SpellMusic.COURT_END);
	}

	/** Le lanceur d'un domaine fermé n'a plus droit aux grands sorts. */
	public static boolean forbids(ServerPlayer p, Spell spell) {
		for (SpellContext ctx : OPEN) {
			if (ctx.caster() == p && SpellTiers.of(spell) > 2) {
				p.sendSystemMessage(Component.translatable("message.arcanum.sealed_court.caster"), true);
				return true;
			}
		}
		return false;
	}

	/** Domaines fermés en ce moment, puis : un sort vient d'être lancé, c'est peut-être une lame de plus. */
	public static int open() {
		return OPEN.size();
	}

	/** Ce joueur vient de frapper : dans un domaine ouvert, c'est une faute. */
	public static void noted(ServerPlayer p) {
		if (OPEN.isEmpty()) {
			return;
		}
		for (SpellContext ctx : List.copyOf(OPEN)) {
			State s = ctx.state();
			Accused a = s.accused.get(p);
			if (a != null) {
				hang(ctx, s, p, a);
			}
		}
	}

	// ---------- Le cercle s'écrit ----------

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ctx.fx().allowUpTo(128);
		ServerPlayer p = ctx.caster();
		s.center = SpellFx.ground(ctx.level(), p.position(), 1, 6);
		s.yaw = p.getYRot();
		Danger.disc(ctx.level(), s.center, RADIUS, CAST, p);
		s.music.start(ctx.level(), p, 48);
		SpellFx.sound(ctx.level(), s.center, "block.trial_spawner.about_to_spawn_item", 1.5F, 0.5F);
	}

	private static void write(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		for (int i = 0; i < 3; i++) { // trois plumes de lumière tracent le cercle
			double a = Math.toRadians(s.yaw) + i * Math.PI * 2 / 3 + t * Math.PI * 2 / 3 / CAST;
			Vec3 at = SpellFx.ground(level, s.center.add(Math.cos(a) * RADIUS, 0, Math.sin(a) * RADIUS), 5, 8);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, SILVER, 1.6F), true, true, at.x, at.y + 0.3, at.z, 3, 0.1, 0.2, 0.1, 0.01);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.RUNE, PALE, 1.4F), true, true, at.x, at.y + 0.2, at.z, 0, 0, 1, 0, 0.12);
		}
		if (t % 10 == 0) {
			SpellFx.sound(level, s.center, "block.deepslate_tiles.step", 2F, 0.5F);
			ScreenFx.vignette(level, s.center, RADIUS, 0.2F + 0.3F * t / CAST, NIGHT, 14);
		}
	}

	// ---------- Il se ferme ----------

	private static double flat(State s, LivingEntity e) {
		return Math.hypot(e.getX() - s.center.x, e.getZ() - s.center.z);
	}

	private static boolean within(State s, LivingEntity e, double more) {
		return flat(s, e) <= RADIUS + more && e.getY() > s.center.y - 8 - more && e.getY() < s.center.y + CEILING + more;
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		if (!within(s, ctx.caster(), 0)) {
			ctx.cancel(); // il est sorti de son propre cercle
			return;
		}
		ctx.keepAlive();
		s.closed = true;
		OPEN.add(ctx);
		AABB box = new AABB(s.center, s.center).inflate(RADIUS + 1, CEILING, RADIUS + 1);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator() && !(e instanceof Summon) && within(s, e, 0))) {
			s.inside.add(e);
			if (ctx.canAffect(e)) {
				s.accused.put(e, new Accused());
			}
		}
		for (LivingEntity e : s.inside) {
			if (e instanceof ServerPlayer p) {
				p.sendSystemMessage(Component.translatable(s.accused.containsKey(e) ? "message.arcanum.sealed_court.rule" : "message.arcanum.sealed_court.ally"), true);
			}
		}
		hall(ctx, s);
		seals(ctx, s);
		ScreenFx.flash(level, s.center, RADIUS + 6, 0.4F, PALE);
		ScreenFx.shake(level, s.center, RADIUS + 10, 1F, 14);
		SpellFx.sound(level, s.center, "block.vault.close_shutter", 3F, 0.5F);
		SpellFx.sound(level, s.center, "block.iron_door.close", 2.5F, 0.5F);
	}

	private static Vec3 out(State s, double turn) {
		double a = Math.toRadians(s.yaw) + turn * Math.PI * 2;
		return new Vec3(-Math.sin(a), 0, Math.cos(a));
	}

	/** Murs de nuit, voûte et colonnes : tout part du sol, monte et redescend ensemble. Le vrai sol reste visible. */
	private static void hall(SpellContext ctx, State s) {
		double r = RADIUS + 0.9;
		float w = (float) (2 * r * Math.tan(Math.PI / WALLS) / 3) * 1.01F;
		double slope = Math.atan2(r - TOP, CEILING + 1 - WALL);
		float roof = (float) (Math.hypot(r - TOP, CEILING + 1 - WALL) / 3);
		for (int i = 0; i < WALLS; i++) {
			Vec3 o = out(s, (i + 0.5) / WALLS);
			float turn = (float) Math.atan2(-o.x, -o.z);
			raise(ctx, s, "court_wall", s.center.add(o.scale(r)).add(0, -0.6, 0), new Matrix4f().rotateY(turn).translate(0, WALL / 2 + 0.3F, 0).scale(w, (WALL + 0.6F) / 3, 1));
			raise(ctx, s, "court_roof", s.center.add(o.scale(r)), new Matrix4f().translate(0, WALL, 0).rotateY(turn).rotateX((float) slope).translate(0, 1.5F * roof, 0).scale(w, roof, 1));
		}
		raise(ctx, s, "court_sky", s.center, new Matrix4f().translate(0, (float) CEILING + 1, 0).scale((float) (TOP * 2 / 3 * 1.05)));
		for (int i = 0; i < PILLARS; i++) {
			Vec3 o = out(s, i / (double) PILLARS);
			Vec3 at = SpellFx.ground(ctx.level(), s.center.add(o.scale(RADIUS + 0.2)), 3, 3);
			raise(ctx, s, "court_pillar", at, new Matrix4f().rotateY((float) Math.atan2(-o.x, -o.z)).translate(0, WALL / 2, 0).scale(1.5F, WALL / 3, 1.5F));
		}
	}

	private static void raise(SpellContext ctx, State s, String model, Vec3 at, Matrix4f pose) {
		FxModel m = ctx.fx().model(model, at, new Matrix4f().scale(1, 0.02F, 1).mul(pose), 0xFFFFFF, 6F);
		if (m != null) {
			m.interpolation(10).pose(pose);
			s.hall.add(m);
			s.poses.add(pose);
		}
	}

	private static void seals(SpellContext ctx, State s) {
		for (int i = 0; i < SEALS; i++) {
			Vec3 o = out(s, (i + 0.5) / SEALS);
			Vec3 at = SpellFx.ground(ctx.level(), s.center.add(o.scale(RADIUS - 1.6)), 4, 6);
			int n = i;
			Summon seal = new Summon(Summon.SEAL, ctx.level()).setup(ctx, SEAL_HEALTH, 1, i, SEAL, 0).onBroken(m -> shatter(ctx, s, n)).onWounded(d -> crack(ctx, s, n));
			seal.snapTo(at.x, at.y + 0.3, at.z, 0, 0);
			ctx.level().addFreshEntity(seal);
			s.seals[i] = seal;
			s.beams[i] = ctx.fx().glow(at, 0.9F, (float) CEILING - 1, 0, 0x90000000 | SEAL, 6F);
			s.marks[i] = ctx.fx().model("court_seal", at.add(0, 1.6, 0), seal(o, 0.05F, 0), 0xFFFFFF, 4F);
			if (s.marks[i] != null) {
				s.marks[i].glow(SEAL).interpolation(10).pose(seal(o, 1, 0)); // contour visible à travers les murs et les reliefs
			}
		}
	}

	private static Matrix4f seal(Vec3 o, float k, float roll) {
		return new Matrix4f().rotateY((float) Math.atan2(-o.x, -o.z)).rotateZ(roll).scale(1.3F * k);
	}

	private static void unlight(State s, int i) {
		if (s.beams[i] != null) {
			s.beams[i].close();
			s.beams[i] = null;
		}
	}

	private static void crack(SpellContext ctx, State s, int i) {
		if (s.seals[i] == null) {
			return; // ce coup vient de le briser
		}
		Vec3 at = s.seals[i].position().add(0, 1.3, 0);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.ICE_SHARD, SEAL, 1F), true, true, at.x, at.y, at.z, 8, 0.5, 0.6, 0.5, 0.1);
		SpellFx.sound(ctx.level(), at, "block.glass.hit", 2F, 0.6F);
	}

	private static void shatter(SpellContext ctx, State s, int i) {
		Vec3 at = s.seals[i].position().add(0, 1.3, 0);
		s.seals[i] = null;
		if (s.marks[i] != null) {
			s.marks[i].close(5);
			s.marks[i] = null;
		}
		unlight(s, i);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.ICE_SHARD, SEAL, 1.6F), true, true, at.x, at.y, at.z, 30, 0.6, 0.8, 0.6, 0.25);
		SpellFx.sound(ctx.level(), at, "block.glass.break", 3F, 0.5F);
		int left = 0;
		for (Summon seal : s.seals) {
			left += seal == null ? 0 : 1;
		}
		for (LivingEntity e : s.inside) {
			if (e instanceof ServerPlayer p) {
				p.sendSystemMessage(left == 0 ? Component.translatable("message.arcanum.sealed_court.open") : Component.translatable("message.arcanum.sealed_court.seals", left), true);
			}
		}
		if (left == 0 && ctx.activeTicks() < VERDICT) {
			s.brokenAt = ctx.activeTicks();
			OPEN.remove(ctx);
			s.accused.values().forEach(SealedCourtSpell::clear);
			s.accused.clear();
			dissolve(ctx, s);
			s.music.finish(ctx.level());
		}
	}

	// ---------- La règle ----------

	private static void hang(SpellContext ctx, State s, LivingEntity e, Accused a) {
		if (a.count >= BLADES || s.blades >= BLADES_ALL || ctx.activeTicks() >= VERDICT) {
			return;
		}
		int i = a.count++;
		s.blades++;
		a.blades[i] = ctx.fx().model("court_blade", above(e, i, a.count), new Matrix4f().scale(0.05F), 0xFFFFFF, 4F);
		if (a.blades[i] != null) {
			a.blades[i].everyTick().interpolation(6).pose(new Matrix4f().rotateY(i * 0.8F));
		}
		if (a.number != null) {
			a.number.close(1);
		}
		a.number = ctx.fx().model("court_number_" + a.count, number(e), new Matrix4f().scale(0.55F), 0xFFFFFF, 3F);
		if (a.number != null) {
			a.number.faceViewer().everyTick();
		}
		if (e instanceof ServerPlayer p) {
			p.sendSystemMessage(Component.translatable("message.arcanum.sealed_court.blades", ROMAN[a.count], ROMAN[BLADES]), true);
		}
		SpellFx.sound(ctx.level(), e.position(), "block.anvil.land", 0.7F, 0.6F + 0.12F * i);
		SpellFx.sound(ctx.level(), e.position(), "block.wood.hit", 2.5F, 0.5F);
	}

	private static Vec3 above(LivingEntity e, int i, int count) {
		double a = i * Math.PI / 2 + 0.6;
		return e.position().add(Math.cos(a) * 0.55, e.getBbHeight() + 1.9, Math.sin(a) * 0.55);
	}

	private static Vec3 number(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() + 0.75, 0);
	}

	private static void clear(Accused a) {
		for (FxModel m : a.blades) {
			if (m != null) {
				m.close(6);
			}
		}
		if (a.number != null) {
			a.number.close(6);
		}
	}

	// ---------- Temps ----------

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		s.music.tick(ctx.level());
		if (!s.closed) {
			write(ctx, s, t);
			return;
		}
		if (s.brokenAt >= 0) {
			if (t >= s.brokenAt + 30) {
				ctx.end();
			}
			return;
		}
		s.accused.entrySet().removeIf(x -> {
			boolean gone = !x.getKey().isAlive() || x.getKey().isRemoved() || x.getKey().level() != ctx.level();
			if (gone) {
				clear(x.getValue());
				s.inside.remove(x.getKey());
			}
			return gone;
		});
		if (t < VERDICT) {
			hold(ctx, s);
			tend(ctx, s, t);
		}
		follow(ctx, s, t);
		if (t == AIM) {
			for (LivingEntity e : s.inside) {
				SpellFx.sound(ctx.level(), e.position(), "block.bell.resonate", 1F, 0.6F);
			}
			ScreenFx.vignette(ctx.level(), s.center, RADIUS + 2, 0.6F, SEAL, 24);
		}
		if (t >= VERDICT && t < VERDICT + GAP * BLADES && (t - VERDICT) % GAP == 0) {
			fall(ctx, s, (t - VERDICT) / GAP);
		}
		if (t == VERDICT + GAP * BLADES + 4) {
			OPEN.remove(ctx);
			s.accused.values().forEach(SealedCourtSpell::clear);
			dissolve(ctx, s);
			s.music.finish(ctx.level());
		}
		if (t >= END) {
			ctx.end();
		}
	}

	/** Personne ne sort, personne n'entre. Les boss des raids sont trop lourds pour être tenus. */
	private static void hold(SpellContext ctx, State s) {
		for (LivingEntity e : s.inside) {
			if (!e.isAlive() || e.isRemoved() || e.level() != ctx.level() || e.isSpectator() || CombatRules.boss(e)) {
				continue;
			}
			double r = flat(s, e);
			double high = e.getY() - s.center.y;
			if (r <= RADIUS - 0.5 && high < CEILING - 2) {
				continue;
			}
			Vec3 in = new Vec3(s.center.x - e.getX(), 0, s.center.z - e.getZ()).normalize();
			if (r > RADIUS + 0.4 || high > CEILING) {
				double keep = Math.min(r, RADIUS - 1);
				Vec3 back = place(ctx, s, e, in, keep);
				if (back != null) {
					e.teleportTo(back.x, back.y, back.z);
				}
			}
			SpellFx.motion(e, in.scale(r > RADIUS - 0.5 ? 0.25 : 0).add(0, high >= CEILING - 2 ? -0.2 : Math.min(0.1, e.getDeltaMovement().y), 0));
			if (ctx.activeTicks() % 5 == 0) {
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.WARD_CELL, SILVER, 1.4F), true, true, e.getX() - in.x, e.getY() + 1, e.getZ() - in.z, 4, 0.4, 0.6, 0.4, 0);
				SpellFx.sound(ctx.level(), e.position(), "block.amethyst_block.hit", 1F, 0.5F);
			}
		}
		for (ServerPlayer p : ctx.level().players()) {
			if (!s.inside.contains(p) && !p.isSpectator() && p.isAlive() && within(s, p, 1.2)) {
				Vec3 o = new Vec3(p.getX() - s.center.x, 0, p.getZ() - s.center.z);
				if (o.length() < RADIUS - 2) {
					s.inside.add(p); // réapparu ou téléporté au milieu : il est dedans
					if (ctx.canAffect(p)) {
						s.accused.put(p, new Accused());
					}
				} else {
					SpellFx.motion(p, o.normalize().scale(0.4).add(0, 0.1, 0));
				}
			}
		}
	}

	/**
	 * Où ramener celui qui est sorti : à sa hauteur, sinon un peu plus bas ou plus haut, sinon plus près du centre ; toujours là où son corps
	 * tient, jamais dans un mur ni sur un toit. null si rien ne convient : il est seulement repoussé.
	 */
	private static Vec3 place(SpellContext ctx, State s, LivingEntity e, Vec3 in, double keep) {
		double y = Math.min(e.getY(), s.center.y + CEILING - 2);
		for (double r = keep; r >= 0; r -= 2) {
			Vec3 at = s.center.subtract(in.scale(r));
			for (int i = 0; i <= 8; i++) {
				double dy = (i + 1) / 2 * (i % 2 == 0 ? 1 : -1); // 0, −1, +1, −2, +2…
				Vec3 to = new Vec3(at.x, y + dy, at.z);
				if (ctx.level().noCollision(e, e.getBoundingBox().move(to.subtract(e.position())))) {
					return to;
				}
			}
		}
		return null;
	}

	private static void tend(SpellContext ctx, State s, int t) {
		for (int i = 0; i < SEALS; i++) {
			if (s.seals[i] == null) {
				continue;
			}
			s.seals[i].carry(s.seals[i].position());
			if (s.marks[i] != null && t % 4 == 0) {
				float worn = 0.75F + 0.25F * s.seals[i].getHealth() / SEAL_HEALTH;
				s.marks[i].interpolation(4).pose(seal(out(s, (i + 0.5) / SEALS), t < CAST + 10 ? 1 : worn, 0.06F * (float) Math.sin(t * 0.1)));
			}
			if (t % 6 == 0) {
				Vec3 at = s.seals[i].position();
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, SEAL, 1F), true, true, at.x, at.y + 1.3, at.z, 2, 0.6, 0.8, 0.6, 0.01);
			}
		}
		if (t % 40 == 0) {
			ScreenFx.vignette(ctx.level(), s.center, RADIUS, 0.25F, NIGHT, 44);
			SpellFx.sound(ctx.level(), s.center, "block.deepslate_tiles.step", 2F, 0.6F);
		}
	}

	private static void follow(SpellContext ctx, State s, int t) {
		s.accused.forEach((e, a) -> {
			for (int i = 0; i < a.count; i++) {
				FxModel m = a.blades[i];
				if (m == null) {
					continue;
				}
				int drop = t - (VERDICT + GAP * i) + 3;
				Vec3 at = above(e, i, a.count);
				if (t < AIM) {
					m.moveTo(at.add(0, 0.06 * Math.sin(t * 0.12 + i * 1.6), 0));
				} else if (drop < 0) { // elles se rapprochent et visent
					m.moveTo(at.add(0, 0.8 * Math.min(1, (t - AIM) / 12.0), 0));
				} else if (drop <= 3) {
					m.moveTo(at.add(0, 0.8 - 1.2 * drop, 0));
				}
			}
			if (a.number != null) {
				a.number.moveTo(number(e));
			}
		});
	}

	private static void fall(SpellContext ctx, State s, int i) {
		ServerLevel level = ctx.level();
		for (Map.Entry<LivingEntity, Accused> x : Map.copyOf(s.accused).entrySet()) {
			LivingEntity e = x.getKey();
			if (i >= x.getValue().count || !ctx.canAffect(e) || !within(s, e, 8)) {
				continue;
			}
			SpellFx.again(e, s.struck);
			ctx.damage(e, DAMAGE);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, PALE, 1.8F), true, true, e.getX(), e.getY() + 1, e.getZ(), 1, 0, 0, 0, 0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.ICE_SHARD, SILVER, 1.2F), true, true, e.getX(), e.getY() + 1, e.getZ(), 12, 0.3, 0.6, 0.3, 0.2);
			SpellFx.sound(level, e.position(), "item.trident.hit_ground", 2F, 0.6F + 0.1F * i);
			SpellFx.sound(level, e.position(), "block.glass.break", 1.4F, 0.8F);
			ScreenFx.shake(level, e.position(), 10, 0.8F, 5);
		}
	}

	/** Les murs redescendent. */
	private static void dissolve(SpellContext ctx, State s) {
		for (int i = 0; i < s.hall.size(); i++) {
			s.hall.get(i).interpolation(16).pose(new Matrix4f().scale(1, 0.01F, 1).mul(s.poses.get(i)));
			s.hall.get(i).lifetime(18);
		}
		for (int i = 0; i < SEALS; i++) {
			if (s.marks[i] != null) {
				s.marks[i].close(10);
			}
			unlight(s, i);
			if (s.seals[i] != null) {
				s.seals[i].vanish();
				s.seals[i] = null;
			}
		}
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, PALE, 1.2F), true, true, s.center.x, s.center.y + 4, s.center.z, 80, 9, 4, 9, 0.05);
		SpellFx.sound(ctx.level(), s.center, "block.glass.break", 3F, 0.5F);
		SpellFx.sound(ctx.level(), s.center, "block.vault.open_shutter", 3F, 0.5F);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		OPEN.remove(ctx);
		if (s == null) {
			return;
		}
		for (Summon seal : s.seals) {
			if (seal != null) {
				seal.vanish();
			}
		}
		if (s.brokenAt < 0 && ctx.activeTicks() < VERDICT + GAP * BLADES + 4) {
			s.music.stop(ctx.level());
		}
	}
}
