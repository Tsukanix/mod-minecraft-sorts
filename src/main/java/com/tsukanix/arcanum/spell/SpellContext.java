package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.SpellColors;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Ce qu'un sort reçoit pendant qu'il est actif. Un contexte par lancement. */
public final class SpellContext {
	private final Spell spell;
	private final ServerPlayer caster;
	/** Monde où le sort a été lancé. Si le lanceur change de dimension, le sort est annulé (SpellCaster). */
	private final ServerLevel level;
	private final SpellWorldEdits edits;
	int heldTicks;
	int activeTicks;
	boolean held = true;
	boolean keepAlive;
	boolean ended;
	boolean cancelled;
	private boolean echo;
	/** Payé, donc vraiment lancé. */
	boolean fired;
	/** Compte de dégâts de ce lancement dans une partie de Colisée, ou null. */
	com.tsukanix.arcanum.arena.ArenaDamage.Cast arenaCast;
	/** À faire si le sort finit sans avoir été payé. */
	Runnable unused;
	/** Vague 8b : clic gauche, clic droit et Q vont au sort tant qu'il dure (voir {@link #useControls()}). */
	boolean controls;
	/** Clic droit maintenu après le lancement (sort à contrôles). */
	boolean using;
	java.util.function.Predicate<ServerPlayer> holdCondition;
	private Object state;
	private FxScope fx;
	private MagicCircle castCircle;
	private boolean castCircleReleased;

	public SpellContext(Spell spell, ServerPlayer caster) {
		this.spell = spell;
		this.caster = caster;
		this.level = caster.level();
		this.edits = new SpellWorldEdits(caster);
	}

	/**
	 * Le même sort, renvoyé par {@code by} (Paume-miroir) : mêmes dégâts, même élément et même part de vie au Colisée, mais à son
	 * nom et avec son propre compte. Sert seulement à {@link #damage}.
	 */
	public SpellContext echo(ServerPlayer by) {
		SpellContext c = new SpellContext(spell, by);
		c.echo = true;
		c.arenaCast = com.tsukanix.arcanum.arena.Colosseum.echo(by, spell);
		return c;
	}

	public boolean isEcho() {
		return echo;
	}

	public Spell spell() {
		return spell;
	}

	public ServerPlayer caster() {
		return caster;
	}

	public ServerLevel level() {
		return level;
	}

	/**
	 * Le sort a-t-il le droit d'agir sur cette entité (dégâts, poussée, aspiration, gel…) ?
	 * Refuse : le lanceur lui-même, les entités mortes ou retirées, les spectateurs,
	 * les joueurs quand le JcJ est désactivé (règle « pvp ») ou que les équipes l'interdisent,
	 * les villageois de Hautaccord, les bêtes apprivoisées ou montées, un combattant du Colisée encore protégé, les entités d'un autre monde. À appeler dans chaque boucle sur des entités.
	 */
	public boolean canAffect(Entity entity) {
		if (entity == null || entity == caster || !entity.isAlive() || entity.isRemoved() || entity.isSpectator()
				|| entity.level() != level) {
			return false;
		}
		if (entity instanceof Player target) {
			return caster.canHarmPlayer(target) && !com.tsukanix.arcanum.arena.Colosseum.isProtected(target);
		}
		if (entity instanceof com.tsukanix.arcanum.summon.Summon summon) {
			return summon.hostileTo(caster); // ni la sienne, ni celle d'un allié
		}
		if (entity instanceof com.tsukanix.arcanum.city.Citizen) {
			return false; // un villageois de Hautaccord : on ne se bat pas dans sa rue
		}
		if (entity instanceof com.tsukanix.arcanum.summon.InkDouble copy) {
			return copy.hostileTo(caster);
		}
		if (com.tsukanix.arcanum.combat.Beasts.kept(entity)) {
			return entity instanceof net.minecraft.world.entity.Mob pet && pet.getTarget() == caster; // une bête apprivoisée ou montée, sauf si elle attaque
		}
		return true;
	}

