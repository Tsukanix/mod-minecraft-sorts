package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.LibraryPlan;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Ephraïm Quill, l'Archiviste. Il note le dernier sort de chacun et le rend six secondes plus tard ; puis il emprunte un sort à chaque joueur,
 * qu'un livre rapporté libère ; enfin il relit les ultimes. Ses copies gardent la couleur, le nom et l'élément du sort, pas sa forme exacte.
 */
public final class ArchivistBrain extends RaidBrain {
	private static final int INK = 0x3A2E66;
	private static final int GOLD = 0xFFD98A;
	private static final float[] FLOORS = { 0.66F, 0.33F, 0 };
	private static final int NOTE = 20 * 6;
	private static final int LOAN = 20 * 20;
	/** Les ultimes relus, dans l'ordre ; un seul par parade à connaître. */
	private static final List<String> ULTIMATES = List.of("stolen_sun", "singularity", "tempest_organ", "spectral_colossus");

	private record Note(Identifier spell, int at) {
	}

	private record Puddle(Vec3 at, double radius, int until) {
	}

	private final Deque<Note> notes = new ArrayDeque<>();
	private final List<Puddle> puddles = new ArrayList<>();
	private final Set<Integer> given = new HashSet<>();
	private int phase;
	private int attacks;
	private int read;
	private int loans;
	private int loanAt;
	private int lane;
	private float yaw;
	private Vec3 spot = Vec3.ZERO;
	private @Nullable Spell copied;
	private boolean justCopied;

	ArchivistBrain(RaidCreature body, Raid raid) {
		super(body, raid);
		body.floor(FLOORS[0]);
		raid.listener = this::heard;
	}

	@Override
	public int phase() {
		return phase;
	}

	@Override
	protected void gone() {
		raid.listener = null;
		raid.giveBack(null);
	}

