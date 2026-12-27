package com.tsukanix.arcanum.summon;

import java.util.List;
import java.util.function.Consumer;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Créature d'un sort : soldat de la Cohorte de pierre, Baleine céleste. Elle ne pense pas : son sort la place à chaque tick, et
 * elle disparaît avec lui. Elle a de la vie, que seuls les adversaires du lanceur peuvent prendre. Jamais sauvegardée.
 */
public class Summon extends LivingEntity {
	public static final EntityType<Summon> SOLDIER = register("stone_soldier", 0.8F, 2.1F, 10);
	public static final EntityType<Summon> WHALE = register("sky_whale", 6F, 4F, 14);

	/** Sceau du Domaine du verdict : une cible sans corps, son dessin est un effet du sort. */
	public static final EntityType<Summon> SEAL = register("court_seal", 1.8F, 2.6F, 6);

	/** Porte des Deux-Portes : les projectiles la traversent, seuls les sorts et les coups la blessent. */
	public static final EntityType<Summon> GATE = register("twin_gate", 1.6F, 2.4F, 6);

	/** Cadenas des Chaînes du silence, Obus-faucon, insecte de l'Essaim, tronçon de la Route des vents, tronc du Bosquet-cœur. */
	public static final EntityType<Summon> LOCK = register("silence_lock", 0.9F, 0.9F, 6);
	public static final EntityType<Summon> FALCON = register("falcon_shell", 0.9F, 0.7F, 10);
	public static final EntityType<Summon> BEE = register("copper_bee", 0.5F, 0.5F, 6);
	public static final EntityType<Summon> ROAD = register("wind_road", 2.6F, 0.4F, 6);
	public static final EntityType<Summon> TREE = register("heartwood_tree", 1.6F, 5F, 6);
	/** Celles dont le dessin est un effet du sort. */
	public static final List<EntityType<Summon>> UNSEEN = List.of(SEAL, GATE, LOCK, FALCON, BEE, ROAD, TREE);

	/** Geste, et un compteur au-dessus pour pouvoir rejouer le même. */
	private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(Summon.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> POSE_LENGTH = SynchedEntityData.defineId(Summon.class, EntityDataSerializers.INT);
	/** Variante (soldat à bannière) et retard de l'animation, en ticks. */
	private static final EntityDataAccessor<Integer> FORM = SynchedEntityData.defineId(Summon.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DELAY = SynchedEntityData.defineId(Summon.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(Summon.class, EntityDataSerializers.INT);
	/** Numéro d'entité du lanceur : le client sait ainsi quels tirs la traversent. */
	private static final EntityDataAccessor<Integer> CASTER = SynchedEntityData.defineId(Summon.class, EntityDataSerializers.INT);

	/** Côté client : tick où le geste a commencé. */
	public int poseStart;
	/** Côté client : inclinaison dans le virage, de -1 à 1 (baleine). */
	public float roll;
	public float rollO;

	/** Baleine : agrandissement du modèle, hauteur de son axe et de son dos au-dessus de ses « pieds », en blocs. */
	public static final float WHALE_SCALE = 2.6F;
	public static final float WHALE_HEART = 10 * WHALE_SCALE / 16;
	private static final float WHALE_BACK = 9 * WHALE_SCALE / 16;
	public static final int SEATS = 8;
	/** Places sur le dos, de la nuque à la queue : vers l'avant, puis vers la droite. Le lanceur est devant. */
	private static final double[][] BACK = { { 2.9, 0 }, { 1.5, 0.75 }, { 1.5, -0.75 }, { 0.2, 0.75 }, { 0.2, -0.75 }, { -1.1, 0.75 }, { -1.1, -0.75 }, { -2.6, 0 } };

	private @Nullable SpellContext spell;
	private boolean statue;
	private boolean over;
	/** Dernier tick où le sort s'est occupé d'elle : sans lui, elle disparaît. */
	private int tended;
	private @Nullable Consumer<Summon> broken;
	private @Nullable Consumer<Float> wounded;
	private @Nullable Consumer<Vec3> stopped;
	/** Part des dégâts reçus de face (bouclier). */
	private float front = 1;
	private double fall;

	public Summon(EntityType<? extends Summon> type, Level level) {
		super(type, level);
	}

	private static EntityType<Summon> register(String name, float width, float height, int range) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Arcanum.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<Summon>of(Summon::new, MobCategory.MISC).sized(width, height).noSummon()
			.noLootTable().fireImmune().clientTrackingRange(range).updateInterval(1).build(key));
	}

	/** Enregistre les créatures des sorts et leurs caractéristiques. */
	public static void init() {
		for (EntityType<Summon> type : List.of(SOLDIER, WHALE, SEAL, GATE, LOCK, FALCON, BEE, ROAD, TREE)) {
			FabricDefaultAttributeRegistry.register(type, LivingEntity.createLivingAttributes().add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 1));
		}
	}

