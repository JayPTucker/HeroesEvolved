package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;

/**
 * The Grey: age, carried up the arms in streaks. A touch gives one away and breaking something brings it home. Its surge
 * is Gone Grey: grey from head to foot, touches for nothing, and the same edge coming up for its wielder, who is Worn at
 * the end of it ({@link Places#wear}) unless they get both hands on a foe first and give it the lot.
 */
public final class Grey extends Reserve {
    public static final Grey GREY = new Grey();
    /** Whose surge ended by being given away, so no price is owed. */
    private final Map<UUID, Boolean> given = new HashMap<>();
    /** Tired arms (a supercharge's price): nothing creeps back until then. */
    private final Map<UUID, Long> tired = new HashMap<>();

    private Grey() { super(NewPowers.ENTROPY); }

    @Override protected boolean refills() { return true; }
    @Override public double capacity(ServerPlayer p) { return streaks(EntropyService.level(p)); }
    @Override protected double income(ServerPlayer p, Pool pool) { return Places.worn(p) || now(p) < tired.getOrDefault(p.getUUID(), 0L) ? 0 : 1 / 100.0; }
    @Override protected int safeTicks(ServerPlayer p) { return GREY_SAFE; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return 0; }
    @Override public double strength(ServerPlayer p) { return 1; }
    @Override protected int flags(ServerPlayer p) { return EntropyService.flags(p); }
    /** Every streak full is all it takes. */
    @Override public boolean ready(ServerPlayer p) { return !surging(p) && !Places.worn(p) && pool(p).amount >= capacity(p) - 1e-6; }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        given.remove(p.getUUID());
        EntropyService.pose(p, ArmPose.ENT_GREY, 24);
        EntropyService.show(p, Piece.ENT_GREY, p.position(), p.position().add(0, 1, 0), 1, p);
        EntropyService.sound(p, p.position(), SoundEvents.SAND_BREAK, 1.4F, .4F);
        EntropyService.sound(p, p.position(), SoundEvents.COPPER_BULB_TURN_ON, 1, .5F);
        EntropyService.say(p, "entropy.heroesevolved.gone_grey");
    }

    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        if (over >= GREY_LONGEST - GREY_SAFE) { endSurge(p); return; }
        if (over == 1) EntropyService.say(p, "entropy.heroesevolved.grey_burns");
        // The ground goes old where they walk.
        if (p.onGround() && (now(p) - pool.surgeAt) % 5 == 0) GroundSteps.step(p, 100);
    }

    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        pool.amount = 0;
        if (given.remove(p.getUUID()) != null || !p.isAlive()) return;
        Places.wear(p, WORN + Math.max(0, held - GREY_SAFE));
        EntropyService.say(p, "entropy.heroesevolved.worn");
        EntropyService.sound(p, p.position(), SoundEvents.SAND_FALL, 1.4F, .5F);
    }

    /** Both hands on a foe: it takes the lot. */
    boolean give(ServerPlayer p, LivingEntity t) {
        if (!surging(p)) return false;
        given.put(p.getUUID(), true);
        endSurge(p);
        Vec3 c = com.jayptucker.heroesevolved.newpower.Casts.centre(t);
        EntropyService.pose(p, ArmPose.ENT_PALMS, 18);
        EntropyService.show(p, Piece.ENT_GIVEN, p.position().add(0, 1.2, 0), c, 1, t);
        EntropyService.sound(p, c, SoundEvents.SAND_BREAK, 1.5F, .5F);
        EntropyService.later(p, 7, () -> {
            if (!t.isAlive()) return;
            if (t instanceof net.minecraft.world.entity.player.Player || com.jayptucker.heroesevolved.newpower.Casts.boss(t)) {
                double hurt = t instanceof net.minecraft.world.entity.player.Player ? 12 : Math.clamp(t.getMaxHealth() * .12, 34, 130);
                Places.wither(p, t);
                com.jayptucker.heroesevolved.combat.StyleHits.hurt(t, Places.blow(t, p), (float) hurt);
            } else Places.ash(p, t);
        });
        return true;
    }

    /** What gave way flies home as dust, a streak for each, landing when the drawing does. */
    void home(ServerPlayer p, Vec3 from, int streaks) {
        if (streaks <= 0 || !authorized(p)) return;
        EntropyService.show(p, Piece.ENT_HOME, from, p.position().add(0, 1.1, 0), Math.min(6, streaks), p);
        EntropyService.after(p, 14, () -> give(p, streaks, false));
    }

    public void tire(ServerPlayer p, int ticks) { tired.put(p.getUUID(), now(p) + ticks); }

    @Override public void forget(ServerPlayer p) { super.forget(p); given.remove(p.getUUID()); tired.remove(p.getUUID()); }
    @Override public void clear() { super.clear(); given.clear(); tired.clear(); }
}
