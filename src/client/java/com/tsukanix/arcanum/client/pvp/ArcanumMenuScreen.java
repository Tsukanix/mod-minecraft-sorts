package com.tsukanix.arcanum.client.pvp;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsukanix.arcanum.arena.MenuActionPayload;
import com.tsukanix.arcanum.arena.MenuPayload;
import com.tsukanix.arcanum.arena.PvpMode;
import com.tsukanix.arcanum.client.fx.MusicSwitch;
import com.tsukanix.arcanum.raid.RaidOptions;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Le menu d'Arcanum : PVP ou Raid d'abord, puis les réglages de chaque mode. Les choix restent pour la prochaine ouverture. */
public final class ArcanumMenuScreen extends Screen {
	private enum Page {
		HOME, PVP, RAID
	}

	private static final int W = 220;
	private static final int[] GOALS = {1, 2, 3, 5, 10, 15, 20, 30, 50, 100, 200};
	private static final int[] LIVES = {0, 1, 2, 3, 5, 10};

	private static PvpMode mode = PvpMode.SOLO;
	private static String map = "colosseum";
	private static int goal = PvpMode.SOLO.goal;
	private static int lives = PvpMode.SOLO.lives;
	private static boolean friendlyFire;
	private static String raid = "colosseum";
	private static RaidOptions.Variant variant = RaidOptions.Variant.FULL;
	private static RaidOptions.Difficulty difficulty = RaidOptions.Difficulty.NORMAL;

	private final MenuPayload state;
	private Page page = Page.HOME;
	private int top;

	public ArcanumMenuScreen(MenuPayload state) {
		super(Component.translatable("screen.arcanum.menu"));
		this.state = state;
		if (!state.maps().contains(map) && !state.maps().isEmpty()) {
			map = state.maps().getFirst();
		}
	}

