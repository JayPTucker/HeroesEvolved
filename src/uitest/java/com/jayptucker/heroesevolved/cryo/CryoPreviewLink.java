package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What the previews need of Cryokinesis's own package: a clean floor each time, and things already in the ice. */
public final class CryoPreviewLink {
    private CryoPreviewLink() {}

    public static void reset(ServerPlayer p) {
        CryoMoves.forget(p);
        CryoService.stopAll(p);
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        for (int x = -16; x <= 16; x++) for (int z = -12; z <= 24; z++) for (int y = 0; y <= 9; y++) {
            BlockPos q = at.offset(x, y, z);
            if (!level.getBlockState(q).isAir()) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
        }
    }
    /** An arrow, stopped at {@code at} and pointing along {@code way}. */
    public static void arrow(ServerPlayer p, Vec3 at, Vec3 way) {
        Arrow a = new Arrow(p.serverLevel(), at.x, at.y, at.z, new ItemStack(Items.ARROW), null);
        a.setDeltaMovement(way.normalize().scale(1.6));
        p.serverLevel().addFreshEntity(a);
        Stills.thing(p, a);
    }
    /** An arrow on its way at them. */
    public static void shoot(ServerPlayer p, LivingEntity by, Vec3 from) {
        Arrow a = new Arrow(p.serverLevel(), from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        a.setOwner(by);
        a.setDeltaMovement(p.getEyePosition().subtract(from).normalize().scale(1.2));
        p.serverLevel().addFreshEntity(a);
    }
    public static void swing(ServerPlayer p, LivingEntity by, float worth) { Stills.blow(p, p, by, worth); }
    public static void stop(ServerPlayer p, LivingEntity t) { Stills.foe(p, t); }
    public static void turn(ServerPlayer p, Vec3 to) { for (Still s : Stills.of(p)) Stills.turn(s, to.subtract(s.middle())); }
    public static void speed(ServerPlayer p) { Stills.speed(p, CryoMoves.forward(p), 1.6); }
    public static void crack(ServerPlayer p) { for (Still s : Stills.of(p)) Stills.crack(s, 1); }
    public static void calm(ServerPlayer p) { if (!Bands.BANDS.surging(p)) Bands.BANDS.surge(p, true); }
    public static void moving(ServerPlayer p, Vec3 v) { p.setKnownMovement(v); }
    public static boolean press(ServerPlayer p, CryoMoves.Move move, Press how) { Press.down(p, move.key); return CryoMoves.press(p, move, how); }
    public static boolean lance(ServerPlayer p) { return CryoNodes.activate(p, CryoNodes.LANCE, 5, false); }
    public static void release(ServerPlayer p, CryoMoves.Move move) { CryoMoves.release(p, move); }
}
