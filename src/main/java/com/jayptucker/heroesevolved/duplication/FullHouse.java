package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/**
 * The pages still folded in, and the Full House when they all come out at once. What it holds is how many more of them
 * could step out (their hearts are {@link Selves}'); its glow is what striking all together gathers. Eight seconds of up
 * to sixteen, none of whom has a heart to lose; and then they all come home at once and there isn't room, and until they
 * line up again they are Beside Yourself.
 */
public final class FullHouse extends Reserve {
    public static final FullHouse HOUSE = new FullHouse();
    /** How many of a Full House's crowd have been struck out of it, and when the last was. */
    private final Map<UUID, Integer> struck = new HashMap<>();
    /** How much of the crowd is in a blow: as many as there is room for round one foe. */
    private static final int ROOM = 11;

    private FullHouse() { super(NewPowers.DUPLICATION); }

    @Override public double capacity(ServerPlayer p) { return Math.max(1, Selves.of(p).limit()); }
    @Override protected double income(ServerPlayer p, Pool pool) { return spent(p) ? -pool.amount : Selves.of(p).folded() - pool.amount; }
    @Override protected int safeTicks(ServerPlayer p) { return SAFE_TICKS + (DuplicationService.has(p, "room_for_one_more") ? 80 : 0); }
    @Override protected int spentTicks(ServerPlayer p, int held) { return DuplicationService.has(p, "all_there") ? 0 : BESIDE + Math.max(0, held - safeTicks(p)); }
    @Override protected int flags(ServerPlayer p) { return DuplicationService.flags(p); }

