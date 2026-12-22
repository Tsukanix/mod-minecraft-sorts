package com.tsukanix.arcanum.spell.impl;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.tsukanix.arcanum.spell.SpellContext;

/** Outils communs aux sorts de l'équipe J : visée, cônes, poussée, sons. Tout est côté serveur. */
final class SpellFx {
	private SpellFx() {
	}

	/**
	 * Bout du bâton : devant, à droite et en dessous des yeux, là où le bâton est tenu à l'écran (vague 9 : avant, il était
	 * au centre de la vue, et tout ce qui s'y formait pendant la charge empêchait de viser).
	 */
	static Vec3 staffTip(ServerPlayer caster) {
		return hand(caster, 0.9, 0.5, 0.45);
	}

	/** Droite de l'écran du joueur (horizontale ; valable même en regardant droit en haut ou en bas). */
	static Vec3 right(ServerPlayer p) {
		double yaw = Math.toRadians(p.getYRot());
		return new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
	}

	/** Haut de l'écran du joueur (perpendiculaire au regard). */
	static Vec3 up(ServerPlayer p) {
		return right(p).cross(p.getLookAngle().normalize());
	}

	/** Point dans le repère de la vue : {@code ahead} devant les yeux, {@code toRight} à droite, {@code down} en dessous. */
	static Vec3 hand(ServerPlayer p, double ahead, double toRight, double down) {
		return p.getEyePosition().add(p.getLookAngle().normalize().scale(ahead)).add(right(p).scale(toRight)).add(up(p).scale(-down));
	}

	/** Le point visé (bloc touché, sinon au bout de la portée), sans les liquides. */
	static Vec3 aimPoint(SpellContext ctx, double range) {
		var hit = ctx.aimHit(range);
		ServerPlayer p = ctx.caster();
		return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS
			? p.getEyePosition().add(p.getLookAngle().normalize().scale(range)) : hit.getLocation();
	}

	/** Le sol sous ce point (ou un peu au-dessus), à {@code up} et {@code down} blocs près ; sinon le point lui-même. */
	static Vec3 ground(ServerLevel level, Vec3 at, int up, int down) {
		for (int dy = up; dy >= -down; dy--) {
			BlockPos p = BlockPos.containing(at.x, at.y + 0.05 + dy, at.z);
			if (!level.isLoaded(p)) {
				return at;
			}
			var shape = level.getBlockState(p.below()).getCollisionShape(level, p.below());
			if (!shape.isEmpty() && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
				return new Vec3(at.x, p.getY() - 1 + shape.max(net.minecraft.core.Direction.Axis.Y), at.z);
			}
		}
		return at;
	}

