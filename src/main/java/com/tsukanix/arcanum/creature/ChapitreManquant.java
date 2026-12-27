package com.tsukanix.arcanum.creature;

import java.lang.ref.WeakReference;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Le petit boss de Marge. Il lui manque un chapitre, alors il recopie tout ce qu'on lui lance. La lettrine sur sa bouche a la couleur du
 * dernier sort copié : le même, relancé, ne lui apprend rien et il le rend aussitôt. Trois sorts sans se répéter, et ses pages débordent.
 */
public final class ChapitreManquant extends MiniBoss {
	/** Couleur de chaque lettrine ; la forme 0 est une page blanche. */
	private static final int[] INKS = {0xA678FF, 0xFF8A2E, 0x6FD0FF, 0x7DF0A0, 0xFFE066, 0xC07CFF};
	private static final float KNOWN = 0.15F;
	private static final float FULL = 1.5F;
	private static final int PLOT = 3;
	private static final int OVERFLOW = 140;
	/** Sans nouveau sort, il oublie le dernier. */
	private static final int FORGETS = 300;

	private static final double SPOT = 3;
	private static final int WARN = 24;
	private static final int BEAT = 12;
	private static final float COPY = 16;
	private static final double CLOSE = 3.6;
	private static final float CLAP = 22;
	private static final double SHEET = 14;
	private static final float PAGE = 14;

	private @Nullable Spell written;
	private @Nullable WeakReference<SpellContext> cast;
	/** Ce que vaut chaque coup du sort en cours. */
	private float worth = 1;
	private int writtenAt;
	private int plot;
	private boolean echo;
	/** Ce qu'il récite : où, et depuis combien de ticks ; -1 s'il se tait. */
	private final Vec3[] spots = new Vec3[5];
	private int verse = -1;
	private int verses;

