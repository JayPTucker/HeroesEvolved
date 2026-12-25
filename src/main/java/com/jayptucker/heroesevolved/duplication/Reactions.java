package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.aurora.Fields;
import com.jayptucker.heroesevolved.heavyweight.Load;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.overgrowth.Finds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/**
 * What the other powers of 2.0 do with somebody who is several people: the one rule each time is that whatever is done to
 * one of them is done to somebody who is standing in more than one place. The powers ask here from their own moves
 * ({@code aurora/Fields}, {@code sunborn/Light}, {@code worldwalking/Walk}, {@code heavyweight/Load}, {@code shade/GoUnder},
 * {@code entropy/Places}); what has no move of its own to ask from (a road one of them is standing on, plants one has been
 * left beside, a load one could take an end of) is looked for here, twice a second.
 */
public final class Reactions {
    private static final int EVERY = 10;
    /** How near a load one of them has to stand to take an end of it, and how near plants to look after them. */
    private static final double AN_END = 3.4, TENDS = 5;
    /** How near a walker into the old land they have to be to be taken along, in blocks. */
    private static final double TAKEN = 2.6;

    private Reactions() {}

    /** Whose bodies {@code e} is one of, the one they are in counted, if there is more than one of them; or null. */
    private static @Nullable Selves many(@Nullable Entity e) {
        Selves s = null;
        if (e instanceof ServerPlayer p) s = Selves.known(p);
        else if (e instanceof LivingEntity body) { One o = Selves.whose(body); if (o != null) s = Selves.known(o.p); }
        return s == null || s.ones().isEmpty() ? null : s;
    }
    /** Every one of them who is here, the one they are in first. */
    private static List<LivingEntity> all(Selves s) {
        List<LivingEntity> out = new ArrayList<>(List.of(s.p));
        for (One o : s.ones()) if (o.here()) out.add(o.body);
        return out;
    }
    private static void found(ServerPlayer duplicator, ServerPlayer other, ResourceLocation power, String id) {
        Together.found(duplicator, NewPowers.DUPLICATION, id);
        Together.found(other, power, id);
    }

    // ---- Aurora: One Each

    /** Whose field covers somebody because it covers another of them ({@code over} says whose is over a body), or null. */
    public static @Nullable ServerPlayer field(Entity e, Function<Entity, ServerPlayer> over) {
        Selves s = many(e);
        if (s == null) return null;
        for (LivingEntity other : all(s)) if (other != e) { ServerPlayer by = over.apply(other); if (by != null) return by; }
        return null;
    }

    // ---- Sunborn: Pass It On

    /** A shot that has come to somebody with hands to pass it on to: where it is taken, whose they are, and every hand it leaves from. */
    public record Hands(Vec3 at, ServerPlayer who, List<Vec3> out) {}
    /** The first friend that light from {@code from} to {@code end} comes to who is more than one, or null. */
    public static @Nullable Hands passes(ServerPlayer by, Vec3 from, Vec3 end) {
        Hands best = null;
        double least = 1e9;
        for (Selves s : Selves.everyone()) {
            if (s.p == by || s.p.level() != by.level() || s.ones().isEmpty() || !Allies.allied(by, s.p)) continue;
            List<LivingEntity> all = all(s);
            for (LivingEntity one : all) {
                AABB box = one.getBoundingBox().inflate(.25);
                Vec3 at = box.contains(from) ? from : box.clip(from, end).orElse(null);
                if (all.size() < 2 || at == null || at.distanceToSqr(from) >= least) continue;
                least = at.distanceToSqr(from);
                best = new Hands(at, s.p, all.stream().map(b -> b.position().add(b.getLookAngle().scale(.6)).add(0, b.getBbHeight() * .72, 0)).toList());
            }
        }
        return best;
    }
    /** It goes round them, from the hand that took it to every other; and all of them hold it out. */
    public static void passed(ServerPlayer by, Hands hands) {
        Selves s = many(hands.who);
        if (s == null) return;
        for (Vec3 to : hands.out) if (to.distanceToSqr(hands.at) > 1) show(s.p, Piece.DUP_SHARE, hands.at.add(0, -1.1, 0), to.add(0, -1.1, 0), 1, null, 0);
        for (One o : s.ones()) o.pose(ArmPose.DUP_SEND, 12);
        mine(s.p, ArmPose.DUP_SEND, 12);
        sound(s.p, hands.at, SoundEvents.BOOK_PAGE_TURN, 1, 1.8F);
        found(s.p, by, NewPowers.SUNBORN, "pass_it_on");
    }

