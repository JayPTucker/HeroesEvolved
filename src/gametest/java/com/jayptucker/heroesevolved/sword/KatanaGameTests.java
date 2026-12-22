package com.jayptucker.heroesevolved.sword;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.absorption.AbsorptionGameTests;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.item.HiroSwordItem;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.motion.BodyRig;
import com.jayptucker.heroesevolved.motion.Gestures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** Hiro's sword: the stamina it lends, who wears its sheath, the order of its cuts, and the motion's own promises. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class KatanaGameTests {
    private static final List<ArmPose> CUTS = List.of(ArmPose.KATANA_KESA, ArmPose.KATANA_KIRIAGE, ArmPose.KATANA_YOKO,
            ArmPose.KATANA_KARATAKE, ArmPose.KATANA_TSUKI);

    private static ItemStack sword() { return new ItemStack(ModItems.HIRO_SWORD.get()); }

    @GameTest(template = "rewind_empty", batch = "relics.katana", timeoutTicks = 60)
    public static void hirosSwordLendsASpaceTimeHolderAHundredStamina(GameTestHelper h) {
        ServerPlayer hiro = AbsorptionGameTests.hero(h, "katana-hiro", ModAbilities.TIME_MANIPULATION_ID, 5, 0);
        ServerPlayer other = AbsorptionGameTests.hero(h, "katana-other", ModAbilities.PYROKINESIS_ID, 5, 2);
        try {
            int own = PlayerEnergyService.getMaximumEnergy(hiro), others = PlayerEnergyService.getMaximumEnergy(other);
            hiro.getInventory().setItem(5, sword());
            h.assertTrue(PlayerEnergyService.getMaximumEnergy(hiro) == own, "On the back it lends nothing");
            hiro.getInventory().setItem(5, ItemStack.EMPTY);
            hiro.setItemInHand(InteractionHand.MAIN_HAND, sword());
            h.assertTrue(HiroSwordItem.STAMINA == 100 && PlayerEnergyService.getMaximumEnergy(hiro) == own + 100,
                    "In hand, a hundred more: " + own + " to " + PlayerEnergyService.getMaximumEnergy(hiro));
            hiro.setItemInHand(InteractionHand.OFF_HAND, sword());
            h.assertTrue(PlayerEnergyService.getMaximumEnergy(hiro) == own + 100, "Never twice");
            hiro.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
            h.assertTrue(PlayerEnergyService.getMaximumEnergy(hiro) == own + 100, "The other hand holds it as well");
            hiro.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            h.assertTrue(PlayerEnergyService.getMaximumEnergy(hiro) == own, "Put away, the bar is their own again");
            hiro.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()));
            h.assertTrue(PlayerEnergyService.getMaximumEnergy(hiro) == own, "The broken hilt lends nothing");
            other.setItemInHand(InteractionHand.MAIN_HAND, sword());
            h.assertTrue(PlayerEnergyService.getMaximumEnergy(other) == others, "Nor does the sword to anyone else's power");
        } finally {
            PowerOwnershipTestSupport.release(hiro);
            PowerOwnershipTestSupport.release(other);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "relics.katana", timeoutTicks = 60)
    public static void theSheathIsWornByWhoeverHasTheSword(GameTestHelper h) {
        ServerPlayer p = AbsorptionGameTests.player(h, "katana-worn");
        Katana.look(p);
        h.assertFalse(Katana.worn(p), "Without it, no sheath");
        p.getInventory().setItem(20, sword());
        Katana.look(p);
        h.assertTrue(Katana.worn(p) && !Katana.drawn(p), "Deep in the pack it is on their back");
        p.getInventory().setItem(20, ItemStack.EMPTY);
        p.containerMenu.setCarried(sword());
        Katana.look(p);
        h.assertTrue(Katana.worn(p), "Moved about in a menu, it stays there");
        p.containerMenu.setCarried(ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.MAIN_HAND, sword());
        Katana.look(p);
        h.assertTrue(Katana.worn(p) && Katana.drawn(p), "In hand, the sheath is still worn");
        Katana.show(p, ArmPose.KATANA_YOKO);
        h.assertTrue(ArmPosePayload.playing(p) == ArmPose.KATANA_YOKO, "A cut made is passed on");
        Katana.show(p, ArmPose.KATANA_KESA);
        h.assertTrue(ArmPosePayload.playing(p) == ArmPose.KATANA_YOKO, "Another in the same moment isn't");
        Katana.show(p, ArmPose.TWO_HANDS);
        h.assertTrue(ArmPosePayload.playing(p) == ArmPose.KATANA_YOKO, "Nor is a move that isn't the sword's");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()));
        Katana.look(p);
        h.assertFalse(Katana.worn(p), "Broken, there is nothing to sheathe");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "relics.katana", timeoutTicks = 20)
    public static void theCutsFollowOnFromEachOther(GameTestHelper h) {
        ArmPose cut = null;
        for (ArmPose want : List.of(ArmPose.KATANA_KESA, ArmPose.KATANA_KIRIAGE, ArmPose.KATANA_YOKO, ArmPose.KATANA_KARATAKE, ArmPose.KATANA_KESA)) {
            cut = Katana.next(cut, 11, false, false);
            h.assertTrue(cut == want, "Next is " + want + ", not " + cut);
        }
        h.assertTrue(Katana.next(ArmPose.KATANA_KESA, Katana.FOLLOWS + 1, false, false) == ArmPose.KATANA_KESA, "After a rest, from the top");
        h.assertTrue(Katana.next(ArmPose.KATANA_KESA, 11, true, false) == ArmPose.KATANA_TSUKI, "On the run, the thrust");
        h.assertTrue(Katana.next(ArmPose.KATANA_KESA, 11, true, true) == ArmPose.KATANA_KARATAKE, "Out of a jump, both hands down");
        h.assertTrue(Katana.FOLLOWS > 11 && KatanaMotion.CUT > 11, "A cut lasts past the sword's own recovery (11 ticks), so a chain never drops its guard");
        h.succeed();
    }

    /** The motion keeps what it promises: something moves by the first tick, the blade is through by the third, both hands agree. */
    @GameTest(template = "rewind_empty", batch = "relics.katana", timeoutTicks = 20)
    public static void theBladeGoesWhereTheMotionSays(GameTestHelper h) {
        for (ArmPose cut : CUTS) {
            Vector3f start = tip(cut, KatanaMotion.SWING, 1), end = tip(cut, KatanaMotion.THROUGH, 1);
            h.assertTrue(start.distance(end) > (cut == ArmPose.KATANA_TSUKI ? 14 : 28), cut + " covers ground: " + start.distance(end));
            float fastest = 0;
            for (float t = 0; t < KatanaMotion.CUT; t += .25F) {
                Vector3f a = tip(cut, t, 1), b = tip(cut, t, -1);
                h.assertTrue(Math.abs(a.x + b.x) < .01F && Math.abs(a.y - b.y) < .01F && Math.abs(a.z - b.z) < .01F, cut + " is the same left-handed at " + t);
                h.assertTrue(a.y < 26.5F, cut + " keeps its point out of the ground at " + t + ": " + a.y);
                float moved = a.distance(tip(cut, t + .25F, 1));
                if (t > fastest && moved > 9 && t > KatanaMotion.THROUGH + 1) h.fail(cut + " still swings at " + t);
            }
            h.assertTrue(Gestures.body(cut, 3) != BodyPose.NONE, cut + " moves the body");
        }
        // Sheathed is the same place drawn from and put back to, and the hand is on the grip at both ends of the way.
        for (float main : new float[] {1, -1}) {
            h.assertTrue(KatanaMotion.home(ArmPose.KATANA_DRAW, 0) == 1 && KatanaMotion.slid(ArmPose.KATANA_DRAW, 0) == 0
                    && KatanaMotion.home(ArmPose.KATANA_DRAW, KatanaMotion.CLEAR) == 0, "It starts in the sheath and ends in the hand");
            h.assertTrue(KatanaMotion.home(ArmPose.KATANA_SHEATHE, 0) == 0 && KatanaMotion.home(ArmPose.KATANA_SHEATHE, KatanaMotion.HOME) == 1
                    && KatanaMotion.slid(ArmPose.KATANA_SHEATHE, KatanaMotion.HOME) == 0, "and the other way round");
            Vector3f fist = hand(ArmPose.KATANA_DRAW, KatanaMotion.GRIP, main).transformPosition(new Vector3f(8, 3, 8));
            Vector3f grip = body(ArmPose.KATANA_DRAW, KatanaMotion.GRIP, main).mul(KatanaMotion.sheath(main, 0, 0)).transformPosition(new Vector3f(8, 3, 8));
            h.assertTrue(fist.distance(grip) < 4, "The hand finds the grip over the shoulder: " + fist.distance(grip) + " px off");
        }
        h.succeed();
    }

    private static Vector3f tip(ArmPose pose, float age, float main) { return hand(pose, age, main).transformPosition(new Vector3f(8, 25.6F, 7.4F)); }

    private static Matrix4f body(ArmPose pose, float age, float main) {
        BodyPose b = KatanaMotion.body(pose, age);
        Quaternionf torso = BodyRig.torso(b, main);
        return new Matrix4f().translate(BodyRig.carry(torso, new Vector3f(0, 12, 0), new Vector3f()).add(BodyRig.moved(b, main))).rotate(torso);
    }

    private static Matrix4f hand(ArmPose pose, float age, float main) {
        BodyPose b = KatanaMotion.body(pose, age);
        KatanaMotion.Frame f = KatanaMotion.frame(pose, age, main, true);
        Quaternionf torso = BodyRig.torso(b, main);
        Vector3f at = BodyRig.carry(torso, new Vector3f(0, 12, 0), new Vector3f(-KatanaMotion.SHOULDER_X * main, KatanaMotion.SHOULDER_Y, 0)).add(BodyRig.moved(b, main));
        return new Matrix4f().translate(at).rotate(BodyRig.share(torso, 1 - b.mainAim())).rotate(f.main())
                .rotateX(-(float) Math.PI / 2).rotateY((float) Math.PI).translate(main, 2, -10).mul(KatanaMotion.held(f.wrist()));
    }
}
