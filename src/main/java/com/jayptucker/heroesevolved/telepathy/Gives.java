package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.telepathy.TelepathyMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Give: the hand opens, palm up, and the wrist flicks. Whoever it goes into thinks it for ten seconds as if they'd thought of it
 * themselves, and it's still about whoever had it before.
 */
public final class Gives {
    public static final double REACH = 20, SPRINKLES = 6, THROWN = 9, STEPS = 1.5, SWUNG = 12, HEARD = 8;
    /** In, and in with both hands; how long one lies about. */
    public static final int THINKS = Minds.THINKS, PRESSED = 400, LIES = 600, CROWD = 4;
    private Gives() {}

    static boolean can(ServerPlayer p, Press how) {
        if (how == Press.SNEAK) return TelepathyMoves.aimed(p, 24) instanceof net.minecraft.world.entity.Mob || TelepathyMoves.refuse(p, "telepathy.heroesevolved.no_mind");
        if (Thoughts.count(p) == 0) return TelepathyMoves.refuse(p, "telepathy.heroesevolved.nothing_to_give");
        return switch (how) {
            case TAP -> p.getXRot() > TelepathyHidden.FEET || TelepathyMoves.aimed(p, REACH) != null || TelepathyPartners.runner(p) || TelepathyMoves.refuse(p, "telepathy.heroesevolved.no_mind");
            case AIR -> !below(p).isEmpty() || TelepathyMoves.refuse(p, "telepathy.heroesevolved.nobody_below");
            case DODGE -> TelepathyMoves.attacker(p, SWUNG) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.nobody_swung");
            default -> true;
        };
    }
    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> into(p);
            case AIR -> sprinkle(p);
            case SPRINT -> toss(p);
            // One of your own, not one you took: the menu asks which.
            case SNEAK -> { TelepathyMoves.pose(p, ArmPose.MIND_BECKON, 20); yield SuggestionService.open(p); }
            case DODGE -> passOn(p);
        };
    }
    /** How long it lasts in {@code t}: twice as long in one they've read, for whoever has learned to whisper. */
    static int lasts(ServerPlayer p, LivingEntity t, int ticks) {
        if (TelepathySkills.has(p, TelepathySkills.FIXED_IDEA)) ticks = Math.max(ticks, 400);
        return TelepathySkills.has(p, TelepathySkills.WHISPERED_ORDERS) && Reads.has(p, t) ? ticks * 2 : ticks;
    }
    /** Into one of them, and into everybody else if everybody is listening. False (and why) if it won't go. */
    static boolean put(ServerPlayer p, LivingEntity t, Thought th, int ticks, boolean fixed, Vec3 from) {
        String no = Minds.refusal(p, t, th);
        if (no != null && th.about() == t && TelepathyHidden.yourIdea(p, t)) no = null;
        if (no != null) return TelepathyMoves.refuse(p, "telepathy.heroesevolved." + no);
        if (!Minds.give(p, t, th, lasts(p, t, ticks), fixed, null)) return false;
        TelepathyMoves.show(p, Piece.MIND_GIVE, from, Minds.head(t), 1 + th.kind().ordinal(), t);
        TelepathyMoves.sound(p, t.getEyePosition(), SoundEvents.AMETHYST_BLOCK_PLACE, 1, 1.3F);
        Thoughts.THOUGHTS.did(p, .1);
        if (Thoughts.THOUGHTS.surging(p)) { for (LivingEntity o : Thoughts.crowd(p)) if (o != t && o != th.about() && Minds.give(p, o, th, lasts(p, o, ticks), fixed, null)) TelepathyMoves.passes(p, o, th.kind()); }
        else if (TelepathySkills.has(p, TelepathySkills.EDENS_VOICE)) {
            int heard = 0;
            for (LivingEntity o : TelepathyMoves.foes(p, TelepathyMoves.middle(t), HEARD)) if (heard < CROWD && o != t && o != th.about() && Minds.give(p, o, th, lasts(p, o, ticks), fixed, null)) { heard++; TelepathyMoves.passes(t, o, th.kind()); }
        }
        return true;
    }
    private static Vec3 palm(ServerPlayer p) { return TelepathyGeometry.hand(p, 1, .55); }

    private static boolean into(ServerPlayer p) {
        if (p.getXRot() > TelepathyHidden.FEET) return TelepathyHidden.toYourself(p, Thoughts.spend(p));
        LivingEntity t = TelepathyMoves.aimed(p, REACH);
        if (t == null) return TelepathyPartners.offer(p);
        Thought th = Thoughts.spend(p);
        if (th == null) return false;
        if (t instanceof ServerPlayer friend && Allies.allied(p, friend)) {
            if (NewPowers.wields(friend, ModAbilities.SONIC_RESONANCE_ID)) return TelepathyPartners.catchy(p, friend, th);
            // To a friend's hands, when there's a chain of them.
            if (TelepathySkills.lends(p, friend)) { TelepathyMoves.show(p, Piece.MIND_GIVE, palm(p), Minds.head(friend), 1 + th.kind().ordinal(), friend); TelepathySkills.lend(p, friend, th); return true; }
        }
        if (!put(p, t, th, THINKS, false, palm(p))) { Thoughts.back(p, th); return false; }
        TelepathyMoves.pose(p, ArmPose.MIND_GIVE, 13);
        if (!(t instanceof Player)) TelepathyMoves.go(new Pressing(p, t));
        return true;
    }
    /** Still holding: in with both hands, and nobody's getting it out again. */
    private static final class Pressing extends TelepathyMoves.Out {
        final LivingEntity t;
        Pressing(ServerPlayer p, LivingEntity t) { super(p); this.t = t; }
        @Override protected boolean tick() {
            if (!held(Move.GIVE) || !t.isAlive() || Minds.by(t) != p) return false;
            if (age < Press.HOLD) return true;
            press(p, t);
            TelepathyMoves.pose(p, ArmPose.MIND_PRESS_IN, 18);
            return false;
        }
    }
    private static void press(ServerPlayer p, LivingEntity t) {
        Minds.press(t, lasts(p, t, PRESSED));
        TelepathyMoves.sound(p, t.getEyePosition(), SoundEvents.AMETHYST_BLOCK_PLACE, 1.2F, .7F);
        TelepathyMoves.show(p, Piece.MIND_WATCH, Minds.head(t), t.position(), .7, t);
    }

    private static List<LivingEntity> below(ServerPlayer p) { return TelepathyMoves.foes(p, Takes.under(p).add(0, 1, 0), SPRINKLES); }
    /** Let go of over their heads: the nearest three all catch it. */
    private static boolean sprinkle(ServerPlayer p) {
        Thought th = Thoughts.spend(p);
        if (th == null) return false;
        int n = 0;
        for (LivingEntity t : below(p)) if (n < 3 && t != th.about() && Minds.refusal(p, t, th) == null && put(p, t, th, THINKS, false, p.position())) n++;
        if (n == 0) { Thoughts.back(p, th); return TelepathyMoves.refuse(p, "telepathy.heroesevolved.its_own"); }
        TelepathyMoves.pose(p, ArmPose.MIND_SPRINKLE, 15);
        return true;
    }
    /** On ahead of them: it lies there, lit, and whoever steps on it has thought of something. */
    private static boolean toss(ServerPlayer p) {
        Thought th = Thoughts.spend(p);
        if (th == null) return false;
        Vec3 from = p.position().add(0, 1, 0), way = TelepathyMoves.forward(p);
        Vec3 to = p.serverLevel().clip(new net.minecraft.world.level.ClipContext(from, from.add(way.scale(THROWN)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getLocation().subtract(way.scale(.4));
        Vec3 down = p.serverLevel().clip(new net.minecraft.world.level.ClipContext(to, to.add(0, -12, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getLocation();
        TelepathyMoves.pose(p, ArmPose.MIND_TOSS, 13);
        TelepathyMoves.show(p, Piece.MIND_GIVE, palm(p), down.add(0, .4, 0), 1 + th.kind().ordinal(), null);
        TelepathyMoves.go(new Lying(p, th, down));
        return true;
    }
    /** One, on the ground. */
    static final class Lying extends TelepathyMoves.Out {
        final Thought th; final Vec3 at;
        Lying(ServerPlayer p, Thought th, Vec3 at) { super(p); this.th = th; this.at = at; }
        @Override protected boolean tick() {
            if (age < 8) return true;
            if (age % 20 == 8) TelepathyMoves.show(level, Piece.MIND_LYING, at, at.add(0, 1, 0), 1 + th.kind().ordinal(), null);
            for (LivingEntity t : TelepathyMoves.foes(p, at.add(0, .8, 0), STEPS)) {
                if (Minds.refusal(p, t, th) != null || t instanceof Player && !t.onGround()) continue;
                put(p, t, th, THINKS, false, at.add(0, .3, 0));
                TelepathyMoves.show(level, Piece.MIND_STEPPED, at, at.add(0, 1, 0), 1 + th.kind().ordinal(), null);
                return false;
            }
            return age < LIES;
        }
        @Override protected void end() { TelepathyMoves.show(level, Piece.MIND_STEPPED, at, at.add(0, 1, 0), 1 + th.kind().ordinal(), null); }
    }
    static int lying() { return Casts.all(Lying.class).size(); }

    /** Into the one who swung; and it's about whoever is standing next to them. */
    private static boolean passOn(ServerPlayer p) {
        LivingEntity t = TelepathyMoves.attacker(p, SWUNG);
        Thought th = Thoughts.spend(p);
        if (t == null || th == null) { if (th != null) Thoughts.back(p, th); return false; }
        LivingEntity beside = TelepathyMoves.foes(p, TelepathyMoves.middle(t), 8).stream().filter(o -> o != t).findFirst().orElse(null);
        Thought now = beside == null ? th : th.about(beside);
        if (!put(p, t, now, THINKS, false, palm(p))) { Thoughts.back(p, th); return false; }
        TelepathyMoves.pose(p, ArmPose.MIND_PASS_ON, 14);
        StyleHits.shove(t, t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.3));
        return true;
    }
}
