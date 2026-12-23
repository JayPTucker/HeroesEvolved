package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.intro.Assailant;
import com.jayptucker.heroesevolved.intro.AwakeningScene;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * How Overgrowth wakes: they are down in the ash with something standing over them. Between the fingers of one hand a
 * single shoot comes up, and curls round one of them. Then all of it goes green at once.
 */
public final class OvergrowthWakes implements AwakeningScene {
    /** When the shoot is there, and when the green has hold of whoever it threw. */
    public static final int SHOOTS = 9;
    private static final int HOLDS = 15, HELD = 100;
    public static final int RELEASES = 44;
    private final Map<UUID, Assailant> foes = new HashMap<>();

    /** Ground to grow out of, under them or not far down, and no water over it. */
    @Override public boolean can(ServerPlayer owner, LivingEntity ward) {
        if (owner.isInWater() || owner.isInLava()) return false;
        var level = owner.serverLevel();
        var at = owner.blockPosition().mutable();
        for (int i = 0; i < 4; i++, at.move(0, -1, 0)) if (level.getBlockState(at).isFaceSturdy(level, at, net.minecraft.core.Direction.UP)) return true;
        return false;
    }
    @Override public String needs() { return "awakening.heroesevolved.needs_ground"; }

    @Override public void begin(Who who) { foes.put(who.owner().getUUID(), Assailant.of(who, 14)); }
    @Override public void charge(Who who, int age) {
        ServerPlayer p = who.owner();
        Assailant foe = foes.get(p.getUUID());
        // It stands over them, and what it means to do never comes down.
        if (foe != null) foe.comes(p, who.saved(), age, OvergrowthMotion.AWAKENED + 2);
        if (age == SHOOTS) show(p, Piece.OG_SHOOT, p.position(), p.position().add(who.facing()), 1, p);
        if (age == SHOOTS + 2) sound(p, p.position(), SoundEvents.GRASS_BREAK, .8F, 1.6F);
        if (age == SHOOTS + 13) sound(p, p.position(), SoundEvents.VINE_STEP, 1, 1.4F);
    }
    @Override public void release(Who who) {
        ServerPlayer p = who.owner();
        Bark.BARK.fill(p);
        greens(p, p.position());
        if (who.ally() && who.ward().distanceTo(p) > 4) greens(p, who.ward().position());
    }
    @Override public void after(Who who, int tick) {
        if (tick != HOLDS || !who.danger()) return;
        for (LivingEntity t : who.threats(11)) if (Casts.foe(who.owner(), t)) Captives.hold(who.owner(), t, Captives.How.ROOTED, HELD);
    }
    @Override public void over(ServerPlayer p, boolean whole) { foes.remove(p.getUUID()); }

    /** Down where the hand is, and in close: it is a very small thing, held up to their face. */
    @Override public Ultimates.Cam charging(Who who, int ticks) {
        double right = hand(who), by = side(who);
        // (Well round to the side: whoever threw the blow stands a step and a half straight ahead of them.)
        return Ultimates.Cam.of(who.frame(), who.facing()).key(0, 2.7, 2 * by, .9, .2, 0, .9).key(SHOOTS + 2, 1.7, right + 1.3 * by, 1.1, .75, right, 1.1).key(ticks, 1.55, right + 1.05 * by, 1.12, .8, right, 1.14);
    }
    private static double hand(Who who) { return who.owner().getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? .1 : -.1; }
    /** From the side the hand isn't on, unless that is the crowded one: from its own side the arm is across their face. */
    private static double side(Who who) { return -Math.signum(hand(who)) * who.side(); }
    /**
     * Back from the hand to just inside the ring as it comes up all round them, then up over the edge of it to see what
     * it has hold of: up first, or the lens goes through the leaves. (The usual wide shot was so far off that they and
     * the ring were a wreath on a lawn.) For somebody else, a way off, it is over their own shoulder, to where it comes up.
     */
    @Override public Ultimates.Cam releasing(Who who, int hold) {
        if (who.ally() && who.ward().distanceTo(who.owner()) > 4) {
            Vec3 at = who.owner().position(), way = who.ward().position().subtract(at).multiply(1, 0, 1).normalize();
            Vec3 aside = new Vec3(-way.z, 0, way.x).scale(side(who));
            return Ultimates.Cam.of(who.frame(), who.facing()).key(0, at.add(way.scale(1.8)).add(aside.scale(.9)).add(0, 1.12, 0), at.add(0, 1.14, 0))
                    .key(5, at.add(way.scale(.2)).add(aside.scale(2.6)).add(0, 1.7, 0), at.add(way.scale(3)).add(0, 1.2, 0))
                    // (Outside what comes up round their own feet a second later.)
                    .key(12, at.subtract(way.scale(3.9)).add(aside.scale(1.7)).add(0, 2.2, 0), at.add(way.scale(6)).add(0, .9, 0))
                    .key(Math.max(28, hold), at.subtract(way.scale(4.7)).add(aside.scale(2.3)).add(0, 2.8, 0), at.add(way.scale(6)).add(0, .7, 0));
        }
        double right = hand(who), by = side(who);
        return Ultimates.Cam.of(who.frame(), who.facing()).key(0, 1.55, right + 1.05 * by, 1.12, .8, right, 1.14).key(8, 2.8, 1.8 * by, .9, 0, 0, 1.35)
                .key(16, 2.9, 2 * by, 1.3, 0, 0, 1.3).key(26, 3.2, 2.4 * by, 4, 0, 0, 1).key(Math.max(34, hold), 5, 3.8 * by, 4.9, 0, 0, .6);
    }
}
