package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.Lightning;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.fx.BlockDebris;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cyclone (docs/DESIGN-SORTS.md §7.2, n° 7) — STEER. Inspiré de « Tornado ».
 * Une tornade naît au point visé et le suit tant qu'on maintient ; relâchée, elle file tout droit 8 s.
 * Soulève et fait tourner les entités, arrache la végétation. Traverser du feu la change en tornade de feu (4 s).
 *
 * <p>Mise en scène (#37) : un cercle au sol suit la tornade ; la végétation arrachée reste visible en orbite
 * à différentes hauteurs, puis est lâchée quand la tornade s'éteint.
 *
 * <p>Vague 5 : la tornade <b>arrache les blocs de surface</b> (terre, herbe, sable, gravier, bûches, feuilles, neige, argile ;
 * la pierre résiste) dans un rayon de 2,5. Ils tournent dans la tornade puis sont éjectés en vrais blocs qui retombent.
 * Comme pour l'Amas, ces blocs ne sont pas rembobinés par la Stase (sinon ils seraient dupliqués).
 *
 * <p>Vague 6 : <b>orage dans le vortex</b>. Des arcs électriques courent dans l'entonnoir, et un éclair tombe du ciel
 * près de la tornade toutes les 1,5 s ({@link #STRIKE_DAMAGE} dégâts autour du point d'impact, via ctx.damage).
 *
 * <p>Vague 7 (demande de Tsukanix, image docs/inspiration/tornade-geante.webp) : <b>tornade géante</b>. Un entonnoir de
 * {@link #FUNNEL_HEIGHT} blocs, pointe étroite au sol, évasé en trompette jusqu'à {@link #TOP_RADIUS}, fait de milliers de
 * petits morceaux (particules {@code twister}, textures tools/textures/tornade.ps1) : cœur sombre, bords clairs, plafond de
 * nuages blancs, poussière de terre au pied. Le serveur n'envoie que 5 émetteurs par tick ; chaque client fabrique l'entonnoir.
 * Débris et arbres arrachés tournent plus haut et plus large ; le sillon est plus large.
 *
 * <p>Vague 7b (demande de Tsukanix) : elle <b>emporte beaucoup plus de blocs</b>. Rayon {@link #TEAR_RADIUS}, jusqu'à
 * {@link #TEAR_PER_PASS} blocs tous les 2 ticks, {@link #MAX_CARRIED} en l'air en même temps (plafond d'effets relevé à
 * {@link #FX_LIMIT} pour ce sort), plus de matériaux (planches, laine, boue, mousse, foin, citrouilles, melons). Un sixième
 * émetteur montre la matière arrachée, à la couleur du dernier bloc pris. En fin de course elle n'arrache plus et relâche
 * ses blocs peu à peu ({@link #DYING_TICKS} derniers ticks), pour rester sous le budget de blocs qui tombent.
 *
 * <p>Vague 10 (demande de Tsukanix) : elle <b>aspire toutes les créatures</b> (joueurs, monstres, animaux) jusqu'à
 * {@link #PULL_RADIUS} blocs (5 fois l'ancien rayon ; le cercle au sol montre la zone). Prises dans l'entonnoir, elles
 * tournent en montant et subissent des dégâts chaque seconde ; au bout de {@link #CAPTURE_TICKS} ticks (7 s), elles sont
 * <b>éjectées</b> très loin, entre {@link #EJECT_MIN} et {@link #EJECT_MAX} blocs. Si la tornade s'éteint avant, elle
 * les éjecte en mourant.
 */
public class CycloneSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(12, 12, 0.3F, 160, 0, 0, 0, 0, 24);
	/** Vague 7 : l'entonnoir (visuel). */
	static final double FUNNEL_HEIGHT = 34;
	static final double TIP_RADIUS = 1.2;
	static final double TOP_RADIUS = 13;
	static final double CLOUD_RADIUS = 26;
	/** Les créatures montent jusque-là, puis sont éjectées. */
	static final double LIFT_HEIGHT = 10;
	/** Rayon d'action au sol (créatures soulevées). */
	static final double RADIUS = 3;
	static final double SPEED = 0.35;
	static final int FREE_TICKS = 160;
	static final int FIRE_TICKS = 80;
	static final int MAX_ORBITING = 24;
	/** Vague 7b : rayon d'arrachage, essais et blocs pris par passe (une passe tous les 2 ticks), blocs en l'air au plus. */
	static final double TEAR_RADIUS = 4.0;
	static final int TEAR_TRIES = 10;
	static final int TEAR_PER_PASS = 4;
	static final int MAX_CARRIED = 80;
	/** Plafond d'entités d'effet de la tornade : cercle + végétation + blocs en l'air. */
	static final int FX_LIMIT = 112;
	/** Fin de course : plus d'arrachage, et les blocs en l'air sont relâchés peu à peu (au plus 4 par tick). */
	static final int DYING_TICKS = 40;
	static final int DYING_EJECT_PER_TICK = 4;
	static final float TEAR_MAX_HARDNESS = 2.5F;
	static final int STRIKE_EVERY = 30;
	static final float STRIKE_DAMAGE = 4;
	static final double STRIKE_RADIUS = 2.0;
	/** Vague 10 : créatures aspirées dans ce rayon, tenues 7 s, puis éjectées entre 25 et 50 blocs. */
	static final double PULL_RADIUS = RADIUS * 5;
	static final int CAPTURE_TICKS = 140;
	static final double EJECT_MIN = 25;
	static final double EJECT_MAX = 50;
	/** Vague 10 : dégâts de base par seconde dans la tornade (×2,5 par le multiplicateur des sorts). */
	static final float CAPTIVE_DAMAGE = 1F;
	/** Vague 10 : ticks pendant lesquels une créature éjectée n'est plus aspirée, et plafond de créatures prises. */
	static final int RECAPTURE_DELAY = 80;
	static final int MAX_CAPTIVES = 32;
	/** Hauteur d'éjection (montée au départ du vol), en blocs par tick. */
	static final double EJECT_LIFT = 0.7;

	/** Bloc arraché qui tourne dans la tornade jusqu'à son éjection. */
	private static final class Carried {
		BlockState state;
		BlockDebris debris;
		int ejectAt;
	}

	/** Vague 10 : une créature prise dans la tornade. */
	private static final class Captive {
		LivingEntity entity;
		int since;
		double angle;
		double height;
		double targetHeight;
	}

	public CycloneSpell() {
		super(Arcanum.id("cyclone"));
	}

	@Override
	public CastMode mode() {
		return CastMode.STEER;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Twister {
		Vec3 pos;
		Vec3 heading = Vec3.ZERO;
		int freeTicks = -1;
		int fireTicks;
		MagicCircle base;
		final List<BlockDebris> debris = new ArrayList<>();
		final List<Carried> carried = new ArrayList<>();
		/** Couleur du dernier bloc arraché (sixième émetteur de l'entonnoir). */
		int lastColor = 0x6B5638;
		/** Vague 10 : créatures prises (par UUID), et heure de leur éjection (elles ne sont pas reprises tout de suite). */
		final Map<UUID, Captive> captives = new HashMap<>();
		final Map<UUID, Integer> released = new HashMap<>();

		/** Derniers ticks de la course libre : la tornade s'essouffle. */
		boolean dying() {
			return freeTicks >= 0 && freeTicks <= DYING_TICKS;
		}
	}

	@Override
	public void onPress(SpellContext ctx) {
		Twister t = new Twister();
		ctx.fx().allowUpTo(FX_LIMIT); // vague 7b : beaucoup de blocs en l'air
		t.pos = ground(ctx.level(), ctx.aimHit(STATS.range()).getLocation());
		t.base = ctx.fx().groundCircle(t.pos.add(0, 0.08, 0), (float) PULL_RADIUS, ctx.color()); // vague 10 : la zone d'aspiration
		if (t.base != null) {
			t.base.setSpin(8F);
		}
		ctx.setState(t);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Twister t = ctx.state();
		t.freeTicks = FREE_TICKS;
		if (t.heading.lengthSqr() < 1.0E-4) {
			Vec3 look = ctx.caster().getLookAngle();
			t.heading = new Vec3(look.x, 0, look.z).normalize().scale(SPEED);
		}
		ctx.keepAlive();
	}

	/** Orage dans le vortex (vague 6) : arcs dans l'entonnoir + éclair du ciel régulier. */
	private static void storm(SpellContext ctx, Twister t, boolean fiery) {
		ServerLevel level = ctx.level();
		var random = level.getRandom();
		int color = fiery ? 0xFFB040 : 0xD8ECFF;
		if (ctx.activeTicks() % 4 == 0) {
			double y1 = random.nextDouble() * FUNNEL_HEIGHT * 0.85;
			double y2 = Math.min(FUNNEL_HEIGHT, y1 + 3 + random.nextDouble() * 6);
			double a1 = random.nextDouble() * Math.PI * 2;
			double a2 = a1 + 1 + random.nextDouble() * 2;
			double r1 = funnelRadius(y1) * 0.85;
			double r2 = funnelRadius(y2) * 0.85;
			Lightning.arc(level, t.pos.add(Math.cos(a1) * r1, y1, Math.sin(a1) * r1), t.pos.add(Math.cos(a2) * r2, y2, Math.sin(a2) * r2),
				random.nextInt(3) == 0 ? ctx.color() : color, 1.2F);
		}
		if (ctx.activeTicks() % STRIKE_EVERY == STRIKE_EVERY / 2) {
			Vec3 hit = ground(level, t.pos.add((random.nextDouble() - 0.5) * 6, 0, (random.nextDouble() - 0.5) * 6));
			Lightning.strike(level, hit);
			Lightning.arc(level, t.pos.add(0, FUNNEL_HEIGHT, 0), hit.add(0, 0.2, 0), color, 2.5F); // l'éclair part du haut de l'entonnoir
			ScreenFx.flash(level, hit, 24, 0.25F, 0xE8F0FF);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(hit, hit).inflate(STRIKE_RADIUS),
					e -> ctx.canAffect(e) && e.position().distanceTo(hit) <= STRIKE_RADIUS + 0.5)) {
				ctx.damage(e, STRIKE_DAMAGE);
			}
		}
	}

	@Override
	public void onTick(SpellContext ctx) {
		Twister t = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();

		// Déplacement.
		if (ctx.isHeld()) {
			Vec3 aim = ground(level, ctx.aimHit(STATS.range()).getLocation());
			Vec3 to = new Vec3(aim.x - t.pos.x, 0, aim.z - t.pos.z);
			if (to.length() > 0.2) {
				t.heading = to.normalize().scale(Math.min(SPEED, to.length()));
			} else {
				t.heading = Vec3.ZERO;
			}
		} else if (--t.freeTicks <= 0) {
			ctx.end();
			return;
		}
		t.pos = ground(level, t.pos.add(t.heading));
		if (t.base != null) {
			t.base.moveTo(t.pos.add(0, 0.08, 0)).setCharge(t.fireTicks > 0 ? 1F : 0.4F);
		}
		for (BlockDebris d : t.debris) {
			d.setCenter(t.pos);
		}
		for (Carried c : t.carried) {
			if (c.debris != null) {
				c.debris.setCenter(t.pos);
			}
		}
		tearSurface(ctx, t);
		if (t.dying()) {
			// La tornade s'essouffle : les plus anciens blocs en l'air sont relâchés, quelques-uns par tick.
			for (int i = 0; i < Math.min(DYING_EJECT_PER_TICK, t.carried.size()); i++) {
				t.carried.get(i).ejectAt = Math.min(t.carried.get(i).ejectAt, ctx.activeTicks());
			}
		}
		ejectCarried(ctx, t, false);

		// Feu traversé → tornade de feu.
		BlockPos base = BlockPos.containing(t.pos);
		if (level.getBlockState(base).getBlock() instanceof BaseFireBlock || level.getBlockState(base.below()).is(Blocks.LAVA)) {
			t.fireTicks = FIRE_TICKS;
		}
		boolean fiery = t.fireTicks > 0;
		if (fiery) {
			t.fireTicks--;
		}

		// Rendu (vague 7) : l'entonnoir géant, 5 ou 6 paquets par tick (anti-lag #29 : 6 au plus).
		funnel(level, t, fiery);
		if (ctx.activeTicks() % 10 == 1) {
			ScreenFx.shake(level, t.pos, 24, 0.45F, 12); // le vent fait trembler la vue de près
		}
		storm(ctx, t, fiery);
		if (ctx.activeTicks() % 20 == 1) {
			SpellFx.sound(level, t.pos, "item.elytra.flying", 1.6F, 0.4F);
		}

		// Vague 10 : les créatures sont aspirées de loin, tenues dans l'entonnoir, puis éjectées très loin.
		tickCreatures(ctx, t, fiery);

		// Objets au sol : soulevés, tournés, éjectés en haut.
		AABB box = new AABB(t.pos.x - RADIUS, t.pos.y - 1, t.pos.z - RADIUS, t.pos.x + RADIUS, t.pos.y + LIFT_HEIGHT, t.pos.z + RADIUS);
		for (Entity e : level.getEntities(caster, box, e -> e instanceof ItemEntity && ctx.canAffect(e))) {
			Vec3 rel = new Vec3(e.getX() - t.pos.x, 0, e.getZ() - t.pos.z);
			Vec3 tangent = new Vec3(-rel.z, 0, rel.x).normalize().scale(0.35);
			double height = e.getY() - t.pos.y;
			Vec3 motion = height < LIFT_HEIGHT - 1
				? tangent.add(rel.scale(-0.1)).add(0, 0.35, 0)
				: rel.normalize().scale(1.2).add(0, 0.4, 0); // éjection
			e.setDeltaMovement(motion.add(t.heading));
			e.fallDistance = 0;
		}

		// Blocs : végétation et neige arrachées, feu éteint (sauf tornade de feu).
		if (ctx.activeTicks() % 4 == 0) {
			for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, -1, -3), base.offset(3, 8, 3))) { // vague 7 : jusqu'aux cimes des arbres
				BlockState state = level.getBlockState(pos);
				BlockPos p = pos.immutable();
				if (state.getBlock() instanceof BaseFireBlock) {
					if (!fiery) {
						ctx.edits().destroy(p);
					}
				} else if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(Blocks.SHORT_GRASS)
						|| state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.SNOW)) {
					if (ctx.edits().destroy(p) && t.debris.size() < MAX_ORBITING) {
						// La végétation arrachée tourne dans la tornade, plus large en haut.
						double h = 2 + level.getRandom().nextDouble() * FUNNEL_HEIGHT * 0.5;
						BlockDebris d = ctx.fx().debrisOrbit(state, t.pos, funnelRadius(h) * 0.9, h,
							16F + level.getRandom().nextFloat() * 10F, 0.5F);
						if (d != null) {
							t.debris.add(d);
						}
					}
				}
			}
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		Twister t = ctx.state();
		if (t != null) {
			ejectCarried(ctx, t, true); // tout ce qui a été arraché retombe, quelle que soit la fin
			for (Captive c : t.captives.values()) { // vague 10 : la tornade qui s'éteint éjecte ses prisonniers
				if (c.entity.isAlive() && c.entity.level() == ctx.level()) {
					eject(ctx, t, c);
				}
			}
			t.captives.clear();
		}
	}

	// ------------------------------------------------------------------ créatures (vague 10)

	private static void tickCreatures(SpellContext ctx, Twister t, boolean fiery) {
		ServerLevel level = ctx.level();
		int now = ctx.activeTicks();
		t.released.values().removeIf(at -> now - at > RECAPTURE_DELAY);

		// Le vent rentre vers la tornade depuis le bord de la zone d'aspiration (un paquet par tick).
		var random = level.getRandom();
		double a = random.nextDouble() * Math.PI * 2;
		double r0 = PULL_RADIUS * (0.6 + random.nextDouble() * 0.4);
		Vec3 from = t.pos.add(Math.cos(a) * r0, 0.4 + random.nextDouble() * 1.5, Math.sin(a) * r0);
		ParticleShapes.moving(level, ArcanumParticles.of(ArcanumParticles.WIND_STREAK, 0xDDEFE6, 1.2F), from,
			new Vec3(-Math.cos(a), 0.05, -Math.sin(a)), 0.6);

		// Aspiration : tout ce qui vit dans le rayon est tiré vers l'entonnoir, en tournant ; pris quand il y entre.
		AABB zone = new AABB(t.pos.x - PULL_RADIUS, t.pos.y - 3, t.pos.z - PULL_RADIUS, t.pos.x + PULL_RADIUS, t.pos.y + FUNNEL_HEIGHT,
			t.pos.z + PULL_RADIUS);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone, e -> ctx.canAffect(e)
				&& !t.captives.containsKey(e.getUUID()) && !t.released.containsKey(e.getUUID())
				&& !ThunderDragonSpell.escaping(e) && !com.tsukanix.arcanum.combat.Control.immune(e))) {
			double dx = e.getX() - t.pos.x;
			double dz = e.getZ() - t.pos.z;
			double dist = Math.sqrt(dx * dx + dz * dz);
			if (dist > PULL_RADIUS) {
				continue;
			}
			double h = Math.max(0, e.getY() - t.pos.y);
			if (dist <= funnelRadius(h) + 1.0 && t.captives.size() < MAX_CAPTIVES) {
				Captive c = new Captive();
				c.entity = e;
				c.since = now;
				c.angle = Math.atan2(dz, dx);
				c.height = h;
				c.targetHeight = 6 + level.getRandom().nextDouble() * 12;
				t.captives.put(e.getUUID(), c);
				SpellFx.sound(level, e.position(), "entity.phantom.flap", 1.2F, 0.6F);
				continue;
			}
			Vec3 in = dist < 1.0E-3 ? Vec3.ZERO : new Vec3(-dx / dist, 0, -dz / dist);
			Vec3 around = new Vec3(-in.z, 0, in.x);
			double pull = 0.25 + 0.55 * (1 - dist / PULL_RADIUS); // plus fort près de l'entonnoir
			push(e, in.scale(pull).add(around.scale(0.2)).add(0, 0.06, 0).add(t.heading), now % 2 == 0);
		}

		// Prisonniers : ils tournent en montant dans l'entonnoir, prennent des dégâts, puis sont éjectés.
		for (Iterator<Captive> it = t.captives.values().iterator(); it.hasNext();) {
			Captive c = it.next();
			LivingEntity e = c.entity;
			if (!e.isAlive() || e.isRemoved() || e.level() != level || !ctx.canAffect(e) || ThunderDragonSpell.escaping(e)
					|| !com.tsukanix.arcanum.combat.Control.hold(e, ctx)) {
				it.remove();
				continue;
			}
			int held = now - c.since;
			if (held >= CAPTURE_TICKS) {
				eject(ctx, t, c);
				it.remove();
				continue;
			}
			c.height += Math.clamp(c.targetHeight - c.height, -0.4, 0.4);
			double r = funnelRadius(c.height) * 0.55;
			c.angle += 0.9 / (1.0 + r * 0.35); // plus rapide près de l'axe
			Vec3 target = t.pos.add(Math.cos(c.angle) * r, c.height, Math.sin(c.angle) * r);
			Vec3 move = target.subtract(e.position()).scale(0.5);
			if (move.length() > 1.6) {
				move = move.normalize().scale(1.6);
			}
			push(e, move, true);
			if (held % 20 == 10) {
				ctx.damage(e, CAPTIVE_DAMAGE);
			}
			if (fiery) {
				e.igniteForSeconds(4);
			}
		}
	}

	/** Donne une vitesse à une créature (un joueur calcule son mouvement lui-même : on lui envoie la vitesse). */
	private static void push(LivingEntity e, Vec3 motion, boolean sendToPlayer) {
		e.setDeltaMovement(motion);
		e.resetFallDistance();
		if (e instanceof ServerPlayer player && sendToPlayer) {
			player.connection.send(new ClientboundSetEntityMotionPacket(player));
		}
	}

	/** Éjection : vers l'extérieur de l'entonnoir, assez fort pour retomber entre EJECT_MIN et EJECT_MAX blocs plus loin. */
	private static void eject(SpellContext ctx, Twister t, Captive c) {
		ServerLevel level = ctx.level();
		LivingEntity e = c.entity;
		Vec3 out = new Vec3(e.getX() - t.pos.x, 0, e.getZ() - t.pos.z);
		if (out.lengthSqr() < 1.0E-4) {
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			out = new Vec3(Math.cos(a), 0, Math.sin(a));
		}
		double distance = EJECT_MIN + level.getRandom().nextDouble() * (EJECT_MAX - EJECT_MIN);
		Vec3 v = ejectVelocity(out.normalize(), Math.max(0, e.getY() - t.pos.y), distance);
		e.setDeltaMovement(v);
		e.resetFallDistance();
		if (e instanceof ServerPlayer player) {
			player.connection.send(new ClientboundSetEntityMotionPacket(player));
		}
		t.released.put(e.getUUID(), ctx.activeTicks());
		level.sendParticles(SoftParticles.CLOUD, e.getX(), e.getY() + 1, e.getZ(), 16, 0.4, 0.4, 0.4, 0.3);
		SpellFx.sound(level, e.position(), "item.trident.riptide_3", 1.6F, 0.8F);
	}

	/**
	 * Vitesse d'éjection pour retomber à {@code distance} blocs (à plat) en partant de {@code height} blocs au-dessus du
	 * sol : montée {@link #EJECT_LIFT}, puis la physique d'une créature en l'air (gravité 0,08, freinage 0,98 en hauteur,
	 * 0,91 à l'horizontale). On compte les ticks de vol, puis on en déduit la vitesse horizontale.
	 */
	public static Vec3 ejectVelocity(Vec3 dir, double height, double distance) {
		double y = height;
		double vy = EJECT_LIFT;
		int n = 0;
		while ((y > 0 || vy > 0) && n < 400) {
			y += vy;
			vy = (vy - 0.08) * 0.98;
			n++;
		}
		double reach = (1 - Math.pow(0.91, n)) / 0.09; // distance parcourue par bloc/tick de vitesse de départ
		double speed = distance / reach;
		return new Vec3(dir.x * speed, EJECT_LIFT, dir.z * speed);
	}

	/** Blocs que la tornade peut arracher : sol meuble, bois et matières légères ; la pierre résiste. */
	private static boolean tearable(BlockState state) {
		return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)
			|| state.is(BlockTags.PLANKS) || state.is(BlockTags.WOOL)
			|| state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.CLAY) || state.is(Blocks.FARMLAND)
			|| state.is(Blocks.DIRT_PATH) || state.is(Blocks.MUD) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.HAY_BLOCK)
			|| state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON);
	}

	/** Arrache des blocs de surface autour de la base (vague 7b : jusqu'à 4 tous les 2 ticks, 80 en l'air au plus). */
	private static void tearSurface(SpellContext ctx, Twister t) {
		if (ctx.activeTicks() % 2 != 0 || t.dying()) {
			return;
		}
		ServerLevel level = ctx.level();
		var random = level.getRandom();
		int got = 0;
		for (int i = 0; i < TEAR_TRIES && got < TEAR_PER_PASS && t.carried.size() < MAX_CARRIED; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = Math.sqrt(random.nextDouble()) * TEAR_RADIUS;
			int x = (int) Math.floor(t.pos.x + Math.cos(a) * r);
			int z = (int) Math.floor(t.pos.z + Math.sin(a) * r);
			BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
			BlockState state = level.getBlockState(top);
			if (state.isAir() || !state.getFluidState().isEmpty() || !tearable(state)) {
				continue;
			}
			BlockState taken = ctx.edits().take(top, TEAR_MAX_HARDNESS);
			if (taken == null) {
				continue;
			}
			Carried c = new Carried();
			c.state = taken;
			c.ejectAt = ctx.activeTicks() + 40 + random.nextInt(50); // plus longtemps en l'air : plus de blocs visibles
			double h = 1 + random.nextDouble() * FUNNEL_HEIGHT * 0.55;
			c.debris = ctx.fx().debrisOrbit(taken, t.pos, funnelRadius(h) * 0.8, h, 12F + random.nextFloat() * 10F, 0.8F);
			t.carried.add(c);
			t.lastColor = state.getMapColor(level, top).col;
			got++;
		}
	}

	/** Éjecte les blocs arrachés arrivés au bout de leur tour (ou tous, à la fin) : ils retombent en vrais blocs. */
	private static void ejectCarried(SpellContext ctx, Twister t, boolean all) {
		ServerLevel level = ctx.level();
		var random = level.getRandom();
		var it = t.carried.iterator();
		while (it.hasNext()) {
			Carried c = it.next();
			if (!all && ctx.activeTicks() < c.ejectAt) {
				continue;
			}
			it.remove();
			Vec3 from = c.debris != null && !c.debris.isRemoved() ? c.debris.position()
				: t.pos.add(random.nextDouble() - 0.5, LIFT_HEIGHT * 0.7, random.nextDouble() - 0.5);
			if (c.debris != null) {
				c.debris.removeNow();
			}
			Vec3 out = new Vec3(from.x - t.pos.x, 0, from.z - t.pos.z);
			Vec3 dir = out.lengthSqr() < 1.0E-4 ? new Vec3(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5) : out;
			Vec3 velocity = dir.normalize().scale(0.5 + random.nextDouble() * 0.4).add(0, 0.35, 0);
			BlockPos pos = BlockPos.containing(from);
			for (int up = 0; up < 4 && !level.getBlockState(pos).isAir(); up++) {
				pos = pos.above();
			}
			if (!ctx.edits().launch(pos, c.state, velocity)) {
				// Zone protégée, budget de chutes épuisé… : le bloc n'est jamais perdu, il tombe en objet.
				ItemStack stack = new ItemStack(c.state.getBlock());
				if (!stack.isEmpty()) {
					ItemEntity item = new ItemEntity(level, from.x, from.y, from.z, stack);
					item.setDeltaMovement(velocity.scale(0.5));
					level.addFreshEntity(item);
				}
			}
		}
	}

	/** Rayon de l'entonnoir à la hauteur {@code h} au-dessus du sol : pointe étroite, évasé en trompette. */
	static double funnelRadius(double h) {
		double f = Math.max(0, Math.min(1, h / FUNNEL_HEIGHT));
		return TIP_RADIUS + (TOP_RADIUS - TIP_RADIUS) * Math.pow(f, 1.6);
	}

	/**
	 * L'entonnoir (vague 7) : 5 émetteurs {@code twister} au pied de l'axe ; chacun donne au client une tranche de petits
	 * morceaux qui tournent : cœur sombre, corps, bords clairs, plafond de nuages, poussière de terre au pied. Vague 7b :
	 * un sixième, tant que la tornade porte des blocs, à la couleur du dernier bloc arraché (6 paquets/tick au plus, #29).
	 */
	private static void funnel(ServerLevel level, Twister t, boolean fiery) {
		Vec3 base = t.pos;
		if (!t.carried.isEmpty()) {
			emit(level, base.add(0, 1, 0), t.lastColor, 1.7F, TIP_RADIUS * 1.5, TOP_RADIUS * 0.7, FUNNEL_HEIGHT * 0.6);
		}
		emit(level, base, fiery ? 0x5A1A08 : 0x3C4146, 1.3F, 0.4, TOP_RADIUS * 0.45, FUNNEL_HEIGHT * 0.92);
		emit(level, base, fiery ? 0xC2410F : 0x737A81, 1.5F, TIP_RADIUS, TOP_RADIUS * 0.8, FUNNEL_HEIGHT);
		emit(level, base, fiery ? 0xFF8A2A : 0xAEB4BA, 1.8F, TIP_RADIUS * 1.3, TOP_RADIUS, FUNNEL_HEIGHT);
		emit(level, base.add(0, FUNNEL_HEIGHT - 2, 0), fiery ? 0x3A302C : 0xE2E6EA, 2.8F, TOP_RADIUS * 0.8, CLOUD_RADIUS, 5);
		emit(level, base, fiery ? 0x7A2E0C : 0x6B5638, 1.4F, TIP_RADIUS * 1.8, TIP_RADIUS * 4.5, 3);
	}

	private static void emit(ServerLevel level, Vec3 at, int color, float scale, double rBottom, double rTop, double height) {
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.TWISTER, color, scale), true, true, at.x, at.y, at.z, 0,
			rBottom, rTop, height, 1.0);
	}

	/** Pose un point sur le sol (surface sans les feuilles). */
	private static Vec3 ground(ServerLevel level, Vec3 at) {
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
		return new Vec3(at.x, y, at.z);
	}
}
