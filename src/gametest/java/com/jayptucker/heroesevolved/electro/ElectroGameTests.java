package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/**
 * The circuit and the five moves that do something to it: a strike lays a line and takes a rung, an open line harms nobody,
 * closing it strikes everyone on it on one tick, and what each of the six presses does. The tree is in
 * {@link ElectroTreeGameTests}, the fighting style in {@link ElectroCombatGameTests}, metal and water in
 * {@link ConductionGameTests}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ElectroGameTests {
    static final String CHAIN = "electro_chain_lightning", BALL = "electro_ball_lightning", SHORT = "electro_storm_surge", RIDE = "electro_ride_the_lightning",
            STRIKE = "electro_thunderstrike";

    static NewHero hero(GameTestHelper h, int level, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "electrokinesis_" + nodes[i];
        NewHero hero = new NewHero(h, ModAbilities.ELECTROKINESIS_ID, level, ids);
        Rungs.RUNGS.fill(hero.p);
        return hero;
    }
    static void hold(NewHero hero, String move) { hero.ready(); AbilityUseResult r = hero.press(move); hero.ok(r == AbilityUseResult.SUCCESS, move + " casts: " + r + " (" + hero.told + ")"); }
    static void tap(NewHero hero, String move) { hold(hero, move); hero.release(move); }
    static void at(NewHero hero, LivingEntity foe) { hero.look(foe.getBoundingBox().getCenter()); }
    /** A line laid without its bolts. */
    static void line(NewHero hero, LivingEntity... foes) { for (LivingEntity t : foes) hero.ok(Circuit.link(hero.p, t, 1, false), "Fixture: " + t + " goes on the line (" + Rungs.RUNGS.home(hero.p) + " rungs home)"); }
    static boolean near(double a, double b, double by) { return Math.abs(a - b) <= by; }

    // ---- The rule

    /** Two bolts, two foes, one line that harms nobody; a palm to the floor, and both are struck on the same tick, by the sum of it. */
    /** The console's row: rungs home, the Arc Flash, foes on the line, and all of it let go with nobody struck. */
    @GameTest(template = "rewind_empty", batch = "electro.admin", timeoutTicks = 60)
    public static void theConsoleLaysALineAndLetsItGo(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 4, true);
        var server = h.getLevel().getServer();
        hero.finish(2, () -> {
            var row = AdminEvents.describe(server, hero.p).stream().filter(e -> e.id().equals("circuits")).findFirst().orElseThrow();
            hero.ok(row.starts().size() == ElectroAdmin.STARTS.length && row.scope().length() <= 128, "Its row, with every control");
            Rungs.RUNGS.pool(hero.p).amount = 0;
            hero.ok(AdminEvents.start(server, hero.p, "circuits", 0).contains("every rung") && Rungs.RUNGS.home(hero.p) >= 3, "Every rung home: " + Rungs.RUNGS.home(hero.p));
            hero.ok(AdminEvents.start(server, hero.p, "circuits", 1).contains("ready") && Rungs.RUNGS.ready(hero.p), "The Arc Flash is ready");
            hero.ok(AdminEvents.start(server, hero.p, "circuits", 2).contains("1 foe") && Circuit.on(hero.p, foe), "It is on the line");
            hero.ok(AdminEvents.describe(server, hero.p).stream().anyMatch(e -> e.id().equals("circuits") && e.active()), "Active now");
            hero.ok(AdminEvents.start(server, null, "circuits", 2).contains("elect an online player"), "It needs a player");
            AdminEvents.cancel(server, hero.p, "circuits");
            hero.ok(!Circuit.open(hero.p) && hurt(foe) == 0, "Cancel lets go of it, and nobody is struck: " + hurt(foe));
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.line", timeoutTicks = 120)
    public static void aBoltLeavesALineThatHarmsNobodyUntilItCloses(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager one = hero.foe(-1.5, 5, true), two = hero.foe(2, 6, true);
        float[] before = new float[2];
        hero.check(() -> { at(hero, one); tap(hero, CHAIN); hero.ok(hurt(one) == 0, "The hit waits for the return stroke"); });
        hero.after(LEADER_TICKS + 2, () -> {
            hero.ok(near(hurt(one), BOLT * NewPowers.grown(5), .6), "The bolt lands as its stroke is drawn: " + hurt(one));
            hero.ok(Circuit.on(hero.p, one) && Rungs.RUNGS.home(hero.p) == 2, "It is on the line, for a rung: " + Rungs.RUNGS.home(hero.p));
            at(hero, two); tap(hero, CHAIN);
        });
        hero.after(LEADER_TICKS * 2 + 5, () -> {
            hero.ok(Circuit.foes(hero.p).equals(java.util.List.of(one, two)), "The line runs on from the last: " + Circuit.foes(hero.p));
            before[0] = hurt(one); before[1] = hurt(two);
        });
        hero.after(40, () -> {
            hero.ok(hurt(one) == before[0] && hurt(two) == before[1], "An open line harms nobody");
            tap(hero, SHORT);
        });
        hero.after(40 + PALM_DOWN, () -> hero.ok(hurt(one) == before[0] && hurt(two) == before[1], "Not before the front has run"));
        hero.finish(40 + PALM_DOWN + CLOSE_FRONT + 2, () -> {
            double each = closing(2, 1) * NewPowers.grown(5);
            hero.ok(near(hurt(one) - before[0], each, .7) && near(hurt(two) - before[1], each, .7), "Both take the weight of both, " + each + ": " + (hurt(one) - before[0]) + ", " + (hurt(two) - before[1]));
            hero.ok(!Circuit.open(hero.p) && Rungs.RUNGS.home(hero.p) == 3, "and every rung flies home: " + Rungs.RUNGS.home(hero.p));
        });
    }

    /** The same foe again: the line winds round it, and it takes the whole weight by itself. A rung each, and with none left a bolt is only a bolt. */
    @GameTest(template = "rewind_empty", batch = "electro.wind", timeoutTicks = 140)
    public static void strikingTheSameFoeWindsTheLineRoundIt(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 5, true);
        for (int i = 0; i < 4; i++) hero.after(1 + i * 12, () -> { at(hero, foe); tap(hero, CHAIN); });
        hero.after(48, () -> {
            hero.ok(Circuit.turns(hero.p, foe) == 3, "Three turns, for three rungs: " + Circuit.turns(hero.p, foe));
            hero.ok(hurt(foe) > BOLT * 3.6, "The fourth still struck: " + hurt(foe));
            hero.ok(hero.told.contains("rung"), "and said why it left nothing: " + hero.told);
        });
        float[] before = new float[1];
        hero.after(49, () -> { before[0] = hurt(foe); tap(hero, SHORT); });
        hero.finish(50 + PALM_DOWN + CLOSE_FRONT + 2, () -> {
            double took = hurt(foe) - before[0], want = closing(3, 3) * NewPowers.grown(5);
            hero.ok(near(took, want, .8) && want > closing(3, 1) * 1.4, "All of it, on one body, " + want + ": " + took);
        });
    }

    /** Before the palm that closes it opens at Level 3, the last rung going out closes the line by itself. */
    @GameTest(template = "rewind_empty", batch = "electro.last_rung", timeoutTicks = 60)
    public static void belowLevelThreeTheLastRungClosesIt(GameTestHelper h) {
        NewHero hero = hero(h, 1);
        Pillager one = hero.foe(-2, 5, true), two = hero.foe(0, 5, true), three = hero.foe(2, 5, true);
        hero.check(() -> { line(hero, one, two); hero.ok(!Circuit.closing(hero.p), "Two of three: it stays open"); line(hero, three); hero.ok(Circuit.closing(hero.p), "The third closes it"); });
        hero.finish(12, () -> hero.ok(hurt(one) > 4 && near(hurt(one), hurt(three), .1) && !Circuit.open(hero.p), "Everyone on it is struck: " + hurt(one)));
    }

    /** Sixteen blocks between two of them and that piece snaps; its rung finds its own way home, three seconds later. */
    @GameTest(template = "rewind_empty", batch = "electro.snap", timeoutTicks = 120)
    public static void aLineStretchedTooFarSnapsAndGivesItsRungBack(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager one = hero.foe(0, 4, true), two = hero.foe(2, 4, true);
        hero.check(() -> { line(hero, one, two); two.setNoGravity(true); two.setPos(one.position().add(0, 18, 0)); });
        hero.after(3, () -> hero.ok(Circuit.on(hero.p, one) && !Circuit.on(hero.p, two) && hurt(two) == 0, "It snapped, and hurt nobody"));
        hero.after(20, () -> hero.ok(Rungs.RUNGS.home(hero.p) == 1, "Not home yet: " + Rungs.RUNGS.home(hero.p)));
        hero.finish(RUNG_HOME + 8, () -> hero.ok(Rungs.RUNGS.home(hero.p) == 2, "Home: " + Rungs.RUNGS.home(hero.p)));
    }

    /** Everyone on the same iron floor was on the line all along; a friend on it is lit up instead of hurt. */
    @GameTest(template = "rewind_empty", batch = "electro.metal", timeoutTicks = 60)
    public static void metalJoinsThemAndFriendsAreLitInstead(GameTestHelper h) {
        NewHero hero = hero(h, 5), friend = new NewHero(h, ModAbilities.ELECTROKINESIS_ID, 1, true);
        for (int x = 2; x <= 8; x++) for (int z = 5; z <= 9; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.IRON_BLOCK);
        Pillager struck = hero.foe(-1, 5, true), beside = hero.foe(2, 5, true);
        hero.check(() -> {
            friend.p.setPos(hero.p.position().add(-2.5, 0, 1)); hero.ally(friend);
            Circuit.link(hero.p, struck, 1, false); Circuit.link(hero.p, friend.p, 1, false);
            hero.ok(Circuit.posts(hero.p).size() == 2 && Circuit.foes(hero.p).size() == 1, "A friend rides on it as a friend");
            tap(hero, SHORT);
        });
        hero.after(PALM_DOWN + CLOSE_FRONT + 2, () -> {
            hero.ok(hurt(struck) > 3 && near(hurt(beside), hurt(struck), .8), "The iron joined the other: " + hurt(struck) + ", " + hurt(beside));
            hero.ok(friend.p.getHealth() == friend.p.getMaxHealth() && ElectroNodes.lit(friend.p), "The friend carries a spark");
            float before = hurt(beside);
            beside.invulnerableTime = 0;
            beside.hurt(friend.p.damageSources().playerAttack(friend.p), 1);
            hero.ok(hurt(beside) - before > BOLT && !ElectroNodes.lit(friend.p) && Circuit.on(hero.p, beside), "and their next blow has it in, and brings its foe on: " + (hurt(beside) - before));
        });
        hero.finish(PALM_DOWN + CLOSE_FRONT + 4, friend::clean);
    }

    // ---- The five moves

    /** Held, the stream stays on its foe, locks it and keeps winding; it is paid for as it runs, and its key ends it. */
    @GameTest(template = "rewind_empty", batch = "electro.stream", timeoutTicks = 100)
    public static void liveCurrentWindsItsFoeWhileItIsHeld(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> { at(hero, foe); hold(hero, CHAIN); });
        hero.after(Press.HOLD + 26, () -> {
            hero.ok(ElectroMoves.flagged(hero.p, ElectroMoves.STREAMING), "It runs while the key is down");
            hero.ok(Circuit.turns(hero.p, foe) >= 2 && hurt(foe) > 5, "winding as it goes: " + Circuit.turns(hero.p, foe) + " turns, " + hurt(foe));
            hero.ok(PlayerEnergyService.getEnergy(hero.p) < PlayerEnergyService.getMaximumEnergy(hero.p) - 15, "and is paid for: " + PlayerEnergyService.getEnergy(hero.p));
            hero.release(CHAIN);
        });
        hero.finish(Press.HOLD + 30, () -> hero.ok(!ElectroMoves.flagged(hero.p, ElectroMoves.STREAMING), "It ends when the key is up"));
    }

    /** Chain Lightning's other presses: it forks in the air, jumps on in a run, puts a thing on the line, and winds twice after a dodge. */
    @GameTest(template = "rewind_empty", batch = "electro.chain_presses", timeoutTicks = 140)
    public static void chainLightningChangesWithHowItIsPressed(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager one = hero.foe(-1, 5, true), two = hero.foe(2, 6, true);
        BlockPos lamp = new BlockPos(1, 2, 6);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        Vec3 ground = hero.p.position();
        hero.check(() -> { hero.lift(1.6); at(hero, one); tap(hero, CHAIN); });
        hero.after(10, () -> { hero.ok(Circuit.foes(hero.p).size() == 2, "In the air it forks: " + Circuit.foes(hero.p).size()); reset(hero, ground); });
        hero.after(12, () -> { hero.p.setSprinting(true); at(hero, one); tap(hero, CHAIN); });
        hero.after(24, () -> { hero.ok(Circuit.foes(hero.p).size() == 2, "Sprinting, it jumps on to one more: " + Circuit.foes(hero.p).size()); reset(hero, ground); });
        hero.after(26, () -> { hero.p.setShiftKeyDown(true); hero.look(h.absolutePos(lamp).getCenter()); tap(hero, CHAIN); });
        hero.after(36, () -> {
            hero.ok(Circuit.posts(hero.p).size() == 1 && h.absolutePos(lamp).equals(Circuit.posts(hero.p).getFirst().block), "Sneaking, the thing itself joins: " + Circuit.posts(hero.p).size());
            hero.p.setShiftKeyDown(false);
            tap(hero, SHORT);
        });
        hero.after(48, () -> { hero.ok(h.getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT), "and closing the circuit works it"); reset(hero, ground); });
        hero.after(50, () -> { Press.dodge(hero.p, one); tap(hero, CHAIN); });
        hero.finish(62, () -> hero.ok(Circuit.turns(hero.p, one) == 2, "After a dodge, twice round whoever swung: " + Circuit.turns(hero.p, one)));
    }
    /** The line off, the rungs home, both feet down. */
    static void reset(NewHero hero, Vec3 ground) {
        Circuit c = Circuit.of(hero.p);
        if (c != null) c.clear(true);
        hero.p.setSprinting(false); hero.p.setShiftKeyDown(false); hero.p.setPos(ground); hero.p.setOnGround(true); hero.p.setDeltaMovement(Vec3.ZERO);
        Rungs.RUNGS.fill(hero.p);
    }

    /** A slung ball puts whoever it passes on the line; fed in the palm it bursts into as many lines at once. */
    @GameTest(template = "rewind_empty", batch = "electro.ball", timeoutTicks = 160)
    public static void ballLightningJoinsWhoeverItPassesAndFedItBursts(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager one = hero.foe(-1, 4, true), two = hero.foe(1.5, 7, true);
        Vec3 ground = hero.p.position();
        hero.check(() -> { hero.look(hero.p.getEyePosition().add(0, -.1, 5)); tap(hero, BALL); });
        hero.after(50, () -> {
            hero.ok(Circuit.on(hero.p, one) && Circuit.on(hero.p, two), "It drifted past both: " + Circuit.foes(hero.p).size());
            hero.ok(hurt(one) > 1 && hurt(one) < 8, "and barely stung them: " + hurt(one));
            reset(hero, ground);
        });
        hero.after(64, () -> { hero.look(hero.p.getEyePosition().add(0, -.1, 5)); hold(hero, BALL); });
        hero.after(90, () -> { hero.ok(ElectroMoves.flagged(hero.p, ElectroMoves.FEEDING) && Rungs.RUNGS.home(hero.p) < 5, "Held, it is fed: " + Rungs.RUNGS.home(hero.p)); hero.release(BALL); });
        hero.finish(94, () -> {
            int turns = Circuit.turns(hero.p, one) + Circuit.turns(hero.p, two);
            hero.ok(Circuit.on(hero.p, one) && Circuit.on(hero.p, two) && turns >= 2, "Let go, it bursts into a line each: " + turns);
        });
    }

    /** Left hanging it is a post of the line. */
    @GameTest(template = "rewind_empty", batch = "electro.post", timeoutTicks = 60)
    public static void aBallLeftHangingIsAPost(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 9, true);
        hero.check(() -> { hero.p.setShiftKeyDown(true); tap(hero, BALL); hero.ok(Circuit.posts(hero.p).size() == 1 && Circuit.posts(hero.p).getFirst().body == null, "It is on the line itself"); });
        hero.finish(20, () -> { hero.ok(Circuit.link(hero.p, foe, 1, false) && Circuit.posts(hero.p).size() == 2, "and the line goes on from it"); });
    }

    /** Kept closed, everyone on it is locked where they stand and struck again; drunk, it runs into its owner. With nothing on it, it is refused for nothing. */
    @GameTest(template = "rewind_empty", batch = "electro.keep", timeoutTicks = 160)
    public static void deadShortKeptAndDrunk(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 4, false);
        Vec3 ground = hero.p.position();
        float[] before = new float[1];
        hero.check(() -> {
            hero.ready();
            hero.ok(hero.press(SHORT) != AbilityUseResult.SUCCESS && PlayerEnergyService.getEnergy(hero.p) == PlayerEnergyService.getMaximumEnergy(hero.p), "Nothing on the line: nothing spent");
            line(hero, foe); hold(hero, SHORT);
        });
        hero.after(PALM_DOWN + CLOSE_FRONT + 3, () -> before[0] = hurt(foe));
        hero.after(PALM_DOWN + CLOSE_FRONT + 30, () -> {
            hero.ok(ElectroMoves.flagged(hero.p, ElectroMoves.KEEPING) && Captives.is(foe, Captives.How.HELD), "Kept down, it is locked where it stands");
            hero.ok(hurt(foe) > before[0] + 1, "and struck again: " + before[0] + " to " + hurt(foe));
            hero.release(SHORT);
        });
        hero.after(PALM_DOWN + CLOSE_FRONT + 34, () -> { hero.ok(!Circuit.open(hero.p) && Rungs.RUNGS.home(hero.p) == 5, "Lifted, the rungs come home: " + Rungs.RUNGS.home(hero.p)); reset(hero, ground); foe.setNoAi(true); });
        int[] had = new int[1];
        hero.after(60, () -> {
            line(hero, foe);
            hero.p.setShiftKeyDown(true); tap(hero, SHORT);
            PlayerEnergyService.consumeUpTo(hero.p, 60); had[0] = PlayerEnergyService.getEnergy(hero.p);
            before[0] = hurt(foe);
        });
        hero.finish(62 + PALM_DOWN + CLOSE_FRONT, () -> {
            hero.ok(PlayerEnergyService.getEnergy(hero.p) >= had[0] + 3, "Drunk, it is stamina: " + had[0] + " to " + PlayerEnergyService.getEnergy(hero.p));
            hero.ok(hurt(foe) - before[0] < BOLT * 1.3 && Rungs.RUNGS.home(hero.p) == 5, "and hardly a blow at all: " + (hurt(foe) - before[0]));
        });
    }

    /** They run their own line and step out behind the last of it; with none, twelve blocks ahead along the ground. */
    @GameTest(template = "rewind_empty", batch = "electro.ride", timeoutTicks = 100)
    public static void rideTheLightningRunsTheLine(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager one = hero.foe(-2, 3, true), two = hero.foe(1, 6, true);
        Vec3 ground = hero.p.position();
        hero.check(() -> { line(hero, one, two); tap(hero, RIDE); });
        hero.after(4, () -> {
            hero.ok(hero.p.getZ() > two.getZ() - .5 && hero.p.distanceTo(two) < 3, "Out behind the last: " + hero.p.position().subtract(two.position()));
            hero.ok(hurt(one) > 1 && hurt(two) > 1 && Circuit.foes(hero.p).size() == 2, "and it shocked them on the way, still on the line");
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "at no cost to its rider");
            one.setPos(ground.add(4, 0, 6)); two.setPos(ground.add(4, 0, 7));
            reset(hero, ground); hero.p.setYRot(0); hero.p.setXRot(12);
        });
        hero.after(12, () -> tap(hero, RIDE));
        hero.finish(16, () -> {
            hero.ok(hero.p.position().distanceTo(ground) > 5 && near(hero.p.getY(), ground.y, .1), "With no line, straight ahead along the ground: " + hero.p.position().subtract(ground));
        });
    }

    /**
     * Held, they are the bolt and go where they look: a foe they pass through is struck and on the line, nothing touches them,
     * and looking up takes them over a cliff's lip, to land on top of it unhurt. The mover here stands in for the client.
     */
    @GameTest(template = "rewind_empty", batch = "electro.bolt", timeoutTicks = 120, skyAccess = true)
    public static void heldTheyAreTheBoltAndGoWhereTheyLook(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        var p = hero.p;
        Pillager through = hero.foe(0, 2.5, true);
        Vec3 from = p.position();
        // A cliff five blocks high, from five blocks ahead.
        for (int x = 3; x <= 7; x++) for (int y = 2; y < 7; y++) for (int z = 7; z <= 11; z++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        for (int t = 1; t < 80; t++) hero.after(t, () -> {
            p.move(net.minecraft.world.entity.MoverType.SELF, p.getDeltaMovement());
            if (!ElectroMoves.flagged(p, ElectroMoves.RIDING)) p.setDeltaMovement(p.onGround() ? new Vec3(0, -.08, 0) : p.getDeltaMovement().multiply(.91, .98, .91).subtract(0, .08, 0));
        });
        hero.check(() -> { p.setYRot(0); p.setXRot(0); hold(hero, RIDE); });
        hero.after(Press.HOLD - 2, () -> hero.ok(!ElectroMoves.flagged(p, ElectroMoves.RIDING) && p.position().distanceTo(from) < .5, "Coming apart first, on the spot"));
        hero.after(Press.HOLD + 3, () -> {
            hero.ok(ElectroMoves.flagged(p, ElectroMoves.RIDING) && p.getZ() - from.z > 1.8, "The bolt, and away: " + (p.getZ() - from.z));
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(through), 6);
            hero.ok(p.getHealth() == p.getMaxHealth(), "Nothing touches a bolt: " + p.getHealth());
            p.setXRot(-72);
        });
        hero.after(Press.HOLD + 9, () -> {
            hero.ok(hurt(through) > 1 && Circuit.on(p, through), "Whoever it went through is struck and on the line: " + hurt(through));
            hero.ok(p.getY() - from.y > 6, "Looking up, it climbs: " + (p.getY() - from.y));
            p.setXRot(15); hero.release(RIDE);
        });
        hero.after(Press.HOLD + 12, () -> hero.ok(!ElectroMoves.flagged(p, ElectroMoves.RIDING) && !p.isInvisible() && h.getLevel().noCollision(p), "Themselves again"));
        hero.finish(79, () -> {
            hero.ok(p.onGround() && p.getY() - from.y > 4.5, "On top of it: " + p.position().subtract(from));
            hero.ok(p.getHealth() == p.getMaxHealth(), "and coming down costs nothing: " + p.getHealth());
        });
    }

    /** A bolt that can go nowhere re-forms where it is, and one held too long runs out by itself. */
    @GameTest(template = "rewind_empty", batch = "electro.bolt_ends", timeoutTicks = 140)
    public static void aBoltAgainstAWallGivesUp(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> { hero.p.setXRot(90); hold(hero, RIDE); });
        hero.after(Press.HOLD + 2, () -> hero.ok(ElectroMoves.flagged(hero.p, ElectroMoves.RIDING), "The bolt, held into the floor"));
        hero.finish(Press.HOLD + 10, () -> { hero.ok(!ElectroMoves.flagged(hero.p, ElectroMoves.RIDING) && hero.p.isAlive(), "gives up"); hero.release(RIDE); });
    }

    /** The sky warns, then strikes, and closes the line half as hard again as a palm would. */
    @GameTest(template = "rewind_empty", batch = "electro.strike", timeoutTicks = 80)
    public static void thunderstrikeWarnsThenClosesTheLineHarder(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager under = hero.foe(0, 7, true), linked = hero.foe(-4, 3, true);
        hero.check(() -> { line(hero, linked); hero.look(under.position()); tap(hero, STRIKE); });
        hero.after(STRIKE_DELAY - 3, () -> hero.ok(hurt(under) == 0 && hurt(linked) == 0, "A leader first"));
        hero.finish(STRIKE_DELAY + CLOSE_FRONT + 4, () -> {
            hero.ok(hurt(under) > 4, "Then the sky: " + hurt(under));
            hero.ok(near(hurt(linked), closing(2, 1) * 1.5 * NewPowers.grown(12), .7), "and it closes the line with whoever it fell on, harder: " + hurt(linked));
        });
    }

    // ---- Arc Flash, the fuse, and what else rungs do

    /** The arc full, both keys together: everyone near is on the line by itself and it closes every second; then the fuse blows, and a start mends it. */
    @GameTest(template = "rewind_empty", batch = "electro.flash", timeoutTicks = 160)
    public static void arcFlashMakesThemTheCircuitAndBlowsTheFuse(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(-3, 5, true), far = hero.foe(4, 6, true);
        hero.check(() -> {
            Rungs.RUNGS.glow(hero.p, 1); hero.ok(Rungs.RUNGS.ready(hero.p), "The arc stands between the palms");
            hero.ready(); hero.press(CHAIN); hero.press(BALL);
            hero.ok(Rungs.RUNGS.surging(hero.p), "Both keys let it out");
            hero.release(CHAIN); hero.release(BALL);
        });
        hero.after(46, () -> hero.ok(hurt(foe) > 8 && near(hurt(foe), hurt(far), 1), "Twice closed on everyone near: " + hurt(foe) + ", " + hurt(far)));
        hero.after(47, () -> {
            hero.ready(); hero.press(CHAIN); hero.press(BALL); hero.release(CHAIN); hero.release(BALL);
            hero.ok(!Rungs.RUNGS.surging(hero.p) && Rungs.RUNGS.spent(hero.p), "Again ends it, and the fuse blows");
            hero.ok(hero.press(CHAIN) != AbilityUseResult.SUCCESS && !Circuit.link(hero.p, foe, 1, true), "Dark: no moves and no line");
            hero.ok(Rungs.RUNGS.jumpStart(hero.p) && !Rungs.RUNGS.spent(hero.p) && Rungs.RUNGS.home(hero.p) == 5, "A start brings all of it back");
        });
        hero.finish(50, () -> hero.ok(hero.p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY) > .05, "and their weight"));
    }

    /** With half the rungs or more at home, any other power's move drinks them and lands harder (Trello #282). */
    @GameTest(template = "rewind_empty", batch = "electro.boost")
    public static void rungsBoostAnyOtherAbility(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        var p = hero.p;
        Pillager foe = hero.foe(0, 3, true);
        hero.check(() -> {
            ElectroCommands.set(p, 2);
            hero.ok(ChargeBoost.cast(p, ModAbilities.PYROKINESIS_ID) == 1 && Rungs.RUNGS.home(p) == 2, "Under half, another power leaves them alone");
            Rungs.RUNGS.fill(p);
            hero.ok(ChargeBoost.cast(p, ModAbilities.ELECTROKINESIS_ID) == 1 && Rungs.RUNGS.home(p) == 5, "Electrokinesis's own moves lay them instead");
            float boost = ChargeBoost.cast(p, ModAbilities.PYROKINESIS_ID);
            hero.ok(near(boost, 1.5, 1e-3) && Rungs.RUNGS.home(p) == 0, "All of them go into another power for +50%: " + boost + ", " + Rungs.RUNGS.home(p));
            float before = foe.getHealth();
            foe.hurt(p.damageSources().playerAttack(p), 4);
            hero.ok(before - foe.getHealth() > 5.9F, "and the hit lands half again as hard: " + (before - foe.getHealth()));
            Rungs.RUNGS.fill(p);
            hero.ok(near(ChargeBoost.arm(p, ModAbilities.PYROKINESIS_ID), 1.5, 1e-3) && Rungs.RUNGS.home(p) == 5, "Armed, nothing is spent yet");
            ChargeBoost.disarm(p);
            hero.ok(ChargeBoost.boost(p) == 1 && Rungs.RUNGS.home(p) == 5, "A refused press spends nothing");
            ChargeBoost.cast(p, ModAbilities.PYROKINESIS_ID);
            FightingStyles.strikeInput(p, -1);
            hero.ok(ChargeBoost.boost(p) == 1, "The fighter's own next blow ends it");
        });
        hero.finish(1, () -> {});
    }

    /** Lightning fills them; water turns their own current back on them until they are Insulated. */
    @GameTest(template = "rewind_empty", batch = "electro.water")
    public static void lightningFeedsThemAndWaterTurnsOnThem(GameTestHelper h) {
        NewHero hero = hero(h, 12), dry = hero(h, 12, "insulated");
        hero.check(() -> {
            ElectroCommands.set(hero.p, 1);
            hero.ok(ElectroService.absorbLightning(hero.p) && Rungs.RUNGS.home(hero.p) == 5, "A real strike fills every rung");
            for (NewHero one : new NewHero[]{hero, dry}) {
                BlockPos feet = one.p.blockPosition();
                h.getLevel().setBlock(feet, Blocks.WATER.defaultBlockState(), 3); h.getLevel().setBlock(feet.above(), Blocks.WATER.defaultBlockState(), 3);
                one.p.baseTick();
                float before = one.p.getHealth();
                ElectroService.backfireIfWet(one.p, 12);
                boolean stung = one.p.getHealth() < before;
                h.getLevel().setBlock(feet, Blocks.AIR.defaultBlockState(), 3); h.getLevel().setBlock(feet.above(), Blocks.AIR.defaultBlockState(), 3);
                hero.ok(stung == (one == hero), one == hero ? "Wet, it comes back into them" : "Insulated, it doesn't");
            }
        });
        hero.finish(1, dry::clean);
    }

    @GameTest(template = "rewind_empty", batch = "electro.commands")
    public static void operatorsSetTheRungsTheArcTheFuseAndTheLine(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        var p = hero.p;
        Pillager foe = hero.foe(0, 4, true);
        var commands = h.getLevel().getServer().getCommands();
        var op = p.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        hero.check(() -> {
            commands.performPrefixedCommand(op, "heroesevolved charge set 2");
            hero.ok(Rungs.RUNGS.home(p) == 2, "set: " + Rungs.RUNGS.home(p));
            commands.performPrefixedCommand(op, "heroesevolved charge fill");
            hero.ok(Rungs.RUNGS.home(p) == 5, "fill");
            commands.performPrefixedCommand(op, "heroesevolved charge flash");
            hero.ok(Rungs.RUNGS.ready(p), "flash");
            commands.performPrefixedCommand(op, "heroesevolved charge fuse");
            hero.ok(Rungs.RUNGS.spent(p), "fuse");
            commands.performPrefixedCommand(op, "heroesevolved charge mend");
            hero.ok(!Rungs.RUNGS.spent(p), "mend");
            line(hero, foe);
            commands.performPrefixedCommand(op, "heroesevolved charge unlink");
            hero.ok(!Circuit.open(p), "unlink");
            commands.performPrefixedCommand(op, "heroesevolved charge clear");
            commands.performPrefixedCommand(p.createCommandSourceStack().withPermission(0).withSuppressedOutput(), "heroesevolved charge fill");
            hero.ok(Rungs.RUNGS.home(p) == 0, "clear, and nobody but an operator puts them back");
        });
        hero.finish(1, () -> {});
    }

    /** Whoever had the old tree gets every point back, once, and keeps their class. */
    @GameTest(template = "rewind_empty", batch = "electro.refund")
    public static void anOldBuildComesBackAsPoints(GameTestHelper h) {
        NewHero hero = new NewHero(h, ModAbilities.ELECTROKINESIS_ID, 15, "electrokinesis_0_0", "electrokinesis_circuit_thread", "electrokinesis_opposites_attract", "electrokinesis_tesla_spire");
        hero.check(() -> {
            var build = SkillTreeService.build(hero.p, ModAbilities.ELECTROKINESIS_ID);
            hero.ok(build.learned().equals(java.util.Set.of("electrokinesis_tesla_spire")), "Only the class stays: " + build.learned());
            hero.ok(com.jayptucker.heroesevolved.skills.SkillCatalog.spent("electrokinesis", build) == 0, "Every point is back");
            hero.ok(SkillTreeService.purchase(hero.p, "electrokinesis_static_cling") && SkillTreeService.has(hero.p, "electrokinesis_static_cling"), "and buys something new");
            hero.ok(SkillTreeService.build(hero.p, ModAbilities.ELECTROKINESIS_ID).learned().size() == 2, "which it keeps");
        });
        hero.finish(1, () -> {});
    }
}
