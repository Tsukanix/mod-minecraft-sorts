package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.DangerPayload;
import com.tsukanix.arcanum.combat.Defense;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidOptions;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.raid.WeakPoint;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Un faux joueur, seul ou à plusieurs, affronte chaque boss pour de vrai : mana comptée, il vise, réagit aux zones rouges avec un temps
 * de retard, esquive. Il ne connaît pas les énigmes des boss. Long : seulement avec {@code ARCANUM_BOT=<raids séparés par des virgules, ou tout>}
 * et {@code ARCANUM_BOT_N=<joueurs>}, {@code ARCANUM_BOT_LEVEL=<normal, heroic, mythic>} ; résultats dans le journal ([bot]).
 * {@code ARCANUM_BOT_KIT=epee} : il se bat à l'épée, sans un seul sort ; {@code mixte} : un sur deux.
 */
public class RaidBotGameTests {
	/** Temps de combat au plus, en ticks ; {@code ARCANUM_BOT_LIMIT} le donne en minutes. */
	private static final int LIMIT = 20 * 60 * Integer.parseInt(java.util.Objects.requireNonNullElse(System.getenv("ARCANUM_BOT_LIMIT"), "40"));
	private static final java.lang.reflect.Field TICKER = ticker();
	private static final int REACTION = 9;
	/** Recharge d'une épée, en ticks. */
	private static final int SWING = 13;
	/** Part des zones qu'il ne remarque pas, comme un vrai joueur dans l'action. */
	private static final double MISSED = 0.3;
	/** Part des coups et des sorts qui visent le point faible quand il se montre. */
	private static final double SHARP = 0.7;
	private static final double SPEED = 0.27;
	private static final Item[][] ARMOUR = {
		{ Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS },
		{ Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS } };
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** Sorts simples à viser, du début puis du milieu de l'aventure, avec le temps d'appui. */
	private static final List<Map.Entry<String, Integer>> EARLY = List.of(Map.entry("ember", 32), Map.entry("wind_crescent", 1), Map.entry("steel_fan", 1), Map.entry("scarlet_shot", 1));
	private static final List<Map.Entry<String, Integer>> LATE = List.of(Map.entry("rune_mill", 84), Map.entry("ember", 32), Map.entry("thunder_lance", 42), Map.entry("wind_crescent", 1),
		Map.entry("steel_fan", 1), Map.entry("scarlet_shot", 1));

	private record Zone(DangerPayload d, int from, int until) {
		boolean holds(Vec3 p) {
			double x = p.x - d.at().x;
			double z = p.z - d.at().z;
			if (d.width() <= 0) {
				return Math.hypot(x, z) < d.radius() + 0.5;
			}
			double yaw = Math.toRadians(d.yaw());
			double along = -Math.sin(yaw) * x + Math.cos(yaw) * z;
			double side = Math.cos(yaw) * x + Math.sin(yaw) * z;
			return along > -0.5 && along < d.radius() + 0.5 && Math.abs(side) < d.width() / 2 + 0.5;
		}
	}

	private static final class Bot {
		final ServerPlayer p;
		final int turn;
		final List<Zone> zones = new ArrayList<>();
		int spell;
		int held = -1;
		int wait;
		double taken;
		float last;
		int casts;
		int far;
		RaidCreature aim;
		/** Où il veut aller à tout prix : l'ombre d'un pilier, un allié à terre. */
		Vec3 goal;
		/** Sort choisi pour une raison précise (soin, coup d'arrêt), et son temps d'appui. */
		Map.Entry<String, Integer> urgent;
		int healAt;
		/** À l'épée : jamais un sort. */
		boolean sword;
		int blows;
		/** Vise-t-il le cristal avec ce sort ? */
		boolean sharp;
		/** Fois où on a dû le poser près de sa cible. */
		int lifts;
		final Map<String, Float> by = new java.util.TreeMap<>();
		final Map<String, Float> dealt = new java.util.TreeMap<>();

		Bot(ServerPlayer p, int turn) {
			this.p = p;
			this.turn = turn;
		}
	}

