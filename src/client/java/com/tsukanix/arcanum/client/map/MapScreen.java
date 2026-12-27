package com.tsukanix.arcanum.client.map;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.client.ClientSettings;
import com.tsukanix.arcanum.map.GoalsPayload;
import com.tsukanix.arcanum.map.MapActionPayload;
import com.tsukanix.arcanum.map.Marker;
import com.tsukanix.arcanum.map.Markers;
import com.tsukanix.arcanum.map.WorldPayload;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * La carte (touche M). Glisser pour se déplacer, molette pour s'approcher ; clic droit pose un point à rejoindre, clic gauche choisit un
 * repère. En bas : poser un repère qui reste, avec son nom, l'effacer ou le partager.
 */
public final class MapScreen extends Screen {
	private static final float MIN_ZOOM = 0.125F;
	private static final float MAX_ZOOM = 4;
	private static final int BAR = 26;
	private static final double CLICK = 7;
	private static final double DRAGGED = 3;

	private static KeyMapping key;
	private static KeyMapping journal;
	private static float zoom = 1;

	/** Le centre de l'écran, en blocs. */
	private double centerX;
	private double centerZ;
	private double moved;
	private int chosen = -1;
	/** Où se posera le prochain repère : le dernier clic, sinon le joueur. */
	private @Nullable BlockPos pin;
	private EditBox name;
	private Button remove;
	private Button share;
	private boolean dragging;

	private MapScreen() {
		super(Component.translatable("screen.arcanum.map"));
	}

