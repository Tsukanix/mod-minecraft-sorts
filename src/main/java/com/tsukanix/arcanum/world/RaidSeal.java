package com.tsukanix.arcanum.world;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.progress.Feats;
import com.tsukanix.arcanum.raid.RaidOptions;
import com.tsukanix.arcanum.raid.Raids;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Le sceau d'un gardien, au milieu de chaque lieu de raid. Clic sur un côté : la difficulté. Clic sur le dessus : le raid s'ouvre
 * dans 5 s pour tous les joueurs proches (un second clic annule). Personne n'a besoin de commande ni d'être l'hôte.
 */
public final class RaidSeal extends Block {
	/** Ordre enregistré dans les mondes : ajouter à la fin seulement. */
	private static final List<String> RAIDS = List.of("colosseum", "citadel", "forge", "world_trees", "cathedral", "sky_isles", "necropolis", "sand_temple", "bridge", "library", "battlefield");
	private static final IntegerProperty RAID = IntegerProperty.create("raid", 0, 10);
	private static final IntegerProperty DIFFICULTY = IntegerProperty.create("difficulty", 0, 2);
	private static final BooleanProperty OPENING = BooleanProperty.create("opening");
	/** Joueurs pris dans le raid : à cette distance du sceau. */
	static final double RADIUS = 10;
	static final int DELAY = 100;
	public static RaidSeal BLOCK;

	private RaidSeal(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(RAID, 0).setValue(DIFFICULTY, 0).setValue(OPENING, false));
	}

	static void init() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Arcanum.id("raid_seal"));
		BLOCK = Registry.register(BuiltInRegistries.BLOCK, key, new RaidSeal(BlockBehaviour.Properties.of().setId(key)
			.mapColor(MapColor.COLOR_PURPLE).strength(-1F, 3600000F).noLootTable().lightLevel(s -> s.getValue(OPENING) ? 15 : 9)));
	}

	static BlockState of(String raid) {
		return BLOCK.defaultBlockState().setValue(RAID, RAIDS.indexOf(raid));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(RAID, DIFFICULTY, OPENING);
	}

	private static String raid(BlockState state) {
		return RAIDS.get(state.getValue(RAID));
	}

	private static RaidOptions.Difficulty difficulty(BlockState state) {
		return RaidOptions.Difficulty.values()[state.getValue(DIFFICULTY)];
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer p) {
			click(server, pos, state, p, hit.getDirection() == Direction.UP);
		}
		return InteractionResult.SUCCESS;
	}

	static void click(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer p, boolean top) {
		Component name = Component.translatable("raid.arcanum.name." + raid(state)).withStyle(ChatFormatting.GOLD);
		if (state.getValue(OPENING)) {
			level.setBlock(pos, state.setValue(OPENING, false), UPDATE_ALL);
			tell(level, pos, Component.translatable("message.arcanum.seal.cancel").withStyle(ChatFormatting.GRAY));
			return;
		}
		if (!top) {
			BlockState next = state.cycle(DIFFICULTY);
			level.setBlock(pos, next, UPDATE_ALL);
			level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1, 0.8F + 0.25F * next.getValue(DIFFICULTY));
			p.sendSystemMessage(Component.translatable("message.arcanum.seal.difficulty", name, Component.translatable("raid.arcanum.difficulty." + difficulty(next).id())), true);
			return;
		}
		if (raid(state).equals("battlefield") && !Hautaccord.compact() && !RAIDS.stream().filter(r -> !r.equals("battlefield")).allMatch(r -> Feats.has((ServerPlayer) p, "raid_" + r))) {
			p.sendSystemMessage(Component.translatable("message.arcanum.seal.last").withStyle(ChatFormatting.RED)); // le dernier raid s'ouvre après les dix autres
			return;
		}
		if (Raids.def(raid(state)) == null || Raids.busy()) {
			p.sendSystemMessage(Component.translatable(Raids.busy() ? "command.arcanum.raid.busy" : "message.arcanum.seal.asleep").withStyle(ChatFormatting.RED));
			return;
		}
		level.setBlock(pos, state.setValue(OPENING, true), UPDATE_ALL);
		level.scheduleTick(pos, BLOCK, DELAY);
		level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2, 0.6F);
		tell(level, pos, Component.translatable("message.arcanum.seal.opening", name, Component.translatable("raid.arcanum.difficulty." + difficulty(state).id()), DELAY / 20, (int) RADIUS));
		ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xC79BFF, 1.6F), Vec3.atBottomCenterOf(pos).add(0, 0.3, 0), new Vec3(0, 1, 0), RADIUS, 90, 0);
	}

	private static List<ServerPlayer> near(ServerLevel level, BlockPos pos) {
		return level.getPlayers(p -> p.isAlive() && !p.isSpectator() && !Colosseum.fights(p) && p.position().distanceTo(Vec3.atCenterOf(pos)) <= RADIUS);
	}

	private static void tell(ServerLevel level, BlockPos pos, Component text) {
		near(level, pos).forEach(p -> p.sendSystemMessage(text));
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(OPENING)) {
			return; // annulé
		}
		level.setBlock(pos, state.setValue(OPENING, false), UPDATE_ALL);
		String error = Raids.start(level.getServer(), new RaidOptions(raid(state), RaidOptions.Variant.FULL, difficulty(state)), near(level, pos));
		if (error != null) {
			tell(level, pos, Component.translatable(error).withStyle(ChatFormatting.RED));
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		int n = state.getValue(OPENING) ? 6 : 1;
		for (int i = 0; i < n; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 0.3 + random.nextDouble() * 1.4;
			level.addParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5 + Math.cos(a) * r, pos.getY() + 1.6 + random.nextDouble(), pos.getZ() + 0.5 + Math.sin(a) * r,
				-Math.cos(a) * r, -1, -Math.sin(a) * r);
		}
	}

	/** Pour l'aide : aucun raid sans lieu connu. */
	public static @Nullable String at(BlockState state) {
		return state.is(BLOCK) ? raid(state) : null;
	}
}