	@GameTest(maxTicks = 400000, environment = "arcanum:raid_bot")
	public void bots(GameTestHelper helper) {
		String wanted = System.getenv("ARCANUM_BOT");
		if (wanted == null || wanted.isBlank()) {
			helper.succeed();
			return;
		}
		String many = System.getenv("ARCANUM_BOT_N");
		int n = many == null ? 1 : Integer.parseInt(many);
		String hard = System.getenv("ARCANUM_BOT_LEVEL");
		RaidOptions.Difficulty level = hard == null ? RaidOptions.Difficulty.NORMAL : RaidOptions.Difficulty.valueOf(hard.toUpperCase(Locale.ROOT));
		MinecraftServer server = helper.getLevel().getServer();
		Raids.stop(server);
		List<String> order = List.copyOf(Raids.ids());
		List<String> todo = wanted.equals("tout") ? order : Arrays.asList(wanted.split(","));
		List<Bot> bots = IntStream.range(0, n).mapToObj(i -> new Bot(com.tsukanix.arcanum.Guests.survival(ArenaGameTests.player(helper)), i)).toList();
		String kit = java.util.Objects.requireNonNullElse(System.getenv("ARCANUM_BOT_KIT"), "baton");
		bots.forEach(b -> b.sword = kit.equals("epee") || kit.equals("mixte") && b.turn % 2 == 0);
		int[] at = { 0, 0 }; // raid, ticks de combat
		int[] tries = { 0, 0 }; // au départ, et ce qu'il en reste avant la victoire (le raid les rend toutes à la fin)
		Danger.watcher = (p, d) -> bots.stream().filter(b -> b.p == p && d.hostile() && p.getRandom().nextDouble() > MISSED).forEach(b -> b.zones.add(new Zone(d, at[1], at[1] + d.ticks())));
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
			if (e instanceof RaidCreature c) {
				bots.stream().filter(b -> b.p == source.getEntity()).forEach(b -> b.dealt.merge(c.model(), RaidCreature.real(c, taken), Float::sum));
			}
		});
		helper.onEachTick(() -> {
			if (at[0] >= todo.size()) {
				return;
			}
			String id = todo.get(at[0]);
			int rank = order.indexOf(id);
			Raid raid = Raids.of(bots.getFirst().p);
			if (raid == null) {
				if (!Raids.busy()) {
					String error = Raids.start(server, new RaidOptions(id, RaidOptions.Variant.BOSS, level), bots.stream().map(b -> b.p).toList());
					helper.assertTrue(error == null, id + " : " + error);
					at[1] = 0;
				}
				return;
			}
			if (raid.fighting()) {
				if (at[1] == 0) {
					tries[0] = raid.triesLeft();
					for (Bot b : bots) {
						ready(b, rank);
					}
				}
				at[1]++;
				if (at[1] % 600 == 0) {
					Arcanum.LOGGER.info("[bot]     {} s, mana {}, essais {} : {}", at[1] / 20, Mana.get(bots.getFirst().p).current(), raid.triesLeft(), raid.creatures().stream().filter(RaidCreature::boss)
						.map(c -> c.model() + (c.brain() == null ? "" : " [" + c.brain().phase() + " " + c.brain().current() + " à " + Math.round(c.distanceTo(bots.getFirst().p)) + " vu " + c.tickCount + " en " + c.blockPosition().toShortString() + "] ") + Math.round(c.left() * c.whole()) + "/" + Math.round(c.whole())).toList());
				}
				for (Bot b : bots) {
					act(b, raid, at[1], rank);
				}
			}
			if (raid.result() == null || raid.triesLeft() < tries[1]) {
				tries[1] = raid.triesLeft();
			}
			if (raid.result() != null || at[1] > LIMIT) {
				RaidCreature boss = raid.creatures().stream().filter(RaidCreature::boss).max(Comparator.comparingDouble(c -> c.whole())).orElse(null);
				double taken = bots.stream().mapToDouble(b -> b.taken).sum() / n;
				Arcanum.LOGGER.info(String.format(Locale.ROOT, "[bot] %s à %d : %s en %d s, %d essais perdus, %.0f dégâts reçus chacun par minute, %d sorts, reste %s, à %.0f blocs", id, n,
					raid.result() == null ? "PAS FINI" : raid.result(), at[1] / 20, tries[0] - tries[1], taken * 1200 / Math.max(1, at[1]), bots.stream().mapToInt(b -> b.casts).sum(),
					boss == null ? "-" : boss.model() + " " + Math.round(boss.left() * 100) + " %",
					boss == null ? 0 : boss.distanceTo(bots.getFirst().p)));
				for (Bot b : bots) {
					double given = b.dealt.values().stream().mapToDouble(Float::doubleValue).sum();
					Arcanum.LOGGER.info(String.format(Locale.ROOT, "[bot]   %s : %.1f dégâts par seconde, %d coups, posé %d fois ; reçus %s ; donnés %s", b.sword ? "épée" : "bâton",
						given * 20 / Math.max(1, at[1]), b.blows, b.lifts, b.by, b.dealt));
				}
				bots.forEach(b -> SpellCaster.interrupt(b.p));
				Raids.stop(server);
				at[0]++;
				at[1] = 0;
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(at[0] >= todo.size() && !Raids.busy(), "En cours");
			Danger.watcher = null;
			bots.forEach(b -> server.getPlayerList().remove(b.p));
		});
	}

	private static void ready(Bot b, int rank) {
		ServerPlayer p = b.p;
		p.getAbilities().invulnerable = false;
		p.getAbilities().instabuild = false;
		p.hasChangedDimension();
		p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(ARMOUR[rank < 2 ? 0 : 1][i]));
		}
		p.setItemSlot(EquipmentSlot.MAINHAND, b.sword ? new ItemStack(rank < 2 ? Items.IRON_SWORD : Items.DIAMOND_SWORD) : ItemStack.EMPTY);
		// Sans client, le jeu ne regarde pas ce qu'il porte : ni la force de l'épée ni l'armure ne compteraient.
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			p.getItemBySlot(slot).forEachModifier(slot, (attribute, modifier) -> {
				var value = p.getAttribute(attribute);
				if (value != null) {
					value.addOrUpdateTransientModifier(modifier);
				}
			});
		}
		Arcanum.LOGGER.info("[bot]   {} : force {}, armure {}", b.sword ? "épée" : "bâton", p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), p.getArmorValue());
		Mana.setInfinite(p, false);
		b.wait = 0;
		b.blows = 0;
		b.lifts = 0;
		b.zones.clear();
		b.held = -1;
		b.taken = 0;
		b.casts = 0;
		b.by.clear();
		b.dealt.clear();
		b.last = p.getHealth();
	}

	private static void act(Bot b, Raid raid, int now, int rank) {
		ServerPlayer p = b.p;
		if (b.last > p.getHealth()) {
			b.taken += b.last - p.getHealth();
			var source = p.getLastDamageSource();
			String what = source == null ? "?" : source.getMsgId();
			if (source != null && source.getEntity() instanceof RaidCreature c) {
				what = c.model() + (c.brain() == null || c.brain().current() == null ? "" : "/" + c.brain().current());
			}
			b.by.merge(what, b.last - p.getHealth(), Float::sum);
		}
		b.last = p.getHealth();
		b.zones.removeIf(z -> z.until < now - 2);
		if (!raid.standing().contains(p)) {
			b.held = -1;
			return;
		}
		if (Mana.get(p).current() > 60 + 10 * Math.min(4, rank)) {
			Mana.set(p, 60 + 10 * Math.min(4, rank));
		}
		if (now % 80 == 0) {
			p.heal(1); // le repos et la nourriture
		}
		// Le Général : marcher sur une lueur lui rend un souvenir ; à la fin, rester près de lui sans le frapper.
		for (RaidCreature c : raid.creatures()) {
			if (c.brain() instanceof com.tsukanix.arcanum.raid.boss.GeneralBrain g && !c.isDeadOrDying() && (g.phase() == 3 || g.phase() == 2 && !g.glows().isEmpty() && b.turn == 0)) {
				Vec3 to = g.phase() == 3 ? c.position().add(3 * Math.cos(b.turn), 0, 3 * Math.sin(b.turn)) : g.glows().getFirst();
				Vec3 way = to.subtract(p.position()).multiply(1, 0, 1);
				walk(b, way.length() < 0.6 ? Vec3.ZERO : way.normalize().scale(SPEED));
				if (++b.far > 160) { // un obstacle : il en aurait fait le tour
					b.far = 0;
					p.teleportTo(raid.level(), to.x, to.y, to.z, java.util.Set.of(), 0, 0, true);
				}
				return;
			}
		}
		// Comme un joueur : le boss quand il craint les coups, sinon ce qui brille, sinon le plus proche ; et il garde sa cible.
		List<RaidCreature> open = raid.creatures().stream().filter(c -> !c.isDeadOrDying() && !c.untouchable() && !(c.atFloor() && !c.model().equals("tombless_king")) && (c.brain() == null || c.brain() instanceof com.tsukanix.arcanum.raid.boss.KingBrain || c.brain().taken(p.position()) > 0.44F)).toList();
		// Les deux chaînes du Titan : l'équipe se partage, comme le dit le message ; qui a fini aide l'autre.
		List<RaidCreature> last = open.stream().filter(c -> c.model().equals("last_chain")).sorted(Comparator.comparingDouble(net.minecraft.world.entity.Entity::getX)).toList();
		if (last.size() == 2) {
			open = List.of(last.get(raid.players().indexOf(p) % 2));
			b.aim = open.getFirst();
		}
		RaidCreature chief = raid.creatures().stream().max(Comparator.comparingDouble(RaidCreature::whole)).orElse(null);
		RaidCreature chain = open.stream().filter(c -> c.model().equals("sleep_chain")).min(Comparator.comparingDouble(c -> c.distanceToSqr(p))).orElse(null);
		if (chain != null) {
			b.aim = chain; // le message le dit : briser les chaînes d'abord
		} else if (open.contains(chief)) {
			b.aim = chief;
		} else if (!open.contains(b.aim) || b.aim.distanceTo(p) > 45) {
			b.aim = null;
		}
		if (b.sword && b.aim != chief && (b.aim == null || !b.aim.hasGlowingTag())) { // à l'épée, on court à ce qui brille : la main posée, pas celle au-dessus du vide
			b.aim = open.stream().filter(net.minecraft.world.entity.Entity::hasGlowingTag).min(Comparator.comparingDouble(c -> c.distanceToSqr(p))).orElse(b.aim);
		}
		RaidCreature target = b.aim != null ? b.aim : open.stream()
			.min(Comparator.comparingDouble(c -> c.distanceTo(p) + (c.hasGlowingTag() ? 0 : 60))).orElse(raid.creatures().stream().filter(c -> !c.isDeadOrDying()).findFirst().orElse(null));
		b.aim = target;
		if (target == null) {
			walk(b, Vec3.ZERO);
			return;
		}
		Vec3 weak = b.sharp ? weak(b, target) : null;
		Vec3 aim = (weak != null ? weak : target.getBoundingBox().getCenter()).subtract(p.getEyePosition()).normalize();
		p.setYRot((float) Math.toDegrees(Math.atan2(-aim.x, aim.z)));
		p.setYHeadRot(p.getYRot());
		p.setXRot((float) -Math.toDegrees(Math.asin(aim.y)));
		b.goal = goal(raid, p, chief, b.sword);
		if (b.held < 0 && b.wait <= 0) {
			boolean cut = rank >= 2 && chief != null && chief.brain() != null && chief.brain().interruptible() && open.contains(chief);
			b.urgent = b.sword ? null : p.getHealth() < 9 && now >= b.healAt ? Map.entry("bloom", 50) : cut ? Map.entry("watchers", 40) : null;
			if (b.urgent != null && b.urgent.getKey().equals("bloom")) {
				b.healAt = now + 200;
			}
		}
		walk(b, choose(b, target, now));
		// Il ne sait pas contourner un mur : après 4 s trop loin ou sans vue, on le pose près de sa cible, comme s'il avait fait le tour.
		boolean pit = chief != null && chief.brain() instanceof com.tsukanix.arcanum.raid.boss.KingBrain && p.getY() < chief.getY() - 1.5; // tombé dans la fosse : ses marches se sautent, il ne saute pas
		b.far = pit ? b.far + 1 : b.goal != null || b.sword && !open.contains(target) ? 0 : Math.hypot(p.getX() - target.getX(), p.getZ() - target.getZ()) > (b.sword ? 8 : 20) + target.getBbWidth() / 2 || !p.hasLineOfSight(target) ? b.far + 1 : 0;
		if (b.far > 80) {
			b.far = 0;
			Vec3 spot = place(raid, p, target, b.sword ? 1 : 7);
			if (spot != null) {
				b.lifts++;
				p.teleportTo(raid.level(), spot.x, spot.y, spot.z, java.util.Set.of(), 0, 0, true);
			}
		}
		if (b.zones.stream().anyMatch(z -> z.from + REACTION <= now && z.until - now <= 3 && z.until >= now && z.holds(p.position()))) {
			Defense.dodge(p);
		}
		if (b.sword) {
			strike(b, target, now);
		} else {
			cast(b, rank < 2 ? EARLY : LATE);
		}
	}

	private static java.lang.reflect.Field ticker() {
		try {
			java.lang.reflect.Field f = net.minecraft.world.entity.LivingEntity.class.getDeclaredField("attackStrengthTicker");
			f.setAccessible(true);
			return f;
		} catch (NoSuchFieldException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Un coup d'épée, comme un vrai clic : à portée de main, sans mur entre les deux, l'arme prête. */
	private static void strike(Bot b, RaidCreature target, int now) {
		ServerPlayer p = b.p;
		if (now < b.wait || !target.isAlive()) {
			return;
		}
		RaidCreature near = target;
		if (!reaches(p, target)) { // comme un joueur : ce qui l'embête et qu'il peut toucher
			near = p.level().getEntitiesOfClass(RaidCreature.class, p.getBoundingBox().inflate(4), c -> c.isAlive() && !c.untouchable() && reaches(p, c)).stream()
				.min(Comparator.comparingDouble(c -> c.distanceToSqr(p))).orElse(null);
		}
		if (near == null) {
			return;
		}
		Vec3 weak = weak(b, near);
		Vec3 at = weak != null && p.getRandom().nextDouble() < SHARP ? weak : aim(p, near);
		Vec3 look = at.subtract(p.getEyePosition()).normalize();
		p.setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
		p.setYHeadRot(p.getYRot());
		p.setXRot((float) -Math.toDegrees(Math.asin(look.y)));
		try { // un joueur d'essai n'a pas de client pour faire remonter son bras
			TICKER.setInt(p, 100);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker().interact(p, p.level(), net.minecraft.world.InteractionHand.MAIN_HAND, near, null);
		p.attack(near);
		b.blows++;
		b.wait = now + SWING + p.getRandom().nextInt(4); // personne ne clique pile au bon tick
	}

	/** Le cristal qu'il voit et, à l'épée, qu'il peut toucher d'ici ; sinon null. */
	private static @org.jspecify.annotations.Nullable Vec3 weak(Bot b, RaidCreature c) {
		if (c.weak() == WeakPoint.HIDDEN) {
			return null;
		}
		Vec3 eye = b.p.getEyePosition();
		return WeakPoint.of(c.model()).stream().map(w -> w.at(c.position(), c.yBodyRot, c.getScale())).filter(at -> {
			if (!b.sword) {
				return true;
			}
			double reach = b.p.entityInteractionRange();
			return c.getBoundingBox().contains(eye) || c.getBoundingBox().clip(eye, eye.add(at.subtract(eye).normalize().scale(reach))).isPresent();
		}).min(Comparator.comparingDouble(eye::distanceToSqr)).orElse(null);
	}

	private static Vec3 aim(ServerPlayer p, RaidCreature c) {
		AABB box = c.getBoundingBox();
		Vec3 eye = p.getEyePosition();
		return new Vec3(Math.clamp(eye.x, box.minX, box.maxX), Math.clamp(eye.y, box.minY, box.maxY), Math.clamp(eye.z, box.minZ, box.maxZ)).lerp(box.getCenter(), 0.05);
	}

	private static boolean reaches(ServerPlayer p, RaidCreature c) {
		return c.getBoundingBox().distanceToSqr(p.getEyePosition()) <= p.entityInteractionRange() * p.entityInteractionRange()
			&& p.level().clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), aim(p, c), net.minecraft.world.level.ClipContext.Block.COLLIDER,
				net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
	}

	private static @org.jspecify.annotations.Nullable Vec3 place(Raid raid, ServerPlayer p, RaidCreature target, double off) {
		double floor = raid.map().plan.stage().getY();
		for (int i = 0; i < 48; i++) {
			double a = p.getRandom().nextDouble() * Math.PI * 2;
			double r = target.getBbWidth() / 2 + off + i % 8;
			for (double y : new double[] { floor, target.getY(), floor + 1 }) {
				Vec3 q = new Vec3(target.getX() + Math.cos(a) * r, y, target.getZ() + Math.sin(a) * r);
				AABB box = p.getBoundingBox().move(q.subtract(p.position()));
				boolean seen = raid.level().clip(new net.minecraft.world.level.ClipContext(q.add(0, 1.6, 0), target.getBoundingBox().getCenter(),
					net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
				if (seen && raid.level().noCollision(p, box) && !raid.level().noCollision(p, box.expandTowards(0, -1, 0))) {
					return q;
				}
			}
		}
		return null;
	}

	private static @org.jspecify.annotations.Nullable Vec3 goal(Raid raid, ServerPlayer p, @org.jspecify.annotations.Nullable RaidCreature chief, boolean sword) {
		if (chief != null && chief.brain() instanceof com.tsukanix.arcanum.raid.boss.WardenBrain w && "gaze".equals(w.current())) {
			Vec3 best = null;
			for (net.minecraft.core.BlockPos at : SandTemplePlan.PILLARS) {
				Vec3 foot = Vec3.atBottomCenterOf(at);
				Vec3 shade = foot.add(foot.subtract(chief.position()).multiply(1, 0, 1).normalize().scale(3.4));
				boolean lit = raid.level().clip(new net.minecraft.world.level.ClipContext(chief.getEyePosition(), shade.add(0, 1.5, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
					net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
				if (!lit && (best == null || shade.distanceTo(p.position()) < best.distanceTo(p.position()))) {
					best = shade;
				}
			}
			return best;
		}
		// Le Léviathan aspire : courir à l'opposé de sa gueule.
		if (chief != null && chief.brain() instanceof com.tsukanix.arcanum.raid.boss.LeviathanBrain l && "suction".equals(l.current())) {
			return p.position().add(p.position().subtract(chief.position()).multiply(1, 0, 1).normalize().scale(8));
		}
		// Le Gardien, à la fin : attendre son regard devant un miroir levé.
		if (chief != null && chief.brain() instanceof com.tsukanix.arcanum.raid.boss.WardenBrain w && w.phase() == 2 && w.returned() < 3) {
			return raid.creatures().stream().filter(c -> c.model().equals("sun_mirror") && c.form() == 1).min(Comparator.comparingDouble(c -> c.distanceToSqr(p)))
				.map(c -> c.position().add(chief.position().subtract(c.position()).multiply(1, 0, 1).normalize().scale(1.4))).orElse(null);
		}
		// Le Roi, à la fin : se mettre derrière lui pour le pousser dans sa tombe.
		if (chief != null && chief.brain() instanceof com.tsukanix.arcanum.raid.boss.KingBrain k && k.phase() == 2) {
			Vec3 out = chief.position().subtract(Vec3.atBottomCenterOf(raid.map().plan.stage())).multiply(1, 0, 1);
			double off = sword ? 1.8 : 6; // à l'épée, il doit rester à portée de bras
			return chief.position().add(out.length() < 0.5 ? new Vec3(off, 0, 0) : out.normalize().scale(off));
		}
		List<ServerPlayer> up = raid.standing();
		for (ServerPlayer o : raid.players()) {
			if (!up.contains(o) && up.stream().min(Comparator.comparingDouble(q -> q.distanceToSqr(o))).orElse(null) == p) {
				return o.position();
			}
		}
		return null;
	}

	private static void cast(Bot b, List<Map.Entry<String, Integer>> usual) {
		ServerPlayer p = b.p;
		List<Map.Entry<String, Integer>> kit = b.urgent == null ? usual : List.of(b.urgent);
		if (b.urgent != null) {
			b.spell = 0;
		}
		if (b.held >= 0) {
			Spell spell = ArenaGameTests.spell(kit.get(b.spell).getKey());
			if (++b.held > kit.get(b.spell).getValue() || !SpellCaster.isActive(p)) {
				if (spell.mode() != CastMode.TAP) {
					SpellCaster.release(p, false);
				}
				b.held = -1;
				b.wait = 6;
			}
			return;
		}
		if (b.wait-- > 0 || SpellCaster.isActive(p)) {
			return;
		}
		if (Mana.get(p).current() < 12) {
			b.wait = 90; // il laisse revenir sa mana
			return;
		}
		b.spell = (b.spell + 1) % kit.size();
		if (SpellCaster.press(p, ArenaGameTests.spell(kit.get(b.spell).getKey()))) {
			b.held = 0;
			b.sharp = p.getRandom().nextDouble() < SHARP;
			b.casts++;
		}
	}

	/** La meilleure direction : hors des zones annoncées, à bonne distance, sur un sol. */
	private static Vec3 choose(Bot b, RaidCreature target, int now) {
		ServerPlayer p = b.p;
		Vec3 best = Vec3.ZERO;
		double score = Double.MAX_VALUE;
		for (int i = -1; i < 16; i++) {
			double a = i * Math.PI / 8;
			Vec3 step = i < 0 ? Vec3.ZERO : new Vec3(Math.cos(a) * SPEED, 0, Math.sin(a) * SPEED);
			double s = 0;
			for (int ahead : new int[] { 4, 10, 18 }) {
				Vec3 q = p.position().add(step.scale(ahead));
				for (Zone z : b.zones) {
					if (z.from + REACTION <= now && z.until >= now && z.holds(q)) {
						s += 100 + ahead;
					}
				}
			}
			Vec3 near = p.position().add(step.scale(4));
			if (i >= 0) {
				AABB box = p.getBoundingBox().move(step.scale(4)).move(0, 1.1, 0);
				boolean wall = !p.level().noCollision(p, box);
				boolean hole = p.level().noCollision(p, p.getBoundingBox().move(step.scale(4)).expandTowards(0, -3, 0));
				s += wall ? 60 : 0;
				s += hole ? 500 : 0;
				// Prudent près du vide : un recul l'y pousserait.
				s += p.level().noCollision(p, p.getBoundingBox().move(step.scale(16)).expandTowards(0, -3, 0)) ? 12 : 0;
				s += 0.3;
			}
			if (b.goal != null) {
				s += 6 * Math.hypot(near.x - b.goal.x, near.z - b.goal.z);
			}
			double d = b.goal != null ? 10 : Math.hypot(near.x - target.getX(), near.z - target.getZ()) - target.getBbWidth() / 2;
			s += b.sword ? Math.max(0, 0.6 - d) * 3 + Math.max(0, d - 1.4) * 3 : Math.max(0, 8 - d) * 3 + Math.max(0, d - 13) * 3;
			s += i < 0 ? 0 : 0.4 * Math.cos(a - b.turn - now / 60.0); // tourne un peu, chacun à sa façon
			if (s < score) {
				score = s;
				best = step;
			}
		}
		return best;
	}

	/** Un joueur d'essai n'a pas de client : on fait ce que ferait le sien. */
	private static void walk(Bot b, Vec3 step) {
		ServerPlayer p = b.p;
		Vec3 v = p.getDeltaMovement();
		double fall = p.isInWater() ? (p.isUnderWater() ? 0.12 : 0) : p.onGround() && v.y <= 0 ? -0.1 : v.y - 0.08;
		p.move(MoverType.SELF, new Vec3(step.x + v.x, fall, step.z + v.z));
		p.setDeltaMovement(p.onGround() ? new Vec3(v.x * 0.55, 0, v.z * 0.55) : new Vec3(v.x * 0.9, fall * 0.98, v.z * 0.9));
	}
}
