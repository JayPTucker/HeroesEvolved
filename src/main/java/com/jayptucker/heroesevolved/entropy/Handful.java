package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/**
 * Handful, the second signature: the print of an open hand as long as a house, filling from the heel to the fingertips.
 * It sinks and everything under it is old at once; the fist closes and all of it gives way. Between the fingers is safe.
 */
public final class Handful extends Signatures.Run {
    public static final String MECHANIC = "handful";
    private final Vec3 centre, way, side;
    private final Set<UUID> under = new HashSet<>();
    private int fist = HANDFUL_SINK + HANDFUL_HOLD;

    private Handful(ServerPlayer p, int tier) {
        super(p, tier);
        way = StyleHits.level(p);
        side = StyleHits.right(way);
        centre = StyleOps.ground(p.serverLevel(), p.position().add(way.scale(HANDFUL_FAR)).add(0, 2, 0));
    }
    public static boolean canUse(ServerPlayer p) { return NewPowers.wields(p, NewPowers.ENTROPY); }
    public static boolean activate(ServerPlayer p, int tier) {
        Handful run = new Handful(p, tier);
        if (!Signatures.start(MECHANIC, run)) return false;
        Dust.stir(p);
        pose(p, ArmPose.ENT_OPEN_HAND, 14);
        show(p, Piece.ENT_HANDFUL, run.centre, run.centre.add(run.way), HANDFUL, p, tier);
        sound(p, run.centre, SoundEvents.SCULK_BLOCK_SPREAD, 2, .5F);
        return true;
    }

    /** Whether a spot is under the hand, and not between two of its fingers. */
    boolean covers(Vec3 at) {
        Vec3 off = at.subtract(centre);
        return Math.abs(off.y) < 4.5 && EntropyGeometry.hand(off.dot(side) / HANDFUL, off.dot(way) / HANDFUL, .03) >= 0;
    }

    @Override protected boolean tick() {
        if (age % 10 == 0 && age < fist) pose(player, ArmPose.ENT_OPEN_HAND, 14);
        if (age < HANDFUL_FILL && age % 6 == 0) sound(player, centre, SoundEvents.ROOTED_DIRT_STEP, 1.4F, .5F + age * .02F);
        if (age == HANDFUL_FILL) sound(player, centre, SoundEvents.GRAVEL_FALL, 1.4F, .7F);
        if (age == HANDFUL_SINK) sink();
        if (age > HANDFUL_SINK && age < fist) for (LivingEntity t : StyleHits.foes(player, centre.add(0, 1, 0), HANDFUL * 2.2)) if (under.contains(t.getUUID())) Places.linger(t, 20);
        if (age == fist) { pose(player, ArmPose.ENT_FIST, 18); sound(player, player.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, .5F); }
        if (age == fist + HANDFUL_FIST) close();
        return age < fist + HANDFUL_FIST + 12;
    }
    private void sink() {
        sound(player, centre, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4F, .5F);
        sound(player, centre, SoundEvents.GRAVEL_FALL, 2, .5F);
        shake(player, centre, 26, .6F, 14);
        Map<BlockPos, Integer> cells = new HashMap<>();
        int far = (int) Math.ceil(HANDFUL * 2.1);
        for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
            Vec3 off = new Vec3(x, 0, z);
            if (EntropyGeometry.hand(off.dot(side) / HANDFUL, off.dot(way) / HANDFUL, .01) < 0) continue;
            BlockPos top = surface(level, (int) Math.floor(centre.x + x), centre.y, (int) Math.floor(centre.z + z), 4, 5);
            if (top != null) cells.put(top, player.getRandom().nextInt(4));
        }
        Surfaces.lay(player, centre, cells, HANDFUL_HOLD + 160);
        for (LivingEntity t : StyleHits.foes(player, centre.add(0, 1, 0), HANDFUL * 2.2)) if (covers(t.position()) && Places.ages(player, t)) {
            under.add(t.getUUID());
            Places.wither(player, t);
            StyleHits.hurt(player, t, (float) damage(player, 3 + tier * .4));
            if (!Casts.boss(t)) Captives.hold(player, t, Captives.How.ROOTED, 30);
        }
    }
    private void close() {
        shake(player, centre, 28, .8F, 16);
        sound(player, centre, SoundEvents.GENERIC_EXPLODE.value(), .7F, .5F);
        sound(player, centre, SoundEvents.SAND_BREAK, 2, .5F);
        for (LivingEntity t : StyleHits.foes(player, centre.add(0, 1, 0), HANDFUL * 3)) if (under.contains(t.getUUID())) {
            Places.breaks(player, t, 15, .7 + .04 * tier);
            Casts.move(t, centre.subtract(t.position()).multiply(1, 0, 1).scale(.1).add(0, .36, 0));
        }
    }
    /** The key again: the fist closes now. */
    @Override protected boolean press() { if (age <= HANDFUL_SINK + 4 || age >= fist) return false; fist = age + 1; return true; }
    @Override protected void cancel() { ArmPosePayload.clearIf(player, ArmPose.ENT_OPEN_HAND); }
}
