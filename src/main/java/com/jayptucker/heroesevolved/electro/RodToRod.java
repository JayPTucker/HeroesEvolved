package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.electro.ElectroMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Rod to Rod (Level 20): any lightning rod they have stood beside is a station. At one, Ride the Lightning is held, the look
 * picks another out of those within {@link #FAR} blocks, and letting go is the journey. Friends holding on come too.
 */
final class RodToRod extends ElectroMoves.Busy {
    static final int LEVEL = 20, FAR = 500, KEPT = 24;
    private static final String KEY = "heroesevolved_rods";
    private BlockPos to;

    RodToRod(ServerPlayer p) { super(p); ElectroMoves.pose(p, ArmPose.ELECTRO_CALL, 200); }

    // ---- The rods they know, kept with the player through death

    private static CompoundTag store(ServerPlayer p) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!p.getPersistentData().contains(Player.PERSISTED_NBT_TAG)) p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        CompoundTag rods = kept.getCompound(KEY);
        if (!kept.contains(KEY)) kept.put(KEY, rods);
        return rods;
    }
    static List<BlockPos> known(ServerPlayer p) {
        List<BlockPos> out = new ArrayList<>();
        for (long at : store(p).getLongArray(p.level().dimension().location().toString())) out.add(BlockPos.of(at));
        return out;
    }
    /** The rod within a hand's reach, or null. */
    static BlockPos near(ServerPlayer p, int reach) {
        BlockPos at = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-reach, -1, -reach), at.offset(reach, 3, reach)))
            if (p.level().hasChunkAt(pos) && p.level().getBlockState(pos).getBlock() instanceof LightningRodBlock) return pos.immutable();
        return null;
    }
    static void remember(ServerPlayer p) {
        BlockPos rod = near(p, 1);
        if (rod == null) return;
        List<BlockPos> known = known(p);
        if (known.contains(rod)) return;
        known.add(rod);
        while (known.size() > KEPT) known.removeFirst();
        store(p).putLongArray(p.level().dimension().location().toString(), known.stream().mapToLong(BlockPos::asLong).toArray());
        if (ElectroMoves.level(p) >= LEVEL) ElectroMoves.say(p, "electro.heroesevolved.rod_known");
    }
    static boolean atRod(ServerPlayer p) { return ElectroMoves.level(p) >= LEVEL && near(p, 2) != null && known(p).size() > 1; }

    // ----

    @Override protected boolean tick() {
        if (near(p, 3) == null) return false;
        if (age % 4 == 1) {
            Vec3 look = StyleHits.level(p);
            BlockPos here = near(p, 3);
            to = known(p).stream().filter(at -> !at.equals(here) && at.distSqr(p.blockPosition()) <= (double) FAR * FAR && at.distSqr(p.blockPosition()) > 36)
                    .max(java.util.Comparator.comparingDouble(at -> Vec3.atCenterOf(at).subtract(p.position()).multiply(1, 0, 1).normalize().dot(look))).orElse(null);
            if (to == null) ElectroMoves.say(p, "electro.heroesevolved.no_rods");
            else ElectroMoves.say(p, "electro.heroesevolved.rod_ahead", (int) Math.sqrt(to.distSqr(p.blockPosition())), to.getX(), to.getZ());
            ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ARC.get(), .4F, 1 + age / 120F);
        }
        if (Press.held(p, Move.RIDE.key) && age < 200) return true;
        if (to != null) go(to);
        return false;
    }

    private void go(BlockPos rod) {
        ServerLevel level = p.serverLevel();
        level.getChunk(rod);
        if (!(level.getBlockState(rod).getBlock() instanceof LightningRodBlock)) {
            List<BlockPos> known = known(p);
            known.remove(rod);
            store(p).putLongArray(level.dimension().location().toString(), known.stream().mapToLong(BlockPos::asLong).toArray());
            ElectroMoves.say(p, "electro.heroesevolved.rod_gone");
            return;
        }
        Vec3 out = null;
        search:
        for (int down = 0; down < 8; down++) for (Vec3 near : Riding.beside(rod.below(down))) if (SpeedService.safe(p, near) && !level.noCollision(p, p.getBoundingBox().move(near.subtract(p.position())).move(0, -.6, 0))) { out = near; break search; }
        if (out == null) { ElectroMoves.say(p, "electro.heroesevolved.no_room"); return; }
        List<LivingEntity> along = Casts.friends(p, p.position(), 2.5, false);
        Vec3 from = p.position();
        ElectroService.skyBolt(p, from, 28, 1, 0);
        ElectroService.thunder(level, from, .8F);
        for (LivingEntity friend : along) { friend.teleportTo(out.x, out.y, out.z); friend.resetFallDistance(); }
        StyleHits.blink(p, out);
        StyleMotion.cushion(p, 60);
        ElectroService.skyBolt(p, out, 28, 1, 0);
        ElectroService.thunder(level, out, .8F);
        ElectroMoves.pose(p, ArmPose.ELECTRO_RIDE, 12);
        ElectroMoves.show(p, Piece.ELECTRO_PULSE, out, out, 3, null);
    }
    @Override protected void end() { if (to == null) ElectroMoves.unpose(p); }
}