	/** Un joueur vient de lancer un sort. */
	private void heard(ServerPlayer p, Spell spell) {
		if (notes.size() < 6 && notes.stream().noneMatch(n -> n.spell().equals(spell.id()))) {
			notes.add(new Note(spell.id(), age + NOTE));
			ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.GLOW, SpellColors.of(spell.id().getPath()), 1.2F), p.getEyePosition(), body.getEyePosition(), 0.5);
		}
	}

	@Override
	protected void always() {
		if (body.atFloor() && phase < 2) {
			phase++;
			body.floor(FLOORS[phase]);
			body.form(phase);
			puddles.clear();
			raid.giveBack(null);
			loans = 0;
			attacks = 0; // la phase 3 commence par un ultime
			raid.tell(Component.translatable("raid.arcanum.archivist.phase." + phase).withStyle(ChatFormatting.LIGHT_PURPLE));
			sound(SoundEvents.ENCHANTMENT_TABLE_USE, 4, 0.5F);
			stun(50);
		}
		puddles.removeIf(q -> age > q.until());
		if (age % 10 == 0) {
			for (Puddle q : puddles) {
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, INK, 2.4F), q.at().add(0, 0.15, 0), new Vec3(0, 1, 0), q.radius() * 0.6, 16, age * 0.05);
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, INK, 2), q.at().add(0, 0.15, 0), new Vec3(0, 1, 0), q.radius(), 22, 0);
				for (ServerPlayer p : raid.standing()) {
					if (flat(p.position(), q.at()) < q.radius() && p.onGround()) {
						raid.hit(body, p, 3, Vec3.ZERO, 0);
					}
				}
			}
		}
		if (phase == 1) {
			books();
		}
	}

	/** Quatre livres rendus à leur pupitre : marcher dessus libère le sort de qui les touche. */
	private void books() {
		if (age % (LOAN + 100) == 60 || loans == 0) {
			loans++;
			loanAt = age;
			given.clear();
			for (ServerPlayer p : raid.standing()) {
				Identifier taken = raid.borrow(p, LOAN);
				if (taken != null) {
					p.sendSystemMessage(Component.translatable("raid.arcanum.archivist.borrowed", Component.translatable("spell.arcanum." + taken.getPath())).withStyle(ChatFormatting.RED));
				}
			}
			sound(SoundEvents.BOOK_PAGE_TURN.value(), 4, 0.6F);
		}
		for (int i = 0; i < LibraryPlan.BOOKS.size(); i++) {
			if (given.contains(i)) {
				continue;
			}
			Vec3 at = Vec3.atBottomCenterOf(LibraryPlan.BOOKS.get(i));
			if (age % 6 == 0) {
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, GOLD, 1.5F), at.add(0, 0.3, 0), new Vec3(0, 1, 0), 1.6, 14, age * 0.05);
			}
			for (ServerPlayer p : raid.standing()) {
				if (age - loanAt > 40 && raid.owes(p) && p.position().distanceTo(at) < 2) {
					given.add(i);
					raid.giveBack(p);
					p.sendSystemMessage(Component.translatable("raid.arcanum.archivist.returned").withStyle(ChatFormatting.GREEN));
					break;
				}
			}
		}
	}

	/** L'eau lave l'encre. */
	@Override
	protected void struck(Element element) {
		if (element == Element.WATER) {
			puddles.clear();
		}
	}

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null || age < 50) {
			return;
		}
		double d = flat(target.position(), body.position());
		if (d < 7) {
			Vec3 away = body.position().subtract(target.position()).normalize().scale(5);
			Vec3 to = body.position().add(away);
			walk(Math.hypot(to.x, to.z) > LibraryPlan.STAGE - 3 ? MagmaRaid.center(raid) : to, 0.8);
		} else {
			face(yawTo(target.position()));
		}
		if (rest < 22) {
			return;
		}
		Note note = notes.peek();
		if (note != null && age >= note.at() && !justCopied) { // jamais deux copies de suite : ses propres gestes et ses ultimes doivent venir
			notes.poll();
			copied = SpellRegistry.get(note.spell());
			if (copied != null) {
				justCopied = true;
				start(new Move("copy", 62, this::copy));
				return;
			}
		}
		justCopied = false;
		int n = attacks++;
		if (phase == 2 && n % 3 == 0) {
			copied = SpellRegistry.get(Arcanum.id(ULTIMATES.get(read++ % ULTIMATES.size())));
			start(new Move("ultimate_" + copied.id().getPath(), 110, this::ultimate));
			return;
		}
		start(switch (n % 4) {
			case 0 -> new Move("erase", 44, this::erase);
			case 1 -> new Move("shelves", 50, this::shelves);
			case 2 -> new Move("ink", 60, this::ink);
			default -> new Move("hush", 74, true, this::hush);
		});
	}

	// ------------------------------------------------------------------ attaques

	private int tint() {
		return copied == null ? GOLD : SpellColors.of(copied.id().getPath());
	}

	private void name(Spell s) {
		raid.tell(Component.translatable("raid.arcanum.archivist.copy", Component.translatable(s.translationKey())).withStyle(ChatFormatting.YELLOW));
	}

	/** Le sort d'un joueur, rendu à 60 % : la forme suit son élément. */
	private void copy(int t) {
		Element e = Element.of(copied);
		boolean line = e == Element.STEEL || e == Element.WATER || e == Element.WIND || e == Element.STORM;
		if (t == 0) {
			name(copied);
			body.gesture(line ? RaidPose.AIM : RaidPose.CALL, 40);
			ServerPlayer p = random();
			spot = p == null ? MagmaRaid.center(raid) : p.position();
			yaw = yawTo(spot);
			face(yaw);
			if (line) {
				dangerLane(yaw, 26, 3, 40);
			} else {
				dangerDisc(spot, 4.5, 40);
			}
		}
		if (t < 40 && t % 4 == 0) {
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, tint(), 1.6F), body.position().add(0, 3.4, 0), new Vec3(0, 1, 0), 1.4, 18, t * 0.05);
		} else if (t == 40) {
			body.gesture(line ? RaidPose.SHOOT : RaidPose.SLAM, 14);
			if (line) {
				Vec3 dir = Vec3.directionFromRotation(0, yaw);
				ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, tint(), 2.4F), body.position().add(0, 1.2, 0), body.position().add(dir.scale(26)).add(0, 1.2, 0), 0.25);
				hitLane(yaw, 26, 3, 9, e == Element.WIND ? 1.4 : 0.4);
			} else {
				ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.GLOW, tint(), 2.6F), spot.add(0, 1.5, 0), 3.6, 90);
				hitDisc(spot, 4.5, 9, 0.6, false);
			}
			sound(SoundEvents.ENCHANTMENT_TABLE_USE, 3, 1.3F);
		}
	}

	/** Une rature : une bande noire qui traverse toute la salle, à sauter ou à quitter. */
	private void erase(int t) {
		if (t == 0) {
			ServerPlayer p = random();
			yaw = p == null ? body.getYRot() : yawTo(p.position());
			face(yaw);
			body.gesture(RaidPose.SLASH_READY, 26);
			dangerLane(yaw, 34, 4, 26);
		} else if (t == 26) {
			body.gesture(RaidPose.SLASH, 12);
			sound(SoundEvents.BOOK_PAGE_TURN.value(), 4, 0.5F);
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			for (int k = -1; k <= 1; k++) {
				Vec3 a = body.position().add(-dir.z * k * 1.4, 0.2, dir.x * k * 1.4);
				ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.GLOW, INK, 3), a, a.add(dir.scale(34)), 0.5);
			}
			for (ServerPlayer p : raid.standing()) {
				Vec3 rel = p.position().subtract(body.position());
				double along = rel.x * dir.x + rel.z * dir.z;
				if (along > 0 && along < 34 && Math.abs(rel.x * dir.z - rel.z * dir.x) < 2.3 && p.getY() < body.getY() + 0.6) {
					raid.hit(body, p, 10, dir, 0.3);
				}
			}
		}
	}

	/** Les rayonnages glissent dans toutes les allées, sauf celle qui est éclairée. */
	private void shelves(int t) {
		int half = LibraryPlan.STAGE;
		if (t == 0) {
			lane = body.getRandom().nextInt(5) - 2;
			body.gesture(RaidPose.SHIFT, 30);
			raid.tell(Component.translatable("raid.arcanum.archivist.shelves").withStyle(ChatFormatting.YELLOW));
			sound(SoundEvents.CHISELED_BOOKSHELF_INSERT, 4, 0.5F);
			for (int k = -2; k <= 2; k++) {
				if (k != lane) {
					Danger.lane(level, new Vec3(k * 7 + 0.5, LibraryPlan.FLOOR, -half), half * 2, 6.6, 0, 30, body);
				}
			}
		}
		if (t < 30 && t % 5 == 0) {
			for (int z = -half; z <= half; z += 3) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, GOLD, 1.6F), true, true, lane * 7 + 0.5, LibraryPlan.FLOOR + 0.4, z, 2, 1.6, 0.2, 0.6, 0);
			}
		} else if (t >= 30 && t < 42) {
			double z = -half + (t - 30) * half * 2 / 11.0;
			for (int k = -2; k <= 2; k++) {
				if (k == lane) {
					continue;
				}
				double x = k * 7 + 0.5;
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BOOKSHELF.defaultBlockState()), true, true,
					x, LibraryPlan.FLOOR + 1.4, z, 24, 1.6, 0.9, 0.5, 0.05);
				for (ServerPlayer p : raid.standing()) {
					if (Math.abs(p.getX() - x) < 3.3 && Math.abs(p.getZ() - z) < 2.2 && p.getY() < LibraryPlan.FLOOR + 3) {
						raid.hit(body, p, 11, new Vec3(0, 0, 1), 0.9);
					}
				}
			}
		}
	}

	private void ink(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLAM_READY, 40);
			for (ServerPlayer p : raid.standing()) {
				Vec3 at = new Vec3(p.getX(), LibraryPlan.FLOOR, p.getZ());
				Danger.disc(level, at, 3.4, 40, body);
				later(40, () -> puddles.add(new Puddle(at, 3.4, age + 20 * 9)));
			}
		} else if (t == 40) {
			body.gesture(RaidPose.SLAM, 14);
			sound(SoundEvents.BOTTLE_EMPTY, 4, 0.6F);
		}
	}

	private void hush(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 62);
			raid.tell(Component.translatable("raid.arcanum.archivist.hush").withStyle(ChatFormatting.YELLOW));
			dangerDisc(body.position(), 10, 60);
		} else if (t == 60) {
			sound(SoundEvents.WARDEN_SONIC_CHARGE, 3, 1.6F);
			for (ServerPlayer p : raid.standing()) {
				if (flat(p.position(), body.position()) < 10 && raid.hit(body, p, 4, Vec3.ZERO, 0)) {
					Combat.stagger(p, 80);
				}
			}
		}
	}

	@Override
	protected void interrupted() {
		sound(SoundEvents.BOOK_PUT, 4, 0.5F);
	}

	/** Un ultime relu à voix haute : cinq secondes en tout, et une seule bonne réponse, écrite à l'écran. */
	private void ultimate(int t) {
		String id = copied.id().getPath();
		Vec3 c = MagmaRaid.center(raid);
		if (t == 0) {
			name(copied);
			raid.tell(Component.translatable("raid.arcanum.archivist.answer." + id).withStyle(ChatFormatting.AQUA));
			body.gesture(RaidPose.CALL, 80);
			sound(SoundEvents.BEACON_ACTIVATE, 4, 0.5F);
			switch (id) {
				case "stolen_sun" -> Danger.disc(level, c, 11, 80, body);
				case "singularity" -> Danger.disc(level, c, 5, 80, body);
				case "spectral_colossus" -> {
					for (int k = -2; k <= 2; k += 2) {
						Danger.lane(level, new Vec3(k * 7 + 0.5, LibraryPlan.FLOOR, -LibraryPlan.STAGE), LibraryPlan.STAGE * 2, 7, 0, 80, body);
					}
				}
				default -> { } // l'orgue : une onde, rien à fuir
			}
		}
		if (t < 80 && t % 3 == 0) {
			double r = id.equals("singularity") ? 5 - t * 0.04 : 1 + t * 0.05;
			ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.GLOW, tint(), 3), c.add(0, id.equals("singularity") ? 2 : 12 - t * 0.12, 0), r, 60);
		}
		if (id.equals("singularity") && t > 15 && t < 80) {
			for (ServerPlayer p : raid.standing()) {
				if (!p.isShiftKeyDown()) {
					Vec3 pull = c.subtract(p.position());
					double d = Math.max(1, Math.hypot(pull.x, pull.z));
					Vec3 v = p.getDeltaMovement();
					p.setDeltaMovement(Math.clamp(v.x + pull.x / d * 0.06, -0.4, 0.4), v.y, Math.clamp(v.z + pull.z / d * 0.06, -0.4, 0.4));
					p.connection.send(new ClientboundSetEntityMotionPacket(p));
				}
			}
		}
		if (t == 80) {
			body.gesture(RaidPose.SLAM, 14);
			sound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.5F);
			for (ServerPlayer p : raid.standing()) {
				double d = flat(p.position(), c);
				boolean caught = switch (id) {
					case "stolen_sun" -> d < 11;
					case "singularity" -> d < 5;
					case "spectral_colossus" -> Math.abs(p.getX() - 0.5) < 3.5 || Math.abs(Math.abs(p.getX() - 0.5) - 14) < 3.5;
					default -> p.getY() < LibraryPlan.FLOOR + 0.6; // sauter la vague
				};
				if (caught) {
					raid.hit(body, p, 15, p.position().subtract(c), 1);
				}
			}
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, tint(), 3), c.add(0, 0.6, 0), new Vec3(0, 1, 0), 10, 90, 0);
		}
	}
}