    // ---- Worldwalking: Hold My Place

    /** Friends right beside a walker who can keep a place in this world while they are out of it: they are taken along. */
    public static List<ServerPlayer> comes(ServerPlayer walker) {
        List<ServerPlayer> out = new ArrayList<>();
        for (Selves s : Selves.everyone())
            if (s.p != walker && s.p.level() == walker.level() && s.p.distanceToSqr(walker) < TAKEN * TAKEN && !s.ones().isEmpty() && Allies.allied(walker, s.p)) out.add(s.p);
        return out;
    }
    /** Whether another of {@code walker} is still out here to be held on to; and if so, {@code land}'s old land lasts as long as that. */
    public static boolean holds(ServerPlayer walker, ServerPlayer land) {
        Selves s = many(walker);
        if (s == null || s.ones().stream().noneMatch(One::here)) return false;
        if (walker != land) found(walker, land, NewPowers.WORLDWALKING, "hold_my_place");
        return true;
    }

    // ---- Heavyweight: On Three

    /** How many more places for a weight a lifter has, for every one of a friend who has an end of it. */
    public static int hands(ServerPlayer lifter) {
        int n = 0;
        for (Selves s : Selves.everyone()) if (helps(s, lifter)) for (One o : s.ones()) if (lends(o, lifter)) n++;
        return n;
    }
    private static boolean helps(Selves s, ServerPlayer lifter) { return s.p != lifter && s.p.level() == lifter.level() && !s.ones().isEmpty() && Allies.allied(lifter, s.p); }
    private static boolean lends(One o, ServerPlayer lifter) { return o.here() && o.at().distanceToSqr(lifter.position()) < AN_END * AN_END; }

    // ---- Shade: So Many Doors

    /** A Shade has come up out of {@code body}'s shadow, or got into it: every one of them has a real one. */
    public static void door(ServerPlayer shade, @Nullable Entity body) {
        One o = body instanceof LivingEntity b ? Selves.whose(b) : null;
        if (o != null && o.p != shade) found(o.p, shade, NewPowers.SHADE, "so_many_doors");
    }

    // ---- Entropy: Spread Thin

    /** How many of them the rot on {@code body} is shared out between: it goes that many times slower. */
    public static int shares(LivingEntity body, @Nullable ServerPlayer by) {
        Selves s = many(body);
        if (s == null) return 1;
        if (by != null && by != s.p) found(s.p, by, NewPowers.ENTROPY, "spread_thin");
        return all(s).size();
    }

    // ---- What is looked for: Aurora's field over one of them, Redshift's road under one, Heavyweight's load and Overgrowth's plants beside one

    static void tick(Selves s, long now) {
        if (now % EVERY != 0) return;
        ServerPlayer p = s.p, field = null;
        if (s.ones().isEmpty()) { flag(p, SHIELDED, false); return; }
        for (LivingEntity one : all(s)) if (field == null) field = Fields.over(one);
        flag(p, SHIELDED, field != null);
        if (field != null && field != p) found(p, field, NewPowers.AURORA, "one_each");
        for (One o : s.ones()) {
            if (!o.here()) continue;
            ServerPlayer runner = com.jayptucker.heroesevolved.redshift.Reactions.late(p, o.body);
            if (runner != null && runner != p) found(p, runner, NewPowers.REDSHIFT, "fashionably_late");
            for (ServerPlayer lifter : p.serverLevel().players()) {
                if (!helps(s, lifter) || !lends(o, lifter) || Load.lifted(lifter) < 1) continue;
                o.pose(ArmPose.DUP_UNDER_HELD, EVERY + 6);
                if (Load.lifted(lifter) > Load.capacity(lifter)) found(p, lifter, NewPowers.HEAVYWEIGHT, "on_three");
            }
            if (!o.job.stays()) continue;
            ServerPlayer planter = Finds.lookedAfter(p, o.at(), TENDS, EVERY * 3);
            if (planter != null) { o.pose(ArmPose.DUP_LEAVE, 14); if (planter != p) found(p, planter, NewPowers.OVERGROWTH, "green_fingers"); }
        }
    }
}
