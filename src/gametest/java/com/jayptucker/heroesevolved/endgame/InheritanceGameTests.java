package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.duel.Duel;
import com.jayptucker.heroesevolved.combat.duel.Duel.Cut;
import com.jayptucker.heroesevolved.combat.duel.Duel.Shape;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.endgame.InheritanceGeometry.*;


/**
 * Sylar's Inheritance, rule by rule (docs/the-living-seal.md, "Inheritance"): what can be read and answered in his blows, his
 * guard and how he takes it back, his hold, the air, the cocoon, the stones, the ribs, All the Endings, his earlier second,
 * and that nothing of his outlives him.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class InheritanceGameTests {
    private interface Body { void run(EndBattle.Encounter e, Inheritance f, ServerPlayer p); }

    /** His fight, in {@code phase}, he and {@code p} standing on the open island eight blocks apart, and nothing chosen for him. */
    private static void fight(GameTestHelper h, int phase, Body body) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.toSylar(e);
            e.still(false);
            Inheritance f = e.duel;
            f.rest = 1_000_000;
            f.echoAt = 1_000_000;
            put(e, 14.5, 9.5);
            EndBattleGameTests.stand(e, p, 14.5, 17.5);
            h.assertTrue(e.sylar.getY() > e.data.floor - 8 && p.getY() > e.data.floor - 8,
                    "The island is whole where they stand: another test dug or ate it (" + e.sylar.position() + ", " + p.position() + ")");
            // Nothing an earlier fight dropped is still lying about to be counted.
            for (var left : e.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, e.sylar.getBoundingBox().inflate(60))) left.discard();
            for (int next = 2; next <= phase; next++) {
                e.sylar.setHealth(e.sylar.getMaxHealth() * (next == 2 ? 0.6F : 0.3F));
                e.phaseChange();
                h.assertTrue(e.phase == next && f.changing == 0, "Phase " + next + " begins");
                for (int i = 0; i < 200 && f.changing >= 0; i++) e.tick();
                h.assertTrue(f.changing < 0, "and he is done changing");
                f.rest = 1_000_000;
            }
            // Heart enough to stand through a whole string of his.
            p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
            heal(p);
            body.run(e, f, p);
        } finally {
            Dampening.clear();
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }
    private static void put(EndBattle.Encounter e, double x, double z) {
        e.sylar.setPos(x, e.duel.stand(x, e.data.floor + 12, z), z);
        e.sylar.setDeltaMovement(Vec3.ZERO);
    }
    private static void heal(ServerPlayer p) { p.setHealth(p.getMaxHealth()); p.invulnerableTime = 0; p.setDeltaMovement(Vec3.ZERO); }
    private static void tick(EndBattle.Encounter e, int ticks) { for (int i = 0; i < ticks; i++) e.tick(); }
    /** The same, and he chooses nothing for himself: a move that ends leaves him ready for his next, and he may take to the air. */
    private static void quietly(EndBattle.Encounter e, int ticks) { for (int i = 0; i < ticks; i++) { e.duel.rest = 1_000_000; e.tick(); } }
    private static void begin(GameTestHelper h, Inheritance f, ServerPlayer at, String id) {
        h.assertTrue(InheritanceMoves.begin(f, at, InheritanceMoves.byId(id)), "He begins " + id);
    }
    private static void power(ServerPlayer p, ResourceLocation id) { p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(id)); }
    private static void strike(EndBattle.Encounter e, ServerPlayer p, float damage) { e.sylar.invulnerableTime = 0; e.sylar.hurt(e.sylar.damageSources().playerAttack(p), damage); }
    private static float share(EndBattle.Encounter e) { return e.sylar.getHealth() / e.sylar.getMaxHealth(); }

    // ------------------------------------------------------------------ what can be read

    @GameTest(template = "rewind_empty", batch = "inherit_01", timeoutTicks = 100)
    public static void everyPowerAnswersHimStronglyInEveryPhase(GameTestHelper h) {
        for (var power : BossLocks.powers()) for (int phase = 1; phase <= 3; phase++) {
            boolean strong = false;
            for (var lock : locks(phase)) { var key = BossLocks.key(power, lock); strong |= key != null && key.strong(); }
            h.assertTrue(strong, power + " has a strong answer to him in phase " + phase);
        }
        for (var lock : locks(2)) {
            Set<BossLocks.Role> roles = new HashSet<>();
            int keys = 0;
            for (var power : BossLocks.powers()) { var key = BossLocks.key(power, lock); if (key != null) { keys++; roles.add(key.role()); } }
            h.assertTrue(keys >= 3 && roles.size() >= 2, lock + " has at least three answers in more than one role");
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "inherit_02", timeoutTicks = 100)
    public static void everyBlowCanBeReadBeforeItLands(GameTestHelper h) {
        for (int phase = 1; phase <= 3; phase++) for (List<Cut> cuts : List.of(talons(phase), flay(phase), pounces(phase), tails(phase), scissors(phase))) {
            int landed = 0;
            for (Cut cut : cuts) {
                boolean area = cut.shape() == Shape.SLAM || cut.shape() == Shape.ROUND || cut.shape() == Shape.SCYTHE;
                h.assertTrue(cut.windup() >= (area ? 12 : Duel.QUICKEST), "Phase " + phase + ": " + cut + " is never faster than anyone can move");
                h.assertTrue(cut.at() >= landed, "Phase " + phase + ": " + cut + " starts after the one before has landed");
                landed = cut.lands();
            }
        }
        for (int windup : new int[] {REND, GRAB, SECOND, HAUL, DIVE, BREATH, COCOON_TELLS, TEARS, Ghost.CLAW.windup, Ghost.TAIL.windup, Ghost.JAWS.windup, AIMS, HURL_MARK, SIPHON})
            h.assertTrue(windup >= 12, "Everything else gives " + windup + " ticks");
        for (Shape shape : Shape.values()) for (int value : new int[] {0, 9, 46, 255}) for (double inner : new double[] {0, 2.9, 4.5, 9}) for (boolean echo : new boolean[] {false, true}) {
            int seed = Inheritance.seed(shape, value, inner, echo);
            h.assertTrue(Inheritance.shape(seed) == shape && Inheritance.value(seed) == value && Math.abs(Inheritance.inner(seed) - inner) < 0.13 && Inheritance.echoed(seed) == echo, "A mark's seed says what was packed in it");
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "inherit_03", timeoutTicks = 100)
    public static void everythingHeSaysIsWritten(GameTestHelper h) {
        try (var in = InheritanceGameTests.class.getResourceAsStream("/assets/heroesevolved/lang/en_us.json");
             var code = EndBattle.class.getResourceAsStream("/com/jayptucker/heroesevolved/endgame/Inheritance.class")) {
            h.assertTrue(in != null && code != null, "The texts and his class are on the path");
            var texts = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String say : List.of("turned", "studied", "broken", "undo", "caught", "echo", "let_go", "dragged", "torn", "returned", "endings", "phase2", "phase3",
                    "catch", "caught_back", "siphon1", "siphon2", "siphon3", "shorted", "copies", "copies_broken", "hunger", "hunger_taken", "hunger_cut"))
                h.assertTrue(texts.has("endgame.heroesevolved.sylar.say." + say), "He has a line for " + say);
            for (String warn : List.of("broken", "undo", "echo", "ghost", "wings", "ghosted", "throat", "throat_you", "second", "stoop", "cocoon", "towerfall", "endings", "catch", "hurl", "siphon", "other_hand",
                    "copies", "copies_out", "supercharged", "grounded", "finger", "hunger", "hunger_you", "hunger_taken", "hunger_back"))
                h.assertTrue(texts.has("endgame.heroesevolved.sylar.warn." + warn), "Players are told about " + warn);
            h.assertTrue(texts.has("endgame.heroesevolved.sylar.all_of_him"), "His box has a name for all of him");
        } catch (java.io.IOException error) { throw new AssertionError(error); }
        h.succeed();
    }

    // ------------------------------------------------------------------ his claws and his guard

    @GameTest(template = "rewind_empty", batch = "inherit_04", timeoutTicks = 200)
    public static void hisClawsLandWhereTheyWereMarkedAndNowhereElse(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            EndBattleGameTests.stand(e, p, 14.5, 12.5);
            begin(h, f, p, "talons");
            tick(e, f.castWindup + 1);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "Standing in front of him it lands (" + p.getHealth() + ")");
            h.assertTrue(f.casting == null && f.recover > 0, "and he is open after it");
            tick(e, 60);
            heal(p);
            put(e, 14.5, 9.5);
            EndBattleGameTests.stand(e, p, 14.5, 12.5);
            begin(h, f, p, "tail");
            for (Cut cut : tails(1)) {
                // Off the ground as each sweep passes, and nothing touches them.
                while (f.castAge < cut.lands() - 1) e.tick();
                EndBattleGameTests.stand(e, p, p.getX(), p.getZ());
                p.setPos(p.position().add(0, 1.1, 0));
                e.tick();
                h.assertTrue(p.getHealth() == p.getMaxHealth(), "Jumped, the tail goes under them");
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_05", timeoutTicks = 200)
    public static void hisGuardWearsBreaksAndIsBackWhenHeStands(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            power(p, ModAbilities.PYROKINESIS_ID);
            float hp = e.sylar.getHealth();
            strike(e, p, 5);
            float worn = f.stance, took = hp - e.sylar.getHealth();
            h.assertTrue(took > 0 && worn > 0, "A blow takes health and wears his guard (" + took + ", " + worn + ")");
            f.answered(p, BossLocks.key(ModAbilities.TELEPATHY_ID, BossLocks.Lock.SHIELD));
            h.assertTrue(Math.abs(f.stance - worn - BossLocks.STRONG_AIMED * GUARD_AIMED) < 0.01, "A telepath takes a fifth of it with one aimed use (" + f.stance + ")");
            h.assertTrue(f.lock() == BossLocks.Lock.SHIELD, "His hide is the lock while he fights");
            f.wear(1);
            h.assertTrue(f.broken == BROKEN && f.undoing < 0 && f.lock() == null, "Worn through, he goes down on a knee");
            e.clock += 40;
            hp = e.sylar.getHealth();
            strike(e, p, 5);
            h.assertTrue(hp - e.sylar.getHealth() > took * 1.4F, "and takes half again as much there (" + (hp - e.sylar.getHealth()) + " after " + took + ")");
            h.assertTrue(!e.canChannel(0), "The altars have nothing to pull on while he is down");
            tick(e, BROKEN + 1);
            h.assertTrue(f.broken == 0 && f.stance == 0, "Then he stands, with it whole");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_06", timeoutTicks = 200)
    public static void onceHeTakesItBackAndCanBeCaughtWhereHeArrives(GameTestHelper h) {
        fight(h, 2, (e, f, p) -> {
            Vec3 was = e.sylar.position();
            tick(e, UNDO_BACK + 2);
            put(e, 14.5, 1.5);
            tick(e, 20);
            f.wear(1);
            h.assertTrue(f.undoing == 0 && f.broken == 0, "From the second phase on he undoes it");
            h.assertTrue(f.undoTo.distanceTo(was) < 2, "going back to where he stood three seconds ago (" + f.undoTo + ")");
            strike(e, p, 4);
            h.assertTrue(f.undoing >= 0, "Struck where he left from, nothing stops him");
            tick(e, UNDO - 4);
            strike(e, p, 4);
            h.assertTrue(f.broken == CAUGHT && f.undoing < 0, "Struck where he arrives, he is caught, and down longer");
            tick(e, CAUGHT + UNDO_BACK + 4);
            f.wear(1);
            h.assertTrue(f.broken == BROKEN && f.undoing < 0, "He only gets to do that once");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_07", timeoutTicks = 200)
    public static void leftAloneHeComesBackWithHalfAGuard(GameTestHelper h) {
        fight(h, 2, (e, f, p) -> {
            tick(e, UNDO_BACK + 2);
            f.wear(1);
            tick(e, UNDO + 1);
            h.assertTrue(f.undoing < 0 && f.broken == 0 && Math.abs(f.stance - UNDO_LEAVES) < 0.02, "Nobody was there: his guard is back, worn (" + f.stance + ")");
        });
    }

    // ------------------------------------------------------------------ his hold

    @GameTest(template = "rewind_empty", batch = "inherit_08", timeoutTicks = 200)
    public static void aFriendOrAnyPowerFreesWhoeverHeHolds(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            ServerPlayer q = EndBattleGameTests.player(h, 16);
            e.join(q);
            EndBattleGameTests.stand(e, q, 24.5, 9.5);
            seize(h, e, f, p);
            tick(e, 12);
            h.assertTrue(f.held == p, "They hang from his claw");
            strike(e, q, 30);
            h.assertTrue(f.held == null && f.reeling > 0, "A friend's blow frees them, and he reels");
            tick(e, 60);
            seize(h, e, f, p);
            tick(e, 12);
            BossLocks.markUsed(p);
            e.tick();
            h.assertTrue(f.held == null && f.reeling > 0, "So does any power of their own");
            tick(e, 60);
            // Someone else, who has used nothing (the test's ticks don't move the world's clock, so what p used is still just now).
            ServerPlayer r = EndBattleGameTests.player(h, 16);
            e.join(r);
            EndBattleGameTests.stand(e, p, 24.5, 14.5);
            seize(h, e, f, r);
            float hp = r.getHealth();
            tick(e, HOLDS + 1);
            h.assertTrue(f.held == null && r.getHealth() < hp - THROWN && r.getDeltaMovement().length() > 0.8, "With neither, he throws them (" + hp + " to " + r.getHealth() + ")");
        });
    }
    private static void seize(GameTestHelper h, EndBattle.Encounter e, Inheritance f, ServerPlayer p) {
        put(e, 14.5, 9.5);
        EndBattleGameTests.stand(e, p, 14.5, 14.5);
        heal(p);
        f.reeling = f.recover = 0;
        begin(h, f, p, "throat");
        tick(e, GRAB);
        h.assertTrue(f.held == p, "His hand closes on whoever stood in the lane");
    }

    @GameTest(template = "rewind_empty", batch = "inherit_09", timeoutTicks = 200)
    public static void aStrongAnswerIsNeverTakenByTheThroat(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            power(p, ModAbilities.HEAVYWEIGHT_ID);
            EndBattleGameTests.stand(e, p, 14.5, 14.5);
            begin(h, f, p, "throat");
            tick(e, GRAB - 4);
            BossLocks.markUsed(p);
            tick(e, 4);
            h.assertTrue(f.held == null && p.getHealth() == p.getMaxHealth(), "Braced as it comes, it closes on nothing");
            h.assertTrue(Math.abs(f.stance - Duel.GUARD_WEARS) < 0.02, "and jars him (" + f.stance + ")");
        });
    }

    // ------------------------------------------------------------------ nobody is out of his reach

    @GameTest(template = "rewind_empty", batch = "inherit_10", timeoutTicks = 200)
    public static void nobodyIsSafeUpHighOrFarOff(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            p.setPos(14.5, e.sylar.getY() + 14, 14.5);
            f.ticks += 300;
            // (He draws lots, and from here a rock is worth throwing too: only that one is held back.)
            f.ready.put("hurl", f.ticks + 1000);
            for (int i = 0; i < 40 && (f.casting == null || !f.casting.id().equals("haul")); i++) {
                f.cancel();
                f.last = "";
                f.spells = 0;
                InheritanceMoves.choose(f, e.fighters());
            }
            h.assertTrue(f.casting != null && f.casting.id().equals("haul"), "Someone in the air is hauled down (" + (f.casting == null ? null : f.casting.id()) + ")");
            tick(e, HAUL + HAUL_PULL + 1);
            h.assertTrue(p.getY() < e.sylar.getY() + 3 && p.distanceTo(e.sylar) < 6, "to where he stands (" + p.position() + ")");
            h.assertTrue(f.casting == InheritanceMoves.TALONS, "with his claws already moving");
            f.cancel();
            heal(p);
            // Moved since the hand opened: it closes on air.
            p.setPos(14.5, e.sylar.getY() + 14, 14.5);
            begin(h, f, p, "haul");
            tick(e, HAUL - 2);
            p.setPos(p.position().add(5, 0, 0));
            tick(e, 3);
            h.assertTrue(f.hauled == null && p.getHealth() == p.getMaxHealth(), "Whoever moved in time stays up");
            // Behind a wall, thirty blocks away: he steps out of a second behind them.
            EndBattleGameTests.stand(e, p, -16.5, 9.5);
            begin(h, f, p, "second");
            tick(e, SECOND + 1);
            h.assertTrue(p.distanceTo(e.sylar) < 5 && f.casting == InheritanceMoves.TALONS, "Far off, he takes the second it would have cost him (" + e.sylar.position() + ")");
        });
    }

    // ------------------------------------------------------------------ the wings

    @GameTest(template = "rewind_empty", batch = "inherit_11", timeoutTicks = 200)
    public static void theBladesPassOverWhoeverIsBesideHim(GameTestHelper h) {
        fight(h, 2, (e, f, p) -> {
            put(e, 14.5, 9.5);
            EndBattleGameTests.stand(e, p, 14.5, 15.5);
            begin(h, f, p, "scissors");
            tick(e, scissors(2).getFirst().lands());
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "Six blocks off, the wings take them");
            f.cancel();
            heal(p);
            put(e, 14.5, 9.5);
            EndBattleGameTests.stand(e, p, 14.5, 11);
            begin(h, f, p, "scissors");
            tick(e, scissors(2).getFirst().lands());
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "Right beside him, they pass over");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_12", timeoutTicks = 200)
    public static void hisDivesKeepToTheirLanesAndHeCanBeDraggedDown(GameTestHelper h) {
        fight(h, 2, (e, f, p) -> {
            begin(h, f, p, "stoop");
            for (int i = 0; i < 80 && f.diveAge < 0; i++) e.tick();
            h.assertTrue(f.aloft >= 0 && f.diveAge == 0 && e.sylar.getY() > e.data.floor + ALOFT - 4, "He is up out of reach, and marks a lane");
            h.assertTrue(Duel.off(p.position(), f.diveIn, f.diveOut) < 0.6, "through where they stand");
            EndBattleGameTests.stand(e, p, p.getX() + 6, p.getZ());
            tick(e, DIVE + DIVE_PASS + 6);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "Off the lane, he goes by");
            h.assertTrue(f.aloft >= 0 && f.lock() == BossLocks.Lock.OUT_OF_REACH, "Up there he is out of reach");
            var key = BossLocks.key(ModAbilities.TELEKINESIS_ID, BossLocks.Lock.OUT_OF_REACH);
            for (int i = 0; i < 3; i++) f.answered(p, key);
            h.assertTrue(f.aloft < 0 && f.falling >= 0, "Three aimed holds drag him out of the sky");
            tick(e, FALLS + 1);
            h.assertTrue(f.broken > CAUGHT - 5 && e.sylar.getY() < e.data.floor + 4, "and he hits the island (" + e.sylar.position() + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_13", timeoutTicks = 200)
    public static void theBreathSweepsAndLeavesTheGroundBurning(GameTestHelper h) {
        fight(h, 2, (e, f, p) -> {
            begin(h, f, p, "breath");
            tick(e, BREATH + BREATH_SWEEPS + 1);
            h.assertTrue(p.getHealth() < p.getMaxHealth() && !f.burns.isEmpty(), "In front of it they burn, and so does the ground");
            f.recover = 0;
            Vec3 at = f.burns.getLast().at;
            EndBattleGameTests.stand(e, p, at.x, at.z);
            heal(p);
            tick(e, 14);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "What it leaves burns whoever stands in it");
            tick(e, BURNS);
            h.assertTrue(f.burns.isEmpty(), "and goes out");
            EndBattleGameTests.stand(e, p, e.sylar.getX(), e.sylar.getZ() + 6);
            begin(h, f, p, "breath");
            heal(p);
            p.setRemainingFireTicks(0);
            EndBattleGameTests.stand(e, p, e.sylar.getX(), e.sylar.getZ() - 6);
            tick(e, BREATH + BREATH_SWEEPS + 1);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "Behind him there is nothing to dodge");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_14", timeoutTicks = 200)
    public static void theCocoonMendsHisGuardUnlessItIsBroken(GameTestHelper h) {
        fight(h, 2, (e, f, p) -> {
            f.undone = true;
            f.wear(0.6F);
            begin(h, f, p, "cocoon");
            tick(e, 14 + 20);
            h.assertTrue(f.cocoon > 0 && f.stance < 0.45F && f.lock() == BossLocks.Lock.SHIELD, "Inside it his guard mends (" + f.stance + ")");
            float hp = share(e);
            var key = BossLocks.key(ModAbilities.TELEPATHY_ID, BossLocks.Lock.SHIELD);
            for (int i = 0; i < 3; i++) f.answered(p, key);
            h.assertTrue(f.cocoon < 0 && f.broken == CAUGHT && share(e) < hp - 0.02F, "Broken open, it costs him, and he is down");
            tick(e, CAUGHT + 2);
            f.tornUntil = 0;
            f.wear(0.6F);
            begin(h, f, p, "cocoon");
            Vec3 at = e.sylar.position();
            EndBattleGameTests.stand(e, p, at.x, at.z + 6);
            tick(e, 14 + COCOON - 2);
            h.assertTrue(p.getHealth() == p.getMaxHealth() && f.stance == 0, "Left alone, his guard is whole");
            tick(e, 3);
            h.assertTrue(f.cocoon < 0 && p.getHealth() < p.getMaxHealth(), "and it opens on whoever is still there");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_15", timeoutTicks = 200)
    public static void aThrownStoneStandsOrGoesBack(GameTestHelper h) {
        fight(h, 2, (e, f, p) -> {
            power(p, ModAbilities.PHASING_ID);
            begin(h, f, p, "towerfall");
            h.assertTrue(f.stones.size() >= 2, "He tears loose one for each of them and one more");
            var stone = f.stones.getFirst();
            h.assertTrue(stone.to.distanceTo(p.position()) < 1.5 && EndBattle.current() == e, "The first is for where they stand");
            EndBattleGameTests.stand(e, p, 26.5, 2.5);
            for (var s : List.copyOf(f.stones)) if (s != stone && s.to.distanceTo(p.position()) < 8) f.stones.remove(s);
            quietly(e, stone.lands + 1);
            h.assertTrue(p.getHealth() == p.getMaxHealth() && !f.piles.isEmpty(), "It falls where it was marked, and stands there");
            var cell = f.piles.getFirst().cells().getFirst();
            h.assertTrue(!e.level.getBlockState(cell).isAir(), "as real stone");
            quietly(e, 70);
            f.recover = 0;
            begin(h, f, p, "towerfall");
            var back = f.stones.getLast();
            tick(e, TEARS / 2);
            h.assertTrue(back.lock() == BossLocks.Lock.ROOM_WEAPON, "In the air it can be turned round");
            float hp = share(e), guard = f.stance;
            back.answered(p, BossLocks.key(p, BossLocks.Lock.ROOM_WEAPON) == null ? BossLocks.key(ModAbilities.SHADE_ID, BossLocks.Lock.ROOM_WEAPON) : BossLocks.key(p, BossLocks.Lock.ROOM_WEAPON));
            h.assertTrue(back.returning == 0, "A strong answer sends it back at once");
            tick(e, RETURNS + 1);
            h.assertTrue(share(e) < hp - RETURNED * 0.8F && f.stance > guard + 0.2F, "It hits him (" + hp + " to " + share(e) + ", guard " + f.stance + ")");
            List<BlockPos> cells = f.piles.stream().flatMap(pile -> pile.cells().stream()).toList();
            e.sylar.setHealth(1);
            strike(e, p, 200);
            h.assertTrue(e.stage == EndBattle.VICTORY && e.duel == null, "The last blow ends it");
            for (BlockPos at : cells) h.assertTrue(e.level.getBlockState(at).isAir(), "and every stone he stood up is gone (" + at + ")");
        });
    }

    // ------------------------------------------------------------------ the Dragon

    @GameTest(template = "rewind_empty", batch = "inherit_16", timeoutTicks = 200)
    public static void theDragonRepeatsHimAndItsRibsHoldEveryoneIn(GameTestHelper h) {
        fight(h, 3, (e, f, p) -> {
            h.assertTrue(f.ribs > RIBS_RISE && f.piles.size() >= 3, "The ribs are up, and there is stone to stand behind (" + f.piles.size() + ")");
            Vec3 c = f.anchor();
            p.setPos(c.x + 20, c.y + 1, c.z + 0.5);
            e.tick();
            p.setPos(c.x + RIBS + 0.5, c.y + 1, c.z + 0.5);
            e.tick();
            h.assertTrue(p.getDeltaMovement().x < -0.3, "Nobody walks out through them (" + p.getDeltaMovement() + ")");
            f.clearPiles();
            put(e, 14.5, 9.5);
            EndBattleGameTests.stand(e, p, 14.5, 12.5);
            begin(h, f, p, "talons");
            tick(e, f.castWindup);
            h.assertTrue(f.ghost == Ghost.CLAW, "What he does, it does after him");
            heal(p);
            EndBattleGameTests.stand(e, p, f.ghostAt.x, f.ghostAt.z);
            tick(e, Ghost.CLAW.windup - 1);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "Not before it was marked to");
            tick(e, 1);
            h.assertTrue(p.getHealth() < p.getMaxHealth() - 5, "and heavier than he did (" + p.getHealth() + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_17", timeoutTicks = 300)
    public static void allTheEndingsOnlyEndsWhatItCanSee(GameTestHelper h) {
        fight(h, 3, (e, f, p) -> {
            ServerPlayer open = EndBattleGameTests.player(h, 16), wall = EndBattleGameTests.player(h, 16);
            e.join(open);
            e.join(wall);
            power(open, ModAbilities.TELEPATHY_ID);
            power(wall, ModAbilities.PHASING_ID);
            begin(h, f, p, "endings");
            tick(e, 8 + ENDINGS - 6);
            Vec3 c = f.anchor(), at = f.piles.getFirst().at(), out = Duel.flat(at.subtract(c));
            // Behind the stone, in its shadow; in the open; and in the open with a wall to put up.
            Vec3 light = e.sylar.getEyePosition();
            Vec3 behind = null;
            for (double d = 0.8; d < 4 && behind == null; d += 0.2) for (double s = -1; s <= 1; s += 0.25) {
                Vec3 spot = at.add(out.scale(d)).add(new Vec3(-out.z, 0, out.x).scale(s));
                EndBattleGameTests.stand(e, p, spot.x, spot.z);
                if (e.level.noCollision(p) && !EndMoves.seen(e.level, light, p.getEyePosition()) && !EndMoves.seen(e.level, light, p.getBoundingBox().getCenter())) { behind = p.position(); break; }
            }
            h.assertTrue(behind != null, "There is somewhere to stand behind a fallen stone");
            EndBattleGameTests.stand(e, open, c.x + 7, c.z - 0.5);
            EndBattleGameTests.stand(e, wall, c.x - 7, c.z - 0.5);
            heal(p); heal(open); heal(wall);
            tick(e, 2);
            BossLocks.markUsed(wall);
            int piles = f.piles.size();
            tick(e, 6);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "Behind stone they are not there to be ended (" + p.getHealth() + ")");
            h.assertTrue(open.getHealth() < open.getMaxHealth() - 10, "In the open it is nearly everything (" + open.getHealth() + ")");
            h.assertTrue(wall.getHealth() == wall.getMaxHealth(), "Answered in time, it goes round (" + wall.getHealth() + ")");
            h.assertTrue(f.piles.size() == piles - 1, "The stone that stood in the way is gone");
            tick(e, FALLS + 2);
            h.assertTrue(f.broken > EMPTIED - 8, "It took everything he had: he is down");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_18", timeoutTicks = 300)
    public static void anAltarsChainsStopAllTheEndings(GameTestHelper h) {
        fight(h, 3, (e, f, p) -> {
            begin(h, f, p, "endings");
            tick(e, 60);
            h.assertTrue(f.ending > 0 && e.canChannel(0), "He holds it over the middle, and the altars can reach him");
            float hp = share(e);
            e.overloaded(0, p);
            h.assertTrue(f.ending < 0 && f.falling >= 0 && share(e) < hp, "The chains pull him out of the air");
            tick(e, FALLS + 1);
            h.assertTrue(f.broken > CHAINED - 5 && p.getHealth() == p.getMaxHealth(), "onto a knee, and nothing ever comes");
        });
    }

    // ------------------------------------------------------------------ his own time

    @GameTest(template = "rewind_empty", batch = "inherit_19", timeoutTicks = 300)
    public static void anEarlierSecondOfHimMakesTheSameBlowsLighter(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            EndBattleGameTests.stand(e, p, 14.5, 12.5);
            f.echoAt = 0;
            begin(h, f, p, "talons");
            tick(e, talons(1).getFirst().lands());
            float full = p.getMaxHealth() - p.getHealth();
            EndBattleGameTests.stand(e, p, 30.5, 9.5);
            tick(e, f.castWindup - f.castAge + RECOVER_HEAVY + 1);
            h.assertTrue(f.echo != null && f.echo.body.again(), "After his breath an earlier second of him stands where he began");
            Vec3 mark = f.echo.string.getFirst().mark(), way = f.echo.string.getFirst().facing();
            EndBattleGameTests.stand(e, p, mark.x + way.x * 2, mark.z + way.z * 2);
            heal(p);
            tick(e, ECHO_AFTER + talons(1).getFirst().lands());
            float half = p.getMaxHealth() - p.getHealth();
            h.assertTrue(half > 0 && Math.abs(half - full * ECHO_DAMAGE) < full * 0.12F, "The same blow, about half as hard (" + half + " of " + full + ")");
            var body = f.echo.body;
            h.assertTrue(!body.hurt(body.damageSources().playerAttack(p), 50), "Nothing can be done to it: it already happened");
            EndBattleGameTests.stand(e, p, 30.5, 9.5);
            tick(e, 120);
            h.assertTrue(f.echo == null && body.isRemoved(), "and then it is over");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_20", timeoutTicks = 200)
    public static void aDampenerTakesHisGiftsAndLeavesHisClaws(GameTestHelper h) {
        fight(h, 2, (e, f, p) -> {
            tick(e, UNDO_BACK + 2);
            begin(h, f, p, "towerfall");
            tick(e, 5);
            Dampening.quiet(p, e.sylar, 400);
            h.assertTrue(f.dampened(), "He is dampened");
            e.tick();
            h.assertTrue(f.casting == null, "The stones go out of his hands");
            Set<String> chosen = new HashSet<>();
            for (int i = 0; i < 60; i++) {
                f.cancel();
                f.ready.clear();
                f.last = "";
                f.spells = 0;
                p.setPos(14.5, p.getY(), i % 2 == 0 ? 15.5 : 24.5);
                put(e, 14.5, 9.5);
                InheritanceMoves.choose(f, e.fighters());
                if (f.casting != null) chosen.add(f.casting.id());
            }
            h.assertTrue(!chosen.isEmpty() && !chosen.contains("second") && !chosen.contains("haul") && !chosen.contains("towerfall"), "He fights on with what is on him: " + chosen);
            f.cancel();
            f.wear(1);
            h.assertTrue(f.broken == BROKEN && f.undoing < 0, "and can't take his guard back");
        });
    }

    // ------------------------------------------------------------------ what he took from other people

    /** An arrow of {@code p}'s, on its way to the middle of him from beside them. */
    private static net.minecraft.world.entity.projectile.Projectile shot(EndBattle.Encounter e, ServerPlayer p, net.minecraft.world.entity.projectile.Projectile shot) {
        Vec3 from = p.getEyePosition(), way = e.sylar.getBoundingBox().getCenter().subtract(from).normalize();
        shot.setPos(from);
        shot.setOwner(p);
        shot.setDeltaMovement(way.scale(3));
        e.level.addFreshEntity(shot);
        return shot;
    }
    private static net.minecraft.world.entity.projectile.Arrow arrow(EndBattle.Encounter e, ServerPlayer p) {
        var arrow = new net.minecraft.world.entity.projectile.Arrow(e.level, p, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW));
        arrow.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.ALLOWED;
        return (net.minecraft.world.entity.projectile.Arrow) shot(e, p, arrow);
    }
    /** Whether he takes {@code shot} out of the air on its way to him. */
    private static boolean meets(EndBattle.Encounter e, net.minecraft.world.entity.projectile.Projectile shot) {
        return InheritanceGifts.meets(e.level, shot, shot.position(), shot.position().add(shot.getDeltaMovement().scale(6)));
    }
    private static int lying(EndBattle.Encounter e, net.minecraft.world.item.Item item) {
        return e.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, e.sylar.getBoundingBox().inflate(40), i -> i.getItem().is(item)).stream().mapToInt(i -> i.getItem().getCount()).sum();
    }

    @GameTest(template = "rewind_empty", batch = "inherit_23", timeoutTicks = 200)
    public static void whatIsShotAtHimGoesBackDownItsLane(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            var arrow = arrow(e, p);
            var bullet = (net.minecraft.world.entity.projectile.Projectile) com.jayptucker.heroesevolved.weapons.PowerWeapons.testBullet(e.level, 0);
            shot(e, p, bullet);
            h.assertTrue(meets(e, arrow) && meets(e, bullet), "An arrow and a bullet both stop in front of him");
            h.assertTrue(f.casting == InheritanceGifts.CATCH && arrow.getDeltaMovement().lengthSqr() == 0 && InheritanceGifts.holds(e.level, bullet), "He is holding them");
            Vec3 stood = p.getBoundingBox().getCenter();
            while (f.aimsAt < 0 && f.castAge < 60) e.tick();
            h.assertTrue(f.castWindup - f.castAge == AIMS && f.castAge >= GATHERS_LEAST, "Then he aims, for " + AIMS + " ticks");
            EndBattleGameTests.stand(e, p, 18.5, 17.5);
            tick(e, AIMS + 2);
            h.assertTrue(arrow.getOwner() == e.sylar && bullet.getOwner() == e.sylar && arrow.getDeltaMovement().length() > 2, "and lets them go");
            Vec3 way = arrow.getDeltaMovement().normalize();
            h.assertTrue(stood.subtract(arrow.position()).normalize().dot(way) > 0.99, "at where they stood when he aimed, not where they are");
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "Nobody who left the lane is touched");
            // In the way of both: one blow for the handful, and it is what the lane says rather than what the gun does.
            h.assertTrue(InheritanceGifts.strikes(arrow, p) && InheritanceGifts.strikes(bullet, p), "What they strike is his fight's business");
            float took = p.getMaxHealth() - p.getHealth();
            p.setHealth(p.getMaxHealth());
            f.harm(p, SHOT_DAMAGE + SHOT_EACH, false);
            float one = p.getMaxHealth() - p.getHealth();
            h.assertTrue(took > 0 && Math.abs(took - one) < 0.01F, "One blow for both of them (" + took + ", and one is " + one + ")");
            h.assertTrue(arrow.isRemoved() && bullet.isRemoved() && lying(e, net.minecraft.world.item.Items.ARROW) == 1, "The arrow is there to pick up again");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_24", timeoutTicks = 200)
    public static void hisHandsHaveToBeFreeToCatch(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            var pearl = new net.minecraft.world.entity.projectile.ThrownEnderpearl(e.level, p);
            h.assertTrue(!meets(e, shot(e, p, pearl)), "He leaves a pearl alone");
            pearl.discard();
            begin(h, f, p, "talons");
            h.assertTrue(!meets(e, arrow(e, p)), "In the middle of a blow he catches nothing");
            f.cancel();
            f.wear(1);
            h.assertTrue(!meets(e, arrow(e, p)), "nor on his knees");
            tick(e, UNDO_BACK + 4);
            f.cancel();
            f.broken = f.recover = f.reeling = 0;
            Dampening.quiet(p, e.sylar, 60);
            h.assertTrue(!meets(e, arrow(e, p)), "nor dampened");
            Dampening.clear();
            e.sylar.removeEffect(com.jayptucker.heroesevolved.registry.ModItems.DAMPENED);
            h.assertTrue(f.undoing >= 0 || meets(e, arrow(e, p)), "and with his hands free he does");
            if (f.casting == InheritanceGifts.CATCH) {
                f.stagger(REELS);
                h.assertTrue(f.rounds.isEmpty() && lying(e, net.minecraft.world.item.Items.ARROW) >= 1, "Struck hard enough, he drops it");
                h.assertTrue(!meets(e, arrow(e, p)), "and can't take another while he reels");
            }
        });
    }

    /** The user, December 23, 2026: he blocks bullets in all of his fights, Nullifier rounds too. */
    @GameTest(template = "rewind_empty", batch = "inherit_24b", timeoutTicks = 200)
    public static void noBulletReachesHimUnlessHeIsOpen(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            var nullifier = com.jayptucker.heroesevolved.weapons.PowerWeapons.DAMPENER_GUN;
            // With his hands free it is caught with the rest, and goes back down its lane.
            var caught = bullet(e, p, nullifier);
            h.assertTrue(meets(e, caught) && f.casting == InheritanceGifts.CATCH && InheritanceGifts.holds(e.level, caught), "He catches a Nullifier's round like any other");
            f.cancel();
            float health = e.sylar.getHealth();
            // Straight through TaCZ's own hit, in the middle of a blow, out of breath, and between two handfuls.
            Runnable[] busy = {() -> begin(h, f, p, "talons"), () -> f.recover = 20, () -> f.ready.put("catch", f.ticks + 1000)};
            for (int i = 0; i < busy.length; i++) {
                f.cancel();
                f.recover = 0;
                busy[i].run();
                for (var gun : List.of(nullifier, com.jayptucker.heroesevolved.weapons.PowerWeapons.AGENT_RIFLE)) {
                    var shot = bullet(e, p, gun);
                    h.assertTrue(!meets(e, shot), "Busy (" + i + "), he doesn't take it out of the air");
                    shot.tick();
                    h.assertTrue(shot.isRemoved(), "it never gets past him (" + i + ", " + gun + ", now at " + shot.position() + " from " + e.sylar.position() + ")");
                    h.assertTrue(!Dampening.struck(e.sylar) && e.sylar.getHealth() == health, "but breaks on him and does nothing (" + i + ", " + gun + ", " + e.sylar.getHealth() + " of " + health + ")");
                }
            }
            f.cancel();
            f.recover = 0;
            f.stagger(REELS);
            bullet(e, p, nullifier).tick();
            h.assertTrue(Dampening.struck(e.sylar) && f.dampened(), "While he reels it lands, and his gifts go quiet");
            f.reeling = 0;
            var next = bullet(e, p, com.jayptucker.heroesevolved.weapons.PowerWeapons.AGENT_RIFLE);
            h.assertTrue(InheritanceGifts.turnsAside(e.level, next, e.sylar), "but not his hide: the next one breaks on him");
            Dampening.quiet(p, e.sylar, 60);
            next = bullet(e, p, com.jayptucker.heroesevolved.weapons.PowerWeapons.AGENT_RIFLE);
            h.assertTrue(!InheritanceGifts.turnsAside(e.level, next, e.sylar), "Silenced by a power, he stops nothing");
            next.discard();
            Dampening.clear();
            e.sylar.removeEffect(com.jayptucker.heroesevolved.registry.ModItems.DAMPENED);
        });
    }
    /** The user's rule holds for all of him: no bullet lands on a copy either, a Nullifier's included. */
    @GameTest(template = "rewind_empty", batch = "inherit_29", timeoutTicks = 200)
    public static void hisCopiesStopBulletsToo(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            f.ticks = Math.max(f.ticks, COPIES_FROM);
            begin(h, f, p, "copies");
            quietly(e, SPLIT + 1);
            h.assertTrue(f.copies.size() == 1, "One of him is out");
            var copy = f.copies.getFirst();
            for (var gun : List.of(com.jayptucker.heroesevolved.weapons.PowerWeapons.DAMPENER_GUN, com.jayptucker.heroesevolved.weapons.PowerWeapons.AGENT_RIFLE)) {
                var shot = bullet(e, p, gun);
                h.assertTrue(InheritanceGifts.turnsAside(e.level, shot, copy.self) && shot.isRemoved(), "A round of " + gun + " breaks on it");
                h.assertTrue(copy.stance == 0 && !Dampening.struck(copy.self), "and does nothing to it");
            }
        });
    }

    /** A round of {@code gun}'s a few blocks from him, on its way and there within the tick. */
    private static net.minecraft.world.entity.projectile.Projectile bullet(EndBattle.Encounter e, ServerPlayer p, ResourceLocation gun) {
        // (TaCZ moves the box it tests by five of the target's last steps, and put() was one very long step.)
        e.sylar.setOldPosAndRot();
        Vec3 chest = e.sylar.getBoundingBox().getCenter(), from = chest.add(p.getEyePosition().subtract(chest).normalize().scale(4));
        return com.jayptucker.heroesevolved.story.sylar.SylarBulletGameTests.round(e.level, p, gun, from, chest);
    }

    @GameTest(template = "rewind_empty", batch = "inherit_25", timeoutTicks = 200)
    public static void whatSomeoneSendsBackAgainHurtsHim(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            var arrow = arrow(e, p);
            h.assertTrue(meets(e, arrow), "Caught");
            for (int i = 0; i < 80 && arrow.getOwner() != e.sylar; i++) e.tick();
            h.assertTrue(arrow.getOwner() == e.sylar, "and thrown");
            float guard = f.stance;
            arrow.setOwner(p);
            h.assertTrue(!InheritanceGifts.strikes(arrow, e.sylar), "Turned by somebody it is an ordinary arrow of theirs again");
            h.assertTrue(f.stance > guard, "and his guard feels it");
            h.assertTrue(!meets(e, arrow), "He doesn't catch the same handful twice over");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_26", timeoutTicks = 200)
    public static void tornGroundIsThrownOneAtATimeAndCanGoBack(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            power(p, ModAbilities.PHASING_ID);
            begin(h, f, p, "hurl");
            h.assertTrue(f.rocks.size() == rocks(1), "Three of them out of the ground");
            var first = f.rocks.getFirst();
            while (!first.marked() && f.castAge < 60) e.tick();
            h.assertTrue(first.leaves + HURL_FLIES - f.castAge >= HURL_MARK - 1, "Each is marked well before it lands (" + f.castAge + " of " + first.leaves + ")");
            h.assertTrue(first.to.distanceTo(p.position()) < 1.5, "where they stand");
            EndBattleGameTests.stand(e, p, 22.5, 17.5);
            while (f.rocks.contains(first) && f.castAge < 90) e.tick();
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "Off the mark nothing touches them");
            var next = f.rocks.getFirst();
            h.assertTrue(next.lock() == BossLocks.Lock.ROOM_WEAPON, "One in the air is a thing a power can take hold of");
            float hp = share(e);
            next.answered(p, BossLocks.key(p, BossLocks.Lock.ROOM_WEAPON) == null ? BossLocks.key(ModAbilities.SHADE_ID, BossLocks.Lock.ROOM_WEAPON) : BossLocks.key(p, BossLocks.Lock.ROOM_WEAPON));
            tick(e, RETURNS + 1);
            h.assertTrue(share(e) < hp && !f.rocks.contains(next), "It goes back into him");
            heal(p);
            f.cancel();
            h.assertTrue(f.rocks.isEmpty(), "Broken off, he drops the rest");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_27", timeoutTicks = 300)
    public static void aChargedSuitIsEmptiedOnlyOnTheMark(GameTestHelper h) {
        fight(h, 1, (e, f, p) -> {
            var siphon = InheritanceMoves.byId("siphon");
            f.ticks = Math.max(f.ticks, 200);
            h.assertTrue(siphon.want().of(f, p, 8) == 0, "He has no use for it while nobody wears anything charged");
            var suit = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COMPASS);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, suit);
            var cell = com.jayptucker.heroesevolved.grid.TestMachines.power(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), 100_000, 80_000);
            h.assertTrue(siphon.want().of(f, p, 8) > 0, "Someone in a charged suit is another matter");
            begin(h, f, p, "siphon");
            EndBattleGameTests.stand(e, p, 20.5, 17.5);
            tick(e, SIPHON + 1);
            h.assertTrue(cell.getEnergyStored() == 80_000 && p.getHealth() == p.getMaxHealth() && f.laughing == 0, "Off the mark they keep all of it");
            f.recover = 0;
            begin(h, f, p, "siphon");
            float blows = f.strength();
            tick(e, SIPHON + 1);
            h.assertTrue(cell.getEnergyStored() == 0 && p.getHealth() < p.getMaxHealth(), "On it, the suit is empty (" + cell.getEnergyStored() + ")");
            h.assertTrue(f.laughing > 0 && f.strength() > blows, "He laughs, and hits harder for what he took");
            for (int i = 0; i < 80 && f.laughing > 0; i++) { h.assertTrue(f.casting == null, "He laughs wide open"); e.tick(); }
            h.assertTrue(f.laughing == 0, "and gets over it");
            cell.receiveEnergy(50_000, false);
            tick(e, 1);
            h.assertTrue(cell.getEnergyStored() == 0, "Nothing fills it again straight away (" + cell.getEnergyStored() + ")");
            f.rest = 1_000_000;
            for (int i = 0; i < SIPHON_KEEPS; i++) { EndBattleGameTests.stand(e, p, 14.5, 17.5); quietly(e, 1); }
            // Current is an electrokinetic's before it is his.
            power(p, ModAbilities.ELECTROKINESIS_ID);
            cell.receiveEnergy(50_000, false);
            heal(p);
            begin(h, f, p, "siphon");
            tick(e, 8);
            BossLocks.markUsed(p);
            tick(e, SIPHON);
            h.assertTrue(cell.getEnergyStored() == 50_000 && f.reeling > 0, "Pushed back up his own arm, it staggers him (" + cell.getEnergyStored() + ", " + f.reeling + ")");
        });
    }

    // ------------------------------------------------------------------ the ending, the console

    @GameTest(template = "rewind_empty", batch = "inherit_21", timeoutTicks = 200)
    public static void hisLastCutStartsFromAnythingHeIsDoing(GameTestHelper h) {
        fight(h, 2, (e, f, p) -> {
            begin(h, f, p, "stoop");
            tick(e, 40);
            h.assertTrue(f.aloft >= 0, "Struck down out of the air");
            e.sylar.setHealth(1);
            strike(e, p, 200);
            h.assertTrue(e.stage == EndBattle.VICTORY && e.duel == null && e.sylar.isAlive(), "The last cut begins with him still in one piece");
            for (int i = 0; i < 40; i++) e.tick();
            h.assertTrue(e.stage == EndBattle.VICTORY && p.getHealth() == p.getMaxHealth(), "and nothing of the fight goes on under it");
        });
    }

    @GameTest(template = "rewind_empty", batch = "inherit_22", timeoutTicks = 400)
    public static void everyMoveOfHisStartsFromTheConsole(GameTestHelper h) {
        fight(h, 3, (e, f, p) -> {
            for (int i = 0; i < InheritanceMoves.ALL.size(); i++) {
                put(e, 14.5, 9.5);
                EndBattleGameTests.stand(e, p, 14.5, 14.5);
                heal(p);
                String said = EndBattle.operatorMove(p, i);
                h.assertTrue(f.casting != null && said.contains(Inheritance.OPERATOR.get(i)), Inheritance.OPERATOR.get(i) + ": " + said);
                tick(e, 6);
            }
            int guard = Inheritance.OPERATOR.indexOf("guard");
            f.cancel();
            f.undone = true;
            h.assertTrue(EndBattle.operatorMove(p, guard).contains("breaks") && f.broken > 0, "His guard can be broken from it");
            h.assertTrue(EndBattle.sylarStatus().startsWith("Phase 3"), "and it says where he is (" + EndBattle.sylarStatus() + ")");
        });
    }
}