    /** Striking with everyone in the blow brings a little more of them. */
    public void gather(ServerPlayer p, double share) {
        double was = pool(p).glow;
        glow(p, share * (DuplicationService.has(p, "room_for_one_more") ? 2 : 1) * (DuplicationEvents.music(p) ? 1.5 : 1));
        if (was < 1 && ready(p)) { say(p, "duplication.heroesevolved.full_house_ready"); sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.2F, .7F); }
    }

    int age(ServerPlayer p) { return surging(p) ? (int) (now(p) - pool(p).surgeAt) : 0; }

    /** How many more of them there are just now than there are bodies: twice as many every half second, up to sixteen in all. */
    static int extras(ServerPlayer p) { return HOUSE.surging(p) ? HOUSE.pool(p).away : 0; }
    private int out(ServerPlayer p) {
        int bodies = Selves.of(p).count(), most = Math.min(CROWD, bodies << Math.min(4, 1 + age(p) / 10));
        return Math.max(0, most - bodies - struck.getOrDefault(p.getUUID(), 0));
    }
    /** Of those, how many get a hand on {@code t}. */
    static int crowd(ServerPlayer p, LivingEntity t) {
        int n = extras(p);
        return n == 0 || t.distanceToSqr(p) > 49 ? 0 : Math.min(n, Math.max(2, (int) (ROOM * Math.clamp(.6 + t.getBbWidth() * .4, .6, 2)) - Selves.of(p).count()));
    }

    /** With a crowd of them, a blow finds one of the crowd as often as there are more of those. True if it did: one folds shut. */
    static boolean takes(ServerPlayer p, DamageSource source) {
        int n = extras(p);
        if (n == 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || p.getRandom().nextDouble() > n / (double) (n + Selves.of(p).count())) return false;
        HOUSE.struck.merge(p.getUUID(), 1, Integer::sum);
        Vec3 at = p.position().add(house(n - 1, now(p)));
        show(p, Piece.DUP_FALL, at, at.add(StyleHits.level(p)), .8, p, 1);
        sound(p, at, SoundEvents.BOOK_PAGE_TURN, 1.2F, .7F);
        HOUSE.pool(p).away = HOUSE.out(p);
        HOUSE.sync(p, true);
        return true;
    }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        struck.remove(p.getUUID());
        pool.away = out(p);
        flag(p, DuplicationService.HOUSE, true);
        pose(p, ArmPose.DUP_HOUSE, 24);
        show(p, Piece.DUP_HOUSE, p.position(), p.position().add(StyleHits.level(p)), 1, p, 0);
        sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 2, .6F);
        sound(p, p.position(), SoundEvents.ENDER_DRAGON_FLAP, .8F, 1.6F);
        shake(p, p.position(), 12, .35F, 8);
        say(p, "duplication.heroesevolved.full_house");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        int n = out(p);
        if (n != pool.away) { if (n > pool.away) sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.4F, 1.1F); pool.away = n; sync(p, true); }
        // Those struck out of it are made up for, one every second.
        if (age(p) % 20 == 0) struck.computeIfPresent(p.getUUID(), (id, k) -> k <= 1 ? null : k - 1);
        if (over == 1 && !DuplicationService.has(p, "all_there")) say(p, "duplication.heroesevolved.too_many");
        if (DuplicationService.has(p, "lost_in_the_crowd") && now(p) % 10 == 0) Selves.of(p).lost(p, 0);
        if (over >= HOUSE_LONGEST) endSurge(p);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        flag(p, DuplicationService.HOUSE, false);
        int home = pool.away;
        pool.away = 0;
        struck.remove(p.getUUID());
        show(p, Piece.DUP_SPILL, p.position(), p.position().add(StyleHits.level(p)), 1, p, Math.max(1, home));
        sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 2, .5F);
        if (!p.isAlive()) return;
        if (DuplicationService.has(p, "all_there")) {
            // One at a time, and each with a heart.
            for (int i = 0; i < Math.min(8, home); i++) after(p, 4 + i * 5, () -> { p.heal(2); sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1, 1.4F); show(p, Piece.DUP_HEARTS, p.position().add(0, .3, 0), Casts.centre(p), 1, p, 1); });
            return;
        }
        flag(p, BESIDE_YOURSELF, true);
        mine(p, ArmPose.DUP_BESIDE, spentTicks(p, held));
        shake(p, p.position(), 6, .4F, 8);
        say(p, "duplication.heroesevolved.beside_now");
    }

    /** Beside Yourself: stand quite still and it is over twice as fast. */
    @Override public void tick(net.minecraft.server.MinecraftServer server) {
        for (Pool pool : pools()) {
            ServerPlayer p = pool.player;
            if (!flagged(p, BESIDE_YOURSELF)) continue;
            if (p.getKnownMovement().horizontalDistanceSqr() < 1e-4 && p.getDeltaMovement().horizontalDistanceSqr() < 1e-4) pool.spentUntil--;
            if (spent(p)) continue;
            flag(p, BESIDE_YOURSELF, false);
            com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.DUP_BESIDE);
            show(p, Piece.DUP_HOME, p.position().add(StyleHits.right(StyleHits.level(p)).scale(.4)), p.position(), 1, p, 0);
            sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.4F, 1.2F);
        }
        super.tick(server);
    }

    /** What they do while they are beside themselves they do twice, the second time late, and a little to the wrong side. */
    static void twice(ServerPlayer p, LivingEntity t, double hurt) {
        if (!HOUSE.spent(p) || Hands.working) return;
        Vec3 at = t.position().add(StyleHits.right(StyleHits.level(p)).scale(.9));
        after(p, 8, () -> {
            mine(p, ArmPose.DUP_HOOK, 8);
            Hands.working = true;
            try { for (LivingEntity foe : StyleHits.foes(p, at.add(0, 1, 0), 1.6)) { StyleHits.hurt(p, foe, (float) (hurt * .5)); Hands.fan(p, foe, 1, 2, .7, p.position()); } } finally { Hands.working = false; }
        });
    }

    /** Overcharged by an Amplifier: the crowd is there for the asking. */
    public static void boost(ServerPlayer p) { HOUSE.glow(p, 1); HOUSE.sync(p, true); }
    /** Beside Themselves for {@code ticks}, whatever did it. */
    public void beside(ServerPlayer p, int ticks) {
        Pool pool = pool(p);
        pool.spentAt = now(p);
        pool.spentUntil = Math.max(pool.spentUntil, now(p) + ticks);
        flag(p, BESIDE_YOURSELF, true);
        mine(p, ArmPose.DUP_BESIDE, ticks);
        say(p, "duplication.heroesevolved.beside_now");
        sync(p, true);
    }

    @Override public void forget(ServerPlayer p) { super.forget(p); struck.remove(p.getUUID()); }
    @Override public void clear() { super.clear(); struck.clear(); }
}
