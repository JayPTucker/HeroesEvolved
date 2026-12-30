package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Toolbox: whatever tool the job wants, made as it's swung and gone after. The hammer, short, from the elbow. The saw, across and back
 * the other way. The spanner, round an ankle, and a turn. Low, they're under the car: flat on their back on a board with wheels, and out
 * the other side. The dodge is Sliding Door, a plate that opens beside them and shoves them a step, and a blow it beats is
 * Jack-in-the-Box: there's a spring under whoever threw it, and the big hammer's up and waiting when they come down.
 *
 * <p>Each blow lands on the tick its tool's drawn to ({@link #HAMMERS}, {@link #SAWS_BACK}, {@link #TURNS}, {@link #COMES_DOWN}).</p>
 */
public final class ToolboxStyle extends ComboStyle {
    public static final ToolboxStyle STYLE = new ToolboxStyle();
    public static final double REACH = 3.5, WIDE = 2.6;
    /** The hammer's down; the saw's across, and it's back; the spanner's on, and it has turned; the big hammer comes down on them. */
    public static final int HAMMERS = 3, SAWS = 2, SAWS_BACK = 5, TURNS = 5, COMES_DOWN = 11;
    /** How far they go under the car, and how long it takes; a step, and a longer one. */
    public static final double UNDER = 6, STEP = 1.35, BACK = 1.9;
    public static final int UNDER_TICKS = 9, STEP_TICKS = 6;

    private ToolboxStyle() { super(ModAbilities.MATTER_ASSEMBLY_ID, "assembly.heroesevolved.too_tired"); }

    /** In the Big Machine there are fists already: one and then the other. */
    @Override public int strike(ServerPlayer p) {
        BigMachine.Suit suit = BigMachine.of(p);
        if (suit == null) return super.strike(p);
        if (!suit.up() || suit.busy > 0) return 0;
        if (!pay(p, strikeCost(Move.LEAD))) return -1;
        suit.right = !suit.right;
        return BigMachine.press(p, suit.right ? AssemblyMoves.Move.BLADE : AssemblyMoves.Move.PLATE) ? 1 : 0;
    }
    @Override protected boolean canFight(ServerPlayer p) { return BigMachine.of(p) == null && super.canFight(p); }

