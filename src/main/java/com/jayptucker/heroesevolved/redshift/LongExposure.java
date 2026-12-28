package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Long Exposure, the first signature: a shutter opens round them and nobody can follow. What everyone in it sees is a
 * photograph: them, sharp and in their own colours, at every foe at once, each caught in a different blow. They walk out
 * of the edge of the picture; the shutter closes, and every blow lands.
 */
public final class LongExposure extends Signatures.Run {
    public static final String MECHANIC = "long_exposure";
    private static final int MOST = 14;
    /** One photograph: whose, where it was taken, which way its blow goes. */
    private record Shot(LivingEntity foe, Vec3 at, Vec3 way, int taken) {}
    private final List<Shot> shots = new ArrayList<>();
    private final Vec3 centre;

    private LongExposure(ServerPlayer p, int tier) { super(p, tier); centre = p.position(); }

    public static boolean canUse(ServerPlayer p) { return NewPowers.wields(p, NewPowers.REDSHIFT) && !IMAGES.spent(p) && Casts.running(p, Horizon.class) == null; }

    public static boolean activate(ServerPlayer p, int tier) {
        LongExposure run = new LongExposure(p, tier);
        if (!Signatures.start(MECHANIC, run)) return false;
        run.begin();
        return true;
    }

    private void begin() {
        Casts.stop(player, Pass.class);
        List<LivingEntity> foes = StyleHits.foes(player, centre.add(0, 1, 0), EXPOSURE);
        foes = foes.stream().sorted(Comparator.comparingDouble(t -> t.distanceToSqr(player))).limit(MOST).toList();
        pose(player, ArmPose.RS_EXPOSE, EXPOSE + 6);
        flag(player, EXPOSED, true);
        flag(player, UNSEEN, true);
        show(player, Piece.RS_EXPOSURE, centre, centre.add(StyleHits.level(player)), EXPOSURE, player, SHUTTER);
        sound(player, centre, RedshiftSounds.SHUTTER, 1.4F, .8F);
        for (int i = 0; i < foes.size(); i++) {
            LivingEntity t = foes.get(i);
            // Every one from another side of its foe, so no two photographs are the same.
            double a = i * 2.4 + 1;
            Vec3 way = new Vec3(Math.cos(a), 0, Math.sin(a));
            int taken = EXPOSE + 2 + i * 2;
            shots.add(new Shot(t, t.position(), way, taken));
            show(player, Piece.RS_PHOTO, t.position(), t.position().add(way), Math.clamp(t.getBbWidth(), .5, 2.5), player, i | taken << 4 | SHUTTER << 12);
        }
        LateLight.turn(player);
    }

    @Override protected boolean tick() {
        StyleMotion.evade(player, 3);
        for (Shot s : shots) {
            if (!s.foe.isAlive()) continue;
            if (age == s.taken) {
                sound(player, s.at, RedshiftSounds.SHUTTER, .5F, 1.6F);
                Captives.hold(player, s.foe, Captives.How.HELD, SHUTTER - age + 2);
            }
        }
        if (age % 6 == 0) LateLight.turn(player);
        if (age < SHUTTER) return true;
        close();
        return false;
    }

    private void close() {
        done();
        sound(player, centre, RedshiftSounds.SHUTTER, 1.6F, .6F);
        sound(player, centre, RedshiftSounds.FRONT, 1.2F, .9F);
        shake(player, centre, 28, .6F, 10);
        pose(player, ArmPose.RS_STOP, 12);
        for (Shot s : shots) {
            LivingEntity t = s.foe;
            // A boss that has walked out of its own picture isn't in it.
            if (!t.isAlive() || t.position().distanceToSqr(s.at) > 16 + t.getBbWidth() * t.getBbWidth()) continue;
            Captives.free(t);
            strike(player, t, 7 + 1.7 * tier, Casts.centre(t).subtract(s.way));
            RedshiftNodes.arrived(player, t, Arrival.Kind.ALL);
            Casts.hurl(player, t, s.way.scale(1.1).add(0, .35, 0), 5);
            counted(player);
        }
    }
    private void done() { flag(player, EXPOSED, false); flag(player, UNSEEN, false); }
    @Override protected void cancel() { done(); for (Shot s : shots) if (s.foe.isAlive()) Captives.free(s.foe, player); }
}