	/** Déclare la touche N et la réception du menu. */
	public static void register(KeyMapping.Category category) {
		KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanum.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_N, category));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (key.consumeClick()) {
				if (mc.gui.screen() == null && ClientPlayNetworking.canSend(MenuActionPayload.TYPE)) {
					ClientPlayNetworking.send(MenuActionPayload.of(MenuActionPayload.OPEN));
				}
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(MenuPayload.TYPE, (payload, context) -> context.client().gui.setScreen(new ArcanumMenuScreen(payload)));
	}

	@Override
	protected void init() {
		top = Math.max(34, height / 2 - 84);
		switch (page) {
			case HOME -> home();
			case PVP -> pvp();
			case RAID -> raid();
		}
	}

	/** Pour le laboratoire : va droit à une page (0 accueil, 1 PVP, 2 Raid). */
	public void show(int n) {
		go(Page.values()[n]);
	}

	private void go(Page to) {
		page = to;
		rebuildWidgets();
	}

	private void home() {
		int half = W / 2 - 3;
		int x = (width - W) / 2;
		addRenderableWidget(Button.builder(Component.translatable("screen.arcanum.menu.pvp"), b -> go(Page.PVP)).pos(x, top + 30).size(half, 50).build());
		addRenderableWidget(Button.builder(Component.translatable("screen.arcanum.menu.raid"), b -> go(Page.RAID)).pos(x + half + 6, top + 30).size(half, 50).build());
		Button training = row(3, Component.translatable("screen.arcanum.menu.training"), () -> send(MenuActionPayload.of(MenuActionPayload.TRAINING)));
		training.active = state.host() && !state.inside();
		addRenderableWidget(CycleButton.onOffBuilder(MusicSwitch.on()).create(x, top + 114, W, 20,
			Component.translatable("screen.arcanum.menu.music"), (self, value) -> MusicSwitch.set(value)));
		row(5, Component.translatable("gui.done"), this::onClose);
	}

	private void pvp() {
		if (state.running()) {
			if (state.inside()) {
				row(1, Component.translatable("screen.arcanum.menu.leave"), () -> send(MenuActionPayload.of(MenuActionPayload.PVP_LEAVE)));
			} else {
				row(1, Component.translatable("screen.arcanum.menu.join"), () -> send(MenuActionPayload.of(MenuActionPayload.PVP_JOIN)));
			}
			row(2, Component.translatable("screen.arcanum.menu.stop"), () -> send(MenuActionPayload.of(MenuActionPayload.PVP_STOP))).active = state.host();
			row(4, Component.translatable("gui.back"), () -> go(Page.HOME));
			return;
		}
		cycle(0, "variant", CycleButton.<PvpMode>builder(m -> Component.translatable("pvp.arcanum.mode." + m.id()), mode).withValues(PvpMode.values()), m -> {
			mode = m;
			goal = m.goal; // chaque variante a ses propres nombres
			lives = m.lives;
			rebuildWidgets();
		});
		cycle(1, "map", CycleButton.<String>builder(m -> Component.translatable("map.arcanum." + m), map).withValues(state.maps()), m -> map = m);
		if (mode != PvpMode.LAST) {
			cycle(2, "goal." + mode.id(), CycleButton.<Integer>builder(n -> Component.literal(String.valueOf(n)), goal).withValues(numbers(GOALS)), n -> goal = n);
		}
		List<Integer> hearts = numbers(LIVES);
		cycle(3, "lives", CycleButton.<Integer>builder(n -> n == 0 ? Component.translatable("screen.arcanum.menu.endless") : Component.literal(String.valueOf(n)), lives)
			.withValues(mode == PvpMode.LAST ? hearts.subList(1, hearts.size()) : hearts), n -> lives = n);
		if (mode.teams) {
			cycle(4, "friendly_fire", CycleButton.onOffBuilder(friendlyFire), on -> friendlyFire = on);
		}
		startRow(() -> send(new MenuActionPayload(MenuActionPayload.PVP_START, mode.id(), map, mode == PvpMode.LAST ? 0 : goal, lives, friendlyFire))).active
			= state.host() && !state.maps().isEmpty();
	}

	private void raid() {
		if (state.raidRunning()) {
			row(1, Component.translatable(state.raidInside() ? "screen.arcanum.menu.raid_leave" : "screen.arcanum.menu.raid_join"),
				() -> send(MenuActionPayload.of(state.raidInside() ? MenuActionPayload.RAID_LEAVE : MenuActionPayload.RAID_JOIN)));
			row(2, Component.translatable("screen.arcanum.menu.raid_stop"), () -> send(MenuActionPayload.of(MenuActionPayload.RAID_STOP))).active = state.host();
			row(4, Component.translatable("gui.back"), () -> go(Page.HOME));
			return;
		}
		if (state.raids().isEmpty()) {
			row(4, Component.translatable("gui.back"), () -> go(Page.HOME));
			return;
		}
		if (!state.raids().contains(raid)) {
			raid = state.raids().getFirst();
		}
		cycle(0, "raid_name", CycleButton.<String>builder(this::raidName, raid).withValues(state.raids()), r -> {
			raid = r;
			rebuildWidgets(); // le bouton « Lancer » suit le raid montré
		});
		cycle(1, "variant", CycleButton.<RaidOptions.Variant>builder(v -> Component.translatable("raid.arcanum.variant." + v.id()), variant)
			.withValues(RaidOptions.Variant.values()), v -> variant = v);
		cycle(2, "difficulty", CycleButton.<RaidOptions.Difficulty>builder(d -> Component.translatable("raid.arcanum.difficulty." + d.id()), difficulty)
			.withValues(RaidOptions.Difficulty.values()), d -> difficulty = d);
		startRow(() -> send(new MenuActionPayload(MenuActionPayload.RAID_START, variant.id(), raid, difficulty.ordinal(), 0, false))).active = state.host() && state.won().contains(raid);
	}

	/** Un raid jamais gagné se lit en gris. */
	private Component raidName(String id) {
		Component name = Component.translatable("raid.arcanum.name." + id);
		return state.won().contains(id) ? name : name.copy().withStyle(ChatFormatting.DARK_GRAY);
	}

	/** Dernière ligne d'une page de réglages : retour, et lancer. */
	private Button startRow(Runnable run) {
		int x = (width - W) / 2;
		int y = top + 20 + 5 * 22 + 6;
		addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> go(Page.HOME)).pos(x, y).size(W / 2 - 3, 20).build());
		return addRenderableWidget(Button.builder(Component.translatable("screen.arcanum.menu.start"), b -> {
			run.run();
			onClose();
		}).pos(x + W / 2 + 3, y).size(W / 2 - 3, 20).build());
	}

	private static List<Integer> numbers(int[] values) {
		return Arrays.stream(values).boxed().toList();
	}

	private <T> void cycle(int row, String name, CycleButton.Builder<T> button, Consumer<T> changed) {
		CycleButton<T> b = button.create((width - W) / 2, top + 20 + row * 22, W, 20, Component.translatable("screen.arcanum.menu." + name), (self, value) -> changed.accept(value));
		b.active = state.host();
		addRenderableWidget(b);
	}

	private Button row(int row, Component text, Runnable run) {
		return addRenderableWidget(Button.builder(text, b -> {
			run.run();
			if (page != Page.HOME || row == 3) {
				if (row != 4) {
					onClose();
				}
			}
		}).pos((width - W) / 2, top + 20 + row * 22 + (page == Page.HOME ? 6 : 0)).size(W, 20).build());
	}

	private static void send(MenuActionPayload payload) {
		if (ClientPlayNetworking.canSend(MenuActionPayload.TYPE)) {
			ClientPlayNetworking.send(payload);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int x = (width - W) / 2 - 10;
		g.fill(x, top - 18, x + W + 20, top + 164, 0xB0100C1C);
		g.outline(x, top - 18, W + 20, 182, 0xFF8A6A2A);
		super.extractRenderState(g);
		Component head = page == Page.HOME ? title : Component.translatable(page == Page.PVP ? "screen.arcanum.menu.pvp" : "screen.arcanum.menu.raid");
		g.centeredText(font, head, width / 2, top - 10, 0xFFFFD27A);
		String note = page == Page.HOME ? "screen.arcanum.menu.choose" : page == Page.RAID ? raidNote()
			: state.running() ? "screen.arcanum.menu.running" : state.host() ? null : "screen.arcanum.menu.host_only";
		if (note != null) {
			g.centeredText(font, Component.translatable(note), width / 2, top + 6, 0xFFD8D8E0);
		}
	}

	private String raidNote() {
		return state.raids().isEmpty() ? "screen.arcanum.menu.no_raid" : state.raidRunning() ? "screen.arcanum.menu.raid_running" : !state.host() ? "screen.arcanum.menu.host_only" : state.won().contains(raid) ? null : "screen.arcanum.menu.raid_locked";
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