    @Override protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        switch (move) {
            case LEAD -> hammer(p, level);
            case REAR -> saw(p, level);
            case FINISHER -> spanner(p, level);
            case LOW -> under(p, level);
        }
    }
    /** Where the tool goes: to them, or to where they'd be. */
    private static Vec3 to(ServerPlayer p, LivingEntity t) { return t == null ? StyleHits.chest(p).add(p.getLookAngle().scale(1.6)) : Casts.centre(t); }
    private static boolean near(ServerPlayer p, LivingEntity t) { return t != null && t.isAlive() && t.level() == p.level() && t.distanceToSqr(p) < (REACH + 1.5) * (REACH + 1.5); }

    /** Short, and from the elbow. */
    private void hammer(ServerPlayer p, int level) {
        LivingEntity t = StyleHits.aimed(p, REACH, .6);
        pose(p, ArmPose.MATTER_HAMMER, 10);
        AssemblyMoves.show(p, Piece.MATTER_HAMMER, p.position(), to(p, t), 1, p);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .4F, 1.3F);
        AssemblyMoves.after(p, HAMMERS, () -> {
            if (!near(p, t)) return;
            StyleHits.hurt(p, t, .8F + .13F * level);
            StyleHits.shove(t, StyleHits.level(p).scale(.22).add(0, -.05, 0));
            StyleHits.sound(p, t.position(), SoundEvents.ANVIL_PLACE, .35F, 1.9F);
        });
    }
    /** Across, and back the other way. */
    private void saw(ServerPlayer p, int level) {
        pose(p, ArmPose.MATTER_SAW, 12);
        AssemblyMoves.show(p, Piece.MATTER_SAW, p.position(), p.position().add(StyleHits.level(p)), 1, p);
        StyleHits.sound(p, SoundEvents.UI_STONECUTTER_TAKE_RESULT, .7F, 1.5F);
        for (int at : new int[]{SAWS, SAWS_BACK}) AssemblyMoves.after(p, at, () -> {
            Vec3 way = StyleHits.level(p), from = p.position().add(way.scale(1.5)).add(0, 1, 0);
            int n = 0;
            for (LivingEntity t : StyleHits.foes(p, from, WIDE)) {
                if (t.position().subtract(p.position()).multiply(1, 0, 1).dot(way) < 0) continue;
                StyleHits.hurt(p, t, .4F + .065F * level);
                StyleHits.shove(t, StyleHits.right(way).scale(at == SAWS ? -.16 : .16));
                if (++n >= 3) break;
            }
            if (n > 0) StyleHits.sound(p, from, SoundEvents.AXE_STRIP, .8F, at == SAWS ? 1.5F : 1.3F);
        });
    }
    /** Round an ankle, and turn. */
    private void spanner(ServerPlayer p, int level) {
        LivingEntity t = StyleHits.aimed(p, REACH, .8);
        pose(p, ArmPose.MATTER_SPANNER, 15);
        AssemblyMoves.show(p, Piece.MATTER_SPANNER, p.position(), t == null ? p.position().add(StyleHits.level(p).scale(1.5)) : t.position(), 1, p);
        StyleHits.sound(p, SoundEvents.CHAIN_PLACE, .9F, 1.3F);
        if (t != null && !Casts.boss(t)) Captives.hold(p, t, Captives.How.ROOTED, TURNS + 1);
        AssemblyMoves.after(p, TURNS, () -> {
            if (!near(p, t)) return;
            StyleHits.hurt(p, t, 1.3F + .2F * level);
            if (t.isAlive()) {
                // Over it goes, and it's facing the other way when it gets up.
                Captives.hold(p, t, Captives.How.ROOTED, Casts.boss(t) ? 4 : 14);
                StyleHits.shove(t, StyleHits.right(StyleHits.level(p)).scale(.28).add(0, .3, 0));
                if (!(t instanceof ServerPlayer) && !Casts.boss(t)) { t.setYRot(t.getYRot() + 160); t.setYHeadRot(t.getYRot()); t.setYBodyRot(t.getYRot()); }
            }
            StyleHits.sound(p, t.position(), SoundEvents.CHAIN_BREAK, 1, 1.1F);
            StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, .9F, 1);
        });
    }
    /** Under the car, and out the other side. */
    private void under(ServerPlayer p, int level) {
        pose(p, ArmPose.MATTER_CREEPER, UNDER_TICKS + 5);
        AssemblyMoves.show(p, Piece.MATTER_CREEPER, p.position(), p.position().add(StyleHits.level(p)), 1, p);
        StyleMotion.skid(p, StyleHits.level(p).scale(UNDER / StyleMotion.skidReach(UNDER_TICKS)), UNDER_TICKS);
        StyleHits.sound(p, SoundEvents.COPPER_STEP, 1.1F, .8F);
        Set<UUID> had = new HashSet<>();
        for (int i = 0; i <= UNDER_TICKS; i++) AssemblyMoves.after(p, i, () -> {
            for (LivingEntity t : StyleHits.foes(p, p.position().add(StyleHits.level(p).scale(.6)).add(0, .3, 0), 1.35)) {
                if (had.size() >= 3 || !had.add(t.getUUID())) continue;
                StyleHits.hurt(p, t, .9F + .15F * level);
                if (t.isAlive()) StyleHits.shove(t, StyleHits.level(p).scale(-.2).add(0, .3, 0));
                StyleHits.sound(p, t.position(), SoundEvents.COPPER_HIT, 1, 1.2F);
            }
        });
    }

    /** Sliding Door: it opens beside them, and shoves them a step, and it's still there for a second. They usually hit it. */
    @Override protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        boolean back = dodge == Dodge.BACK;
        double far = back ? special ? BACK * 1.3 : BACK : STEP;
        AssemblyMoves.show(p, Piece.MATTER_SLIDING_DOOR, p.position().subtract(direction.scale(.45)), p.position().add(direction), 1, null);
        StyleMotion.skid(p, direction.scale(far / StyleMotion.skidReach(STEP_TICKS)), STEP_TICKS);
        pose(p, ArmPose.MATTER_SLIDING_DOOR, 13);
        StyleHits.sound(p, SoundEvents.IRON_TRAPDOOR_OPEN, .9F, 1.5F);
    }
    /** Jack-in-the-Box: up they go, and the big hammer's waiting. */
    @Override protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        f.loadedUntil = -1000; f.mark = null;
        if (!(source.getEntity() instanceof LivingEntity t) || t == p || t.distanceToSqr(p) > 5 * 5) return;
        f.readyAt = now(p) + COMES_DOWN + 4;
        pose(p, ArmPose.MATTER_JACK, 24);
        AssemblyMoves.show(p, Piece.MATTER_JACK, p.position(), t.position(), 1, p);
        StyleHits.sound(p, t.position(), SoundEvents.SLIME_BLOCK_PLACE, 1, 1.4F);
        StyleHits.sound(p, t.position(), SoundEvents.PISTON_EXTEND, .8F, 1.6F);
        if (Throws.may(p, t) && !Casts.boss(t)) StyleHits.shove(t, new Vec3(0, .62, 0));
        int level = Math.max(1, com.jayptucker.heroesevolved.progression.PlayerProgressionService.getLevel(p));
        AssemblyMoves.after(p, COMES_DOWN, () -> {
            if (!t.isAlive() || t.level() != p.level() || t.distanceToSqr(p) > 6 * 6) return;
            StyleHits.hurt(p, t, 1.6F + .26F * level);
            if (t.isAlive()) Casts.hurl(p, t, StyleHits.level(p).scale(.75).add(0, -.1, 0), 2);
            StyleHits.sound(p, t.position(), SoundEvents.ANVIL_LAND, .7F, 1.3F);
        });
    }
}
