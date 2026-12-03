package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.effects.CameraClearance;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The scripted cameras' one rule for staying out of blocks ({@link CameraClearance}; Trello, November 2026: Ultimate
 * shots ended up inside walls). Built in a small arena of stone: a wall to look past, a buried point, a deep one.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CameraClearanceGameTests {
    @GameTest(template = "rewind_empty", batch = "camera.clearance")
    public static void scriptedCamerasStayOutOfBlocks(GameTestHelper h) {
        var level = h.getLevel();
        // A wall across x = 5, four high.
        for (int y = 2; y <= 5; y++) for (int z = 0; z <= 6; z++) h.setBlock(new BlockPos(5, y, z), Blocks.STONE);
        // One block on the floor at (1, 2, 8), and a column six high at (8, 2..7, 8).
        h.setBlock(new BlockPos(1, 2, 8), Blocks.STONE);
        for (int y = 2; y <= 7; y++) h.setBlock(new BlockPos(8, y, 8), Blocks.STONE);
        var viewer = EntityType.ARMOR_STAND.create(level);
        viewer.moveTo(h.absoluteVec(new Vec3(2.5, 2, 3.5)));
        level.addFreshEntity(viewer);
        try {
            Vec3 anchor = h.absoluteVec(new Vec3(2.5, 3.5, 3.5));
            Vec3 open = h.absoluteVec(new Vec3(3.5, 4, 1.5));
            h.assertTrue(CameraClearance.eye(level, anchor, open, viewer).distanceTo(open) < 1e-6,
                    "With nothing in the way the eye stands where it was asked to");

            Vec3 behind = h.absoluteVec(new Vec3(9.5, 3.5, 3.5));
            Vec3 eye = CameraClearance.eye(level, anchor, behind, viewer);
            double face = h.absoluteVec(new Vec3(5, 0, 0)).x;
            h.assertTrue(eye != null && eye.x <= face - CameraClearance.SKIN && CameraClearance.clear(level, eye),
                    "An eye asked to stand behind a wall stops in front of it, clear of it (" + eye + ", wall at " + face + ")");

            Vec3 grazing = h.absoluteVec(new Vec3(4.97, 3.5, 5.5));
            Vec3 near = CameraClearance.eye(level, anchor, grazing, viewer);
            h.assertTrue(near != null && CameraClearance.clear(level, near),
                    "An eye asked to stand against the wall's face is stepped back off it (" + near + ")");

            Vec3 buried = h.absoluteVec(new Vec3(1.5, 2.5, 8.5));
            Vec3 lifted = CameraClearance.eye(level, buried, buried.add(0, 2, -3), viewer);
            h.assertTrue(lifted != null && CameraClearance.clear(level, lifted),
                    "A shot aimed at a point inside a block looks from just above it instead");

            Vec3 deep = h.absoluteVec(new Vec3(8.5, 2.5, 8.5));
            h.assertTrue(CameraClearance.eye(level, deep, deep.add(0, 0, -4), viewer) == null,
                    "A point buried deeper than it can be lifted out of gives no shot (the ordinary view takes over)");
            h.succeed();
        } finally {
            viewer.discard();
        }
    }
}
