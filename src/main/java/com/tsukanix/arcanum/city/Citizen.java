package com.tsukanix.arcanum.city;

import com.tsukanix.arcanum.Arcanum;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Un villageois de Hautaccord. Il en a l'allure et la voix, mais pas l'intelligence, qui est ce qui coûte cher dans un village du jeu : ni
 * lit, ni métier, ni recherche de chemin. Il choisit un point en vue, vérifie la ligne une seule fois, y va tout droit, s'arrête, recommence.
 *
 * <p>Il n'est jamais sauvegardé : {@link Citizens} le pose près des joueurs et le retire derrière eux. Rien ne le blesse ni ne le déplace.
 */
public final class Citizen extends Villager {
	private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Arcanum.id("citizen"));
	public static final EntityType<Citizen> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
		EntityType.Builder.<Citizen>of(Citizen::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F).noSave().clientTrackingRange(5).updateInterval(3).build(KEY));

	/** Blocs par tick : le pas d'un promeneur. */
	private static final double PACE = 0.1;
	/** Longueur d'une promenade, en blocs. */
	private static final int SHORT = 3;
	private static final int LONG = 14;
	/** Directions essayées avant de rester sur place. */
	private static final int TRIES = 5;
	/** Il se tourne vers un joueur plus proche que ceci. */
	private static final double GREET = 5;
	/** De combien il peut s'éloigner, en hauteur, du sol où il est né. */
	private static final int CLIMB = 3;
	/** Demi-largeur vérifiée sur la ligne : son corps fait 0,3, le reste évite qu'une épaule morde un coin de mur entre deux points. */
	private static final double HALF = 0.4;
	private static final double POINT = 0.25;
	private static final int NONE = Integer.MIN_VALUE;

	private String quarter = Citizens.CENTRE;
	/** Hauteur où il est né. Hors du serveur, il ne sert à rien. */
	private int floor = NONE;
	private Vec3 way = Vec3.ZERO;
	/** Blocs qu'il lui reste à marcher. */
	private double left;
	private int pause;
	private float look;
	/** Dernière phrase dite : la suivante en est une autre. */
	private int said;

	private Citizen(EntityType<? extends Citizen> type, Level level) {
		super(type, level);
		setNoAi(true);
		setNoGravity(true);
	}

	static void init() {
		FabricDefaultAttributeRegistry.register(TYPE, createAttributes());
	}

	/** Le pose ici, habitant de ce quartier. */
	void settle(BlockPos at, String quarter) {
		this.quarter = quarter;
		floor = at.getY();
		look = random.nextFloat() * 360;
		pause = random.nextInt(40);
		said = random.nextInt(Citizens.WORDS);
		snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, look, 0);
		turn(360);
	}

	/** Marche-t-il en ce moment ? */
	public boolean walking() {
		return left > 0;
	}

	// ------------------------------------------------------------------ marcher

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel level && floor != NONE) {
			setDeltaMovement(Vec3.ZERO);
			if (left > 0) {
				walk(level);
			} else {
				idle(level);
			}
			turn(12);
		}
	}

	private void walk(ServerLevel level) {
		Vec3 next = position().add(way.scale(Math.min(PACE, left)));
		int y = getBlockY();
		if (Mth.floor(next.x) != getBlockX() || Mth.floor(next.z) != getBlockZ()) { // une case nouvelle : la ville a pu changer depuis
			y = step(level, Mth.floor(next.x), y, Mth.floor(next.z));
			if (y == NONE) {
				rest();
				return;
			}
		}
		left -= PACE;
		setPos(next.x, y, next.z);
		if (left <= 0) {
			rest();
		}
	}

	private void rest() {
		left = 0;
		pause = 40 + random.nextInt(160);
	}

	private void idle(ServerLevel level) {
		if (pause % 10 == 0) {
			Player near = level.getNearestPlayer(this, GREET);
			if (near != null) {
				look = yaw(near.position().subtract(position()));
			} else if (random.nextInt(6) == 0) {
				look = getYRot() + random.nextInt(-70, 71);
			}
		}
		if (--pause > 0) {
			return;
		}
		if (step(level, getBlockX(), getBlockY(), getBlockZ()) != getBlockY()) {
			discard(); // une quête a changé le sol sous lui : un autre viendra ailleurs
			return;
		}
		for (int i = 0; i < TRIES; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			Vec3 to = new Vec3(Math.cos(a), 0, Math.sin(a));
			double far = clear(level, to, SHORT + random.nextInt(LONG - SHORT + 1));
			if (far >= SHORT) {
				way = to;
				left = far;
				look = yaw(to);
				return;
			}
		}
		rest();
	}

	/** Jusqu'où l'on marche dans cette direction, sans rien toucher ni descendre d'un quai. */
	private double clear(ServerLevel level, Vec3 to, int most) {
		int y = getBlockY();
		for (double d = POINT; d <= most; d += POINT) {
			double x = getX() + to.x * d;
			double z = getZ() + to.z * d;
			y = step(level, Mth.floor(x), y, Mth.floor(z));
			if (y == NONE || Math.abs(y - floor) > CLIMB) {
				return d - 1;
			}
			for (int corner = 0; corner < 4; corner++) {
				if (step(level, Mth.floor(x + ((corner & 1) == 0 ? -HALF : HALF)), y, Mth.floor(z + ((corner & 2) == 0 ? -HALF : HALF))) == NONE) {
					return d - 1;
				}
			}
		}
		return most;
	}

	/** La hauteur où l'on se tient dans cette colonne en venant de {@code y}, une marche au plus ; NONE si l'on n'y va pas. */
	private static int step(ServerLevel level, int x, int y, int z) {
		if (Citizens.kept(x, z) || !level.isLoaded(new BlockPos(x, y, z))) {
			return NONE;
		}
		for (int dy = 0; dy < 3; dy++) {
			int at = y + (dy == 2 ? -1 : dy);
			if (stands(level, new BlockPos(x, at, z))) {
				return at;
			}
		}
		return NONE;
	}

	/** Un sol entier et sec, deux blocs libres. */
	public static boolean stands(ServerLevel level, BlockPos p) {
		BlockPos below = p.below();
		BlockState ground = level.getBlockState(below);
		return ground.getFluidState().isEmpty() && !ground.is(BlockTags.LEAVES) && ground.isCollisionShapeFullBlock(level, below) && free(level, p) && free(level, p.above());
	}

	private static boolean free(ServerLevel level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		return s.isAir() || s.getFluidState().isEmpty() && !s.is(BlockTags.FIRE) && s.getCollisionShape(level, p).isEmpty();
	}

	private static float yaw(Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(-to.x, to.z));
	}

	private void turn(float most) {
		float yaw = Mth.approachDegrees(getYRot(), look, most);
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
	}

	// ------------------------------------------------------------------ parler

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) {
			left = 0;
			pause = 80;
			look = yaw(p.position().subtract(position()));
			said = (said + 1) % Citizens.WORDS;
			p.sendOverlayMessage(Component.translatable("citizen.arcanum." + quarter + "." + said));
			playSound(SoundEvents.VILLAGER_YES, 0.7F, getVoicePitch());
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected Component getTypeName() {
		return getType().getDescription();
	}

	@Override
	public int getAmbientSoundInterval() {
		return 500; // une rue, pas une basse-cour
	}

	// ------------------------------------------------------------------ rien ne lui arrive

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean isInvulnerable() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public void thunderHit(ServerLevel level, LightningBolt bolt) {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean startRiding(Entity vehicle, boolean force, boolean events) {
		return false;
	}

	@Override
	protected void ageBoundaryReached() {
	}

	@Override
	public @Nullable Villager getBreedOffspring(ServerLevel level, AgeableMob other) {
		return null;
	}
}
