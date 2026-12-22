package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/** The hidden technique Chalk Cloud: clap your empty hands while you are light on your feet, sneaking. */
final class ClapCloud {
    static final int BLIND = 60;
    static final double RADIUS = 4;
    private ClapCloud() {}

    static boolean clap(ServerPlayer p) {
        if (!Load.empty(p) || !Load.light(p) || !p.isShiftKeyDown() || HeavyweightNodes.clapped(p)) return false;
        Techniques.find(p, NewPowers.HEAVYWEIGHT, "chalk_cloud");
        pose(p, ArmPose.HEAVY_CLAP, 14);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age < 4) return true;
                show(p, Piece.HEAVY_CLAP, hands(p), hands(p).add(StyleHits.level(p)), RADIUS, null, 0);
                sound(p, p.getEyePosition(), cue(PowerCue.STRIKE), 1.4F, 1.5F);
                for (LivingEntity t : foes(p, p.getEyePosition(), RADIUS + .5)) Captives.hold(p, t, Captives.How.BLIND, BLIND);
                return false;
            }
        });
        return true;
    }
}
