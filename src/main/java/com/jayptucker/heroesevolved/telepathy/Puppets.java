package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.telepathy.TelepathyMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Puppet: step into an empty mind and walk it. Being in there is {@link PossessionService}'s, and hasn't changed; what has is the way in.
 * Held, they stay awake and work it from where they stand: it does what their hands do.
 */
public final class Puppets {
    public static final double REACH = 20, WINGS = 32, LEFT = 48, SWUNG = 12, BESIDE = 6;
    /** How long they can work one at arm's length, and when the arm they've borrowed comes round. */
    public static final int STRINGS = 160, BORROWED = 6;
    private static final String DRAIN = "telepathy_arms_length";
    private Puppets() {}

    static boolean can(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP, SPRINT -> open(p, TelepathyMoves.aimed(p, REACH), true);
            case AIR -> !p.isPassenger() && Links.bird(p, WINGS) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.no_bird");
            case SNEAK -> left(p) != null || TelepathyMoves.refuse(p, "telepathy.heroesevolved.nobody_walked");
            case DODGE -> TelepathyMoves.attacker(p, SWUNG) instanceof Mob m && !Minds.strong(m) || TelepathyMoves.refuse(p, "telepathy.heroesevolved.nobody_swung");
        };
    }
    /** Whether there's room in there for them: nobody home (or there never is, in one with only the one thought), or a player they've read deep. */
    static boolean open(ServerPlayer p, LivingEntity t, boolean say) {
        String no = t == null ? "no_mind" : t instanceof ServerPlayer ? Reads.depth(p, t) >= Reads.DEEP ? null : "not_deep" : Minds.strong(t) ? "too_strong" : Minds.blank(t) || Minds.mindless(t) ? null : "somebody_home";
        return no == null || say && TelepathyMoves.refuse(p, "telepathy.heroesevolved." + no);
    }
    static boolean press(ServerPlayer p, Press how) {
        int tier = TelepathyMoves.tier(p);
        return switch (how) {
            case TAP -> { LivingEntity t = TelepathyMoves.aimed(p, REACH); if (!open(p, t, true)) yield false; TelepathyMoves.go(new Which(p, t)); yield true; }
            case SPRINT -> in(p, TelepathyMoves.aimed(p, REACH), tier, true);
            case AIR -> wings(p, tier);
            case SNEAK -> leave(p);
            case DODGE -> borrow(p);
        };
    }
    /** A tap steps in, and holding on works it from here: it's the letting go that says which. */
    private static final class Which extends TelepathyMoves.Hands {
        final LivingEntity t; boolean held;
        Which(ServerPlayer p, LivingEntity t) { super(p); this.t = t; }
        @Override protected boolean tick() {
            if (!t.isAlive()) return false;
            Minds.longer(p, t, 10);
            if (held(Move.PUPPET) && age < Press.HOLD) return true;
            held = held(Move.PUPPET);
            return false;
        }
        @Override protected void end() { if (t.isAlive() && allowed()) TelepathyMoves.after(p, 1, () -> { if (held && !Minds.mindless(t)) strings(p, t); else in(p, t, TelepathyMoves.tier(p), false); }); }
    }
    static boolean in(ServerPlayer p, LivingEntity t, int tier, boolean running) {
        if (!open(p, t, true)) return false;
        Vec3 way = TelepathyMoves.forward(p);
        if (!PossessionService.start(p, t, tier, false)) return false;
        if (running) PossessionService.keepsGoing(p, way);
        TelepathyMoves.pose(p, running ? ArmPose.MIND_ON_YOU_GO : ArmPose.MIND_STEP_IN, 16);
        TelepathyMoves.sound(p, t.getEyePosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, .8F, .8F);
        return true;
    }
    private static boolean wings(ServerPlayer p, int tier) {
        LivingEntity t = Links.bird(p, WINGS);
        if (t == null) return false;
        if (!Minds.blank(t)) Minds.empty(p, t, 40, 0);
        if (!PossessionService.start(p, t, tier, false)) return false;
        TelepathyMoves.pose(p, ArmPose.MIND_WINGS, 16);
        return true;
    }

    // ---- At arm's length
    static boolean strings(ServerPlayer p, LivingEntity t) {
        if (!(t instanceof Mob m) || Minds.mindless(t) || !open(p, t, true)) return false;
        TelepathyMoves.go(new Strings(p, m));
        return true;
    }
    static final class Strings extends TelepathyMoves.Hands {
        final Mob t; double far; int struck = -20;
        Strings(ServerPlayer p, Mob t) { super(p); this.t = t; far = Math.clamp(t.distanceTo(p), 3, 14); }
        @Override protected void open() {
            StaminaDrain.start(p, DRAIN, PowerBalance.drain(PossessionService.DRAIN, 6) * .6, false, this::stop);
            TelepathyMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .7F);
        }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.level() != p.level() || t.distanceToSqr(p) > 24 * 24 || !Minds.blank(t) || age > STRINGS || age > Press.HOLD && !held(Move.PUPPET) && !loose) return false;
            Minds.longer(p, t, 12);
            // It stands where they look, as far off as it was, and faces the way they do.
            Vec3 want = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(far)), d = want.subtract(t.position()).multiply(1, 0, 1);
            double step = Math.min(d.length(), .34);
            if (step > .03) t.move(MoverType.SELF, d.normalize().scale(step).add(0, t.onGround() ? -.02 : 0, 0));
            t.setYRot(p.getYRot()); t.setYHeadRot(p.getYRot()); t.setYBodyRot(p.getYRot());
            if (p.swinging && p.swingTime <= 1 && age - struck >= 8) { struck = age; strike(p, t, 1.25); TelepathyMoves.pose(p, ArmPose.MIND_STRING_BLOW, 9); }
            else if (age % 6 == 1 && age - struck > 8) TelepathyMoves.pose(p, ArmPose.MIND_ARMS_LENGTH, 9);
            if (age % 4 == 1) TelepathyGeometry.show(p.serverLevel(), Piece.MIND_STRING, p.position().add(0, 1, 0), t.position(), t.getBbHeight(), t, p);
            return true;
        }
        /** The preview's hands are never on a key. */
        boolean loose;
        @Override protected void end() { StaminaDrain.stop(p, DRAIN); ArmPosePayload.clearIf(p, ArmPose.MIND_ARMS_LENGTH); }
    }
    /** With whatever it hits things with, at whoever is in front of it. Whose doing it is, is no secret. */
    static void strike(ServerPlayer p, Mob t, double share) {
        t.swing(InteractionHand.MAIN_HAND, true);
        Vec3 way = Vec3.directionFromRotation(0, t.getYRot());
        LivingEntity o = TelepathyMoves.foes(p, TelepathyMoves.middle(t).add(way.scale(1.6)), 2).stream().filter(x -> x != t).findFirst().orElse(null);
        if (o != null) blow(p, t, o, share);
    }
    static void blow(ServerPlayer p, Mob t, LivingEntity o, double share) {
        var attack = t.getAttribute(Attributes.ATTACK_DAMAGE);
        StyleHits.hurt(p, o, (float) (Math.clamp(attack == null ? 3 : attack.getValue(), 3, 12) * share));
        StyleHits.shove(o, o.position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(.45).add(0, .16, 0));
        TelepathyMoves.sound(p, o.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, .9F);
        Thoughts.THOUGHTS.did(p, .05);
    }

    // ---- And away
    private static LivingEntity left(ServerPlayer p) {
        LivingEntity t = PossessionService.last(p);
        return t != null && t.isAlive() && t.level() == p.level() && t.distanceToSqr(p) < LEFT * LEFT ? t : null;
    }
    /** Let go, and leave a thought behind; or nothing at all, if they haven't one to leave. */
    private static boolean leave(ServerPlayer p) {
        LivingEntity t = left(p);
        if (t == null) return false;
        TelepathyMoves.pose(p, ArmPose.MIND_LET_GO, 14);
        behind(p, t);
        return true;
    }
    static void behind(ServerPlayer p, LivingEntity t) {
        Thought th = Thoughts.next(p);
        if (th != null && Minds.refusal(p, t, th) == null) { Thoughts.spend(p); Gives.put(p, t, th, Gives.THINKS, false, Minds.head(t).add(0, .6, 0)); }
        else if (!Minds.copies(p, t)) Minds.empty(p, t, Minds.EMPTY, 0);
    }
    /** Into whoever swung, for one second. It's long enough to hit the one beside them. */
    private static boolean borrow(ServerPlayer p) {
        if (!(TelepathyMoves.attacker(p, SWUNG) instanceof Mob t) || Minds.strong(t)) return false;
        Minds.empty(p, t, 20, 0);
        TelepathyMoves.pose(p, ArmPose.MIND_ONE_SECOND, 14);
        TelepathyGeometry.show(p.serverLevel(), Piece.MIND_STRING, p.position().add(0, 1, 0), t.position(), t.getBbHeight(), t, p);
        LivingEntity o = TelepathyMoves.foes(p, TelepathyMoves.middle(t), BESIDE).stream().filter(x -> x != t).findFirst().orElse(null);
        TelepathyMoves.after(p, BORROWED, () -> {
            if (!t.isAlive()) return;
            t.swing(InteractionHand.MAIN_HAND, true);
            if (o == null || !o.isAlive() || !Casts.foe(p, o)) return;
            Vec3 d = o.position().subtract(t.position());
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            t.setYRot(yaw); t.setYHeadRot(yaw); t.setYBodyRot(yaw);
            if (d.horizontalDistance() > 2) t.push(d.normalize().x * .7, .15, d.normalize().z * .7);
            blow(p, t, o, 1.8);
        });
        return true;
    }
}