	/** À appeler avant de l'ajouter au monde. */
	public Summon setup(SpellContext spell, float health, double scale, int form, int color, int delay) {
		this.spell = spell;
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
		getAttribute(Attributes.SCALE).setBaseValue(scale);
		setHealth(health);
		entityData.set(FORM, form);
		entityData.set(COLOR, color);
		entityData.set(DELAY, delay);
		entityData.set(CASTER, spell.caster().getId());
		return this;
	}

	/** Une statue de ruine : personne ne la commande ni ne la blesse. À appeler avant de l'ajouter au monde, puis {@link #tend()}. */
	public Summon statue(double scale, int form, int color, int delay) {
		statue = true;
		getAttribute(Attributes.SCALE).setBaseValue(scale);
		entityData.set(FORM, form);
		entityData.set(COLOR, color);
		entityData.set(DELAY, delay);
		return this;
	}

	/** Quelqu'un s'occupe encore d'elle : sans cela, elle disparaît en cinq ticks. */
	public void tend() {
		tended = tickCount;
	}

	/** Appelé quand un adversaire la détruit (elle a déjà disparu). */
	public Summon onBroken(Consumer<Summon> broken) {
		this.broken = broken;
		return this;
	}

	/** Appelé avec les dégâts de chaque blessure. */
	public Summon onWounded(Consumer<Float> wounded) {
		this.wounded = wounded;
		return this;
	}

	/** Un bouclier : de face, les coups ne font que cette part de leurs dégâts, et les tirs s'arrêtent dessus. */
	public Summon shield(float front) {
		this.front = front;
		return this;
	}

	/** Appelé quand elle arrête un tir, avec l'endroit. */
	public Summon onStopped(Consumer<Vec3> stopped) {
		this.stopped = stopped;
		return this;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(POSE, 0);
		data.define(POSE_LENGTH, 20);
		data.define(FORM, 0);
		data.define(DELAY, 0);
		data.define(COLOR, 0xFFFFFF);
		data.define(CASTER, -1);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (POSE.equals(key)) {
			poseStart = tickCount;
		}
	}

	/** Geste en cours, joué par le client. */
	public SummonPose gesture() {
		return SummonPose.of(entityData.get(POSE) & 0xFF);
	}

	/** Durée du geste en cours, en ticks. */
	public int gestureLength() {
		return entityData.get(POSE_LENGTH);
	}

	/** Variante du modèle. */
	public int form() {
		return entityData.get(FORM);
	}

	/** Décalage de l'animation, pour que des créatures alignées ne bougent pas toutes ensemble. */
	public int delay() {
		return entityData.get(DELAY);
	}

	/** Teinte du modèle, {@code 0xRRGGBB}. */
	public int color() {
		return entityData.get(COLOR);
	}

	/** Joue ce geste pendant {@code ticks} ; le même geste rejoué repart du début. */
	public void gesture(SummonPose pose, int ticks) {
		entityData.set(POSE_LENGTH, Math.max(1, ticks));
		entityData.set(POSE, (entityData.get(POSE) & ~0xFF) + 0x100 | pose.ordinal());
	}

	// ------------------------------------------------------------------ le sort la guide

	public @Nullable ServerPlayer owner() {
		return spell == null ? null : spell.caster();
	}

	/** Ce joueur peut-il la blesser ? Ni son lanceur, ni ceux qui ne peuvent pas blesser son lanceur. */
	public boolean hostileTo(Player p) {
		ServerPlayer owner = owner();
		return owner != null && p != owner && p.canHarmPlayer(owner);
	}

	/** Tourné vers {@code yaw}, tout le corps d'un bloc. */
	public void face(float yaw, float pitch) {
		setYRot(yaw);
		setXRot(pitch);
		yBodyRot = yaw;
		yHeadRot = yaw;
	}

	/** Un pas au sol de {@code step} (horizontal) ; monte une marche d'un bloc, retombe. Rend la distance vraiment faite. */
	public double walk(Vec3 step) {
		tended = tickCount;
		Vec3 before = position();
		fall = onGround() ? 0.08 : Math.min(1.2, fall + 0.08);
		move(MoverType.SELF, new Vec3(step.x, -fall, step.z));
		return Math.hypot(getX() - before.x, getZ() - before.z);
	}

