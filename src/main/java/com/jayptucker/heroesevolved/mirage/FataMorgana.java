package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/**
 * Fata Morgana, the second signature: the place you're standing in hangs over your foes the wrong way up, roofs and all.
 * They can't help looking. It has no shadow, so there's nothing to fear. Then you clap, and there is one, and a second
 * later all of it comes down. Walking out from under the shadow beats it. No block has moved.
 */
public final class FataMorgana extends Signatures.Run {
    public static final String MECHANIC = "fata_morgana";
    private final Lie lie;

    private FataMorgana(ServerPlayer p, int tier) {
        super(p, tier);
        LivingEntity foe = aimed(p, 34);
        Vec3 at = foe != null ? ground(level, foe.position(), 1, 12, foe.getY()) : spot(p, 34);
        lie = new Lie(p, Shape.TOWN, at, p.getYRot());
        // What hangs there is what stands round whoever told it.
        lie.way = p.position().subtract(at);
        lie.life = TOWN_MOST + 60;
    }

    public static boolean canUse(ServerPlayer p) { return MirageService.wields(p) && !Shimmers.SHIMMERS.spent(p); }
    public static boolean activate(ServerPlayer p, int tier) {
        FataMorgana run = new FataMorgana(p, tier);
        if (!Belief.open(p.level(), run.lie.at.add(0, 1, 0))) { say(p, "mirage.heroesevolved.no_sky"); return false; }
        if (!Signatures.start(MECHANIC, run)) return false;
        Lies.tellFree(p, run.lie);
        pose(p, ArmPose.MIRAGE_FATA, 40);
        sound(p, run.lie.at, SoundEvents.BEACON_ACTIVATE, 1.8F, .5F); sound(p, run.lie.at, SoundEvents.BELL_RESONATE, 1.4F, .6F);
        return true;
    }

    @Override protected boolean tick() {
        if (lie.ended()) return false;
        if (!lie.isTrue()) {
            // They look up. Nobody has ever seen a town do that.
            if (age < TOWN_LOOKS || lie.watchers.size() > 0 && age < TOWN_MOST) for (LivingEntity t : lie.watchers) if (t instanceof Mob mob && !Casts.boss(t) && flat(t.position(), lie.at) < TOWN_WIDE + 3 && age < TOWN_LOOKS + 60) {
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(lie.at.x, lie.at.y + TOWN_HIGH, lie.at.z, 20, 60);
                if (mob.onGround()) StyleMotion.push(mob, mob.getDeltaMovement().multiply(.3, 1, .3));
            }
            if (age % 40 == 20) sound(player, lie.at.add(0, TOWN_HIGH, 0), SoundEvents.BELL_BLOCK, 1.2F, .5F);
            if (age >= TOWN_MOST) clap();
        }
        return true;
    }
    @Override protected boolean press() { if (age < 20 || lie.isTrue()) return false; clap(); return true; }
    private void clap() {
        lie.belief = Math.max(1, lie.belief);
        ComeTrue.hands(player, ArmPose.MIRAGE_CLAP, 16);
        sound(player, lie.at, SoundEvents.WARDEN_EMERGE, 1.6F, .6F);
        lie.clap();
    }
    @Override protected void cancel() { lie.end(LiePayload.FADED); }

    /** It comes down, all of it, on whoever is still under the shadow. */
    static List<LivingEntity> falls(Lie l, double worth) {
        ServerPlayer p = l.p;
        List<LivingEntity> hit = StyleHits.foes(p, l.at, TOWN_WIDE + 1).stream().filter(t -> flat(t.position(), l.at) < TOWN_WIDE + t.getBbWidth() * .5 && Math.abs(t.getY() - l.at.y) < 8).toList();
        for (LivingEntity t : hit) { Truths.bite(l, t, worth, false); Balance.duck(p, t, 40); }
        sound(p, l.at, SoundEvents.GENERIC_EXPLODE.value(), 2, .45F); sound(p, l.at, SoundEvents.WARDEN_ATTACK_IMPACT, 2, .4F); sound(p, l.at, SoundEvents.BELL_BLOCK, 2, .4F); sound(p, l.at, SoundEvents.WOOD_BREAK, 2, .5F);
        shake(p, l.at, 48, 1.1F, 22);
        return hit;
    }
}
