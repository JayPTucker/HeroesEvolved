package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.progression.MasteryService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * The Living Seal's redesign (December 2026): its brood of Riftwings (the spew, its cap, the spit that lands as its ring
 * fills, the window, a glob sent back, a wing flying home to mend it within its phase) and its three new moves (Wing
 * Gale, Talon Snatch, Breath Maelstrom), each landing where and when it was marked. Each in its own batch: they share
 * the native End.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class SealBroodGameTests {
    /** The fight, its wings and their globs, ticked together (wings and globs are world entities the test must tick). */
    private static void tick(EndBattle.Encounter e) {
        e.tick();
        for (Riftwing w : e.seal.brood.wings()) if (!w.isRemoved()) w.tick();
        for (EndBolt b : List.copyOf(e.bolts)) if (!b.isRemoved()) b.tick(); else e.bolts.remove(b);
    }
    private static Riftwing only(EndBattle.Encounter e) { var wings = e.seal.brood.wings(); return wings.isEmpty() ? null : wings.getFirst(); }

    @GameTest(template = "rewind_empty", batch = "endgame_49", timeoutTicks = 400)
    public static void itSpewsItsBroodAndCapsItByTheParty(GameTestHelper h) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            e.seal.brood.nextSpew = 0;
            e.seal.choose();
            h.assertTrue(e.seal.chain.peekFirst() == Move.BROOD, "A chain opens with Brood Spew whenever it may spew");
            e.seal.chain.clear();
            h.assertTrue(e.seal.start(Move.BROOD), "It can spew from the air");
            for (int i = 0; i < e.seal.castTotal + 1; i++) tick(e);
            int first = SealGeometry.broodCount(1, 1, 0, 0);
            h.assertTrue(e.seal.brood.live() == first, "One fighter in the first phase meets " + first + " wings (" + e.seal.brood.live() + ")");
            for (Riftwing w : e.seal.brood.wings())
                h.assertTrue(w.getPersistentData().getBoolean(GiftedMobs.FOLLOWER) && !MasteryService.rewardable(w), "A boss's brood pays no Mastery");
            h.assertTrue(!e.seal.brood.ready(), "It waits its cooldown before spewing again");
            int cap = SealGeometry.broodCap(1, 0);
            for (int i = 0; i < 4; i++) { e.seal.brood.nextSpew = 0; e.seal.brood.spewNow(); }
            h.assertTrue(e.seal.brood.live() == cap, "Never more than " + cap + " in the sky for one fighter (" + e.seal.brood.live() + ")");
            ServerPlayer q = EndBattleGameTests.player(h, 16), r = EndBattleGameTests.player(h, 16);
            e.join(q); e.join(r);
            h.assertTrue(SealGeometry.broodCount(2, 3, 0, 0) == 5 && SealGeometry.broodCap(3, 2) == 15 && SealGeometry.broodCap(4, 0) == 14,
                    "Every fighter past the first adds a wing to each spew and three to the sky, gear from other mods more");
            h.assertTrue(SealGeometry.broodCap(12, 2) == SealGeometry.BROOD_MAX, "However big the party, the sky holds at most " + SealGeometry.BROOD_MAX);
            e.seal.cleanup();
            e.seal.clear();
            h.assertTrue(e.seal.brood.live() == 0, "When the fight is cleared every wing falls apart");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_56", timeoutTicks = 100)
    public static void itsBroodGrowsWithTimeAndTheParty(GameTestHelper h) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16), q = EndBattleGameTests.player(h, 16), r = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            e.join(q); e.join(r);
            // Shedding waits while the Dragon is held still or turning, as the test fight starts.
            e.still(false); e.transition = 0;
            var b = e.seal.brood;
            h.assertTrue(SealGeometry.broodCount(1, 1, 0, 1) == SealGeometry.broodCount(1, 1, 0, 0) + 1
                    && SealGeometry.broodCount(1, 1, 0, 99) == SealGeometry.broodCount(1, 1, 0, 0) + SealGeometry.BROOD_SWELL_MAX,
                    "Each spew is one wing bigger than the last, up to " + SealGeometry.BROOD_SWELL_MAX + " more");
            h.assertTrue(SealGeometry.broodCooldown(1, 3) < SealGeometry.broodCooldown(1, 0) && SealGeometry.broodCooldown(1, 99) == 300,
                    "Each spew comes sooner than the last, down to a floor");
            h.assertTrue(SealGeometry.shedEvery(1, 4) < SealGeometry.shedEvery(1, 1) && SealGeometry.shedEvery(3, 1) < SealGeometry.shedEvery(1, 1),
                    "It sheds sooner for a bigger party and in later phases");
            e.clock += 2000; b.tick();
            h.assertTrue(b.live() == 0, "It sheds nothing before its first spew");
            b.nextSpew = 0; b.spewNow();
            int spewed = b.live(), every = SealGeometry.shedEvery(1, 3);
            h.assertTrue(spewed == SealGeometry.broodCount(1, 3, 0, 0), "Three fighters meet " + SealGeometry.broodCount(1, 3, 0, 0) + " wings in its first spew (" + spewed + ")");
            e.clock += every - 1; b.tick();
            h.assertTrue(b.live() == spewed, "Nothing sheds before its time");
            e.clock += 1; b.tick();
            h.assertTrue(b.live() == spewed + 1, "Then a wing tears loose from a wingtip (" + b.live() + ")");
            e.still(true); e.clock += every; b.tick(); e.still(false);
            h.assertTrue(b.live() == spewed + 1, "It sheds nothing while held still");
            b.nextSpew = 0; b.spewNow();
            h.assertTrue(b.live() == spewed + 1 + SealGeometry.broodCount(1, 3, 0, 1), "Its second spew is one bigger than its first (" + b.live() + ")");
            int dives = 0;
            for (Riftwing w : b.wings()) if (b.mayDive(w)) dives++;
            h.assertTrue(SealGeometry.divers(3, 1) == 2 && SealGeometry.divers(3, 3) == 3, "Three fighters face two dives at once, three in the last phase");
            for (int i = 0; i < 12; i++) { e.clock += SealGeometry.shedEvery(1, 3); b.tick(); }
            h.assertTrue(b.live() == SealGeometry.broodCap(3, 0), "It never sheds past the sky's cap (" + b.live() + " of " + SealGeometry.broodCap(3, 0) + ")");
            h.assertTrue(dives > 0, "Its wings may dive");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_50", timeoutTicks = 400)
    public static void aRiftwingsSpitLandsOnItsRingAsItFillsAndMovingBeatsIt(GameTestHelper h) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.stand(e, p, 20.5, .5);
            e.seal.brood.nextSpew = 0;
            e.seal.brood.spewNow();
            for (Riftwing extra : e.seal.brood.wings().subList(1, e.seal.brood.live())) extra.discard();
            Riftwing w = only(e);
            h.assertTrue(w != null, "A wing took to the air");
            int dived = -1, landed = -1, windup = SealGeometry.spitWindup(1);
            Vec3 spot = null;
            float hp = p.getHealth();
            for (int i = 0; i < 160 && landed < 0; i++) {
                tick(e);
                if (dived < 0 && w.state() == Riftwing.State.DIVE) {
                    dived = i; spot = w.spot;
                    h.assertTrue(spot.multiply(1, 0, 1).distanceTo(p.position().multiply(1, 0, 1)) < .6, "Its ring is fixed under its fighter");
                    // Step off the ring as it fills.
                    EndBattleGameTests.stand(e, p, p.getX() + 6, p.getZ());
                }
                if (dived >= 0 && !e.seal.pools.isEmpty()) landed = i;
            }
            h.assertTrue(dived >= 0 && landed >= 0, "It dived and its glob landed (dived " + dived + ", landed " + landed + ")");
            h.assertTrue(Math.abs(landed - dived - windup) <= 1, "The glob lands as the ring fills (" + (landed - dived) + " ticks of " + windup + ")");
            Vec3 pool = e.seal.pools.getFirst().at;
            h.assertTrue(pool.multiply(1, 0, 1).distanceTo(spot.multiply(1, 0, 1)) < 1, "It bursts into a breath pool on the ring");
            h.assertTrue(p.getHealth() == hp, "Stepping off the ring beats it");
            int stalled = 0;
            for (int i = 0; i < SealGeometry.STALL_TICKS + 4; i++) { tick(e); if (w.state() == Riftwing.State.STALL) stalled++; }
            h.assertTrue(stalled >= 20, "After spitting it stalls low over its mark for a second or more (the window: " + stalled + " ticks)");
            for (int i = 0; i < 200 && p.getHealth() == hp; i++) tick(e);
            h.assertTrue(p.getHealth() < hp, "Standing still, its next spit lands on you");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_51", timeoutTicks = 400)
    public static void aWingThatLivesTooLongMendsTheDragonButNeverPastItsPhase(GameTestHelper h) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.stand(e, p, 20.5, .5);
            float max = e.dragon.getMaxHealth();
            e.dragon.setHealth(max * .8F);
            Riftwing w = homing(e);
            h.assertTrue(w.isRemoved() && e.seal.brood.live() == 0, "A wing that reaches its jaw is swallowed");
            h.assertTrue(Math.abs(e.dragon.getHealth() - max * (.8F + SealGeometry.MEND_SHARE)) < max * .005F, "It mends a share of the Dragon's health (" + e.dragon.getHealth() / max + ")");
            EndBattleGameTests.toPhase(e, 2);
            float top = max * SealGeometry.phaseTop(2);
            e.dragon.setHealth(top - 1);
            homing(e);
            h.assertTrue(e.dragon.getHealth() <= top + .01F, "Never past the top of the phase it is in");
            // A glob sent back hits the Dragon past the Seal.
            float before = e.dragon.getHealth();
            EndBolt glob = com.jayptucker.heroesevolved.registry.ModEntities.RIFT_GLOB.get().create(e.level);
            glob.setPos(SealGeometry.chest(e.dragon).add(7, 0, 0));
            e.level.addFreshEntity(glob); e.bolts.add(glob);
            glob.disrupt(p);
            e.clock += 40; e.dragon.invulnerableTime = 0;
            for (int i = 0; i < 20 && !glob.isRemoved(); i++) glob.tick();
            h.assertTrue(glob.isRemoved() && e.dragon.getHealth() < before, "A glob sent back hits the Dragon (" + before + " to " + e.dragon.getHealth() + ", the glob at " + glob.position() + ")");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }
    @GameTest(template = "rewind_empty", batch = "endgame_63", timeoutTicks = 400)
    public static void aFighterCanKeepUpWithARiftwing(GameTestHelper h) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.stand(e, p, 20.5, .5);
            e.seal.brood.nextSpew = 0;
            e.seal.brood.spewNow();
            for (Riftwing extra : e.seal.brood.wings().subList(1, e.seal.brood.live())) extra.discard();
            Riftwing w = only(e);
            // A sprint is .28 blocks a tick.
            double sprint = .28, round = 0, dive = 0;
            int circling = 0;
            for (int i = 0; i < 260; i++) {
                Vec3 from = w.position();
                Riftwing.State state = w.state();
                // Kept on their feet: with its fighter dead it would leave for the Dragon.
                p.setHealth(p.getMaxHealth());
                tick(e);
                if (w.state() != state) continue;
                double moved = w.position().distanceTo(from);
                if (state == Riftwing.State.CIRCLE && w.stateAge > 20) { round += moved; circling++; }
                if (state == Riftwing.State.DIVE) dive = Math.max(dive, moved);
                h.assertTrue(state != Riftwing.State.CIRCLE && state != Riftwing.State.CLIMB || moved <= SealGeometry.WING_SPEED + .01, "It never flies faster than its speed (" + moved + ")");
            }
            h.assertTrue(circling > 0 && round / circling < sprint, "Circling, it goes no faster than a sprint (" + round / Math.max(1, circling) + " blocks a tick over " + circling + ")");
            h.assertTrue(dive > 0 && dive < 1.1, "Its dive can be followed by eye (" + dive + " blocks a tick at most)");
            h.assertTrue(SealGeometry.HOME_SPEED > SealGeometry.ORBIT_RADIUS * SealGeometry.ORBIT_SPEED, "Flying home it still catches the Dragon hunting");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }
    /** One wing, aged past its time, put at the Dragon's jaw and ticked once. */
    private static Riftwing homing(EndBattle.Encounter e) {
        e.seal.brood.nextSpew = 0;
        e.seal.brood.spewNow();
        for (Riftwing extra : e.seal.brood.wings().subList(1, e.seal.brood.live())) extra.discard();
        Riftwing w = only(e);
        for (int i = 0; i <= SealGeometry.LAUNCH_MOST && w.state() == Riftwing.State.LAUNCH; i++) w.tick();
        w.age = SealGeometry.HOME_AFTER;
        w.setPos(e.dragon.head.getBoundingBox().getCenter());
        w.tick();
        return w;
    }

    @GameTest(template = "rewind_empty", batch = "endgame_52", timeoutTicks = 400)
    public static void wingGaleBlowsTheConeOutwardAndCrouchingHalvesIt(GameTestHelper h) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16), q = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            e.join(q);
            Vec3 body = EndBattleGameTests.landed(e, .5, .5, 0);
            EndBattleGameTests.stand(e, p, body.x + 10, body.z);
            EndBattleGameTests.stand(e, q, body.x + 10, body.z + 1.5);
            q.setShiftKeyDown(true);
            h.assertTrue(e.seal.start(Move.GALE), "It can raise a gale on the ground");
            Vec3 dir = e.seal.dir;
            float hp = p.getHealth();
            for (int i = 0; i < e.seal.castTotal + SealGeometry.GALE_TICKS + 1; i++) e.tick();
            // Pushes their own clients add to their steps (network/ImpulsePayload): read what the wind gave each.
            double pushed = e.seal.blown.getOrDefault(p.getUUID(), Vec3.ZERO).dot(dir), braced = e.seal.blown.getOrDefault(q.getUUID(), Vec3.ZERO).dot(dir);
            h.assertTrue(pushed > SealGeometry.GALE_SHOVE, "The cone is blown outward (" + pushed + ")");
            h.assertTrue(braced > 0 && braced < pushed * .6, "Crouching halves it (" + braced + " against " + pushed + ")");
            h.assertTrue(p.getHealth() < hp, "The first beat hits");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_53", timeoutTicks = 400)
    public static void talonSnatchCarriesOffWhoeverItsTalonsCatchAndFlingsThem(GameTestHelper h) {
        EndBattleGameTests.clean(h);
        try {
            // Real ServerPlayers: NeoForge's FakePlayer refuses to ride, and the talons carry on a seat.
            ServerPlayer p = EndBattleGameTests.player(h, 16, true), q = EndBattleGameTests.player(h, 16, true);
            var e = EndBattleGameTests.fight(h, p);
            e.join(q);
            EndBattleGameTests.stand(e, p, 30.5, .5);
            EndBattleGameTests.stand(e, q, -40.5, .5);
            h.assertTrue(e.seal.start(Move.SNATCH), "It can snatch from the air");
            Vec3 spot = e.seal.spot, side = new Vec3(-e.seal.dir.z, 0, e.seal.dir.x);
            Vec3 aside = spot.add(side.scale(SealGeometry.SNATCH_RADIUS + 4));
            ServerPlayer hunted = spot.distanceTo(p.position()) < spot.distanceTo(q.position()) ? p : q, other = hunted == p ? q : p;
            EndBattleGameTests.stand(e, other, aside.x, aside.z);
            double ground = e.seal.ground(spot.x, spot.z), farthest = 0;
            int held = 0, seated = 0;
            for (int i = 0; i < e.seal.castTotal + SealGeometry.SNATCH_APPROACH + SealGeometry.SNATCH_CARRY + 2; i++) {
                e.tick();
                // While held it rides a seat under the talons (so every client draws it there), never thrown about.
                if (e.seal.snatched() != hunted) continue;
                held++;
                if (hunted.getVehicle() instanceof com.jayptucker.heroesevolved.entity.CarryAnchorEntity seat
                        && seat.hold() == com.jayptucker.heroesevolved.entity.CarryGeometry.Hold.TALONS && seat.getVehicle() == e.dragon) seated++;
                farthest = Math.max(farthest, hunted.position().distanceTo(e.dragon.position().add(0, -SealGeometry.SNATCH_HANG, 0)));
            }
            h.assertTrue(hunted.getHealth() < 20, "Its talons catch the fighter on the lane (" + hunted.getHealth() + ")");
            h.assertTrue(held > 0 && seated == held, "It carries them on a seat in its talons (" + seated + " of " + held + " ticks)");
            h.assertTrue(farthest < 1.5, "The caught fighter rides right under its talons (" + farthest + " blocks off at most)");
            h.assertTrue(!hunted.isPassenger(), "It lets go of them");
            h.assertTrue(hunted.getY() > ground + SealGeometry.SNATCH_CLIMB - 5, "It carries them up before it lets go (" + (hunted.getY() - ground) + " up)");
            h.assertTrue(hunted.getDeltaMovement().y >= SealGeometry.SNATCH_FLING - .01, "Then it flings them high (" + hunted.getDeltaMovement() + ")");
            h.assertTrue(other.getHealth() == 20, "Off the lane, the talons miss");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_57", timeoutTicks = 400)
    public static void crouchingDropsYouFromItsTalonsOnceItsGripLoosens(GameTestHelper h) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16, true);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.stand(e, p, 30.5, .5);
            h.assertTrue(e.seal.start(Move.SNATCH), "It can snatch from the air");
            int ticks = 0;
            while (e.seal.snatched() != p && ticks++ < e.seal.castTotal + SealGeometry.SNATCH_APPROACH + 2) e.tick();
            h.assertTrue(e.seal.snatched() == p && p.isPassenger(), "Its talons catch them on a seat");
            // Vanilla's own dismount: a rider holding crouch steps off (the level calls rideTick; the test does it here).
            // Crouching through the catch (bracing against a gale) doesn't slip its grip.
            p.setShiftKeyDown(true);
            h.assertTrue(EndBattle.gripped(p), "Its talons grip fast at first");
            for (int i = 0; i < SealGeometry.SNATCH_GRIP; i++) e.tick();
            h.assertTrue(p.isPassenger() && !EndBattle.gripped(p), "It still holds them as its grip loosens");
            p.rideTick();
            p.setShiftKeyDown(false);
            e.tick();
            h.assertTrue(!p.isPassenger() && e.seal.snatched() == null, "Then crouching drops them free");
            for (int i = 0; i < SealGeometry.SNATCH_CARRY + 4; i++) e.tick();
            h.assertTrue(p.getDeltaMovement().y < SealGeometry.SNATCH_FLING - .01, "Dropped free, they are never thrown (" + p.getDeltaMovement() + ")");
            h.assertTrue(p.level().getEntitiesOfClass(com.jayptucker.heroesevolved.entity.CarryAnchorEntity.class, p.getBoundingBox().inflate(40)).isEmpty(),
                    "Its seat is gone");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_54", timeoutTicks = 400)
    public static void breathMaelstromRingsYouAndTheGapIsTheWayOut(GameTestHelper h) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.toPhase(e, 2);
            EndBattleGameTests.stand(e, p, 16.5, .5);
            h.assertTrue(e.seal.start(Move.MAELSTROM), "It can ring the party in breath");
            h.assertTrue(e.marks.size() == SealGeometry.MAEL_SEATS - SealGeometry.MAEL_GAP, "A ring of seats with a gap (" + e.marks.size() + ")");
            float hp = p.getHealth();
            int whole = e.seal.castTotal + SealGeometry.MAEL_CIRCLE + SealGeometry.MAEL_BURST + 2;
            for (int i = 0; i < whole; i++) e.tick();
            h.assertTrue(p.getHealth() < hp, "Inside the ring the burst lands");
            h.assertTrue(e.seal.pools.size() >= SealGeometry.MAEL_SEATS - SealGeometry.MAEL_GAP, "It breathed a pool into every seat (" + e.seal.pools.size() + ")");
            // Again, and this time leave through the gap.
            e.seal.pools.clear();
            p.setHealth(20);
            EndBattleGameTests.stand(e, p, 16.5, .5);
            h.assertTrue(e.seal.start(Move.MAELSTROM), "It rings the party again");
            Vec3 centre = e.seal.spot, gap = null;
            for (int k = 0; k < SealGeometry.MAEL_SEATS; k++)
                if (e.seal.maelGap(k) && e.seal.maelGap(Math.floorMod(k + 1, SealGeometry.MAEL_SEATS))) gap = e.seal.maelSeat(k).add(e.seal.maelSeat(Math.floorMod(k + 1, SealGeometry.MAEL_SEATS))).scale(.5);
            h.assertTrue(gap != null, "Its gap is two seats wide");
            Vec3 out = centre.add(gap.subtract(centre).multiply(1, 0, 1).normalize().scale(SealGeometry.MAEL_RADIUS + 1.5));
            EndBattleGameTests.stand(e, p, out.x, out.z);
            for (int i = 0; i < whole; i++) e.tick();
            h.assertTrue(p.getHealth() == 20, "Out through the gap, nothing lands (" + p.getHealth() + ")");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_55", timeoutTicks = 100)
    public static void itIsHarderThanBeforeAndFeintsMoreInItsLastPhase(GameTestHelper h) {
        h.assertTrue(SealGeometry.BASE_HEALTH >= 1100 && SealGeometry.HIT_CAP <= .04F && SealGeometry.SECOND_CAP <= .02F, "More health and tighter caps");
        h.assertTrue(SealGeometry.feint(Move.BITE, 3, 1) && !SealGeometry.feint(Move.BITE, 3, 0) && SealGeometry.feint(Move.SNATCH, 2, 2)
                && !SealGeometry.feint(Move.BITE, 1, 2), "Every other feintable move is a feint in the last phase, every third in the second, none in the first");
        for (Move move : Move.values()) for (int phase = 1; phase <= 3; phase++) for (int cast = 0; cast < 3; cast++)
            h.assertTrue(SealGeometry.castWindup(move, phase, cast, 2) >= SealGeometry.floor(move), move + " never winds up under its floor");
        h.assertTrue(SealGeometry.spitWindup(3) >= 12 && SealGeometry.GLOB_FLIGHT < SealGeometry.spitWindup(3), "A spit's ring always gives an area mark's warning");
        h.succeed();
    }
}
