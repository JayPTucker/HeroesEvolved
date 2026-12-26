package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.time.TimeCrack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.*;

/**
 * Sylar's last cut (endgame/LastCut; docs/the-living-seal.md, "His death and the black hole"): whoever lands his last
 * hit, the one shown running him through is the Space-Time owner, blinking in, with Hiro's sword; with none, whoever
 * struck last with their own best sword, which the burst destroys; with no sword here at all, his dying strike cracks
 * time on its own. Nobody in the film can be hurt or use a power; the console's skips do everything it would have.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class LastCutGameTests {
    private static void spaceTime(ServerPlayer p) {
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
    }

    @GameTest(template = "rewind_empty", batch = "endgame_cut1", timeoutTicks = 400)
    public static void theSpaceTimeOwnerBlinksInWhoeverStruckLast(GameTestHelper h) {
        clean(h);
        try {
            var striker = player(h, 16);
            var owner = player(h, 16);
            spaceTime(owner);
            owner.setPos(-10.5, 66, .5);
            striker.getInventory().add(new ItemStack(Items.DIAMOND_SWORD));
            owner.getInventory().setItem(20, new ItemStack(ModItems.HIRO_SWORD.get()));
            owner.getInventory().setItem(owner.getInventory().selected, new ItemStack(Items.BREAD, 3));
            var e = fight(h, striker);
            e.party.put(owner.getUUID(), owner);
            toSylar(e);
            e.transition = 0;
            e.phase = 3;
            e.sylar.setHealth(1);
            EndBattle.sylarHit(e.sylar, e.sylar.damageSources().playerAttack(striker), 20);
            h.assertTrue(e.cut != null && e.cut.stabber() == owner && e.cut.blink, "The Space-Time owner is shown running him through, blinking in");
            h.assertTrue(owner.getMainHandItem().is(ModItems.HIRO_SWORD.get()) && owner.getInventory().getItem(20).is(Items.BREAD),
                    "Hiro's sword is in the hand that strikes, what was there put where it was");
            h.assertTrue(LastCut.watching(striker) && LastCut.watching(owner) && LastCut.order().getLast().equals(owner.getUUID()),
                    "Both watch it; the wounded one is the last the hole sweeps in");
            while (e.stageAge + e.before() <= LastCutGeometry.BLAST) e.tick();
            h.assertTrue(TimeCrack.cracked(h.getLevel().getServer()) && owner.getMainHandItem().is(ModItems.HIRO_SWORD_SHARDS.get()),
                    "The blade bursts off the hilt in the owner's hand: time cracks");
            h.assertTrue(BladeWounds.on(owner) && !BladeWounds.on(striker), "Its pieces are in the one who held it, and nobody else");
            h.assertTrue(owner.getMaxHealth() == 16 && owner.getHealth() <= 16 && striker.getMaxHealth() == 20, "And two of their ten hearts are steel for good, nobody else's: " + owner.getMaxHealth());
            h.assertTrue(striker.getInventory().countItem(Items.DIAMOND_SWORD) == 1, "The one who struck last keeps their own sword");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_cut2", timeoutTicks = 400)
    public static void withoutSpaceTimeTheStrikerUsesTheirOwnSwordAndLosesIt(GameTestHelper h) {
        clean(h);
        try {
            var p = player(h, 16);
            p.getInventory().setItem(30, new ItemStack(Items.IRON_SWORD));
            p.getInventory().setItem(31, new ItemStack(Items.NETHERITE_SWORD));
            var e = fight(h, p);
            toSylar(e);
            e.transition = 0;
            e.phase = 3;
            e.sylar.setHealth(1);
            EndBattle.sylarHit(e.sylar, e.sylar.damageSources().playerAttack(p), 20);
            h.assertTrue(e.cut != null && e.cut.stabber() == p && !e.cut.blink && e.cut.blade.is(Items.NETHERITE_SWORD),
                    "They rush in with the hardest-hitting sword they carry");
            h.assertTrue(e.sylar.hurt(e.sylar.damageSources().playerAttack(p), 5) == false || e.sylar.isAlive(), "He can't be hurt in it");
            float health = p.getHealth();
            p.hurt(p.damageSources().generic(), 10);
            h.assertTrue(p.getHealth() == health, "Nothing hurts the watching");
            while (e.stageAge + e.before() <= LastCutGeometry.BLAST) e.tick();
            h.assertTrue(p.getInventory().countItem(Items.NETHERITE_SWORD) == 0 && p.getInventory().countItem(Items.IRON_SWORD) == 1,
                    "Their own sword is gone in the burst; the other stays");
            h.assertTrue(BladeWounds.on(p), "And in them, whoever's sword it was");
            h.assertTrue(TimeCrack.cracked(h.getLevel().getServer()), "Time cracks all the same");
            h.assertTrue(e.sylar.castPose() == SylarEntity.Pose.CRACKING, "And he cracks");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_cut3", timeoutTicks = 400)
    public static void withNoSwordHereHisDyingStrikeCracksTime(GameTestHelper h) {
        clean(h);
        try {
            var p = player(h, 16);
            var e = fight(h, p);
            toSylar(e);
            e.transition = 0;
            e.phase = 3;
            e.sylar.setHealth(1);
            EndBattle.sylarHit(e.sylar, e.sylar.damageSources().playerAttack(p), 20);
            h.assertTrue(e.cut != null && e.cut.stabber() == null && LastCut.watching(p), "Nobody to run him through; they still watch");
            while (e.stageAge + e.before() < LastCutGeometry.BLAST - 1) e.tick();
            h.assertTrue(!TimeCrack.cracked(h.getLevel().getServer()), "Whole until he bursts");
            e.tick();
            h.assertTrue(TimeCrack.cracked(h.getLevel().getServer()) && e.sylar.castPose() == SylarEntity.Pose.CRACKING, "His dying strike lands as he cracks");
            while (e.stageAge < 0) e.tick();
            h.assertTrue(e.words == EndGeometry.WORD_AT.length, "His last words all the same");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_cut4", timeoutTicks = 400)
    public static void theConsoleSkipsDoEverythingItWouldHave(GameTestHelper h) {
        clean(h);
        try {
            var server = h.getLevel().getServer();
            var p = player(h, 16);
            p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
            var e = fight(h, p);
            toSylar(e);
            e.transition = 0;
            e.phase = 3;
            e.sylar.setHealth(1);
            EndBattle.sylarHit(e.sylar, e.sylar.damageSources().playerAttack(p), 20);
            for (int i = 0; i < LastCutGeometry.THRUST + 2; i++) e.tick();
            String said = EndBattle.operatorStart(p, 9);
            h.assertTrue(said.contains("cut short"), "Skipping the last cut: " + said);
            h.assertTrue(TimeCrack.cracked(server) && p.getInventory().countItem(ModItems.HIRO_SWORD_SHARDS.get()) == 1
                    && p.getInventory().countItem(ModItems.HIRO_SWORD.get()) == 0, "Skipped, the blade has still burst and time cracked");
            h.assertTrue(e.stageAge == -1 && LastCut.watching(p), "He rises; they still watch");
            e.tick();
            String hole = EndBattle.operatorStart(p, 10);
            h.assertTrue(hole.contains("opens"), "Skipping to the hole: " + hole);
            e.tick();
            h.assertTrue(com.jayptucker.heroesevolved.endgame.hole.BlackHole.open(server), "The hole is open");
        } finally { clean(h); }
        h.succeed();
    }

    /** The exit opens under his hole and the inrush drags them toward it: nobody in the film is carried out by a portal. */
    @GameTest(template = "rewind_empty", batch = "endgame_cut5", timeoutTicks = 400)
    public static void nobodyInTheFilmLeavesByAPortal(GameTestHelper h) {
        clean(h);
        try {
            var server = h.getLevel().getServer();
            var p = player(h, 16);
            p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
            var e = fight(h, p);
            toSylar(e);
            e.transition = 0;
            e.phase = 3;
            e.sylar.setHealth(1);
            EndBattle.sylarHit(e.sylar, e.sylar.damageSources().playerAttack(p), 20);
            e.tick();
            h.assertTrue(LastCut.watching(p), "They watch his death's film");
            var overworld = server.overworld();
            var left = p.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(overworld,
                    net.minecraft.world.phys.Vec3.atBottomCenterOf(overworld.getSharedSpawnPos()), net.minecraft.world.phys.Vec3.ZERO, 0, 0,
                    net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
            h.assertTrue(left == null && p.level().dimension() == net.minecraft.world.level.Level.END && LastCut.watching(p),
                    "The exit (or any portal) doesn't take them out of it");
        } finally { clean(h); }
        h.succeed();
    }

    private static double fromHeart(EndBattle.Encounter e, Vec3 at) {
        Vec3 heart = EndGeometry.center(e.data.floor);
        return Math.hypot(at.x - heart.x, at.z - heart.z);
    }

    private static void lastHit(EndBattle.Encounter e, ServerPlayer by) {
        e.transition = 0;
        e.phase = 3;
        e.sylar.setHealth(1);
        EndBattle.sylarHit(e.sylar, e.sylar.damageSources().playerAttack(by), 20);
    }

    /** Wherever the fight ended (here off the island's edge, over the void), his death plays on the ground at its heart. */
    @GameTest(template = "rewind_empty", batch = "endgame_cut6", timeoutTicks = 400)
    public static void hePullsEveryoneToTheIslandsHeart(GameTestHelper h) {
        clean(h);
        try {
            var owner = player(h, 16);
            var other = player(h, 16);
            spaceTime(owner);
            owner.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
            var e = fight(h, owner);
            e.party.put(other.getUUID(), other);
            toSylar(e);
            e.sylar.setPos(96, 101, 40);
            owner.setPos(92, 103, 44);
            other.setPos(-70, 118, 12);
            // (The other is past the range his fight takes a blow from.)
            lastHit(e, owner);
            Vec3 stage = e.cut.ground;
            h.assertTrue(fromHeart(e, stage) <= 12.5 && fromHeart(e, stage) >= 7.5, "He stands beside the portal at the heart: " + stage);
            h.assertTrue(LastCut.rests(e.level, stage) || LastCut.top(e.level, stage, stage.y + 1, stage.y - 1) != null, "On ground");
            for (ServerPlayer p : new ServerPlayer[]{owner, other}) {
                double far = p.position().subtract(stage).horizontalDistance();
                h.assertTrue(far > 5 && far < 16 && Math.abs(p.getY() - stage.y) <= 6, "Set down near him: " + far + ", " + p.position());
                Double top = LastCut.top(e.level, p.position(), p.getY() + 1, p.getY() - 1);
                h.assertTrue(top != null && Math.abs(top - p.getY()) < .01, "On the ground: " + p.position() + " over " + top);
            }
            h.assertTrue(owner.position().distanceTo(other.position()) > 1, "Not on top of each other");
            for (int i = 0; i <= LastCutGeometry.DOWN; i++) e.tick();
            h.assertTrue(e.sylar.position().distanceTo(stage) < .01, "He is on his feet there");
            while (e.stageAge < EndGeometry.HOLE_OPEN) e.tick();
            h.assertTrue(fromHeart(e, holeAt(h)) < 13, "The hole opens over the heart with him");
        } finally { clean(h); }
        h.succeed();
    }

    private static Vec3 holeAt(GameTestHelper h) {
        return com.jayptucker.heroesevolved.endgame.hole.HoleData.get(h.getLevel().getServer()).at();
    }

    /** The burst threw a flyer back and left them hanging in the air through the wounded pose: no flight, and back on the ground. */
    @GameTest(template = "rewind_empty", batch = "endgame_cut7", timeoutTicks = 400)
    public static void theOneThrownBackIsWoundedOnTheGround(GameTestHelper h) {
        clean(h);
        try {
            var p = player(h, 16);
            spaceTime(p);
            p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
            var e = fight(h, p);
            toSylar(e);
            p.setPos(20, 90, 20);
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.LEVITATION, 2000));
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 2000));
            lastHit(e, p);
            h.assertTrue(!p.getAbilities().flying && p.getActiveEffects().isEmpty(), "Nothing holds them up as it begins");
            while (e.stageAge + e.before() < LastCutGeometry.STOPPED + 4) e.tick();
            h.assertTrue(e.cut.land != null && p.position().distanceTo(e.cut.land) < .1, "Down where the burst throws them, whatever their game did: " + p.position());
            // Their game says they are still up there, flying, as they should be lying wounded.
            Vec3 air = LastCutGeometry.front(e.cut.ground, e.cut.facing).add(e.cut.facing.scale(5)).add(0, 3, 0);
            p.setPos(air);
            p.getAbilities().flying = true;
            while (e.stageAge + e.before() < LastCutGeometry.WOUNDED) e.tick();
            h.assertTrue(!p.getAbilities().flying && LastCut.rests(e.level, p.position()), "Wounded on level ground: " + p.position());
            h.assertTrue(p.position().subtract(e.cut.ground).horizontalDistance() > 2.5, "Thrown clear of him");
            // And through his last words, up to the hole.
            while (e.stageAge < -100) e.tick();
            p.setPos(p.position().add(0, 2, 0));
            e.tick();
            h.assertTrue(LastCut.rests(e.level, p.position()), "Kept on it through his last words");
        } finally { clean(h); }
        h.succeed();
    }

    /** The burst and the throw go at a fifth of their pace for a couple of seconds, then everything is back in step. */
    @GameTest(template = "rewind_empty", batch = "endgame_cut1", timeoutTicks = 40)
    public static void theBurstIsInSlowMotion(GameTestHelper h) {
        Vec3 front = new Vec3(0, 64, 0), down = new Vec3(5.5, 63, 0), land = new Vec3(8, 63, 0), was = front;
        h.assertTrue(LastCutGeometry.lost(LastCutGeometry.BLAST) == 0 && LastCutGeometry.thrown(front, down, land, LastCutGeometry.BLAST).equals(front), "Whole until it bursts");
        float slow = LastCutGeometry.BLAST + LastCutGeometry.SLOW_HOLD;
        h.assertTrue(Math.abs(LastCutGeometry.burst(slow) - LastCutGeometry.SLOW_HOLD * ReckoningGeometry.SLOWEST) < 1e-3, "At a fifth of its pace: " + LastCutGeometry.burst(slow));
        double high = 0;
        for (int t = LastCutGeometry.BLAST + 1; t <= LastCutGeometry.STOPPED + 1; t++) {
            Vec3 at = LastCutGeometry.thrown(front, down, land, t);
            h.assertTrue(at.x >= was.x && at.distanceTo(was) < .75, "No jump at " + t + ": " + at.distanceTo(was));
            if (t == LastCutGeometry.LANDED) h.assertTrue(at.distanceTo(down) < .05, "On the ground as it thuds: " + at);
            high = Math.max(high, at.y);
            was = at;
        }
        h.assertTrue(high > 64.6 && was.distanceTo(land) < .05, "Up, over, down and slid to a stop: " + high + ", " + was);
        h.assertTrue(LastCutGeometry.lost(LastCutGeometry.CRACK) == LastCutGeometry.HELD_BACK, "Over before he cracks, a whole number of ticks held back: " + LastCutGeometry.lost(LastCutGeometry.CRACK));
        h.succeed();
    }

    /** Everyone else here runs to the one the burst threw and sees to them, before he cracks: as much longer for everybody. */
    @GameTest(template = "rewind_empty", batch = "endgame_cut8", timeoutTicks = 400)
    public static void theOthersRunToTheOneItThrew(GameTestHelper h) {
        clean(h);
        try {
            var p = player(h, 16);
            var near = player(h, 16);
            var far = player(h, 16);
            spaceTime(p);
            p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
            var e = fight(h, p);
            for (var other : new ServerPlayer[]{near, far}) e.party.put(other.getUUID(), other);
            toSylar(e);
            lastHit(e, p);
            var runs = e.cut.runs;
            h.assertTrue(runs.size() == 2 && runs.stream().noneMatch(r -> r.who() == p.getId()), "Both of the others run to them: " + runs);
            h.assertTrue(e.cut.tend() == LastCutGeometry.TEND && e.stageAge == -(UndoneGeometry.LEAD + LastCutGeometry.CUT_TICKS + LastCutGeometry.TEND + PartingGeometry.TICKS + EndGeometry.WORDS_TICKS),
                    "His death waits for it: " + e.stageAge);
            Vec3 land = e.cut.land;
            for (var run : runs) {
                double off = run.to().subtract(land).horizontalDistance();
                h.assertTrue(off > .8 && off < 3.5 && LastCut.top(e.level, run.to(), run.to().y + 1, run.to().y - 1) != null, "By them, on the ground: " + off);
                h.assertTrue(run.arrive() > LastCutGeometry.RUN + 10 && run.arrive() < LastCutGeometry.TEND_AT + LastCutGeometry.RAISE, "There in time to help: " + run.arrive());
            }
            h.assertTrue(runs.get(0).to().distanceTo(runs.get(1).to()) > .8, "Not on top of each other");
            int up = LastCutGeometry.TEND_AT + LastCutGeometry.TURN;
            while (e.stageAge + e.before() < up) e.tick();
            for (var run : runs) {
                var other = run.who() == near.getId() ? near : far;
                h.assertTrue(other.position().subtract(land).horizontalDistance() < 3.5, "Beside them, whatever their own game did: " + other.position());
            }
            h.assertTrue(e.sylar.castPose() == SylarEntity.Pose.CRACKING, "He hasn't gone down yet");
            while (e.stageAge + e.before() <= LastCutGeometry.KNELT + LastCutGeometry.TEND + PartingGeometry.TICKS) e.tick();
            h.assertTrue(e.sylar.castPose() == SylarEntity.Pose.KNEEL, "Then he cracks and goes down on one knee, as he always did");
            while (e.stageAge < 0) e.tick();
            h.assertTrue(e.words == EndGeometry.WORD_AT.length, "With all of his last words");
        } finally { clean(h); }
        h.succeed();
    }

    /** Both fists stay closed on the blade in him, whatever the body leans and strains, for either hand and either arm width. */
    @GameTest(template = "rewind_empty", batch = "endgame_cut1", timeoutTicks = 40)
    public static void theFistsStayOnTheBladeInHim(GameTestHelper h) {
        // He stands at the origin and they come from +z, so on their model -z is ahead (motion/BodyRig: pixels, y down).
        Vec3 sylar = Vec3.ZERO, facing = new Vec3(0, 0, 1), feet = LastCutGeometry.front(sylar, facing);
        for (float main : new float[]{1, -1}) for (float wide : new float[]{1, .5F}) for (float t = LastCutGeometry.THRUST - 2; t < LastCutGeometry.BLAST; t += .5F) {
            var pose = LastCutMotion.body(com.jayptucker.heroesevolved.ability.ArmPose.END_STAB, t - LastCutGeometry.BLINK_IN);
            var torso = com.jayptucker.heroesevolved.motion.BodyRig.torso(pose, main);
            var moved = com.jayptucker.heroesevolved.motion.BodyRig.moved(pose, main);
            Vec3 grip = LastCutGeometry.grip(sylar, facing, t), along = LastCutGeometry.along(facing);
            for (boolean lead : new boolean[]{true, false}) {
                float side = lead ? -main : main;
                var shoulder = com.jayptucker.heroesevolved.motion.BodyRig.carry(torso, new org.joml.Vector3f(0, 12, 0), new org.joml.Vector3f(5 * side, 2, 0)).add(moved);
                Vec3 fist = LastCutGeometry.fist(grip, facing, lead);
                var arm = com.jayptucker.heroesevolved.motion.Grip.hold(shoulder, onModel(fist, feet), onModel(fist.add(along), feet).sub(onModel(fist, feet)).normalize(), side * wide);
                h.assertTrue(arm.miss() < .75F, (lead ? "The leading" : "The other") + " fist is " + arm.miss() + " pixels off the grip at " + t + " (main " + main + ", arm " + wide + ")");
                h.assertTrue(arm.at().distance(shoulder) <= com.jayptucker.heroesevolved.motion.Grip.GIVE + .01F, "No shoulder pulled out of place at " + t);
                // (The guard is ahead of the leading fist, and the other fist is behind it.)
                h.assertTrue(fist.subtract(grip).dot(along) < .1 && LastCutGeometry.fist(grip, facing, true).distanceTo(LastCutGeometry.fist(grip, facing, false)) > .2, "One fist behind the other");
            }
        }
        h.succeed();
    }

    private static org.joml.Vector3f onModel(Vec3 at, Vec3 feet) {
        float pixel = com.jayptucker.heroesevolved.motion.BodyRig.PIXEL;
        return new org.joml.Vector3f((float) ((at.x - feet.x) / pixel), (float) ((1.501 * .9375 - at.y + feet.y) / pixel), (float) ((at.z - feet.z) / pixel));
    }

    /** The run to them: from where they stood to their place, no jump, gathering pace and slowing; and the cut's own clock waits meanwhile. */
    @GameTest(template = "rewind_empty", batch = "endgame_cut1", timeoutTicks = 40)
    public static void nobodyJumpsOnTheWayToThem(GameTestHelper h) {
        Vec3 ground = new Vec3(0, 64, 0), facing = new Vec3(1, 0, 0), to = new Vec3(0, 0, 1), land = new Vec3(9, 64, 0);
        for (int slot = 0; slot < 7; slot++) {
            Vec3 from = LastCutGeometry.gathered(slot + 1, ground, facing, to);
            var run = LastCutGeometry.run(1, slot, from, LastCutGeometry.beside(slot, land, facing, to), facing, to);
            Vec3 was = from;
            h.assertTrue(LastCutGeometry.running(run, land, facing, to, LastCutGeometry.RUN).distanceTo(from) < .01, "From where they stood: " + slot);
            for (int t = LastCutGeometry.RUN + 1; t <= LastCutGeometry.TEND_AT + LastCutGeometry.TEND; t++) {
                Vec3 at = LastCutGeometry.running(run, land, facing, to, t);
                h.assertTrue(at.distanceTo(was) < .75, slot + " jumps at " + t + ": " + at.distanceTo(was));
                if (t == run.arrive()) h.assertTrue(at.distanceTo(run.to()) < .1, slot + " is there when they kneel: " + at.distanceTo(run.to()));
                was = at;
            }
        }
        for (int held : new int[]{LastCutGeometry.TEND, PartingGeometry.TICKS, LastCutGeometry.TEND + PartingGeometry.TICKS}) {
            float before = 0;
            for (float t = 0; t < LastCutGeometry.CUT_TICKS + held; t += .5F) {
                float c = LastCutGeometry.cut(t, held);
                h.assertTrue(c >= before && c - before <= .5F && LastCutGeometry.cut(t, 0) == t, "Never back, never ahead: " + c + " at " + t);
                before = c;
            }
            h.assertTrue(LastCutGeometry.cut(LastCutGeometry.CUT_TICKS + held, held) == LastCutGeometry.CUT_TICKS, "Over as much later as they took");
        }
        h.succeed();
    }
}
