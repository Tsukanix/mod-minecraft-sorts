package com.tsukanix.arcanum.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellTiers;
import com.tsukanix.arcanum.spell.impl.ClearRainSpell;
import com.tsukanix.arcanum.spell.impl.SealedCourtSpell;
import com.tsukanix.arcanum.weapon.Chains;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Le combat (docs/COMBAT.md) : tout coup d'un sort passe par {@link #strike}, appelé par {@link SpellContext#damage}.
 * Les sorts n'ont donc rien à faire pour avoir les impacts, les réactions, le compteur de combo, l'interruption et
 * l'ouverture. La défense active est dans {@link Defense}, la protection contre les contrôles dans {@link Control}, les
 * chiffres dans {@link CombatRules}. Le serveur décide de tout.
 */
public final class Combat {
	/** Une réaction au plus par cible pendant ce temps. */
	private static final int REACTION_GAP = 20;
	/** Dégâts d'une réaction déclenchée par un sort qui ne blesse pas (Bourrasque) : part de la vie, et maximum. */
	private static final float TOUCH_PART = 0.05F;
	private static final float TOUCH_MAX = 6;
	/** Les petits coups s'oublient s'ils ne se suivent pas. */
	private static final int POISE_TICKS = 40;

	/** Prévenu de chaque coup (salle d'entraînement, raids). */
	public interface Listener {
		void hit(Hit hit);
	}

	/** Un coup reçu. {@code cast} : combientième sort différent de la suite ; {@code scale} : son multiplicateur. */
	public record Hit(@Nullable ServerPlayer attacker, LivingEntity target, @Nullable Spell spell, float amount, @Nullable Reaction reaction,
			int cast, float scale, boolean interrupted) {
	}

	private static final List<Listener> LISTENERS = new ArrayList<>();
	/** Le lancement qui frappe en ce moment, pour {@link Defense}. */
	private static @Nullable SpellContext striking;

	private Combat() {
	}