	/**
	 * Première entité que le sort a le droit de toucher ({@link SpellContext#canAffect}: ni le lanceur, ni un
	 * spectateur, ni un joueur protégé par le PvP) sur le segment from → to, ou null.
	 */
	static LivingEntity firstEntityOnLine(SpellContext ctx, Vec3 from, Vec3 to, double margin) {
		LivingEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.0 + margin),
				ctx::canAffect)) {
			var clip = e.getBoundingBox().inflate(margin).clip(from, to);
			if (clip.isPresent() && from.distanceToSqr(clip.get()) < bestDist) {
				bestDist = from.distanceToSqr(clip.get());
				best = e;
			}
		}
		return best;
	}

	/** Comme {@link #firstEntityOnLine}, mais compte aussi une cible collée, dont la boîte contient déjà {@code from}. */
	static LivingEntity firstTouched(SpellContext ctx, Vec3 from, Vec3 to, double margin) {
		LivingEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(margin), ctx::canAffect)) {
			AABB box = e.getBoundingBox().inflate(margin);
			double d = box.contains(from) ? 0 : box.clip(from, to).map(from::distanceToSqr).orElse(Double.MAX_VALUE);
			if (d < bestDist) {
				bestDist = d;
				best = e;
			}
		}
		return best;
	}

	/**
	 * Avant un coup d'un sort à plusieurs coups : dès le deuxième du même lancement, l'invulnérabilité de Minecraft ne
	 * l'arrête plus. Elle vaut toujours pour le premier.
	 */
	static void again(LivingEntity e, java.util.Set<LivingEntity> struck) {
		if (!struck.add(e)) {
			e.damageCooldownTime = 0;
		}
	}

	/** Pour un piège. Les bêtes paisibles passent : il attend un joueur adverse, un monstre, ou une bête qui attaque. */
	static boolean hostile(SpellContext ctx, LivingEntity e) {
		return ctx.canAffect(e) && (e instanceof net.minecraft.world.entity.player.Player || e instanceof net.minecraft.world.entity.monster.Enemy
			|| e instanceof net.minecraft.world.entity.decoration.Mannequin || e.entityTags().contains(com.tsukanix.arcanum.combat.CombatRules.PVP_TAG)
			|| e.entityTags().contains(com.tsukanix.arcanum.combat.CombatRules.RAID_TAG) || e instanceof net.minecraft.world.entity.Mob m && m.getTarget() != null);
	}

	/** Le point est-il dans le cône (sommet aux yeux du lanceur, axe = regard) ? */
	static boolean inCone(ServerPlayer caster, Vec3 point, double range, double halfAngleDeg) {
		Vec3 to = point.subtract(caster.getEyePosition());
		double dist = to.length();
		return dist <= range && dist > 1.0E-4
			&& to.normalize().dot(caster.getLookAngle().normalize()) >= Math.cos(Math.toRadians(halfAngleDeg));
	}

	static boolean inCone(ServerPlayer caster, BlockPos pos, double range, double halfAngleDeg) {
		return inCone(caster, Vec3.atCenterOf(pos), range, halfAngleDeg);
	}

	/** Entités vivantes que le sort a le droit de toucher ({@link SpellContext#canAffect}) dans le cône. */
	static List<LivingEntity> livingInCone(SpellContext ctx, double range, double halfAngleDeg) {
		ServerPlayer caster = ctx.caster();
		return ctx.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range),
			e -> ctx.canAffect(e) && inCone(caster, e.getBoundingBox().getCenter(), range, halfAngleDeg));
	}

	/** Particules réparties au hasard dans le cône, qui filent dans la direction du regard. */
	static void coneParticles(ServerLevel level, ServerPlayer caster, ParticleOptions particle, int count, double range,
			double halfAngleDeg, double speed) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		var random = level.getRandom();
		for (int i = 0; i < count; i++) {
			double d = 1.0 + random.nextDouble() * (range - 1.0);
			double spread = d * Math.tan(Math.toRadians(halfAngleDeg)) * 0.9;
			Vec3 p = eye.add(look.scale(d)).add((random.nextDouble() - 0.5) * spread, (random.nextDouble() - 0.5) * spread,
				(random.nextDouble() - 0.5) * spread);
			level.sendParticles(particle, p.x, p.y, p.z, 0, look.x, look.y, look.z, speed);
		}
	}

	private static final Identifier PLANTED = com.tsukanix.arcanum.Arcanum.id("planted");

	/** Le lanceur ne peut plus ni marcher ni sauter, ou le peut de nouveau. À défaire dans onEnd. */
	static void plant(ServerPlayer p, boolean on) {
		for (var type : List.of(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH)) {
			var a = p.getAttribute(type);
			if (a == null) {
				continue;
			}
			if (on) {
				a.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(PLANTED, -1,
					net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			} else {
				a.removeModifier(PLANTED);
			}
		}
	}

	/** Change la vitesse de marche ({@code -0.4} : 40 % de moins) ; 0 la rend. {@code name} : un par sort. À défaire dans onEnd. */
	static void speed(LivingEntity e, String name, double part) {
		var a = e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		if (a == null) {
			return;
		}
		Identifier id = com.tsukanix.arcanum.Arcanum.id("speed_" + name);
		if (part == 0) {
			a.removeModifier(id);
		} else {
			a.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, part,
				net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	/** Pousse une entité. Pour un joueur, envoie aussi sa nouvelle vitesse à son client. */
	static void push(Entity e, Vec3 force) {
		e.push(force.x, force.y, force.z);
		if (e instanceof ServerPlayer player) {
			player.connection.send(new ClientboundSetEntityMotionPacket(player));
		}
	}

	/** Remplace la vitesse d'une entité. Pour un joueur, l'envoie aussi à son client. */
	static void motion(Entity e, Vec3 v) {
		e.setDeltaMovement(v);
		if (e instanceof ServerPlayer player) {
			player.connection.send(new ClientboundSetEntityMotionPacket(player));
		}
	}

	/** Joue un de nos sons ({@code sounds.json}). */
	static void ownSound(ServerLevel level, Vec3 at, String name, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, SoundEvent.createVariableRangeEvent(com.tsukanix.arcanum.Arcanum.id(name)), SoundSource.PLAYERS,
			volume, pitch);
	}

	/** Joue un son vanilla par son identifiant (ex. « block.glass.break »). Provisoire, en attendant nos sons. */
	static void sound(ServerLevel level, Vec3 at, String vanillaId, float volume, float pitch) {
		SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft", vanillaId));
		level.playSound(null, at.x, at.y, at.z, event, SoundSource.PLAYERS, volume, pitch);
	}

	static float lerp(float t, float min, float max) {
		return min + (max - min) * t;
	}

	static double lerp(float t, double min, double max) {
		return min + (max - min) * t;
	}
}
