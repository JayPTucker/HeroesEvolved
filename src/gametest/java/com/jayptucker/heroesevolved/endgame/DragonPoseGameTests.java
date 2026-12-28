package com.jayptucker.heroesevolved.endgame;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What the Living Seal's body is drawn with (endgame/DragonPose), as far as it is only numbers. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class DragonPoseGameTests {
    /** A frame asks for the pose over and over, for its own moment and for the start of its tick: that is still one frame's time. */
    @GameTest(template = "rewind_empty")
    public static void theDragonsEasesCountEachMomentOnce(GameTestHelper helper) {
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(helper.getLevel());
        float sum = DragonPose.passed(dragon, 100);
        for (int tick = 100; tick < 120; tick++) for (int frame = 0; frame < 4; frame++) for (int ask = 0; ask < 6; ask++) {
            sum += DragonPose.passed(dragon, tick + frame / 4F);
            sum += DragonPose.passed(dragon, tick);
        }
        helper.assertTrue(Math.abs(sum - 19.75F) < .01F, "19.75 ticks went by, and its eases were told " + sum);
        // Another Dragon, younger than the last: its own time, from now.
        EnderDragon next = EntityType.ENDER_DRAGON.create(helper.getLevel());
        helper.assertTrue(DragonPose.passed(next, 3) == 0 && DragonPose.passed(next, 5) == 2, "the next Dragon's eases go by the last one's age");
        helper.succeed();
    }

    /** On the ground it never beats its wings by itself, whatever it is doing; in the air it does. */
    @GameTest(template = "rewind_empty")
    public static void theDragonStandsStillOnTheGround(GameTestHelper helper) {
        for (float hold : new float[]{0, .4F, 1}) {
            DragonPose pose = DragonPose.p();
            pose.still = 1;
            pose.hold = hold;
            DragonPose.rest(pose);
            helper.assertTrue(pose.hold == 1 && pose.calm == 1, "standing, its wings are held " + pose.hold + " and its wingbeat stilled " + pose.calm + " (its pose held them " + hold + ")");
        }
        DragonPose flying = DragonPose.p();
        DragonPose.rest(flying);
        helper.assertTrue(flying.hold == 0 && flying.calm == 0, "it has stopped beating its wings in the air");
        helper.succeed();
    }
}
