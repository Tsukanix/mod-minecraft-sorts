package com.tsukanix.arcanum.summon;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.SpellContext;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * Double d'encre : la copie d'un joueur (même apparence, même tenue, même nom), que son sort fait courir. Pour les clients, c'est
 * un mannequin du jeu : rien à dessiner de plus. Elle ne lâche rien, n'est jamais sauvegardée et disparaît avec son sort.
 */
public class InkDouble extends Mannequin {
	private final SpellContext spell;
	private Runnable broken = () -> { };
	private boolean over;
	private int tended;
	private double rise;
	private boolean leap;

	public InkDouble(SpellContext spell, float health) {
		super(EntityTypes.MANNEQUIN, spell.level());
		this.spell = spell;
		ServerPlayer p = spell.caster();
		CompoundTag tag = new CompoundTag();
		tag.putBoolean("hide_description", true);
		try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(problemPath(), Arcanum.LOGGER)) {
			load(TagValueInput.create(problems, spell.level().registryAccess(), tag));
		}
		applyImplicitComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(p.getGameProfile()));
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || slot.getType() == EquipmentSlot.Type.HAND) {
				setItemSlot(slot, p.getItemBySlot(slot).copy());
			}
		}
		setCustomName(p.getDisplayName());
		setCustomNameVisible(true);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
		getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.1);
		setHealth(health);
		setSilent(true);
		setNoGravity(true); // step() s'en charge
	}

	/** Appelé quand un adversaire le détruit. */
	public InkDouble onBroken(Runnable broken) {
		this.broken = broken;
		return this;
	}

	/** Ce joueur est-il un ennemi du lanceur de ce double ? */
	public boolean hostileTo(Player p) {
		return p != spell.caster() && p.canHarmPlayer(spell.caster());
	}

	/** Un saut au prochain pas, comme celui d'un joueur. */
	public void jump() {
		leap = true;
	}

	/** Un pas de {@code way} (horizontal) : il monte les marches, saute par-dessus un mur bas et retombe. Le sort s'occupe de lui. */
	public void step(Vec3 way) {
		tended = tickCount;
		rise = onGround() ? leap || horizontalCollision && way.lengthSqr() > 0.01 ? 0.42 : -0.08 : Math.max(-1.5, rise - 0.08);
		leap = false;
		move(MoverType.SELF, new Vec3(way.x, rise, way.z));
	}

	/** Retire le double sans mort ni butin. */
	public void vanish() {
		over = true;
		discard();
	}

	@Override
	public void tick() {
		if (!spell.caster().isAlive() || spell.caster().level() != level() || tickCount - tended > 5) {
			vanish();
			return;
		}
		super.tick();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, damage);
		}
		Entity by = source.getEntity();
		return !over && by != null && by != this && !(by instanceof InkDouble) && !(by instanceof Player p && !hostileTo(p)) && super.hurtServer(level, source, damage);
	}

	@Override
	public void die(DamageSource source) {
		if (!over) {
			vanish();
			broken.run();
		}
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