	/** Branche les paquets de combat, l'oubli des états et la suite des coups reçus. */
	public static void init() {
		CombatNetwork.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> CombatState.tickAll());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> Defense.landed(entity, source, taken));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> CombatState.forget(handler.player));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> CombatState.clear());
	}

	/** Prévenir {@code listener} de chaque coup de sort porté (ex. le journal de la salle d'entraînement). */
	public static void listen(Listener listener) {
		LISTENERS.add(listener);
	}

	/** Le sort dont un coup est en train de porter, ou null. */
	public static @Nullable SpellContext casting() {
		return striking();
	}

	static @Nullable SpellContext striking() {
		return striking;
	}

	// ------------------------------------------------------------------ coups

	/** Un coup, avec ses dégâts de base multipliés par le combat. */
	@FunctionalInterface
	public interface Blow {
		boolean deal(float scale);
	}

	/** Fait un coup de sort : réaction, suite et ouverture changent ses dégâts, puis tout ce qui suit l'impact. */
	public static boolean strike(SpellContext ctx, LivingEntity target, Blow blow) {
		CombatRules rules = CombatRules.of(target);
		CombatState s = CombatState.of(target);
		Element element = Element.of(ctx.spell());
		Reaction reaction = reaction(s, element);
		float chain = chain(s, rules, ctx);
		float scale = chain * (reaction == null ? 1 : 1 + rules.reaction()) * (s.now() < s.openUntil ? 1 + rules.openingBonus() : 1)
			* Chains.runic(ctx.caster()) * Relics.quenched(ctx.caster(), !s.chain.containsKey(ctx), s.has(Mark.WET) || s.has(Mark.CHILLED));

		float before = target.getHealth() + target.getAbsorptionAmount();
		if (!during(ctx, () -> blow.deal(scale))) {
			return false;
		}
		float amount = RaidCreature.real(target, Math.max(0, before - target.getHealth() - target.getAbsorptionAmount()));

		boolean fresh = s.chain.putIfAbsent(ctx, chain) == null;
		if (s.chainHits == 0) {
			s.chainStart = s.now();
		}
		s.chainHits++;
		s.chainDamage += amount;
		s.chainAt = s.now();
		if (reaction != null) {
			react(ctx.caster(), target, s, reaction);
		}
		if (ctx.spell().marks(ctx, target)) {
			mark(target, s, element);
		}
		int tier = SpellTiers.of(ctx.spell());
		boolean interrupted = shake(target, s, rules, amount * (reaction == Reaction.SHATTER ? 2 : 1));
		s.lastTier = tier;
		impact(ctx, target, s, element, tier, amount, reaction, chain, fresh, interrupted);
		Hit hit = new Hit(ctx.caster(), target, ctx.spell(), amount, reaction, s.chain.size(), chain, interrupted);
		LISTENERS.forEach(l -> l.hit(hit));
		return true;
	}

	private static boolean during(SpellContext ctx, BooleanSupplier blow) {
		SpellContext before = striking;
		striking = ctx;
		try {
			return blow.getAsBoolean();
		} finally {
			striking = before;
		}
	}

	/** Tous les coups d'un même lancement gardent le multiplicateur du premier. */
	private static float chain(CombatState s, CombatRules rules, SpellContext ctx) {
		if (s.now() - s.chainAt > CombatRules.CHAIN_TICKS) {
			endChain(s);
		}
		Float known = s.chain.get(ctx);
		return known != null ? known : rules.chainScale(s.chain.size() + 1);
	}

	static void endChain(CombatState s) {
		s.chain.clear();
		s.chainHits = 0;
		s.chainDamage = 0;
	}

	// ------------------------------------------------------------------ marques et réactions

	private static @Nullable Reaction reaction(CombatState s, Element element) {
		if (s.now() - s.reactionAt < REACTION_GAP) {
			return null;
		}
		for (Mark m : Mark.values()) {
			Reaction r = Reaction.of(m, element);
			if (r != null && (s.has(m) || m == Mark.WET && s.entity.isInWaterOrRain())) {
				return r;
			}
		}
		return null;
	}

	private static void mark(LivingEntity target, CombatState s, Element element) {
		Mark m = element.mark();
		if (m != null) {
			s.marks.put(m, s.now() + m.ticks);
			if (m == Mark.WET) {
				s.marks.remove(Mark.BURNING); // l'eau éteint
				target.clearFire();
			}
		}
	}

	/** Cette créature porte-t-elle cette marque ? */
	public static boolean has(LivingEntity e, Mark mark) {
		CombatState s = CombatState.get(e);
		return s != null && s.has(mark);
	}

	/** Pose une marque sans coup (zone, piège). */
	public static void mark(LivingEntity e, Mark mark) {
		mark(e, mark, mark.ticks);
	}

	/** Pose une marque sans coup, pour une durée choisie. */
	public static void mark(LivingEntity e, Mark mark, int ticks) {
		CombatState s = CombatState.of(e);
		s.marks.put(mark, s.now() + ticks);
	}

	/** Retire cette marque ; vrai si la cible la portait. */
	public static boolean unmark(LivingEntity e, Mark mark) {
		boolean fire = mark == Mark.BURNING && e.isOnFire();
		boolean had = has(e, mark);
		if (had) {
			CombatState.of(e).marks.remove(mark);
		}
		if (fire) {
			e.clearFire();
		}
		return had || fire;
	}

	private static void react(ServerPlayer caster, LivingEntity target, CombatState s, Reaction r) {
		s.reactionAt = s.now();
		s.marks.remove(r.uses);
		switch (r) {
			case OVERLOAD -> Control.root(target, 8);
			case ICEBOUND -> Control.root(target, 25);
			case BLAZE -> target.igniteForSeconds(3);
			default -> {
			}
		}
		Vec3 p = target.getBoundingBox().getCenter();
		ServerLevel level = (ServerLevel) target.level();
		double w = target.getBbWidth() * 0.5;
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, r.color, 1.5F), true, true, p.x, p.y, p.z, 26, w, target.getBbHeight() * 0.3, w, 0.35);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, r.color, 2.2F), true, true, p.x, p.y, p.z, 8, w, 0.3, w, 0.05);
		sound(level, p, r == Reaction.ICEBOUND || r == Reaction.SHATTER ? "block.glass.break" : r == Reaction.OVERLOAD ? "entity.lightning_bolt.impact"
			: r == Reaction.BLAZE ? "entity.blaze.shoot" : "item.trident.hit", 1.1F, r == Reaction.SHATTER ? 0.7F : 1.4F);
	}

	/**
	 * Un sort touche une cible sans la blesser (vent, soin d'un allié, zone) : il laisse sa marque, et peut déclencher une
	 * réaction, qui blesse un peu. Vérifier {@link SpellContext#canAffect} avant.
	 */
	public static void touch(SpellContext ctx, LivingEntity target) {
		CombatState s = CombatState.of(target);
		Element element = Element.of(ctx.spell());
		Reaction r = reaction(s, element);
		mark(target, s, element);
		if (r == null || !(target.level() instanceof ServerLevel level)) {
			return;
		}
		react(ctx.caster(), target, s, r);
		float amount = Math.min(TOUCH_MAX, target.getMaxHealth() * TOUCH_PART);
		boolean hurt = during(ctx, () -> Colosseum.hurtBy(ctx.spell(),
			() -> target.hurtServer(level, level.damageSources().indirectMagic(ctx.caster(), ctx.caster()), amount)));
		if (hurt) {
			impact(ctx, target, s, element, SpellTiers.of(ctx.spell()), amount, r, 1, true, false);
		}
	}

	// ------------------------------------------------------------------ interruption et ouverture

	/** Assez de coups rapprochés coupent un sort encore tenu. */
	private static boolean shake(LivingEntity target, CombatState s, CombatRules rules, float amount) {
		if (!(target instanceof ServerPlayer p)) {
			return false;
		}
		SpellContext casting = SpellCaster.active(p);
		if (casting == null || !casting.spell().exposed(casting) || casting.spell().mode() == CastMode.TAP || !casting.spell().interruptible()) {
			s.poise = 0;
			return false;
		}
		s.poise = s.now() - s.poiseAt > POISE_TICKS ? amount : s.poise + amount;
		s.poiseAt = s.now();
		if (s.poise < target.getMaxHealth() * rules.interruptAt(SpellTiers.of(casting.spell()))) {
			return false;
		}
		return interrupt(p);
	}

	/** Coupe le sort tenu par ce joueur et l'empêche de lancer pendant un instant. Faux s'il n'y avait rien à couper. */
	public static boolean interrupt(ServerPlayer p) {
		CombatState s = CombatState.of(p);
		s.poise = 0;
		if (!SpellCaster.interrupt(p)) {
			return false;
		}
		stagger(p, CombatRules.of(p).staggerTicks());
		sound(p.level(), p.position(), "block.beacon.deactivate", 0.9F, 1.7F);
		return true;
	}

	/** Plus de sort ni de défense pendant ce temps. */
	public static void stagger(LivingEntity e, int ticks) {
		CombatState s = CombatState.of(e);
		s.staggerUntil = Math.max(s.staggerUntil, s.now() + ticks);
		Defense.lower(e, s);
	}

	/** Ne peut rien lancer pour l'instant. */
	public static boolean staggered(LivingEntity e) {
		CombatState s = CombatState.get(e);
		return s != null && s.now() < s.staggerUntil;
	}

	/** Un sort vient d'être payé : un sort ultime laisse son lanceur ouvert un instant. */
	public static void launched(SpellContext ctx) {
		Raids.launched(ctx.caster(), ctx.spell());
		Relics.noted(ctx.caster(), ctx.spell());
		SealedCourtSpell.noted(ctx.caster());
		ClearRainSpell.noted(ctx);
		com.tsukanix.arcanum.creature.SphinxAveugle.cast(ctx.caster());
		com.tsukanix.arcanum.creature.Correcteur.noted(ctx.caster(), ctx.spell());
		if (SpellTiers.of(ctx.spell()) >= 4) {
			CombatState s = CombatState.of(ctx.caster());
			s.openUntil = s.now() + CombatRules.of(ctx.caster()).openingTicks();
		}
	}

	/** Dans l'ouverture d'un sort ultime ? */
	public static boolean open(LivingEntity e) {
		CombatState s = CombatState.get(e);
		return s != null && s.now() < s.openUntil;
	}

	// ------------------------------------------------------------------ retour

	private static void impact(SpellContext ctx, LivingEntity target, CombatState s, Element element, int tier, float amount,
			@Nullable Reaction reaction, float scale, boolean fresh, boolean interrupted) {
		// Un sort à coups rapides ne fait qu'un impact marqué toutes les 3 ticks.
		if (!fresh && reaction == null && !interrupted && s.now() - s.feedbackAt < 3) {
			return;
		}
		s.feedbackAt = s.now();
		if (target.level() instanceof ServerLevel level) {
			sound(level, target.position(), element.sound, 0.35F + 0.15F * tier, element.pitch - 0.08F * tier);
			if (tier >= 3) {
				sound(level, target.position(), "entity.player.attack.strong", 0.8F, 0.75F - 0.05F * tier);
			}
		}
		CombatHitPayload hit = new CombatHitPayload(interrupted ? CombatHitPayload.INTERRUPT : CombatHitPayload.HIT, target.getId(), amount, tier,
			reaction == null ? -1 : reaction.ordinal(), s.chain.size(), s.chainDamage, scale, ctx.spell().id(), ctx.caster().getScoreboardName(), false);
		send(ctx.caster(), hit);
		if (target instanceof ServerPlayer victim) {
			send(victim, hit.received());
		}
	}

	static void send(ServerPlayer p, CombatHitPayload payload) {
		if (ServerPlayNetworking.canSend(p, CombatHitPayload.TYPE)) {
			ServerPlayNetworking.send(p, payload);
		}
	}

	static void sound(ServerLevel level, Vec3 at, String vanillaId, float volume, float pitch) {
		SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(vanillaId));
		level.playSound(null, at.x, at.y, at.z, event, SoundSource.PLAYERS, volume, Math.clamp(pitch, 0.5F, 2F));
	}

	/** Oublie tout l'état de combat de cette créature (réapparition, fin de partie, tests). */
	public static void reset(LivingEntity e) {
		CombatState.forget(e);
	}
}
