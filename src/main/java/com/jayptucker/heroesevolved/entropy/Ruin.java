package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;

/** A knock from another power's hand, given to what an Entropy friend has made old: never to anything sound. */
public final class Ruin {
    private Ruin() {}

    /** Everything old of {@code owner}'s within {@code radius} of {@code at} gives way, and {@code by} is who knocked. How much did. */
    public static int knock(ServerPlayer owner, @Nullable LivingEntity by, Vec3 at, double radius) {
        int n = 0;
        for (Places.Body b : Places.by(owner)) if (b.body.level() == owner.level() && b.body.isAlive() && Casts.centre(b.body).distanceTo(at) < radius + b.body.getBbWidth() * .5) n += Places.breaks(by, b.body, 15, .8);
        List<BlockPos> cells = nearest(Surfaces.oldNear(owner, at, radius), at, 40);
        if (!cells.isEmpty()) n += Surfaces.crumble(owner, at, cells, 4, WALL_BACK, com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind.FALL);
        return n;
    }
    static List<BlockPos> nearest(List<BlockPos> cells, Vec3 at, int most) {
        List<BlockPos> out = new ArrayList<>(new java.util.LinkedHashSet<>(cells));
        out.sort(Comparator.comparingDouble(c -> Vec3.atCenterOf(c).distanceToSqr(at)));
        return out.size() > most ? new ArrayList<>(out.subList(0, most)) : out;
    }
    /** A blow of a friend's own: what is old on {@code t} goes with it. */
    public static void blow(ServerPlayer by, LivingEntity t) {
        Places.Body b = Places.of(t);
        if (b != null && b.owner != null && b.owner != by && Places.ready(t) && Allies.allied(b.owner, by)) Places.breaks(by, t, 15, 1);
    }
}
