package com.tsukanix.arcanum.spell.impl;

import java.util.EnumSet;
import java.util.Set;

import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.particle.SoftParticles;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Colosse spectral (vague 8b, demande de Tsukanix) — TAP, sort à contrôles de 30 s.
 *
 * <p>Le lanceur s'élève de 4 blocs et se retrouve <b>dans la poitrine d'un géant spectral</b> de 12 blocs, aux
 * proportions d'un personnage de Minecraft (tête, buste, deux bras, deux jambes, multipliés par 6), qui se forme
 * autour de lui morceau par morceau. Pendant 30 s, bâton en main :
 * <ul>
 * <li><b>clic gauche</b> : coup d'épée du géant, 11 blocs devant et jusqu'à 50 blocs de haut (20 de base, végétation
 * fauchée) ;</li>
 * <li><b>Saut</b> : le géant bondit d'environ 20 blocs ;</li>
 * <li><b>clic droit maintenu</b> : garde. L'épée se dresse devant le géant et un bouclier de runes s'ouvre : aucun dégât
 * subi, projectiles renvoyés, ennemis repoussés ;</li>
 * <li><b>Q</b> : le géant crache du feu (2,5 s, cône de 18 blocs, 6 de base tous les 5 ticks, il enflamme).</li>
 * </ul>
 * Vague 9 : le lanceur <b>se déplace</b> (vol lent, entre 3 et 6 blocs au-dessus du sol) et le géant marche avec lui, les
 * pieds au sol ; ses morceaux sont <b>translucides</b> (textures giant_ghost_*, tools/textures/hd/colosse_translucide.ps1)
 * pour voir où l'on va. Il ne recule pas sous les coups ; à la fin, il redescend en chute lente.
 * En vue à la première personne, on voit les bras et l'épée du géant autour de soi : le buste et la tête, vus de
 * l'intérieur, ne cachent rien (faces arrière non dessinées).
 */
public class SpectralColossusSpell extends Spell {
	private static final SpellStats STATS = SpellStats.tap(60, 100, 24);
	static final int DURATION = 600;
	static final int RISE_TICKS = 24;
	static final double HOVER = 4.0;
	/** Vague 9 : vitesse de vol (le vol créatif est à 0,05) et bande de hauteur permise au-dessus du sol. */
	static final float FLY_SPEED = 0.03F;
	static final double BAND_LOW = 3.0;
	static final double BAND_HIGH = 6.0;
	/** Le sol suivi par les pieds du géant monte ou descend d'au plus ce pas par tick (relief lissé). */
	static final double GROUND_STEP = 0.35;
	/** Recalage en hauteur : seuls Y et la vitesse verticale changent (position, vitesse horizontale et regard gardés). */
	private static final Set<Relative> ONLY_Y = EnumSet.of(Relative.X, Relative.Z, Relative.Y_ROT, Relative.X_ROT,
		Relative.DELTA_X, Relative.DELTA_Z, Relative.ROTATE_DELTA);
	/** Le géant : un personnage de 32 px (2 blocs) multiplié par 6. */
	static final float SCALE = 6F;
	static final float SWORD_SCALE = 5F;
	static final int SLASH_TICKS = 16;
	static final int BREATH_TICKS = 50;
	static final int BREATH_COOLDOWN = 30;
	static final double SLASH_REACH = 11;
	/** Le coup d'épée fend l'air jusqu'à cette hauteur (demande de Tsukanix). */
	static final int SLASH_HEIGHT = 50;
	/** Saut du géant (touche Saut) : vitesse de départ, soit environ 20 blocs de haut ; durée maximale. */
	static final double LEAP_SPEED = 2.0;
	static final int LEAP_MAX_TICKS = 120;
	static final double BREATH_RANGE = 18;
	static final double BREATH_COS = Math.cos(Math.toRadians(18));
	static final int MAX_FIRES = 24;
	/** La musique s'entend jusqu'à cette distance du lanceur. */
	static final double MUSIC_RADIUS = 64;
	static final int VIOLET = 0x7B2FBE;
	static final int LILAC = 0xB57BFF;
	static final int EDGE = 0xE6D2FF;
	private static final Identifier STEADY = Arcanum.id("spectral_colossus_steady");

	/** Points d'attache dans le repère du géant (blocs ; origine au sol sous le lanceur, +X = gauche, +Z = devant). */
	static final float SHOULDER_X = 2.25F;
	static final float SHOULDER_Y = 9F;
	static final float HIP_X = 0.75F;
	static final float HIP_Y = 4.5F;
	static final float NECK_Y = 9F;
	/** Main : 10 px sous l'épaule dans le modèle du bras. */
	static final float HAND = 10F / 16F * SCALE;
	static final float GRIP = Mth.HALF_PI;

	public SpectralColossusSpell() {
		super(Arcanum.id("spectral_colossus"));
	}

