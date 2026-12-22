package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Rune-piège (docs/FICHES-SORTS.md, n° 6) — TAP, tier 1, contrôle.
 *
 * <p>Le lancement finit tout de suite, la rune vit seule : {@link #ARM} ticks pour s'armer, puis presque invisible jusqu'à
 * {@link #LIFE}. Une créature hostile y entre : déclic, et le sol se referme {@link #CLOSE} ticks plus tard (un coup, clouée,
 * marquée). Un projectile la déclenche à vide ; on peut aussi sauter par-dessus. Deux par lanceur ; la plus vieille disparaît.
 * Elle s'efface si son lanceur meurt, part ou change de monde.
 */
public class SnareRuneSpell extends Spell {
	private static final SpellStats STATS = SpellStats.tap(14, 100, 12);
	static final float DAMAGE = 6;
	static final int ARM = 20;
	static final int LIFE = 600;
	static final int CLOSE = 6;
	static final int ROOT = 40;
	static final int ROOT_ARENA = 24;
	static final int MARKED = 120;
	static final int MAX = 2;
	static final double RADIUS = 1.8;
	/** Au-dessus de cette hauteur, on passe sans la toucher. */
	private static final double HEIGHT = 1.2;
	/** Celle qui l'a déclenchée est encore prise jusqu'à cette distance : on ne s'en sort pas juste en courant. */
	private static final double GRIP = 3.3;
	private static final double HUM = 4;
	private static final double DROP = 6;
	private static final int PALE = 0xF0DFFF;

	private static final List<Rune> RUNES = new ArrayList<>();

	public SnareRuneSpell() {
		super(Arcanum.id("snare_rune"));
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Rune r : List.copyOf(RUNES)) {
				try {
					if (!r.tick()) {
						r.erase();
					}
				} catch (RuntimeException e) {
					Arcanum.LOGGER.error("Rune-piège : exception, rune retirée", e);
					r.erase();
				}
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> clear(handler.player));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> RUNES.clear());
	}

	/** Efface toutes les runes de ce joueur (sortie d'une partie, déconnexion). */
	public static void clear(ServerPlayer owner) {
		for (Rune r : List.copyOf(RUNES)) {
			if (r.owner.getUUID().equals(owner.getUUID())) {
				r.erase();
			}
		}
	}

	/** Runes encore posées par ce joueur. */
	public static int count(ServerPlayer owner) {
		return (int) RUNES.stream().filter(r -> r.owner == owner && r.closing < 0).count();
	}

	@Override
	public CastMode mode() {
		return CastMode.TAP;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		BlockHitResult floor = floor(level, p, ctx.aimHit(STATS.range()));
		if (floor == null) {
			Mana.refund(p, STATS.manaMin());
			p.sendSystemMessage(Component.translatable("message.arcanum.no_rune_floor"), true);
			ctx.cancel();
			return;
		}
		List<Rune> mine = RUNES.stream().filter(r -> r.owner == p && r.closing < 0).toList();
		for (int i = 0; i <= mine.size() - MAX; i++) {
			mine.get(i).erase();
		}
		RUNES.add(new Rune(ctx, floor));
	}

	/** Le dessus d'un bloc : celui qu'on vise, sinon celui qui est sous le point visé. */
	private static BlockHitResult floor(ServerLevel level, ServerPlayer p, HitResult aim) {
		if (aim instanceof BlockHitResult b && aim.getType() == HitResult.Type.BLOCK && b.getDirection() == net.minecraft.core.Direction.UP) {
			return b;
		}
		Vec3 from = aim.getLocation();
		if (aim instanceof BlockHitResult b && aim.getType() == HitResult.Type.BLOCK) {
			from = from.add(new Vec3(b.getDirection().step()).scale(0.3)); // contre un mur : à son pied
		}
		if (!level.isLoaded(BlockPos.containing(from))) {
			return null;
		}
		BlockHitResult down = level.clip(new ClipContext(from, from.add(0, -DROP, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return down.getType() == HitResult.Type.BLOCK && !down.isInside() ? down : null;
	}

	// ---------- La rune ----------

	private static final class Rune {
		final SpellContext ctx;
		final ServerPlayer owner;
		final ServerLevel level;
		final Vec3 at;
		final BlockPos block;
		final FxScope fx;
		final FxModel drawing;
		final FxModel[] jaws = new FxModel[4];
		/** Projectiles déjà vus : une vieille flèche plantée là ne déclenche rien. */
		final Set<Integer> known = new HashSet<>();
		int age;
		int closing = -1;
		LivingEntity prey;
		Vec3 bite;

		Rune(SpellContext ctx, BlockHitResult floor) {
			this.ctx = ctx;
			this.owner = ctx.caster();
			this.level = ctx.level();
			this.at = floor.getLocation();
			this.block = floor.getBlockPos();
			this.fx = new FxScope(level, owner.getUUID());
			this.drawing = fx.model("snare_1", at.add(0, 0.03, 0), new Matrix4f().scale(0.5F, 1F, 0.5F), 0xFFFFFF, 1.5F);
			if (drawing != null) {
				drawing.interpolation(12).pose(new Matrix4f().rotateY(0.6F).scale(1.2F, 1F, 1.2F));
			}
			SpellFx.ownSound(level, at, "snare_rune.chalk", 0.7F, 1F);
		}

		void erase() {
			if (RUNES.remove(this)) {
				if (closing < 0 && level.isLoaded(block)) {
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, ctx.color(), 0.7F), at.x, at.y + 0.1, at.z, 10, 0.8, 0.02, 0.8, 0.02);
				}
				fx.close();
			}
		}

		/** Faux : la rune a fini. */
		boolean tick() {
			if (!owner.isAlive() || owner.isRemoved() || owner.level() != level || owner.isSpectator()) {
				return false;
			}
			if (!level.isLoaded(block)) {
				return ++age < LIFE;
			}
			if (closing >= 0) {
				return shut();
			}
			if (++age > LIFE || level.getBlockState(block).getCollisionShape(level, block).isEmpty()) {
				return false;
			}
			if (age <= ARM) {
				trace();
				return true;
			}
			if (age % 20 == 0) {
				hum();
			}
			if (age % 10 == 0) {
				reveal();
			}
			if (age % 2 == 0) {
				watch();
			}
			return true;
		}

		// ---------- Dessin ----------

		private void trace() {
			if (drawing != null && (age == 7 || age == 13)) {
				drawing.swap(age == 7 ? "snare_2" : "snare_3");
			}
			if (age < ARM) {
				double a = age / (double) ARM * Math.PI * 4 + 0.6;
				Vec3 dot = at.add(Math.cos(a) * 1.6, 0.08, Math.sin(a) * 1.6);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, PALE, 0.8F), dot.x, dot.y, dot.z, 2, 0.03, 0.02, 0.03, 0.01);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, ctx.color(), 0.3F), dot.x, dot.y, dot.z, 1, 0.05, 0.02, 0.05, 0.01);
				return;
			}
			if (drawing != null) {
				drawing.swap("snare_armed");
			}
			SpellFx.sound(level, at, "block.amethyst_block.chime", 0.5F, 0.6F);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, ctx.color(), 0.8F), at.x, at.y + 0.08, at.z, 12, 0.9, 0.02, 0.9, 0.02);
			for (Projectile p : level.getEntitiesOfClass(Projectile.class, zone().inflate(1))) {
				known.add(p.getId());
			}
		}

		/** Un cercle de points à la couleur de l'équipe, envoyé seulement au lanceur et à ses alliés. */
		private void reveal() {
			int team = owner.getTeamColor();
			var dot = ArcanumParticles.of(ArcanumParticles.GLINT, team == 0xFFFFFF ? ctx.color() : team, 0.7F);
			for (ServerPlayer p : level.players()) {
				if (p.distanceToSqr(at) > 48 * 48 || p != owner && owner.canHarmPlayer(p)) {
					continue;
				}
				for (int i = 0; i < 6; i++) {
					double a = Math.PI * 2 * i / 6 + age * 0.05;
					level.sendParticles(p, dot, false, false, at.x + Math.cos(a) * RADIUS, at.y + 0.08, at.z + Math.sin(a) * RADIUS, 1, 0, 0, 0, 0);
				}
			}
		}

		/** Bourdonnement qu'on n'entend que de tout près : c'est le seul avertissement. */
		private void hum() {
			Holder<SoundEvent> sound = Holder.direct(SoundEvent.createVariableRangeEvent(Arcanum.id("snare_rune.hum")));
			for (ServerPlayer p : level.players()) {
				double d = p.position().distanceTo(at);
				if (d <= HUM) {
					p.connection.send(new ClientboundSoundPacket(sound, SoundSource.PLAYERS, at.x, at.y, at.z, (float) (0.75 - 0.1 * d), 1F, level.getRandom().nextLong()));
				}
			}
		}

		// ---------- Déclenchement ----------

		private AABB zone() {
			return new AABB(at.x - RADIUS, at.y - 0.5, at.z - RADIUS, at.x + RADIUS, at.y + HEIGHT, at.z + RADIUS);
		}

		private boolean inside(Vec3 feet, double radius, double height) {
			double dx = feet.x - at.x;
			double dz = feet.z - at.z;
			return dx * dx + dz * dz <= radius * radius && feet.y - at.y < height && feet.y - at.y > -0.6;
		}

		/** Les bêtes paisibles passent : la rune attend un joueur adverse, un monstre, ou une bête qui attaque. */
		private boolean hostile(LivingEntity e) {
			return ctx.canAffect(e) && (e instanceof Player || e instanceof Enemy || e instanceof Mannequin
				|| e.entityTags().contains(CombatRules.PVP_TAG) || e.entityTags().contains(CombatRules.RAID_TAG) || e instanceof Mob m && m.getTarget() != null);
		}

		private void watch() {
			LivingEntity first = null;
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone(), this::hostile)) {
				if (inside(e.position(), RADIUS, HEIGHT) && (first == null || e.distanceToSqr(at) < first.distanceToSqr(at))) {
					first = e;
				}
			}
			if (first != null) {
				spring(first);
				return;
			}
			for (Projectile p : level.getEntitiesOfClass(Projectile.class, zone().inflate(6))) {
				Vec3 now = p.position();
				Vec3 before = now.subtract(p.getDeltaMovement().scale(2));
				if ((zone().contains(now) || zone().clip(before, now).isPresent()) && known.add(p.getId())) {
					spring(null);
					return;
				}
			}
		}

		private void spring(LivingEntity e) {
			prey = e;
			bite = at;
			closing = 0;
			if (drawing != null) {
				drawing.swap("snare_3").interpolation(CLOSE);
				drawing.pose(new Matrix4f().rotateY(1.6F).scale(1.2F, 1F, 1.2F));
			}
			for (int i = 0; i < 4; i++) {
				jaws[i] = fx.model("snare_jaw", at, jaw(i, -1.75F, 1.7F, 0.5F), 0xFFFFFF, 2F);
				if (jaws[i] != null) {
					jaws[i].everyTick().interpolation(3).pose(jaw(i, -1.1F, 1.6F, 0.8F));
				}
			}
			SpellFx.sound(level, at, "block.tripwire.click_on", 1F, 1.5F);
			SpellFx.sound(level, at, "block.iron_trapdoor.open", 0.6F, 1.7F);
		}

		/** Mâchoire {@code i}, ouverte de {@code angle} (négatif : vers l'extérieur), à {@code r} blocs du centre. */
		private static Matrix4f jaw(int i, float angle, float r, float scale) {
			return new Matrix4f().rotateY((float) (Math.PI / 2 * i + Math.PI / 4)).translate(0, 0, -r).rotateX(angle).scale(scale);
		}

		/** Du déclic à l'effacement. */
		private boolean shut() {
			closing++;
			if (closing == 3) {
				if (prey != null && caught(prey)) {
					bite = new Vec3(prey.getX(), at.y, prey.getZ());
				}
				pose(-0.75F, 1.5F, 0.95F);
			} else if (closing == CLOSE - 1) {
				if (prey != null && caught(prey)) {
					bite = new Vec3(prey.getX(), at.y, prey.getZ());
				}
				pose(0.06F, 0.8F, 1.05F);
			} else if (closing == CLOSE) {
				snap();
			}
			return closing < CLOSE + (prey != null ? ROOT_ARENA : 8);
		}

		private void pose(float angle, float r, float scale) {
			for (int i = 0; i < 4; i++) {
				if (jaws[i] != null) {
					jaws[i].interpolation(closing < CLOSE - 1 ? 2 : 1).moveTo(bite).pose(jaw(i, angle, r, scale));
				}
			}
		}

		private boolean caught(LivingEntity e) {
			return ctx.canAffect(e) && inside(e.position(), e == prey ? GRIP : RADIUS, e == prey ? 2 : HEIGHT);
		}

		private void snap() {
			SpellFx.ownSound(level, bite, "snare_rune.snap", 1F, 1F);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, PALE, 0.9F), bite.x, bite.y + 0.5, bite.z, 12, 0.3, 0.3, 0.3, 0.2);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, ctx.color(), 1.4F), bite.x, bite.y + 0.4, bite.z, 4, 0.3, 0.2, 0.3, 0.02);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone().inflate(GRIP), e -> e == prey ? caught(e) : hostile(e) && caught(e))) {
				if (!ctx.damage(e, DAMAGE)) {
					continue; // parée ou esquivée
				}
				Combat.mark(e, Mark.MARKED, MARKED);
				if (Control.root(e, Colosseum.decides(e) ? ROOT_ARENA : ROOT)) {
					SpellFx.motion(e, new Vec3(0, Math.min(0, e.getDeltaMovement().y), 0));
				}
			}
		}
	}
}