	/**
	 * Dégâts magiques du lanceur sur une cible, multipliés par {@link SpellDamage#multiplier()} (×2,5).
	 * Tous les sorts passent par ici : un seul réglage pour tout le mod. Vérifier {@link #canAffect} avant.
	 */
	public boolean damage(LivingEntity target, float base) {
		if (com.tsukanix.arcanum.spell.impl.MirrorPalmSpell.catches(this, target, base)) {
			return false; // renvoyé vers son tireur
		}
		if (com.tsukanix.arcanum.spell.impl.StoneCohortSpell.covers(this, target)) {
			return false; // arrêté par un bouclier de pierre
		}
		if (com.tsukanix.arcanum.spell.impl.OathBellSpell.seals(this, target) || com.tsukanix.arcanum.spell.impl.CopperSwarmSpell.covers(this, target)) {
			return false; // rien ne sort de la cloche ; un insecte s'est jeté sur le trait
		}
		// Combos, réactions et ouverture : docs/COMBAT.md.
		return com.tsukanix.arcanum.combat.Combat.strike(this, target, scale -> deal(target, base * scale));
	}

	/** Le sort touche cette cible sans la blesser : il laisse la marque de son élément. Vérifier {@link #canAffect} avant. */
	public void touch(LivingEntity target) {
		com.tsukanix.arcanum.combat.Combat.touch(this, target);
	}

	private boolean deal(LivingEntity target, float base) {
		if (com.tsukanix.arcanum.arena.Colosseum.decides(target)) {
			return com.tsukanix.arcanum.arena.Colosseum.strike(arenaCast, caster, target, spell, base);
		}
		return com.tsukanix.arcanum.arena.Colosseum.hurtBy(spell,
			() -> target.hurtServer(level, level.damageSources().indirectMagic(caster, caster), base * SpellDamage.multiplier()));
	}

	/**
	 * Dégâts d'un sort ultime. Hors du Colisée : comme {@link #damage}. Entre combattants : {@code fraction} du sort complet,
	 * au maximum en plein centre et de moins en moins vers le bord.
	 */
	public boolean blast(LivingEntity target, float base, float fraction, double distance, double radius) {
		if (com.tsukanix.arcanum.arena.Colosseum.decides(target)) {
			return com.tsukanix.arcanum.combat.Combat.strike(this, target,
				scale -> com.tsukanix.arcanum.arena.Colosseum.blast(arenaCast, caster, target, spell, fraction * scale, distance, radius));
		}
		return damage(target, base);
	}

	/** Nombre de ticks pendant lesquels le clic est maintenu. */
	public int heldTicks() {
		return heldTicks;
	}

	/** Nombre de ticks depuis le début du sort (continue après le relâchement). */
	public int activeTicks() {
		return activeTicks;
	}

	/**
	 * Le sort prend les commandes tant qu'il dure, même après le relâchement : clic gauche = {@link Spell#onSecondary},
	 * clic droit = {@link Spell#onUse} / {@link Spell#onUseRelease}, Q = {@link Spell#onAbility} (bâton en main). Le
	 * client est prévenu par {@link SpellControls} ; Minecraft n'attaque, ne casse et ne jette plus rien avec le bâton.
	 */
	public void useControls() {
		controls = true;
	}

	public boolean hasControls() {
		return controls;
	}

	/**
	 * Le sort n'attend plus le clic : il continue seul jusqu'à {@link #end()} et ne se coupe plus (ex. Orgue des tempêtes à sa
	 * première note, même si le joueur tient encore le clic).
	 */
	public void letGo() {
		held = false;
		keepAlive = true;
		holdCondition = null;
	}

	/** Clic droit maintenu après le lancement (sort à contrôles) ? */
	public boolean isUsing() {
		return using;
	}

	/** Le clic est-il encore maintenu ? */
	public boolean isHeld() {
		return held;
	}

	/** Charge entre 0 et 1 : heldTicks / chargeTicks (ou castTicks). */
	public float charge() {
		SpellStats s = spell.stats();
		int full = s.chargeTicks() > 0 ? s.chargeTicks() : s.castTicks();
		return full <= 0 ? 1f : Math.min(1f, (float) heldTicks / full);
	}