	@Override
	public CastMode mode() {
		return CastMode.TAP;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.COLOSSUS_RISE, SpellMusic.COLOSSUS_RISE_TICKS,
			SpellMusic.COLOSSUS_MARCH, SpellMusic.COLOSSUS_MARCH_TICKS, SpellMusic.COLOSSUS_END);
		float yaw;
		double groundY;
		double anchorX;
		double anchorZ;
		FxModel head;
		FxModel body;
		FxModel armL;
		FxModel armR;
		FxModel legL;
		FxModel legR;
		FxModel sword;
		MagicCircle guardCircle;
		/** Ticks depuis le début du coup d'épée ; -1 = aucun. */
		int slash = -1;
		/** Ticks depuis le début du souffle ; -1 = aucun. */
		int breath = -1;
		int breathCooldown;
		/** Ticks depuis le début du saut ; -1 = au sol. */
		int leap = -1;
		boolean jumpWasDown;
		double leapY;
		int fires;
		boolean guarding;
		boolean flightGranted;
		/** Marche du géant : phase et amplitude du pas, dernière position du lanceur. */
		float stride;
		float strideAmp;
		double lastX;
		double lastZ;
		boolean prevMayfly;
		boolean prevFlying;
		float prevFlySpeed;
	}

	// ---------- Lancement ----------

	@Override
	public void onPress(SpellContext ctx) {
		ServerPlayer caster = ctx.caster();
		ServerLevel level = ctx.level();
		ctx.keepAlive();
		ctx.useControls();
		ctx.fx().allowUpTo(64);
		State s = new State();
		s.yaw = yawOf(caster);
		Vec3 feet = caster.position();
		Vec3 ground = caster.onGround() ? feet : ThunderDragonSpell.groundBelow(level, feet.add(0, 0.5, 0), 8);
		s.groundY = ground != null ? ground.y : feet.y;
		s.anchorX = feet.x;
		s.anchorZ = feet.z;
		s.lastX = feet.x;
		s.lastZ = feet.z;
		ctx.setState(s);
		s.music.start(level, caster, MUSIC_RADIUS);

		// Le joueur calcule lui-même son mouvement : on lui donne le vol, lent (le géant marche avec lui).
		Abilities ab = caster.getAbilities();
		s.prevMayfly = ab.mayfly;
		s.prevFlying = ab.flying;
		s.prevFlySpeed = ab.getFlyingSpeed();
		ab.mayfly = true;
		ab.flying = true;
		ab.setFlyingSpeed(FLY_SPEED);
		caster.onUpdateAbilities();
		s.flightGranted = true;
		AttributeInstance kb = caster.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
		if (kb != null) {
			kb.addOrUpdateTransientModifier(new AttributeModifier(STEADY, 1.0, AttributeModifier.Operation.ADD_VALUE));
		}

		Vec3 base = new Vec3(s.anchorX, s.groundY, s.anchorZ);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, LILAC, 1F), true, true, base.x, base.y + 0.15, base.z, 0,
			8, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.6F), true, true, base.x, base.y + 1, base.z, 50,
			2.5, 0.6, 2.5, 0.1);
		ScreenFx.flash(level, feet, 10, 0.25F, VIOLET);
		ScreenFx.shake(level, feet, 24, 0.6F, 10);
		SpellFx.sound(level, feet, "entity.warden.emerge", 1.2F, 0.8F);
		SpellFx.sound(level, feet, "block.respawn_anchor.charge", 1.0F, 0.5F);
		SpellFx.sound(level, feet, "entity.ravager.roar", 0.7F, 0.5F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		int t = ctx.activeTicks();
		if (t >= DURATION) {
			ctx.end();
			return;
		}
		s.music.tick(level);
		hover(level, caster, s, t);
		s.yaw = approachAngle(s.yaw, yawOf(caster), 0.25F);
		stride(caster, s);
		form(ctx, s, t);

		Vec3 base = base(caster, s);
		if (s.slash >= 0) {
			tickSlash(ctx, s, base);
		} else if (s.guarding) {
			tickGuard(ctx, s, base, t);
		} else if (t % 2 == 0) {
			Pose p = idle(s, t, caster);
			apply(s, base, p, 3);
		}
		if (s.slash < 0) {
			// En marche, les jambes sont reposées tous les 2 ticks (pas fluide) ; à l'arrêt, tous les 4.
			int every = s.strideAmp > 0.03F ? 2 : 4;
			move(s.legL, base, t % every == 0 ? leg(s, false) : null, every);
			move(s.legR, base, t % every == 0 ? leg(s, true) : null, every);
			move(s.body, base, t % 4 == 0 ? body(s, t) : null, 4);
		}
		// Le géant suit le lanceur : chaque morceau suit la nouvelle base à chaque tick, même sans nouvelle pose.
		move(s.armL, base, null, 0);
		move(s.armR, base, null, 0);
		move(s.sword, base, null, 0);
		move(s.legL, base, null, 0);
		move(s.legR, base, null, 0);
		move(s.body, base, null, 0);
		if (s.breath >= 0) {
			tickBreath(ctx, s, base);
		} else if (s.breathCooldown > 0) {
			s.breathCooldown--;
		}
		move(s.head, base, t % 2 == 0 ? head(s, caster, t) : null, 3);

		aura(ctx, s, base, t);
		deflect(ctx, s.guarding ? 9 : 6);
		if (t % 10 == 0) {
			caster.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 30,
				Colosseum.colossusResistance(caster, s.guarding, s.guarding ? 4 : 1), false, false, true), caster);
		}
		if (t % 20 == 0) {
			ScreenFx.vignette(level, caster.position(), 1.5, 0.3F, VIOLET, 24);
		}
		if (t % 30 == 0) {
			SpellFx.sound(level, caster.position(), "block.fire.ambient", 1.0F, 0.5F);
		}
		if (t % 40 == 20) {
			SpellFx.sound(level, caster.position(), "entity.warden.heartbeat", 0.7F, 0.7F);
		}
		if (t == DURATION - 60) {
			SpellFx.sound(level, caster.position(), "block.beacon.deactivate", 1.0F, 0.6F); // il reste 3 s
		}
	}

	/**
	 * Montée de 4 blocs, puis vol lent libre (vague 9) : le géant se place sous le lanceur, ses pieds suivent le relief
	 * (lissé), et le lanceur reste entre {@link #BAND_LOW} et {@link #BAND_HIGH} blocs au-dessus du sol (recalé en
	 * hauteur seulement s'il en sort : sa course n'est pas coupée).
	 */
	private static void hover(ServerLevel level, ServerPlayer caster, State s, int t) {
		if (s.leap >= 0) {
			tickLeap(level, caster, s);
			return;
		}
		boolean jump = caster.getLastClientInput().jump();
		boolean pressed = jump && !s.jumpWasDown;
		s.jumpWasDown = jump;
		if (pressed && t >= RISE_TICKS) {
			startLeap(level, caster, s);
			return;
		}
		Abilities ab = caster.getAbilities();
		if (!ab.mayfly || !ab.flying || ab.getFlyingSpeed() != FLY_SPEED) {
			ab.mayfly = true;
			ab.flying = true;
			ab.setFlyingSpeed(FLY_SPEED);
			caster.onUpdateAbilities();
		}
		s.anchorX = caster.getX();
		s.anchorZ = caster.getZ();
		Vec3 ground = ThunderDragonSpell.groundBelow(level, caster.position().add(0, 0.5, 0), BAND_HIGH + 8);
		if (ground != null) {
			s.groundY += Math.clamp(ground.y - s.groundY, -GROUND_STEP, GROUND_STEP);
		}
		double y = caster.getY();
		double target = s.groundY + HOVER;
		if (t < RISE_TICKS) {
			if (y < target - 0.05) {
				caster.setDeltaMovement(0, Math.min(0.42, (target - y) * 0.35 + 0.06), 0);
				caster.connection.send(new ClientboundSetEntityMotionPacket(caster));
			}
			caster.resetFallDistance();
			return;
		}
		double low = s.groundY + BAND_LOW;
		double high = s.groundY + BAND_HIGH;
		if (y < low - 0.05 || y > high + 0.05) {
			double to = Math.clamp(y, low, high);
			caster.connection.teleport(new PositionMoveRotation(new Vec3(0, to, 0), Vec3.ZERO, 0F, 0F), ONLY_Y);
		}
		caster.resetFallDistance();
	}

	/** Bond : le vol est coupé, le lanceur suit une vraie courbe de saut (calculée par son jeu, donc fluide). */
	private static void startLeap(ServerLevel level, ServerPlayer caster, State s) {
		s.leap = 0;
		s.leapY = caster.getY();
		Abilities ab = caster.getAbilities();
		ab.mayfly = false;
		ab.flying = false;
		caster.onUpdateAbilities();
		// L'élan garde la course en cours, un peu amplifiée.
		double dx = Math.clamp((caster.getX() - s.lastX) * 2, -1.2, 1.2);
		double dz = Math.clamp((caster.getZ() - s.lastZ) * 2, -1.2, 1.2);
		caster.setDeltaMovement(dx, LEAP_SPEED, dz);
		caster.connection.send(new ClientboundSetEntityMotionPacket(caster));
		stomp(level, new Vec3(caster.getX(), s.groundY, caster.getZ()), 0.5F);
		SpellFx.sound(level, caster.position(), "entity.ender_dragon.flap", 1.5F, 0.6F);
	}

	private static void tickLeap(ServerLevel level, ServerPlayer caster, State s) {
		s.leap++;
		s.anchorX = caster.getX();
		s.anchorZ = caster.getZ();
		double y = caster.getY();
		double fall = s.leapY - y;
		s.leapY = y;
		caster.resetFallDistance();
		Vec3 ground = ThunderDragonSpell.groundBelow(level, caster.position().add(0, 0.5, 0), 48);
		boolean landed = s.leap > 4 && fall >= 0 && ground != null && y <= ground.y + HOVER + fall;
		if (!landed && s.leap < LEAP_MAX_TICKS) {
			s.groundY = y - HOVER; // le géant est en l'air avec lui
			return;
		}
		s.leap = -1;
		if (landed) {
			s.groundY = ground.y;
			stomp(level, new Vec3(s.anchorX, ground.y, s.anchorZ), 1F);
		}
		Abilities ab = caster.getAbilities();
		ab.mayfly = true;
		ab.flying = true;
		ab.setFlyingSpeed(FLY_SPEED);
		caster.onUpdateAbilities();
		caster.setDeltaMovement(Vec3.ZERO);
		caster.connection.send(new ClientboundSetEntityMotionPacket(caster));
	}

	/** Pieds du géant qui quittent ou frappent le sol : onde, poussière, secousse (sans dégâts). */
	private static void stomp(ServerLevel level, Vec3 at, float force) {
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, LILAC, 1F), true, true, at.x, at.y + 0.2, at.z, 0, 8 * force, 0, 0, 1);
		level.sendParticles(SoftParticles.CLOUD, true, true, at.x, at.y + 0.3, at.z, (int) (40 * force), 2.5, 0.2, 2.5, 0.1);
		ScreenFx.shake(level, at, 24, force, 10);
		SpellFx.sound(level, at, "entity.generic.explode", force, 0.6F);
	}

	/** Le pas du géant : la phase avance avec la distance parcourue, l'amplitude suit la vitesse. */
	private static void stride(ServerPlayer caster, State s) {
		double dx = caster.getX() - s.lastX;
		double dz = caster.getZ() - s.lastZ;
		s.lastX = caster.getX();
		s.lastZ = caster.getZ();
		double speed = Math.sqrt(dx * dx + dz * dz);
		if (speed > 2.0) {
			speed = 0; // téléporté : pas de pas de géant
		}
		s.stride += (float) (speed * 0.9);
		float want = (float) Math.min(0.45, speed * 1.6);
		s.strideAmp += (want - s.strideAmp) * 0.2F;
	}

	/** Le géant se forme autour du lanceur : jambes, buste, bras, tête, puis l'épée, chacun dans une gerbe de flammes. */
	private static void form(SpellContext ctx, State s, int t) {
		ServerPlayer caster = ctx.caster();
		ServerLevel level = ctx.level();
		Vec3 base = base(caster, s);
		Pose idle = idle(s, t, caster);
		Matrix4f burst = null;
		switch (t) {
			case 1 -> { // le premier tick d'un sort est le 1
				s.legL = grow(ctx, "giant_leg", base, leg(s, false));
				s.legR = grow(ctx, "giant_leg", base, leg(s, true));
				burst = leg(s, false);
			}
			case 5 -> {
				s.body = grow(ctx, "giant_body", base, body(s, t));
				burst = body(s, t);
			}
			case 10 -> {
				s.armL = grow(ctx, "giant_arm", base, idle.armL);
				s.armR = grow(ctx, "giant_arm", base, idle.armR);
				burst = idle.armR;
			}
			case 15 -> {
				s.head = grow(ctx, "giant_head", base, head(s, caster, t));
				burst = head(s, caster, t);
				SpellFx.sound(level, caster.position(), "entity.ravager.roar", 1.2F, 0.45F);
			}
			case 20 -> {
				s.sword = grow(ctx, "giant_sword", base, idle.sword);
				burst = idle.sword;
				SpellFx.sound(level, caster.position(), "item.trident.riptide_3", 1.0F, 0.6F);
				ScreenFx.flash(level, caster.position(), 24, 0.3F, LILAC);
			}
			default -> {
			}
		}
		if (burst != null) {
			Vector3f c = burst.transformPosition(new Vector3f(0, -0.3F, 0));
			Vec3 p = base.add(c.x, c.y, c.z);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.7F), true, true, p.x, p.y, p.z, 30,
				1.2, 1.2, 1.2, 0.1);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, LILAC, 1.4F), true, true, p.x, p.y, p.z, 16, 1.2, 1.2, 1.2, 0.08);
			SpellFx.sound(level, p, "item.firecharge.use", 1.0F, 0.6F);
		}
	}

	/** Nouveau morceau : il apparaît minuscule à son point d'attache et grandit en 8 ticks. */
	private static FxModel grow(SpellContext ctx, String model, Vec3 base, Matrix4f fullPose) {
		Matrix4f small = new Matrix4f(fullPose).scale(0.04F);
		FxModel m = ctx.fx().model(model, base, small, 0xFFFFFF, 3F);
		if (m != null) {
			m.everyTick().glow(LILAC);
			m.interpolation(8).pose(fullPose);
		}
		return m;
	}

	private static void move(FxModel m, Vec3 at, Matrix4f pose, int interpolation) {
		if (m == null || m.isRemoved() || m.isClosing()) {
			return;
		}
		m.moveTo(at);
		if (pose != null) {
			m.interpolation(interpolation).pose(pose);
		}
	}

	// ---------- Poses ----------

	/** Bras et épée ensemble : l'épée est toujours dans la main droite. */
	private record Pose(Matrix4f armL, Matrix4f armR, Matrix4f sword) {
	}

	private static Matrix4f frame(State s) {
		return new Matrix4f().rotateY(s.yaw);
	}

	/** Bras sans échelle : épaule, {@code swing} vers l'avant (négatif), {@code out} vers l'extérieur (négatif = en travers). */
	private static Matrix4f armBase(State s, boolean right, float swing, float out) {
		return frame(s).translate(right ? -SHOULDER_X : SHOULDER_X, SHOULDER_Y, 0).rotateX(swing).rotateZ(right ? -out : out);
	}

	private static Pose pose(State s, float swingL, float outL, float swingR, float outR, float grip) {
		Matrix4f r = armBase(s, true, swingR, outR);
		Matrix4f sword = new Matrix4f(r).translate(0, -HAND, 0).rotateX(grip).scale(SWORD_SCALE);
		return new Pose(armBase(s, false, swingL, outL).scale(SCALE), new Matrix4f(r).scale(SCALE), sword);
	}

	private static void apply(State s, Vec3 base, Pose p, int interpolation) {
		move(s.armL, base, p.armL, interpolation);
		move(s.armR, base, p.armR, interpolation);
		move(s.sword, base, p.sword, interpolation);
	}

	/** Repos : bras qui se balancent, épée tenue lame en avant et vers le haut. */
	private static Pose idle(State s, int t, ServerPlayer caster) {
		float sway = 0.06F * Mth.sin(t * 0.08F);
		return pose(s, -0.2F + sway, 0.14F, -0.5F - sway, 0.12F, GRIP);
	}

	private static Matrix4f leg(State s, boolean right) {
		float swing = Mth.sin(s.stride) * s.strideAmp * (right ? 1F : -1F);
		return frame(s).translate(right ? -HIP_X : HIP_X, HIP_Y, 0).rotateX(swing).rotateZ(right ? -0.04F : 0.04F).scale(SCALE);
	}

	private static Matrix4f body(State s, int t) {
		float breath = 1F + 0.02F * Mth.sin(t * 0.12F);
		return frame(s).translate(0, NECK_Y, 0).scale(SCALE * breath, SCALE, SCALE * breath);
	}

	/** Tête : elle suit le regard du lanceur (vers le haut ou le bas) ; pendant le souffle, elle se cabre un peu. */
	private static Matrix4f head(State s, ServerPlayer caster, int t) {
		float pitch = (float) Math.toRadians(Math.clamp(caster.getXRot(), -40F, 50F)) * 0.6F;
		if (s.breath >= 0) {
			pitch -= 0.12F;
		}
		return frame(s).translate(0, NECK_Y, 0).rotateX(pitch).scale(SCALE);
	}

	private static Vec3 base(ServerPlayer caster, State s) {
		return new Vec3(s.anchorX, s.groundY, s.anchorZ);
	}

	/** Point du modèle d'épée (blocs dans le modèle, avant l'échelle) dans le monde. */
	private static Vec3 onSword(Vec3 base, Matrix4f sword, float along) {
		Vector3f v = sword.transformPosition(new Vector3f(0, along, 0));
		return base.add(v.x, v.y, v.z);
	}

	// ---------- Clic gauche : coup d'épée ----------

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || s.slash >= 0 || s.guarding || ctx.activeTicks() < 22) {
			return;
		}
		s.slash = 0;
		SpellFx.sound(ctx.level(), ctx.caster().position(), "item.trident.riptide_1", 1.2F, 0.5F);
	}

	private static void tickSlash(SpellContext ctx, State s, Vec3 base) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		int a = s.slash++;
		int t = ctx.activeTicks();
		if (a == 0) {
			apply(s, base, pose(s, -0.3F, 0.3F, -2.7F, 0.6F, GRIP), 4); // élan : épée levée à droite
		} else if (a >= 4 && a <= 8) {
			float k = (a - 4) / 4F;
			Pose p = pose(s, -0.3F - 0.4F * k, 0.3F, Mth.lerp(k, -2.7F, -0.45F), Mth.lerp(k, 0.6F, -0.75F), GRIP);
			apply(s, base, p, 1);
			trail(ctx, base, p.sword, k);
			if (a == 4) {
				SpellFx.sound(level, caster.position(), "entity.player.attack.sweep", 2.0F, 0.4F);
				SpellFx.sound(level, caster.position(), "entity.ender_dragon.flap", 1.4F, 0.5F);
			}
			if (a == 6) {
				slashHit(ctx, s);
			}
		} else if (a == 11) {
			apply(s, base, idle(s, t, caster), 6);
		}
		if (s.slash > SLASH_TICKS) {
			s.slash = -1;
		}
	}

	/** Traînée : croissants de lumière le long de la lame, flammes au bout. */
	private static void trail(SpellContext ctx, Vec3 base, Matrix4f sword, float k) {
		ServerLevel level = ctx.level();
		for (int i = 1; i <= 7; i++) {
			Vec3 p = onSword(base, sword, 0.3F + i * 0.18F);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, i > 5 ? EDGE : LILAC, 2.2F), true, false,
				p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
		}
		Vec3 tip = onSword(base, sword, 1.55F);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.8F), true, false, tip.x, tip.y, tip.z, 6,
			0.4, 0.4, 0.4, 0.05);
		level.sendParticles(SoftParticles.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0, 0, 0, 0);
	}

	/** Dégâts dans le demi-disque devant le géant (11 blocs), du sol à sa tête ; la végétation est fauchée. */
	private static void slashHit(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 base = base(caster, s);
		Vec3 fwd = new Vec3(Math.sin(s.yaw), 0, Math.cos(s.yaw));
		float dmg = ArcanumConfig.colossusSlashDamage();
		AABB zone = new AABB(base, base).inflate(SLASH_REACH, 0, SLASH_REACH).expandTowards(0, SLASH_HEIGHT, 0).move(0, -1, 0);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone, ctx::canAffect)) {
			Vec3 to = e.position().subtract(base);
			Vec3 flat = new Vec3(to.x, 0, to.z);
			if (flat.length() > SLASH_REACH + e.getBbWidth() / 2 || flat.dot(fwd) < -0.5) {
				continue;
			}
			// Au Colisée : un tiers du sort par coup, au plus là où la lame s'abat.
			ctx.blast(e, dmg, 1 / 3F, flat.distanceTo(fwd.scale(SLASH_REACH / 2)), SLASH_REACH);
			Vec3 away = flat.lengthSqr() < 1.0E-4 ? fwd : flat.normalize();
			SpellFx.push(e, away.scale(1.8).add(0, 0.5, 0));
			Vec3 c = e.getBoundingBox().getCenter();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.4F), c.x, c.y, c.z, 10, 0.3, 0.4, 0.3, 0.05);
		}
		// Lame de lumière : un grand croissant dressé devant le géant, jusqu'à 50 blocs de haut.
		for (int h = 2; h <= SLASH_HEIGHT; h += 2) {
			double k = h / (double) SLASH_HEIGHT;
			Vec3 p = base.add(fwd.scale(4 + 6 * Math.sin(Math.PI * k))).add(0, h, 0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, k > 0.7 ? EDGE : LILAC, 3.5F), true, true, p.x, p.y, p.z, 2,
				0.4, 0.6, 0.4, 0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.8F), true, true, p.x, p.y, p.z, 1, 0.3, 0.6, 0.3, 0.05);
		}
		Vec3 hit = base.add(fwd.scale(7)).add(0, 0.2, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, LILAC, 1F), true, true, hit.x, hit.y, hit.z, 0, 6, 0, 0, 1);
		ScreenFx.shake(level, caster.position(), 24, 0.7F, 8);
		SpellFx.sound(level, hit, "entity.generic.explode", 0.8F, 1.3F);
		BlockPos c = BlockPos.containing(base);
		int r = (int) SLASH_REACH - 1;
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, 0, -r), c.offset(r, SLASH_HEIGHT, r))) {
			double dx = pos.getX() + 0.5 - base.x;
			double dz = pos.getZ() + 0.5 - base.z;
			if (dx * dx + dz * dz > r * r || dx * fwd.x + dz * fwd.z < 0.5) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (state.isAir()) {
				continue;
			}
			if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.REPLACEABLE_BY_TREES)
					|| state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS)) {
				ctx.edits().destroy(pos.immutable());
			}
		}
	}

	// ---------- Clic droit : garde ----------

	@Override
	public void onUse(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || ctx.activeTicks() < 22) {
			return;
		}
		s.guarding = true;
		s.slash = -1;
		ServerPlayer caster = ctx.caster();
		Vec3 fwd = new Vec3(Math.sin(s.yaw), 0, Math.cos(s.yaw));
		Vec3 at = base(caster, s).add(fwd.scale(3.2)).add(0, 6.2, 0);
		if (s.guardCircle == null || s.guardCircle.isRemoved()) {
			s.guardCircle = ctx.fx().circle("spectral_colossus", at, fwd, 2F, ctx.color());
			if (s.guardCircle != null) {
				s.guardCircle.flash().setRadius(6F).setSpin(10F).setCharge(1F);
			}
		}
		SpellFx.sound(ctx.level(), at, "item.shield.block", 1.4F, 0.5F);
		SpellFx.sound(ctx.level(), at, "block.respawn_anchor.set_spawn", 1.0F, 0.7F);
	}

	@Override
	public void onUseRelease(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		s.guarding = false;
		if (s.guardCircle != null && !s.guardCircle.isRemoved()) {
			s.guardCircle.close(6);
		}
		s.guardCircle = null;
		apply(s, base(ctx.caster(), s), idle(s, ctx.activeTicks(), ctx.caster()), 5);
	}

	/** Épée dressée devant le géant, l'autre main en appui ; bouclier de runes ; on repousse qui approche. */
	private static void tickGuard(SpellContext ctx, State s, Vec3 base, int t) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (t % 2 == 0) {
			apply(s, base, pose(s, -1.25F, -0.5F, -1.5F, -0.62F, GRIP), 3);
		}
		Vec3 fwd = new Vec3(Math.sin(s.yaw), 0, Math.cos(s.yaw));
		Vec3 at = base.add(fwd.scale(3.2)).add(0, 6.2, 0);
		if (s.guardCircle != null && !s.guardCircle.isRemoved()) {
			s.guardCircle.moveTo(at).setRadius(6F * (1F + 0.04F * Mth.sin(t * 0.4F)));
		}
		if (t % 3 == 0) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EDGE, 1.2F), true, false, at.x, at.y, at.z, 4,
				2.5, 2.5, 0.3, 0.02);
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(base, base).inflate(6, 0, 6).expandTowards(0, 10, 0),
				ctx::canAffect)) {
			Vec3 out = e.position().subtract(base);
			Vec3 flat = new Vec3(out.x, 0, out.z);
			if (flat.lengthSqr() < 1.0E-4) {
				flat = fwd;
			}
			SpellFx.push(e, flat.normalize().scale(0.9).add(0, 0.25, 0));
			Vec3 c = e.getBoundingBox().getCenter();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EDGE, 1.2F), c.x, c.y, c.z, 6, 0.2, 0.3, 0.2, 0.1);
		}
	}

	// ---------- Q : souffle de feu ----------

	@Override
	public void onAbility(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || s.breath >= 0 || s.breathCooldown > 0 || ctx.activeTicks() < 22) {
			return;
		}
		s.breath = 0;
		s.fires = 0;
		ServerLevel level = ctx.level();
		Vec3 at = ctx.caster().position();
		SpellFx.sound(level, at, "entity.ender_dragon.growl", 1.4F, 0.6F);
		SpellFx.sound(level, at, "entity.blaze.shoot", 1.6F, 0.5F);
		ScreenFx.shake(level, at, 20, 0.5F, 10);
	}

	private static void tickBreath(SpellContext ctx, State s, Vec3 base) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		RandomSource r = level.getRandom();
		int a = s.breath++;
		Vec3 fwd = new Vec3(Math.sin(s.yaw), 0, Math.cos(s.yaw));
		Vec3 mouth = base.add(0, NECK_Y + 1.0, 0).add(fwd.scale(1.7));
		// On vise au réticule du lanceur (son œil est plus bas que la tête du géant).
		Vec3 eye = caster.getEyePosition();
		Vec3 far = eye.add(caster.getLookAngle().scale(40));
		BlockHitResult hit = level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
		Vec3 aim = hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
		Vec3 dir = aim.subtract(mouth).normalize();
		float ramp = Math.min(1F, a / 6F) * (a > BREATH_TICKS - 8 ? (BREATH_TICKS - a) / 8F : 1F);

		// Jet : flammes lancées dans le cône (le décompte 0 fait de l'écart la vitesse de la particule).
		int n = 10 + (int) (14 * ramp);
		for (int i = 0; i < n; i++) {
			Vec3 v = cone(dir, r, 0.26).scale(0.9 + r.nextDouble() * 0.9);
			Vec3 p = mouth.add(dir.scale(r.nextDouble() * 1.2));
			boolean hot = r.nextFloat() < 0.6F;
			level.sendParticles(hot ? SoftParticles.FLAME : ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.6F), true,
				false, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
		}
		if (a % 2 == 0) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, 0xFF9A3C, 1.6F), true, false, mouth.x, mouth.y, mouth.z, 6,
				0.4, 0.4, 0.4, 0.15);
			Vec3 smoke = mouth.add(dir.scale(BREATH_RANGE * (0.5 + r.nextDouble() * 0.5)));
			level.sendParticles(SoftParticles.LARGE_SMOKE, true, false, smoke.x, smoke.y, smoke.z, 3, 1.2, 1.2, 1.2, 0.02);
		}
		if (a % 5 == 0) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(BREATH_RANGE), ctx::canAffect)) {
				Vec3 to = e.getBoundingBox().getCenter().subtract(mouth);
				double d = to.length();
				if (d > BREATH_RANGE || d < 1.0E-3 || to.scale(1 / d).dot(dir) < BREATH_COS) {
					continue;
				}
				ctx.blast(e, ArcanumConfig.colossusBreathDamage(), 0.06F, 0, 1);
				e.igniteForSeconds(6F);
			}
			SpellFx.sound(level, mouth.add(dir.scale(6)), "item.firecharge.use", 1.2F, 0.5F + r.nextFloat() * 0.3F);
		}
		// Le feu prend là où le jet touche le sol (quelques foyers par souffle).
		if (a % 3 == 0 && s.fires < MAX_FIRES) {
			Vec3 to = mouth.add(cone(dir, r, 0.2).scale(BREATH_RANGE));
			BlockHitResult ground = level.clip(new ClipContext(mouth, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
			if (ground.getType() == HitResult.Type.BLOCK) {
				BlockPos above = ground.getBlockPos().relative(ground.getDirection());
				if (level.getBlockState(above).isAir() && ctx.edits().canEdit(above)) {
					BlockState fire = BaseFireBlock.getState(level, above);
					if (fire.canSurvive(level, above) && ctx.edits().set(above, fire)) {
						s.fires++;
					}
				}
			}
		}
		if (a >= BREATH_TICKS) {
			s.breath = -1;
			s.breathCooldown = BREATH_COOLDOWN;
		}
	}

	/** Direction tirée au hasard dans un cône d'ouverture {@code spread} (≈ radians) autour de {@code dir}. */
	private static Vec3 cone(Vec3 dir, RandomSource r, double spread) {
		Vec3 v = dir.add((r.nextDouble() - 0.5) * 2 * spread, (r.nextDouble() - 0.5) * 2 * spread, (r.nextDouble() - 0.5) * 2 * spread);
		return v.normalize();
	}

	// ---------- Aura et défense ----------

	/**
	 * Flammes sur le contour du géant seulement (pieds, épaules, tête) : rien devant les yeux du lanceur, qui est dans
	 * la poitrine.
	 */
	private static void aura(SpellContext ctx, State s, Vec3 base, int t) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		Vec3 fwd = new Vec3(Math.sin(s.yaw), 0, Math.cos(s.yaw));
		Vec3 left = new Vec3(fwd.z, 0, -fwd.x);
		// Pieds : flammes qui lèchent le sol autour des jambes.
		for (int i = 0; i < 2; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			double rr = 1.8 + r.nextDouble() * 1.4;
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.5F), true, false,
				base.x + Math.cos(a) * rr, base.y + 0.3, base.z + Math.sin(a) * rr, 1, 0.2, 0.1, 0.2, 0.02);
		}
		// Épaules et tête (au-dessus et sur les côtés du lanceur).
		if (t % 2 == 0) {
			for (int side = -1; side <= 1; side += 2) {
				Vec3 sh = base.add(left.scale(side * (SHOULDER_X + 0.4))).add(0, SHOULDER_Y + 0.4, 0);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.6F), true, false, sh.x, sh.y, sh.z, 1,
					0.5, 0.3, 0.5, 0.02);
			}
			Vec3 top = base.add(0, NECK_Y + 3.3, 0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.8F), true, false, top.x, top.y, top.z, 2,
				1.0, 0.3, 1.0, 0.03);
		}
		if (t % 3 == 0) {
			Vec3 back = base.add(fwd.scale(-1.6)).add(0, 3 + r.nextDouble() * 7, 0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, LILAC, 1.4F), true, false, back.x, back.y, back.z, 2,
				1.2, 0.6, 0.3, 0.04);
		}
		MagicCircle circle = ctx.castCircle();
		if (circle != null) {
			circle.moveTo(base.add(0, 0.06, 0)).setRadius(5F * (1F + 0.06F * Mth.sin(t * 0.2F))).setSpin(5F).setCharge(1F);
		}
	}

	/** Les projectiles qui arrivent sur le géant rebondissent (et deviennent ceux du lanceur). */
	private static void deflect(SpellContext ctx, double radius) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 center = caster.getBoundingBox().getCenter();
		for (Projectile p : level.getEntitiesOfClass(Projectile.class, caster.getBoundingBox().inflate(radius, radius + 4, radius),
				p -> p.isAlive() && p.getOwner() != caster)) {
			Vec3 v = p.getDeltaMovement();
			Vec3 n = p.position().subtract(center);
			if (v.lengthSqr() < 0.01 || n.lengthSqr() < 1.0E-4 || v.dot(n) >= 0) {
				continue;
			}
			n = n.normalize();
			p.setDeltaMovement(v.subtract(n.scale(2 * v.dot(n))).scale(0.8));
			p.needsSync = true; // la nouvelle vitesse part tout de suite aux clients
			p.setOwner(caster);
			Vec3 at = p.position();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EDGE, 1.2F), at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.1);
			SpellFx.sound(level, at, "item.shield.block", 0.8F, 1.3F);
		}
	}

	// ---------- Fin ----------

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		ServerPlayer caster = ctx.caster();
		AttributeInstance kb = caster.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
		if (kb != null) {
			kb.removeModifier(STEADY);
		}
		State s = ctx.state();
		if (s == null) {
			return;
		}
		if (reason == EndReason.RELEASED) {
			s.music.finish(ctx.level());
		} else {
			s.music.stop(ctx.level()); // annulé ou lanceur mort : silence
		}
		if (s.flightGranted) {
			Abilities ab = caster.getAbilities();
			ab.mayfly = s.prevMayfly;
			ab.flying = s.prevFlying && s.prevMayfly;
			ab.setFlyingSpeed(s.prevFlySpeed);
			caster.onUpdateAbilities();
			caster.resetFallDistance();
			caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false, true), caster);
		}
		if (s.guardCircle != null && !s.guardCircle.isRemoved()) {
			s.guardCircle.close(4);
		}
		// Le géant se dissout en braises violettes qui montent (les modèles rétrécissent avec le groupe d'effets).
		ServerLevel level = ctx.level();
		Vec3 c = base(caster, s).add(0, 6, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SPECTRAL_FLAME, 0xFFFFFF, 1.6F), true, true, c.x, c.y, c.z, 70,
			2.0, 4.0, 2.0, 0.08);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, LILAC, 1.6F), true, true, c.x, c.y, c.z, 70, 2.5, 4.5, 2.5, 0.06);
		SpellFx.sound(level, caster.position(), "block.fire.extinguish", 1.2F, 0.5F);
		SpellFx.sound(level, caster.position(), "entity.illusioner.mirror_move", 1.0F, 0.6F);
	}

	// ---------- Outils ----------

	private static float yawOf(ServerPlayer caster) {
		return (float) -Math.toRadians(caster.getYRot());
	}

	/** Rapproche l'angle {@code from} de {@code to} d'au plus {@code step} radians (par le plus court chemin). */
	private static float approachAngle(float from, float to, float step) {
		float d = Mth.wrapDegrees((float) Math.toDegrees(to - from));
		float r = (float) Math.toRadians(d);
		return from + Math.max(-step, Math.min(step, r));
	}
}