	ChapitreManquant(EntityType<? extends ChapitreManquant> type, Level level) {
		super(type, level, BossEvent.BossBarColor.PURPLE);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.STEP_HEIGHT, 1.6)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 40);
	}

	@Override
	public String model() {
		return "chapitre_manquant";
	}

	@Override
	protected String weakness() {
		return "";
	}

	/** La lettrine d'un élément : cinq couleurs pour dix éléments. */
	static int letter(Element e) {
		return switch (e) {
			case FIRE -> 1;
			case FROST, WATER -> 2;
			case WIND, LIFE -> 3;
			case STORM, STAR -> 4;
			default -> 5;
		};
	}

	/** Un coup de ce lancer arrive : il le lit une seule fois. Rend ce que vaut chacun de ses coups. */
	float read(SpellContext now) {
		if (cast != null && cast.get() == now) {
			return worth;
		}
		cast = new WeakReference<>(now);
		if (stunned()) {
			return worth = 1;
		}
		writtenAt = tickCount;
		if (now.spell() == written) { // il le connaît : il le rend
			plot = 0;
			echo = true;
			playSound(SoundEvents.BOOK_PUT, 2, 0.5F);
			return worth = KNOWN;
		}
		if (++plot >= PLOT) {
			overflow();
			return worth = 1;
		}
		write(now.spell());
		return worth = 1;
	}

	private void write(@Nullable Spell spell) {
		written = spell;
		form(spell == null ? 0 : letter(Element.of(spell)));
		Component name = getType().getDescription();
		title(spell == null ? name : Component.translatable("entity.arcanum.chapitre_manquant.copy", name, spell.displayName()));
		playSound(SoundEvents.VILLAGER_WORK_CARTOGRAPHER, 2, spell == null ? 0.5F : 1.2F);
		if (level() instanceof ServerLevel level) {
			dust(level, position().add(0, 2.3, 0), 30, 0.8);
		}
	}

	/** Trois sorts différents de suite : trop à recopier, tout se mélange. */
	private void overflow() {
		plot = 0;
		echo = false;
		verse = -1;
		write(null);
		stun(OVERFLOW);
		playSound(SoundEvents.WARDEN_STEP, 2, 0.5F);
		if (level() instanceof ServerLevel level) {
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), getX(), getY() + 2.4, getZ(), 120, 1, 1.2, 1, 0.25);
		}
	}

	private void dust(ServerLevel level, Vec3 at, int n, double wide) {
		level.sendParticles(new DustParticleOptions(INKS[form()], 1.6F), at.x, at.y, at.z, n, wide, wide * 0.6, wide, 0.02);
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext now) {
		float k = now == null ? 1 : read(now);
		return super.taken(source, damage, now) * (stunned() ? FULL : k);
	}

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		if (written != null && tickCount - writtenAt > FORGETS) {
			plot = 0;
			write(null);
		}
		if (tickCount % 8 == 0) {
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), getX(), getY() + 2, getZ(), stunned() ? 8 : 1, 0.9, 1, 0.9, 0.04);
		}
		if (verse >= 0) {
			recite(level);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		boolean near = Math.abs(target.getY() - getY()) < 4;
		if (echo && rest >= 6) {
			copy(5);
		} else if (rest >= 34 && d < CLOSE + 1 && near) {
			clap(target);
		} else if (rest >= 34 && d < 20 && written != null && random.nextInt(3) > 0) {
			copy(3);
		} else if (rest >= 34 && d < SHEET - 2 && near) {
			tear(target);
		} else if (d > 3 && tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	/** Il récite le sort copié : il tombe là où l'on est, vers après vers. Rester en mouvement suffit. */
	private void copy(int n) {
		echo = false;
		verse = 0;
		verses = n;
		playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2, 0.6F);
		start(new Move(RaidPose.AIM, WARN, RaidPose.SHOOT, n * BEAT, t -> {
		}));
	}

	private void recite(ServerLevel level) {
		int now = verse++;
		LivingEntity target = getTarget();
		int next = now / BEAT;
		if (now % BEAT == 0 && next < verses) {
			spots[next] = target == null ? position() : target.position();
			Danger.disc(level, spots[next], SPOT, WARN, this);
		}
		int due = (now - WARN) / BEAT;
		if (now < WARN || (now - WARN) % BEAT != 0) {
			return;
		}
		if (due >= verses) {
			verse = -1;
			return;
		}
		Vec3 at = spots[due];
		dust(level, at.add(0, 1, 0), 70, SPOT / 2);
		for (int i = 0; i < 24; i++) {
			double a = i * Math.PI / 12;
			level.sendParticles(new DustParticleOptions(INKS[form()], 2), at.x + Math.cos(a) * SPOT * 0.9, at.y + 0.2, at.z + Math.sin(a) * SPOT * 0.9, 1, 0, 0.1, 0, 0);
		}
		SoundEvent sound = switch (form()) {
			case 1 -> SoundEvents.FIRECHARGE_USE;
			case 2 -> SoundEvents.PLAYER_HURT_FREEZE;
			case 3 -> SoundEvents.ENDER_DRAGON_FLAP;
			case 4 -> SoundEvents.LIGHTNING_BOLT_IMPACT;
			default -> SoundEvents.WARDEN_ATTACK_IMPACT;
		};
		level.playSound(null, at.x, at.y, at.z, sound, getSoundSource(), 1.6F, 0.8F);
		if (form() == 1) {
			level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 40, SPOT / 2, 0.3, SPOT / 2, 0.05);
		} else if (form() == 4) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 40, SPOT / 2, 1, SPOT / 2, 0.3);
		}
		for (LivingEntity e : caught(at, SPOT, 3)) {
			if (!strike(e, COPY, form() == 1 ? 3 : 0)) {
				continue;
			}
			if (form() == 2) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
			} else if (form() == 3) {
				shove(e, e.position().subtract(at).add(0.01, 0, 0), 1);
			}
		}
	}

	/** Il se referme sur ce qui est devant lui. */
	private void clap(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 at = position().add(Vec3.directionFromRotation(0, yaw).scale(2.4));
		Danger.disc((ServerLevel) level(), at, CLOSE, 28, this);
		playSound(SoundEvents.WOODEN_DOOR_OPEN, 2, 0.4F);
		start(new Move(RaidPose.SLAM_READY, 28, RaidPose.SLAM, 22, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t != 2) {
				return;
			}
			playSound(SoundEvents.BOOK_PUT, 2, 0.4F);
			playSound(SoundEvents.WOODEN_DOOR_CLOSE, 2, 0.4F);
			((ServerLevel) level()).sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), at.x, at.y + 1.5, at.z, 40, 0.8, 1, 0.8, 0.2);
			caught(at, CLOSE, 4).forEach(e -> strike(e, CLAP, 0));
		}));
	}

	/** Il arrache trois de ses pages et les lance en éventail. */
	private void tear(LivingEntity target) {
		ServerLevel level = (ServerLevel) level();
		face(target.position());
		float yaw = getYRot();
		Vec3 from = position();
		for (int i = -1; i <= 1; i++) {
			Danger.lane(level, from, SHEET, 1.8, yaw + i * 26, 26, this);
		}
		playSound(SoundEvents.BOOK_PAGE_TURN, 2, 0.6F);
		start(new Move(RaidPose.THRUST_READY, 26, RaidPose.THRUST, 16, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t != 1) {
				return;
			}
			playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.7F);
			for (int i = -1; i <= 1; i++) {
				Vec3 way = Vec3.directionFromRotation(0, yaw + i * 26);
				for (double k = 1; k < SHEET; k += 0.5) {
					level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), from.x + way.x * k, from.y + 1, from.z + way.z * k, 2, 0.1, 0.1, 0.1, 0.05);
				}
				for (LivingEntity e : caught(from.add(way.scale(SHEET / 2)), SHEET / 2, 3)) {
					Vec3 gap = e.position().subtract(from);
					if (Math.abs(gap.x * way.z - gap.z * way.x) < 1.2) {
						strike(e, PAGE, 0);
					}
				}
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BOOK_PAGE_TURN.value();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.BOOK_PUT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WARDEN_DEATH;
	}
}
