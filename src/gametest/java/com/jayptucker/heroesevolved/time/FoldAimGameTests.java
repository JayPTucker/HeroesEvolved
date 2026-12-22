package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Fold Space at a ledge overhead (time/FoldAim; the user, December 21, 2026): a crosshair near the lip of a tower like
 * the End's lands you on top of it, whether it is a little over or a little under, and one well clear of it still folds
 * into the open sky.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class FoldAimGameTests {
    /** A tower of this radius, its near face this far ahead of the player and its top this far over their feet. */
    private static final int RADIUS = 3, AHEAD = 12, HEIGHT = 13;

    /** A tower ahead of a traveller, high over the test's own walls, and everything placed for it. */
    private static final class Tower {
        final ServerLevel level;
        final ServerPlayer p;
        final Vec3 home;
        final BlockPos foot;
        final List<BlockPos> placed = new ArrayList<>();
        Tower(GameTestHelper h, boolean caged) {
            level = h.getLevel();
            foot = h.absolutePos(new BlockPos(3, 60, 3));
            home = Vec3.atBottomCenterOf(foot);
            p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "fold-test")) {
                @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) { super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch); }
                @Override public void teleportTo(double x, double y, double z) { super.teleportTo(x, y, z); absMoveTo(x, y, z, getYRot(), getXRot()); }
            };
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
            PlayerProgressionService.setLevel(p, 5);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 14; z++) level.getChunk((foot.getX() >> 4) + x, (foot.getZ() >> 4) + z);
            put(foot.below(), Blocks.END_STONE.defaultBlockState());
            BlockPos centre = foot.offset(0, 0, AHEAD + RADIUS);
            for (int y = 0; y < HEIGHT; y++) for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++)
                if (x * x + z * z <= RADIUS * RADIUS + 1) put(centre.offset(x, y, z), Blocks.OBSIDIAN.defaultBlockState());
            if (caged) for (int y = 0; y <= 3; y++) for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++)
                if (Math.abs(x) == RADIUS || Math.abs(z) == RADIUS || y == 3) put(centre.offset(x, HEIGHT + y, z), Blocks.IRON_BARS.defaultBlockState());
        }
        private void put(BlockPos at, BlockState state) { level.setBlock(at, state, 3); placed.add(at); }
        /** Folds from the foot with the crosshair {@code over} blocks above the near lip of a top {@code top} over the feet; where it lands. */
        Vec3 fold(GameTestHelper h, double top, double over) {
            p.absMoveTo(home.x, home.y, home.z, 0, 0);
            Vec3 aim = new Vec3(home.x, home.y + top + over, foot.getZ() + AHEAD), to = aim.subtract(p.getEyePosition());
            float pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
            p.absMoveTo(home.x, home.y, home.z, 0, pitch); p.setYHeadRot(0);
            var action = ModAbilities.TIME_MANIPULATION.get().actions().get(AbilitySlot.PRIMARY);
            var context = new AbilityUseContext(p, ModAbilities.TIME_MANIPULATION_ID, 5, false);
            int cost = action.travelCost(context);
            h.assertTrue(action.activate(context) == AbilityActivationResult.SUCCESS, "A fold " + over + " over the lip goes somewhere");
            double far = p.position().distanceTo(home);
            h.assertTrue(cost <= far, "It costs what it folds (" + cost + " for " + far + " blocks)");
            return p.position();
        }
        void clear() {
            SpaceTimeService.forget(p);
            for (BlockPos at : placed) level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.fold.ledge", timeoutTicks = 200)
    public static void aFoldAimedNearALedgeLandsOnIt(GameTestHelper h) {
        Tower tower = new Tower(h, false);
        try {
            double top = tower.home.y + HEIGHT;
            for (double over : new double[]{.05, .4, 1, -.4, -1.5}) {
                Vec3 at = tower.fold(h, HEIGHT, over);
                h.assertTrue(Math.abs(at.y - top) < .01 && at.distanceTo(tower.home) < 30,
                        "Aimed " + over + " over the lip it lands on the tower (" + at.subtract(tower.home) + ")");
            }
            Vec3 sky = tower.fold(h, HEIGHT, 9);
            h.assertTrue(sky.y > top + 6, "Aimed well clear of it, it still folds into the open sky (" + sky.subtract(tower.home) + ")");
        } finally { tower.clear(); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "time.fold.cage", timeoutTicks = 200)
    public static void aCagedTowersRoofIsALedgeToo(GameTestHelper h) {
        Tower tower = new Tower(h, true);
        try {
            double roof = tower.home.y + HEIGHT + 4;
            for (double over : new double[]{.3, 1.2}) {
                Vec3 at = tower.fold(h, HEIGHT + 4, over);
                h.assertTrue(Math.abs(at.y - roof) < .01 && at.distanceTo(tower.home) < 34,
                        "Aimed " + over + " over its cage it lands on the bars (" + at.subtract(tower.home) + ")");
            }
        } finally { tower.clear(); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "time.fold.tolerance", timeoutTicks = 40)
    public static void aLedgesPullStaysSmall(GameTestHelper h) {
        h.assertTrue(FoldAim.tolerance(2) == FoldAim.LEAST && FoldAim.tolerance(300) == FoldAim.MOST, "Never under or past its bounds");
        h.assertTrue(FoldAim.tolerance(40) > 3 && FoldAim.tolerance(40) < 4, "About five degrees off the crosshair (" + FoldAim.tolerance(40) + ")");
        h.succeed();
    }
}
