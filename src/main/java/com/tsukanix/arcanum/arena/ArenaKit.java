package com.tsukanix.arcanum.arena;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.item.StaffCharges;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Équipement d'une partie de Colisée (demande de Tsukanix, 21 décembre 2026) : 11 bâtons vierges dont 2 de tier 4, l'armure
 * d'archimage portée d'office (elle double la vie), 64 pommes d'or. Rendu au complet à chaque réapparition.
 *
 * <p>Les affaires du joueur sont mises de côté pendant la partie dans un attachement <b>sauvegardé avec le joueur</b>
 * ({@link #STASH}) : même si le jeu plante, elles reviennent à la prochaine connexion.
 */
final class ArenaKit {
	/** L'équipement de {@code /arcanum colisee kit}. */
	private static final ArenaRules CLASSIC = ArenaRules.classic(ArenaMatch.DEFAULT_LIVES);
	/** Copies de secours gardées par joueur. */
	private static final int BACKUPS = 5;
	private static final EquipmentSlot[] ARMOR_SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final Identifier DOUBLE_HEALTH = Arcanum.id("colosseum_health");

	/** Marque les objets donnés par une partie : ils sont repris à la fin. */
	static final DataComponentType<Boolean> MATCH_ITEM = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Arcanum.id("match_item"),
		DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

	/** Ce qu'il faut rendre au joueur : tout son inventaire (armure et main gauche comprises) et son mode de jeu. */
	record Stash(List<ItemStack> items, GameType mode, Optional<Body> body) {
		static final Codec<Stash> CODEC = RecordCodecBuilder.create(i -> i.group(
			ItemStack.OPTIONAL_CODEC.listOf().fieldOf("items").forGetter(Stash::items),
			GameType.CODEC.fieldOf("mode").forGetter(Stash::mode),
			Body.CODEC.optionalFieldOf("body").forGetter(Stash::body)).apply(i, Stash::new));
	}

	/** Grand Colisée : l'état exact du joueur avant d'entrer. */
	record Body(ResourceKey<Level> world, Vec3 at, float yaw, float pitch, float health, float absorption, Food food, Xp xp,
			List<MobEffectInstance> effects, float mana, int fire, int slot, boolean flying) {
		record Food(int level, float saturation) {
			static final Codec<Food> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("level").forGetter(Food::level),
				Codec.FLOAT.fieldOf("saturation").forGetter(Food::saturation)).apply(i, Food::new));
		}

		record Xp(int level, float progress, int total) {
			static final Codec<Xp> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("level").forGetter(Xp::level),
				Codec.FLOAT.fieldOf("progress").forGetter(Xp::progress),
				Codec.INT.fieldOf("total").forGetter(Xp::total)).apply(i, Xp::new));
		}

		static final Codec<Body> CODEC = RecordCodecBuilder.create(i -> i.group(
			ResourceKey.codec(Registries.DIMENSION).fieldOf("world").forGetter(Body::world),
			Vec3.CODEC.fieldOf("at").forGetter(Body::at),
			Codec.FLOAT.fieldOf("yaw").forGetter(Body::yaw),
			Codec.FLOAT.fieldOf("pitch").forGetter(Body::pitch),
			Codec.FLOAT.fieldOf("health").forGetter(Body::health),
			Codec.FLOAT.fieldOf("absorption").forGetter(Body::absorption),
			Food.CODEC.fieldOf("food").forGetter(Body::food),
			Xp.CODEC.fieldOf("xp").forGetter(Body::xp),
			MobEffectInstance.CODEC.listOf().fieldOf("effects").forGetter(Body::effects),
			Codec.FLOAT.fieldOf("mana").forGetter(Body::mana),
			Codec.INT.fieldOf("fire").forGetter(Body::fire),
			Codec.INT.fieldOf("slot").forGetter(Body::slot),
			Codec.BOOL.fieldOf("flying").forGetter(Body::flying)).apply(i, Body::new));

		static Body of(ServerPlayer p) {
			return new Body(p.level().dimension(), p.position(), p.getYRot(), p.getXRot(), p.getHealth(), p.getAbsorptionAmount(),
				new Food(p.getFoodData().getFoodLevel(), p.getFoodData().getSaturationLevel()),
				new Xp(p.experienceLevel, p.experienceProgress, p.totalExperience),
				p.getActiveEffects().stream().map(MobEffectInstance::new).toList(), Mana.get(p).current(), p.getRemainingFireTicks(),
				p.getInventory().getSelectedSlot(), p.getAbilities().flying);
		}

		void give(ServerPlayer p) {
			p.removeAllEffects();
			effects.forEach(e -> p.addEffect(new MobEffectInstance(e)));
			p.setHealth(health);
			p.setAbsorptionAmount(absorption);
			p.getFoodData().setFoodLevel(food.level());
			p.getFoodData().setSaturation(food.saturation());
			p.setExperienceLevels(xp.level());
			p.experienceProgress = xp.progress();
			p.totalExperience = xp.total();
			Mana.set(p, mana);
			p.setRemainingFireTicks(fire);
			p.getInventory().setSelectedSlot(slot);
			p.connection.send(new ClientboundSetHeldSlotPacket(slot));
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
			ServerLevel level = p.level().getServer().getLevel(world);
			if (level == null) {
				Arcanum.LOGGER.warn("Colisée : le monde {} de {} n'existe plus, retour au monde normal", world.identifier(), p.getScoreboardName());
				level = p.level().getServer().overworld();
			}
			p.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, pitch, true);
			p.getAbilities().flying = flying && p.getAbilities().mayfly;
			p.onUpdateAbilities();
		}
	}

	static final AttachmentType<Stash> STASH = AttachmentRegistry.create(Arcanum.id("colosseum_stash"),
		builder -> builder.persistent(Stash.CODEC).copyOnDeath());

	private ArenaKit() {
	}

	/** Charge la classe (enregistrements). */
	static void init() {
	}

	/**
	 * Copie de secours complète du joueur sur le disque, avant de toucher à quoi que ce soit : {@code <monde>/arcanum_pvp/}.
	 * L'attachement suffit en temps normal ; ce fichier sert si tout le reste casse. Faux si elle n'a pas pu être écrite.
	 */
	static boolean backup(ServerPlayer p) {
		if (p.hasAttached(STASH)) {
			return true; // déjà de côté : ne jamais remplacer une bonne copie par l'équipement de partie
		}
		p.closeContainer();
		try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(p.problemPath(), Arcanum.LOGGER)) {
			TagValueOutput out = TagValueOutput.createWithContext(problems, p.registryAccess());
			p.saveWithoutId(out);
			CompoundTag tag = out.buildResult();
			Path dir = Files.createDirectories(p.level().getServer().getWorldPath(LevelResource.ROOT).resolve("arcanum_pvp"));
			Path file = dir.resolve(p.getStringUUID() + "-" + System.currentTimeMillis() + ".dat");
			Path temp = dir.resolve(p.getStringUUID() + ".tmp");
			NbtIo.writeCompressed(tag, temp);
			try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
				channel.force(true);
			}
			if (problems.hasAnyProblems() || !tag.equals(NbtIo.readCompressed(temp, NbtAccounter.unlimitedHeap()))) {
				Arcanum.LOGGER.error("Colisée : copie de secours de {} incomplète", p.getScoreboardName());
				return false;
			}
			Files.move(temp, file);
			try (Stream<Path> files = Files.list(dir)) {
				List<Path> old = files.filter(f -> f.getFileName().toString().startsWith(p.getStringUUID() + "-")).sorted(Comparator.reverseOrder())
					.skip(BACKUPS).toList();
				for (Path f : old) {
					Files.deleteIfExists(f);
				}
			}
			return true;
		} catch (IOException | RuntimeException e) {
			Arcanum.LOGGER.error("Colisée : copie de secours de {} impossible", p.getScoreboardName(), e);
			return false;
		}
	}

	/** Affaires rendues : les joueurs sont écrits sur le disque tout de suite, sans attendre la sauvegarde automatique. */
	static void save(MinecraftServer server) {
		server.getPlayerList().saveAll();
	}

	/** L'équipement de partie d'un joueur qui sort, pour son retour ; son inventaire reste tel quel. */
	static List<ItemStack> takeKit(ServerPlayer p) {
		List<ItemStack> kit = new ArrayList<>();
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack stack = p.getInventory().getItem(i);
			kit.add(stack.has(MATCH_ITEM) ? stack.copy() : ItemStack.EMPTY);
		}
		return kit;
	}

	static void putKit(ServerPlayer p, List<ItemStack> kit) {
		for (int i = 0; i < kit.size(); i++) {
			p.getInventory().setItem(i, kit.get(i).copy());
		}
	}

	/** Joueurs revenus avec des affaires de côté (départ ou plantage) : rendues au tick suivant leur arrivée. */
	private static final Set<UUID> RETURNING = new HashSet<>();

	static void rejoin(ServerPlayer p) {
		Stash stash = p.getAttached(STASH);
		if (stash != null && stash.body().isPresent()) {
			RETURNING.add(p.getUUID());
		} else {
			unstash(p);
		}
	}

	static void tickReturning(MinecraftServer server) {
		if (RETURNING.isEmpty()) {
			return;
		}
		for (UUID id : List.copyOf(RETURNING)) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			RETURNING.remove(id);
			if (p != null) {
				unstash(p);
				save(server);
				if (Colosseum.canReturn(p)) {
					p.sendSystemMessage(Component.translatable("message.arcanum.pvp.come_back").withStyle(ChatFormatting.GOLD));
				}
			}
		}
	}

	/** Met les affaires du joueur de côté et vide son inventaire. */
	static void stash(ServerPlayer p, ArenaRules rules) {
		if (p.hasAttached(STASH)) {
			return;
		}
		Inventory inventory = p.getInventory();
		List<ItemStack> items = new ArrayList<>();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			items.add(inventory.getItem(i).copy());
		}
		Optional<Body> body = rules.colosseum() ? Optional.of(Body.of(p)) : Optional.empty();
		p.setAttached(STASH, new Stash(List.copyOf(items), p.gameMode.getGameModeForPlayer(), body));
		inventory.clearContent();
		if (rules.colosseum()) {
			p.stopRiding();
			p.setExperienceLevels(0);
			p.setExperiencePoints(0);
		}
	}

	/**
	 * Reprend l'équipement de partie et rend au joueur ses affaires et son mode de jeu. Sans effet hors partie.
	 * Vrai s'il a aussi été ramené à sa place, dans l'état exact où il était (grand Colisée).
	 */
	static boolean unstash(ServerPlayer p) {
		Stash stash = p.getAttached(STASH);
		if (stash == null) {
			return false;
		}
		p.closeContainer(); // un objet tenu par la souris retourne dans l'inventaire
		p.removeAttached(STASH);
		Inventory inventory = p.getInventory();
		List<ItemStack> found = new ArrayList<>(); // ramassé pendant la partie : le joueur le garde
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty() && !stack.has(MATCH_ITEM)) {
				found.add(stack.copy());
			}
		}
		inventory.clearContent();
		for (int i = 0; i < stash.items().size(); i++) {
			inventory.setItem(i, stash.items().get(i).copy());
		}
		p.setGameMode(stash.mode());
		updateHealth(p, null);
		if (stash.body().isPresent()) {
			// Rien à garder de l'arène (tout s'y répare) : le joueur repart exactement comme il est venu.
			stash.body().get().give(p);
			return true;
		}
		found.forEach(stack -> addOrDrop(p, stack));
		return false;
	}

	/**
	 * Donne ou complète l'équipement : bâtons déjà choisis gardés et remis à plein, bâtons manquants redonnés vierges,
	 * armure neuve et portée, 64 pommes d'or.
	 */
	static void refresh(ServerPlayer p, ArenaRules rules) {
		Inventory inventory = p.getInventory();
		int[] owned = new int[SpellTiers.MAX + 1];
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.has(MATCH_ITEM)) {
				continue;
			}
			if (stack.getItem() instanceof SpellStaffItem s) {
				StaffCharges.refill(stack);
				owned[SpellTiers.of(s.spell())]++;
			} else if (stack.getItem() instanceof BlankStaffItem b) {
				owned[b.tier()]++;
			} else {
				inventory.setItem(i, ItemStack.EMPTY); // armure et pommes : redonnées neuves ci-dessous
			}
		}
		for (int i = 0; i < ARMOR_SLOTS.length; i++) {
			ItemStack worn = p.getItemBySlot(ARMOR_SLOTS[i]);
			p.setItemSlot(ARMOR_SLOTS[i], marked(new ItemStack(ArchmageArmor.items().get(i))));
			if (!worn.isEmpty()) {
				addOrDrop(p, worn);
			}
		}
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			for (int n = owned[tier]; n < rules.staffs()[tier]; n++) {
				addOrDrop(p, marked(new ItemStack(Colosseum.blank(tier))));
			}
		}
		if (rules.apples() > 0) {
			addOrDrop(p, marked(new ItemStack(Items.GOLDEN_APPLE, rules.apples())));
		}
		updateHealth(p, rules);
	}

	/** Le même équipement, hors partie et à garder ({@code /arcanum colisee kit}). */
	static void give(ServerPlayer p) {
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			for (int n = 0; n < CLASSIC.staffs()[tier]; n++) {
				addOrDrop(p, new ItemStack(Colosseum.blank(tier)));
			}
		}
		ArchmageArmor.items().forEach(item -> addOrDrop(p, new ItemStack(item)));
		addOrDrop(p, new ItemStack(Items.GOLDEN_APPLE, CLASSIC.apples()));
	}

	/**
	 * Vie de partie : doublée tant que l'armure complète est portée, ou fixe si les règles donnent un nombre.
	 * {@code rules} null : hors partie, vie normale. Jamais sauvegardée avec le joueur.
	 */
	static void updateHealth(ServerPlayer p, @Nullable ArenaRules rules) {
		AttributeInstance health = p.getAttribute(Attributes.MAX_HEALTH);
		boolean fixed = rules != null && rules.health() > 0;
		boolean wanted = rules != null && (fixed || ArchmageArmor.wearsFullSet(p));
		if (health == null || health.hasModifier(DOUBLE_HEALTH) == wanted) {
			return;
		}
		if (fixed) {
			health.addTransientModifier(new AttributeModifier(DOUBLE_HEALTH, rules.health() - health.getValue(), AttributeModifier.Operation.ADD_VALUE));
		} else if (wanted) {
			health.addTransientModifier(new AttributeModifier(DOUBLE_HEALTH, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else {
			health.removeModifier(DOUBLE_HEALTH);
			p.setHealth(Math.min(p.getHealth(), p.getMaxHealth()));
		}
	}

	/** Fin de partie : l'équipement jeté au sol disparaît. */
	static void sweep(ServerLevel level, AABB area) {
		level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().has(MATCH_ITEM)).forEach(ItemEntity::discard);
	}

	private static ItemStack marked(ItemStack stack) {
		stack.set(MATCH_ITEM, true);
		return stack;
	}

	private static void addOrDrop(ServerPlayer p, ItemStack stack) {
		if (!p.getInventory().add(stack) && !stack.isEmpty()) {
			p.level().addFreshEntity(new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), stack));
		}
	}
}