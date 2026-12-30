package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.telepathy.TelepathyMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Take: finger and thumb, a small quick pull, and it comes to them. The mind it came out of is empty for three seconds, and what's going
 * round their head now is about whoever had it last. From a friend it's what is the matter with them.
 */
public final class Takes {
    public static final double REACH = 16, RING = 4, PASSING = 3.5, SOOTHES = 16, SWUNG = 12, SING = 6;
    /** Empty for this long; for this long when they've had the one under it too; and how long one that was passed walks on before it notices. */
    public static final int BLANK = Minds.EMPTY, LONG = 120, NOTICES = 20;
    private Takes() {}

    static boolean can(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> TelepathyMoves.aimed(p, REACH) != null || TelepathyHidden.jukebox(p, SING) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.no_mind");
            case AIR -> !ring(p).isEmpty() || TelepathyMoves.refuse(p, "telepathy.heroesevolved.nobody_below");
            case SPRINT -> passing(p) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.nobody_near");
            case SNEAK -> troubled(p) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.no_trouble");
            case DODGE -> TelepathyMoves.attacker(p, SWUNG) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.nobody_swung");
        };
    }
    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> pluck(p);
            case AIR -> scoop(p);
            case SPRINT -> lift(p);
            case SNEAK -> soothe(p);
            case DODGE -> caught(p);
        };
    }
    /** What a Take empties a mind for: three seconds, and five with Clean Sweep. */
    static int blank(ServerPlayer p, int ticks) { return TelepathySkills.has(p, TelepathySkills.CLEAN_SWEEP) ? ticks + 40 : ticks; }

    /** Out of {@code t} and round their head. What it was, or null if there was nothing in there. */
    static Thought out(ServerPlayer p, LivingEntity t, int ticks, int delay) {
        Thought th = Minds.take(p, t, blank(p, ticks), delay);
        Reads.read(p, t, Reads.READ);
        if (t instanceof ServerPlayer other && Casts.foe(p, t)) TelepathyMoves.loses(other);
        if (th.kind() == ThoughtKind.NOTHING) return null;
        th = TelepathyHidden.sheepish(p, t, th);
        Thoughts.add(p, th, false);
        TelepathyMoves.show(p, Piece.MIND_PLUCK, Minds.head(t), p.getEyePosition(), 1 + th.kind().ordinal(), p);
        if (TelepathySkills.has(p, TelepathySkills.TIP)) TelepathySkills.tip(p, t);
        return th;
    }

    private static boolean pluck(ServerPlayer p) {
        LivingEntity t = TelepathyMoves.aimed(p, REACH);
        if (t == null) return TelepathyHidden.tune(p, TelepathyHidden.jukebox(p, SING));
        if (Minds.blank(t)) return TelepathyMoves.refuse(p, "telepathy.heroesevolved.empty_already");
        boolean only = Minds.copies(p, t);
        Thought th = out(p, t, BLANK, 0);
        TelepathyMoves.pose(p, ArmPose.MIND_PLUCK, 13);
        TelepathyMoves.sound(p, t.getEyePosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, 1, 1.6F);
        TelepathyMoves.sound(p, p.getEyePosition(), SoundEvents.CHICKEN_EGG, .5F, 1.8F);
        if (th != null) TelepathyMoves.say(p, only ? "telepathy.heroesevolved.copied" : "telepathy.heroesevolved.took", th.kind().title(), t.getName());
        TelepathyMoves.go(new Second(p, t));
        return true;
    }
    /** Still holding: they take the one under it as well. */
    private static final class Second extends TelepathyMoves.Out {
        final LivingEntity t;
        Second(ServerPlayer p, LivingEntity t) { super(p); this.t = t; }
        @Override protected boolean tick() {
            if (!held(Move.TAKE) || !t.isAlive() || t.level() != p.level()) return false;
            if (age < Press.HOLD) return true;
            second(p, t);
            return false;
        }
    }
    private static void second(ServerPlayer p, LivingEntity t) {
        TelepathyMoves.pose(p, ArmPose.MIND_PLUCK_TWO, 16);
        if (t instanceof net.minecraft.world.entity.player.Player) return;
        Thought th = TelepathyHidden.sheepish(p, t, Minds.under(t));
        Minds.longer(p, t, blank(p, LONG));
        // Only if there's somewhere to put it.
        if (!Thoughts.add(p, th, true)) { TelepathyMoves.say(p, "telepathy.heroesevolved.no_room"); return; }
        TelepathyMoves.show(p, Piece.MIND_PLUCK, Minds.head(t), p.getEyePosition(), 1 + th.kind().ordinal(), p);
        TelepathyMoves.sound(p, t.getEyePosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, 1, 1.2F);
    }

    /** The ground under them. */
    static Vec3 under(ServerPlayer p) {
        Vec3 from = p.position();
        return p.serverLevel().clip(new ClipContext(from, from.add(0, -24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
    }
    private static List<LivingEntity> ring(ServerPlayer p) { return TelepathyMoves.foes(p, under(p).add(0, 1, 0), RING); }
    private static boolean scoop(ServerPlayer p) {
        Vec3 at = under(p);
        List<LivingEntity> all = ring(p);
        if (all.isEmpty()) return false;
        TelepathyMoves.pose(p, ArmPose.MIND_SCOOP, 16);
        TelepathyMoves.show(p, Piece.MIND_RING, at.add(0, .08, 0), p.position(), RING, null);
        TelepathyMoves.sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.4F);
        for (int i = 1; i < all.size(); i++) if (!Minds.copies(p, all.get(i))) Minds.empty(p, all.get(i), blank(p, BLANK), 0);
        out(p, all.getFirst(), BLANK, 0);
        return true;
    }
    private static LivingEntity passing(ServerPlayer p) { return TelepathyMoves.foes(p, TelepathyMoves.middle(p), PASSING).stream().filter(t -> !Minds.blank(t)).findFirst().orElse(null); }
    /** With one finger, as they go by; and it's halfway across the room before it notices. */
    private static boolean lift(ServerPlayer p) {
        LivingEntity t = passing(p);
        if (t == null) return false;
        out(p, t, BLANK, NOTICES);
        TelepathyMoves.pose(p, ArmPose.MIND_LIFT, 13);
        TelepathyMoves.sound(p, t.position(), SoundEvents.AMETHYST_CLUSTER_PLACE, .7F, 1.9F);
        return true;
    }

    // ---- From a friend
    private static boolean trouble(MobEffectInstance e) { return e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL; }
    private static boolean troubled(LivingEntity t) { return t.getActiveEffects().stream().anyMatch(Takes::trouble); }
    /** Whoever they look at, if there's something the matter; or the nearest friend there's something the matter with. */
    private static LivingEntity troubled(ServerPlayer p) {
        LivingEntity t = TelepathyMoves.aimed(p, SOOTHES);
        if (t != null && Allies.allied(p, t) && troubled(t)) return t;
        return Casts.friends(p, p.position(), SOOTHES, false).stream().filter(Takes::troubled).min(java.util.Comparator.comparingDouble(f -> f.distanceToSqr(p))).orElse(null);
    }
    static boolean soothe(ServerPlayer p) {
        LivingEntity t = troubled(p);
        if (t == null) return false;
        List<MobEffectInstance> woes = t.getActiveEffects().stream().filter(Takes::trouble).map(MobEffectInstance::new).toList();
        for (MobEffectInstance e : woes) t.removeEffect(e.getEffect());
        Thoughts.add(p, new Thought(ThoughtKind.TROUBLE, t, woes), false);
        TelepathyMoves.pose(p, ArmPose.MIND_SOOTHE, 18);
        TelepathyMoves.show(p, Piece.MIND_PLUCK, Minds.head(t), p.getEyePosition(), 1 + ThoughtKind.TROUBLE.ordinal(), p);
        TelepathyMoves.sound(p, t.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, .8F);
        TelepathyMoves.say(p, "telepathy.heroesevolved.soothed", t.getName());
        if (t instanceof ServerPlayer friend) TelepathyMoves.say(friend, "telepathy.heroesevolved.soothed_you", p.getDisplayName());
        if (TelepathySkills.has(p, TelepathySkills.PENNY)) t.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 2, false, false), p);
        return true;
    }
    /** The blow, out of the head it was about to come from. They've got a fist in the air, and no idea why. */
    private static boolean caught(ServerPlayer p) {
        LivingEntity t = TelepathyMoves.attacker(p, SWUNG);
        if (t == null) return false;
        if (Minds.given(t) == null && !Minds.blank(t) && !(t instanceof net.minecraft.world.entity.player.Player)) {
            // Whatever it says now, a moment ago it was this.
            if (!Minds.copies(p, t)) Minds.empty(p, t, blank(p, BLANK), 0);
            Reads.read(p, t, Reads.READ);
            Thoughts.add(p, new Thought(ThoughtKind.GET_THEM, t), false);
            TelepathyMoves.show(p, Piece.MIND_PLUCK, Minds.head(t), p.getEyePosition(), 1 + ThoughtKind.GET_THEM.ordinal(), p);
        } else out(p, t, BLANK, 0);
        TelepathyMoves.pose(p, ArmPose.MIND_CATCH, 14);
        TelepathyMoves.sound(p, t.getEyePosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, 1.1F, 1.3F);
        return true;
    }
}
