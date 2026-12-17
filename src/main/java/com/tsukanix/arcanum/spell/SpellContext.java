package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.mana.Mana;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;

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
	java.util.function.Predicate<ServerPlayer> holdCondition;
	private Object state;

	SpellContext(Spell spell, ServerPlayer caster) {
		this.spell = spell;
		this.caster = caster;
		this.level = caster.level();
		this.edits = new SpellWorldEdits(caster);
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
	 * les entités d'un autre monde. À appeler dans chaque boucle sur des entités.
	 */
	public boolean canAffect(Entity entity) {
		if (entity == null || entity == caster || !entity.isAlive() || entity.isRemoved() || entity.isSpectator()
				|| entity.level() != level) {
			return false;
		}
		if (entity instanceof Player target) {
			return caster.canHarmPlayer(target);
		}
		return true;
	}

	/** Nombre de ticks pendant lesquels le clic est maintenu. */
	public int heldTicks() {
		return heldTicks;
	}

	/** Nombre de ticks depuis le début du sort (continue après le relâchement). */
	public int activeTicks() {
		return activeTicks;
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

	/** Ce que vise le lanceur (bloc, ou rien), jusqu'à {@code range} blocs. Sans les liquides. */
	public HitResult aimHit(double range) {
		return caster.pick(range, 1f, false);
	}

	/** Dépense de la mana ; false si pas assez (rien n'est dépensé). */
	public boolean spendMana(float amount) {
		return Mana.trySpend(caster, amount);
	}

	/** Seule façon de modifier des blocs (docs/DESIGN-SORTS.md §5). */
	public SpellWorldEdits edits() {
		return edits;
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
