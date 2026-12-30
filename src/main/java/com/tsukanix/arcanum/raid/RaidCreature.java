package com.tsukanix.arcanum.raid;

import java.util.Map;
import java.util.WeakHashMap;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.weapon.Arms;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Toute créature d'un raid : sbire, mini-boss ou boss. Son apparence est un nom de modèle, son comportement un
 * {@link RaidBrain}. Elle n'existe que pendant un raid : elle n'est jamais sauvegardée.
 *
 * <p>Minecraft limite la vie à 1024 : au-delà, la vie affichée est réduite à l'échelle et les dégâts avec
 * ({@link #real} fait le chemin inverse pour l'affichage).
 */
public final class RaidCreature extends Monster {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Arcanum.id("raid_creature"));
	public static final EntityType<RaidCreature> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
		EntityType.Builder.<RaidCreature>of(RaidCreature::new, MobCategory.MISC).sized(0.7F, 2F).noSave().noLootTable().fireImmune().clientTrackingRange(12)
			.updateInterval(1).build(KEY));

	private static final EntityDataAccessor<String> MODEL = SynchedEntityData.defineId(RaidCreature.class, EntityDataSerializers.STRING);
	/** Geste, et un compteur au-dessus pour pouvoir rejouer le même. */
	private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(RaidCreature.class, EntityDataSerializers.INT);
	/** Durée prévue du geste, en ticks : l'animation s'y ajuste. */
	private static final EntityDataAccessor<Integer> POSE_LENGTH = SynchedEntityData.defineId(RaidCreature.class, EntityDataSerializers.INT);
	/** Arme ou forme du moment. */
	private static final EntityDataAccessor<Integer> FORM = SynchedEntityData.defineId(RaidCreature.class, EntityDataSerializers.INT);

	/** Son point faible : {@link WeakPoint#HIDDEN}, {@link WeakPoint#SHOWN} ou {@link WeakPoint#CUT}. */
	private static final EntityDataAccessor<Integer> WEAK = SynchedEntityData.defineId(RaidCreature.class, EntityDataSerializers.INT);

	/** Vie maximale montrée par Minecraft, au plus. */
	private static final float SHOWN_HEALTH = 1000;
	/** Plafonds d'un boss : par coup, et par lancement. */
	private static final float HIT_CAP = 0.04F;
	private static final float CAST_CAP = 0.12F;
	/** Ce qu'un coup et un lancement peuvent toujours enlever : une chaîne ou une roue ne demande pas neuf sorts. */
	private static final float HIT_LEAST = 15;
	private static final float CAST_LEAST = 45;
	/** Coups de FORCE ou de FOUDRE, ou coups d'arme sur un point faible, pour couper une attaque interruptible. */
	private static final int INTERRUPT_HITS = 3;

	/** Une arme plus lente que cela (en ticks) compte double pour couper : elle n'a le temps que de deux coups. */
	private static final float HEAVY = 16;
	/** Un clic trop pressé, sous cette part de la force de l'arme, ne coupe et ne casse rien. */
	private static final float FULL_BLOW = 0.5F;
	/** Portée d'un regard : on peut viser un point faible de loin. */
	private static final double AIM = 80;
	private static final int PINK = 0xFF4FB0;
	/** Boîtes décalées, pour une taille de 1 : voir {@link #makeBoundingBox}. */
	private static final double LEVIATHAN_AHEAD = 1.2;
	private static final double CANTOR_BELOW = 0.6;
	private static final double TITAN_HALF = 1.4;
	private static final double TITAN_DEEP = 0.78;
	private static final double TITAN_HIGH = 2.8;

	/** Côté client : tick où le geste a commencé. */
	public int poseStart;

	private @Nullable Raid raid;
	private @Nullable RaidBrain brain;
	private boolean boss;
	private float health = 20;
	/** La vie ne descend pas plus bas tant que la phase n'a pas changé (part de la vie totale). */
	private float floor;
	private boolean untouchable;
	/** Achevée par un porteur de la Clé de fosse : rien ne la relève. */
	boolean sealed;
	private float bonus = 1;
	private int interrupts;
	private Vec3 kept = Vec3.ZERO;
	/** Dernier endroit où elle se tenait à l'air libre ; null : jamais encore ({@link Raid}). */
	@Nullable Vec3 ground;
	private int slowUntil;
	private int chimeAt;
	private final Map<SpellContext, Float> casts = new WeakHashMap<>();

	public RaidCreature(EntityType<? extends RaidCreature> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	static void init() {
		FabricDefaultAttributeRegistry.register(TYPE, attributes());
	}

	private static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.FOLLOW_RANGE, 200).add(Attributes.MOVEMENT_SPEED, 0.3)
			.add(Attributes.SCALE, 1);
	}

	/** Prépare une créature avant de l'ajouter au monde. */
	void setup(Raid raid, String model, float health, boolean boss, double scale) {
		this.raid = raid;
		this.boss = boss;
		this.health = health;
		entityData.set(MODEL, model);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(health, SHOWN_HEALTH));
		getAttribute(Attributes.SCALE).setBaseValue(scale);
		getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(boss ? 1 : 0.4);
		setHealth(getMaxHealth());
		addTag(CombatRules.RAID_TAG);
	}

	/** Donne à cette créature la classe qui décide de ses gestes. */
	public void brain(RaidBrain brain) {
		this.brain = brain;
	}

	public @Nullable RaidBrain brain() {
		return brain;
	}

	public @Nullable Raid raid() {
		return raid;
	}

	/** Est-ce un boss (barre de vie, dégâts plafonnés) ? */
	public boolean boss() {
		return boss;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(MODEL, "statue");
		data.define(POSE, 0);
		data.define(POSE_LENGTH, 20);
		data.define(FORM, 0);
		data.define(WEAK, WeakPoint.HIDDEN);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (key == POSE) {
			poseStart = tickCount;
		} else if (key == MODEL) {
			refreshDimensions();
		}
	}

	/** La boîte suit le corps qu'on voit : les corps larges, trapus ou très hauts ont la leur. */
	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		return switch (model()) {
			case "leviathan" -> EntityDimensions.scalable(2.6F, 1.3F);
			case "living_anvil" -> EntityDimensions.scalable(1.1F, 1.4F);
			case "magma_smith", "jailer" -> EntityDimensions.scalable(0.85F, 2.1F);
			case "sand_beast" -> EntityDimensions.scalable(0.95F, 2.2F);
			case "rootheart" -> EntityDimensions.scalable(1.5F, 2.6F);
			case "cantor" -> EntityDimensions.scalable(0.8F, 2.9F);
			case "thousand_eyed" -> EntityDimensions.scalable(1.1F, 3.2F);
			case "corvin" -> EntityDimensions.scalable(1.5F, 1.7F);
			case "index_swarm" -> EntityDimensions.scalable(0.95F, 2F);
			case "wheel" -> EntityDimensions.scalable(1.2F, 1.25F);
			case "cloud_ray" -> EntityDimensions.scalable(1.3F, 0.7F);
			case "watch_eye" -> EntityDimensions.scalable(0.9F, 0.9F);
			case "stone_lid" -> EntityDimensions.scalable(0.5F, 1.4F);
			case "titan_hand" -> EntityDimensions.scalable(1.5F, 0.9F);
			case "chained_titan" -> EntityDimensions.scalable(1.3F, 1.7F);
			case "storm_nest" -> EntityDimensions.scalable(1.6F, 1.6F);
			default -> super.getDefaultDimensions(pose);
		};
	}

	/** Trois corps ne sont pas autour de leurs pieds : le Léviathan avance la tête, la Chantre flotte plus haut que sa robe, le Titan est un mur. */
	@Override
	protected AABB makeBoundingBox(Vec3 at) {
		AABB box = super.makeBoundingBox(at);
		float scale = getScale();
		return switch (model()) {
			case "leviathan" -> box.move(Vec3.directionFromRotation(0, getYRot()).scale(LEVIATHAN_AHEAD * scale));
			case "cantor" -> box.move(0, -CANTOR_BELOW * scale, 0);
			case "chained_titan" -> new AABB(at.x - TITAN_HALF * scale, at.y, at.z - TITAN_DEEP * scale, at.x + TITAN_HALF * scale, at.y + TITAN_HIGH * scale, at.z + TITAN_DEEP * scale);
			default -> box;
		};
	}

	/** Nom de son modèle, connu du client. */
	public String model() {
		return entityData.get(MODEL);
	}

	@Override
	protected Component getTypeName() {
		return Component.translatable("raid.arcanum.creature." + model());
	}

	/** Change de corps en cours de combat. */
	public void shape(String model, double scale) {
		entityData.set(MODEL, model);
		getAttribute(Attributes.SCALE).setBaseValue(scale);
	}

	/** Geste en cours, joué par le client. */
	public RaidPose gesture() {
		return RaidPose.of(entityData.get(POSE) & 0xFF);
	}

	/** Durée du geste en cours, en ticks. */
	public int gestureLength() {
		return entityData.get(POSE_LENGTH);
	}

	/** Variante du modèle montrée par le client (arme, armure fêlée…). */
	public int form() {
		return entityData.get(FORM);
	}

	/** Change la variante du modèle. */
	public void form(int form) {
		entityData.set(FORM, form);
	}

	/** Joue ce geste pendant {@code ticks} ; le même geste rejoué repart du début. */
	public void gesture(RaidPose pose, int ticks) {
		entityData.set(POSE_LENGTH, Math.max(1, ticks));
		entityData.set(POSE, (entityData.get(POSE) & ~0xFF) + 0x100 | pose.ordinal());
	}

	// ------------------------------------------------------------------ point faible

	/** Ce que montre son point faible, s'il en a un. */
	public int weak() {
		return entityData.get(WEAK);
	}

	/** Change ce que montre son point faible. Le cerveau le fait à chaque tick. */
	public void weak(int shown) {
		entityData.set(WEAK, shown);
	}

	private void showWeak() {
		boolean cut = brain.interruptible();
		weak(WeakPoint.of(model()).isEmpty() || untouchable || isDeadOrDying() ? WeakPoint.HIDDEN : cut ? WeakPoint.CUT : brain.exposed() && (!atFloor() || brain.usefulAtFloor()) ? WeakPoint.SHOWN : WeakPoint.HIDDEN);
	}

	/** Le point faible que ce coup a visé, ou null. Une flèche vise par sa course, tout le reste par le regard du joueur. */
	private @Nullable WeakPoint aimed(DamageSource source, Entity by) {
		if (weak() == WeakPoint.HIDDEN) {
			return null;
		}
		Vec3 from = by.getEyePosition();
		Vec3 way = by.getLookAngle().scale(AIM);
		if (source.getDirectEntity() instanceof Projectile shot && shot.getDeltaMovement().lengthSqr() > 1.0E-4) {
			way = shot.getDeltaMovement().normalize().scale(getBbWidth() + 6);
			from = shot.position().subtract(way.scale(0.5));
		}
		for (WeakPoint w : WeakPoint.of(model())) {
			if (w.hit(position(), yBodyRot, getScale(), from, from.add(way))) {
				return w;
			}
		}
		return null;
	}

	private void chime(ServerLevel level, WeakPoint w, boolean weapon) {
		if (tickCount - chimeAt < 3) {
			return;
		}
		chimeAt = tickCount;
		Vec3 at = w.at(position(), yBodyRot, getScale());
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, PINK, 1.3F), true, true, at.x, at.y, at.z, weapon ? 14 : 7, 0.15, 0.15, 0.15, 0.25);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, weapon ? 1.4F : 0.8F, weapon ? 1.1F : 1.5F);
	}

	/** Un joueur gêne son attaque : après trois fois, une attaque interruptible s'arrête. */
	public void hinder(@Nullable Entity by, int times) {
		if (brain == null || !brain.interruptible()) {
			return;
		}
		interrupts += times;
		if (interrupts >= INTERRUPT_HITS) {
			brain.interrupt();
			if (by instanceof ServerPlayer p) {
				Relics.interrupted(p);
			}
		}
	}

	/** Un vrai coup d'arme, donné à fond : ni un sort, ni l'écho d'une suite de coups, ni un clic pressé. */
	private static boolean blow(DamageSource source, float damage, @Nullable SpellContext cast) {
		return cast == null && Arms.scope() == null
			&& (source.getDirectEntity() != source.getEntity() || source.getEntity() instanceof Player p && damage >= p.getAttributeValue(Attributes.ATTACK_DAMAGE) * FULL_BLOW);
	}

	// ------------------------------------------------------------------ vie

	/** Sa vraie vie quand elle est pleine : celle du jeu est plafonnée. */
	public float whole() {
		return health;
	}

	/** Vie restante, de 0 à 1. */
	public float left() {
		return getHealth() / getMaxHealth();
	}

	/** Dégâts affichés par Minecraft → vrais dégâts. */
	public static float real(LivingEntity e, float shown) {
		return e instanceof RaidCreature c ? shown * c.health / c.getMaxHealth() : shown;
	}

	/** Part de vie (0 à 1) sous laquelle il ne peut pas descendre avant un moment du combat ; 0 = aucune. */
	public void floor(float part) {
		floor = part;
	}

	/** Est-il arrivé à ce plancher de vie ? */
	public boolean atFloor() {
		return floor > 0 && left() <= floor + 0.0005F;
	}

	/** Les coups ne lui font-ils rien pour l'instant ? */
	public boolean untouchable() {
		return untouchable;
	}

	/** Le rend intouchable, ou non. */
	public void untouchable(boolean on) {
		untouchable = on;
	}

	/** Dégâts reçus en plus (ouverture). */
	public void bonus(float bonus) {
		this.bonus = bonus;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, damage);
		}
		if (raid == null || isDeadOrDying() || !(source.getEntity() instanceof Player) || source.is(DamageTypeTags.IS_FALL)) {
			return false; // ni ses alliés, ni le décor ne la blessent
		}
		SpellContext cast = Combat.casting();
		if (cast != null && brain != null && !untouchable) {
			brain.struck(Element.of(cast.spell()));
		}
		WeakPoint weak = aimed(source, source.getEntity());
		// La baguette lance de la magie, même sans sort ; l'élément d'une arme infusée reste un coup d'arme.
		boolean weapon = Arms.scope() == null ? cast == null : Arms.scope() != Tree.WAND;
		boolean blow = blow(source, damage, cast);
		if (blow && brain != null && !untouchable) {
			brain.blow(source.getEntity(), weak != null);
		}
		if (untouchable) {
			if (tickCount % 5 == 0) {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 0.6F, 1.5F);
			}
			return false;
		}
		float real = damage * bonus * (weak == null ? 1 : weapon ? WeakPoint.WEAPON : WeakPoint.SPELL) * (brain == null ? 1 : brain.taken(source.getEntity().position()));
		if (boss) {
			real = Math.min(real, Math.max(health * HIT_CAP, HIT_LEAST));
			if (cast != null) {
				float done = casts.getOrDefault(cast, 0F);
				real = Math.min(real, Math.max(health * CAST_CAP, CAST_LEAST) - done);
				if (real <= 0) {
					return false;
				}
				casts.put(cast, done + real);
			}
		}
		if (weak != null) {
			chime((ServerLevel) level(), weak, weapon);
		}
		if (cast != null) {
			Element element = Element.of(cast.spell());
			if (element == Element.FORCE || element == Element.STORM) {
				hinder(source.getEntity(), 1);
			}
		} else if (blow && weak != null) {
			hinder(source.getEntity(), weight(source));
		}
		float shown = real * getMaxHealth() / health;
		shown = Math.min(shown, getHealth() - floor * getMaxHealth());
		if (shown <= 0) {
			return false;
		}
		damageCooldownTime = 0; // huit joueurs frappent en même temps : aucun coup n'est perdu
		boolean hurt = super.hurtServer(level, source, shown);
		damageCooldownTime = 0;
		return hurt;
	}

	/** Combien compte ce coup d'arme pour couper une attaque. */
	static int weight(DamageSource source) {
		return source.getDirectEntity() == source.getEntity() && source.getEntity() instanceof Player p && p.getCurrentItemAttackStrengthDelay() > HEAVY ? 2 : 1;
	}

	@Override
	public void remove(RemovalReason reason) {
		boolean first = !isRemoved();
		super.remove(reason);
		if (first && brain != null && !level().isClientSide()) {
			brain.gone();
		}
	}

	/** A-t-elle été achevée par un porteur de la Clé de fosse ? Rien ne la relève alors. */
	public boolean sealed() {
		return sealed;
	}

	void resetInterrupts() {
		interrupts = 0;
	}

	@Override
	public void die(DamageSource source) {
		boolean first = !dead;
		super.die(source);
		if (first && raid != null) {
			raid.fallen(this);
		}
	}

	@Override
	protected void tickDeath() {
		deathTime++;
		if (level() instanceof ServerLevel && deathTime >= (boss ? 60 : 16)) {
			remove(RemovalReason.KILLED);
		}
	}

	// ------------------------------------------------------------------ mouvements

	/** Ralentie : une tentative de l'immobiliser lui fait perdre un geste sur cinq pendant 3 s. */
	public boolean slowed() {
		return tickCount < slowUntil;
	}

	@Override
	public void setNoAi(boolean noAi) {
		if (boss && noAi) {
			slowUntil = tickCount + 60; // la Stase et les chaînes ne tiennent pas un boss
			return;
		}
		super.setNoAi(noAi);
	}

	/** Élan voulu par la créature elle-même (saut, charge). */
	public void launch(Vec3 motion) {
		setDeltaMovement(motion);
		kept = motion;
		needsSync = true;
	}

	@Override
	public void aiStep() {
		if (boss && !level().isClientSide()) {
			setDeltaMovement(kept); // un trou noir ou une bourrasque ne déplace pas un boss
		}
		super.aiStep();
		kept = getDeltaMovement();
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (raid == null || raid.over()) {
			discard(); // reste d'un raid interrompu
		} else if (brain != null && !isDeadOrDying()) {
			brain.step();
			showWeak();
		}
	}

	@Override
	public boolean isPushable() {
		return !boss && super.isPushable();
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}
}