	// ------------------------------------------------------------------ la baleine porte des joueurs

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return getType() == WHALE && getPassengers().size() < SEATS;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		return seat(Math.max(0, getPassengers().indexOf(passenger)));
	}

	/** Place {@code i}, depuis la position de la baleine : elle suit son cap et son tangage. */
	public Vec3 seat(int i) {
		double[] at = BACK[Math.min(i, SEATS - 1)];
		double p = Math.toRadians(getXRot());
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		double along = at[0] * Math.cos(p) + WHALE_BACK * Math.sin(p);
		double up = WHALE_HEART + WHALE_BACK * Math.cos(p) - at[0] * Math.sin(p) + 0.35;
		return new Vec3(f.x * along - f.z * at[1], up, f.z * along + f.x * at[1]);
	}

	/** On la quitte là où l'on est, pas au milieu de son dos. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		return passenger.position();
	}

	@Override
	public boolean showVehicleHealth() {
		return false;
	}

	/** Placée en l'air par son sort. */
	public void carry(Vec3 at) {
		tended = tickCount;
		setPos(at);
	}

	/** Retire la créature sans mort ni butin ; ses passagers descendent. */
	public void vanish() {
		over = true;
		ejectPassengers();
		discard();
	}

	@Override
	public void tick() {
		if (!level().isClientSide() && (tickCount - tended > 5 || !statue && (spell == null || !spell.caster().isAlive() || spell.caster().level() != level()))) {
			vanish(); // son sort est fini, ou a été coupé
			return;
		}
		super.tick();
		if (level().isClientSide() && getType() == WHALE) {
			rollO = roll;
			roll += (Math.clamp(Mth.wrapDegrees(getYRot() - yRotO) / 2.5F, -1F, 1F) - roll) * 0.12F;
		}
	}

	// ------------------------------------------------------------------ elle n'est pas une créature ordinaire

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, damage);
		}
		Entity by = source.getEntity();
		if (over || by == null || by == this || by instanceof Summon s && s.spell == spell || by instanceof Player p && !hostileTo(p)) {
			return false; // ni le décor, ni son camp
		}
		Vec3 from = by.position().subtract(position());
		if (front < 1 && from.multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, getYRot())) > 0.35) {
			damage *= front;
		}
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && wounded != null) {
			wounded.accept(damage);
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		if (!over && !level().isClientSide()) {
			vanish();
			if (broken != null) {
				broken.accept(this);
			}
		}
	}

	@Override
	public void travel(Vec3 input) {
		// son sort la déplace
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean canBeHitByProjectile() {
		return getType() != GATE && getType() != BEE && super.canBeHitByProjectile();
	}

	/** Les tirs de son camp la traversent : on tire par-dessus l'épaule de ses soldats. Appelé par {@code ProjectileMixin}, des deux côtés. */
	public boolean letsThrough(Projectile shot) {
		Entity by = shot.getOwner();
		return by != null && level().getEntity(entityData.get(CASTER)) instanceof Player caster
			&& (by instanceof Summon s ? s.entityData.get(CASTER).equals(entityData.get(CASTER)) : by == caster || by instanceof Player p && !p.canHarmPlayer(caster));
	}

	/**
	 * La flèche du jeu rebondit quand son coup ne compte pas. Ici, non : un tir qui touche le bouclier, ou qui arrive trop tôt après un
	 * autre coup, s'arrête net. Les autres blessent comme d'habitude.
	 */
	@Override
	public ProjectileDeflection deflection(Projectile shot) {
		boolean shielded = front < 1 && gesture() != SummonPose.RISE && shot.getDeltaMovement().dot(Vec3.directionFromRotation(0, getYRot())) < 0;
		return level().isClientSide() || !shielded && damageCooldownTime <= 10 ? super.deflection(shot) : STOP;
	}

	private static final ProjectileDeflection STOP = (shot, by, random, power) -> {
		if (by instanceof Summon s && s.stopped != null) {
			s.stopped.accept(shot.position());
		}
		stop(shot);
	};

	/** Le tir se brise ; un trident, lui, tombe au pied : on le ramasse. */
	public static void stop(Projectile shot) {
		if (shot instanceof ThrownTrident) {
			shot.setDeltaMovement(shot.getDeltaMovement().multiply(-0.03, 0, -0.03));
			shot.needsSync = true;
		} else {
			shot.discard();
		}
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean isAffectedByFluids() {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean canFreeze() {
		return false;
	}

	@Override
	public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
		return false; // la pierre et l'eau ne s'empoisonnent pas
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public HumanoidArm getMainArm() {
		return HumanoidArm.RIGHT;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160 * 160;
	}
}
