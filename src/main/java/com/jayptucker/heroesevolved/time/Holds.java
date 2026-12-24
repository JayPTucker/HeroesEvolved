package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Between Seconds. Tapped, everything slows, as it always has. Kept down on somebody, only they stop, altogether, for as long as it is
 * held. In the air it catches its owner too. At a sprint the slow air goes with them, and right after a dodge it is only the fist that
 * missed. (Sneaking is Freeze, which {@code TimeManipulationAbility} prices and starts itself.)
 */
public final class Holds {
    /** How long one held foe can be kept, how long they can hang in the air, and how long slow air goes with them. */
    public static final int GRIP_MOST = 100, HANG_MOST = 60, WITH_ME = 100, FIST = 50, FIST_SHORT = 20;
    public static final double GRIP_REACH = 20, AIR_REACH = 6, FIST_REACH = 12;
    /** Held Breath's Freeze: 32 blocks across. */
    static final double HELD_BREATH = 16;
    static final int RUSH = 3;
    /** Stamina a second to keep one foe still ({@code drain} of {@code time_slow} in the table is a whole field's). */
    private static final String DRAIN = "time_grip";
    /** While this is on them they don't fall. Never saved, so nothing can leave somebody floating. */
    static final ResourceLocation WEIGHTLESS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "between_seconds_hang");

    private Holds() {}

    // ---- The press

    /** One press of the key that isn't a Freeze, with {@code speeds} speeds open to the wheel. */
    public static void press(ServerPlayer p, Press how, int speeds) {
        TimeMoves.used(p, how);
        if (how == Press.DODGE) {
            LivingEntity by = TimeMoves.attacker(p, FIST_REACH);
            if (by != null) { fist(p, by); return; }
        }
        TimeStopService.stop(p);
        if (how == Press.SPRINT) with(p, TimeGeometry.interval(speeds - 1));
        else {
            TimeSlowService.hold(p, speeds - 1, speeds);
            TimeMoves.pose(p, ArmPose.TIME_HALT, 16);
            if (how == Press.AIR) Casts.start(new Hang(p));
            if (Press.held(p, TimeMoves.Move.SLOW.key)) Casts.start(new Waiting(p));
        }
        HangingCuts.round(p);
    }

    /** Time has stopped altogether (a Freeze): what goes with it. */
    public static void frozen(ServerPlayer p) {
        TimeMoves.pose(p, ArmPose.TIME_STILL, 30);
        HangingCuts.round(p);
    }

    /** Only the fist: whoever threw it hangs off the end of it. */
    private static void fist(ServerPlayer p, LivingEntity by) {
        TimeMoves.pose(p, ArmPose.TIME_SLIPPED, 16);
        int ticks = OwnClock.hold(by, by instanceof ServerPlayer || Signatures.boss(by) ? FIST_SHORT : FIST);
        if (ticks <= 0) { TimeMoves.show(p, Piece.SECOND_SPENT, by.getBoundingBox().getCenter(), p.getEyePosition(), 1, by); return; }
        SpaceTimeSkills.holdFor(p, by, ticks);
        TimeMoves.sound(p, by.getEyePosition(), ModSounds.TIME_SLOW_STOP.get(), .7F, 1.5F);
    }

    /** At a sprint: six blocks of slow air that go where they go. */
    private static void with(ServerPlayer p, int interval) {
        TimeSlowService.carry(p, interval, AIR_REACH, WITH_ME);
        SpaceTimeSkills.stillWorldStarted(p);
        TimeMoves.pose(p, ArmPose.TIME_HALT, 12);
        TimeMoves.sound(p, p.position(), ModSounds.TIME_SLOW_STOP.get(), .7F, .9F);
        Casts.start(new WithMe(p));
    }
    static final class WithMe extends TimeMoves.Moment {
        WithMe(ServerPlayer p) { super(p); TimeMoves.flag(p, TimeMoves.WITH_ME, true); }
        @Override protected boolean tick() { return TimeSlowService.carried(p); }
        @Override protected void end() {
            TimeMoves.flag(p, TimeMoves.WITH_ME, false);
            if (TimeSlowService.carried(p)) TimeSlowService.stop(p);
            TimeMoves.sound(p, p.position(), ModSounds.TIME_UNSLOW.get(), .6F, 1.2F);
        }
    }

    // ---- Kept down: only one of them

    /** The key is still down after a tap: if they are looking at somebody by {@link Press#HOLD}, it was meant for that one. */
    static final class Waiting extends TimeMoves.Moment {
        Waiting(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!Press.held(p, TimeMoves.Move.SLOW.key) || !TimeSlowService.hasActiveField(p)) return false;
            if (age < Press.HOLD) return true;
            LivingEntity t = Targeting.livingEntityInSight(p, GRIP_REACH, e -> SpaceTimeSkills.hostileTo(p, e));
            if (t != null) grip(p, t);
            return false;
        }
    }

    /** Lets everything else run on and stops this one. False if time doesn't take hold of them. */
    public static boolean grip(ServerPlayer p, LivingEntity t) {
        TimeSlowService.stop(p);
        Casts.stop(p, Hang.class);
        int ticks = OwnClock.hold(t, GRIP_MOST);
        if (ticks <= 0 || !SpaceTimeService.suspend(p, t, ticks + 5)) {
            TimeMoves.show(p, Piece.SECOND_SPENT, t.getBoundingBox().getCenter(), p.getEyePosition(), 1, t);
            return false;
        }
        Casts.start(new Grip(p, t, ticks));
        return true;
    }

    /** Somebody held still by an open hand, blows and all, until it closes or the key comes up. */
    public static final class Grip extends TimeMoves.Moment {
        public final LivingEntity t;
        final int most;
        private boolean spent;
        Grip(ServerPlayer p, LivingEntity t, int most) {
            super(p);
            this.t = t; this.most = most;
            TimeMoves.flag(p, TimeMoves.GRIP, true);
            TimeMoves.pose(p, ArmPose.TIME_GRIP, most + 4);
            StaminaDrain.start(p, DRAIN, PowerBalance.drain(DRAIN, 6), true, () -> spent = true);
        }
        @Override protected boolean tick() {
            return age < most && !spent && Press.held(p, TimeMoves.Move.SLOW.key) && t.isAlive() && p.getUUID().equals(SpaceTimeService.holder(t));
        }
        @Override protected void end() {
            StaminaDrain.stop(p, DRAIN);
            TimeMoves.flag(p, TimeMoves.GRIP, false);
            if (p.getServer() == null) return;
            SpaceTimeService.releaseTarget(p, t);
            if (p.isAlive()) TimeMoves.pose(p, ArmPose.TIME_SNAP, 10);
            TimeMoves.sound(p, t.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, .8F, 1.3F);
        }
    }

    // ---- In the air: it catches them as well

    static final class Hang extends TimeMoves.Moment {
        Hang(ServerPlayer p) {
            super(p);
            TimeMoves.flag(p, TimeMoves.HANG, true);
            TimeMoves.pose(p, ArmPose.TIME_HANG, HANG_MOST);
            weigh(p, WEIGHTLESS, false);
            still(p);
        }
        @Override protected boolean tick() {
            if (age <= 3) still(p);
            p.resetFallDistance();
            return age < HANG_MOST && TimeSlowService.hasActiveField(p) && !p.onGround() && !p.isShiftKeyDown() && !p.isInWaterOrBubble();
        }
        @Override protected void end() {
            weigh(p, WEIGHTLESS, true);
            TimeMoves.flag(p, TimeMoves.HANG, false);
            if (p.isAlive() && age < HANG_MOST) TimeMoves.unpose(p);
            // They were only put down for a moment: the fall starts again from here.
            p.resetFallDistance();
        }
    }
    private static void still(ServerPlayer p) {
        p.setDeltaMovement(Vec3.ZERO);
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
    }
    /** Takes a player's weight off them ({@code id} says who did), or gives it back. */
    static void weigh(ServerPlayer p, ResourceLocation id, boolean heavy) {
        var gravity = p.getAttribute(Attributes.GRAVITY);
        if (gravity == null) return;
        if (heavy) gravity.removeModifier(id);
        else gravity.addOrUpdateTransientModifier(new AttributeModifier(id, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    // ---- The world ticking

    /** Rush Hour: up to three friends inside somebody's slowed time go at their pace. */
    static void tick(MinecraftServer server) {
        if (!TimeSlowService.anyField() || server.overworld().getGameTime() % 5 != 0) return;
        for (TimeFlow.Field field : TimeFlow.fields(server)) {
            ServerPlayer p = TimeSlowService.owner(server, field.owner());
            if (p == null || !TimeSlowService.hasActiveField(p) || !TimeMoves.has(p, "rush_hour")) continue;
            for (ServerPlayer friend : p.serverLevel().players())
                if (friend != p && friend.isAlive() && !friend.isSpectator() && Allies.allied(p, friend)
                        && TimeFlow.reaches(field.dimension(), field.center(), field.radius(), friend.level(), friend.position()))
                    TemporalSharing.hurry(p, friend, RUSH);
        }
    }

    static void forget(ServerPlayer p) { weigh(p, WEIGHTLESS, true); }
    static void clear() {}
}
