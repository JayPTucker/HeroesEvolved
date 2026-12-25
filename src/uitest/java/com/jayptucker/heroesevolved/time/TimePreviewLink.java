package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sword.Katana;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** What the photographs of Space-Time and Hiro's sword (uitest/NewPowersPreview) set up by hand, from inside its own package. */
public final class TimePreviewLink {
    private TimePreviewLink() {}

    public static void reset(ServerPlayer p) {
        SecondSelf.stop(p);
        TimeStopService.stop(p); TimeSlowService.stop(p);
        SpaceTimeService.forget(p); TimeMoves.forget(p);
        SpaceTimeSkills.letGo(p.getServer(), p);
        Dial.DIAL.clear(); Seconds.clear();
        Dial.DIAL.sync(p, true);
    }
    /** So many seconds on the dial; one more than it has room for is the thirteenth. */
    public static void seconds(ServerPlayer p, int n) { for (int i = 0; i < n; i++) Dial.DIAL.add(p); Dial.DIAL.sync(p, true); }
    public static void sword(ServerPlayer p) {
        p.getInventory().selected = 0;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
        Katana.look(p);
    }
    /** The sword is made to be put away: something else in the hand. */
    public static void away(ServerPlayer p) { HangingCuts.putAway(p); }
    /** One cut, seen by the one who makes it as well. */
    public static void cut(ServerPlayer p, ArmPose pose) {
        ArmPosePayload.show(p, pose, Katana.length(pose));
        HangingCuts.swung(p, pose);
        for (LivingEntity t : com.jayptucker.heroesevolved.combat.StyleHits.foes(p, p.position().add(p.getLookAngle().scale(1.6)), 1.8)) t.hurt(p.damageSources().playerAttack(p), 4);
    }
    public static boolean take(ServerPlayer p, LivingEntity t) { TimeMoves.pose(p, ArmPose.TIME_TAKE, 12); return Seconds.take(p, t, true); }
    public static void give(ServerPlayer p, LivingEntity t) { Seconds.give(p, t); }
    /** Somebody else took its second: for a picture of a power that isn't this one. */
    public static void held(ServerPlayer p, LivingEntity t) { SpaceTimeSkills.holdFor(p, t, Seconds.SECOND); }
    public static boolean fold(ServerPlayer p, Press how) { Casts.stop(p, Folds.Run.class); return Folds.press(p, how, 5); }
    public static void hold(ServerPlayer p, Press how) { Holds.press(p, how, 3); }
    public static boolean grip(ServerPlayer p, LivingEntity t) { return Holds.grip(p, t); }
    public static boolean trade(ServerPlayer p, Press how) { return Trades.press(p, how); }
    public static boolean rewrite(ServerPlayer p, String way) { return Rewrites.press(p, Rewrites.Way.valueOf(way)); }
    public static boolean other(ServerPlayer p, Press how) { return SecondSelf.split(p, 60, how); }
    public static void evaded(ServerPlayer p, LivingEntity by) { Press.dodge(p, by); }
    public static void hour(ServerPlayer p) { Dial.DIAL.fill(p); Dial.DIAL.add(p); Dial.DIAL.surge(p, false); }
    public static void owe(ServerPlayer p) { Dial.DIAL.endSurge(p); }
    public static void freeze(ServerPlayer p) { TimeStopService.start(p, 5); Holds.frozen(p); }
    public static void slow(ServerPlayer p) { TimeSlowService.start(p, 5); }
    public static void go(ServerPlayer p) { TimeStopService.stop(p); TimeSlowService.stop(p); }
}
