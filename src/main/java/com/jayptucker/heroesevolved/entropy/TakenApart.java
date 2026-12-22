package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.entropy.EntropyService.Look;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/**
 * Taken Apart, the first signature: one palm over the heart, and then both hands go down. For six seconds the bearer does
 * nothing at all, and whatever the foe tries is the thing that goes. Then one finger. Its answer is to stand quite still.
 */
public final class TakenApart extends Signatures.Run {
    public static final String MECHANIC = "taken_apart";
    /** Once a place has gone the next move has this long to be a new one. */
    private static final int BETWEEN = 9;
    private final LivingEntity foe;
    private Vec3 was;
    private float yaw;
    private int last = -100, ends = EntropyGeometry.TAKEN;
    private boolean pushed;

    private TakenApart(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier); this.foe = foe; }

    private static LivingEntity aimed(ServerPlayer p) {
        Look at = look(p, EntropyGeometry.REACH + 2);
        return at != null && Places.ages(p, at.body()) && at.body().distanceTo(p) < EntropyGeometry.REACH + 3 ? at.body() : null;
    }
    public static boolean canUse(ServerPlayer p) {
        if (!NewPowers.wields(p, NewPowers.ENTROPY)) return false;
        if (aimed(p) != null) return true;
        say(p, "entropy.heroesevolved.nobody");
        return false;
    }
    public static boolean activate(ServerPlayer p, int tier) {
        LivingEntity foe = aimed(p);
        if (foe == null) return false;
        TakenApart run = new TakenApart(p, tier, foe);
        if (!Signatures.start(MECHANIC, run)) return false;
        Dust.stir(p);
        pose(p, ArmPose.ENT_HEART, 18);
        sound(p, foe.position(), SoundEvents.WARDEN_HEARTBEAT, 1.2F, .7F);
        Vec3 to = foe.position().subtract(p.position()).multiply(1, 0, 1);
        if (to.length() > EntropyGeometry.REACH) com.jayptucker.heroesevolved.combat.StyleMotion.push(p, to.normalize().scale(.5));
        return true;
    }

    /** Hands down, doing nothing: the bearer can't attack, and neither do their other keys. */
    static boolean waiting(ServerPlayer p) { TakenApart run = Signatures.get(MECHANIC, p); return run != null && run.age >= EntropyGeometry.HEART && !run.pushed; }

    @Override protected boolean tick() {
        if (!foe.isAlive() || foe.level() != level || foe.distanceToSqr(player) > 28 * 28) { cancel(); return false; }
        if (age == 5) {
            Vec3 heart = Casts.centre(foe).add(0, foe.getBbHeight() * .18, 0);
            show(player, Piece.ENT_PRINT, heart, player.getEyePosition(), 1.6, foe);
            Places.print(player, foe, Place.CHEST, Places.How.TOUCH);
            Places.linger(foe, EntropyGeometry.TAKEN + 40);
            StyleHits.hurt(player, foe, (float) damage(player, 2));
        }
        if (age == EntropyGeometry.HEART) { flag(player, WAITING, true); was = foe.position(); yaw = foe.getYHeadRot(); }
        if (age > EntropyGeometry.HEART && age < ends) {
            if (age % 10 == 0) pose(player, ArmPose.ENT_WAIT, 14);
            Places.linger(foe, 40);
            if (age % 40 == 0) sound(player, foe.position(), SoundEvents.WARDEN_HEARTBEAT, .6F, .6F);
            Vec3 at = foe.position();
            double step = at.subtract(was).horizontalDistance();
            float turned = Math.abs(net.minecraft.util.Mth.wrapDegrees(foe.getYHeadRot() - yaw));
            // The order is what it tried: a blow is told through struck(); a step and a look are read here.
            if (step > .09 && foe.hurtTime == 0) tried(Place.LEGS); else if (turned > 16) tried(Place.HEAD);
            was = at; yaw = foe.getYHeadRot();
            // Nothing left of it: no need to wait for the end.
            Places.Body b = Places.of(foe);
            if (b != null && b.count(Places.GONE) == 4) ends = Math.min(ends, age + 10);
        }
        if (age == ends) {
            pushed = true;
            flag(player, WAITING, false);
            ArmPosePayload.clearIf(player, ArmPose.ENT_WAIT);
            if (foe.distanceTo(player) > 6) { return false; }
            pose(player, ArmPose.ENT_ONE_FINGER, EntropyGeometry.TAKEN_PUSH + 10);
        }
        if (age == ends + EntropyGeometry.TAKEN_PUSH / 2 && foe.distanceTo(player) < 7) {
            Vec3 c = Casts.centre(foe), way = c.subtract(player.getEyePosition()).multiply(1, 0, 1).normalize();
            show(player, Piece.ENT_KNOCK, c.subtract(way.scale(foe.getBbWidth() * .5)), c, .5, foe);
            Places.Body b = Places.of(foe);
            int gone = b == null ? 0 : b.count(Places.GONE);
            Places.breaks(player, foe, 15, 1);
            StyleHits.hurt(player, foe, (float) damage(player, 2 + gone * (2.5 + tier * .4)));
            Casts.move(foe, way.scale(.35 + gone * .12).add(0, .1, 0));
            sound(player, c, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, .5F);
            if (has(player, "dominoes")) after(player, 6, () -> Places.fell(player, foe));
        }
        return age < ends + EntropyGeometry.TAKEN_PUSH + 4;
    }

    /** What it just tried gives way under it, old or not. */
    private void tried(Place at) {
        if (age - last < BETWEEN || Places.gone(foe, at)) return;
        last = age;
        Places.ripen(player, foe, at);
        Places.breaks(player, foe, at.bit(), .8);
        show(player, Piece.ENT_CATCH, Casts.centre(foe), player.getEyePosition(), .7, foe);
    }
    /** It struck, or drew, or threw: true if the blow came apart in the doing. */
    static boolean struck(LivingEntity foe) {
        for (TakenApart run : Signatures.<TakenApart>all(MECHANIC)) if (run.foe == foe && run.age >= EntropyGeometry.HEART && run.age < run.ends) {
            boolean had = !Places.gone(foe, Place.HOLDS);
            run.last = -100;
            run.tried(had ? Place.HOLDS : Place.CHEST);
            return had;
        }
        return false;
    }

    /** The key again: the finger now, not at the end. */
    @Override protected boolean press() { if (age < EntropyGeometry.HEART + 10 || pushed) return false; ends = Math.min(ends, age + 1); return true; }
    @Override protected void cancel() { flag(player, WAITING, false); ArmPosePayload.clearIf(player, ArmPose.ENT_WAIT); }
}
