package com.tsukanix.arcanum.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Les effets d'un lancement de sort : obtenu par {@code ctx.fx()}.
 * Quand le sort se termine (quelle que soit la raison), {@link #close()} est appelé par le moteur :
 * les cercles se referment, les débris finissent leur course, puis tout est supprimé.
 */
public final class FxScope {
	private final ServerLevel level;
	private final @Nullable UUID owner;
	private final List<FxObject> objects = new ArrayList<>();
	private boolean closed;
	/** Style des cercles créés sans style explicite : celui du sort (voir SpellContext.fx()). */
	private String defaultStyle = MagicCircle.DEFAULT_STYLE;
	/** Plafond d'entités d'effet de ce lancement ({@link Fx#MAX_PER_SCOPE} sauf demande, voir {@link #allowUpTo}). */
	private int limit = Fx.MAX_PER_SCOPE;

	/** @param owner joueur qui a lancé le sort (null pour un effet sans lanceur) */
	public FxScope(ServerLevel level, @Nullable UUID owner) {
		this.level = level;
		this.owner = owner;
	}

	/** Dessin des cercles créés sans style (un nom de {@link MagicCircle}). */
	public FxScope setDefaultStyle(String style) {
		this.defaultStyle = MagicCircle.styleOrDefault(style);
		return this;
	}

	/**
	 * Relève le plafond d'entités d'effet de ce lancement (sort à très nombreux débris), entre {@link Fx#MAX_PER_SCOPE} et
	 * {@link Fx#MAX_PER_SCOPE_BIG}. Le plafond du serveur ({@link Fx#MAX_TOTAL}) s'applique toujours.
	 */
	public FxScope allowUpTo(int max) {
		this.limit = Math.max(Fx.MAX_PER_SCOPE, Math.min(Fx.MAX_PER_SCOPE_BIG, max));
		return this;
	}

	int limit() {
		return limit;
	}

	public @Nullable UUID owner() {
		return owner;
	}

	/** Monde où vivent ces effets. */
	public ServerLevel level() {
		return level;
	}

	// ---------- Fabriques ----------

	/** Cercle à plat au sol (normale vers le haut). null si le plafond d'effets est atteint. */
	public MagicCircle groundCircle(Vec3 center, float radius, int color) {
		return circle(center, new Vec3(0, 1, 0), radius, color);
	}

	/** Cercle orienté (ex. devant le bâton, face au regard : normale = direction du regard). */
	public MagicCircle circle(Vec3 center, Vec3 normal, float radius, int color) {
		return circle(defaultStyle, center, normal, radius, color);
	}

	/**
	 * Cercle d'un style précis : textures {@code textures/item/fx/circle/<style>_ring|runes|core.png}
	 * (+ modèles et définitions d'objets, voir le style « arcane »).
	 */
	public MagicCircle circle(String style, Vec3 center, Vec3 normal, float radius, int color) {
		if (closed || !Fx.canSpawn(this, MagicCircle.LAYERS)) {
			return null;
		}
		return register(new MagicCircle(level, this, style, center, normal, radius, color));
	}

	/** Bloc visuel qui vole de {@code from} vers {@code to} en {@code ticks} (purement visuel). */
	public BlockDebris debrisTo(BlockState state, Vec3 from, Vec3 to, int ticks, float scale) {
		if (closed || !Fx.canSpawn(this, 1)) {
			return null;
		}
		return register(BlockDebris.flyTo(level, this, state, from, to, ticks, scale));
	}

	/** Bloc visuel projeté (balistique : vitesse initiale + gravité), disparaît en touchant le sol ou après maxTicks. */
	public BlockDebris debrisThrown(BlockState state, Vec3 from, Vec3 velocity, int maxTicks, float scale) {
		if (closed || !Fx.canSpawn(this, 1)) {
			return null;
		}
		return register(BlockDebris.thrown(level, this, state, from, velocity, maxTicks, scale));
	}

	/** Bloc visuel en orbite autour d'un centre (mobile : {@link BlockDebris#setCenter}). */
	public BlockDebris debrisOrbit(BlockState state, Vec3 center, double radius, double height, float degPerTick, float scale) {
		if (closed || !Fx.canSpawn(this, 1)) {
			return null;
		}
		return register(BlockDebris.orbit(level, this, state, center, radius, height, degPerTick, scale));
	}

	/**
	 * Épée lumineuse ({@link SpectralBlade}) : centre, direction de la pointe, échelle (≈ 1,2 bloc de long par unité).
	 * null si le plafond d'effets est atteint.
	 */
	public SpectralBlade blade(Vec3 center, Vec3 pointing, float scale, int color) {
		if (closed || !Fx.canSpawn(this, 1)) {
			return null;
		}
		return register(new SpectralBlade(level, this, center, pointing, scale, color));
	}

	/**
	 * Trou noir vu de face ({@link BlackHoleDisc}, vague 7) : disque noir de rayon {@code radius} et deux anneaux de lumière,
	 * toujours tournés vers chaque joueur. null si le plafond d'effets est atteint.
	 */
	public BlackHoleDisc blackHole(Vec3 center, float radius, int color) {
		if (closed || !Fx.canSpawn(this, BlackHoleDisc.LAYERS)) {
			return null;
		}
		return register(new BlackHoleDisc(level, this, center, radius, color));
	}

	/**
	 * Trait plein ({@link Beam}) : le bloc {@code state} étiré de {@code from} à {@code to}, section {@code thickness},
	 * pleine lumière ; {@code glowColor} ≥ 0 ajoute un contour lumineux de cette couleur (-1 : aucun).
	 * null si le plafond d'effets est atteint.
	 */
	public Beam beam(BlockState state, Vec3 from, Vec3 to, float thickness, int glowColor) {
		if (closed || !Fx.canSpawn(this, 1)) {
			return null;
		}
		return register(new Beam(level, this, state, from, to, thickness, glowColor));
	}

	/**
	 * Modèle 3D animé (vague 8) : {@code arcanum:fx/<model>}, origine {@code pos}, pose initiale {@code pose} (centre du
	 * modèle à l'origine, 1 bloc = 16 px à l'échelle 1), teinte {@code color} (blanc = couleurs de la texture).
	 * null si le plafond d'effets est atteint.
	 */
	public FxModel model(String model, Vec3 pos, org.joml.Matrix4fc pose, int color, float viewRange) {
		if (closed || !Fx.canSpawn(this, 1)) {
			return null;
		}
		return register(new FxModel(level, this, model, pos, pose, color, viewRange));
	}

	/** Bande de lumière pure, debout ({@link FxGlow}). null si le plafond d'effets est atteint. */
	public FxGlow glow(Vec3 foot, float width, float height, float ahead, int argb, float viewRange) {
		if (closed || !Fx.canSpawn(this, 1)) {
			return null;
		}
		return register(new FxGlow(level, this, foot, width, height, ahead, argb, viewRange));
	}

	// ---------- Cycle de vie ----------

	private <T extends FxObject> T register(T fx) {
		objects.add(fx);
		Fx.add(fx);
		return fx;
	}

	/** Entités d'effet encore vivantes de ce lancement (0 quelques ticks après la fin du sort). */
	public int entityCount() {
		int n = 0;
		for (FxObject fx : objects) {
			n += fx.entities.size();
		}
		return n;
	}

	void forget(FxObject fx) {
		objects.remove(fx);
	}

	/** Le groupe est-il fermé ? Il ne crée alors plus rien. */
	public boolean isClosed() {
		return closed;
	}

	/** Appelé par le moteur à la fin du sort. Les effets lancent leur fin, plus aucun ne peut être créé. */
	public void close() {
		if (closed) {
			return;
		}
		closed = true;
		for (FxObject fx : new ArrayList<>(objects)) {
			fx.onScopeClosed();
		}
	}
}