	/** Ce que vise le lanceur (bloc, ou rien), jusqu'à {@code range} blocs, un peu plus avec la Pierre-plume. Sans les liquides. */
	public HitResult aimHit(double range) {
		return caster.pick(range * Infusion.reach(caster, spell), 1f, false);
	}

	/** Dépense de la mana ; false si pas assez (rien n'est dépensé). */
	public boolean spendMana(float amount) {
		boolean paid = Mana.trySpend(caster, amount);
		fired |= paid;
		return paid;
	}

	/** Seule façon de modifier des blocs (docs/DESIGN-SORTS.md §5). */
	public SpellWorldEdits edits() {
		return edits;
	}

	/**
	 * Effets visuels de ce lancement (cercles magiques, débris) : docs/PROMPT-ANIMATIONS.md.
	 * Tout ce qui est créé ici est refermé et supprimé automatiquement à la fin du sort.
	 */
	public FxScope fx() {
		if (fx == null) {
			fx = new FxScope(level, caster.getUUID()).setDefaultStyle(spell.id().getPath()); // cercles au style du sort
		}
		return fx;
	}

	/** Couleur du sort ({@link SpellColors}). */
	public int color() {
		return SpellColors.of(spell.id().getPath());
	}

	/**
	 * Cercle de lancement automatique, au sol sous le lanceur : grandit et accélère avec la charge,
	 * éclate au relâchement. null s'il n'existe pas (plafond atteint) ou est déjà fermé.
	 * Un sort qui fait sa propre mise en scène peut le modifier, ou le fermer : {@code ctx.castCircle().close(0)}.
	 */
	public MagicCircle castCircle() {
		return castCircle == null || castCircle.isRemoved() ? null : castCircle;
	}

	// ---------- Cercle de lancement (appelé par SpellCaster ; une erreur d'effet n'arrête jamais un sort) ----------

	void openCastCircle() {
		try {
			castCircle = fx().groundCircle(feet(), 1.4F, color());
		} catch (RuntimeException e) {
			Arcanum.LOGGER.error("Cercle de lancement de {} : exception", spell.id(), e);
		}
	}

	void tickCastCircle() {
		MagicCircle c = castCircle();
		if (c == null || castCircleReleased) {
			return;
		}
		if (held) {
			float k = charge();
			c.moveTo(feet()).setCharge(k).setRadius(1.4F + 0.8F * k);
			// Runes qui montent du cercle pendant la charge (particules maison).
			if (activeTicks % 2 == 0) {
				double a = level.getRandom().nextDouble() * Math.PI * 2;
				double r = c.radius() * (0.6 + 0.35 * level.getRandom().nextDouble());
				Vec3 at = feet().add(Math.cos(a) * r, 0.1, Math.sin(a) * r);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.RUNE, color(), 1F), at.x, at.y, at.z, 0, 0, 1, 0, 0.04 + 0.04 * k);
			}
		} else {
			castCircleReleased = true;
			c.flash().close(10);
		}
	}

	void closeFx() {
		try {
			MagicCircle c = castCircle();
			if (c != null && !castCircleReleased) {
				c.flash();
			}
			if (fx != null) {
				fx.close();
			}
		} catch (RuntimeException e) {
			Arcanum.LOGGER.error("Effets de {} : exception à la fermeture", spell.id(), e);
		}
	}

	private Vec3 feet() {
		return caster.position().add(0, 0.06, 0);
	}

	/** Données propres au sort pendant qu'il est actif (ce que le sort veut). */
	@SuppressWarnings("unchecked")
	public <T> T state() {
		return (T) state;
	}

	public void setState(Object state) {
		this.state = state;
	}

	/**
	 * Le sort reste actif après l'appui (TAP) ou le relâchement : onTick continue d'être appelé
	 * jusqu'à {@link #end()}. Exemple : la tornade du Cyclone qui continue seule.
	 */
	public void keepAlive() {
		this.keepAlive = true;
	}

	/** Le sort se termine à la fin de ce tick (raison RELEASED, le cooldown démarre). */
	public void end() {
		this.keepAlive = false;
		this.ended = true;
	}

	/** Le sort s'arrête sans effet (raison CANCELLED, pas de cooldown). Ex. condition non remplie. */
	public void cancel() {
		end();
		this.cancelled = true;
	}
}
