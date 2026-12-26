package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;


/**
 * Electrokinesis's line and Vibe's beat in the hands of a gifted mob ({@link MobCircuit}, {@link MobBolt}, {@link MobVibe}): what
 * joins foes, what closes on them, how they get out of it, and where a body goes as lightning or through a door.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RemadeMovesGameTests {
    private RemadeMovesGameTests() {}

    private static final float FULL = 200;

    /** A guardian with the whole of {@code power}, standing at (x, z), who fights husks. */
    private static GiftedMob caster(GameTestHelper h, ResourceLocation power, int x, int z) {
        Mob mob = h.spawn(EntityType.VILLAGER, new BlockPos(x, 2, z));
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        mob.setNoAi(true);
        GiftedMobs.bestow(mob, power, Rarity.MYTHIC, false, Gift.Origin.GUARDIAN, h.absolutePos(new BlockPos(x, 2, z)), "Test Guardian");
        return GiftedMobs.of(mob);
    }
    private static Mob foe(GameTestHelper h, int x, int z) {
        Mob mob = h.spawn(EntityType.HUSK, new BlockPos(x, 2, z));
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(FULL);
        mob.setHealth(FULL);
        return mob;
    }
    private static float lost(LivingEntity e) { return FULL - e.getHealth(); }
    private static void done(GameTestHelper h, GiftedMob g, Mob... foes) {
        MobCircuit.drop(g);
        GiftedMobs.cleanse(g.mob);
        g.mob.discard();
        for (Mob f : foes) f.discard();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "gifted.remade.line")
    public static void aBoltJoinsFoesAndTheSkyClosesTheLine(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.ELECTROKINESIS_ID, 2, 7);
        Mob first = foe(h, 7, 5), second = foe(h, 7, 9);
        g.land(MobMoves.byId("chain_lightning"), first);
        h.assertTrue(lost(first) == 0, "Nothing lands before the leader does");
        h.runAfterDelay(8, () -> {
            h.assertTrue(lost(first) > 0 && lost(second) > 0 && lost(first) > lost(second), "The bolt struck one and hopped to the other, weaker");
            h.assertTrue(MobCircuit.on(g).equals(java.util.List.of(first, second)), "Both are on its line, in the order they were struck");
            float one = lost(first), two = lost(second);
            g.land(MobMoves.byId("thunderstrike"), first);
            float struck = lost(first) - one;
            h.assertTrue(struck > 0 && lost(second) == two, "The sky struck its mark, and the other wasn't in it");
            h.runAfterDelay(5, () -> {
                h.assertTrue(lost(second) > two, "Closing the line reached the one the sky missed");
                h.assertTrue(lost(first) - one == struck, "Whoever the sky struck isn't struck again by the closing");
                h.assertTrue(MobCircuit.on(g).isEmpty(), "A closed line is gone");
                done(h, g, first, second);
            });
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "gifted.remade.ember")
    public static void itBreathesInAndThenOut(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.PYROKINESIS_ID, 2, 7);
        Mob lit = foe(h, 7, 7), near = foe(h, 9, 7), wet = foe(h, 6, 5);
        g.land(MobMoves.byId("fire_bolt"), lit);
        h.assertTrue(lost(lit) > 0 && lit.isOnFire() && !MobEmber.dark(lit), "The bolt burns it");
        wet.igniteForSeconds(6);
        g.land(MobMoves.byId("fire_stream"), lit);
        h.assertTrue(MobEmber.dark(lit) && !lit.isOnFire() && lost(near) == 0, "Somebody burning goes dark, and nothing has burst");
        h.assertTrue(MobEmber.starve(g, wet, 5) || MobEmber.dark(wet), "So does the other");
        float before = lost(lit), soaked = lost(wet);
        BlockPos water = wet.blockPosition();
        h.getLevel().setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        wet.setPos(wet.position());
        // Gone again before it can run as far as the other one.
        h.runAfterDelay(4, () -> h.getLevel().setBlockAndUpdate(water, Blocks.AIR.defaultBlockState()));
        h.runAfterDelay(20, () -> {
            h.assertTrue(MobEmber.dark(lit) && !MobEmber.dark(wet) && lost(lit) == before, "Water puts one out for good; the other still waits");
        });
        h.runAfterDelay(MobEmber.WAITS + 6, () -> {
            h.assertTrue(!MobEmber.dark(lit) && lost(lit) > before && lost(near) > 0, "It breathes out, and whoever stood by them pays too");
            MobEmber.dropAll();
            done(h, g, lit, near, wet);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "gifted.remade.ember.reel")
    public static void makingItReelPutsItOut(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.PYROKINESIS_ID, 2, 7);
        Mob lit = foe(h, 7, 7);
        lit.igniteForSeconds(6);
        h.assertTrue(MobEmber.starve(g, lit, 9), "Dark");
        float before = lost(lit);
        h.runAfterDelay(10, () -> g.falter(60));
        h.runAfterDelay(MobEmber.WAITS + 6, () -> { h.assertTrue(!MobEmber.dark(lit) && lost(lit) == before, "Its breath is gone, and so is the fire"); done(h, g, lit); });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "gifted.remade.short")
    public static void aDeadShortLetsGoPastItsRing(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.ELECTROKINESIS_ID, 1, 1);
        Mob stays = foe(h, 5, 1), runs = foe(h, 1, 5);
        g.start(MobMoves.byId("storm_surge"), stays);
        h.assertTrue(MobCircuit.on(g).size() == 2 && lost(stays) == 0, "Everyone near is on the line as its hands go up, and nobody is hurt yet");
        h.runAfterDelay(6, () -> runs.moveTo(h.absoluteVec(new Vec3(1.5, 2, 10.5))));
        h.runAfterDelay(MobMoves.byId("storm_surge").windup() + 8, () -> {
            h.assertTrue(lost(stays) > 0, "Whoever stayed was struck");
            h.assertTrue(lost(runs) == 0, "Whoever got past the ring wasn't");
            done(h, g, stays, runs);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "gifted.remade.off")
    public static void aLineLetsGoOutOfSightAndWhenItsOwnerReels(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.ELECTROKINESIS_ID, 2, 7);
        Mob foe = foe(h, 9, 7);
        MobCircuit.link(g, foe);
        for (int y = 2; y < 6; y++) for (int z = 4; z < 11; z++) h.setBlock(new BlockPos(6, y, z), Blocks.STONE);
        h.runAfterDelay(8, () -> h.assertTrue(MobCircuit.on(g).size() == 1, "A moment behind something doesn't break it"));
        h.runAfterDelay(MobCircuit.UNSEEN + 6, () -> {
            h.assertTrue(MobCircuit.on(g).isEmpty(), "Behind a wall long enough, it is off");
            for (int y = 2; y < 6; y++) for (int z = 4; z < 11; z++) h.setBlock(new BlockPos(6, y, z), Blocks.AIR);
            MobCircuit.link(g, foe);
            g.falter(20);
            h.runAfterDelay(3, () -> { h.assertTrue(MobCircuit.on(g).isEmpty() && lost(foe) == 0, "Reeling, it drops the line and nobody is struck"); done(h, g, foe); });
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "gifted.remade.bolt", skyAccess = true)
    public static void asLightningItClimbsALedgeAndStrikesWhoeverItGoesThrough(GameTestHelper h) {
        for (int x = 8; x < 11; x++) for (int z = 5; z < 9; z++) for (int y = 2; y < 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        GiftedMob g = caster(h, ModAbilities.ELECTROKINESIS_ID, 2, 7);
        Vec3 top = h.absoluteVec(new Vec3(9.5, 4, 7.5));
        h.assertTrue(MobBolt.go(g, top, 3), "There is a way up and over the edge");
        h.runAfterDelay(MobBolt.APART + 14, () -> {
            h.assertTrue(!MobBolt.riding(g.mob) && g.mob.position().distanceTo(top) < .1, "It stands on the ledge: " + g.mob.position().subtract(top));
            Mob foe = foe(h, 5, 10);
            g.mob.moveTo(h.absoluteVec(new Vec3(1.5, 2, 10.5)));
            h.assertTrue(MobBolt.go(g, h.absoluteVec(new Vec3(9.5, 2, 10.5)), 3), "The straight way is clear");
            h.runAfterDelay(MobBolt.APART + 8, () -> {
                h.assertTrue(lost(foe) > 0 && MobCircuit.on(g).equals(java.util.List.of(foe)), "It went through a foe, struck it, and has it on the line");
                done(h, g, foe);
            });
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "gifted.remade.walls")
    public static void lightningGoesRoundNothingAndThroughNothing(GameTestHelper h) {
        // Shut in on every side and above: it is travel, not a teleport.
        for (int x = 1; x < 6; x++) for (int z = 5; z < 10; z++) for (int y = 2; y < 6; y++)
            if (x == 1 || x == 5 || z == 5 || z == 9 || y == 5) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        GiftedMob g = caster(h, ModAbilities.ELECTROKINESIS_ID, 3, 7);
        Vec3 was = g.mob.position();
        h.assertTrue(!MobBolt.go(g, h.absoluteVec(new Vec3(10.5, 2, 7.5)), 3), "No way out");
        h.runAfterDelay(12, () -> { h.assertTrue(g.mob.position().distanceTo(was) < .1, "It stays where it was"); done(h, g); });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "gifted.remade.beats")
    public static void threeOfVibesBlowsOpenSomebody(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.VIBE_ID, 2, 7);
        Mob foe = foe(h, 7, 7);
        g.land(MobMoves.byId("vibe_blast"), foe);
        h.assertTrue(lost(foe) == 0, "The ring has to get there");
        h.runAfterDelay(8, () -> {
            float one = lost(foe);
            h.assertTrue(one > 0 && MobVibe.beats(foe) == 1, "One beat");
            MobVibe.strike(g, foe, 6, new Vec3(1, 0, 0));
            h.assertTrue(MobVibe.beats(foe) == 2 && !foe.hasEffect(ModItems.DAMPENED), "Two beats");
            float two = lost(foe);
            MobVibe.strike(g, foe, 6, new Vec3(1, 0, 0));
            h.assertTrue(MobVibe.beats(foe) == 0 && foe.hasEffect(ModItems.DAMPENED), "The third opens it, and its power goes quiet");
            h.assertTrue(lost(foe) - two > two - one, "And lands harder than the second");
            done(h, g, foe);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "gifted.remade.door")
    public static void aDoorOpensWhereItWillComeOutAndCanBeLeft(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.VIBE_ID, 2, 7);
        Mob foe = foe(h, 8, 6);
        g.start(MobMoves.byId("breach_step"), foe);
        Vec3 out = g.mark();
        h.assertTrue(Math.abs(out.distanceTo(foe.position()) - 1.6) < .1, "The far door is beside its foe from the start");
        h.runAfterDelay(4, () -> foe.moveTo(h.absoluteVec(new Vec3(8.5, 2, 10.5))));
        h.runAfterDelay(MobMoves.byId("breach_step").windup() + 4, () -> {
            h.assertTrue(g.mob.position().distanceTo(out) < .2, "It came out where the door was");
            h.assertTrue(lost(foe) == 0, "And hit nobody, because nobody was there any more");
            done(h, g, foe);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "gifted.remade.rift", skyAccess = true)
    public static void theMarkedFloorDropsWhoeverIsOnItOutOfTheSky(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.VIBE_ID, 2, 7);
        Mob falls = foe(h, 9, 7), leaves = foe(h, 10, 7);
        double floor = falls.getY();
        g.start(MobMoves.byId("frequency_lock"), falls);
        h.runAfterDelay(6, () -> leaves.moveTo(h.absoluteVec(new Vec3(9.5, 2, 1.5))));
        double[] highest = {floor};
        h.onEachTick(() -> highest[0] = Math.max(highest[0], falls.getY()));
        h.runAfterDelay(MobMoves.byId("frequency_lock").windup() + 16, () -> {
            h.assertTrue(highest[0] > floor + 5, "It fell out of the sky, from " + (highest[0] - floor) + " up");
            h.assertTrue(Math.abs(falls.getY() - floor) < .1 && lost(falls) > 0, "It is back on the ground, and hurt");
            h.assertTrue(lost(leaves) == 0, "Whoever stepped off the floor is untouched");
            done(h, g, falls, leaves);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "gifted.remade.tide")
    public static void itsWaterStaysAndComesHomeThroughThem(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.HYDROKINESIS_ID, 2, 7);
        Mob whipped = foe(h, 8, 7), between = foe(h, 5, 7), aside = foe(h, 5, 3);
        g.land(MobMoves.byId("water_whip"), whipped);
        h.assertTrue(lost(whipped) > 0 && MobTide.away(g) && lost(between) == 0, "It cracks one, and the water stays there");
        h.runAfterDelay(MobTide.LIES + 5, () -> h.assertTrue(lost(between) == 0, "The ground goes dark first"));
        h.runAfterDelay(MobTide.LIES + 24, () -> {
            h.assertTrue(lost(between) > 0 && com.jayptucker.heroesevolved.hydro.HydroService.soaked(between) && lost(aside) == 0, "It comes home through whoever is between, and nobody else");
            h.assertTrue(!MobTide.away(g), "And is back");
            done(h, g, whipped, between, aside);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "gifted.remade.tide.reel")
    public static void makingItReelLosesTheWater(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.HYDROKINESIS_ID, 2, 7);
        Mob between = foe(h, 5, 7);
        MobTide.leave(g, h.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 7.5)), 5);
        h.runAfterDelay(10, () -> g.falter(60));
        h.runAfterDelay(MobTide.LIES + 24, () -> { h.assertTrue(lost(between) == 0 && !MobTide.away(g), "It sank into the ground"); done(h, g, between); });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "gifted.remade.still")
    public static void aBlowIsLeftStandingAndGoesOnWhereItWasPointed(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.CRYOKINESIS_ID, 2, 7);
        Mob stays = foe(h, 7, 5), moves = foe(h, 7, 10);
        g.land(MobMoves.byId("ice_lance"), stays);
        g.land(MobMoves.byId("ice_lance"), moves);
        h.assertTrue(MobStill.of(g) == 2 && lost(stays) == 0, "Two blows stand there, and nobody is hurt yet");
        h.runAfterDelay(MobStill.FIXED + 2, () -> moves.setPos(moves.position().add(0, 0, 3)));
        h.runAfterDelay(MobStill.WAITS + 4, () -> {
            h.assertTrue(MobStill.of(g) == 0 && lost(stays) > 0, "The ice broke, and whoever stood still has it: " + lost(stays));
            h.assertTrue(lost(moves) == 0, "Whoever stepped aside doesn't: " + lost(moves));
            done(h, g, stays, moves);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "gifted.remade.still.guard")
    public static void afterAColdSnapTheNextBlowIsKeptAndGivenBack(GameTestHelper h) {
        GiftedMob g = caster(h, ModAbilities.CRYOKINESIS_ID, 5, 7);
        Mob foe = foe(h, 7, 7);
        g.land(MobMoves.byId("cold_snap"), foe);
        float had = g.mob.getHealth(), before = lost(foe);
        h.assertTrue(!g.mob.hurt(foe.damageSources().mobAttack(foe), 6) && g.mob.getHealth() == had && MobStill.of(g) == 1, "The ice has it");
        h.runAfterDelay(MobStill.WAITS + 4, () -> {
            h.assertTrue(lost(foe) > before, "And they have it back");
            g.falter(60);
            done(h, g, foe);
        });
    }
}
