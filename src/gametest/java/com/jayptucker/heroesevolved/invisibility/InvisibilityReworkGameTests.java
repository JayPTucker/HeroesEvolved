package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.invisibility.ForceMoves.Move;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Invisibility on the kit: nothing they make can break until it's been seen, them included; left alone, it's forgotten. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class InvisibilityReworkGameTests {
    private static final String T = "rewind_empty";
    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return new NewHero(h, ModAbilities.INVISIBILITY_ID, level, nodes); }
    private static void near(NewHero n, double is, double want, double slack, String what) { n.ok(Math.abs(is - want) <= slack, what + ": " + is + ", not " + want); }
    private static boolean press(NewHero n, Move move, Press how) { return ForceMoves.press(n.p, move, how); }
    /** Kept hold of from now on. */
    private static boolean hold(NewHero n, Move move, Press how) { Press.down(n.p, move.key); return press(n, move, how); }
    private static Pane only(NewHero n, Pane.Kind kind) {
        List<Pane> all = Panes.theirs(n.p, kind);
        n.ok(all.size() == 1, "One " + kind + ", not " + all.size());
        return all.getFirst();
    }
    /** A wall straight across, three blocks in front of them. */
    private static Pane wall(NewHero n) {
        Pane q = new Pane(n.p, Pane.Kind.WALL, n.p.position().add(0, 2, 3), new Vec3(0, 0, 1), 7, 4, ForceMoves.most(n.p), 400);
        return Panes.put(q);
    }

    // ---- The rule

    @GameTest(template = T, batch = "forcework.rule")
    public static void aPaneTakesItAllUntilAllOfItsBeenFound(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            Pane q = wall(n);
            LivingEntity foe = n.foe(0, 5, true);
            near(n, q.found.most, 38, .01, "Fourteen, and six for each tier");
            n.ok(q.clear() && Panes.strike(q, 20, foe.getEyePosition(), foe) == 0, "The first blow is taken whole");
            n.ok(!q.clear() && !q.gone && q.found.patches(Panes.now(n.p)).size() == 1, "and leaves one bright patch");
            n.ok(Panes.strike(q, 20, foe.getEyePosition(), foe) == 0 && q.found.cracked(Panes.now(n.p)) && !q.gone, "All of it found, it cracks, and gives nothing yet");
            Panes.strike(q, 1, foe.getEyePosition(), foe);
            n.ok(q.gone && Panes.theirs(n.p).isEmpty(), "The next one breaks it, however small");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "forcework.forgets")
    public static void leftAloneItIsForgotten(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            Found f = new Found(20);
            f.blow(20, 0, 0, 100);
            near(n, f.share(100 + Found.QUIET), 1, .01, "Three seconds, and it's still all found");
            near(n, f.share(100 + Found.QUIET + 50), .5, .01, "Then a fifth of it a second");
            n.ok(f.clear(100 + Found.QUIET + 100) && !f.broken(), "Eight seconds, and it's as good as new");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "forcework.arrow")
    public static void anArrowStopsInMidAirAndShowsWhere(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pane[] q = new Pane[1];
        n.check(() -> {
            q[0] = wall(n);
            LivingEntity foe = n.foe(0, 8, true);
            n.arrow(foe, new Vec3(0, 1.2, 7), new Vec3(0, 0, -2.4));
        });
        n.finish(6, () -> {
            n.ok(NewHero.hurt(n.p) == 0, "It never got to them: " + NewHero.hurt(n.p));
            n.ok(!q[0].clear() && !q[0].gone, "and where it hit shows");
        });
    }

    @GameTest(template = T, batch = "forcework.keeps")
    public static void foesAreKeptOutAndFriendsWalkThrough(GameTestHelper h) {
        NewHero n = hero(h, 10), friend = new NewHero(h, ModAbilities.INVISIBILITY_ID, 1, true);
        n.check(() -> {
            n.ally(friend);
            wall(n);
            LivingEntity foe = n.foe(0, 5, true);
            Vec3 a = n.at(5, 3, 3), b = n.at(5, 3, 8);
            n.ok(Panes.between(n.p.serverLevel(), a, b, foe) != null, "It's in a foe's way");
            n.ok(Panes.between(n.p.serverLevel(), a, b, friend.p) == null && Panes.between(n.p.serverLevel(), a, b, n.p) == null, "and not in theirs, or a friend's");
        });
        n.finish(1, friend::clean);
    }

    @GameTest(template = T, batch = "forcework.nowhere")
    public static void outOfNowhereItsHalfAsHardAgainAndOnlyOnce(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(0, 5, true);
        n.check(() -> n.ok(press(n, Move.PUSH, Press.TAP), "A plate"));
        n.after(8, () -> { near(n, NewHero.hurt(foe), ForceGeometry.plate(4) * 1.5, .6, "Nobody saw it coming"); n.ok(Panes.PANES.surge(n.p, true), "Nobody Here"); Panes.PANES.endSurge(n.p); foe.setHealth(foe.getMaxHealth()); foe.invulnerableTime = 0; foe.setPos(n.at(5, 2, 7)); });
        n.after(9, () -> { n.ok(Panes.shining(n.p), "Now everybody sees them"); n.ok(press(n, Move.PUSH, Press.TAP), "Another"); });
        n.finish(18, () -> near(n, NewHero.hurt(foe), ForceGeometry.plate(4), .6, "That one they saw"));
    }

    @GameTest(template = T, batch = "forcework.count")
    public static void theOldestGoesWhenThereIsOneTooMany(GameTestHelper h) {
        NewHero n = hero(h, 1);
        n.check(() -> {
            Pane first = wall(n);
            for (int i = 0; i < 3; i++) wall(n);
            n.ok(first.gone && Panes.out(n.p) == 3, "Three at Level 1: " + Panes.out(n.p));
            n.ok(ForceMoves.level(n.p) == 1 && Panes.PANES.capacity(n.p) == 3, "and it counts them");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "forcework.nobody", timeoutTicks = 260)
    public static void nobodyHereAndThenEverybodySees(GameTestHelper h) {
        NewHero n = hero(h, 10);
        Pane[] q = new Pane[1];
        n.check(() -> {
            q[0] = wall(n);
            LivingEntity foe = n.foe(0, 5, true);
            n.ok(Panes.PANES.surge(n.p, true) && Panes.nobody(n.p), "Nobody Here");
            for (int i = 0; i < 5; i++) n.ok(Panes.strike(q[0], 50, foe.getEyePosition(), foe) == 0, "Whatever hits it");
            n.ok(q[0].clear() && !q[0].gone, "nothing's found");
        });
        n.after(Panes.NOBODY + 4, () -> {
            if (Panes.nobody(n.p)) Panes.PANES.endSurge(n.p);
            n.ok(Panes.shining(n.p), "Then they shine");
            Pane late = wall(n);
            n.ok(!late.clear(), "and what they put down is found already");
            n.ok(n.press(Move.FADE.key) != AbilityUseResult.SUCCESS && !InvisibilityService.isFaded(n.p), "and they can't hide");
        });
        n.finish(Panes.NOBODY + 6, () -> {});
    }

    // ---- The keys

    @GameTest(template = T, batch = "forcework.keys", timeoutTicks = 260)
    public static void everyKeyAnswersAndCosts(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.foe(0, 5, true);
        int at = 1;
        for (Move move : new Move[] {Move.LENS, Move.PUSH, Move.BUBBLE, Move.NOVA, Move.FADE}) {
            n.after(at, () -> {
                n.rest();
                double before = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(n.p);
                AbilityUseResult r = n.press(move.key);
                n.ok(r == AbilityUseResult.SUCCESS, move + ": " + r + ", " + n.told);
                n.ok(com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(n.p) < before, move + " costs something");
            });
            n.after(at + 2, () -> n.release(move.key));
            at += 16;
        }
        n.finish(at, () -> n.ok(InvisibilityService.isFaded(n.p), "and they end up gone"));
    }

    @GameTest(template = T, batch = "forcework.lens")
    public static void aTapLeavesAPaneAndAHoldCarriesIt(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> n.ok(press(n, Move.LENS, Press.TAP), "Tapped"));
        n.after(3, () -> { only(n, Pane.Kind.WAIT); Panes.end(only(n, Pane.Kind.WAIT), 0); n.ok(hold(n, Move.LENS, Press.TAP), "Held"); });
        n.after(16, () -> {
            Pane q = only(n, Pane.Kind.LENS);
            Vec3 was = q.at();
            n.p.setYRot(90); n.p.setYHeadRot(90);
            n.ok(q.at().distanceTo(was) > 1, "It goes where they look");
            Press.up(n.p, Move.LENS.key);
        });
        n.finish(20, () -> n.ok(Panes.theirs(n.p).isEmpty(), "Let go, and it's gone: " + Panes.theirs(n.p).size()));
    }

    @GameTest(template = T, batch = "forcework.steps")
    public static void aStepInTheAirAndABridgeIfTheyKeepGoing(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> { n.lift(3); n.p.setNoGravity(true); n.ok(hold(n, Move.LENS, Press.AIR), "A step"); only(n, Pane.Kind.STEP); });
        n.after(12, () -> {
            Pane bridge = only(n, Pane.Kind.BRIDGE);
            n.ok(bridge.cells.size() >= 9, "Three wide, and on it goes: " + bridge.cells.size());
            BlockPos cell = bridge.cells.getFirst();
            n.ok(n.p.level().getBlockState(cell).is(Blocks.BARRIER), "There's nothing to see: " + n.p.level().getBlockState(cell));
            Panes.end(bridge, 0);
            n.ok(n.p.level().getBlockState(cell).isAir(), "and nothing's left of it");
        });
        n.finish(14, () -> {});
    }

    @GameTest(template = T, batch = "forcework.run")
    public static void runningBehindOneKnocksThemFlat(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(0, 1.6, false);
        n.check(() -> { n.p.setSprinting(true); n.ok(press(n, Move.LENS, Press.SPRINT), "Off they go"); });
        n.finish(10, () -> n.ok(NewHero.hurt(foe) > 0, "Straight into it"));
    }

    @GameTest(template = T, batch = "forcework.fist")
    public static void afterADodgeTheirFistFindsIt(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(0, 2.5, true);
        n.check(() -> n.ok(press(n, Move.LENS, Press.DODGE), "A pane, where the fist was going"));
        n.after(6, () -> {
            n.ok(NewHero.hurt(foe) > 6, "It's hurt them: " + NewHero.hurt(foe));
            n.ok(!only(n, Pane.Kind.WAIT).clear(), "and now it shows");
            foe.invulnerableTime = 0; n.p.invulnerableTime = 0;
            Panes.theirs(n.p).forEach(q -> Panes.end(q, 0));
            n.p.hurt(n.p.damageSources().mobAttack(foe), 8);
            near(n, NewHero.hurt(n.p), 4, .6, "Their next blow's half as hard");
        });
        n.finish(8, () -> {});
    }

    @GameTest(template = T, batch = "forcework.lift")
    public static void heldThePaneGoesUnderThemAndUp(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(0, 5, false);
        double y = foe.getY();
        n.check(() -> n.ok(hold(n, Move.PUSH, Press.TAP), "Under them"));
        n.after(24, () -> { n.ok(foe.getY() > y + 2, "Up they go: " + (foe.getY() - y)); Press.up(n.p, Move.PUSH.key); });
        n.finish(26, () -> {});
    }

    @GameTest(template = T, batch = "forcework.handback")
    public static void everythingItTookIsHandedBack(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(0, 4, true);
        n.check(() -> { Pane q = wall(n); Panes.strike(q, 12, foe.getEyePosition(), foe); Panes.end(q, 0); n.ok(press(n, Move.PUSH, Press.DODGE), "There, have it back"); });
        n.finish(6, () -> near(n, NewHero.hurt(foe), 4 + 4 + 12, 1.1, "Four, a tier, and all twelve"));
    }

    @GameTest(template = T, batch = "forcework.bubble", timeoutTicks = 160)
    public static void aBubbleHoldsThemForFourSecondsOrUntilItCloses(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity foe = n.foe(0, 5, true);
        n.check(() -> { n.ok(press(n, Move.BUBBLE, Press.TAP) && ForceFieldService.contained(foe), "Round them"); n.ok(Panes.out(n.p) == 1, "It counts as one of theirs"); });
        n.after(ForceGeometry.BUBBLE_TICKS - 4, () -> n.ok(ForceFieldService.contained(foe), "Still in there"));
        n.after(ForceGeometry.BUBBLE_TICKS + 4, () -> { n.ok(!ForceFieldService.contained(foe), "Out"); n.ok(press(n, Move.BUBBLE, Press.TAP) && ForceFieldService.crush(n.p), "Again, and closed"); });
        n.finish(ForceGeometry.BUBBLE_TICKS + 18, () -> n.ok(NewHero.hurt(foe) > 8 && !ForceFieldService.contained(foe), "That hurt: " + NewHero.hurt(foe)));
    }

    @GameTest(template = T, batch = "forcework.tank", timeoutTicks = 200)
    public static void aFriendsWaterFillsTheBubble(GameTestHelper h) {
        NewHero n = hero(h, 10), friend = new NewHero(h, ModAbilities.HYDROKINESIS_ID, 10, true);
        LivingEntity foe = n.foe(0, 5, true);
        n.check(() -> {
            n.ally(friend);
            n.ok(press(n, Move.BUBBLE, Press.TAP) && ForceFieldService.contained(foe), "Round them");
            n.ok(!Sore.held(foe), "They could still swing");
            com.jayptucker.heroesevolved.hydro.HydroFixtures.lay(friend.p, foe.position());
        });
        n.after(12, () -> n.ok(Sore.held(foe) && com.jayptucker.heroesevolved.hydro.HydroService.soaked(foe), "Now it's full of water, and they can't"));
        n.after(ForceGeometry.BUBBLE_TICKS + 10, () -> n.ok(ForceFieldService.contained(foe), "and it lasts longer"));
        n.finish(ForceGeometry.BUBBLE_TICKS + ForceFieldService.TANK_MORE + 14, () -> { n.ok(!ForceFieldService.contained(foe), "Out"); friend.clean(); });
    }

    @GameTest(template = T, batch = "forcework.nova")
    public static void everythingTheyMadeGoesOffWhereItStands(GameTestHelper h) {
        NewHero n = hero(h, 10);
        LivingEntity by = n.foe(3, 7, true);
        Pane[] q = new Pane[1];
        n.check(() -> {
            q[0] = Panes.put(new Pane(n.p, Pane.Kind.WAIT, by.position().add(0, 1.2, -1.5), new Vec3(0, 0, 1), 2.4, 2.3, 38, 200));
            n.ok(press(n, Move.NOVA, Press.TAP), "All of it at once");
        });
        n.finish(12, () -> {
            n.ok(q[0].gone && Panes.theirs(n.p).isEmpty(), "They've all gone");
            n.ok(NewHero.hurt(by) > ForceGeometry.nova(4), "The one beside it had it at half as hard again: " + NewHero.hurt(by));
        });
    }

    @GameTest(template = T, batch = "forcework.cage")
    public static void heldOneComesUpAfterAnotherUntilThereIsNoWayOut(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.foe(0, 5, true);
        n.check(() -> n.ok(hold(n, Move.NOVA, Press.TAP), "Held"));
        n.finish(Press.HOLD + ForceGeometry.CAGE_EVERY * ForceGeometry.CAGE_PANES + 4, () -> {
            n.ok(Panes.theirs(n.p, Pane.Kind.CAGE).size() == ForceGeometry.CAGE_PANES, "Six of them: " + Panes.theirs(n.p, Pane.Kind.CAGE).size());
            n.ok(Panes.out(n.p) == 1, "and they count as one");
        });
    }

    @GameTest(template = T, batch = "forcework.clear")
    public static void sneakingItAllGoesClearAgain(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            Pane q = wall(n);
            LivingEntity foe = n.foe(0, 5, true);
            Panes.strike(q, 38, foe.getEyePosition(), foe);
            InvisibilityService.toggleFade(n.p); InvisibilityService.addExposure(n.p, 50);
            n.ok(!q.clear() && InvisibilityService.exposure(n.p) > 30, "Found, the pair of them");
            n.ok(press(n, Move.NOVA, Press.SNEAK) && q.clear() && InvisibilityService.exposure(n.p) == 0, "Good as new");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "forcework.things")
    public static void aChestCanBeHiddenAndAWallCannot(GameTestHelper h) {
        NewHero n = hero(h, 10);
        BlockPos at = BlockPos.containing(n.at(5, 2, 5));
        n.check(() -> {
            h.getLevel().setBlockAndUpdate(at, Blocks.CHEST.defaultBlockState());
            n.look(Vec3.atCenterOf(at));
            n.ok(press(n, Move.FADE, Press.SNEAK) && HiddenThings.hidden(h.getLevel(), at), "It's gone, for anyone else: " + n.told);
            n.ok(press(n, Move.FADE, Press.SNEAK) && !HiddenThings.hidden(h.getLevel(), at), "and back");
            h.getLevel().setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            n.ok(!press(n, Move.FADE, Press.SNEAK), "Never a bit of the hill");
            h.getLevel().removeBlock(at, false);
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "forcework.faded", timeoutTicks = 120)
    public static void whatHitsThemShowsThemAndHurtsHalfAsMuch(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            LivingEntity foe = n.foe(0, 3, true);
            InvisibilityService.toggleFade(n.p);
            n.ok(InvisibilityService.clear(n.p), "Gone, and nothing to see");
            n.p.hurt(n.p.damageSources().mobAttack(foe), 6);
            near(n, NewHero.hurt(n.p), 3, .3, "Half as much");
            n.ok(InvisibilityService.exposure(n.p) > 0, "and it shows");
            InvisibilityService.addExposure(n.p, 200);
            n.ok(!InvisibilityService.isFaded(n.p) && InvisibilityService.justFound(n.p), "All of them found, they're standing there");
            n.ok(n.press(Move.FADE.key) != AbilityUseResult.SUCCESS, "and it's three seconds before they can go again");
        });
        n.finish(InvisibilityService.FOUND_TICKS + 4, () -> n.ok(!InvisibilityService.justFound(n.p) && n.press(Move.FADE.key) == AbilityUseResult.SUCCESS, "Now they can: " + n.told));
    }

    @GameTest(template = T, batch = "forcework.runs")
    public static void runningShowsThemALittleAndCreepingNotAtAll(GameTestHelper h) {
        NewHero n = hero(h, 10), creeps = hero(h, 10);
        n.check(() -> { creeps.p.setPos(n.at(9, 2, 2)); creeps.p.setShiftKeyDown(true); InvisibilityService.toggleFade(n.p); InvisibilityService.toggleFade(creeps.p); });
        for (int t = 1; t < 25; t++) n.after(t, () -> {
            n.p.setSprinting(true); n.p.setPos(n.p.position().add(0, 0, .15)); creeps.p.setPos(creeps.p.position().add(0, 0, .06));
        });
        n.finish(26, () -> {
            n.ok(InvisibilityService.exposure(n.p) > 4 && InvisibilityService.exposure(n.p) < 40, "Running, a little: " + InvisibilityService.exposure(n.p));
            n.ok(InvisibilityService.exposure(creeps.p) == 0, "Creeping, nothing: " + InvisibilityService.exposure(creeps.p));
            creeps.clean();
        });
    }

    // ---- The tree

    @GameTest(template = T, batch = "forcework.tree")
    public static void threeBranchesAndFivePairs(GameTestHelper h) {
        NewHero n = hero(h, 20);
        n.check(() -> {
            var nodes = SkillCatalog.nodes("invisibility");
            n.ok(nodes.size() == 30, "Thirty of them: " + nodes.size());
            n.ok(nodes.stream().filter(node -> node.evolution()).count() == 10, "ten of them in pairs");
            for (var node : nodes) if (node.active() && !node.signature()) n.ok(node.action() != null, node.id() + " has a key of its own");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "forcework.shrug")
    public static void whatWasThatDoesNotShowAtAll(GameTestHelper h) {
        NewHero n = hero(h, 10, InvisibilitySkills.WHAT_WAS_THAT);
        n.check(() -> {
            Pane q = wall(n);
            LivingEntity foe = n.foe(0, 5, true);
            n.ok(Panes.strike(q, 9, foe.getEyePosition(), foe) == 0 && q.clear(), "The first one doesn't show");
            Panes.strike(q, 9, foe.getEyePosition(), foe);
            n.ok(!q.clear(), "The second does");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "forcework.glass")
    public static void panesThatTouchAreOnePane(GameTestHelper h) {
        NewHero n = hero(h, 14, InvisibilitySkills.HOUSE_OF_GLASS);
        n.check(() -> {
            Pane a = wall(n), b = Panes.put(new Pane(n.p, Pane.Kind.WALL, a.at().add(6.8, 0, 0), new Vec3(0, 0, 1), 7, 4, a.found.most, 400));
            LivingEntity foe = n.foe(0, 5, true);
            Panes.strike(a, 20, foe.getEyePosition(), foe);
            near(n, a.found.amount(Panes.now(n.p)), 10, .1, "Half of it here");
            near(n, b.found.amount(Panes.now(n.p)), 10, .1, "and half of it there");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "forcework.skills")
    public static void squeezeOnEdgeAndNotASound(GameTestHelper h) {
        NewHero n = hero(h, 18, InvisibilitySkills.SQUEEZE, InvisibilitySkills.NOT_A_SOUND, InvisibilitySkills.ON_EDGE);
        LivingEntity foe = n.foe(0, 5, true);
        n.check(() -> {
            n.ok(n.press(InvisibilitySkills.NOT_A_SOUND) == AbilityUseResult.SUCCESS && Sore.hushed(foe), "Not a sound: " + n.told);
            n.ok(n.press(InvisibilitySkills.ON_EDGE) != AbilityUseResult.SUCCESS, "Nothing up, nothing to turn");
            n.ok(n.press(InvisibilitySkills.SQUEEZE) == AbilityUseResult.SUCCESS && NewHero.hurt(foe) == 0, "One on each side: " + n.told);
        });
        float[] had = new float[1];
        n.after(ForceSkills.SQUEEZE_TICKS + 2, () -> {
            had[0] = NewHero.hurt(foe);
            near(n, had[0], ForceSkills.squeeze(ForceMoves.tier(n.p)) * 1.5, 1, "and together");
            foe.invulnerableTime = 0;
            Pane q = wall(n);
            n.ok(n.press(InvisibilitySkills.ON_EDGE) == AbilityUseResult.SUCCESS && q.gone, "Sideways: " + n.told);
        });
        n.finish(ForceSkills.SQUEEZE_TICKS + ForceSkills.EDGE_TICKS + 5, () -> n.ok(NewHero.hurt(foe) > had[0] + 5, "and through them: " + (NewHero.hurt(foe) - had[0])));
    }

    @GameTest(template = T, batch = "forcework.along")
    public static void itWasThereAllAlong(GameTestHelper h) {
        NewHero n = new NewHero(h, ModAbilities.INVISIBILITY_ID, 18, true, InvisibilitySkills.THERE_ALL_ALONG), friend = new NewHero(h, ModAbilities.INVISIBILITY_ID, 1, true);
        n.check(() -> {
            n.ally(friend);
            friend.p.setPos(n.at(7, 2, 5));
            LivingEntity foe = n.foe(2, 5, true);
            friend.p.hurt(friend.p.damageSources().mobAttack(foe), 500);
            n.ok(friend.p.isAlive() && NewHero.hurt(friend.p) == 0, "There's a pane there: " + friend.p.getHealth());
            only(n, Pane.Kind.SAVE);
            friend.p.invulnerableTime = 0;
            n.ok(!ForceSkills.saves(n.p, friend.p), "Once a minute");
        });
        n.finish(1, friend::clean);
    }

    @GameTest(template = T, batch = "forcework.hardpush")
    public static void aHardPushTakesAllOfThem(GameTestHelper h) {
        NewHero n = hero(h, 10, InvisibilitySkills.HARD_PUSH);
        LivingEntity a = n.foe(0, 3, true), b = n.foe(0, 7, true);
        n.check(() -> n.ok(press(n, Move.PUSH, Press.TAP), "Thrown"));
        n.finish(12, () -> n.ok(NewHero.hurt(a) > NewHero.hurt(b) && NewHero.hurt(b) > 6, "Both, and only the first out of nowhere: " + NewHero.hurt(a) + ", " + NewHero.hurt(b)));
    }

    @GameTest(template = T, batch = "forcework.rebound")
    public static void whatItStopsGoesBack(GameTestHelper h) {
        NewHero n = hero(h, 10, InvisibilitySkills.REBOUND);
        LivingEntity foe = n.foe(0, 7, true);
        n.check(() -> { wall(n); n.arrow(foe, new Vec3(0, 1.2, 6), new Vec3(0, 0, -2)); });
        n.finish(20, () -> n.ok(NewHero.hurt(foe) > 0 && NewHero.hurt(n.p) == 0, "Back to whoever sent it: " + NewHero.hurt(foe)));
    }

    @GameTest(template = T, batch = "forcework.implosion")
    public static void implosionPullsThemInFirst(GameTestHelper h) {
        NewHero n = hero(h, 14, InvisibilitySkills.IMPLOSION);
        LivingEntity foe = n.foe(0, 8, false);
        double z = foe.getZ();
        n.check(() -> n.ok(press(n, Move.NOVA, Press.TAP), "Off it goes"));
        n.finish(ForceGeometry.PULL_TICKS + 8, () -> n.ok(foe.getZ() < z - 1 && NewHero.hurt(foe) > 5, "In, and then out: " + (z - foe.getZ()) + ", " + NewHero.hurt(foe)));
    }

    @GameTest(template = T, batch = "forcework.never")
    public static void finishedBeforeTheyWereFoundTheyWereNeverHere(GameTestHelper h) {
        NewHero n = hero(h, 18, InvisibilitySkills.NEVER_HERE);
        n.check(() -> {
            LivingEntity foe = n.foe(0, 3, true);
            foe.setHealth(1);
            InvisibilityService.toggleFade(n.p);
            foe.hurt(n.p.damageSources().playerAttack(n.p), 20);
            n.ok(!foe.isAlive() && InvisibilityService.isFaded(n.p) && InvisibilityService.exposure(n.p) == 0, "As good as new: " + InvisibilityService.exposure(n.p));
        });
        n.finish(1, () -> {});
    }

    // ---- What isn't written down

    @GameTest(template = T, batch = "forcework.knock")
    public static void knockKnock(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            Pane q = Panes.put(new Pane(n.p, Pane.Kind.WAIT, n.at(5, 3.1, 5), new Vec3(0, 0, 1), 2.4, 2.3, 38, 200));
            LivingEntity foe = n.foe(0, 4, true);
            foe.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            ForceHidden.knockKnock(q, foe);
            n.ok(!foe.getMainHandItem().isEmpty(), "Out in the open it's only a pane");
            for (int y = 2; y < 5; y++) for (int x : new int[] {4, 6}) h.setBlock(new BlockPos(x, y, 5), Blocks.STONE);
            ForceHidden.knockKnock(q, foe);
            n.ok(foe.getMainHandItem().isEmpty(), "In a doorway they drop what they're holding");
        });
        n.finish(1, () -> h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, n.p.getBoundingBox().inflate(10)).forEach(net.minecraft.world.entity.Entity::discard));
    }

    @GameTest(template = T, batch = "forcework.behind")
    public static void rightBehindYou(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            LivingEntity foe = n.foe(0, 1.4, true);
            foe.setYRot(0); foe.setYHeadRot(0);
            InvisibilityService.toggleFade(n.p);
            n.ok(ForceHidden.behind(n.p, foe) == 1, "Not yet");
            for (int i = 0; i < ForceHidden.COLD / 5; i++) ForceHidden.each(n.p);
            n.ok(ForceHidden.behind(n.p, foe) == 2, "They've gone cold");
            n.ok(ForceHidden.behind(n.p, foe) == 1, "and it's only the first");
        });
        n.finish(1, () -> {});
    }

    @GameTest(template = T, batch = "forcework.ends")
    public static void nothingIsLeftWhenThePowerGoes(GameTestHelper h) {
        NewHero n = hero(h, 10);
        n.check(() -> {
            wall(n);
            n.lift(3); press(n, Move.LENS, Press.AIR);
            n.ok(!Panes.theirs(n.p).isEmpty(), "Something's up");
            InvisibilityService.forget(n.p);
            n.ok(Panes.theirs(n.p).isEmpty(), "Nothing is");
        });
        n.finish(1, () -> {});
    }
}
