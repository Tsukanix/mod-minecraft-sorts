package com.tsukanix.arcanum.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Le comportement d'une créature de raid : elle fait une attaque à la fois ({@link Move}), et entre deux attaques
 * {@link #idle} choisit la suivante. Une attaque est toujours annoncée : geste, son et zone au sol.
 */
public abstract class RaidBrain {
	/** Une attaque : {@code act} est appelée à chaque tick, de 0 à {@code length}. */
	public record Move(String name, int length, boolean interruptible, IntConsumer act) {
		public Move(String name, int length, IntConsumer act) {
			this(name, length, false, act);
		}
	}

	protected final RaidCreature body;
	protected final Raid raid;
	protected final ServerLevel level;
	private boolean walks;
	private @Nullable Move move;
	private int at;
	/** Ticks depuis la dernière attaque. */
	protected int rest;
	protected int age;
	private int stunned;
	private int pathAt;
	private boolean lost;
	/** Le dernier chemin trouvé a demandé une grande recherche : la suivante aussi. */
	private boolean wide;
	private int wideAt;
	private static final long PATHS = 3_000_000L;
	/**
	 * Presque tous les chemins se trouvent en fouillant un quart de la portée (moins de 1 ms). Ceux qui n'existent pas (joueur sur un rebord)
	 * fouillaient toute la carte à chaque fois : 10 à 50 ms. La grande recherche ne vient donc qu'après une petite ratée, et une grande
	 * ratée n'est pas refaite avant {@link #HOPELESS} ticks.
	 */
	private static final float NARROW = 0.25F;
	private static final int HOPELESS = 100;
	private static int spentAt;
	private static long spent;
	private final List<Later> later = new ArrayList<>();

	private record Later(int when, Runnable act) {
	}

	protected RaidBrain(RaidCreature body, Raid raid) {
		this.body = body;
		this.raid = raid;
		this.level = raid.level();
	}

	final void step() {
		age++;
		for (int i = later.size() - 1; i >= 0; i--) {
			if (age >= later.get(i).when) {
				later.remove(i).act.run();
			}
		}
		if (stunned > 0) {
			body.getNavigation().stop();
			if (--stunned == 0) {
				body.bonus(1);
				body.gesture(RaidPose.NONE, 1);
			}
			return;
		}
		if (body.slowed() && age % 5 == 0) {
			return;
		}
		always();
		if (move == null) {
			rest++;
			idle();
			return;
		}
		Move now = move;
		if (at > now.length()) {
			move = null;
			rest = 0;
			body.gesture(RaidPose.NONE, 1);
			return;
		}
		now.act().accept(at);
		if (move == now) {
			at++;
		}
	}

	/** À chaque tick, même pendant une attaque. */
	protected void always() {
	}

	/** Entre deux attaques : se déplacer, et choisir ({@link #start}). */
	protected abstract void idle();

	protected final void start(Move next) {
		move = next;
		at = 0;
		body.resetInterrupts();
		body.getNavigation().stop();
	}

	protected final void end() {
		at = Integer.MAX_VALUE - 1;
	}

	/** Occupé par un geste ou étourdi : il ne choisit pas de nouvelle attaque. */
	public final boolean busy() {
		return move != null || stunned > 0;
	}

	/** Nom de l'attaque en cours, ou null (tests et laboratoire). */
	public final @Nullable String current() {
		return move == null ? null : move.name();
	}

	/** Phase du combat, à partir de 0 : la musique la suit. */
	public int phase() {
		return 0;
	}

	/** Part des dégâts reçue d'un coup venu de là (armure, point faible). */
	public float taken(Vec3 from) {
		return 1;
	}

	/** Un sort de cet élément vient de la toucher, même si l'armure arrête presque tout. */
	protected void struck(Element element) {
	}

	/** Un vrai coup d'arme vient de la toucher, même si l'armure arrête presque tout. {@code weak} : sur son point faible. */
	protected void blow(Entity by, boolean weak) {
	}

	/** Son point faible se montre-t-il en ce moment ? Il se montre toujours pendant une attaque qu'on peut couper. */
	protected boolean exposed() {
		return true;
	}

	/** Arrivée à un palier de vie, la frapper sert-il encore à autre chose (la pousser, par exemple) ? Sinon son point faible se cache. */
	protected boolean usefulAtFloor() {
		return false;
	}

	/** Un joueur vient de parer un de ses coups. */
	public void parried(ServerPlayer p) {
	}

	/** La créature disparaît (vaincue, étape recommencée ou raid arrêté) : rendre ce qu'elle a posé. */
	protected void gone() {
	}

	/** Un boss qui marche peut quitter l'arène ; ceux qui volent ou restent sur place, non. */
	boolean walks() {
		return walks;
	}

	/** Son geste en cours peut-il être coupé ? */
	public boolean interruptible() {
		return move != null && move.interruptible();
	}

	void interrupt() {
		interrupted();
		stun(60);
	}

	/** Une attaque interruptible vient d'être coupée. */
	protected void interrupted() {
	}

	/** Sonnée : elle ne fait rien et prend 25 % de dégâts en plus. */
	public final void stun(int ticks) {
		move = null;
		rest = 0;
		stunned = ticks;
		body.bonus(1.25F);
		body.gesture(RaidPose.STUNNED, ticks);
	}

	// ------------------------------------------------------------------ outils

	protected final @Nullable ServerPlayer nearest() {
		ServerPlayer best = null;
		for (ServerPlayer p : raid.standing()) {
			if (best == null || p.distanceToSqr(body) < best.distanceToSqr(body)) {
				best = p;
			}
		}
		return best;
	}

	protected final @Nullable ServerPlayer random() {
		var all = raid.standing();
		return all.isEmpty() ? null : all.get(body.getRandom().nextInt(all.size()));
	}

	protected static double flat(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	/** Fait quelque chose plus tard, même si une autre attaque commence. */
	protected final void later(int ticks, Runnable act) {
		later.add(new Later(age + ticks, act));
	}

	/** Quelque chose tombe ici dans {@code ticks} : zone annoncée, puis choc. {@code effect} : le bruit et la lumière du choc. */
	protected final void drop(Vec3 at, double radius, float damage, int ticks, Consumer<Vec3> effect) {
		dangerDisc(at, radius, ticks);
		later(ticks, () -> {
			effect.accept(at);
			hitDisc(at, radius, damage, 0.8, false);
		});
	}

	/** Direction vers un point, en degrés de Minecraft. */
	protected final float yawTo(Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(-(to.x - body.getX()), to.z - body.getZ()));
	}

	protected final void face(float yaw) {
		body.setYRot(yaw);
		body.setYHeadRot(yaw);
		body.setYBodyRot(yaw);
	}

	/** Chercher un chemin sur une grande carte coûte jusqu'à 12 ms : tout un groupe ne le fait pas dans le même tick. */
	private boolean budget() {
		int now = level.getServer().getTickCount();
		if (now != spentAt) {
			spentAt = now;
			spent = 0;
		}
		return spent < PATHS;
	}

	protected final void walk(Vec3 to, double speed) {
		walks = true;
		if (age >= pathAt && budget()) {
			long start = System.nanoTime();
			var feet = body.getNavigation();
			feet.setMaxVisitedNodesMultiplier(wide ? 1F : NARROW);
			if (wide && feet.getPath() != null && !feet.getPath().canReach()) {
				feet.stop(); // sinon le jeu rend ce chemin incomplet sans rien chercher
			}
			boolean found = feet.moveTo(to.x, to.y, to.z, speed);
			spent += System.nanoTime() - start;
			boolean there = found && feet.getPath() != null && feet.getPath().canReach();
			boolean again = !there && !wide && age >= wideAt; // la petite recherche n'a pas suffi : la grande, tout de suite après
			if (wide && !there) {
				wideAt = age + HOPELESS;
			}
			wide = again || wide && there;
			// De loin, le chemin change peu ; sans chemin, inutile d'insister à chaque tick.
			pathAt = again ? age + 1 : age + (!found ? 15 : flat(to, body.position()) > 16 ? 16 : 5) + body.getId() % 4;
			lost = !found;
		} else if (!lost && age < pathAt - 2 && body.getNavigation().isDone()) {
			pathAt = age + 2;
		}
		body.getLookControl().setLookAt(to.x, to.y + 1.5, to.z);
	}

	protected final void dangerDisc(Vec3 at, double radius, int ticks) {
		Danger.disc(level, at, radius, ticks, body);
	}

	protected final void dangerLane(float yaw, double length, double width, int ticks) {
		Danger.lane(level, body.position(), length, width, yaw, ticks, body);
	}

	/** Frappe un disque au sol. {@code jump} : sauter suffit pour l'éviter. */
	protected final int hitDisc(Vec3 at, double radius, float damage, double push, boolean jump) {
		int hits = 0;
		for (ServerPlayer p : raid.standing()) {
			if (flat(p.position(), at) <= radius + 0.3 && Math.abs(p.getY() - at.y) < 4 && !(jump && p.getY() - at.y > 0.6)) {
				hits += raid.hit(body, p, damage, p.position().subtract(at), push) ? 1 : 0;
			}
		}
		return hits;
	}

	/** Frappe une bande devant elle. */
	protected final int hitLane(float yaw, double length, double width, float damage, double push) {
		Vec3 dir = Vec3.directionFromRotation(0, yaw);
		int hits = 0;
		for (ServerPlayer p : raid.standing()) {
			Vec3 rel = p.position().subtract(body.position());
			double along = rel.x * dir.x + rel.z * dir.z;
			double aside = Math.abs(rel.x * dir.z - rel.z * dir.x);
			if (along > -0.5 && along <= length + 0.3 && aside <= width / 2 + 0.3 && Math.abs(rel.y) < 3) {
				hits += raid.hit(body, p, damage, dir, push) ? 1 : 0;
			}
		}
		return hits;
	}

	protected final void sound(SoundEvent sound, float volume, float pitch) {
		level.playSound(null, body.getX(), body.getY(), body.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
	}
}
