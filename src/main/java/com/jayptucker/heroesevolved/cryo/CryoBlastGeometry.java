package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Aim and palm anchors shared by the ice blast and its renderer. */
public final class CryoBlastGeometry {
    public static final double REACH = ProjectileRanges.ICE_STREAM;
    public static final double ARM_REACH = .68;
    static final double AIM_PADDING = .24;

    private CryoBlastGeometry() {}

    public static Vec3 palm(Player player, float partial, int side) {
        return shoulder(player, partial, side).add(player.getViewVector(partial).scale(ARM_REACH));
    }

    public static Vec3 shoulder(Player player, float partial, int side) {
        return BodyAnchors.shoulder(player, partial, side > 0);
    }
}