	/** Déclare les touches M et J, et branche le dessin du terrain et la barre du haut. */
	public static void register(KeyMapping.Category category) {
		key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanum.map", InputConstants.Type.KEYBOARD, InputConstants.KEY_M, category));
		journal = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanum.journal", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, category));
		ClientPlayNetworking.registerGlobalReceiver(WorldPayload.TYPE, (payload, context) -> MapTiles.world(payload.id()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> MapTiles.world(null)));
		GoalBar.init();
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			MapTiles.tick(mc);
			while (key.consumeClick()) {
				if (mc.gui.screen() == null && mc.player != null && !ArenaMaps.is(mc.player.level())) {
					mc.gui.setScreen(new MapScreen());
				}
			}
			while (journal.consumeClick()) {
				if (mc.gui.screen() == null) {
					send(MapActionPayload.on(MapActionPayload.JOURNAL, 0));
				}
			}
		});
	}

	private static void send(MapActionPayload payload) {
		if (ClientPlayNetworking.canSend(MapActionPayload.TYPE)) {
			ClientPlayNetworking.send(payload);
		}
	}

	@Override
	protected void init() {
		if (moved == 0 && minecraft.player != null) {
			centre();
		}
		int y = height - BAR + 3;
		name = addRenderableWidget(new EditBox(font, 6, y, Math.min(110, width / 4), 20, Component.translatable("screen.arcanum.map.name")));
		name.setMaxLength(32);
		name.setHint(Component.translatable("screen.arcanum.map.name"));
		int x = 6 + name.getWidth() + 4;
		x = button(x, y, 62, "add", () -> {
			BlockPos at = pin != null ? pin : minecraft.player.blockPosition();
			send(new MapActionPayload(MapActionPayload.LASTING, 0, name.getValue(), at));
			name.setValue("");
			pin = null;
		});
		remove = Button.builder(Component.translatable("screen.arcanum.map.remove"), b -> {
			send(MapActionPayload.on(MapActionPayload.REMOVE, chosen));
			chosen = -1;
		}).pos(x, y).size(56, 20).build();
		addRenderableWidget(remove);
		share = Button.builder(Component.translatable("screen.arcanum.map.share"), b -> send(MapActionPayload.on(MapActionPayload.SHARE, chosen))).pos(x + 60, y).size(56, 20).build();
		addRenderableWidget(share);
		x = button(x + 120, y, 56, "centre", this::centre);
		addRenderableWidget(Button.builder(bar(), b -> {
			ClientSettings.set(GoalBar.SETTING, !ClientSettings.on(GoalBar.SETTING));
			b.setMessage(bar());
		}).pos(x, y).size(Math.max(50, Math.min(90, width - x - 6)), 20).build());
	}

	private static Component bar() {
		return Component.translatable(ClientSettings.on(GoalBar.SETTING) ? "screen.arcanum.map.bar.on" : "screen.arcanum.map.bar.off");
	}

	private int button(int x, int y, int w, String text, Runnable act) {
		addRenderableWidget(Button.builder(Component.translatable("screen.arcanum.map." + text), b -> act.run()).pos(x, y).size(w, 20).build());
		return x + w + 4;
	}

	private void centre() {
		centerX = minecraft.player.getX();
		centerZ = minecraft.player.getZ();
	}

	private double screenX(double x) {
		return width / 2.0 + (x - centerX) * zoom;
	}

	private double screenY(double z) {
		return (height - BAR) / 2.0 + (z - centerZ) * zoom;
	}

	private int blockX(double mx) {
		return (int) Math.floor(centerX + (mx - width / 2.0) / zoom);
	}

	private int blockZ(double my) {
		return (int) Math.floor(centerZ + (my - (height - BAR) / 2.0) / zoom);
	}

	private int mouseX() {
		return (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
	}

	private int mouseY() {
		return (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
	}

	private List<Marker> markers() {
		return minecraft.player == null ? List.of() : Markers.of(minecraft.player).stream().filter(m -> m.world().equals(minecraft.player.level().dimension().identifier())).toList();
	}

	private @Nullable Marker at(double mx, double my) {
		for (Marker m : markers()) {
			if (Math.hypot(screenX(m.pos().getX() + 0.5) - mx, screenY(m.pos().getZ() + 0.5) - my) < CLICK) {
				return m;
			}
		}
		return null;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		g.fill(0, 0, width, height, 0xFF16121F);
		terrain(g);
		if (minecraft.player == null) {
			return;
		}
		remove.active = share.active = chosen >= 0 && markers().stream().anyMatch(m -> m.id() == chosen);
		for (GoalsPayload.Goal goal : GoalBar.goals()) {
			goal.at().ifPresent(at -> {
				int x = (int) screenX(at.getX() + 0.5);
				int y = (int) screenY(at.getZ() + 0.5);
				int r = Math.round(goal.radius() * zoom);
				if (r > 5) {
					g.outline(x - r, y - r, 2 * r, 2 * r, 0xA0FFD27A);
				}
				GoalBar.icon(g, x, y, 0xFFFFD27A, goal.radius() > 0);
				label(g, goal.title(), x, y, 0xFFFFD27A);
			});
		}
		for (Marker m : markers()) {
			int x = (int) screenX(m.pos().getX() + 0.5);
			int y = (int) screenY(m.pos().getZ() + 0.5);
			GoalBar.icon(g, x, y, 0xFF000000 | m.type().color, false);
			if (m.id() == chosen) {
				g.outline(x - 6, y - 6, 13, 13, 0xFFFFFFFF);
			}
			label(g, m.name(), x, y, 0xFF000000 | m.type().color);
		}
		if (pin != null) {
			int x = (int) screenX(pin.getX() + 0.5);
			int y = (int) screenY(pin.getZ() + 0.5);
			g.fill(x - 4, y, x + 5, y + 1, 0xFFFFFFFF);
			g.fill(x, y - 4, x + 1, y + 5, 0xFFFFFFFF);
		}
		me(g);
		g.fill(0, height - BAR, width, height, 0xE0100C1C);
		g.fill(0, height - BAR, width, height - BAR + 1, 0xFF8A6A2A);
		super.extractRenderState(g);
		Component where = Component.translatable("screen.arcanum.map.where", blockX(mouseX()), blockZ(mouseY()));
		g.fill(2, 2, 10 + font.width(where), 14, 0xB0100C1C);
		g.text(font, where, 6, 4, 0xFFD8D8E0, false);
		Component help = Component.translatable("screen.arcanum.map.help");
		g.fill(width - font.width(help) - 10, 2, width - 2, 14, 0xB0100C1C);
		g.text(font, help, width - font.width(help) - 6, 4, 0xFF9A94B0, false);
	}

	private void terrain(GuiGraphicsExtractor g) {
		int s = MapTiles.SIZE;
		int x1 = Math.floorDiv(blockX(width), s);
		int z1 = Math.floorDiv(blockZ(height - BAR), s);
		for (int tx = Math.floorDiv(blockX(0), s); tx <= x1; tx++) {
			for (int tz = Math.floorDiv(blockZ(0), s); tz <= z1; tz++) {
				MapTiles.Tile tile = MapTiles.get(tx, tz);
				if (tile != null) {
					g.pose().pushMatrix();
					g.pose().translate((float) screenX(tx * (double) s), (float) screenY(tz * (double) s));
					g.pose().scale(zoom, zoom);
					g.blit(GuiPipeline.TEXTURED, tile.id, 0, 0, 0F, 0F, s, s, s, s);
					g.pose().popMatrix();
				}
			}
		}
	}

	private void label(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
		if (zoom < 0.4F && Math.hypot(mouseX() - x, mouseY() - y) > CLICK) {
			return; // de loin, un nom à la fois
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y + 6);
		g.pose().scale(0.75F, 0.75F);
		g.centeredText(font, text, 0, 0, color);
		g.pose().popMatrix();
	}

	/** Le joueur : une flèche dans le sens de son regard. */
	private void me(GuiGraphicsExtractor g) {
		double x = screenX(minecraft.player.getX());
		double y = screenY(minecraft.player.getZ());
		double yaw = Math.toRadians(minecraft.player.getYRot());
		double dx = -Math.sin(yaw);
		double dy = Math.cos(yaw);
		for (int i = -4; i <= 5; i++) {
			int size = i > 2 ? 0 : i > -1 ? 1 : 2;
			int px = (int) Math.round(x + dx * i);
			int py = (int) Math.round(y + dy * i);
			g.fill(px - size - 1, py - size - 1, px + size + 2, py + size + 2, 0xFF100C1C);
		}
		for (int i = -4; i <= 5; i++) {
			int size = i > 2 ? 0 : i > -1 ? 1 : 2;
			int px = (int) Math.round(x + dx * i);
			int py = (int) Math.round(y + dy * i);
			g.fill(px - size, py - size, px + size + 1, py + size + 1, 0xFFFFFFFF);
		}
	}

	private BlockPos block(double mx, double my) {
		int x = blockX(mx);
		int z = blockZ(my);
		var level = minecraft.player.level();
		int y = level.hasChunk(x >> 4, z >> 4) && !level.dimensionType().hasCeiling() ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : minecraft.player.getBlockY();
		return new BlockPos(x, y, z);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
		if (super.mouseClicked(event, twice)) {
			return true;
		}
		if (event.y() >= height - BAR || minecraft.player == null) {
			return false;
		}
		setFocused(null);
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			send(new MapActionPayload(MapActionPayload.POINT, 0, "", block(event.x(), event.y())));
			return true;
		}
		dragging = true;
		moved = 1;
		Marker m = at(event.x(), event.y());
		chosen = m == null ? -1 : m.id();
		pin = m == null ? block(event.x(), event.y()) : null;
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!dragging) {
			return super.mouseDragged(event, dx, dy);
		}
		centerX -= dx / zoom;
		centerZ -= dy / zoom;
		moved += Math.abs(dx) + Math.abs(dy);
		if (moved > DRAGGED) {
			pin = null; // il déplace la carte, il ne vise pas un endroit
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		int bx = blockX(x);
		int bz = blockZ(y);
		zoom = Math.clamp(zoom * (dy > 0 ? 2 : 0.5F), MIN_ZOOM, MAX_ZOOM);
		centerX = bx - (x - width / 2.0) / zoom; // ce qui est sous la souris y reste
		centerZ = bz - (y - (height - BAR) / 2.0) / zoom;
		moved = 1;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (key.matches(event) && !name.isFocused()) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
