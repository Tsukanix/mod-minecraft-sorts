package com.tsukanix.arcanum.client.pvp;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.arena.ArenaRules;
import com.tsukanix.arcanum.arena.ArenaSpells;
import com.tsukanix.arcanum.arena.ChooseSpellsPayload;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

/**
 * Choix des sorts de la partie : une ligne par tier, un clic coche ou décoche. Chaque changement part au serveur tout de
 * suite ; ce qui manque à la fin du compte à rebours est tiré au sort. Se ferme tout seul quand le combat commence.
 */
public final class SpellChoiceScreen extends Screen {
	private static final int HEADER = 11;

	private record Cell(Button button, Spell spell) {
	}

	private final Set<Identifier> chosen;
	private final List<Cell> cells = new ArrayList<>();
	private Button ready;
	private int rowH;
	private int top;

	public SpellChoiceScreen(List<Identifier> chosen) {
		super(Component.translatable("screen.arcanum.pvp.choice"));
		this.chosen = new LinkedHashSet<>(chosen);
	}

	@Override
	protected void init() {
		cells.clear();
		int widest = 1;
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			widest = Math.max(widest, SpellTiers.spells(tier).size());
		}
		top = 20;
		rowH = Math.min(64, (height - top - 28) / SpellTiers.MAX);
		int cellW = Math.min(70, (width - 12) / widest);
		int cellH = rowH - HEADER - 2;
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			List<Spell> spells = SpellTiers.spells(tier);
			int left = (width - spells.size() * cellW) / 2;
			for (int k = 0; k < spells.size(); k++) {
				Spell spell = spells.get(k);
				Button button = Button.builder(Component.empty(), b -> toggle(spell))
					.pos(left + k * cellW + 1, top + (tier - 1) * rowH + HEADER)
					.size(cellW - 2, cellH)
					.tooltip(Tooltip.create(Component.translatable(spell.translationKey()).append("\n")
						.append(Component.translatable(spell.translationKey() + ".desc")).append("\n")
						.append(Component.translatable("item.arcanum.staff.recharge", ArenaRules.cooldown(spell) / 20))))
					.build();
				cells.add(new Cell(addRenderableWidget(button), spell));
			}
		}
		addRenderableWidget(Button.builder(Component.translatable("screen.arcanum.pvp.random"), b -> {
			chosen.clear();
			chosen.addAll(ArenaSpells.fill(List.of(), RandomSource.create()));
			send(false);
		}).pos(width / 2 - 104, height - 24).size(100, 20).build());
		ready = addRenderableWidget(Button.builder(Component.empty(), b -> {
			send(true);
			onClose();
		}).pos(width / 2 + 4, height - 24).size(100, 20).build());
		label();
	}

	private long count(int tier) {
		return SpellTiers.spells(tier).stream().filter(s -> chosen.contains(s.id())).count();
	}

	private void toggle(Spell spell) {
		int tier = SpellTiers.of(spell);
		if (!chosen.remove(spell.id())) {
			if (count(tier) >= ArenaRules.STAFFS[tier]) {
				// Tier plein : le nouveau remplace le plus ancien.
				Set<Identifier> same = new LinkedHashSet<>(chosen);
				same.removeIf(id -> SpellTiers.spells(tier).stream().noneMatch(s -> s.id().equals(id)));
				chosen.remove(same.iterator().next());
			}
			chosen.add(spell.id());
		}
		send(false);
	}

	private void send(boolean done) {
		label();
		if (ClientPlayNetworking.canSend(ChooseSpellsPayload.TYPE)) {
			ClientPlayNetworking.send(new ChooseSpellsPayload(List.copyOf(chosen), done));
		}
	}

	private void label() {
		boolean full = chosen.size() == ArenaRules.staffs();
		ready.active = full;
		ready.setMessage(full ? Component.translatable("screen.arcanum.pvp.ready")
			: Component.literal(chosen.size() + " / " + ArenaRules.staffs()));
	}

	@Override
	public void tick() {
		super.tick();
		if (!PvpClient.choosing()) {
			onClose();
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		g.centeredText(font, title.copy().append("   " + PvpClient.clock(PvpClient.state().ticksLeft())), width / 2, 6, 0xFFFFD27A);
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			long n = count(tier);
			int need = ArenaRules.STAFFS[tier];
			g.centeredText(font, Component.translatable("item.arcanum.tier." + tier).append("   " + n + " / " + need), width / 2,
				top + (tier - 1) * rowH + 1, n == need ? 0xFF9CF09C : 0xFFE8E8F0);
		}
		for (Cell cell : cells) {
			Button b = cell.button();
			Identifier id = cell.spell().id();
			int color = 0xFF000000 | SpellColors.of(id.getPath());
			boolean on = chosen.contains(id);
			int icon = Math.min(28, b.getHeight() - 14);
			PvpClient.icon(g, id, b.getX() + (b.getWidth() - icon) / 2, b.getY() + 3, icon);
			Component name = Component.translatable(cell.spell().translationKey());
			float scale = Math.min(0.75F, (b.getWidth() - 4F) / font.width(name));
			g.pose().pushMatrix();
			g.pose().translate(b.getX() + b.getWidth() / 2F, b.getY() + b.getHeight() - 9);
			g.pose().scale(scale, scale);
			g.centeredText(font, name, 0, 0, on || b.isHovered() ? 0xFFFFFFFF : color);
			g.pose().popMatrix();
			if (on) {
				g.outline(b.getX() - 1, b.getY() - 1, b.getWidth() + 2, b.getHeight() + 2, color);
				g.outline(b.getX(), b.getY(), b.getWidth(), b.getHeight(), 0xFFFFFFFF);
			} else {
				g.fill(b.getX(), b.getY(), b.getX() + b.getWidth(), b.getY() + b.getHeight(), 0x60000000);
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
