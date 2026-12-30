package com.tsukanix.arcanum.client.weapon;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.weapon.Arms;
import com.tsukanix.arcanum.weapon.Chains;
import com.tsukanix.arcanum.weapon.Stroke;
import com.tsukanix.arcanum.weapon.StrokePayload;
import com.tsukanix.arcanum.weapon.Strokes;
import com.tsukanix.arcanum.weapon.Twin;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;

/**
 * Joue le mouvement de chaque coup d'arme, à la première personne et sur le corps des joueurs. Le même mouvement ({@link Motion}) sert aux
 * deux vues : ici on place la main et l'arme, le bras suit. Tant qu'un mouvement dure, le balancement de Minecraft est caché.
 */
public final class StrokePlayer {
	/** Où est la main de Minecraft au repos, depuis l'œil (blocs) : c'est de là que partent les places de {@link Pose}. */
	private static final Vector3f HAND = new Vector3f(0.56F, -0.52F, -0.72F);
	/** La main au repos vue du dehors, et de combien ses gestes y sont plus grands : on ne voit bien que ce qui est ample. */
	private static final Vector3f BODY_HAND = new Vector3f(0.42F, -0.62F, -0.6F);
	private static final float BODY_REACH = 1.5F;
	private static final float BODY_SIDE = 1.1F;
	/** Dans la vue, un bras trop tendu rapetisse l'arme, et une arme qui vise le sol sort de l'écran. */
	private static final float VIEW_REACH = 0.6F;
	private static final float VIEW_LIFT = 0.36F;
	/** Dans la vue, un tour complet passe lentement devant les yeux et vite dans le dos. */
	private static final float VIEW_LINGER = 0.8F;
	/** L'épaule droite, depuis l'œil. */
	private static final Vector3f SHOULDER = new Vector3f(0.3125F, -0.375F, 0);
	private static final float HEAD_PITCH = 0.7F;
	private static final float TWIST = 0.35F;
	private static final float MAX_TWIST = 0.6F;
	/** Sous ce nombre de ticks, un coup ne se lit plus. */
	private static final int SHORTEST = 5;
	/** Le balancement de Minecraft dure six ticks : il ne doit pas réapparaître à la fin d'un coup plus court. */
	private static final int VANILLA = 8;
	/** Après un coup, l'arme descend moins que dans Minecraft pendant sa recharge : on voit la fin du geste. */
	private static final float DIP = 0.35F;
	/** Avec deux dagues, chaque main a le temps du coup de l'autre pour finir son geste. */
	private static final int RELAY = 2;
	/** Un coup dans le vide après cette pause reprend au premier. */
	private static final int PAUSE = 30;

	/** Un mouvement en cours. */
	private static final class Playing {
		final boolean off;
		final Stroke stroke;
		final Motion motion;
		final Tree tree;
		final int ticks;
		final Pose from;
		final float fromWeight;
		/** Jusqu'à quand l'arme descend moins pendant sa recharge. */
		final int settle;
		int age;
		/** Laboratoire : arrêté à cet instant. */
		float frozen = -1;

		Playing(boolean off, Stroke stroke, Tree tree, int ticks, int settle, Pose from, float fromWeight) {
			this.off = off;
			this.stroke = stroke;
			this.tree = tree;
			this.ticks = ticks;
			this.settle = settle;
			this.from = from;
			this.fromWeight = fromWeight;
			motion = Motions.of(stroke);
		}

		float time(float partial) {
			return frozen >= 0 ? frozen : Math.min(1, (age + partial) / ticks);
		}

		boolean moving(float partial) {
			return frozen >= 0 || age + partial < ticks;
		}

		Pose pose(float partial, boolean first) {
			return motion.at(time(partial), from, rest(tree, first));
		}

		float weight(float partial) {
			return motion.weight(time(partial), fromWeight);
		}
	}

	/** Ce qu'un corps dessiné doit savoir de son mouvement. */
	private record Shown(Pose pose, Tree tree, float weight, boolean twoHands, HumanoidArm arm) {
	}

	/** Un mouvement par joueur et par main. */
	private record Key(int entity, boolean off) {
	}

	private static final RenderStateDataKey<Shown> SHOWN = RenderStateDataKey.create(() -> "arcanum:stroke");
	private static final RenderStateDataKey<Shown> SHOWN_OFF = RenderStateDataKey.create(() -> "arcanum:stroke_off");
	private static final Map<Key, Playing> PLAYING = new HashMap<>();
	private static int clock;
	private static int count;
	private static int lastClick = -1000;
	/** Deux dagues : la main du dernier coup vu, puis celle du dernier coup porté, que le serveur compte de la même façon. */
	private static boolean lastOff;
	private static boolean hitOff;
	private static int lastHit = -1000;

