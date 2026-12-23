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

    /** Down where the hand is, and in close: it is a very small thing. */
    @Override public Ultimates.Cam charging(Who who, int ticks) {
        double right = who.owner().getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? .16 : -.16;
        return Ultimates.Cam.of(who.frame(), who.facing()).key(0, 2.7, 1.7, .9, .1, 0, .9).key(SHOOTS + 2, 1.55, right + .75, 1.15, .42, right, 1.05).key(ticks, 1.35, right + .55, 1.2, .42, right, 1.12);
    }
}