	private StrokePlayer() {
	}

	/** Branche la réception et le temps. */
	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(StrokePayload.TYPE, (payload, context) -> {
			if (context.player().level().getEntity(payload.entity()) instanceof Player p) {
				start(p, payload.stroke(), payload.off());
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(StrokePlayer::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(PLAYING::clear));
	}

	private static void tick(Minecraft mc) {
		if (mc.isPaused()) {
			return;
		}
		clock++;
		PLAYING.entrySet().removeIf(e -> {
			Playing p = e.getValue();
			p.age++;
			return p.frozen < 0 && p.age >= Math.max(p.settle, Math.max(p.ticks, VANILLA)) || mc.level == null || !(mc.level.getEntity(e.getKey().entity) instanceof Player who) || tree(who) != p.tree || p.off && !Twin.daggers(who);
		});
	}

	/** L'arme qui bouge : le bouclier quand on bloque, sinon celle de la main. */
	private static @Nullable Tree tree(Player p) {
		return p.isBlocking() ? Tree.SHIELD : Arms.held(p);
	}

	/** Où pointe chaque arme au repos : son modèle ne la tient pas toujours pareil. */
	private static Pose rest(Tree tree, boolean first) {
		float pitch = switch (tree) {
			case SPEAR -> first ? 80 : 90;
			case TRIDENT -> first ? 65 : 90;
			case BOW, SHORTBOW, LONGBOW -> first ? 110 : 95;
			case CROSSBOW, SHIELD -> 0;
			default -> first ? 110 : 80;
		};
		return new Pose(0, 0, 0, 0, pitch, 0);
	}

	/** Montre ce mouvement sur ce joueur, avec cette main, ou avec les deux si le coup le veut. */
	private static void start(Player p, Stroke stroke, boolean off) {
		Tree tree = tree(p);
		if (tree == null) {
			return;
		}
		boolean twin = tree == Tree.DAGGER && Twin.daggers(p);
		if (twin && Strokes.both(stroke)) {
			start(p, tree, stroke, false, true);
			start(p, tree, stroke, true, true);
		} else {
			start(p, tree, stroke, twin && off, twin);
		}
	}

	/** Le mouvement part de là où l'arme de cette main se trouve déjà. */
	private static void start(Player p, Tree tree, Stroke stroke, boolean off, boolean twin) {
		Key key = new Key(p.getId(), off);
		Playing old = PLAYING.get(key);
		boolean chained = old != null && old.tree == tree && old.moving(0);
		if (stroke == Stroke.REST && !chained) {
			return;
		}
		Motion motion = Motions.of(stroke);
		int delay = Math.round(p.getCurrentItemAttackStrengthDelay());
		boolean blow = tree.kind == Tree.Kind.MELEE || tree.kind == Tree.Kind.TWO_HANDED;
		int ticks = motion.isHeld() || !blow ? motion.ticks : Math.clamp(twin ? delay * RELAY : delay, Math.min(SHORTEST, motion.ticks), motion.ticks); // REST est plus court que SHORTEST
		Pose from = chained ? old.pose(0, true).turned(0) : rest(tree, true);
		PLAYING.put(key, new Playing(off, stroke, tree, ticks, blow ? delay : 0, from, chained ? old.weight(0) : 0));
	}

	/** Laboratoire : arrête ce mouvement à cet instant (0 à 1) sur ce joueur, ou le retire si l'instant est négatif. */
	public static void freeze(Player p, Stroke stroke, boolean off, float at) {
		PLAYING.keySet().removeIf(k -> k.entity == p.getId());
		if (at >= 0) {
			start(p, stroke, off);
			PLAYING.forEach((k, now) -> {
				if (k.entity == p.getId()) {
					now.frozen = at;
				}
			});
		}
	}

	/** Le mouvement en cours de cette main (laboratoire). */
	public static @Nullable Stroke current(Player p, boolean off) {
		Playing now = PLAYING.get(new Key(p.getId(), off));
		return now == null ? null : now.stroke;
	}

	/** Le joueur vient de cliquer pour frapper : le bon coup part tout de suite, et le serveur le montre aux autres. */
	public static void attack(LocalPlayer p, @Nullable HitResult aim) {
		Tree tree = Arms.held(p);
		if (tree == null || Strokes.of(tree) == null) {
			return;
		}
		boolean ready = p.getAttackStrengthScale(0.5F) >= Chains.READY;
		boolean hits = aim != null && aim.getType() == HitResult.Type.ENTITY;
		Stroke stroke;
		if (ready && ChainHud.length() > 0 && (ChainHud.step() > 0 || hits)) {
			stroke = Strokes.next(tree, ChainHud.step(), ChainHud.length());
			count = ChainHud.step() + 1;
		} else {
			count = clock - lastClick > PAUSE ? 0 : count;
			stroke = Strokes.free(tree, count++);
		}
		if (stroke == null) {
			return;
		}
		boolean off = Twin.daggers(p) && turn(hits);
		lastClick = clock;
		start(p, stroke, off);
		if (ClientPlayNetworking.canSend(StrokePayload.TYPE)) {
			ClientPlayNetworking.send(new StrokePayload(p.getId(), stroke, off));
		}
	}

	/** Deux dagues : est-ce à l'autre main ? Un coup dans le vide alterne aussi, mais ne compte pas pour le serveur. */
	private static boolean turn(boolean hits) {
		if (hits) {
			lastOff = clock - lastHit <= Twin.PAUSE && !hitOff;
			hitOff = lastOff;
			lastHit = clock;
		} else {
			lastOff = clock - lastClick <= Twin.PAUSE && !lastOff;
		}
		return lastOff;
	}

	// ------------------------------------------------------------------ première personne

	private static @Nullable Playing mine() {
		return mine(InteractionHand.MAIN_HAND);
	}

	private static @Nullable Playing mine(InteractionHand hand) {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null ? null : PLAYING.get(new Key(p.getId(), hand == InteractionHand.OFF_HAND));
	}

	private static float partial() {
		return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
	}

	/** De combien l'arme descend pendant sa recharge. */
	public static float lower(InteractionHand hand, float usual) {
		Playing p = mine(hand);
		if (p == null && hand == InteractionHand.MAIN_HAND && mine(InteractionHand.OFF_HAND) != null) {
			return usual * DIP;
		}
		return p == null || p.tree == Tree.SHIELD ? usual : usual * DIP * (p.moving(partial()) ? 1 - p.weight(partial()) : 1);
	}

	/** Place l'arme dans la vue, au lieu du balancement de Minecraft. Vrai si c'est fait. */
	public static boolean firstPerson(PoseStack stack, InteractionHand hand, int side) {
		Playing p = mine(hand);
		if (p == null && hand == InteractionHand.MAIN_HAND && mine(InteractionHand.OFF_HAND) != null) {
			return true; // l'autre main frappe : celle-ci ne bouge pas
		}
		if (p == null || p.tree == Tree.SHIELD) {
			return false;
		}
		if (p.moving(partial())) {
			place(stack, p, side);
		}
		return true;
	}

	/** Pousse le bouclier levé. */
	public static void shield(PoseStack stack, InteractionHand hand, int side) {
		LocalPlayer me = Minecraft.getInstance().player;
		Playing p = mine();
		if (p != null && p.tree == Tree.SHIELD && me.isBlocking() && me.getUsedItemHand() == hand && p.moving(partial())) {
			place(stack, p, side);
		}
	}

	private static float viewTurn(Pose pose) {
		float turn = pose.turn() * Mth.DEG_TO_RAD;
		return turn + VIEW_LINGER * Mth.sin(pose.yaw() * Mth.DEG_TO_RAD - turn) * Mth.sin(turn / 2);
	}

	private static void place(PoseStack stack, Playing p, int side) {
		Pose pose = p.pose(partial(), true);
		// Le tour du corps : la main tourne autour de l'œil avec l'arme.
		Quaternionf turn = new Quaternionf().rotateY(side * viewTurn(pose));
		float lift = p.tree == Tree.SHIELD ? 0 : VIEW_LIFT * Math.max(0, -Mth.sin(pose.pitch() * Mth.DEG_TO_RAD));
		Vector3f home = new Vector3f(side * HAND.x, HAND.y, HAND.z);
		Vector3f to = turn.transform(new Vector3f(home).add(side * pose.x(), pose.y() + lift, pose.z() < 0 ? pose.z() * VIEW_REACH : pose.z()));
		stack.translate(to.x - home.x, to.y - home.y, to.z - home.z);
		stack.rotate(turn.mul(pose.facing(side)).mul(rest(p.tree, true).facing(side).conjugate()));
	}

	// ------------------------------------------------------------------ le corps des joueurs

	/** Note le mouvement de ce joueur pour son dessin, main par main, et cache le balancement de Minecraft. */
	public static void extract(LivingEntity e, LivingEntityRenderState state, float partial) {
		note(e, state, SHOWN, false, partial);
		note(e, state, SHOWN_OFF, true, partial);
	}

	private static void note(LivingEntity e, LivingEntityRenderState state, RenderStateDataKey<Shown> key, boolean off, float partial) {
		Playing p = e instanceof Player && state instanceof HumanoidRenderState ? PLAYING.get(new Key(e.getId(), off)) : null;
		if (p == null) {
			state.setData(key, null);
			return;
		}
		HumanoidRenderState body = (HumanoidRenderState) state;
		HumanoidArm arm = p.tree == Tree.SHIELD ? e.getUsedItemHand().asArm(e.getMainArm()) : off ? e.getMainArm().getOpposite() : e.getMainArm();
		if (!p.moving(partial)) {
			state.setData(key, null);
			body.currentSwing = null;
			return;
		}
		Pose pose = p.pose(partial, false);
		state.setData(key, new Shown(pose, p.tree, p.weight(partial), p.motion.isTwoHands(), arm));
		body.bodyRot -= (arm == HumanoidArm.RIGHT ? 1 : -1) * pose.turn();
	}

	/** Le bras va vers la main, l'épaule suit, et l'autre main aussi quand l'arme en demande deux. Vrai si c'est fait. */
	public static boolean pose(HumanoidModel<?> model, HumanoidRenderState state) {
		Shown main = state.getData(SHOWN);
		Shown off = state.getData(SHOWN_OFF);
		if (main == null && off == null) {
			return false;
		}
		float twist = Math.clamp((main == null ? 0 : twist(model, main)) + (off == null ? 0 : twist(model, off)), -MAX_TWIST, MAX_TWIST);
		model.body.yRot = twist;
		float scale = 5 * state.ageScale;
		model.rightArm.z = Mth.sin(twist) * scale;
		model.rightArm.x = -Mth.cos(twist) * scale;
		model.leftArm.z = -Mth.sin(twist) * scale;
		model.leftArm.x = Mth.cos(twist) * scale;
		if (main != null) {
			reach(model, main);
		}
		if (off != null) {
			reach(model, off);
		}
		return true;
	}

	private static int side(Shown s) {
		return s.arm == HumanoidArm.RIGHT ? 1 : -1;
	}

	/** Où va la main, depuis le corps. */
	private static Vector3f hand(HumanoidModel<?> model, Shown s) {
		return look(model).transform(new Vector3f(side(s) * (BODY_HAND.x + s.pose.x() * BODY_SIDE), BODY_HAND.y + s.pose.y() * BODY_REACH, BODY_HAND.z + s.pose.z() * BODY_REACH));
	}

	private static float twist(HumanoidModel<?> model, Shown s) {
		Vector3f hand = hand(model, s);
		float aside = (float) Math.atan2(hand.x - side(s) * SHOULDER.x, -hand.z + 0.4F);
		return Math.clamp(aside * TWIST, -MAX_TWIST, MAX_TWIST) * s.weight;
	}

	private static void reach(HumanoidModel<?> model, Shown s) {
		Vector3f hand = hand(model, s);
		int side = side(s);
		reach(model.getArm(s.arm), hand, side, s.weight);
		if (s.twoHands) {
			reach(model.getArm(s.arm.getOpposite()), hand, -side, s.weight);
		}
	}

	/** Le regard du joueur, depuis son corps. */
	private static Quaternionf look(HumanoidModel<?> model) {
		return new Quaternionf().rotateY(-model.head.yRot).rotateX(-model.head.xRot * HEAD_PITCH);
	}

	/** Tourne ce bras vers ce point de la vue. Dans un modèle, la droite et le haut sont à l'envers. */
	private static void reach(ModelPart arm, Vector3f hand, int side, float weight) {
		Vector3f to = new Vector3f(-(hand.x - side * SHOULDER.x), -(hand.y - SHOULDER.y), hand.z).normalize();
		arm.xRot = Mth.rotLerpRad(weight, arm.xRot, (float) -Math.acos(Math.clamp(to.y, -1F, 1F)));
		arm.yRot = Mth.rotLerpRad(weight, arm.yRot, (float) Math.atan2(-to.x, -to.z));
		arm.zRot = Mth.rotLerpRad(weight, arm.zRot, 0);
	}

	/** Tourne l'arme dans la main pour qu'elle pointe où le mouvement le dit, quel que soit l'angle du bras. */
	public static void inHand(HumanoidModel<?> model, ArmedEntityRenderState state, HumanoidArm arm, PoseStack stack) {
		Shown main = state.getData(SHOWN);
		Shown s = main != null && main.arm == arm ? main : state.getData(SHOWN_OFF);
		if (s == null || s.arm != arm || s.tree == Tree.SHIELD || s.tree == Tree.CROSSBOW) {
			return;
		}
		int side = arm == HumanoidArm.RIGHT ? 1 : -1;
		ModelPart part = model.getArm(arm);
		Quaternionf hand = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).rotateX(-Mth.HALF_PI).rotateY(Mth.PI);
		Quaternionf wanted = new Quaternionf().rotateZ(Mth.PI).mul(look(model)).mul(s.pose.facing(side)).mul(rest(s.tree, false).facing(side).conjugate());
		stack.rotate(new Quaternionf().slerp(hand.conjugate().mul(wanted), s.weight));
	}
}
